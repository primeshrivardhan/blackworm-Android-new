package com.example.ui.screens

import android.content.Intent
import android.net.Uri
import android.widget.Toast
import androidx.activity.compose.BackHandler
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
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
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.Info
import androidx.compose.material.icons.filled.Phone
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.Share
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.DatePicker
import androidx.compose.material3.DatePickerDialog
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ExtendedFloatingActionButton
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberDatePickerState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.example.data.local.CachedFarmerEntity
import com.example.data.local.CachedScheduleEntity
import com.example.model.AgriCatalog
import com.example.model.AgroProductCatalogItem
import com.example.model.ConsultingJsonCodec
import com.example.model.DealerMeta
import com.example.model.ScheduleProductItem
import com.example.model.addDaysToIso
import com.example.model.daysBetweenIso
import com.example.model.formatIsoToDisplayWithMarathiWeekday
import com.example.model.formatLocationHierarchy
import com.example.model.todayIsoDate
import com.example.ui.components.DurvaIcons
import com.example.util.ScheduleImageGenerator
import kotlinx.coroutines.launch
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

private fun resolveProductDefaultUnit(
    productName: String,
    currentUnit: String,
    savedProducts: List<AgroProductCatalogItem>
): String {
    if (currentUnit.isNotBlank()) return currentUnit
    val allCatalog = savedProducts + AgriCatalog.products
    return allCatalog.firstOrNull {
        it.name.equals(productName.trim(), ignoreCase = true)
    }?.defaultUnit?.takeIf { it.isNotBlank() } ?: "ml/ltr"
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun SchedulesSection(
    farmers: List<CachedFarmerEntity>,
    schedules: List<CachedScheduleEntity>,
    savedProducts: List<AgroProductCatalogItem> = emptyList(),
    dealers: List<DealerMeta> = emptyList(),
    selectedFarmerId: String?,
    onSelectFarmer: (String?) -> Unit,
    onQuickAddFarmer: () -> Unit,
    onBack: () -> Unit,
    onSaveSchedule: (
        existingId: String?,
        farmerId: String,
        farmerName: String,
        cropName: String,
        season: String,
        scheduleDateIso: String,
        dayNumber: Long,
        stepNumber: Long,
        method: String,
        products: List<ScheduleProductItem>,
        advisoryTip: String,
        isDone: Boolean
    ) -> Unit,
    onToggleScheduleDone: (scheduleId: String, done: Boolean) -> Unit,
    onDeleteSchedule: (String) -> Unit,
    onExportSchedulePdf: (CachedFarmerEntity, List<CachedScheduleEntity>) -> Unit,
    onShareSchedulePdf: (CachedFarmerEntity, List<CachedScheduleEntity>) -> Unit,
    modifier: Modifier = Modifier
) {
    val activeFarmer = remember(farmers, selectedFarmerId) {
        farmers.firstOrNull { it.id == selectedFarmerId } ?: farmers.firstOrNull()
    }
    var showEditor by remember { mutableStateOf(false) }
    var editingSchedule by remember { mutableStateOf<CachedScheduleEntity?>(null) }
    var selectedCropFilter by remember(activeFarmer?.id) { mutableStateOf<String?>(null) }
    var showFarmerSearchDialog by remember { mutableStateOf(false) }
    var deleteConfirmTarget by remember { mutableStateOf<CachedScheduleEntity?>(null) }
    var quickDosageTarget by remember { mutableStateOf<Pair<CachedScheduleEntity, Int>?>(null) }
    var isExportingImages by remember { mutableStateOf(false) }
    val coroutineScope = rememberCoroutineScope()

    if (showEditor && activeFarmer != null) {
        val farmerSchedules = schedules.filter { it.farmerId == activeFarmer.id }
        val nextStep = (farmerSchedules.maxOfOrNull { it.stepNumber } ?: 0L) + 1L
        BackHandler {
            showEditor = false
            editingSchedule = null
        }
        ScheduleEditorScreen(
            farmers = farmers,
            allSchedules = schedules,
            savedProducts = savedProducts,
            initialFarmer = activeFarmer,
            initialSchedule = editingSchedule,
            initialCropFilter = selectedCropFilter,
            nextStepNumber = nextStep,
            onBack = {
                showEditor = false
                editingSchedule = null
            },
            onSave = { farmerId, farmerName, cropName, season, dateIso, dayNum, stepNum, method, products, tip, isDone ->
                onSelectFarmer(farmerId)
                onSaveSchedule(
                    editingSchedule?.id,
                    farmerId,
                    farmerName,
                    cropName,
                    season,
                    dateIso,
                    dayNum,
                    stepNum,
                    method,
                    products,
                    tip,
                    isDone
                )
                showEditor = false
                editingSchedule = null
            },
            modifier = modifier
        )
        return
    }

    BackHandler { onBack() }

    val farmerSchedules = remember(schedules, activeFarmer?.id, selectedCropFilter) {
        val base = if (activeFarmer == null) emptyList()
        else schedules.filter { it.farmerId == activeFarmer.id }
        val filtered = if (selectedCropFilter == null) base
        else base.filter { it.cropName == selectedCropFilter }
        filtered.sortedWith(
            compareBy<CachedScheduleEntity> { it.scheduleDateIso }
                .thenBy { it.dayNumber }
                .thenBy { it.stepNumber }
        )
    }

    val context = LocalContext.current

    Box(modifier = modifier.fillMaxSize()) {
        Column(modifier = Modifier.fillMaxSize()) {
            Spacer(Modifier.height(4.dp))

            // Compact Top Bar
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(4.dp),
                modifier = Modifier.fillMaxWidth()
            ) {
                IconButton(
                    onClick = onBack,
                    modifier = Modifier
                        .size(36.dp)
                        .testTag("schedules_back_button")
                ) {
                    Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Back to Consulting options")
                }
                Text(
                    text = "Schedules (${farmerSchedules.size})",
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.Bold,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f)
                )
                if (activeFarmer != null) {
                    IconButton(
                        onClick = { onExportSchedulePdf(activeFarmer, farmerSchedules) },
                        modifier = Modifier
                            .size(36.dp)
                            .testTag("schedule_pdf_button")
                    ) {
                        Icon(
                            DurvaIcons.PictureAsPdf,
                            contentDescription = "Save Schedule PDF",
                            tint = Color(0xFF1D4ED8),
                            modifier = Modifier.size(20.dp)
                        )
                    }
                    IconButton(
                        onClick = { onShareSchedulePdf(activeFarmer, farmerSchedules) },
                        modifier = Modifier
                            .size(36.dp)
                            .testTag("schedule_share_button")
                    ) {
                        Icon(
                            Icons.Filled.Share,
                            contentDescription = "Share Schedule PDF",
                            tint = Color(0xFF15803D),
                            modifier = Modifier.size(20.dp)
                        )
                    }
                }
            }

        Spacer(Modifier.height(6.dp))

        // Searchable Farmer Selector Bar (full name visible without clipping) + Quick Add Farmer (+)
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            modifier = Modifier.fillMaxWidth()
        ) {
            Surface(
                shape = RoundedCornerShape(11.dp),
                color = MaterialTheme.colorScheme.surface,
                border = BorderStroke(1.dp, Color(0xFF1D4ED8).copy(alpha = 0.35f)),
                modifier = Modifier
                    .weight(1f)
                    .clickable(enabled = farmers.isNotEmpty()) { showFarmerSearchDialog = true }
                    .testTag("schedule_farmer_selector")
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 9.dp)
                ) {
                    Icon(
                        Icons.Filled.Search,
                        contentDescription = null,
                        tint = Color(0xFF1D4ED8),
                        modifier = Modifier.size(18.dp)
                    )
                    Spacer(Modifier.width(8.dp))
                    Text(
                        text = activeFarmer?.fullName ?: "Select Farmer",
                        fontSize = 14.sp,
                        lineHeight = 18.sp,
                        fontWeight = FontWeight.SemiBold,
                        color = MaterialTheme.colorScheme.onSurface,
                        maxLines = 2,
                        modifier = Modifier.weight(1f)
                    )
                }
            }
            Surface(
                shape = RoundedCornerShape(11.dp),
                color = Color(0xFF15803D),
                modifier = Modifier
                    .size(44.dp)
                    .clickable { onQuickAddFarmer() }
                    .testTag("schedule_quick_add_farmer")
            ) {
                Box(contentAlignment = Alignment.Center) {
                    Icon(DurvaIcons.PersonAdd, contentDescription = "Add New Farmer", tint = Color.White, modifier = Modifier.size(20.dp))
                }
            }
        }

        Spacer(Modifier.height(7.dp))

        if (activeFarmer == null) {
            Card(
                shape = RoundedCornerShape(14.dp),
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(
                    horizontalAlignment = Alignment.CenterHorizontally,
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(20.dp)
                ) {
                    Icon(
                        imageVector = DurvaIcons.EventNote,
                        contentDescription = null,
                        tint = Color(0xFF1D4ED8),
                        modifier = Modifier.size(40.dp)
                    )
                    Spacer(Modifier.height(6.dp))
                    Text("Select or Add Farmer first", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                    Spacer(Modifier.height(6.dp))
                    Button(onClick = onQuickAddFarmer) {
                        Icon(DurvaIcons.PersonAdd, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(Modifier.width(6.dp))
                        Text("Add New Farmer")
                    }
                }
            }
            return@Column
        }

        val farmerCrops = remember(activeFarmer.cropsJson) {
            ConsultingJsonCodec.decodeCrops(activeFarmer.cropsJson)
        }
        val hierarchyPlace = remember(
            activeFarmer.country,
            activeFarmer.state,
            activeFarmer.district,
            activeFarmer.taluka,
            activeFarmer.village,
            activeFarmer.pinCode
        ) {
            formatLocationHierarchy(
                country = activeFarmer.country,
                state = activeFarmer.state,
                district = activeFarmer.district,
                taluka = activeFarmer.taluka,
                village = activeFarmer.village,
                pinCode = activeFarmer.pinCode
            )
        }

        val matchedDealerRecord = remember(activeFarmer.dealerName, dealers) {
            val dName = activeFarmer.dealerName.trim()
            if (dName.isBlank()) null
            else dealers.firstOrNull { it.shopName.equals(dName, ignoreCase = true) }
        }
        val matchedCatalogDealer = remember(activeFarmer.dealerName) {
            val dName = activeFarmer.dealerName.trim()
            if (dName.isBlank()) null
            else AgriCatalog.dealers.firstOrNull { it.shopName.equals(dName, ignoreCase = true) }
        }
        val effectiveDealerOwner = activeFarmer.dealerOwner
            .ifBlank { matchedDealerRecord?.ownerName.orEmpty() }
            .ifBlank { matchedCatalogDealer?.ownerName.orEmpty() }
        val effectiveDealerPhone = activeFarmer.dealerPhone
            .ifBlank { matchedDealerRecord?.mobile.orEmpty() }
            .ifBlank { matchedCatalogDealer?.phone.orEmpty() }

        var cachedSchedulePhotoUris by remember(activeFarmer.id, farmerSchedules) {
            mutableStateOf<List<Uri>>(emptyList())
        }

        fun generateAndShareToFarmerWhatsApp(preferCached: Boolean) {
            if (isExportingImages) return
            val existing = cachedSchedulePhotoUris
            if (preferCached && existing.isNotEmpty()) {
                ScheduleImageGenerator.shareScheduleImagesToWhatsApp(
                    context = context,
                    uris = existing,
                    farmerName = activeFarmer.fullName,
                    farmerPhone = activeFarmer.mobileNumber
                )
                return
            }
            isExportingImages = true
            coroutineScope.launch {
                runCatching {
                    ScheduleImageGenerator.generateSchedulePngUris(
                        context = context,
                        farmer = activeFarmer,
                        schedules = farmerSchedules,
                        savedProducts = savedProducts,
                        dealerPhone = effectiveDealerPhone,
                        dealerOwner = effectiveDealerOwner
                    )
                }.onSuccess { uris ->
                    isExportingImages = false
                    cachedSchedulePhotoUris = uris
                    ScheduleImageGenerator.shareScheduleImagesToWhatsApp(
                        context = context,
                        uris = uris,
                        farmerName = activeFarmer.fullName,
                        farmerPhone = activeFarmer.mobileNumber
                    )
                }.onFailure {
                    isExportingImages = false
                    Toast.makeText(
                        context,
                        "फोटो तयार करताना त्रुटी आली",
                        Toast.LENGTH_SHORT
                    ).show()
                }
            }
        }

        // Compact Selected Farmer Header Card:
        // 1) Farmer Name + Farmer Mobile beside name
        // 2) Address below name
        // 3) 3 Action Icons below Address: Photo, Copy, Share
        // 4) Dealer Name + Clickable Dealer Mobile Number
        Surface(
            shape = RoundedCornerShape(14.dp),
            shadowElevation = 2.dp,
            modifier = Modifier.fillMaxWidth()
        ) {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .background(
                        Brush.horizontalGradient(
                            colors = listOf(Color(0xFF162552), Color(0xFF1E3A8A))
                        )
                    )
            ) {
                Column(modifier = Modifier.padding(horizontal = 11.dp, vertical = 9.dp)) {
                    // Row 1: Farmer Name + Farmer Mobile directly in front of name
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Text(
                            text = activeFarmer.fullName,
                            fontSize = 15.5.sp,
                            lineHeight = 19.sp,
                            fontWeight = FontWeight.Bold,
                            color = Color.White,
                            maxLines = 2,
                            modifier = Modifier.weight(1f)
                        )
                        if (activeFarmer.mobileNumber.isNotBlank()) {
                            Surface(
                                shape = RoundedCornerShape(8.dp),
                                color = Color.White.copy(alpha = 0.18f),
                                modifier = Modifier
                                    .clip(RoundedCornerShape(8.dp))
                                    .clickable {
                                        val dial = Intent(Intent.ACTION_DIAL, Uri.parse("tel:${activeFarmer.mobileNumber}"))
                                        runCatching { context.startActivity(dial) }
                                    }
                                    .testTag("schedule_farmer_phone_chip")
                            ) {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    modifier = Modifier.padding(horizontal = 7.dp, vertical = 4.dp)
                                ) {
                                    Icon(
                                        Icons.Filled.Phone,
                                        contentDescription = "Call Farmer",
                                        tint = Color(0xFFFDE68A),
                                        modifier = Modifier.size(12.dp)
                                    )
                                    Spacer(Modifier.width(3.dp))
                                    Text(
                                        text = activeFarmer.mobileNumber,
                                        fontSize = 11.sp,
                                        lineHeight = 13.sp,
                                        color = Color.White,
                                        fontWeight = FontWeight.Bold
                                    )
                                }
                            }
                        }
                    }

                    // Row 2: Address below Farmer Name
                    if (hierarchyPlace.isNotBlank()) {
                        Spacer(Modifier.height(4.dp))
                        Text(
                            text = "Address: $hierarchyPlace",
                            fontSize = 11.sp,
                            lineHeight = 14.sp,
                            color = Color(0xFFFDE68A),
                            fontWeight = FontWeight.SemiBold,
                            maxLines = 2
                        )
                    }

                    // Row 3: 3 Action Icons below Address (Photo, Copy, Share)
                    Spacer(Modifier.height(7.dp))
                    Row(
                        horizontalArrangement = Arrangement.spacedBy(7.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        // 1. Photo Icon
                        Surface(
                            shape = RoundedCornerShape(9.dp),
                            color = Color(0xFF15803D),
                            border = BorderStroke(1.dp, Color(0xFF86EFAC).copy(alpha = 0.55f)),
                            modifier = Modifier
                                .weight(1f)
                                .clip(RoundedCornerShape(9.dp))
                                .clickable(enabled = !isExportingImages) {
                                    generateAndShareToFarmerWhatsApp(preferCached = false)
                                }
                                .testTag("schedule_export_photo_button")
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.Center,
                                modifier = Modifier.padding(horizontal = 8.dp, vertical = 6.dp)
                            ) {
                                if (isExportingImages) {
                                    CircularProgressIndicator(
                                        color = Color.White,
                                        strokeWidth = 2.dp,
                                        modifier = Modifier.size(14.dp)
                                    )
                                    Spacer(Modifier.width(4.dp))
                                    Text(
                                        text = "Creating...",
                                        fontSize = 11.sp,
                                        fontWeight = FontWeight.Bold,
                                        color = Color.White,
                                        maxLines = 1
                                    )
                                } else {
                                    Icon(
                                        imageVector = DurvaIcons.ImageExport,
                                        contentDescription = "Photo",
                                        tint = Color.White,
                                        modifier = Modifier.size(15.dp)
                                    )
                                    Spacer(Modifier.width(4.dp))
                                    Text(
                                        text = "Photo",
                                        fontSize = 11.5.sp,
                                        fontWeight = FontWeight.Bold,
                                        color = Color.White
                                    )
                                }
                            }
                        }

                        // 2. Copy Icon (Copies schedule + opens Farmer WhatsApp chat)
                        Surface(
                            shape = RoundedCornerShape(9.dp),
                            color = Color.White.copy(alpha = 0.16f),
                            border = BorderStroke(1.dp, Color.White.copy(alpha = 0.25f)),
                            modifier = Modifier
                                .weight(1f)
                                .clip(RoundedCornerShape(9.dp))
                                .clickable {
                                    ScheduleImageGenerator.copyAndOpenWhatsAppForFarmer(
                                        context = context,
                                        farmer = activeFarmer,
                                        schedules = farmerSchedules,
                                        savedProducts = savedProducts,
                                        dealerPhone = effectiveDealerPhone,
                                        dealerOwner = effectiveDealerOwner
                                    )
                                }
                                .testTag("schedule_copy_whatsapp_button")
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.Center,
                                modifier = Modifier.padding(horizontal = 8.dp, vertical = 6.dp)
                            ) {
                                Icon(
                                    imageVector = DurvaIcons.ContentCopy,
                                    contentDescription = "Copy",
                                    tint = Color(0xFFFDE68A),
                                    modifier = Modifier.size(15.dp)
                                )
                                Spacer(Modifier.width(4.dp))
                                Text(
                                    text = "Copy",
                                    fontSize = 11.5.sp,
                                    fontWeight = FontWeight.Bold,
                                    color = Color.White
                                )
                            }
                        }

                        // 3. Share Icon (Shares generated Schedule photo directly to Farmer WhatsApp)
                        Surface(
                            shape = RoundedCornerShape(9.dp),
                            color = Color(0xFF0284C7),
                            border = BorderStroke(1.dp, Color(0xFFBAE6FD).copy(alpha = 0.45f)),
                            modifier = Modifier
                                .weight(1f)
                                .clip(RoundedCornerShape(9.dp))
                                .clickable(enabled = !isExportingImages) {
                                    generateAndShareToFarmerWhatsApp(preferCached = true)
                                }
                                .testTag("schedule_share_whatsapp_button")
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.Center,
                                modifier = Modifier.padding(horizontal = 8.dp, vertical = 6.dp)
                            ) {
                                Icon(
                                    imageVector = Icons.Filled.Share,
                                    contentDescription = "Share",
                                    tint = Color.White,
                                    modifier = Modifier.size(15.dp)
                                )
                                Spacer(Modifier.width(4.dp))
                                Text(
                                    text = "Share",
                                    fontSize = 11.5.sp,
                                    fontWeight = FontWeight.Bold,
                                    color = Color.White
                                )
                            }
                        }
                    }

                    // Row 4: Dealer Name + Clickable Dealer Mobile Number (direct call)
                    if (activeFarmer.dealerName.isNotBlank() || effectiveDealerPhone.isNotBlank()) {
                        Spacer(Modifier.height(6.dp))
                        Surface(
                            shape = RoundedCornerShape(8.dp),
                            color = Color.White.copy(alpha = 0.14f),
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(8.dp))
                                .then(
                                    if (effectiveDealerPhone.isNotBlank()) {
                                        Modifier.clickable {
                                            val dial = Intent(Intent.ACTION_DIAL, Uri.parse("tel:$effectiveDealerPhone"))
                                            runCatching { context.startActivity(dial) }
                                        }
                                    } else {
                                        Modifier
                                    }
                                )
                                .testTag("schedule_dealer_contact_chip")
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(5.dp),
                                modifier = Modifier.padding(horizontal = 8.dp, vertical = 5.dp)
                            ) {
                                Icon(
                                    DurvaIcons.Storefront,
                                    contentDescription = null,
                                    tint = Color(0xFF93C5FD),
                                    modifier = Modifier.size(13.dp)
                                )
                                Text(
                                    text = "Dealer: ${activeFarmer.dealerName.ifBlank { "Assigned" }}",
                                    fontSize = 10.5.sp,
                                    lineHeight = 13.sp,
                                    color = Color(0xFFE2E8F0),
                                    fontWeight = FontWeight.Bold,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                    modifier = Modifier.weight(1f)
                                )
                                if (effectiveDealerPhone.isNotBlank()) {
                                    Icon(
                                        Icons.Filled.Phone,
                                        contentDescription = "Call Dealer",
                                        tint = Color(0xFFFDE68A),
                                        modifier = Modifier.size(12.dp)
                                    )
                                    Text(
                                        text = effectiveDealerPhone,
                                        fontSize = 10.5.sp,
                                        lineHeight = 13.sp,
                                        color = Color(0xFFFDE68A),
                                        fontWeight = FontWeight.Bold
                                    )
                                }
                            }
                        }
                    }

                    if (farmerCrops.isNotEmpty()) {
                        Spacer(Modifier.height(6.dp))
                        LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                            item {
                                FilterChip(
                                    selected = selectedCropFilter == null,
                                    onClick = { selectedCropFilter = null },
                                    colors = FilterChipDefaults.filterChipColors(
                                        selectedContainerColor = Color(0xFFFDE68A),
                                        selectedLabelColor = Color(0xFF0F172A),
                                        containerColor = Color.White.copy(alpha = 0.14f),
                                        labelColor = Color.White
                                    ),
                                    border = null,
                                    label = { Text("All Crops", fontSize = 11.sp, fontWeight = FontWeight.SemiBold) },
                                    modifier = Modifier.height(28.dp)
                                )
                            }
                            items(farmerCrops) { crop ->
                                val shortCrop = AgriCatalog.stripEmoji(crop.cropName).substringBefore("-").trim()
                                val label = buildString {
                                    append(shortCrop)
                                    if (crop.variety.isNotBlank()) append(" (${crop.variety})")
                                    if (crop.areaAcres.isNotBlank()) append(" • ${crop.areaAcres}A")
                                }
                                FilterChip(
                                    selected = selectedCropFilter == crop.cropName,
                                    onClick = {
                                        selectedCropFilter = if (selectedCropFilter == crop.cropName) null else crop.cropName
                                    },
                                    colors = FilterChipDefaults.filterChipColors(
                                        selectedContainerColor = Color(0xFFFDE68A),
                                        selectedLabelColor = Color(0xFF0F172A),
                                        containerColor = Color.White.copy(alpha = 0.14f),
                                        labelColor = Color.White
                                    ),
                                    border = null,
                                    label = { Text(label, fontSize = 11.sp, fontWeight = FontWeight.SemiBold) },
                                    modifier = Modifier.height(28.dp)
                                )
                            }
                        }
                    }
                }
            }
        }

        Spacer(Modifier.height(8.dp))

        // Timeline Schedule List with Automatic Gap Day Connector + Direct Dosage Edit
        if (farmerSchedules.isEmpty()) {
            Card(
                shape = RoundedCornerShape(14.dp),
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(
                    horizontalAlignment = Alignment.CenterHorizontally,
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(20.dp)
                ) {
                    Icon(DurvaIcons.EventNote, contentDescription = null, tint = Color(0xFF1D4ED8), modifier = Modifier.size(38.dp))
                    Spacer(Modifier.height(6.dp))
                    Text("या शेतकऱ्याचे शेड्युल अद्याप बनवलेले नाही", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
                    Spacer(Modifier.height(4.dp))
                    Text("फवारणी / ड्रीप / डोस जोडण्यासाठी उजव्या बाजूचे + Add Schedule बटण दाबा.", fontSize = 12.5.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
            }
        } else {
            LazyColumn(
                contentPadding = PaddingValues(bottom = 96.dp),
                verticalArrangement = Arrangement.spacedBy(7.dp),
                modifier = Modifier.fillMaxSize()
            ) {
                itemsIndexed(farmerSchedules, key = { _, item -> item.id }) { idx, schedule ->
                    if (idx > 0) {
                        val prev = farmerSchedules[idx - 1]
                        val gapDays = daysBetweenIso(prev.scheduleDateIso, schedule.scheduleDateIso)
                        if (gapDays > 0L) {
                            GapDayConnectorPill(
                                prevDateIso = prev.scheduleDateIso,
                                currDateIso = schedule.scheduleDateIso,
                                gapDays = gapDays
                            )
                        }
                    }

                    ScheduleTimelineCard(
                        displayIndex = idx + 1,
                        schedule = schedule,
                        savedProducts = savedProducts,
                        onToggleDone = { onToggleScheduleDone(schedule.id, !schedule.isDone) },
                        onEditDosageClick = { productIndex ->
                            quickDosageTarget = schedule to productIndex
                        },
                        onEdit = {
                            editingSchedule = schedule
                            showEditor = true
                        },
                        onDelete = { deleteConfirmTarget = schedule }
                    )
                }
            }
        }
        }

        // Right-side bottom floating Add Schedule button
        if (activeFarmer != null) {
            ExtendedFloatingActionButton(
                onClick = {
                    editingSchedule = null
                    showEditor = true
                },
                icon = { Icon(Icons.Filled.Add, contentDescription = "Add Schedule") },
                text = { Text("Add Schedule", fontWeight = FontWeight.Bold) },
                containerColor = Color(0xFF1D4ED8),
                contentColor = Color.White,
                modifier = Modifier
                    .align(Alignment.BottomEnd)
                    .padding(end = 4.dp, bottom = 10.dp)
                    .testTag("add_schedule_button")
            )
        }
    }

    // Direct Dosage Quick Edit Dialog (auto-binds product's default unit such as ml/ltr or kg/acre)
    quickDosageTarget?.let { (targetSchedule, productIndex) ->
        val products = remember(targetSchedule.id, targetSchedule.productsJson) {
            ConsultingJsonCodec.decodeProducts(targetSchedule.productsJson)
        }
        val targetProduct = products.getOrNull(productIndex)
        if (targetProduct != null) {
            QuickDosageEditDialog(
                product = targetProduct,
                savedProducts = savedProducts,
                onDismiss = { quickDosageTarget = null },
                onSaveDosage = { newDosage, newUnit ->
                    val updatedList = products.mapIndexed { i, item ->
                        if (i == productIndex) {
                            item.copy(
                                dosage = newDosage.trim().ifBlank { item.dosage },
                                unit = newUnit.trim().ifBlank {
                                    resolveProductDefaultUnit(item.productName, item.unit, savedProducts)
                                }
                            )
                        } else {
                            item
                        }
                    }
                    onSaveSchedule(
                        targetSchedule.id,
                        targetSchedule.farmerId,
                        targetSchedule.farmerName,
                        targetSchedule.cropName,
                        targetSchedule.season,
                        targetSchedule.scheduleDateIso,
                        targetSchedule.dayNumber,
                        targetSchedule.stepNumber,
                        targetSchedule.method,
                        updatedList,
                        targetSchedule.advisoryTip,
                        targetSchedule.isDone
                    )
                    quickDosageTarget = null
                }
            )
        }
    }

    if (showFarmerSearchDialog) {
        FarmerSearchPickerDialog(
            farmers = farmers,
            onDismiss = { showFarmerSearchDialog = false },
            onSelect = { chosen ->
                onSelectFarmer(chosen.id)
                showFarmerSearchDialog = false
            }
        )
    }

    deleteConfirmTarget?.let { target ->
        AlertDialog(
            onDismissRequest = { deleteConfirmTarget = null },
            title = { Text("शेड्युल स्टेप काढायची का?") },
            text = { Text("${formatIsoToDisplayWithMarathiWeekday(target.scheduleDateIso)} (${target.method}) ही स्टेप सॉफ्ट-डिलीट केली जाईल.") },
            confirmButton = {
                TextButton(
                    onClick = {
                        onDeleteSchedule(target.id)
                        deleteConfirmTarget = null
                    }
                ) {
                    Text("काढा", color = MaterialTheme.colorScheme.error)
                }
            },
            dismissButton = {
                TextButton(onClick = { deleteConfirmTarget = null }) {
                    Text("रद्द करा")
                }
            }
        )
    }
}

