# Beard Icons · estilo geométrico (v1)

32 estilos de barba en 3 categorías, en dos tamaños y con los mismos nombres en iOS y Android: `beard_<id>_sm` (80 pt/dp, celda del grid) y `beard_<id>_lg` (184 pt/dp, detalle).

Van de frente, porque una barba se distingue mejor así. Usan los mismos colores que los iconos de cortes: negro para la barba, grises para la barba de pocos días o el desvanecido, y la línea naranja marca el contorno perfilado.

- `ios/BeardIcons.xcassets`: arrástralo a Xcode. Trae una carpeta por categoría, sin namespace, y los iconos no se tiñen.
- `android/drawable/`: cópialos a `res/drawable/`.
- `beard_catalog.json`: el catálogo con categorías, id, nombre, descripción, largo, zona y assets. Tiene el mismo esquema que `haircut_catalog.json`, así que el mismo parser de KMP sirve para los dos.
- `svg/`: los SVG originales.
