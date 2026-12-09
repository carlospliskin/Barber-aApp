// MOV-1: el personal mueve una cita (hora, barbero, día o servicio) en un solo paso: crea la nueva (movedFrom)
// y cancela la anterior (movedTo) en el mismo batch; el día suelta los bloques viejos y toma los nuevos.
import { readFileSync } from "node:fs";
import { after, before, beforeEach, describe, test } from "node:test";
import { assertFails, assertSucceeds, initializeTestEnvironment } from "@firebase/rules-unit-testing";
import { doc, serverTimestamp, setDoc, Timestamp, writeBatch, deleteField } from "firebase/firestore";

import { TRIAL } from "./licenses.js";
let env;
before(async () => {
  env = await initializeTestEnvironment({
    projectId: "demo-rules",
    firestore: { rules: readFileSync(new URL("../firestore.rules", import.meta.url), "utf8"), host: "127.0.0.1", port: 8085 },
  });
});
after(() => env.cleanup());
beforeEach(() => env.clearFirestore());

const db = (uid) => env.authenticatedContext(uid, { email: `${uid}@mail.com`, email_verified: true }).firestore();
const profile = (extra = {}) => ({ displayName: "X", email: "x@mail.com", phone: null, staffTenantId: null, staffRole: null, createdAt: new Date(), ...extra });
const seed = (path, data) => env.withSecurityRulesDisabled((ctx) => setDoc(doc(ctx.firestore(), path), data));

/** Mañana a la hora [h]:[m] (UTC), [len] minutos con el barbero [barber]. */
function appt(h, m, extra = {}, { barber = "b1", days = 1, len = 30 } = {}) {
  const t = new Date(Date.now() + days * 86_400_000);
  t.setUTCHours(h, m, 0, 0);
  const date = t.toISOString().slice(0, 10);
  const start = h * 60 + m;
  const keys = Array.from({ length: len / 5 }, (_, i) => String(start + i * 5));
  return {
    clientUid: "cli", clientName: "Ana Cliente", barberId: barber, barberName: barber === "b1" ? "Luis" : "Pepe",
    serviceId: "s1", serviceName: "Corte", priceCents: 15000, date, startMinute: start, endMinute: start + len,
    startsAt: Timestamp.fromDate(t), status: "BOOKED", slotKeys: keys, dayId: `${barber}_${date}`, createdAt: new Date(), ...extra,
  };
}

const booked = (id, a) => Object.fromEntries(a.slotKeys.map((k) => [k, id]));

async function world(old, others = {}) {
  await seed("users/ana", profile({ staffTenantId: "ana", staffRole: "OWNER" }));
  await seed("users/luis", profile({ staffTenantId: "ana", staffRole: "BARBER", staffBarberId: "b1", staffInviteCode: "INV234" }));
  await seed("users/cli", profile());
  await seed("tenants/ana", { name: "Gold", ownerUid: "ana", timezone: "America/Mexico_City", createdAt: new Date(), license: TRIAL() });
  await seed("tenants/ana/appointments/old", old);
  const day = { ...booked("old", old) };
  for (const [id, a] of Object.entries(others)) {
    await seed(`tenants/ana/appointments/${id}`, a);
    if (a.dayId === old.dayId) Object.assign(day, booked(id, a));
  }
  await seed(`tenants/ana/days/${old.dayId}`, { booked: day, lastOp: "old", updatedAt: new Date() });
}

/** Como la app: cita nueva + vieja cancelada; mismo día = una escritura del día, si no, una por día. */
function move(uid, old, next, { dayBefore = null, oldPatch = {} } = {}) {
  const d = db(uid);
  const b = writeBatch(d);
  const n = { ...next, createdAt: serverTimestamp(), movedFrom: "old" };
  b.set(doc(d, "tenants/ana/appointments/new"), n);
  b.update(doc(d, "tenants/ana/appointments/old"), { status: "CANCELLED", movedTo: "new", updatedAt: serverTimestamp(), ...oldPatch });
  if (next.dayId === old.dayId) {
    const day = { ...(dayBefore ?? booked("old", old)) };
    old.slotKeys.forEach((k) => delete day[k]);
    Object.assign(day, booked("new", next));
    b.set(doc(d, `tenants/ana/days/${old.dayId}`), { booked: day, lastOp: "new", updatedAt: serverTimestamp() });
  } else {
    b.set(doc(d, `tenants/ana/days/${next.dayId}`), { booked: booked("new", next), lastOp: "new", updatedAt: serverTimestamp() });
    b.update(doc(d, `tenants/ana/days/${old.dayId}`), {
      ...Object.fromEntries(old.slotKeys.map((k) => [`booked.${k}`, deleteField()])), lastOp: "old", updatedAt: serverTimestamp(),
    });
  }
  return b.commit();
}

