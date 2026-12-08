package com.example.ui.screens

import android.Manifest
import android.annotation.SuppressLint
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.location.Address
import android.location.Geocoder
import android.net.Uri
import android.os.Build
import android.widget.Toast
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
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
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.KeyboardArrowDown
import androidx.compose.material.icons.filled.LocationOn
import androidx.compose.material.icons.filled.Person
import androidx.compose.material.icons.filled.Phone
import androidx.compose.material.icons.filled.Search
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.DatePicker
import androidx.compose.material3.DatePickerDialog
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberDatePickerState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableDoubleStateOf
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.scale
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import androidx.core.content.ContextCompat
import androidx.core.content.FileProvider
import coil.compose.AsyncImage
import com.example.data.local.CachedFarmerEntity
import com.example.model.AgriCatalog
import com.example.model.ConsultingJsonCodec
import com.example.model.FarmerCropItem
import com.example.model.formatLocationHierarchy
import com.example.model.todayIsoDate
import com.example.ui.components.DurvaIcons
import com.example.util.StorageOptimizer
import com.google.android.gms.location.LocationServices
import com.google.android.gms.location.Priority
import com.google.android.gms.tasks.CancellationTokenSource
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.suspendCancellableCoroutine
import kotlinx.coroutines.tasks.await
import kotlinx.coroutines.withContext
import java.io.File
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import java.util.UUID
import kotlin.coroutines.resume
import kotlin.random.Random

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun FarmersSection(
    farmers: List<CachedFarmerEntity>,
    savedDealers: List<String> = emptyList(),
    startInAddMode: Boolean = false,
    onConsumedStartAddMode: () -> Unit = {},
    onBack: () -> Unit,
    onSaveFarmer: (
        existingId: String?,
        fullName: String,
        mobileNumber: String,
        portalPin: String,
        photoUri: String,
        country: String,
        state: String,
        district: String,
        taluka: String,
        village: String,
        pinCode: String,
        latitude: Double,
        longitude: Double,
        dealerName: String,
        dealerOwner: String,
        dealerPhone: String,
        crops: List<FarmerCropItem>
    ) -> Unit,
    onDeleteFarmer: (String) -> Unit,
    onExportFarmersPdf: (List<CachedFarmerEntity>) -> Unit,
    onOpenFarmerSchedule: (String) -> Unit,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    var searchQuery by remember { mutableStateOf("") }
    var editingFarmer by remember { mutableStateOf<CachedFarmerEntity?>(null) }
    var showEditor by remember(startInAddMode) {
        mutableStateOf(startInAddMode)
    }
    var deleteConfirmTarget by remember { mutableStateOf<CachedFarmerEntity?>(null) }

    if (showEditor) {
        BackHandler {
            showEditor = false
            editingFarmer = null
            onConsumedStartAddMode()
        }
        FarmerEditorScreen(
            initialFarmer = editingFarmer,
            savedDealers = savedDealers,
            onCancel = {
                showEditor = false
                editingFarmer = null
                onConsumedStartAddMode()
            },
            onDelete = editingFarmer?.let { existing ->
                { deleteConfirmTarget = existing }
            },
            onSave = { fullName, mobile, pin, photo, country, state, district, taluka, village, pinCode, lat, lng, dealerName, dealerOwner, dealerPhone, crops ->
                onSaveFarmer(
                    editingFarmer?.id,
                    fullName,
                    mobile,
                    pin,
                    photo,
                    country,
                    state,
                    district,
                    taluka,
                    village,
                    pinCode,
                    lat,
                    lng,
                    dealerName,
                    dealerOwner,
                    dealerPhone,
                    crops
                )
                showEditor = false
                editingFarmer = null
                onConsumedStartAddMode()
            },
            modifier = modifier
        )
    } else {
        BackHandler { onBack() }

    val filteredFarmers = remember(farmers, searchQuery) {
        val q = searchQuery.trim().lowercase(Locale.getDefault())
        if (q.isEmpty()) farmers
        else farmers.filter { f ->
            f.fullName.lowercase(Locale.getDefault()).contains(q) ||
                f.village.lowercase(Locale.getDefault()).contains(q) ||
                f.taluka.lowercase(Locale.getDefault()).contains(q) ||
                f.district.lowercase(Locale.getDefault()).contains(q) ||
                f.dealerName.lowercase(Locale.getDefault()).contains(q) ||
                f.mobileNumber.contains(q)
        }
    }

    Column(modifier = modifier.fillMaxSize()) {
        Spacer(Modifier.height(8.dp))
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(6.dp),
            modifier = Modifier.fillMaxWidth()
        ) {
            IconButton(
                onClick = onBack,
                modifier = Modifier.testTag("farmers_back_button")
            ) {
                Icon(
                    imageVector = Icons.AutoMirrored.Filled.ArrowBack,
                    contentDescription = "Back to Consulting modules"
                )
            }
            Text(
                text = "Farmer List (${filteredFarmers.size})",
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.Bold,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.weight(1f)
            )
            OutlinedButton(
                onClick = { onExportFarmersPdf(filteredFarmers) },
                contentPadding = PaddingValues(horizontal = 10.dp, vertical = 6.dp),
                modifier = Modifier.testTag("farmers_pdf_button")
            ) {
                Icon(
                    imageVector = DurvaIcons.PictureAsPdf,
                    contentDescription = "Export Farmer List PDF",
                    modifier = Modifier.size(16.dp)
                )
                Spacer(Modifier.width(4.dp))
                Text("PDF", style = MaterialTheme.typography.labelMedium)
            }
            Button(
                onClick = {
                    editingFarmer = null
                    showEditor = true
                },
                colors = ButtonDefaults.buttonColors(containerColor = Color(0xFF15803D)),
                contentPadding = PaddingValues(horizontal = 12.dp, vertical = 6.dp),
                modifier = Modifier.testTag("add_farmer_button")
            ) {
                Icon(
                    imageVector = Icons.Filled.Add,
                    contentDescription = "Add Farmer",
                    modifier = Modifier.size(16.dp)
                )
                Spacer(Modifier.width(4.dp))
                Text("ADD FARMER", style = MaterialTheme.typography.labelMedium)
            }
        }

        Spacer(Modifier.height(8.dp))

        OutlinedTextField(
            value = searchQuery,
            onValueChange = { searchQuery = it },
            placeholder = { Text("Search name, village, or dealer...") },
            leadingIcon = { Icon(Icons.Filled.Search, contentDescription = null) },
            trailingIcon = {
                if (searchQuery.isNotBlank()) {
                    IconButton(onClick = { searchQuery = "" }) {
                        Icon(Icons.Filled.Close, contentDescription = "Clear search")
                    }
                }
            },
            singleLine = true,
            shape = RoundedCornerShape(14.dp),
            modifier = Modifier
                .fillMaxWidth()
                .testTag("farmer_search_input")
        )

        Spacer(Modifier.height(10.dp))

        if (filteredFarmers.isEmpty()) {
            Card(
                shape = RoundedCornerShape(16.dp),
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(
                    horizontalAlignment = Alignment.CenterHorizontally,
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(24.dp)
                ) {
                    Icon(
                        imageVector = Icons.Filled.Person,
                        contentDescription = null,
                        tint = Color(0xFF15803D),
                        modifier = Modifier.size(44.dp)
                    )
                    Spacer(Modifier.height(8.dp))
                    Text(
                        text = if (farmers.isEmpty()) "No Farmers Added Yet" else "No matching farmers found",
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.SemiBold
                    )
                    Spacer(Modifier.height(4.dp))
                    Text(
                        text = "Tap + ADD FARMER to register a farmer.",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }
        } else {
            LazyColumn(
                contentPadding = PaddingValues(bottom = 80.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp),
                modifier = Modifier.fillMaxSize()
            ) {
                items(filteredFarmers, key = { it.id }) { farmer ->
                    val shortAddress = remember(
                        farmer.country,
                        farmer.state,
                        farmer.district,
                        farmer.taluka,
                        farmer.village,
                        farmer.pinCode
                    ) {
                        formatLocationHierarchy(
                            country = farmer.country,
                            state = farmer.state,
                            district = farmer.district,
                            taluka = farmer.taluka,
                            village = farmer.village,
                            pinCode = farmer.pinCode
                        )
                    }
                    Card(
                        shape = RoundedCornerShape(14.dp),
                        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.55f)),
                        elevation = CardDefaults.cardElevation(defaultElevation = 1.dp),
                        modifier = Modifier
                            .fillMaxWidth()
                            .clickable {
                                editingFarmer = farmer
                                showEditor = true
                            }
                            .testTag("farmer_card_${farmer.id}")
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(10.dp),
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 10.dp, vertical = 8.dp)
                        ) {
                            if (farmer.photoUri.isNotBlank()) {
                                AsyncImage(
                                    model = farmer.photoUri,
                                    contentDescription = farmer.fullName,
                                    contentScale = ContentScale.Crop,
                                    modifier = Modifier
                                        .size(42.dp)
                                        .clip(CircleShape)
                                )
                            } else {
                                Box(
                                    contentAlignment = Alignment.Center,
                                    modifier = Modifier
                                        .size(42.dp)
                                        .clip(CircleShape)
                                        .background(Color(0xFF15803D).copy(alpha = 0.14f))
                                ) {
                                    Text(
                                        text = farmer.fullName.take(1).uppercase(Locale.getDefault()),
                                        style = MaterialTheme.typography.titleMedium,
                                        fontWeight = FontWeight.Bold,
                                        color = Color(0xFF15803D)
                                    )
                                }
                            }

                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = farmer.fullName,
                                    fontSize = 14.5.sp,
                                    lineHeight = 18.sp,
                                    fontWeight = FontWeight.Bold,
                                    color = MaterialTheme.colorScheme.onSurface,
                                    maxLines = 2
                                )
                                if (shortAddress.isNotBlank()) {
                                    Text(
                                        text = shortAddress,
                                        fontSize = 11.5.sp,
                                        lineHeight = 14.5.sp,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                        maxLines = 2,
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
                                    color = Color(0xFF15803D).copy(alpha = 0.14f),
                                    modifier = Modifier
                                        .size(34.dp)
                                        .clickable { openDialer(context, farmer.mobileNumber) }
                                        .testTag("call_farmer_${farmer.id}")
                                ) {
                                    Box(contentAlignment = Alignment.Center) {
                                        Icon(
                                            imageVector = Icons.Filled.Phone,
                                            contentDescription = "Call ${farmer.fullName}",
                                            tint = Color(0xFF15803D),
                                            modifier = Modifier.size(18.dp)
                                        )
                                    }
                                }
                                Surface(
                                    shape = CircleShape,
                                    color = Color(0xFF25D366),
                                    modifier = Modifier
                                        .size(34.dp)
                                        .clickable { openWhatsAppDirect(context, farmer.mobileNumber) }
                                        .testTag("whatsapp_farmer_${farmer.id}")
                                ) {
                                    Box(contentAlignment = Alignment.Center) {
                                        Icon(
                                            imageVector = DurvaIcons.WhatsApp,
                                            contentDescription = "WhatsApp ${farmer.fullName}",
                                            tint = Color.White,
                                            modifier = Modifier.size(18.dp)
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

    deleteConfirmTarget?.let { target ->
        AlertDialog(
            onDismissRequest = { deleteConfirmTarget = null },
            title = { Text("Delete Farmer?") },
            text = { Text("${target.fullName} will be safely archived (soft-deleted).") },
            confirmButton = {
                TextButton(
                    onClick = {
                        onDeleteFarmer(target.id)
                        deleteConfirmTarget = null
                        showEditor = false
                        editingFarmer = null
                        onConsumedStartAddMode()
                    }
                ) {
                    Text("Delete", color = MaterialTheme.colorScheme.error)
                }
            },
            dismissButton = {
                TextButton(onClick = { deleteConfirmTarget = null }) {
                    Text("Cancel")
                }
            }
        )
    }
}

internal fun openDialer(context: Context, rawPhone: String) {
    val clean = rawPhone.filter { it.isDigit() || it == '+' }
    if (clean.isBlank()) {
        Toast.makeText(context, "Phone number not saved", Toast.LENGTH_SHORT).show()
        return
    }
    runCatching {
        context.startActivity(Intent(Intent.ACTION_DIAL, Uri.parse("tel:$clean")))
    }.onFailure {
        Toast.makeText(context, "Unable to open Phone dialer", Toast.LENGTH_SHORT).show()
    }
}

internal fun openWhatsAppDirect(context: Context, rawPhone: String) {
    val digits = rawPhone.filter { it.isDigit() }
    if (digits.length < 7) {
        Toast.makeText(context, "Valid WhatsApp number not saved", Toast.LENGTH_SHORT).show()
        return
    }
    val e164 = when {
        digits.length == 10 -> "91$digits"
        digits.length == 11 && digits.startsWith("0") -> "91${digits.drop(1)}"
        else -> digits
    }
    val waUri = Uri.parse("whatsapp://send?phone=$e164")
    val personalIntent = Intent(Intent.ACTION_VIEW, waUri).apply { setPackage("com.whatsapp") }
    val businessIntent = Intent(Intent.ACTION_VIEW, waUri).apply { setPackage("com.whatsapp.w4b") }
    val fallbackIntent = Intent(Intent.ACTION_VIEW, waUri)
    runCatching { context.startActivity(personalIntent) }
        .recoverCatching { context.startActivity(businessIntent) }
        .recoverCatching { context.startActivity(fallbackIntent) }
        .onFailure {
            Toast.makeText(context, "WhatsApp is not installed on this device", Toast.LENGTH_SHORT).show()
        }
}

@Composable
private fun FarmerEditorScreen(
    initialFarmer: CachedFarmerEntity?,
    savedDealers: List<String>,
    onCancel: () -> Unit,
    onDelete: (() -> Unit)? = null,
    onSave: (
        fullName: String,
        mobileNumber: String,
        portalPin: String,
        photoUri: String,
        country: String,
        state: String,
        district: String,
        taluka: String,
        village: String,
        pinCode: String,
        latitude: Double,
        longitude: Double,
        dealerName: String,
        dealerOwner: String,
        dealerPhone: String,
        crops: List<FarmerCropItem>
    ) -> Unit,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val farmerKey = initialFarmer?.id ?: "__new__"

    var fullName by remember(farmerKey) { mutableStateOf(initialFarmer?.fullName ?: "") }
    var nameError by remember(farmerKey) { mutableStateOf(false) }
    var mobileNumber by remember(farmerKey) { mutableStateOf(initialFarmer?.mobileNumber ?: "") }
    var portalPin by remember(farmerKey) {
        mutableStateOf(
            initialFarmer?.portalPin?.takeIf { it.isNotBlank() }
                ?: Random.nextInt(100000, 999999).toString()
        )
    }
    var photoUri by remember(farmerKey) { mutableStateOf(initialFarmer?.photoUri ?: "") }
    var showPhotoSourceDialog by remember { mutableStateOf(false) }
    var pendingCameraUri by remember { mutableStateOf<Uri?>(null) }

    var country by remember(farmerKey) { mutableStateOf(initialFarmer?.country?.ifBlank { "India" } ?: "India") }
    var state by remember(farmerKey) { mutableStateOf(initialFarmer?.state?.ifBlank { "Maharashtra" } ?: "Maharashtra") }
    var district by remember(farmerKey) { mutableStateOf(initialFarmer?.district ?: "") }
    var taluka by remember(farmerKey) { mutableStateOf(initialFarmer?.taluka ?: "") }
    var village by remember(farmerKey) { mutableStateOf(initialFarmer?.village ?: "") }
    var pinCode by remember(farmerKey) { mutableStateOf(initialFarmer?.pinCode ?: "") }
    var latitude by remember(farmerKey) { mutableDoubleStateOf(initialFarmer?.latitude ?: 16.8524) }
    var longitude by remember(farmerKey) { mutableDoubleStateOf(initialFarmer?.longitude ?: 74.5815) }
    var gpsLoading by remember(farmerKey) { mutableStateOf(false) }
    var gpsHasFix by remember(farmerKey) { mutableStateOf(initialFarmer != null) }
    var gpsErrorMsg by remember(farmerKey) { mutableStateOf<String?>(null) }

    var dealerName by remember(farmerKey) { mutableStateOf(initialFarmer?.dealerName ?: "") }
    val dealerOwner = initialFarmer?.dealerOwner ?: ""
    val dealerPhone = initialFarmer?.dealerPhone ?: ""

    val crops = remember(farmerKey) {
        mutableStateListOf<FarmerCropItem>().apply {
            val decoded = ConsultingJsonCodec.decodeCrops(initialFarmer?.cropsJson)
            if (decoded.isEmpty()) {
                add(
                    FarmerCropItem(
                        cropName = AgriCatalog.crops.first(),
                        variety = AgriCatalog.varietiesForCrop(AgriCatalog.crops.first()).first(),
                        season = AgriCatalog.seasonsForCrop(AgriCatalog.crops.first()).first(),
                        areaAcres = "2",
                        pruningDateIso = todayIsoDate()
                    )
                )
            } else {
                addAll(decoded)
            }
        }
    }

    val galleryPickerLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.PickVisualMedia()
    ) { uri ->
        if (uri != null) {
            scope.launch {
                val compressed = StorageOptimizer.compressPhotoToCompactWebp(context, uri)
                photoUri = compressed ?: uri.toString()
            }
        }
    }

    val takePictureLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.TakePicture()
    ) { success ->
        val capturedUri = pendingCameraUri
        if (success && capturedUri != null) {
            scope.launch {
                val compressed = StorageOptimizer.compressPhotoToCompactWebp(context, capturedUri)
                photoUri = compressed ?: capturedUri.toString()
            }
        }
    }

    fun launchCameraCapture() {
        runCatching {
            val cameraDir = File(context.cacheDir, "camera").apply { mkdirs() }
            val photoFile = File(cameraDir, "cap_${UUID.randomUUID().toString().take(8)}.jpg")
            val uri = FileProvider.getUriForFile(
                context,
                "${context.packageName}.fileprovider",
                photoFile
            )
            pendingCameraUri = uri
            takePictureLauncher.launch(uri)
        }
    }

    val cameraPermissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission()
    ) { granted ->
        if (granted) {
            launchCameraCapture()
        } else {
            gpsErrorMsg = "Camera denied"
        }
    }

    fun executeGpsLookup() {
        gpsLoading = true
        gpsErrorMsg = null
        scope.launch {
            val result = fetchCurrentLocationAndAddress(context)
            gpsLoading = false
            if (result != null) {
                latitude = result.latitude
                longitude = result.longitude
                gpsHasFix = true
                country = result.country.ifBlank { "India" }
                state = result.state
                district = result.district
                taluka = result.taluka
                village = result.village
                pinCode = result.pinCode
            } else {
                gpsErrorMsg = "Turn on GPS"
            }
        }
    }

    val locationPermissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestMultiplePermissions()
    ) { grants ->
        val granted = (grants[Manifest.permission.ACCESS_FINE_LOCATION] == true) ||
            (grants[Manifest.permission.ACCESS_COARSE_LOCATION] == true)
        if (granted) {
            executeGpsLookup()
        } else {
            gpsErrorMsg = "GPS permission denied"
        }
    }

    val infiniteTransition = rememberInfiniteTransition(label = "add_crop_btn")
    val cropBtnScale by infiniteTransition.animateFloat(
        initialValue = 1f,
        targetValue = 1.04f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 900, easing = FastOutSlowInEasing),
            repeatMode = RepeatMode.Reverse
        ),
        label = "crop_btn_scale"
    )

    Column(
        modifier = modifier.fillMaxSize()
    ) {
        // Compact Top Header Bar: [<-] Add/Edit Farmer [Schedule] [Delete] [Cancel] [Save]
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
                IconButton(
                    onClick = onCancel,
                    modifier = Modifier.size(34.dp)
                ) {
                    Icon(
                        Icons.AutoMirrored.Filled.ArrowBack,
                        contentDescription = "Back",
                        modifier = Modifier.size(20.dp)
                    )
                }
                Text(
                    text = if (initialFarmer == null) "Add New Farmer" else "Edit Farmer",
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.Bold,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f)
                )
                if (onDelete != null) {
                    IconButton(
                        onClick = onDelete,
                        modifier = Modifier
                            .size(32.dp)
                            .testTag("editor_delete_farmer_button")
                    ) {
                        Icon(
                            DurvaIcons.DeleteOutline,
                            contentDescription = "Delete Farmer",
                            tint = MaterialTheme.colorScheme.error,
                            modifier = Modifier.size(18.dp)
                        )
                    }
                }
                TextButton(
                    onClick = onCancel,
                    contentPadding = PaddingValues(horizontal = 6.dp, vertical = 2.dp),
                    modifier = Modifier
                        .height(32.dp)
                        .testTag("cancel_farmer_button")
                ) {
                    Text("Cancel", fontSize = 12.sp, color = MaterialTheme.colorScheme.error)
                }
                Button(
                    onClick = {
                        if (fullName.isBlank()) {
                            nameError = true
                            return@Button
                        }
                        onSave(
                            fullName.trim(),
                            mobileNumber.trim(),
                            portalPin.trim(),
                            photoUri,
                            country.trim(),
                            state.trim(),
                            district.trim(),
                            taluka.trim(),
                            village.trim(),
                            pinCode.trim(),
                            latitude,
                            longitude,
                            dealerName.trim(),
                            dealerOwner,
                            dealerPhone,
                            crops.toList()
                        )
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = Color(0xFF15803D)),
                    shape = RoundedCornerShape(9.dp),
                    contentPadding = PaddingValues(horizontal = 12.dp, vertical = 2.dp),
                    modifier = Modifier
                        .height(32.dp)
                        .testTag("save_farmer_button")
                ) {
                    Text("Save", fontSize = 12.5.sp, fontWeight = FontWeight.Bold)
                }
            }
        }

        Column(
            modifier = Modifier
                .weight(1f)
                .verticalScroll(rememberScrollState())
                .padding(top = 6.dp, bottom = 14.dp),
            verticalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            // 1. Compact Identity Row: Animated Photo Icon on Left + Full Name / Mobile / Auto PIN on Right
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
                    AnimatedPhotoUploadAvatar(
                        photoUri = photoUri,
                        accent = Color(0xFF15803D),
                        onClick = { showPhotoSourceDialog = true },
                        testTag = "farmer_photo_icon_button"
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
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("farmer_fullname_input")
                        )

                        Row(horizontalArrangement = Arrangement.spacedBy(6.dp), modifier = Modifier.fillMaxWidth()) {
                            CompactFormField(
                                value = mobileNumber,
                                onValueChange = { mobileNumber = it.filter { ch -> ch.isDigit() || ch == '+' }.take(15) },
                                label = "Mobile",
                                keyboardType = KeyboardType.Phone,
                                modifier = Modifier
                                    .weight(1.25f)
                                    .testTag("farmer_mobile_input")
                            )
                            CompactFormField(
                                value = portalPin,
                                onValueChange = { portalPin = it.take(16) },
                                label = "PIN",
                                keyboardType = KeyboardType.Number,
                                modifier = Modifier
                                    .weight(0.95f)
                                    .testTag("farmer_pin_input")
                            )
                        }
                    }
                }
            }

            // 2. Compact ADDRESS Card: GPS Details inline right across from ADDRESS + inside-box Country/State/District/Taluka/Village/PIN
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

                        val gpsSummaryText = when {
                            gpsLoading -> "Detecting GPS..."
                            gpsErrorMsg != null -> gpsErrorMsg!!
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
                                text = gpsSummaryText,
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
                            modifier = Modifier
                                .size(34.dp)
                                .clickable(enabled = !gpsLoading) {
                                    val fineGranted = ContextCompat.checkSelfPermission(
                                        context, Manifest.permission.ACCESS_FINE_LOCATION
                                    ) == PackageManager.PERMISSION_GRANTED
                                    val coarseGranted = ContextCompat.checkSelfPermission(
                                        context, Manifest.permission.ACCESS_COARSE_LOCATION
                                    ) == PackageManager.PERMISSION_GRANTED
                                    if (fineGranted || coarseGranted) {
                                        executeGpsLookup()
                                    } else {
                                        locationPermissionLauncher.launch(
                                            arrayOf(
                                                Manifest.permission.ACCESS_FINE_LOCATION,
                                                Manifest.permission.ACCESS_COARSE_LOCATION
                                            )
                                        )
                                    }
                                }
                                .testTag("farmer_gps_location_button")
                        ) {
                            Box(contentAlignment = Alignment.Center) {
                                if (gpsLoading) {
                                    CircularProgressIndicator(
                                        color = Color.White,
                                        strokeWidth = 2.dp,
                                        modifier = Modifier.size(16.dp)
                                    )
                                } else {
                                    Icon(
                                        DurvaIcons.MyLocation,
                                        contentDescription = "Auto-fill Address with GPS",
                                        tint = Color.White,
                                        modifier = Modifier.size(18.dp)
                                    )
                                }
                            }
                        }
                    }

                    Row(horizontalArrangement = Arrangement.spacedBy(6.dp), modifier = Modifier.fillMaxWidth()) {
                        CompactFormField(
                            value = country,
                            onValueChange = { country = it.take(60) },
                            label = "Country",
                            modifier = Modifier.weight(1f)
                        )
                        CompactFormField(
                            value = state,
                            onValueChange = { state = it.take(60) },
                            label = "State",
                            modifier = Modifier.weight(1f)
                        )
                    }

                    Row(horizontalArrangement = Arrangement.spacedBy(6.dp), modifier = Modifier.fillMaxWidth()) {
                        SearchableSelectTextField(
                            label = "District",
                            value = district,
                            options = AgriCatalog.maharashtraDistricts,
                            onValueSelected = { newDist -> district = newDist },
                            onManualChange = { district = it },
                            modifier = Modifier.weight(1f)
                        )
                        val talukaOptions = remember(district) { AgriCatalog.talukasForDistrict(district) }
                        SearchableSelectTextField(
                            label = "Taluka",
                            value = taluka,
                            options = talukaOptions,
                            onValueSelected = { newTaluka -> taluka = newTaluka },
                            onManualChange = { taluka = it },
                            modifier = Modifier.weight(1f)
                        )
                    }

                    val villageOptions = remember(taluka) { AgriCatalog.villagesForTaluka(taluka) }
                    Row(horizontalArrangement = Arrangement.spacedBy(6.dp), modifier = Modifier.fillMaxWidth()) {
                        SearchableSelectTextField(
                            label = "Village",
                            value = village,
                            options = villageOptions,
                            onValueSelected = { village = it },
                            onManualChange = { village = it },
                            modifier = Modifier.weight(1.35f)
                        )
                        CompactFormField(
                            value = pinCode,
                            onValueChange = { pinCode = it.filter { ch -> ch.isDigit() }.take(6) },
                            label = "PIN Code",
                            keyboardType = KeyboardType.Number,
                            modifier = Modifier
                                .weight(0.85f)
                                .testTag("farmer_pincode_input")
                        )
                    }
                }
            }

            // 3. DEALER Card: "Dealer" label cleanly INSIDE the selector box (no outer heading space wasted)
            Card(
                shape = RoundedCornerShape(12.dp),
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.55f)),
                modifier = Modifier.fillMaxWidth()
            ) {
                Box(modifier = Modifier.padding(8.dp)) {
                    SearchableSelectTextField(
                        label = "Dealer",
                        value = dealerName,
                        options = savedDealers,
                        onValueSelected = { dealerName = it },
                        onManualChange = { dealerName = it.take(120) },
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("farmer_dealer_input")
                    )
                }
            }

            // 4. Compact CROP DETAILS Card with Animated + ADD CROP pill and non-truncating fields
            Card(
                shape = RoundedCornerShape(12.dp),
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                border = BorderStroke(1.dp, Color(0xFF15803D).copy(alpha = 0.35f)),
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
                            text = "CROP DETAILS (${crops.size})",
                            style = MaterialTheme.typography.labelMedium,
                            fontWeight = FontWeight.Bold,
                            color = Color(0xFF15803D),
                            modifier = Modifier.weight(1f)
                        )
                        Box(
                            modifier = Modifier
                                .scale(cropBtnScale)
                                .clip(RoundedCornerShape(18.dp))
                                .background(
                                    Brush.horizontalGradient(
                                        colors = listOf(Color(0xFF15803D), Color(0xFF0D9488))
                                    )
                                )
                                .clickable {
                                    val defaultCrop = AgriCatalog.crops.first()
                                    crops.add(
                                        FarmerCropItem(
                                            cropName = defaultCrop,
                                            variety = AgriCatalog.varietiesForCrop(defaultCrop).first(),
                                            season = AgriCatalog.seasonsForCrop(defaultCrop).first(),
                                            areaAcres = "1",
                                            pruningDateIso = todayIsoDate()
                                        )
                                    )
                                }
                                .padding(horizontal = 10.dp, vertical = 5.dp)
                                .testTag("add_crop_row_button")
                        ) {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Icon(
                                    Icons.Filled.Add,
                                    contentDescription = "Add Crop",
                                    tint = Color.White,
                                    modifier = Modifier.size(15.dp)
                                )
                                Spacer(Modifier.width(3.dp))
                                Text(
                                    text = "ADD CROP",
                                    color = Color.White,
                                    style = MaterialTheme.typography.labelSmall,
                                    fontWeight = FontWeight.Bold
                                )
                            }
                        }
                    }

                    crops.forEachIndexed { index, item ->
                        CompactCropRowCard(
                            index = index,
                            item = item,
                            canRemove = crops.size > 1,
                            onUpdate = { updated -> crops[index] = updated },
                            onRemove = { crops.removeAt(index) }
                        )
                    }
                }
            }
        }
    }

    if (showPhotoSourceDialog) {
        AlertDialog(
            onDismissRequest = { showPhotoSourceDialog = false },
            title = { Text("Farmer Photo") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Button(
                        onClick = {
                            showPhotoSourceDialog = false
                            val camGranted = ContextCompat.checkSelfPermission(
                                context, Manifest.permission.CAMERA
                            ) == PackageManager.PERMISSION_GRANTED
                            if (camGranted) {
                                launchCameraCapture()
                            } else {
                                cameraPermissionLauncher.launch(Manifest.permission.CAMERA)
                            }
                        },
                        colors = ButtonDefaults.buttonColors(containerColor = Color(0xFF15803D)),
                        modifier = Modifier.fillMaxWidth().testTag("photo_source_camera")
                    ) {
                        Icon(DurvaIcons.PhotoCamera, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(8.dp))
                        Text("Camera Photo")
                    }
                    OutlinedButton(
                        onClick = {
                            showPhotoSourceDialog = false
                            galleryPickerLauncher.launch(
                                PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)
                            )
                        },
                        modifier = Modifier.fillMaxWidth().testTag("photo_source_gallery")
                    ) {
                        Text("Upload from Gallery")
                    }
                }
            },
            confirmButton = {
                TextButton(onClick = { showPhotoSourceDialog = false }) { Text("Close") }
            }
        )
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun CompactCropRowCard(
    index: Int,
    item: FarmerCropItem,
    canRemove: Boolean,
    onUpdate: (FarmerCropItem) -> Unit,
    onRemove: () -> Unit
) {
    var showDatePicker by remember { mutableStateOf(false) }

    Surface(
        shape = RoundedCornerShape(10.dp),
        color = Color(0xFFF0FDF4),
        border = BorderStroke(1.dp, Color(0xFF15803D).copy(alpha = 0.24f)),
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(
            verticalArrangement = Arrangement.spacedBy(5.dp),
            modifier = Modifier.padding(6.dp)
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier.fillMaxWidth()
            ) {
                Surface(
                    shape = RoundedCornerShape(6.dp),
                    color = Color(0xFF15803D).copy(alpha = 0.14f)
                ) {
                    Text(
                        text = "Crop #${index + 1}",
                        fontSize = 11.sp,
                        fontWeight = FontWeight.Bold,
                        color = Color(0xFF15803D),
                        modifier = Modifier.padding(horizontal = 7.dp, vertical = 2.dp)
                    )
                }
                Spacer(Modifier.weight(1f))
                if (canRemove) {
                    IconButton(
                        onClick = onRemove,
                        modifier = Modifier.size(22.dp)
                    ) {
                        Icon(
                            Icons.Filled.Close,
                            contentDescription = "Remove Crop",
                            tint = MaterialTheme.colorScheme.error,
                            modifier = Modifier.size(15.dp)
                        )
                    }
                }
            }

            Row(horizontalArrangement = Arrangement.spacedBy(6.dp), modifier = Modifier.fillMaxWidth()) {
                SearchableSelectTextField(
                    label = "Crop",
                    value = item.cropName,
                    options = AgriCatalog.crops,
                    onValueSelected = { newCrop ->
                        val defaultVar = AgriCatalog.varietiesForCrop(newCrop).firstOrNull().orEmpty()
                        val defaultSeason = AgriCatalog.seasonsForCrop(newCrop).firstOrNull().orEmpty()
                        onUpdate(
                            item.copy(
                                cropName = newCrop,
                                variety = defaultVar,
                                season = defaultSeason
                            )
                        )
                    },
                    onManualChange = { onUpdate(item.copy(cropName = it)) },
                    modifier = Modifier.weight(2.15f)
                )
                CompactFormField(
                    value = item.areaAcres,
                    onValueChange = { raw ->
                        val cleaned = raw.filter { it.isDigit() || it == '.' }.take(8)
                        onUpdate(item.copy(areaAcres = cleaned))
                    },
                    label = "Acres",
                    keyboardType = KeyboardType.Decimal,
                    modifier = Modifier.weight(0.75f)
                )
            }

            Row(horizontalArrangement = Arrangement.spacedBy(6.dp), modifier = Modifier.fillMaxWidth()) {
                SearchableSelectTextField(
                    label = "Variety",
                    value = item.variety,
                    options = AgriCatalog.varietiesForCrop(item.cropName),
                    onValueSelected = { onUpdate(item.copy(variety = it)) },
                    onManualChange = { onUpdate(item.copy(variety = it)) },
                    modifier = Modifier.weight(1f)
                )
                SearchableSelectTextField(
                    label = "Season",
                    value = item.season,
                    options = AgriCatalog.seasonsForCrop(item.cropName),
                    onValueSelected = { onUpdate(item.copy(season = it)) },
                    onManualChange = { onUpdate(item.copy(season = it)) },
                    modifier = Modifier.weight(1f)
                )
            }

            CompactFormField(
                value = item.pruningDateIso,
                onValueChange = {},
                label = "Planting / Pruning Date",
                readOnly = true,
                onClickWhenReadOnly = { showDatePicker = true },
                trailingIcon = {
                    Icon(
                        DurvaIcons.CalendarMonth,
                        contentDescription = "Pick Pruning Date",
                        tint = Color(0xFF15803D),
                        modifier = Modifier.size(18.dp)
                    )
                },
                modifier = Modifier.fillMaxWidth()
            )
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
                            onUpdate(item.copy(pruningDateIso = iso))
                        }
                        showDatePicker = false
                    }
                ) {
                    Text("OK")
                }
            },
            dismissButton = {
                TextButton(onClick = { showDatePicker = false }) {
                    Text("Cancel")
                }
            }
        ) {
            DatePicker(state = datePickerState)
        }
    }
}

