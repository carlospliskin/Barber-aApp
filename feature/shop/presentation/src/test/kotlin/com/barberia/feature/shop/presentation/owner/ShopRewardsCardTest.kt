package com.barberia.feature.shop.presentation.owner

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.ui.Modifier
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import com.barberia.core.designsystem.theme.BarberTheme
import com.barberia.core.session.ObserveSessionUserUseCase
import com.barberia.core.session.StaffRole
import com.barberia.core.session.testing.FakeUserSession
import com.barberia.core.session.testing.user
import com.barberia.feature.booking.domain.model.Barbershop
import com.barberia.feature.booking.domain.model.ShopRewards
import com.barberia.feature.booking.domain.testing.FakeBookingRepository
import com.barberia.feature.booking.domain.usecase.ChangeShopRewardsUseCase
import com.barberia.feature.booking.domain.usecase.GetBarbershopUseCase
import com.barberia.feature.booking.presentation.R
import java.time.ZoneId
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import org.robolectric.annotation.Config

/** RW-3: la tarjeta de premios enseña cómo la ve el cliente y deja elegir el premio a un toque. */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36], qualifiers = "w360dp-h800dp-xxhdpi")
class ShopRewardsCardTest {
    @get:Rule val compose = createComposeRule()

    private fun text(id: Int, vararg args: Any) = RuntimeEnvironment.getApplication().getString(id, *args)

    private val repo = FakeBookingRepository().apply {
        barbershops["t1"] = Barbershop("t1", "Gold", ZoneId.of("America/Mexico_City"), null, rewards = ShopRewards(true, 6, "Corte gratis"))
    }

    private val vm = ShopRewardsViewModel(
        ObserveSessionUserUseCase(FakeUserSession(user(StaffRole.OWNER).copy(staffTenantId = "t1"))),
        GetBarbershopUseCase(repo),
        ChangeShopRewardsUseCase(repo)
    )

    @Test fun `RW-3 muestra la vista previa del cliente y un premio sugerido se elige a un toque`() {
        compose.setContent { BarberTheme { Column(Modifier.verticalScroll(rememberScrollState())) { ShopRewardsCard(viewModel = vm) } } }
        compose.onNodeWithText(text(R.string.rewards_preview_title).uppercase()).assertExists()
        compose.onNodeWithText(text(R.string.rewards_preview_progress, 6, "Corte gratis")).assertExists()
        compose.onNodeWithText(text(R.string.rewards_quick_beard)).performScrollTo().performClick()
        assertEquals(text(R.string.rewards_quick_beard), vm.state.value.draft.reward)
    }
}