@Composable
private fun QuickDosageEditDialog(
    product: ScheduleProductItem,
    savedProducts: List<AgroProductCatalogItem>,
    onDismiss: () -> Unit,
    onSaveDosage: (newDosage: String, newUnit: String) -> Unit
) {
    val resolvedDefaultUnit = remember(product.productName, product.unit, savedProducts) {
        resolveProductDefaultUnit(product.productName, product.unit, savedProducts)
    }
    var dosageText by remember(product) { mutableStateOf(product.dosage) }
    var unitText by remember(product) { mutableStateOf(resolvedDefaultUnit) }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = {
            Column {
                Text(
                    text = product.productName,
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.Bold
                )
                val meta = listOf(product.company, product.moa).filter { it.isNotBlank() }.joinToString(" • ")
                if (meta.isNotBlank()) {
                    Text(
                        text = meta,
                        fontSize = 11.5.sp,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }
        },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text(
                    text = "प्रमाण बदला (Unit ऑटोमॅटिक राहील):",
                    fontSize = 12.sp,
                    fontWeight = FontWeight.SemiBold,
                    color = Color(0xFF1E3A8A)
                )
                Row(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    CompactFormField(
                        value = dosageText,
                        onValueChange = { raw ->
                            dosageText = raw.take(20)
                            if (unitText.isBlank()) {
                                unitText = resolvedDefaultUnit
                            }
                        },
                        label = "Dosage (उदा. 2 / 3)",
                        modifier = Modifier
                            .weight(1f)
                            .testTag("quick_dosage_input")
                    )
                    SearchableSelectTextField(
                        label = "Unit",
                        value = unitText.ifBlank { resolvedDefaultUnit },
                        options = AgriCatalog.doseUnits,
                        onValueSelected = { unitText = it },
                        onManualChange = { unitText = it.take(20) },
                        modifier = Modifier
                            .weight(1f)
                            .testTag("quick_unit_select")
                    )
                }
            }
        },
        confirmButton = {
            Button(
                onClick = {
                    onSaveDosage(
                        dosageText.trim().ifBlank { product.dosage },
                        unitText.trim().ifBlank { resolvedDefaultUnit }
                    )
                },
                colors = ButtonDefaults.buttonColors(containerColor = Color(0xFF1D4ED8)),
                modifier = Modifier.testTag("quick_dosage_save_button")
            ) {
                Text("Save")
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text("Cancel")
            }
        }
    )
}

