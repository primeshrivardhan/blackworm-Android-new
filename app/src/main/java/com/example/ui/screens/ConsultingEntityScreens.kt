package com.example.ui.screens

import android.Manifest
import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import android.widget.Toast
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.Person
import androidx.compose.material.icons.filled.Phone
import androidx.compose.material.icons.filled.Search
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableDoubleStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import androidx.core.content.ContextCompat
import androidx.core.content.FileProvider
import coil.compose.AsyncImage
import com.example.data.local.CachedRecordEntity
import com.example.data.remote.CompanyProductSuggestion
import com.example.data.remote.GroundingSource
import com.example.data.remote.ProductLookupService
import com.example.data.remote.ProductLookupUiState
import com.example.model.AgriCatalog
import com.example.model.ConsultantMeta
import com.example.model.ConsultingJsonCodec
import com.example.model.DealerMeta
import com.example.model.ProductMeta
import com.example.model.RecordStatus
import com.example.model.formatLocationHierarchy
import com.example.model.orNa
import com.example.ui.components.DurvaIcons
import com.example.util.StorageOptimizer
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import java.io.File
import java.util.Locale
import java.util.UUID

// ============================================================================
// 1. KRUSHI SEVA KENDRA / DEALER MODULE (Add Dealer)
// ============================================================================

@Composable
fun DealersSection(
    records: List<CachedRecordEntity>,
    onBack: () -> Unit,
    onSaveDealer: (
        existingId: String?,
        title: String,
        subtitle: String,
        locationName: String,
        latitude: Double,
        longitude: Double,
        notesJson: String
    ) -> Unit,
    onSoftDelete: (String) -> Unit,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    var searchQuery by remember { mutableStateOf("") }
    var editingRecord by remember { mutableStateOf<CachedRecordEntity?>(null) }
    var showEditor by remember { mutableStateOf(false) }
    var deleteConfirmTarget by remember { mutableStateOf<CachedRecordEntity?>(null) }

    if (showEditor) {
        BackHandler {
            showEditor = false
            editingRecord = null
        }
        DealerEditorScreen(
            initialRecord = editingRecord,
            onCancel = {
                showEditor = false
                editingRecord = null
            },
            onDelete = editingRecord?.let { existing ->
                { deleteConfirmTarget = existing }
            },
            onSave = { meta, lat, lng ->
                val shortLoc = formatLocationHierarchy(
                    country = meta.country,
                    state = meta.state,
                    district = meta.district,
                    taluka = meta.taluka,
                    village = meta.village,
                    pinCode = meta.pinCode
                )
                onSaveDealer(
                    editingRecord?.id,
                    meta.shopName,
                    meta.ownerName.ifBlank { meta.mobile },
                    shortLoc,
                    lat,
                    lng,
                    ConsultingJsonCodec.encodeDealerMeta(meta)
                )
                showEditor = false
                editingRecord = null
            },
            modifier = modifier
        )
    } else {
        BackHandler { onBack() }

        val filtered = remember(records, searchQuery) {
            val q = searchQuery.trim().lowercase(Locale.getDefault())
            if (q.isEmpty()) records
            else records.filter {
                it.title.lowercase(Locale.getDefault()).contains(q) ||
                    it.subtitle.lowercase(Locale.getDefault()).contains(q) ||
                    it.locationName.lowercase(Locale.getDefault()).contains(q) ||
                    (it.notes?.lowercase(Locale.getDefault())?.contains(q) == true)
            }
        }

        Column(modifier = modifier.fillMaxSize()) {
            Spacer(Modifier.height(6.dp))
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(6.dp),
                modifier = Modifier.fillMaxWidth()
            ) {
                IconButton(
                    onClick = onBack,
                    modifier = Modifier.size(38.dp).testTag("dealers_back_button")
                ) {
                    Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Back")
                }
                Text(
                    text = "Dealer List (${filtered.size})",
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.Bold,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f)
                )
                Button(
                    onClick = {
                        editingRecord = null
                        showEditor = true
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = Color(0xFF4F46E5)),
                    contentPadding = PaddingValues(horizontal = 12.dp, vertical = 6.dp),
                    modifier = Modifier.testTag("add_dealer_button")
                ) {
                    Icon(Icons.Filled.Add, contentDescription = null, modifier = Modifier.size(16.dp))
                    Spacer(Modifier.width(4.dp))
                    Text("ADD DEALER", style = MaterialTheme.typography.labelMedium)
                }
            }

            Spacer(Modifier.height(8.dp))

            OutlinedTextField(
                value = searchQuery,
                onValueChange = { searchQuery = it },
                placeholder = { Text("Search Krushi Seva Kendra, owner, village...") },
                leadingIcon = { Icon(Icons.Filled.Search, contentDescription = null) },
                trailingIcon = {
                    if (searchQuery.isNotBlank()) {
                        IconButton(onClick = { searchQuery = "" }) {
                            Icon(Icons.Filled.Close, contentDescription = "Clear")
                        }
                    }
                },
                singleLine = true,
                shape = RoundedCornerShape(12.dp),
                modifier = Modifier.fillMaxWidth().testTag("dealer_search_input")
            )

            Spacer(Modifier.height(8.dp))

            if (filtered.isEmpty()) {
                EmptyModuleCard(
                    icon = DurvaIcons.Storefront,
                    accent = Color(0xFF4F46E5),
                    title = if (records.isEmpty()) "No Dealers Added Yet" else "No matching dealers",
                    hint = "Tap + ADD DEALER to register a Krushi Seva Kendra."
                )
            } else {
                LazyColumn(
                    contentPadding = PaddingValues(bottom = 80.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp),
                    modifier = Modifier.fillMaxSize()
                ) {
                    items(filtered, key = { it.id }) { rec ->
                        val meta = remember(rec.id, rec.notes, rec.title, rec.subtitle, rec.locationName) {
                            ConsultingJsonCodec.decodeDealerMeta(rec.notes, rec.title, rec.subtitle, rec.locationName)
                        }
                        val shortLine = remember(meta, rec.locationName) {
                            formatLocationHierarchy(
                                country = meta.country,
                                state = meta.state,
                                district = meta.district,
                                taluka = meta.taluka,
                                village = meta.village,
                                pinCode = meta.pinCode
                            ).ifBlank { rec.locationName.ifBlank { meta.ownerName } }
                        }
                        CompactDirectoryCard(
                            title = rec.title,
                            subtitle = shortLine,
                            photoUri = meta.photoUri,
                            accent = Color(0xFF4F46E5),
                            phone = meta.mobile,
                            singleLineFitTitle = true,
                            onClick = {
                                editingRecord = rec
                                showEditor = true
                            },
                            onCall = { openDialer(context, meta.mobile) },
                            onWhatsApp = { openWhatsAppDirect(context, meta.mobile) },
                            testTag = "dealer_card_${rec.id}"
                        )
                    }
                }
            }
        }
    }

    deleteConfirmTarget?.let { target ->
        AlertDialog(
            onDismissRequest = { deleteConfirmTarget = null },
            title = { Text("Delete Dealer?") },
            text = { Text("${target.title} will be safely archived (soft-deleted).") },
            confirmButton = {
                TextButton(onClick = {
                    onSoftDelete(target.id)
                    deleteConfirmTarget = null
                    showEditor = false
                    editingRecord = null
                }) {
                    Text("Delete", color = MaterialTheme.colorScheme.error)
                }
            },
            dismissButton = {
                TextButton(onClick = { deleteConfirmTarget = null }) { Text("Cancel") }
            }
        )
    }
}

