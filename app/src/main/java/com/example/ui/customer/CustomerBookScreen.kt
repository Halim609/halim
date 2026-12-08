package com.example.ui.customer

import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.automirrored.rounded.ArrowForward
import androidx.compose.material.icons.rounded.AccessTime
import androidx.compose.material.icons.rounded.CalendarMonth
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.ContentCut
import androidx.compose.material.icons.rounded.EventAvailable
import androidx.compose.material.icons.rounded.Info
import androidx.compose.material.icons.rounded.LocationOn
import androidx.compose.material.icons.rounded.Payments
import androidx.compose.material.icons.rounded.WarningAmber
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.model.BookingStatus
import com.example.model.SalonConfig
import com.example.model.SalonService
import com.example.model.UiState
import com.example.ui.components.BookingStatusPill
import com.example.ui.components.OfflineBanner
import com.example.ui.components.SkeletonCardPlaceholder
import com.example.ui.components.StudioCard
import com.example.ui.components.StudioEmptyState
import com.example.ui.theme.LocalStudioColors
import com.example.util.SlotState
import com.example.util.TimeSlotUtils
import com.example.viewmodel.BookingWizardState

@Composable
fun CustomerBookScreen(
    salonState: UiState<SalonConfig?>,
    servicesState: UiState<List<SalonService>>,
    wizard: BookingWizardState,
    selectedServices: List<SalonService>,
    lockedSlotKeys: Set<String>,
    isOnline: Boolean,
    onSelectCategory: (String) -> Unit,
    onToggleService: (String) -> Unit,
    onGoToStep: (Int) -> Unit,
    onSelectDate: (String) -> Unit,
    onSelectStartTime: (String) -> Unit,
    onNotesChanged: (String) -> Unit,
    onConfirmBooking: () -> Unit,
    onResetWizard: () -> Unit,
    onViewMyBookings: () -> Unit,
    onToast: (String) -> Unit
) {
    val studioColors = LocalStudioColors.current
    val salon = (salonState as? UiState.Success)?.data
    val currency = salon?.currency ?: "₹"

    // Handle system Back button inside Steps 2 & 3
    BackHandler(enabled = wizard.step in 2..3) {
        onGoToStep(wizard.step - 1)
    }

    if (salonState is UiState.Loading || servicesState is UiState.Loading) {
        LazyColumn(
            modifier = Modifier.fillMaxSize(),
            contentPadding = PaddingValues(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            item { SkeletonCardPlaceholder(height = 72.dp) }
            items(4) { SkeletonCardPlaceholder(height = 96.dp) }
        }
        return
    }

    if (salon == null) {
        Box(modifier = Modifier.fillMaxSize().padding(16.dp)) {
            StudioEmptyState(
                icon = Icons.Rounded.ContentCut,
                title = stringResource(R.string.salon_setting_up_title),
                subtitle = stringResource(R.string.salon_setting_up_body)
            )
        }
        return
    }

    val services = (servicesState as? UiState.Success)?.data.orEmpty()
    val bookingBlockedByClosed = !salon.active && !salon.allowBookingWhenInactive
    val totalPrice = selectedServices.sumOf { it.price }
    val totalDurationMins = selectedServices.sumOf { it.durationMins }

    Box(modifier = Modifier.fillMaxSize()) {
        Column(modifier = Modifier.fillMaxSize()) {
            // Top step progress header (for steps 1–3)
            if (wizard.step in 1..3) {
                BookingStepHeader(
                    step = wizard.step,
                    onBack = if (wizard.step > 1) {
                        { onGoToStep(wizard.step - 1) }
                    } else null
                )
            }

            if (!isOnline) {
                Box(modifier = Modifier.padding(horizontal = 16.dp, vertical = 6.dp)) {
                    OfflineBanner()
                }
            }

            if (bookingBlockedByClosed && wizard.step in 1..3) {
                Surface(
                    shape = RoundedCornerShape(12.dp),
                    color = studioColors.dangerBg,
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 16.dp, vertical = 6.dp)
                ) {
                    Row(
                        modifier = Modifier.padding(12.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.WarningAmber,
                            contentDescription = null,
                            tint = studioColors.dangerText,
                            modifier = Modifier.size(18.dp)
                        )
                        Text(
                            text = stringResource(R.string.booking_blocked_closed),
                            style = MaterialTheme.typography.bodySmall,
                            color = studioColors.dangerText
                        )
                    }
                }
            }

            when (wizard.step) {
                1 -> Step1ServicesSelection(
                    services = services,
                    selectedCategory = wizard.selectedCategory,
                    selectedServiceIds = wizard.selectedServiceIds,
                    currency = currency,
                    onSelectCategory = onSelectCategory,
                    onToggleService = onToggleService,
                    bottomInsetPadding = if (selectedServices.isNotEmpty()) 96.dp else 16.dp
                )

                2 -> Step2DateAndSlotPicker(
                    salon = salon,
                    totalDurationMins = totalDurationMins,
                    selectedDateKey = wizard.selectedDateKey,
                    selectedStartTime = wizard.selectedStartTime,
                    lockedSlotKeys = lockedSlotKeys,
                    errorMessage = wizard.errorMessage,
                    onSelectDate = onSelectDate,
                    onSelectStartTime = onSelectStartTime,
                    onContinue = { onGoToStep(3) },
                    onToast = onToast
                )

                3 -> Step3ReviewAndConfirm(
                    salon = salon,
                    selectedServices = selectedServices,
                    totalPrice = totalPrice,
                    totalDurationMins = totalDurationMins,
                    selectedDateKey = wizard.selectedDateKey,
                    selectedStartTime = wizard.selectedStartTime.orEmpty(),
                    notes = wizard.notes,
                    isSubmitting = wizard.isSubmitting,
                    errorMessage = wizard.errorMessage,
                    canSubmit = isOnline && !bookingBlockedByClosed && !wizard.isSubmitting,
                    onNotesChanged = onNotesChanged,
                    onConfirm = onConfirmBooking
                )

                4 -> Step4ConfirmedView(
                    salon = salon,
                    wizard = wizard,
                    onBookAnother = onResetWizard,
                    onViewMyBookings = {
                        onResetWizard()
                        onViewMyBookings()
                    },
                    onToast = onToast
                )
            }
        }

        // Sticky Summary Bar on Step 1 when >= 1 service selected
        AnimatedVisibility(
            visible = wizard.step == 1 && selectedServices.isNotEmpty(),
            enter = slideInVertically(initialOffsetY = { it }) + fadeIn(),
            exit = slideOutVertically(targetOffsetY = { it }) + fadeOut(),
            modifier = Modifier
                .align(Alignment.BottomCenter)
                .padding(horizontal = 12.dp, vertical = 10.dp)
        ) {
            Surface(
                shape = RoundedCornerShape(18.dp),
                color = MaterialTheme.colorScheme.secondary,
                shadowElevation = 6.dp,
                modifier = Modifier.fillMaxWidth()
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 16.dp, vertical = 12.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        val svcWord = if (selectedServices.size == 1) "1 service" else "${selectedServices.size} services"
                        Text(
                            text = "$svcWord · ${TimeSlotUtils.formatDuration(totalDurationMins)}",
                            style = MaterialTheme.typography.labelMedium,
                            color = MaterialTheme.colorScheme.onSecondary.copy(alpha = 0.78f)
                        )
                        Text(
                            text = TimeSlotUtils.formatPrice(currency, totalPrice),
                            style = MaterialTheme.typography.titleLarge,
                            color = MaterialTheme.colorScheme.onSecondary
                        )
                    }
                    Button(
                        onClick = { onGoToStep(2) },
                        enabled = !bookingBlockedByClosed,
                        shape = RoundedCornerShape(12.dp),
                        modifier = Modifier
                            .height(48.dp)
                            .testTag("book_step1_continue")
                    ) {
                        Text(stringResource(R.string.action_continue))
                        Spacer(modifier = Modifier.width(6.dp))
                        Icon(
                            imageVector = Icons.AutoMirrored.Rounded.ArrowForward,
                            contentDescription = null,
                            modifier = Modifier.size(18.dp)
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun BookingStepHeader(
    step: Int,
    onBack: (() -> Unit)?
) {
    val titles = listOf("Choose Services", "Date & Time", "Review & Confirm")
    val currentTitle = titles.getOrElse(step - 1) { "Book" }
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 16.dp, vertical = 10.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically
        ) {
            if (onBack != null) {
                IconButton(
                    onClick = onBack,
                    modifier = Modifier.testTag("book_step_back_button")
                ) {
                    Icon(
                        imageVector = Icons.AutoMirrored.Rounded.ArrowBack,
                        contentDescription = "Back"
                    )
                }
            }
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = "Step $step of 3",
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.primary
                )
                Text(
                    text = currentTitle,
                    style = MaterialTheme.typography.headlineSmall,
                    color = MaterialTheme.colorScheme.onBackground
                )
            }
        }
        // Subtle 3-segment progress bar
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            (1..3).forEach { idx ->
                Box(
                    modifier = Modifier
                        .weight(1f)
                        .height(4.dp)
                        .clip(CircleShape)
                        .background(
                            if (idx <= step) MaterialTheme.colorScheme.primary
                            else MaterialTheme.colorScheme.surfaceVariant
                        )
                )
            }
        }
    }
}

