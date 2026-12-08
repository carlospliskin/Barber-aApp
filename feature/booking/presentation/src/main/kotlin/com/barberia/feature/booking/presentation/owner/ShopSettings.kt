package com.barberia.feature.booking.presentation.owner

import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Create
import androidx.compose.material.icons.filled.DateRange
import androidx.compose.material.icons.filled.Favorite
import androidx.compose.material.icons.filled.LocationOn
import androidx.compose.material.icons.filled.Star
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.res.stringResource
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.barberia.core.designsystem.component.BarberSettingsDivider
import com.barberia.core.designsystem.component.BarberSettingsGroup
import com.barberia.core.designsystem.component.BarberSettingsRow
import com.barberia.core.designsystem.component.BarberSheet
import com.barberia.feature.booking.presentation.R
import org.koin.androidx.compose.koinViewModel

private enum class ShopSetting { PLAN, LOCATION, REWARDS, THEME, ZONE }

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
    locationVm: ShopLocationViewModel = koinViewModel()
) {
    var open by rememberSaveable { mutableStateOf<ShopSetting?>(null) }
    val license by licenseVm.state.collectAsStateWithLifecycle()
    val rewards by rewardsVm.state.collectAsStateWithLifecycle()
    val theme by themeVm.state.collectAsStateWithLifecycle()
    val zone by zoneVm.state.collectAsStateWithLifecycle()
    val location by locationVm.state.collectAsStateWithLifecycle()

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
    }

    open?.let { setting ->
        BarberSheet(onDismiss = { open = null }) {
            when (setting) {
                ShopSetting.PLAN -> ShopLicenseCard(always = true, viewModel = licenseVm)
                ShopSetting.LOCATION -> ShopLocationCard(viewModel = locationVm)
                ShopSetting.REWARDS -> ShopRewardsCard(viewModel = rewardsVm)
                ShopSetting.THEME -> ShopThemeCard(viewModel = themeVm)
                ShopSetting.ZONE -> ShopZoneCard(viewModel = zoneVm)
            }
        }
    }
}
