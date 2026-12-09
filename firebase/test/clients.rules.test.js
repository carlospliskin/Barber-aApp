// Fase 7: tenants/{t}/clients/{uid} — visitas, no-shows, premios y penalización.
import { readFileSync } from "node:fs";
import { after, before, beforeEach, describe, test } from "node:test";
import { assertFails, assertSucceeds, initializeTestEnvironment } from "@firebase/rules-unit-testing";
import { collection, deleteDoc, getCountFromServer, deleteField, doc, endAt, getDoc, getDocs, limit, orderBy, query, serverTimestamp, setDoc, startAt, Timestamp, updateDoc, where, writeBatch } from "firebase/firestore";

import { TRIAL } from "./licenses.js";
let env;
before(async () => {
  env = await initializeTestEnvironment({
    projectId: "demo-rules", /* proyecto aparte de la app */
    firestore: { rules: readFileSync(new URL("../firestore.rules", import.meta.url), "utf8"), host: "127.0.0.1", port: 8085 },
  });
});
after(() => env.cleanup());
beforeEach(() => env.clearFirestore());

// Día de la cita: siempre en el futuro (antes era una fecha fija que con el tiempo quedó en el pasado).
const FUTURE = new Date(Date.now() + 20 * 86_400_000).toISOString().slice(0, 10);
const db = (uid) => env.authenticatedContext(uid, { email: `${uid}@mail.com`, email_verified: true }).firestore();
const ago = (min) => Timestamp.fromMillis(Date.now() - min * 60_000);
const inDays = (d) => Timestamp.fromMillis(Date.now() + d * 86_400_000);
const profile = (extra = {}) => ({ displayName: "X", email: "x@mail.com", phone: null, staffTenantId: null, staffRole: null, createdAt: new Date(), ...extra });
const seed = (path, data) => env.withSecurityRulesDisabled((ctx) => setDoc(doc(ctx.firestore(), path), data));

async function world(stats = null) {
  await seed("users/ana", profile({ staffTenantId: "ana", staffRole: "OWNER" }));
  await seed("users/luis", profile({ staffTenantId: "ana", staffRole: "BARBER", staffBarberId: "b1", staffInviteCode: "X" }));
  await seed("users/cli", profile());
  await seed("tenants/ana", { name: "Gold", ownerUid: "ana", timezone: "America/Mexico_City", createdAt: new Date(), license: TRIAL() });
  for (const id of ["a1", "a2"]) {
    await seed(`tenants/ana/appointments/${id}`, {
      clientUid: "cli", clientName: "Cli", barberId: "b1", barberName: "L", serviceId: "s1", serviceName: "Corte", priceCents: 15000,
      date: "2026-11-16", startMinute: 600, endMinute: 630, startsAt: ago(60), status: "BOOKED", slotKeys: ["600"], dayId: "b1_2026-11-16", createdAt: new Date(),
    });
  }
  if (stats) await seed("tenants/ana/clients/cli", { name: "Cli", completed: 0, noShows: 0, rewardsUsed: 0, penaltyUntil: null, lastAppointmentId: "x", updatedAt: new Date(), ...stats });
}

const stats = (extra = {}) => ({ name: "Cli", completed: 0, noShows: 0, rewardsUsed: 0, penaltyUntil: null, updatedAt: serverTimestamp(), ...extra });

/** Marca la cita y actualiza al cliente en el mismo batch (como la app). */
function mark(uid, apptId, status, clientData) {
  const d = db(uid);
  const b = writeBatch(d);
  b.update(doc(d, `tenants/ana/appointments/${apptId}`), { status, updatedAt: serverTimestamp() });
  b.set(doc(d, "tenants/ana/clients/cli"), { ...clientData, lastAppointmentId: apptId });
  return b.commit();
}

