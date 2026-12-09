# Pendientes

Resumen de lo que falta, al 9 de diciembre de 2026. El detalle de cada punto (cómo resolverlo y cómo probarlo) está en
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
- Código automático al instalar desde Play (R-12) ✅. Pruebas de punta a punta con Maestro en el CI (Q2) ✅.
- Compose BOM 2026.12.00 con compileSdk 37.1 (BOM-1) ✅.
- REF-1 (recomendaciones) aprobado el 9 dic para una segunda versión. La tableta (R-2) va al final.
- Ventas y horas pico del dueño (VT-1) ✅, reglas publicadas en prod el 8 dic: un documento por mes, 1 lectura por mes visto. Extras por separado (VT-4) ✅; meses anteriores (VT-2) no aplica.
- Índices y reglas de Firestore ya desplegados en prod (VEN-2) ✅. SHA-1 de subida en Firebase (L1-d) ✅.
- Horario de atención (HR-1), avisos de citas nuevas (NT-1) ✅. Planes: Básico 3 / Pro 5 / Equipo 10, por mes, año o de por vida; **sin precios ni datos de pago en la app** (Google Play), solo «Hablar con soporte»; precios en `web/planes.html` (PLN-1, PLN-2) ✅. Ubicación con "Cómo llegar" (LOC-1) ✅.
- Cuentas falsas (EM-1..4) ✅: formato real, sin correos temporales, sugerencia de errores de dedo y reservar solo con correo verificado. **Publicar reglas en prod** (EM-4 y LOC-1) y declarar ubicación en Play (LOC-2).
- CI: tests unitarios, ktlint, reglas de Firestore (211), tests instrumentados (10) y 7 flujos de Maestro (estilos, cobrar, reservar, agendar, cancelar, invitación del barbero y plan del dueño; `scripts/e2e.sh`). Instrumentados de vuelta en verde (Q1-c).

## 1. Lo que te toca a ti (Carlos)

Nadie más puede hacerlo: piden tu cuenta de Google, tus contraseñas o tus datos.

| ID | Prioridad | Qué hacer | Dónde están los pasos |
|---|---|---|---|
| PLAY-1 | **P0** | ~~Páginas~~ ✅ 9 dic: se usan las del sitio de Ordo con apartado de la barbería. Falta: en Play Console poner `https://carlospliskin.github.io/medikapp-descargas/legal/privacidad.html` y `https://carlospliskin.github.io/medikapp-descargas/legal/eliminar-cuenta.html` y llenar «Seguridad de los datos» (respuestas en RELEASE.md). | [RELEASE.md](RELEASE.md) |
| V3 | **P0** | App Check en modo monitor desde el 7 dic. Exigirlo (Enforce) solo cuando la app ya se instale desde Play (prueba interna) y las métricas salgan casi todas verificadas. Antes, agregar en App Check la SHA-256 de la llave de firma de Play. | [RELEASE.md](RELEASE.md) |
| DEP-2 | **P0** | ~~Publicar reglas e índices en prod~~ (hecho el 2026-12-08). Reglas de PLN-1/PLN-2 y PLN-4 publicadas el 2026-12-09. Falta: capturar tu nombre y WhatsApp en el panel del proveedor. Banco y CLABE ya no van en la app. | [FIREBASE.md](FIREBASE.md) |
| AN-2 | **P0** | ~~Ligar Firebase a Analytics~~ ✅ (propiedad 567979550). Falta: en Play declarar Analytics y Diagnóstico de fallos en «Seguridad de los datos». | [RELEASE.md](RELEASE.md) |
| L1-h | **P0** | Al subir el primer bundle a Play: copiar la SHA-1 y SHA-256 de la **llave de firma de la app** (Play Console → Integridad de la app) a Firebase → app Android. Sin eso, «Entrar con Google» falla en lo instalado desde Play. | [RELEASE.md](RELEASE.md) |
| NS-4-b · LOC-2 | P1 | En Play «Seguridad de los datos»: declarar **ubicación aproximada** (opcional, «Voy en camino») y **ubicación precisa** (opcional, la de la barbería que da el dueño). | [RELEASE.md](RELEASE.md) |
| EDAD-1 | P1 | En Play → Público objetivo: marcar solo 13-15, 16-17 y 18+ (edad mínima 13, decidida el 9 dic). Que el abogado revise la sección 11 del aviso de Ordo. | [RELEASE.md](RELEASE.md) |
| BR-5 | P2 | Subir a Play el ícono y el gráfico destacado en negro y oro (el de la app ya cambió, BR-4). | [RELEASE.md](RELEASE.md) |

## 2. Antes de publicar (los hago yo)

| ID | Prioridad | Esfuerzo | Qué falta |
|---|---|---|---|
| Q-R-a | P1 | S | `unirse.html` publicado en el sitio de Ordo (`/barberia/unirse.html`). Falta probar el escáner del QR en un teléfono real. |
| PLN-5 | P2 | S | `web/planes.html` guardada con tu WhatsApp; se publica cuando la barbería tenga su página en el sitio de Ordo (decisión del 3 dic: nada de «próximamente»). |

## 3. Primeras semanas después de publicar (P2)

| ID | Esfuerzo | Qué falta |
|---|---|---|
| F7-10 | S | Probar en el teléfono el canje de premio (necesita 10 visitas sembradas). |
| R2 | S | El precio de la cita lo escribe la app del cliente; solo importa si algún día se cobra en la app. |

## 4. Cuando haya tiempo (P3)

| ID | Esfuerzo | Qué falta |
|---|---|---|
| R-2 | L | Tableta: dos paneles con `WindowSizeClass`. |
| LIC-4 | S | Barberías viejas del emulador sin licencia (en producción no hay). |

## 5. Parciales o sin verificar

| ID | Qué falta |
|---|---|
| A7-d | Al llegar al límite diario de Spark ya se avisa; falta contar lo borrado. Probado solo con tests (el emulador no tiene cuotas). |
| A16-f | Borrar la caché al cerrar sesión: verificado solo de forma indirecta; falta comprobarlo en un teléfono. |
| N1-b | El botón de WhatsApp abre el enlace correcto; falta probarlo en un teléfono con WhatsApp instalado. |
| Q3 | ktlint ya corre; detekt espera una versión estable compatible con Kotlin 2.4. |
| C17 | Editar el catálogo sin red falla con aviso. Aceptado para el lanzamiento. |

## Fuera del plan Spark
Cobro con tarjeta y activación automática (Mercado Pago, PLN-3) y notificaciones push desde el servidor: necesitan Cloud Functions (plan Blaze).
Se retoman solo si se cambia de plan.