@Composable
private fun Step1ServicesSelection(
    services: List<SalonService>,
    selectedCategory: String,
    selectedServiceIds: Set<String>,
    currency: String,
    onSelectCategory: (String) -> Unit,
    onToggleService: (String) -> Unit,
    bottomInsetPadding: androidx.compose.ui.unit.Dp
) {
    val categories = remember(services) {
        listOf("All") + services.map { it.category }.distinct()
    }
    val filtered = remember(services, selectedCategory) {
        if (selectedCategory == "All") services
        else services.filter { it.category == selectedCategory }
    }
    val grouped = remember(filtered) {
        filtered.groupBy { it.category }
    }

    if (services.isEmpty()) {
        Box(modifier = Modifier.fillMaxSize().padding(16.dp)) {
            StudioEmptyState(
                icon = Icons.Rounded.ContentCut,
                title = "No services available yet",
                subtitle = "The salon hasn't published available services yet. Please check back soon."
            )
        }
        return
    }

    Column(modifier = Modifier.fillMaxSize()) {
        LazyRow(
            contentPadding = PaddingValues(horizontal = 16.dp, vertical = 4.dp),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            items(categories, key = { it }) { category ->
                val isSelected = selectedCategory == category
                FilterChip(
                    selected = isSelected,
                    onClick = { onSelectCategory(category) },
                    label = {
                        Text(
                            text = category,
                            style = MaterialTheme.typography.labelMedium
                        )
                    },
                    shape = CircleShape,
                    colors = FilterChipDefaults.filterChipColors(
                        selectedContainerColor = MaterialTheme.colorScheme.primary,
                        selectedLabelColor = MaterialTheme.colorScheme.onPrimary
                    )
                )
            }
        }

        LazyColumn(
            modifier = Modifier.weight(1f),
            contentPadding = PaddingValues(
                start = 16.dp,
                end = 16.dp,
                top = 8.dp,
                bottom = bottomInsetPadding
            ),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            grouped.forEach { (categoryName, catServices) ->
                item(key = "cat_$categoryName") {
                    Text(
                        text = categoryName,
                        style = MaterialTheme.typography.titleMedium,
                        color = MaterialTheme.colorScheme.onBackground,
                        modifier = Modifier.padding(top = 6.dp, bottom = 2.dp)
                    )
                }
                items(catServices, key = { it.id }) { service ->
                    val isSelected = selectedServiceIds.contains(service.id)
                    ServiceSelectionCard(
                        service = service,
                        currency = currency,
                        isSelected = isSelected,
                        onClick = { onToggleService(service.id) }
                    )
                }
            }
        }
    }
}

