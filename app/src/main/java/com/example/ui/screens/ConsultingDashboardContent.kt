package com.example.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.data.local.CachedFarmerEntity
import com.example.data.local.CachedRecordEntity
import com.example.data.local.CachedScheduleEntity
import com.example.model.AgroProductCatalogItem
import com.example.model.ConsultingJsonCodec
import com.example.model.FarmerCropItem
import com.example.model.ScheduleProductItem
import com.example.ui.components.AnimatedConsultant2DIcon
import com.example.ui.components.AnimatedDealer2DIcon
import com.example.ui.components.AnimatedFarmer2DIcon
import com.example.ui.components.AnimatedProduct2DIcon
import com.example.ui.components.AnimatedSchedule2DIcon
import java.text.NumberFormat

enum class ConsultingModule(
    val title: String,
    val accent: Color
) {
    FARMER("Farmer", Color(0xFF15803D)),
    SCHEDULE("Schedule", Color(0xFF1D4ED8)),
    PRODUCT("Product", Color(0xFFD97706)),
    DEALER("Dealer", Color(0xFF4F46E5)),
    CONSULTANT("Consultant", Color(0xFF0F4C81))
}

@Composable
fun ConsultingDashboardContent(
    selectedModule: ConsultingModule?,
    records: List<CachedRecordEntity>,
    farmers: List<CachedFarmerEntity>,
    schedules: List<CachedScheduleEntity>,
    selectedScheduleFarmerId: String?,
    inrFormat: NumberFormat,
    onSelectModule: (ConsultingModule?) -> Unit,
    onSaveStructuredRecord: (
        existingId: String?,
        recordType: String,
        title: String,
        subtitle: String,
        locationName: String,
        latitude: Double,
        longitude: Double,
        amountInr: Double,
        notes: String?
    ) -> Unit,
    onSoftDeleteRecord: (String) -> Unit,
    onSelectScheduleFarmer: (String?) -> Unit,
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
    allowedModules: Set<ConsultingModule> = ConsultingModule.entries.toSet(),
    modifier: Modifier = Modifier
) {
    var startFarmerAddMode by remember { mutableStateOf(false) }
    val visibleModules = remember(allowedModules) {
        ConsultingModule.entries.filter { it in allowedModules }
    }

    when (selectedModule) {
        null -> {
            LazyVerticalGrid(
                columns = GridCells.Adaptive(minSize = 152.dp),
                contentPadding = PaddingValues(top = 12.dp, bottom = 24.dp),
                horizontalArrangement = Arrangement.spacedBy(12.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp),
                modifier = modifier.fillMaxSize()
            ) {
                items(visibleModules, key = { it.name }) { module ->
                    val count = when (module) {
                        ConsultingModule.FARMER -> farmers.size
                        ConsultingModule.SCHEDULE -> schedules.size
                        else -> records.count {
                            it.recordType.equals(module.title, ignoreCase = true)
                        }
                    }
                    ConsultingModuleCard(
                        module = module,
                        count = count,
                        onClick = {
                            startFarmerAddMode = false
                            onSelectModule(module)
                        }
                    )
                }
            }
        }

        ConsultingModule.FARMER -> {
            val savedDealers = remember(records, farmers) {
                val fromRecords = records
                    .filter { it.recordType.equals("Dealer", ignoreCase = true) && !it.isDeleted && it.title.isNotBlank() }
                    .map { it.title.trim() }
                val fromFarmers = farmers
                    .mapNotNull { it.dealerName.trim().takeIf { name -> name.isNotBlank() } }
                (fromRecords + fromFarmers).distinct()
            }
            FarmersSection(
                farmers = farmers,
                savedDealers = savedDealers,
                startInAddMode = startFarmerAddMode,
                onConsumedStartAddMode = { startFarmerAddMode = false },
                onBack = { onSelectModule(null) },
                onSaveFarmer = onSaveFarmer,
                onDeleteFarmer = onDeleteFarmer,
                onExportFarmersPdf = onExportFarmersPdf,
                onOpenFarmerSchedule = { farmerId ->
                    onSelectScheduleFarmer(farmerId)
                    onSelectModule(ConsultingModule.SCHEDULE)
                },
                modifier = modifier
            )
        }

        ConsultingModule.SCHEDULE -> {
            val savedProducts = remember(records) {
                records.filter { it.recordType.equals("Product", ignoreCase = true) && !it.isDeleted }
                    .map { rec ->
                        val meta = ConsultingJsonCodec.decodeProductMeta(
                            rec.notes,
                            rec.title,
                            rec.subtitle,
                            rec.amountInr
                        )
                        com.example.model.AgroProductCatalogItem(
                            name = meta.bilingualName().ifBlank { rec.title },
                            company = meta.company.takeUnless { it.equals("N/A", ignoreCase = true) }.orEmpty(),
                            moa = meta.moa.takeUnless { it.equals("N/A", ignoreCase = true) }.orEmpty(),
                            category = meta.category.takeUnless { it.equals("N/A", ignoreCase = true) }.orEmpty().ifBlank { "खते" },
                            defaultDose = meta.defaultDose.takeUnless { it.equals("N/A", ignoreCase = true) }.orEmpty().ifBlank { "1" },
                            defaultUnit = meta.defaultUnit.takeUnless { it.equals("N/A", ignoreCase = true) }.orEmpty().ifBlank { "ml/ltr" }
                        )
                    }
            }
            val savedDealersMeta = remember(records) {
                records.filter { it.recordType.equals("Dealer", ignoreCase = true) && !it.isDeleted }
                    .map { rec ->
                        ConsultingJsonCodec.decodeDealerMeta(
                            rec.notes,
                            rec.title,
                            rec.subtitle,
                            rec.locationName
                        )
                    }
            }
            SchedulesSection(
                farmers = farmers,
                schedules = schedules,
                savedProducts = savedProducts,
                dealers = savedDealersMeta,
                selectedFarmerId = selectedScheduleFarmerId,
                onSelectFarmer = onSelectScheduleFarmer,
                onQuickAddFarmer = {
                    startFarmerAddMode = true
                    onSelectModule(ConsultingModule.FARMER)
                },
                onBack = { onSelectModule(null) },
                onSaveSchedule = onSaveSchedule,
                onToggleScheduleDone = onToggleScheduleDone,
                onDeleteSchedule = onDeleteSchedule,
                onExportSchedulePdf = onExportSchedulePdf,
                onShareSchedulePdf = onShareSchedulePdf,
                modifier = modifier
            )
        }

        ConsultingModule.DEALER -> {
            val dealerRecords = remember(records) {
                records.filter { it.recordType.equals("Dealer", ignoreCase = true) }
            }
            DealersSection(
                records = dealerRecords,
                onBack = { onSelectModule(null) },
                onSaveDealer = { existingId, title, subtitle, locationName, lat, lng, notesJson ->
                    onSaveStructuredRecord(
                        existingId,
                        "Dealer",
                        title,
                        subtitle,
                        locationName,
                        lat,
                        lng,
                        0.0,
                        notesJson
                    )
                },
                onSoftDelete = onSoftDeleteRecord,
                modifier = modifier
            )
        }

        ConsultingModule.CONSULTANT -> {
            val consultantRecords = remember(records) {
                records.filter { it.recordType.equals("Consultant", ignoreCase = true) }
            }
            ConsultantsSection(
                records = consultantRecords,
                onBack = { onSelectModule(null) },
                onSaveConsultant = { existingId, title, subtitle, locationName, lat, lng, notesJson ->
                    onSaveStructuredRecord(
                        existingId,
                        "Consultant",
                        title,
                        subtitle,
                        locationName,
                        lat,
                        lng,
                        0.0,
                        notesJson
                    )
                },
                onSoftDelete = onSoftDeleteRecord,
                modifier = modifier
            )
        }

        ConsultingModule.PRODUCT -> {
            val productRecords = remember(records) {
                records.filter { it.recordType.equals("Product", ignoreCase = true) }
            }
            ProductsSection(
                records = productRecords,
                onBack = { onSelectModule(null) },
                onSaveProduct = { existingId, title, subtitle, locationName, amountInr, notesJson ->
                    onSaveStructuredRecord(
                        existingId,
                        "Product",
                        title,
                        subtitle,
                        locationName,
                        16.8524,
                        74.5815,
                        amountInr,
                        notesJson
                    )
                },
                onSoftDelete = onSoftDeleteRecord,
                modifier = modifier
            )
        }
    }
}

