package com.example.ui.admin

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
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
import androidx.compose.material.icons.rounded.Call
import androidx.compose.material.icons.rounded.Cancel
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.DoneAll
import androidx.compose.material.icons.rounded.EventNote
import androidx.compose.material.icons.rounded.WarningAmber
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.model.Booking
import com.example.model.BookingStatus
import com.example.model.SalonConfig
import com.example.model.SalonService
import com.example.model.UiState
import com.example.ui.components.BookingStatusPill
import com.example.ui.components.SkeletonCardPlaceholder
import com.example.ui.components.StatusLeftStripe
import com.example.ui.components.StudioEmptyState
import com.example.ui.theme.LocalStudioColors
import com.example.util.TimeSlotUtils

private enum class AdminBookingFilter(val label: String) {
    TODAY("Today"),
    UPCOMING("Upcoming"),
    PENDING("Pending"),
    CONFIRMED("Confirmed"),
    COMPLETED("Completed"),
    CANCELLED("Cancelled")
}

@Composable
fun AdminBookingsScreen(
    bookingsState: UiState<List<Booking>>,
    servicesState: UiState<List<SalonService>>,
    salon: SalonConfig?,
    onConfirmBooking: (String) -> Unit,
    onCompleteBooking: (String) -> Unit,
    onCancelBooking: (Booking, String) -> Unit,
    onToast: (String) -> Unit
) {
    val context = LocalContext.current
    val todayKey = remember { TimeSlotUtils.todayDateKey() }
    val dateFilters = remember {
        TimeSlotUtils.generateDateStrip(maxAdvanceDays = 7, closedDays = emptySet())
    }

    var activeFilter by remember { mutableStateOf(AdminBookingFilter.UPCOMING) }
    var selectedDateOverride by remember { mutableStateOf<String?>(null) }
    var bookingToCancel by remember { mutableStateOf<Booking?>(null) }
    var cancelReason by remember { mutableStateOf("") }

    val currency = salon?.currency ?: "₹"
    val currentServicePrices = remember(servicesState) {
        (servicesState as? UiState.Success)?.data?.associate { it.id to it.price }.orEmpty()
    }

    Column(modifier = Modifier.fillMaxSize()) {
        Column(modifier = Modifier.padding(horizontal = 16.dp, vertical = 14.dp)) {
            Text(
                text = "Bookings Inbox",
                style = MaterialTheme.typography.headlineLarge,
                color = MaterialTheme.colorScheme.onBackground
            )
            Text(
                text = "Tap any action to update customers live.",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }

        // Status filter chips
        LazyRow(
            contentPadding = PaddingValues(horizontal = 16.dp),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            items(AdminBookingFilter.entries) { filter ->
                val selected = activeFilter == filter && selectedDateOverride == null
                FilterChip(
                    selected = selected,
                    onClick = {
                        activeFilter = filter
                        selectedDateOverride = null
                    },
                    label = { Text(filter.label, style = MaterialTheme.typography.labelMedium) },
                    shape = CircleShape,
                    colors = FilterChipDefaults.filterChipColors(
                        selectedContainerColor = MaterialTheme.colorScheme.primary,
                        selectedLabelColor = MaterialTheme.colorScheme.onPrimary
                    ),
                    modifier = Modifier.testTag("admin_filter_${filter.name.lowercase()}")
                )
            }
        }

        // Quick 7-day date picker strip
        LazyRow(
            contentPadding = PaddingValues(horizontal = 16.dp, vertical = 8.dp),
            horizontalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            items(dateFilters, key = { it.dateKey }) { day ->
                val selected = selectedDateOverride == day.dateKey
                FilterChip(
                    selected = selected,
                    onClick = {
                        selectedDateOverride = if (selected) null else day.dateKey
                    },
                    label = {
                        Text(
                            text = "${day.dayShort} ${day.dayNumber}",
                            style = MaterialTheme.typography.labelSmall
                        )
                    },
                    shape = CircleShape
                )
            }
        }

        when (bookingsState) {
            is UiState.Loading -> {
                LazyColumn(
                    contentPadding = PaddingValues(16.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    items(3) { SkeletonCardPlaceholder(height = 152.dp) }
                }
            }

            is UiState.Error -> {
                Box(modifier = Modifier.padding(16.dp)) {
                    StudioEmptyState(
                        icon = Icons.Rounded.EventNote,
                        title = "Couldn't load bookings",
                        subtitle = bookingsState.message
                    )
                }
            }

            is UiState.Success -> {
                val filtered = remember(bookingsState.data, activeFilter, selectedDateOverride, todayKey) {
                    val base = bookingsState.data
                    val matched = if (selectedDateOverride != null) {
                        base.filter { it.date == selectedDateOverride }
                    } else {
                        when (activeFilter) {
                            AdminBookingFilter.TODAY -> base.filter { it.date == todayKey }
                            AdminBookingFilter.UPCOMING -> base.filter {
                                it.parsedStatus == BookingStatus.PENDING || it.parsedStatus == BookingStatus.CONFIRMED
                            }
                            AdminBookingFilter.PENDING -> base.filter { it.parsedStatus == BookingStatus.PENDING }
                            AdminBookingFilter.CONFIRMED -> base.filter { it.parsedStatus == BookingStatus.CONFIRMED }
                            AdminBookingFilter.COMPLETED -> base.filter { it.parsedStatus == BookingStatus.COMPLETED }
                            AdminBookingFilter.CANCELLED -> base.filter { it.parsedStatus == BookingStatus.CANCELLED }
                        }
                    }
                    matched.sortedWith(compareBy<Booking> { it.date }.thenBy { it.startTime })
                }

                if (filtered.isEmpty()) {
                    Box(modifier = Modifier.padding(16.dp)) {
                        StudioEmptyState(
                            icon = Icons.Rounded.EventNote,
                            title = "No matching bookings",
                            subtitle = if (selectedDateOverride != null) {
                                "No appointments scheduled for ${TimeSlotUtils.formatFriendlyDate(selectedDateOverride!!)}."
                            } else {
                                "No ${activeFilter.label.lowercase()} bookings right now."
                            }
                        )
                    }
                } else {
                    LazyColumn(
                        contentPadding = PaddingValues(16.dp),
                        verticalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        items(filtered, key = { it.id }) { booking ->
                            val hasPriceMismatch = booking.parsedItems.any { snap ->
                                val livePrice = currentServicePrices[snap.serviceId]
                                livePrice != null && livePrice != snap.price
                            }
                            AdminBookingInboxCard(
                                booking = booking,
                                currency = currency,
                                hasPriceMismatch = hasPriceMismatch,
                                onCallCustomer = {
                                    if (!TimeSlotUtils.dialPhone(context, booking.customerPhone)) {
                                        onToast("Customer did not provide a phone number.")
                                    }
                                },
                                onConfirm = { onConfirmBooking(booking.id) },
                                onComplete = { onCompleteBooking(booking.id) },
                                onRequestCancel = {
                                    cancelReason = ""
                                    bookingToCancel = booking
                                }
                            )
                        }
                    }
                }
            }
        }
    }

    val pendingCancel = bookingToCancel
    if (pendingCancel != null) {
        AlertDialog(
            onDismissRequest = { bookingToCancel = null },
            title = { Text("Cancel ${pendingCancel.customerName}'s booking?") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Text(
                        text = "The customer will see this change live, and the booked time slots will be freed immediately.",
                        style = MaterialTheme.typography.bodyMedium
                    )
                    OutlinedTextField(
                        value = cancelReason,
                        onValueChange = { cancelReason = it.take(300) },
                        label = { Text("Reason (optional)") },
                        placeholder = { Text("e.g., Stylist unavailable, please rebook") },
                        maxLines = 2,
                        modifier = Modifier.fillMaxWidth()
                    )
                }
            },
            confirmButton = {
                Button(
                    onClick = {
                        onCancelBooking(pendingCancel, cancelReason)
                        bookingToCancel = null
                    },
                    colors = ButtonDefaults.buttonColors(
                        containerColor = MaterialTheme.colorScheme.error,
                        contentColor = MaterialTheme.colorScheme.onError
                    )
                ) {
                    Text("Cancel Booking")
                }
            },
            dismissButton = {
                TextButton(onClick = { bookingToCancel = null }) {
                    Text("Back")
                }
            }
        )
    }
}

@Composable
private fun AdminBookingInboxCard(
    booking: Booking,
    currency: String,
    hasPriceMismatch: Boolean,
    onCallCustomer: () -> Unit,
    onConfirm: () -> Unit,
    onComplete: () -> Unit,
    onRequestCancel: () -> Unit
) {
    val studioColors = LocalStudioColors.current
    val stripeColor = StatusLeftStripe(booking.parsedStatus)

    Surface(
        shape = RoundedCornerShape(16.dp),
        color = MaterialTheme.colorScheme.surface,
        border = BorderStroke(1.dp, studioColors.border),
        shadowElevation = 1.dp,
        modifier = Modifier
            .fillMaxWidth()
            .testTag("admin_booking_card_${booking.id}")
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .height(IntrinsicSize.Min)
        ) {
            Box(
                modifier = Modifier
                    .width(5.dp)
                    .fillMaxHeight()
                    .background(stripeColor)
            )
            Column(
                modifier = Modifier
                    .weight(1f)
                    .padding(14.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.Top
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = booking.customerName,
                            style = MaterialTheme.typography.titleMedium,
                            color = MaterialTheme.colorScheme.onSurface
                        )
                        Text(
                            text = "${TimeSlotUtils.formatFriendlyDate(booking.date)} · ${TimeSlotUtils.formatDisplayTime(booking.startTime)} – ${TimeSlotUtils.formatDisplayTime(booking.endTime)}",
                            style = MaterialTheme.typography.bodySmall.copy(fontWeight = FontWeight.Medium),
                            color = MaterialTheme.colorScheme.primary
                        )
                    }
                    BookingStatusPill(status = booking.parsedStatus)
                }

                // Phone tap-to-call chip
                if (booking.customerPhone.isNotBlank()) {
                    Surface(
                        shape = CircleShape,
                        color = MaterialTheme.colorScheme.surfaceVariant,
                        modifier = Modifier
                            .clip(CircleShape)
                            .clickable(onClick = onCallCustomer)
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.Call,
                                contentDescription = "Call customer",
                                tint = MaterialTheme.colorScheme.primary,
                                modifier = Modifier.size(14.dp)
                            )
                            Text(
                                text = booking.customerPhone,
                                style = MaterialTheme.typography.labelMedium,
                                color = MaterialTheme.colorScheme.onSurface
                            )
                        }
                    }
                }

                // Services snapshot
                Text(
                    text = booking.parsedItems.joinToString(" · ") {
                        "${it.name} (${TimeSlotUtils.formatPrice(currency, it.price)})"
                    },
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurface
                )

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = "${TimeSlotUtils.formatDuration(booking.totalDurationMins)} · ${TimeSlotUtils.formatPrice(currency, booking.totalPrice)}",
                        style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold),
                        color = MaterialTheme.colorScheme.onSurface
                    )
                    Text(
                        text = "Booked ${TimeSlotUtils.formatRelativeTime(booking.createdAt)} · ${booking.referenceCode}",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }

                if (hasPriceMismatch) {
                    Surface(
                        shape = RoundedCornerShape(10.dp),
                        color = studioColors.warningBg,
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Row(
                            modifier = Modifier.padding(8.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.WarningAmber,
                                contentDescription = null,
                                tint = studioColors.warningText,
                                modifier = Modifier.size(16.dp)
                            )
                            Text(
                                text = "Booked price snapshot differs from current menu price.",
                                style = MaterialTheme.typography.labelSmall,
                                color = studioColors.warningText
                            )
                        }
                    }
                }

                if (booking.notes.isNotBlank()) {
                    Text(
                        text = "Note: ${booking.notes}",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }

                if (booking.parsedStatus == BookingStatus.CANCELLED && booking.cancelReason.isNotBlank()) {
                    Text(
                        text = "Cancel reason: ${booking.cancelReason}",
                        style = MaterialTheme.typography.bodySmall,
                        color = studioColors.neutralText
                    )
                }

                // Action buttons based on lifecycle state
                when (booking.parsedStatus) {
                    BookingStatus.PENDING -> {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Button(
                                onClick = onConfirm,
                                shape = RoundedCornerShape(10.dp),
                                modifier = Modifier
                                    .weight(1f)
                                    .height(44.dp)
                                    .testTag("admin_confirm_${booking.id}")
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.CheckCircle,
                                    contentDescription = null,
                                    modifier = Modifier.size(16.dp)
                                )
                                Spacer(modifier = Modifier.width(6.dp))
                                Text(stringResource(R.string.action_confirm))
                            }
                            OutlinedButton(
                                onClick = onRequestCancel,
                                shape = RoundedCornerShape(10.dp),
                                colors = ButtonDefaults.outlinedButtonColors(contentColor = studioColors.dangerText),
                                border = BorderStroke(1.dp, studioColors.dangerText.copy(alpha = 0.45f)),
                                modifier = Modifier
                                    .weight(1f)
                                    .height(44.dp)
                                    .testTag("admin_cancel_${booking.id}")
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.Cancel,
                                    contentDescription = null,
                                    modifier = Modifier.size(16.dp)
                                )
                                Spacer(modifier = Modifier.width(6.dp))
                                Text(stringResource(R.string.action_cancel))
                            }
                        }
                    }

                    BookingStatus.CONFIRMED -> {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Button(
                                onClick = onComplete,
                                shape = RoundedCornerShape(10.dp),
                                modifier = Modifier
                                    .weight(1f)
                                    .height(44.dp)
                                    .testTag("admin_complete_${booking.id}")
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.DoneAll,
                                    contentDescription = null,
                                    modifier = Modifier.size(16.dp)
                                )
                                Spacer(modifier = Modifier.width(6.dp))
                                Text(stringResource(R.string.action_mark_completed))
                            }
                            OutlinedButton(
                                onClick = onRequestCancel,
                                shape = RoundedCornerShape(10.dp),
                                colors = ButtonDefaults.outlinedButtonColors(contentColor = studioColors.dangerText),
                                border = BorderStroke(1.dp, studioColors.dangerText.copy(alpha = 0.45f)),
                                modifier = Modifier
                                    .height(44.dp)
                                    .testTag("admin_cancel_${booking.id}")
                            ) {
                                Text(stringResource(R.string.action_cancel))
                            }
                        }
                    }

                    BookingStatus.COMPLETED, BookingStatus.CANCELLED -> Unit
                }
            }
        }
    }
}