describe("P3 / P7 visitas y no-shows junto con la cita", () => {
  test("primera visita atendida crea al cliente con 1 visita", async () => {
    await world();
    await assertSucceeds(mark("luis", "a1", "COMPLETED", stats({ completed: 1 })));
  });

  test("P3 no se puede sumar más de 1 por cita", async () => {
    await world({ completed: 4 });
    await assertFails(mark("luis", "a1", "COMPLETED", stats({ completed: 6 })));
  });

  test("P3 sumar visitas sin marcar una cita no se permite", async () => {
    await world({ completed: 4 });
    await assertFails(setDoc(doc(db("ana"), "tenants/ana/clients/cli"), { ...stats({ completed: 5 }), lastAppointmentId: "a1" }));
  });

  test("P3 una cita ya atendida no vuelve a sumar", async () => {
    await world({ completed: 1 });
    await env.withSecurityRulesDisabled((ctx) => updateDoc(doc(ctx.firestore(), "tenants/ana/appointments/a1"), { status: "COMPLETED" }));
    await assertFails(setDoc(doc(db("ana"), "tenants/ana/clients/cli"), { ...stats({ completed: 2 }), lastAppointmentId: "a1" }));
  });

  test("no-show suma 1 sin penalizar antes de 3", async () => {
    await world({ noShows: 1 });
    await assertSucceeds(mark("ana", "a1", "NO_SHOW", stats({ noShows: 2 })));
  });

  test("P1 al tercer no-show se penaliza hasta 14 días", async () => {
    await world({ noShows: 2 });
    await assertSucceeds(mark("ana", "a1", "NO_SHOW", stats({ noShows: 3, penaltyUntil: inDays(14) })));
  });

  test("F7-1 la 4.ª falta no penaliza; la 6.ª sí (cada 3)", async () => {
    await world({ noShows: 3 });
    await assertFails(mark("ana", "a1", "NO_SHOW", stats({ noShows: 4, penaltyUntil: inDays(14) })));
    await world({ noShows: 5 });
    await assertSucceeds(mark("ana", "a2", "NO_SHOW", stats({ noShows: 6, penaltyUntil: inDays(14) })));
  });

  test("P1 no se puede penalizar antes de 3 ni por más de 14 días", async () => {
    await world({ noShows: 0 });
    await assertFails(mark("ana", "a1", "NO_SHOW", stats({ noShows: 1, penaltyUntil: inDays(14) })));
    await world({ noShows: 2 });
    await assertFails(mark("ana", "a2", "NO_SHOW", stats({ noShows: 3, penaltyUntil: inDays(60) })));
  });

  test("el cliente no puede escribir sus propias estadísticas", async () => {
    await world();
    await assertFails(setDoc(doc(db("cli"), "tenants/ana/clients/cli"), { ...stats({ completed: 50 }), lastAppointmentId: "a1" }));
  });
});

describe("P4 / P5 premios y penalización (personal)", () => {
  const owner = (data) => setDoc(doc(db("ana"), "tenants/ana/clients/cli"), { ...data, lastAppointmentId: "x" });

  test("P4 se canjea un premio si hay visitas suficientes", async () => {
    await world({ completed: 10 });
    await assertSucceeds(owner(stats({ completed: 10, rewardsUsed: 1 })));
  });

  test("F7-8 un barbero no canjea premios (solo el dueño)", async () => {
    await world({ completed: 10 });
    await assertFails(setDoc(doc(db("luis"), "tenants/ana/clients/cli"), { ...stats({ completed: 10, rewardsUsed: 1 }), lastAppointmentId: "x" }));
  });

  test("P4 no se canjea más de lo ganado", async () => {
    await world({ completed: 9 });
    await assertFails(owner(stats({ completed: 9, rewardsUsed: 1 })));
  });

  test("RW-1 la meta de visitas es la que eligió el dueño", async () => {
    await world({ completed: 5 });
    await seed("tenants/ana", { name: "Gold", ownerUid: "ana", timezone: "America/Mexico_City", createdAt: new Date(), license: TRIAL(), rewards: { enabled: true, visits: 5, reward: "Barba gratis" } });
    await assertSucceeds(owner(stats({ completed: 5, rewardsUsed: 1 })));
  });

  test("RW-1 sin documento de la barbería se usa la meta de siempre (10)", async () => {
    await world({ completed: 10 });
    await env.withSecurityRulesDisabled((ctx) => deleteDoc(doc(ctx.firestore(), "tenants/ana")));
    await assertSucceeds(owner(stats({ completed: 10, rewardsUsed: 1 })));
  });

  test("RW-1 con el programa apagado no se canjea", async () => {
    await world({ completed: 10 });
    await seed("tenants/ana", { name: "Gold", ownerUid: "ana", timezone: "America/Mexico_City", createdAt: new Date(), license: TRIAL(), rewards: { enabled: false, visits: 10, reward: "" } });
    await assertFails(owner(stats({ completed: 10, rewardsUsed: 1 })));
  });

  test("P5 el dueño quita la penalización (y reinicia los no-shows)", async () => {
    await world({ noShows: 3, penaltyUntil: inDays(10) });
    await assertSucceeds(owner(stats({ noShows: 0, penaltyUntil: null })));
  });

  test("P5 un barbero no quita penalizaciones", async () => {
    await world({ noShows: 3, penaltyUntil: inDays(10) });
    await assertFails(setDoc(doc(db("luis"), "tenants/ana/clients/cli"), { ...stats({ noShows: 0, penaltyUntil: null }), lastAppointmentId: "x" }));
  });
});