/**
 * High-density bordered input: displays placeholder cleanly ONLY when empty,
 * and hides the placeholder immediately as soon as text is entered or focused.
 */
@Composable
internal fun CompactFormField(
    value: String,
    onValueChange: (String) -> Unit,
    label: String,
    modifier: Modifier = Modifier,
    keyboardType: KeyboardType = KeyboardType.Text,
    isError: Boolean = false,
    readOnly: Boolean = false,
    onClickWhenReadOnly: (() -> Unit)? = null,
    autoFitSingleLine: Boolean = false,
    trailingIcon: (@Composable () -> Unit)? = null
) {
    var isFocused by remember { mutableStateOf(false) }
    val resolvedFontSize = remember(value.length, autoFitSingleLine) {
        if (!autoFitSingleLine) 13.5.sp
        else when {
            value.length <= 26 -> 13.5.sp
            value.length <= 34 -> 12.2.sp
            value.length <= 44 -> 11.sp
            else -> 10.sp
        }
    }
    val borderColor = when {
        isError -> MaterialTheme.colorScheme.error
        isFocused -> MaterialTheme.colorScheme.primary
        else -> MaterialTheme.colorScheme.outline.copy(alpha = 0.48f)
    }
    val borderWidth = if (isFocused || isError) 1.5.dp else 1.dp

    Surface(
        shape = RoundedCornerShape(10.dp),
        color = MaterialTheme.colorScheme.surface,
        border = BorderStroke(borderWidth, borderColor),
        modifier = modifier
            .defaultMinSize(minHeight = 36.dp)
            .clip(RoundedCornerShape(10.dp))
            .then(
                if (readOnly && onClickWhenReadOnly != null) {
                    Modifier.clickable { onClickWhenReadOnly() }
                } else {
                    Modifier
                }
            )
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 9.dp, vertical = 7.dp)
        ) {
            BasicTextField(
                value = value,
                onValueChange = onValueChange,
                readOnly = readOnly,
                enabled = !readOnly,
                singleLine = true,
                keyboardOptions = KeyboardOptions(
                    keyboardType = keyboardType,
                    capitalization = if (keyboardType == KeyboardType.Text) {
                        KeyboardCapitalization.Words
                    } else {
                        KeyboardCapitalization.None
                    }
                ),
                textStyle = TextStyle(
                    fontSize = resolvedFontSize,
                    lineHeight = 17.sp,
                    fontWeight = FontWeight.Bold,
                    color = MaterialTheme.colorScheme.onSurface
                ),
                cursorBrush = SolidColor(MaterialTheme.colorScheme.primary),
                modifier = Modifier
                    .weight(1f)
                    .onFocusChanged { isFocused = it.isFocused },
                decorationBox = { innerTextField ->
                    Box(contentAlignment = Alignment.CenterStart) {
                        if (value.isEmpty()) {
                            Text(
                                text = label,
                                fontSize = 13.sp,
                                lineHeight = 16.sp,
                                fontWeight = FontWeight.Bold,
                                color = if (isError) MaterialTheme.colorScheme.error
                                else MaterialTheme.colorScheme.onSurfaceVariant,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                        innerTextField()
                    }
                }
            )
            if (trailingIcon != null) {
                Spacer(Modifier.width(4.dp))
                trailingIcon()
            }
        }
    }
}

