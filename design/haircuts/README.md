# Haircut Icons · estilo geométrico (v3)

Son 161 cortes en 13 categorías, cada uno en dos tamaños, con los **mismos nombres en iOS y Android**: `cut_<id>_sm` / `cut_<id>_lg`.

| Variante | Uso | Tamaño base |
|---|---|---|
| `cut_<id>_sm` | Celda del grid | 80 pt/dp |
| `cut_<id>_lg` | Detalle / bottom sheet | 184 pt/dp |

Cómo se leen los iconos: negro es el cabello completo, los 3 grises son los escalones del rebaje, color piel es rasurado, y la rayita naranja marca a qué altura empieza el fade, taper o undercut.

## Contenido
- `svg/`: los SVG originales. Todo lo demás sale de aquí.
- `ios/HaircutIcons.xcassets`: arrástralo a Xcode. Trae una carpeta por categoría, sin namespace, así que los nombres quedan planos. Cada imageset tiene `preserves-vector-representation` y `template-rendering-intent: original`, así que no se tiñe.
- `android/drawable/`: cópialos a `res/drawable/`. Usan `<clip-path>` (API 21+) y no llevan transparencias en los rellenos.
- `haircut_catalog.json`: el catálogo compartido, con las categorías (orden incluido) y los cortes (id, nombre, descripción, largo arriba, lados, categorías y assets). Un corte puede estar en dos categorías, por ejemplo `curly_taper` en Taper y en Rizado. Úsalo como fuente única en el módulo KMP.

## Uso
SwiftUI: `Image(cut.assets.small).resizable().scaledToFit().frame(width: 80, height: 80)`
Compose: `Image(painterResource(R.drawable.cut_mid_skin_fade_sm), contentDescription = cut.name)`

## Cambio respecto a v2
Los iconos de fade ahora salen del mismo generador que el resto, y el prefijo cambió de `fade_` a `cut_`. Por ejemplo, `fade_mid_skin_sm` ahora es `cut_mid_skin_fade_sm`. Si ya habían integrado la v2, hay que reemplazar los assets y las referencias.