describe("P8 / P5 leer", () => {
  test("el cliente lee su ficha; otro cliente no", async () => {
    await world({ completed: 3 });
    await seed("users/otro", profile());
    await assertSucceeds(getDoc(doc(db("cli"), "tenants/ana/clients/cli")));
    await assertFails(getDoc(doc(db("otro"), "tenants/ana/clients/cli")));
  });

  test("el dueño lista sus clientes; un barbero lee una ficha pero no lista", async () => {
    await world({ completed: 3 });
    await assertSucceeds(getDocs(collection(db("ana"), "tenants/ana/clients")));
    await assertSucceeds(getDoc(doc(db("luis"), "tenants/ana/clients/cli")));
    await assertFails(getDocs(collection(db("luis"), "tenants/ana/clients")));
  });
});

describe("P2 penalizado no reserva", () => {
  function book(uid, withClient = null, status = "BOOKED") {
    const d = db(uid);
    const b = writeBatch(d);
    if (withClient) b.set(doc(d, `tenants/ana/clients/${uid}`), { ...withClient, lastAppointmentId: "n1" });
    b.set(doc(d, "tenants/ana/appointments/n1"), {
      clientUid: uid, clientName: "Cli", barberId: "b1", barberName: "L", serviceId: "s1", serviceName: "Corte", priceCents: 15000,
      date: FUTURE, startMinute: 600, endMinute: 605, startsAt: Timestamp.fromDate(new Date(`${FUTURE}T16:00:00Z`)),
      status, slotKeys: ["600"], dayId: `b1_${FUTURE}`, createdAt: serverTimestamp(),
    });
    b.set(doc(d, `tenants/ana/days/b1_${FUTURE}`), { booked: { 600: "n1" }, lastOp: "n1", updatedAt: serverTimestamp() });
    return b.commit();
  }

  test("con penalización vigente no puede reservar aunque se salte la app", async () => {
    await world({ noShows: 3, penaltyUntil: inDays(5) });
    await assertFails(book("cli"));
  });

  test("F7-6 al reservar por primera vez el cliente crea su ficha en ceros", async () => {
    await world();
    await assertSucceeds(book("cli", stats()));
  });

  test("F7-6 el cliente no puede crear su ficha con visitas regaladas", async () => {
    await world();
    await assertFails(book("cli", stats({ completed: 9 })));
  });

  test("F7-6 no se crea la ficha de otro ni sin reservar", async () => {
    await world();
    await seed("users/otro", profile());
    await assertFails(setDoc(doc(db("otro"), "tenants/ana/clients/cli"), { ...stats(), lastAppointmentId: "n1" }));
    await assertFails(setDoc(doc(db("cli"), "tenants/ana/clients/cli"), { ...stats(), lastAppointmentId: "a1" }));
  });

  test("con la penalización vencida vuelve a pedir citas (NS-3: con sus faltas necesita aprobación)", async () => {
    await world({ noShows: 3, penaltyUntil: ago(1) });
    await assertFails(book("cli"));
    await assertSucceeds(book("cli", null, "PENDING"));
  });
});

