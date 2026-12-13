# GAME-1 · Jueguito para clientes

> ✅ **Hecho el 13 dic** (memorama, módulo `feature:game`). Lo que sigue abierto: el atajo a reservar (abajo, «Por decidir»).

**Para qué:** que el cliente abra la app y se entretenga (por ejemplo, mientras espera su turno). **Solo para
entretener:** no da premios, sellos, descuentos ni nada canjeable.

## Requerimientos

1. **Cero costo en Firebase.** El juego no lee ni escribe en Firestore ni en ningún servicio. Funciona sin internet.
   No mueve la cuota de la capa gratuita (~31 barberías, HOJA_DE_RUTA).
2. **Sin premios.** Nada que se gane en el juego cambia sellos, citas, precios ni la ficha del cliente.
3. **Sin descargas.** Usa lo que la app ya trae: los 161 íconos de cortes y los 32 de barbas (`Haircuts.kt`,
   `HaircutIcons.kt`) y los colores del tema de la barbería.
4. **Récord solo en el teléfono.** El mejor puntaje se guarda en DataStore; se pierde si desinstala la app.
5. **Dónde aparece:**
   - Una tarjeta discreta «¿Esperando tu turno? Juega» en el inicio del cliente **el día de su cita**.
   - Y siempre en Perfil → «Jugar».
   - Nunca tapa la cita, el aviso de llegada ni la calificación.
6. **Partidas cortas:** de 30 a 90 segundos, de un toque para empezar, y se puede salir en cualquier momento sin
   perder nada de la app.
7. **Solo el cliente.** El dueño y el barbero no lo ven en su app.
8. **Accesible:** se juega con toques (sin arrastrar fino), textos en `strings.xml`, botones de
   `core.designsystem.tap`, y respeta el modo oscuro y los 6 temas.
9. **Calidad:** TDD. La lógica del juego (barajar, puntaje, fin de partida) es Kotlin puro, con tests y un
   reloj/azar inyectados. Un flujo de Maestro abre el juego y juega una partida.

## Ideas (elegir una para empezar)

| Juego | Cómo se juega | Por qué |
|---|---|---|
| **A · Memorama de cortes** ⭐ | 12 cartas boca abajo (6 pares de íconos de cortes/barbas); voltea dos, si son iguales se quedan. Puntaje: menos movimientos y menos tiempo. | El más fácil de entender para cualquier edad; usa los íconos que ya existen. |
| **B · ¿Qué corte es?** | Sale un ícono y 4 nombres («Low Fade», «Mid Fade», «Buzz Cut»…); 60 s para acertar los más posibles. | Además de entretener, el cliente aprende los nombres y luego pide su corte más fácil. |
| **C · Barbero veloz** | Llegan clientes con un corte pedido; toca el corte correcto antes de que se acabe su paciencia. Cada nivel va más rápido. | El más «videojuego»; más trabajo de animación. |

**Recomendación:** empezar con **A (memorama)**. Es el más sencillo de hacer y de jugar. **B** sale casi gratis
después, porque usa los mismos íconos y la misma pantalla de juego.

## Memorama de cortes · requerimiento detallado (elegido el 12 dic)

### Cómo se juega

1. El cliente elige el nivel y aparecen las cartas boca abajo, con el dorso del color de su barbería.
2. Toca una carta: se voltea y muestra un corte o una barba.
3. Toca otra:
   - **Si son iguales:** se quedan boca arriba con el **nombre del corte** debajo («Low Fade») y vibra corto.
   - **Si no:** las dos se ven 0.8 s y se vuelven a voltear.
4. Cuando encuentra todos los pares, termina la partida.

### Niveles

| Nivel | Tablero | Pares | Qué cartas salen |
|---|---|---|---|
| Fácil | 3 × 4 | 6 | Muy distintas: un corte por categoría (Fade, clásico, rizado, barba…) |
| Normal | 4 × 4 | 8 | Cortes populares de categorías distintas |
| Difícil | 4 × 5 | 10 | Puede haber parecidos (Low / Mid / High Fade): hay que fijarse |

Las cartas salen al azar en cada partida, de los 161 cortes y 32 barbas que ya trae la app. En Fácil y Normal
**nunca** salen dos cortes que se vean casi iguales.

### Puntaje y récord