@Composable
private fun DealerEditorScreen(
    initialRecord: CachedRecordEntity?,
    onCancel: () -> Unit,
    onDelete: (() -> Unit)? = null,
    onSave: (meta: DealerMeta, lat: Double, lng: Double) -> Unit,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val recKey = initialRecord?.id ?: "__new_dealer__"
    val init = remember(recKey) {
        initialRecord?.let {
            ConsultingJsonCodec.decodeDealerMeta(it.notes, it.title, it.subtitle, it.locationName)
        }
    }

    var shopName by remember(recKey) { mutableStateOf(init?.shopName ?: "") }
    var nameError by remember(recKey) { mutableStateOf(false) }
    var ownerName by remember(recKey) { mutableStateOf(init?.ownerName ?: "") }
    var mobile by remember(recKey) { mutableStateOf(init?.mobile ?: "") }
    var alternateMobile by remember(recKey) { mutableStateOf(init?.alternateMobile ?: "") }
    var showAlternateMobile by remember(recKey) {
        mutableStateOf(!init?.alternateMobile.isNullOrBlank())
    }
    var responsibleName by remember(recKey) { mutableStateOf(init?.responsibleName ?: "") }
    var responsibleMobile by remember(recKey) { mutableStateOf(init?.responsibleMobile ?: "") }
    var employeeName by remember(recKey) { mutableStateOf(init?.employeeName ?: "") }
    var employeeMobile by remember(recKey) { mutableStateOf(init?.employeeMobile ?: "") }
    var licenseNo by remember(recKey) { mutableStateOf(init?.licenseNo ?: "") }
    var photoUri by remember(recKey) { mutableStateOf(init?.photoUri ?: "") }
    var showPhotoSourceDialog by remember { mutableStateOf(false) }
    var pendingCameraUri by remember { mutableStateOf<Uri?>(null) }

    var country by remember(recKey) { mutableStateOf(init?.country?.ifBlank { "India" } ?: "India") }
    var state by remember(recKey) { mutableStateOf(init?.state?.ifBlank { "Maharashtra" } ?: "Maharashtra") }
    var district by remember(recKey) { mutableStateOf(init?.district ?: "") }
    var taluka by remember(recKey) { mutableStateOf(init?.taluka ?: "") }
    var village by remember(recKey) { mutableStateOf(init?.village ?: "") }
    var pinCode by remember(recKey) { mutableStateOf(init?.pinCode ?: "") }
    var latitude by remember(recKey) { mutableDoubleStateOf(initialRecord?.latitude ?: 16.8524) }
    var longitude by remember(recKey) { mutableDoubleStateOf(initialRecord?.longitude ?: 74.5815) }
    var gpsLoading by remember(recKey) { mutableStateOf(false) }
    var gpsHasFix by remember(recKey) { mutableStateOf(initialRecord != null) }
    var gpsErrorMsg by remember(recKey) { mutableStateOf<String?>(null) }

    val galleryLauncher = rememberLauncherForActivityResult(ActivityResultContracts.PickVisualMedia()) { uri ->
        if (uri != null) {
            scope.launch {
                photoUri = StorageOptimizer.compressPhotoToCompactWebp(context, uri) ?: uri.toString()
            }
        }
    }
    val takePictureLauncher = rememberLauncherForActivityResult(ActivityResultContracts.TakePicture()) { ok ->
        val cap = pendingCameraUri
        if (ok && cap != null) {
            scope.launch {
                photoUri = StorageOptimizer.compressPhotoToCompactWebp(context, cap) ?: cap.toString()
            }
        }
    }
    fun launchCamera() {
        runCatching {
            val dir = File(context.cacheDir, "camera").apply { mkdirs() }
            val file = File(dir, "cap_${UUID.randomUUID().toString().take(8)}.jpg")
            val uri = FileProvider.getUriForFile(context, "${context.packageName}.fileprovider", file)
            pendingCameraUri = uri
            takePictureLauncher.launch(uri)
        }
    }
    val camPermLauncher = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { ok ->
        if (ok) launchCamera() else Toast.makeText(context, "Camera permission denied", Toast.LENGTH_SHORT).show()
    }

    fun executeGps() {
        gpsLoading = true
        gpsErrorMsg = null
        scope.launch {
            val res = fetchCurrentLocationAndAddress(context)
            gpsLoading = false
            if (res != null) {
                latitude = res.latitude
                longitude = res.longitude
                gpsHasFix = true
                country = res.country.ifBlank { "India" }
                state = res.state
                district = res.district
                taluka = res.taluka
                village = res.village
                pinCode = res.pinCode
            } else {
                gpsErrorMsg = "Turn on GPS"
            }
        }
    }
    val locPermLauncher = rememberLauncherForActivityResult(ActivityResultContracts.RequestMultiplePermissions()) { grants ->
        if (grants[Manifest.permission.ACCESS_FINE_LOCATION] == true ||
            grants[Manifest.permission.ACCESS_COARSE_LOCATION] == true
        ) executeGps() else gpsErrorMsg = "GPS denied"
    }

    Column(modifier = modifier.fillMaxSize()) {
        CompactEditorTopBar(
            title = if (initialRecord == null) "Add Dealer" else "Edit Dealer",
            accent = Color(0xFF4F46E5),
            onCancel = onCancel,
            onDelete = onDelete,
            onSave = {
                if (shopName.isBlank()) {
                    nameError = true
                } else {
                    onSave(
                        DealerMeta(
                            shopName = shopName.trim(),
                            ownerName = ownerName.trim(),
                            mobile = mobile.trim(),
                            alternateMobile = alternateMobile.trim(),
                            responsibleName = responsibleName.trim(),
                            responsibleMobile = responsibleMobile.trim(),
                            employeeName = employeeName.trim(),
                            employeeMobile = employeeMobile.trim(),
                            photoUri = photoUri,
                            country = country.trim(),
                            state = state.trim(),
                            district = district.trim(),
                            taluka = taluka.trim(),
                            village = village.trim(),
                            pinCode = pinCode.trim(),
                            licenseNo = licenseNo.trim()
                        ),
                        latitude,
                        longitude
                    )
                }
            },
            saveTag = "save_dealer_button"
        )

        Column(
            verticalArrangement = Arrangement.spacedBy(7.dp),
            modifier = Modifier
                .weight(1f)
                .verticalScroll(rememberScrollState())
                .padding(top = 6.dp, bottom = 14.dp)
        ) {
            // Card 1: Full-width Dealer Name + Photo/Proprietor/License + Mobile / Add Number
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
                    CompactFormField(
                        value = shopName,
                        onValueChange = {
                            shopName = it.take(120)
                            nameError = false
                        },
                        label = if (nameError) "Dealer Full Name * (Required)" else "Dealer / Krushi Seva Kendra Name *",
                        isError = nameError,
                        autoFitSingleLine = true,
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("dealer_shop_input")
                    )

                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        CompactPhotoCircleButton(
                            photoUri = photoUri,
                            accent = Color(0xFF4F46E5),
                            onClick = { showPhotoSourceDialog = true },
                            testTag = "dealer_photo_button"
                        )
                        Column(
                            verticalArrangement = Arrangement.spacedBy(6.dp),
                            modifier = Modifier.weight(1f)
                        ) {
                            CompactFormField(
                                value = ownerName,
                                onValueChange = { ownerName = it.take(80) },
                                label = "Proprietor Name",
                                modifier = Modifier.fillMaxWidth()
                            )
                            CompactFormField(
                                value = licenseNo,
                                onValueChange = { licenseNo = it.take(40) },
                                label = "License / GST No. (Optional)",
                                modifier = Modifier.fillMaxWidth()
                            )
                        }
                    }

                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        CompactFormField(
                            value = mobile,
                            onValueChange = { mobile = it.filter { c -> c.isDigit() || c == '+' }.take(15) },
                            label = "Mobile",
                            keyboardType = KeyboardType.Phone,
                            modifier = Modifier
                                .weight(1f)
                                .testTag("dealer_mobile_input")
                        )
                        if (!showAlternateMobile) {
                            Surface(
                                shape = RoundedCornerShape(10.dp),
                                color = Color(0xFF4F46E5).copy(alpha = 0.10f),
                                border = BorderStroke(1.dp, Color(0xFF4F46E5).copy(alpha = 0.45f)),
                                modifier = Modifier
                                    .height(36.dp)
                                    .clip(RoundedCornerShape(10.dp))
                                    .clickable { showAlternateMobile = true }
                                    .testTag("dealer_add_alt_number_button")
                            ) {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.Center,
                                    modifier = Modifier.padding(horizontal = 10.dp)
                                ) {
                                    Icon(
                                        imageVector = Icons.Filled.Add,
                                        contentDescription = "Add Alternate Number",
                                        tint = Color(0xFF4F46E5),
                                        modifier = Modifier.size(15.dp)
                                    )
                                    Spacer(Modifier.width(3.dp))
                                    Text(
                                        text = "Add Number",
                                        fontSize = 12.sp,
                                        fontWeight = FontWeight.Bold,
                                        color = Color(0xFF4F46E5),
                                        maxLines = 1
                                    )
                                }
                            }
                        } else {
                            CompactFormField(
                                value = alternateMobile,
                                onValueChange = { alternateMobile = it.filter { c -> c.isDigit() || c == '+' }.take(15) },
                                label = "Alt Mobile",
                                keyboardType = KeyboardType.Phone,
                                trailingIcon = {
                                    Icon(
                                        imageVector = Icons.Filled.Close,
                                        contentDescription = "Remove Alternate Number",
                                        tint = MaterialTheme.colorScheme.onSurfaceVariant,
                                        modifier = Modifier
                                            .size(16.dp)
                                            .clickable {
                                                alternateMobile = ""
                                                showAlternateMobile = false
                                            }
                                    )
                                },
                                modifier = Modifier
                                    .weight(1f)
                                    .testTag("dealer_alt_mobile_input")
                            )
                        }
                    }
                }
            }

            // Card 2: Compact Responsible Person & Shop Employee Contacts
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
                        text = "RESPONSIBLE PERSON & EMPLOYEE",
                        style = MaterialTheme.typography.labelMedium,
                        fontWeight = FontWeight.Bold,
                        color = Color(0xFF4F46E5)
                    )
                    Row(horizontalArrangement = Arrangement.spacedBy(6.dp), modifier = Modifier.fillMaxWidth()) {
                        CompactFormField(
                            value = responsibleName,
                            onValueChange = { responsibleName = it.take(60) },
                            label = "Responsible Name",
                            modifier = Modifier
                                .weight(1.1f)
                                .testTag("dealer_responsible_name_input")
                        )
                        CompactFormField(
                            value = responsibleMobile,
                            onValueChange = { responsibleMobile = it.filter { c -> c.isDigit() || c == '+' }.take(15) },
                            label = "Mobile",
                            keyboardType = KeyboardType.Phone,
                            modifier = Modifier
                                .weight(0.9f)
                                .testTag("dealer_responsible_mobile_input")
                        )
                    }
                    Row(horizontalArrangement = Arrangement.spacedBy(6.dp), modifier = Modifier.fillMaxWidth()) {
                        CompactFormField(
                            value = employeeName,
                            onValueChange = { employeeName = it.take(60) },
                            label = "Employee Name",
                            modifier = Modifier
                                .weight(1.1f)
                                .testTag("dealer_employee_name_input")
                        )
                        CompactFormField(
                            value = employeeMobile,
                            onValueChange = { employeeMobile = it.filter { c -> c.isDigit() || c == '+' }.take(15) },
                            label = "Mobile",
                            keyboardType = KeyboardType.Phone,
                            modifier = Modifier
                                .weight(0.9f)
                                .testTag("dealer_employee_mobile_input")
                        )
                    }
                }
            }

            CompactAddressCard(
                country = country,
                onCountryChange = { country = it.take(60) },
                state = state,
                onStateChange = { state = it.take(60) },
                district = district,
                onDistrictChange = { newD -> district = newD },
                taluka = taluka,
                onTalukaChange = { newT -> taluka = newT },
                village = village,
                onVillageChange = { village = it },
                pinCode = pinCode,
                onPinCodeChange = { pinCode = it.filter { ch -> ch.isDigit() }.take(6) },
                latitude = latitude,
                longitude = longitude,
                gpsLoading = gpsLoading,
                gpsHasFix = gpsHasFix,
                gpsErrorMsg = gpsErrorMsg,
                onGpsClick = {
                    val fine = ContextCompat.checkSelfPermission(context, Manifest.permission.ACCESS_FINE_LOCATION) == PackageManager.PERMISSION_GRANTED
                    val coarse = ContextCompat.checkSelfPermission(context, Manifest.permission.ACCESS_COARSE_LOCATION) == PackageManager.PERMISSION_GRANTED
                    if (fine || coarse) executeGps()
                    else locPermLauncher.launch(arrayOf(Manifest.permission.ACCESS_FINE_LOCATION, Manifest.permission.ACCESS_COARSE_LOCATION))
                }
            )
        }
    }

    if (showPhotoSourceDialog) {
        PhotoSourceChooserDialog(
            title = "Dealer Photo",
            accent = Color(0xFF4F46E5),
            onDismiss = { showPhotoSourceDialog = false },
            onCamera = {
                showPhotoSourceDialog = false
                if (ContextCompat.checkSelfPermission(context, Manifest.permission.CAMERA) == PackageManager.PERMISSION_GRANTED) {
                    launchCamera()
                } else camPermLauncher.launch(Manifest.permission.CAMERA)
            },
            onGallery = {
                showPhotoSourceDialog = false
                galleryLauncher.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly))
            }
        )
    }
}

// ============================================================================
// 2. CONSULTANT MODULE (Add Consultant)
// ============================================================================

