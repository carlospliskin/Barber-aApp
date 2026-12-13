package com.barberia.feature.news.presentation

import com.barberia.feature.news.domain.DeleteNewsUseCase
import com.barberia.feature.news.domain.MarkNewsSeenUseCase
import com.barberia.feature.news.domain.ObserveNewsUseCase
import com.barberia.feature.news.domain.PublishNewsUseCase
import java.util.UUID
import org.koin.core.module.dsl.factoryOf
import org.koin.core.module.dsl.viewModelOf
import org.koin.dsl.module

val newsPresentationModule = module {
    factoryOf(::ObserveNewsUseCase)
    factoryOf(::MarkNewsSeenUseCase)
    factory { PublishNewsUseCase(get(), get()) { UUID.randomUUID().toString().take(12) } }
    factoryOf(::DeleteNewsUseCase)
    viewModelOf(::NewsViewModel)
    viewModelOf(::VendorNewsViewModel)
}
