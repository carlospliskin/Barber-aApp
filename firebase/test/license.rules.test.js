// Bloque 10: licencias (modelo de la farmacia). La prueba de 15 días la crea el dueño; solo el CEO (vendors/) la cambia.
// Al vencer no se crean citas nuevas; lo ya agendado se atiende o se cancela.
import { readFileSync } from "node:fs";
import { after, before, beforeEach, describe, test } from "node:test";
import { assertFails, assertSucceeds, initializeTestEnvironment } from "@firebase/rules-unit-testing";
import { addDoc, collection, collectionGroup, doc, getDoc, getDocs, query, serverTimestamp, setDoc, updateDoc, where, writeBatch } from "firebase/firestore";
import { ACTIVE_LIFETIME, DAY, EXPIRED_TRIAL, TERMS, TRIAL } from "./licenses.js";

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
const seed = (path, data) => env.withSecurityRulesDisabled((ctx) => setDoc(doc(ctx.firestore(), path), data));
const profile = (extra = {}) => ({ displayName: "X", email: "x@mail.com", phone: null, staffTenantId: null, staffRole: null, createdAt: new Date(), ...extra });
const newTenant = (license) => ({ name: "Gold", ownerUid: "ana", timezone: "America/Mexico_City", createdAt: serverTimestamp(), license, acceptedTerms: TERMS() });

async function world(license = TRIAL()) {
  await seed("users/ana", profile({ staffTenantId: "ana", staffRole: "OWNER" }));
  await seed("users/eva", profile());
  await seed("users/ceo", profile());
  await seed("vendors/ceo", { name: "Carlos" });
  await seed("tenants/ana", { name: "Gold", ownerUid: "ana", timezone: "America/Mexico_City", createdAt: new Date(), license });
}

// Una cita del cliente eva dentro de 2 días a las 10:00, con su bloque del día (mismo batch que la app).
function book(uid, id = "c1", extra = {}) {
  const d = db(uid);
  const startsAt = new Date(Date.now() + 2 * DAY);
  const date = startsAt.toISOString().slice(0, 10);
  const local = new Date(`${date}T00:00:00Z`);
  const startMinute = 600;
  const starts = new Date(local.getTime() + startMinute * 60_000);
  const b = writeBatch(d);
  b.set(doc(d, `tenants/ana/appointments/${id}`), {
    clientUid: uid, clientName: "Eva", barberId: "b1", barberName: "Luis", serviceId: "s1", serviceName: "Corte",
    priceCents: 10000, date, startMinute, endMinute: 630, startsAt: starts, status: "BOOKED",
    slotKeys: ["600", "605", "610", "615", "620", "625"], dayId: `b1_${date}`, createdAt: serverTimestamp(), ...extra,
  });
  b.set(doc(d, `tenants/ana/days/b1_${date}`), {
    booked: { 600: id, 605: id, 610: id, 615: id, 620: id, 625: id }, lastOp: id, updatedAt: serverTimestamp(),
  });
  return b.commit();
}

describe("LIC-4 barbería sin licencia (de antes del bloque 10)", () => {
  test("el CEO le pone licencia y con eso vuelve a recibir reservas", async () => {
    await seed("users/ana", profile({ staffTenantId: "ana", staffRole: "OWNER" }));
    await seed("users/ceo", profile());
    await seed("vendors/ceo", { name: "Carlos" });
    await seed("tenants/ana", { name: "Gold", ownerUid: "ana", timezone: "America/Mexico_City", createdAt: new Date() });
    await assertSucceeds(updateDoc(doc(db("ceo"), "tenants/ana"), { license: ACTIVE_LIFETIME("BASIC") }));
  });
});

