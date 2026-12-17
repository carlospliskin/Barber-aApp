# Mapa de la app

> **Generado por `scripts/app_map.py`. No editar a mano.** El CI falla si no coincide con el código:
> después de cambiar módulos, navegación, ViewModels o reglas, ejecuta `python3 scripts/app_map.py`.
> Versión para IA/herramientas: [`app-map.json`](app-map.json).

## Resumen

| Módulos | Pantallas | Casos de uso | Repositorios | Rutas en Firestore | Tests Kotlin | Tests de reglas |
|---|---|---|---|---|---|---|
| 32 | 20 | 122 | 4 | 20 | 1285 | 338 |

## 1. Módulos y dependencias

La flecha va de quien usa a quien es usado. `domain` es Kotlin puro: no conoce Android ni Firebase.

```mermaid
graph LR
  app[":app<br/><small>App (Android)</small>"]
  core_common[":core:common<br/><small>Kotlin puro</small>"]
  core_session[":core:session<br/><small>Kotlin puro</small>"]
  core_mvi[":core:mvi<br/><small>Android + Compose</small>"]
  core_firebase[":core:firebase<br/><small>Android</small>"]
  core_firebase_testing[":core:firebase-testing<br/><small>Android</small>"]
  core_designsystem_theme[":core:designsystem:theme<br/><small>Android + Compose</small>"]
  core_designsystem_icons[":core:designsystem:icons<br/><small>Android + Compose</small>"]
  core_designsystem_components[":core:designsystem:components<br/><small>Android + Compose</small>"]
  core_ui_testing[":core:ui-testing<br/><small>Android</small>"]
  feature_license_domain[":feature:license:domain<br/><small>Kotlin puro</small>"]
  feature_vendor_domain[":feature:vendor:domain<br/><small>Kotlin puro</small>"]
  feature_vendor_data[":feature:vendor:data<br/><small>Android</small>"]
  feature_vendor_presentation[":feature:vendor:presentation<br/><small>Android + Compose</small>"]
  feature_auth_domain[":feature:auth:domain<br/><small>Kotlin puro</small>"]
  feature_auth_data[":feature:auth:data<br/><small>Android</small>"]
  feature_auth_presentation[":feature:auth:presentation<br/><small>Android + Compose</small>"]
  feature_catalog_domain[":feature:catalog:domain<br/><small>Kotlin puro</small>"]
  feature_catalog_data[":feature:catalog:data<br/><small>Android</small>"]
  feature_catalog_presentation[":feature:catalog:presentation<br/><small>Android + Compose</small>"]
  feature_booking_domain[":feature:booking:domain<br/><small>Kotlin puro</small>"]
  feature_booking_data[":feature:booking:data<br/><small>Android</small>"]
  feature_booking_presentation[":feature:booking:presentation<br/><small>Android + Compose</small>"]
  feature_agenda_presentation[":feature:agenda:presentation<br/><small>Android + Compose</small>"]
  feature_shop_presentation[":feature:shop:presentation<br/><small>Android + Compose</small>"]
  feature_home_presentation[":feature:home:presentation<br/><small>Android + Compose</small>"]
  feature_news_domain[":feature:news:domain<br/><small>Kotlin puro</small>"]
  feature_news_data[":feature:news:data<br/><small>Android</small>"]
  feature_news_presentation[":feature:news:presentation<br/><small>Android + Compose</small>"]
  feature_game_domain[":feature:game:domain<br/><small>Kotlin puro</small>"]
  feature_game_data[":feature:game:data<br/><small>Android</small>"]
  feature_game_presentation[":feature:game:presentation<br/><small>Android + Compose</small>"]
  app --> core_common
  app --> core_designsystem_components
  app --> core_designsystem_icons
  app --> core_firebase
  app --> core_mvi
  app --> core_session
  app --> feature_agenda_presentation
  app --> feature_auth_data
  app --> feature_auth_domain
  app --> feature_auth_presentation
  app --> feature_booking_data
  app --> feature_booking_domain
  app --> feature_booking_presentation
  app --> feature_catalog_data
  app --> feature_catalog_domain
  app --> feature_catalog_presentation
  app --> feature_game_data
  app --> feature_game_domain
  app --> feature_game_presentation
  app --> feature_home_presentation
  app --> feature_news_data
  app --> feature_news_domain
  app --> feature_news_presentation
  app --> feature_shop_presentation
  app --> feature_vendor_data
  app --> feature_vendor_domain
  app --> feature_vendor_presentation
  core_firebase_testing --> core_firebase
  core_designsystem_components --> core_common
  core_designsystem_components --> core_designsystem_theme
  feature_vendor_domain --> core_common
  feature_vendor_domain --> feature_license_domain
  feature_vendor_data --> core_firebase
  feature_vendor_data --> feature_vendor_domain
  feature_vendor_presentation --> core_designsystem_components
  feature_vendor_presentation --> core_mvi
  feature_vendor_presentation --> core_session
  feature_vendor_presentation --> feature_vendor_domain
  feature_auth_domain --> core_common
  feature_auth_domain --> core_session
  feature_auth_data --> core_firebase
  feature_auth_data --> core_firebase_testing
  feature_auth_data --> feature_auth_domain
  feature_auth_data --> feature_license_domain
  feature_auth_presentation --> core_designsystem_components
  feature_auth_presentation --> core_mvi
  feature_auth_presentation --> feature_auth_domain
  feature_catalog_domain --> core_common
  feature_catalog_domain --> feature_license_domain
  feature_catalog_data --> core_firebase
  feature_catalog_data --> core_firebase_testing
  feature_catalog_data --> feature_catalog_domain
  feature_catalog_presentation --> core_designsystem_components
  feature_catalog_presentation --> core_designsystem_icons
  feature_catalog_presentation --> core_mvi
  feature_catalog_presentation --> core_session
  feature_catalog_presentation --> feature_catalog_domain
  feature_booking_domain --> core_common
  feature_booking_domain --> feature_catalog_domain
  feature_booking_data --> core_firebase
  feature_booking_data --> core_firebase_testing
  feature_booking_data --> feature_booking_domain
  feature_booking_presentation --> core_designsystem_components
  feature_booking_presentation --> core_designsystem_icons
  feature_booking_presentation --> core_mvi
  feature_booking_presentation --> core_session
  feature_booking_presentation --> feature_booking_domain
  feature_booking_presentation --> feature_catalog_domain
  feature_agenda_presentation --> core_designsystem_components
  feature_agenda_presentation --> core_designsystem_icons
  feature_agenda_presentation --> core_mvi
  feature_agenda_presentation --> core_session
  feature_agenda_presentation --> feature_booking_domain
  feature_agenda_presentation --> feature_booking_presentation
  feature_agenda_presentation --> feature_catalog_domain
  feature_shop_presentation --> core_designsystem_components
  feature_shop_presentation --> core_designsystem_icons
  feature_shop_presentation --> core_mvi
  feature_shop_presentation --> core_session
  feature_shop_presentation --> feature_booking_domain
  feature_shop_presentation --> feature_booking_presentation
  feature_shop_presentation --> feature_catalog_domain
  feature_shop_presentation --> feature_license_domain
  feature_home_presentation --> core_designsystem_components
  feature_home_presentation --> core_designsystem_icons
  feature_home_presentation --> core_mvi
  feature_home_presentation --> feature_agenda_presentation
  feature_home_presentation --> feature_auth_domain
  feature_home_presentation --> feature_auth_presentation
  feature_home_presentation --> feature_booking_domain
  feature_home_presentation --> feature_booking_presentation
  feature_home_presentation --> feature_catalog_presentation
  feature_home_presentation --> feature_game_presentation
  feature_home_presentation --> feature_news_domain
  feature_home_presentation --> feature_news_presentation
  feature_home_presentation --> feature_shop_presentation
  feature_home_presentation --> feature_vendor_presentation
  feature_news_domain --> core_common
  feature_news_data --> core_firebase
  feature_news_data --> feature_news_domain
  feature_news_presentation --> core_designsystem_components
  feature_news_presentation --> core_mvi
  feature_news_presentation --> core_session
  feature_news_presentation --> feature_news_domain
  feature_game_data --> feature_game_domain
  feature_game_presentation --> core_designsystem_components
  feature_game_presentation --> core_designsystem_icons
  feature_game_presentation --> core_mvi
  feature_game_presentation --> feature_catalog_domain
  feature_game_presentation --> feature_game_domain
```

