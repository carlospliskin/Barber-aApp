// T1: el dueño elige el tema de su barbería, solo de la lista (igual que ShopTheme).
import { readFileSync } from "node:fs";
import { after, before, beforeEach, describe, test } from "node:test";
import { assertFails, assertSucceeds, initializeTestEnvironment } from "@firebase/rules-unit-testing";
import { doc, getDoc, serverTimestamp, setDoc, updateDoc } from "firebase/firestore";

import { TRIAL, TERMS } from "./licenses.js";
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

async function world() {
  await seed("users/ana", profile({ staffTenantId: "ana", staffRole: "OWNER" }));
  await seed("users/luis", profile({ staffTenantId: "ana", staffRole: "BARBER", staffBarberId: "b1", staffInviteCode: "INV234" }));
  await seed("tenants/ana", { name: "Gold", ownerUid: "ana", timezone: "America/Mexico_City", createdAt: new Date() });
}

describe("T1 tema de la barbería", () => {
  test("el dueño elige un tema de la lista", async () => {
    await world();
    await assertSucceeds(updateDoc(doc(db("ana"), "tenants/ana"), { theme: "POLE_CLASSIC" }));
    await assertSucceeds(updateDoc(doc(db("ana"), "tenants/ana"), { theme: "OBSIDIAN" }));
  });

  test("un tema fuera de la lista no", async () => {
    await world();
    await assertFails(updateDoc(doc(db("ana"), "tenants/ana"), { theme: "NEON" }));
    await assertFails(updateDoc(doc(db("ana"), "tenants/ana"), { theme: 3 }));
  });

  test("un barbero o un cliente no cambian el tema", async () => {
    await world();
    await seed("users/eva", profile());
    await assertFails(updateDoc(doc(db("luis"), "tenants/ana"), { theme: "WINE" }));
    await assertFails(updateDoc(doc(db("eva"), "tenants/ana"), { theme: "WINE" }));
  });

  test("el cliente lee el tema con el documento de la barbería", async () => {
    await world();
    await seed("users/eva", profile());
    const snap = await assertSucceeds(getDoc(doc(db("eva"), "tenants/ana")));
    if (snap.data().theme !== undefined) throw new Error("sin tema elegido no hay campo");
  });

  test("la barbería puede nacer sin tema o con uno de la lista", async () => {
    await seed("users/eva", profile({ staffTenantId: "eva", staffRole: "OWNER" }));
    await assertFails(setDoc(doc(db("eva"), "tenants/eva"), { name: "X", ownerUid: "eva", timezone: "America/Mexico_City", theme: "NEON", createdAt: serverTimestamp(), license: TRIAL(), acceptedTerms: TERMS() }));
    await assertSucceeds(setDoc(doc(db("eva"), "tenants/eva"), { name: "X", ownerUid: "eva", timezone: "America/Mexico_City", theme: "WHISKY", createdAt: serverTimestamp(), license: TRIAL(), acceptedTerms: TERMS() }));
  });
});

describe("MAX-1 citas activas por cliente (las decide el dueño)", () => {
  test("de 1 a 5", async () => {
    await world();
    await assertSucceeds(updateDoc(doc(db("ana"), "tenants/ana"), { maxActive: 1 }));
    await assertSucceeds(updateDoc(doc(db("ana"), "tenants/ana"), { maxActive: 5 }));
  });

  test("fuera de rango, de otro tipo o de otro dueño no", async () => {
    await world();
    for (const maxActive of [0, 6, 2.5, "3"]) await assertFails(updateDoc(doc(db("ana"), "tenants/ana"), { maxActive }));
    await assertFails(updateDoc(doc(db("luis"), "tenants/ana"), { maxActive: 3 }));
  });
});

describe("RW-1 programa de lealtad de la barbería", () => {
  test("el dueño define visitas (3–30), premio (≤40) y si está encendido", async () => {
    await world();
    await assertSucceeds(updateDoc(doc(db("ana"), "tenants/ana"), { rewards: { enabled: true, visits: 5, reward: "Barba gratis" } }));
    await assertSucceeds(updateDoc(doc(db("ana"), "tenants/ana"), { rewards: { enabled: false, visits: 30, reward: "" } }));
  });

  test("fuera de rango, de más campos o de otro tipo no", async () => {
    await world();
    const bad = [
      { enabled: true, visits: 2, reward: "" },
      { enabled: true, visits: 31, reward: "" },
      { enabled: true, visits: 10, reward: "x".repeat(41) },
      { enabled: "si", visits: 10, reward: "" },
      { enabled: true, visits: 10, reward: "", gratis: true },
      { enabled: true, visits: 10.5, reward: "" },
    ];
    for (const rewards of bad) await assertFails(updateDoc(doc(db("ana"), "tenants/ana"), { rewards }));
  });

  test("REM-1-b y REF-1: días del aviso «¿Ya te toca?» (7–60) y si los clientes pueden invitar a un amigo", async () => {
    await world();
    await assertSucceeds(updateDoc(doc(db("ana"), "tenants/ana"), { rewards: { enabled: true, visits: 10, reward: "", revisitDays: 28, referrals: false } }));
    for (const extra of [{ revisitDays: 6 }, { revisitDays: 61 }, { revisitDays: 14.5 }, { referrals: "no" }]) {
      await assertFails(updateDoc(doc(db("ana"), "tenants/ana"), { rewards: { enabled: true, visits: 10, reward: "", ...extra } }));
    }
  });

  test("solo el dueño", async () => {
    await world();
    await assertFails(updateDoc(doc(db("luis"), "tenants/ana"), { rewards: { enabled: true, visits: 5, reward: "" } }));
    await assertFails(updateDoc(doc(db("eva"), "tenants/ana"), { rewards: { enabled: true, visits: 5, reward: "" } }));
  });
});

describe("LOC-1 ubicación de la barbería", () => {
  const upd = (uid, location) => updateDoc(doc(db(uid), "tenants/ana"), { location });

  test("el dueño guarda la dirección, con o sin coordenadas", async () => {
    await world();
    await assertSucceeds(upd("ana", { address: "Av. Juárez 12, Centro" }));
    await assertSucceeds(upd("ana", { address: "Av. Juárez 12, Centro", lat: 19.4326, lng: -99.1332 }));
    await assertSucceeds(upd("ana", { address: "Av. Juárez 12", lat: 19, lng: -99 })); // enteros también
  });

  test("datos fuera de forma no", async () => {
    await world();
    const bad = [
      { address: "Av" },
      { address: "x".repeat(161) },
      { address: 12 },
      { address: "Av. Juárez 12", lat: 91, lng: -99 },
      { address: "Av. Juárez 12", lat: 19, lng: -181 },
      { address: "Av. Juárez 12", lat: 19 },
      { address: "Av. Juárez 12", lat: "19", lng: "-99" },
      { address: "Av. Juárez 12", extra: true },
      "Av. Juárez 12",
    ];
    for (const location of bad) await assertFails(upd("ana", location));
  });

  test("solo el dueño", async () => {
    await world();
    await assertFails(upd("luis", { address: "Av. Juárez 12" }));
    await assertFails(upd("eva", { address: "Av. Juárez 12" }));
  });
});
