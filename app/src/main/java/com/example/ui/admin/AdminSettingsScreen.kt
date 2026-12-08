package com.example.ui.admin

import android.Manifest
import android.annotation.SuppressLint
import android.content.pm.PackageManager
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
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
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.Logout
import androidx.compose.material.icons.rounded.DarkMode
import androidx.compose.material.icons.rounded.MyLocation
import androidx.compose.material.icons.rounded.Save
import androidx.compose.material.icons.rounded.Visibility
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.SegmentedButton
import androidx.compose.material3.SegmentedButtonDefaults
import androidx.compose.material3.SingleChoiceSegmentedButtonRow
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.core.content.ContextCompat
import com.example.R
import com.example.model.SalonConfig
import com.example.model.UiState
import com.example.ui.components.StudioCard
import com.example.ui.theme.LocalStudioColors
import com.example.util.TimeSlotUtils
import com.google.android.gms.location.LocationServices
import com.google.android.gms.location.Priority

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun AdminSettingsScreen(
    salonState: UiState<SalonConfig?>,
    darkThemeOverride: Boolean?,
    onSaveSettings: (SalonConfig) -> Unit,
    onSetDarkThemeOverride: (Boolean?) -> Unit,
    onPreviewCustomerView: () -> Unit,
    onSignOut: () -> Unit,
    onToast: (String) -> Unit
) {
    val context = LocalContext.current
    val studioColors = LocalStudioColors.current
    val existing = (salonState as? UiState.Success)?.data ?: SalonConfig()

    var initialized by remember { mutableStateOf(false) }
    var name by remember { mutableStateOf(existing.name) }
    var tagline by remember { mutableStateOf(existing.tagline) }
    var phone by remember { mutableStateOf(existing.phone) }
    var currency by remember { mutableStateOf(existing.currency) }
    var area by remember { mutableStateOf(existing.area) }
    var city by remember { mutableStateOf(existing.city) }
    var landmark by remember { mutableStateOf(existing.landmark) }
    var address by remember { mutableStateOf(existing.address) }
    var latText by remember { mutableStateOf(existing.lat?.toString().orEmpty()) }
    var lngText by remember { mutableStateOf(existing.lng?.toString().orEmpty()) }
    var mapsLink by remember { mutableStateOf(existing.mapsLink) }
    var openTime by remember { mutableStateOf(existing.openTime) }
    var closeTime by remember { mutableStateOf(existing.closeTime) }
    var closedDays by remember { mutableStateOf(existing.closedDays.map { it.toInt() }.toSet()) }
    var slotInterval by remember { mutableStateOf(existing.slotIntervalMins) }
    var minLeadText by remember { mutableStateOf(existing.minLeadMins.toString()) }
    var maxAdvanceText by remember { mutableStateOf(existing.maxAdvanceDays.toString()) }
    var cancelCutoffText by remember { mutableStateOf(existing.cancelCutoffMins.toString()) }
    var allowInactive by remember { mutableStateOf(existing.allowBookingWhenInactive) }
    var errorMsg by remember { mutableStateOf<String?>(null) }

    LaunchedEffect(salonState) {
        val loaded = (salonState as? UiState.Success)?.data
        if (loaded != null && !initialized) {
            initialized = true
            name = loaded.name
            tagline = loaded.tagline
            phone = loaded.phone
            currency = loaded.currency
            area = loaded.area
            city = loaded.city
            landmark = loaded.landmark
            address = loaded.address
            latText = loaded.lat?.toString().orEmpty()
            lngText = loaded.lng?.toString().orEmpty()
            mapsLink = loaded.mapsLink
            openTime = loaded.openTime
            closeTime = loaded.closeTime
            closedDays = loaded.closedDays.map { it.toInt() }.toSet()
            slotInterval = loaded.slotIntervalMins
            minLeadText = loaded.minLeadMins.toString()
            maxAdvanceText = loaded.maxAdvanceDays.toString()
            cancelCutoffText = loaded.cancelCutoffMins.toString()
            allowInactive = loaded.allowBookingWhenInactive
        }
    }

    @SuppressLint("MissingPermission")
    fun fetchCurrentLocation() {
        val fused = LocationServices.getFusedLocationProviderClient(context)
        fused.getCurrentLocation(Priority.PRIORITY_BALANCED_POWER_ACCURACY, null)
            .addOnSuccessListener { location ->
                if (location != null) {
                    latText = String.format(java.util.Locale.US, "%.6f", location.latitude)
                    lngText = String.format(java.util.Locale.US, "%.6f", location.longitude)
                    onToast("Current coordinates captured.")
                } else {
                    onToast("Couldn't read GPS fix right now. You can enter coordinates manually.")
                }
            }
            .addOnFailureListener {
                onToast("Location unavailable. You can type coordinates or paste a Maps link.")
            }
    }

    val locationPermissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestMultiplePermissions()
    ) { grants ->
        val granted = grants[Manifest.permission.ACCESS_FINE_LOCATION] == true ||
            grants[Manifest.permission.ACCESS_COARSE_LOCATION] == true
        if (granted) {
            fetchCurrentLocation()
        } else {
            onToast("Location permission denied. You can still type coordinates or paste a Google Maps link.")
        }
    }

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp)
    ) {
        item {
            Column {
                Text(
                    text = "Salon Settings",
                    style = MaterialTheme.typography.headlineLarge,
                    color = MaterialTheme.colorScheme.onBackground
                )
                Text(
                    text = "Saving updates every customer screen live.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }

        // Brand & Contact
        item {
            StudioCard {
                Text("Salon Details", style = MaterialTheme.typography.titleMedium)
                Spacer(modifier = Modifier.height(10.dp))
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    OutlinedTextField(
                        value = name,
                        onValueChange = { name = it.take(100) },
                        label = { Text("Salon Name") },
                        singleLine = true,
                        shape = RoundedCornerShape(12.dp),
                        modifier = Modifier.fillMaxWidth().testTag("settings_salon_name")
                    )
                    OutlinedTextField(
                        value = tagline,
                        onValueChange = { tagline = it.take(140) },
                        label = { Text("Tagline") },
                        singleLine = true,
                        shape = RoundedCornerShape(12.dp),
                        modifier = Modifier.fillMaxWidth()
                    )
                    Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                        OutlinedTextField(
                            value = phone,
                            onValueChange = { phone = it.take(24) },
                            label = { Text("Contact Phone") },
                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Phone),
                            singleLine = true,
                            shape = RoundedCornerShape(12.dp),
                            modifier = Modifier.weight(2f)
                        )
                        OutlinedTextField(
                            value = currency,
                            onValueChange = { currency = it.take(6) },
                            label = { Text("Currency") },
                            singleLine = true,
                            shape = RoundedCornerShape(12.dp),
                            modifier = Modifier.weight(1f)
                        )
                    }
                }
            }
        }

        // Location
        item {
            StudioCard {
                Text("Location & Maps", style = MaterialTheme.typography.titleMedium)
                Spacer(modifier = Modifier.height(10.dp))
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                        OutlinedTextField(
                            value = area,
                            onValueChange = { area = it.take(100) },
                            label = { Text("Area / Locality") },
                            singleLine = true,
                            shape = RoundedCornerShape(12.dp),
                            modifier = Modifier.weight(1f)
                        )
                        OutlinedTextField(
                            value = city,
                            onValueChange = { city = it.take(100) },
                            label = { Text("City") },
                            singleLine = true,
                            shape = RoundedCornerShape(12.dp),
                            modifier = Modifier.weight(1f)
                        )
                    }
                    OutlinedTextField(
                        value = landmark,
                        onValueChange = { landmark = it.take(140) },
                        label = { Text("Landmark") },
                        singleLine = true,
                        shape = RoundedCornerShape(12.dp),
                        modifier = Modifier.fillMaxWidth()
                    )
                    OutlinedTextField(
                        value = address,
                        onValueChange = { address = it.take(240) },
                        label = { Text("Full Address") },
                        maxLines = 2,
                        shape = RoundedCornerShape(12.dp),
                        modifier = Modifier.fillMaxWidth()
                    )
                    OutlinedButton(
                        onClick = {
                            val hasFine = ContextCompat.checkSelfPermission(
                                context, Manifest.permission.ACCESS_FINE_LOCATION
                            ) == PackageManager.PERMISSION_GRANTED
                            val hasCoarse = ContextCompat.checkSelfPermission(
                                context, Manifest.permission.ACCESS_COARSE_LOCATION
                            ) == PackageManager.PERMISSION_GRANTED
                            if (hasFine || hasCoarse) {
                                fetchCurrentLocation()
                            } else {
                                locationPermissionLauncher.launch(
                                    arrayOf(
                                        Manifest.permission.ACCESS_COARSE_LOCATION,
                                        Manifest.permission.ACCESS_FINE_LOCATION
                                    )
                                )
                            }
                        },
                        shape = RoundedCornerShape(12.dp),
                        modifier = Modifier.fillMaxWidth().height(48.dp)
                    ) {
                        Icon(Icons.Rounded.MyLocation, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(modifier = Modifier.width(8.dp))
                        Text("Use my current location")
                    }
                    Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                        OutlinedTextField(
                            value = latText,
                            onValueChange = { latText = it.take(14) },
                            label = { Text("Latitude (opt)") },
                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                            singleLine = true,
                            shape = RoundedCornerShape(12.dp),
                            modifier = Modifier.weight(1f)
                        )
                        OutlinedTextField(
                            value = lngText,
                            onValueChange = { lngText = it.take(14) },
                            label = { Text("Longitude (opt)") },
                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                            singleLine = true,
                            shape = RoundedCornerShape(12.dp),
                            modifier = Modifier.weight(1f)
                        )
                    }
                    OutlinedTextField(
                        value = mapsLink,
                        onValueChange = { mapsLink = it.take(400) },
                        label = { Text("Google Maps Share Link (optional)") },
                        singleLine = true,
                        shape = RoundedCornerShape(12.dp),
                        modifier = Modifier.fillMaxWidth()
                    )
                }
            }
        }

        // Working Hours & Slot Rules
        item {
            StudioCard {
                Text("Hours & Slot Rules", style = MaterialTheme.typography.titleMedium)
                Spacer(modifier = Modifier.height(10.dp))
                Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                    Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                        OutlinedTextField(
                            value = openTime,
                            onValueChange = { openTime = it.take(5) },
                            label = { Text("Open (HH:mm)") },
                            placeholder = { Text("10:00") },
                            singleLine = true,
                            shape = RoundedCornerShape(12.dp),
                            modifier = Modifier.weight(1f)
                        )
                        OutlinedTextField(
                            value = closeTime,
                            onValueChange = { closeTime = it.take(5) },
                            label = { Text("Close (HH:mm)") },
                            placeholder = { Text("20:00") },
                            singleLine = true,
                            shape = RoundedCornerShape(12.dp),
                            modifier = Modifier.weight(1f)
                        )
                    }

                    Text("Closed Weekdays", style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    FlowRow(
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                        verticalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        (0..6).forEach { dow ->
                            val isClosed = closedDays.contains(dow)
                            FilterChip(
                                selected = isClosed,
                                onClick = {
                                    closedDays = if (isClosed) closedDays - dow else closedDays + dow
                                },
                                label = { Text(TimeSlotUtils.weekdayName(dow)) },
                                shape = CircleShape
                            )
                        }
                    }

                    Text("Slot Interval (minutes)", style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        listOf(15L, 20L, 30L, 45L, 60L).forEach { interval ->
                            FilterChip(
                                selected = slotInterval == interval,
                                onClick = { slotInterval = interval },
                                label = { Text("$interval min") },
                                shape = CircleShape
                            )
                        }
                    }

                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        OutlinedTextField(
                            value = minLeadText,
                            onValueChange = { minLeadText = it.filter { c -> c.isDigit() }.take(4) },
                            label = { Text("Lead (m)") },
                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                            singleLine = true,
                            shape = RoundedCornerShape(12.dp),
                            modifier = Modifier.weight(1f)
                        )
                        OutlinedTextField(
                            value = maxAdvanceText,
                            onValueChange = { maxAdvanceText = it.filter { c -> c.isDigit() }.take(2) },
                            label = { Text("Days") },
                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                            singleLine = true,
                            shape = RoundedCornerShape(12.dp),
                            modifier = Modifier.weight(1f)
                        )
                        OutlinedTextField(
                            value = cancelCutoffText,
                            onValueChange = { cancelCutoffText = it.filter { c -> c.isDigit() }.take(4) },
                            label = { Text("Cutoff (m)") },
                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                            singleLine = true,
                            shape = RoundedCornerShape(12.dp),
                            modifier = Modifier.weight(1f)
                        )
                    }

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text("Allow booking when Closed", style = MaterialTheme.typography.titleSmall)
                            Text(
                                text = "Let customers book future slots even while live status is Closed.",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                        Spacer(modifier = Modifier.width(8.dp))
                        Switch(checked = allowInactive, onCheckedChange = { allowInactive = it })
                    }
                }
            }
        }

        if (errorMsg != null) {
            item {
                Text(
                    text = errorMsg.orEmpty(),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.error
                )
            }
        }

        item {
            Button(
                onClick = {
                    val openM = TimeSlotUtils.parseTimeToMinutes(openTime)
                    val closeM = TimeSlotUtils.parseTimeToMinutes(closeTime)
                    val latVal = if (latText.isBlank()) null else latText.trim().toDoubleOrNull()
                    val lngVal = if (lngText.isBlank()) null else lngText.trim().toDoubleOrNull()
                    when {
                        name.trim().isEmpty() -> errorMsg = "Salon name is required."
                        openM == null || closeM == null -> errorMsg = "Use valid 24-hour HH:mm times (e.g., 10:00 and 20:00)."
                        closeM <= openM -> errorMsg = "Close time must be after open time."
                        latText.isNotBlank() && (latVal == null || latVal !in -90.0..90.0) -> errorMsg = "Latitude must be between -90 and 90."
                        lngText.isNotBlank() && (lngVal == null || lngVal !in -180.0..180.0) -> errorMsg = "Longitude must be between -180 and 180."
                        else -> {
                            errorMsg = null
                            onSaveSettings(
                                existing.copy(
                                    name = name.trim(),
                                    tagline = tagline.trim(),
                                    phone = phone.trim(),
                                    currency = currency.trim().ifBlank { "₹" },
                                    area = area.trim(),
                                    city = city.trim(),
                                    landmark = landmark.trim(),
                                    address = address.trim(),
                                    lat = latVal,
                                    lng = lngVal,
                                    mapsLink = mapsLink.trim(),
                                    openTime = TimeSlotUtils.minutesToTimeString(openM),
                                    closeTime = TimeSlotUtils.minutesToTimeString(closeM),
                                    closedDays = closedDays.sorted().map { it.toLong() },
                                    slotIntervalMins = slotInterval,
                                    minLeadMins = (minLeadText.toLongOrNull() ?: 30L).coerceIn(0L, 1440L),
                                    maxAdvanceDays = (maxAdvanceText.toLongOrNull() ?: 14L).coerceIn(1L, 90L),
                                    cancelCutoffMins = (cancelCutoffText.toLongOrNull() ?: 60L).coerceIn(0L, 2880L),
                                    allowBookingWhenInactive = allowInactive
                                )
                            )
                        }
                    }
                },
                shape = RoundedCornerShape(12.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .height(54.dp)
                    .testTag("settings_save_button")
            ) {
                Icon(Icons.Rounded.Save, contentDescription = null, modifier = Modifier.size(20.dp))
                Spacer(modifier = Modifier.width(8.dp))
                Text("Save Salon Settings")
            }
        }

        // Theme & Quick Account Actions
        item {
            StudioCard {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Icon(Icons.Rounded.DarkMode, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
                    Text("Appearance", style = MaterialTheme.typography.titleMedium)
                }
                Spacer(modifier = Modifier.height(10.dp))
                val idx = when (darkThemeOverride) {
                    null -> 0
                    false -> 1
                    true -> 2
                }
                SingleChoiceSegmentedButtonRow(modifier = Modifier.fillMaxWidth()) {
                    listOf("System", "Light", "Dark").forEachIndexed { i, label ->
                        SegmentedButton(
                            selected = idx == i,
                            onClick = {
                                onSetDarkThemeOverride(
                                    when (i) {
                                        1 -> false
                                        2 -> true
                                        else -> null
                                    }
                                )
                            },
                            shape = SegmentedButtonDefaults.itemShape(index = i, count = 3)
                        ) { Text(label) }
                    }
                }
            }
        }

        item {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                OutlinedButton(
                    onClick = onPreviewCustomerView,
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier.weight(1f).height(48.dp)
                ) {
                    Icon(Icons.Rounded.Visibility, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(modifier = Modifier.width(6.dp))
                    Text("Customer View")
                }
                OutlinedButton(
                    onClick = onSignOut,
                    shape = RoundedCornerShape(12.dp),
                    colors = ButtonDefaults.outlinedButtonColors(contentColor = studioColors.dangerText),
                    modifier = Modifier.weight(1f).height(48.dp)
                ) {
                    Icon(Icons.AutoMirrored.Rounded.Logout, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(modifier = Modifier.width(6.dp))
                    Text(stringResource(R.string.action_sign_out))
                }
            }
        }
    }
}
