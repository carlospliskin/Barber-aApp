// Fase 6: agenda del personal e invitaciones de barbero.
import { readFileSync } from "node:fs";
import { after, before, beforeEach, describe, test } from "node:test";
import { assertFails, assertSucceeds, initializeTestEnvironment } from "@firebase/rules-unit-testing";
import { collection, doc, getDocs, query, serverTimestamp, setDoc, Timestamp, updateDoc, where, writeBatch, deleteField } from "firebase/firestore";

let env;
before(async () => {
  env = await initializeTestEnvironment({
    projectId: "demo-rules", /* A12: proyecto aparte; clearFirestore() no borra los datos de la app */
    firestore: { rules: readFileSync(new URL("../firestore.rules", import.meta.url), "utf8"), host: "127.0.0.1", port: 8085 },
  });
});
after(() => env.cleanup());
beforeEach(() => env.clearFirestore());

const db = (uid) => env.authenticatedContext(uid, { email: `${uid}@mail.com`, email_verified: true }).firestore();
const ago = (min) => Timestamp.fromMillis(Date.now() - min * 60_000);
const inMin = (min) => Timestamp.fromMillis(Date.now() + min * 60_000);

const profile = (extra = {}) => ({ displayName: "X", email: "x@mail.com", phone: null, staffTenantId: null, staffRole: null, createdAt: new Date(), ...extra });

async function seed(path, data) {
  await env.withSecurityRulesDisabled((ctx) => setDoc(doc(ctx.firestore(), path), data));
}

async function world({ startsAt = ago(30), status = "BOOKED" } = {}) {
  await seed("users/ana", profile({ staffTenantId: "ana", staffRole: "OWNER" }));
  await seed("users/luis", profile({ staffTenantId: "ana", staffRole: "BARBER", staffBarberId: "b1", staffInviteCode: "INV234" }));
  await seed("users/pepe", profile({ staffTenantId: "ana", staffRole: "BARBER", staffBarberId: "b2", staffInviteCode: "INV567" }));
  await seed("users/cli", profile());
  const base = { clientUid: "cli", clientName: "C", barberName: "L", serviceId: "s1", serviceName: "Corte", priceCents: 15000,
    date: "2026-11-16", startMinute: 600, endMinute: 630, startsAt, status, slotKeys: ["600", "605"], createdAt: new Date() };
  await seed("tenants/ana/appointments/a1", { ...base, barberId: "b1", dayId: "b1_2026-11-16" });
  await seed("tenants/ana/appointments/a2", { ...base, barberId: "b2", dayId: "b2_2026-11-16" });
  await seed("tenants/ana/days/b1_2026-11-16", { booked: { 600: "a1", 605: "a1" }, lastOp: "a1", updatedAt: new Date() });
}

const agenda = (uid, extra = []) =>
  getDocs(query(collection(db(uid), "tenants/ana/appointments"), where("date", "==", "2026-11-16"), ...extra));

describe("A2 / A3 leer la agenda del día", () => {
  test("el barbero lee su agenda del día", async () => {
    await world();
    await assertSucceeds(agenda("luis", [where("barberId", "==", "b1")]));
  });

  test("el barbero no lee la agenda de otro barbero", async () => {
    await world();
    await assertFails(agenda("luis", [where("barberId", "==", "b2")]));
    await assertFails(agenda("luis"));
  });

  test("el dueño lee la de todos", async () => {
    await world();
    await assertSucceeds(agenda("ana"));
  });

  test("un cliente no lee la agenda", async () => {
    await world();
    await assertFails(agenda("cli"));
  });
});