@Composable
fun ConsultantsSection(
    records: List<CachedRecordEntity>,
    onBack: () -> Unit,
    onSaveConsultant: (
        existingId: String?,
        title: String,
        subtitle: String,
        locationName: String,
        latitude: Double,
        longitude: Double,
        notesJson: String
    ) -> Unit,
    onSoftDelete: (String) -> Unit,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    var searchQuery by remember { mutableStateOf("") }
    var editingRecord by remember { mutableStateOf<CachedRecordEntity?>(null) }
    var detailRecord by remember { mutableStateOf<CachedRecordEntity?>(null) }
    var showEditor by remember { mutableStateOf(false) }
    var deleteConfirmTarget by remember { mutableStateOf<CachedRecordEntity?>(null) }

    if (showEditor) {
        BackHandler {
            showEditor = false
            editingRecord = null
        }
        ConsultantEditorScreen(
            initialRecord = editingRecord,
            onCancel = {
                showEditor = false
                editingRecord = null
            },
            onDelete = editingRecord?.let { existing ->
                { deleteConfirmTarget = existing }
            },
            onSave = { meta, lat, lng ->
                val shortLoc = formatLocationHierarchy(
                    country = meta.country,
                    state = meta.state,
                    district = meta.district,
                    taluka = meta.taluka,
                    village = meta.village,
                    pinCode = meta.pinCode
                )
                onSaveConsultant(
                    editingRecord?.id,
                    meta.fullName,
                    listOf(meta.role, meta.specialization).filter { it.isNotBlank() }.joinToString(" • "),
                    shortLoc,
                    lat,
                    lng,
                    ConsultingJsonCodec.encodeConsultantMeta(meta)
                )
                showEditor = false
                editingRecord = null
            },
            modifier = modifier
        )
    } else {
        BackHandler { onBack() }

        val filtered = remember(records, searchQuery) {
            val q = searchQuery.trim().lowercase(Locale.getDefault())
            if (q.isEmpty()) records
            else records.filter {
                it.title.lowercase(Locale.getDefault()).contains(q) ||
                    it.subtitle.lowercase(Locale.getDefault()).contains(q) ||
                    it.locationName.lowercase(Locale.getDefault()).contains(q)
            }
        }

        Column(modifier = modifier.fillMaxSize()) {
            Spacer(Modifier.height(6.dp))
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(6.dp),
                modifier = Modifier.fillMaxWidth()
            ) {
                IconButton(
                    onClick = onBack,
                    modifier = Modifier.size(38.dp).testTag("consultants_back_button")
                ) {
                    Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Back")
                }
                Text(
                    text = "Consultant List (${filtered.size})",
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.Bold,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f)
                )
                Button(
                    onClick = {
                        editingRecord = null
                        showEditor = true
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = Color(0xFF0F4C81)),
                    contentPadding = PaddingValues(horizontal = 10.dp, vertical = 6.dp),
                    modifier = Modifier.testTag("add_consultant_button")
                ) {
                    Icon(Icons.Filled.Add, contentDescription = null, modifier = Modifier.size(16.dp))
                    Spacer(Modifier.width(3.dp))
                    Text("ADD CONSULTANT", style = MaterialTheme.typography.labelSmall, fontWeight = FontWeight.Bold)
                }
            }

            Spacer(Modifier.height(8.dp))

            OutlinedTextField(
                value = searchQuery,
                onValueChange = { searchQuery = it },
                placeholder = { Text("Search consultant name, role, village...") },
                leadingIcon = { Icon(Icons.Filled.Search, contentDescription = null) },
                trailingIcon = {
                    if (searchQuery.isNotBlank()) {
                        IconButton(onClick = { searchQuery = "" }) {
                            Icon(Icons.Filled.Close, contentDescription = "Clear")
                        }
                    }
                },
                singleLine = true,
                shape = RoundedCornerShape(12.dp),
                modifier = Modifier.fillMaxWidth().testTag("consultant_search_input")
            )

            Spacer(Modifier.height(8.dp))

            if (filtered.isEmpty()) {
                EmptyModuleCard(
                    icon = Icons.Filled.Person,
                    accent = Color(0xFF0F4C81),
                    title = if (records.isEmpty()) "No Consultants Added Yet" else "No matching consultants",
                    hint = "Tap + ADD CONSULTANT to add an agronomist or field expert."
                )
            } else {
                LazyColumn(
                    contentPadding = PaddingValues(bottom = 80.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp),
                    modifier = Modifier.fillMaxSize()
                ) {
                    items(filtered, key = { it.id }) { rec ->
                        val meta = remember(rec.id, rec.notes, rec.title, rec.subtitle, rec.locationName) {
                            ConsultingJsonCodec.decodeConsultantMeta(rec.notes, rec.title, rec.subtitle, rec.locationName)
                        }
                        val shortLine = remember(meta, rec.locationName, rec.subtitle) {
                            formatLocationHierarchy(
                                country = meta.country,
                                state = meta.state,
                                district = meta.district,
                                taluka = meta.taluka,
                                village = meta.village,
                                pinCode = meta.pinCode
                            ).ifBlank { rec.locationName.ifBlank { rec.subtitle } }
                        }
                        CompactDirectoryCard(
                            title = rec.title,
                            subtitle = shortLine,
                            photoUri = meta.photoUri,
                            accent = Color(0xFF0F4C81),
                            phone = meta.mobile,
                            onClick = { detailRecord = rec },
                            onCall = { openDialer(context, meta.mobile) },
                            onWhatsApp = { openWhatsAppDirect(context, meta.mobile) },
                            testTag = "consultant_card_${rec.id}"
                        )
                    }
                }
            }
        }
    }

    detailRecord?.let { rec ->
        val meta = remember(rec.id, rec.notes, rec.title, rec.subtitle, rec.locationName) {
            ConsultingJsonCodec.decodeConsultantMeta(rec.notes, rec.title, rec.subtitle, rec.locationName)
        }
        EntityDetailDialog(
            title = meta.fullName,
            subtitle = listOfNotNull(
                meta.role.takeIf { it.isNotBlank() },
                meta.experienceYears.takeIf { it.isNotBlank() }?.let { "$it Yrs Exp" }
            ).joinToString(" • ").ifBlank { "Consultant" },
            photoUri = meta.photoUri,
            accent = Color(0xFF0F4C81),
            details = buildList {
                if (meta.mobile.isNotBlank()) add("Mobile" to meta.mobile)
                if (meta.role.isNotBlank()) add("Role" to meta.role)
                if (meta.specialization.isNotBlank()) add("Crop Focus" to meta.specialization)
                if (meta.experienceYears.isNotBlank()) add("Experience" to "${meta.experienceYears} Years")
                val fullAddr = formatLocationHierarchy(
                    country = meta.country,
                    state = meta.state,
                    district = meta.district,
                    taluka = meta.taluka,
                    village = meta.village,
                    pinCode = meta.pinCode
                )
                if (fullAddr.isNotBlank()) add("Address" to fullAddr)
                add("GPS" to String.format(Locale.US, "%.4f, %.4f", rec.latitude, rec.longitude))
            },
            showCallAndWhatsApp = true,
            onCall = { openDialer(context, meta.mobile) },
            onWhatsApp = { openWhatsAppDirect(context, meta.mobile) },
            onEdit = {
                detailRecord = null
                editingRecord = rec
                showEditor = true
            },
            onDelete = { deleteConfirmTarget = rec },
            onDismiss = { detailRecord = null }
        )
    }

    deleteConfirmTarget?.let { target ->
        AlertDialog(
            onDismissRequest = { deleteConfirmTarget = null },
            title = { Text("Delete Consultant?") },
            text = { Text("${target.title} will be safely archived (soft-deleted).") },
            confirmButton = {
                TextButton(onClick = {
                    onSoftDelete(target.id)
                    deleteConfirmTarget = null
                    detailRecord = null
                    showEditor = false
                    editingRecord = null
                }) {
                    Text("Delete", color = MaterialTheme.colorScheme.error)
                }
            },
            dismissButton = {
                TextButton(onClick = { deleteConfirmTarget = null }) { Text("Cancel") }
            }
        )
    }
}

@Composable
private fun ConsultantEditorScreen(
    initialRecord: CachedRecordEntity?,
    onCancel: () -> Unit,
    onDelete: (() -> Unit)? = null,
    onSave: (meta: ConsultantMeta, lat: Double, lng: Double) -> Unit,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val recKey = initialRecord?.id ?: "__new_consultant__"
    val init = remember(recKey) {
        initialRecord?.let {
            ConsultingJsonCodec.decodeConsultantMeta(it.notes, it.title, it.subtitle, it.locationName)
        }
    }

    var fullName by remember(recKey) { mutableStateOf(init?.fullName ?: "") }
    var nameError by remember(recKey) { mutableStateOf(false) }
    var mobile by remember(recKey) { mutableStateOf(init?.mobile ?: "") }
    var role by remember(recKey) { mutableStateOf(init?.role ?: "") }
    var specialization by remember(recKey) { mutableStateOf(init?.specialization ?: "") }
    var expYears by remember(recKey) { mutableStateOf(init?.experienceYears ?: "") }
    var photoUri by remember(recKey) { mutableStateOf(init?.photoUri ?: "") }
    var showPhotoSourceDialog by remember { mutableStateOf(false) }
    var pendingCameraUri by remember { mutableStateOf<Uri?>(null) }

    var country by remember(recKey) { mutableStateOf(init?.country?.ifBlank { "India" } ?: "India") }
    var state by remember(recKey) { mutableStateOf(init?.state?.ifBlank { "Maharashtra" } ?: "Maharashtra") }
    var district by remember(recKey) { mutableStateOf(init?.district ?: "") }
    var taluka by remember(recKey) { mutableStateOf(init?.taluka ?: "") }
    var village by remember(recKey) { mutableStateOf(init?.village ?: "") }
    var pinCode by remember(recKey) { mutableStateOf(init?.pinCode ?: "") }
    var latitude by remember(recKey) { mutableDoubleStateOf(initialRecord?.latitude ?: 16.8524) }
    var longitude by remember(recKey) { mutableDoubleStateOf(initialRecord?.longitude ?: 74.5815) }
    var gpsLoading by remember(recKey) { mutableStateOf(false) }
    var gpsHasFix by remember(recKey) { mutableStateOf(initialRecord != null) }
    var gpsErrorMsg by remember(recKey) { mutableStateOf<String?>(null) }

    val galleryLauncher = rememberLauncherForActivityResult(ActivityResultContracts.PickVisualMedia()) { uri ->
        if (uri != null) {
            scope.launch {
                photoUri = StorageOptimizer.compressPhotoToCompactWebp(context, uri) ?: uri.toString()
            }
        }
    }
    val takePictureLauncher = rememberLauncherForActivityResult(ActivityResultContracts.TakePicture()) { ok ->
        val cap = pendingCameraUri
        if (ok && cap != null) {
            scope.launch {
                photoUri = StorageOptimizer.compressPhotoToCompactWebp(context, cap) ?: cap.toString()
            }
        }
    }
    fun launchCamera() {
        runCatching {
            val dir = File(context.cacheDir, "camera").apply { mkdirs() }
            val file = File(dir, "cap_${UUID.randomUUID().toString().take(8)}.jpg")
            val uri = FileProvider.getUriForFile(context, "${context.packageName}.fileprovider", file)
            pendingCameraUri = uri
            takePictureLauncher.launch(uri)
        }
    }
    val camPermLauncher = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { ok ->
        if (ok) launchCamera() else Toast.makeText(context, "Camera permission denied", Toast.LENGTH_SHORT).show()
    }

    fun executeGps() {
        gpsLoading = true
        gpsErrorMsg = null
        scope.launch {
            val res = fetchCurrentLocationAndAddress(context)
            gpsLoading = false
            if (res != null) {
                latitude = res.latitude
                longitude = res.longitude
                gpsHasFix = true
                country = res.country.ifBlank { "India" }
                state = res.state
                district = res.district
                taluka = res.taluka
                village = res.village
                pinCode = res.pinCode
            } else {
                gpsErrorMsg = "Turn on GPS"
            }
        }
    }
    val locPermLauncher = rememberLauncherForActivityResult(ActivityResultContracts.RequestMultiplePermissions()) { grants ->
        if (grants[Manifest.permission.ACCESS_FINE_LOCATION] == true ||
            grants[Manifest.permission.ACCESS_COARSE_LOCATION] == true
        ) executeGps() else gpsErrorMsg = "GPS denied"
    }

    Column(modifier = modifier.fillMaxSize()) {
        CompactEditorTopBar(
            title = if (initialRecord == null) "Add Consultant" else "Edit Consultant",
            accent = Color(0xFF0F4C81),
            onCancel = onCancel,
            onDelete = onDelete,
            onSave = {
                if (fullName.isBlank()) {
                    nameError = true
                } else {
                    onSave(
                        ConsultantMeta(
                            fullName = fullName.trim(),
                            mobile = mobile.trim(),
                            role = role.trim(),
                            specialization = specialization.trim(),
                            experienceYears = expYears.trim(),
                            photoUri = photoUri,
                            country = country.trim(),
                            state = state.trim(),
                            district = district.trim(),
                            taluka = taluka.trim(),
                            village = village.trim(),
                            pinCode = pinCode.trim()
                        ),
                        latitude,
                        longitude
                    )
                }
            },
            saveTag = "save_consultant_button"
        )

        Column(
            verticalArrangement = Arrangement.spacedBy(7.dp),
            modifier = Modifier
                .weight(1f)
                .verticalScroll(rememberScrollState())
                .padding(top = 6.dp, bottom = 14.dp)
        ) {
            Card(
                shape = RoundedCornerShape(12.dp),
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.55f)),
                modifier = Modifier.fillMaxWidth()
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    modifier = Modifier.padding(8.dp)
                ) {
                    CompactPhotoCircleButton(
                        photoUri = photoUri,
                        accent = Color(0xFF0F4C81),
                        onClick = { showPhotoSourceDialog = true },
                        testTag = "consultant_photo_button"
                    )
                    Column(
                        verticalArrangement = Arrangement.spacedBy(6.dp),
                        modifier = Modifier.weight(1f)
                    ) {
                        CompactFormField(
                            value = fullName,
                            onValueChange = {
                                fullName = it.take(120)
                                nameError = false
                            },
                            label = if (nameError) "Full Name * (Required)" else "Full Name *",
                            isError = nameError,
                            modifier = Modifier.fillMaxWidth().testTag("consultant_name_input")
                        )
                        Row(horizontalArrangement = Arrangement.spacedBy(6.dp), modifier = Modifier.fillMaxWidth()) {
                            CompactFormField(
                                value = mobile,
                                onValueChange = { mobile = it.filter { c -> c.isDigit() || c == '+' }.take(15) },
                                label = "Mobile",
                                keyboardType = KeyboardType.Phone,
                                modifier = Modifier.weight(1f).testTag("consultant_mobile_input")
                            )
                            SearchableSelectTextField(
                                label = "Role",
                                value = role,
                                options = AgriCatalog.consultantRoles,
                                onValueSelected = { role = it },
                                onManualChange = { role = it.take(60) },
                                modifier = Modifier.weight(1f)
                            )
                        }
                        Row(horizontalArrangement = Arrangement.spacedBy(6.dp), modifier = Modifier.fillMaxWidth()) {
                            SearchableSelectTextField(
                                label = "Crop Focus",
                                value = specialization,
                                options = AgriCatalog.crops,
                                onValueSelected = { specialization = it },
                                onManualChange = { specialization = it.take(80) },
                                modifier = Modifier.weight(1.4f)
                            )
                            CompactFormField(
                                value = expYears,
                                onValueChange = { expYears = it.filter { c -> c.isDigit() }.take(2) },
                                label = "Exp (Yrs)",
                                keyboardType = KeyboardType.Number,
                                modifier = Modifier.weight(0.75f)
                            )
                        }
                    }
                }
            }

            CompactAddressCard(
                country = country,
                onCountryChange = { country = it.take(60) },
                state = state,
                onStateChange = { state = it.take(60) },
                district = district,
                onDistrictChange = { newD -> district = newD },
                taluka = taluka,
                onTalukaChange = { newT -> taluka = newT },
                village = village,
                onVillageChange = { village = it },
                pinCode = pinCode,
                onPinCodeChange = { pinCode = it.filter { ch -> ch.isDigit() }.take(6) },
                latitude = latitude,
                longitude = longitude,
                gpsLoading = gpsLoading,
                gpsHasFix = gpsHasFix,
                gpsErrorMsg = gpsErrorMsg,
                onGpsClick = {
                    val fine = ContextCompat.checkSelfPermission(context, Manifest.permission.ACCESS_FINE_LOCATION) == PackageManager.PERMISSION_GRANTED
                    val coarse = ContextCompat.checkSelfPermission(context, Manifest.permission.ACCESS_COARSE_LOCATION) == PackageManager.PERMISSION_GRANTED
                    if (fine || coarse) executeGps()
                    else locPermLauncher.launch(arrayOf(Manifest.permission.ACCESS_FINE_LOCATION, Manifest.permission.ACCESS_COARSE_LOCATION))
                }
            )
        }
    }

    if (showPhotoSourceDialog) {
        PhotoSourceChooserDialog(
            title = "Consultant Photo",
            accent = Color(0xFF0F4C81),
            onDismiss = { showPhotoSourceDialog = false },
            onCamera = {
                showPhotoSourceDialog = false
                if (ContextCompat.checkSelfPermission(context, Manifest.permission.CAMERA) == PackageManager.PERMISSION_GRANTED) {
                    launchCamera()
                } else camPermLauncher.launch(Manifest.permission.CAMERA)
            },
            onGallery = {
                showPhotoSourceDialog = false
                galleryLauncher.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly))
            }
        )
    }
}