@Composable
private fun GapDayConnectorPill(
    prevDateIso: String,
    currDateIso: String,
    gapDays: Long
) {
    val startShort = prevDateIso.split("-").let { if (it.size == 3) "${it[2]}/${it[1]}" else prevDateIso }
    val endShort = currDateIso.split("-").let { if (it.size == 3) "${it[2]}/${it[1]}" else currDateIso }
    Box(
        contentAlignment = Alignment.Center,
        modifier = Modifier
            .fillMaxWidth()
            .padding(vertical = 1.dp)
    ) {
        Surface(
            shape = RoundedCornerShape(16.dp),
            color = Color(0xFFFEF3C7),
            border = BorderStroke(1.dp, Color(0xFFF59E0B).copy(alpha = 0.45f))
        ) {
            Text(
                text = "गॅप दिवस $startShort ते $endShort ($gapDays दिवस गॅप)",
                fontSize = 11.sp,
                color = Color(0xFF92400E),
                fontWeight = FontWeight.Bold,
                modifier = Modifier.padding(horizontal = 10.dp, vertical = 3.dp)
            )
        }
    }
}

@Composable
private fun ScheduleTimelineCard(
    displayIndex: Int,
    schedule: CachedScheduleEntity,
    savedProducts: List<AgroProductCatalogItem>,
    onToggleDone: () -> Unit,
    onEditDosageClick: (productIndex: Int) -> Unit,
    onEdit: () -> Unit,
    onDelete: () -> Unit
) {
    val products = remember(schedule.productsJson) {
        ConsultingJsonCodec.decodeProducts(schedule.productsJson)
    }
    val dateWithDay = remember(schedule.scheduleDateIso) {
        formatIsoToDisplayWithMarathiWeekday(schedule.scheduleDateIso)
    }
    val cardBg by animateColorAsState(
        targetValue = if (schedule.isDone) Color(0xFFF0FDF4) else MaterialTheme.colorScheme.surface,
        animationSpec = tween(220),
        label = "sched_card_bg"
    )
    val accentColor = if (schedule.isDone) Color(0xFF16A34A) else Color(0xFF1D4ED8)

    Card(
        shape = RoundedCornerShape(14.dp),
        colors = CardDefaults.cardColors(containerColor = cardBg),
        border = BorderStroke(
            width = 1.dp,
            color = if (schedule.isDone) Color(0xFF16A34A).copy(alpha = 0.45f)
            else MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.65f)
        ),
        elevation = CardDefaults.cardElevation(defaultElevation = 1.5.dp),
        modifier = Modifier
            .fillMaxWidth()
            .testTag("schedule_card_${schedule.id}")
    ) {
        Column(modifier = Modifier.padding(horizontal = 10.dp, vertical = 9.dp)) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier.fillMaxWidth()
            ) {
                Box(
                    contentAlignment = Alignment.Center,
                    modifier = Modifier
                        .size(26.dp)
                        .clip(CircleShape)
                        .background(accentColor)
                ) {
                    Text(
                        text = "$displayIndex",
                        color = Color.White,
                        fontSize = 12.sp,
                        fontWeight = FontWeight.Bold
                    )
                }
                Spacer(Modifier.width(7.dp))
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = dateWithDay,
                        fontSize = 13.5.sp,
                        lineHeight = 16.sp,
                        fontWeight = FontWeight.Bold,
                        color = MaterialTheme.colorScheme.onSurface
                    )
                    Text(
                        text = "Day ${schedule.dayNumber} • ${schedule.method}",
                        fontSize = 11.5.sp,
                        lineHeight = 14.sp,
                        color = accentColor,
                        fontWeight = FontWeight.SemiBold,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
                Surface(
                    shape = RoundedCornerShape(16.dp),
                    color = if (schedule.isDone) Color(0xFF16A34A) else Color(0xFFE2E8F0),
                    modifier = Modifier
                        .clickable(onClick = onToggleDone)
                        .testTag("schedule_done_toggle_${schedule.id}")
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        modifier = Modifier.padding(horizontal = 7.dp, vertical = 4.dp)
                    ) {
                        Icon(
                            imageVector = if (schedule.isDone) Icons.Filled.CheckCircle else DurvaIcons.RadioButtonUnchecked,
                            contentDescription = "Toggle Done",
                            tint = if (schedule.isDone) Color.White else Color(0xFF334155),
                            modifier = Modifier.size(13.dp)
                        )
                        Spacer(Modifier.width(3.dp))
                        Text(
                            text = if (schedule.isDone) "DONE" else "PENDING",
                            fontSize = 10.5.sp,
                            fontWeight = FontWeight.Bold,
                            color = if (schedule.isDone) Color.White else Color(0xFF334155)
                        )
                    }
                }
                IconButton(onClick = onEdit, modifier = Modifier.size(30.dp)) {
                    Icon(Icons.Filled.Edit, contentDescription = "Edit Schedule", modifier = Modifier.size(16.dp))
                }
                IconButton(onClick = onDelete, modifier = Modifier.size(30.dp)) {
                    Icon(
                        DurvaIcons.DeleteOutline,
                        contentDescription = "Delete Schedule",
                        tint = MaterialTheme.colorScheme.error,
                        modifier = Modifier.size(16.dp)
                    )
                }
            }

            if (products.isNotEmpty()) {
                Spacer(Modifier.height(6.dp))
                HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.45f))
                Spacer(Modifier.height(4.dp))
                products.forEachIndexed { pIdx, product ->
                    val resolvedUnit = resolveProductDefaultUnit(product.productName, product.unit, savedProducts)
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(vertical = 3.dp)
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = product.productName,
                                fontSize = 13.5.sp,
                                lineHeight = 16.sp,
                                fontWeight = FontWeight.SemiBold,
                                color = MaterialTheme.colorScheme.onSurface
                            )
                            val sub = listOf(product.company, product.moa)
                                .filter { it.isNotBlank() }
                                .joinToString(" • ")
                            if (sub.isNotBlank()) {
                                Text(
                                    text = sub,
                                    fontSize = 11.sp,
                                    lineHeight = 13.sp,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                        }
                        // Clickable direct-dosage badge
                        Surface(
                            shape = RoundedCornerShape(8.dp),
                            color = Color(0xFFDBEAFE),
                            border = BorderStroke(1.dp, Color(0xFF1D4ED8).copy(alpha = 0.25f)),
                            modifier = Modifier
                                .clip(RoundedCornerShape(8.dp))
                                .clickable { onEditDosageClick(pIdx) }
                                .testTag("edit_dosage_${schedule.id}_$pIdx")
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(4.dp),
                                modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
                            ) {
                                Text(
                                    text = "${product.dosage} $resolvedUnit".trim(),
                                    fontSize = 12.sp,
                                    fontWeight = FontWeight.Bold,
                                    color = Color(0xFF1E3A8A)
                                )
                                Icon(
                                    imageVector = Icons.Filled.Edit,
                                    contentDescription = "Edit dosage",
                                    tint = Color(0xFF1D4ED8),
                                    modifier = Modifier.size(12.dp)
                                )
                            }
                        }
                    }
                    if (pIdx < products.lastIndex) {
                        HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.25f))
                    }
                }
            }

            if (schedule.advisoryTip.isNotBlank()) {
                Spacer(Modifier.height(6.dp))
                Surface(
                    shape = RoundedCornerShape(8.dp),
                    color = Color(0xFFFFFBEB),
                    border = BorderStroke(1.dp, Color(0xFFF59E0B).copy(alpha = 0.4f)),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Row(
                        verticalAlignment = Alignment.Top,
                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 6.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Filled.Info,
                            contentDescription = null,
                            tint = Color(0xFFD97706),
                            modifier = Modifier.size(15.dp)
                        )
                        Spacer(Modifier.width(5.dp))
                        Text(
                            text = "सल्ला / टीप: ${schedule.advisoryTip}",
                            fontSize = 12.sp,
                            lineHeight = 15.sp,
                            color = Color(0xFF78350F),
                            fontWeight = FontWeight.Medium
                        )
                    }
                }
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun ScheduleEditorScreen(
    farmers: List<CachedFarmerEntity>,
    allSchedules: List<CachedScheduleEntity>,
    savedProducts: List<AgroProductCatalogItem>,
    initialFarmer: CachedFarmerEntity,
    initialSchedule: CachedScheduleEntity?,
    initialCropFilter: String?,
    nextStepNumber: Long,
    onBack: () -> Unit,
    onSave: (
        farmerId: String,
        farmerName: String,
        cropName: String,
        season: String,
        scheduleDateIso: String,
        dayNumber: Long,
        stepNumber: Long,
        method: String,
        products: List<ScheduleProductItem>,
        advisoryTip: String,
        isDone: Boolean
    ) -> Unit,
    modifier: Modifier = Modifier
) {
    val schedKey = initialSchedule?.id ?: "__new_${initialFarmer.id}"
    var selectedFarmer by remember(schedKey) { mutableStateOf(initialFarmer) }
    val farmerCrops = remember(selectedFarmer.cropsJson) {
        ConsultingJsonCodec.decodeCrops(selectedFarmer.cropsJson)
    }

    fun latestScheduleFor(farmerId: String, crop: String?): CachedScheduleEntity? {
        val matching = allSchedules.filter { s ->
            s.farmerId == farmerId && (crop.isNullOrBlank() || s.cropName == crop)
        }
        return matching.maxWithOrNull(
            compareBy<CachedScheduleEntity> { it.dayNumber }
                .thenBy { it.scheduleDateIso }
                .thenBy { it.stepNumber }
        )
    }

    fun nextScheduleDefaults(targetFarmer: CachedFarmerEntity, targetCrop: String): Pair<String, Long> {
        val latest = latestScheduleFor(targetFarmer.id, targetCrop)
            ?: latestScheduleFor(targetFarmer.id, null)
        if (latest != null) {
            val nextDay = (latest.dayNumber + 1L).coerceIn(-365L, 2000L)
            val nextDate = addDaysToIso(latest.scheduleDateIso, 1L)
            return nextDate to nextDay
        }
        val crops = ConsultingJsonCodec.decodeCrops(targetFarmer.cropsJson)
        val pruningIso = crops.firstOrNull { it.cropName == targetCrop }?.pruningDateIso
            ?: crops.firstOrNull()?.pruningDateIso
            ?: todayIsoDate()
        val today = todayIsoDate()
        return today to daysBetweenIso(pruningIso, today).coerceAtLeast(1L)
    }

    val initialCropName = remember(schedKey, initialCropFilter) {
        initialSchedule?.cropName
            ?: initialCropFilter?.takeIf { it.isNotBlank() }
            ?: latestScheduleFor(initialFarmer.id, null)?.cropName
            ?: farmerCrops.firstOrNull()?.cropName
            ?: AgriCatalog.crops.first()
    }
    val initialNextPoint = remember(schedKey, initialCropName) {
        if (initialSchedule != null) {
            initialSchedule.scheduleDateIso to initialSchedule.dayNumber
        } else {
            nextScheduleDefaults(initialFarmer, initialCropName)
        }
    }

    var cropName by remember(schedKey) { mutableStateOf(initialCropName) }
    var season by remember(schedKey) {
        mutableStateOf(
            initialSchedule?.season
                ?: latestScheduleFor(initialFarmer.id, initialCropName)?.season?.takeIf { it.isNotBlank() }
                ?: farmerCrops.firstOrNull { it.cropName == initialCropName }?.season
                ?: AgriCatalog.seasonsForCrop(initialCropName).firstOrNull().orEmpty()
        )
    }
    var scheduleDateIso by remember(schedKey) { mutableStateOf(initialNextPoint.first) }
    val pruningBaseIso = remember(farmerCrops, cropName) {
        farmerCrops.firstOrNull { it.cropName == cropName }?.pruningDateIso ?: todayIsoDate()
    }
    var dayNumberText by remember(schedKey) {
        mutableStateOf(initialNextPoint.second.toString())
    }
    var method by remember(schedKey) {
        mutableStateOf(initialSchedule?.method ?: AgriCatalog.scheduleMethods.first())
    }
    var advisoryTip by remember(schedKey) { mutableStateOf(initialSchedule?.advisoryTip ?: "") }
    val selectedProducts = remember(schedKey) {
        mutableStateListOf<ScheduleProductItem>().apply {
            addAll(ConsultingJsonCodec.decodeProducts(initialSchedule?.productsJson))
        }
    }
    var showDatePicker by remember { mutableStateOf(false) }
    var showProductPicker by remember { mutableStateOf(false) }

    Column(modifier = modifier.fillMaxSize()) {
        // Compact Top Bar matching Farmer/Dealer/Consultant editor style
        Surface(
            color = MaterialTheme.colorScheme.surface,
            shadowElevation = 2.dp,
            shape = RoundedCornerShape(12.dp),
            modifier = Modifier.fillMaxWidth()
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(2.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 4.dp, vertical = 4.dp)
            ) {
                IconButton(onClick = onBack, modifier = Modifier.size(34.dp)) {
                    Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Back", modifier = Modifier.size(20.dp))
                }
                Text(
                    text = if (initialSchedule == null) "नवीन शेड्युल स्टेप" else "शेड्युल बदला",
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.Bold,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f)
                )
                TextButton(
                    onClick = onBack,
                    contentPadding = PaddingValues(horizontal = 6.dp, vertical = 2.dp),
                    modifier = Modifier.height(32.dp)
                ) {
                    Text("Cancel", fontSize = 12.sp, color = MaterialTheme.colorScheme.error)
                }
                Button(
                    onClick = {
                        val cleanedProducts = selectedProducts.map { prod ->
                            prod.copy(
                                unit = resolveProductDefaultUnit(prod.productName, prod.unit, savedProducts)
                            )
                        }
                        onSave(
                            selectedFarmer.id,
                            selectedFarmer.fullName,
                            cropName,
                            season,
                            scheduleDateIso,
                            dayNumberText.toLongOrNull() ?: 1L,
                            initialSchedule?.stepNumber ?: nextStepNumber,
                            method,
                            cleanedProducts,
                            advisoryTip.trim(),
                            initialSchedule?.isDone ?: false
                        )
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = Color(0xFF1D4ED8)),
                    shape = RoundedCornerShape(9.dp),
                    contentPadding = PaddingValues(horizontal = 12.dp, vertical = 2.dp),
                    modifier = Modifier
                        .height(32.dp)
                        .testTag("save_schedule_button")
                ) {
                    Text("Save", fontSize = 12.5.sp, fontWeight = FontWeight.Bold)
                }
            }
        }

        Column(
            verticalArrangement = Arrangement.spacedBy(7.dp),
            modifier = Modifier
                .weight(1f)
                .verticalScroll(rememberScrollState())
                .padding(top = 6.dp, bottom = 14.dp)
        ) {
            // Compact Primary Info Card
            Card(
                shape = RoundedCornerShape(12.dp),
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.55f)),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(
                    verticalArrangement = Arrangement.spacedBy(6.dp),
                    modifier = Modifier.padding(8.dp)
                ) {
                    Text(
                        text = "PRIMARY INFO",
                        style = MaterialTheme.typography.labelMedium,
                        fontWeight = FontWeight.Bold,
                        color = Color(0xFF1D4ED8)
                    )

                    SearchableSelectTextField(
                        label = "Farmer",
                        value = selectedFarmer.fullName,
                        options = farmers.map { it.fullName },
                        onValueSelected = { chosenName ->
                            farmers.firstOrNull { it.fullName == chosenName }?.let { f ->
                                selectedFarmer = f
                                val fCrops = ConsultingJsonCodec.decodeCrops(f.cropsJson)
                                val latestForFarmer = latestScheduleFor(f.id, null)
                                val targetCrop = latestForFarmer?.cropName
                                    ?: fCrops.firstOrNull()?.cropName
                                    ?: cropName
                                cropName = targetCrop
                                season = latestForFarmer?.season?.takeIf { it.isNotBlank() }
                                    ?: fCrops.firstOrNull { it.cropName == targetCrop }?.season
                                    ?: AgriCatalog.seasonsForCrop(targetCrop).firstOrNull().orEmpty()
                                if (initialSchedule == null) {
                                    val (nextDate, nextDay) = nextScheduleDefaults(f, targetCrop)
                                    scheduleDateIso = nextDate
                                    dayNumberText = nextDay.toString()
                                }
                            }
                        },
                        onManualChange = {},
                        modifier = Modifier.fillMaxWidth()
                    )

                    val cropOptions = remember(farmerCrops) {
                        (farmerCrops.map { it.cropName } + AgriCatalog.crops).distinct()
                    }
                    Row(horizontalArrangement = Arrangement.spacedBy(6.dp), modifier = Modifier.fillMaxWidth()) {
                        SearchableSelectTextField(
                            label = "Crops",
                            value = cropName,
                            options = cropOptions,
                            onValueSelected = { chosenCrop ->
                                cropName = chosenCrop
                                val matched = farmerCrops.firstOrNull { it.cropName == chosenCrop }
                                season = latestScheduleFor(selectedFarmer.id, chosenCrop)?.season?.takeIf { it.isNotBlank() }
                                    ?: matched?.season
                                    ?: AgriCatalog.seasonsForCrop(chosenCrop).firstOrNull().orEmpty()
                                if (initialSchedule == null) {
                                    val (nextDate, nextDay) = nextScheduleDefaults(selectedFarmer, chosenCrop)
                                    scheduleDateIso = nextDate
                                    dayNumberText = nextDay.toString()
                                }
                            },
                            onManualChange = { cropName = it },
                            modifier = Modifier.weight(1.25f)
                        )
                        SearchableSelectTextField(
                            label = "हंगाम (Season)",
                            value = season,
                            options = AgriCatalog.seasonsForCrop(cropName),
                            onValueSelected = { season = it },
                            onManualChange = { season = it },
                            modifier = Modifier.weight(1f)
                        )
                    }

                    Row(horizontalArrangement = Arrangement.spacedBy(6.dp), modifier = Modifier.fillMaxWidth()) {
                        CompactFormField(
                            value = formatIsoToDisplayWithMarathiWeekday(scheduleDateIso),
                            onValueChange = {},
                            label = "Schedule Date",
                            readOnly = true,
                            onClickWhenReadOnly = { showDatePicker = true },
                            trailingIcon = {
                                Icon(
                                    DurvaIcons.CalendarMonth,
                                    contentDescription = "Pick Date",
                                    tint = Color(0xFF1D4ED8),
                                    modifier = Modifier.size(17.dp)
                                )
                            },
                            modifier = Modifier.weight(1.55f)
                        )
                        CompactFormField(
                            value = dayNumberText,
                            onValueChange = { raw -> dayNumberText = raw.filter { it.isDigit() || it == '-' }.take(4) },
                            label = "DAY",
                            keyboardType = KeyboardType.Number,
                            modifier = Modifier.weight(0.55f)
                        )
                    }

                    SearchableSelectTextField(
                        label = "पद्धत (METHOD)",
                        value = method,
                        options = AgriCatalog.scheduleMethods,
                        onValueSelected = { method = it },
                        onManualChange = { method = it },
                        modifier = Modifier.fillMaxWidth()
                    )
                }
            }

            // Compact Products Selector Card with Direct Inline Dosage + Auto Unit
            Card(
                shape = RoundedCornerShape(12.dp),
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                border = BorderStroke(1.dp, Color(0xFF1D4ED8).copy(alpha = 0.3f)),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(
                    verticalArrangement = Arrangement.spacedBy(6.dp),
                    modifier = Modifier.padding(8.dp)
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Text(
                            text = "PRODUCTS & DOSAGE (${selectedProducts.size})",
                            style = MaterialTheme.typography.labelMedium,
                            fontWeight = FontWeight.Bold,
                            color = Color(0xFF1D4ED8),
                            modifier = Modifier.weight(1f)
                        )
                        Button(
                            onClick = { showProductPicker = true },
                            colors = ButtonDefaults.buttonColors(containerColor = Color(0xFF1D4ED8)),
                            shape = RoundedCornerShape(10.dp),
                            contentPadding = PaddingValues(horizontal = 10.dp, vertical = 4.dp),
                            modifier = Modifier
                                .height(30.dp)
                                .testTag("select_products_button")
                        ) {
                            Icon(Icons.Filled.Add, contentDescription = null, modifier = Modifier.size(15.dp))
                            Spacer(Modifier.width(3.dp))
                            Text("निवडा", fontSize = 11.5.sp, fontWeight = FontWeight.Bold)
                        }
                    }

                    if (selectedProducts.isEmpty()) {
                        Text(
                            text = "औषधे / खते जोडण्यासाठी + निवडा वर टॅप करा.",
                            fontSize = 12.sp,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    } else {
                        selectedProducts.forEachIndexed { idx, prod ->
                            val resolvedUnit = resolveProductDefaultUnit(prod.productName, prod.unit, savedProducts)
                            Surface(
                                shape = RoundedCornerShape(10.dp),
                                color = Color(0xFFF8FAFC),
                                border = BorderStroke(1.dp, Color(0xFF1D4ED8).copy(alpha = 0.22f)),
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Column(
                                    verticalArrangement = Arrangement.spacedBy(5.dp),
                                    modifier = Modifier.padding(7.dp)
                                ) {
                                    Row(verticalAlignment = Alignment.CenterVertically) {
                                        Column(modifier = Modifier.weight(1f)) {
                                            Text(
                                                text = prod.productName,
                                                fontSize = 13.5.sp,
                                                fontWeight = FontWeight.Bold
                                            )
                                            val metaSub = listOf(prod.company, prod.moa).filter { it.isNotBlank() }.joinToString(" • ")
                                            if (metaSub.isNotBlank()) {
                                                Text(
                                                    text = metaSub,
                                                    fontSize = 11.sp,
                                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                                    maxLines = 1,
                                                    overflow = TextOverflow.Ellipsis
                                                )
                                            }
                                        }
                                        IconButton(
                                            onClick = { selectedProducts.removeAt(idx) },
                                            modifier = Modifier.size(26.dp)
                                        ) {
                                            Icon(
                                                Icons.Filled.Close,
                                                contentDescription = "Remove product",
                                                tint = MaterialTheme.colorScheme.error,
                                                modifier = Modifier.size(16.dp)
                                            )
                                        }
                                    }
                                    Row(horizontalArrangement = Arrangement.spacedBy(6.dp), modifier = Modifier.fillMaxWidth()) {
                                        CompactFormField(
                                            value = prod.dosage,
                                            onValueChange = { raw ->
                                                selectedProducts[idx] = prod.copy(
                                                    dosage = raw.take(20),
                                                    unit = resolvedUnit
                                                )
                                            },
                                            label = "Dosage (उदा. 2 / 3)",
                                            modifier = Modifier
                                                .weight(1f)
                                                .testTag("editor_product_dosage_$idx")
                                        )
                                        SearchableSelectTextField(
                                            label = "Unit",
                                            value = resolvedUnit,
                                            options = AgriCatalog.doseUnits,
                                            onValueSelected = { selectedProducts[idx] = prod.copy(unit = it) },
                                            onManualChange = { selectedProducts[idx] = prod.copy(unit = it.take(20)) },
                                            modifier = Modifier
                                                .weight(0.95f)
                                                .testTag("editor_product_unit_$idx")
                                        )
                                    }
                                }
                            }
                        }
                    }
                }
            }

            // Compact Advisory / Tip Card
            Card(
                shape = RoundedCornerShape(12.dp),
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.55f)),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(
                    verticalArrangement = Arrangement.spacedBy(4.dp),
                    modifier = Modifier.padding(8.dp)
                ) {
                    Text(
                        text = "ADVISORY / TIP (सल्ला / टीप)",
                        style = MaterialTheme.typography.labelMedium,
                        fontWeight = FontWeight.Bold,
                        color = Color(0xFFD97706)
                    )
                    OutlinedTextField(
                        value = advisoryTip,
                        onValueChange = { advisoryTip = it.take(1000) },
                        placeholder = { Text("शेतकऱ्यासाठी विशेष सल्ला किंवा टीप लिहा...", fontWeight = FontWeight.Bold) },
                        textStyle = TextStyle(fontWeight = FontWeight.Bold, fontSize = 13.5.sp),
                        keyboardOptions = KeyboardOptions(capitalization = KeyboardCapitalization.Words),
                        minLines = 2,
                        maxLines = 4,
                        shape = RoundedCornerShape(10.dp),
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("schedule_advisory_input")
                    )
                }
            }
        }
    }

    if (showDatePicker) {
        val datePickerState = rememberDatePickerState()
        DatePickerDialog(
            onDismissRequest = { showDatePicker = false },
            confirmButton = {
                TextButton(
                    onClick = {
                        val millis = datePickerState.selectedDateMillis
                        if (millis != null) {
                            val iso = SimpleDateFormat("yyyy-MM-dd", Locale.US).format(Date(millis))
                            scheduleDateIso = iso
                            val anchorSchedule = initialSchedule
                                ?: latestScheduleFor(selectedFarmer.id, cropName)
                                ?: latestScheduleFor(selectedFarmer.id, null)
                            dayNumberText = if (anchorSchedule != null) {
                                (anchorSchedule.dayNumber + daysBetweenIso(anchorSchedule.scheduleDateIso, iso))
                                    .coerceIn(-365L, 2000L)
                                    .toString()
                            } else {
                                daysBetweenIso(pruningBaseIso, iso).coerceAtLeast(1L).toString()
                            }
                        }
                        showDatePicker = false
                    }
                ) {
                    Text("निवडा")
                }
            },
            dismissButton = {
                TextButton(onClick = { showDatePicker = false }) { Text("रद्द") }
            }
        ) {
            DatePicker(state = datePickerState)
        }
    }

    if (showProductPicker) {
        ProductCatalogPickerDialog(
            savedProducts = savedProducts,
            alreadySelectedNames = selectedProducts.map { it.productName }.toSet(),
            onDismiss = { showProductPicker = false },
            onAddProduct = { item ->
                selectedProducts.add(
                    ScheduleProductItem(
                        productName = item.name,
                        company = item.company,
                        moa = item.moa,
                        category = item.category,
                        dosage = item.defaultDose,
                        unit = item.defaultUnit.ifBlank { "ml/ltr" }
                    )
                )
            }
        )
    }
}

