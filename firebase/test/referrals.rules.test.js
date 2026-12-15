// REF-1: recomendaciones (segunda versión). Dueño→dueño: «recomendado por» al registrarse y el mes gratis lo da el CEO
// (tope 4 al año). Cliente→cliente: el amigo nuevo anota quién lo invitó; cuando ya fue a su primera cita, el dueño
// le da su sello de bienvenida y a quien lo invitó le cuenta un amigo (REF-1-c: cada 3 amigos, un corte gratis).
import { readFileSync } from "node:fs";
import { after, before, beforeEach, describe, test } from "node:test";
import { assertFails, assertSucceeds, initializeTestEnvironment } from "@firebase/rules-unit-testing";
import { doc, serverTimestamp, setDoc, updateDoc, writeBatch } from "firebase/firestore";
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
const tenant = (owner, extra = {}) => ({ name: "Gold", ownerUid: owner, timezone: "America/Mexico_City", createdAt: new Date(), license: TRIAL(), ...extra });
const ficha = (extra = {}) => ({ name: "Cli", completed: 0, noShows: 0, rewardsUsed: 0, penaltyUntil: null, lastAppointmentId: "x", updatedAt: new Date(), ...extra });

async function world() {
  await seed("users/ana", profile({ staffTenantId: "ana", staffRole: "OWNER" }));
  await seed("users/luis", profile({ staffTenantId: "ana", staffRole: "BARBER", staffBarberId: "b1", staffInviteCode: "X" }));
  await seed("users/ceo", profile());
  await seed("vendors/ceo", { name: "Carlos" });
  await seed("tenants/ana", tenant("ana"));
}

describe("REF-1 dueño→dueño", () => {
  const newShop = (extra) => ({ name: "Nueva", ownerUid: "bea", timezone: "America/Mexico_City", createdAt: serverTimestamp(), license: TRIAL(), acceptedTerms: TERMS(), ...extra });

  test("el dueño nuevo guarda quién lo recomendó (una barbería que existe y no es la suya)", async () => {
    await world();
    await seed("users/bea", profile({ staffTenantId: "bea", staffRole: "OWNER" }));
    await assertFails(setDoc(doc(db("bea"), "tenants/bea"), newShop({ referredBy: "nadie" })));
    await assertFails(setDoc(doc(db("bea"), "tenants/bea"), newShop({ referredBy: "bea" })));
    await assertFails(setDoc(doc(db("bea"), "tenants/bea"), newShop({ referredBy: "ana", referralMonths: 6, referralYear: 2026 })));
    await assertFails(setDoc(doc(db("bea"), "tenants/bea"), newShop({ referredBy: "ana", referralRewarded: true })));
    await assertSucceeds(setDoc(doc(db("bea"), "tenants/bea"), newShop({ referredBy: "ana" })));
  });

  test("después el dueño no lo cambia ni se da meses", async () => {
    await world();
    await seed("tenants/bea", tenant("bea", { referredBy: "ana" }));
    await assertFails(updateDoc(doc(db("bea"), "tenants/bea"), { referredBy: "otro" }));
    await assertFails(updateDoc(doc(db("bea"), "tenants/bea"), { referralMonths: 1, referralYear: 2026 }));
    await assertSucceeds(updateDoc(doc(db("bea"), "tenants/bea"), { name: "Nueva 2" }));
  });

  test("el CEO da el mes gratis (licencia + meses del año, máximo 6) y lo anota en el historial", async () => {
    await world();
    await seed("tenants/bea", tenant("bea", { referredBy: "ana" }));
    const lic = TRIAL({ expiresAt: new Date(Date.now() + 45 * 86_400_000) });
    const ceo = db("ceo");
    const b = writeBatch(ceo);
    b.update(doc(ceo, "tenants/bea"), { license: lic, referralRewarded: true, referralMonths: 1, referralYear: 2026 });
    b.set(doc(ceo, "tenants/bea/licenseHistory/h1"), {
      status: "TRIAL", plan: "TRIAL", maxBarbers: 5, expiresAt: lic.expiresAt, term: "REFERRAL", note: "Recomendó: Gold", by: "ceo", at: serverTimestamp(),
    });
    await assertSucceeds(b.commit());
    await assertFails(updateDoc(doc(db("ceo"), "tenants/ana"), { referralMonths: 5, referralYear: 2026 })); // REF-1-c: tope 4
    await assertSucceeds(updateDoc(doc(db("ceo"), "tenants/ana"), { referralMonths: 4, referralYear: 2026 }));
    await assertFails(updateDoc(doc(db("ceo"), "tenants/ana"), { name: "otro" }));
    // con los campos del CEO, el dueño sigue pudiendo editar lo suyo
    await assertSucceeds(updateDoc(doc(db("bea"), "tenants/bea"), { name: "Nueva 2" }));
  });
});