@Composable
private fun ConsultingModuleCard(
    module: ConsultingModule,
    count: Int,
    onClick: () -> Unit
) {
    Card(
        shape = RoundedCornerShape(20.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        border = BorderStroke(1.dp, module.accent.copy(alpha = 0.24f)),
        elevation = CardDefaults.cardElevation(defaultElevation = 2.dp),
        modifier = Modifier
            .fillMaxWidth()
            .clickable(onClick = onClick)
            .testTag("consulting_option_${module.name.lowercase()}")
    ) {
        Column(
            horizontalAlignment = Alignment.CenterHorizontally,
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 12.dp, vertical = 16.dp)
        ) {
            ConsultingModuleAnimatedIcon(module = module, size = 86.dp)
            Spacer(Modifier.height(10.dp))
            Text(
                text = module.title,
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.Bold,
                color = MaterialTheme.colorScheme.onSurface
            )
            if (count > 0) {
                Spacer(Modifier.height(4.dp))
                Surface(
                    shape = RoundedCornerShape(10.dp),
                    color = module.accent.copy(alpha = 0.12f)
                ) {
                    Text(
                        text = "$count",
                        style = MaterialTheme.typography.labelSmall,
                        color = module.accent,
                        fontWeight = FontWeight.Bold,
                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 2.dp)
                    )
                }
            }
        }
    }
}

@Composable
private fun ConsultingModuleAnimatedIcon(
    module: ConsultingModule,
    size: androidx.compose.ui.unit.Dp
) {
    when (module) {
        ConsultingModule.FARMER -> AnimatedFarmer2DIcon(size = size)
        ConsultingModule.SCHEDULE -> AnimatedSchedule2DIcon(size = size)
        ConsultingModule.PRODUCT -> AnimatedProduct2DIcon(size = size)
        ConsultingModule.DEALER -> AnimatedDealer2DIcon(size = size)
        ConsultingModule.CONSULTANT -> AnimatedConsultant2DIcon(size = size)
    }
}
