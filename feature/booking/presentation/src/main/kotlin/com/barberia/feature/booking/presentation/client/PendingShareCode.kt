package com.barberia.feature.booking.presentation.client

import com.barberia.feature.booking.domain.usecase.ShareCodes
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

/**
 * Q-R: código que llegó por un enlace (`barberia://unirse?c=`) al abrir la app. Lo guarda MainActivity y lo usa
 * el home del cliente una sola vez (si todavía no hay sesión, espera a que entre).
 */
class PendingShareCode {
    private val _code = MutableStateFlow<String?>(null)
    val code: StateFlow<String?> = _code.asStateFlow()

    fun offer(text: String) {
        ShareCodes.fromScan(text)?.let { _code.value = it }
    }

    fun consume(): String? = _code.value.also { _code.value = null }
}