describe("F7-3 al penalizar se cancelan sus citas futuras", () => {
  async function futureWithOtherBarber() {
    await seed("tenants/ana/appointments/f1", {
      clientUid: "cli", clientName: "Cli", barberId: "b2", barberName: "P", serviceId: "s1", serviceName: "Corte", priceCents: 15000,
      date: FUTURE, startMinute: 600, endMinute: 605, startsAt: inDays(5), status: "BOOKED", slotKeys: ["600"], dayId: `b2_${FUTURE}`, createdAt: new Date(),
    });
    await seed(`tenants/ana/days/b2_${FUTURE}`, { booked: { 600: "f1" }, lastOp: "f1", updatedAt: new Date() });
  }
  function cancelAs(uid) {
    const d = db(uid);
    const b = writeBatch(d);
    b.update(doc(d, "tenants/ana/appointments/f1"), { status: "CANCELLED", updatedAt: serverTimestamp() });
    b.update(doc(d, `tenants/ana/days/b2_${FUTURE}`), { "booked.600": deleteField(), lastOp: "f1", updatedAt: serverTimestamp() });
    return b.commit();
  }
  const activeOf = (uid) => getDocs(query(collection(db(uid), "tenants/ana/appointments"), where("clientUid", "==", "cli"), where("status", "==", "BOOKED")));

  test("un barbero ve y cancela las citas futuras de un cliente penalizado aunque sean con otro barbero", async () => {
    await world({ noShows: 3, penaltyUntil: inDays(14) });
    await futureWithOtherBarber();
    await assertSucceeds(activeOf("luis"));
    await assertSucceeds(cancelAs("luis"));
  });

  test("si el cliente no está penalizado, no", async () => {
    await world({ noShows: 1 });
    await futureWithOtherBarber();
    await assertFails(activeOf("luis"));
    await assertFails(cancelAs("luis"));
  });
});

