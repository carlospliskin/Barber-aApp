package com.barberia.feature.catalog.domain.model

/**
 * Primeros pasos del dueño: lo que casi toda barbería ofrece, para elegir con un toque en vez de escribirlo.
 * Precios de referencia en pesos (MX); el dueño los ajusta después. Todos pasan las reglas de `CatalogEditor`.
 */
object ServiceSuggestions {
    val ALL: List<ServiceDraft> = listOf(
        // SVC-1: un solo «Corte»; el fade, taper, clásico… son sus estilos (antes «Degradado» era otro servicio).
        ServiceDraft("Corte", 30, Money.pesos(150)),
        ServiceDraft("Barba", 20, Money.pesos(100)),
        ServiceDraft("Corte y barba", 50, Money.pesos(230)),
        ServiceDraft("Afeitado con toalla caliente", 30, Money.pesos(150)),
        ServiceDraft("Corte de niño", 25, Money.pesos(120)),
        ServiceDraft("Cejas", 10, Money.pesos(50)),
        ServiceDraft("Diseño o líneas", 15, Money.pesos(60)),
        ServiceDraft("Mascarilla facial", 15, Money.pesos(80)),
        ServiceDraft("Tinte de barba", 30, Money.pesos(150))
    )
}
