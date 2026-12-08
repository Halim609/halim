package com.example.ui.customer

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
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
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.CalendarMonth
import androidx.compose.material.icons.rounded.Call
import androidx.compose.material.icons.rounded.Cancel
import androidx.compose.material.icons.rounded.EventNote
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.SegmentedButton
import androidx.compose.material3.SegmentedButtonDefaults
import androidx.compose.material3.SingleChoiceSegmentedButtonRow
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.model.Booking
import com.example.model.BookingStatus
import com.example.model.SalonConfig
import com.example.model.UiState
import com.example.ui.components.BookingStatusPill
import com.example.ui.components.SkeletonCardPlaceholder
import com.example.ui.components.StatusLeftStripe
import com.example.ui.components.StudioEmptyState
import com.example.ui.theme.LocalStudioColors
import com.example.util.TimeSlotUtils

@Composable
fun CustomerBookingsScreen(
    bookingsState: UiState<List<Booking>>,
    salon: SalonConfig?,
    onCancelBooking: (Booking, String) -> Unit,
    onBookNowClick: () -> Unit,
    onToast: (String) -> Unit
) {
    val context = LocalContext.current
    var selectedTab by remember { mutableIntStateOf(0) } // 0 = Upcoming, 1 = Past
    var bookingToCancel by remember { mutableStateOf<Booking?>(null) }
    var cancelReason by remember { mutableStateOf("") }

    val currency = salon?.currency ?: "₹"
    val cutoffMins = salon?.cancelCutoffMins ?: 60L

    Column(
        modifier = Modifier
            .fillMaxSize()
            .padding(horizontal = 16.dp)
    ) {
        Spacer(modifier = Modifier.height(14.dp))
        Text(
            text = stringResource(R.string.nav_my_bookings),
            style = MaterialTheme.typography.headlineLarge,
            color = MaterialTheme.colorScheme.onBackground
        )
        Spacer(modifier = Modifier.height(12.dp))

        SingleChoiceSegmentedButtonRow(modifier = Modifier.fillMaxWidth()) {
            listOf("Upcoming", "Past").forEachIndexed { index, label ->
                SegmentedButton(
                    selected = selectedTab == index,
                    onClick = { selectedTab = index },
                    shape = SegmentedButtonDefaults.itemShape(index = index, count = 2),
                    modifier = Modifier.testTag("my_bookings_tab_${label.lowercase()}")
                ) {
                    Text(label)
                }
            }
        }

        Spacer(modifier = Modifier.height(14.dp))

        when (bookingsState) {
            is UiState.Loading -> {
                LazyColumn(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                    items(3) { SkeletonCardPlaceholder(height = 136.dp) }
                }
            }

            is UiState.Error -> {
                StudioEmptyState(
                    icon = Icons.Rounded.EventNote,
                    title = "Couldn't load bookings",
                    subtitle = bookingsState.message
                )
            }

            is UiState.Success -> {
                val all = bookingsState.data
                val filtered = remember(all, selectedTab) {
                    if (selectedTab == 0) {
                        all.filter { TimeSlotUtils.isUpcomingBooking(it) }
                            .sortedWith(compareBy<Booking> { it.date }.thenBy { it.startTime })
                    } else {
                        all.filter { !TimeSlotUtils.isUpcomingBooking(it) }
                            .sortedWith(compareByDescending<Booking> { it.date }.thenByDescending { it.startTime })
                    }
                }

                if (filtered.isEmpty()) {
                    StudioEmptyState(
                        icon = Icons.Rounded.CalendarMonth,
                        title = if (selectedTab == 0) "No upcoming bookings" else "No past bookings yet",
                        subtitle = if (selectedTab == 0) {
                            "Pick your services and lock a convenient slot in seconds."
                        } else {
                            "Completed and cancelled appointments will appear here."
                        },
                        actionLabel = if (selectedTab == 0) stringResource(R.string.action_book_appointment) else null,
                        onAction = if (selectedTab == 0) onBookNowClick else null
                    )
                } else {
                    LazyColumn(
                        contentPadding = PaddingValues(bottom = 24.dp),
                        verticalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        items(filtered, key = { it.id }) { booking ->
                            CustomerBookingCard(
                                booking = booking,
                                currency = currency,
                                salon = salon,
                                cancelCutoffMins = cutoffMins,
                                onRequestCancel = {
                                    cancelReason = ""
                                    bookingToCancel = booking
                                },
                                onCallSalon = {
                                    if (!TimeSlotUtils.dialPhone(context, salon?.phone.orEmpty())) {
                                        onToast("Salon phone number is not configured.")
                                    }
                                },
                                onAddToCalendar = {
                                    if (salon == null || !TimeSlotUtils.openAddToCalendar(context, booking, salon)) {
                                        onToast("Could not open calendar app.")
                                    }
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
            title = { Text("Cancel appointment?") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Text(
                        text = "Cancelling ${TimeSlotUtils.formatFriendlyDate(pendingCancel.date)} at ${TimeSlotUtils.formatDisplayTime(pendingCancel.startTime)} will release your time slot immediately.",
                        style = MaterialTheme.typography.bodyMedium
                    )
                    OutlinedTextField(
                        value = cancelReason,
                        onValueChange = { cancelReason = it.take(300) },
                        label = { Text("Reason (optional)") },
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
                    Text("Keep Slot")
                }
            }
        )
    }
}

@Composable
private fun CustomerBookingCard(
    booking: Booking,
    currency: String,
    salon: SalonConfig?,
    cancelCutoffMins: Long,
    onRequestCancel: () -> Unit,
    onCallSalon: () -> Unit,
    onAddToCalendar: () -> Unit
) {
    val studioColors = LocalStudioColors.current
    val stripeColor = StatusLeftStripe(booking.parsedStatus)
    val isActiveStatus = booking.parsedStatus == BookingStatus.PENDING ||
        booking.parsedStatus == BookingStatus.CONFIRMED
    val canCancel = TimeSlotUtils.canCustomerCancel(booking, cancelCutoffMins)

    Surface(
        shape = RoundedCornerShape(16.dp),
        color = MaterialTheme.colorScheme.surface,
        border = BorderStroke(1.dp, studioColors.border),
        shadowElevation = 1.dp,
        modifier = Modifier
            .fillMaxWidth()
            .testTag("customer_booking_card_${booking.id}")
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .height(IntrinsicSize.Min)
        ) {
            // Left Status Color Stripe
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
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column {
                        Text(
                            text = TimeSlotUtils.formatFriendlyDate(booking.date),
                            style = MaterialTheme.typography.titleMedium,
                            color = MaterialTheme.colorScheme.onSurface
                        )
                        Text(
                            text = "${TimeSlotUtils.formatDisplayTime(booking.startTime)} – ${TimeSlotUtils.formatDisplayTime(booking.endTime)}",
                            style = MaterialTheme.typography.bodySmall.copy(fontWeight = FontWeight.Medium),
                            color = MaterialTheme.colorScheme.primary
                        )
                    }
                    BookingStatusPill(status = booking.parsedStatus)
                }

                // Services list
                Text(
                    text = booking.parsedItems.joinToString(" · ") { it.name },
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
                        style = MaterialTheme.typography.titleSmall,
                        color = MaterialTheme.colorScheme.onSurface
                    )
                    Text(
                        text = "Ref ${booking.referenceCode}",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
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

                if (isActiveStatus) {
                    if (canCancel) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            OutlinedButton(
                                onClick = onAddToCalendar,
                                shape = RoundedCornerShape(10.dp),
                                contentPadding = PaddingValues(horizontal = 10.dp, vertical = 8.dp),
                                modifier = Modifier.weight(1f).height(44.dp)
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.CalendarMonth,
                                    contentDescription = null,
                                    modifier = Modifier.size(16.dp)
                                )
                                Spacer(modifier = Modifier.width(6.dp))
                                Text("Calendar", style = MaterialTheme.typography.labelMedium)
                            }
                            OutlinedButton(
                                onClick = onRequestCancel,
                                shape = RoundedCornerShape(10.dp),
                                contentPadding = PaddingValues(horizontal = 10.dp, vertical = 8.dp),
                                colors = ButtonDefaults.outlinedButtonColors(
                                    contentColor = studioColors.dangerText
                                ),
                                border = BorderStroke(1.dp, studioColors.dangerText.copy(alpha = 0.45f)),
                                modifier = Modifier
                                    .weight(1f)
                                    .height(44.dp)
                                    .testTag("cancel_booking_button_${booking.id}")
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.Cancel,
                                    contentDescription = null,
                                    modifier = Modifier.size(16.dp)
                                )
                                Spacer(modifier = Modifier.width(6.dp))
                                Text(stringResource(R.string.action_cancel), style = MaterialTheme.typography.labelMedium)
                            }
                        }
                    } else {
                        Surface(
                            shape = RoundedCornerShape(10.dp),
                            color = studioColors.warningBg,
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Row(
                                modifier = Modifier.padding(10.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.SpaceBetween
                            ) {
                                Text(
                                    text = stringResource(R.string.cancel_cutoff_notice),
                                    style = MaterialTheme.typography.bodySmall,
                                    color = studioColors.warningText,
                                    modifier = Modifier.weight(1f)
                                )
                                if (!salon?.phone.isNullOrBlank()) {
                                    TextButton(onClick = onCallSalon) {
                                        Icon(
                                            imageVector = Icons.Rounded.Call,
                                            contentDescription = null,
                                            modifier = Modifier.size(16.dp)
                                        )
                                        Spacer(modifier = Modifier.width(4.dp))
                                        Text("Call")
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}