// ============================================================================
// 3. AGRO PRODUCT MODULE (Google Search Grounded Auto-Fill + 11-Field Spec)
// ============================================================================

@Composable
fun ProductsSection(
    records: List<CachedRecordEntity>,
    onBack: () -> Unit,
    onSaveProduct: (
        existingId: String?,
        title: String,
        subtitle: String,
        locationName: String,
        amountInr: Double,
        notesJson: String
    ) -> Unit,
    onSoftDelete: (String) -> Unit,
    modifier: Modifier = Modifier
) {
    var searchQuery by remember { mutableStateOf("") }
    var editingRecord by remember { mutableStateOf<CachedRecordEntity?>(null) }
    var detailRecord by remember { mutableStateOf<CachedRecordEntity?>(null) }
    var showEditor by remember { mutableStateOf(false) }
    var deleteConfirmTarget by remember { mutableStateOf<CachedRecordEntity?>(null) }

    if (showEditor) {
        BackHandler {
            showEditor = false
            editingRecord = null
        }
        ProductEditorScreen(
            initialRecord = editingRecord,
            onCancel = {
                showEditor = false
                editingRecord = null
            },
            onDelete = editingRecord?.let { existing ->
                { deleteConfirmTarget = existing }
            },
            onSave = { meta ->
                val summary = listOf(
                    meta.company.takeUnless { it.equals("N/A", ignoreCase = true) }.orEmpty(),
                    meta.category.takeUnless { it.equals("N/A", ignoreCase = true) }.orEmpty(),
                    meta.composition.takeUnless { it.equals("N/A", ignoreCase = true) }.orEmpty()
                ).filter { it.isNotBlank() }.joinToString(" • ").take(195)
                onSaveProduct(
                    editingRecord?.id,
                    meta.productName.trim().take(118),
                    summary,
                    meta.packSize.ifBlank { meta.category.takeUnless { it == "N/A" }.orEmpty() }.take(118),
                    meta.mrpInr.toDoubleOrNull() ?: 0.0,
                    ConsultingJsonCodec.encodeProductMeta(meta)
                )
                showEditor = false
                editingRecord = null
            },
            modifier = modifier
        )
    } else {
        BackHandler { onBack() }

        val filtered = remember(records, searchQuery) {
            val q = searchQuery.trim().lowercase(Locale.getDefault())
            if (q.isEmpty()) records
            else records.filter {
                it.title.lowercase(Locale.getDefault()).contains(q) ||
                    it.subtitle.lowercase(Locale.getDefault()).contains(q) ||
                    (it.notes?.lowercase(Locale.getDefault())?.contains(q) == true)
            }
        }

        Column(modifier = modifier.fillMaxSize()) {
            Spacer(Modifier.height(6.dp))
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(6.dp),
                modifier = Modifier.fillMaxWidth()
            ) {
                IconButton(
                    onClick = onBack,
                    modifier = Modifier.size(38.dp).testTag("products_back_button")
                ) {
                    Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Back")
                }
                Text(
                    text = "Product List (${filtered.size})",
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.Bold,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f)
                )
                Button(
                    onClick = {
                        editingRecord = null
                        showEditor = true
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = Color(0xFFD97706)),
                    contentPadding = PaddingValues(horizontal = 12.dp, vertical = 6.dp),
                    modifier = Modifier.testTag("add_product_button")
                ) {
                    Icon(Icons.Filled.Add, contentDescription = null, modifier = Modifier.size(16.dp))
                    Spacer(Modifier.width(4.dp))
                    Text("ADD PRODUCT", style = MaterialTheme.typography.labelMedium)
                }
            }

            Spacer(Modifier.height(8.dp))

            OutlinedTextField(
                value = searchQuery,
                onValueChange = { searchQuery = it },
                placeholder = { Text("Search product, मराठी नाव, company, composition...") },
                leadingIcon = { Icon(Icons.Filled.Search, contentDescription = null) },
                trailingIcon = {
                    if (searchQuery.isNotBlank()) {
                        IconButton(onClick = { searchQuery = "" }) {
                            Icon(Icons.Filled.Close, contentDescription = "Clear")
                        }
                    }
                },
                singleLine = true,
                shape = RoundedCornerShape(12.dp),
                modifier = Modifier.fillMaxWidth().testTag("product_search_input")
            )

            Spacer(Modifier.height(8.dp))

            if (filtered.isEmpty()) {
                EmptyModuleCard(
                    icon = DurvaIcons.Agriculture,
                    accent = Color(0xFFD97706),
                    title = if (records.isEmpty()) "No Products Added Yet" else "No matching products",
                    hint = "Tap + ADD PRODUCT and search any company or product for verified official specs."
                )
            } else {
                LazyColumn(
                    contentPadding = PaddingValues(bottom = 80.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp),
                    modifier = Modifier.fillMaxSize()
                ) {
                    items(filtered, key = { it.id }) { rec ->
                        val meta = remember(rec.id, rec.notes, rec.title, rec.subtitle, rec.amountInr) {
                            ConsultingJsonCodec.decodeProductMeta(rec.notes, rec.title, rec.subtitle, rec.amountInr)
                        }
                        val accent = Color(0xFFD97706)
                        Card(
                            shape = RoundedCornerShape(14.dp),
                            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.55f)),
                            elevation = CardDefaults.cardElevation(defaultElevation = 1.dp),
                            modifier = Modifier
                                .fillMaxWidth()
                                .clickable { detailRecord = rec }
                                .testTag("product_card_${rec.id}")
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(10.dp),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(horizontal = 10.dp, vertical = 9.dp)
                            ) {
                                Box(
                                    contentAlignment = Alignment.Center,
                                    modifier = Modifier
                                        .size(40.dp)
                                        .clip(CircleShape)
                                        .background(accent.copy(alpha = 0.14f))
                                ) {
                                    Text(
                                        text = meta.bilingualName().ifBlank { rec.title }.take(1).uppercase(Locale.getDefault()),
                                        style = MaterialTheme.typography.titleMedium,
                                        fontWeight = FontWeight.Bold,
                                        color = accent
                                    )
                                }
                                Column(
                                    verticalArrangement = Arrangement.spacedBy(2.dp),
                                    modifier = Modifier.weight(1f)
                                ) {
                                    Text(
                                        text = meta.bilingualName().ifBlank { rec.title },
                                        fontSize = 14.sp,
                                        fontWeight = FontWeight.Bold,
                                        color = MaterialTheme.colorScheme.onSurface,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                    val subLine = listOfNotNull(
                                        meta.company.takeIf { it.isNotBlank() && !it.equals("N/A", true) },
                                        meta.category.takeIf { it.isNotBlank() && !it.equals("N/A", true) }
                                    ).joinToString(" • ").ifBlank { rec.subtitle }
                                    if (subLine.isNotBlank()) {
                                        Text(
                                            text = subLine,
                                            fontSize = 11.5.sp,
                                            fontWeight = FontWeight.SemiBold,
                                            color = accent,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis
                                        )
                                    }
                                    val techLine = meta.composition.takeIf { it.isNotBlank() && !it.equals("N/A", true) }
                                        ?: meta.moa.takeIf { it.isNotBlank() && !it.equals("N/A", true) }
                                    if (!techLine.isNullOrBlank()) {
                                        Text(
                                            text = techLine,
                                            fontSize = 11.5.sp,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis
                                        )
                                    }
                                    val doseSummary = buildList {
                                        meta.sprayDose.takeIf { it.isNotBlank() && !it.equals("N/A", true) }?.let { add("Spray: $it") }
                                        meta.dripDose.takeIf { it.isNotBlank() && !it.equals("N/A", true) }?.let { add("Drip: $it") }
                                        meta.drenchingDose.takeIf { it.isNotBlank() && !it.equals("N/A", true) }?.let { add("Drench: $it") }
                                        meta.basalDose.takeIf { it.isNotBlank() && !it.equals("N/A", true) }?.let { add("Basal: $it") }
                                    }.joinToString(" | ")
                                    if (doseSummary.isNotBlank()) {
                                        Text(
                                            text = doseSummary,
                                            fontSize = 11.sp,
                                            color = Color(0xFF15803D),
                                            fontWeight = FontWeight.Medium,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis
                                        )
                                    }
                                }
                                if (meta.mrpInr.isNotBlank()) {
                                    Surface(
                                        shape = RoundedCornerShape(8.dp),
                                        color = accent.copy(alpha = 0.12f)
                                    ) {
                                        Text(
                                            text = "₹${meta.mrpInr}",
                                            fontSize = 12.sp,
                                            fontWeight = FontWeight.Bold,
                                            color = accent,
                                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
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

    detailRecord?.let { rec ->
        val meta = remember(rec.id, rec.notes, rec.title, rec.subtitle, rec.amountInr) {
            ConsultingJsonCodec.decodeProductMeta(rec.notes, rec.title, rec.subtitle, rec.amountInr)
        }
        ProductSpecDetailDialog(
            meta = meta,
            onEdit = {
                detailRecord = null
                editingRecord = rec
                showEditor = true
            },
            onDelete = { deleteConfirmTarget = rec },
            onDismiss = { detailRecord = null }
        )
    }

    deleteConfirmTarget?.let { target ->
        AlertDialog(
            onDismissRequest = { deleteConfirmTarget = null },
            title = { Text("Delete Product?") },
            text = { Text("${target.title} will be safely archived (soft-deleted).") },
            confirmButton = {
                TextButton(onClick = {
                    onSoftDelete(target.id)
                    deleteConfirmTarget = null
                    detailRecord = null
                    showEditor = false
                    editingRecord = null
                }) {
                    Text("Delete", color = MaterialTheme.colorScheme.error)
                }
            },
            dismissButton = {
                TextButton(onClick = { deleteConfirmTarget = null }) { Text("Cancel") }
            }
        )
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun ProductSpecDetailDialog(
    meta: ProductMeta,
    onEdit: () -> Unit,
    onDelete: () -> Unit,
    onDismiss: () -> Unit
) {
    val accent = Color(0xFFD97706)
    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false)
    ) {
        Surface(
            shape = RoundedCornerShape(18.dp),
            color = MaterialTheme.colorScheme.surface,
            tonalElevation = 6.dp,
            modifier = Modifier
                .fillMaxWidth(0.95f)
                .padding(vertical = 14.dp)
        ) {
            Column(
                verticalArrangement = Arrangement.spacedBy(8.dp),
                modifier = Modifier
                    .padding(14.dp)
                    .verticalScroll(rememberScrollState())
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Box(
                        contentAlignment = Alignment.Center,
                        modifier = Modifier
                            .size(44.dp)
                            .clip(CircleShape)
                            .background(accent.copy(alpha = 0.14f))
                    ) {
                        Text(
                            text = meta.bilingualName().take(1).uppercase(Locale.getDefault()),
                            style = MaterialTheme.typography.titleLarge,
                            fontWeight = FontWeight.Bold,
                            color = accent
                        )
                    }
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = meta.bilingualName().orNa(),
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.Bold
                        )
                        Text(
                            text = listOf(meta.company.orNa(), meta.category.orNa()).joinToString(" • "),
                            fontSize = 12.sp,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                    IconButton(onClick = onDismiss, modifier = Modifier.size(32.dp)) {
                        Icon(Icons.Filled.Close, contentDescription = "Close")
                    }
                }

                HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.45f))

                // 11-Field Official Structured Display
                ProductSpecRow("Product Name (English + मराठी)", meta.bilingualName().orNa(), accent)
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                    ProductSpecCell("Company", meta.company.orNa(), accent, Modifier.weight(1f))
                    ProductSpecCell("Category", meta.category.orNa(), accent, Modifier.weight(1f))
                }
                ProductSpecRow("MOA", meta.moa.orNa(), accent)
                ProductSpecRow("Composition", meta.composition.orNa(), accent)
                ProductSpecRow("Recommended Crops", meta.recommendedCrops.orNa(), accent)
                ProductSpecRow("Target Pest / Disease", meta.targetPest.orNa(), accent)

                // 4 Dose Grid (Compact 2x2)
                Surface(
                    shape = RoundedCornerShape(12.dp),
                    color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.35f),
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.45f)),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(
                        verticalArrangement = Arrangement.spacedBy(6.dp),
                        modifier = Modifier.padding(8.dp)
                    ) {
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                            ProductSpecCell("Spray Dose", meta.sprayDose.orNa(), Color(0xFF15803D), Modifier.weight(1f))
                            ProductSpecCell("Drip Dose", meta.dripDose.orNa(), Color(0xFF1D4ED8), Modifier.weight(1f))
                        }
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                            ProductSpecCell("Drenching Dose", meta.drenchingDose.orNa(), Color(0xFF7C3AED), Modifier.weight(1f))
                            ProductSpecCell("Basal Dose", meta.basalDose.orNa(), Color(0xFFB45309), Modifier.weight(1f))
                        }
                    }
                }

                if (meta.packSize.isNotBlank() || meta.mrpInr.isNotBlank() || meta.tip.isNotBlank()) {
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                        if (meta.packSize.isNotBlank()) {
                            ProductSpecCell("Pack Size", meta.packSize, accent, Modifier.weight(1f))
                        }
                        if (meta.mrpInr.isNotBlank()) {
                            ProductSpecCell("MRP", "₹${meta.mrpInr}", accent, Modifier.weight(1f))
                        }
                    }
                    if (meta.tip.isNotBlank()) {
                        ProductSpecRow("Usage Tip", meta.tip, accent)
                    }
                }

                if (meta.sources.isNotEmpty()) {
                    FlowRow(
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                        verticalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        Text(
                            text = "Sources:",
                            fontSize = 11.sp,
                            fontWeight = FontWeight.Bold,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        meta.sources.forEach { src ->
                            Surface(
                                shape = RoundedCornerShape(8.dp),
                                color = Color(0xFF1D4ED8).copy(alpha = 0.08f)
                            ) {
                                Text(
                                    text = src,
                                    fontSize = 10.5.sp,
                                    color = Color(0xFF1D4ED8),
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                    modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
                                )
                            }
                        }
                    }
                }

                HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.45f))

                Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                    Button(
                        onClick = onEdit,
                        colors = ButtonDefaults.buttonColors(containerColor = accent),
                        modifier = Modifier.weight(1f)
                    ) {
                        Icon(Icons.Filled.Edit, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(Modifier.width(4.dp))
                        Text("Edit Form")
                    }
                    OutlinedButton(
                        onClick = onDelete,
                        border = BorderStroke(1.dp, MaterialTheme.colorScheme.error),
                        modifier = Modifier.weight(1f)
                    ) {
                        Icon(
                            DurvaIcons.DeleteOutline,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.error,
                            modifier = Modifier.size(16.dp)
                        )
                        Spacer(Modifier.width(4.dp))
                        Text("Delete", color = MaterialTheme.colorScheme.error)
                    }
                }
            }
        }
    }
}

