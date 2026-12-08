package com.example.ui

import android.media.AudioManager
import android.media.ToneGenerator
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.widthIn
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.CalendarMonth
import androidx.compose.material.icons.outlined.ContentCut
import androidx.compose.material.icons.outlined.Dashboard
import androidx.compose.material.icons.outlined.EventNote
import androidx.compose.material.icons.outlined.Home
import androidx.compose.material.icons.outlined.Person
import androidx.compose.material.icons.outlined.Settings
import androidx.compose.material.icons.rounded.CalendarMonth
import androidx.compose.material.icons.rounded.ContentCut
import androidx.compose.material.icons.rounded.Dashboard
import androidx.compose.material.icons.rounded.EventNote
import androidx.compose.material.icons.rounded.Home
import androidx.compose.material.icons.rounded.Person
import androidx.compose.material.icons.rounded.Settings
import androidx.compose.material3.Badge
import androidx.compose.material3.BadgedBox
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.NavigationRail
import androidx.compose.material3.NavigationRailItem
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarDuration
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.credentials.CredentialManager
import androidx.lifecycle.ViewModelProvider.AndroidViewModelFactory.Companion.APPLICATION_KEY
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import com.example.R
import com.example.auth.AuthScreen
import com.example.auth.GoogleAuthHelper
import com.example.data.SalonRepository
import com.example.model.UiState
import com.example.ui.admin.AdminBookingsScreen
import com.example.ui.admin.AdminDashboardScreen
import com.example.ui.admin.AdminServicesScreen
import com.example.ui.admin.AdminSettingsScreen
import com.example.ui.customer.CustomerBookScreen
import com.example.ui.customer.CustomerBookingsScreen
import com.example.ui.customer.CustomerHomeScreen
import com.example.ui.customer.CustomerProfileScreen
import com.example.ui.theme.StyleStudioTheme
import com.example.util.TimeSlotUtils
import com.example.viewmodel.SalonAppViewModel
import com.google.firebase.Firebase
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.auth.auth
import com.google.firebase.firestore.FirebaseFirestore

private enum class CustomerTab(
    val labelRes: Int,
    val selectedIcon: ImageVector,
    val unselectedIcon: ImageVector,
    val testTag: String
) {
    HOME(R.string.nav_home, Icons.Rounded.Home, Icons.Outlined.Home, "nav_customer_home"),
    BOOK(R.string.nav_book, Icons.Rounded.ContentCut, Icons.Outlined.ContentCut, "nav_customer_book"),
    MY_BOOKINGS(R.string.nav_my_bookings, Icons.Rounded.CalendarMonth, Icons.Outlined.CalendarMonth, "nav_customer_bookings"),
    PROFILE(R.string.nav_profile, Icons.Rounded.Person, Icons.Outlined.Person, "nav_customer_profile")
}

private enum class AdminTab(
    val labelRes: Int,
    val selectedIcon: ImageVector,
    val unselectedIcon: ImageVector,
    val testTag: String
) {
    DASHBOARD(R.string.nav_dashboard, Icons.Rounded.Dashboard, Icons.Outlined.Dashboard, "nav_admin_dashboard"),
    BOOKINGS(R.string.nav_bookings, Icons.Rounded.EventNote, Icons.Outlined.EventNote, "nav_admin_bookings"),
    SERVICES(R.string.nav_services, Icons.Rounded.ContentCut, Icons.Outlined.ContentCut, "nav_admin_services"),
    SETTINGS(R.string.nav_settings, Icons.Rounded.Settings, Icons.Outlined.Settings, "nav_admin_settings")
}

@Composable
fun StyleStudioApp() {
    var currentUser by remember { mutableStateOf(Firebase.auth.currentUser) }

    DisposableEffect(Unit) {
        val listener = FirebaseAuth.AuthStateListener { auth ->
            currentUser = auth.currentUser
        }
        Firebase.auth.addAuthStateListener(listener)
        onDispose { Firebase.auth.removeAuthStateListener(listener) }
    }

    val user = currentUser
    if (user == null) {
        StyleStudioTheme {
            AuthScreen(onAuthSuccess = { currentUser = Firebase.auth.currentUser })
        }
    } else {
        key(user.uid) {
            AuthenticatedStudioShell(
                currentUserId = user.uid,
                onSignedOut = { currentUser = Firebase.auth.currentUser }
            )
        }
    }
}

