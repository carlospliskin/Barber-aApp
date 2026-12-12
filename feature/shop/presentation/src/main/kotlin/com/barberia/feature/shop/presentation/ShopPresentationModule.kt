package com.barberia.feature.shop.presentation

import com.barberia.feature.shop.presentation.clients.ClientsViewModel
import com.barberia.feature.shop.presentation.inventory.InventoryViewModel
import com.barberia.feature.shop.presentation.owner.ShareCodeViewModel
import com.barberia.feature.shop.presentation.owner.ShopBookingLimitViewModel
import com.barberia.feature.shop.presentation.owner.ShopLicenseViewModel
import com.barberia.feature.shop.presentation.owner.ShopLocationViewModel
import com.barberia.feature.shop.presentation.owner.ShopRewardsViewModel
import com.barberia.feature.shop.presentation.owner.ShopThemeViewModel
import com.barberia.feature.shop.presentation.owner.ShopZoneViewModel
import com.barberia.feature.shop.presentation.sales.SalesViewModel
import org.koin.core.module.dsl.viewModelOf
import org.koin.dsl.module

/** AR3: pantallas del dueño. Los casos de uso que usan los registra `bookingPresentationModule`. */
val shopPresentationModule = module {
    viewModelOf(::ClientsViewModel)
    viewModelOf(::ShareCodeViewModel)
    viewModelOf(::ShopLicenseViewModel)
    viewModelOf(::ShopLocationViewModel)
    viewModelOf(::ShopRewardsViewModel)
    viewModelOf(::ShopThemeViewModel)
    viewModelOf(::ShopZoneViewModel)
    viewModelOf(::ShopBookingLimitViewModel) // MAX-1
    viewModelOf(::SalesViewModel)
    viewModelOf(::InventoryViewModel) // INV-1
}
