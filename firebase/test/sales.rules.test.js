// VT-1: resumen de ventas del mes (tenants/{t}/stats/{yyyy-MM}), sumado en el mismo cambio de estado de la cita.
import { readFileSync } from "node:fs";
import { after, before, beforeEach, describe, test } from "node:test";
import { assertFails, assertSucceeds, initializeTestEnvironment } from "@firebase/rules-unit-testing";
import { doc, getDoc, increment, serverTimestamp, setDoc, Timestamp, writeBatch } from "firebase/firestore";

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

let month;
async function world() {
  await seed("users/ana", profile({ staffTenantId: "ana", staffRole: "OWNER" }));
  await seed("users/luis", profile({ staffTenantId: "ana", staffRole: "BARBER", staffBarberId: "b1", staffInviteCode: "INV234" }));
  await seed("users/cli", profile());
  await seed("tenants/ana", { name: "Gold", ownerUid: "ana", timezone: "America/Mexico_City", createdAt: new Date(), license: TRIAL() });
  // Cita sin cuenta que empezó hace 10 min (ya se puede marcar).
  const t = new Date(Date.now() - 10 * 60_000);
  t.setUTCSeconds(0, 0);
  const date = t.toISOString().slice(0, 10);
  month = date.slice(0, 7);
  const start = t.getUTCHours() * 60 + t.getUTCMinutes();
  await seed("tenants/ana/appointments/a1", {
    clientUid: null, clientName: "Pedro", barberId: "b1", barberName: "Luis", serviceId: "s1", serviceName: "Corte",
    priceCents: 15000, date, startMinute: start, endMinute: start + 30, startsAt: Timestamp.fromDate(t), status: "BOOKED",
    slotKeys: [String(start)], dayId: `b1_${date}`,
  });
}

const inc = (cents = 15000, n = 1) => ({
  completed: increment(n), noShows: increment(0), cents: increment(cents),
  services: { s1: { name: "Corte", n: increment(n), cents: increment(cents) } },
  barbers: { b1: { name: "Luis", n: increment(n), cents: increment(cents) } },
  hours: { MONDAY_10: increment(n) }, days: { "7": increment(cents) },
  lastOp: "a1", updatedAt: serverTimestamp(),
});

function complete(uid, stats = inc(), statsMonth = month) {
  const d = db(uid);
  const b = writeBatch(d);
  b.update(doc(d, "tenants/ana/appointments/a1"), { status: "COMPLETED", updatedAt: serverTimestamp() });
  if (stats) b.set(doc(d, `tenants/ana/stats/${statsMonth}`), stats, { merge: true });
  return b.commit();
}

describe("VT-1 ventas del mes", () => {
  test("el dueño o el barbero de la cita suman la venta al atender", async () => {
    await world();
    await assertSucceeds(complete("luis"));
    let s;
    await env.withSecurityRulesDisabled(async (ctx) => { s = (await getDoc(doc(ctx.firestore(), `tenants/ana/stats/${month}`))).data(); });
    if (s.completed !== 1 || s.cents !== 15000 || s.services.s1.n !== 1) throw new Error(JSON.stringify(s));
  });

  test("atender sin resumen sigue funcionando (versiones viejas de la app)", async () => {
    await world();
    await assertSucceeds(complete("ana", null));
  });

  test("no se suma sin cambiar una cita en el mismo batch", async () => {
    await world();
    const d = db("ana");
    await assertFails(setDoc(doc(d, `tenants/ana/stats/${month}`), inc(), { merge: true }));
  });

  test("no se inflan las ventas: una cita a la vez y con un tope de dinero", async () => {
    await world();
    await assertFails(complete("ana", inc(15000, 5)));
    await assertFails(complete("ana", inc(50_000_000)));
  });

  test("VT-4 los extras se suman aparte, una cita a la vez y con tope", async () => {
    await world();
    await assertFails(complete("ana", { ...inc(), extrasCents: increment(50_000_000) }));
    await assertFails(complete("ana", { ...inc(), extrasCents: "x" }));
    await assertSucceeds(complete("ana", { ...inc(), extrasCents: increment(3000) }));
  });

  test("el mes del resumen es el de la cita y no se agregan campos raros", async () => {
    await world();
    await assertFails(complete("ana", inc(), "2001-01"));
    await assertFails(complete("ana", { ...inc(), hack: 1 }));
  });

  test("solo el dueño ve las ventas; ni barberos ni clientes", async () => {
    await world();
    await assertSucceeds(complete("ana"));
    await assertSucceeds(getDoc(doc(db("ana"), `tenants/ana/stats/${month}`)));
    await assertFails(getDoc(doc(db("luis"), `tenants/ana/stats/${month}`)));
    await assertFails(getDoc(doc(db("cli"), `tenants/ana/stats/${month}`)));
  });

  test("un cliente no puede escribir ventas", async () => {
    await world();
    await assertFails(complete("cli"));
  });
});