| Módulo | Capa | Archivos Kotlin | Tests | Depende de |
|---|---|---|---|---|
| [`:app`](../app) | App (Android) | 16 | 38 | `:core:common`, `:core:designsystem:components`, `:core:designsystem:icons`, `:core:firebase`, `:core:mvi`, `:core:session`, `:feature:agenda:presentation`, `:feature:auth:data`, `:feature:auth:domain`, `:feature:auth:presentation`, `:feature:booking:data`, `:feature:booking:domain`, `:feature:booking:presentation`, `:feature:catalog:data`, `:feature:catalog:domain`, `:feature:catalog:presentation`, `:feature:game:data`, `:feature:game:domain`, `:feature:game:presentation`, `:feature:home:presentation`, `:feature:news:data`, `:feature:news:domain`, `:feature:news:presentation`, `:feature:shop:presentation`, `:feature:vendor:data`, `:feature:vendor:domain`, `:feature:vendor:presentation` |
| [`:core:common`](../core/common) | Kotlin puro | 5 | 6 | — |
| [`:core:session`](../core/session) | Kotlin puro | 1 | 0 | — |
| [`:core:mvi`](../core/mvi) | Android + Compose | 2 | 7 | — |
| [`:core:firebase`](../core/firebase) | Android | 5 | 13 | — |
| [`:core:firebase-testing`](../core/firebase-testing) | Android | 2 | 0 | `:core:firebase` |
| [`:core:designsystem:theme`](../core/designsystem/theme) | Android + Compose | 5 | 9 | — |
| [`:core:designsystem:icons`](../core/designsystem/icons) | Android + Compose | 3 | 0 | — |
| [`:core:designsystem:components`](../core/designsystem/components) | Android + Compose | 26 | 48 | `:core:common`, `:core:designsystem:theme` |
| [`:core:ui-testing`](../core/ui-testing) | Android | 1 | 0 | — |
| [`:feature:license:domain`](../feature/license/domain) | Kotlin puro | 3 | 29 | — |
| [`:feature:vendor:domain`](../feature/vendor/domain) | Kotlin puro | 3 | 24 | `:core:common`, `:feature:license:domain` |
| [`:feature:vendor:data`](../feature/vendor/data) | Android | 1 | 11 | `:core:firebase`, `:feature:vendor:domain` |
| [`:feature:vendor:presentation`](../feature/vendor/presentation) | Android + Compose | 4 | 13 | `:core:designsystem:components`, `:core:mvi`, `:core:session`, `:feature:vendor:domain` |
| [`:feature:auth:domain`](../feature/auth/domain) | Kotlin puro | 10 | 67 | `:core:common`, `:core:session` |
| [`:feature:auth:data`](../feature/auth/data) | Android | 8 | 32 | `:core:firebase`, `:core:firebase-testing`, `:feature:auth:domain`, `:feature:license:domain` |
| [`:feature:auth:presentation`](../feature/auth/presentation) | Android + Compose | 21 | 65 | `:core:designsystem:components`, `:core:mvi`, `:feature:auth:domain` |
| [`:feature:catalog:domain`](../feature/catalog/domain) | Kotlin puro | 13 | 104 | `:core:common`, `:feature:license:domain` |
| [`:feature:catalog:data`](../feature/catalog/data) | Android | 8 | 20 | `:core:firebase`, `:core:firebase-testing`, `:feature:catalog:domain` |
| [`:feature:catalog:presentation`](../feature/catalog/presentation) | Android + Compose | 7 | 76 | `:core:designsystem:components`, `:core:designsystem:icons`, `:core:mvi`, `:core:session`, `:feature:catalog:domain` |
| [`:feature:booking:domain`](../feature/booking/domain) | Kotlin puro | 31 | 281 | `:core:common`, `:feature:catalog:domain` |
| [`:feature:booking:data`](../feature/booking/data) | Android | 18 | 99 | `:core:firebase`, `:core:firebase-testing`, `:feature:booking:domain` |
| [`:feature:booking:presentation`](../feature/booking/presentation) | Android + Compose | 20 | 116 | `:core:designsystem:components`, `:core:designsystem:icons`, `:core:mvi`, `:core:session`, `:feature:booking:domain`, `:feature:catalog:domain` |
| [`:feature:agenda:presentation`](../feature/agenda/presentation) | Android + Compose | 6 | 99 | `:core:designsystem:components`, `:core:designsystem:icons`, `:core:mvi`, `:core:session`, `:feature:booking:domain`, `:feature:booking:presentation`, `:feature:catalog:domain` |
| [`:feature:shop:presentation`](../feature/shop/presentation) | Android + Compose | 11 | 75 | `:core:designsystem:components`, `:core:designsystem:icons`, `:core:mvi`, `:core:session`, `:feature:booking:domain`, `:feature:booking:presentation`, `:feature:catalog:domain`, `:feature:license:domain` |
| [`:feature:home:presentation`](../feature/home/presentation) | Android + Compose | 3 | 8 | `:core:designsystem:components`, `:core:designsystem:icons`, `:core:mvi`, `:feature:agenda:presentation`, `:feature:auth:domain`, `:feature:auth:presentation`, `:feature:booking:domain`, `:feature:booking:presentation`, `:feature:catalog:presentation`, `:feature:game:presentation`, `:feature:news:domain`, `:feature:news:presentation`, `:feature:shop:presentation`, `:feature:vendor:presentation` |
| [`:feature:news:domain`](../feature/news/domain) | Kotlin puro | 3 | 10 | `:core:common` |
| [`:feature:news:data`](../feature/news/data) | Android | 2 | 6 | `:core:firebase`, `:feature:news:domain` |
| [`:feature:news:presentation`](../feature/news/presentation) | Android + Compose | 3 | 9 | `:core:designsystem:components`, `:core:mvi`, `:core:session`, `:feature:news:domain` |
| [`:feature:game:domain`](../feature/game/domain) | Kotlin puro | 1 | 7 | — |
| [`:feature:game:data`](../feature/game/data) | Android | 1 | 1 | `:feature:game:domain` |
| [`:feature:game:presentation`](../feature/game/presentation) | Android + Compose | 3 | 12 | `:core:designsystem:components`, `:core:designsystem:icons`, `:core:mvi`, `:feature:catalog:domain`, `:feature:game:domain` |

## 2. Navegación

Las flechas punteadas las decide **la sesión** (`SessionViewModel`): login, registro, elegir modo y
cerrar sesión solo cambian la sesión y la app navega sola. Las sólidas son botones dentro de una pantalla.

```mermaid
graph TD
  START(((Abrir app))) --> SplashDest
  SESSION{{"Sesión<br/>(SessionViewModel)"}}
  SplashDest["SplashDest<br/><small>SplashScreen</small>"]
  OfflineDest["OfflineDest<br/><small>SplashScreen</small>"]
  LoginDest["LoginDest<br/><small>LoginRoute</small>"]
  RegisterDest["RegisterDest<br/><small>RegisterRoute</small>"]
  ModeSelectionDest["ModeSelectionDest<br/><small>ModeSelectorRoute</small>"]
  CompleteProfileDest["CompleteProfileDest<br/><small>CompleteProfileRoute</small>"]
  HomeDest["HomeDest<br/><small>HomeRoute</small>"]
  NewsDest["NewsDest<br/><small>NewsRoute</small>"]
  GameDest["GameDest<br/><small>MemoryRoute</small>"]
  VendorNewsDest["VendorNewsDest<br/><small>VendorNewsRoute</small>"]
  DeleteAccountDest["DeleteAccountDest<br/><small>DeleteAccountRoute</small>"]
  ClientsDest["ClientsDest<br/><small>ClientsRoute</small>"]
  SalesDest["SalesDest<br/><small>SalesRoute</small>"]
  InventoryDest["InventoryDest<br/><small>InventoryRoute</small>"]
  VendorDest["VendorDest<br/><small>VendorRoute</small>"]
  AgendaDest["AgendaDest<br/><small>AgendaRoute</small>"]
  WalkInDest["WalkInDest<br/><small>WalkInRoute</small>"]
  BookingDest["BookingDest<br/><small>BookingRoute</small>"]
  CatalogDest["CatalogDest<br/><small>CatalogRoute</small>"]
  CatalogBarbersDest["CatalogBarbersDest<br/><small>CatalogRoute</small>"]
  SplashDest -.-> SESSION
  SESSION -. Login .-> LoginDest
  SESSION -. ModeSelection .-> ModeSelectionDest
  SESSION -. OwnerHome .-> HomeDest
  SESSION -. BarberHome .-> HomeDest
  SESSION -. ClientHome .-> HomeDest
  SESSION -. Offline .-> OfflineDest
  SESSION -. CompleteProfile .-> CompleteProfileDest
  LoginDest --> RegisterDest
  HomeDest --> CatalogDest
  HomeDest --> CatalogBarbersDest
  HomeDest --> InventoryDest
  HomeDest --> ClientsDest
  HomeDest --> SalesDest
  HomeDest --> VendorDest
  HomeDest --> DeleteAccountDest
  HomeDest --> GameDest
  SalesDest --> InventoryDest
  VendorDest --> VendorNewsDest
  WalkInDest --> CatalogDest
```

## 3. Pantallas