- Se cuentan **movimientos** (cada par de cartas volteadas) y **tiempo**.
- Al final, de 1 a 3 estrellas según los movimientos.
  - Fácil: ≤ 9 movimientos ★★★, ≤ 13 ★★, el resto ★.
  - Los otros niveles igual, en proporción a sus pares.
- **Récord por nivel:** menos movimientos; si empatan, menos tiempo. Se guarda solo en el teléfono.
- Pantalla final:
  - «¡Listo! 11 movimientos · 0:48 · ★★».
  - Si es récord, «¡Nuevo récord!».
  - Botones «Otra vez» y «Salir».

### Reglas de uso (para que no se rompa)

- Mientras dos cartas distintas están a la vista, los toques no hacen nada (TAP-1). Tampoco hacen nada los toques
  en una carta ya volteada o ya encontrada.
- **Salir de la app pausa el reloj;** al volver sigue la misma partida.
- **Girar la pantalla no la pierde.**
- «Salir» a media partida no pregunta nada: solo era un juego.
- Sin sonido. La vibración sigue el ajuste del teléfono.

### Dónde está

- **Inicio del cliente:** tarjeta pequeña «¿Esperando tu turno? Juega memorama».
  - Solo el día de su cita.
  - Debajo de la cita y de la calificación, nunca encima.
- **Perfil → «Jugar memorama»:** siempre.
- **El dueño y el barbero no lo ven.**

### Accesibilidad y tamaños

- **Cartas grandes:** mínimo 64 dp. En tableta, el tablero se centra con un ancho máximo.
- **Lector de pantalla:** cada carta se anuncia como «Carta 3, boca abajo» o «Carta 3, Low Fade, encontrada».
- **Temas:** funciona en los 6 temas y en modo oscuro.
- **Textos y botones:** textos en `strings.xml`; botones de `core.designsystem.tap`.

### Cómo se construye (para la IA o el desarrollador)

- **Módulo nuevo `feature:game`.**
  - `domain`, Kotlin puro:
    - `MemoryGame`: reparte, voltea, compara, cuenta y dice si terminó, con azar y reloj inyectados.
    - `PickCards`: elige cartas que se distingan según el nivel.
    - `BestScoreStore` (interfaz).
  - `data`: DataStore para el récord, sin Firebase.
  - `presentation`: `MemoryViewModel` (MVI).
- **No depende de Firebase** y no agrega nada a las reglas de Firestore.
- Ruta nueva en la navegación del cliente; regenerar `docs/APP_MAP.md`.

### Pruebas (TDD, primero el test)

- **Dominio:**
  - reparte el número de pares del nivel, cada carta dos veces;
  - el par queda encontrado y uno distinto se vuelve a voltear;
  - los toques bloqueados no cuentan;
  - termina con el último par;
  - movimientos y estrellas;
  - el récord solo se guarda si mejora;
  - en Fácil y Normal no salen dos parecidos.
- **ViewModel:** pausa y reanuda el reloj; «Otra vez» reparte de nuevo; sobrevive a girar la pantalla.
- **Pantalla (Robolectric):** el tablero de cada nivel, la pantalla final y la accesibilidad.
- **Maestro:** abrir el juego desde Perfil y terminar una partida de Fácil. Se usa un reparto fijo, porque la
  semilla del azar solo se puede fijar en debug y QA.
- **Lecturas:** `scripts/lecturas.sh` debe dar **0 lecturas** en el recorrido del juego.

### Criterios de aceptación

- [x] Se juega completo sin internet.
- [x] 0 lecturas y 0 escrituras de Firestore.
- [x] Una partida de Fácil dura menos de 90 s para alguien que ya sabe jugar (Maestro la termina en ~30 s).
- [x] Ningún toque rápido voltea 3 cartas ni cuenta doble.
- [x] El récord sobrevive a cerrar la app y desaparece al desinstalarla (DataStore).
- [x] No aparece en la app del dueño ni del barbero.

### Por decidir (Carlos)

- **¿Atajo a reservar?** En la pantalla final, «¿Te gustó el Low Fade? Resérvalo» llevaría a reservar con ese corte
  ya elegido. No regala nada, pero mezcla juego y venta. Por defecto: **no**.

## Fuera de alcance

- Premios, sellos o descuentos.
- Tablas de puntajes entre clientes (necesitarían Firestore).
- Sonido obligatorio: si se agrega, debe ir apagado por defecto.
- Anuncios.
