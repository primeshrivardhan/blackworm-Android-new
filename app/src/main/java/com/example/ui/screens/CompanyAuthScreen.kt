package com.example.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Checkbox
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.example.data.local.DurvaDatabase
import com.example.data.repository.CompanyRepository
import com.example.model.ActiveCompanySession
import com.example.model.CompanySessionStore
import com.example.model.SavedCompanyHint
import com.example.ui.components.DurvaIcons
import com.example.ui.components.DurvaKavachLogo
import com.example.ui.theme.DurvaGold
import com.example.ui.theme.DurvaNavy
import com.google.firebase.Firebase
import com.google.firebase.auth.auth
import com.google.firebase.firestore.FirebaseFirestore
import kotlinx.coroutines.launch

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun CompanyAuthScreen(
    uid: String,
    userEmail: String?,
    onCompanyAuthenticated: (ActiveCompanySession) -> Unit,
    onSignOutGoogle: () -> Unit
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val companyRepo = remember(context) {
        CompanyRepository(
            db = FirebaseFirestore.getInstance(context.getString(com.example.R.string.firestore_database_id)),
            localDb = DurvaDatabase.getInstance(context),
            auth = Firebase.auth
        )
    }

    var isCreateMode by remember { mutableStateOf(false) }
    var loginId by remember { mutableStateOf("") }
    var password by remember { mutableStateOf("") }
    var showPassword by remember { mutableStateOf(false) }
    var companyName by remember { mutableStateOf("") }
    var branchLocation by remember { mutableStateOf("") }
    var hasUnmigratedLocalData by remember { mutableStateOf(false) }
    var migrateExistingData by remember { mutableStateOf(false) }
    var savedHints by remember { mutableStateOf<List<SavedCompanyHint>>(emptyList()) }
    var isLoading by remember { mutableStateOf(false) }
    var errorMessage by remember { mutableStateOf<String?>(null) }

    LaunchedEffect(uid) {
        hasUnmigratedLocalData = companyRepo.hasUnmigratedLocalData()
        migrateExistingData = hasUnmigratedLocalData
        savedHints = CompanySessionStore.loadHints(context, uid)
    }

    val fieldColors = OutlinedTextFieldDefaults.colors(
        focusedBorderColor = DurvaNavy,
        unfocusedBorderColor = Color(0xFF94A3B8),
        focusedLabelColor = DurvaNavy,
        unfocusedLabelColor = Color(0xFF475569),
        focusedTextColor = Color(0xFF0F172A),
        unfocusedTextColor = Color(0xFF0F172A),
        cursorColor = DurvaNavy
    )

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(
                Brush.verticalGradient(
                    colors = listOf(DurvaNavy, Color(0xFF0E3247), Color(0xFF06131F))
                )
            )
            .statusBarsPadding()
            .navigationBarsPadding()
            .imePadding()
            .padding(horizontal = 20.dp, vertical = 16.dp),
        contentAlignment = Alignment.Center
    ) {
        Column(
            horizontalAlignment = Alignment.CenterHorizontally,
            modifier = Modifier
                .fillMaxWidth()
                .widthIn(max = 460.dp)
                .verticalScroll(rememberScrollState())
        ) {
            DurvaKavachLogo(size = 64.dp)
            Spacer(Modifier.height(10.dp))
            Text(
                text = "PS DURVA KAVACH",
                style = MaterialTheme.typography.titleLarge,
                fontWeight = FontWeight.Bold,
                color = DurvaGold,
                textAlign = TextAlign.Center
            )
            Text(
                text = "Company Profile Login & Multi-Device Sync",
                style = MaterialTheme.typography.bodyMedium,
                color = Color.White.copy(alpha = 0.85f),
                textAlign = TextAlign.Center
            )
            if (!userEmail.isNullOrBlank()) {
                Spacer(Modifier.height(4.dp))
                Text(
                    text = userEmail,
                    style = MaterialTheme.typography.labelSmall,
                    color = Color.White.copy(alpha = 0.65f)
                )
            }

            Spacer(Modifier.height(16.dp))

            Card(
                shape = RoundedCornerShape(20.dp),
                colors = CardDefaults.cardColors(containerColor = Color.White),
                elevation = CardDefaults.cardElevation(defaultElevation = 6.dp),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(
                    verticalArrangement = Arrangement.spacedBy(12.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(18.dp)
                ) {
                    Row(
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        FilterChip(
                            selected = !isCreateMode,
                            onClick = {
                                isCreateMode = false
                                errorMessage = null
                            },
                            label = { Text("Company Login", fontWeight = FontWeight.SemiBold) },
                            modifier = Modifier
                                .weight(1f)
                                .testTag("company_login_tab")
                        )
                        FilterChip(
                            selected = isCreateMode,
                            onClick = {
                                isCreateMode = true
                                migrateExistingData = hasUnmigratedLocalData
                                errorMessage = null
                            },
                            label = { Text("नवीन कंपनी (Create)", fontWeight = FontWeight.SemiBold) },
                            modifier = Modifier
                                .weight(1f)
                                .testTag("create_company_tab")
                        )
                    }

                    if (!isCreateMode && savedHints.isNotEmpty()) {
                        Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                            Text(
                                text = "अलीकडील कंपन्या (Quick Fill ID):",
                                style = MaterialTheme.typography.labelSmall,
                                color = Color(0xFF475569)
                            )
                            FlowRow(
                                horizontalArrangement = Arrangement.spacedBy(6.dp),
                                verticalArrangement = Arrangement.spacedBy(4.dp)
                            ) {
                                savedHints.forEach { hint ->
                                    FilterChip(
                                        selected = loginId.equals(hint.loginId, ignoreCase = true),
                                        onClick = {
                                            loginId = hint.loginId
                                            errorMessage = null
                                        },
                                        label = { Text("${hint.companyName} (${hint.loginId})") }
                                    )
                                }
                            }
                        }
                    }

                    if (isCreateMode) {
                        OutlinedTextField(
                            value = companyName,
                            onValueChange = { companyName = it.take(100) },
                            label = { Text("Company Name (कंपनीचे नाव)") },
                            singleLine = true,
                            colors = fieldColors,
                            keyboardOptions = KeyboardOptions(capitalization = KeyboardCapitalization.Words),
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("company_name_input")
                        )
                        OutlinedTextField(
                            value = branchLocation,
                            onValueChange = { branchLocation = it.take(120) },
                            label = { Text("City / Branch (शाखा / शहर)") },
                            singleLine = true,
                            colors = fieldColors,
                            keyboardOptions = KeyboardOptions(capitalization = KeyboardCapitalization.Words),
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("company_branch_input")
                        )
                    }

                    OutlinedTextField(
                        value = loginId,
                        onValueChange = { loginId = it.replace(" ", "").take(50) },
                        label = {
                            Text(
                                if (isCreateMode) "Company Login ID (उदा. durva_sangli)"
                                else "Company / User Login ID"
                            )
                        },
                        leadingIcon = {
                            Icon(DurvaIcons.Business, contentDescription = null, tint = DurvaNavy)
                        },
                        singleLine = true,
                        colors = fieldColors,
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Ascii),
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("company_login_id_input")
                    )

                    OutlinedTextField(
                        value = password,
                        onValueChange = { password = it.take(64) },
                        label = { Text("Password (पासवर्ड)") },
                        leadingIcon = {
                            Icon(Icons.Filled.Lock, contentDescription = null, tint = DurvaNavy)
                        },
                        trailingIcon = {
                            IconButton(onClick = { showPassword = !showPassword }) {
                                Icon(
                                    imageVector = if (showPassword) DurvaIcons.VisibilityOff else DurvaIcons.Visibility,
                                    contentDescription = if (showPassword) "Hide password" else "Show password"
                                )
                            }
                        },
                        visualTransformation = if (showPassword) VisualTransformation.None else PasswordVisualTransformation(),
                        singleLine = true,
                        colors = fieldColors,
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Password),
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("company_password_input")
                    )

                    if (hasUnmigratedLocalData) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Checkbox(
                                checked = migrateExistingData,
                                onCheckedChange = { migrateExistingData = it }
                            )
                            Text(
                                text = "या मोबाईलवरील जुना डेटा (शेतकरी, शेड्युल, डीलर) या कंपनीत सुरक्षित जोडा",
                                style = MaterialTheme.typography.bodySmall,
                                color = Color(0xFF1E293B)
                            )
                        }
                    }

                    if (!errorMessage.isNullOrBlank()) {
                        Surface(
                            color = Color(0xFFFEF2F2),
                            shape = RoundedCornerShape(10.dp),
                            border = BorderStroke(1.dp, Color(0xFFEF4444)),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Text(
                                text = errorMessage ?: "",
                                color = Color(0xFF991B1B),
                                style = MaterialTheme.typography.bodySmall,
                                modifier = Modifier.padding(10.dp)
                            )
                        }
                    }

                    Button(
                        onClick = {
                            isLoading = true
                            errorMessage = null
                            scope.launch {
                                val res = if (isCreateMode) {
                                    companyRepo.createCompanyProfile(
                                        companyName = companyName,
                                        branchLocation = branchLocation,
                                        loginId = loginId,
                                        password = password,
                                        migrateExistingData = migrateExistingData
                                    )
                                } else {
                                    companyRepo.loginToCompanyProfile(
                                        loginId = loginId,
                                        password = password,
                                        migrateExistingData = migrateExistingData
                                    )
                                }
                                isLoading = false
                                res.onSuccess { session ->
                                    onCompanyAuthenticated(session)
                                }.onFailure { err ->
                                    errorMessage = err.localizedMessage ?: "लॉगिन किंवा कंपनी सेटअप अयशस्वी."
                                }
                            }
                        },
                        enabled = !isLoading,
                        colors = ButtonDefaults.buttonColors(
                            containerColor = DurvaNavy,
                            contentColor = Color.White
                        ),
                        shape = RoundedCornerShape(14.dp),
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(52.dp)
                            .testTag("company_auth_submit_button")
                    ) {
                        if (isLoading) {
                            CircularProgressIndicator(
                                modifier = Modifier.size(22.dp),
                                color = DurvaGold,
                                strokeWidth = 2.5.dp
                            )
                        } else {
                            Icon(
                                imageVector = DurvaIcons.Sync,
                                contentDescription = null,
                                tint = DurvaGold,
                                modifier = Modifier.size(20.dp)
                            )
                            Spacer(Modifier.width(8.dp))
                            Text(
                                text = if (isCreateMode) "Create Company Profile" else "Login & Sync Company Data",
                                fontWeight = FontWeight.Bold
                            )
                        }
                    }
                }
            }

            Spacer(Modifier.height(10.dp))
            TextButton(onClick = onSignOutGoogle) {
                Text(
                    text = "Change Google Account / Sign Out",
                    color = Color.White.copy(alpha = 0.8f)
                )
            }
        }
    }
}