describe("A4 / A6 completar y no-show", () => {
  // P7: cita + ficha del cliente en el mismo batch (como la app).
  const mark = (uid, id, status) => {
    const d = db(uid);
    const b = writeBatch(d);
    b.update(doc(d, `tenants/ana/appointments/${id}`), { status, updatedAt: serverTimestamp() });
    b.set(doc(d, "tenants/ana/clients/cli"), {
      name: "C", completed: status === "COMPLETED" ? 1 : 0, noShows: status === "NO_SHOW" ? 1 : 0,
      rewardsUsed: 0, penaltyUntil: null, lastAppointmentId: id, updatedAt: serverTimestamp(),
    });
    return b.commit();
  };

  test("P7 marcar sin actualizar la ficha del cliente no se permite", async () => {
    await world();
    await assertFails(updateDoc(doc(db("luis"), "tenants/ana/appointments/a1"), { status: "COMPLETED", updatedAt: serverTimestamp() }));
  });

  test("el barbero marca completada su cita después de la hora de inicio", async () => {
    await world();
    await assertSucceeds(mark("luis", "a1", "COMPLETED"));
  });

  test("el dueño marca no-show", async () => {
    await world();
    await assertSucceeds(mark("ana", "a2", "NO_SHOW"));
  });

  test("A4 no se completa antes de la hora de inicio", async () => {
    await world({ startsAt: inMin(60) });
    await assertFails(mark("luis", "a1", "COMPLETED"));
  });

  test("un barbero no toca las citas de otro", async () => {
    await world();
    await assertFails(mark("luis", "a2", "COMPLETED"));
  });

  test("el cliente no puede marcarse como atendido", async () => {
    await world();
    await assertFails(mark("cli", "a1", "COMPLETED"));
  });

  test("A6 un estado final no cambia", async () => {
    await world();
    await env.withSecurityRulesDisabled((ctx) => updateDoc(doc(ctx.firestore(), "tenants/ana/appointments/a1"), { status: "COMPLETED" }));
    await assertFails(mark("ana", "a1", "NO_SHOW"));
    await assertFails(mark("ana", "a1", "BOOKED"));
  });

  test("A5 el barbero cancela su cita y libera los bloques", async () => {
    await world({ startsAt: inMin(30) });
    const d = db("luis");
    const b = writeBatch(d);
    b.update(doc(d, "tenants/ana/appointments/a1"), { status: "CANCELLED", updatedAt: serverTimestamp() });
    b.update(doc(d, "tenants/ana/days/b1_2026-11-16"), { "booked.600": deleteField(), "booked.605": deleteField(), lastOp: "a1", updatedAt: serverTimestamp() });
    await assertSucceeds(b.commit());
  });
});

describe("A1 / A8 invitaciones de barbero", () => {
  const invite = (extra = {}) => ({ tenantId: "ana", barberId: "b3", barberName: "Toño", createdAt: serverTimestamp(), expiresAt: inMin(60 * 24 * 7 - 5), usedBy: null, ...extra });

  test("el dueño crea una invitación para un barbero de su catálogo", () =>
    assertSucceeds(setDoc(doc(db("ana"), "staffInvites/TON234"), invite())));

  test("nadie más crea invitaciones de esa barbería", () =>
    assertFails(setDoc(doc(db("cli"), "staffInvites/TON234"), invite())));

  test("A11 tolera que el reloj del teléfono vaya unos minutos adelantado", () =>
    assertSucceeds(setDoc(doc(db("ana"), "staffInvites/TON234"), invite({ expiresAt: inMin(60 * 24 * 7 + 3) }))));

  test("la invitación vence en máximo 7 días", () =>
    assertFails(setDoc(doc(db("ana"), "staffInvites/TON234"), invite({ expiresAt: inMin(60 * 24 * 8) }))));

  function redeem(uid, code, barberId = "b3", tenantId = "ana") {
    const d = db(uid);
    const b = writeBatch(d);
    b.update(doc(d, `users/${uid}`), { staffTenantId: tenantId, staffRole: "BARBER", staffBarberId: barberId, staffInviteCode: code });
    b.update(doc(d, `staffInvites/${code}`), { usedBy: uid });
    return b.commit();
  }

  async function seedInvite(extra = {}) {
    await seed("staffInvites/TON234", { tenantId: "ana", barberId: "b3", barberName: "Toño", createdAt: new Date(), expiresAt: inMin(600), usedBy: null, ...extra });
  }

  test("un cliente acepta la invitación y queda como barbero de esa barbería", async () => {
    await seed("users/tono", profile());
    await seedInvite();
    await assertSucceeds(redeem("tono", "TON234"));
  });

  test("A8 no se puede usar dos veces", async () => {
    await seed("users/tono", profile());
    await seed("users/otro", profile());
    await seedInvite({ usedBy: "tono" });
    await assertFails(redeem("otro", "TON234"));
  });

  test("A8 una invitación vencida no sirve", async () => {
    await seed("users/tono", profile());
    await seedInvite({ expiresAt: ago(1) });
    await assertFails(redeem("tono", "TON234"));
  });

  test("A8 quien ya es personal no la puede usar", async () => {
    await seedInvite();
    await world();
    await assertFails(redeem("luis", "TON234"));
  });

  test("no se puede elegir otro barbero u otra barbería que los de la invitación", async () => {
    await seed("users/tono", profile());
    await seedInvite();
    await assertFails(redeem("tono", "TON234", "b1"));
    await assertFails(redeem("tono", "TON234", "b3", "beto"));
  });

  test("nadie se da el rol de barbero sin invitación", async () => {
    await seed("users/tono", profile());
    await assertFails(updateDoc(doc(db("tono"), "users/tono"), { staffTenantId: "ana", staffRole: "BARBER", staffBarberId: "b3", staffInviteCode: "NOEXISTE" }));
  });
});

