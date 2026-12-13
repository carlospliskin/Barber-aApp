#!/usr/bin/env node
// Q2: siembra el Emulator Suite para las pruebas de punta a punta (Maestro).
//
// Borra TODO lo del proyecto demo-barberia en los emuladores y crea:
//   (las tres cuentas entran con la misma contraseña: la constante PASSWORD de abajo; solo existen en el emulador)
//   - dueño   dueno@e2e.test   (correo verificado) con la barbería "E2E Barber" en prueba de 15 días
//   - cliente cliente@e2e.test (correo verificado), todavía sin unirse a la barbería, con una cita de HOY que
//     empezó hace 10 minutos (para cobrarla en 02_dueno_cobra)
//   - barbero barbero@e2e.test (correo verificado), todavía sin invitación
//   - Ana también es la proveedora (vendors/{uid}): VEN-1, el panel desde los Ajustes del cliente
//   - catálogo: servicio "Corte E2E" (30 min, $150), producto "Cera E2E" ($120), barbero "Luis E2E" que trabaja todo el día, todos los días
//   - código para unirse: ABC234
//   - F7-10: «Leo E2E», cliente con 10 visitas atendidas y su premio sin canjear (para 12_dueno_premio)
// La contraseña de las cuentas está en e2e/config.yaml (solo existe en el emulador).
//
// Uso: node e2e/seed.mjs   (con `cd firebase && npm run emulators` encendido)
// Usa la API REST de los emuladores con `Bearer owner`: se salta las reglas (solo en el emulador).

const PROJECT = "demo-barberia";
const AUTH = process.env.AUTH_EMULATOR ?? "http://127.0.0.1:9199";
const FIRESTORE = process.env.FIRESTORE_EMULATOR ?? "http://127.0.0.1:8085";
const PASSWORD = "Prueba123!";
const SHARE_CODE = "ABC234";
const DAY_MS = 24 * 60 * 60 * 1000;
const ADMIN = { Authorization: "Bearer owner", "Content-Type": "application/json" };

async function call(url, init = {}) {
  const res = await fetch(url, init);
  if (!res.ok) throw new Error(`${init.method ?? "GET"} ${url} → ${res.status} ${await res.text()}`);
  return res.status === 204 ? null : res.json();
}

async function reset() {
  await call(`${AUTH}/emulator/v1/projects/${PROJECT}/accounts`, { method: "DELETE" });
  await call(`${FIRESTORE}/emulator/v1/projects/${PROJECT}/databases/(default)/documents`, { method: "DELETE" });
}

async function user(email, displayName) {
  const { localId } = await call(`${AUTH}/identitytoolkit.googleapis.com/v1/accounts:signUp?key=demo-api-key`, {
    method: "POST",
    headers: { "Content-Type": "application/json" },
    body: JSON.stringify({ email, password: PASSWORD, displayName }),
  });
  await call(`${AUTH}/identitytoolkit.googleapis.com/v1/projects/${PROJECT}/accounts:update`, {
    method: "POST",
    headers: ADMIN,
    body: JSON.stringify({ localId, emailVerified: true }),
  });
  return localId;
}

/** JS → Value de la API REST de Firestore. */
function value(v) {
  if (v === null || v === undefined) return { nullValue: null };
  if (v instanceof Date) return { timestampValue: v.toISOString() };
  if (typeof v === "boolean") return { booleanValue: v };
  if (typeof v === "number") return Number.isInteger(v) ? { integerValue: String(v) } : { doubleValue: v };
  if (typeof v === "string") return { stringValue: v };
  if (Array.isArray(v)) return { arrayValue: { values: v.map(value) } };
  return { mapValue: { fields: Object.fromEntries(Object.entries(v).map(([k, x]) => [k, value(x)])) } };
}

async function set(path, data) {
  await call(`${FIRESTORE}/v1/projects/${PROJECT}/databases/(default)/documents/${path}`, {
    method: "PATCH",
    headers: ADMIN,
    body: JSON.stringify({ fields: value(data).mapValue.fields }),
  });
}

const allDay = Object.fromEntries(
  ["MONDAY", "TUESDAY", "WEDNESDAY", "THURSDAY", "FRIDAY", "SATURDAY", "SUNDAY"].map((d) => [d, [{ start: 0, end: 1440 }]]),
);

await reset();
const now = new Date();
const owner = await user("dueno@e2e.test", "Dueño E2E");
const client = await user("cliente@e2e.test", "Ana E2E");
const barber = await user("barbero@e2e.test", "Beto E2E");