describe("Bloque 10: la prueba de 15 días al registrarse", () => {
  test("el dueño crea su barbería con la prueba de 15 días", async () => {
    await seed("users/ana", profile({ staffTenantId: "ana", staffRole: "OWNER" }));
    await assertSucceeds(setDoc(doc(db("ana"), "tenants/ana"), newTenant(TRIAL())));
  });

  test("sin licencia no se crea", async () => {
    await seed("users/ana", profile({ staffTenantId: "ana", staffRole: "OWNER" }));
    const { license, ...sinLicencia } = newTenant(TRIAL());
    await assertFails(setDoc(doc(db("ana"), "tenants/ana"), sinLicencia));
  });

  // TERMS-1: prueba de que el dueño aceptó términos y aviso de privacidad (la hora la pone el servidor).
  test("TERMS-1 sin aceptar términos no se crea", async () => {
    await seed("users/ana", profile({ staffTenantId: "ana", staffRole: "OWNER" }));
    const { acceptedTerms, ...sinTerminos } = newTenant(TRIAL());
    await assertFails(setDoc(doc(db("ana"), "tenants/ana"), sinTerminos));
  });

  test("TERMS-1 la hora la pone el servidor y la versión es un texto corto, sin campos extra", async () => {
    await seed("users/ana", profile({ staffTenantId: "ana", staffRole: "OWNER" }));
    const t = doc(db("ana"), "tenants/ana");
    await assertFails(setDoc(t, { ...newTenant(TRIAL()), acceptedTerms: TERMS({ at: new Date() }) }));
    await assertFails(setDoc(t, { ...newTenant(TRIAL()), acceptedTerms: TERMS({ version: "" }) }));
    await assertFails(setDoc(t, { ...newTenant(TRIAL()), acceptedTerms: TERMS({ version: "x".repeat(21) }) }));
    await assertFails(setDoc(t, { ...newTenant(TRIAL()), acceptedTerms: TERMS({ ip: "1.2.3.4" }) }));
    await assertFails(setDoc(t, { ...newTenant(TRIAL()), acceptedTerms: true }));
  });

  test("TERMS-1 el dueño no cambia su aceptación, pero sí lo demás de su barbería", async () => {
    await seed("users/ana", profile({ staffTenantId: "ana", staffRole: "OWNER" }));
    await seed("tenants/ana", { ...newTenant(TRIAL()), createdAt: new Date(), acceptedTerms: { version: "2026-12-14", at: new Date() } });
    await assertFails(updateDoc(doc(db("ana"), "tenants/ana"), { acceptedTerms: { version: "2027-01-01", at: serverTimestamp() } }));
    await assertSucceeds(updateDoc(doc(db("ana"), "tenants/ana"), { name: "Gold 2" }));
  });

  test("el dueño no puede darse más de 15 días, ni un plan pagado, ni más barberos", async () => {
    await seed("users/ana", profile({ staffTenantId: "ana", staffRole: "OWNER" }));
    const t = doc(db("ana"), "tenants/ana");
    await assertFails(setDoc(t, newTenant(TRIAL({ expiresAt: new Date(Date.now() + 17 * DAY) }))));
    await assertFails(setDoc(t, newTenant(ACTIVE_LIFETIME("PRO"))));
    await assertFails(setDoc(t, newTenant(TRIAL({ maxBarbers: 9 }))));
    await assertFails(setDoc(t, newTenant(TRIAL({ status: "ACTIVE" }))));
    await assertFails(setDoc(t, newTenant({ ...TRIAL(), extra: 1 })));
  });

  test("el dueño no cambia su licencia", async () => {
    await world();
    await assertFails(updateDoc(doc(db("ana"), "tenants/ana"), { license: ACTIVE_LIFETIME("PRO") }));
    await assertFails(updateDoc(doc(db("ana"), "tenants/ana"), { "license.expiresAt": new Date(Date.now() + 300 * DAY) }));
  });
});