describe("W4 el personal no esconde un no-show cancelando", () => {
  test("después de la hora de inicio el personal ya no puede cancelar", async () => {
    await world(); // a1 empezó hace 30 min
    const d = db("ana");
    const b = writeBatch(d);
    b.update(doc(d, "tenants/ana/appointments/a1"), { status: "CANCELLED", updatedAt: serverTimestamp() });
    b.update(doc(d, "tenants/ana/days/b1_2026-11-16"), { "booked.600": deleteField(), "booked.605": deleteField(), lastOp: "a1", updatedAt: serverTimestamp() });
    await assertFails(b.commit());
  });
});

describe("PROD-2: el personal agrega productos al cobrar", () => {
  const add = (uid, id, data) => updateDoc(doc(db(uid), `tenants/ana/appointments/${id}`), { ...data, updatedAt: serverTimestamp() });
  const cera = { name: "Cera", priceCents: 18000 };

  test("su barbero y el dueño agregan extras y suben el precio", async () => {
    await world();
    await assertSucceeds(add("luis", "a1", { extras: [cera], priceCents: 33000 }));
    await assertSucceeds(add("ana", "a2", { extras: [cera], priceCents: 33000 }));
  });

  test("otro barbero o el cliente no", async () => {
    await world();
    await assertFails(add("pepe", "a1", { extras: [cera], priceCents: 33000 }));
    await assertFails(add("cli", "a1", { extras: [cera], priceCents: 33000 }));
  });

  test("no baja el precio, no quita extras, no pasa de 10 y no toca otra cosa", async () => {
    await world();
    await assertFails(add("luis", "a1", { extras: [cera], priceCents: 100 }));
    await assertFails(add("luis", "a1", { extras: Array.from({ length: 11 }, () => cera), priceCents: 99000 }));
    await assertFails(add("luis", "a1", { extras: [cera], priceCents: 33000, serviceName: "Otro" }));
    await env.withSecurityRulesDisabled((ctx) =>
      updateDoc(doc(ctx.firestore(), "tenants/ana/appointments/a1"), { extras: [cera, cera] }));
    await assertFails(add("luis", "a1", { extras: [cera], priceCents: 33000 }));
  });

  test("una cita ya cerrada no cambia", async () => {
    await world();
    await env.withSecurityRulesDisabled((ctx) =>
      updateDoc(doc(ctx.firestore(), "tenants/ana/appointments/a1"), { status: "COMPLETED" }));
    await assertFails(add("luis", "a1", { extras: [cera], priceCents: 33000 }));
  });
});