| Ruta | Pantalla | ViewModel | Intents (lo que el usuario puede hacer) | Casos de uso |
|---|---|---|---|---|
| `SplashDest` | [`SplashScreen`](../feature/auth/presentation/src/main/kotlin/com/barberia/feature/auth/presentation/session/SplashScreen.kt) | [`SessionViewModel`](../feature/auth/presentation/src/main/kotlin/com/barberia/feature/auth/presentation/session/SessionViewModel.kt) | Retry, SignOut | ObserveSessionDestinationUseCase, RetrySessionUseCase, SignOutUseCase |
| `OfflineDest` | [`SplashScreen`](../feature/auth/presentation/src/main/kotlin/com/barberia/feature/auth/presentation/session/SplashScreen.kt) | [`SessionViewModel`](../feature/auth/presentation/src/main/kotlin/com/barberia/feature/auth/presentation/session/SessionViewModel.kt) | Retry, SignOut | ObserveSessionDestinationUseCase, RetrySessionUseCase, SignOutUseCase |
| `LoginDest` | [`LoginRoute`](../feature/auth/presentation/src/main/kotlin/com/barberia/feature/auth/presentation/login/LoginScreen.kt) | [`LoginViewModel`](../feature/auth/presentation/src/main/kotlin/com/barberia/feature/auth/presentation/login/LoginViewModel.kt)<br/>+ `GoogleSignInSection` (GoogleSignInViewModel) | CredentialPicked, DismissFailure, DismissSessionExpired, EmailChanged, ForgotPassword, GoToRegister, PasswordChanged, Result, Started, Submit | SendPasswordResetUseCase, SignInUseCase, SignInWithGoogleUseCase |
| `RegisterDest` | [`RegisterRoute`](../feature/auth/presentation/src/main/kotlin/com/barberia/feature/auth/presentation/register/RegisterScreen.kt) | [`RegisterViewModel`](../feature/auth/presentation/src/main/kotlin/com/barberia/feature/auth/presentation/register/RegisterViewModel.kt)<br/>+ `GoogleSignInSection` (GoogleSignInViewModel) | Back, BusinessNameChanged, EmailChanged, NameChanged, PasswordChanged, PhoneChanged, ReferralCodeChanged, Result, Started, Submit, TermsChanged, TypeChanged | RegisterClientUseCase, RegisterOwnerUseCase, SignInWithGoogleUseCase |
| `ModeSelectionDest` | [`ModeSelectorRoute`](../feature/auth/presentation/src/main/kotlin/com/barberia/feature/auth/presentation/mode/ModeSelector.kt) | [`ModeSelectorViewModel`](../feature/auth/presentation/src/main/kotlin/com/barberia/feature/auth/presentation/mode/ModeSelector.kt) | Back, Select | ObserveCurrentUserUseCase, SelectModeUseCase, SignOutUseCase |
| `CompleteProfileDest` | [`CompleteProfileRoute`](../feature/auth/presentation/src/main/kotlin/com/barberia/feature/auth/presentation/google/CompleteProfile.kt) | [`CompleteProfileViewModel`](../feature/auth/presentation/src/main/kotlin/com/barberia/feature/auth/presentation/google/CompleteProfile.kt) | BusinessNameChanged, Cancel, NameChanged, OwnerSelected, PhoneChanged, ReferralCodeChanged, Submit, TermsChanged | CompleteProfileUseCase, ObservePendingProfileUseCase, SignOutUseCase |
| `HomeDest` | [`HomeRoute`](../feature/home/presentation/src/main/kotlin/com/barberia/feature/home/presentation/HomeScreen.kt) | [`HomeViewModel`](../feature/home/presentation/src/main/kotlin/com/barberia/feature/home/presentation/HomeViewModel.kt)<br/>+ `AgendaRoute` (AgendaViewModel), `CatalogRoute` (CatalogViewModel), `ClientHomeRoute` (ClientHomeViewModel), `ClientsRoute` (ClientsViewModel), `VendorEntryCard` (VendorAccessViewModel), `VerifyEmailCard` (VerifyEmailViewModel) | AddServiceStyle, AllDaysEndChanged, AllDaysStartChanged, AnnounceEta, AnnounceLate, AnnounceOnTheWay, Approve, AskCancel, BarberNameChanged, Cancel, CancelLink, Check, CodeChanged, Complete, ConfirmAddExtras, ConfirmAttendance, ConfirmLink, CopyDayToAll, CutPhotoPicked, CutPhotoUnavailable, DayEndChanged, DayStartChanged, DayToggled, DelayBy, DismissAddExtras, DismissCancel, DismissDelay, DismissDialog, DismissFailure, DismissRated, DismissReassign, DismissTip, EditHoursOf, ExtraKindChanged, ExtraMinutesChanged, ExtraNameChanged, ExtraOccupiesChanged, ExtraPriceChanged, FilterBarber, FindWalkIns, Forgive, GiveReferralStamp, InviteBarber, Join, Leave, LinkPhoneChanged, LunchEndChanged, LunchStartChanged, LunchToggled, NextDay, NoLocation, NoShow, OpenAddExtras, OpenDelay, OpenEditBarber, OpenEditExtra, OpenEditService, OpenNewBarber, OpenNewExtra, OpenNewService, OpenReassign, OpenRevokeAccess, OpenSchedule, OpenSuggestions, OpenTimeOff, OpenTip, PreviousDay, QueryChanged, RateVisit, ReassignTo, Redeem, RemoveCutPhoto, RemoveExtra, RemoveTimeOff, Resend, Retry, SaveDialog, Scanned, SearchAll, Select, SelectDate, ServiceDurationChanged, ServiceNameChanged, ServicePriceChanged, ServiceStyleInputChanged, SetBarberActive, SetExtraActive, SetOwnerWorks, SetServiceActive, ShowMore, SignOut, SkipRating, StartAnnounce, StartLink, SuggestionToggled, SwitchMode, TabSelected, Tick, TimeOffDateChanged, TimeOffEndChanged, TimeOffStartChanged, TimeOffWholeDayToggled, TipPesos, Today, ToggleCategoryStyles, ToggleDraftExtra, ToggleServiceStyle, Undo | AddBarberUseCase, AddExtrasUseCase, AddServiceUseCase, AddServicesUseCase, AddTimeOffUseCase, AddTipUseCase, AnnounceOnTheWayUseCase, ApproveRequestUseCase, CancelAppointmentUseCase, CancelByStaffUseCase, CancelReminderUseCase, CheckEmailVerifiedUseCase, ClientsTrustUseCase, ConfirmAttendanceUseCase, CreateBarberInviteUseCase, FindWalkInVisitsUseCase, ForgivePenaltyUseCase, GetBarbershopUseCase, IsVendorUseCase, JoinBarbershopUseCase, LeaveBarbershopUseCase, LinkWalkInVisitsUseCase, ManageExtrasUseCase, MarkCompletedUseCase, MarkNoShowUseCase, ObserveAgendaUseCase, ObserveCatalogUseCase, ObserveClientsUseCase, ObserveCurrentUserUseCase, ObserveJoinedBarbershopUseCase, ObserveLastVisitUseCase, ObserveMyAppointmentsUseCase, ObserveSessionUserUseCase, RedeemRewardUseCase, RememberLastVisitUseCase, RemoveTimeOffUseCase, RenameBarberUseCase, ResendVerificationEmailUseCase, RestorePenaltyCancellationsUseCase, RevokeBarberAccessUseCase, SearchClientsUseCase, SetBarberActiveUseCase, SetBarberScheduleUseCase, SetServiceActiveUseCase, SignOutUseCase, SyncRemindersUseCase, SyncRevisitReminderUseCase, UndoMarkUseCase, UpdateServiceUseCase |
| `NewsDest` | [`NewsRoute`](../feature/news/presentation/src/main/kotlin/com/barberia/feature/news/presentation/NewsScreens.kt) | [`NewsViewModel`](../feature/news/presentation/src/main/kotlin/com/barberia/feature/news/presentation/NewsViewModels.kt) | MarkSeen, Watch | MarkNewsSeenUseCase, ObserveNewsUseCase, ObserveSessionUserUseCase |
| `GameDest` | [`MemoryRoute`](../feature/game/presentation/src/main/kotlin/com/barberia/feature/game/presentation/MemoryScreen.kt) | [`MemoryViewModel`](../feature/game/presentation/src/main/kotlin/com/barberia/feature/game/presentation/MemoryViewModel.kt) | ChooseLevel, Flip, Pause, PlayAgain, Resume, Start | SaveScoreUseCase |
| `VendorNewsDest` | [`VendorNewsRoute`](../feature/news/presentation/src/main/kotlin/com/barberia/feature/news/presentation/NewsScreens.kt) | [`VendorNewsViewModel`](../feature/news/presentation/src/main/kotlin/com/barberia/feature/news/presentation/NewsViewModels.kt) | BodyChanged, Delete, DismissFailure, Send, TitleChanged, ToggleAudience | DeleteNewsUseCase, ObserveNewsUseCase, ObserveSessionUserUseCase, PublishNewsUseCase |
| `DeleteAccountDest` | [`DeleteAccountRoute`](../feature/auth/presentation/src/main/kotlin/com/barberia/feature/auth/presentation/account/DeleteAccount.kt) | [`DeleteAccountViewModel`](../feature/auth/presentation/src/main/kotlin/com/barberia/feature/auth/presentation/account/DeleteAccount.kt) | Confirm, GoogleConfirmed, PasswordChanged, UnderstoodToggled | DeleteAccountUseCase, ObserveCurrentUserUseCase |
| `ClientsDest` | [`ClientsRoute`](../feature/shop/presentation/src/main/kotlin/com/barberia/feature/shop/presentation/clients/Clients.kt) | [`ClientsViewModel`](../feature/shop/presentation/src/main/kotlin/com/barberia/feature/shop/presentation/clients/Clients.kt) | CancelLink, ConfirmLink, DismissFailure, FindWalkIns, Forgive, GiveReferralStamp, LinkPhoneChanged, QueryChanged, Redeem, SearchAll, ShowMore, StartLink | FindWalkInVisitsUseCase, ForgivePenaltyUseCase, GetBarbershopUseCase, LinkWalkInVisitsUseCase, ObserveClientsUseCase, ObserveSessionUserUseCase, RedeemRewardUseCase, SearchClientsUseCase |
| `SalesDest` | [`SalesRoute`](../feature/shop/presentation/src/main/kotlin/com/barberia/feature/shop/presentation/sales/Sales.kt) | [`SalesViewModel`](../feature/shop/presentation/src/main/kotlin/com/barberia/feature/shop/presentation/sales/Sales.kt) | ConfirmCounterSale, CounterProductSelected, CounterQuantityChanged, DismissCounterSale, DismissSold, NextMonth, OpenCounterSale, PreviousMonth, UndoSale, UndoSold | GetBarbershopUseCase, ObserveCatalogUseCase, ObserveMonthSalesUseCase, ObserveSessionUserUseCase, SellAtCounterUseCase |
| `InventoryDest` | [`InventoryRoute`](../feature/shop/presentation/src/main/kotlin/com/barberia/feature/shop/presentation/inventory/Inventory.kt) | [`InventoryViewModel`](../feature/shop/presentation/src/main/kotlin/com/barberia/feature/shop/presentation/inventory/Inventory.kt) | CountChanged, DismissFailure, DismissForm, EditCount, Receive, SaveCount, StopTracking | ObserveCatalogUseCase, ObserveInventoryUseCase, ObserveSessionUserUseCase, SetStockUseCase |
| `VendorDest` | [`VendorRoute`](../feature/vendor/presentation/src/main/kotlin/com/barberia/feature/vendor/presentation/VendorScreen.kt) | [`VendorViewModel`](../feature/vendor/presentation/src/main/kotlin/com/barberia/feature/vendor/presentation/VendorViewModel.kt)<br/>+ `VendorContactCard` (VendorContactViewModel) | AmountChanged, AskSuspend, CloseDialog, ConfirmActivate, ConfirmSuspend, DismissFailure, FounderChanged, GiveReferralMonth, NameChanged, NoteChanged, OpenActivate, PlanChanged, Refresh, Resume, Save, SelectFilter, TermChanged, WhatsappChanged | ActivateLicenseUseCase, GetVendorContactUseCase, IsVendorUseCase, LoadVendorPanelUseCase, ObserveSessionUserUseCase, ResumeLicenseUseCase, SaveVendorContactUseCase, SuspendLicenseUseCase |
| `AgendaDest` | [`AgendaRoute`](../feature/agenda/presentation/src/main/kotlin/com/barberia/feature/agenda/presentation/agenda/AgendaScreen.kt) | [`AgendaViewModel`](../feature/agenda/presentation/src/main/kotlin/com/barberia/feature/agenda/presentation/agenda/AgendaViewModel.kt) | Approve, Cancel, Complete, ConfirmAddExtras, DelayBy, DismissAddExtras, DismissDelay, DismissFailure, DismissReassign, DismissTip, FilterBarber, NextDay, NoShow, OpenAddExtras, OpenDelay, OpenReassign, OpenTip, PreviousDay, ReassignTo, RemoveExtra, Retry, Select, SelectDate, TipPesos, Today, ToggleDraftExtra, Undo | AddExtrasUseCase, AddTipUseCase, ApproveRequestUseCase, CancelByStaffUseCase, ClientsTrustUseCase, GetBarbershopUseCase, MarkCompletedUseCase, MarkNoShowUseCase, ObserveAgendaUseCase, ObserveCatalogUseCase, ObserveSessionUserUseCase, RestorePenaltyCancellationsUseCase, UndoMarkUseCase |
| `WalkInDest` | [`WalkInRoute`](../feature/agenda/presentation/src/main/kotlin/com/barberia/feature/agenda/presentation/walkin/WalkIn.kt) | [`WalkInViewModel`](../feature/agenda/presentation/src/main/kotlin/com/barberia/feature/agenda/presentation/walkin/WalkIn.kt) | Confirm, NameChanged, PhoneChanged, Prefill, SelectBarber, SelectDate, SelectService, SelectSlot, StartMove | BookWalkInUseCase, GetAvailableSlotsUseCase, GetBarbershopUseCase, ObserveCatalogUseCase, ObserveSessionUserUseCase |
| `BookingDest` | [`BookingRoute`](../feature/booking/presentation/src/main/kotlin/com/barberia/feature/booking/presentation/book/BookingScreen.kt) | [`BookingViewModel`](../feature/booking/presentation/src/main/kotlin/com/barberia/feature/booking/presentation/book/BookingViewModel.kt) | Confirm, DismissFailure, NoteChanged, Prefill, SelectBarber, SelectDate, SelectService, SelectSlot, SelectStyle, ToggleExtra, ToggleSecondService | BookAppointmentUseCase, GetAvailableSlotsUseCase, ObserveCatalogUseCase, ObserveJoinedBarbershopUseCase, ObserveMyAppointmentsUseCase, ObserveSessionUserUseCase, RescheduleAppointmentUseCase |
| `CatalogDest` | [`CatalogRoute`](../feature/catalog/presentation/src/main/kotlin/com/barberia/feature/catalog/presentation/CatalogScreen.kt) | [`CatalogViewModel`](../feature/catalog/presentation/src/main/kotlin/com/barberia/feature/catalog/presentation/CatalogViewModel.kt) | AddServiceStyle, AllDaysEndChanged, AllDaysStartChanged, BarberNameChanged, CopyDayToAll, DayEndChanged, DayStartChanged, DayToggled, DismissDialog, DismissFailure, EditHoursOf, ExtraKindChanged, ExtraMinutesChanged, ExtraNameChanged, ExtraOccupiesChanged, ExtraPriceChanged, InviteBarber, LunchEndChanged, LunchStartChanged, LunchToggled, OpenEditBarber, OpenEditExtra, OpenEditService, OpenNewBarber, OpenNewExtra, OpenNewService, OpenRevokeAccess, OpenSchedule, OpenSuggestions, OpenTimeOff, RemoveTimeOff, SaveDialog, ServiceDurationChanged, ServiceNameChanged, ServicePriceChanged, ServiceStyleInputChanged, SetBarberActive, SetExtraActive, SetOwnerWorks, SetServiceActive, SuggestionToggled, TabSelected, TimeOffDateChanged, TimeOffEndChanged, TimeOffStartChanged, TimeOffWholeDayToggled, ToggleCategoryStyles, ToggleServiceStyle | AddBarberUseCase, AddServiceUseCase, AddServicesUseCase, AddTimeOffUseCase, CreateBarberInviteUseCase, ManageExtrasUseCase, ObserveCatalogUseCase, ObserveSessionUserUseCase, RemoveTimeOffUseCase, RenameBarberUseCase, RevokeBarberAccessUseCase, SetBarberActiveUseCase, SetBarberScheduleUseCase, SetServiceActiveUseCase, UpdateServiceUseCase |
| `CatalogBarbersDest` | [`CatalogRoute`](../feature/catalog/presentation/src/main/kotlin/com/barberia/feature/catalog/presentation/CatalogScreen.kt) | [`CatalogViewModel`](../feature/catalog/presentation/src/main/kotlin/com/barberia/feature/catalog/presentation/CatalogViewModel.kt) | AddServiceStyle, AllDaysEndChanged, AllDaysStartChanged, BarberNameChanged, CopyDayToAll, DayEndChanged, DayStartChanged, DayToggled, DismissDialog, DismissFailure, EditHoursOf, ExtraKindChanged, ExtraMinutesChanged, ExtraNameChanged, ExtraOccupiesChanged, ExtraPriceChanged, InviteBarber, LunchEndChanged, LunchStartChanged, LunchToggled, OpenEditBarber, OpenEditExtra, OpenEditService, OpenNewBarber, OpenNewExtra, OpenNewService, OpenRevokeAccess, OpenSchedule, OpenSuggestions, OpenTimeOff, RemoveTimeOff, SaveDialog, ServiceDurationChanged, ServiceNameChanged, ServicePriceChanged, ServiceStyleInputChanged, SetBarberActive, SetExtraActive, SetOwnerWorks, SetServiceActive, SuggestionToggled, TabSelected, TimeOffDateChanged, TimeOffEndChanged, TimeOffStartChanged, TimeOffWholeDayToggled, ToggleCategoryStyles, ToggleServiceStyle | AddBarberUseCase, AddServiceUseCase, AddServicesUseCase, AddTimeOffUseCase, CreateBarberInviteUseCase, ManageExtrasUseCase, ObserveCatalogUseCase, ObserveSessionUserUseCase, RemoveTimeOffUseCase, RenameBarberUseCase, RevokeBarberAccessUseCase, SetBarberActiveUseCase, SetBarberScheduleUseCase, SetServiceActiveUseCase, UpdateServiceUseCase |