@Composable
private fun ProductCatalogPickerDialog(
    savedProducts: List<AgroProductCatalogItem>,
    alreadySelectedNames: Set<String>,
    onDismiss: () -> Unit,
    onAddProduct: (AgroProductCatalogItem) -> Unit
) {
    var search by remember { mutableStateOf("") }
    var selectedCategory by remember { mutableStateOf("सर्व") }

    val allProducts = remember(savedProducts) {
        val seen = HashSet<String>()
        buildList {
            savedProducts.forEach { item ->
                if (seen.add(item.name.lowercase(Locale.getDefault()))) add(item)
            }
            AgriCatalog.products.forEach { item ->
                if (seen.add(item.name.lowercase(Locale.getDefault()))) add(item)
            }
        }
    }

    val filtered = remember(allProducts, search, selectedCategory) {
        val q = search.trim().lowercase(Locale.getDefault())
        allProducts.filter { prod ->
            val catMatch = selectedCategory == "सर्व" || prod.category == selectedCategory
            val qMatch = q.isEmpty() ||
                prod.name.lowercase(Locale.getDefault()).contains(q) ||
                prod.company.lowercase(Locale.getDefault()).contains(q) ||
                prod.moa.lowercase(Locale.getDefault()).contains(q)
            catMatch && qMatch
        }
    }

    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false)
    ) {
        Surface(
            shape = RoundedCornerShape(18.dp),
            color = MaterialTheme.colorScheme.surface,
            tonalElevation = 6.dp,
            modifier = Modifier
                .fillMaxWidth(0.94f)
                .padding(vertical = 16.dp)
        ) {
            Column(
                verticalArrangement = Arrangement.spacedBy(8.dp),
                modifier = Modifier.padding(14.dp)
            ) {
                Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.fillMaxWidth()) {
                    Text(
                        text = "औषधे / खते निवडा",
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Bold,
                        modifier = Modifier.weight(1f)
                    )
                    IconButton(onClick = onDismiss, modifier = Modifier.size(30.dp)) {
                        Icon(Icons.Filled.Close, contentDescription = "Close")
                    }
                }
                OutlinedTextField(
                    value = search,
                    onValueChange = { search = it },
                    placeholder = { Text("औषध किंवा कंपनी शोधा...", fontWeight = FontWeight.Bold) },
                    textStyle = TextStyle(fontWeight = FontWeight.Bold, fontSize = 14.sp),
                    keyboardOptions = KeyboardOptions(capitalization = KeyboardCapitalization.Words),
                    leadingIcon = { Icon(Icons.Filled.Search, contentDescription = null) },
                    singleLine = true,
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier.fillMaxWidth()
                )
                LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    items(AgriCatalog.productCategories) { cat ->
                        FilterChip(
                            selected = selectedCategory == cat,
                            onClick = { selectedCategory = cat },
                            label = { Text(cat, fontSize = 11.5.sp) },
                            modifier = Modifier.height(30.dp)
                        )
                    }
                }
                val customQuery = search.trim()
                if (customQuery.isNotEmpty() && allProducts.none { it.name.equals(customQuery, ignoreCase = true) }) {
                    Surface(
                        shape = RoundedCornerShape(10.dp),
                        color = Color(0xFF15803D).copy(alpha = 0.12f),
                        modifier = Modifier
                            .fillMaxWidth()
                            .clickable {
                                onAddProduct(
                                    AgroProductCatalogItem(
                                        name = customQuery,
                                        company = "",
                                        moa = "",
                                        category = if (selectedCategory == "सर्व") "खते" else selectedCategory,
                                        defaultDose = "1",
                                        defaultUnit = "ml/ltr"
                                    )
                                )
                            }
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 8.dp)
                        ) {
                            Icon(Icons.Filled.Add, contentDescription = null, tint = Color(0xFF15803D), modifier = Modifier.size(18.dp))
                            Spacer(Modifier.width(6.dp))
                            Text(
                                text = "Add \"$customQuery\" (Custom Product)",
                                fontSize = 13.sp,
                                fontWeight = FontWeight.SemiBold,
                                color = Color(0xFF15803D)
                            )
                        }
                    }
                }
                LazyColumn(
                    verticalArrangement = Arrangement.spacedBy(6.dp),
                    modifier = Modifier.height(290.dp)
                ) {
                    items(filtered, key = { it.name }) { item ->
                        val isAdded = item.name in alreadySelectedNames
                        Card(
                            shape = RoundedCornerShape(10.dp),
                            colors = CardDefaults.cardColors(
                                containerColor = if (isAdded) Color(0xFFDBEAFE) else MaterialTheme.colorScheme.surface
                            ),
                            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.45f)),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                modifier = Modifier.padding(horizontal = 10.dp, vertical = 8.dp)
                            ) {
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(item.name, fontWeight = FontWeight.Bold, fontSize = 13.5.sp)
                                    Text(
                                        listOf(item.company, item.moa, "${item.defaultDose} ${item.defaultUnit}")
                                            .filter { it.isNotBlank() }
                                            .joinToString(" • "),
                                        fontSize = 11.5.sp,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                                Button(
                                    onClick = { onAddProduct(item) },
                                    shape = RoundedCornerShape(8.dp),
                                    contentPadding = PaddingValues(horizontal = 10.dp, vertical = 3.dp),
                                    modifier = Modifier.height(30.dp)
                                ) {
                                    Text(if (isAdded) "+ पुन्हा" else "+ Add", fontSize = 11.5.sp)
                                }
                            }
                        }
                    }
                }
                Button(
                    onClick = onDismiss,
                    colors = ButtonDefaults.buttonColors(containerColor = Color(0xFF1D4ED8)),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Text("पूर्ण (Done)")
                }
            }
        }
    }
}