describe("PROD-2-b: el personal quita un extra agregado por error", () => {
  const cera = { name: "Cera", priceCents: 18000 };
  const gel = { name: "Gel", priceCents: 9000 };
  const rm = (uid, gone, extras, priceCents, id = "a1") =>
    updateDoc(doc(db(uid), `tenants/ana/appointments/${id}`), { extras, priceCents, removedExtra: gone, updatedAt: serverTimestamp() });
  // Corte de 15000 + cera + gel + cera = 60000.
  const withExtras = async (status = "BOOKED") => {
    await world();
    await env.withSecurityRulesDisabled((ctx) =>
      updateDoc(doc(ctx.firestore(), "tenants/ana/appointments/a1"), { extras: [cera, gel, cera], priceCents: 60000, status }));
  };

  test("su barbero o el dueño quitan uno (de en medio o repetido) y el precio baja justo eso", async () => {
    await withExtras();
    await assertSucceeds(rm("luis", gel, [cera, cera], 51000));
    await assertSucceeds(rm("ana", cera, [cera], 33000));
    await assertSucceeds(rm("ana", cera, [], 15000));
  });

  test("el precio no baja de más ni de menos", async () => {
    await withExtras();
    await assertFails(rm("luis", gel, [cera, cera], 100));
    await assertFails(rm("luis", gel, [cera, cera], 60000));
    await assertFails(rm("luis", { name: "Gel", priceCents: 50000 }, [cera, cera], 10000)); // no era ese precio
  });

  test("uno a la vez y sin cambiar los demás", async () => {
    await withExtras();
    await assertFails(rm("luis", cera, [gel], 42000)); // quitó dos
    await assertFails(rm("luis", cera, [gel, gel], 42000)); // cambió otro
    await assertFails(rm("luis", { name: "Tinte", priceCents: 0 }, [cera, gel], 60000)); // no estaba
    await assertFails(updateDoc(doc(db("luis"), "tenants/ana/appointments/a1"),
      { extras: [cera, cera], priceCents: 51000, updatedAt: serverTimestamp() })); // sin decir cuál
  });

  test("otro barbero, el cliente o una cita cerrada no", async () => {
    await withExtras();
    await assertFails(rm("pepe", gel, [cera, cera], 51000));
    await assertFails(rm("cli", gel, [cera, cera], 51000));
    await withExtras("COMPLETED");
    await assertFails(rm("luis", gel, [cera, cera], 51000));
  });
});

describe("NS-2: el cliente confirma que va a su cita", () => {
  const confirm = (uid, id = "a1", data = {}) =>
    updateDoc(doc(db(uid), `tenants/ana/appointments/${id}`), { confirmedAt: serverTimestamp(), updatedAt: serverTimestamp(), ...data });

  test("el cliente confirma su cita reservada dentro de las 3 h previas (CONF-1)", async () => {
    await world({ startsAt: inMin(170) });
    await assertSucceeds(confirm("cli"));
  });

  test("ni antes de 3 h, ni ya empezada, ni dos veces", async () => {
    await world({ startsAt: inMin(26 * 60) });
    await assertFails(confirm("cli"));
    await world({ startsAt: inMin(190) }); // CONF-1: antes se podía desde 24 h
    await assertFails(confirm("cli"));
    await world({ startsAt: ago(5) });
    await assertFails(confirm("cli"));
    await world({ startsAt: inMin(170) });
    await assertSucceeds(confirm("cli"));
    await assertFails(confirm("cli"));
  });

  test("solo el dueño de la cita, con la hora del servidor y sin tocar otra cosa", async () => {
    await world({ startsAt: inMin(170) });
    await assertFails(confirm("luis"));
    await assertFails(confirm("ana"));
    await assertFails(confirm("cli", "a1", { confirmedAt: inMin(0) }));
    await assertFails(confirm("cli", "a1", { priceCents: 1 }));
  });

  test("no se confirma una cita cancelada", async () => {
    await world({ startsAt: inMin(170) });
    await env.withSecurityRulesDisabled((ctx) => updateDoc(doc(ctx.firestore(), "tenants/ana/appointments/a1"), { status: "CANCELLED" }));
    await assertFails(confirm("cli"));
  });
});

