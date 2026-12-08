package com.example.util

import android.content.ActivityNotFoundException
import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.content.Intent
import android.net.ConnectivityManager
import android.net.Network
import android.net.NetworkCapabilities
import android.net.NetworkRequest
import android.net.Uri
import android.provider.CalendarContract
import com.example.model.Booking
import com.example.model.SalonConfig
import com.google.firebase.Timestamp
import kotlinx.coroutines.channels.awaitClose
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.callbackFlow
import kotlinx.coroutines.flow.distinctUntilChanged
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Date
import java.util.Locale
import kotlin.math.ceil

data class DateChoice(
    val dateKey: String,        // YYYY-MM-DD
    val dayOfWeekZeroSun: Int,  // 0 = Sunday .. 6 = Saturday
    val dayShort: String,       // Mon, Tue, ...
    val dayNumber: String,      // 12
    val monthShort: String,     // Dec
    val friendlyLabel: String,  // Today / Tomorrow / Sat, 12 Dec
    val isClosed: Boolean
)

enum class SlotState {
    AVAILABLE,
    BOOKED,
    UNAVAILABLE
}

data class TimeSlotOption(
    val startTime: String,            // HH:mm
    val endTime: String,              // HH:mm
    val startSlotKey: String,         // HHmm
    val requiredSlotKeys: List<String>,
    val state: SlotState
)

object TimeSlotUtils {
    private val weekdayNames = listOf("Sun", "Mon", "Tue", "Wed", "Thu", "Fri", "Sat")

    fun weekdayName(zeroBasedSunday: Int): String =
        weekdayNames.getOrElse(zeroBasedSunday.coerceIn(0, 6)) { "Sun" }

    fun formatDuration(totalMins: Long): String {
        val mins = totalMins.coerceAtLeast(0L)
        val hours = mins / 60L
        val rem = mins % 60L
        return when {
            hours > 0L && rem > 0L -> "$hours h $rem min"
            hours > 0L -> "$hours h"
            else -> "$rem min"
        }
    }

    fun formatPrice(currency: String, amount: Long): String {
        val symbol = currency.ifBlank { "₹" }
        return "$symbol$amount"
    }

    fun todayDateKey(nowMillis: Long = System.currentTimeMillis()): String {
        val fmt = SimpleDateFormat("yyyy-MM-dd", Locale.US)
        return fmt.format(Date(nowMillis))
    }

    fun currentLocalMinutesOfDay(nowMillis: Long = System.currentTimeMillis()): Int {
        val cal = Calendar.getInstance().apply { timeInMillis = nowMillis }
        return cal.get(Calendar.HOUR_OF_DAY) * 60 + cal.get(Calendar.MINUTE)
    }

    fun todayWeekdayZeroSun(nowMillis: Long = System.currentTimeMillis()): Int {
        val cal = Calendar.getInstance().apply { timeInMillis = nowMillis }
        return (cal.get(Calendar.DAY_OF_WEEK) - Calendar.SUNDAY).coerceIn(0, 6)
    }

    fun parseTimeToMinutes(hhmm: String): Int? {
        val parts = hhmm.trim().split(":")
        if (parts.size != 2) return null
        val h = parts[0].toIntOrNull() ?: return null
        val m = parts[1].toIntOrNull() ?: return null
        if (h !in 0..23 || m !in 0..59) return null
        return h * 60 + m
    }

    fun minutesToTimeString(totalMinutes: Int): String {
        val clamped = totalMinutes.coerceIn(0, 23 * 60 + 59)
        val h = clamped / 60
        val m = clamped % 60
        return String.format(Locale.US, "%02d:%02d", h, m)
    }

    fun minutesToSlotKey(totalMinutes: Int): String {
        val clamped = totalMinutes.coerceIn(0, 23 * 60 + 59)
        val h = clamped / 60
        val m = clamped % 60
        return String.format(Locale.US, "%02d%02d", h, m)
    }

