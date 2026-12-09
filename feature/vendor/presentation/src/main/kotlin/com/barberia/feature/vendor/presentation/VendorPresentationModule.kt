package com.barberia.feature.vendor.presentation

import com.barberia.feature.vendor.domain.ActivateLicenseUseCase
import com.barberia.feature.vendor.domain.GetVendorContactUseCase
import com.barberia.feature.vendor.domain.IsVendorUseCase
import com.barberia.feature.vendor.domain.LoadVendorPanelUseCase
import com.barberia.feature.vendor.domain.ResumeLicenseUseCase
import com.barberia.feature.vendor.domain.SaveVendorContactUseCase
import com.barberia.feature.vendor.domain.SuspendLicenseUseCase
import org.koin.core.module.dsl.factoryOf
import org.koin.core.module.dsl.viewModelOf
import org.koin.dsl.module

val vendorPresentationModule = module {
    factoryOf(::IsVendorUseCase)
    factory { LoadVendorPanelUseCase(get(), get()) }
    factoryOf(::ActivateLicenseUseCase)
    factoryOf(::SuspendLicenseUseCase)
    factoryOf(::ResumeLicenseUseCase)
    factory { com.barberia.feature.vendor.domain.GiveReferralMonthUseCase(get(), get()) } // REF-1
    viewModelOf(::VendorViewModel)
    viewModelOf(::VendorAccessViewModel)
    factoryOf(::GetVendorContactUseCase) // LIC-3
    factoryOf(::SaveVendorContactUseCase)
    viewModelOf(::VendorContactViewModel)
}