@Composable
private fun ProductSpecRow(label: String, value: String, accent: Color) {
    val isNa = value.equals("N/A", ignoreCase = true)
    Column(modifier = Modifier.fillMaxWidth()) {
        Text(
            text = label,
            fontSize = 10.5.sp,
            fontWeight = FontWeight.Bold,
            color = accent
        )
        Text(
            text = value,
            fontSize = 12.5.sp,
            fontWeight = if (isNa) FontWeight.Normal else FontWeight.SemiBold,
            color = if (isNa) MaterialTheme.colorScheme.onSurfaceVariant else MaterialTheme.colorScheme.onSurface
        )
    }
}

@Composable
private fun ProductSpecCell(label: String, value: String, accent: Color, modifier: Modifier = Modifier) {
    val isNa = value.equals("N/A", ignoreCase = true)
    Column(modifier = modifier) {
        Text(
            text = label,
            fontSize = 10.5.sp,
            fontWeight = FontWeight.Bold,
            color = accent,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
        Text(
            text = value,
            fontSize = 12.sp,
            fontWeight = if (isNa) FontWeight.Normal else FontWeight.SemiBold,
            color = if (isNa) MaterialTheme.colorScheme.onSurfaceVariant else MaterialTheme.colorScheme.onSurface
        )
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun ProductEditorScreen(
    initialRecord: CachedRecordEntity?,
    onCancel: () -> Unit,
    onDelete: (() -> Unit)? = null,
    onSave: (meta: ProductMeta) -> Unit,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val recKey = initialRecord?.id ?: "__new_product__"
    val init = remember(recKey) {
        initialRecord?.let {
            ConsultingJsonCodec.decodeProductMeta(it.notes, it.title, it.subtitle, it.amountInr)
        }
    }

    var productName by remember(recKey) { mutableStateOf(init?.productName ?: "") }
    var productNameMarathi by remember(recKey) { mutableStateOf(init?.productNameMarathi ?: "") }
    var nameError by remember(recKey) { mutableStateOf(false) }
    var validationBanner by remember(recKey) { mutableStateOf<String?>(null) }

    var company by remember(recKey) { mutableStateOf(init?.company ?: "") }
    var category by remember(recKey) { mutableStateOf(init?.category ?: "") }
    var moa by remember(recKey) { mutableStateOf(init?.moa ?: "") }
    var composition by remember(recKey) { mutableStateOf(init?.composition ?: "") }
    var recommendedCrops by remember(recKey) { mutableStateOf(init?.recommendedCrops ?: "") }
    var targetPest by remember(recKey) { mutableStateOf(init?.targetPest ?: "") }
    var sprayDose by remember(recKey) { mutableStateOf(init?.sprayDose ?: "") }
    var dripDose by remember(recKey) { mutableStateOf(init?.dripDose ?: "") }
    var drenchingDose by remember(recKey) { mutableStateOf(init?.drenchingDose ?: "") }
    var basalDose by remember(recKey) { mutableStateOf(init?.basalDose ?: "") }

    var defaultDose by remember(recKey) { mutableStateOf(init?.defaultDose ?: "") }
    var defaultUnit by remember(recKey) { mutableStateOf(init?.defaultUnit ?: "ml/ltr") }
    var packSize by remember(recKey) { mutableStateOf(init?.packSize ?: "") }
    var mrpInr by remember(recKey) { mutableStateOf(init?.mrpInr ?: "") }
    var tip by remember(recKey) { mutableStateOf(init?.tip ?: "") }
    var groundedSources by remember(recKey) {
        mutableStateOf(init?.sources.orEmpty().map { GroundingSource(title = it, uri = "") })
    }

    var lookupState by remember(recKey) { mutableStateOf<ProductLookupUiState>(ProductLookupUiState.Idle) }
    var activeLookupJob by remember(recKey) { mutableStateOf<Job?>(null) }
    var lastAutoSearchedKey by remember(recKey) { mutableStateOf("") }
    var userEditedDetails by remember(recKey) { mutableStateOf(initialRecord != null) }

    val categories = remember {
        listOf(
            "कीटकनाशक (Insecticide)",
            "बुरशीनाशक (Fungicide)",
            "तणनाशक (Herbicide)",
            "संजीवके (PGR)",
            "खते (Fertilizer)",
            "सूक्ष्म अन्नद्रव्ये (Micronutrient)"
        )
    }

    fun applyLookupResult(result: com.example.data.remote.ProductLookupResult) {
        val m = result.meta
        productName = m.productName
        productNameMarathi = m.productNameMarathi
        company = m.company
        category = m.category
        moa = m.moa
        composition = m.composition
        recommendedCrops = m.recommendedCrops
        targetPest = m.targetPest
        sprayDose = m.sprayDose
        dripDose = m.dripDose
        drenchingDose = m.drenchingDose
        basalDose = m.basalDose
        if (m.defaultDose.isNotBlank()) defaultDose = m.defaultDose
        if (m.defaultUnit.isNotBlank()) defaultUnit = m.defaultUnit
        if (m.tip.isNotBlank()) tip = m.tip
        groundedSources = result.sources
        nameError = false
        validationBanner = null
        userEditedDetails = false
    }

    fun triggerSearch(
        queryProduct: String = productName,
        queryCompany: String = company,
        isManual: Boolean = true
    ) {
        val cleanP = queryProduct.trim()
        val cleanC = queryCompany.trim()
        if (cleanP.isBlank() && cleanC.isBlank()) {
            if (isManual) {
                lookupState = ProductLookupUiState.Error("Enter Product Name or Company Name to search.")
            }
            return
        }
        val queryKey = "${cleanP.lowercase()}|${cleanC.lowercase()}"
        lastAutoSearchedKey = queryKey
        activeLookupJob?.cancel()
        activeLookupJob = scope.launch {
            if (cleanP.isNotBlank()) {
                lookupState = ProductLookupUiState.Loading("Searching Google for \"$cleanP\"...")
                ProductLookupService.lookupProduct(cleanP, cleanC)
                    .onSuccess { res ->
                        applyLookupResult(res)
                        lookupState = ProductLookupUiState.Success(res)
                    }
                    .onFailure { err ->
                        if (err is CancellationException) throw err
                        lookupState = ProductLookupUiState.Error(
                            err.localizedMessage ?: "Verified product info not found."
                        )
                    }
            } else {
                lookupState = ProductLookupUiState.Loading("Finding verified products of \"$cleanC\"...")
                ProductLookupService.suggestProductsForCompany(cleanC)
                    .onSuccess { suggestionsState ->
                        groundedSources = suggestionsState.sources
                        lookupState = suggestionsState
                    }
                    .onFailure { err ->
                        if (err is CancellationException) throw err
                        lookupState = ProductLookupUiState.Error(
                            err.localizedMessage ?: "No verified products found for \"$cleanC\"."
                        )
                    }
            }
        }
    }

    // Automatic search for new products once user pauses typing Product Name (>=4 chars) or Company (>=3 chars)
    LaunchedEffect(productName, company, initialRecord, userEditedDetails) {
        if (initialRecord != null || userEditedDetails) return@LaunchedEffect
        val cleanP = productName.trim()
        val cleanC = company.trim()
        val key = "${cleanP.lowercase()}|${cleanC.lowercase()}"
        if (key == lastAutoSearchedKey) return@LaunchedEffect

        val hasProductQuery = cleanP.length >= 4
        val hasCompanyOnlyQuery = cleanP.isBlank() && cleanC.length >= 3
        if (!hasProductQuery && !hasCompanyOnlyQuery) return@LaunchedEffect

        delay(1300L)
        if (key != lastAutoSearchedKey) {
            triggerSearch(queryProduct = cleanP, queryCompany = cleanC, isManual = false)
        }
    }

    val accent = Color(0xFFD97706)

    Column(modifier = modifier.fillMaxSize()) {
        CompactEditorTopBar(
            title = if (initialRecord == null) "Add Product" else "Edit Product",
            accent = accent,
            onCancel = {
                activeLookupJob?.cancel()
                onCancel()
            },
            onDelete = onDelete,
            onSave = {
                validationBanner = null
                if (lookupState is ProductLookupUiState.Loading) {
                    validationBanner = "Google verification search is in progress. Please wait a moment."
                    return@CompactEditorTopBar
                }
                if (productName.isBlank()) {
                    nameError = true
                    validationBanner = "Product Name (English) is required."
                    return@CompactEditorTopBar
                }
                val fieldsCheck = listOf(composition, moa, sprayDose, dripDose, drenchingDose, basalDose)
                val hasMeaningfulData = fieldsCheck.any {
                    it.isNotBlank() && !it.equals("N/A", ignoreCase = true)
                }
                if (!hasMeaningfulData) {
                    validationBanner = "Incomplete info: Tap 'Search & Auto-Fill' or enter verified Composition / Dosage before saving."
                    return@CompactEditorTopBar
                }
                onSave(
                    ProductMeta(
                        productName = productName.trim(),
                        productNameMarathi = productNameMarathi.orNa(),
                        company = company.orNa(),
                        category = category.orNa(),
                        moa = moa.orNa(),
                        composition = composition.orNa(),
                        recommendedCrops = recommendedCrops.orNa(),
                        targetPest = targetPest.orNa(),
                        sprayDose = sprayDose.orNa(),
                        dripDose = dripDose.orNa(),
                        drenchingDose = drenchingDose.orNa(),
                        basalDose = basalDose.orNa(),
                        defaultDose = defaultDose.trim().takeUnless { it.equals("N/A", ignoreCase = true) }.orEmpty(),
                        defaultUnit = defaultUnit.trim().ifBlank { "ml/ltr" },
                        packSize = packSize.trim(),
                        mrpInr = mrpInr.trim(),
                        tip = tip.trim(),
                        sources = groundedSources.map { it.title }.distinct().take(4)
                    )
                )
            },
            saveTag = "save_product_button"
        )

        Column(
            verticalArrangement = Arrangement.spacedBy(7.dp),
            modifier = Modifier
                .weight(1f)
                .verticalScroll(rememberScrollState())
                .padding(top = 6.dp, bottom = 14.dp)
        ) {
            if (validationBanner != null) {
                Surface(
                    shape = RoundedCornerShape(10.dp),
                    color = MaterialTheme.colorScheme.errorContainer,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Text(
                        text = validationBanner.orEmpty(),
                        fontSize = 12.sp,
                        fontWeight = FontWeight.SemiBold,
                        color = MaterialTheme.colorScheme.onErrorContainer,
                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 7.dp)
                    )
                }
            }

            // Card 1: Google-Grounded Smart Search & Auto-Fill Bar
            Card(
                shape = RoundedCornerShape(12.dp),
                colors = CardDefaults.cardColors(containerColor = accent.copy(alpha = 0.06f)),
                border = BorderStroke(1.dp, accent.copy(alpha = 0.38f)),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(
                    verticalArrangement = Arrangement.spacedBy(6.dp),
                    modifier = Modifier.padding(8.dp)
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Icon(
                            imageVector = Icons.Filled.Search,
                            contentDescription = null,
                            tint = accent,
                            modifier = Modifier.size(16.dp)
                        )
                        Text(
                            text = "GOOGLE AUTO-FILL (OFFICIAL VERIFIED)",
                            fontSize = 11.sp,
                            fontWeight = FontWeight.Bold,
                            color = accent,
                            modifier = Modifier.weight(1f)
                        )
                        Button(
                            onClick = { triggerSearch(isManual = true) },
                            enabled = lookupState !is ProductLookupUiState.Loading,
                            colors = ButtonDefaults.buttonColors(containerColor = accent),
                            shape = RoundedCornerShape(8.dp),
                            contentPadding = PaddingValues(horizontal = 10.dp, vertical = 2.dp),
                            modifier = Modifier.height(30.dp).testTag("product_google_search_button")
                        ) {
                            Text("Search", fontSize = 11.5.sp, fontWeight = FontWeight.Bold)
                        }
                    }

                    when (val st = lookupState) {
                        is ProductLookupUiState.Idle -> {
                            Text(
                                text = "Type Product Name or Company below — verified details auto-fill without guessing (unknown fields mark as N/A).",
                                fontSize = 11.sp,
                                lineHeight = 14.sp,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                        is ProductLookupUiState.Loading -> {
                            LinearProgressIndicator(
                                color = accent,
                                modifier = Modifier.fillMaxWidth().height(3.dp).clip(RoundedCornerShape(2.dp))
                            )
                            Text(
                                text = st.message,
                                fontSize = 11.5.sp,
                                fontWeight = FontWeight.SemiBold,
                                color = accent
                            )
                        }
                        is ProductLookupUiState.Success -> {
                            Surface(
                                shape = RoundedCornerShape(8.dp),
                                color = Color(0xFF15803D).copy(alpha = 0.11f),
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Column(
                                    verticalArrangement = Arrangement.spacedBy(4.dp),
                                    modifier = Modifier.padding(horizontal = 8.dp, vertical = 6.dp)
                                ) {
                                    Row(
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(5.dp)
                                    ) {
                                        Icon(
                                            imageVector = Icons.Filled.Check,
                                            contentDescription = null,
                                            tint = Color(0xFF15803D),
                                            modifier = Modifier.size(14.dp)
                                        )
                                        Text(
                                            text = "Official info loaded • Review & tap Save",
                                            fontSize = 11.5.sp,
                                            fontWeight = FontWeight.Bold,
                                            color = Color(0xFF15803D)
                                        )
                                    }
                                    if (st.result.sources.isNotEmpty()) {
                                        FlowRow(
                                            horizontalArrangement = Arrangement.spacedBy(5.dp),
                                            verticalArrangement = Arrangement.spacedBy(4.dp)
                                        ) {
                                            st.result.sources.take(4).forEach { src ->
                                                Surface(
                                                    shape = RoundedCornerShape(6.dp),
                                                    color = MaterialTheme.colorScheme.surface,
                                                    border = BorderStroke(0.8.dp, Color(0xFF1D4ED8).copy(alpha = 0.35f)),
                                                    modifier = Modifier.clickable(enabled = src.uri.isNotBlank()) {
                                                        runCatching {
                                                            context.startActivity(
                                                                Intent(Intent.ACTION_VIEW, Uri.parse(src.uri))
                                                            )
                                                        }.onFailure {
                                                            Toast.makeText(context, "Unable to open source link", Toast.LENGTH_SHORT).show()
                                                        }
                                                    }
                                                ) {
                                                    Text(
                                                        text = src.title,
                                                        fontSize = 10.sp,
                                                        color = Color(0xFF1D4ED8),
                                                        maxLines = 1,
                                                        overflow = TextOverflow.Ellipsis,
                                                        modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
                                                    )
                                                }
                                            }
                                        }
                                    }
                                }
                            }
                        }
                        is ProductLookupUiState.SuggestionsReady -> {
                            Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                                Text(
                                    text = "Select a verified product from ${st.companyName}:",
                                    fontSize = 11.5.sp,
                                    fontWeight = FontWeight.Bold,
                                    color = accent
                                )
                                st.suggestions.forEach { item ->
                                    Surface(
                                        shape = RoundedCornerShape(9.dp),
                                        color = MaterialTheme.colorScheme.surface,
                                        border = BorderStroke(1.dp, accent.copy(alpha = 0.3f)),
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .clickable {
                                                productName = item.productNameEnglish
                                                if (item.productNameMarathi != "N/A") {
                                                    productNameMarathi = item.productNameMarathi
                                                }
                                                triggerSearch(
                                                    queryProduct = item.productNameEnglish,
                                                    queryCompany = st.companyName,
                                                    isManual = true
                                                )
                                            }
                                    ) {
                                        Row(
                                            verticalAlignment = Alignment.CenterVertically,
                                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                                            modifier = Modifier.padding(horizontal = 9.dp, vertical = 6.dp)
                                        ) {
                                            Column(modifier = Modifier.weight(1f)) {
                                                Text(
                                                    text = if (item.productNameMarathi != "N/A") {
                                                        "${item.productNameEnglish} (${item.productNameMarathi})"
                                                    } else item.productNameEnglish,
                                                    fontSize = 12.5.sp,
                                                    fontWeight = FontWeight.Bold,
                                                    maxLines = 1,
                                                    overflow = TextOverflow.Ellipsis
                                                )
                                                Text(
                                                    text = "${item.category} • ${item.shortComposition}",
                                                    fontSize = 11.sp,
                                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                                    maxLines = 1,
                                                    overflow = TextOverflow.Ellipsis
                                                )
                                            }
                                            Text(
                                                text = "Fill",
                                                fontSize = 11.5.sp,
                                                fontWeight = FontWeight.Bold,
                                                color = accent
                                            )
                                        }
                                    }
                                }
                            }
                        }
                        is ProductLookupUiState.Error -> {
                            Surface(
                                shape = RoundedCornerShape(8.dp),
                                color = MaterialTheme.colorScheme.errorContainer.copy(alpha = 0.85f),
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Text(
                                    text = st.message,
                                    fontSize = 11.5.sp,
                                    color = MaterialTheme.colorScheme.onErrorContainer,
                                    modifier = Modifier.padding(horizontal = 8.dp, vertical = 6.dp)
                                )
                            }
                        }
                    }
                }
            }

            // Card 2: Compact Farmer-Form-Style Product Specifications (11 Fields)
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
                    Row(horizontalArrangement = Arrangement.spacedBy(6.dp), modifier = Modifier.fillMaxWidth()) {
                        ProductLabeledField(
                            label = if (nameError) "Product Name (English) *" else "Product Name (English) *",
                            value = productName,
                            onValueChange = {
                                productName = it.take(115)
                                nameError = false
                                validationBanner = null
                            },
                            placeholder = "e.g. Coragen",
                            isError = nameError,
                            imeAction = ImeAction.Search,
                            onImeAction = { triggerSearch(isManual = true) },
                            modifier = Modifier.weight(1.1f).testTag("product_name_input")
                        )
                        ProductLabeledField(
                            label = "मराठी नाव (Marathi)",
                            value = productNameMarathi,
                            onValueChange = {
                                productNameMarathi = it.take(90)
                                userEditedDetails = true
                            },
                            placeholder = "उदा. कोराजन",
                            modifier = Modifier.weight(0.9f).testTag("product_marathi_name_input")
                        )
                    }

                    Row(horizontalArrangement = Arrangement.spacedBy(6.dp), modifier = Modifier.fillMaxWidth()) {
                        ProductLabeledField(
                            label = "Company",
                            value = company,
                            onValueChange = {
                                company = it.take(100)
                                validationBanner = null
                            },
                            placeholder = "Bayer / FMC / UPL...",
                            imeAction = ImeAction.Search,
                            onImeAction = { triggerSearch(isManual = true) },
                            modifier = Modifier.weight(1.05f).testTag("product_company_input")
                        )
                        Column(modifier = Modifier.weight(0.95f)) {
                            Text(
                                text = "Category",
                                fontSize = 10.sp,
                                fontWeight = FontWeight.Bold,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                modifier = Modifier.padding(start = 2.dp, bottom = 2.dp)
                            )
                            SearchableSelectTextField(
                                label = "Select Category",
                                value = category,
                                options = categories,
                                onValueSelected = {
                                    category = it
                                    userEditedDetails = true
                                },
                                onManualChange = {
                                    category = it.take(60)
                                    userEditedDetails = true
                                },
                                modifier = Modifier.fillMaxWidth()
                            )
                        }
                    }

                    ProductLabeledField(
                        label = "MOA (Mode of Action / Group)",
                        value = moa,
                        onValueChange = {
                            moa = it.take(220)
                            userEditedDetails = true
                        },
                        placeholder = "IRAC / FRAC Group or N/A",
                        modifier = Modifier.fillMaxWidth().testTag("product_moa_input")
                    )

                    ProductLabeledField(
                        label = "Composition",
                        value = composition,
                        onValueChange = {
                            composition = it.take(280)
                            userEditedDetails = true
                        },
                        placeholder = "Active Ingredient % Formulation or N/A",
                        singleLine = false,
                        modifier = Modifier.fillMaxWidth().testTag("product_composition_input")
                    )

                    ProductLabeledField(
                        label = "Recommended Crops",
                        value = recommendedCrops,
                        onValueChange = {
                            recommendedCrops = it.take(280)
                            userEditedDetails = true
                        },
                        placeholder = "Grapes, Pomegranate, Cotton, Tomato...",
                        singleLine = false,
                        modifier = Modifier.fillMaxWidth().testTag("product_crops_input")
                    )

                    ProductLabeledField(
                        label = "Target Pest / Disease",
                        value = targetPest,
                        onValueChange = {
                            targetPest = it.take(280)
                            userEditedDetails = true
                        },
                        placeholder = "Downy Mildew, Thrips, Borer...",
                        singleLine = false,
                        modifier = Modifier.fillMaxWidth().testTag("product_pest_input")
                    )
                }
            }

            // Card 3: Compact 2x2 Official Dosages Grid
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
                        text = "OFFICIAL DOSAGES (N/A IF NOT APPLICABLE)",
                        fontSize = 10.5.sp,
                        fontWeight = FontWeight.Bold,
                        color = accent
                    )
                    Row(horizontalArrangement = Arrangement.spacedBy(6.dp), modifier = Modifier.fillMaxWidth()) {
                        ProductLabeledField(
                            label = "Spray Dose",
                            value = sprayDose,
                            onValueChange = {
                                sprayDose = it.take(140)
                                userEditedDetails = true
                            },
                            placeholder = "e.g. 0.4 ml/ltr or N/A",
                            singleLine = false,
                            modifier = Modifier.weight(1f).testTag("product_spray_dose_input")
                        )
                        ProductLabeledField(
                            label = "Drip Dose",
                            value = dripDose,
                            onValueChange = {
                                dripDose = it.take(140)
                                userEditedDetails = true
                            },
                            placeholder = "e.g. 1 L/acre or N/A",
                            singleLine = false,
                            modifier = Modifier.weight(1f).testTag("product_drip_dose_input")
                        )
                    }
                    Row(horizontalArrangement = Arrangement.spacedBy(6.dp), modifier = Modifier.fillMaxWidth()) {
                        ProductLabeledField(
                            label = "Drenching Dose",
                            value = drenchingDose,
                            onValueChange = {
                                drenchingDose = it.take(140)
                                userEditedDetails = true
                            },
                            placeholder = "e.g. 1 ml/ltr or N/A",
                            singleLine = false,
                            modifier = Modifier.weight(1f).testTag("product_drench_dose_input")
                        )
                        ProductLabeledField(
                            label = "Basal Dose",
                            value = basalDose,
                            onValueChange = {
                                basalDose = it.take(140)
                                userEditedDetails = true
                            },
                            placeholder = "e.g. 5 kg/acre or N/A",
                            singleLine = false,
                            modifier = Modifier.weight(1f).testTag("product_basal_dose_input")
                        )
                    }
                }
            }

            // Card 4: Schedule Compatibility & Pack Info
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
                        text = "SCHEDULE & PACK INFO (OPTIONAL)",
                        fontSize = 10.5.sp,
                        fontWeight = FontWeight.Bold,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    Row(horizontalArrangement = Arrangement.spacedBy(6.dp), modifier = Modifier.fillMaxWidth()) {
                        ProductLabeledField(
                            label = "Sched. Dose",
                            value = defaultDose,
                            onValueChange = { defaultDose = it.take(24) },
                            placeholder = "0.4",
                            modifier = Modifier.weight(0.75f)
                        )
                        Column(modifier = Modifier.weight(0.85f)) {
                            Text(
                                text = "Unit",
                                fontSize = 10.sp,
                                fontWeight = FontWeight.Bold,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                modifier = Modifier.padding(start = 2.dp, bottom = 2.dp)
                            )
                            SearchableSelectTextField(
                                label = "Unit",
                                value = defaultUnit,
                                options = AgriCatalog.doseUnits,
                                onValueSelected = { defaultUnit = it },
                                onManualChange = { defaultUnit = it.take(20) },
                                modifier = Modifier.fillMaxWidth()
                            )
                        }
                        ProductLabeledField(
                            label = "Pack Size",
                            value = packSize,
                            onValueChange = { packSize = it.take(30) },
                            placeholder = "150 ml",
                            modifier = Modifier.weight(0.8f)
                        )
                        ProductLabeledField(
                            label = "MRP ₹",
                            value = mrpInr,
                            onValueChange = { mrpInr = it.filter { c -> c.isDigit() || c == '.' }.take(10) },
                            placeholder = "₹",
                            keyboardType = KeyboardType.Decimal,
                            modifier = Modifier.weight(0.6f)
                        )
                    }
                    ProductLabeledField(
                        label = "Usage Tip / Precaution",
                        value = tip,
                        onValueChange = { tip = it.take(200) },
                        placeholder = "Optional official precaution",
                        modifier = Modifier.fillMaxWidth()
                    )
                }
            }
        }
    }
}

