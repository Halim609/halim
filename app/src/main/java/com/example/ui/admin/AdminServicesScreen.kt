package com.example.ui.admin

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
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.ContentCut
import androidx.compose.material.icons.rounded.Edit
import androidx.compose.material3.Button
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FloatingActionButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.model.SalonConfig
import com.example.model.SalonService
import com.example.model.StarterMenuSeed
import com.example.model.UiState
import com.example.ui.components.SkeletonCardPlaceholder
import com.example.ui.components.StudioCard
import com.example.ui.components.StudioEmptyState
import com.example.util.TimeSlotUtils

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun AdminServicesScreen(
    servicesState: UiState<List<SalonService>>,
    salon: SalonConfig?,
    isSeeding: Boolean,
    onSaveService: (service: SalonService, isNew: Boolean, onDone: () -> Unit) -> Unit,
    onToggleAvailable: (serviceId: String, available: Boolean) -> Unit,
    onSeedStarterData: () -> Unit
) {
    val currency = salon?.currency ?: "₹"
    var editingService by remember { mutableStateOf<SalonService?>(null) }
    var isNewService by remember { mutableStateOf(false) }

    Box(modifier = Modifier.fillMaxSize()) {
        Column(modifier = Modifier.fillMaxSize()) {
            Column(modifier = Modifier.padding(horizontal = 16.dp, vertical = 14.dp)) {
                Text(
                    text = "Service Menu",
                    style = MaterialTheme.typography.headlineLarge,
                    color = MaterialTheme.colorScheme.onBackground
                )
                Text(
                    text = "Toggle availability live or tap a service to edit price and duration.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }

            when (servicesState) {
                is UiState.Loading -> {
                    LazyColumn(
                        contentPadding = PaddingValues(16.dp),
                        verticalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        items(4) { SkeletonCardPlaceholder(height = 88.dp) }
                    }
                }

                is UiState.Error -> {
                    Box(modifier = Modifier.padding(16.dp)) {
                        StudioEmptyState(
                            icon = Icons.Rounded.ContentCut,
                            title = "Couldn't load service menu",
                            subtitle = servicesState.message
                        )
                    }
                }

                is UiState.Success -> {
                    val services = servicesState.data
                    if (services.isEmpty()) {
                        Box(modifier = Modifier.padding(16.dp)) {
                            StudioEmptyState(
                                icon = Icons.Rounded.AutoAwesome,
                                title = "Your menu is empty",
                                subtitle = "Insert all 10 starter grooming services in one tap, or add your own with the + button.",
                                actionLabel = if (isSeeding) "Seeding…" else stringResource(R.string.action_seed_starter),
                                onAction = if (!isSeeding) onSeedStarterData else null
                            )
                        }
                    } else {
                        val grouped = remember(services) { services.groupBy { it.category } }
                        LazyColumn(
                            contentPadding = PaddingValues(
                                start = 16.dp,
                                end = 16.dp,
                                top = 4.dp,
                                bottom = 92.dp
                            ),
                            verticalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            grouped.forEach { (category, catServices) ->
                                item(key = "admin_cat_$category") {
                                    Text(
                                        text = category,
                                        style = MaterialTheme.typography.titleMedium,
                                        color = MaterialTheme.colorScheme.primary,
                                        modifier = Modifier.padding(top = 8.dp, bottom = 2.dp)
                                    )
                                }
                                items(catServices, key = { it.id }) { svc ->
                                    StudioCard(
                                        modifier = Modifier
                                            .alpha(if (svc.available) 1f else 0.65f)
                                            .clickable {
                                                isNewService = false
                                                editingService = svc
                                            }
                                            .testTag("admin_service_row_${svc.id}"),
                                        contentPadding = 14.dp
                                    ) {
                                        Row(
                                            modifier = Modifier.fillMaxWidth(),
                                            verticalAlignment = Alignment.CenterVertically,
                                            horizontalArrangement = Arrangement.spacedBy(10.dp)
                                        ) {
                                            Column(modifier = Modifier.weight(1f)) {
                                                Text(
                                                    text = svc.name,
                                                    style = MaterialTheme.typography.titleMedium,
                                                    color = MaterialTheme.colorScheme.onSurface
                                                )
                                                if (svc.description.isNotBlank()) {
                                                    Text(
                                                        text = svc.description,
                                                        style = MaterialTheme.typography.bodySmall,
                                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                                        maxLines = 1,
                                                        overflow = TextOverflow.Ellipsis
                                                    )
                                                }
                                                Spacer(modifier = Modifier.height(4.dp))
                                                Text(
                                                    text = "${TimeSlotUtils.formatPrice(currency, svc.price)} · ${TimeSlotUtils.formatDuration(svc.durationMins)}" +
                                                        if (!svc.available) " · Unavailable" else "",
                                                    style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.SemiBold),
                                                    color = MaterialTheme.colorScheme.onSurface
                                                )
                                            }
                                            IconButton(
                                                onClick = {
                                                    isNewService = false
                                                    editingService = svc
                                                }
                                            ) {
                                                Icon(
                                                    imageVector = Icons.Rounded.Edit,
                                                    contentDescription = "Edit ${svc.name}",
                                                    tint = MaterialTheme.colorScheme.onSurfaceVariant
                                                )
                                            }
                                            Switch(
                                                checked = svc.available,
                                                onCheckedChange = { checked ->
                                                    onToggleAvailable(svc.id, checked)
                                                },
                                                modifier = Modifier.testTag("admin_service_switch_${svc.id}")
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

        FloatingActionButton(
            onClick = {
                isNewService = true
                editingService = SalonService(
                    category = "Hair",
                    durationMins = 30L,
                    price = 200L,
                    available = true,
                    sortOrder = 50L
                )
            },
            containerColor = MaterialTheme.colorScheme.primary,
            contentColor = MaterialTheme.colorScheme.onPrimary,
            modifier = Modifier
                .align(Alignment.BottomEnd)
                .padding(18.dp)
                .testTag("admin_add_service_fab")
        ) {
            Icon(imageVector = Icons.Rounded.Add, contentDescription = "Add Service")
        }
    }

    val sheetTarget = editingService
    if (sheetTarget != null) {
        val existingCategories = remember(servicesState) {
            val fromDb = (servicesState as? UiState.Success)?.data?.map { it.category }.orEmpty()
            (StarterMenuSeed.defaultCategories + fromDb).distinct()
        }
        ServiceEditorBottomSheet(
            initial = sheetTarget,
            isNew = isNewService,
            currency = currency,
            suggestedCategories = existingCategories,
            onDismiss = { editingService = null },
            onSave = { updated ->
                onSaveService(updated, isNewService) {
                    editingService = null
                }
            },
            onSoftDelete = {
                onToggleAvailable(sheetTarget.id, false)
                editingService = null
            }
        )
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun ServiceEditorBottomSheet(
    initial: SalonService,
    isNew: Boolean,
    currency: String,
    suggestedCategories: List<String>,
    onDismiss: () -> Unit,
    onSave: (SalonService) -> Unit,
    onSoftDelete: () -> Unit
) {
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    var name by remember(initial) { mutableStateOf(initial.name) }
    var category by remember(initial) { mutableStateOf(initial.category) }
    var description by remember(initial) { mutableStateOf(initial.description) }
    var priceText by remember(initial) { mutableStateOf(initial.price.toString()) }
    var durationText by remember(initial) { mutableStateOf(initial.durationMins.toString()) }
    var sortOrderText by remember(initial) { mutableStateOf(initial.sortOrder.toString()) }
    var available by remember(initial) { mutableStateOf(initial.available) }
    var validationError by remember { mutableStateOf<String?>(null) }

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 20.dp, vertical = 8.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Text(
                text = if (isNew) "Add Service" else "Edit Service",
                style = MaterialTheme.typography.headlineSmall,
                color = MaterialTheme.colorScheme.onSurface
            )

            OutlinedTextField(
                value = name,
                onValueChange = { name = it.take(80) },
                label = { Text("Service Name") },
                singleLine = true,
                shape = RoundedCornerShape(12.dp),
                modifier = Modifier.fillMaxWidth().testTag("service_editor_name")
            )

            Text(
                text = "Category",
                style = MaterialTheme.typography.labelMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                items(suggestedCategories) { cat ->
                    FilterChip(
                        selected = category == cat,
                        onClick = { category = cat },
                        label = { Text(cat) },
                        shape = CircleShape
                    )
                }
            }
            OutlinedTextField(
                value = category,
                onValueChange = { category = it.take(50) },
                label = { Text("Category Name (existing or new)") },
                singleLine = true,
                shape = RoundedCornerShape(12.dp),
                modifier = Modifier.fillMaxWidth()
            )

            OutlinedTextField(
                value = description,
                onValueChange = { description = it.take(240) },
                label = { Text("Short Description") },
                maxLines = 2,
                shape = RoundedCornerShape(12.dp),
                modifier = Modifier.fillMaxWidth()
            )

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                OutlinedTextField(
                    value = priceText,
                    onValueChange = { priceText = it.filter { ch -> ch.isDigit() }.take(7) },
                    label = { Text("Price ($currency)") },
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                    singleLine = true,
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier.weight(1f).testTag("service_editor_price")
                )
                OutlinedTextField(
                    value = durationText,
                    onValueChange = { durationText = it.filter { ch -> ch.isDigit() }.take(3) },
                    label = { Text("Minutes (5–480)") },
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                    singleLine = true,
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier.weight(1f).testTag("service_editor_duration")
                )
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                OutlinedTextField(
                    value = sortOrderText,
                    onValueChange = { sortOrderText = it.filter { ch -> ch.isDigit() }.take(4) },
                    label = { Text("Sort Order") },
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                    singleLine = true,
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier.weight(1f)
                )
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Text("Available", style = MaterialTheme.typography.labelLarge)
                    Switch(checked = available, onCheckedChange = { available = it })
                }
            }

            if (validationError != null) {
                Text(
                    text = validationError.orEmpty(),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.error
                )
            }

            Button(
                onClick = {
                    val priceVal = priceText.toLongOrNull()
                    val durVal = durationText.toLongOrNull()
                    val sortVal = sortOrderText.toLongOrNull() ?: 50L
                    when {
                        name.trim().isEmpty() -> validationError = "Enter a service name."
                        category.trim().isEmpty() -> validationError = "Enter a category."
                        priceVal == null || priceVal < 0L -> validationError = "Enter a valid price (0 or more)."
                        durVal == null || durVal !in 5L..480L -> validationError = "Duration must be 5 to 480 minutes."
                        else -> {
                            validationError = null
                            onSave(
                                initial.copy(
                                    name = name.trim(),
                                    category = category.trim(),
                                    description = description.trim(),
                                    price = priceVal,
                                    durationMins = durVal,
                                    sortOrder = sortVal,
                                    available = available
                                )
                            )
                        }
                    }
                },
                shape = RoundedCornerShape(12.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .height(50.dp)
                    .testTag("service_editor_save")
            ) {
                Text(if (isNew) "Add Service" else "Save Changes")
            }

            if (!isNew && initial.available) {
                TextButton(
                    onClick = onSoftDelete,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Text(
                        text = "Mark Unavailable (keeps past booking history intact)",
                        color = MaterialTheme.colorScheme.error
                    )
                }
            }

            Spacer(modifier = Modifier.height(16.dp))
        }
    }
}