@Composable
private fun ServiceSelectionCard(
    service: SalonService,
    currency: String,
    isSelected: Boolean,
    onClick: () -> Unit
) {
    val studioColors = LocalStudioColors.current
    val borderColor = if (isSelected) MaterialTheme.colorScheme.primary else studioColors.border
    val bgColor = if (isSelected) {
        MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.45f)
    } else {
        MaterialTheme.colorScheme.surface
    }

    Surface(
        shape = RoundedCornerShape(16.dp),
        color = bgColor,
        border = BorderStroke(if (isSelected) 1.5.dp else 1.dp, borderColor),
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(16.dp))
            .clickable(onClick = onClick)
            .testTag("service_card_${service.id}")
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(14.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Column(
                modifier = Modifier.weight(1f),
                verticalArrangement = Arrangement.spacedBy(4.dp)
            ) {
                Text(
                    text = service.name,
                    style = MaterialTheme.typography.titleMedium,
                    color = MaterialTheme.colorScheme.onSurface
                )
                if (service.description.isNotBlank()) {
                    Text(
                        text = service.description,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis
                    )
                }
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                    modifier = Modifier.padding(top = 2.dp)
                ) {
                    Surface(
                        shape = CircleShape,
                        color = MaterialTheme.colorScheme.surfaceVariant
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(4.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.AccessTime,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.onSurfaceVariant,
                                modifier = Modifier.size(13.dp)
                            )
                            Text(
                                text = TimeSlotUtils.formatDuration(service.durationMins),
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                    Text(
                        text = TimeSlotUtils.formatPrice(currency, service.price),
                        style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold),
                        color = MaterialTheme.colorScheme.onSurface
                    )
                }
            }

            // Check Circle
            Box(
                modifier = Modifier
                    .size(28.dp)
                    .clip(CircleShape)
                    .background(
                        if (isSelected) MaterialTheme.colorScheme.primary
                        else MaterialTheme.colorScheme.surfaceVariant
                    ),
                contentAlignment = Alignment.Center
            ) {
                if (isSelected) {
                    Icon(
                        imageVector = Icons.Rounded.Check,
                        contentDescription = "Selected",
                        tint = MaterialTheme.colorScheme.onPrimary,
                        modifier = Modifier.size(18.dp)
                    )
                }
            }
        }
    }
}