@Composable
private fun ProductLabeledField(
    label: String,
    value: String,
    onValueChange: (String) -> Unit,
    placeholder: String,
    modifier: Modifier = Modifier,
    isError: Boolean = false,
    singleLine: Boolean = true,
    keyboardType: KeyboardType = KeyboardType.Text,
    imeAction: ImeAction = ImeAction.Next,
    onImeAction: (() -> Unit)? = null
) {
    var isFocused by remember { mutableStateOf(false) }
    val borderColor = when {
        isError -> MaterialTheme.colorScheme.error
        isFocused -> Color(0xFFD97706)
        else -> MaterialTheme.colorScheme.outline.copy(alpha = 0.48f)
    }
    val borderWidth = if (isFocused || isError) 1.5.dp else 1.dp

    Column(modifier = modifier) {
        Text(
            text = label,
            fontSize = 10.sp,
            fontWeight = FontWeight.Bold,
            color = if (isError) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.onSurfaceVariant,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.padding(start = 2.dp, bottom = 2.dp)
        )
        Surface(
            shape = RoundedCornerShape(10.dp),
            color = MaterialTheme.colorScheme.surface,
            border = BorderStroke(borderWidth, borderColor),
            modifier = Modifier
                .fillMaxWidth()
                .defaultMinSize(minHeight = 36.dp)
        ) {
            Box(
                contentAlignment = Alignment.CenterStart,
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 9.dp, vertical = 7.dp)
            ) {
                BasicTextField(
                    value = value,
                    onValueChange = onValueChange,
                    singleLine = singleLine,
                    maxLines = if (singleLine) 1 else 3,
                    keyboardOptions = KeyboardOptions(
                        keyboardType = keyboardType,
                        capitalization = if (keyboardType == KeyboardType.Text) {
                            KeyboardCapitalization.Words
                        } else {
                            KeyboardCapitalization.None
                        },
                        imeAction = imeAction
                    ),
                    keyboardActions = KeyboardActions(
                        onSearch = { onImeAction?.invoke() },
                        onDone = { onImeAction?.invoke() }
                    ),
                    textStyle = TextStyle(
                        fontSize = 13.sp,
                        lineHeight = 16.sp,
                        fontWeight = if (value.equals("N/A", ignoreCase = true)) FontWeight.Normal else FontWeight.Bold,
                        color = if (value.equals("N/A", ignoreCase = true)) {
                            MaterialTheme.colorScheme.onSurfaceVariant
                        } else {
                            MaterialTheme.colorScheme.onSurface
                        }
                    ),
                    cursorBrush = SolidColor(Color(0xFFD97706)),
                    modifier = Modifier
                        .fillMaxWidth()
                        .onFocusChanged { isFocused = it.isFocused },
                    decorationBox = { innerTextField ->
                        Box(contentAlignment = Alignment.CenterStart) {
                            if (value.isEmpty()) {
                                Text(
                                    text = placeholder,
                                    fontSize = 12.sp,
                                    lineHeight = 15.sp,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.65f),
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                            innerTextField()
                        }
                    }
                )
            }
        }
    }
}