@Composable
private fun AuthenticatedStudioShell(
    currentUserId: String,
    onSignedOut: () -> Unit
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val credentialManager = remember(context) { CredentialManager.create(context) }
    val snackbarHostState = remember { SnackbarHostState() }

    val viewModel: SalonAppViewModel = viewModel(
        key = currentUserId,
        factory = viewModelFactory {
            initializer {
                val app = checkNotNull(this[APPLICATION_KEY]) {
                    "APPLICATION_KEY missing from CreationExtras"
                }
                val databaseId = app.getString(R.string.firestore_database_id)
                val db = FirebaseFirestore.getInstance(databaseId)
                SalonAppViewModel(SalonRepository(db), currentUserId)
            }
        }
    )

    val isOnline by remember(context) { TimeSlotUtils.observeIsOnline(context) }
        .collectAsStateWithLifecycle(initialValue = true)

    val userProfileState by viewModel.userProfileState.collectAsStateWithLifecycle()
    val isAdminRole by viewModel.isAdminRole.collectAsStateWithLifecycle()
    val adminPreviewAsCustomer by viewModel.adminPreviewAsCustomer.collectAsStateWithLifecycle()
    val salonState by viewModel.salonConfigState.collectAsStateWithLifecycle()
    val optimisticActive by viewModel.optimisticSalonActive.collectAsStateWithLifecycle()
    val availableServicesState by viewModel.availableServicesState.collectAsStateWithLifecycle()
    val adminServicesState by viewModel.adminServicesState.collectAsStateWithLifecycle()
    val customerBookingsState by viewModel.customerBookingsState.collectAsStateWithLifecycle()
    val adminBookingsState by viewModel.adminBookingsState.collectAsStateWithLifecycle()
    val lockedSlots by viewModel.lockedSlotKeysForSelectedDate.collectAsStateWithLifecycle()
    val wizardState by viewModel.wizardState.collectAsStateWithLifecycle()
    val selectedServices by viewModel.selectedServicesLive.collectAsStateWithLifecycle()
    val pendingAdminCount by viewModel.pendingAdminCount.collectAsStateWithLifecycle()
    val soundAlertsEnabled by viewModel.soundAlertsEnabled.collectAsStateWithLifecycle()
    val darkThemeOverride by viewModel.darkThemeOverride.collectAsStateWithLifecycle()
    val isSavingProfile by viewModel.isSavingProfile.collectAsStateWithLifecycle()
    val isSeedingData by viewModel.isSeedingData.collectAsStateWithLifecycle()

    var customerTab by rememberSaveable { mutableStateOf(CustomerTab.HOME) }
    var adminTab by rememberSaveable { mutableStateOf(AdminTab.DASHBOARD) }

    val showAdminShell = isAdminRole && !adminPreviewAsCustomer

    // Collect real-time toast messages
    LaunchedEffect(viewModel) {
        viewModel.toastMessages.collect { msg ->
            snackbarHostState.showSnackbar(
                message = msg,
                duration = SnackbarDuration.Short
            )
        }
    }

    // Play short chime on new incoming pending booking for Admin
    LaunchedEffect(viewModel) {
        viewModel.newPendingBookingBeep.collect {
            try {
                val tone = ToneGenerator(AudioManager.STREAM_NOTIFICATION, 75)
                tone.startTone(ToneGenerator.TONE_PROP_BEEP, 180)
            } catch (_: Exception) {
                // Ignore audio errors on headless/muted devices
            }
        }
    }

    // Handle back button to return to primary tab before exiting
    BackHandler(enabled = (showAdminShell && adminTab != AdminTab.DASHBOARD) || (!showAdminShell && customerTab != CustomerTab.HOME)) {
        if (showAdminShell) {
            adminTab = AdminTab.DASHBOARD
        } else {
            customerTab = CustomerTab.HOME
        }
    }

    val useDark = darkThemeOverride ?: isSystemInDarkTheme()
    val handleSignOut: () -> Unit = {
        GoogleAuthHelper.signOut(
            credentialManager = credentialManager,
            scope = scope,
            onSignOutComplete = onSignedOut
        )
    }

    val currentSalon = (salonState as? UiState.Success)?.data
    val currentUserName = (userProfileState as? UiState.Success)?.data?.name.orEmpty()

    StyleStudioTheme(darkTheme = useDark) {
        BoxWithConstraints(modifier = Modifier.fillMaxSize()) {
            val useNavigationRail = maxWidth >= 600.dp

            Scaffold(
                containerColor = MaterialTheme.colorScheme.background,
                contentWindowInsets = WindowInsets.safeDrawing,
                snackbarHost = { SnackbarHost(hostState = snackbarHostState) },
                bottomBar = {
                    if (!useNavigationRail) {
                        if (showAdminShell) {
                            NavigationBar(containerColor = MaterialTheme.colorScheme.surface) {
                                AdminTab.entries.forEach { tab ->
                                    val selected = adminTab == tab
                                    NavigationBarItem(
                                        selected = selected,
                                        onClick = { adminTab = tab },
                                        icon = {
                                            if (tab == AdminTab.BOOKINGS && pendingAdminCount > 0) {
                                                BadgedBox(
                                                    badge = { Badge { Text(pendingAdminCount.toString()) } }
                                                ) {
                                                    Icon(
                                                        imageVector = if (selected) tab.selectedIcon else tab.unselectedIcon,
                                                        contentDescription = stringResource(tab.labelRes)
                                                    )
                                                }
                                            } else {
                                                Icon(
                                                    imageVector = if (selected) tab.selectedIcon else tab.unselectedIcon,
                                                    contentDescription = stringResource(tab.labelRes)
                                                )
                                            }
                                        },
                                        label = { Text(stringResource(tab.labelRes)) },
                                        modifier = Modifier.testTag(tab.testTag)
                                    )
                                }
                            }
                        } else {
                            NavigationBar(containerColor = MaterialTheme.colorScheme.surface) {
                                CustomerTab.entries.forEach { tab ->
                                    val selected = customerTab == tab
                                    NavigationBarItem(
                                        selected = selected,
                                        onClick = { customerTab = tab },
                                        icon = {
                                            Icon(
                                                imageVector = if (selected) tab.selectedIcon else tab.unselectedIcon,
                                                contentDescription = stringResource(tab.labelRes)
                                            )
                                        },
                                        label = { Text(stringResource(tab.labelRes)) },
                                        modifier = Modifier.testTag(tab.testTag)
                                    )
                                }
                            }
                        }
                    }
                }
            ) { innerPadding ->
                Row(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(innerPadding)
                ) {
                    if (useNavigationRail) {
                        NavigationRail(
                            containerColor = MaterialTheme.colorScheme.surface,
                            modifier = Modifier.fillMaxHeight()
                        ) {
                            if (showAdminShell) {
                                AdminTab.entries.forEach { tab ->
                                    val selected = adminTab == tab
                                    NavigationRailItem(
                                        selected = selected,
                                        onClick = { adminTab = tab },
                                        icon = {
                                            if (tab == AdminTab.BOOKINGS && pendingAdminCount > 0) {
                                                BadgedBox(
                                                    badge = { Badge { Text(pendingAdminCount.toString()) } }
                                                ) {
                                                    Icon(
                                                        imageVector = if (selected) tab.selectedIcon else tab.unselectedIcon,
                                                        contentDescription = stringResource(tab.labelRes)
                                                    )
                                                }
                                            } else {
                                                Icon(
                                                    imageVector = if (selected) tab.selectedIcon else tab.unselectedIcon,
                                                    contentDescription = stringResource(tab.labelRes)
                                                )
                                            }
                                        },
                                        label = { Text(stringResource(tab.labelRes)) },
                                        modifier = Modifier.testTag(tab.testTag)
                                    )
                                }
                            } else {
                                CustomerTab.entries.forEach { tab ->
                                    val selected = customerTab == tab
                                    NavigationRailItem(
                                        selected = selected,
                                        onClick = { customerTab = tab },
                                        icon = {
                                            Icon(
                                                imageVector = if (selected) tab.selectedIcon else tab.unselectedIcon,
                                                contentDescription = stringResource(tab.labelRes)
                                            )
                                        },
                                        label = { Text(stringResource(tab.labelRes)) },
                                        modifier = Modifier.testTag(tab.testTag)
                                    )
                                }
                            }
                        }
                    }

                    Box(
                        modifier = Modifier
                            .weight(1f)
                            .fillMaxHeight(),
                        contentAlignment = Alignment.TopCenter
                    ) {
                        Box(
                            modifier = Modifier
                                .fillMaxHeight()
                                .widthIn(max = 640.dp)
                        ) {
                            if (showAdminShell) {
                                when (adminTab) {
                                    AdminTab.DASHBOARD -> AdminDashboardScreen(
                                        salonState = salonState,
                                        optimisticActive = optimisticActive,
                                        bookingsState = adminBookingsState,
                                        soundAlertsEnabled = soundAlertsEnabled,
                                        isSeeding = isSeedingData,
                                        isOnline = isOnline,
                                        onToggleActive = viewModel::toggleSalonActiveOptimistic,
                                        onToggleSoundAlerts = viewModel::toggleSoundAlerts,
                                        onPreviewCustomerView = { viewModel.setAdminPreviewAsCustomer(true) },
                                        onSeedStarterData = viewModel::seedStarterData,
                                        onConfirmBooking = viewModel::confirmBookingAdmin,
                                        onCompleteBooking = viewModel::completeBookingAdmin,
                                        onOpenAllBookings = { adminTab = AdminTab.BOOKINGS },
                                        onToast = viewModel::emitToast
                                    )

                                    AdminTab.BOOKINGS -> AdminBookingsScreen(
                                        bookingsState = adminBookingsState,
                                        servicesState = adminServicesState,
                                        salon = currentSalon,
                                        onConfirmBooking = viewModel::confirmBookingAdmin,
                                        onCompleteBooking = viewModel::completeBookingAdmin,
                                        onCancelBooking = viewModel::cancelBooking,
                                        onToast = viewModel::emitToast
                                    )

                                    AdminTab.SERVICES -> AdminServicesScreen(
                                        servicesState = adminServicesState,
                                        salon = currentSalon,
                                        isSeeding = isSeedingData,
                                        onSaveService = viewModel::saveService,
                                        onToggleAvailable = viewModel::toggleServiceAvailability,
                                        onSeedStarterData = viewModel::seedStarterData
                                    )

                                    AdminTab.SETTINGS -> AdminSettingsScreen(
                                        salonState = salonState,
                                        darkThemeOverride = darkThemeOverride,
                                        onSaveSettings = { cfg -> viewModel.saveSalonSettings(cfg) },
                                        onSetDarkThemeOverride = viewModel::setDarkThemeOverride,
                                        onPreviewCustomerView = { viewModel.setAdminPreviewAsCustomer(true) },
                                        onSignOut = handleSignOut,
                                        onToast = viewModel::emitToast
                                    )
                                }
                            } else {
                                when (customerTab) {
                                    CustomerTab.HOME -> CustomerHomeScreen(
                                        salonState = salonState,
                                        bookingsState = customerBookingsState,
                                        userName = currentUserName,
                                        isOnline = isOnline,
                                        onBookNowClick = {
                                            viewModel.goToBookingStep(1)
                                            customerTab = CustomerTab.BOOK
                                        },
                                        onOpenMyBookings = { customerTab = CustomerTab.MY_BOOKINGS },
                                        onToast = viewModel::emitToast
                                    )

                                    CustomerTab.BOOK -> CustomerBookScreen(
                                        salonState = salonState,
                                        servicesState = availableServicesState,
                                        wizard = wizardState,
                                        selectedServices = selectedServices,
                                        lockedSlotKeys = lockedSlots,
                                        isOnline = isOnline,
                                        onSelectCategory = viewModel::selectCategory,
                                        onToggleService = viewModel::toggleServiceSelection,
                                        onGoToStep = viewModel::goToBookingStep,
                                        onSelectDate = viewModel::selectBookingDate,
                                        onSelectStartTime = { start ->
                                            if (start.isBlank()) viewModel.selectBookingDate(wizardState.selectedDateKey)
                                            else viewModel.selectBookingTime(start)
                                        },
                                        onNotesChanged = viewModel::updateBookingNotes,
                                        onConfirmBooking = { viewModel.confirmBooking(isOnline) },
                                        onResetWizard = viewModel::resetBookingWizard,
                                        onViewMyBookings = { customerTab = CustomerTab.MY_BOOKINGS },
                                        onToast = viewModel::emitToast
                                    )

                                    CustomerTab.MY_BOOKINGS -> CustomerBookingsScreen(
                                        bookingsState = customerBookingsState,
                                        salon = currentSalon,
                                        onCancelBooking = viewModel::cancelBooking,
                                        onBookNowClick = {
                                            viewModel.goToBookingStep(1)
                                            customerTab = CustomerTab.BOOK
                                        },
                                        onToast = viewModel::emitToast
                                    )

                                    CustomerTab.PROFILE -> CustomerProfileScreen(
                                        userProfileState = userProfileState,
                                        currentUserId = currentUserId,
                                        isAdminRole = isAdminRole,
                                        isViewingAsCustomer = adminPreviewAsCustomer,
                                        isSaving = isSavingProfile,
                                        darkThemeOverride = darkThemeOverride,
                                        onSaveProfile = viewModel::saveProfile,
                                        onSwitchToAdminView = { viewModel.setAdminPreviewAsCustomer(false) },
                                        onSetDarkThemeOverride = viewModel::setDarkThemeOverride,
                                        onSignOut = handleSignOut,
                                        onToast = viewModel::emitToast
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}
