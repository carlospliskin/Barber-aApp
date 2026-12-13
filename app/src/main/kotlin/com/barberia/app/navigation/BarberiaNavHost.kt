package com.barberia.app.navigation

import androidx.compose.animation.AnimatedContentTransitionScope
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.navigation.NavController
import androidx.navigation.NavHostController
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.rememberNavController
import androidx.navigation.toRoute
import com.barberia.app.BuildLabel
import com.barberia.app.telemetry.Telemetry
import com.barberia.feature.agenda.presentation.agenda.AgendaRoute
import com.barberia.feature.agenda.presentation.walkin.WalkInRoute
import com.barberia.feature.auth.domain.model.AppMode
import com.barberia.feature.auth.domain.model.SessionDestination
import com.barberia.feature.auth.presentation.account.DeleteAccountRoute
import com.barberia.feature.auth.presentation.google.CompleteProfileRoute
import com.barberia.feature.auth.presentation.login.LoginRoute
import com.barberia.feature.auth.presentation.mode.ModeSelectorRoute
import com.barberia.feature.auth.presentation.register.RegisterRoute
import com.barberia.feature.auth.presentation.session.SessionIntent
import com.barberia.feature.auth.presentation.session.SessionViewModel
import com.barberia.feature.auth.presentation.session.SplashScreen
import com.barberia.feature.booking.presentation.book.BookingPrefill
import com.barberia.feature.booking.presentation.book.BookingRoute
import com.barberia.feature.catalog.presentation.CatalogRoute
import com.barberia.feature.catalog.presentation.CatalogTab
import com.barberia.feature.game.presentation.MemoryRoute
import com.barberia.feature.home.presentation.HomeRoute
import com.barberia.feature.news.domain.NewsAudience
import com.barberia.feature.news.presentation.NewsRoute
import com.barberia.feature.news.presentation.VendorNewsRoute
import com.barberia.feature.shop.presentation.clients.ClientsRoute
import com.barberia.feature.shop.presentation.sales.SalesRoute
import com.barberia.feature.vendor.presentation.VendorRoute
import kotlinx.serialization.Serializable
import org.koin.androidx.compose.koinViewModel
import org.koin.compose.koinInject

@Serializable data object SplashDest

@Serializable data object OfflineDest

@Serializable data object LoginDest

@Serializable data object RegisterDest

@Serializable data object ModeSelectionDest

@Serializable data object CompleteProfileDest

@Serializable data class HomeDest(val mode: AppMode)

@Serializable data object CatalogDest

/** HR-1: el catálogo abierto en Barberos (horarios). */
@Serializable data object CatalogBarbersDest

/** SUG-1: con servicio (y estilo y barbero) para "Reservar lo mismo"; vacío para reservar normal. */
@Serializable data class BookingDest(
    val serviceId: String? = null,
    val style: String? = null,
    val barberId: String? = null,
    val rescheduleId: String? = null,
    /** SRV-2: segundo servicio («Reservar lo mismo»). */
    val secondServiceId: String? = null
)

/** PEND-1: [date] (yyyy-MM-dd) abre la agenda en ese día; null = hoy. */
@Serializable data class AgendaDest(val date: String? = null)

/** INV-1: piezas de los productos (dueño). */
@Serializable data object InventoryDest

/** AG-5: desde un hueco de la agenda llega con el día (ISO), el barbero y la hora; vacío = agendar normal. */
@Serializable data class WalkInDest(
    val date: String? = null,
    val barberId: String? = null,
    val minute: Int = -1,
    /** MOV-1: mover esta cita (con su cliente, servicio y hora de fin). */
    val moveId: String? = null,
    val clientName: String? = null,
    val serviceId: String? = null,
    val endMinute: Int = -1
)

@Serializable data object ClientsDest

@Serializable data object SalesDest // VT-1

@Serializable data object VendorDest

@Serializable data class NewsDest(val audience: NewsAudience) // NEWS-1

@Serializable data object VendorNewsDest // NEWS-1

@Serializable data object GameDest // GAME-1

@Serializable data object DeleteAccountDest

