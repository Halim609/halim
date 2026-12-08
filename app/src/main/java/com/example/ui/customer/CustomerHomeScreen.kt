package com.example.ui.customer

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
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowForward
import androidx.compose.material.icons.rounded.AccessTime
import androidx.compose.material.icons.rounded.CalendarMonth
import androidx.compose.material.icons.rounded.Call
import androidx.compose.material.icons.rounded.ContentCopy
import androidx.compose.material.icons.rounded.Directions
import androidx.compose.material.icons.rounded.Info
import androidx.compose.material.icons.rounded.LocationOn
import androidx.compose.material.icons.rounded.Storefront
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.model.Booking
import com.example.model.SalonConfig
import com.example.model.UiState
import com.example.ui.components.BookingStatusPill
import com.example.ui.components.OfflineBanner
import com.example.ui.components.SalonLiveStatusPill
import com.example.ui.components.SkeletonCardPlaceholder
import com.example.ui.components.StudioCard
import com.example.ui.components.StudioEmptyState
import com.example.ui.components.StudioShearsLogo
import com.example.ui.theme.LocalStudioColors
import com.example.ui.theme.StudioCopperLight
import com.example.ui.theme.StudioInk
import com.example.ui.theme.StudioInkSoft
import com.example.util.TimeSlotUtils

