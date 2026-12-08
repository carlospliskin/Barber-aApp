package com.barberia.app.telemetry

import android.content.Context
import android.os.Bundle
import android.util.Log
import com.barberia.core.common.TrackEvent
import com.barberia.core.common.Tracking
import com.barberia.feature.auth.domain.model.AuthUser
import com.google.firebase.analytics.FirebaseAnalytics
import com.google.firebase.crashlytics.FirebaseCrashlytics

/** AN-1: "com.barberia.app.navigation.HomeDest/{mode}" → "Home". Sin argumentos: podrían llevar ids. */
fun screenName(route: String?): String? =
    route?.substringBefore('/')?.substringBefore('?')?.substringAfterLast('.')?.removeSuffix("Dest")?.takeIf { it.isNotBlank() }

/**
 * AN-1 / CR-1: conecta [Tracking] con Firebase Analytics y deja en Crashlytics quién tuvo el error (uid y rol,
 * nunca correo ni teléfono). Solo en release; en debug y QA los eventos van a logcat y no se manda nada.
 */
class Telemetry(context: Context, private val enabled: Boolean) {
    private val analytics: FirebaseAnalytics? =
        if (enabled) runCatching { FirebaseAnalytics.getInstance(context) }.getOrNull() else null

    fun install() {
        analytics?.setAnalyticsCollectionEnabled(true)
        Tracking.sink = analytics?.let { a -> { e: TrackEvent -> a.logEvent(e.name, e.toBundle()) } }
            ?: { e -> Log.d(TAG, "evento ${e.name} ${e.params}") }
    }

    fun screen(route: String?) {
        val name = screenName(route) ?: return
        analytics?.logEvent(
            FirebaseAnalytics.Event.SCREEN_VIEW,
            Bundle().apply {
                putString(FirebaseAnalytics.Param.SCREEN_NAME, name)
                putString(FirebaseAnalytics.Param.SCREEN_CLASS, name)
            }
        ) ?: Log.d(TAG, "pantalla $name")
        if (enabled) FirebaseCrashlytics.getInstance().log("pantalla $name")
    }

    fun user(user: AuthUser?) {
        val role = user?.staffRole?.name?.lowercase() ?: if (user != null) "client" else "signed_out"
        analytics?.apply {
            setUserId(user?.uid)
            setUserProperty("role", role)
        }
        if (enabled) {
            FirebaseCrashlytics.getInstance().apply {
                setUserId(user?.uid.orEmpty())
                setCustomKey("role", role)
                setCustomKey("tenant", user?.staffTenantId.orEmpty())
            }
        }
    }

    private companion object {
        const val TAG = "Barberia"
    }
}

private fun TrackEvent.toBundle() = Bundle().apply {
    params.forEach { (k, v) ->
        when (v) {
            is Double -> putDouble(k, v)
            is Long -> putLong(k, v)
            is Int -> putLong(k, v.toLong())
            else -> putString(k, v.toString())
        }
    }
}
