package com.barberia.feature.shop.presentation.owner

import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Call
import androidx.compose.material.icons.filled.Create
import androidx.compose.material.icons.filled.DateRange
import androidx.compose.material.icons.filled.Favorite
import androidx.compose.material.icons.filled.LocationOn
import androidx.compose.material.icons.filled.Share
import androidx.compose.material.icons.filled.Star
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.barberia.core.designsystem.component.BarberSettingsDivider
import com.barberia.core.designsystem.component.BarberSettingsGroup
import com.barberia.core.designsystem.component.BarberSettingsRow
import com.barberia.core.designsystem.component.BarberSheet
import com.barberia.feature.booking.presentation.R
import org.koin.androidx.compose.koinViewModel

private enum class ShopSetting { PLAN, LOCATION, REWARDS, LIMIT, THEME, ZONE, RECOMMEND }

/**
 * R-9: "Tu barbería" en Ajustes como lista: cada renglón dice cómo está (plan, premios, colores, zona) y abre su
 * editor en una hoja. Usa los mismos ViewModels que las tarjetas, así el resumen cambia en cuanto se guarda.
 */
@Composable
fun ShopSettingsSection(
    title: String,
    licenseVm: ShopLicenseViewModel = koinViewModel(),
    rewardsVm: ShopRewardsViewModel = koinViewModel(),
    themeVm: ShopThemeViewModel = koinViewModel(),
    zoneVm: ShopZoneViewModel = koinViewModel(),
    locationVm: ShopLocationViewModel = koinViewModel(),
    limitVm: ShopBookingLimitViewModel = koinViewModel(),
    shareVm: ShareCodeViewModel = koinViewModel()
) {
    var open by rememberSaveable { mutableStateOf<ShopSetting?>(null) }
    val license by licenseVm.state.collectAsStateWithLifecycle()
    val rewards by rewardsVm.state.collectAsStateWithLifecycle()
    val theme by themeVm.state.collectAsStateWithLifecycle()
    val zone by zoneVm.state.collectAsStateWithLifecycle()
    val location by locationVm.state.collectAsStateWithLifecycle()
    val limit by limitVm.state.collectAsStateWithLifecycle()
    val share by shareVm.state.collectAsStateWithLifecycle()
    // SOP-2: «Hablar con soporte» desde la lista abre WhatsApp aunque «Tu plan» no esté abierto.
    val context = androidx.compose.ui.platform.LocalContext.current
    val supportMessage = stringResource(R.string.license_contact_message)
    if (open != ShopSetting.PLAN) {
        com.barberia.core.mvi.CollectEffects(licenseVm.effects) { effect -> openSupport(context, effect, supportMessage) }
    }

    BarberSettingsGroup(title) {
        license.status?.let { status ->
            BarberSettingsRow(Icons.Filled.Star, stringResource(R.string.license_title), {
                open = ShopSetting.PLAN
            }, status.headline(license.license))
            BarberSettingsDivider()
        }
        if (location.loaded) {
            BarberSettingsRow(
                Icons.Filled.LocationOn,
                stringResource(R.string.location_title),
                { open = ShopSetting.LOCATION },
                location.current?.address ?: stringResource(R.string.location_summary_empty)
            )
            BarberSettingsDivider()
        }
        rewards.current?.let { r ->
            val reward = r.reward.ifBlank { stringResource(R.string.loyalty_default_reward) }
            BarberSettingsRow(
                Icons.Filled.Favorite,
                stringResource(R.string.rewards_title),
                { open = ShopSetting.REWARDS },
                if (r.enabled) stringResource(R.string.rewards_summary, r.visits, reward) else stringResource(R.string.rewards_summary_off)
            )
            BarberSettingsDivider()
        }
        // MAX-1: cuántas citas activas puede tener cada cliente.
        limit.limit?.let { n ->
            BarberSettingsRow(
                Icons.Filled.DateRange,
                stringResource(R.string.limit_title),
                { open = ShopSetting.LIMIT },
                pluralStringResource(R.plurals.limit_summary, n, n)
            )
            BarberSettingsDivider()
        }
        BarberSettingsRow(
            Icons.Filled.Create,
            stringResource(R.string.shop_settings_theme),
            { open = ShopSetting.THEME },
            theme.theme?.let { stringResource(it.nameRes()) }
        )
        BarberSettingsDivider()
        BarberSettingsRow(Icons.Filled.DateRange, stringResource(R.string.shop_settings_zone), {
            open = ShopSetting.ZONE
        }, zone.zone?.label())
        // SOP-2: soporte por WhatsApp a la mano (antes solo dentro de «Tu plan»).
        if (license.status != null) {
            BarberSettingsDivider()
            BarberSettingsRow(Icons.Filled.Call, stringResource(R.string.support_title), {
                licenseVm.onIntent(ShopLicenseIntent.ContactSupport)
            }, stringResource(R.string.support_summary))
        }
        // REF-1: recomendar la app a otro dueño con el mismo código de la barbería
        share.code?.let { code ->
            BarberSettingsDivider()
            BarberSettingsRow(Icons.Filled.Share, stringResource(R.string.recommend_title), {
                open = ShopSetting.RECOMMEND
            }, stringResource(R.string.recommend_summary, code))
        }
    }

    open?.let { setting ->
        BarberSheet(onDismiss = { open = null }) {
            when (setting) {
                ShopSetting.PLAN -> ShopLicenseCard(always = true, viewModel = licenseVm)
                ShopSetting.LOCATION -> ShopLocationCard(viewModel = locationVm)
                ShopSetting.REWARDS -> ShopRewardsCard(viewModel = rewardsVm)
                ShopSetting.LIMIT -> ShopBookingLimitCard(viewModel = limitVm)
                ShopSetting.THEME -> ShopThemeCard(viewModel = themeVm)
                ShopSetting.ZONE -> ShopZoneCard(viewModel = zoneVm)
                ShopSetting.RECOMMEND -> share.code?.let { RecommendAppCard(it) }
            }
        }
    }
}

/** REF-1: el dueño recomienda la app; el código es el de su barbería. Mes gratis a los dos al primer pago del otro. */
@Composable
private fun RecommendAppCard(code: String) {
    val context = androidx.compose.ui.platform.LocalContext.current
    val message = stringResource(R.string.recommend_message, code, com.barberia.feature.booking.domain.usecase.ShareCodes.PLAY_LINK)
    androidx.compose.foundation.layout.Column(verticalArrangement = androidx.compose.foundation.layout.Arrangement.spacedBy(12.dp)) {
        androidx.compose.material3.Text(
            stringResource(R.string.recommend_title),
            style = androidx.compose.material3.MaterialTheme.typography.titleMedium
        )
        androidx.compose.material3.Text(stringResource(R.string.recommend_how))
        androidx.compose.material3.Text(
            code,
            style = androidx.compose.material3.MaterialTheme.typography.headlineMedium,
            letterSpacing = 5.sp,
            color = androidx.compose.material3.MaterialTheme.colorScheme.primary
        )
        com.barberia.core.designsystem.component.BarberButton(stringResource(R.string.booking_share_whatsapp), {
            com.barberia.feature.booking.presentation.common.shareWhatsApp(context, message)
        })
    }
}