describe("REF-1 cliente→cliente", () => {
  const invite = (uid, by) => setDoc(doc(db(uid), `tenants/ana/referrals/${uid}`), { by, createdAt: serverTimestamp() });

  test("el amigo nuevo anota quién lo invitó: una vez, no a sí mismo, solo si es nuevo y quien invita es cliente", async () => {
    await world();
    await seed("tenants/ana/clients/cli", ficha({ completed: 3 }));
    await assertFails(invite("eva", "eva"));
    await assertFails(invite("eva", "nadie"));
    await assertSucceeds(invite("eva", "cli"));
    await assertFails(updateDoc(doc(db("eva"), "tenants/ana/referrals/eva"), { by: "otro" }));
    await seed("tenants/ana/clients/viejo", ficha());
    await assertFails(invite("viejo", "cli")); // ya era cliente
  });

  test("si el dueño apagó las invitaciones no se anota", async () => {
    await world();
    await seed("tenants/ana", tenant("ana", { rewards: { enabled: true, visits: 10, reward: "", referrals: false } }));
    await seed("tenants/ana/clients/cli", ficha());
    await assertFails(invite("eva", "cli"));
  });

  function reward(uid) {
    const d = db(uid);
    const b = writeBatch(d);
    b.update(doc(d, "tenants/ana/referrals/eva"), { rewardedAt: serverTimestamp() });
    b.update(doc(d, "tenants/ana/clients/eva"), { bonus: 1, lastReferral: "eva", updatedAt: serverTimestamp() });
    b.update(doc(d, "tenants/ana/clients/cli"), { referred: 1, lastReferral: "eva", updatedAt: serverTimestamp() });
    return b.commit();
  }

  test("REF-1-c el amigo gana su sello y a quien invitó se le cuenta un amigo, cuando ya fue, una sola vez", async () => {
    await world();
    await seed("tenants/ana/clients/cli", ficha({ completed: 3 }));
    await seed("tenants/ana/referrals/eva", { by: "cli", createdAt: new Date() });
    await seed("tenants/ana/clients/eva", ficha({ name: "Eva" }));
    await assertFails(reward("ana")); // todavía no va
    await seed("tenants/ana/clients/eva", ficha({ name: "Eva", completed: 1 }));
    await assertFails(reward("luis")); // solo el dueño
    await assertSucceeds(reward("ana"));
    await assertFails(reward("ana")); // ya se dio
  });

  test("REF-1-c a quien invitó no se le da sello (se le cuenta el amigo), y al amigo no se le cuenta amigo", async () => {
    await world();
    await seed("tenants/ana/clients/cli", ficha({ completed: 3 }));
    await seed("tenants/ana/referrals/eva", { by: "cli", createdAt: new Date() });
    await seed("tenants/ana/clients/eva", ficha({ name: "Eva", completed: 1 }));
    const d = db("ana");
    const both = (friend, by) => {
      const b = writeBatch(d);
      b.update(doc(d, "tenants/ana/referrals/eva"), { rewardedAt: serverTimestamp() });
      b.update(doc(d, "tenants/ana/clients/eva"), { ...friend, lastReferral: "eva", updatedAt: serverTimestamp() });
      b.update(doc(d, "tenants/ana/clients/cli"), { ...by, lastReferral: "eva", updatedAt: serverTimestamp() });
      return b.commit();
    };
    await assertFails(both({ bonus: 1 }, { bonus: 1 })); // la versión anterior: sello a los dos
    await assertFails(both({ referred: 1 }, { referred: 1 }));
    await assertFails(both({ bonus: 1 }, { referred: 2 }));
    await assertSucceeds(both({ bonus: 1 }, { referred: 1 }));
  });

  test("ni sellos ni amigos sin la invitación; el sello cuenta para canjear", async () => {
    await world();
    await seed("tenants/ana/clients/cli", ficha({ completed: 9 }));
    await assertFails(updateDoc(doc(db("ana"), "tenants/ana/clients/cli"), { bonus: 1, lastReferral: "eva", updatedAt: serverTimestamp() }));
    await assertFails(updateDoc(doc(db("ana"), "tenants/ana/clients/cli"), { referred: 3, lastReferral: "eva", updatedAt: serverTimestamp() }));
    await seed("tenants/ana/clients/cli", ficha({ completed: 9, bonus: 1 }));
    await assertSucceeds(setDoc(doc(db("ana"), "tenants/ana/clients/cli"), { ...ficha({ completed: 9, bonus: 1, rewardsUsed: 1 }), updatedAt: serverTimestamp() }));
  });

  test("REF-1-c cada 3 amigos que vinieron, un corte gratis (se canjea como un premio)", async () => {
    await world();
    const redeem = (used) => setDoc(doc(db("ana"), "tenants/ana/clients/cli"), { ...ficha({ completed: 4, referred: 3, rewardsUsed: used }), updatedAt: serverTimestamp() });
    await seed("tenants/ana/clients/cli", ficha({ completed: 4, referred: 2 }));
    await seed("tenants/ana/clients/cli", ficha({ completed: 4, referred: 2 }));
    await assertFails(setDoc(doc(db("ana"), "tenants/ana/clients/cli"), { ...ficha({ completed: 4, referred: 2, rewardsUsed: 1 }), updatedAt: serverTimestamp() }));
    await seed("tenants/ana/clients/cli", ficha({ completed: 4, referred: 3 }));
    await assertSucceeds(redeem(1));
    await assertFails(redeem(2)); // ya no le queda
    await seed("tenants/ana/clients/cli", ficha({ completed: 10, referred: 3, rewardsUsed: 1 }));
    await assertSucceeds(setDoc(doc(db("ana"), "tenants/ana/clients/cli"), { ...ficha({ completed: 10, referred: 3, rewardsUsed: 2 }), updatedAt: serverTimestamp() }));
  });

  test("solo el amigo y el dueño la leen", async () => {
    await world();
    await seed("tenants/ana/referrals/eva", { by: "cli", createdAt: new Date() });
    const { getDoc } = await import("firebase/firestore");
    await assertSucceeds(getDoc(doc(db("eva"), "tenants/ana/referrals/eva")));
    await assertSucceeds(getDoc(doc(db("ana"), "tenants/ana/referrals/eva")));
    await assertFails(getDoc(doc(db("cli"), "tenants/ana/referrals/eva")));
  });

  test("NAV-5-b: quien invita lista solo las suyas (para «amigos que ya vinieron» en Premios)", async () => {
    await world();
    await seed("tenants/ana/referrals/eva", { by: "cli", createdAt: new Date(), rewardedAt: new Date() });
    await seed("tenants/ana/referrals/leo", { by: "otro", createdAt: new Date() });
    const { collection, getDocs, limit, query, where } = await import("firebase/firestore");
    const refs = (uid) => collection(db(uid), "tenants/ana/referrals");
    await assertSucceeds(getDocs(query(refs("cli"), where("by", "==", "cli"), limit(20))));
    await assertFails(getDocs(query(refs("cli"), limit(20))));
    await assertFails(getDocs(query(refs("cli"), where("by", "==", "otro"))));
    await assertSucceeds(getDocs(query(refs("ana"), limit(20)))); // el dueño, como antes
  });
});
