# Publicar The Room en Google Play, paso a paso

Todo lo que falta para publicar, en orden y con las respuestas listas para copiar. Escrito el 16 dic de 2026.
El detalle técnico de cada punto está en [RELEASE.md](RELEASE.md) y los textos de la ficha en [PLAY_FICHA.md](PLAY_FICHA.md).

**Leyenda:**
- 🧑 te toca a ti (cuenta, pago, contraseña o un clic que es tuyo);
- 🤖 lo hago yo cuando me des el «sí»;
- ✅ ya está listo.

---

## Semana 1 · Arrancar lo lento (empieza ya)

Lo más lento es la prueba cerrada: **12 personas durante 14 días seguidos**. Ese reloj empieza hasta que la primera
versión esté en la prueba cerrada, así que conviene hacer lo de esta semana cuanto antes.

1. 🧑 **Crear la cuenta de Play Console (PLAY-0).**
   - En `https://play.google.com/console/signup`, como **personal**; cuesta 25 USD, una sola vez.
   - Te pedirá tu identificación oficial.
   - Nombre de desarrollador: «Ordo Sistemas».
   - Correo de contacto: `ordosistemas.mx@gmail.com`, o el de tu dominio cuando lo tengas.
2. 🧑 **Juntar a las 12 personas.** Necesitas el correo de Gmail de cada una. Mensaje listo para mandar por WhatsApp:
   > ¡Hola! Estoy por lanzar **The Room**, una app para reservar en barberías, y Google me pide que 12 personas la prueben
   > 14 días antes de publicarla. ¿Me ayudas? Solo necesito el correo de Gmail que usas en tu Android. Te llega una
   > invitación, instalas la app desde Play y la dejas instalada esas dos semanas (si la abres de vez en cuando y me
   > dices qué te pareció, mejor). ¡Gracias!

   Junta 14 o 15 por si alguien se sale: si una persona desinstala antes de tiempo, deja de contar.
3. 🧑 **Revisar el sitio con el abogado.** La sección 16 de los términos (Ordo Barbería) es nueva; las secciones 11 y
   13 del aviso de privacidad hablan de la edad y de los datos.
   - ✅ Textos escritos el 16 dic, en el repo `pos-farmacia`.
   - 🤖 Con tu «sí», publico el sitio: Actions → «Publicar sitio web».

## Semana 1 · Preparar el proyecto real

4. 🧑 **Crear la llave de subida (L2)**, si todavía no la tienes. Corre `scripts/crear-llave.sh`; la contraseña la
   escribes tú y la guardas en tu gestor de contraseñas. Respalda el archivo `~/keys/barberia-upload.jks` en dos lugares.
5. 🧑 **Tu nombre y tu WhatsApp en el panel del proveedor (DEP-2).** Entra a la app con tu cuenta y ve a
   Ajustes › Panel del proveedor. Ahí salen tus datos de contacto cuando una barbería quiere pagar.
6. 🤖 **Publicar en producción las reglas de Firestore**, con la cuenta de Ordo, el mismo día que subas la primera
   versión. Deben ir juntas: las reglas nuevas rechazan la app vieja, y la app nueva necesita las reglas nuevas
   (TERMS-1-b).

## Semana 1 · Llenar Play Console

Hazlo en Play Console → Crear app:
- Nombre: **The Room: citas de barbería**.
- Idioma predeterminado: **Español (Latinoamérica) es-419**.
- Tipo: **App**. Precio: **Gratis**.
- Acepta las declaraciones.

Después, en el **Panel** sale la lista «Configura tu app». Estas son las respuestas:

