// VT-1: resumen de ventas del mes (tenants/{t}/stats/{yyyy-MM}), sumado en el mismo cambio de estado de la cita.
import { readFileSync } from "node:fs";
import { after, before, beforeEach, describe, test } from "node:test";
import { assertFails, assertSucceeds, initializeTestEnvironment } from "@firebase/rules-unit-testing";
import { collection, deleteDoc, doc, getDoc, getDocs, increment, query, serverTimestamp, setDoc, Timestamp, updateDoc, where, writeBatch } from "firebase/firestore";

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

// PRD-2: venta de mostrador (un producto sin cita): tenants/{t}/sales/{id} + el resumen del mes, en un solo batch.
const today = () => new Date().toISOString().slice(0, 10);

function sell(uid, { id = "v1", sale = {}, stats = {}, statsMonth = null, withStats = true } = {}) {
  const d = db(uid);
  const date = sale.date ?? today();
  const row = { productId: "p1", productName: "Cera", unitCents: 12000, quantity: 2, cents: 24000, date, soldBy: uid, createdAt: serverTimestamp(), ...sale };
  const b = writeBatch(d);
  b.set(doc(d, `tenants/ana/sales/${id}`), row);
  if (withStats) {
    b.set(doc(d, `tenants/ana/stats/${statsMonth ?? date.slice(0, 7)}`), {
      cents: increment(row.cents), counterSales: increment(1), counterCents: increment(row.cents),
      days: { [String(Number(date.slice(8)))]: increment(row.cents) }, lastSale: id, updatedAt: serverTimestamp(), ...stats,
    }, { merge: true });
  }
  return b.commit();
}

describe("PRD-2 venta de mostrador", () => {
  test("el dueño o un barbero venden y se suma al mes", async () => {
    await world();
    await assertSucceeds(sell("ana"));
    await assertSucceeds(sell("luis", { id: "v2" }));
    let s;
    await env.withSecurityRulesDisabled(async (ctx) => { s = (await getDoc(doc(ctx.firestore(), `tenants/ana/stats/${today().slice(0, 7)}`))).data(); });
    if (s.counterSales !== 2 || s.counterCents !== 48000 || s.cents !== 48000) throw new Error(JSON.stringify(s));
  });

  test("después de vender, atender una cita sigue sumando", async () => {
    await world();
    await assertSucceeds(sell("ana", { sale: { date: month + "-" + "01" } }));
    await assertSucceeds(complete("ana"));
  });

  test("la venta y el resumen van juntos", async () => {
    await world();
    await assertFails(sell("ana", { withStats: false }));
    const d = db("ana");
    await assertFails(setDoc(doc(d, `tenants/ana/stats/${today().slice(0, 7)}`), {
      cents: increment(5000), counterSales: increment(1), counterCents: increment(5000), lastSale: "nada", updatedAt: serverTimestamp(),
    }, { merge: true }));
  });

  test("el resumen suma exactamente lo de la venta", async () => {
    await world();
    await assertFails(sell("ana", { stats: { counterCents: increment(99999) } }));
    await assertFails(sell("ana", { stats: { cents: increment(99999) } }));
    await assertFails(sell("ana", { stats: { counterSales: increment(3) } }));
    await assertFails(sell("ana", { stats: { completed: increment(1) } }));
    await assertFails(sell("ana", { stats: { extrasCents: increment(24000) } }));
  });

  test("cantidad, precio y total con sentido", async () => {
    await world();
    await assertFails(sell("ana", { sale: { quantity: 0, cents: 0 } }));
    await assertFails(sell("ana", { sale: { quantity: 100, cents: 1200000 } }));
    await assertFails(sell("ana", { sale: { cents: 1 } })); // no cuadra con precio × cantidad
    await assertFails(sell("ana", { sale: { unitCents: 9000000, quantity: 2, cents: 18000000 } })); // más de $100,000
    await assertFails(sell("ana", { sale: { hack: 1 } }));
  });

  test("el mes del resumen es el de la venta y la vende quien dice", async () => {
    await world();
    await assertFails(sell("ana", { statsMonth: "2001-01" }));
    await assertFails(sell("ana", { sale: { soldBy: "luis" } }));
  });

  test("un cliente u otra persona no vende", async () => {
    await world();
    await assertFails(sell("cli"));
  });

  test("una venta no se edita; solo el dueño la ve", async () => {
    await world();
    await assertSucceeds(sell("ana"));
    await assertFails(setDoc(doc(db("ana"), "tenants/ana/sales/v1"), { productName: "Otra" }, { merge: true }));
    await assertSucceeds(getDoc(doc(db("ana"), "tenants/ana/sales/v1")));
    await assertFails(getDoc(doc(db("luis"), "tenants/ana/sales/v1")));
  });
});