## 4. Recorridos de prueba

Camino más corto desde que se abre la app hasta cada pantalla. Sirve para probar a mano o
para escribir una prueba de interfaz.

- **SplashDest**: es la pantalla inicial.
- **OfflineDest**: abrir app → `OfflineDest` (la sesión resuelve **Offline**)
- **LoginDest**: abrir app → `LoginDest` (la sesión resuelve **Login**)
- **RegisterDest**: abrir app → `LoginDest` (la sesión resuelve **Login**) → `RegisterDest` (tocar el botón que navega)
- **ModeSelectionDest**: abrir app → `ModeSelectionDest` (la sesión resuelve **ModeSelection**)
- **CompleteProfileDest**: abrir app → `CompleteProfileDest` (la sesión resuelve **CompleteProfile**)
- **HomeDest**: abrir app → `HomeDest` (la sesión resuelve **OwnerHome**)
- **NewsDest**: ⚠️ no se llega desde el inicio (¿pantalla huérfana?)
- **GameDest**: abrir app → `HomeDest` (la sesión resuelve **OwnerHome**) → `GameDest` (tocar el botón que navega)
- **VendorNewsDest**: abrir app → `HomeDest` (la sesión resuelve **OwnerHome**) → `VendorDest` (tocar el botón que navega) → `VendorNewsDest` (tocar el botón que navega)
- **DeleteAccountDest**: abrir app → `HomeDest` (la sesión resuelve **OwnerHome**) → `DeleteAccountDest` (tocar el botón que navega)
- **ClientsDest**: abrir app → `HomeDest` (la sesión resuelve **OwnerHome**) → `ClientsDest` (tocar el botón que navega)
- **SalesDest**: abrir app → `HomeDest` (la sesión resuelve **OwnerHome**) → `SalesDest` (tocar el botón que navega)
- **InventoryDest**: abrir app → `HomeDest` (la sesión resuelve **OwnerHome**) → `InventoryDest` (tocar el botón que navega)
- **VendorDest**: abrir app → `HomeDest` (la sesión resuelve **OwnerHome**) → `VendorDest` (tocar el botón que navega)
- **AgendaDest**: ⚠️ no se llega desde el inicio (¿pantalla huérfana?)
- **WalkInDest**: ⚠️ no se llega desde el inicio (¿pantalla huérfana?)
- **BookingDest**: ⚠️ no se llega desde el inicio (¿pantalla huérfana?)
- **CatalogDest**: abrir app → `HomeDest` (la sesión resuelve **OwnerHome**) → `CatalogDest` (tocar el botón que navega)
- **CatalogBarbersDest**: abrir app → `HomeDest` (la sesión resuelve **OwnerHome**) → `CatalogBarbersDest` (tocar el botón que navega)