/**
 * Compact selector box: displays hint ONLY when empty, hides hint once selected,
 * and opens a full-width searchable dialog showing ALL options clearly without clipping.
 */
@Composable
internal fun SearchableSelectTextField(
    label: String,
    value: String,
    options: List<String>,
    onValueSelected: (String) -> Unit,
    onManualChange: (String) -> Unit,
    modifier: Modifier = Modifier
) {
    var pickerOpen by remember { mutableStateOf(false) }

    Surface(
        shape = RoundedCornerShape(10.dp),
        color = MaterialTheme.colorScheme.surface,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.48f)),
        modifier = modifier
            .defaultMinSize(minHeight = 36.dp)
            .clip(RoundedCornerShape(10.dp))
            .clickable { pickerOpen = true }
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            modifier = Modifier
                .fillMaxWidth()
                .padding(start = 8.dp, end = 4.dp, top = 7.dp, bottom = 7.dp)
        ) {
            Box(modifier = Modifier.weight(1f), contentAlignment = Alignment.CenterStart) {
                if (value.isNotBlank()) {
                    Text(
                        text = value,
                        fontSize = 13.sp,
                        lineHeight = 16.sp,
                        fontWeight = FontWeight.Bold,
                        color = MaterialTheme.colorScheme.onSurface,
                        maxLines = 2
                    )
                } else {
                    Text(
                        text = label,
                        fontSize = 13.sp,
                        lineHeight = 16.sp,
                        fontWeight = FontWeight.Bold,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }
            Icon(
                imageVector = Icons.Filled.KeyboardArrowDown,
                contentDescription = "Select $label",
                tint = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.size(18.dp)
            )
        }
    }

    if (pickerOpen) {
        var searchQuery by remember { mutableStateOf("") }
        val filteredOptions = remember(options, searchQuery) {
            val q = searchQuery.trim().lowercase(Locale.getDefault())
            if (q.isEmpty()) options
            else options.filter { it.lowercase(Locale.getDefault()).contains(q) }
        }

        Dialog(
            onDismissRequest = { pickerOpen = false },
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
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Text(
                            text = "Select $label",
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.Bold,
                            modifier = Modifier.weight(1f)
                        )
                        IconButton(
                            onClick = { pickerOpen = false },
                            modifier = Modifier.size(32.dp)
                        ) {
                            Icon(Icons.Filled.Close, contentDescription = "Close")
                        }
                    }

                    OutlinedTextField(
                        value = searchQuery,
                        onValueChange = { searchQuery = it },
                        placeholder = { Text("Search or type custom $label...", fontWeight = FontWeight.Bold) },
                        leadingIcon = { Icon(Icons.Filled.Search, contentDescription = null) },
                        trailingIcon = {
                            if (searchQuery.isNotBlank()) {
                                IconButton(onClick = { searchQuery = "" }) {
                                    Icon(Icons.Filled.Close, contentDescription = "Clear")
                                }
                            }
                        },
                        keyboardOptions = KeyboardOptions(capitalization = KeyboardCapitalization.Words),
                        singleLine = true,
                        shape = RoundedCornerShape(12.dp),
                        modifier = Modifier.fillMaxWidth()
                    )

                    val customTrimmed = searchQuery.trim()
                    if (customTrimmed.isNotEmpty() && options.none { it.equals(customTrimmed, ignoreCase = true) }) {
                        Surface(
                            shape = RoundedCornerShape(10.dp),
                            color = Color(0xFF15803D).copy(alpha = 0.12f),
                            modifier = Modifier
                                .fillMaxWidth()
                                .clickable {
                                    onManualChange(customTrimmed)
                                    onValueSelected(customTrimmed)
                                    pickerOpen = false
                                }
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp)
                            ) {
                                Icon(
                                    Icons.Filled.Add,
                                    contentDescription = null,
                                    tint = Color(0xFF15803D),
                                    modifier = Modifier.size(18.dp)
                                )
                                Spacer(Modifier.width(8.dp))
                                Text(
                                    text = "Use \"$customTrimmed\"",
                                    fontWeight = FontWeight.SemiBold,
                                    color = Color(0xFF15803D)
                                )
                            }
                        }
                    }

                    if (filteredOptions.isEmpty()) {
                        Text(
                            text = if (options.isEmpty()) {
                                "No saved $label yet. Type a name above to add."
                            } else {
                                "No matching results."
                            },
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.padding(vertical = 12.dp)
                        )
                    } else {
                        LazyColumn(
                            modifier = Modifier
                                .fillMaxWidth()
                                .heightIn(max = 360.dp)
                        ) {
                            items(filteredOptions) { option ->
                                val isSelected = option.equals(value, ignoreCase = true)
                                Surface(
                                    shape = RoundedCornerShape(10.dp),
                                    color = if (isSelected) Color(0xFF15803D).copy(alpha = 0.12f) else Color.Transparent,
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .clickable {
                                            onValueSelected(option)
                                            pickerOpen = false
                                        }
                                ) {
                                    Row(
                                        verticalAlignment = Alignment.CenterVertically,
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .padding(horizontal = 10.dp, vertical = 10.dp)
                                    ) {
                                        Text(
                                            text = option,
                                            fontSize = 14.sp,
                                            lineHeight = 19.sp,
                                            fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Normal,
                                            color = if (isSelected) Color(0xFF15803D) else MaterialTheme.colorScheme.onSurface,
                                            modifier = Modifier.weight(1f)
                                        )
                                        if (isSelected) {
                                            Spacer(Modifier.width(8.dp))
                                            Icon(
                                                imageVector = Icons.Filled.Check,
                                                contentDescription = "Selected",
                                                tint = Color(0xFF15803D),
                                                modifier = Modifier.size(18.dp)
                                            )
                                        }
                                    }
                                }
                                HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.35f))
                            }
                        }
                    }
                }
            }
        }
    }
}