describe("MOV-1 el personal mueve una cita", () => {
  test("el dueño la corre 15 min el mismo día (los bloques se enciman) y queda a nombre del mismo cliente", async () => {
    const old = appt(17, 0);
    await world(old);
    await assertSucceeds(move("ana", old, appt(17, 15)));
  });

  test("el dueño la pasa a otro barbero y a otro día", async () => {
    const old = appt(17, 0);
    await world(old);
    await assertSucceeds(move("ana", old, appt(18, 0, {}, { barber: "b2", days: 2 })));
  });

  test("cambia el servicio (otra duración y precio)", async () => {
    const old = appt(17, 0);
    await world(old);
    await assertSucceeds(move("ana", old, appt(17, 0, { serviceId: "s2", serviceName: "Corte + barba", priceCents: 25000 }, { len: 45 })));
  });

  test("el barbero mueve solo las suyas y solo a su agenda", async () => {
    const old = appt(17, 0);
    await world(old);
    await assertFails(move("luis", old, appt(18, 0, {}, { barber: "b2" })));
    await assertSucceeds(move("luis", old, appt(18, 0)));
    await env.clearFirestore();
    const pepes = appt(17, 0, {}, { barber: "b2" });
    await world(pepes);
    await assertFails(move("luis", pepes, appt(18, 0)));
  });

  test("un cliente no puede usarlo", async () => {
    const old = appt(17, 0);
    await world(old);
    await assertFails(move("cli", old, appt(18, 0)));
  });

  test("la nueva es del mismo cliente: no se cambia el uid, el nombre ni el teléfono", async () => {
    const old = appt(17, 0);
    await world(old);
    await assertFails(move("ana", old, appt(18, 0, { clientUid: "otro" })));
    await assertFails(move("ana", old, appt(18, 0, { clientName: "Otro" })));
    await assertFails(move("ana", old, appt(18, 0, { clientUid: null, clientPhone: "5512345678" })));
  });

  test("no se encima con otra cita del día", async () => {
    const old = appt(17, 0);
    const other = { ...appt(17, 30), clientUid: null, clientName: "Pedro" };
    await world(old, { x: other });
    const day = { ...booked("old", old), ...booked("x", other) };
    await assertFails(move("ana", old, appt(17, 15), { dayBefore: day }));
  });

  test("las dos mitades van juntas: ni se cancela con movedTo sin la nueva, ni la nueva sin cancelar la vieja", async () => {
    const old = appt(17, 0);
    await world(old);
    const d = db("ana");
    const onlyCancel = writeBatch(d);
    onlyCancel.update(doc(d, "tenants/ana/appointments/old"), { status: "CANCELLED", movedTo: "new", updatedAt: serverTimestamp() });
    onlyCancel.update(doc(d, `tenants/ana/days/${old.dayId}`), {
      ...Object.fromEntries(old.slotKeys.map((k) => [`booked.${k}`, deleteField()])), lastOp: "old", updatedAt: serverTimestamp(),
    });
    await assertFails(onlyCancel.commit());
    const n = appt(18, 0, {}, { days: 2 });
    const onlyNew = writeBatch(d);
    onlyNew.set(doc(d, "tenants/ana/appointments/new"), { ...n, createdAt: serverTimestamp(), movedFrom: "old" });
    onlyNew.set(doc(d, `tenants/ana/days/${n.dayId}`), { booked: booked("new", n), lastOp: "new", updatedAt: serverTimestamp() });
    await assertFails(onlyNew.commit());
  });

  test("una cita que ya empezó o que no está reservada no se mueve", async () => {
    const started = appt(17, 0, {}, { days: 0 });
    started.startsAt = Timestamp.fromMillis(Date.now() - 10 * 60_000);
    await world(started);
    await assertFails(move("ana", started, appt(18, 0)));
    await env.clearFirestore();
    const done = appt(17, 0, { status: "COMPLETED" });
    await world(done);
    await assertFails(move("ana", done, appt(18, 0)));
  });
});
