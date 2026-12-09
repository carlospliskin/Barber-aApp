// Día de mañana en la Ciudad de México (UTC-6, sin horario de verano desde 2022): el emulador usa esa zona.
// SEMANA_SIGUIENTE: la agenda muestra de lunes a domingo; si mañana es lunes, está en la otra semana.
const manana = new Date(Date.now() - 6 * 3600 * 1000 + 24 * 3600 * 1000);
output.DIA_MANANA = String(manana.getUTCDate());
output.SEMANA_SIGUIENTE = manana.getUTCDay() === 1 ? "si" : "no";