    fun formatDisplayTime(hhmm: String): String {
        val mins = parseTimeToMinutes(hhmm) ?: return hhmm
        val h24 = mins / 60
        val m = mins % 60
        val suffix = if (h24 >= 12) "PM" else "AM"
        val h12 = when {
            h24 == 0 -> 12
            h24 > 12 -> h24 - 12
            else -> h24
        }
        return String.format(Locale.US, "%d:%02d %s", h12, m, suffix)
    }

    fun formatFriendlyDate(dateKey: String, nowMillis: Long = System.currentTimeMillis()): String {
        val today = todayDateKey(nowMillis)
        if (dateKey == today) return "Today"
        val cal = Calendar.getInstance().apply {
            timeInMillis = nowMillis
            add(Calendar.DAY_OF_YEAR, 1)
        }
        val tomorrow = SimpleDateFormat("yyyy-MM-dd", Locale.US).format(cal.time)
        if (dateKey == tomorrow) return "Tomorrow"
        return try {
            val parsed = SimpleDateFormat("yyyy-MM-dd", Locale.US).parse(dateKey)
            if (parsed != null) {
                SimpleDateFormat("EEE, d MMM", Locale.getDefault()).format(parsed)
            } else {
                dateKey
            }
        } catch (_: Exception) {
            dateKey
        }
    }

    fun generateDateStrip(
        maxAdvanceDays: Int,
        closedDays: Set<Int>,
        nowMillis: Long = System.currentTimeMillis()
    ): List<DateChoice> {
        val count = maxAdvanceDays.coerceIn(1, 60)
        val keyFmt = SimpleDateFormat("yyyy-MM-dd", Locale.US)
        val dayShortFmt = SimpleDateFormat("EEE", Locale.getDefault())
        val dayNumFmt = SimpleDateFormat("d", Locale.US)
        val monthShortFmt = SimpleDateFormat("MMM", Locale.getDefault())
        val fullFriendlyFmt = SimpleDateFormat("EEE, d MMM", Locale.getDefault())

        return (0 until count).map { offset ->
            val cal = Calendar.getInstance().apply {
                timeInMillis = nowMillis
                add(Calendar.DAY_OF_YEAR, offset)
            }
            val date = cal.time
            val dow = (cal.get(Calendar.DAY_OF_WEEK) - Calendar.SUNDAY).coerceIn(0, 6)
            val dateKey = keyFmt.format(date)
            val friendly = when (offset) {
                0 -> "Today"
                1 -> "Tomorrow"
                else -> fullFriendlyFmt.format(date)
            }
            DateChoice(
                dateKey = dateKey,
                dayOfWeekZeroSun = dow,
                dayShort = dayShortFmt.format(date),
                dayNumber = dayNumFmt.format(date),
                monthShort = monthShortFmt.format(date),
                friendlyLabel = friendly,
                isClosed = closedDays.contains(dow)
            )
        }
    }

    fun calculateSlotCount(totalDurationMins: Long, slotIntervalMins: Long): Int {
        val interval = slotIntervalMins.coerceAtLeast(15L)
        val duration = totalDurationMins.coerceAtLeast(1L)
        return ceil(duration.toDouble() / interval.toDouble()).toInt().coerceAtLeast(1)
    }

