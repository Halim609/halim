package com.example.data

import android.content.Context
import com.example.R
import com.example.model.Booking
import com.example.model.SalonConfig
import com.example.model.SalonService
import com.example.model.StarterMenuSeed
import com.example.model.UserProfile
import com.google.firebase.Firebase
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.auth.FirebaseUser
import com.google.firebase.auth.auth
import com.google.firebase.firestore.DocumentSnapshot
import com.google.firebase.firestore.FieldValue
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.FirebaseFirestoreException
import com.google.firebase.firestore.snapshots
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.emitAll
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.tasks.await

class SalonRepository(
    private val db: FirebaseFirestore,
    private val auth: FirebaseAuth = Firebase.auth
) {
    constructor(context: Context) : this(
        FirebaseFirestore.getInstance(
            context.applicationContext.getString(R.string.firestore_database_id)
        )
    )

    companion object {
        const val BOOTSTRAPPED_ADMIN_EMAIL = "bestearning0786@gmail.com"
        const val SALON_DOC_ID = "main"
    }

    private fun requireUserId(): String {
        return auth.currentUser?.uid?.takeIf { it.isNotBlank() }
            ?: throw IllegalStateException("User must be signed in with Google before accessing Firestore.")
    }

    fun isBootstrappedAdminUser(user: FirebaseUser?): Boolean {
        return user != null &&
            user.isEmailVerified &&
            user.email.equals(BOOTSTRAPPED_ADMIN_EMAIL, ignoreCase = false)
    }

    /**
     * Ensures /users/{uid} exists on first login (creating with role 'customer', or 'salon_owner'
     * for the verified bootstrapped owner email), then listens live to /users/{uid}.
     */
    suspend fun ensureUserProfileExists(user: FirebaseUser): Result<Unit> {
        val uid = user.uid
        if (uid.isBlank()) return Result.failure(IllegalStateException("Blank user ID"))
        val docRef = db.collection("users").document(uid)
        return try {
            val snap = docRef.get().await()
            if (!snap.exists()) {
                val initialRole = if (isBootstrappedAdminUser(user)) "salon_owner" else "customer"
                val displayName = user.displayName?.trim()?.take(80).takeIf { !it.isNullOrBlank() }
                    ?: user.email?.substringBefore("@")?.take(80).takeIf { !it.isNullOrBlank() }
                    ?: "Guest"
                val payload = mapOf(
                    "userId" to uid,
                    "name" to displayName,
                    "email" to (user.email ?: "").take(120),
                    "phone" to (user.phoneNumber ?: "").take(24),
                    "photoUrl" to (user.photoUrl?.toString() ?: "").take(500),
                    "role" to initialRole,
                    "createdAt" to FieldValue.serverTimestamp(),
                    "updatedAt" to FieldValue.serverTimestamp()
                )
                docRef.set(payload).await()
            }
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, docRef.path)
            Result.failure(e)
        }
    }

    fun observeUserProfile(userId: String): Flow<UserProfile?> = flow {
        require(userId.isNotBlank()) { "User ID must not be blank" }
        val docRef = db.collection("users").document(userId)
        emitAll(
            docRef.snapshots()
                .map { snapshot ->
                    if (!snapshot.exists()) null
                    else snapshot.toObject(
                        UserProfile::class.java,
                        DocumentSnapshot.ServerTimestampBehavior.ESTIMATE
                    )
                }
                .catch { error ->
                    val firestoreError = unwrapFirestoreException(error)
                    if (firestoreError == null && error is CancellationException) throw error
                    if (auth.currentUser?.uid == userId) {
                        handleFirestoreError(firestoreError ?: error, OperationType.GET, docRef.path)
                    }
                    throw error
                }
        )
    }

    suspend fun updateUserProfile(userId: String, name: String, phone: String): Result<Unit> {
        val docPath = "users/$userId"
        return try {
            val uid = requireUserId()
            check(uid == userId) { "Refusing cross-user profile write." }
            val trimmedName = name.trim()
            require(trimmedName.length in 1..80) { "Please enter your name (1–80 characters)." }
            val trimmedPhone = phone.trim().take(24)
            db.collection("users").document(userId).update(
                mapOf(
                    "name" to trimmedName,
                    "phone" to trimmedPhone,
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            ).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, docPath)
            Result.failure(e)
        }
    }

    fun observeSalonConfig(userId: String): Flow<SalonConfig?> = flow {
        require(userId.isNotBlank()) { "User ID must not be blank" }
        val docRef = db.collection("salon").document(SALON_DOC_ID)
        emitAll(
            docRef.snapshots()
                .map { snapshot ->
                    if (!snapshot.exists()) null
                    else snapshot.toObject(
                        SalonConfig::class.java,
                        DocumentSnapshot.ServerTimestampBehavior.ESTIMATE
                    )
                }
                .catch { error ->
                    val firestoreError = unwrapFirestoreException(error)
                    if (firestoreError == null && error is CancellationException) throw error
                    if (auth.currentUser?.uid == userId) {
                        handleFirestoreError(firestoreError ?: error, OperationType.GET, docRef.path)
                    }
                    throw error
                }
        )
    }

    fun observeAvailableServices(userId: String): Flow<List<SalonService>> = flow {
        require(userId.isNotBlank()) { "User ID must not be blank" }
        val path = "services"
        emitAll(
            db.collection(path)
                .whereEqualTo("available", true)
                .snapshots()
                .map { snap ->
                    snap.toObjects(
                        SalonService::class.java,
                        DocumentSnapshot.ServerTimestampBehavior.ESTIMATE
                    ).sortedWith(compareBy<SalonService> { it.sortOrder }.thenBy { it.name })
                }
                .catch { error ->
                    val firestoreError = unwrapFirestoreException(error)
                    if (firestoreError == null && error is CancellationException) throw error
                    if (auth.currentUser?.uid == userId) {
                        handleFirestoreError(firestoreError ?: error, OperationType.LIST, path)
                    }
                    throw error
                }
        )
    }

    fun observeAllServicesAdmin(userId: String): Flow<List<SalonService>> = flow {
        require(userId.isNotBlank()) { "User ID must not be blank" }
        val path = "services"
        emitAll(
            db.collection(path)
                .snapshots()
                .map { snap ->
                    snap.toObjects(
                        SalonService::class.java,
                        DocumentSnapshot.ServerTimestampBehavior.ESTIMATE
                    ).sortedWith(compareBy<SalonService> { it.sortOrder }.thenBy { it.name })
                }
                .catch { error ->
                    val firestoreError = unwrapFirestoreException(error)
                    if (firestoreError == null && error is CancellationException) throw error
                    if (auth.currentUser?.uid == userId) {
                        handleFirestoreError(firestoreError ?: error, OperationType.LIST, path)
                    }
                    throw error
                }
        )
    }

    fun observeSlotLocksForDate(userId: String, dateKey: String): Flow<Set<String>> = flow {
        require(userId.isNotBlank()) { "User ID must not be blank" }
        require(dateKey.length == 10) { "Invalid date key" }
        val path = "slotLocks"
        emitAll(
            db.collection(path)
                .whereEqualTo("date", dateKey)
                .snapshots()
                .map { snap ->
                    snap.documents.mapNotNull { it.getString("slotKey") }.toSet()
                }
                .catch { error ->
                    val firestoreError = unwrapFirestoreException(error)
                    if (firestoreError == null && error is CancellationException) throw error
                    if (auth.currentUser?.uid == userId) {
                        handleFirestoreError(firestoreError ?: error, OperationType.LIST, path)
                    }
                    throw error
                }
        )
    }

    fun observeCustomerBookings(userId: String): Flow<List<Booking>> = flow {
        require(userId.isNotBlank()) { "User ID must not be blank" }
        val path = "bookings"
        emitAll(
            db.collection(path)
                .whereEqualTo("customerId", userId)
                .snapshots()
                .map { snap ->
                    snap.toObjects(
                        Booking::class.java,
                        DocumentSnapshot.ServerTimestampBehavior.ESTIMATE
                    ).sortedWith(compareByDescending<Booking> { it.date }.thenByDescending { it.startTime })
                }
                .catch { error ->
                    val firestoreError = unwrapFirestoreException(error)
                    if (firestoreError == null && error is CancellationException) throw error
                    if (auth.currentUser?.uid == userId) {
                        handleFirestoreError(firestoreError ?: error, OperationType.LIST, path)
                    }
                    throw error
                }
        )
    }

    fun observeAdminBookings(userId: String, fromDateKey: String): Flow<List<Booking>> = flow {
        require(userId.isNotBlank()) { "User ID must not be blank" }
        val path = "bookings"
        emitAll(
            db.collection(path)
                .whereGreaterThanOrEqualTo("date", fromDateKey)
                .snapshots()
                .map { snap ->
                    snap.toObjects(
                        Booking::class.java,
                        DocumentSnapshot.ServerTimestampBehavior.ESTIMATE
                    ).sortedWith(compareBy<Booking> { it.date }.thenBy { it.startTime })
                }
                .catch { error ->
                    val firestoreError = unwrapFirestoreException(error)
                    if (firestoreError == null && error is CancellationException) throw error
                    if (auth.currentUser?.uid == userId) {
                        handleFirestoreError(firestoreError ?: error, OperationType.LIST, path)
                    }
                    throw error
                }
        )
    }

    /**
     * Double-booking-proof atomic booking transaction:
     * Reads all required /slotLocks/{date}_{slotKey} docs & /salon/main inside a single transaction,
     * fails cleanly with SlotConflictException if any slot is already locked,
     * and commits booking + all slot locks atomically.
     */
    suspend fun createBookingAtomically(
        customerName: String,
        customerPhone: String,
        selectedServices: List<SalonService>,
        dateKey: String,
        startTime: String,
        endTime: String,
        slotKeys: List<String>,
        notes: String
    ): Result<Booking> {
        var logPath = "bookings"
        return try {
            val uid = requireUserId()
            require(selectedServices.isNotEmpty() && selectedServices.size <= 20) {
                "Select between 1 and 20 services."
            }
            require(slotKeys.isNotEmpty() && slotKeys.size <= 32) {
                "Please select a valid time slot."
            }
            val safeName = customerName.trim().take(80).ifBlank { "Customer" }
            val safePhone = customerPhone.trim().take(24)
            val safeNotes = notes.trim().take(300)
            val totalPrice = selectedServices.sumOf { it.price }
            val totalDurationMins = selectedServices.sumOf { it.durationMins }

            val itemSnapshots: List<Map<String, Any>> = selectedServices.map { svc ->
                mapOf(
                    "serviceId" to svc.id,
                    "name" to svc.name.take(80),
                    "price" to svc.price,
                    "durationMins" to svc.durationMins
                )
            }

            val bookingRef = db.collection("bookings").document()
            logPath = bookingRef.path
            val salonRef = db.collection("salon").document(SALON_DOC_ID)
            val lockRefs = slotKeys.map { key ->
                db.collection("slotLocks").document("${dateKey}_$key")
            }

            db.runTransaction { tx ->
                // Read salon config first
                val salonSnap = tx.get(salonRef)
                if (!salonSnap.exists()) {
                    throw SalonClosedException("The salon is still setting up. Please try again soon.")
                }
                val isActive = salonSnap.getBoolean("active") ?: false
                val allowInactive = salonSnap.getBoolean("allowBookingWhenInactive") ?: false
                if (!isActive && !allowInactive) {
                    throw SalonClosedException("The salon just closed and is not accepting new bookings.")
                }

                // Read every required slot lock before writing
                for (lockRef in lockRefs) {
                    val lockSnap = tx.get(lockRef)
                    if (lockSnap.exists()) {
                        throw SlotConflictException("That time was just taken — please pick another.")
                    }
                }

                // Atomically create booking + every slot lock
                val bookingPayload = mapOf(
                    "customerId" to uid,
                    "customerName" to safeName,
                    "customerPhone" to safePhone,
                    "items" to itemSnapshots,
                    "totalPrice" to totalPrice,
                    "totalDurationMins" to totalDurationMins,
                    "date" to dateKey,
                    "startTime" to startTime,
                    "endTime" to endTime,
                    "slotKeys" to slotKeys,
                    "status" to "pending",
                    "notes" to safeNotes,
                    "cancelReason" to "",
                    "createdAt" to FieldValue.serverTimestamp(),
                    "updatedAt" to FieldValue.serverTimestamp()
                )
                tx.set(bookingRef, bookingPayload)

                slotKeys.forEachIndexed { index, slotKey ->
                    tx.set(
                        lockRefs[index],
                        mapOf(
                            "date" to dateKey,
                            "slotKey" to slotKey,
                            "bookingId" to bookingRef.id,
                            "customerId" to uid,
                            "createdAt" to FieldValue.serverTimestamp()
                        )
                    )
                }
            }.await()

            val created = Booking(
                id = bookingRef.id,
                customerId = uid,
                customerName = safeName,
                customerPhone = safePhone,
                items = itemSnapshots,
                totalPrice = totalPrice,
                totalDurationMins = totalDurationMins,
                date = dateKey,
                startTime = startTime,
                endTime = endTime,
                slotKeys = slotKeys,
                status = "pending",
                notes = safeNotes,
                cancelReason = ""
            )
            Result.success(created)
        } catch (e: CancellationException) {
            throw e
        } catch (e: SlotConflictException) {
            Result.failure(e)
        } catch (e: SalonClosedException) {
            Result.failure(e)
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, logPath)
            if (e is FirebaseFirestoreException &&
                e.code == FirebaseFirestoreException.Code.PERMISSION_DENIED
            ) {
                Result.failure(SlotConflictException("That time was just taken — please pick another."))
            } else {
                Result.failure(e)
            }
        }
    }

    suspend fun cancelBookingAtomically(booking: Booking, reason: String = ""): Result<Unit> {
        val docPath = "bookings/${booking.id}"
        return try {
            requireUserId()
            require(booking.id.isNotBlank()) { "Missing booking ID" }
            val safeReason = reason.trim().take(300)
            val batch = db.batch()
            val bookingRef = db.collection("bookings").document(booking.id)
            batch.update(
                bookingRef,
                mapOf(
                    "status" to "cancelled",
                    "cancelReason" to safeReason,
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            )
            booking.slotKeys.forEach { slotKey ->
                val lockRef = db.collection("slotLocks").document("${booking.date}_$slotKey")
                batch.delete(lockRef)
            }
            batch.commit().await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, docPath)
            Result.failure(e)
        }
    }

    suspend fun updateBookingStatusAdmin(bookingId: String, newStatus: String): Result<Unit> {
        val docPath = "bookings/$bookingId"
        return try {
            requireUserId()
            require(bookingId.isNotBlank()) { "Missing booking ID" }
            require(newStatus == "confirmed" || newStatus == "completed") {
                "Unsupported status transition: $newStatus"
            }
            db.collection("bookings").document(bookingId).update(
                mapOf(
                    "status" to newStatus,
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            ).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, docPath)
            Result.failure(e)
        }
    }

    suspend fun toggleSalonActive(active: Boolean): Result<Unit> {
        val docPath = "salon/$SALON_DOC_ID"
        return try {
            requireUserId()
            db.collection("salon").document(SALON_DOC_ID).update(
                mapOf(
                    "active" to active,
                    "statusUpdatedAt" to FieldValue.serverTimestamp(),
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            ).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, docPath)
            Result.failure(e)
        }
    }

    suspend fun saveSalonConfig(config: SalonConfig, isNew: Boolean): Result<Unit> {
        val docPath = "salon/$SALON_DOC_ID"
        return try {
            requireUserId()
            val trimmedName = config.name.trim().take(100)
            require(trimmedName.isNotEmpty()) { "Salon name is required." }
            require(config.slotIntervalMins in listOf(15L, 20L, 30L, 45L, 60L)) {
                "Slot interval must be 15, 20, 30, 45, or 60 minutes."
            }
            val payload = mutableMapOf<String, Any?>(
                "name" to trimmedName,
                "tagline" to config.tagline.trim().take(140),
                "phone" to config.phone.trim().take(24),
                "currency" to config.currency.trim().take(6).ifBlank { "₹" },
                "active" to config.active,
                "statusUpdatedAt" to (config.statusUpdatedAt ?: FieldValue.serverTimestamp()),
                "allowBookingWhenInactive" to config.allowBookingWhenInactive,
                "area" to config.area.trim().take(100),
                "city" to config.city.trim().take(100),
                "landmark" to config.landmark.trim().take(140),
                "address" to config.address.trim().take(240),
                "lat" to config.lat,
                "lng" to config.lng,
                "mapsLink" to config.mapsLink.trim().take(400),
                "openTime" to config.openTime.trim(),
                "closeTime" to config.closeTime.trim(),
                "closedDays" to config.closedDays.distinct().filter { it in 0L..6L }.sorted(),
                "slotIntervalMins" to config.slotIntervalMins,
                "minLeadMins" to config.minLeadMins.coerceIn(0L, 1440L),
                "maxAdvanceDays" to config.maxAdvanceDays.coerceIn(1L, 90L),
                "cancelCutoffMins" to config.cancelCutoffMins.coerceIn(0L, 2880L),
                "updatedAt" to FieldValue.serverTimestamp()
            )
            if (isNew) {
                payload["createdAt"] = FieldValue.serverTimestamp()
                payload["statusUpdatedAt"] = FieldValue.serverTimestamp()
                val clean = payload.filterValues { it != null } as Map<String, Any>
                db.collection("salon").document(SALON_DOC_ID).set(clean).await()
            } else {
                // Remove null lat/lng keys cleanly so rules never see explicit null
                val updates = payload.toMutableMap()
                if (config.lat == null) updates["lat"] = FieldValue.delete()
                if (config.lng == null) updates["lng"] = FieldValue.delete()
                @Suppress("UNCHECKED_CAST")
                db.collection("salon").document(SALON_DOC_ID)
                    .update(updates as Map<String, Any>)
                    .await()
            }
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, if (isNew) OperationType.CREATE else OperationType.UPDATE, docPath)
            Result.failure(e)
        }
    }

    suspend fun upsertService(service: SalonService, isNew: Boolean): Result<Unit> {
        var docPath = "services/${service.id}"
        return try {
            requireUserId()
            val safeName = service.name.trim().take(80)
            val safeCategory = service.category.trim().take(50)
            require(safeName.isNotEmpty()) { "Service name is required." }
            require(safeCategory.isNotEmpty()) { "Service category is required." }
            require(service.price in 0L..1_000_000L) { "Price must be 0 or more." }
            require(service.durationMins in 5L..480L) { "Duration must be between 5 and 480 minutes." }

            if (isNew) {
                val docRef = db.collection("services").document()
                docPath = docRef.path
                docRef.set(
                    mapOf(
                        "name" to safeName,
                        "category" to safeCategory,
                        "description" to service.description.trim().take(240),
                        "price" to service.price,
                        "durationMins" to service.durationMins,
                        "available" to service.available,
                        "sortOrder" to service.sortOrder.coerceIn(0L, 10000L),
                        "createdAt" to FieldValue.serverTimestamp(),
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                ).await()
            } else {
                require(service.id.isNotBlank()) { "Missing service ID" }
                db.collection("services").document(service.id).update(
                    mapOf(
                        "name" to safeName,
                        "category" to safeCategory,
                        "description" to service.description.trim().take(240),
                        "price" to service.price,
                        "durationMins" to service.durationMins,
                        "available" to service.available,
                        "sortOrder" to service.sortOrder.coerceIn(0L, 10000L),
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                ).await()
            }
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, if (isNew) OperationType.CREATE else OperationType.UPDATE, docPath)
            Result.failure(e)
        }
    }

    suspend fun toggleServiceAvailable(serviceId: String, available: Boolean): Result<Unit> {
        val docPath = "services/$serviceId"
        return try {
            requireUserId()
            require(serviceId.isNotBlank()) { "Missing service ID" }
            db.collection("services").document(serviceId).update(
                mapOf(
                    "available" to available,
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            ).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, docPath)
            Result.failure(e)
        }
    }

    suspend fun seedStarterData(createSalonIfMissing: Boolean): Result<Unit> {
        return try {
            requireUserId()
            val batch = db.batch()
            if (createSalonIfMissing) {
                val salonRef = db.collection("salon").document(SALON_DOC_ID)
                batch.set(
                    salonRef,
                    mapOf(
                        "name" to "Style Studio",
                        "tagline" to "Cuts, beard & grooming studio",
                        "phone" to "9876500000",
                        "currency" to "₹",
                        "active" to true,
                        "statusUpdatedAt" to FieldValue.serverTimestamp(),
                        "allowBookingWhenInactive" to false,
                        "area" to "Sector 21",
                        "city" to "Pune",
                        "landmark" to "Near City Mall",
                        "address" to "Shop 4, Main Road",
                        "lat" to 18.5204,
                        "lng" to 73.8567,
                        "mapsLink" to "",
                        "openTime" to "10:00",
                        "closeTime" to "20:00",
                        "closedDays" to listOf(0L),
                        "slotIntervalMins" to 30L,
                        "minLeadMins" to 30L,
                        "maxAdvanceDays" to 14L,
                        "cancelCutoffMins" to 60L,
                        "createdAt" to FieldValue.serverTimestamp(),
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                )
            }
            StarterMenuSeed.defaultServices.forEach { seed ->
                val svcRef = db.collection("services").document(seed.id)
                batch.set(
                    svcRef,
                    mapOf(
                        "name" to seed.name,
                        "category" to seed.category,
                        "description" to seed.description,
                        "price" to seed.price,
                        "durationMins" to seed.durationMins,
                        "available" to true,
                        "sortOrder" to seed.sortOrder,
                        "createdAt" to FieldValue.serverTimestamp(),
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                )
            }
            batch.commit().await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, "salon/$SALON_DOC_ID + services/*")
            Result.failure(e)
        }
    }

    private fun unwrapFirestoreException(error: Throwable): FirebaseFirestoreException? =
        generateSequence(error) { it.cause }
            .filterIsInstance<FirebaseFirestoreException>()
            .firstOrNull()
}