@Composable
private fun Step2DateAndSlotPicker(
    salon: SalonConfig,
    totalDurationMins: Long,
    selectedDateKey: String,
    selectedStartTime: String?,
    lockedSlotKeys: Set<String>,
    errorMessage: String?,
    onSelectDate: (String) -> Unit,
    onSelectStartTime: (String) -> Unit,
    onContinue: () -> Unit,
    onToast: (String) -> Unit
) {
    val studioColors = LocalStudioColors.current
    val closedSet = remember(salon.closedDays) { salon.closedDays.map { it.toInt() }.toSet() }
    val dateChoices = remember(salon.maxAdvanceDays, closedSet) {
        TimeSlotUtils.generateDateStrip(salon.maxAdvanceDays.toInt(), closedSet)
    }
    val slots = remember(selectedDateKey, totalDurationMins, salon, lockedSlotKeys) {
        TimeSlotUtils.generateTimeSlots(
            dateKey = selectedDateKey,
            totalDurationMins = totalDurationMins,
            config = salon,
            lockedSlotKeys = lockedSlotKeys
        )
    }

    // If the selected start time gets booked live by another user while viewing Step 2, alert immediately
    LaunchedEffect(slots, selectedStartTime) {
        if (selectedStartTime != null) {
            val match = slots.firstOrNull { it.startTime == selectedStartTime }
            if (match != null && match.state != SlotState.AVAILABLE) {
                onSelectStartTime("")
                onToast("That time was just taken — please pick another.")
            }
        }
    }

    val slotsNeeded = TimeSlotUtils.calculateSlotCount(totalDurationMins, salon.slotIntervalMins)

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp)
    ) {
        if (errorMessage != null) {
            item {
                Surface(
                    shape = RoundedCornerShape(12.dp),
                    color = studioColors.dangerBg,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Text(
                        text = errorMessage,
                        style = MaterialTheme.typography.bodySmall,
                        color = studioColors.dangerText,
                        modifier = Modifier.padding(12.dp)
                    )
                }
            }
        }

        item {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text(
                    text = "Select Date",
                    style = MaterialTheme.typography.titleMedium,
                    color = MaterialTheme.colorScheme.onBackground
                )
                LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    items(dateChoices, key = { it.dateKey }) { choice ->
                        val isSelected = choice.dateKey == selectedDateKey
                        val bgColor = when {
                            choice.isClosed -> MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.5f)
                            isSelected -> MaterialTheme.colorScheme.primary
                            else -> MaterialTheme.colorScheme.surface
                        }
                        val fgColor = when {
                            choice.isClosed -> MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.5f)
                            isSelected -> MaterialTheme.colorScheme.onPrimary
                            else -> MaterialTheme.colorScheme.onSurface
                        }
                        Surface(
                            shape = RoundedCornerShape(14.dp),
                            color = bgColor,
                            border = BorderStroke(
                                1.dp,
                                if (isSelected) MaterialTheme.colorScheme.primary else studioColors.border
                            ),
                            modifier = Modifier
                                .width(68.dp)
                                .clip(RoundedCornerShape(14.dp))
                                .clickable(enabled = !choice.isClosed) {
                                    onSelectDate(choice.dateKey)
                                }
                                .testTag("date_pill_${choice.dateKey}")
                        ) {
                            Column(
                                modifier = Modifier.padding(vertical = 10.dp, horizontal = 6.dp),
                                horizontalAlignment = Alignment.CenterHorizontally,
                                verticalArrangement = Arrangement.spacedBy(2.dp)
                            ) {
                                Text(
                                    text = choice.dayShort,
                                    style = MaterialTheme.typography.labelSmall,
                                    color = fgColor.copy(alpha = 0.8f)
                                )
                                Text(
                                    text = choice.dayNumber,
                                    style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                                    color = fgColor
                                )
                                Text(
                                    text = if (choice.isClosed) "Off" else choice.monthShort,
                                    style = MaterialTheme.typography.labelSmall,
                                    color = fgColor.copy(alpha = 0.8f)
                                )
                            }
                        }
                    }
                }
            }
        }

        item {
            Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                Text(
                    text = "Available Start Times",
                    style = MaterialTheme.typography.titleMedium,
                    color = MaterialTheme.colorScheme.onBackground
                )
                Text(
                    text = "Needs ${TimeSlotUtils.formatDuration(totalDurationMins)} ($slotsNeeded consecutive ${salon.slotIntervalMins}-min slot${if (slotsNeeded > 1) "s" else ""}). ${stringResource(R.string.times_local_notice)}",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }

        if (slots.none { it.state == SlotState.AVAILABLE }) {
            item {
                StudioEmptyState(
                    icon = Icons.Rounded.CalendarMonth,
                    title = "No open slots on this date",
                    subtitle = "All slots are booked or past today's lead time. Try picking another date above."
                )
            }
        } else {
            val rows = slots.chunked(3)
            items(rows.size) { rowIndex ->
                val rowSlots = rows[rowIndex]
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    rowSlots.forEach { slot ->
                        val isSelected = selectedStartTime == slot.startTime && slot.state == SlotState.AVAILABLE
                        val enabled = slot.state == SlotState.AVAILABLE
                        val bg = when {
                            isSelected -> MaterialTheme.colorScheme.primary
                            slot.state == SlotState.BOOKED -> studioColors.neutralBg
                            slot.state == SlotState.UNAVAILABLE -> MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.45f)
                            else -> MaterialTheme.colorScheme.surface
                        }
                        val fg = when {
                            isSelected -> MaterialTheme.colorScheme.onPrimary
                            !enabled -> MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.55f)
                            else -> MaterialTheme.colorScheme.onSurface
                        }
                        Surface(
                            shape = RoundedCornerShape(12.dp),
                            color = bg,
                            border = BorderStroke(
                                width = if (isSelected) 1.5.dp else 1.dp,
                                color = if (isSelected) MaterialTheme.colorScheme.primary else studioColors.border
                            ),
                            modifier = Modifier
                                .weight(1f)
                                .height(54.dp)
                                .clip(RoundedCornerShape(12.dp))
                                .clickable(enabled = enabled) {
                                    onSelectStartTime(slot.startTime)
                                }
                                .testTag("slot_button_${slot.startSlotKey}")
                        ) {
                            Column(
                                modifier = Modifier.fillMaxSize().padding(horizontal = 4.dp),
                                verticalArrangement = Arrangement.Center,
                                horizontalAlignment = Alignment.CenterHorizontally
                            ) {
                                Text(
                                    text = TimeSlotUtils.formatDisplayTime(slot.startTime),
                                    style = MaterialTheme.typography.labelLarge,
                                    color = fg,
                                    maxLines = 1
                                )
                                if (slot.state == SlotState.BOOKED) {
                                    Text(
                                        text = "Booked",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = studioColors.neutralText
                                    )
                                }
                            }
                        }
                    }
                    repeat(3 - rowSlots.size) {
                        Spacer(modifier = Modifier.weight(1f))
                    }
                }
            }
        }

        item {
            Spacer(modifier = Modifier.height(6.dp))
            Button(
                onClick = onContinue,
                enabled = !selectedStartTime.isNullOrBlank(),
                shape = RoundedCornerShape(12.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .height(54.dp)
                    .testTag("book_step2_continue")
            ) {
                Text("Review Appointment")
                Spacer(modifier = Modifier.width(8.dp))
                Icon(
                    imageVector = Icons.AutoMirrored.Rounded.ArrowForward,
                    contentDescription = null,
                    modifier = Modifier.size(18.dp)
                )
            }
        }
    }
}