## 5. Casos de uso → repositorios

⚠️ **42 casos de uso sin pantalla** (lógica lista que nadie usa todavía): `AnnounceEtaUseCase`, `AnnounceLateUseCase`, `AttachCutPhotoUseCase`, `ChangeMaxActiveUseCase`, `ChangeModeUseCase`, `ChangeShopLocationUseCase`, `ChangeShopRewardsUseCase`, `ChangeShopThemeUseCase`, `CheckNewBookingsUseCase`, `CheckNewsAlertsUseCase`, `CheckStaffAccessUseCase`, `CutPhotosUseCase`, `EnsureShareCodeUseCase`, `EnterAsBarberUseCase`, `EraseUserDataUseCase`, `GetBarberRatingsUseCase`, `GetMyStampsUseCase`, `GetShopLicenseUseCase`, `GiveReferralMonthUseCase`, `GiveReferralStampUseCase`, `LeaveStaffUseCase`, `MoveAppointmentUseCase`, `ObserveComingUseCase`, `ObserveDayCounterSalesUseCase`, `ObserveMyLoyaltyUseCase`, `ObserveReferralsUseCase`, `ObserveShopThemeUseCase`, `ObserveUnmarkedUseCase`, `PendingRatingUseCase`, `PublishPopularStyleUseCase`, `RateVisitUseCase`, `ReassignDayUseCase`, `RedeemBarberInviteUseCase`, `RefreshSessionUseCase`, `RemoveCutPhotoUseCase`, `RemoveExtraUseCase`, `RestoreLastVisitUseCase`, `SetOwnerWorksUseCase`, `ShiftFollowingUseCase`, `SkipRatingUseCase`, `TomorrowSummaryUseCase`, `UndoCounterSaleUseCase`

