#!/usr/bin/env node
// BR-5-b: semilla de DEMOSTRACIÓN para las capturas de Google Play (no la usan las pruebas: esas usan e2e/seed.mjs).
//
// Borra TODO lo del proyecto demo-barberia en los emuladores y crea una barbería con datos inventados que se vean
// reales: «The Room Barbería» con tres barberos, sus servicios con estilos, la agenda de hoy y de mañana, ventas
// del mes y un cliente con su historial (Diego). Las cuentas usan la misma contraseña que e2e/seed.mjs y solo
// existen en el emulador. Ningún dato es de una persona real.
//
// Uso: node e2e/capturas/seed.mjs   (lo llama scripts/capturas-play.sh)

const PROJECT = "demo-barberia";
const AUTH = process.env.AUTH_EMULATOR ?? "http://127.0.0.1:9199";
const FIRESTORE = process.env.FIRESTORE_EMULATOR ?? "http://127.0.0.1:8085";
const PASSWORD = "Prueba123!";
const SHARE_CODE = "RMB234";
const DAY_MS = 24 * 60 * 60 * 1000;
const ADMIN = { Authorization: "Bearer owner", "Content-Type": "application/json" };

async function call(url, init = {}) {
  const res = await fetch(url, init);
  if (!res.ok) throw new Error(`${init.method ?? "GET"} ${url} → ${res.status} ${await res.text()}`);
  return res.status === 204 ? null : res.json();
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

await call(`${AUTH}/emulator/v1/projects/${PROJECT}/accounts`, { method: "DELETE" });
await call(`${FIRESTORE}/emulator/v1/projects/${PROJECT}/databases/(default)/documents`, { method: "DELETE" });

const now = new Date();
const owner = await user("dueno@e2e.test", "Rodrigo Salas");
const client = await user("cliente@e2e.test", "Diego Ramírez");
await set(`users/${owner}`, { displayName: "Rodrigo Salas", email: "dueno@e2e.test", phone: null, staffTenantId: owner, staffRole: "OWNER", createdAt: now });
await set(`users/${client}`, { displayName: "Diego Ramírez", email: "cliente@e2e.test", phone: "5512345678", staffTenantId: null, staffRole: null, createdAt: now });

await set(`tenants/${owner}`, {
  name: "The Room Barbería",
  ownerUid: owner,
  timezone: "America/Mexico_City",
  createdAt: new Date(now.getTime() - 120 * DAY_MS),
  shareCode: SHARE_CODE,
  location: { address: "Av. Álvaro Obregón 120, Roma Norte, CDMX" },
  license: { status: "ACTIVE", plan: "PRO", maxBarbers: 5, expiresAt: new Date(now.getTime() + 200 * DAY_MS) },
});

// De lunes a sábado de 9:00 a 21:00; domingo de 10:00 a 16:00 (minutos del día).
const week = ["MONDAY", "TUESDAY", "WEDNESDAY", "THURSDAY", "FRIDAY", "SATURDAY"];
const schedule = { ...Object.fromEntries(week.map((d) => [d, [{ start: 540, end: 1260 }]])), SUNDAY: [{ start: 600, end: 960 }] };
const BARBERS = [
  { id: "b1", name: "Luis" },
  { id: "b2", name: "Marco" },
  { id: "b3", name: "Iván" },
];
const SERVICES = [
  { id: "s1", name: "Corte clásico", durationMinutes: 30, priceCents: 20000, active: true, styles: ["Low Fade", "Mid Fade", "Taper Fade", "Crew Cut", "Pompadour"] },
  { id: "s2", name: "Fade", durationMinutes: 45, priceCents: 25000, active: true, styles: ["Low Fade", "Mid Fade", "High Fade", "Skin Fade", "Drop Fade"] },
  { id: "s3", name: "Barba", durationMinutes: 30, priceCents: 15000, active: true, styles: [] },
  { id: "s4", name: "Corte y barba", durationMinutes: 60, priceCents: 32000, active: true, styles: [] },
];
await set(`tenants/${owner}/catalog/main`, {
  version: 1,
  services: SERVICES,
  extras: [
    { id: "x1", name: "Cera mate", priceCents: 18000, minutes: 0, occupiesBarber: false, active: true },
    { id: "x2", name: "Mascarilla", priceCents: 8000, minutes: 10, occupiesBarber: true, active: true },
    { id: "x3", name: "Lavado", priceCents: 5000, minutes: 10, occupiesBarber: true, active: true },
  ],
  barbers: BARBERS.map((b) => ({ ...b, active: true, schedule, timeOff: [] })),
});
await set(`shareCodes/${SHARE_CODE}`, { tenantId: owner, createdAt: now });

// Fechas en la Ciudad de México (UTC-6).
const mxNow = new Date(now.getTime() - 6 * 3600 * 1000);
const dayString = (offset) => new Date(mxNow.getTime() + offset * DAY_MS).toISOString().slice(0, 10);
const startsAt = (date, minute) => new Date(Date.parse(`${date}T00:00:00Z`) + (minute + 360) * 60_000);

let n = 0;
async function appt({ offset, minute, barber, service, clientName, clientUid = null, status = "BOOKED", style = null, phone = null, rating = null }) {
  const b = BARBERS.find((x) => x.id === barber);
  const s = SERVICES.find((x) => x.id === service);
  const date = dayString(offset);
  const id = `demo${++n}`;
  const slotKeys = Array.from({ length: s.durationMinutes / 5 }, (_, i) => String(minute + i * 5));
  await set(`tenants/${owner}/appointments/${id}`, {
    clientUid, clientName, barberId: b.id, barberName: b.name, serviceId: s.id, serviceName: s.name,
    priceCents: s.priceCents, date, startMinute: minute, endMinute: minute + s.durationMinutes,
    startsAt: startsAt(date, minute), status, slotKeys, dayId: `${b.id}_${date}`, createdAt: now,
    ...(style ? { style } : {}), ...(phone ? { clientPhone: phone } : {}),
    ...(status !== "BOOKED" ? { updatedAt: startsAt(date, minute + s.durationMinutes) } : {}),
    ...(rating ? { rating: { stars: rating, at: startsAt(date, minute + 60) } } : {}),
  });
  return id;
}

// Historial de Diego: 7 visitas; la última hace 3 semanas, con Luis.
let last = null;
for (let i = 7; i >= 1; i--) {
  last = await appt({ offset: -21 * i, minute: 1080, barber: "b1", service: "s2", clientName: "Diego Ramírez", clientUid: client, status: "COMPLETED", style: "Mid Fade", rating: 5 });
}
await set(`tenants/${owner}/clients/${client}`, {
  name: "Diego Ramírez", nameKey: "diego ramírez", phone: "5512345678", completed: 7, noShows: 0, rewardsUsed: 0,
  penaltyUntil: null, lastAppointmentId: last, updatedAt: now,
});

// La agenda de hoy: lo que ya se atendió y lo que sigue.
const today = [
  [600, "b1", "s1", "Jorge Castillo", "COMPLETED", "Taper Fade"],
  [630, "b2", "s4", "Andrés Molina", "COMPLETED", null],
  [690, "b3", "s2", "Emilio Vargas", "COMPLETED", "Skin Fade"],
  [720, "b1", "s3", "Raúl Ortega", "COMPLETED", null],
  [780, "b2", "s2", "Tomás Herrera", "BOOKED", "Low Fade"],
  [840, "b1", "s1", "Sebastián Cruz", "BOOKED", "Crew Cut"],
  [900, "b3", "s4", "Mateo Ríos", "BOOKED", null],
  [960, "b2", "s1", "Héctor Luna", "BOOKED", "Mid Fade"],
  [1020, "b1", "s2", "Pablo Navarro", "BOOKED", "Drop Fade"],
  [1110, "b3", "s3", "Adrián Peña", "BOOKED", null],
];
for (const [minute, barber, service, clientName, status, style] of today) {
  const nameKey = clientName.toLowerCase();
  await appt({ offset: 0, minute, barber, service, clientName, status, style, phone: "55" + String(10000000 + minute * 7919).slice(0, 8) });
  await set(`tenants/${owner}/clients/demo-${nameKey.replace(/[^a-z]/g, "")}`, {
    name: clientName, nameKey, completed: 2 + (minute % 9), noShows: 0, rewardsUsed: 0, penaltyUntil: null, updatedAt: now,
  });
}
// Mañana: unas cuantas, para que la semana no se vea vacía.
for (const [minute, barber, service, clientName] of [[600, "b2", "s1", "Iker Romero"], [720, "b1", "s4", "Bruno Salinas"], [1020, "b3", "s2", "Gael Fuentes"]]) {
  await appt({ offset: 1, minute, barber, service, clientName });
}

// Ventas del mes (stats/{yyyy-MM}), con el formato de SalesMapper.
const month = mxNow.toISOString().slice(0, 7);
const dayOfMonth = mxNow.getUTCDate();
const days = {};
let cents = 0;
for (let d = 1; d <= dayOfMonth; d++) {
  const dow = new Date(Date.UTC(mxNow.getUTCFullYear(), mxNow.getUTCMonth(), d)).getUTCDay();
  const amount = (dow === 0 ? 180000 : dow === 6 ? 520000 : 300000 + ((d * 37) % 9) * 15000);
  days[String(d)] = amount;
  cents += amount;
}
const hours = {};
for (const d of [...week, "SUNDAY"]) {
  for (let h = 9; h <= 20; h++) {
    const peak = (h >= 17 && h <= 19 ? 6 : h >= 12 && h <= 14 ? 4 : 2) + (d === "SATURDAY" ? 4 : d === "FRIDAY" ? 2 : 0);
    if (d === "SUNDAY" && (h < 10 || h > 15)) continue;
    hours[`${d}_${h}`] = peak;
  }
}
const completed = Object.values(hours).reduce((a, b) => a + b, 0);
await set(`tenants/${owner}/stats/${month}`, {
  completed, noShows: 3, cents, extrasCents: 864000, counterSales: 24, counterCents: 432000, tipsCents: 615000,
  services: {
    s1: { name: "Corte clásico", n: Math.round(completed * 0.42), cents: Math.round(cents * 0.34) },
    s2: { name: "Fade", n: Math.round(completed * 0.31), cents: Math.round(cents * 0.31) },
    s4: { name: "Corte y barba", n: Math.round(completed * 0.17), cents: Math.round(cents * 0.24) },
    s3: { name: "Barba", n: Math.round(completed * 0.1), cents: Math.round(cents * 0.07) },
  },
  barbers: {
    b1: { name: "Luis", n: Math.round(completed * 0.4), cents: Math.round(cents * 0.4) },
    b2: { name: "Marco", n: Math.round(completed * 0.33), cents: Math.round(cents * 0.33) },
    b3: { name: "Iván", n: Math.round(completed * 0.27), cents: Math.round(cents * 0.27) },
  },
  tips: { b1: 245000, b2: 210000, b3: 160000 },
  styles: { s1: { "Taper Fade": 18, "Crew Cut": 12, "Mid Fade": 9 }, s2: { "Mid Fade": 21, "Skin Fade": 15, "Low Fade": 11 } },
  hours,
  days,
});

console.log(`Semilla de capturas lista: código ${SHARE_CODE}`);