describe("Bloque 10: reservas según la licencia", () => {
  test("con la prueba vigente el cliente reserva", async () => {
    await world(TRIAL());
    await assertSucceeds(book("eva"));
  });

  test("de por vida reserva", async () => {
    await world(ACTIVE_LIFETIME("BASIC"));
    await assertSucceeds(book("eva"));
  });

  test("con la prueba vencida no se reserva", async () => {
    await world(EXPIRED_TRIAL());
    await assertFails(book("eva"));
  });

  test("PLN-4: un plan pagado vencido hace 1 día sigue recibiendo reservas (3 días de gracia)", async () => {
    await world({ status: "ACTIVE", plan: "PRO", maxBarbers: 5, expiresAt: new Date(Date.now() - 1 * DAY) });
    await assertSucceeds(book("eva"));
  });

  test("PLN-4: pasada la gracia (vencido hace 4 días) ya no se reserva", async () => {
    await world({ status: "ACTIVE", plan: "PRO", maxBarbers: 5, expiresAt: new Date(Date.now() - 4 * DAY) });
    await assertFails(book("eva"));
  });

  test("PLN-4: la prueba no tiene gracia (vencida hace 1 hora)", async () => {
    await world(TRIAL({ expiresAt: new Date(Date.now() - 3_600_000) }));
    await assertFails(book("eva"));
  });

  test("suspendida no se reserva", async () => {
    await world({ ...ACTIVE_LIFETIME("PRO"), status: "REVOKED" });
    await assertFails(book("eva"));
  });

  test("una barbería sin licencia (anterior) no recibe reservas", async () => {
    await seed("users/eva", profile());
    await seed("tenants/ana", { name: "Gold", ownerUid: "ana", timezone: "America/Mexico_City", createdAt: new Date() });
    await assertFails(book("eva"));
  });
});

