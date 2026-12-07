// Bloque 10: licencias para sembrar barberías en los tests (las mismas formas que LicensePolicy).
export const DAY = 24 * 60 * 60 * 1000;

export const TRIAL = (extra = {}) => ({
  status: "TRIAL", plan: "TRIAL", maxBarbers: 5, expiresAt: new Date(Date.now() + 15 * DAY - 60_000), ...extra,
});

export const EXPIRED_TRIAL = () => TRIAL({ expiresAt: new Date(Date.now() - DAY) });

export const ACTIVE_LIFETIME = (plan) => ({ status: "ACTIVE", plan, maxBarbers: plan === "BASIC" ? 3 : 5, expiresAt: null });