describe("Borrar la cuenta del dueño con ventas", () => {
  test("el dueño lista y borra sus meses de ventas y sus ventas de mostrador", async () => {
    await world();
    await assertSucceeds(complete("ana"));
    await assertSucceeds(sell("ana"));
    const d = db("ana");
    const months = await assertSucceeds(getDocs(collection(d, "tenants/ana/stats")));
    for (const m of months.docs) await assertSucceeds(deleteDoc(m.ref));
    const sales = await assertSucceeds(getDocs(collection(d, "tenants/ana/sales")));
    for (const v of sales.docs) await assertSucceeds(deleteDoc(v.ref));
  });

  test("PRD-2-d el dueño lista las ventas de mostrador del día; el barbero no", async () => {
    await world();
    await assertSucceeds(sell("ana"));
    const delDia = (uid) => query(collection(db(uid), "tenants/ana/sales"), where("date", "==", today()));
    const lista = await assertSucceeds(getDocs(delDia("ana")));
    if (lista.size !== 1) throw new Error(`esperaba 1 venta, hubo ${lista.size}`);
    await assertFails(getDocs(delDia("luis")));
  });

  test("nadie más lista ni borra las ventas", async () => {
    await world();
    await assertSucceeds(complete("ana"));
    await assertFails(getDocs(collection(db("luis"), "tenants/ana/stats")));
    await assertFails(deleteDoc(doc(db("luis"), `tenants/ana/stats/${month}`)));
  });
});

// PRD-2-c: deshacer una venta de mostrador: la venta queda marcada (undoneAt) y el mes resta justo lo suyo.
function undo(uid, { id = "v1", stats = {}, statsMonth = null, mark = true, withStats = true } = {}) {
  const d = db(uid);
  const b = writeBatch(d);
  const date = today();
  if (mark) b.update(doc(d, `tenants/ana/sales/${id}`), { undoneAt: serverTimestamp() });
  if (withStats) {
    b.set(doc(d, `tenants/ana/stats/${statsMonth ?? date.slice(0, 7)}`), {
      cents: increment(-24000), counterSales: increment(-1), counterCents: increment(-24000),
      days: { [String(Number(date.slice(8)))]: increment(-24000) }, lastUndo: id, updatedAt: serverTimestamp(), ...stats,
    }, { merge: true });
  }
  return b.commit();
}

describe("PRD-2-c deshacer una venta de mostrador", () => {
  test("quien vendió (en 15 min) o el dueño la deshacen y el mes resta justo eso", async () => {
    await world();
    await assertSucceeds(sell("luis"));
    await assertSucceeds(undo("luis"));
    let s;
    await env.withSecurityRulesDisabled(async (ctx) => { s = (await getDoc(doc(ctx.firestore(), `tenants/ana/stats/${today().slice(0, 7)}`))).data(); });
    if (s.counterSales !== 0 || s.counterCents !== 0 || s.cents !== 0) throw new Error(JSON.stringify(s));
    await assertSucceeds(sell("luis", { id: "v2" }));
    await assertSucceeds(undo("ana", { id: "v2" }));
  });

  test("una sola vez", async () => {
    await world();
    await assertSucceeds(sell("ana"));
    await assertSucceeds(undo("ana"));
    await assertFails(undo("ana"));
  });

  test("el mes resta exactamente lo de la venta y nada más", async () => {
    await world();
    await assertSucceeds(sell("ana"));
    await assertFails(undo("ana", { stats: { cents: increment(-99999) } }));
    await assertFails(undo("ana", { stats: { counterCents: increment(-1) } }));
    await assertFails(undo("ana", { stats: { counterSales: increment(-2) } }));
    await assertFails(undo("ana", { stats: { completed: increment(-1) } }));
    await assertFails(undo("ana", { stats: { lastSale: "otra" } }));
  });

  test("la marca y la resta van juntas", async () => {
    await world();
    await assertSucceeds(sell("ana"));
    await assertFails(undo("ana", { withStats: false }));
    await assertFails(undo("ana", { mark: false }));
    await assertFails(updateDoc(doc(db("ana"), "tenants/ana/sales/v1"), { undoneAt: serverTimestamp(), cents: 1 }));
  });

  test("otro barbero, el cliente o quien vendió después de 15 min no", async () => {
    await world();
    await seed("users/pepe", profile({ staffTenantId: "ana", staffRole: "BARBER", staffBarberId: "b2", staffInviteCode: "INV567" }));
    await assertSucceeds(sell("luis"));
    await assertFails(undo("pepe"));
    await assertFails(undo("cli"));
    await env.withSecurityRulesDisabled((ctx) =>
      updateDoc(doc(ctx.firestore(), "tenants/ana/sales/v1"), { createdAt: Timestamp.fromMillis(Date.now() - 20 * 60_000) }));
    await assertFails(undo("luis"));
    await assertSucceeds(undo("ana"));
  });
});