describe("Bloque 11: el CEO (vendors/)", () => {
  test("el CEO lista las barberías; nadie más", async () => {
    await world();
    await assertSucceeds(getDocs(collection(db("ceo"), "tenants")));
    await assertFails(getDocs(collection(db("ana"), "tenants")));
    await assertFails(getDocs(collection(db("eva"), "tenants")));
  });

  test("VEN-3: el CEO trae solo las barberías nuevas (creadas después de una fecha); nadie más", async () => {
    await world();
    const since = new Date(Date.now() - 60 * 60_000);
    await assertSucceeds(getDocs(query(collection(db("ceo"), "tenants"), where("createdAt", ">", since))));
    await assertFails(getDocs(query(collection(db("ana"), "tenants"), where("createdAt", ">", since))));
  });

  test("el CEO activa anual o de por vida", async () => {
    await world();
    const t = doc(db("ceo"), "tenants/ana");
    await assertSucceeds(updateDoc(t, { license: { status: "ACTIVE", plan: "BASIC", maxBarbers: 3, expiresAt: new Date(Date.now() + 365 * DAY) } }));
    await assertSucceeds(updateDoc(t, { license: ACTIVE_LIFETIME("PRO") }));
    await assertSucceeds(updateDoc(t, { license: { ...ACTIVE_LIFETIME("PRO"), status: "REVOKED" } }));
  });

  test("PLN-1: plan Equipo (10 barberos) y vigencia de un mes", async () => {
    await world();
    const t = doc(db("ceo"), "tenants/ana");
    await assertSucceeds(updateDoc(t, { license: ACTIVE_LIFETIME("TEAM") }));
    await assertSucceeds(updateDoc(t, { license: { status: "ACTIVE", plan: "TEAM", maxBarbers: 10, expiresAt: new Date(Date.now() + 31 * DAY) } }));
    await assertFails(updateDoc(t, { license: { status: "ACTIVE", plan: "TEAM", maxBarbers: 5, expiresAt: null } }));
    await assertFails(updateDoc(t, { license: { status: "ACTIVE", plan: "PRO", maxBarbers: 10, expiresAt: null } }));
  });

  test("el CEO solo guarda licencias que la app entiende", async () => {
    await world();
    const t = doc(db("ceo"), "tenants/ana");
    await assertFails(updateDoc(t, { license: { status: "ACTIVE", plan: "BASIC", maxBarbers: 5, expiresAt: null } }));
    await assertFails(updateDoc(t, { license: { status: "ACTIVE", plan: "GOLD", maxBarbers: 5, expiresAt: null } }));
    await assertFails(updateDoc(t, { license: { status: "TRIAL", plan: "TRIAL", maxBarbers: 5, expiresAt: null } }));
    await assertFails(updateDoc(t, { license: { status: "ACTIVE", plan: "PRO", maxBarbers: 5 } }));
  });

  test("el CEO no cambia el nombre ni otros datos de la barbería", async () => {
    await world();
    await assertFails(updateDoc(doc(db("ceo"), "tenants/ana"), { name: "Otra" }));
    await assertFails(updateDoc(doc(db("ceo"), "tenants/ana"), { license: ACTIVE_LIFETIME("PRO"), name: "Otra" }));
  });

  test("nadie se hace CEO desde la app", async () => {
    await seed("users/eva", profile());
    await assertFails(setDoc(doc(db("eva"), "vendors/eva"), { name: "Eva" }));
    await seed("vendors/ceo", { name: "Carlos" });
    await assertSucceeds(getDoc(doc(db("ceo"), "vendors/ceo")));
    await assertFails(getDoc(doc(db("eva"), "vendors/ceo")));
  });

  test("historial de la licencia: lo crea el CEO con la hora del servidor; nadie lo cambia", async () => {
    await world();
    const entry = { status: "ACTIVE", plan: "PRO", maxBarbers: 5, expiresAt: null, term: "LIFETIME", note: "Transferencia", by: "ceo", at: serverTimestamp(), amount: 8490 };
    const ref = await assertSucceeds(addDoc(collection(db("ceo"), "tenants/ana/licenseHistory"), entry));
    await assertFails(addDoc(collection(db("ana"), "tenants/ana/licenseHistory"), { ...entry, by: "ana" }));
    await assertFails(addDoc(collection(db("ceo"), "tenants/ana/licenseHistory"), { ...entry, by: "otro" }));
    await assertFails(addDoc(collection(db("ceo"), "tenants/ana/licenseHistory"), { ...entry, amount: -5 }));
    await assertSucceeds(getDoc(doc(db("ana"), `tenants/ana/licenseHistory/${ref.id}`)));
    await assertFails(getDoc(doc(db("eva"), `tenants/ana/licenseHistory/${ref.id}`)));
    await assertFails(updateDoc(doc(db("ceo"), `tenants/ana/licenseHistory/${ref.id}`), { amount: 1 }));
  });

  test("PLN-1: el historial acepta el pago de un mes", async () => {
    await world();
    const entry = { status: "ACTIVE", plan: "TEAM", maxBarbers: 10, expiresAt: new Date(Date.now() + 31 * DAY), term: "MONTH", note: "", by: "ceo", at: serverTimestamp(), amount: 599 };
    await assertSucceeds(addDoc(collection(db("ceo"), "tenants/ana/licenseHistory"), entry));
    await assertFails(addDoc(collection(db("ceo"), "tenants/ana/licenseHistory"), { ...entry, term: "WEEK" }));
  });

  test("el panel lee el historial de todas las barberías en una consulta; solo el CEO", async () => {
    await world();
    await seed("tenants/ana/licenseHistory/h1", { status: "ACTIVE", plan: "PRO", maxBarbers: 5, expiresAt: null, term: "LIFETIME", note: "", by: "ceo", at: new Date(), amount: 3500 });
    const since = new Date(Date.now() - 30 * DAY);
    await assertSucceeds(getDocs(query(collectionGroup(db("ceo"), "licenseHistory"), where("at", ">=", since))));
    await assertFails(getDocs(query(collectionGroup(db("ana"), "licenseHistory"), where("at", ">=", since))));
    await assertFails(getDocs(query(collectionGroup(db("eva"), "licenseHistory"), where("at", ">=", since))));
  });

  test("activar y anotar el pago van juntos (como la app)", async () => {
    await world();
    const d = db("ceo");
    const b = writeBatch(d);
    const license = { status: "ACTIVE", plan: "BASIC", maxBarbers: 3, expiresAt: new Date(Date.now() + 365 * DAY) };
    b.update(doc(d, "tenants/ana"), { license });
    b.set(doc(collection(d, "tenants/ana/licenseHistory")), { ...license, term: "YEAR", note: "OXXO", by: "ceo", at: serverTimestamp(), amount: 1200 });
    await assertSucceeds(b.commit());
  });
});