// ============================================================================
// SHARED COMPACT UI BUILDING BLOCKS
// ============================================================================

@Composable
private fun CompactEditorTopBar(
    title: String,
    accent: Color,
    onCancel: () -> Unit,
    onDelete: (() -> Unit)?,
    onSave: () -> Unit,
    saveTag: String
) {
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
            IconButton(onClick = onCancel, modifier = Modifier.size(36.dp)) {
                Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Back", modifier = Modifier.size(20.dp))
            }
            Text(
                text = title,
                style = MaterialTheme.typography.titleSmall,
                fontWeight = FontWeight.Bold,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.weight(1f)
            )
            if (onDelete != null) {
                IconButton(onClick = onDelete, modifier = Modifier.size(32.dp)) {
                    Icon(
                        DurvaIcons.DeleteOutline,
                        contentDescription = "Delete",
                        tint = MaterialTheme.colorScheme.error,
                        modifier = Modifier.size(18.dp)
                    )
                }
            }
            TextButton(
                onClick = onCancel,
                contentPadding = PaddingValues(horizontal = 8.dp, vertical = 2.dp),
                modifier = Modifier.height(32.dp)
            ) {
                Text("Cancel", fontSize = 12.5.sp, color = MaterialTheme.colorScheme.error)
            }
            Button(
                onClick = onSave,
                colors = ButtonDefaults.buttonColors(containerColor = accent),
                shape = RoundedCornerShape(9.dp),
                contentPadding = PaddingValues(horizontal = 12.dp, vertical = 2.dp),
                modifier = Modifier.height(32.dp).testTag(saveTag)
            ) {
                Text("Save", fontSize = 12.5.sp, fontWeight = FontWeight.Bold)
            }
        }
    }
}

@Composable
private fun CompactPhotoCircleButton(
    photoUri: String,
    accent: Color,
    onClick: () -> Unit,
    testTag: String
) {
    AnimatedPhotoUploadAvatar(
        photoUri = photoUri,
        accent = accent,
        onClick = onClick,
        testTag = testTag,
        size = 60.dp
    )
}

