# Pendientes

Resumen de lo que falta, al 6 de diciembre de 2026. El detalle de cada punto (cómo resolverlo y cómo probarlo) está en
[DEUDA_TECNICA.md](DEUDA_TECNICA.md); el historial, en [PLAN.md](PLAN.md).

**Prioridad:** P0 bloquea la publicación · P1 antes de publicar · P2 primeras semanas · P3 cuando haya tiempo.
**Esfuerzo:** S ≤ 2 h · M medio día a 1 día · L varios días.

Lo que sigue en orden (licencias, panel del CEO, rediseño, cortes, KMP): [HOJA_DE_RUTA.md](HOJA_DE_RUTA.md).
**Plan por olas para retomar en cualquier momento:** [ESTRATEGIA.md](ESTRATEGIA.md).

## Estado general
- Fases 0 a 8.5 terminadas. Fase 9: eliminar cuenta ✅; la publicación espera los puntos de abajo.
- Bloque 10 (licencias, prueba de 15 días, Básico 3 / Pro 5, anual o de por vida) ✅.
- Uso (10.5): teclado sin tapar modales, rojo solo para borrar/cancelar, primeros pasos del dueño y horarios con reloj ✅.
- Inicios nuevos del personal y del cliente (bloque 12, teléfono) ✅ con barra inferior de íconos y flecha de volver.
- Premios por visitas definidos por cada dueño (RW-1) ✅; el cliente ve el total al reservar (R-7) ✅.
- Panel del CEO (bloque 11, teléfono) ✅: lista con filtros, activar/renovar con pago, suspender y reanudar.
- Rediseño de reservar, próxima cita, Ajustes y compartir (R-8..R-11) y WhatsApp del CEO en los avisos (LIC-3) ✅.
- Estilos por servicio (R-14), versión en el inicio de sesión (R-13), barra de abajo flotante (R-15) y Ajustes en lista (R-16) ✅.
- Estilos con dibujo: galería de 161 cortes por categoría para el dueño (hasta 60 por servicio) y grid con ícono para el cliente, dos filas + "Ver todos" (R-17) ✅.
- Extras que define el dueño (cera, masaje…; minutos y "ocupa al barbero") que el cliente agrega al reservar (PROD-1) ✅.
- Agenda del dueño nueva (AG-1: resumen y bloques Ahora / Después / Hecho) y extras visibles en cada cita (PROD-1-b) ✅.
- El barbero agrega productos al cobrar desde la agenda (PROD-2) ✅.
- Íconos de barba en el catálogo de estilos (R-18) ✅.
- Cliente sin cita: "¿Ya te toca?" con su último corte y "Reservar lo mismo" (SUG-1) y aviso a los 21 días (REM-1) ✅. 21 días confirmado por Carlos.
- Sigue: R-12 (código automático al instalar), REF-1 (recomendaciones, por decidir), BOM-1 (Compose BOM nuevo, pide SDK 37.1), RW-2. La tableta (R-2) va al final.
- Ventas y horas pico del dueño (VT-1) ✅, reglas publicadas en prod el 8 dic: un documento por mes, 1 lectura por mes visto. Faltan: meses anteriores (VT-2), extras en ventas (VT-4).
- Índices y reglas de Firestore ya desplegados en prod (VEN-2) ✅. Falta la SHA-1 de la llave de subida (L1-d).
- Horario de atención (HR-1), avisos de citas nuevas (NT-1), planes y pago (PL-1) ✅. Ubicación con "Cómo llegar" (LOC-1) ✅.
- Cuentas falsas (EM-1..4) ✅: formato real, sin correos temporales, sugerencia de errores de dedo y reservar solo con correo verificado. **Publicar reglas en prod** (EM-4 y LOC-1) y declarar ubicación en Play (LOC-2).
- CI en verde: tests unitarios, ktlint, reglas de Firestore (211) y tests instrumentados (10).

## 1. Lo que te toca a ti (Carlos)

Nadie más puede hacerlo: piden tu cuenta de Google, tus contraseñas o tus datos.

| ID | Prioridad | Qué hacer | Dónde están los pasos |
|---|---|---|---|
| L1 | **P0** | Crear el proyecto real de Firebase (plan Spark), llenar `firebase.properties` y publicar reglas e índices. | [FIREBASE.md](FIREBASE.md) |
| PLAY-1 | **P0** | Decirme responsable y correo de contacto para las páginas de privacidad y borrado; activar GitHub Pages y publicarlas; llenar el formulario «Seguridad de los datos» en Play Console. | [RELEASE.md](RELEASE.md) |
| V3 | **P0** | Después de L1: activar App Check (Play Integrity) en modo monitor una semana y luego exigirlo. | [RELEASE.md](RELEASE.md) |
| DEP-2 | **P0** | ~~Publicar reglas e índices en prod~~ (hecho el 2026-12-08). Falta: capturar banco, CLABE y precios en el panel del vendedor. | [FIREBASE.md](FIREBASE.md) |
| AN-2 | **P0** | En Firebase: ligar el proyecto a Google Analytics. En Play: declarar Analytics y Diagnóstico de fallos en Seguridad de los datos. | [RELEASE.md](RELEASE.md) |
| BR-5 | P2 | Subir a Play el ícono y el gráfico destacado en negro y oro (el de la app ya cambió, BR-4). | [RELEASE.md](RELEASE.md) |