/**
 * Reusable animated photo upload avatar used in Farmer, Dealer, and Consultant forms.
 * Pulses gently when empty so tapping to upload/capture photo is immediately clear,
 * and shows a crisp camera-edit badge when a photo is already present.
 */
@Composable
internal fun AnimatedPhotoUploadAvatar(
    photoUri: String,
    accent: Color,
    onClick: () -> Unit,
    testTag: String,
    size: Dp = 62.dp
) {
    val transition = rememberInfiniteTransition(label = "photo_upload_anim")
    val ringScale by transition.animateFloat(
        initialValue = 1f,
        targetValue = 1.07f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 1200, easing = FastOutSlowInEasing),
            repeatMode = RepeatMode.Reverse
        ),
        label = "photo_ring_scale"
    )
    val iconScale by transition.animateFloat(
        initialValue = 0.94f,
        targetValue = 1.08f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 1000, easing = FastOutSlowInEasing),
            repeatMode = RepeatMode.Reverse
        ),
        label = "photo_icon_scale"
    )
    val glowAlpha by transition.animateFloat(
        initialValue = 0.10f,
        targetValue = 0.24f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 1200, easing = LinearEasing),
            repeatMode = RepeatMode.Reverse
        ),
        label = "photo_glow_alpha"
    )

    Box(
        contentAlignment = Alignment.Center,
        modifier = Modifier
            .size(size + 4.dp)
            .clickable(onClick = onClick)
            .testTag(testTag)
    ) {
        if (photoUri.isBlank()) {
            Box(
                modifier = Modifier
                    .size(size)
                    .scale(ringScale)
                    .clip(CircleShape)
                    .background(accent.copy(alpha = glowAlpha))
                    .border(1.5.dp, accent.copy(alpha = 0.55f), CircleShape)
            )
            Icon(
                imageVector = DurvaIcons.PhotoCamera,
                contentDescription = "Add Photo",
                tint = accent,
                modifier = Modifier
                    .size(26.dp)
                    .scale(iconScale)
            )
            Surface(
                shape = CircleShape,
                color = accent,
                border = BorderStroke(1.5.dp, Color.White),
                modifier = Modifier
                    .align(Alignment.BottomEnd)
                    .offset(x = (-1).dp, y = (-1).dp)
                    .size(20.dp)
                    .scale(iconScale)
            ) {
                Box(contentAlignment = Alignment.Center) {
                    Icon(
                        imageVector = Icons.Filled.Add,
                        contentDescription = null,
                        tint = Color.White,
                        modifier = Modifier.size(13.dp)
                    )
                }
            }
        } else {
            Box(
                modifier = Modifier
                    .size(size)
                    .clip(CircleShape)
                    .border(1.5.dp, accent, CircleShape)
            ) {
                AsyncImage(
                    model = photoUri,
                    contentDescription = "Uploaded Photo",
                    contentScale = ContentScale.Crop,
                    modifier = Modifier.fillMaxSize()
                )
            }
            Surface(
                shape = CircleShape,
                color = accent,
                border = BorderStroke(1.5.dp, Color.White),
                modifier = Modifier
                    .align(Alignment.BottomEnd)
                    .offset(x = (-1).dp, y = (-1).dp)
                    .size(20.dp)
            ) {
                Box(contentAlignment = Alignment.Center) {
                    Icon(
                        imageVector = DurvaIcons.PhotoCamera,
                        contentDescription = "Change Photo",
                        tint = Color.White,
                        modifier = Modifier.size(11.dp)
                    )
                }
            }
        }
    }
}