@Composable
private fun Step3ReviewAndConfirm(
    salon: SalonConfig,
    selectedServices: List<SalonService>,
    totalPrice: Long,
    totalDurationMins: Long,
    selectedDateKey: String,
    selectedStartTime: String,
    notes: String,
    isSubmitting: Boolean,
    errorMessage: String?,
    canSubmit: Boolean,
    onNotesChanged: (String) -> Unit,
    onConfirm: () -> Unit
) {
    val studioColors = LocalStudioColors.current
    val slotsCount = TimeSlotUtils.calculateSlotCount(totalDurationMins, salon.slotIntervalMins)
    val startMins = TimeSlotUtils.parseTimeToMinutes(selectedStartTime) ?: 0
    val endTime = TimeSlotUtils.minutesToTimeString(startMins + slotsCount * salon.slotIntervalMins.toInt())

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        if (errorMessage != null) {
            item {
                Surface(
                    shape = RoundedCornerShape(12.dp),
                    color = studioColors.dangerBg,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Text(
                        text = errorMessage,
                        style = MaterialTheme.typography.bodySmall,
                        color = studioColors.dangerText,
                        modifier = Modifier.padding(12.dp)
                    )
                }
            }
        }

        // Date & Time summary card
        item {
            StudioCard {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    Box(
                        modifier = Modifier
                            .size(44.dp)
                            .clip(CircleShape)
                            .background(MaterialTheme.colorScheme.primaryContainer),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.CalendarMonth,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.primary
                        )
                    }
                    Column {
                        Text(
                            text = TimeSlotUtils.formatFriendlyDate(selectedDateKey),
                            style = MaterialTheme.typography.titleMedium,
                            color = MaterialTheme.colorScheme.onSurface
                        )
                        Text(
                            text = "${TimeSlotUtils.formatDisplayTime(selectedStartTime)} – ${TimeSlotUtils.formatDisplayTime(endTime)} (${TimeSlotUtils.formatDuration(totalDurationMins)})",
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.primary
                        )
                    }
                }
                val addressLine = TimeSlotUtils.fullAddressLine(salon)
                if (addressLine.isNotBlank()) {
                    HorizontalDivider(modifier = Modifier.padding(vertical = 12.dp), color = studioColors.border)
                    Row(
                        verticalAlignment = Alignment.Top,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.LocationOn,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.size(18.dp)
                        )
                        Text(
                            text = "${salon.name} · $addressLine",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
            }
        }

        // Services breakdown card
        item {
            StudioCard {
                Text(
                    text = "Selected Services",
                    style = MaterialTheme.typography.titleSmall,
                    color = MaterialTheme.colorScheme.onSurface
                )
                Spacer(modifier = Modifier.height(10.dp))
                selectedServices.forEachIndexed { idx, svc ->
                    Row(
                        modifier = Modifier.fillMaxWidth().padding(vertical = 4.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = svc.name,
                                style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.onSurface
                            )
                            Text(
                                text = TimeSlotUtils.formatDuration(svc.durationMins),
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                        Text(
                            text = TimeSlotUtils.formatPrice(salon.currency, svc.price),
                            style = MaterialTheme.typography.titleSmall,
                            color = MaterialTheme.colorScheme.onSurface
                        )
                    }
                    if (idx < selectedServices.lastIndex) {
                        HorizontalDivider(color = studioColors.border.copy(alpha = 0.6f))
                    }
                }
                HorizontalDivider(modifier = Modifier.padding(vertical = 10.dp), color = studioColors.border)
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = "Total (${TimeSlotUtils.formatDuration(totalDurationMins)})",
                        style = MaterialTheme.typography.titleMedium,
                        color = MaterialTheme.colorScheme.onSurface
                    )
                    Text(
                        text = TimeSlotUtils.formatPrice(salon.currency, totalPrice),
                        style = MaterialTheme.typography.headlineSmall,
                        color = MaterialTheme.colorScheme.primary
                    )
                }
            }
        }

        // Optional notes
        item {
            OutlinedTextField(
                value = notes,
                onValueChange = onNotesChanged,
                label = { Text("Optional notes for the stylist") },
                placeholder = { Text("e.g., Medium fade, prefer warm water") },
                maxLines = 3,
                shape = RoundedCornerShape(12.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("booking_notes_input")
            )
        }

        // Pay-at-salon notice
        item {
            Surface(
                shape = RoundedCornerShape(12.dp),
                color = MaterialTheme.colorScheme.surfaceVariant,
                modifier = Modifier.fillMaxWidth()
            ) {
                Row(
                    modifier = Modifier.padding(12.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Payments,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.primary,
                        modifier = Modifier.size(20.dp)
                    )
                    Text(
                        text = stringResource(R.string.pay_at_salon_notice),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }
        }

        item {
            Button(
                onClick = onConfirm,
                enabled = canSubmit,
                shape = RoundedCornerShape(12.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .height(54.dp)
                    .testTag("confirm_booking_button")
            ) {
                if (isSubmitting) {
                    CircularProgressIndicator(
                        modifier = Modifier.size(20.dp),
                        color = MaterialTheme.colorScheme.onPrimary,
                        strokeWidth = 2.dp
                    )
                    Spacer(modifier = Modifier.width(10.dp))
                    Text("Locking your slot…")
                } else {
                    Icon(
                        imageVector = Icons.Rounded.EventAvailable,
                        contentDescription = null,
                        modifier = Modifier.size(20.dp)
                    )
                    Spacer(modifier = Modifier.width(8.dp))
                    Text(stringResource(R.string.action_confirm_booking))
                }
            }
        }
    }
}

@Composable
private fun Step4ConfirmedView(
    salon: SalonConfig,
    wizard: BookingWizardState,
    onBookAnother: () -> Unit,
    onViewMyBookings: () -> Unit,
    onToast: (String) -> Unit
) {
    val context = LocalContext.current
    val booking = wizard.confirmedBooking
    val studioColors = LocalStudioColors.current

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(20.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(16.dp)
    ) {
        item {
            Spacer(modifier = Modifier.height(12.dp))
            Box(
                modifier = Modifier
                    .size(72.dp)
                    .clip(CircleShape)
                    .background(studioColors.successBg),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = Icons.Rounded.CheckCircle,
                    contentDescription = "Booking Confirmed",
                    tint = studioColors.successText,
                    modifier = Modifier.size(40.dp)
                )
            }
        }

        item {
            Column(
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                Text(
                    text = "Booking Request Sent",
                    style = MaterialTheme.typography.headlineMedium,
                    color = MaterialTheme.colorScheme.onBackground,
                    textAlign = TextAlign.Center
                )
                Text(
                    text = "Your slot is reserved. Watch My Bookings for live confirmation from ${salon.name}.",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    textAlign = TextAlign.Center
                )
            }
        }

        if (booking != null) {
            item {
                StudioCard {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column {
                            Text(
                                text = "Reference",
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                            Text(
                                text = booking.referenceCode,
                                style = MaterialTheme.typography.titleLarge,
                                color = MaterialTheme.colorScheme.onSurface
                            )
                        }
                        BookingStatusPill(status = BookingStatus.PENDING)
                    }
                    HorizontalDivider(modifier = Modifier.padding(vertical = 12.dp), color = studioColors.border)
                    Text(
                        text = "${TimeSlotUtils.formatFriendlyDate(booking.date)} · ${TimeSlotUtils.formatDisplayTime(booking.startTime)} – ${TimeSlotUtils.formatDisplayTime(booking.endTime)}",
                        style = MaterialTheme.typography.titleMedium,
                        color = MaterialTheme.colorScheme.primary
                    )
                    Spacer(modifier = Modifier.height(6.dp))
                    Text(
                        text = booking.parsedItems.joinToString(", ") { it.name },
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurface
                    )
                    Spacer(modifier = Modifier.height(8.dp))
                    Text(
                        text = "${TimeSlotUtils.formatDuration(booking.totalDurationMins)} · ${TimeSlotUtils.formatPrice(salon.currency, booking.totalPrice)} (Pay at salon)",
                        style = MaterialTheme.typography.labelLarge,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }

            item {
                OutlinedButton(
                    onClick = {
                        if (!TimeSlotUtils.openAddToCalendar(context, booking, salon)) {
                            onToast("No calendar app available on this device.")
                        }
                    },
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(50.dp)
                        .testTag("add_to_calendar_button")
                ) {
                    Icon(
                        imageVector = Icons.Rounded.CalendarMonth,
                        contentDescription = null,
                        modifier = Modifier.size(18.dp)
                    )
                    Spacer(modifier = Modifier.width(8.dp))
                    Text(stringResource(R.string.action_add_calendar))
                }
            }
        }

        item {
            Button(
                onClick = onViewMyBookings,
                shape = RoundedCornerShape(12.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .height(52.dp)
                    .testTag("view_my_bookings_after_confirm")
            ) {
                Text(stringResource(R.string.action_view_bookings))
            }
        }

        item {
            OutlinedButton(
                onClick = onBookAnother,
                shape = RoundedCornerShape(12.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .height(48.dp)
            ) {
                Text("Book Another Appointment")
            }
        }
    }
}
