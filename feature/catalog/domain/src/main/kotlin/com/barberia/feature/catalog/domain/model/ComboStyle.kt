package com.barberia.feature.catalog.domain.model

/**
 * CB-1: en un combo («Corte y barba») el cliente elige primero el corte y luego la barba. Se guarda como un solo
 * estilo, «Mid Fade + Full Beard», para que la cita, la agenda y las estadísticas sigan con un texto.
 */
object ComboStyle {
    const val SEP = " + "

    /** Es barba si el catálogo la tiene en una categoría de barba; lo escrito a mano cuenta como corte. */
    fun isBeard(style: String): Boolean {
        val cut = Haircuts.byName(style) ?: return false
        return Haircuts.categories.any { it.id in Haircuts.beardCategoryIds && cut.id in it.cutIds }
    }

    /** (cortes, barbas) en el orden en que el dueño los puso. */
    fun split(offered: List<String>): Pair<List<String>, List<String>> = offered.partition { !isBeard(it) }

    fun join(hair: String?, beard: String?): String? = listOfNotNull(hair, beard).joinToString(SEP).ifEmpty { null }

    /** (corte, barba) de un estilo guardado; uno suelto va del lado que le toca. */
    fun parts(style: String?, offered: List<String>): Pair<String?, String?> {
        if (style == null) return null to null
        if (style !in offered && SEP in style) return style.substringBefore(SEP) to style.substringAfter(SEP)
        return if (isBeard(style)) null to style else style to null
    }

    /** R-14 + CB-1: el estilo (o cada parte del combo) debe seguir en el servicio. */
    fun isOffered(style: String, offered: List<String>): Boolean =
        style in offered || (SEP in style && style.split(SEP).all { it in offered })

    /** CB-2: el servicio lleva corte y barba en el nombre («Corte y barba»). */
    fun isComboService(name: String): Boolean = Haircuts.categoriesFor(name).let { c ->
        c.any { it.id in Haircuts.beardCategoryIds } && c.any { it.id !in Haircuts.beardCategoryIds }
    }

    private fun isHairOnly(name: String) = Haircuts.categoriesFor(name).none { it.id in Haircuts.beardCategoryIds }

    /** CB-2: los cortes que la barbería ya ofrece (servicios activos de solo corte), sin repetir; el combo los reusa. */
    fun cutsOffered(services: List<Service>): List<String> = services
        .filter { it.active && isHairOnly(it.name) }
        .flatMap { it.styles }
        .filterNot(::isBeard)
        .distinctBy { it.trim().lowercase() }
}
