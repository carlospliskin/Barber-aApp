package com.barberia.feature.auth.domain.model

/**
 * TERMS-1: versión de los términos y del aviso de privacidad que acepta el dueño al crear su barbería.
 * Se guarda en `tenants/{uid}.acceptedTerms` con la hora del servidor (prueba legal de que aceptó).
 * Cuando cambien los textos publicados, sube la fecha.
 */
object LegalTerms {
    const val VERSION = "2026-12-14"
}