| Caso de uso | Usa | Lo usan las pantallas | Archivo |
|---|---|---|---|
| `ActivateLicenseUseCase` | VendorRepository | `VendorDest` | [VendorUseCases.kt](../feature/vendor/domain/src/main/kotlin/com/barberia/feature/vendor/domain/VendorUseCases.kt) |
| `AddBarberUseCase` | CatalogEditor, CatalogRepository | `CatalogBarbersDest`, `CatalogDest`, `HomeDest` | [CatalogUseCases.kt](../feature/catalog/domain/src/main/kotlin/com/barberia/feature/catalog/domain/usecase/CatalogUseCases.kt) |
| `AddExtrasUseCase` | BookingRepository, CatalogRepository | `AgendaDest`, `HomeDest` | [BookingUseCases.kt](../feature/booking/domain/src/main/kotlin/com/barberia/feature/booking/domain/usecase/BookingUseCases.kt) |
| `AddServiceUseCase` | CatalogEditor, CatalogRepository | `CatalogBarbersDest`, `CatalogDest`, `HomeDest` | [CatalogUseCases.kt](../feature/catalog/domain/src/main/kotlin/com/barberia/feature/catalog/domain/usecase/CatalogUseCases.kt) |
| `AddServicesUseCase` | CatalogEditor, CatalogRepository | `CatalogBarbersDest`, `CatalogDest`, `HomeDest` | [CatalogUseCases.kt](../feature/catalog/domain/src/main/kotlin/com/barberia/feature/catalog/domain/usecase/CatalogUseCases.kt) |
| `AddTimeOffUseCase` | CatalogEditor, CatalogRepository | `CatalogBarbersDest`, `CatalogDest`, `HomeDest` | [CatalogUseCases.kt](../feature/catalog/domain/src/main/kotlin/com/barberia/feature/catalog/domain/usecase/CatalogUseCases.kt) |
| `AddTipUseCase` | BookingRepository | `AgendaDest`, `HomeDest` | [BookingUseCases.kt](../feature/booking/domain/src/main/kotlin/com/barberia/feature/booking/domain/usecase/BookingUseCases.kt) |
| `AnnounceEtaUseCase` | BookingRepository | ⚠️ ninguna | [BookingUseCases.kt](../feature/booking/domain/src/main/kotlin/com/barberia/feature/booking/domain/usecase/BookingUseCases.kt) |
| `AnnounceLateUseCase` | BookingRepository | ⚠️ ninguna | [BookingUseCases.kt](../feature/booking/domain/src/main/kotlin/com/barberia/feature/booking/domain/usecase/BookingUseCases.kt) |
| `AnnounceOnTheWayUseCase` | BookingRepository | `HomeDest` | [BookingUseCases.kt](../feature/booking/domain/src/main/kotlin/com/barberia/feature/booking/domain/usecase/BookingUseCases.kt) |
| `ApproveRequestUseCase` | BookingRepository | `AgendaDest`, `HomeDest` | [AgendaUseCases.kt](../feature/booking/domain/src/main/kotlin/com/barberia/feature/booking/domain/usecase/AgendaUseCases.kt) |
| `AttachCutPhotoUseCase` | — | ⚠️ ninguna | [CutPhotoUseCases.kt](../feature/booking/domain/src/main/kotlin/com/barberia/feature/booking/domain/usecase/CutPhotoUseCases.kt) |
| `BookAppointmentUseCase` | BookingRepository, CatalogRepository | `BookingDest` | [BookingUseCases.kt](../feature/booking/domain/src/main/kotlin/com/barberia/feature/booking/domain/usecase/BookingUseCases.kt) |
| `BookWalkInUseCase` | BookingRepository, CatalogRepository | `WalkInDest` | [BookingUseCases.kt](../feature/booking/domain/src/main/kotlin/com/barberia/feature/booking/domain/usecase/BookingUseCases.kt) |
| `CancelAppointmentUseCase` | BookingRepository | `HomeDest` | [BookingUseCases.kt](../feature/booking/domain/src/main/kotlin/com/barberia/feature/booking/domain/usecase/BookingUseCases.kt) |
| `CancelByStaffUseCase` | BookingRepository | `AgendaDest`, `HomeDest` | [AgendaUseCases.kt](../feature/booking/domain/src/main/kotlin/com/barberia/feature/booking/domain/usecase/AgendaUseCases.kt) |
| `CancelReminderUseCase` | — | `HomeDest` | [ReminderUseCases.kt](../feature/booking/domain/src/main/kotlin/com/barberia/feature/booking/domain/usecase/ReminderUseCases.kt) |
| `ChangeMaxActiveUseCase` | BookingRepository | ⚠️ ninguna | [BookingUseCases.kt](../feature/booking/domain/src/main/kotlin/com/barberia/feature/booking/domain/usecase/BookingUseCases.kt) |
| `ChangeModeUseCase` | SessionRepository | ⚠️ ninguna | [AuthUseCases.kt](../feature/auth/domain/src/main/kotlin/com/barberia/feature/auth/domain/usecase/AuthUseCases.kt) |
| `ChangeShopLocationUseCase` | BookingRepository | ⚠️ ninguna | [ChangeShopLocationUseCase.kt](../feature/booking/domain/src/main/kotlin/com/barberia/feature/booking/domain/usecase/ChangeShopLocationUseCase.kt) |
| `ChangeShopRewardsUseCase` | BookingRepository | ⚠️ ninguna | [LoyaltyUseCases.kt](../feature/booking/domain/src/main/kotlin/com/barberia/feature/booking/domain/usecase/LoyaltyUseCases.kt) |
| `ChangeShopThemeUseCase` | BookingRepository | ⚠️ ninguna | [AgendaUseCases.kt](../feature/booking/domain/src/main/kotlin/com/barberia/feature/booking/domain/usecase/AgendaUseCases.kt) |
| `CheckEmailVerifiedUseCase` | AuthRepository | `HomeDest` | [AuthUseCases.kt](../feature/auth/domain/src/main/kotlin/com/barberia/feature/auth/domain/usecase/AuthUseCases.kt) |
| `CheckNewBookingsUseCase` | BookingRepository | ⚠️ ninguna | [StaffAlertUseCases.kt](../feature/booking/domain/src/main/kotlin/com/barberia/feature/booking/domain/usecase/StaffAlertUseCases.kt) |
| `CheckNewsAlertsUseCase` | NewsRepository | ⚠️ ninguna | [NewsUseCases.kt](../feature/news/domain/src/main/kotlin/com/barberia/feature/news/domain/NewsUseCases.kt) |
| `CheckStaffAccessUseCase` | AuthRepository, SessionRepository | ⚠️ ninguna | [AuthUseCases.kt](../feature/auth/domain/src/main/kotlin/com/barberia/feature/auth/domain/usecase/AuthUseCases.kt) |
| `ClientsTrustUseCase` | BookingRepository | `AgendaDest`, `HomeDest` | [LoyaltyUseCases.kt](../feature/booking/domain/src/main/kotlin/com/barberia/feature/booking/domain/usecase/LoyaltyUseCases.kt) |
| `CompleteProfileUseCase` | AuthRepository, SessionRepository | `CompleteProfileDest` | [AuthUseCases.kt](../feature/auth/domain/src/main/kotlin/com/barberia/feature/auth/domain/usecase/AuthUseCases.kt) |
| `ConfirmAttendanceUseCase` | BookingRepository | `HomeDest` | [BookingUseCases.kt](../feature/booking/domain/src/main/kotlin/com/barberia/feature/booking/domain/usecase/BookingUseCases.kt) |
| `CreateBarberInviteUseCase` | CatalogRepository, InviteRepository | `CatalogBarbersDest`, `CatalogDest`, `HomeDest` | [InviteUseCases.kt](../feature/catalog/domain/src/main/kotlin/com/barberia/feature/catalog/domain/usecase/InviteUseCases.kt) |
| `CutPhotosUseCase` | — | ⚠️ ninguna | [CutPhotoUseCases.kt](../feature/booking/domain/src/main/kotlin/com/barberia/feature/booking/domain/usecase/CutPhotoUseCases.kt) |
| `DeleteAccountUseCase` | AuthRepository, SessionRepository | `DeleteAccountDest` | [AuthUseCases.kt](../feature/auth/domain/src/main/kotlin/com/barberia/feature/auth/domain/usecase/AuthUseCases.kt) |
| `DeleteNewsUseCase` | NewsRepository | `VendorNewsDest` | [NewsUseCases.kt](../feature/news/domain/src/main/kotlin/com/barberia/feature/news/domain/NewsUseCases.kt) |
| `EnsureShareCodeUseCase` | BookingRepository | ⚠️ ninguna | [BookingUseCases.kt](../feature/booking/domain/src/main/kotlin/com/barberia/feature/booking/domain/usecase/BookingUseCases.kt) |
| `EnterAsBarberUseCase` | — | ⚠️ ninguna | [Session.kt](../core/session/src/main/kotlin/com/barberia/core/session/Session.kt) |
| `EraseUserDataUseCase` | AccountDataRepository, BookingRepository | ⚠️ ninguna | [AccountDataUseCases.kt](../feature/booking/domain/src/main/kotlin/com/barberia/feature/booking/domain/usecase/AccountDataUseCases.kt) |
| `FindWalkInVisitsUseCase` | BookingRepository | `ClientsDest`, `HomeDest` | [LoyaltyUseCases.kt](../feature/booking/domain/src/main/kotlin/com/barberia/feature/booking/domain/usecase/LoyaltyUseCases.kt) |
| `ForgivePenaltyUseCase` | BookingRepository | `ClientsDest`, `HomeDest` | [LoyaltyUseCases.kt](../feature/booking/domain/src/main/kotlin/com/barberia/feature/booking/domain/usecase/LoyaltyUseCases.kt) |
| `GetAvailableSlotsUseCase` | BookingRepository, CatalogRepository | `BookingDest`, `WalkInDest` | [BookingUseCases.kt](../feature/booking/domain/src/main/kotlin/com/barberia/feature/booking/domain/usecase/BookingUseCases.kt) |
| `GetBarberRatingsUseCase` | BookingRepository | ⚠️ ninguna | [RatingUseCases.kt](../feature/booking/domain/src/main/kotlin/com/barberia/feature/booking/domain/usecase/RatingUseCases.kt) |
| `GetBarbershopUseCase` | BookingRepository | `AgendaDest`, `ClientsDest`, `HomeDest`, `SalesDest`, `WalkInDest` | [AgendaUseCases.kt](../feature/booking/domain/src/main/kotlin/com/barberia/feature/booking/domain/usecase/AgendaUseCases.kt) |
| `GetMyStampsUseCase` | BookingRepository | ⚠️ ninguna | [LoyaltyUseCases.kt](../feature/booking/domain/src/main/kotlin/com/barberia/feature/booking/domain/usecase/LoyaltyUseCases.kt) |
| `GetShopLicenseUseCase` | BookingRepository | ⚠️ ninguna | [BookingUseCases.kt](../feature/booking/domain/src/main/kotlin/com/barberia/feature/booking/domain/usecase/BookingUseCases.kt) |
| `GetVendorContactUseCase` | BookingRepository | `VendorDest` | [BookingUseCases.kt](../feature/booking/domain/src/main/kotlin/com/barberia/feature/booking/domain/usecase/BookingUseCases.kt) |
| `GetVendorContactUseCase` | VendorRepository | `VendorDest` | [VendorUseCases.kt](../feature/vendor/domain/src/main/kotlin/com/barberia/feature/vendor/domain/VendorUseCases.kt) |
| `GiveReferralMonthUseCase` | VendorRepository | ⚠️ ninguna | [VendorUseCases.kt](../feature/vendor/domain/src/main/kotlin/com/barberia/feature/vendor/domain/VendorUseCases.kt) |
| `GiveReferralStampUseCase` | BookingRepository | ⚠️ ninguna | [LoyaltyUseCases.kt](../feature/booking/domain/src/main/kotlin/com/barberia/feature/booking/domain/usecase/LoyaltyUseCases.kt) |
| `IsVendorUseCase` | VendorRepository | `HomeDest`, `VendorDest` | [VendorUseCases.kt](../feature/vendor/domain/src/main/kotlin/com/barberia/feature/vendor/domain/VendorUseCases.kt) |
| `JoinBarbershopUseCase` | BookingRepository | `HomeDest` | [BookingUseCases.kt](../feature/booking/domain/src/main/kotlin/com/barberia/feature/booking/domain/usecase/BookingUseCases.kt) |
| `LeaveBarbershopUseCase` | BookingRepository | `HomeDest` | [BookingUseCases.kt](../feature/booking/domain/src/main/kotlin/com/barberia/feature/booking/domain/usecase/BookingUseCases.kt) |
| `LeaveStaffUseCase` | AuthRepository, SessionRepository | ⚠️ ninguna | [AuthUseCases.kt](../feature/auth/domain/src/main/kotlin/com/barberia/feature/auth/domain/usecase/AuthUseCases.kt) |
| `LinkWalkInVisitsUseCase` | BookingRepository | `ClientsDest`, `HomeDest` | [LoyaltyUseCases.kt](../feature/booking/domain/src/main/kotlin/com/barberia/feature/booking/domain/usecase/LoyaltyUseCases.kt) |
| `LoadVendorPanelUseCase` | VendorRepository | `VendorDest` | [VendorUseCases.kt](../feature/vendor/domain/src/main/kotlin/com/barberia/feature/vendor/domain/VendorUseCases.kt) |
| `ManageExtrasUseCase` | CatalogEditor, CatalogRepository | `CatalogBarbersDest`, `CatalogDest`, `HomeDest` | [CatalogUseCases.kt](../feature/catalog/domain/src/main/kotlin/com/barberia/feature/catalog/domain/usecase/CatalogUseCases.kt) |
| `MarkCompletedUseCase` | BookingRepository | `AgendaDest`, `HomeDest` | [AgendaUseCases.kt](../feature/booking/domain/src/main/kotlin/com/barberia/feature/booking/domain/usecase/AgendaUseCases.kt) |
| `MarkNewsSeenUseCase` | — | `NewsDest` | [NewsUseCases.kt](../feature/news/domain/src/main/kotlin/com/barberia/feature/news/domain/NewsUseCases.kt) |
| `MarkNoShowUseCase` | BookingRepository | `AgendaDest`, `HomeDest` | [AgendaUseCases.kt](../feature/booking/domain/src/main/kotlin/com/barberia/feature/booking/domain/usecase/AgendaUseCases.kt) |
| `MoveAppointmentUseCase` | BookingRepository, CatalogRepository | ⚠️ ninguna | [BookingUseCases.kt](../feature/booking/domain/src/main/kotlin/com/barberia/feature/booking/domain/usecase/BookingUseCases.kt) |
| `ObserveAgendaUseCase` | BookingRepository | `AgendaDest`, `HomeDest` | [AgendaUseCases.kt](../feature/booking/domain/src/main/kotlin/com/barberia/feature/booking/domain/usecase/AgendaUseCases.kt) |
| `ObserveCatalogUseCase` | CatalogRepository | `AgendaDest`, `BookingDest`, `CatalogBarbersDest`, `CatalogDest`, `HomeDest`, `InventoryDest`, `SalesDest`, `WalkInDest` | [CatalogUseCases.kt](../feature/catalog/domain/src/main/kotlin/com/barberia/feature/catalog/domain/usecase/CatalogUseCases.kt) |
| `ObserveClientsUseCase` | BookingRepository | `ClientsDest`, `HomeDest` | [LoyaltyUseCases.kt](../feature/booking/domain/src/main/kotlin/com/barberia/feature/booking/domain/usecase/LoyaltyUseCases.kt) |
| `ObserveComingUseCase` | BookingRepository | ⚠️ ninguna | [AgendaUseCases.kt](../feature/booking/domain/src/main/kotlin/com/barberia/feature/booking/domain/usecase/AgendaUseCases.kt) |
| `ObserveCurrentUserUseCase` | SessionRepository | `DeleteAccountDest`, `HomeDest`, `ModeSelectionDest` | [AuthUseCases.kt](../feature/auth/domain/src/main/kotlin/com/barberia/feature/auth/domain/usecase/AuthUseCases.kt) |
| `ObserveDayCounterSalesUseCase` | BookingRepository | ⚠️ ninguna | [SalesUseCases.kt](../feature/booking/domain/src/main/kotlin/com/barberia/feature/booking/domain/usecase/SalesUseCases.kt) |
| `ObserveInventoryUseCase` | BookingRepository | `InventoryDest` | [SalesUseCases.kt](../feature/booking/domain/src/main/kotlin/com/barberia/feature/booking/domain/usecase/SalesUseCases.kt) |
| `ObserveJoinedBarbershopUseCase` | BookingRepository | `BookingDest`, `HomeDest` | [BookingUseCases.kt](../feature/booking/domain/src/main/kotlin/com/barberia/feature/booking/domain/usecase/BookingUseCases.kt) |
| `ObserveLastVisitUseCase` | — | `HomeDest` | [RevisitUseCases.kt](../feature/booking/domain/src/main/kotlin/com/barberia/feature/booking/domain/usecase/RevisitUseCases.kt) |
| `ObserveMonthSalesUseCase` | BookingRepository | `SalesDest` | [SalesUseCases.kt](../feature/booking/domain/src/main/kotlin/com/barberia/feature/booking/domain/usecase/SalesUseCases.kt) |
| `ObserveMyAppointmentsUseCase` | BookingRepository | `BookingDest`, `HomeDest` | [BookingUseCases.kt](../feature/booking/domain/src/main/kotlin/com/barberia/feature/booking/domain/usecase/BookingUseCases.kt) |
| `ObserveMyLoyaltyUseCase` | BookingRepository | ⚠️ ninguna | [LoyaltyUseCases.kt](../feature/booking/domain/src/main/kotlin/com/barberia/feature/booking/domain/usecase/LoyaltyUseCases.kt) |
| `ObserveNewsUseCase` | NewsRepository | `NewsDest`, `VendorNewsDest` | [NewsUseCases.kt](../feature/news/domain/src/main/kotlin/com/barberia/feature/news/domain/NewsUseCases.kt) |
| `ObservePendingProfileUseCase` | SessionRepository | `CompleteProfileDest` | [AuthUseCases.kt](../feature/auth/domain/src/main/kotlin/com/barberia/feature/auth/domain/usecase/AuthUseCases.kt) |
| `ObserveReferralsUseCase` | BookingRepository | ⚠️ ninguna | [LoyaltyUseCases.kt](../feature/booking/domain/src/main/kotlin/com/barberia/feature/booking/domain/usecase/LoyaltyUseCases.kt) |
| `ObserveSessionDestinationUseCase` | SessionRepository | `OfflineDest`, `SplashDest` | [AuthUseCases.kt](../feature/auth/domain/src/main/kotlin/com/barberia/feature/auth/domain/usecase/AuthUseCases.kt) |
| `ObserveSessionUserUseCase` | — | `AgendaDest`, `BookingDest`, `CatalogBarbersDest`, `CatalogDest`, `ClientsDest`, `HomeDest`, `InventoryDest`, `NewsDest`, `SalesDest`, `VendorDest`, `VendorNewsDest`, `WalkInDest` | [Session.kt](../core/session/src/main/kotlin/com/barberia/core/session/Session.kt) |
| `ObserveShopThemeUseCase` | BookingRepository | ⚠️ ninguna | [AgendaUseCases.kt](../feature/booking/domain/src/main/kotlin/com/barberia/feature/booking/domain/usecase/AgendaUseCases.kt) |
| `ObserveUnmarkedUseCase` | BookingRepository | ⚠️ ninguna | [AgendaUseCases.kt](../feature/booking/domain/src/main/kotlin/com/barberia/feature/booking/domain/usecase/AgendaUseCases.kt) |
| `PendingRatingUseCase` | BookingRepository | ⚠️ ninguna | [RatingUseCases.kt](../feature/booking/domain/src/main/kotlin/com/barberia/feature/booking/domain/usecase/RatingUseCases.kt) |
| `PublishNewsUseCase` | NewsRepository | `VendorNewsDest` | [NewsUseCases.kt](../feature/news/domain/src/main/kotlin/com/barberia/feature/news/domain/NewsUseCases.kt) |
| `PublishPopularStyleUseCase` | BookingRepository | ⚠️ ninguna | [BookingUseCases.kt](../feature/booking/domain/src/main/kotlin/com/barberia/feature/booking/domain/usecase/BookingUseCases.kt) |
| `RateVisitUseCase` | BookingRepository | ⚠️ ninguna | [RatingUseCases.kt](../feature/booking/domain/src/main/kotlin/com/barberia/feature/booking/domain/usecase/RatingUseCases.kt) |
| `ReassignDayUseCase` | — | ⚠️ ninguna | [BookingUseCases.kt](../feature/booking/domain/src/main/kotlin/com/barberia/feature/booking/domain/usecase/BookingUseCases.kt) |
| `RedeemBarberInviteUseCase` | CatalogRepository, InviteRepository | ⚠️ ninguna | [InviteUseCases.kt](../feature/catalog/domain/src/main/kotlin/com/barberia/feature/catalog/domain/usecase/InviteUseCases.kt) |
| `RedeemRewardUseCase` | BookingRepository | `ClientsDest`, `HomeDest` | [LoyaltyUseCases.kt](../feature/booking/domain/src/main/kotlin/com/barberia/feature/booking/domain/usecase/LoyaltyUseCases.kt) |
| `RefreshSessionUseCase` | — | ⚠️ ninguna | [Session.kt](../core/session/src/main/kotlin/com/barberia/core/session/Session.kt) |
| `RegisterClientUseCase` | AuthRepository | `RegisterDest` | [AuthUseCases.kt](../feature/auth/domain/src/main/kotlin/com/barberia/feature/auth/domain/usecase/AuthUseCases.kt) |
| `RegisterOwnerUseCase` | AuthRepository, SessionRepository | `RegisterDest` | [AuthUseCases.kt](../feature/auth/domain/src/main/kotlin/com/barberia/feature/auth/domain/usecase/AuthUseCases.kt) |
| `RememberLastVisitUseCase` | — | `HomeDest` | [RevisitUseCases.kt](../feature/booking/domain/src/main/kotlin/com/barberia/feature/booking/domain/usecase/RevisitUseCases.kt) |
| `RemoveCutPhotoUseCase` | — | ⚠️ ninguna | [CutPhotoUseCases.kt](../feature/booking/domain/src/main/kotlin/com/barberia/feature/booking/domain/usecase/CutPhotoUseCases.kt) |
| `RemoveExtraUseCase` | BookingRepository | ⚠️ ninguna | [BookingUseCases.kt](../feature/booking/domain/src/main/kotlin/com/barberia/feature/booking/domain/usecase/BookingUseCases.kt) |
| `RemoveTimeOffUseCase` | CatalogEditor, CatalogRepository | `CatalogBarbersDest`, `CatalogDest`, `HomeDest` | [CatalogUseCases.kt](../feature/catalog/domain/src/main/kotlin/com/barberia/feature/catalog/domain/usecase/CatalogUseCases.kt) |
| `RenameBarberUseCase` | CatalogEditor, CatalogRepository | `CatalogBarbersDest`, `CatalogDest`, `HomeDest` | [CatalogUseCases.kt](../feature/catalog/domain/src/main/kotlin/com/barberia/feature/catalog/domain/usecase/CatalogUseCases.kt) |
| `RescheduleAppointmentUseCase` | BookingRepository | `BookingDest` | [BookingUseCases.kt](../feature/booking/domain/src/main/kotlin/com/barberia/feature/booking/domain/usecase/BookingUseCases.kt) |
| `ResendVerificationEmailUseCase` | AuthRepository | `HomeDest` | [AuthUseCases.kt](../feature/auth/domain/src/main/kotlin/com/barberia/feature/auth/domain/usecase/AuthUseCases.kt) |
| `RestoreLastVisitUseCase` | BookingRepository | ⚠️ ninguna | [RevisitUseCases.kt](../feature/booking/domain/src/main/kotlin/com/barberia/feature/booking/domain/usecase/RevisitUseCases.kt) |
| `RestorePenaltyCancellationsUseCase` | BookingRepository | `AgendaDest`, `HomeDest` | [AgendaUseCases.kt](../feature/booking/domain/src/main/kotlin/com/barberia/feature/booking/domain/usecase/AgendaUseCases.kt) |
| `ResumeLicenseUseCase` | VendorRepository | `VendorDest` | [VendorUseCases.kt](../feature/vendor/domain/src/main/kotlin/com/barberia/feature/vendor/domain/VendorUseCases.kt) |
| `RetrySessionUseCase` | SessionRepository | `OfflineDest`, `SplashDest` | [AuthUseCases.kt](../feature/auth/domain/src/main/kotlin/com/barberia/feature/auth/domain/usecase/AuthUseCases.kt) |
| `RevokeBarberAccessUseCase` | InviteRepository | `CatalogBarbersDest`, `CatalogDest`, `HomeDest` | [InviteUseCases.kt](../feature/catalog/domain/src/main/kotlin/com/barberia/feature/catalog/domain/usecase/InviteUseCases.kt) |
| `SaveScoreUseCase` | — | `GameDest` | [MemoryGame.kt](../feature/game/domain/src/main/kotlin/com/barberia/feature/game/domain/MemoryGame.kt) |
| `SaveVendorContactUseCase` | VendorRepository | `VendorDest` | [VendorUseCases.kt](../feature/vendor/domain/src/main/kotlin/com/barberia/feature/vendor/domain/VendorUseCases.kt) |
| `SearchClientsUseCase` | BookingRepository | `ClientsDest`, `HomeDest` | [LoyaltyUseCases.kt](../feature/booking/domain/src/main/kotlin/com/barberia/feature/booking/domain/usecase/LoyaltyUseCases.kt) |
| `SelectModeUseCase` | SessionRepository | `ModeSelectionDest` | [AuthUseCases.kt](../feature/auth/domain/src/main/kotlin/com/barberia/feature/auth/domain/usecase/AuthUseCases.kt) |
| `SellAtCounterUseCase` | BookingRepository | `SalesDest` | [SalesUseCases.kt](../feature/booking/domain/src/main/kotlin/com/barberia/feature/booking/domain/usecase/SalesUseCases.kt) |
| `SendPasswordResetUseCase` | AuthRepository | `LoginDest` | [AuthUseCases.kt](../feature/auth/domain/src/main/kotlin/com/barberia/feature/auth/domain/usecase/AuthUseCases.kt) |
| `SetBarberActiveUseCase` | CatalogEditor, CatalogRepository | `CatalogBarbersDest`, `CatalogDest`, `HomeDest` | [CatalogUseCases.kt](../feature/catalog/domain/src/main/kotlin/com/barberia/feature/catalog/domain/usecase/CatalogUseCases.kt) |
| `SetBarberScheduleUseCase` | CatalogEditor, CatalogRepository | `CatalogBarbersDest`, `CatalogDest`, `HomeDest` | [CatalogUseCases.kt](../feature/catalog/domain/src/main/kotlin/com/barberia/feature/catalog/domain/usecase/CatalogUseCases.kt) |
| `SetOwnerWorksUseCase` | CatalogEditor, CatalogRepository | ⚠️ ninguna | [CatalogUseCases.kt](../feature/catalog/domain/src/main/kotlin/com/barberia/feature/catalog/domain/usecase/CatalogUseCases.kt) |
| `SetServiceActiveUseCase` | CatalogEditor, CatalogRepository | `CatalogBarbersDest`, `CatalogDest`, `HomeDest` | [CatalogUseCases.kt](../feature/catalog/domain/src/main/kotlin/com/barberia/feature/catalog/domain/usecase/CatalogUseCases.kt) |
| `SetStockUseCase` | BookingRepository | `InventoryDest` | [SalesUseCases.kt](../feature/booking/domain/src/main/kotlin/com/barberia/feature/booking/domain/usecase/SalesUseCases.kt) |
| `ShiftFollowingUseCase` | — | ⚠️ ninguna | [BookingUseCases.kt](../feature/booking/domain/src/main/kotlin/com/barberia/feature/booking/domain/usecase/BookingUseCases.kt) |
| `SignInUseCase` | AuthRepository | `LoginDest` | [AuthUseCases.kt](../feature/auth/domain/src/main/kotlin/com/barberia/feature/auth/domain/usecase/AuthUseCases.kt) |
| `SignInWithGoogleUseCase` | AuthRepository | `LoginDest`, `RegisterDest` | [AuthUseCases.kt](../feature/auth/domain/src/main/kotlin/com/barberia/feature/auth/domain/usecase/AuthUseCases.kt) |
| `SignOutUseCase` | AuthRepository, SessionRepository | `CompleteProfileDest`, `HomeDest`, `ModeSelectionDest`, `OfflineDest`, `SplashDest` | [AuthUseCases.kt](../feature/auth/domain/src/main/kotlin/com/barberia/feature/auth/domain/usecase/AuthUseCases.kt) |
| `SkipRatingUseCase` | — | ⚠️ ninguna | [RatingUseCases.kt](../feature/booking/domain/src/main/kotlin/com/barberia/feature/booking/domain/usecase/RatingUseCases.kt) |
| `SuspendLicenseUseCase` | VendorRepository | `VendorDest` | [VendorUseCases.kt](../feature/vendor/domain/src/main/kotlin/com/barberia/feature/vendor/domain/VendorUseCases.kt) |
| `SyncRemindersUseCase` | — | `HomeDest` | [ReminderUseCases.kt](../feature/booking/domain/src/main/kotlin/com/barberia/feature/booking/domain/usecase/ReminderUseCases.kt) |
| `SyncRevisitReminderUseCase` | — | `HomeDest` | [RevisitUseCases.kt](../feature/booking/domain/src/main/kotlin/com/barberia/feature/booking/domain/usecase/RevisitUseCases.kt) |
| `TomorrowSummaryUseCase` | BookingRepository | ⚠️ ninguna | [ReminderUseCases.kt](../feature/booking/domain/src/main/kotlin/com/barberia/feature/booking/domain/usecase/ReminderUseCases.kt) |
| `UndoCounterSaleUseCase` | BookingRepository | ⚠️ ninguna | [SalesUseCases.kt](../feature/booking/domain/src/main/kotlin/com/barberia/feature/booking/domain/usecase/SalesUseCases.kt) |
| `UndoMarkUseCase` | BookingRepository | `AgendaDest`, `HomeDest` | [AgendaUseCases.kt](../feature/booking/domain/src/main/kotlin/com/barberia/feature/booking/domain/usecase/AgendaUseCases.kt) |
| `UpdateServiceUseCase` | CatalogEditor, CatalogRepository | `CatalogBarbersDest`, `CatalogDest`, `HomeDest` | [CatalogUseCases.kt](../feature/catalog/domain/src/main/kotlin/com/barberia/feature/catalog/domain/usecase/CatalogUseCases.kt) |