describe("LIC-3: el contacto del CEO (config/vendor)", () => {
  const contact = { name: "Carlos", whatsapp: "525512345678", updatedAt: serverTimestamp() };

  test("cualquier usuario con sesión lo lee; sin sesión no", async () => {
    await world();
    await seed("config/vendor", { name: "Carlos", whatsapp: "525512345678", updatedAt: new Date() });
    await assertSucceeds(getDoc(doc(db("ana"), "config/vendor")));
    await assertFails(getDoc(doc(env.unauthenticatedContext().firestore(), "config/vendor")));
  });

  test("solo el CEO lo escribe", async () => {
    await world();
    await assertSucceeds(setDoc(doc(db("ceo"), "config/vendor"), contact));
    await assertFails(setDoc(doc(db("ana"), "config/vendor"), contact));
  });

  test("con datos válidos: nombre de 1 a 40 y WhatsApp de 12 a 15 dígitos", async () => {
    await world();
    const d = db("ceo");
    await assertFails(setDoc(doc(d, "config/vendor"), { ...contact, whatsapp: "55-1234" }));
    await assertFails(setDoc(doc(d, "config/vendor"), { ...contact, name: "" }));
    await assertFails(setDoc(doc(d, "config/vendor"), { ...contact, extra: true }));
    await assertFails(setDoc(doc(d, "config/otro"), contact));
  });

  test("nadie lista la colección", async () => {
    await world();
    await assertFails(getDocs(collection(db("ceo"), "config")));
  });

  test("PLN-2: sin datos de pago en la app (política de Google Play): ni banco, ni CLABE, ni precios", async () => {
    await world();
    const d = db("ceo");
    await assertFails(setDoc(doc(d, "config/vendor"), { ...contact, bank: "BBVA" }));
    await assertFails(setDoc(doc(d, "config/vendor"), { ...contact, holder: "Carlos P." }));
    await assertFails(setDoc(doc(d, "config/vendor"), { ...contact, clabe: "012180001234567890" }));
    await assertFails(setDoc(doc(d, "config/vendor"), { ...contact, prices: { BASIC_YEAR: 1990 } }));
  });
});

describe("PROD-1: extras en la cita", () => {
  test("se guardan los extras (lista de hasta 10)", async () => {
    await world(ACTIVE_LIFETIME("PRO"));
    await assertSucceeds(book("eva", "c1", { extras: [{ name: "Cera", priceCents: 18000 }] }));
  });

  test("más de 10 extras o algo que no es lista no pasa", async () => {
    await world(ACTIVE_LIFETIME("PRO"));
    await assertFails(book("eva", "c1", { extras: Array.from({ length: 11 }, () => ({ name: "X", priceCents: 1 })) }));
    await assertFails(book("eva", "c2", { extras: "cera" }));
  });
});

describe("R-14: el estilo del servicio en la cita", () => {
  test("se guarda el estilo elegido (texto de 1 a 24)", async () => {
    await world(ACTIVE_LIFETIME("PRO"));
    await assertSucceeds(book("eva", "c1", { style: "Mid fade" }));
  });

  test("un estilo vacío o muy largo no pasa", async () => {
    await world(ACTIVE_LIFETIME("PRO"));
    await assertFails(book("eva", "c1", { style: "" }));
    await assertFails(book("eva", "c2", { style: "x".repeat(52) }));
  });

  test("CB-1: corte + barba (dos estilos de hasta 24 con « + ») sí cabe", async () => {
    await world(ACTIVE_LIFETIME("PRO"));
    await assertSucceeds(book("eva", "c1", { style: "x".repeat(24) + " + " + "y".repeat(24) }));
  });
});

