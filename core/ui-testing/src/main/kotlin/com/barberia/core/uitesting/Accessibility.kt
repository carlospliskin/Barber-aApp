package com.barberia.core.uitesting

import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.semantics.SemanticsNode
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.semantics.getOrNull
import androidx.compose.ui.test.SemanticsNodeInteractionsProvider
import androidx.compose.ui.test.onRoot
import org.junit.Assert.assertTrue

/** Material: área táctil mínima (Compose la agranda sola si lo visible es más chico). */
const val MIN_TOUCH_DP = 48f

/** WCAG 2.2 (2.5.8): lo visible que se toca mide al menos esto. */
const val MIN_VISIBLE_DP = 24f

/**
 * Q5: revisa la pantalla que está dibujada. Todo lo que se puede tocar debe:
 * - tener área táctil de [MIN_TOUCH_DP] y verse de al menos [MIN_VISIBLE_DP] por lado;
 * - tener algo que TalkBack pueda decir (texto, descripción o el texto de un campo).
 *
 * Los chequeos de Google (ATF) no corren con Robolectric; este lee el árbol de semántica de Compose.
 */
fun SemanticsNodeInteractionsProvider.assertAccessible() {
    val problems = mutableListOf<String>()
    fun visit(node: SemanticsNode) {
        if (node.config.contains(SemanticsActions.OnClick)) problems += node.problems()
        node.children.forEach(::visit)
    }
    visit(onRoot().fetchSemanticsNode())
    assertTrue("Accesibilidad:\n" + problems.joinToString("\n"), problems.isEmpty())
}

private fun SemanticsNode.problems(): List<String> {
    val name = label()
    val who = name.ifEmpty { "nodo #$id" }
    val density = layoutInfo.density.density
    val touchW = touchBoundsInRoot.width / density
    val touchH = touchBoundsInRoot.height / density
    val seenW = boundsInRoot.width / density
    val seenH = boundsInRoot.height / density
    return listOfNotNull(
        "«$who» no tiene nombre para TalkBack".takeIf { name.isEmpty() },
        "«$who» se toca en ${touchW.toInt()}×${touchH.toInt()} dp (mínimo ${MIN_TOUCH_DP.toInt()})"
            .takeIf { touchW < MIN_TOUCH_DP || touchH < MIN_TOUCH_DP },
        "«$who» mide ${seenW.toInt()}×${seenH.toInt()} dp (mínimo ${MIN_VISIBLE_DP.toInt()})"
            .takeIf { seenW < MIN_VISIBLE_DP || seenH < MIN_VISIBLE_DP }
    )
}

private fun SemanticsNode.label(): String = listOfNotNull(
    config.getOrNull(SemanticsProperties.ContentDescription)?.joinToString(" "),
    config.getOrNull(SemanticsProperties.Text)?.joinToString(" ") { it.text },
    config.getOrNull(SemanticsProperties.EditableText)?.text
).joinToString(" ").trim()
