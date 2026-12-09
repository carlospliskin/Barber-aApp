// PROP-1: propina en una cita ya atendida: una vez, la pone su barbero o el dueño, y se suma al resumen del mes
// (total y por barbero) en el mismo batch, con [lastTip] = la cita.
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
async function world(status = "COMPLETED", extra = {}) {
  await seed("users/ana", profile({ staffTenantId: "ana", staffRole: "OWNER" }));
  await seed("users/luis", profile({ staffTenantId: "ana", staffRole: "BARBER", staffBarberId: "b1", staffInviteCode: "INV234" }));
  await seed("users/pepe", profile({ staffTenantId: "ana", staffRole: "BARBER", staffBarberId: "b2", staffInviteCode: "INV235" }));
  await seed("users/cli", profile());
  await seed("tenants/ana", { name: "Gold", ownerUid: "ana", timezone: "America/Mexico_City", createdAt: new Date(), license: TRIAL() });
  const t = new Date(Date.now() - 40 * 60_000);
  t.setUTCSeconds(0, 0);
  const date = t.toISOString().slice(0, 10);
  month = date.slice(0, 7);
  const start = t.getUTCHours() * 60 + t.getUTCMinutes();
  await seed("tenants/ana/appointments/a1", {
    clientUid: "cli", clientName: "Ana", barberId: "b1", barberName: "Luis", serviceId: "s1", serviceName: "Corte",
    priceCents: 15000, date, startMinute: start, endMinute: start + 30, startsAt: Timestamp.fromDate(t), status,
    slotKeys: [String(start)], dayId: `b1_${date}`, updatedAt: Timestamp.fromDate(t), ...extra,
  });
  await seed(`tenants/ana/stats/${month}`, { completed: 1, cents: 15000, barbers: { b1: { name: "Luis", n: 1, cents: 15000 } }, lastOp: "a1", updatedAt: new Date() });
}

const stats = (cents = 5000, barber = "b1", total = cents) => ({
  tipsCents: increment(total), tips: { [barber]: increment(cents) }, lastTip: "a1", updatedAt: serverTimestamp(),
});

function tip(uid, cents = 5000, s = stats(cents)) {
  const d = db(uid);
  const b = writeBatch(d);
  b.update(doc(d, "tenants/ana/appointments/a1"), { tipCents: cents, tipAt: serverTimestamp(), updatedAt: serverTimestamp() });
  if (s) b.set(doc(d, `tenants/ana/stats/${month}`), s, { merge: true });
  return b.commit();
}

describe("PROP-1 propinas", () => {
  test("su barbero o el dueño ponen la propina y se suma al mes, total y por barbero", async () => {
    await world();
    await assertSucceeds(tip("luis"));
    let s;
    await env.withSecurityRulesDisabled(async (ctx) => { s = (await getDoc(doc(ctx.firestore(), `tenants/ana/stats/${month}`))).data(); });
    if (s.tipsCents !== 5000 || s.tips.b1 !== 5000 || s.completed !== 1) throw new Error(JSON.stringify(s));
  });

  test("otro barbero o un cliente no", async () => {
    await world();
    await assertFails(tip("pepe"));
    await assertFails(tip("cli"));
    await assertSucceeds(tip("ana"));
  });

  test("solo en una cita atendida y una sola vez", async () => {
    await world("BOOKED");
    await assertFails(tip("ana"));
    await world("COMPLETED", { tipCents: 2000, tipAt: Timestamp.now() });
    await assertFails(tip("ana"));
  });

  test("sin el resumen del mes, o con otra cantidad u otro barbero, no", async () => {
    await world();
    await assertFails(tip("ana", 5000, null));
    await assertFails(tip("ana", 5000, stats(5000, "b1", 9000)));
    await assertFails(tip("ana", 5000, stats(5000, "b2")));
    await assertFails(tip("ana", 5000, { ...stats(5000), completed: increment(1) }));
    // tocar la propina de otro barbero
    await assertFails(tip("ana", 5000, { ...stats(5000), tips: { b1: increment(5000), b2: increment(100) } }));
  });

  test("con tope y en pesos enteros", async () => {
    await world();
    await assertFails(tip("ana", 600_000));
    await assertFails(tip("ana", 0));
    await assertFails(tip("ana", "50"));
  });

  test("atender o vender en mostrador no toca las propinas", async () => {
    await world("BOOKED");
    const d = db("ana");
    const b = writeBatch(d);
    b.update(doc(d, "tenants/ana/appointments/a1"), { status: "NO_SHOW", updatedAt: serverTimestamp() });
    b.set(doc(d, `tenants/ana/stats/${month}`), { noShows: increment(1), tipsCents: increment(5000), lastOp: "a1", updatedAt: serverTimestamp() }, { merge: true });
    await assertFails(b.commit());
  });

  test("con propina ya no se deshace el atendido (la propina quedaría sumada)", async () => {
    await world("COMPLETED", { tipCents: 2000, tipAt: Timestamp.now(), markedAt: Timestamp.now() });
    const d = db("ana");
    const b = writeBatch(d);
    b.update(doc(d, "tenants/ana/appointments/a1"), { status: "BOOKED", markedAt: null, updatedAt: serverTimestamp() });
    await assertFails(b.commit());
  });
});
