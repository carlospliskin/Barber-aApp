// SUG-1-b: estilos atendidos por servicio en el resumen del mes, y el más pedido publicado en la barbería (lo lee el cliente).
import { readFileSync } from "node:fs";
import { after, before, beforeEach, describe, test } from "node:test";
import { assertFails, assertSucceeds, initializeTestEnvironment } from "@firebase/rules-unit-testing";
import { doc, getDoc, increment, serverTimestamp, setDoc, Timestamp, updateDoc, writeBatch } from "firebase/firestore";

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
  const t = new Date(Date.now() - 10 * 60_000);
  t.setUTCSeconds(0, 0);
  const date = t.toISOString().slice(0, 10);
  month = date.slice(0, 7);
  const start = t.getUTCHours() * 60 + t.getUTCMinutes();
  await seed("tenants/ana/appointments/a1", {
    clientUid: null, clientName: "Pedro", barberId: "b1", barberName: "Luis", serviceId: "s1", serviceName: "Corte",
    style: "Mid fade", priceCents: 15000, date, startMinute: start, endMinute: start + 30, startsAt: Timestamp.fromDate(t),
    status: "BOOKED", slotKeys: [String(start)], dayId: `b1_${date}`,
  });
}

const inc = (extra = {}) => ({
  completed: increment(1), noShows: increment(0), cents: increment(15000),
  services: { s1: { name: "Corte", n: increment(1), cents: increment(15000) } },
  barbers: { b1: { name: "Luis", n: increment(1), cents: increment(15000) } },
  hours: { MONDAY_10: increment(1) }, days: { "7": increment(15000) },
  lastOp: "a1", updatedAt: serverTimestamp(), ...extra,
});

function complete(uid, stats) {
  const d = db(uid);
  const b = writeBatch(d);
  b.update(doc(d, "tenants/ana/appointments/a1"), { status: "COMPLETED", updatedAt: serverTimestamp() });
  b.set(doc(d, `tenants/ana/stats/${month}`), stats, { merge: true });
  return b.commit();
}

describe("SUG-1-b estilo más pedido", () => {
  test("al atender se cuenta el estilo por servicio", async () => {
    await world();
    await assertSucceeds(complete("luis", inc({ styles: { s1: { "Mid fade": increment(1) } } })));
    let s;
    await env.withSecurityRulesDisabled(async (ctx) => { s = (await getDoc(doc(ctx.firestore(), `tenants/ana/stats/${month}`))).data(); });
    if (s.styles.s1["Mid fade"] !== 1) throw new Error(JSON.stringify(s));
  });

  test("los estilos son un mapa", async () => {
    await world();
    await assertFails(complete("luis", inc({ styles: "Mid fade" })));
  });

  test("el dueño publica el más pedido en su barbería y cualquier cliente lo lee", async () => {
    await world();
    await assertSucceeds(updateDoc(doc(db("ana"), "tenants/ana"), { popular: { serviceId: "s1", style: "Mid fade" } }));
    const t = await assertSucceeds(getDoc(doc(db("cli"), "tenants/ana")));
    if (t.data().popular.style !== "Mid fade") throw new Error(JSON.stringify(t.data()));
  });

  test("solo el dueño y con forma válida", async () => {
    await world();
    await assertFails(updateDoc(doc(db("luis"), "tenants/ana"), { popular: { serviceId: "s1", style: "Mid fade" } }));
    await assertFails(updateDoc(doc(db("ana"), "tenants/ana"), { popular: { serviceId: "s1", style: "x".repeat(81) } }));
    await assertFails(updateDoc(doc(db("ana"), "tenants/ana"), { popular: { serviceId: "s1", style: "Mid", raro: 1 } }));
    await assertFails(updateDoc(doc(db("ana"), "tenants/ana"), { popular: "Mid fade" }));
  });
});