describe("NOTE-1: nota opcional para el barbero", () => {
  test("se guarda una nota corta", async () => {
    await world(ACTIVE_LIFETIME("PRO"));
    await assertSucceeds(book("eva", "c1", { note: "Voy con prisa · Traigo foto" }));
  });

  test("vacía o de más de 80 no pasa", async () => {
    await world(ACTIVE_LIFETIME("PRO"));
    await assertFails(book("eva", "c1", { note: "" }));
    await assertFails(book("eva", "c2", { note: "x".repeat(81) }));
  });
});

// LIC-1: el límite de barberos activos del plan también en las reglas (Básico 3, Pro y prueba 5).
// Las reglas cuentan los `active == true` de la lista (máx. 20); bajar o quedarse igual siempre se puede.
describe("LIC-1: límite de barberos activos según el plan", () => {
  const barbers = (activos, inactivos = 0) => [
    ...Array.from({ length: activos }, (_, i) => ({ id: `b${i}`, name: `B${i}`, active: true })),
    ...Array.from({ length: inactivos }, (_, i) => ({ id: `x${i}`, name: `X${i}`, active: false })),
  ];
  const catalog = (version, bs) => ({
    version, services: [{ id: "s1", name: "Corte", durationMinutes: 30, priceCents: 15000, active: true }],
    barbers: bs, updatedAt: serverTimestamp(),
  });
  const save = (version, bs) => setDoc(doc(db("ana"), "tenants/ana/catalog/main"), catalog(version, bs));
  const seedCatalog = (version, bs) => seed("tenants/ana/catalog/main", { ...catalog(version, bs), updatedAt: new Date() });

  test("Básico: 3 activos sí, 4 no", async () => {
    await world(ACTIVE_LIFETIME("BASIC"));
    await assertSucceeds(save(1, barbers(3)));
    await seedCatalog(1, barbers(3));
    await assertFails(save(2, barbers(4)));
  });

  test("OWN-1 el dueño que también atiende (el primero, owner) no cuenta: Básico = 3 barberos + el dueño", async () => {
    await world(ACTIVE_LIFETIME("BASIC"));
    const dueno = { id: "yo", name: "Carlos", active: true, owner: true };
    await assertSucceeds(save(1, [dueno, ...barbers(3)]));
    await assertFails(save(1, [dueno, ...barbers(4)]));
  });

  test("OWN-1 la marca de dueño solo vale en el primero (no sirve para colar más barberos)", async () => {
    await world(ACTIVE_LIFETIME("BASIC"));
    const colado = { id: "z", name: "Z", active: true, owner: true };
    await assertFails(save(1, [...barbers(3), colado]));
  });

  test("los inactivos no cuentan", async () => {
    await world(ACTIVE_LIFETIME("BASIC"));
    await assertSucceeds(save(1, barbers(3, 10)));
  });

  test("prueba y Pro: 5 activos sí, 6 no", async () => {
    await world(TRIAL());
    await assertSucceeds(save(1, barbers(5, 2)));
    await assertFails(save(1, barbers(6)));
    await world(ACTIVE_LIFETIME("PRO"));
    await assertFails(save(1, barbers(6)));
  });

  test("PLN-1: Equipo: 10 activos sí, 11 no", async () => {
    await world(ACTIVE_LIFETIME("TEAM"));
    await assertSucceeds(save(1, barbers(10)));
    await assertFails(save(1, barbers(11)));
  });

  test("el orden no importa: un activo al final también cuenta", async () => {
    await world(ACTIVE_LIFETIME("BASIC"));
    await assertFails(save(1, [...barbers(0, 16), ...barbers(4)]));
  });

  test("si el plan bajó, puede guardar sin crecer y desactivar, pero no activar más", async () => {
    await world(ACTIVE_LIFETIME("BASIC"));
    await seedCatalog(3, barbers(5));
    await assertSucceeds(save(4, barbers(5)));
    await seedCatalog(4, barbers(5));
    await assertSucceeds(save(5, barbers(4, 1)));
    await seedCatalog(5, barbers(4, 1));
    await assertFails(save(6, barbers(5)));
  });
});