describe("F7-2-b deshacer el no-show devuelve las citas que canceló la penalización", () => {
  async function future(status, extra = {}) {
    await seed("tenants/ana/appointments/f1", {
      clientUid: "cli", clientName: "Cli", barberId: "b2", barberName: "P", serviceId: "s1", serviceName: "Corte", priceCents: 15000,
      date: FUTURE, startMinute: 600, endMinute: 605, startsAt: inDays(5), status, slotKeys: ["600"], dayId: `b2_${FUTURE}`, createdAt: new Date(), ...extra,
    });
  }
  async function noShowA1(status = "NO_SHOW") {
    await seed("tenants/ana/appointments/a1", {
      clientUid: "cli", clientName: "Cli", barberId: "b1", barberName: "L", serviceId: "s1", serviceName: "Corte", priceCents: 15000,
      date: "2026-11-16", startMinute: 600, endMinute: 630, startsAt: ago(60), status, slotKeys: ["600"], dayId: "b1_2026-11-16", createdAt: new Date(), updatedAt: ago(1),
    });
  }
  function cancelForPenalty(uid, penaltyOf) {
    const d = db(uid);
    const b = writeBatch(d);
    b.update(doc(d, "tenants/ana/appointments/f1"), { status: "CANCELLED", penaltyOf, updatedAt: serverTimestamp() });
    b.update(doc(d, `tenants/ana/days/b2_${FUTURE}`), { "booked.600": deleteField(), lastOp: "f1", updatedAt: serverTimestamp() });
    return b.commit();
  }
  function restore(uid) {
    const d = db(uid);
    const b = writeBatch(d);
    b.update(doc(d, "tenants/ana/appointments/f1"), { status: "BOOKED", penaltyOf: deleteField(), updatedAt: serverTimestamp() });
    b.update(doc(d, `tenants/ana/days/b2_${FUTURE}`), { "booked.600": "f1", lastOp: "f1", updatedAt: serverTimestamp() });
    return b.commit();
  }

  test("al penalizar, la cita cancelada queda anotada con el no-show que la canceló", async () => {
    await world({ noShows: 3, penaltyUntil: inDays(14) });
    await noShowA1();
    await future("BOOKED");
    await seed(`tenants/ana/days/b2_${FUTURE}`, { booked: { 600: "f1" }, lastOp: "f1", updatedAt: new Date() });
    await assertSucceeds(cancelForPenalty("luis", "a1"));
  });

  test("no se puede anotar con una cita que no es un no-show", async () => {
    await world({ noShows: 3, penaltyUntil: inDays(14) });
    await noShowA1("BOOKED");
    await future("BOOKED");
    await seed(`tenants/ana/days/b2_${FUTURE}`, { booked: { 600: "f1" }, lastOp: "f1", updatedAt: new Date() });
    await assertFails(cancelForPenalty("luis", "a1"));
  });

  async function cancelled({ a1 = "BOOKED", taken = false, penaltyOf = "a1", cancelledAgo = 5 } = {}) {
    await world({ noShows: 2 });
    await noShowA1(a1);
    await future("CANCELLED", { ...(penaltyOf ? { penaltyOf } : {}), updatedAt: ago(cancelledAgo) });
    await seed(`tenants/ana/days/b2_${FUTURE}`, { booked: taken ? { 600: "otra" } : {}, lastOp: "x", updatedAt: new Date() });
  }

  test("el dueño la devuelve después de deshacer el no-show", async () => {
    await cancelled();
    await assertSucceeds(restore("ana"));
  });
  test("no si el no-show sigue marcado", async () => {
    await cancelled({ a1: "NO_SHOW" });
    await assertFails(restore("ana"));
  });
  test("no si otro ya tomó el horario", async () => {
    await cancelled({ taken: true });
    await assertFails(restore("ana"));
  });
  test("no una cita cancelada por otra razón", async () => {
    await cancelled({ penaltyOf: null });
    await assertFails(restore("ana"));
  });
  test("no después de 30 min de cancelada", async () => {
    await cancelled({ cancelledAgo: 40 });
    await assertFails(restore("ana"));
  });
  test("un barbero no (deshacer es del dueño)", async () => {
    await cancelled();
    await assertFails(restore("luis"));
  });
});

describe("N1-c el dueño une las visitas sin app a la ficha del cliente registrado", () => {
  async function walkIn(status = "COMPLETED", clientUid = null) {
    await seed("tenants/ana/appointments/w1", {
      clientUid, clientName: "Pedro", clientPhone: "5512345678", barberId: "b1", barberName: "L", serviceId: "s1", serviceName: "Corte",
      priceCents: 15000, date: "2026-11-10", startMinute: 600, endMinute: 630, startsAt: ago(60 * 24 * 7), status, slotKeys: ["600"],
      dayId: "b1_2026-11-10", createdAt: new Date(), updatedAt: ago(60 * 24 * 7),
    });
  }
  function link(uid, data = stats({ completed: 1 })) {
    const d = db(uid);
    const b = writeBatch(d);
    b.update(doc(d, "tenants/ana/appointments/w1"), { clientUid: "cli", updatedAt: serverTimestamp() });
    b.set(doc(d, "tenants/ana/clients/cli"), { ...data, lastAppointmentId: "w1" });
    return b.commit();
  }

  test("el dueño une una visita atendida y suma 1", async () => {
    await world({ completed: 0 });
    await walkIn();
    await assertSucceeds(link("ana"));
  });
  test("el dueño busca las visitas sin app por teléfono", async () => {
    await world({ completed: 0 });
    await walkIn();
    await assertSucceeds(getDocs(query(collection(db("ana"), "tenants/ana/appointments"),
      where("clientUid", "==", null), where("status", "==", "COMPLETED"), where("clientPhone", "in", ["5512345678"]))));
  });
  test("no suma más de 1", async () => {
    await world({ completed: 0 });
    await walkIn();
    await assertFails(link("ana", stats({ completed: 2 })));
  });
  test("no sin sumar la visita a la ficha", async () => {
    await world({ completed: 0 });
    await walkIn();
    const d = db("ana");
    await assertFails(updateDoc(doc(d, "tenants/ana/appointments/w1"), { clientUid: "cli", updatedAt: serverTimestamp() }));
  });
  test("no una cita que ya tiene cliente", async () => {
    await world({ completed: 0 });
    await walkIn("COMPLETED", "otro");
    await assertFails(link("ana"));
  });
  test("no una cita que no fue atendida", async () => {
    await world({ completed: 0 });
    await walkIn("NO_SHOW");
    await assertFails(link("ana"));
  });
  test("un barbero no", async () => {
    await world({ completed: 0 });
    await walkIn();
    await assertFails(link("luis"));
  });
  test("no a un cliente sin ficha (que nunca reservó)", async () => {
    await world();
    await walkIn();
    await assertFails(link("ana"));
  });
});

