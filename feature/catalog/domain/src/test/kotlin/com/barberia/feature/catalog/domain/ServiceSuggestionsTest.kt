package com.barberia.feature.catalog.domain

import com.barberia.core.common.AppResult
import com.barberia.feature.catalog.domain.editor.CatalogEditor
import com.barberia.feature.catalog.domain.model.Catalog
import com.barberia.feature.catalog.domain.model.CatalogError
import com.barberia.feature.catalog.domain.model.CatalogFailure
import com.barberia.feature.catalog.domain.model.Money
import com.barberia.feature.catalog.domain.model.Service
import com.barberia.feature.catalog.domain.model.ServiceSuggestions
import com.barberia.feature.catalog.domain.testing.FakeCatalogRepository
import com.barberia.feature.catalog.domain.usecase.AddServicesUseCase
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

/** Primeros pasos: el dueño elige de una lista qué ofrece en vez de escribir cada servicio. */
class ServiceSuggestionsTest {
    private var n = 0
    private val editor = CatalogEditor { "s${++n}" }

    @Test fun `SVC-1 un solo corte en la lista (el fade, taper, etc son sus estilos, no otro servicio)`() {
        val names = ServiceSuggestions.ALL.map { it.name }
        assertEquals("Corte", names.first())
        assertTrue(names.none { "fade" in it.lowercase() || "degradado" in it.lowercase() || it == "Corte clásico" })
    }

    @Test fun `todas las sugerencias pasan las reglas del editor y no se repiten`() {
        assertTrue(ServiceSuggestions.ALL.size >= 8)
        assertEquals(ServiceSuggestions.ALL.size, ServiceSuggestions.ALL.map { it.name.lowercase() }.toSet().size)
        var catalog = Catalog.empty()
        ServiceSuggestions.ALL.forEach { draft ->
            val r = editor.addService(catalog, draft)
            assertTrue("${draft.name}: $r", r is AppResult.Success)
            catalog = (r as AppResult.Success).value
        }
    }

    @Test fun `agrega las elegidas en un solo guardado`() = runTest {
        val repo = FakeCatalogRepository()
        val picked = ServiceSuggestions.ALL.take(3)
        val r = AddServicesUseCase(repo, editor)("t1", picked)
        assertTrue(r is AppResult.Success)
        assertEquals(picked.map { it.name }, repo.stored.value.services.map { it.name })
        assertEquals(1, repo.edits)
    }

    @Test fun `las que ya ofrece se saltan sin fallar`() = runTest {
        val first = ServiceSuggestions.ALL.first()
        val repo = FakeCatalogRepository(Catalog(listOf(Service("x", first.name.uppercase(), 30, Money(1))), emptyList(), 1))
        val r = AddServicesUseCase(repo, editor)("t1", ServiceSuggestions.ALL.take(2))
        assertTrue(r is AppResult.Success)
        assertEquals(2, repo.stored.value.services.size)
    }

    @Test fun `sin lugar en el catalogo no se guarda ninguna`() = runTest {
        val full = (1..CatalogEditor.MAX_SERVICES).map { Service("f$it", "Servicio $it", 30, Money(1)) }
        val repo = FakeCatalogRepository(Catalog(full, emptyList(), 1))
        val r = AddServicesUseCase(repo, editor)("t1", ServiceSuggestions.ALL.take(2))
        assertEquals(AppResult.Failure(CatalogFailure.Validation(setOf(CatalogError.TOO_MANY_ITEMS))), r)
        assertEquals(1, repo.stored.value.version)
    }
}