@Composable
fun CustomerHomeScreen(
    salonState: UiState<SalonConfig?>,
    bookingsState: UiState<List<Booking>>,
    userName: String,
    isOnline: Boolean,
    onBookNowClick: () -> Unit,
    onOpenMyBookings: () -> Unit,
    onToast: (String) -> Unit
) {
    val context = LocalContext.current
    val studioColors = LocalStudioColors.current

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(horizontal = 16.dp, vertical = 16.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp)
    ) {
        // Greeting Header
        item {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = if (userName.isNotBlank()) "Welcome, ${userName.substringBefore(" ")}" else "Welcome",
                        style = MaterialTheme.typography.labelLarge,
                        color = MaterialTheme.colorScheme.primary
                    )
                    Text(
                        text = (salonState as? UiState.Success)?.data?.name ?: stringResource(R.string.app_name),
                        style = MaterialTheme.typography.headlineLarge,
                        color = MaterialTheme.colorScheme.onBackground,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
                StudioShearsLogo(size = 46.dp)
            }
        }

        if (!isOnline) {
            item { OfflineBanner() }
        }

        when (salonState) {
            is UiState.Loading -> {
                item { SkeletonCardPlaceholder(height = 220.dp) }
                item { SkeletonCardPlaceholder(height = 110.dp) }
            }

            is UiState.Error -> {
                item {
                    StudioEmptyState(
                        icon = Icons.Rounded.Storefront,
                        title = "Couldn't load salon status",
                        subtitle = salonState.message
                    )
                }
            }

            is UiState.Success -> {
                val salon = salonState.data
                if (salon == null) {
                    item {
                        StudioEmptyState(
                            icon = Icons.Rounded.Storefront,
                            title = stringResource(R.string.salon_setting_up_title),
                            subtitle = stringResource(R.string.salon_setting_up_body)
                        )
                    }
                } else {
                    val todayDow = TimeSlotUtils.todayWeekdayZeroSun()
                    val isClosedDayToday = salon.closedDays.any { it.toInt() == todayDow }
                    val canBookNow = salon.active || salon.allowBookingWhenInactive
                    val fullAddress = TimeSlotUtils.fullAddressLine(salon)

                    // Live Salon Status Hero Card
                    item {
                        Surface(
                            shape = RoundedCornerShape(20.dp),
                            color = MaterialTheme.colorScheme.surface,
                            border = BorderStroke(1.dp, studioColors.border),
                            shadowElevation = 2.dp,
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Column {
                                // Dark editorial header band
                                Box(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .background(
                                            Brush.linearGradient(
                                                colors = listOf(StudioInk, StudioInkSoft)
                                            )
                                        )
                                        .padding(18.dp)
                                ) {
                                    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                                        Row(
                                            modifier = Modifier.fillMaxWidth(),
                                            horizontalArrangement = Arrangement.SpaceBetween,
                                            verticalAlignment = Alignment.CenterVertically
                                        ) {
                                            SalonLiveStatusPill(isOpen = salon.active, large = true)
                                            Text(
                                                text = "Updated ${TimeSlotUtils.formatRelativeTime(salon.statusUpdatedAt)}",
                                                style = MaterialTheme.typography.labelSmall,
                                                color = Color.White.copy(alpha = 0.72f)
                                            )
                                        }
                                        if (salon.tagline.isNotBlank()) {
                                            Text(
                                                text = salon.tagline,
                                                style = MaterialTheme.typography.bodyMedium,
                                                color = StudioCopperLight
                                            )
                                        }
                                    }
                                }

                                // Location & Quick Actions body
                                Column(
                                    modifier = Modifier.padding(18.dp),
                                    verticalArrangement = Arrangement.spacedBy(14.dp)
                                ) {
                                    Row(
                                        verticalAlignment = Alignment.Top,
                                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                                    ) {
                                        Box(
                                            modifier = Modifier
                                                .size(36.dp)
                                                .clip(CircleShape)
                                                .background(MaterialTheme.colorScheme.primaryContainer),
                                            contentAlignment = Alignment.Center
                                        ) {
                                            Icon(
                                                imageVector = Icons.Rounded.LocationOn,
                                                contentDescription = null,
                                                tint = MaterialTheme.colorScheme.primary,
                                                modifier = Modifier.size(20.dp)
                                            )
                                        }
                                        Column(
                                            modifier = Modifier.weight(1f),
                                            verticalArrangement = Arrangement.spacedBy(2.dp)
                                        ) {
                                            val locality = listOf(salon.area, salon.city)
                                                .filter { it.isNotBlank() }
                                                .joinToString(", ")
                                            if (locality.isNotBlank()) {
                                                Text(
                                                    text = locality,
                                                    style = MaterialTheme.typography.titleMedium,
                                                    color = MaterialTheme.colorScheme.onSurface
                                                )
                                            }
                                            if (salon.landmark.isNotBlank()) {
                                                Text(
                                                    text = salon.landmark,
                                                    style = MaterialTheme.typography.bodySmall,
                                                    color = MaterialTheme.colorScheme.primary
                                                )
                                            }
                                            if (salon.address.isNotBlank()) {
                                                Text(
                                                    text = salon.address,
                                                    style = MaterialTheme.typography.bodySmall,
                                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                                )
                                            }
                                        }
                                    }

                                    // 3 Action Buttons: Directions, Call, Copy
                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                                    ) {
                                        OutlinedButton(
                                            onClick = {
                                                if (!TimeSlotUtils.openDirections(context, salon)) {
                                                    onToast("No maps app found to open directions.")
                                                }
                                            },
                                            shape = RoundedCornerShape(12.dp),
                                            contentPadding = PaddingValues(horizontal = 10.dp, vertical = 10.dp),
                                            modifier = Modifier
                                                .weight(1f)
                                                .height(48.dp)
                                                .testTag("home_directions_button")
                                        ) {
                                            Icon(
                                                imageVector = Icons.Rounded.Directions,
                                                contentDescription = null,
                                                modifier = Modifier.size(18.dp)
                                            )
                                            Spacer(modifier = Modifier.width(6.dp))
                                            Text(
                                                text = stringResource(R.string.action_directions),
                                                style = MaterialTheme.typography.labelMedium,
                                                maxLines = 1
                                            )
                                        }

                                        OutlinedButton(
                                            onClick = {
                                                if (!TimeSlotUtils.dialPhone(context, salon.phone)) {
                                                    onToast("Salon phone number is not available.")
                                                }
                                            },
                                            enabled = salon.phone.isNotBlank(),
                                            shape = RoundedCornerShape(12.dp),
                                            contentPadding = PaddingValues(horizontal = 10.dp, vertical = 10.dp),
                                            modifier = Modifier
                                                .weight(1f)
                                                .height(48.dp)
                                                .testTag("home_call_button")
                                        ) {
                                            Icon(
                                                imageVector = Icons.Rounded.Call,
                                                contentDescription = null,
                                                modifier = Modifier.size(18.dp)
                                            )
                                            Spacer(modifier = Modifier.width(6.dp))
                                            Text(
                                                text = stringResource(R.string.action_call),
                                                style = MaterialTheme.typography.labelMedium,
                                                maxLines = 1
                                            )
                                        }

                                        OutlinedButton(
                                            onClick = {
                                                val toCopy = fullAddress.ifBlank { salon.name }
                                                TimeSlotUtils.copyToClipboard(context, "Salon Address", toCopy)
                                                onToast("Salon address copied.")
                                            },
                                            shape = RoundedCornerShape(12.dp),
                                            contentPadding = PaddingValues(horizontal = 10.dp, vertical = 10.dp),
                                            modifier = Modifier
                                                .weight(1f)
                                                .height(48.dp)
                                                .testTag("home_copy_button")
                                        ) {
                                            Icon(
                                                imageVector = Icons.Rounded.ContentCopy,
                                                contentDescription = null,
                                                modifier = Modifier.size(18.dp)
                                            )
                                            Spacer(modifier = Modifier.width(6.dp))
                                            Text(
                                                text = stringResource(R.string.action_copy),
                                                style = MaterialTheme.typography.labelMedium,
                                                maxLines = 1
                                            )
                                        }
                                    }
                                }
                            }
                        }
                    }

                    // Working Hours Card
                    item {
                        StudioCard {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(12.dp)
                            ) {
                                Box(
                                    modifier = Modifier
                                        .size(40.dp)
                                        .clip(CircleShape)
                                        .background(MaterialTheme.colorScheme.surfaceVariant),
                                    contentAlignment = Alignment.Center
                                ) {
                                    Icon(
                                        imageVector = Icons.Rounded.AccessTime,
                                        contentDescription = null,
                                        tint = MaterialTheme.colorScheme.primary,
                                        modifier = Modifier.size(20.dp)
                                    )
                                }
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(
                                        text = "Working Hours",
                                        style = MaterialTheme.typography.titleSmall,
                                        color = MaterialTheme.colorScheme.onSurface
                                    )
                                    Text(
                                        text = "${TimeSlotUtils.formatDisplayTime(salon.openTime)} – ${TimeSlotUtils.formatDisplayTime(salon.closeTime)}",
                                        style = MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.Medium),
                                        color = MaterialTheme.colorScheme.onSurface
                                    )
                                    val closedLabel = if (salon.closedDays.isEmpty()) {
                                        "Open all 7 days"
                                    } else {
                                        "Closed on " + salon.closedDays.joinToString(", ") {
                                            TimeSlotUtils.weekdayName(it.toInt())
                                        }
                                    }
                                    Text(
                                        text = if (isClosedDayToday) "Today is a scheduled weekly off · $closedLabel" else closedLabel,
                                        style = MaterialTheme.typography.bodySmall,
                                        color = if (isClosedDayToday) studioColors.warningText else MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                            }
                        }
                    }

                    // Primary CTA: Book an appointment
                    item {
                        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                            Button(
                                onClick = onBookNowClick,
                                enabled = canBookNow,
                                shape = RoundedCornerShape(14.dp),
                                colors = ButtonDefaults.buttonColors(
                                    containerColor = MaterialTheme.colorScheme.primary,
                                    contentColor = MaterialTheme.colorScheme.onPrimary
                                ),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(54.dp)
                                    .testTag("home_book_button")
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.CalendarMonth,
                                    contentDescription = null,
                                    modifier = Modifier.size(20.dp)
                                )
                                Spacer(modifier = Modifier.width(10.dp))
                                Text(
                                    text = stringResource(R.string.action_book_appointment),
                                    style = MaterialTheme.typography.labelLarge
                                )
                                Spacer(modifier = Modifier.width(6.dp))
                                Icon(
                                    imageVector = Icons.AutoMirrored.Rounded.ArrowForward,
                                    contentDescription = null,
                                    modifier = Modifier.size(18.dp)
                                )
                            }

                            if (!canBookNow) {
                                Surface(
                                    shape = RoundedCornerShape(12.dp),
                                    color = studioColors.neutralBg,
                                    modifier = Modifier.fillMaxWidth()
                                ) {
                                    Row(
                                        modifier = Modifier.padding(12.dp),
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                                    ) {
                                        Icon(
                                            imageVector = Icons.Rounded.Info,
                                            contentDescription = null,
                                            tint = studioColors.neutralText,
                                            modifier = Modifier.size(18.dp)
                                        )
                                        Text(
                                            text = stringResource(R.string.booking_blocked_closed),
                                            style = MaterialTheme.typography.bodySmall,
                                            color = studioColors.neutralText
                                        )
                                    }
                                }
                            }
                        }
                    }

                    // Next Upcoming Booking Preview
                    val nextBooking = (bookingsState as? UiState.Success)
                        ?.data
                        ?.filter { TimeSlotUtils.isUpcomingBooking(it) }
                        ?.sortedWith(compareBy<Booking> { it.date }.thenBy { it.startTime })
                        ?.firstOrNull()

                    if (nextBooking != null) {
                        item {
                            StudioCard(
                                modifier = Modifier
                                    .clickable(onClick = onOpenMyBookings)
                                    .testTag("home_next_booking_card")
                            ) {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Text(
                                        text = "Your Next Appointment",
                                        style = MaterialTheme.typography.labelLarge,
                                        color = MaterialTheme.colorScheme.primary
                                    )
                                    BookingStatusPill(status = nextBooking.parsedStatus)
                                }
                                Spacer(modifier = Modifier.height(8.dp))
                                Text(
                                    text = "${TimeSlotUtils.formatFriendlyDate(nextBooking.date)} · ${TimeSlotUtils.formatDisplayTime(nextBooking.startTime)} – ${TimeSlotUtils.formatDisplayTime(nextBooking.endTime)}",
                                    style = MaterialTheme.typography.titleMedium,
                                    color = MaterialTheme.colorScheme.onSurface
                                )
                                Spacer(modifier = Modifier.height(4.dp))
                                Text(
                                    text = nextBooking.parsedItems.joinToString(", ") { it.name },
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    maxLines = 2,
                                    overflow = TextOverflow.Ellipsis
                                )
                                Spacer(modifier = Modifier.height(8.dp))
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Text(
                                        text = "${TimeSlotUtils.formatDuration(nextBooking.totalDurationMins)} · ${TimeSlotUtils.formatPrice(salon.currency, nextBooking.totalPrice)}",
                                        style = MaterialTheme.typography.labelLarge,
                                        color = MaterialTheme.colorScheme.onSurface
                                    )
                                    Text(
                                        text = "View details →",
                                        style = MaterialTheme.typography.labelMedium,
                                        color = MaterialTheme.colorScheme.primary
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