    fun generateTimeSlots(
        dateKey: String,
        totalDurationMins: Long,
        config: SalonConfig,
        lockedSlotKeys: Set<String>,
        nowMillis: Long = System.currentTimeMillis()
    ): List<TimeSlotOption> {
        val openMins = parseTimeToMinutes(config.openTime) ?: (10 * 60)
        val closeMins = parseTimeToMinutes(config.closeTime) ?: (20 * 60)
        val interval = config.slotIntervalMins.toInt().coerceIn(15, 60)
        if (closeMins <= openMins) return emptyList()

        val slotsNeeded = calculateSlotCount(totalDurationMins, interval.toLong())
        val isToday = dateKey == todayDateKey(nowMillis)
        val minStartForToday = currentLocalMinutesOfDay(nowMillis) + config.minLeadMins.toInt()

        val results = mutableListOf<TimeSlotOption>()
        var cursor = openMins
        while (cursor < closeMins) {
            val endMins = cursor + slotsNeeded * interval
            val requiredKeys = (0 until slotsNeeded).map { step ->
                minutesToSlotKey(cursor + step * interval)
            }
            val startKey = requiredKeys.first()
            val anyLocked = requiredKeys.any { lockedSlotKeys.contains(it) }
            val exceedsClose = endMins > closeMins
            val tooSoonToday = isToday && cursor < minStartForToday

            val state = when {
                anyLocked -> SlotState.BOOKED
                exceedsClose || tooSoonToday -> SlotState.UNAVAILABLE
                else -> SlotState.AVAILABLE
            }
            results.add(
                TimeSlotOption(
                    startTime = minutesToTimeString(cursor),
                    endTime = minutesToTimeString(endMins.coerceAtMost(23 * 60 + 59)),
                    startSlotKey = startKey,
                    requiredSlotKeys = requiredKeys,
                    state = state
                )
            )
            cursor += interval
        }
        return results
    }

    fun bookingStartMillis(dateKey: String, startTime: String): Long? {
        return try {
            val fmt = SimpleDateFormat("yyyy-MM-dd HH:mm", Locale.US)
            fmt.parse("$dateKey $startTime")?.time
        } catch (_: Exception) {
            null
        }
    }

    fun canCustomerCancel(
        booking: Booking,
        cancelCutoffMins: Long,
        nowMillis: Long = System.currentTimeMillis()
    ): Boolean {
        val status = booking.parsedStatus
        if (status != com.example.model.BookingStatus.PENDING &&
            status != com.example.model.BookingStatus.CONFIRMED
        ) {
            return false
        }
        val startMs = bookingStartMillis(booking.date, booking.startTime) ?: return false
        val cutoffMs = cancelCutoffMins.coerceAtLeast(0L) * 60_000L
        return (startMs - nowMillis) > cutoffMs
    }

    fun isUpcomingBooking(booking: Booking, nowMillis: Long = System.currentTimeMillis()): Boolean {
        val status = booking.parsedStatus
        if (status == com.example.model.BookingStatus.COMPLETED ||
            status == com.example.model.BookingStatus.CANCELLED
        ) {
            return false
        }
        val endMs = bookingStartMillis(booking.date, booking.endTime)
            ?: bookingStartMillis(booking.date, booking.startTime)
            ?: return true
        return endMs >= nowMillis - 30 * 60_000L
    }

    fun formatRelativeTime(timestamp: Timestamp?, nowMillis: Long = System.currentTimeMillis()): String {
        val tsMs = timestamp?.toDate()?.time ?: return "just now"
        val diffMins = ((nowMillis - tsMs) / 60_000L).coerceAtLeast(0L)
        return when {
            diffMins < 1L -> "just now"
            diffMins == 1L -> "1 min ago"
            diffMins < 60L -> "$diffMins min ago"
            diffMins < 24 * 60L -> "${diffMins / 60L} h ago"
            else -> "${diffMins / (24 * 60L)} d ago"
        }
    }

    fun formatClockTimestamp(timestamp: Timestamp?): String {
        val date = timestamp?.toDate() ?: return "Just now"
        return SimpleDateFormat("h:mm a, d MMM", Locale.getDefault()).format(date)
    }

    fun fullAddressLine(config: SalonConfig): String {
        return listOf(config.address, config.landmark, config.area, config.city)
            .map { it.trim() }
            .filter { it.isNotEmpty() }
            .joinToString(", ")
    }