internal data class ResolvedGpsAddress(
    val latitude: Double,
    val longitude: Double,
    val country: String,
    val state: String,
    val district: String,
    val taluka: String,
    val village: String,
    val pinCode: String
)

private fun isNoiseAddressSegment(raw: String): Boolean {
    val s = raw.trim()
    if (s.isEmpty()) return true
    if (s.contains("+") || s.equals("Unnamed Road", true)) return true
    if (Regex("^\\d+$").matches(s)) return true
    if (s.contains("Division", ignoreCase = true) || s.contains("Prant", ignoreCase = true)) return true
    val lower = s.lowercase(Locale.US)
    val noiseKeywords = listOf(
        "road", "rd", "marg", "highway", "hwy", "lane", "galli", "street",
        "sector", "plot", "survey", "gat no", "block ", "phase ", "ward "
    )
    if (noiseKeywords.any { lower.contains(it) }) return true
    if (Regex("^(nh|sh)[-\\s]?\\d+.*$", RegexOption.IGNORE_CASE).matches(s)) return true
    return false
}

private fun extractLabeledTaluka(segments: List<String>): String? {
    val labelRegex = Regex(
        "^(?:taluka|tal\\.?|tehsil|tahsil)\\s*[:-]?\\s*(.+)$",
        RegexOption.IGNORE_CASE
    )
    val suffixRegex = Regex(
        "^(.+?)\\s+(?:taluka|tal\\.?|tehsil|tahsil)$",
        RegexOption.IGNORE_CASE
    )
    for (seg in segments) {
        val cleaned = seg.trim()
        labelRegex.find(cleaned)?.groupValues?.getOrNull(1)?.trim()?.takeIf { it.isNotBlank() }?.let { return it }
        suffixRegex.find(cleaned)?.groupValues?.getOrNull(1)?.trim()?.takeIf { it.isNotBlank() }?.let { return it }
    }
    return null
}

