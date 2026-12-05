package com.potrikaghor.ui.components

import androidx.compose.foundation.LocalIndication
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AddLocationAlt
import androidx.compose.material.icons.filled.Clear
import androidx.compose.material.icons.filled.LocationOn
import androidx.compose.material.icons.filled.PushPin
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.outlined.PushPin
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LocalContentColor
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.potrikaghor.data.DirectoryRepository
import com.potrikaghor.model.BangladeshDivisionLabelsBn
import com.potrikaghor.model.BangladeshDivisionOptions
import com.potrikaghor.model.PinnedLocalArea
import com.potrikaghor.model.pinnedAreaFromCustomName
import com.potrikaghor.model.pinnedAreaFromDistrict
import com.potrikaghor.model.pinnedAreaFromDivision
import com.potrikaghor.ui.theme.LiquidGlassStyle
import com.potrikaghor.ui.theme.LocalLiquidGlass

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun LocalAreaPickerDialog(
    pinnedAreas: List<PinnedLocalArea>,
    primaryAreaId: String?,
    activeAreaId: String?,
    initialDivisionFilter: String = "all",
    glassStyle: LiquidGlassStyle = LocalLiquidGlass.current,
    onSelectAndPinArea: (PinnedLocalArea) -> Unit,
    onTogglePinSecondary: (PinnedLocalArea) -> Unit,
    onUnpinArea: (String) -> Unit,
    onDismiss: () -> Unit
) {
    var searchQuery by remember { mutableStateOf("") }
    var selectedDivision by remember(initialDivisionFilter) {
        mutableStateOf(
            if (initialDivisionFilter in BangladeshDivisionLabelsBn.keys) initialDivisionFilter else "all"
        )
    }

    val pinnedIds = remember(pinnedAreas) { pinnedAreas.map { it.id }.toSet() }
    val allDistricts = remember { DirectoryRepository.getDistrictOptions() }
    val q = searchQuery.trim().lowercase()

    val filteredDistricts = remember(allDistricts, selectedDivision, q) {
        allDistricts.filter { opt ->
            val matchDiv = selectedDivision == "all" || opt.divisionId == selectedDivision
            val matchQ = q.isEmpty() ||
                opt.labelBn.lowercase().contains(q) ||
                opt.districtId.lowercase().contains(q) ||
                (BangladeshDivisionLabelsBn[opt.divisionId]?.lowercase()?.contains(q) == true) ||
                opt.divisionId.lowercase().contains(q)
            matchDiv && matchQ
        }
    }

    val matchingDivisions = remember(q) {
        if (q.isEmpty()) {
            BangladeshDivisionOptions
        } else {
            BangladeshDivisionOptions.filter { div ->
                div.labelBn.lowercase().contains(q) || div.divisionId.lowercase().contains(q)
            }
        }
    }

    val dialogSurfaceColor = lerp(
        MaterialTheme.colorScheme.surface,
        glassStyle.floatingContainer,
        0.48f
    ).copy(alpha = if (glassStyle.isDark) 0.95f else 0.97f)

    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false)
    ) {
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 18.dp),
            contentAlignment = Alignment.Center
        ) {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .widthIn(max = 460.dp)
                    .heightIn(max = 620.dp)
                    .liquidGlassSurface(
                        shape = RoundedCornerShape(26.dp),
                        style = glassStyle,
                        containerColor = dialogSurfaceColor,
                        borderWidth = 1.dp,
                        shadowElevation = 12.dp
                    )
            ) {
                CompositionLocalProvider(LocalContentColor provides MaterialTheme.colorScheme.onSurface) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(18.dp)
                    ) {
                        // Header
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                modifier = Modifier.weight(1f)
                            ) {
                                Box(
                                    modifier = Modifier
                                        .size(38.dp)
                                        .liquidGlassCard(
                                            shape = CircleShape,
                                            style = glassStyle,
                                            containerColor = glassStyle.activePillContainer,
                                            borderWidth = 0.85.dp
                                        ),
                                    contentAlignment = Alignment.Center
                                ) {
                                    Icon(
                                        imageVector = Icons.Filled.LocationOn,
                                        contentDescription = null,
                                        tint = glassStyle.activePillContent,
                                        modifier = Modifier.size(20.dp)
                                    )
                                }
                                Spacer(modifier = Modifier.width(10.dp))
                                Column {
                                    Text(
                                        text = "আমার এলাকা বাছাই করুন",
                                        style = MaterialTheme.typography.titleMedium,
                                        fontWeight = FontWeight.Bold,
                                        fontFamily = FontFamily.Serif
                                    )
                                    Text(
                                        text = "বিভাগ, জেলা বা উপজেলা পিন করে খবর ও পত্রিকা ফিল্টার করুন",
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                }
                            }
                            TextButton(
                                onClick = onDismiss,
                                modifier = Modifier.testTag("local_area_picker_close_button")
                            ) {
                                Text("বন্ধ", fontWeight = FontWeight.SemiBold)
                            }
                        }

                        Spacer(modifier = Modifier.height(10.dp))

                        // Currently Pinned Areas Row
                        if (pinnedAreas.isNotEmpty()) {
                            Text(
                                text = "পিন করা এলাকা (${pinnedAreas.size})",
                                style = MaterialTheme.typography.labelLarge,
                                fontWeight = FontWeight.Bold,
                                color = MaterialTheme.colorScheme.primary
                            )
                            Spacer(modifier = Modifier.height(6.dp))
                            LazyRow(
                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                                contentPadding = PaddingValues(vertical = 2.dp)
                            ) {
                                items(pinnedAreas, key = { it.id }) { area ->
                                    val isPrimary = area.id == primaryAreaId
                                    val isActive = area.id == activeAreaId
                                    val chipInteraction = remember(area.id) { MutableInteractionSource() }
                                    Row(
                                        modifier = Modifier
                                            .heightIn(min = 38.dp)
                                            .pressScaleEffect(chipInteraction, pressedScale = 0.96f)
                                            .liquidGlassCard(
                                                shape = CircleShape,
                                                style = glassStyle,
                                                containerColor = if (isActive || isPrimary) {
                                                    glassStyle.activePillContainer
                                                } else {
                                                    glassStyle.chipContainer
                                                },
                                                borderWidth = 0.85.dp
                                            )
                                            .clickable(
                                                interactionSource = chipInteraction,
                                                indication = LocalIndication.current
                                            ) {
                                                onSelectAndPinArea(area)
                                            }
                                            .padding(start = 11.dp, end = 6.dp, top = 6.dp, bottom = 6.dp),
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        Icon(
                                            imageVector = Icons.Filled.PushPin,
                                            contentDescription = null,
                                            tint = if (isActive || isPrimary) {
                                                glassStyle.activePillContent
                                            } else {
                                                MaterialTheme.colorScheme.primary
                                            },
                                            modifier = Modifier.size(14.dp)
                                        )
                                        Spacer(modifier = Modifier.width(5.dp))
                                        Text(
                                            text = if (isPrimary) "${area.labelBn} (প্রধান)" else area.labelBn,
                                            style = MaterialTheme.typography.labelMedium,
                                            fontWeight = if (isActive || isPrimary) FontWeight.Bold else FontWeight.SemiBold,
                                            color = if (isActive || isPrimary) {
                                                glassStyle.activePillContent
                                            } else {
                                                MaterialTheme.colorScheme.onSurface
                                            },
                                            maxLines = 1
                                        )
                                        Spacer(modifier = Modifier.width(4.dp))
                                        IconButton(
                                            onClick = { onUnpinArea(area.id) },
                                            modifier = Modifier.size(24.dp)
                                        ) {
                                            Icon(
                                                imageVector = Icons.Filled.Clear,
                                                contentDescription = "${area.labelBn} আনপিন করুন",
                                                tint = MaterialTheme.colorScheme.onSurfaceVariant,
                                                modifier = Modifier.size(14.dp)
                                            )
                                        }
                                    }
                                }
                            }
                            Spacer(modifier = Modifier.height(10.dp))
                        }

                        // Search / Custom Upazila Input
                        OutlinedTextField(
                            value = searchQuery,
                            onValueChange = { searchQuery = it },
                            singleLine = true,
                            placeholder = {
                                Text(
                                    text = "জেলা, বিভাগ বা উপজেলার নাম লিখুন (যেমন গাজীপুর, সাভার)...",
                                    fontSize = 13.sp,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            },
                            leadingIcon = {
                                Icon(Icons.Filled.Search, contentDescription = null, modifier = Modifier.size(18.dp))
                            },
                            trailingIcon = {
                                if (searchQuery.isNotEmpty()) {
                                    IconButton(onClick = { searchQuery = "" }) {
                                        Icon(Icons.Filled.Clear, contentDescription = "মুছুন", modifier = Modifier.size(18.dp))
                                    }
                                }
                            },
                            shape = RoundedCornerShape(16.dp),
                            colors = OutlinedTextFieldDefaults.colors(
                                focusedContainerColor = glassStyle.cardContainer,
                                unfocusedContainerColor = glassStyle.chipContainer,
                                focusedBorderColor = MaterialTheme.colorScheme.primary,
                                unfocusedBorderColor = glassStyle.rimMid
                            ),
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("local_area_search_input")
                        )

                        Spacer(modifier = Modifier.height(10.dp))

                        // Division Filter Chips
                        LazyRow(
                            horizontalArrangement = Arrangement.spacedBy(7.dp),
                            contentPadding = PaddingValues(vertical = 2.dp)
                        ) {
                            item(key = "div_filter_all") {
                                PickerOptionChip(
                                    label = "সব বিভাগ",
                                    selected = selectedDivision == "all",
                                    glassStyle = glassStyle,
                                    onClick = { selectedDivision = "all" }
                                )
                            }
                            items(BangladeshDivisionOptions, key = { it.divisionId }) { div ->
                                PickerOptionChip(
                                    label = div.labelBn,
                                    selected = selectedDivision == div.divisionId,
                                    glassStyle = glassStyle,
                                    onClick = {
                                        selectedDivision = if (selectedDivision == div.divisionId) "all" else div.divisionId
                                    }
                                )
                            }
                        }

                        Spacer(modifier = Modifier.height(10.dp))

                        // Scrollable area options
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .weight(1f, fill = false)
                                .verticalScroll(rememberScrollState()),
                            verticalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            // Custom Upazila / Area quick pin card when user types >= 2 characters
                            val customCandidate = remember(searchQuery, selectedDivision) {
                                val div = selectedDivision.takeIf { it != "all" }
                                pinnedAreaFromCustomName(
                                    areaName = searchQuery,
                                    divisionId = div,
                                    districtId = null
                                )
                            }
                            val exactMatchesExistingDistrict = remember(q, allDistricts) {
                                q.isNotEmpty() && allDistricts.any {
                                    it.labelBn.lowercase() == q || it.districtId.lowercase() == q
                                }
                            }
                            if (customCandidate != null && !exactMatchesExistingDistrict) {
                                val customInteraction = remember(customCandidate.id) { MutableInteractionSource() }
                                Box(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .pressScaleEffect(customInteraction, pressedScale = 0.98f)
                                        .liquidGlassCard(
                                            shape = RoundedCornerShape(16.dp),
                                            style = glassStyle,
                                            containerColor = glassStyle.activePillContainer,
                                            borderWidth = 0.85.dp
                                        )
                                        .clickable(
                                            interactionSource = customInteraction,
                                            indication = LocalIndication.current
                                        ) {
                                            onSelectAndPinArea(customCandidate)
                                        }
                                        .testTag("local_area_pin_custom_button")
                                ) {
                                    Row(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .padding(horizontal = 12.dp, vertical = 10.dp),
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        Icon(
                                            imageVector = Icons.Filled.AddLocationAlt,
                                            contentDescription = null,
                                            tint = glassStyle.activePillContent,
                                            modifier = Modifier.size(20.dp)
                                        )
                                        Spacer(modifier = Modifier.width(8.dp))
                                        Column(modifier = Modifier.weight(1f)) {
                                            Text(
                                                text = "\"${customCandidate.labelBn}\" উপজেলা / এলাকা পিন করুন",
                                                style = MaterialTheme.typography.labelLarge,
                                                fontWeight = FontWeight.Bold,
                                                color = glassStyle.activePillContent
                                            )
                                            val divLabel = customCandidate.division?.let { BangladeshDivisionLabelsBn[it] }
                                            Text(
                                                text = if (divLabel != null) {
                                                    "$divLabel বিভাগের অধীনে স্থানীয় সংবাদ ও পত্রিকা"
                                                } else {
                                                    "এই এলাকার সর্বশেষ স্থানীয় সংবাদ দেখুন"
                                                },
                                                style = MaterialTheme.typography.bodySmall,
                                                color = MaterialTheme.colorScheme.onSurfaceVariant
                                            )
                                        }
                                    }
                                }
                            }

                            // Pin selected division option directly (or matching divisions when searching)
                            val divShortcuts = if (selectedDivision != "all") {
                                BangladeshDivisionOptions.filter { it.divisionId == selectedDivision }
                            } else if (q.isNotEmpty()) {
                                matchingDivisions
                            } else {
                                emptyList()
                            }
                            if (divShortcuts.isNotEmpty()) {
                                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                                    Text(
                                        text = "বিভাগীয় পিন",
                                        style = MaterialTheme.typography.labelMedium,
                                        fontWeight = FontWeight.SemiBold,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                    FlowRow(
                                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                                        verticalArrangement = Arrangement.spacedBy(8.dp)
                                    ) {
                                        divShortcuts.forEach { divOpt ->
                                            val area = pinnedAreaFromDivision(divOpt.divisionId)
                                            val isPinned = area.id in pinnedIds
                                            AreaGridChip(
                                                label = area.labelBn,
                                                isPinned = isPinned,
                                                isPrimary = area.id == primaryAreaId,
                                                glassStyle = glassStyle,
                                                onSelectPrimary = { onSelectAndPinArea(area) },
                                                onTogglePin = { onTogglePinSecondary(area) }
                                            )
                                        }
                                    }
                                }
                            }

                            // Districts section
                            Text(
                                text = if (selectedDivision == "all") {
                                    "জেলাসমূহ (${filteredDistricts.size})"
                                } else {
                                    "${BangladeshDivisionLabelsBn[selectedDivision] ?: selectedDivision} বিভাগের জেলা (${filteredDistricts.size})"
                                },
                                style = MaterialTheme.typography.labelMedium,
                                fontWeight = FontWeight.SemiBold,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )

                            if (filteredDistricts.isEmpty()) {
                                Text(
                                    text = "কোনো জেলা পাওয়া যায়নি। চাইলে উপরের বক্স থেকে আপনার উপজেলা পিন করতে পারেন।",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    modifier = Modifier.padding(vertical = 8.dp)
                                )
                            } else {
                                FlowRow(
                                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                                    verticalArrangement = Arrangement.spacedBy(8.dp)
                                ) {
                                    filteredDistricts.forEach { distOpt ->
                                        val area = pinnedAreaFromDistrict(
                                            districtId = distOpt.districtId,
                                            divisionId = distOpt.divisionId
                                        )
                                        val isPinned = area.id in pinnedIds
                                        AreaGridChip(
                                            label = distOpt.labelBn,
                                            isPinned = isPinned,
                                            isPrimary = area.id == primaryAreaId,
                                            glassStyle = glassStyle,
                                            onSelectPrimary = { onSelectAndPinArea(area) },
                                            onTogglePin = { onTogglePinSecondary(area) }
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
}

@Composable
private fun PickerOptionChip(
    label: String,
    selected: Boolean,
    glassStyle: LiquidGlassStyle,
    onClick: () -> Unit
) {
    val interaction = remember { MutableInteractionSource() }
    Box(
        modifier = Modifier
            .heightIn(min = 34.dp)
            .pressScaleEffect(interaction, pressedScale = 0.95f)
            .liquidGlassCard(
                shape = CircleShape,
                style = glassStyle,
                containerColor = if (selected) glassStyle.activePillContainer else glassStyle.chipContainer,
                borderWidth = 0.85.dp
            )
            .clickable(
                interactionSource = interaction,
                indication = LocalIndication.current,
                onClick = onClick
            )
            .padding(horizontal = 12.dp, vertical = 6.dp),
        contentAlignment = Alignment.Center
    ) {
        Text(
            text = label,
            fontSize = 12.sp,
            fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium,
            color = if (selected) glassStyle.activePillContent else MaterialTheme.colorScheme.onSurface,
            maxLines = 1
        )
    }
}

@Composable
private fun AreaGridChip(
    label: String,
    isPinned: Boolean,
    isPrimary: Boolean,
    glassStyle: LiquidGlassStyle,
    onSelectPrimary: () -> Unit,
    onTogglePin: () -> Unit
) {
    val chipInteraction = remember { MutableInteractionSource() }
    Row(
        modifier = Modifier
            .heightIn(min = 38.dp)
            .pressScaleEffect(chipInteraction, pressedScale = 0.96f)
            .liquidGlassCard(
                shape = CircleShape,
                style = glassStyle,
                containerColor = if (isPrimary) {
                    glassStyle.activePillContainer
                } else if (isPinned) {
                    glassStyle.activePillContainer.copy(alpha = (glassStyle.activePillContainer.alpha * 0.68f).coerceIn(0.10f, 0.30f))
                } else {
                    glassStyle.cardContainer
                },
                borderWidth = if (isPrimary) 1.dp else 0.85.dp
            )
            .clickable(
                interactionSource = chipInteraction,
                indication = LocalIndication.current,
                onClick = onSelectPrimary
            )
            .padding(start = 12.dp, end = 6.dp, top = 6.dp, bottom = 6.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text(
            text = label,
            fontSize = 12.5.sp,
            fontWeight = if (isPrimary || isPinned) FontWeight.Bold else FontWeight.Medium,
            color = if (isPrimary) glassStyle.activePillContent else MaterialTheme.colorScheme.onSurface,
            maxLines = 1
        )
        Spacer(modifier = Modifier.width(4.dp))
        IconButton(
            onClick = onTogglePin,
            modifier = Modifier
                .size(26.dp)
                .clip(CircleShape)
                .background(
                    if (isPinned) Color.Transparent else Color.Transparent
                )
        ) {
            Icon(
                imageVector = if (isPinned) Icons.Filled.PushPin else Icons.Outlined.PushPin,
                contentDescription = if (isPinned) "$label পিন করা আছে" else "$label সেকেন্ডারি পিন করুন",
                tint = if (isPinned) {
                    if (isPrimary) glassStyle.activePillContent else MaterialTheme.colorScheme.primary
                } else {
                    MaterialTheme.colorScheme.onSurfaceVariant
                },
                modifier = Modifier.size(14.dp)
            )
        }
    }
}