/**
 * La sesión manda: cuando cambia el destino (login, registro, elegir modo, cerrar sesión, sesión
 * restaurada tras la muerte del proceso) se navega y se limpia el back stack.
 */
@Composable
fun BarberiaNavHost(navController: NavHostController = rememberNavController(), session: SessionViewModel = koinViewModel()) {
    val state by session.state.collectAsStateWithLifecycle()

    LaunchedEffect(state.destination) {
        state.destination?.let { navController.navigateToSession(it) }
    }
    // AN-1: cada pantalla vista (nombre corto, sin argumentos) va a Analytics.
    val telemetry: Telemetry = koinInject()
    DisposableEffect(navController) {
        val listener = NavController.OnDestinationChangedListener { _, destination, _ -> telemetry.screen(destination.route) }
        navController.addOnDestinationChangedListener(listener)
        onDispose { navController.removeOnDestinationChangedListener(listener) }
    }

    // NAV-1: deslizar corto en vez del fundido de 700 ms por defecto (las dos pantallas oscuras se encimaban al volver).
    NavHost(
        navController = navController,
        startDestination = SplashDest,
        enterTransition = { slideIntoContainer(AnimatedContentTransitionScope.SlideDirection.Start, tween(NAV_MS)) },
        exitTransition = {
            slideOutOfContainer(AnimatedContentTransitionScope.SlideDirection.Start, tween(NAV_MS)) { it / 4 } + fadeOut(tween(NAV_MS))
        },
        popEnterTransition = {
            slideIntoContainer(AnimatedContentTransitionScope.SlideDirection.End, tween(NAV_MS)) { it / 4 } + fadeIn(tween(NAV_MS))
        },
        popExitTransition = { slideOutOfContainer(AnimatedContentTransitionScope.SlideDirection.End, tween(NAV_MS)) }
    ) {
        composable<SplashDest> { SplashScreen() }
        composable<OfflineDest> {
            SplashScreen(
                offline = true,
                onRetry = { session.onIntent(SessionIntent.Retry) },
                onSignOut = { session.onIntent(SessionIntent.SignOut) }
            )
        }
        composable<LoginDest> { LoginRoute(onOpenRegister = { navController.navigate(RegisterDest) }, buildLabel = BuildLabel.current) }
        composable<RegisterDest> { RegisterRoute(onClose = { navController.popBackStack() }) }
        composable<ModeSelectionDest> { ModeSelectorRoute() }
        composable<CompleteProfileDest> { CompleteProfileRoute() }
        composable<HomeDest> { entry ->
            HomeRoute(
                mode = entry.toRoute<HomeDest>().mode,
                onOpenCatalog = { navController.navigate(CatalogDest) },
                onOpenBarbers = { navController.navigate(CatalogBarbersDest) },
                onBook = { navController.navigate(BookingDest()) },
                onBookAgain = { v ->
                    navController.navigate(BookingDest(v.serviceId, v.style, v.barberId, secondServiceId = v.secondServiceId))
                },
                onBookPopular = { p -> navController.navigate(BookingDest(p.serviceId, p.style)) }, // SUG-1-b
                onReschedule = { a -> navController.navigate(BookingDest(a.serviceId, a.style, a.barberId, a.id)) },
                onOpenInventory = { navController.navigate(InventoryDest) },
                onOpenClients = { navController.navigate(ClientsDest) },
                onOpenSales = { navController.navigate(SalesDest) },
                onOpenVendor = { navController.navigate(VendorDest) },
                onAddWalkIn = { navController.navigate(WalkInDest()) },
                onDeleteAccount = { navController.navigate(DeleteAccountDest) },
                // NAV-3: la agenda como pestaña del dueño, con las mismas rutas que la pantalla suelta.
                onAddInGap = { date, barberId, minute -> navController.navigate(WalkInDest(date.toString(), barberId, minute)) },
                onMove = { a ->
                    navController.navigate(
                        WalkInDest(a.date.toString(), a.barberId, a.startMinute, a.id, a.clientName, a.serviceId, a.endMinute)
                    )
                },
                onOpenNews = { a -> navController.navigate(NewsDest(a)) },
                onOpenGame = { navController.navigate(GameDest) }
            )
        }
        composable<NewsDest> { entry -> NewsRoute(entry.toRoute<NewsDest>().audience, onBack = { navController.popBackStack() }) }
        composable<GameDest> { MemoryRoute(onBack = { navController.popBackStack() }) }
        composable<VendorNewsDest> { VendorNewsRoute(onBack = { navController.popBackStack() }) }
        composable<DeleteAccountDest> { DeleteAccountRoute(onBack = { navController.popBackStack() }) }
        composable<ClientsDest> {
            ClientsRoute(onBack = { navController.popBackStack() }, onOpenAgenda = { navController.navigate(AgendaDest()) })
        }
        composable<SalesDest> {
            SalesRoute(onBack = { navController.popBackStack() }, onOpenInventory = { navController.navigate(InventoryDest) })
        }
        composable<InventoryDest> {
            com.barberia.feature.shop.presentation.inventory.InventoryRoute(onBack = { navController.popBackStack() })
        }
        composable<VendorDest> {
            VendorRoute(onBack = { navController.popBackStack() }, onNews = { navController.navigate(VendorNewsDest) })
        } // bloque 11
        composable<AgendaDest> { entry ->
            AgendaRoute(
                initialDate = entry.toRoute<AgendaDest>().date?.let(java.time.LocalDate::parse),
                onBack = { navController.popBackStack() },
                onAddWalkIn = { navController.navigate(WalkInDest()) },
                onAddInGap = { date, barberId, minute -> navController.navigate(WalkInDest(date.toString(), barberId, minute)) },
                onMove = { a ->
                    navController.navigate(
                        WalkInDest(a.date.toString(), a.barberId, a.startMinute, a.id, a.clientName, a.serviceId, a.endMinute)
                    )
                }
            )
        }
        composable<WalkInDest> { entry ->
            val dest = entry.toRoute<WalkInDest>()
            WalkInRoute(
                prefill = dest.date?.takeIf { dest.minute >= 0 && dest.moveId == null }?.let {
                    com.barberia.feature.agenda.presentation.walkin.WalkInIntent.Prefill(
                        java.time.LocalDate.parse(it),
                        dest.barberId,
                        dest.minute
                    )
                },
                move = dest.moveId?.let { id ->
                    com.barberia.feature.agenda.presentation.walkin.MoveSource(
                        id,
                        dest.clientName.orEmpty(),
                        dest.serviceId.orEmpty(),
                        dest.barberId.orEmpty(),
                        java.time.LocalDate.parse(dest.date),
                        dest.minute,
                        dest.endMinute
                    )
                },
                onDone = { navController.popBackStack() },
                onBack = { navController.popBackStack() },
                onOpenCatalog = { navController.navigate(CatalogDest) { popUpTo<WalkInDest> { inclusive = true } } }
            )
        }
        composable<BookingDest> { entry ->
            val dest = entry.toRoute<BookingDest>()
            BookingRoute(
                onDone = { navController.popBackStack() },
                onBack = { navController.popBackStack() },
                prefill = dest.serviceId?.let { BookingPrefill(it, dest.style, dest.barberId, dest.rescheduleId, dest.secondServiceId) }
            )
        }
        composable<CatalogDest> { CatalogRoute(onBack = { navController.popBackStack() }) }
        composable<CatalogBarbersDest> { CatalogRoute(onBack = { navController.popBackStack() }, initialTab = CatalogTab.BARBERS) }
    }
}

private fun NavHostController.navigateToSession(destination: SessionDestination) {
    val route: Any = when (destination) {
        SessionDestination.Login -> LoginDest
        SessionDestination.ModeSelection -> ModeSelectionDest
        SessionDestination.OwnerHome -> HomeDest(AppMode.OWNER)
        SessionDestination.BarberHome -> HomeDest(AppMode.BARBER)
        SessionDestination.ClientHome -> HomeDest(AppMode.CLIENT)
        SessionDestination.Offline -> OfflineDest
        SessionDestination.CompleteProfile -> CompleteProfileDest
    }
    navigate(route) {
        popUpTo(graph.id) { inclusive = true }
        launchSingleTop = true
    }
}

private const val NAV_MS = 260
