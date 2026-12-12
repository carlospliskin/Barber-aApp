# GAME-1 · Jueguito para clientes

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

## Fuera de alcance

- Premios, sellos o descuentos.
- Tablas de puntajes entre clientes (necesitarían Firestore).
- Sonido obligatorio: si se agrega, debe ir apagado por defecto.
- Anuncios.
