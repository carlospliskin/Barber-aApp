# Publicar en Google Play

Lo que ya está listo en el repo y lo que te toca hacer a ti (cuenta de Google, contraseñas, Play Console).

## PLAY-0 · Cuenta de Play Console (tú, 25 USD una vez)
- Registro: `https://play.google.com/console/signup` con la cuenta de Google que quedará como dueña.
- Tipo: **personal** (persona física, sin D-U-N-S). La de organización pide D-U-N-S (empresa registrada, hasta ~30 días).
- **Qué se ve público en una cuenta personal:** el *nombre de desarrollador* lo eliges tú (p. ej. «Ordo Sistemas»), pero
  Google verifica tu nombre legal con identificación y, según su ayuda, también lo muestra con tu país y el correo de
  desarrollador en «Acerca del desarrollador». La dirección completa solo sale si cobras dentro de Play (aquí las licencias
  se cobran por fuera). Al terminar, revisa Configuración de la cuenta › Perfil de desarrollador de Play: ahí dice qué es público.
- Correo y sitio públicos: los de tu dominio, no el Gmail personal.
- **Cuentas personales nuevas:** antes de producción, prueba cerrada con **al menos 12 personas durante 14 días seguidos**
  y luego pedir acceso a producción (cuenta unas 3 semanas). Conviene juntar desde ya a esas 12 personas.

## L1 · Proyecto real de Firebase (tú)
Pasos en [FIREBASE.md](FIREBASE.md): crear el proyecto en Spark, registrar la app `com.barberiashop.app`,
llenar `firebase.properties` y publicar reglas e índices.

## L2 · Firma de release
El build ya lee `keystore.properties` (fuera de git). Sin ese archivo, `assembleRelease` sale **sin firmar**.

1. Crea la llave de subida **fuera del repo** con el script (tú escribes la contraseña; guárdala en tu gestor):
   ```bash
   scripts/crear-llave.sh            # ~/keys/barberia-upload.jks + keystore.properties
   ```
   Imprime las huellas SHA-1 y SHA-256: agrégalas en Firebase → Configuración → app Android (Google Sign-In y App Check).
2. (Manual, si no usas el script: `keytool -genkeypair -keystore ~/keys/barberia-upload.jks -alias upload -keyalg RSA -keysize 4096 -validity 10000` y copia `keystore.properties.example`.)
3. Genera el bundle para Play:
   ```bash
   ./gradlew :app:bundleRelease
   ```
4. En Play Console activa **Play App Signing**: Google guarda la llave final y la tuya es solo de subida. Al activarlo, copia también la SHA-1 y SHA-256 de la **llave de firma de la app** (Play Console → Integridad de la app) a Firebase: es la que llevan las instalaciones desde Play
   (si la pierdes, se puede cambiar).
5. Respalda el `.jks` y las contraseñas en dos lugares. No los subas a git ni a Drive sin cifrar.

`qa` sigue firmándose con la llave de debug: no necesita el archivo.

## PLAY-1 · Privacidad y borrado de cuenta
Play pide dos enlaces públicos: el aviso de privacidad y una página para pedir el borrado **sin instalar la app**.

- **Usamos las páginas del sitio de Ordo** (repo `pos-farmacia`, carpeta `sitio-ordo/`), con un apartado «Ordo Barbería (app The Room)» agregado el 9 dic:
  - Privacidad: `https://carlospliskin.github.io/medikapp-descargas/legal/privacidad.html` (sección 13, `#barberia`).
  - Eliminar cuenta: `https://carlospliskin.github.io/medikapp-descargas/legal/eliminar-cuenta.html` (`#barberia`).
  - QR para unirse: `https://carlospliskin.github.io/medikapp-descargas/barberia/unirse.html?c=CODIGO` (`ShareCodes.WEB_BASE`).
- Se publican desde el repo `pos-farmacia`: Actions → «Publicar sitio web» → Run workflow.
- Si cambia lo que guarda la app (nuevo dato, otro proveedor), actualiza la sección 13 de esas páginas (en `pos-farmacia`) y el formulario.

### Formulario «Seguridad de los datos» (respuestas sugeridas)
| Pregunta | Respuesta |
|---|---|
| ¿Recopila o comparte datos? | Recopila; **no comparte** con terceros (Firebase es proveedor de servicio). |
| ¿Cifrados en tránsito? | Sí (HTTPS). |
| ¿El usuario puede pedir el borrado? | Sí: en la app (Ajustes › Eliminar mi cuenta) y en la página de Ordo `legal/eliminar-cuenta.html#barberia`. |
| Información personal | Nombre, correo, teléfono → Funcionalidad de la app, gestión de la cuenta. Obligatorios. |
| Actividad en la app | Citas e historial (visitas, faltas) → Funcionalidad de la app. |
| Información y rendimiento de la app | Registros de fallos y diagnóstico (Crashlytics) → Análisis/diagnóstico. No identifican. |
| Ubicación aproximada | Sí, **opcional** (NS-4 «Voy en camino»): se lee una vez en el teléfono para calcular cuánto le falta; solo se envía la distancia (1 decimal) y los minutos, nunca coordenadas. Funcionalidad de la app. No se comparte. El dueño también guarda la ubicación de su barbería (LOC-1), que es pública para sus clientes. |
| Ubicación precisa | Sí, **opcional** (LOC-1): solo el dueño, al tocar «Usar mi ubicación» para la dirección de su barbería. Funcionalidad de la app. Se muestra a sus clientes; no se comparte con terceros. |
| Actividad en la app → Interacciones | Sí: Google Analytics para Firebase (pantallas y eventos, sin ID de publicidad) → Análisis. No se comparte. |
| Fotos, contactos, pagos, mensajes | **No.** La foto del corte (CUT-2) se queda en el teléfono del cliente y nunca se envía, así que para Play no es un dato «recopilado». |
| Publicidad | No. |

### Público objetivo y contenido (decidido el 9 dic)
- **Edad mínima: 13 años.** En Play Console → Público objetivo marca solo **13-15, 16-17 y 18+**. No marques menores de 13: la app entraría en la Política de Familias.
- ¿Atrae a niños? **No.**
- El aviso de Ordo (sección 11) ya lo dice: de 13 a 17 con permiso del padre, madre o tutor. Conviene que el abogado lo revise.

## Lista final antes de subir
- [ ] L1 hecho y `./gradlew :app:assembleRelease` apunta al proyecto real.
- [ ] Reglas e índices publicados (`firebase deploy --only firestore`).
- [ ] App Check (V3) en modo monitor una semana y luego exigido.
- [ ] Páginas publicadas y enlaces en Play Console.
- [ ] `versionCode` subido en `app/build.gradle.kts` en cada envío.