| Sección | Qué contestar |
|---|---|
| Política de privacidad | `https://carlospliskin.github.io/medikapp-descargas/legal/privacidad.html#barberia` |
| Acceso a la app | **«Algunas funciones están restringidas»**. Ver el punto 7, abajo. |
| Anuncios | **No**, la app no contiene anuncios. |
| Clasificación del contenido | Ver la tabla de abajo. |
| Público objetivo | Solo **13-15, 16-17 y 18+**. ¿Atrae a niños? **No** (EDAD-1). |
| Apps de noticias | No. |
| Apps de gobierno | No. |
| Funciones financieras | «Mi app no ofrece funciones financieras» (los pagos son en la barbería). |
| Salud | No es app de salud. |
| Seguridad de los datos | Las respuestas están en [RELEASE.md](RELEASE.md#formulario-seguridad-de-los-datos-respuestas-sugeridas). Incluye Analytics, Crashlytics, ubicación aproximada y ubicación precisa (AN-2, NS-4-b, LOC-2). |
| Eliminar la cuenta | `https://carlospliskin.github.io/medikapp-descargas/legal/eliminar-cuenta.html#barberia` |
| Categoría | **Estilo de vida**. |
| Datos de contacto | Correo de Ordo; sitio opcional. |

**Clasificación del contenido (cuestionario IARC):**

| Pregunta | Respuesta |
|---|---|
| Categoría | «Todas las demás categorías de apps» (no es juego, red social ni noticias). |
| Violencia, sexo, lenguaje, drogas, apuestas | **No** a todo. El memorama es un juego de pares de cortes, sin premios en dinero. |
| ¿Los usuarios pueden interactuar o compartir contenido entre sí? | **No**: no hay chat ni publicaciones. La barbería ve el nombre y el teléfono de quien reserva, pero eso es parte de la cita, no contenido entre usuarios. |
| ¿Comparte la ubicación del usuario con otros usuarios? | **Sí**. La dirección de la barbería la ven sus clientes, y con «Voy en camino» la barbería ve cuánto le falta al cliente. Es más seguro declararlo. |
| ¿Compras digitales? | **No**. |
| ¿Navegador web o buscador? | **No**. |

Lo esperado: clasificación «Apto para todo público» o «12+», según el país.

7. 🧑 **Cuentas para el revisor de Google (Acceso a la app).** Google entra a la app a revisarla. Como sin cuenta solo
   se ve el inicio de sesión, hay que darle una cuenta de prueba **en producción**:
   - Crea una barbería de prueba con un correo tuyo de prueba (por ejemplo, un Gmail nuevo solo para eso). Ponle un
     barbero, dos servicios y su horario. Así el revisor ve el modo Dueño.
   - Crea otra cuenta, de cliente, y únela con el código de esa barbería.
   - En «Acceso a la app» pon los dos correos y sus contraseñas, con esta instrucción:
     > Inicie sesión con la cuenta de dueño para ver la agenda, el catálogo y las ventas. Con la cuenta de cliente se
     > reserva una cita en la barbería de prueba. Los pagos se hacen en la barbería; la app no cobra.
   - Las contraseñas las escribes tú en Play Console; no me las pases a mí.
   - Que esa barbería tenga plan activo (lo activas desde el panel del CEO) para que no venza durante la revisión.

## Ficha de la tienda

8. Presencia en la tienda → Ficha principal:
   - ✅ **Textos:** copia nombre, descripción breve y descripción completa de [PLAY_FICHA.md](PLAY_FICHA.md).
   - ✅ **Ícono 512 × 512:** `../diseno/play/negro-oro/icono-512.png`.
   - ✅ **Gráfico destacado 1024 × 500:** `../diseno/play/negro-oro/grafico-destacado-1024x500.png`.
   - ✅ **Capturas de teléfono (2 a 8):** `../diseno/play/negro-oro/capturas/`. Se regeneran con
     `scripts/capturas-play.sh` (ver BR-5-b en PLAN.md). Si las tomas de día, la barbería sale «Abierta».

## Subir la primera versión (prueba cerrada)

9. 🧑 Sube el número de versión (`versionCode`) en `app/build.gradle.kts` y corre `./gradlew :app:bundleRelease`.
   Yo te lo puedo preparar; la firma usa tu llave.
10. 🧑 Play Console → Pruebas → **Prueba cerrada** → Crear pista:
    - Agrega la lista de correos de las 12 o más personas.
    - Sube el `.aab` (`app/build/outputs/bundle/release/app-release.aab`).
    - Activa **Play App Signing** cuando te lo pida.
11. 🤖 Ese mismo día, con tu «sí», publico las reglas en producción (punto 6).
12. 🧑 **Huellas de la llave de Play en Firebase (L1-h, L1-e, V3).** En Play Console → Integridad de la app → Firma de
    apps, copia la **SHA-1** y la **SHA-256** de la «llave de firma de la app».
    - Pégalas en Firebase → Configuración del proyecto → app Android `com.barberiashop.app` → Agregar huella digital.
    - Pega la SHA-256 también en App Check.
    - Sin este paso, «Entrar con Google» falla en las instalaciones desde Play.
13. 🧑 Comparte con tus testers el enlace de la prueba que te da Play («Unirse en Android»). Desde ese día corren los
    14 días.

## Durante los 14 días

14. 🧑 **Pruebas en un teléfono de verdad** (la lista está en PENDIENTES, sección 6):
    - cancelar una cita;
    - recordatorios (N1-b);
    - la barra de abajo (NAV-5-b);
    - la cuenta del barbero (A16-f);
    - avisos en un Xiaomi o Samsung (OEM-1-b);
    - la casilla de términos al crear una barbería (TERMS-1).
    Lo que falle me lo pasas y lo arreglo.
15. 🧑 **App Check.** Una semana después de que la gente instale desde Play, revisa App Check → Métricas. Si casi todo
    sale «verificado», exígelo (Enforce) primero en Firestore y luego en Authentication (V3-c).

## Pasar a producción

16. 🧑 Al cumplir los 14 días con 12 personas, Play Console → Panel → **Solicitar acceso a producción**. Hay que
    contestar unas preguntas sobre la prueba:
    - **Qué probaron:** reservar, cancelar, agenda del dueño y avisos.
    - **Qué cambiaste con sus comentarios:** cada arreglo que salga de los puntos 13 y 14.
    - **Por qué está lista:** pruebas automáticas en cada cambio y prueba cerrada sin fallos graves.

    Google contesta en unos 7 días.
17. 🧑 Cuando lo aprueben: Producción → Crear versión → la misma `.aab` de la prueba cerrada (o una más nueva) → Enviar a revisión.

---

### Lo que no necesitas hacer
- No hace falta cuenta de empresa ni D-U-N-S: la cuenta personal basta.
- No hace falta configurar pagos en Play: las licencias se cobran por fuera, y la app nunca muestra precios ni manda a
  pagar (PLN-2).
- No hace falta ningún plan de pago de Firebase: todo corre en Spark.
