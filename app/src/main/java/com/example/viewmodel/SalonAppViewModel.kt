package com.example.viewmodel

import android.util.Log
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.data.SalonClosedException
import com.example.data.SalonRepository
import com.example.data.SlotConflictException
import com.example.model.Booking
import com.example.model.BookingStatus
import com.example.model.SalonConfig
import com.example.model.SalonService
import com.example.model.UiState
import com.example.model.UserProfile
import com.example.util.TimeSlotUtils
import com.google.firebase.Firebase
import com.google.firebase.auth.auth
import com.google.firebase.firestore.FirebaseFirestoreException
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

data class BookingWizardState(
    val step: Int = 1, // 1 = Services, 2 = Date & Slot, 3 = Review, 4 = Confirmed
    val selectedCategory: String = "All",
    val selectedServiceIds: Set<String> = emptySet(),
    val selectedDateKey: String = TimeSlotUtils.todayDateKey(),
    val selectedStartTime: String? = null,
    val notes: String = "",
    val isSubmitting: Boolean = false,
    val errorMessage: String? = null,
    val confirmedBooking: Booking? = null
)

@OptIn(ExperimentalCoroutinesApi::class)
class SalonAppViewModel(
    private val repository: SalonRepository,
    val currentUserId: String
) : ViewModel() {

    companion object {
        private const val TAG = "SalonAppVM"
        private const val STOP_TIMEOUT_MILLIS = 5000L
    }

    private val _toastMessages = MutableSharedFlow<String>(extraBufferCapacity = 12)
    val toastMessages: SharedFlow<String> = _toastMessages.asSharedFlow()

    private val _newPendingBookingBeep = MutableSharedFlow<Unit>(extraBufferCapacity = 4)
    val newPendingBookingBeep: SharedFlow<Unit> = _newPendingBookingBeep.asSharedFlow()

    private val _adminPreviewAsCustomer = MutableStateFlow(false)
    val adminPreviewAsCustomer: StateFlow<Boolean> = _adminPreviewAsCustomer.asStateFlow()

    private val _soundAlertsEnabled = MutableStateFlow(true)
    val soundAlertsEnabled: StateFlow<Boolean> = _soundAlertsEnabled.asStateFlow()

    private val _darkThemeOverride = MutableStateFlow<Boolean?>(null)
    val darkThemeOverride: StateFlow<Boolean?> = _darkThemeOverride.asStateFlow()

    private val _optimisticSalonActive = MutableStateFlow<Boolean?>(null)
    val optimisticSalonActive: StateFlow<Boolean?> = _optimisticSalonActive.asStateFlow()

    private val _wizardState = MutableStateFlow(BookingWizardState())
    val wizardState: StateFlow<BookingWizardState> = _wizardState.asStateFlow()

    private val _isSavingProfile = MutableStateFlow(false)
    val isSavingProfile: StateFlow<Boolean> = _isSavingProfile.asStateFlow()

    private val _isSeedingData = MutableStateFlow(false)
    val isSeedingData: StateFlow<Boolean> = _isSeedingData.asStateFlow()

    // Track previous booking statuses for live customer & admin toast alerts
    private var lastKnownCustomerStatuses: Map<String, String>? = null
    private var lastKnownAdminPendingIds: Set<String>? = null

    init {
        viewModelScope.launch {
            val firebaseUser = Firebase.auth.currentUser
            if (firebaseUser != null && firebaseUser.uid == currentUserId) {
                val res = repository.ensureUserProfileExists(firebaseUser)
                res.onFailure { err ->
                    Log.w(TAG, "Profile bootstrap failed", err)
                    emitToast("Could not sync your profile. Please check your connection.")
                }
            }
        }
    }

    val userProfileState: StateFlow<UiState<UserProfile?>> =
        repository.observeUserProfile(currentUserId)
            .map<UserProfile?, UiState<UserProfile?>> { UiState.Success(it) }
            .catch { error ->
                val root = unwrapOrRethrow(error)
                Log.w(TAG, "Error observing user profile", root)
                emit(UiState.Error(root.message ?: "Failed to load user profile"))
            }
            .stateIn(
                scope = viewModelScope,
                started = SharingStarted.WhileSubscribed(STOP_TIMEOUT_MILLIS),
                initialValue = UiState.Loading
            )

    val isAdminRole: StateFlow<Boolean> = userProfileState
        .map { state ->
            val profile = (state as? UiState.Success)?.data
            val firebaseUser = Firebase.auth.currentUser
            (profile?.hasElevatedRole() == true) || repository.isBootstrappedAdminUser(firebaseUser)
        }
        .stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(STOP_TIMEOUT_MILLIS),
            initialValue = repository.isBootstrappedAdminUser(Firebase.auth.currentUser)
        )

    val salonConfigState: StateFlow<UiState<SalonConfig?>> =
        repository.observeSalonConfig(currentUserId)
            .map<SalonConfig?, UiState<SalonConfig?>> { config ->
                _optimisticSalonActive.value = null
                UiState.Success(config)
            }
            .catch { error ->
                val root = unwrapOrRethrow(error)
                Log.w(TAG, "Error observing salon config", root)
                emit(UiState.Error(root.message ?: "Failed to load salon info"))
            }
            .stateIn(
                scope = viewModelScope,
                started = SharingStarted.WhileSubscribed(STOP_TIMEOUT_MILLIS),
                initialValue = UiState.Loading
            )

    val availableServicesState: StateFlow<UiState<List<SalonService>>> =
        repository.observeAvailableServices(currentUserId)
            .map<List<SalonService>, UiState<List<SalonService>>> { services ->
                pruneUnavailableSelection(services)
                UiState.Success(services)
            }
            .catch { error ->
                val root = unwrapOrRethrow(error)
                Log.w(TAG, "Error observing services", root)
                emit(UiState.Error(root.message ?: "Failed to load services"))
            }
            .stateIn(
                scope = viewModelScope,
                started = SharingStarted.WhileSubscribed(STOP_TIMEOUT_MILLIS),
                initialValue = UiState.Loading
            )

    val adminServicesState: StateFlow<UiState<List<SalonService>>> = isAdminRole
        .flatMapLatest { admin ->
            if (!admin) {
                flowOf(UiState.Success(emptyList()))
            } else {
                repository.observeAllServicesAdmin(currentUserId)
                    .map<List<SalonService>, UiState<List<SalonService>>> { UiState.Success(it) }
                    .catch { error ->
                        val root = unwrapOrRethrow(error)
                        Log.w(TAG, "Error observing admin services", root)
                        emit(UiState.Error(root.message ?: "Failed to load service menu"))
                    }
            }
        }
        .stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(STOP_TIMEOUT_MILLIS),
            initialValue = UiState.Loading
        )

    val customerBookingsState: StateFlow<UiState<List<Booking>>> =
        repository.observeCustomerBookings(currentUserId)
            .map<List<Booking>, UiState<List<Booking>>> { bookings ->
                detectCustomerStatusChanges(bookings)
                UiState.Success(bookings)
            }
            .catch { error ->
                val root = unwrapOrRethrow(error)
                Log.w(TAG, "Error observing customer bookings", root)
                emit(UiState.Error(root.message ?: "Failed to load your bookings"))
            }
            .stateIn(
                scope = viewModelScope,
                started = SharingStarted.WhileSubscribed(STOP_TIMEOUT_MILLIS),
                initialValue = UiState.Loading
            )

    val adminBookingsState: StateFlow<UiState<List<Booking>>> = isAdminRole
        .flatMapLatest { admin ->
            if (!admin) {
                lastKnownAdminPendingIds = null
                flowOf(UiState.Success(emptyList()))
            } else {
                repository.observeAdminBookings(currentUserId, TimeSlotUtils.todayDateKey())
                    .map<List<Booking>, UiState<List<Booking>>> { bookings ->
                        detectNewAdminPendingBookings(bookings)
                        UiState.Success(bookings)
                    }
                    .catch { error ->
                        val root = unwrapOrRethrow(error)
                        Log.w(TAG, "Error observing admin bookings", root)
                        emit(UiState.Error(root.message ?: "Failed to load bookings inbox"))
                    }
            }
        }
        .stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(STOP_TIMEOUT_MILLIS),
            initialValue = UiState.Loading
        )

    val lockedSlotKeysForSelectedDate: StateFlow<Set<String>> = wizardState
        .map { it.selectedDateKey }
        .flatMapLatest { dateKey ->
            if (dateKey.length != 10) {
                flowOf(emptySet())
            } else {
                repository.observeSlotLocksForDate(currentUserId, dateKey)
                    .catch { error ->
                        val root = unwrapOrRethrow(error)
                        Log.w(TAG, "Error observing slotLocks for $dateKey", root)
                        emit(emptySet())
                    }
            }
        }
        .stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(STOP_TIMEOUT_MILLIS),
            initialValue = emptySet()
        )

    val pendingAdminCount: StateFlow<Int> = adminBookingsState
        .map { state ->
            (state as? UiState.Success)?.data?.count { it.parsedStatus == BookingStatus.PENDING } ?: 0
        }
        .stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(STOP_TIMEOUT_MILLIS),
            initialValue = 0
        )

    // Live check: if chosen start time becomes booked while customer is looking, clear selection
    val selectedServicesLive: StateFlow<List<SalonService>> =
        combine(availableServicesState, wizardState) { svcState, wiz ->
            val all = (svcState as? UiState.Success)?.data.orEmpty()
            all.filter { wiz.selectedServiceIds.contains(it.id) }
        }.stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(STOP_TIMEOUT_MILLIS),
            initialValue = emptyList()
        )

    private fun pruneUnavailableSelection(available: List<SalonService>) {
        val availableIds = available.map { it.id }.toSet()
        val currentSelected = _wizardState.value.selectedServiceIds
        val removed = currentSelected.filter { !availableIds.contains(it) }
        if (removed.isNotEmpty()) {
            _wizardState.update {
                it.copy(
                    selectedServiceIds = currentSelected.intersect(availableIds),
                    selectedStartTime = null
                )
            }
            emitToast("A selected service became unavailable and was removed from your list.")
        }
    }

    private fun detectCustomerStatusChanges(bookings: List<Booking>) {
        val currentMap = bookings.associate { it.id to it.status }
        val prev = lastKnownCustomerStatuses
        if (prev != null) {
            bookings.forEach { booking ->
                val oldStatus = prev[booking.id]
                if (oldStatus != null && oldStatus != booking.status) {
                    val labelDate = TimeSlotUtils.formatFriendlyDate(booking.date)
                    val labelTime = TimeSlotUtils.formatDisplayTime(booking.startTime)
                    val verb = when (booking.parsedStatus) {
                        BookingStatus.CONFIRMED -> "was confirmed"
                        BookingStatus.COMPLETED -> "was marked completed"
                        BookingStatus.CANCELLED -> "was cancelled"
                        BookingStatus.PENDING -> "is pending"
                    }
                    emitToast("Your booking for $labelDate at $labelTime $verb.")
                }
            }
        }
        lastKnownCustomerStatuses = currentMap
    }

    private fun detectNewAdminPendingBookings(bookings: List<Booking>) {
        val pendingNow = bookings.filter { it.parsedStatus == BookingStatus.PENDING }
        val pendingIds = pendingNow.map { it.id }.toSet()
        val prev = lastKnownAdminPendingIds
        if (prev != null) {
            val newlyAdded = pendingNow.filter { !prev.contains(it.id) }
            if (newlyAdded.isNotEmpty()) {
                val first = newlyAdded.first()
                emitToast("New booking from ${first.customerName} (${TimeSlotUtils.formatFriendlyDate(first.date)} ${TimeSlotUtils.formatDisplayTime(first.startTime)})")
                if (_soundAlertsEnabled.value) {
                    _newPendingBookingBeep.tryEmit(Unit)
                }
            }
        }
        lastKnownAdminPendingIds = pendingIds
    }

    fun emitToast(message: String) {
        _toastMessages.tryEmit(message)
    }

    fun setAdminPreviewAsCustomer(preview: Boolean) {
        _adminPreviewAsCustomer.value = preview
    }

    fun toggleSoundAlerts(enabled: Boolean) {
        _soundAlertsEnabled.value = enabled
    }

    fun setDarkThemeOverride(dark: Boolean?) {
        _darkThemeOverride.value = dark
    }

    // --- BOOKING WIZARD ACTIONS ---

    fun selectCategory(category: String) {
        _wizardState.update { it.copy(selectedCategory = category) }
    }

    fun toggleServiceSelection(serviceId: String) {
        _wizardState.update { state ->
            val updated = if (state.selectedServiceIds.contains(serviceId)) {
                state.selectedServiceIds - serviceId
            } else {
                if (state.selectedServiceIds.size >= 20) {
                    emitToast("Maximum 20 services per booking.")
                    state.selectedServiceIds
                } else {
                    state.selectedServiceIds + serviceId
                }
            }
            state.copy(
                selectedServiceIds = updated,
                selectedStartTime = null,
                errorMessage = null
            )
        }
    }

    fun goToBookingStep(step: Int) {
        _wizardState.update { state ->
            val targetDate = if (step == 2) {
                pickFirstOpenDateIfNeeded(state.selectedDateKey)
            } else {
                state.selectedDateKey
            }
            state.copy(
                step = step.coerceIn(1, 4),
                selectedDateKey = targetDate,
                errorMessage = null
            )
        }
    }

    private fun pickFirstOpenDateIfNeeded(currentDateKey: String): String {
        val config = (salonConfigState.value as? UiState.Success)?.data ?: return currentDateKey
        val closedSet = config.closedDays.map { it.toInt() }.toSet()
        val choices = TimeSlotUtils.generateDateStrip(config.maxAdvanceDays.toInt(), closedSet)
        val currentMatch = choices.firstOrNull { it.dateKey == currentDateKey && !it.isClosed }
        return currentMatch?.dateKey
            ?: choices.firstOrNull { !it.isClosed }?.dateKey
            ?: currentDateKey
    }

    fun selectBookingDate(dateKey: String) {
        _wizardState.update {
            it.copy(
                selectedDateKey = dateKey,
                selectedStartTime = null,
                errorMessage = null
            )
        }
    }

    fun selectBookingTime(startTime: String) {
        _wizardState.update { it.copy(selectedStartTime = startTime, errorMessage = null) }
    }

    fun updateBookingNotes(notes: String) {
        _wizardState.update { it.copy(notes = notes.take(300)) }
    }

    fun resetBookingWizard() {
        _wizardState.value = BookingWizardState(
            selectedDateKey = pickFirstOpenDateIfNeeded(TimeSlotUtils.todayDateKey())
        )
    }

    fun confirmBooking(isOnline: Boolean) {
        if (!isOnline) {
            emitToast("You are offline. Reconnect to confirm your booking.")
            return
        }
        val wiz = _wizardState.value
        if (wiz.isSubmitting) return

        val config = (salonConfigState.value as? UiState.Success)?.data
        if (config == null) {
            emitToast("Salon configuration is still loading.")
            return
        }
        if (!config.active && !config.allowBookingWhenInactive) {
            emitToast("The salon is currently closed and not accepting bookings.")
            return
        }

        val services = selectedServicesLive.value
        if (services.isEmpty()) {
            emitToast("Please select at least one service.")
            goToBookingStep(1)
            return
        }

        val startTime = wiz.selectedStartTime
        if (startTime == null) {
            emitToast("Please choose an available time slot.")
            goToBookingStep(2)
            return
        }

        val totalDuration = services.sumOf { it.durationMins }
        val slots = TimeSlotUtils.generateTimeSlots(
            dateKey = wiz.selectedDateKey,
            totalDurationMins = totalDuration,
            config = config,
            lockedSlotKeys = lockedSlotKeysForSelectedDate.value
        )
        val chosenSlot = slots.firstOrNull { it.startTime == startTime }
        if (chosenSlot == null || chosenSlot.state != com.example.util.SlotState.AVAILABLE) {
            _wizardState.update {
                it.copy(
                    step = 2,
                    selectedStartTime = null,
                    errorMessage = "That time was just taken — please pick another."
                )
            }
            emitToast("That time was just taken — please pick another.")
            return
        }

        val profile = (userProfileState.value as? UiState.Success)?.data
        val fallbackUser = Firebase.auth.currentUser
        val customerName = profile?.name?.takeIf { it.isNotBlank() }
            ?: fallbackUser?.displayName?.takeIf { it.isNotBlank() }
            ?: "Customer"
        val customerPhone = profile?.phone.orEmpty()

        viewModelScope.launch {
            _wizardState.update { it.copy(isSubmitting = true, errorMessage = null) }
            val result = repository.createBookingAtomically(
                customerName = customerName,
                customerPhone = customerPhone,
                selectedServices = services,
                dateKey = wiz.selectedDateKey,
                startTime = chosenSlot.startTime,
                endTime = chosenSlot.endTime,
                slotKeys = chosenSlot.requiredSlotKeys,
                notes = wiz.notes
            )
            result.fold(
                onSuccess = { created ->
                    _wizardState.update {
                        it.copy(
                            isSubmitting = false,
                            step = 4,
                            confirmedBooking = created,
                            errorMessage = null
                        )
                    }
                    emitToast("Booking submitted! Reference ${created.referenceCode}.")
                },
                onFailure = { error ->
                    when (error) {
                        is SlotConflictException -> {
                            _wizardState.update {
                                it.copy(
                                    isSubmitting = false,
                                    step = 2,
                                    selectedStartTime = null,
                                    errorMessage = error.message
                                )
                            }
                            emitToast(error.message ?: "That time was just taken — please pick another.")
                        }
                        is SalonClosedException -> {
                            _wizardState.update {
                                it.copy(
                                    isSubmitting = false,
                                    errorMessage = error.message
                                )
                            }
                            emitToast(error.message ?: "Salon is currently closed.")
                        }
                        else -> {
                            val msg = error.localizedMessage ?: "Booking failed. Please try again."
                            _wizardState.update { it.copy(isSubmitting = false, errorMessage = msg) }
                            emitToast(msg)
                        }
                    }
                }
            )
        }
    }

    // --- CUSTOMER & ADMIN BOOKING MUTATIONS ---

    fun cancelBooking(booking: Booking, reason: String = "") {
        viewModelScope.launch {
            val res = repository.cancelBookingAtomically(booking, reason)
            res.fold(
                onSuccess = { emitToast("Booking cancelled and time slots released.") },
                onFailure = { err ->
                    emitToast(err.localizedMessage ?: "Could not cancel booking.")
                }
            )
        }
    }

    fun confirmBookingAdmin(bookingId: String) {
        viewModelScope.launch {
            val res = repository.updateBookingStatusAdmin(bookingId, "confirmed")
            res.fold(
                onSuccess = { emitToast("Booking confirmed.") },
                onFailure = { err -> emitToast(err.localizedMessage ?: "Failed to confirm booking.") }
            )
        }
    }

    fun completeBookingAdmin(bookingId: String) {
        viewModelScope.launch {
            val res = repository.updateBookingStatusAdmin(bookingId, "completed")
            res.fold(
                onSuccess = { emitToast("Booking marked as completed.") },
                onFailure = { err -> emitToast(err.localizedMessage ?: "Failed to complete booking.") }
            )
        }
    }

    // --- PROFILE ---

    fun saveProfile(name: String, phone: String) {
        if (_isSavingProfile.value) return
        viewModelScope.launch {
            _isSavingProfile.value = true
            val res = repository.updateUserProfile(currentUserId, name, phone)
            _isSavingProfile.value = false
            res.fold(
                onSuccess = { emitToast("Profile updated.") },
                onFailure = { err -> emitToast(err.localizedMessage ?: "Failed to save profile.") }
            )
        }
    }

    // --- ADMIN SALON CONTROLS ---

    fun toggleSalonActiveOptimistic(newActive: Boolean) {
        _optimisticSalonActive.value = newActive
        viewModelScope.launch {
            val res = repository.toggleSalonActive(newActive)
            res.fold(
                onSuccess = {
                    emitToast(if (newActive) "Salon is now Open Now." else "Salon is now Closed.")
                },
                onFailure = { err ->
                    _optimisticSalonActive.value = null
                    emitToast(err.localizedMessage ?: "Could not update salon status.")
                }
            )
        }
    }

    fun saveSalonSettings(config: SalonConfig, onSaved: () -> Unit = {}) {
        val isNew = (salonConfigState.value as? UiState.Success)?.data == null
        viewModelScope.launch {
            val res = repository.saveSalonConfig(config, isNew = isNew)
            res.fold(
                onSuccess = {
                    emitToast("Salon settings saved live.")
                    onSaved()
                },
                onFailure = { err ->
                    emitToast(err.localizedMessage ?: "Could not save salon settings.")
                }
            )
        }
    }

    fun saveService(service: SalonService, isNew: Boolean, onDone: () -> Unit = {}) {
        viewModelScope.launch {
            val res = repository.upsertService(service, isNew = isNew)
            res.fold(
                onSuccess = {
                    emitToast(if (isNew) "Service added." else "Service updated.")
                    onDone()
                },
                onFailure = { err ->
                    emitToast(err.localizedMessage ?: "Could not save service.")
                }
            )
        }
    }

    fun toggleServiceAvailability(serviceId: String, available: Boolean) {
        viewModelScope.launch {
            val res = repository.toggleServiceAvailable(serviceId, available)
            res.fold(
                onSuccess = {
                    emitToast(if (available) "Service enabled." else "Service marked unavailable.")
                },
                onFailure = { err ->
                    emitToast(err.localizedMessage ?: "Could not update service availability.")
                }
            )
        }
    }

    fun seedStarterData() {
        if (_isSeedingData.value) return
        val needsSalon = (salonConfigState.value as? UiState.Success)?.data == null
        viewModelScope.launch {
            _isSeedingData.value = true
            val res = repository.seedStarterData(createSalonIfMissing = needsSalon)
            _isSeedingData.value = false
            res.fold(
                onSuccess = { emitToast("Starter salon profile & 10 services added.") },
                onFailure = { err -> emitToast(err.localizedMessage ?: "Failed to seed starter data.") }
            )
        }
    }

    private fun unwrapOrRethrow(error: Throwable): Throwable {
        val firestoreError = generateSequence(error) { it.cause }
            .filterIsInstance<FirebaseFirestoreException>()
            .firstOrNull()
        if (firestoreError == null && error is CancellationException) throw error
        return firestoreError ?: error
    }
}