describe("LATE-1: «Llego 10 / 20 min tarde»", () => {
  const late = (uid, minutes = 10, extra = {}) =>
    updateDoc(doc(db(uid), "tenants/ana/appointments/a1"), {
      late: { at: serverTimestamp(), minutes, ...extra }, updatedAt: serverTimestamp()
    });

  test("el cliente avisa 10 y luego 20 min, cerca de la hora", async () => {
    await world({ startsAt: inMin(30) });
    await assertSucceeds(late("cli", 10));
    await assertSucceeds(late("cli", 20));
    await assertFails(late("cli", 10)); // no se baja
    await assertFails(late("cli", 20)); // ni se repite
  });

  test("solo 10 o 20, solo el cliente, en su ventana y sin otros campos", async () => {
    await world({ startsAt: inMin(30) });
    await assertFails(late("cli", 15));
    await assertFails(late("luis", 10));
    await assertFails(late("cli", 10, { lat: 19.4 }));
    await world({ startsAt: inMin(120) });
    await assertFails(late("cli", 10));
    await world({ startsAt: ago(20) });
    await assertFails(late("cli", 10));
  });
});

describe("RATE-1: el cliente califica su cita atendida", () => {
  const rate = (uid, stars = 5, extra = {}, id = "a1") =>
    updateDoc(doc(db(uid), `tenants/ana/appointments/${id}`), {
      rating: { stars, at: serverTimestamp(), ...extra }, updatedAt: serverTimestamp()
    });

  test("una vez, de 1 a 5 estrellas, solo el cliente y solo si se atendió", async () => {
    await world({ startsAt: ago(60), status: "COMPLETED" });
    await assertFails(rate("cli", 0));
    await assertFails(rate("cli", 6));
    await assertFails(rate("cli", 4.5));
    await assertFails(rate("luis", 5)); // el barbero no se califica solo
    await assertFails(rate("cli", 5, { comment: "x" }));
    await assertSucceeds(rate("cli", 4));
    await assertFails(rate("cli", 5)); // ni se cambia
  });

  test("ni reservada, ni no-show, ni pasados 7 días", async () => {
    await world({ startsAt: ago(60) });
    await assertFails(rate("cli"));
    await world({ startsAt: ago(60), status: "NO_SHOW" });
    await assertFails(rate("cli"));
    await world({ startsAt: ago(8 * 24 * 60), status: "COMPLETED" });
    await assertFails(rate("cli"));
  });
});

describe("NS-4: «Voy en camino» (solo distancia y minutos, nunca coordenadas)", () => {
  const go = (uid, onTheWay = {}, id = "a1") =>
    updateDoc(doc(db(uid), `tenants/ana/appointments/${id}`), {
      onTheWay: { at: serverTimestamp(), etaMinutes: 12, distanceKm: 3.4, ...onTheWay }, updatedAt: serverTimestamp(),
    });

  test("el cliente avisa en la hora y media previa (o hasta 15 min tarde)", async () => {
    await world({ startsAt: inMin(60) });
    await assertSucceeds(go("cli"));
    await world({ startsAt: ago(10) });
    await assertSucceeds(go("cli"));
  });

  test("ni muy temprano, ni muy tarde, ni dos veces, ni otro", async () => {
    await world({ startsAt: inMin(120) });
    await assertFails(go("cli"));
    await world({ startsAt: ago(20) });
    await assertFails(go("cli"));
    await world({ startsAt: inMin(30) });
    await assertFails(go("luis"));
    await assertSucceeds(go("cli"));
    await assertFails(go("cli"));
  });

  test("ETA-1: sin GPS, solo los minutos que eligió (sin distancia)", async () => {
    await world({ startsAt: inMin(30) });
    await assertSucceeds(updateDoc(doc(db("cli"), "tenants/ana/appointments/a1"), {
      onTheWay: { at: serverTimestamp(), etaMinutes: 15 }, updatedAt: serverTimestamp(),
    }));
  });

  test("no se guardan coordenadas ni datos raros", async () => {
    await world({ startsAt: inMin(30) });
    await assertFails(go("cli", { lat: 19.4, lng: -99.1 }));
    await assertFails(go("cli", { etaMinutes: 9999 }));
    await assertFails(go("cli", { distanceKm: -1 }));
    await assertFails(go("cli", { at: inMin(0) }));
  });
});