## 2. Antes de publicar (los hago yo)

| ID | Prioridad | Esfuerzo | Qué falta |
|---|---|---|---|
| Q2 | P1 | M | Guardar las pruebas de punta a punta en el repo (Maestro o Compose UI Test) y correrlas en el CI. Hoy se hacen a mano con adb. |
| Q-R-a | P1 | S | Publicar `web/unirse.html` junto con las otras páginas (PLAY-1) y probar el escáner del QR en un teléfono real. |

## 3. Primeras semanas después de publicar (P2)

| ID | Esfuerzo | Qué falta |
|---|---|---|
| F7-5 | M | Lista de clientes: hoy solo los 50 más recientes, sin búsqueda ni paginación. |
| F7-9 | M | Marcar atendida o no-show sin red falla; falta un "reintentar" claro. |
| F7-10 | S | Probar en el teléfono el canje de premio (necesita 10 visitas sembradas). |
| N4 | M | Reagendar en un solo paso (hoy es cancelar y volver a reservar, y pierde la regla de 2 h). |
| R2 | S | El precio de la cita lo escribe la app del cliente; solo importa si algún día se cobra en la app. |
| Q4 | M | Tests de pantallas con Compose (login y reserva). |
| Q5 | M | Revisión completa de accesibilidad: contraste, tamaños táctiles y TalkBack. |
| AR2 | M | Sacar el home de `:app` a su propio módulo. |
| AR3 | M | Dividir `feature:booking` (reservas, agenda, clientes y lealtad) en módulos más chicos. |

## 4. Cuando haya tiempo (P3)

| ID | Esfuerzo | Qué falta |
|---|---|---|
| F7-2-b | S | Deshacer el no-show que penalizó no recupera las citas que la penalización canceló. |
| F7-4 | S | Clientes y lealtad no actualizan la hora con la pantalla abierta (la agenda y el inicio del cliente ya sí). |
| F7-7 | S | El nombre en la ficha del cliente no se actualiza si él lo cambia. |
| F7-11 | S | Medir el costo en lecturas de marcar una cita. |
| N1-c | M | Un cliente sin app que luego se registra no hereda sus visitas. |
| N2-d | S | Avisar (WhatsApp) a los clientes sin app de las citas canceladas por un día libre. |
| R-2 | L | Tableta: dos paneles con `WindowSizeClass`. |
| UX-5 | S | Reloj y calendario en el idioma del teléfono (no siempre español). |
| UX-6 | S | Unificar la fecha de "Agendar cliente" y de la reserva con el calendario nuevo. |
| LIC-4 | S | Barberías viejas del emulador sin licencia (en producción no hay). |
| T1-b | S | Personal que reserva como cliente en otra barbería ve los colores de la suya. |
| N6-b | S | Cuenta de correo sin verificar + entrar con Google con el mismo correo: Firebase deja solo Google. Falta avisarlo. |
| W3 | S | Avisar si se crea una segunda invitación para un barbero que ya tiene cuenta. |
| AR4 | M | `core:session` para que las pantallas no dependan de `auth:domain`. |
| Q6 | S | Revisar versiones n/n-1 con un script o Renovate. |

## 5. Parciales o sin verificar

| ID | Qué falta |
|---|---|
| A7-d | Al llegar al límite diario de Spark ya se avisa; falta contar lo borrado. Probado solo con tests (el emulador no tiene cuotas). |
| A16-f | Borrar la caché al cerrar sesión: verificado solo de forma indirecta; falta comprobarlo en un teléfono. |
| N1-b | El botón de WhatsApp abre el enlace correcto; falta probarlo en un teléfono con WhatsApp instalado. |
| Q3 | ktlint ya corre; detekt espera una versión estable compatible con Kotlin 2.4. |
| C17 | Editar el catálogo sin red falla con aviso. Aceptado para el lanzamiento. |

## Fuera del plan Spark
Pagos en la app (MercadoPago) y notificaciones push desde el servidor: necesitan Cloud Functions (plan Blaze).
Se retoman solo si se cambia de plan.