@Composable
private fun FarmerSearchPickerDialog(
    farmers: List<CachedFarmerEntity>,
    onDismiss: () -> Unit,
    onSelect: (CachedFarmerEntity) -> Unit
) {
    var query by remember { mutableStateOf("") }
    val filtered = remember(query, farmers) {
        val q = query.trim().lowercase(Locale.getDefault())
        if (q.isEmpty()) farmers
        else farmers.filter {
            it.fullName.lowercase(Locale.getDefault()).contains(q) ||
                it.village.lowercase(Locale.getDefault()).contains(q) ||
                it.taluka.lowercase(Locale.getDefault()).contains(q) ||
                it.district.lowercase(Locale.getDefault()).contains(q)
        }
    }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Select Farmer") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                OutlinedTextField(
                    value = query,
                    onValueChange = { query = it },
                    placeholder = { Text("नाव किंवा गाव शोधा...", fontWeight = FontWeight.Bold) },
                    textStyle = TextStyle(fontWeight = FontWeight.Bold, fontSize = 14.sp),
                    keyboardOptions = KeyboardOptions(capitalization = KeyboardCapitalization.Words),
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                LazyColumn(
                    verticalArrangement = Arrangement.spacedBy(6.dp),
                    modifier = Modifier.height(270.dp)
                ) {
                    items(filtered, key = { it.id }) { farmer ->
                        Card(
                            shape = RoundedCornerShape(10.dp),
                            modifier = Modifier
                                .fillMaxWidth()
                                .clickable { onSelect(farmer) }
                        ) {
                            Column(modifier = Modifier.padding(10.dp)) {
                                Text(
                                    text = farmer.fullName,
                                    fontWeight = FontWeight.Bold,
                                    style = MaterialTheme.typography.bodyMedium,
                                    maxLines = 2
                                )
                                val loc = formatLocationHierarchy(
                                    country = farmer.country,
                                    state = farmer.state,
                                    district = farmer.district,
                                    taluka = farmer.taluka,
                                    village = farmer.village,
                                    pinCode = farmer.pinCode
                                )
                                if (loc.isNotBlank()) {
                                    Text(
                                        text = loc,
                                        fontSize = 11.5.sp,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                        maxLines = 2
                                    )
                                }
                            }
                        }
                    }
                }
            }
        },
        confirmButton = {
            TextButton(onClick = onDismiss) { Text("बंद करा") }
        }
    )
}