| Implementación | Implementa | Archivo |
|---|---|---|
| `FirestoreAccountDataRepository` | AccountDataRepository | [FirestoreAccountDataRepository.kt](../feature/booking/data/src/main/kotlin/com/barberia/feature/booking/data/repository/FirestoreAccountDataRepository.kt) |
| `FirestoreInviteRepository` | InviteRepository | [FirestoreInviteRepository.kt](../feature/catalog/data/src/main/kotlin/com/barberia/feature/catalog/data/repository/FirestoreInviteRepository.kt) |
| `FirestoreNewsRepository` | NewsRepository | [NewsData.kt](../feature/news/data/src/main/kotlin/com/barberia/feature/news/data/NewsData.kt) |
| `FirestoreVendorRepository` | VendorRepository | [VendorData.kt](../feature/vendor/data/src/main/kotlin/com/barberia/feature/vendor/data/VendorData.kt) |

## 6. Datos en Firestore (según las reglas)

✗ = prohibido explícitamente.

| Ruta | Operaciones |
|---|---|
| `/vendors/{uid}` | get, list ✗, write ✗ |
| `/config/{id}` | get, list ✗, delete ✗, create, update |
| `/news/{audience}` | get, list ✗, delete ✗, create, update |
| `/{path=**}/licenseHistory/{id}` | list |
| `/users/{uid}` | read, create, update, delete |
| `/deletedAccounts/{uid}` | get, create, update ✗, delete ✗ |
| `/tenants/{tenantId}` | get, list, create, update, update, delete |
| `/licenseHistory/{id}` | get, list, create, update ✗, delete |
| `/tenants/{tenantId}/catalog/{docId}` | get, list ✗, create, update, delete |
| `/tenants/{tenantId}/appointments/{apptId}` | get, list, create, update, delete |
| `/tenants/{tenantId}/stats/{month}` | get, list, delete, create, update |
| `/tenants/{tenantId}/inventory/{docId}` | get, create, update |
| `/tenants/{tenantId}/sales/{saleId}` | create, get, list, delete, update |
| `/tenants/{tenantId}/days/{dayId}` | get, list ✗, create, update, delete |
| `/tenants/{tenantId}/revoked/{staffUid}` | get, list, create, update ✗, delete |
| `/shareCodes/{code}` | get, list ✗, create, update ✗, delete |
| `/tenants/{tenantId}/clients/{clientUid}` | get, list, create, update, delete |
| `/tenants/{tenantId}/referrals/{friendUid}` | get, list, create, update, delete |
| `/staffInvites/{code}` | get, list, create, update, delete |
| `/{path=**}/appointments/{apptId}` | list |

