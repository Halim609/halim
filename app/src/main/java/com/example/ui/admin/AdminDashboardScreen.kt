package com.example.ui.admin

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
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowForward
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.CalendarToday
import androidx.compose.material.icons.rounded.Call
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.DoneAll
import androidx.compose.material.icons.rounded.NotificationsActive
import androidx.compose.material.icons.rounded.NotificationsOff
import androidx.compose.material.icons.rounded.Payments
import androidx.compose.material.icons.rounded.Schedule
import androidx.compose.material.icons.rounded.Visibility
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.model.Booking
import com.example.model.BookingStatus
import com.example.model.SalonConfig
import com.example.model.UiState
import com.example.ui.components.BookingStatusPill
import com.example.ui.components.OfflineBanner
import com.example.ui.components.SalonLiveStatusPill
import com.example.ui.components.SkeletonCardPlaceholder
import com.example.ui.components.StudioCard
import com.example.ui.components.StudioEmptyState
import com.example.ui.theme.LocalStudioColors
import com.example.util.TimeSlotUtils

@Composable
fun AdminDashboardScreen(
    salonState: UiState<SalonConfig?>,
    optimisticActive: Boolean?,
    bookingsState: UiState<List<Booking>>,
    soundAlertsEnabled: Boolean,
    isSeeding: Boolean,
    isOnline: Boolean,
    onToggleActive: (Boolean) -> Unit,
    onToggleSoundAlerts: (Boolean) -> Unit,
    onPreviewCustomerView: () -> Unit,
    onSeedStarterData: () -> Unit,
    onConfirmBooking: (String) -> Unit,
    onCompleteBooking: (String) -> Unit,
    onOpenAllBookings: () -> Unit,
    onToast: (String) -> Unit
) {
    val context = LocalContext.current
    val studioColors = LocalStudioColors.current
    val todayKey = remember { TimeSlotUtils.todayDateKey() }

    val salon = (salonState as? UiState.Success)?.data
    val currency = salon?.currency ?: "₹"
    val allBookings = (bookingsState as? UiState.Success)?.data.orEmpty()
    val todayBookings = remember(allBookings, todayKey) {
        allBookings.filter { it.date == todayKey }
    }
    val todayPending = todayBookings.count { it.parsedStatus == BookingStatus.PENDING }
    val todayConfirmed = todayBookings.count { it.parsedStatus == BookingStatus.CONFIRMED }
    val todayCompleted = todayBookings.count { it.parsedStatus == BookingStatus.COMPLETED }
    val todayExpectedRevenue = todayBookings
        .filter { it.parsedStatus == BookingStatus.CONFIRMED || it.parsedStatus == BookingStatus.COMPLETED }
        .sumOf { it.totalPrice }

    val nextFive = remember(allBookings) {
        allBookings
            .filter { it.parsedStatus == BookingStatus.PENDING || it.parsedStatus == BookingStatus.CONFIRMED }
            .sortedWith(compareBy<Booking> { it.date }.thenBy { it.startTime })
            .take(5)
    }

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp)
    ) {
        // Admin Header Bar
        item {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = "Salon Admin",
                        style = MaterialTheme.typography.labelLarge,
                        color = MaterialTheme.colorScheme.primary
                    )
                    Text(
                        text = salon?.name ?: stringResource(R.string.app_name),
                        style = MaterialTheme.typography.headlineLarge,
                        color = MaterialTheme.colorScheme.onBackground,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    IconButton(
                        onClick = { onToggleSoundAlerts(!soundAlertsEnabled) },
                        modifier = Modifier.testTag("admin_sound_toggle")
                    ) {
                        Icon(
                            imageVector = if (soundAlertsEnabled) Icons.Rounded.NotificationsActive else Icons.Rounded.NotificationsOff,
                            contentDescription = if (soundAlertsEnabled) "Mute booking alerts" else "Enable booking alerts",
                            tint = if (soundAlertsEnabled) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                    OutlinedButton(
                        onClick = onPreviewCustomerView,
                        shape = CircleShape,
                        contentPadding = PaddingValues(horizontal = 12.dp, vertical = 6.dp),
                        modifier = Modifier
                            .height(40.dp)
                            .testTag("admin_preview_customer_button")
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Visibility,
                            contentDescription = null,
                            modifier = Modifier.size(16.dp)
                        )
                        Spacer(modifier = Modifier.width(6.dp))
                        Text("Customer", style = MaterialTheme.typography.labelMedium)
                    }
                }
            }
        }

        if (!isOnline) {
            item { OfflineBanner() }
        }

        when (salonState) {
            is UiState.Loading -> {
                item { SkeletonCardPlaceholder(height = 132.dp) }
            }

            is UiState.Error -> {
                item {
                    StudioEmptyState(
                        icon = Icons.Rounded.CalendarToday,
                        title = "Couldn't load salon status",
                        subtitle = salonState.message
                    )
                }
            }

            is UiState.Success -> {
                if (salon == null) {
                    // Empty database first-run prompt
                    item {
                        StudioCard(
                            containerColor = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.5f),
                            contentPadding = 20.dp
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(10.dp)
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.AutoAwesome,
                                    contentDescription = null,
                                    tint = MaterialTheme.colorScheme.primary
                                )
                                Text(
                                    text = "First-Time Studio Setup",
                                    style = MaterialTheme.typography.titleLarge,
                                    color = MaterialTheme.colorScheme.onSurface
                                )
                            }
                            Spacer(modifier = Modifier.height(8.dp))
                            Text(
                                text = "Insert the starter Style Studio profile, working hours, and 10 editable salon services in one tap.",
                                style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                            Spacer(modifier = Modifier.height(14.dp))
                            Button(
                                onClick = onSeedStarterData,
                                enabled = !isSeeding,
                                shape = RoundedCornerShape(12.dp),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(50.dp)
                                    .testTag("admin_seed_starter_button")
                            ) {
                                if (isSeeding) {
                                    CircularProgressIndicator(
                                        modifier = Modifier.size(18.dp),
                                        color = MaterialTheme.colorScheme.onPrimary,
                                        strokeWidth = 2.dp
                                    )
                                    Spacer(modifier = Modifier.width(8.dp))
                                    Text("Setting up studio…")
                                } else {
                                    Text(stringResource(R.string.action_seed_starter))
                                }
                            }
                        }
                    }
                } else {
                    val liveActive = optimisticActive ?: salon.active
                    // Big Thumb-Friendly Live Status Toggle Card
                    item {
                        Surface(
                            shape = RoundedCornerShape(20.dp),
                            color = if (liveActive) studioColors.successBg.copy(alpha = 0.65f) else MaterialTheme.colorScheme.surface,
                            border = BorderStroke(
                                width = 1.5.dp,
                                color = if (liveActive) studioColors.successText.copy(alpha = 0.5f) else studioColors.border
                            ),
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(20.dp))
                                .clickable { onToggleActive(!liveActive) }
                                .testTag("admin_live_status_toggle_card")
                        ) {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(18.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.SpaceBetween
                            ) {
                                Column(
                                    modifier = Modifier.weight(1f),
                                    verticalArrangement = Arrangement.spacedBy(6.dp)
                                ) {
                                    SalonLiveStatusPill(isOpen = liveActive, large = true)
                                    Text(
                                        text = if (liveActive) "Customers see you as Open Now" else "Customers see you as Closed",
                                        style = MaterialTheme.typography.titleMedium,
                                        color = MaterialTheme.colorScheme.onSurface
                                    )
                                    Text(
                                        text = "Last changed ${TimeSlotUtils.formatClockTimestamp(salon.statusUpdatedAt)}",
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                                Spacer(modifier = Modifier.width(12.dp))
                                Switch(
                                    checked = liveActive,
                                    onCheckedChange = { onToggleActive(it) },
                                    colors = SwitchDefaults.colors(
                                        checkedThumbColor = Color.White,
                                        checkedTrackColor = studioColors.successText
                                    ),
                                    modifier = Modifier.testTag("admin_live_status_switch")
                                )
                            }
                        }
                    }
                }
            }
        }

        // Today's Stats 2x2 Grid
        item {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Text(
                    text = "Today's Snapshot",
                    style = MaterialTheme.typography.titleLarge,
                    color = MaterialTheme.colorScheme.onBackground
                )
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    StatTile(
                        label = "Pending",
                        value = todayPending.toString(),
                        icon = Icons.Rounded.Schedule,
                        accentColor = studioColors.warningText,
                        accentBg = studioColors.warningBg,
                        modifier = Modifier.weight(1f)
                    )
                    StatTile(
                        label = "Confirmed",
                        value = todayConfirmed.toString(),
                        icon = Icons.Rounded.CheckCircle,
                        accentColor = studioColors.successText,
                        accentBg = studioColors.successBg,
                        modifier = Modifier.weight(1f)
                    )
                }
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    StatTile(
                        label = "Completed",
                        value = todayCompleted.toString(),
                        icon = Icons.Rounded.DoneAll,
                        accentColor = studioColors.infoText,
                        accentBg = studioColors.infoBg,
                        modifier = Modifier.weight(1f)
                    )
                    StatTile(
                        label = "Expected Revenue",
                        value = TimeSlotUtils.formatPrice(currency, todayExpectedRevenue),
                        icon = Icons.Rounded.Payments,
                        accentColor = MaterialTheme.colorScheme.primary,
                        accentBg = MaterialTheme.colorScheme.primaryContainer,
                        modifier = Modifier.weight(1f)
                    )
                }
            }
        }

        // Next 5 Upcoming Bookings
        item {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = "Next Upcoming",
                    style = MaterialTheme.typography.titleLarge,
                    color = MaterialTheme.colorScheme.onBackground
                )
                TextButton(onClick = onOpenAllBookings) {
                    Text("View Inbox")
                    Spacer(modifier = Modifier.width(4.dp))
                    Icon(
                        imageVector = Icons.AutoMirrored.Rounded.ArrowForward,
                        contentDescription = null,
                        modifier = Modifier.size(16.dp)
                    )
                }
            }
        }

        if (bookingsState is UiState.Loading) {
            items(2) { SkeletonCardPlaceholder(height = 100.dp) }
        } else if (nextFive.isEmpty()) {
            item {
                StudioEmptyState(
                    icon = Icons.Rounded.CalendarToday,
                    title = "No upcoming bookings yet",
                    subtitle = "Incoming bookings will appear here live with an instant alert."
                )
            }
        } else {
            items(nextFive, key = { it.id }) { booking ->
                StudioCard {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = booking.customerName,
                                style = MaterialTheme.typography.titleMedium,
                                color = MaterialTheme.colorScheme.onSurface
                            )
                            Text(
                                text = "${TimeSlotUtils.formatFriendlyDate(booking.date)} · ${TimeSlotUtils.formatDisplayTime(booking.startTime)} – ${TimeSlotUtils.formatDisplayTime(booking.endTime)}",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.primary
                            )
                        }
                        BookingStatusPill(status = booking.parsedStatus)
                    }
                    Spacer(modifier = Modifier.height(6.dp))
                    Text(
                        text = booking.parsedItems.joinToString(" · ") { it.name },
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis
                    )
                    Spacer(modifier = Modifier.height(10.dp))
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
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            if (booking.customerPhone.isNotBlank()) {
                                IconButton(
                                    onClick = {
                                        if (!TimeSlotUtils.dialPhone(context, booking.customerPhone)) {
                                            onToast("Unable to open phone dialer.")
                                        }
                                    },
                                    modifier = Modifier.size(40.dp)
                                ) {
                                    Icon(
                                        imageVector = Icons.Rounded.Call,
                                        contentDescription = "Call customer",
                                        tint = MaterialTheme.colorScheme.primary
                                    )
                                }
                            }
                            if (booking.parsedStatus == BookingStatus.PENDING) {
                                Button(
                                    onClick = { onConfirmBooking(booking.id) },
                                    shape = RoundedCornerShape(10.dp),
                                    contentPadding = PaddingValues(horizontal = 14.dp, vertical = 6.dp),
                                    modifier = Modifier.height(40.dp)
                                ) {
                                    Text(stringResource(R.string.action_confirm), style = MaterialTheme.typography.labelMedium)
                                }
                            } else if (booking.parsedStatus == BookingStatus.CONFIRMED) {
                                Button(
                                    onClick = { onCompleteBooking(booking.id) },
                                    shape = RoundedCornerShape(10.dp),
                                    contentPadding = PaddingValues(horizontal = 14.dp, vertical = 6.dp),
                                    modifier = Modifier.height(40.dp)
                                ) {
                                    Text("Complete", style = MaterialTheme.typography.labelMedium)
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun StatTile(
    label: String,
    value: String,
    icon: ImageVector,
    accentColor: Color,
    accentBg: Color,
    modifier: Modifier = Modifier
) {
    StudioCard(modifier = modifier, contentPadding = 14.dp) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Box(
                modifier = Modifier
                    .size(32.dp)
                    .clip(CircleShape)
                    .background(accentBg),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = icon,
                    contentDescription = null,
                    tint = accentColor,
                    modifier = Modifier.size(18.dp)
                )
            }
            Text(
                text = label,
                style = MaterialTheme.typography.labelMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
        Spacer(modifier = Modifier.height(10.dp))
        Text(
            text = value,
            style = MaterialTheme.typography.headlineMedium.copy(fontWeight = FontWeight.Bold),
            color = MaterialTheme.colorScheme.onSurface
        )
    }
}
