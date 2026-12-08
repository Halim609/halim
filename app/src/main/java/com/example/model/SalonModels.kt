package com.example.model

import androidx.annotation.Keep
import com.google.firebase.Timestamp
import com.google.firebase.firestore.DocumentId
import com.google.firebase.firestore.IgnoreExtraProperties
import com.google.firebase.firestore.ServerTimestamp

sealed interface UiState<out T> {
    data object Loading : UiState<Nothing>
    data class Success<T>(val data: T) : UiState<T>
    data class Error(val message: String) : UiState<Nothing>
}

enum class BookingStatus(val wireValue: String, val displayLabel: String) {
    PENDING("pending", "Pending"),
    CONFIRMED("confirmed", "Confirmed"),
    COMPLETED("completed", "Completed"),
    CANCELLED("cancelled", "Cancelled");

    companion object {
        fun fromWire(raw: String?): BookingStatus =
            entries.firstOrNull { it.wireValue.equals(raw, ignoreCase = true) } ?: PENDING
    }
}

@Keep
@IgnoreExtraProperties
data class UserProfile(
    @DocumentId val id: String = "",
    val userId: String = "",
    val name: String = "",
    val email: String = "",
    val phone: String = "",
    val photoUrl: String = "",
    val role: String = "customer",
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
) {
    fun hasElevatedRole(): Boolean = role == "admin" || role == "salon_owner"
}

@Keep
@IgnoreExtraProperties
data class SalonConfig(
    @DocumentId val id: String = "",
    val name: String = "Style Studio",
    val tagline: String = "Cuts & grooming",
    val phone: String = "",
    val currency: String = "₹",
    val active: Boolean = true,
    @ServerTimestamp val statusUpdatedAt: Timestamp? = null,
    val allowBookingWhenInactive: Boolean = false,
    val area: String = "",
    val city: String = "",
    val landmark: String = "",
    val address: String = "",
    val lat: Double? = null,
    val lng: Double? = null,
    val mapsLink: String = "",
    val openTime: String = "10:00",
    val closeTime: String = "20:00",
    val closedDays: List<Long> = listOf(0L),
    val slotIntervalMins: Long = 30L,
    val minLeadMins: Long = 30L,
    val maxAdvanceDays: Long = 14L,
    val cancelCutoffMins: Long = 60L,
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class SalonService(
    @DocumentId val id: String = "",
    val name: String = "",
    val category: String = "Hair",
    val description: String = "",
    val price: Long = 0L,
    val durationMins: Long = 30L,
    val available: Boolean = true,
    val sortOrder: Long = 10L,
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class BookingItemSnapshot(
    val serviceId: String = "",
    val name: String = "",
    val price: Long = 0L,
    val durationMins: Long = 0L
)

@Keep
@IgnoreExtraProperties
data class Booking(
    @DocumentId val id: String = "",
    val customerId: String = "",
    val customerName: String = "",
    val customerPhone: String = "",
    val items: List<Map<String, Any>> = emptyList(),
    val totalPrice: Long = 0L,
    val totalDurationMins: Long = 0L,
    val date: String = "",
    val startTime: String = "",
    val endTime: String = "",
    val slotKeys: List<String> = emptyList(),
    val status: String = "pending",
    val notes: String = "",
    val cancelReason: String = "",
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
) {
    val parsedStatus: BookingStatus
        get() = BookingStatus.fromWire(status)

    val parsedItems: List<BookingItemSnapshot>
        get() = items.map { map ->
            BookingItemSnapshot(
                serviceId = map["serviceId"] as? String ?: "",
                name = map["name"] as? String ?: "Service",
                price = (map["price"] as? Number)?.toLong() ?: 0L,
                durationMins = (map["durationMins"] as? Number)?.toLong() ?: 0L
            )
        }

    val referenceCode: String
        get() = if (id.length >= 6) "SS-${id.takeLast(6).uppercase()}" else "SS-${id.uppercase()}"
}

@Keep
@IgnoreExtraProperties
data class SlotLock(
    @DocumentId val id: String = "",
    val date: String = "",
    val slotKey: String = "",
    val bookingId: String = "",
    val customerId: String = "",
    @ServerTimestamp val createdAt: Timestamp? = null
)

object StarterMenuSeed {
    data class SeedService(
        val id: String,
        val name: String,
        val category: String,
        val description: String,
        val price: Long,
        val durationMins: Long,
        val sortOrder: Long
    )

    val defaultCategories: List<String> = listOf(
        "Hair",
        "Beard & Trimming",
        "Wash & Massage",
        "Skin & Facial",
        "Packages"
    )

    val defaultServices: List<SeedService> = listOf(
        SeedService("svc_haircut", "Haircut", "Hair", "Precision scissors & clippers styled cut", 200L, 30L, 10L),
        SeedService("svc_trimmer_cut", "Trimmer Cut", "Hair", "Clean uniform buzz or taper trimmer finish", 120L, 20L, 20L),
        SeedService("svc_hair_colour", "Hair Colour", "Hair", "Rich ammonia-free shade with natural shine", 600L, 45L, 30L),
        SeedService("svc_beard_trim", "Beard Trim", "Beard & Trimming", "Crisp neckline and length maintenance", 100L, 20L, 40L),
        SeedService("svc_beard_styling", "Beard Styling", "Beard & Trimming", "Detailed shaping, fade & warm towel finish", 150L, 25L, 50L),
        SeedService("svc_hair_wash", "Hair Wash", "Wash & Massage", "Refreshing shampoo & conditioning rinse", 100L, 15L, 60L),
        SeedService("svc_head_massage", "Head Massage", "Wash & Massage", "Relaxing scalp & temple oil massage", 150L, 20L, 70L),
        SeedService("svc_cleanup", "Cleanup", "Skin & Facial", "Deep pore exfoliation & soothing pack", 350L, 30L, 80L),
        SeedService("svc_facial", "Facial", "Skin & Facial", "Revitalizing studio facial with massage", 500L, 40L, 90L),
        SeedService("svc_grooming_package", "Grooming Package", "Packages", "Haircut + Beard + Hair Wash + Facial", 900L, 90L, 100L)
    )
}