describe("F7-5 buscar clientes por nombre (nameKey)", () => {
  test("la ficha guarda su clave de búsqueda al marcar la cita", async () => {
    await world();
    await assertSucceeds(mark("luis", "a1", "COMPLETED", stats({ completed: 1, name: "José Pérez", nameKey: "jose perez" })));
  });

  test("la clave es texto corto", async () => {
    await world();
    await assertFails(mark("luis", "a1", "COMPLETED", stats({ completed: 1, nameKey: 7 })));
    await assertFails(mark("luis", "a1", "COMPLETED", stats({ completed: 1, nameKey: "x".repeat(81) })));
  });

  const byPrefix = (uid, p) => getDocs(query(collection(db(uid), "tenants/ana/clients"), orderBy("nameKey"), startAt(p), endAt(p + "\uf8ff"), limit(20)));

  test("el dueño busca por el principio del nombre; nadie más", async () => {
    await world({ name: "José Pérez", nameKey: "jose perez" });
    const r = await assertSucceeds(byPrefix("ana", "jos"));
    if (r.size !== 1) throw new Error(`esperaba 1, llegaron ${r.size}`);
    await assertFails(byPrefix("luis", "jos"));
    await assertFails(byPrefix("cli", "jos"));
  });
  // F7-5-c: las fichas de antes no tienen clave; el dueño se la pone sin tocar nada más (ni updatedAt: no cambia el orden).
  const addKey = (uid, data) => updateDoc(doc(db(uid), "tenants/ana/clients/cli"), data);

  test("el dueño pone la clave a una ficha vieja, sin tocar nada más", async () => {
    await world({ name: "José Pérez", completed: 3 });
    await assertSucceeds(addKey("ana", { nameKey: "jose perez" }));
  });

  test("nadie más la pone, ni se cuela otro cambio, ni se pisa una clave que ya existe", async () => {
    await world({ name: "José Pérez", completed: 3 });
    await assertFails(addKey("luis", { nameKey: "jose perez" }));
    await assertFails(addKey("cli", { nameKey: "jose perez" }));
    await assertFails(addKey("ana", { nameKey: "jose perez", completed: 9 }));
    await assertFails(addKey("ana", { nameKey: 7 }));
    await env.clearFirestore();
    await world({ name: "José Pérez", nameKey: "jose perez" });
    await assertFails(addKey("ana", { nameKey: "otro" }));
  });

  test("el dueño cuenta cuántas fichas no tienen clave (2 conteos); nadie más", async () => {
    await world({ name: "José Pérez" });
    await seed("tenants/ana/clients/c2", { name: "Ana", nameKey: "ana", completed: 0, noShows: 0, rewardsUsed: 0, penaltyUntil: null, lastAppointmentId: "x", updatedAt: new Date() });
    const clients = (uid) => collection(db(uid), "tenants/ana/clients");
    const all = (await assertSucceeds(getCountFromServer(clients("ana")))).data().count;
    const keyed = (await assertSucceeds(getCountFromServer(query(clients("ana"), orderBy("nameKey"))))).data().count;
    if (all !== 2 || keyed !== 1) throw new Error(`esperaba 2 y 1, llegaron ${all} y ${keyed}`);
    await assertFails(getCountFromServer(clients("luis")));
  });
});