## 7. ¿Dónde le muevo?

| Quiero cambiar… | Ve a… |
|---|---|
| Una regla de negocio (validación, cálculo) | `feature/<x>/domain/.../usecase` o `.../editor`, con su test en `src/test` |
| Lo que se ve en una pantalla | El archivo de la columna *Pantalla* (sección 3) |
| Qué pasa cuando el usuario toca algo | El *ViewModel* de esa pantalla → `handleIntent` |
| Cómo se guarda o lee en Firebase | `feature/<x>/data/.../firebase` (gateway) y su repositorio |
| Quién puede leer/escribir un dato | `firebase/firestore.rules` + `firebase/test/*.test.js` |
| A dónde va el usuario al iniciar sesión | `resolveDestination` en `feature/auth/domain/.../SessionState.kt` |
| Una ruta o botón de navegación | `app/.../navigation/BarberiaNavHost.kt` |
| Colores de los temas, radios y espacios | `core/designsystem/theme` (Palette.kt, Tokens.kt) |
| Botones, campos, chips, estados y demás piezas | `core/designsystem/components` |
| Íconos de cortes y barbas | `core/designsystem/icons` (generados por `scripts/haircuts.py`) |
| Configuración de Gradle común | `build-logic/convention` |
| Textos | `src/main/res/values/strings.xml` del módulo de la pantalla |