@Composable
private fun CompactDirectoryCard(
    title: String,
    subtitle: String,
    photoUri: String,
    accent: Color,
    phone: String,
    singleLineFitTitle: Boolean = false,
    onClick: () -> Unit,
    onCall: () -> Unit,
    onWhatsApp: () -> Unit,
    testTag: String
) {
    Card(
        shape = RoundedCornerShape(14.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.55f)),
        elevation = CardDefaults.cardElevation(defaultElevation = 1.dp),
        modifier = Modifier
            .fillMaxWidth()
            .clickable(onClick = onClick)
            .testTag(testTag)
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(10.dp),
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 10.dp, vertical = 9.dp)
        ) {
            if (photoUri.isNotBlank()) {
                AsyncImage(
                    model = photoUri,
                    contentDescription = title,
                    contentScale = ContentScale.Crop,
                    modifier = Modifier.size(42.dp).clip(CircleShape)
                )
            } else {
                Box(
                    contentAlignment = Alignment.Center,
                    modifier = Modifier
                        .size(42.dp)
                        .clip(CircleShape)
                        .background(accent.copy(alpha = 0.14f))
                ) {
                    Text(
                        text = title.take(1).uppercase(Locale.getDefault()),
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Bold,
                        color = accent
                    )
                }
            }
            Column(modifier = Modifier.weight(1f)) {
                if (singleLineFitTitle) {
                    var titleFontSize by remember(title) { mutableStateOf(14.5f) }
                    Text(
                        text = title,
                        fontSize = titleFontSize.sp,
                        lineHeight = (titleFontSize + 3.5f).sp,
                        fontWeight = FontWeight.Bold,
                        color = MaterialTheme.colorScheme.onSurface,
                        maxLines = 1,
                        softWrap = false,
                        overflow = TextOverflow.Ellipsis,
                        onTextLayout = { layoutResult ->
                            if (layoutResult.hasVisualOverflow && titleFontSize > 9.5f) {
                                titleFontSize = (titleFontSize - 0.5f).coerceAtLeast(9.5f)
                            }
                        }
                    )
                } else {
                    Text(
                        text = title,
                        fontSize = 14.5.sp,
                        fontWeight = FontWeight.Bold,
                        color = MaterialTheme.colorScheme.onSurface,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
                if (subtitle.isNotBlank()) {
                    Text(
                        text = subtitle,
                        fontSize = 12.sp,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                Surface(
                    shape = CircleShape,
                    color = accent.copy(alpha = 0.14f),
                    modifier = Modifier.size(34.dp).clickable(onClick = onCall)
                ) {
                    Box(contentAlignment = Alignment.Center) {
                        Icon(
                            imageVector = Icons.Filled.Phone,
                            contentDescription = "Call $phone",
                            tint = accent,
                            modifier = Modifier.size(18.dp)
                        )
                    }
                }
                Surface(
                    shape = CircleShape,
                    color = Color(0xFF25D366),
                    modifier = Modifier.size(34.dp).clickable(onClick = onWhatsApp)
                ) {
                    Box(contentAlignment = Alignment.Center) {
                        Icon(
                            imageVector = DurvaIcons.WhatsApp,
                            contentDescription = "WhatsApp $phone",
                            tint = Color.White,
                            modifier = Modifier.size(18.dp)
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun CompactAddressCard(
    country: String,
    onCountryChange: (String) -> Unit,
    state: String,
    onStateChange: (String) -> Unit,
    district: String,
    onDistrictChange: (String) -> Unit,
    taluka: String,
    onTalukaChange: (String) -> Unit,
    village: String,
    onVillageChange: (String) -> Unit,
    pinCode: String,
    onPinCodeChange: (String) -> Unit,
    latitude: Double,
    longitude: Double,
    gpsLoading: Boolean,
    gpsHasFix: Boolean,
    gpsErrorMsg: String?,
    onGpsClick: () -> Unit
) {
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
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(6.dp),
                modifier = Modifier.fillMaxWidth()
            ) {
                Text(
                    text = "ADDRESS",
                    style = MaterialTheme.typography.labelMedium,
                    fontWeight = FontWeight.Bold,
                    color = MaterialTheme.colorScheme.primary
                )
                val gpsText = when {
                    gpsLoading -> "Detecting GPS..."
                    gpsErrorMsg != null -> gpsErrorMsg
                    gpsHasFix -> "GPS ${String.format(Locale.US, "%.4f, %.4f", latitude, longitude)}"
                    else -> "Tap GPS icon to auto-fill"
                }
                Surface(
                    shape = RoundedCornerShape(8.dp),
                    color = when {
                        gpsErrorMsg != null -> MaterialTheme.colorScheme.errorContainer.copy(alpha = 0.6f)
                        gpsHasFix -> Color(0xFF15803D).copy(alpha = 0.1f)
                        else -> MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.55f)
                    },
                    modifier = Modifier.weight(1f)
                ) {
                    Text(
                        text = gpsText,
                        fontSize = 11.sp,
                        lineHeight = 13.sp,
                        fontWeight = if (gpsHasFix) FontWeight.SemiBold else FontWeight.Normal,
                        color = when {
                            gpsErrorMsg != null -> MaterialTheme.colorScheme.error
                            gpsHasFix -> Color(0xFF15803D)
                            else -> MaterialTheme.colorScheme.onSurfaceVariant
                        },
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
                    )
                }
                Surface(
                    shape = CircleShape,
                    color = Color(0xFF1D4ED8),
                    modifier = Modifier.size(34.dp).clickable(enabled = !gpsLoading, onClick = onGpsClick)
                ) {
                    Box(contentAlignment = Alignment.Center) {
                        if (gpsLoading) {
                            CircularProgressIndicator(color = Color.White, strokeWidth = 2.dp, modifier = Modifier.size(16.dp))
                        } else {
                            Icon(DurvaIcons.MyLocation, contentDescription = "GPS Auto-fill", tint = Color.White, modifier = Modifier.size(18.dp))
                        }
                    }
                }
            }

            Row(horizontalArrangement = Arrangement.spacedBy(6.dp), modifier = Modifier.fillMaxWidth()) {
                CompactFormField(value = country, onValueChange = onCountryChange, label = "Country", modifier = Modifier.weight(1f))
                CompactFormField(value = state, onValueChange = onStateChange, label = "State", modifier = Modifier.weight(1f))
            }
            Row(horizontalArrangement = Arrangement.spacedBy(6.dp), modifier = Modifier.fillMaxWidth()) {
                SearchableSelectTextField(
                    label = "District",
                    value = district,
                    options = AgriCatalog.maharashtraDistricts,
                    onValueSelected = onDistrictChange,
                    onManualChange = onDistrictChange,
                    modifier = Modifier.weight(1f)
                )
                SearchableSelectTextField(
                    label = "Taluka",
                    value = taluka,
                    options = AgriCatalog.talukasForDistrict(district),
                    onValueSelected = onTalukaChange,
                    onManualChange = onTalukaChange,
                    modifier = Modifier.weight(1f)
                )
            }
            Row(horizontalArrangement = Arrangement.spacedBy(6.dp), modifier = Modifier.fillMaxWidth()) {
                SearchableSelectTextField(
                    label = "Village",
                    value = village,
                    options = AgriCatalog.villagesForTaluka(taluka),
                    onValueSelected = onVillageChange,
                    onManualChange = onVillageChange,
                    modifier = Modifier.weight(1.35f)
                )
                CompactFormField(
                    value = pinCode,
                    onValueChange = onPinCodeChange,
                    label = "PIN Code",
                    keyboardType = KeyboardType.Number,
                    modifier = Modifier.weight(0.85f)
                )
            }
        }
    }
}

@Composable
private fun EntityDetailDialog(
    title: String,
    subtitle: String,
    photoUri: String,
    accent: Color,
    details: List<Pair<String, String>>,
    showCallAndWhatsApp: Boolean,
    onCall: () -> Unit,
    onWhatsApp: () -> Unit,
    onEdit: () -> Unit,
    onDelete: () -> Unit,
    onDismiss: () -> Unit
) {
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
                modifier = Modifier
                    .padding(14.dp)
                    .verticalScroll(rememberScrollState())
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    if (photoUri.isNotBlank()) {
                        AsyncImage(
                            model = photoUri,
                            contentDescription = title,
                            contentScale = ContentScale.Crop,
                            modifier = Modifier.size(50.dp).clip(CircleShape)
                        )
                    } else {
                        Box(
                            contentAlignment = Alignment.Center,
                            modifier = Modifier
                                .size(50.dp)
                                .clip(CircleShape)
                                .background(accent.copy(alpha = 0.14f))
                        ) {
                            Text(
                                text = title.take(1).uppercase(Locale.getDefault()),
                                style = MaterialTheme.typography.titleLarge,
                                fontWeight = FontWeight.Bold,
                                color = accent
                            )
                        }
                    }
                    Column(modifier = Modifier.weight(1f)) {
                        Text(text = title, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                        if (subtitle.isNotBlank()) {
                            Text(text = subtitle, fontSize = 12.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        }
                    }
                    IconButton(onClick = onDismiss, modifier = Modifier.size(32.dp)) {
                        Icon(Icons.Filled.Close, contentDescription = "Close")
                    }
                }

                HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.45f))

                details.forEach { (k, v) ->
                    Row(horizontalArrangement = Arrangement.spacedBy(6.dp), modifier = Modifier.fillMaxWidth()) {
                        Text(text = "$k:", fontSize = 12.sp, fontWeight = FontWeight.Bold, color = accent)
                        Text(text = v, fontSize = 12.5.sp, modifier = Modifier.weight(1f))
                    }
                }

                HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.45f))

                if (showCallAndWhatsApp) {
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                        OutlinedButton(onClick = onCall, modifier = Modifier.weight(1f)) {
                            Icon(Icons.Filled.Phone, contentDescription = null, modifier = Modifier.size(16.dp))
                            Spacer(Modifier.width(4.dp))
                            Text("Call", fontSize = 12.5.sp)
                        }
                        Button(
                            onClick = onWhatsApp,
                            colors = ButtonDefaults.buttonColors(containerColor = Color(0xFF25D366)),
                            modifier = Modifier.weight(1f)
                        ) {
                            Icon(DurvaIcons.WhatsApp, contentDescription = null, modifier = Modifier.size(16.dp))
                            Spacer(Modifier.width(4.dp))
                            Text("WhatsApp", fontSize = 12.5.sp)
                        }
                    }
                }

                Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                    Button(
                        onClick = onEdit,
                        colors = ButtonDefaults.buttonColors(containerColor = accent),
                        modifier = Modifier.weight(1f)
                    ) {
                        Icon(Icons.Filled.Edit, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(Modifier.width(4.dp))
                        Text("Edit Form")
                    }
                    OutlinedButton(
                        onClick = onDelete,
                        border = BorderStroke(1.dp, MaterialTheme.colorScheme.error),
                        modifier = Modifier.weight(1f)
                    ) {
                        Icon(
                            DurvaIcons.DeleteOutline,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.error,
                            modifier = Modifier.size(16.dp)
                        )
                        Spacer(Modifier.width(4.dp))
                        Text("Delete", color = MaterialTheme.colorScheme.error)
                    }
                }
            }
        }
    }
}

@Composable
private fun PhotoSourceChooserDialog(
    title: String,
    accent: Color,
    onDismiss: () -> Unit,
    onCamera: () -> Unit,
    onGallery: () -> Unit
) {
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(title) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Button(
                    onClick = onCamera,
                    colors = ButtonDefaults.buttonColors(containerColor = accent),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Icon(DurvaIcons.PhotoCamera, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(Modifier.width(8.dp))
                    Text("Camera Photo")
                }
                OutlinedButton(onClick = onGallery, modifier = Modifier.fillMaxWidth()) {
                    Text("Upload from Gallery")
                }
            }
        },
        confirmButton = {
            TextButton(onClick = onDismiss) { Text("Close") }
        }
    )
}

@Composable
private fun EmptyModuleCard(
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    accent: Color,
    title: String,
    hint: String
) {
    Card(
        shape = RoundedCornerShape(16.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(
            horizontalAlignment = Alignment.CenterHorizontally,
            modifier = Modifier.fillMaxWidth().padding(24.dp)
        ) {
            Icon(imageVector = icon, contentDescription = null, tint = accent, modifier = Modifier.size(42.dp))
            Spacer(Modifier.height(8.dp))
            Text(text = title, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.SemiBold)
            Spacer(Modifier.height(4.dp))
            Text(text = hint, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
    }
}