await set(`users/${owner}`, { displayName: "Dueño E2E", email: "dueno@e2e.test", phone: null, staffTenantId: owner, staffRole: "OWNER", createdAt: now });
await set(`users/${client}`, { displayName: "Ana E2E", email: "cliente@e2e.test", phone: null, staffTenantId: null, staffRole: null, createdAt: now });
await set(`vendors/${client}`, { createdAt: now }); // VEN-1
await set(`users/${barber}`, { displayName: "Beto E2E", email: "barbero@e2e.test", phone: null, staffTenantId: null, staffRole: null, createdAt: now });
await set(`tenants/${owner}`, {
  name: "E2E Barber",
  ownerUid: owner,
  timezone: "America/Mexico_City",
  createdAt: now,
  shareCode: SHARE_CODE,
  location: { address: "Av. Juárez 10, Centro, CDMX" }, // OWN-2: se ve bajo el nombre en el inicio
  license: { status: "TRIAL", plan: "TRIAL", maxBarbers: 5, expiresAt: new Date(now.getTime() + 15 * DAY_MS - 60_000) },
});
await set(`tenants/${owner}/catalog/main`, {
  version: 1,
  services: [
    { id: "s1", name: "Corte E2E", durationMinutes: 30, priceCents: 15000, active: true, styles: [] },
    // SRV-2: segundo servicio para la cita de dos (13_cliente_dos_servicios)
    { id: "s2", name: "Barba E2E", durationMinutes: 30, priceCents: 10000, active: true, styles: [] },
  ],
  // PRD-2-d: un producto (extra de 0 min) para vender en mostrador
  extras: [{ id: "x1", name: "Cera E2E", priceCents: 12000, minutes: 0, occupiesBarber: false, active: true }],
  barbers: [{ id: "b1", name: "Luis E2E", active: true, schedule: allDay, timeOff: [] }],
});
await set(`shareCodes/${SHARE_CODE}`, { tenantId: owner, createdAt: now });

// Cita de Ana que empezó hace 10 minutos (hora de la Ciudad de México, UTC-6), en bloques de 5 min.
// Q2-d: entre las 00:00 y las 00:15 empieza a las 00:00 (ya empezó, así que se puede cobrar igual).
const mx = new Date(now.getTime() - 6 * 3600 * 1000);
const date = mx.toISOString().slice(0, 10);
const nowMinute = mx.getUTCHours() * 60 + mx.getUTCMinutes();
const start = Math.max(0, nowMinute - 10 - (nowMinute % 5));
{
  const startsAt = new Date(Date.UTC(mx.getUTCFullYear(), mx.getUTCMonth(), mx.getUTCDate()) + (start + 360) * 60_000);
  const slotKeys = Array.from({ length: 6 }, (_, i) => String(start + i * 5));
  await set(`tenants/${owner}/appointments/hoy1`, {
    clientUid: client, clientName: "Ana E2E", barberId: "b1", barberName: "Luis E2E", serviceId: "s1",
    serviceName: "Corte E2E", priceCents: 15000, date, startMinute: start, endMinute: start + 30, startsAt,
    status: "BOOKED", slotKeys, dayId: `b1_${date}`, createdAt: now,
  });
  await set(`tenants/${owner}/clients/${client}`, {
    name: "Ana E2E", nameKey: "ana e2e", completed: 0, noShows: 0, rewardsUsed: 0, penaltyUntil: null,
    lastAppointmentId: "hoy1", updatedAt: now,
  });
}

// F7-10: un cliente fiel (sin cuenta en el emulador: solo su ficha) con la meta de 10 visitas cumplida.
await set(`tenants/${owner}/clients/leo-e2e`, {
  name: "Leo E2E", nameKey: "leo e2e", completed: 10, noShows: 0, rewardsUsed: 0, penaltyUntil: null, updatedAt: now,
});

// REF-1-c: Max ya trajo 2 amigos; Eva (la tercera) ya fue a su primera cita y espera que el dueño lo confirme.
await set(`tenants/${owner}/clients/max-e2e`, {
  name: "Max E2E", nameKey: "max e2e", completed: 1, noShows: 0, rewardsUsed: 0, penaltyUntil: null, referred: 2, lastAppointmentId: "max1", updatedAt: now,
});
await set(`tenants/${owner}/clients/eva-e2e`, {
  name: "Eva E2E", nameKey: "eva e2e", completed: 1, noShows: 0, rewardsUsed: 0, penaltyUntil: null, lastAppointmentId: "eva1", updatedAt: now,
});
await set(`tenants/${owner}/referrals/eva-e2e`, { by: "max-e2e", createdAt: now });

console.log(`Semilla lista: dueño ${owner}, cliente ${client}, barbero ${barber}, código ${SHARE_CODE}`);