    fun buildMapsUrl(config: SalonConfig): String {
        if (config.mapsLink.isNotBlank()) return config.mapsLink.trim()
        if (config.lat != null && config.lng != null) {
            return "https://www.google.com/maps/search/?api=1&query=${config.lat},${config.lng}"
        }
        val query = Uri.encode(fullAddressLine(config).ifBlank { config.name })
        return "https://www.google.com/maps/search/?api=1&query=$query"
    }

    fun openDirections(context: Context, config: SalonConfig): Boolean {
        return try {
            val intent = Intent(Intent.ACTION_VIEW, Uri.parse(buildMapsUrl(config)))
            context.startActivity(intent)
            true
        } catch (_: ActivityNotFoundException) {
            false
        }
    }

    fun dialPhone(context: Context, phone: String): Boolean {
        val cleaned = phone.trim()
        if (cleaned.isEmpty()) return false
        return try {
            val intent = Intent(Intent.ACTION_DIAL, Uri.parse("tel:$cleaned"))
            context.startActivity(intent)
            true
        } catch (_: ActivityNotFoundException) {
            false
        }
    }

    fun copyToClipboard(context: Context, label: String, text: String) {
        val clipboard = context.getSystemService(Context.CLIPBOARD_SERVICE) as? ClipboardManager
        clipboard?.setPrimaryClip(ClipData.newPlainText(label, text))
    }

    fun openAddToCalendar(context: Context, booking: Booking, salon: SalonConfig): Boolean {
        val startMs = bookingStartMillis(booking.date, booking.startTime) ?: return false
        val endMs = bookingStartMillis(booking.date, booking.endTime)
            ?: (startMs + booking.totalDurationMins * 60_000L)
        val servicesSummary = booking.parsedItems.joinToString(", ") { it.name }
        val intent = Intent(Intent.ACTION_INSERT).apply {
            data = CalendarContract.Events.CONTENT_URI
            putExtra(CalendarContract.EXTRA_EVENT_BEGIN_TIME, startMs)
            putExtra(CalendarContract.EXTRA_EVENT_END_TIME, endMs)
            putExtra(CalendarContract.Events.TITLE, "${salon.name} — $servicesSummary")
            putExtra(CalendarContract.Events.EVENT_LOCATION, fullAddressLine(salon))
            putExtra(
                CalendarContract.Events.DESCRIPTION,
                "Booking Ref: ${booking.referenceCode}\nServices: $servicesSummary\nTotal: ${formatPrice(salon.currency, booking.totalPrice)} (Pay at salon)"
            )
        }
        return try {
            context.startActivity(intent)
            true
        } catch (_: ActivityNotFoundException) {
            false
        }
    }

    fun observeIsOnline(context: Context): Flow<Boolean> = callbackFlow {
        val cm = context.applicationContext.getSystemService(Context.CONNECTIVITY_SERVICE) as? ConnectivityManager
        if (cm == null) {
            trySend(true)
            close()
            return@callbackFlow
        }

        fun checkNow(): Boolean {
            val active = cm.activeNetwork ?: return false
            val caps = cm.getNetworkCapabilities(active) ?: return false
            return caps.hasCapability(NetworkCapabilities.NET_CAPABILITY_INTERNET)
        }

        trySend(checkNow())

        val callback = object : ConnectivityManager.NetworkCallback() {
            override fun onAvailable(network: Network) {
                trySend(true)
            }

            override fun onLost(network: Network) {
                trySend(checkNow())
            }

            override fun onCapabilitiesChanged(network: Network, caps: NetworkCapabilities) {
                trySend(caps.hasCapability(NetworkCapabilities.NET_CAPABILITY_INTERNET))
            }
        }

        val request = NetworkRequest.Builder()
            .addCapability(NetworkCapabilities.NET_CAPABILITY_INTERNET)
            .build()
        try {
            cm.registerNetworkCallback(request, callback)
        } catch (_: Exception) {
            trySend(true)
        }

        awaitClose {
            try {
                cm.unregisterNetworkCallback(callback)
            } catch (_: Exception) {
                // Ignore if already unregistered
            }
        }
    }.distinctUntilChanged()
}
