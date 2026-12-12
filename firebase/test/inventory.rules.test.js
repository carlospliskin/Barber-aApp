// INV-1: piezas de cada producto (tenants/{t}/inventory/stock). El personal lo lee y descuenta al vender;
// solo el dueño decide qué productos se controlan.
import { readFileSync } from "node:fs";
import { after, before, beforeEach, describe, test } from "node:test";
import { assertFails, assertSucceeds, initializeTestEnvironment } from "@firebase/rules-unit-testing";
import { doc, getDoc, increment, serverTimestamp, setDoc } from "firebase/firestore";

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

async function world() {
  await seed("users/ana", profile({ staffTenantId: "ana", staffRole: "OWNER" }));
  await seed("users/luis", profile({ staffTenantId: "ana", staffRole: "BARBER", staffBarberId: "b1", staffInviteCode: "INV234" }));
  await seed("users/cli", profile());
  await seed("tenants/ana", { name: "Gold", ownerUid: "ana", timezone: "America/Mexico_City", createdAt: new Date(), license: TRIAL() });
}

const stock = "tenants/ana/inventory/stock";

describe("INV-1 inventario", () => {
  test("el dueño controla un producto y pone sus piezas", async () => {
    await world();
    await assertSucceeds(setDoc(doc(db("ana"), stock), { stock: { e1: 12 }, tracked: { e1: true }, updatedAt: serverTimestamp() }, { merge: true }));
    await assertSucceeds(getDoc(doc(db("ana"), stock)));
  });

  test("el barbero lo lee y descuenta al vender, pero no cambia qué se controla", async () => {
    await world();
    await seed(stock, { stock: { e1: 12 }, tracked: { e1: true }, updatedAt: new Date() });
    await assertSucceeds(getDoc(doc(db("luis"), stock)));
    await assertSucceeds(setDoc(doc(db("luis"), stock), { stock: { e1: increment(-2) }, updatedAt: serverTimestamp() }, { merge: true }));
    await assertFails(setDoc(doc(db("luis"), stock), { tracked: { e2: true }, updatedAt: serverTimestamp() }, { merge: true }));
  });

  test("un cliente u otra persona no lo lee ni lo toca", async () => {
    await world();
    await seed(stock, { stock: { e1: 12 }, tracked: { e1: true }, updatedAt: new Date() });
    await assertFails(getDoc(doc(db("cli"), stock)));
    await assertFails(setDoc(doc(db("cli"), stock), { stock: { e1: increment(5) }, updatedAt: serverTimestamp() }, { merge: true }));
  });

  test("solo existe el documento stock y con sus campos", async () => {
    await world();
    await assertFails(setDoc(doc(db("ana"), "tenants/ana/inventory/otro"), { stock: {}, updatedAt: serverTimestamp() }));
    await assertFails(setDoc(doc(db("ana"), stock), { stock: {}, precio: 1, updatedAt: serverTimestamp() }));
  });
});
