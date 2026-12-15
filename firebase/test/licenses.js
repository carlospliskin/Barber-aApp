// Bloque 10: licencias para sembrar barberías en los tests (las mismas formas que LicensePolicy).
export const DAY = 24 * 60 * 60 * 1000;

export const TRIAL = (extra = {}) => ({
  status: "TRIAL", plan: "TRIAL", maxBarbers: 5, expiresAt: new Date(Date.now() + 15 * DAY - 60_000), ...extra,
});

export const EXPIRED_TRIAL = () => TRIAL({ expiresAt: new Date(Date.now() - DAY) });

export const ACTIVE_LIFETIME = (plan) => ({ status: "ACTIVE", plan, maxBarbers: { BASIC: 3, PRO: 5, TEAM: 10 }[plan], expiresAt: null });

// TERMS-1: el dueño acepta términos y aviso de privacidad al crear su barbería (versión + hora del servidor).
import { serverTimestamp } from "firebase/firestore";
export const TERMS = (extra = {}) => ({ version: "2026-12-14", at: serverTimestamp(), ...extra });