@SuppressLint("MissingPermission")
internal suspend fun fetchCurrentLocationAndAddress(context: Context): ResolvedGpsAddress? {
    return runCatching {
        val client = LocationServices.getFusedLocationProviderClient(context)
        val tokenSource = CancellationTokenSource()
        val loc = client.getCurrentLocation(Priority.PRIORITY_HIGH_ACCURACY, tokenSource.token).await()
            ?: client.lastLocation.await()
            ?: return@runCatching null

        suspend fun geocodeWithLocale(locale: Locale): List<Address> {
            val geocoder = Geocoder(context, locale)
            return if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                suspendCancellableCoroutine { cont ->
                    geocoder.getFromLocation(loc.latitude, loc.longitude, 5) { list ->
                        cont.resume(list)
                    }
                }
            } else {
                withContext(Dispatchers.IO) {
                    @Suppress("DEPRECATION")
                    geocoder.getFromLocation(loc.latitude, loc.longitude, 5).orEmpty()
                }
            }
        }

        val addresses = geocodeWithLocale(Locale.ENGLISH).ifEmpty {
            geocodeWithLocale(Locale.getDefault())
        }

        val pinRegex = Regex("\\b[1-9]\\d{5}\\b")
        val country = addresses.firstNotNullOfOrNull { it.countryName?.trim()?.takeIf { s -> s.isNotBlank() } } ?: "India"
        val state = addresses.firstNotNullOfOrNull { it.adminArea?.trim()?.takeIf { s -> s.isNotBlank() } } ?: ""

        val allLines = addresses.mapNotNull { it.getAddressLine(0)?.trim()?.takeIf { s -> s.isNotBlank() } }
        val lineParts = allLines
            .flatMap { it.split(",") }
            .map { it.trim() }
            .filter {
                it.isNotBlank() &&
                    !pinRegex.matches(it) &&
                    !it.equals(country, true) &&
                    !(state.isNotBlank() && it.equals(state, true)) &&
                    !it.contains("Division", ignoreCase = true)
            }
            .distinct()

        val extractedPin = addresses.firstNotNullOfOrNull {
            it.postalCode?.filter { ch -> ch.isDigit() }?.takeIf { p -> p.length == 6 }
        } ?: allLines.firstNotNullOfOrNull { pinRegex.find(it)?.value }.orEmpty()

        val rawSubAdmin = addresses
            .mapNotNull { it.subAdminArea?.trim() }
            .firstOrNull { it.isNotBlank() && !it.contains("Division", ignoreCase = true) }
            ?.replace("District", "", ignoreCase = true)
            ?.replace("Dist.", "", ignoreCase = true)
            ?.trim()
            .orEmpty()

        val rawLocality = addresses.firstNotNullOfOrNull { it.locality?.trim()?.takeIf { s -> s.isNotBlank() } }.orEmpty()
        val rawSubLocality = addresses.firstNotNullOfOrNull { it.subLocality?.trim()?.takeIf { s -> s.isNotBlank() } }.orEmpty()
        val rawFeature = addresses.firstNotNullOfOrNull {
            it.featureName?.trim()?.takeIf { f -> !isNoiseAddressSegment(f) && !pinRegex.matches(f) }
        }.orEmpty()

        // 1. Strict District resolution: check subAdminArea, lineParts, and known talukas -> district
        val matchedDistrict = AgriCatalog.findDistrictInText(rawSubAdmin)
            ?: lineParts.firstNotNullOfOrNull { AgriCatalog.findDistrictInText(it) }
            ?: allLines.firstNotNullOfOrNull { AgriCatalog.findDistrictInText(it) }
            ?: AgriCatalog.districtForTaluka(rawLocality)
            ?: lineParts.firstNotNullOfOrNull { AgriCatalog.districtForTaluka(it) }
            ?: rawSubAdmin.takeIf {
                it.isNotBlank() &&
                    !it.equals(state, true) &&
                    !it.equals(country, true) &&
                    !isNoiseAddressSegment(it)
            }.orEmpty()

        val districtShort = matchedDistrict.substringBefore("(").trim()

        // 2. Strict Taluka resolution: never guess or invent an unverified taluka
        val labeledTaluka = extractLabeledTaluka(listOf(rawSubLocality, rawLocality, rawSubAdmin) + lineParts)
        val catalogTaluka = AgriCatalog.findTalukaInText(matchedDistrict, rawLocality)
            ?: lineParts.firstNotNullOfOrNull { AgriCatalog.findTalukaInText(matchedDistrict, it) }
            ?: labeledTaluka?.let { AgriCatalog.findTalukaInText(matchedDistrict, it) ?: it }

        val matchedTaluka = when {
            catalogTaluka != null -> catalogTaluka
            rawLocality.isNotBlank() &&
                rawSubLocality.isNotBlank() &&
                !isNoiseAddressSegment(rawLocality) &&
                !rawLocality.equals(districtShort, true) &&
                !rawLocality.equals(matchedDistrict, true) &&
                !rawLocality.equals(rawSubLocality, true) &&
                AgriCatalog.talukasForDistrict(matchedDistrict).isEmpty() -> rawLocality
            else -> ""
        }

        val talukaShort = matchedTaluka.substringBefore("(").trim()

        // 3. Strict Village resolution: use verified village list if available, else clean subLocality/featureName/locality,
        // and leave blank if only district/taluka/noise exists so wrong villages are never auto-filled.
        val knownVillages = AgriCatalog.villagesForTaluka(matchedTaluka)
        val villageCandidates = (listOf(rawSubLocality, rawFeature, rawLocality) + lineParts)
            .map { it.trim() }
            .filter { cand ->
                cand.isNotBlank() &&
                    !isNoiseAddressSegment(cand) &&
                    !cand.equals(country, true) &&
                    !(state.isNotBlank() && cand.equals(state, true)) &&
                    !(districtShort.isNotBlank() && cand.equals(districtShort, true)) &&
                    !(matchedDistrict.isNotBlank() && cand.equals(matchedDistrict, true)) &&
                    !(talukaShort.isNotBlank() && cand.equals(talukaShort, true)) &&
                    !(matchedTaluka.isNotBlank() && cand.equals(matchedTaluka, true)) &&
                    !cand.contains("District", ignoreCase = true) &&
                    !cand.contains("Taluka", ignoreCase = true) &&
                    !cand.contains("Tehsil", ignoreCase = true)
            }
            .distinct()

        val matchedCatalogVillage = if (knownVillages.isNotEmpty()) {
            knownVillages.firstOrNull { known ->
                villageCandidates.any { cand ->
                    Regex("\\b${Regex.escape(known)}\\b", RegexOption.IGNORE_CASE).containsMatchIn(cand)
                }
            }
        } else {
            null
        }

        val resolvedVillage = matchedCatalogVillage
            ?: rawSubLocality.takeIf { sub -> villageCandidates.any { it.equals(sub, true) } }
            ?: rawFeature.takeIf { feat ->
                villageCandidates.any { it.equals(feat, true) } &&
                    (matchedTaluka.isNotBlank() || rawLocality.isNotBlank())
            }
            ?: if (matchedTaluka.isNotBlank() &&
                rawLocality.isNotBlank() &&
                villageCandidates.any { it.equals(rawLocality, true) }
            ) {
                rawLocality
            } else {
                ""
            }

        ResolvedGpsAddress(
            latitude = loc.latitude,
            longitude = loc.longitude,
            country = country,
            state = state,
            district = matchedDistrict,
            taluka = matchedTaluka,
            village = resolvedVillage,
            pinCode = extractedPin
        )
    }.getOrNull()
}
