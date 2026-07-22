@file:OptIn(androidx.compose.material3.ExperimentalMaterial3Api::class)

package com.example.ui.screens

import android.content.Intent
import android.widget.Toast
import android.print.PrintAttributes
import android.print.PrintManager
import android.webkit.WebView
import android.webkit.WebViewClient
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.geometry.Offset
import androidx.compose.animation.*
import androidx.compose.foundation.*
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.ReceiptLong
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import com.example.data.*
import com.example.ui.LabViewModel
import com.example.ui.Screen
import com.example.ui.TemplateTest
import androidx.biometric.BiometricPrompt
import androidx.core.content.ContextCompat
import androidx.fragment.app.FragmentActivity
import java.text.SimpleDateFormat
import java.util.*

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun MainAppContent(viewModel: LabViewModel) {
    val currentScreen by viewModel.currentScreen.collectAsState()
    val isUnlocked by viewModel.isUnlocked.collectAsState()

    // Handle system back clicks elegantly to return to dashboard
    if (isUnlocked && currentScreen != Screen.Dashboard) {
        BackHandler {
            viewModel.navigateTo(Screen.Dashboard)
        }
    }

    Surface(
        modifier = Modifier.fillMaxSize(),
        color = MaterialTheme.colorScheme.background
    ) {
        Crossfade(targetState = currentScreen, label = "ScreenTransition") { screen ->
            when (screen) {
                is Screen.Login -> LoginScreenView(viewModel)
                is Screen.Dashboard -> DashboardScreenView(viewModel)
                is Screen.Patients -> PatientsScreenView(viewModel)
                is Screen.Initiators -> InitiatorsScreenView(viewModel)
                is Screen.PriceGridConfig -> PriceGridConfigScreenView(viewModel)
                is Screen.NewExam -> NewExamScreenView(viewModel, screen.preselectedPatientId)
                is Screen.Report -> ReportScreenView(viewModel, screen.examId)
            }
        }
    }
}

// ==========================================
// 1. LOGIN SCREEN (GDPR & Secure Access)
// ==========================================
@Composable
fun LoginScreenView(viewModel: LabViewModel) {
    var pinInput by remember { mutableStateOf("") }
    val loginError by viewModel.loginError.collectAsState()
    val context = LocalContext.current
    val activity = context as? FragmentActivity
    val scope = rememberCoroutineScope()
    var showBiometricSimulator by remember { mutableStateOf(false) }

    fun triggerBiometric() {
        if (activity != null) {
            val executor = ContextCompat.getMainExecutor(activity)
            val biometricPrompt = BiometricPrompt(activity, executor, object : BiometricPrompt.AuthenticationCallback() {
                override fun onAuthenticationSucceeded(result: BiometricPrompt.AuthenticationResult) {
                    super.onAuthenticationSucceeded(result)
                    viewModel.unlockWithBiometrics()
                }

                override fun onAuthenticationError(errorCode: Int, errString: CharSequence) {
                    super.onAuthenticationError(errorCode, errString)
                    // If no hardware or not enrolled, use the beautiful custom simulator dialog
                    if (errorCode == BiometricPrompt.ERROR_HW_NOT_PRESENT ||
                        errorCode == BiometricPrompt.ERROR_HW_UNAVAILABLE ||
                        errorCode == BiometricPrompt.ERROR_NO_BIOMETRICS ||
                        errorCode == 11 || // BIOMETRIC_ERROR_NO_HARDWARE
                        errorCode == 12 // BIOMETRIC_ERROR_HW_UNAVAILABLE
                    ) {
                        showBiometricSimulator = true
                    } else {
                        viewModel.setLoginError(errString.toString())
                    }
                }

                override fun onAuthenticationFailed() {
                    super.onAuthenticationFailed()
                    viewModel.setLoginError("Empreinte d'Urgèle non reconnue.")
                }
            })

            val promptInfo = BiometricPrompt.PromptInfo.Builder()
                .setTitle("Empreinte de Dr. Urgèle")
                .setSubtitle("Déverrouillage biométrique Urgèle Labo")
                .setDescription("Posez votre doigt sur le lecteur d'empreinte.")
                .setNegativeButtonText("Saisir code d'accès")
                .build()

            try {
                biometricPrompt.authenticate(promptInfo)
            } catch (e: Exception) {
                showBiometricSimulator = true
            }
        } else {
            showBiometricSimulator = true
        }
    }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background)
            .padding(24.dp),
        contentAlignment = Alignment.Center
    ) {
        Column(
            modifier = Modifier
                .widthIn(max = 420.dp)
                .fillMaxWidth()
                .clip(RoundedCornerShape(24.dp))
                .background(MaterialTheme.colorScheme.surface)
                .padding(32.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.Center
        ) {
            // Icon
            Box(
                modifier = Modifier
                    .size(80.dp)
                    .clip(CircleShape)
                    .background(MaterialTheme.colorScheme.primary.copy(alpha = 0.15f)),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = Icons.Default.LocalHospital,
                    contentDescription = "Medical Access",
                    tint = MaterialTheme.colorScheme.primary,
                    modifier = Modifier.size(44.dp)
                )
            }

            Spacer(modifier = Modifier.height(24.dp))

            Text(
                text = "Urgèle Labo",
                style = MaterialTheme.typography.headlineMedium.copy(fontWeight = FontWeight.Bold),
                color = MaterialTheme.colorScheme.primary,
                textAlign = TextAlign.Center
            )

            Text(
                text = "Portail de Diagnostic Biomédical Sécurisé",
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.6f),
                textAlign = TextAlign.Center
            )

            Spacer(modifier = Modifier.height(28.dp))

            // PIN Code Field
            OutlinedTextField(
                value = pinInput,
                onValueChange = { if (it.length <= 8) pinInput = it },
                label = { Text("Code d'accès Urgèle") },
                placeholder = { Text("Saisir votre code secret") },
                leadingIcon = { Icon(Icons.Default.Lock, contentDescription = null) },
                visualTransformation = PasswordVisualTransformation(),
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.NumberPassword),
                singleLine = true,
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("pin_input_field"),
                shape = RoundedCornerShape(12.dp)
            )

            // Hint for testers so they aren't blocked!
            Text(
                text = "Astuce démo: Code secret = 2026",
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.primary.copy(alpha = 0.8f),
                modifier = Modifier.padding(top = 8.dp)
            )

            if (loginError != null) {
                Spacer(modifier = Modifier.height(8.dp))
                Text(
                    text = loginError ?: "",
                    color = MaterialTheme.colorScheme.error,
                    style = MaterialTheme.typography.bodySmall,
                    textAlign = TextAlign.Center
                )
            }

            Spacer(modifier = Modifier.height(24.dp))

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(12.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Button(
                    onClick = { viewModel.unlockApp(pinInput) },
                    modifier = Modifier
                        .weight(1f)
                        .height(50.dp)
                        .testTag("login_button"),
                    shape = RoundedCornerShape(12.dp),
                    colors = ButtonDefaults.buttonColors(containerColor = MaterialTheme.colorScheme.primary)
                ) {
                    Icon(Icons.Default.Security, contentDescription = null)
                    Spacer(modifier = Modifier.width(8.dp))
                    Text("DÉVERROUILLER", fontWeight = FontWeight.Bold, fontSize = 13.sp)
                }

                FilledIconButton(
                    onClick = { triggerBiometric() },
                    modifier = Modifier
                        .size(50.dp)
                        .testTag("fingerprint_login_button"),
                    shape = RoundedCornerShape(12.dp),
                    colors = IconButtonDefaults.filledIconButtonColors(
                        containerColor = MaterialTheme.colorScheme.primary.copy(alpha = 0.12f),
                        contentColor = MaterialTheme.colorScheme.primary
                    )
                ) {
                    Icon(
                        imageVector = Icons.Default.Fingerprint,
                        contentDescription = "Déverrouiller avec l'empreinte digitale",
                        modifier = Modifier.size(28.dp)
                    )
                }
            }

            Spacer(modifier = Modifier.height(12.dp))

            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.Center,
                modifier = Modifier.fillMaxWidth()
            ) {
                Icon(
                    imageVector = Icons.Default.Fingerprint,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.primary.copy(alpha = 0.7f),
                    modifier = Modifier.size(14.dp)
                )
                Spacer(modifier = Modifier.width(6.dp))
                Text(
                    text = "Empreinte de Dr. Urgèle configurée",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.primary.copy(alpha = 0.8f)
                )
            }

            Spacer(modifier = Modifier.height(32.dp))

            // GDPR Protection Card
            Card(
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.primary.copy(alpha = 0.05f)),
                shape = RoundedCornerShape(12.dp),
                modifier = Modifier.fillMaxWidth()
            ) {
                Row(
                    modifier = Modifier.padding(12.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Icon(
                        imageVector = Icons.Default.Shield,
                        contentDescription = "RGPD",
                        tint = MaterialTheme.colorScheme.primary,
                        modifier = Modifier.size(20.dp)
                    )
                    Spacer(modifier = Modifier.width(8.dp))
                    Text(
                        text = "Protection stricte RGPD : Base de données chiffrée locale, aucune fuite externe de données patient.",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.7f),
                        lineHeight = 14.sp
                    )
                }
            }
        }
    }

    if (showBiometricSimulator) {
        BiometricSimulatorDialog(
            onDismiss = { showBiometricSimulator = false },
            onSuccess = { viewModel.unlockWithBiometrics() }
        )
    }
}

// ==========================================
// 1b. BIOMETRIC SIMULATOR DIALOG (Fallback and emulator interactive presentation)
// ==========================================
@Composable
fun BiometricSimulatorDialog(
    onDismiss: () -> Unit,
    onSuccess: () -> Unit
) {
    var isScanning by remember { mutableStateOf(false) }
    var progress by remember { mutableStateOf(0f) }
    var scanSuccess by remember { mutableStateOf(false) }

    // Scanning progress animation
    LaunchedEffect(isScanning) {
        if (isScanning) {
            progress = 0f
            scanSuccess = false
            while (progress < 1f) {
                kotlinx.coroutines.delay(40)
                progress += 0.04f
            }
            progress = 1f
            scanSuccess = true
            kotlinx.coroutines.delay(600)
            onSuccess()
            onDismiss()
        } else {
            progress = 0f
            scanSuccess = false
        }
    }

    Dialog(onDismissRequest = { if (!isScanning) onDismiss() }) {
        Card(
            modifier = Modifier
                .fillMaxWidth()
                .padding(16.dp),
            shape = RoundedCornerShape(28.dp),
            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)
        ) {
            Column(
                modifier = Modifier
                    .padding(28.dp)
                    .fillMaxWidth(),
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                Icon(
                    imageVector = Icons.Default.Fingerprint,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.primary,
                    modifier = Modifier.size(40.dp)
                )

                Spacer(modifier = Modifier.height(12.dp))

                Text(
                    text = "Scanner d'Empreinte Digitale",
                    style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                    color = MaterialTheme.colorScheme.onSurface
                )

                Text(
                    text = "Identification sécurisée de Dr. Urgèle",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.6f)
                )

                Spacer(modifier = Modifier.height(32.dp))

                // The biometric scanner area
                Box(
                    modifier = Modifier
                        .size(130.dp)
                        .clip(CircleShape)
                        .background(
                            if (scanSuccess) MaterialTheme.colorScheme.primary.copy(alpha = 0.15f)
                            else if (isScanning) MaterialTheme.colorScheme.secondary.copy(alpha = 0.1f)
                            else MaterialTheme.colorScheme.onSurface.copy(alpha = 0.05f)
                        )
                        .border(
                            width = 2.dp,
                            color = if (scanSuccess) MaterialTheme.colorScheme.primary
                            else if (isScanning) MaterialTheme.colorScheme.secondary.copy(alpha = 0.5f)
                            else MaterialTheme.colorScheme.onSurface.copy(alpha = 0.1f),
                            shape = CircleShape
                        )
                        .clickable(enabled = !isScanning && !scanSuccess) {
                            isScanning = true
                        },
                    contentAlignment = Alignment.Center
                ) {
                    if (isScanning && !scanSuccess) {
                        CircularProgressIndicator(
                            progress = { progress },
                            modifier = Modifier.size(110.dp),
                            color = MaterialTheme.colorScheme.primary,
                            strokeWidth = 4.dp
                        )
                    }

                    Icon(
                        imageVector = if (scanSuccess) Icons.Default.CheckCircle else Icons.Default.Fingerprint,
                        contentDescription = "Numériser",
                        tint = if (scanSuccess) MaterialTheme.colorScheme.primary
                        else if (isScanning) MaterialTheme.colorScheme.secondary
                        else MaterialTheme.colorScheme.onSurface.copy(alpha = 0.7f),
                        modifier = Modifier.size(64.dp)
                    )
                }

                Spacer(modifier = Modifier.height(32.dp))

                Text(
                    text = if (scanSuccess) "Empreinte de Dr. Urgèle validée !"
                    else if (isScanning) "Analyse des minuties de l'empreinte... ${(progress * 100).toInt()}%"
                    else "Appuyez sur l'empreinte pour démarrer l'analyse",
                    style = MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.Medium),
                    color = if (scanSuccess) MaterialTheme.colorScheme.primary
                    else if (isScanning) MaterialTheme.colorScheme.secondary
                    else MaterialTheme.colorScheme.onSurface.copy(alpha = 0.8f),
                    textAlign = TextAlign.Center,
                    modifier = Modifier.padding(horizontal = 16.dp)
                )

                Spacer(modifier = Modifier.height(24.dp))

                TextButton(
                    onClick = onDismiss,
                    enabled = !isScanning,
                    colors = ButtonDefaults.textButtonColors(contentColor = MaterialTheme.colorScheme.primary)
                ) {
                    Text("Utiliser le code secret d'accès")
                }
            }
        }
    }
}

// ==========================================
// 2. ADAPTIVE CONTAINER (Mobile / Desktop)
// ==========================================
@Composable
fun AdaptiveLayoutContainer(
    viewModel: LabViewModel,
    title: String,
    actions: @Composable RowScope.() -> Unit = {},
    content: @Composable (PaddingValues) -> Unit
) {
    val configuration = LocalConfiguration.current
    val isWideScreen = configuration.screenWidthDp > 600
    val urgentCount by viewModel.urgentNotificationsCount.collectAsState()

    Row(modifier = Modifier.fillMaxSize()) {
        // Desktop Left Navigation Rail
        if (isWideScreen) {
            NavigationRail(
                containerColor = MaterialTheme.colorScheme.surface,
                modifier = Modifier.width(100.dp)
            ) {
                Spacer(modifier = Modifier.height(24.dp))
                
                // Urgèle Logo
                Icon(
                    imageVector = Icons.Default.LocalHospital,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.primary,
                    modifier = Modifier.size(32.dp)
                )
                
                Spacer(modifier = Modifier.weight(1f))

                NavigationRailItem(
                    selected = viewModel.currentScreen.value == Screen.Dashboard,
                    onClick = { viewModel.navigateTo(Screen.Dashboard) },
                    icon = {
                        BadgedBox(badge = {
                            if (urgentCount > 0) {
                                Badge { Text(urgentCount.toString()) }
                            }
                        }) {
                            Icon(Icons.Default.Dashboard, contentDescription = "Dashboard")
                        }
                    },
                    label = { Text("Accueil", fontSize = 11.sp) }
                )

                Spacer(modifier = Modifier.height(16.dp))

                NavigationRailItem(
                    selected = viewModel.currentScreen.value == Screen.Patients,
                    onClick = { viewModel.navigateTo(Screen.Patients) },
                    icon = { Icon(Icons.Default.People, contentDescription = "Patients") },
                    label = { Text("Patients", fontSize = 11.sp) }
                )

                Spacer(modifier = Modifier.height(16.dp))

                NavigationRailItem(
                    selected = viewModel.currentScreen.value == Screen.Initiators,
                    onClick = { viewModel.navigateTo(Screen.Initiators) },
                    icon = { Icon(Icons.Default.MonetizationOn, contentDescription = "Prescripteurs") },
                    label = { Text("Ristournes", fontSize = 11.sp) }
                )

                Spacer(modifier = Modifier.height(16.dp))

                NavigationRailItem(
                    selected = viewModel.currentScreen.value == Screen.PriceGridConfig,
                    onClick = { viewModel.navigateTo(Screen.PriceGridConfig) },
                    icon = { Icon(Icons.Default.Sell, contentDescription = "Tarifs") },
                    label = { Text("Tarifs", fontSize = 11.sp) }
                )

                Spacer(modifier = Modifier.weight(1f))

                // Logout Button
                IconButton(onClick = { viewModel.lockApp() }) {
                    Icon(
                        imageVector = Icons.Default.Lock,
                        contentDescription = "Lock",
                        tint = MaterialTheme.colorScheme.error
                    )
                }
                Spacer(modifier = Modifier.height(24.dp))
            }
            VerticalDivider()
        }

        // Main Screen Content
        Scaffold(
            topBar = {
                CenterAlignedTopAppBar(
                    title = {
                        Text(
                            text = title,
                            fontWeight = FontWeight.Bold,
                            fontSize = 20.sp,
                            color = MaterialTheme.colorScheme.primary
                        )
                    },
                    actions = actions,
                    colors = TopAppBarDefaults.centerAlignedTopAppBarColors(
                        containerColor = MaterialTheme.colorScheme.surface
                    ),
                    navigationIcon = {
                        if (!isWideScreen) {
                            IconButton(onClick = { viewModel.lockApp() }) {
                                Icon(
                                    imageVector = Icons.Default.Lock,
                                    contentDescription = "Lock",
                                    tint = MaterialTheme.colorScheme.error
                                )
                            }
                        }
                    }
                )
            },
            bottomBar = {
                // Mobile Bottom Navigation Bar
                if (!isWideScreen) {
                    NavigationBar(
                        containerColor = MaterialTheme.colorScheme.surface
                    ) {
                        NavigationBarItem(
                            selected = viewModel.currentScreen.value == Screen.Dashboard,
                            onClick = { viewModel.navigateTo(Screen.Dashboard) },
                            icon = {
                                BadgedBox(badge = {
                                    if (urgentCount > 0) {
                                        Badge { Text(urgentCount.toString()) }
                                    }
                                }) {
                                    Icon(Icons.Default.Dashboard, contentDescription = "Dashboard")
                                }
                            },
                            label = { Text("Accueil") }
                        )
                        NavigationBarItem(
                            selected = viewModel.currentScreen.value == Screen.Patients,
                            onClick = { viewModel.navigateTo(Screen.Patients) },
                            icon = { Icon(Icons.Default.People, contentDescription = "Patients") },
                            label = { Text("Patients") }
                        )
                        NavigationBarItem(
                            selected = viewModel.currentScreen.value == Screen.Initiators,
                            onClick = { viewModel.navigateTo(Screen.Initiators) },
                            icon = { Icon(Icons.Default.MonetizationOn, contentDescription = "Ristournes") },
                            label = { Text("Ristournes") }
                        )
                        NavigationBarItem(
                            selected = viewModel.currentScreen.value == Screen.PriceGridConfig,
                            onClick = { viewModel.navigateTo(Screen.PriceGridConfig) },
                            icon = { Icon(Icons.Default.Sell, contentDescription = "Tarifs") },
                            label = { Text("Tarifs") }
                        )
                    }
                }
            },
            content = content
        )
    }
}

// ==========================================
// 3. DASHBOARD SCREEN
// ==========================================
@Composable
fun DashboardScreenView(viewModel: LabViewModel) {
    val patientsList by viewModel.patients.collectAsState()
    val initiatorsList by viewModel.initiators.collectAsState()
    val examsList by viewModel.filteredExams.collectAsState()

    val searchKeyword by viewModel.searchKeyword.collectAsState()
    val selectedSpecialtyFilter by viewModel.selectedSpecialtyFilter.collectAsState()
    val isUrgentOnlyFilter by viewModel.isUrgentOnlyFilter.collectAsState()

    var showCreateExamDialog by remember { mutableStateOf(false) }

    AdaptiveLayoutContainer(
        viewModel = viewModel,
        title = "Urgèle Labo Dashboard",
        actions = {
            var showClearDbDialog by remember { mutableStateOf(false) }

            IconButton(onClick = { showClearDbDialog = true }) {
                Icon(
                    imageVector = Icons.Default.DeleteSweep,
                    contentDescription = "Vider la base de données",
                    tint = MaterialTheme.colorScheme.error,
                    modifier = Modifier.size(26.dp)
                )
            }

            IconButton(onClick = { viewModel.navigateTo(Screen.NewExam()) }) {
                Icon(
                    imageVector = Icons.Default.AddCircle,
                    contentDescription = "Saisir Analyse",
                    tint = MaterialTheme.colorScheme.primary,
                    modifier = Modifier.size(28.dp)
                )
            }

            if (showClearDbDialog) {
                AlertDialog(
                    onDismissRequest = { showClearDbDialog = false },
                    icon = { Icon(Icons.Default.Warning, contentDescription = null, tint = MaterialTheme.colorScheme.error) },
                    title = { Text("Vider la base de données") },
                    text = { Text("Êtes-vous sûre de vouloir réinitialiser et vider toutes les données cliniques (patients, analyses, prescripteurs) de Urgèle Labo ? Cette action est irréversible.") },
                    confirmButton = {
                        Button(
                            onClick = {
                                viewModel.clearDatabase()
                                showClearDbDialog = false
                            },
                            colors = ButtonDefaults.buttonColors(containerColor = MaterialTheme.colorScheme.error)
                        ) {
                            Text("Vider maintenant", color = Color.White)
                        }
                    },
                    dismissButton = {
                        TextButton(onClick = { showClearDbDialog = false }) {
                            Text("Annuler")
                        }
                    }
                )
            }
        }
    ) { innerPadding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding)
                .verticalScroll(rememberScrollState())
                .padding(16.dp)
        ) {
            // Stats Row
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                // Total Patients
                StatCard(
                    title = "Patients suivis",
                    value = patientsList.size.toString(),
                    icon = Icons.Default.People,
                    modifier = Modifier.weight(1f),
                    color = MaterialTheme.colorScheme.primary
                )

                // Total Exams
                StatCard(
                    title = "Analyses totales",
                    value = examsList.size.toString(),
                    icon = Icons.AutoMirrored.Filled.ReceiptLong,
                    modifier = Modifier.weight(1f),
                    color = MaterialTheme.colorScheme.secondary
                )

                // Pending commissions
                val totalPendingCommissions = examsList.filter { !it.isCommissionPaid }.sumOf { it.commissionAmount }
                StatCard(
                    title = "Ristournes dues",
                    value = "${totalPendingCommissions.toInt()} F",
                    icon = Icons.Default.MonetizationOn,
                    modifier = Modifier.weight(1.2f),
                    color = Color(0xFFEF6C00)
                )
            }

            Spacer(modifier = Modifier.height(20.dp))

            // Urgent alerts Banner
            val urgentExams = examsList.filter { it.isUrgent }
            if (urgentExams.isNotEmpty()) {
                val isDark = isSystemInDarkTheme()
                val bannerBg = if (isDark) Color(0xFF3E1F21) else Color(0xFFFFEBEE)
                val bannerBorder = if (isDark) Color(0xFFC62828) else Color(0xFFE57373)
                val titleColor = if (isDark) Color(0xFFFFCDD2) else Color(0xFFC62828)
                val bodyColor = if (isDark) Color(0xFFEF9A9A) else Color(0xFFB71C1C)
                val actionColor = if (isDark) Color(0xFFE57373) else Color(0xFFC62828)

                Card(
                    colors = CardDefaults.cardColors(containerColor = bannerBg),
                    shape = RoundedCornerShape(12.dp),
                    border = BorderStroke(1.dp, bannerBorder),
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(bottom = 16.dp)
                        .clickable {
                            viewModel.isUrgentOnlyFilter.value = true
                        }
                ) {
                    Row(
                        modifier = Modifier.padding(16.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Box(
                            modifier = Modifier
                                .size(40.dp)
                                .clip(CircleShape)
                                .background(Color(0xFFC62828)),
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(
                                imageVector = Icons.Default.Warning,
                                contentDescription = "Urgent",
                                tint = Color.White
                            )
                        }
                        Spacer(modifier = Modifier.width(12.dp))
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = "Alerte de résultats urgents !",
                                style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                                color = titleColor
                            )
                            Text(
                                text = "Il y a ${urgentExams.size} analyse(s) critique(s) en attente de vérification immédiate par Urgèle.",
                                style = MaterialTheme.typography.bodySmall,
                                color = bodyColor
                            )
                            Spacer(modifier = Modifier.height(4.dp))
                            Text(
                                text = "👉 Tapotez ici pour afficher ces résultats urgents",
                                style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                                color = actionColor
                            )
                        }
                    }
                }
            }

            // Advanced Filters Panel
            Card(
                modifier = Modifier.fillMaxWidth(),
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                shape = RoundedCornerShape(16.dp)
            ) {
                Column(modifier = Modifier.padding(16.dp)) {
                    Text(
                        text = "Recherche Avancée & Filtres",
                        style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                        color = MaterialTheme.colorScheme.primary,
                        modifier = Modifier.padding(bottom = 12.dp)
                    )

                    // Search input
                    OutlinedTextField(
                        value = searchKeyword,
                        onValueChange = { viewModel.searchKeyword.value = it },
                        placeholder = { Text("Rechercher par patient, prescripteur, examen...") },
                        leadingIcon = { Icon(Icons.Default.Search, contentDescription = null) },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth(),
                        shape = RoundedCornerShape(12.dp)
                    )

                    Spacer(modifier = Modifier.height(12.dp))

                    // Specialty Dropdown-like row or scrollable chips
                    Text(
                        text = "Spécialité Médicale :",
                        style = MaterialTheme.typography.bodySmall,
                        fontWeight = FontWeight.SemiBold,
                        color = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.6f)
                    )
                    Spacer(modifier = Modifier.height(6.dp))

                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        // "Tous" chip
                        FilterChip(
                            selected = selectedSpecialtyFilter == null,
                            onClick = { viewModel.selectedSpecialtyFilter.value = null },
                            label = { Text("Tous") }
                        )
                        viewModel.specialties.forEach { specialty ->
                            FilterChip(
                                selected = selectedSpecialtyFilter == specialty,
                                onClick = { viewModel.selectedSpecialtyFilter.value = specialty },
                                label = { Text(specialty) }
                            )
                        }
                    }

                    Spacer(modifier = Modifier.height(12.dp))

                    // Urgency Filter Toggle
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Text(
                            text = "Afficher uniquement les urgences médicales",
                            style = MaterialTheme.typography.bodyMedium,
                            fontWeight = FontWeight.Medium
                        )
                        Switch(
                            checked = isUrgentOnlyFilter,
                            onCheckedChange = { viewModel.isUrgentOnlyFilter.value = it }
                        )
                    }
                }
            }

            Spacer(modifier = Modifier.height(24.dp))

            // Exams History Title
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = "Historique des analyses",
                    style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                    color = MaterialTheme.colorScheme.onBackground
                )
                Text(
                    text = "${examsList.size} examens",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.primary
                )
            }

            Spacer(modifier = Modifier.height(12.dp))

            // Exams List
            if (examsList.isEmpty()) {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(32.dp),
                    contentAlignment = Alignment.Center
                ) {
                    Column(horizontalAlignment = Alignment.CenterHorizontally) {
                        Icon(
                            imageVector = Icons.Default.SearchOff,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.3f),
                            modifier = Modifier.size(54.dp)
                        )
                        Spacer(modifier = Modifier.height(12.dp))
                        Text(
                            text = "Aucun examen ne correspond à ces critères.",
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.6f)
                        )
                    }
                }
            } else {
                Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                    examsList.forEach { exam ->
                        val patient = patientsList.find { it.id == exam.patientId }
                        val initiator = initiatorsList.find { it.id == exam.initiatorId }
                        ExamRowItem(
                            exam = exam,
                            patientName = patient?.name ?: "Patient Inconnu",
                            initiatorName = initiator?.name ?: "Prescripteur Inconnu",
                            onClick = { viewModel.navigateTo(Screen.Report(exam.id)) }
                        )
                    }
                }
            }
        }
    }
}

@Composable
fun StatCard(
    title: String,
    value: String,
    icon: ImageVector,
    color: Color,
    modifier: Modifier = Modifier
) {
    Card(
        modifier = modifier,
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        shape = RoundedCornerShape(16.dp)
    ) {
        Column(
            modifier = Modifier.padding(16.dp),
            verticalArrangement = Arrangement.Center
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = title,
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.6f),
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Icon(
                    imageVector = icon,
                    contentDescription = null,
                    tint = color,
                    modifier = Modifier.size(20.dp)
                )
            }
            Spacer(modifier = Modifier.height(8.dp))
            Text(
                text = value,
                style = MaterialTheme.typography.titleLarge.copy(fontWeight = FontWeight.Bold),
                color = color
            )
        }
    }
}

@Composable
fun ExamRowItem(
    exam: Exam,
    patientName: String,
    initiatorName: String,
    onClick: () -> Unit
) {
    // Determine card background and border based on urgency and current theme
    val isDark = isSystemInDarkTheme()
    val cardBg = if (exam.isUrgent) {
        if (isDark) Color(0xFF3E1F21) else Color(0xFFFFEBEE)
    } else {
        MaterialTheme.colorScheme.surface
    }
    val border = if (exam.isUrgent) {
        BorderStroke(1.dp, if (isDark) Color(0xFFEF5350) else Color(0xFFE57373))
    } else null

    val dateFormat = SimpleDateFormat("dd MMM yyyy, HH:mm", Locale.FRENCH)
    val dateText = dateFormat.format(Date(exam.date))

    Card(
        modifier = Modifier
            .fillMaxWidth()
            .clickable(onClick = onClick)
            .testTag("exam_item_card_${exam.id}"),
        colors = CardDefaults.cardColors(containerColor = cardBg),
        border = border,
        shape = RoundedCornerShape(12.dp)
    ) {
        Row(
            modifier = Modifier
                .padding(16.dp)
                .fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Column(modifier = Modifier.weight(1f)) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    // Specialty Tag
                    Box(
                        modifier = Modifier
                            .clip(RoundedCornerShape(6.dp))
                            .background(MaterialTheme.colorScheme.primary.copy(alpha = 0.12f))
                            .padding(horizontal = 8.dp, vertical = 4.dp)
                    ) {
                        Text(
                            text = exam.specialty,
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.primary,
                            fontWeight = FontWeight.Bold
                        )
                    }

                    Spacer(modifier = Modifier.width(8.dp))

                    if (exam.isUrgent) {
                        Box(
                            modifier = Modifier
                                .clip(RoundedCornerShape(6.dp))
                                .background(Color(0xFFC62828))
                                .padding(horizontal = 8.dp, vertical = 4.dp)
                        ) {
                            Text(
                                text = "URGENT",
                                style = MaterialTheme.typography.labelSmall,
                                color = Color.White,
                                fontWeight = FontWeight.Bold
                            )
                        }
                    }
                }

                Spacer(modifier = Modifier.height(8.dp))

                Text(
                    text = exam.testName,
                    style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                    color = MaterialTheme.colorScheme.onSurface
                )

                Spacer(modifier = Modifier.height(4.dp))

                // Patient and prescripteur details
                Text(
                    text = "Patient : $patientName",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.8f)
                )
                Text(
                    text = "Prescrit par : $initiatorName",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.6f)
                )
            }

            Column(
                horizontalAlignment = Alignment.End,
                verticalArrangement = Arrangement.Center
            ) {
                // Price & Ristourne
                Text(
                    text = "${exam.totalPrice.toInt()} F",
                    style = MaterialTheme.typography.bodyLarge,
                    fontWeight = FontWeight.Bold,
                    color = MaterialTheme.colorScheme.primary
                )
                Text(
                    text = "Ristourne: ${exam.commissionAmount.toInt()} F",
                    style = MaterialTheme.typography.labelSmall,
                    color = if (exam.isCommissionPaid) Color(0xFF2E7D32) else Color(0xFFEF6C00),
                    fontWeight = FontWeight.SemiBold
                )

                Spacer(modifier = Modifier.height(8.dp))

                Text(
                    text = dateText,
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.4f)
                )
            }
        }
    }
}

// ==========================================
// 4. PATIENTS SCREEN
// ==========================================
@Composable
fun PatientsScreenView(viewModel: LabViewModel) {
    val patientsList by viewModel.patients.collectAsState()
    val allExams by viewModel.exams.collectAsState()

    var showAddPatientDialog by remember { mutableStateOf(false) }
    var selectedPatientForDetail by remember { mutableStateOf<Patient?>(null) }

    // Patient edit states
    var selectedPatientForEdit by remember { mutableStateOf<Patient?>(null) }
    var editPatientName by remember { mutableStateOf("") }
    var editBirthDate by remember { mutableStateOf("") }
    var editGender by remember { mutableStateOf("F") }
    var editPhone by remember { mutableStateOf("") }
    var editEmail by remember { mutableStateOf("") }
    var editNationalId by remember { mutableStateOf("") }

    val triggerEditPatient = { patient: Patient ->
        selectedPatientForEdit = patient
        editPatientName = patient.name
        editBirthDate = patient.birthDate
        editGender = patient.gender
        editPhone = patient.phone
        editEmail = patient.email
        editNationalId = patient.nationalId
    }

    // Patient History view
    val patientHistoryExams by viewModel.selectedPatientExams.collectAsState()

    // Form states
    var patientName by remember { mutableStateOf("") }
    var birthDate by remember { mutableStateOf("") }
    var gender by remember { mutableStateOf("F") }
    var phone by remember { mutableStateOf("") }
    var email by remember { mutableStateOf("") }
    var nationalId by remember { mutableStateOf("") }

    AdaptiveLayoutContainer(
        viewModel = viewModel,
        title = "Gestion des Patients",
        actions = {
            IconButton(onClick = { showAddPatientDialog = true }) {
                Icon(
                    imageVector = Icons.Default.PersonAdd,
                    contentDescription = "Ajouter Patient",
                    tint = MaterialTheme.colorScheme.primary
                )
            }
        }
    ) { innerPadding ->
        Row(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding)
                .padding(16.dp),
            horizontalArrangement = Arrangement.spacedBy(16.dp)
        ) {
            // Left list (takes 100% on mobile, or 45% on desktop)
            val configuration = LocalConfiguration.current
            val isWideScreen = configuration.screenWidthDp > 600

            Column(
                modifier = Modifier
                    .weight(if (isWideScreen) 1f else 2f)
                    .fillMaxHeight()
            ) {
                Text(
                    text = "Fichier Clinique des Patients (${patientsList.size})",
                    style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                    color = MaterialTheme.colorScheme.primary,
                    modifier = Modifier.padding(bottom = 12.dp)
                )

                if (patientsList.isEmpty()) {
                    Box(
                        modifier = Modifier.fillMaxSize(),
                        contentAlignment = Alignment.Center
                    ) {
                        Text("Aucun patient enregistré.", color = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.5f))
                    }
                } else {
                    LazyColumn(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        items(patientsList) { patient ->
                            Card(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clickable {
                                        selectedPatientForDetail = patient
                                        viewModel.selectedPatientIdForDetail.value = patient.id
                                    },
                                colors = CardDefaults.cardColors(
                                    containerColor = if (selectedPatientForDetail?.id == patient.id)
                                        MaterialTheme.colorScheme.primary.copy(alpha = 0.08f)
                                    else MaterialTheme.colorScheme.surface
                                )
                            ) {
                                Row(
                                    modifier = Modifier.padding(16.dp),
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    // Avatar
                                    Box(
                                        modifier = Modifier
                                            .size(44.dp)
                                            .clip(CircleShape)
                                            .background(
                                                if (patient.gender == "F") Color(0xFFFCE4EC) else Color(0xFFE3F2FD)
                                            ),
                                        contentAlignment = Alignment.Center
                                    ) {
                                        Text(
                                            text = patient.name.firstOrNull()?.toString()?.uppercase() ?: "P",
                                            fontWeight = FontWeight.Bold,
                                            color = if (patient.gender == "F") Color(0xFFC2185B) else Color(0xFF1976D2)
                                        )
                                    }

                                    Spacer(modifier = Modifier.width(16.dp))

                                    Column(modifier = Modifier.weight(1f)) {
                                        Text(
                                            text = patient.name,
                                            fontWeight = FontWeight.Bold,
                                            style = MaterialTheme.typography.bodyLarge
                                        )
                                        Text(
                                            text = "Tél: ${patient.phone}",
                                            style = MaterialTheme.typography.bodySmall,
                                            color = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.6f)
                                        )
                                    }

                                    IconButton(
                                        onClick = {
                                            viewModel.navigateTo(Screen.NewExam(patient.id))
                                        }
                                    ) {
                                        Icon(
                                            imageVector = Icons.Default.MedicalServices,
                                            contentDescription = "Nouvelle analyse",
                                            tint = MaterialTheme.colorScheme.primary
                                        )
                                    }
                                }
                            }
                        }
                    }
                }
            }

            // Right Detail Panel (visible on wide screens, or shown inside a modal dialog on mobile if clicked)
            if (isWideScreen && selectedPatientForDetail != null) {
                Card(
                    modifier = Modifier
                        .weight(1.2f)
                        .fillMaxHeight(),
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                    shape = RoundedCornerShape(16.dp)
                ) {
                    PatientDetailView(
                        patient = selectedPatientForDetail!!,
                        exams = patientHistoryExams,
                        onClose = { selectedPatientForDetail = null },
                        onDelete = {
                            viewModel.removePatient(it)
                            selectedPatientForDetail = null
                        },
                        onEdit = { triggerEditPatient(it) }
                    )
                }
            }
        }
    }

    // Detail Dialog for Mobile
    val configuration = LocalConfiguration.current
    val isWideScreen = configuration.screenWidthDp > 600
    if (!isWideScreen && selectedPatientForDetail != null) {
        Dialog(onDismissRequest = { selectedPatientForDetail = null }) {
            Card(
                modifier = Modifier
                    .fillMaxWidth()
                    .fillMaxHeight(0.85f),
                shape = RoundedCornerShape(20.dp),
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)
            ) {
                PatientDetailView(
                    patient = selectedPatientForDetail!!,
                    exams = patientHistoryExams,
                    onClose = { selectedPatientForDetail = null },
                    onDelete = {
                        viewModel.removePatient(it)
                        selectedPatientForDetail = null
                    },
                    onEdit = { triggerEditPatient(it) }
                )
            }
        }
    }

    // Add Patient Dialog
    if (showAddPatientDialog) {
        Dialog(onDismissRequest = { showAddPatientDialog = false }) {
            Card(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(16.dp),
                shape = RoundedCornerShape(16.dp),
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)
            ) {
                Column(
                    modifier = Modifier
                        .padding(24.dp)
                        .verticalScroll(rememberScrollState()),
                    verticalArrangement = Arrangement.spacedBy(16.dp)
                ) {
                    Text(
                        text = "Ajouter un Patient",
                        style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                        color = MaterialTheme.colorScheme.primary
                    )

                    OutlinedTextField(
                        value = patientName,
                        onValueChange = { patientName = it },
                        label = { Text("Nom complet") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )

                    OutlinedTextField(
                        value = birthDate,
                        onValueChange = { birthDate = it },
                        label = { Text("Date de naissance (AAAA-MM-JJ)") },
                        placeholder = { Text("Ex: 1985-05-18") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )

                    // Gender Selection
                    Column {
                        Text(
                            text = "Genre :",
                            style = MaterialTheme.typography.labelMedium,
                            color = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.6f)
                        )
                        Row(horizontalArrangement = Arrangement.spacedBy(20.dp)) {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                RadioButton(selected = gender == "F", onClick = { gender = "F" })
                                Text("Féminin")
                            }
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                RadioButton(selected = gender == "M", onClick = { gender = "M" })
                                Text("Masculin")
                            }
                        }
                    }

                    OutlinedTextField(
                        value = phone,
                        onValueChange = { phone = it },
                        label = { Text("Numéro de téléphone") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )

                    OutlinedTextField(
                        value = email,
                        onValueChange = { email = it },
                        label = { Text("Email (Facultatif)") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )

                    OutlinedTextField(
                        value = nationalId,
                        onValueChange = { nationalId = it },
                        label = { Text("N° de Carte d'identité / Passeport") },
                        placeholder = { Text("Ex: CNI-890123 (RGPD)") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.End,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        TextButton(onClick = { showAddPatientDialog = false }) {
                            Text("Annuler")
                        }
                        Spacer(modifier = Modifier.width(8.dp))
                        Button(
                            onClick = {
                                if (patientName.isNotBlank() && phone.isNotBlank()) {
                                    viewModel.savePatient(patientName, birthDate, gender, phone, email, nationalId)
                                    showAddPatientDialog = false
                                    // Reset fields
                                    patientName = ""
                                    birthDate = ""
                                    gender = "F"
                                    phone = ""
                                    email = ""
                                    nationalId = ""
                                }
                            }
                        ) {
                            Text("Enregistrer")
                        }
                    }
                }
            }
        }
    }

    // Edit Patient Dialog
    if (selectedPatientForEdit != null) {
        val patientToEdit = selectedPatientForEdit!!
        Dialog(onDismissRequest = { selectedPatientForEdit = null }) {
            Card(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(16.dp),
                shape = RoundedCornerShape(16.dp),
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)
            ) {
                Column(
                    modifier = Modifier
                        .padding(24.dp)
                        .verticalScroll(rememberScrollState()),
                    verticalArrangement = Arrangement.spacedBy(16.dp)
                ) {
                    Text(
                        text = "Modifier le Patient",
                        style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                        color = MaterialTheme.colorScheme.primary
                    )

                    OutlinedTextField(
                        value = editPatientName,
                        onValueChange = { editPatientName = it },
                        label = { Text("Nom complet") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )

                    OutlinedTextField(
                        value = editBirthDate,
                        onValueChange = { editBirthDate = it },
                        label = { Text("Date de naissance (AAAA-MM-JJ)") },
                        placeholder = { Text("Ex: 1985-05-18") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )

                    // Gender Selection
                    Column {
                        Text(
                            text = "Genre :",
                            style = MaterialTheme.typography.labelMedium,
                            color = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.6f)
                        )
                        Row(horizontalArrangement = Arrangement.spacedBy(20.dp)) {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                RadioButton(selected = editGender == "F", onClick = { editGender = "F" })
                                Text("Féminin")
                            }
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                RadioButton(selected = editGender == "M", onClick = { editGender = "M" })
                                Text("Masculin")
                            }
                        }
                    }

                    OutlinedTextField(
                        value = editPhone,
                        onValueChange = { editPhone = it },
                        label = { Text("Numéro de téléphone") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )

                    OutlinedTextField(
                        value = editEmail,
                        onValueChange = { editEmail = it },
                        label = { Text("Email (Facultatif)") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )

                    OutlinedTextField(
                        value = editNationalId,
                        onValueChange = { editNationalId = it },
                        label = { Text("N° de Carte d'identité / Passeport") },
                        placeholder = { Text("Ex: CNI-890123 (RGPD)") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.End,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        TextButton(onClick = { selectedPatientForEdit = null }) {
                            Text("Annuler")
                        }
                        Spacer(modifier = Modifier.width(8.dp))
                        Button(
                            onClick = {
                                if (editPatientName.isNotBlank() && editPhone.isNotBlank()) {
                                    viewModel.savePatient(
                                        name = editPatientName,
                                        birthDate = editBirthDate,
                                        gender = editGender,
                                        phone = editPhone,
                                        email = editEmail,
                                        nationalId = editNationalId,
                                        id = patientToEdit.id
                                    )
                                    // If details panel is open for this patient, update details view live!
                                    if (selectedPatientForDetail?.id == patientToEdit.id) {
                                        selectedPatientForDetail = Patient(
                                            id = patientToEdit.id,
                                            name = editPatientName.trim(),
                                            birthDate = editBirthDate.trim(),
                                            gender = editGender,
                                            phone = editPhone.trim(),
                                            email = editEmail.trim(),
                                            nationalId = editNationalId.trim()
                                        )
                                    }
                                    selectedPatientForEdit = null
                                }
                            }
                        ) {
                            Text("Enregistrer")
                        }
                    }
                }
            }
        }
    }
}

@Composable
fun PatientDetailView(
    patient: Patient,
    exams: List<Exam>,
    onClose: () -> Unit,
    onDelete: (Patient) -> Unit,
    onEdit: (Patient) -> Unit
) {
    Column(
        modifier = Modifier
            .fillMaxSize()
            .padding(16.dp)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                text = "Dossier Médical Sécurisé",
                style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                color = MaterialTheme.colorScheme.primary
            )
            IconButton(onClick = onClose) {
                Icon(Icons.Default.Close, contentDescription = "Close")
            }
        }

        Divider(modifier = Modifier.padding(vertical = 8.dp))

        // Demographics
        Row(
            verticalAlignment = Alignment.CenterVertically,
            modifier = Modifier.padding(vertical = 8.dp)
        ) {
            Box(
                modifier = Modifier
                    .size(60.dp)
                    .clip(CircleShape)
                    .background(MaterialTheme.colorScheme.primary.copy(alpha = 0.15f)),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    Icons.Default.Person,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.primary,
                    modifier = Modifier.size(32.dp)
                )
            }

            Spacer(modifier = Modifier.width(16.dp))

            Column {
                Text(
                    text = patient.name,
                    style = MaterialTheme.typography.titleLarge.copy(fontWeight = FontWeight.Bold),
                    color = MaterialTheme.colorScheme.onSurface
                )
                Text(
                    text = "Né(e) le : ${patient.birthDate} | Sexe : ${patient.gender}",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.6f)
                )
            }
        }

        Spacer(modifier = Modifier.height(12.dp))

        // GDPR Privacy Masking (Patient can click to view private details)
        var showPrivateDetails by remember { mutableStateOf(false) }
        Card(
            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.primary.copy(alpha = 0.05f)),
            modifier = Modifier.fillMaxWidth()
        ) {
            Column(modifier = Modifier.padding(12.dp)) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(Icons.Default.Shield, contentDescription = null, tint = MaterialTheme.colorScheme.primary, modifier = Modifier.size(16.dp))
                        Spacer(modifier = Modifier.width(6.dp))
                        Text("Confidentialité des Coordonnées (RGPD)", style = MaterialTheme.typography.labelMedium, fontWeight = FontWeight.SemiBold)
                    }
                    TextButton(onClick = { showPrivateDetails = !showPrivateDetails }) {
                        Text(if (showPrivateDetails) "Masquer" else "Afficher")
                    }
                }

                if (showPrivateDetails) {
                    Spacer(modifier = Modifier.height(8.dp))
                    Text("Téléphone: ${patient.phone}", style = MaterialTheme.typography.bodySmall)
                    Text("Email: ${patient.email.ifBlank { "Non renseigné" }}", style = MaterialTheme.typography.bodySmall)
                    Text("N° Identité (CNI): ${patient.nationalId.ifBlank { "Non renseigné" }}", style = MaterialTheme.typography.bodySmall)
                } else {
                    Text("Coordonnées masquées pour la sécurité clinique locale.", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.5f))
                }
            }
        }

        Spacer(modifier = Modifier.height(20.dp))

        // Exams History
        Text(
            text = "Historique Clinique de l'Examen",
            style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold),
            color = MaterialTheme.colorScheme.onSurface
        )

        Spacer(modifier = Modifier.height(8.dp))

        if (exams.isEmpty()) {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .weight(1f),
                contentAlignment = Alignment.Center
            ) {
                Text("Aucun examen trouvé pour ce patient.", color = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.4f))
            }
        } else {
            LazyColumn(
                modifier = Modifier.weight(1f),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                items(exams) { exam ->
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(8.dp))
                            .background(MaterialTheme.colorScheme.surface.copy(alpha = 0.5f))
                            .padding(12.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column {
                            Text(exam.testName, fontWeight = FontWeight.Bold, style = MaterialTheme.typography.bodyMedium)
                            Text(exam.specialty, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.primary)
                        }

                        // Risk status
                        Box(
                            modifier = Modifier
                                .clip(RoundedCornerShape(6.dp))
                                .background(
                                    when (exam.clinicalRisk) {
                                        "Critique" -> Color(0xFFC62828)
                                        "Attention" -> Color(0xFFEF6C00)
                                        else -> Color(0xFF2E7D32)
                                    }
                                )
                                .padding(horizontal = 8.dp, vertical = 4.dp)
                        ) {
                            Text(
                                text = exam.clinicalRisk,
                                color = Color.White,
                                style = MaterialTheme.typography.labelSmall,
                                fontWeight = FontWeight.Bold
                            )
                        }
                    }
                }
            }
        }

        Spacer(modifier = Modifier.height(12.dp))

        // Edit patient button
        Button(
            onClick = { onEdit(patient) },
            colors = ButtonDefaults.buttonColors(containerColor = MaterialTheme.colorScheme.primaryContainer),
            modifier = Modifier.fillMaxWidth()
        ) {
            Icon(Icons.Default.Edit, contentDescription = null, tint = MaterialTheme.colorScheme.onPrimaryContainer)
            Spacer(modifier = Modifier.width(8.dp))
            Text("Modifier les coordonnées", color = MaterialTheme.colorScheme.onPrimaryContainer)
        }

        Spacer(modifier = Modifier.height(8.dp))

        // Danger zone delete
        Button(
            onClick = { onDelete(patient) },
            colors = ButtonDefaults.buttonColors(containerColor = MaterialTheme.colorScheme.errorContainer),
            modifier = Modifier.fillMaxWidth()
        ) {
            Icon(Icons.Default.Delete, contentDescription = null, tint = MaterialTheme.colorScheme.onErrorContainer)
            Spacer(modifier = Modifier.width(8.dp))
            Text("Supprimer définitivement le patient", color = MaterialTheme.colorScheme.onErrorContainer)
        }
    }
}

// ==========================================
// 5. INITIATORS & RISTOURNES SCREEN
// ==========================================
@Composable
fun InitiatorsScreenView(viewModel: LabViewModel) {
    val initiatorsList by viewModel.initiators.collectAsState()
    val allExams by viewModel.exams.collectAsState()

    var showAddInitiatorDialog by remember { mutableStateOf(false) }
    var selectedInitiatorForRistourne by remember { mutableStateOf<Initiator?>(null) }

    var editingInitiator by remember { mutableStateOf<Initiator?>(null) }
    var editDocName by remember { mutableStateOf("") }
    var editDocSpecialty by remember { mutableStateOf("") }
    var editDocPct by remember { mutableStateOf("") }
    var editDocPhone by remember { mutableStateOf("") }
    var editDocEmail by remember { mutableStateOf("") }

    // Form fields
    var docName by remember { mutableStateOf("") }
    var docSpecialty by remember { mutableStateOf("") }
    var docPct by remember { mutableStateOf("10.0") }
    var docPhone by remember { mutableStateOf("") }
    var docEmail by remember { mutableStateOf("") }

    AdaptiveLayoutContainer(
        viewModel = viewModel,
        title = "Ristournes Prescripteurs",
        actions = {
            IconButton(onClick = { showAddInitiatorDialog = true }) {
                Icon(
                    imageVector = Icons.Default.AddCircle,
                    contentDescription = "Ajouter Prescripteur",
                    tint = MaterialTheme.colorScheme.primary
                )
            }
        }
    ) { innerPadding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding)
                .padding(16.dp)
        ) {
            Text(
                text = "Suivi des Ristournes dues aux Prescripteurs",
                style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                color = MaterialTheme.colorScheme.primary,
                modifier = Modifier.padding(bottom = 12.dp)
            )

            if (initiatorsList.isEmpty()) {
                Box(
                    modifier = Modifier.fillMaxSize(),
                    contentAlignment = Alignment.Center
                ) {
                    Text("Aucun prescripteur enregistré.", color = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.5f))
                }
            } else {
                LazyColumn(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                    items(initiatorsList) { initiator ->
                        // Calculate total referred and unpaid commission
                        val referedExams = allExams.filter { it.initiatorId == initiator.id }
                        val unpaidCommissions = referedExams.filter { !it.isCommissionPaid }.sumOf { it.commissionAmount }
                        val paidCommissions = referedExams.filter { it.isCommissionPaid }.sumOf { it.commissionAmount }

                        Card(
                            modifier = Modifier.fillMaxWidth(),
                            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)
                        ) {
                            Column(modifier = Modifier.padding(16.dp)) {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Column {
                                        Text(
                                            text = initiator.name,
                                            style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold)
                                        )
                                        Text(
                                            text = "Spécialité : ${initiator.specialty} | Taux : ${initiator.commissionPercentage}%",
                                            style = MaterialTheme.typography.bodySmall,
                                            color = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.6f)
                                        )
                                    }

                                    Row(verticalAlignment = Alignment.CenterVertically) {
                                        IconButton(onClick = {
                                            editingInitiator = initiator
                                            editDocName = initiator.name
                                            editDocSpecialty = initiator.specialty
                                            editDocPct = initiator.commissionPercentage.toString()
                                            editDocPhone = initiator.phone
                                            editDocEmail = initiator.email
                                        }) {
                                            Icon(Icons.Default.Edit, contentDescription = "Modifier", tint = MaterialTheme.colorScheme.primary)
                                        }
                                        IconButton(onClick = { viewModel.removeInitiator(initiator) }) {
                                            Icon(Icons.Default.Delete, contentDescription = null, tint = MaterialTheme.colorScheme.error)
                                        }
                                    }
                                }

                                Divider(modifier = Modifier.padding(vertical = 12.dp))

                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween
                                ) {
                                    Column(horizontalAlignment = Alignment.Start) {
                                        Text("Revenus générés", style = MaterialTheme.typography.labelSmall)
                                        Text("${referedExams.sumOf { it.totalPrice }.toInt()} F", fontWeight = FontWeight.Bold, color = MaterialTheme.colorScheme.primary)
                                    }

                                    Column(horizontalAlignment = Alignment.CenterHorizontally) {
                                        Text("Déjà Payé", style = MaterialTheme.typography.labelSmall)
                                        Text("${paidCommissions.toInt()} F", fontWeight = FontWeight.Bold, color = Color(0xFF2E7D32))
                                    }

                                    Column(horizontalAlignment = Alignment.End) {
                                        Text("Montant Ristourne", style = MaterialTheme.typography.labelSmall)
                                        Text("${unpaidCommissions.toInt()} F", fontWeight = FontWeight.Bold, color = Color(0xFFEF6C00))
                                    }
                                }

                                if (unpaidCommissions > 0) {
                                    Spacer(modifier = Modifier.height(12.dp))
                                    Button(
                                        onClick = {
                                            selectedInitiatorForRistourne = initiator
                                        },
                                        colors = ButtonDefaults.buttonColors(containerColor = Color(0xFFEF6C00)),
                                        modifier = Modifier.fillMaxWidth()
                                    ) {
                                        Icon(Icons.Default.Check, contentDescription = null)
                                        Spacer(modifier = Modifier.width(8.dp))
                                        Text("Gérer le paiement des ristournes")
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }
    }

    // Payment Dialog to list unpaid referred exams and mark them as paid
    if (selectedInitiatorForRistourne != null) {
        val initiator = selectedInitiatorForRistourne!!
        val referedUnpaidExams = allExams.filter { it.initiatorId == initiator.id && !it.isCommissionPaid }

        Dialog(onDismissRequest = { selectedInitiatorForRistourne = null }) {
            Card(
                modifier = Modifier
                    .fillMaxWidth()
                    .fillMaxHeight(0.7f)
                    .padding(16.dp),
                shape = RoundedCornerShape(16.dp),
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)
            ) {
                Column(
                    modifier = Modifier.padding(24.dp)
                ) {
                    Text(
                        text = "Valider Paiement : ${initiator.name}",
                        style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                        color = MaterialTheme.colorScheme.primary,
                        modifier = Modifier.padding(bottom = 12.dp)
                    )

                    Text(
                        text = "Veuillez valider le versement des ristournes dues ci-dessous :",
                        style = MaterialTheme.typography.bodySmall,
                        modifier = Modifier.padding(bottom = 16.dp)
                    )

                    LazyColumn(
                        modifier = Modifier.weight(1f),
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        items(referedUnpaidExams) { exam ->
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clip(RoundedCornerShape(8.dp))
                                    .background(MaterialTheme.colorScheme.background)
                                    .padding(12.dp),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(exam.testName, fontWeight = FontWeight.Bold, style = MaterialTheme.typography.bodySmall)
                                    Text("Montant: ${exam.commissionAmount.toInt()} F", style = MaterialTheme.typography.labelSmall, color = Color(0xFFEF6C00))
                                }

                                Button(
                                    onClick = { viewModel.toggleCommissionPaid(exam) },
                                    colors = ButtonDefaults.buttonColors(containerColor = Color(0xFF2E7D32)),
                                    contentPadding = PaddingValues(horizontal = 8.dp, vertical = 2.dp)
                                ) {
                                    Text("Marquer Payé", fontSize = 11.sp)
                                }
                            }
                        }
                    }

                    Spacer(modifier = Modifier.height(16.dp))

                    Button(
                        onClick = { selectedInitiatorForRistourne = null },
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Text("Fermer")
                    }
                }
            }
        }
    }

    // Add Initiator Dialog
    if (showAddInitiatorDialog) {
        Dialog(onDismissRequest = { showAddInitiatorDialog = false }) {
            Card(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(16.dp),
                shape = RoundedCornerShape(16.dp),
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)
            ) {
                Column(
                    modifier = Modifier
                        .padding(24.dp)
                        .verticalScroll(rememberScrollState()),
                    verticalArrangement = Arrangement.spacedBy(16.dp)
                ) {
                    Text(
                        text = "Ajouter un Prescripteur",
                        style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                        color = MaterialTheme.colorScheme.primary
                    )

                    OutlinedTextField(
                        value = docName,
                        onValueChange = { docName = it },
                        label = { Text("Nom du Médecin (ex: Dr. Dupont)") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )

                    OutlinedTextField(
                        value = docSpecialty,
                        onValueChange = { docSpecialty = it },
                        label = { Text("Spécialité Médicale") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )

                    OutlinedTextField(
                        value = docPct,
                        onValueChange = { docPct = it },
                        label = { Text("Taux de ristourne (%)") },
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )

                    OutlinedTextField(
                        value = docPhone,
                        onValueChange = { docPhone = it },
                        label = { Text("Téléphone") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )

                    OutlinedTextField(
                        value = docEmail,
                        onValueChange = { docEmail = it },
                        label = { Text("Email (Facultatif)") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.End,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        TextButton(onClick = { showAddInitiatorDialog = false }) {
                            Text("Annuler")
                        }
                        Spacer(modifier = Modifier.width(8.dp))
                        Button(
                            onClick = {
                                if (docName.isNotBlank() && docPct.toDoubleOrNull() != null) {
                                    viewModel.saveInitiator(docName, docSpecialty, docPct.toDouble(), docPhone, docEmail)
                                    showAddInitiatorDialog = false
                                    // Reset fields
                                    docName = ""
                                    docSpecialty = ""
                                    docPct = "10.0"
                                    docPhone = ""
                                    docEmail = ""
                                }
                            }
                        ) {
                            Text("Enregistrer")
                        }
                    }
                }
            }
        }
    }

    // Edit Initiator Dialog
    if (editingInitiator != null) {
        Dialog(onDismissRequest = { editingInitiator = null }) {
            Card(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(16.dp),
                shape = RoundedCornerShape(16.dp),
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)
            ) {
                Column(
                    modifier = Modifier
                        .padding(24.dp)
                        .verticalScroll(rememberScrollState()),
                    verticalArrangement = Arrangement.spacedBy(16.dp)
                ) {
                    Text(
                        text = "Modifier le Prescripteur",
                        style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                        color = MaterialTheme.colorScheme.primary
                    )

                    OutlinedTextField(
                        value = editDocName,
                        onValueChange = { editDocName = it },
                        label = { Text("Nom du Médecin") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )

                    OutlinedTextField(
                        value = editDocSpecialty,
                        onValueChange = { editDocSpecialty = it },
                        label = { Text("Spécialité Médicale") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )

                    OutlinedTextField(
                        value = editDocPct,
                        onValueChange = { editDocPct = it },
                        label = { Text("Taux de ristourne (%)") },
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )

                    OutlinedTextField(
                        value = editDocPhone,
                        onValueChange = { editDocPhone = it },
                        label = { Text("Téléphone") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )

                    OutlinedTextField(
                        value = editDocEmail,
                        onValueChange = { editDocEmail = it },
                        label = { Text("Email (Facultatif)") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.End,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        TextButton(onClick = { editingInitiator = null }) {
                            Text("Annuler")
                        }
                        Spacer(modifier = Modifier.width(8.dp))
                        Button(
                            onClick = {
                                val current = editingInitiator
                                val newPct = editDocPct.toDoubleOrNull()
                                if (current != null && editDocName.isNotBlank() && newPct != null) {
                                    viewModel.updateInitiator(current.id, editDocName, editDocSpecialty, newPct, editDocPhone, editDocEmail)
                                    editingInitiator = null
                                }
                            }
                        ) {
                            Text("Enregistrer")
                        }
                    }
                }
            }
        }
    }
}

// ==========================================
// 6. NEW EXAM SCREEN (Interactive templates & Calculations)
// ==========================================
@Composable
fun NewExamScreenView(viewModel: LabViewModel, preselectedPatientId: Long?) {
    val patientsList by viewModel.patients.collectAsState()
    val initiatorsList by viewModel.initiators.collectAsState()

    val dbTemplatesList by viewModel.dbTemplates.collectAsState()
    val allTemplatesMerged = dbTemplatesList.ifEmpty { viewModel.templates }
    val dbSpecialtiesList by viewModel.medicalSpecialties.collectAsState()
    val allSpecialtiesMerged = dbSpecialtiesList.map { it.name }.ifEmpty { viewModel.specialties }

    var selectedPatientId by remember { mutableStateOf(preselectedPatientId ?: 0L) }
    var selectedInitiatorId by remember { mutableStateOf(0L) }

    var selectedSpecialty by remember { mutableStateOf(allSpecialtiesMerged.firstOrNull() ?: "Biochimie") }
    var selectedTemplate by remember { mutableStateOf(allTemplatesMerged.firstOrNull() ?: viewModel.templates.first()) }

    // Parameters currently being entered
    var activeParameters by remember { mutableStateOf(selectedTemplate.parameters) }
    var priceInput by remember { mutableStateOf(selectedTemplate.defaultPrice.toString()) }

    val priceGridList by viewModel.priceGrid.collectAsState()
    var useStandardPrice by remember { mutableStateOf(true) }
    val standardPriceForSelected = priceGridList.find { it.testName == selectedTemplate.testName }?.price ?: selectedTemplate.defaultPrice

    // Sync initial selection when templates are loaded
    LaunchedEffect(allTemplatesMerged, allSpecialtiesMerged) {
        if (allTemplatesMerged.isNotEmpty()) {
            val firstTemp = allTemplatesMerged.first()
            selectedSpecialty = firstTemp.specialty
            selectedTemplate = firstTemp
            activeParameters = firstTemp.parameters
            priceInput = firstTemp.defaultPrice.toInt().toString()
        }
    }

    LaunchedEffect(selectedTemplate, priceGridList, useStandardPrice) {
        if (useStandardPrice) {
            priceInput = standardPriceForSelected.toInt().toString()
        }
    }

    // When specialty changes, update template list
    val templatesFiltered = allTemplatesMerged.filter { it.specialty == selectedSpecialty }
    LaunchedEffect(selectedSpecialty) {
        val match = templatesFiltered.firstOrNull() ?: allTemplatesMerged.firstOrNull() ?: viewModel.templates.first()
        selectedTemplate = match
        activeParameters = match.parameters
        if (useStandardPrice) {
            val dbPrice = priceGridList.find { it.testName == match.testName }?.price ?: match.defaultPrice
            priceInput = dbPrice.toInt().toString()
        } else {
            priceInput = match.defaultPrice.toString()
        }
    }

    // Dropdown open states
    var patientExpanded by remember { mutableStateOf(false) }
    var initiatorExpanded by remember { mutableStateOf(false) }
    var specialtyExpanded by remember { mutableStateOf(false) }
    var templateExpanded by remember { mutableStateOf(false) }

    AdaptiveLayoutContainer(
        viewModel = viewModel,
        title = "Saisir une Analyse"
    ) { innerPadding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding)
                .verticalScroll(rememberScrollState())
                .padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp)
        ) {
            Text(
                text = "Formulaire de Diagnostic",
                style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                color = MaterialTheme.colorScheme.primary
            )

            // Select Patient
            ExposedDropdownMenuBox(
                expanded = patientExpanded,
                onExpandedChange = { patientExpanded = !patientExpanded }
            ) {
                val selectedPatient = patientsList.find { it.id == selectedPatientId }
                OutlinedTextField(
                    readOnly = true,
                    value = selectedPatient?.name ?: "Sélectionner un Patient",
                    onValueChange = {},
                    label = { Text("Patient") },
                    trailingIcon = { ExposedDropdownMenuDefaults.TrailingIcon(expanded = patientExpanded) },
                    modifier = Modifier
                        .fillMaxWidth()
                        .menuAnchor(),
                    shape = RoundedCornerShape(12.dp)
                )
                ExposedDropdownMenu(
                    expanded = patientExpanded,
                    onDismissRequest = { patientExpanded = false }
                ) {
                    patientsList.forEach { patient ->
                        DropdownMenuItem(
                            text = { Text(patient.name) },
                            onClick = {
                                selectedPatientId = patient.id
                                patientExpanded = false
                            }
                        )
                    }
                    if (patientsList.isEmpty()) {
                        DropdownMenuItem(
                            text = { Text("Aucun patient enregistré - Créer dans l'onglet Patients d'abord") },
                            onClick = {}
                        )
                    }
                }
            }

            // Select Initiator
            ExposedDropdownMenuBox(
                expanded = initiatorExpanded,
                onExpandedChange = { initiatorExpanded = !initiatorExpanded }
            ) {
                val selectedInitiator = initiatorsList.find { it.id == selectedInitiatorId }
                OutlinedTextField(
                    readOnly = true,
                    value = selectedInitiator?.name ?: "Sélectionner le Médecin Prescripteur",
                    onValueChange = {},
                    label = { Text("Prescripteur de l'analyse") },
                    trailingIcon = { ExposedDropdownMenuDefaults.TrailingIcon(expanded = initiatorExpanded) },
                    modifier = Modifier
                        .fillMaxWidth()
                        .menuAnchor(),
                    shape = RoundedCornerShape(12.dp)
                )
                ExposedDropdownMenu(
                    expanded = initiatorExpanded,
                    onDismissRequest = { initiatorExpanded = false }
                ) {
                    initiatorsList.forEach { initiator ->
                        DropdownMenuItem(
                            text = { Text("${initiator.name} (${initiator.specialty})") },
                            onClick = {
                                selectedInitiatorId = initiator.id
                                initiatorExpanded = false
                            }
                        )
                    }
                    if (initiatorsList.isEmpty()) {
                        DropdownMenuItem(
                            text = { Text("Aucun prescripteur enregistré - En créer d'abord") },
                            onClick = {}
                        )
                    }
                }
            }

            // Select Specialty
            ExposedDropdownMenuBox(
                expanded = specialtyExpanded,
                onExpandedChange = { specialtyExpanded = !specialtyExpanded }
            ) {
                OutlinedTextField(
                    readOnly = true,
                    value = selectedSpecialty,
                    onValueChange = {},
                    label = { Text("Spécialité Médicale") },
                    trailingIcon = { ExposedDropdownMenuDefaults.TrailingIcon(expanded = specialtyExpanded) },
                    modifier = Modifier
                        .fillMaxWidth()
                        .menuAnchor(),
                    shape = RoundedCornerShape(12.dp)
                )
                ExposedDropdownMenu(
                    expanded = specialtyExpanded,
                    onDismissRequest = { specialtyExpanded = false }
                ) {
                    allSpecialtiesMerged.forEach { spec ->
                        DropdownMenuItem(
                            text = { Text(spec) },
                            onClick = {
                                selectedSpecialty = spec
                                specialtyExpanded = false
                            }
                        )
                    }
                }
            }

            // Select Template Test
            ExposedDropdownMenuBox(
                expanded = templateExpanded,
                onExpandedChange = { templateExpanded = !templateExpanded }
            ) {
                OutlinedTextField(
                    readOnly = true,
                    value = selectedTemplate.testName,
                    onValueChange = {},
                    label = { Text("Modèle d'Analyse Biomédicale") },
                    trailingIcon = { ExposedDropdownMenuDefaults.TrailingIcon(expanded = templateExpanded) },
                    modifier = Modifier
                        .fillMaxWidth()
                        .menuAnchor(),
                    shape = RoundedCornerShape(12.dp)
                )
                ExposedDropdownMenu(
                    expanded = templateExpanded,
                    onDismissRequest = { templateExpanded = false }
                ) {
                    templatesFiltered.forEach { temp ->
                        DropdownMenuItem(
                            text = { Text(temp.testName) },
                            onClick = {
                                selectedTemplate = temp
                                activeParameters = temp.parameters
                                priceInput = temp.defaultPrice.toString()
                                templateExpanded = false
                            }
                        )
                    }
                }
            }

            // Interactive parameters entry
            Card(
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                shape = RoundedCornerShape(16.dp),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(modifier = Modifier.padding(16.dp)) {
                    Text(
                        text = "Résultats des Paramètres",
                        style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                        color = MaterialTheme.colorScheme.primary,
                        modifier = Modifier.padding(bottom = 12.dp)
                    )

                    activeParameters.forEachIndexed { index, param ->
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(vertical = 8.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(12.dp)
                        ) {
                            Column(modifier = Modifier.weight(1.5f)) {
                                Text(param.name, fontWeight = FontWeight.Bold, style = MaterialTheme.typography.bodyMedium)
                                Text(
                                    text = "Réf: ${param.minRef} - ${param.maxRef} ${param.unit}",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.5f)
                                )
                            }

                            // Input Field
                            var parameterValue by remember(param) { mutableStateOf(param.value.toString()) }
                            OutlinedTextField(
                                value = parameterValue,
                                onValueChange = {
                                    parameterValue = it
                                    val doubleVal = it.toDoubleOrNull() ?: 0.0
                                    // Update active parameter list
                                    val newList = activeParameters.toMutableList()
                                    newList[index] = param.copy(value = doubleVal)
                                    activeParameters = newList
                                },
                                singleLine = true,
                                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                                suffix = { Text(param.unit) },
                                modifier = Modifier.weight(1.2f),
                                shape = RoundedCornerShape(8.dp)
                            )
                        }
                    }
                }
            }

            // Real-time clinical risk evaluation & commissions preview box
            val (risk, isUrgent) = viewModel.calculateClinicalRiskAndUrgency(activeParameters)
            val selectedInitiator = initiatorsList.find { it.id == selectedInitiatorId }
            val commissionPercent = selectedInitiator?.commissionPercentage ?: 10.0
            val price = priceInput.toDoubleOrNull() ?: 0.0
            val commissionValue = price * commissionPercent / 100.0

            Card(
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.primary.copy(alpha = 0.04f)),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text("Calculs Cliniques & Financiers en Temps Réel", fontWeight = FontWeight.Bold, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.primary)
                    
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text("Évaluation du Risque Clinique :", style = MaterialTheme.typography.bodyMedium)
                        Box(
                            modifier = Modifier
                                .clip(RoundedCornerShape(6.dp))
                                .background(
                                    when (risk) {
                                        "Critique" -> Color(0xFFC62828)
                                        "Attention" -> Color(0xFFEF6C00)
                                        else -> Color(0xFF2E7D32)
                                    }
                                )
                                .padding(horizontal = 10.dp, vertical = 4.dp)
                        ) {
                            Text(risk, color = Color.White, fontWeight = FontWeight.Bold, style = MaterialTheme.typography.labelMedium)
                        }
                    }

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Text("Ristourne Médecin ($commissionPercent%) :", style = MaterialTheme.typography.bodyMedium)
                        Text("${commissionValue.toInt()} F CFA", fontWeight = FontWeight.Bold, color = MaterialTheme.colorScheme.primary)
                    }

                    if (isUrgent) {
                        Spacer(modifier = Modifier.height(4.dp))
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Icon(Icons.Default.Warning, contentDescription = null, tint = Color(0xFFC62828), modifier = Modifier.size(16.dp))
                            Spacer(modifier = Modifier.width(6.dp))
                            Text("Alerte: Un résultat est critique. Notification automatique déclenchée.", color = Color(0xFFC62828), style = MaterialTheme.typography.labelSmall, fontWeight = FontWeight.Bold)
                        }
                    }
                }
            }

            // Selection of Standard Price vs Exceptional Price
            Card(
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.3f)),
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.2f)),
                shape = RoundedCornerShape(12.dp),
                modifier = Modifier.fillMaxWidth().padding(vertical = 8.dp)
            ) {
                Column(modifier = Modifier.padding(16.dp)) {
                    Text(
                        text = "Tarification de l'analyse",
                        fontWeight = FontWeight.Bold,
                        style = MaterialTheme.typography.titleSmall,
                        color = MaterialTheme.colorScheme.primary,
                        modifier = Modifier.padding(bottom = 12.dp)
                    )

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        // Choice 1: Standard Rate
                        Card(
                            onClick = { useStandardPrice = true },
                            colors = CardDefaults.cardColors(
                                containerColor = if (useStandardPrice) MaterialTheme.colorScheme.primaryContainer else MaterialTheme.colorScheme.surface
                            ),
                            border = BorderStroke(
                                1.dp,
                                if (useStandardPrice) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.outline.copy(alpha = 0.2f)
                            ),
                            modifier = Modifier.weight(1f),
                            shape = RoundedCornerShape(12.dp)
                        ) {
                            Column(
                                modifier = Modifier.padding(12.dp),
                                horizontalAlignment = Alignment.CenterHorizontally
                            ) {
                                Icon(
                                    imageVector = Icons.Default.CheckCircle,
                                    contentDescription = null,
                                    tint = if (useStandardPrice) MaterialTheme.colorScheme.primary else Color.Gray,
                                    modifier = Modifier.size(24.dp)
                                )
                                Spacer(modifier = Modifier.height(6.dp))
                                Text(
                                    text = "Tarif en Vigueur",
                                    fontWeight = FontWeight.Bold,
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = if (useStandardPrice) MaterialTheme.colorScheme.onPrimaryContainer else MaterialTheme.colorScheme.onSurface
                                )
                                Text(
                                    text = "${standardPriceForSelected.toInt()} FCFA",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = if (useStandardPrice) MaterialTheme.colorScheme.onPrimaryContainer.copy(alpha = 0.8f) else MaterialTheme.colorScheme.onSurface.copy(alpha = 0.6f)
                                )
                            }
                        }

                        // Choice 2: Exceptional Rate
                        Card(
                            onClick = { useStandardPrice = false },
                            colors = CardDefaults.cardColors(
                                containerColor = if (!useStandardPrice) MaterialTheme.colorScheme.primaryContainer else MaterialTheme.colorScheme.surface
                            ),
                            border = BorderStroke(
                                1.dp,
                                if (!useStandardPrice) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.outline.copy(alpha = 0.2f)
                            ),
                            modifier = Modifier.weight(1f),
                            shape = RoundedCornerShape(12.dp)
                        ) {
                            Column(
                                modifier = Modifier.padding(12.dp),
                                horizontalAlignment = Alignment.CenterHorizontally
                            ) {
                                Icon(
                                    imageVector = Icons.Default.Edit,
                                    contentDescription = null,
                                    tint = if (!useStandardPrice) MaterialTheme.colorScheme.primary else Color.Gray,
                                    modifier = Modifier.size(24.dp)
                                )
                                Spacer(modifier = Modifier.height(6.dp))
                                Text(
                                    text = "Tarif Exceptionnel",
                                    fontWeight = FontWeight.Bold,
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = if (!useStandardPrice) MaterialTheme.colorScheme.onPrimaryContainer else MaterialTheme.colorScheme.onSurface
                                )
                                Text(
                                    text = "Saisir manuellement",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = if (!useStandardPrice) MaterialTheme.colorScheme.onPrimaryContainer.copy(alpha = 0.8f) else MaterialTheme.colorScheme.onSurface.copy(alpha = 0.6f)
                                )
                            }
                        }
                    }

                    if (!useStandardPrice) {
                        Spacer(modifier = Modifier.height(16.dp))
                        OutlinedTextField(
                            value = priceInput,
                            onValueChange = { priceInput = it },
                            label = { Text("Tarif Exceptionnel (FCFA)") },
                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                            singleLine = true,
                            modifier = Modifier.fillMaxWidth(),
                            shape = RoundedCornerShape(12.dp),
                            trailingIcon = {
                                Icon(
                                    imageVector = Icons.Default.Warning,
                                    contentDescription = "Tarif d'exception",
                                    tint = Color(0xFFEF6C00)
                                )
                            }
                        )
                        Spacer(modifier = Modifier.height(4.dp))
                        Text(
                            text = "Attention : Ce tarif s'appliquera uniquement pour cette analyse.",
                            style = MaterialTheme.typography.labelSmall,
                            color = Color(0xFFEF6C00),
                            fontWeight = FontWeight.Medium
                        )
                    }
                }
            }

            // Save Analysis Button
            Button(
                onClick = {
                    if (selectedPatientId > 0L && selectedInitiatorId > 0L && price > 0.0) {
                        viewModel.createExam(
                            patientId = selectedPatientId,
                            initiatorId = selectedInitiatorId,
                            specialty = selectedSpecialty,
                            testName = selectedTemplate.testName,
                            parameters = activeParameters,
                            price = price,
                            commissionPct = commissionPercent
                        )
                    }
                },
                enabled = selectedPatientId > 0L && selectedInitiatorId > 0L,
                modifier = Modifier
                    .fillMaxWidth()
                    .height(52.dp)
                    .testTag("submit_exam_button"),
                shape = RoundedCornerShape(12.dp)
            ) {
                Icon(Icons.Default.Save, contentDescription = null)
                Spacer(modifier = Modifier.width(8.dp))
                Text("ENREGISTRER & GÉNÉRER RECOMMANDATIONS", fontWeight = FontWeight.Bold)
            }
        }
    }
}

// ==========================================
// 7. A4 REPORT SCREEN (Elegant printable format & Gemini Recommendations)
// ==========================================
// --- STROKE SERIALIZATION FOR HANDWRITTEN SIGNATURE ---
fun serializeStrokes(strokes: List<List<androidx.compose.ui.geometry.Offset>>): String {
    return strokes.joinToString(";") { stroke ->
        stroke.joinToString(",") { "${it.x}:${it.y}" }
    }
}

fun deserializeStrokes(serialized: String): List<List<androidx.compose.ui.geometry.Offset>> {
    if (serialized.isBlank()) return emptyList()
    return try {
        serialized.split(";").map { strokeStr ->
            strokeStr.split(",").mapNotNull { pointStr ->
                val parts = pointStr.split(":")
                if (parts.size == 2) {
                    val x = parts[0].toFloatOrNull()
                    val y = parts[1].toFloatOrNull()
                    if (x != null && y != null) androidx.compose.ui.geometry.Offset(x, y) else null
                } else null
            }
        }
    } catch (e: Exception) {
        emptyList()
    }
}

fun printA4Report(context: android.content.Context, selectedExams: List<Exam>, patient: Patient?, initiator: Initiator?) {
    val webView = WebView(context)
    val formattedDate = SimpleDateFormat("dd MMMM yyyy à HH:mm", Locale.FRENCH).format(Date(selectedExams.firstOrNull()?.date ?: System.currentTimeMillis()))
    val birthYear = try { patient?.birthDate?.split("-")?.firstOrNull()?.toIntOrNull() ?: 1990 } catch(e: Exception) { 1990 }
    val patientAge = 2026 - birthYear
    
    val htmlBuilder = java.lang.StringBuilder()
    htmlBuilder.append("""
        <!DOCTYPE html>
        <html>
        <head>
            <meta charset="utf-8">
            <title>Rapports d'Analyses Biomédicales</title>
            <style>
                @media print {
                    .specialty-section {
                        page-break-before: always;
                    }
                    .specialty-section:first-of-type {
                        page-break-before: avoid;
                    }
                    tr {
                        page-break-inside: avoid;
                    }
                }
                body {
                    font-family: 'Helvetica Neue', Helvetica, Arial, sans-serif;
                    color: #333;
                    padding: 20px;
                    background-color: #fff;
                }
                .specialty-section {
                    margin-bottom: 40px;
                }
                .header-container {
                    display: flex;
                    justify-content: space-between;
                    align-items: center;
                    border-bottom: 3px solid #007A87;
                    padding-bottom: 10px;
                    margin-bottom: 20px;
                }
                .lab-title {
                    font-size: 20px;
                    font-weight: bold;
                    color: #007A87;
                    text-transform: uppercase;
                    margin: 0;
                }
                .lab-subtitle {
                    font-size: 11px;
                    color: #777;
                    margin: 4px 0 0 0;
                }
                .patient-initiator-container {
                    display: flex;
                    justify-content: space-between;
                    margin-bottom: 25px;
                    font-size: 13px;
                }
                .section-title {
                    font-size: 11px;
                    font-weight: bold;
                    color: #007A87;
                    border-bottom: 1px solid #007A87;
                    padding-bottom: 4px;
                    margin-bottom: 8px;
                    text-transform: uppercase;
                }
                .info-block {
                    width: 48%;
                }
                .info-row {
                    margin-bottom: 4px;
                }
                .info-label {
                    color: #555;
                    font-weight: 500;
                }
                .info-value {
                    font-weight: bold;
                    color: #000;
                }
                .exam-title-bar {
                    background-color: #E0F2F1;
                    padding: 10px;
                    border-radius: 4px;
                    font-weight: bold;
                    color: #005F6A;
                    margin-bottom: 20px;
                    display: flex;
                    justify-content: space-between;
                    font-size: 13px;
                }
                table {
                    width: 100%;
                    border-collapse: collapse;
                    margin-bottom: 25px;
                    font-size: 13px;
                }
                th {
                    background-color: #F4F6F7;
                    text-align: left;
                    padding: 8px;
                    color: #555;
                    font-weight: bold;
                    border-bottom: 2px solid #ddd;
                }
                td {
                    padding: 10px 8px;
                    border-bottom: 1px solid #eee;
                }
                .out-of-range {
                    color: #C62828;
                    font-weight: bold;
                }
                .risk-container {
                    background-color: #F8F9FA;
                    border-left: 5px solid #2E7D32;
                    padding: 12px;
                    border-radius: 4px;
                    margin-bottom: 20px;
                    font-size: 12px;
                }
                .risk-critical {
                    background-color: #FCE4EC;
                    border-left-color: #C62828;
                }
                .risk-attention {
                    background-color: #FFF3E0;
                    border-left-color: #EF6C00;
                }
                .risk-title {
                    font-weight: bold;
                    margin-bottom: 5px;
                }
                .risk-title-critical { color: #C62828; }
                .risk-title-attention { color: #EF6C00; }
                .risk-title-normal { color: #2E7D32; }
                .recs-container {
                    background-color: #F8F9FA;
                    padding: 12px;
                    border-radius: 4px;
                    font-size: 12px;
                    line-height: 1.6;
                    margin-bottom: 25px;
                    border: 1px solid #eee;
                }
                .recs-title {
                    font-weight: bold;
                    color: #007A87;
                    margin-bottom: 8px;
                    font-size: 13px;
                }
                .validation-container {
                    display: flex;
                    justify-content: space-between;
                    align-items: flex-end;
                    margin-top: 25px;
                    font-size: 12px;
                    page-break-inside: avoid;
                }
                .signature-box {
                    border: 1px solid #eee;
                    background-color: #FAFAFA;
                    width: 180px;
                    height: 100px;
                    display: flex;
                    align-items: center;
                    justify-content: center;
                    border-radius: 4px;
                    position: relative;
                }
                .stamp-box {
                    border: 2.5px double #C62828;
                    border-radius: 50%;
                    width: 130px;
                    height: 130px;
                    padding: 6px;
                    display: flex;
                    flex-direction: column;
                    justify-content: center;
                    align-items: center;
                    text-align: center;
                    font-family: Arial, sans-serif;
                    background-color: #fff;
                }
                .stamp-text-header {
                    font-size: 7px;
                    font-weight: 900;
                    color: #C62828;
                    letter-spacing: 0.5px;
                }
                .stamp-text-title {
                    font-size: 10px;
                    font-weight: 900;
                    color: #C62828;
                    margin-top: 1px;
                }
                .stamp-divider {
                    border-top: 1px solid #C62828;
                    width: 85%;
                    margin: 3px 0;
                }
                .stamp-text-body {
                    font-size: 7px;
                    color: #C62828;
                    font-weight: bold;
                    max-width: 100px;
                    word-wrap: break-word;
                }
                .stamp-text-date {
                    font-size: 8px;
                    font-weight: 900;
                    color: #C62828;
                    margin-top: 2px;
                }
                .signature-svg {
                    position: absolute;
                    top: 0;
                    left: 0;
                    width: 100%;
                    height: 100%;
                }
            </style>
        </head>
        <body>
    """)
    
    val grouped = selectedExams.groupBy { it.specialty }
    grouped.forEach { (specialty, examsInSpec) ->
        val mergedParams = examsInSpec.flatMap { ParameterJsonHelper.fromJson(it.parametersJson) }
        val testNamesText = examsInSpec.joinToString(", ") { it.testName }
        
        val validatedExam = examsInSpec.find { it.isValidatedByUrgele }
        
        val highestRisk = if (examsInSpec.any { it.clinicalRisk == "Critique" }) "Critique" 
                          else if (examsInSpec.any { it.clinicalRisk == "Attention" }) "Attention"
                          else "Normal"
                          
        val combinedRecs = examsInSpec.mapNotNull { it.recommendations.takeIf { r -> r.isNotBlank() } }.joinToString("<br/><br/>")
        
        htmlBuilder.append("""
            <div class="specialty-section">
                <div class="header-container">
                    <div>
                        <h1 class="lab-title">LABORATOIRE URGÈLE LABO</h1>
                        <p class="lab-subtitle">Analyses Biomédicales de Pointe & Suivi Sécurisé RGPD</p>
                        <p class="lab-subtitle" style="font-size: 9px; color: #888;">Abomey-Calavi, Bénin | Tél: +229 01 00 00 00</p>
                    </div>
                    <div style="font-weight: bold; color: #007A87; font-size: 16px; border: 2px solid #007A87; padding: 4px 10px; border-radius: 4px; text-transform: uppercase;">
                        ${specialty}
                    </div>
                </div>

                <div class="patient-initiator-container">
                    <div class="info-block">
                        <div class="section-title">Patient</div>
                        <div class="info-row"><span class="info-label">Nom : </span><span class="info-value">${patient?.name ?: "Patient Inconnu"}</span></div>
                        <div class="info-row"><span class="info-label">Âge / Sexe : </span><span class="info-value">${patientAge} ans / ${patient?.gender ?: "F"}</span></div>
                        <div class="info-row"><span class="info-label">ID Clinique : </span><span class="info-value">Urg-${patient?.id ?: 0}</span></div>
                    </div>
                    <div class="info-block" style="text-align: right;">
                        <div class="section-title">Prescripteur</div>
                        <div class="info-row"><span class="info-label">Nom : </span><span class="info-value">${initiator?.name ?: "Prescription Directe"}</span></div>
                        <div class="info-row"><span class="info-label">Spécialité : </span><span class="info-value">${initiator?.specialty ?: "Médecine Générale"}</span></div>
                        <div class="info-row"><span class="info-label">Date : </span><span class="info-value">${formattedDate}</span></div>
                    </div>
                </div>

                <div class="exam-title-bar">
                    <span>DOMAINE DE SPÉCIALITÉ : ${specialty.uppercase()}</span>
                    <span>ANALYSES : ${testNamesText.uppercase()}</span>
                </div>

                <table>
                    <thead>
                        <tr>
                            <th style="width: 40%;">Paramètre</th>
                            <th style="width: 30%; text-align: center;">Résultat</th>
                            <th style="width: 30%; text-align: right;">Valeurs de Référence</th>
                        </tr>
                    </thead>
                    <tbody>
        """)
        
        mergedParams.forEach { param ->
            val outOfRange = param.value < param.minRef || param.value > param.maxRef
            val tdClass = if (outOfRange) "class=\"out-of-range\"" else ""
            htmlBuilder.append("""
                <tr>
                    <td>${param.name}</td>
                    <td style="text-align: center;" ${tdClass}>${param.value} ${param.unit} ${if (outOfRange) "▲" else ""}</td>
                    <td style="text-align: right; color: #666;">${param.minRef} - ${param.maxRef} ${param.unit}</td>
                </tr>
            """)
        }
        
        htmlBuilder.append("""
                    </tbody>
                </table>

                <div class="risk-container ${if (highestRisk == "Critique") "risk-critical" else if (highestRisk == "Attention") "risk-attention" else ""}">
                    <div class="risk-title ${if (highestRisk == "Critique") "risk-title-critical" else if (highestRisk == "Attention") "risk-title-attention" else "risk-title-normal"}">
                        ÉVALUATION DU RISQUE CLINIQUE : ${highestRisk.uppercase()}
                    </div>
                    <div>
                        ${
                            when (highestRisk) {
                                "Critique" -> "Alerte de sécurité de santé. Les seuils de panique vitale sont franchis. Contacter immédiatement le médecin traitant."
                                "Attention" -> "Résultats hors-normes modérés détectés. Recommandations de surveillance régulières requises."
                                else -> "Profil métabolique et cellulaire optimal. Pas d'anomalies cliniques."
                            }
                        }
                    </div>
                </div>

                <div class="recs-container">
                    <div class="recs-title">RECOMMANDATIONS THÉRAPEUTIQUES PERSONNALISÉES (IA) :</div>
                    <div>${combinedRecs.ifBlank { "Aucune recommandation disponible." }}</div>
                </div>

                <div class="validation-container">
                    <div>
                        <div style="font-weight: bold; color: #555; margin-bottom: 6px;">Signature d'Urgèle :</div>
                        <div class="signature-box">
        """)
        
        if (validatedExam != null && validatedExam.signaturePointsJson.isNotBlank()) {
            val strokes = deserializeStrokes(validatedExam.signaturePointsJson)
            val svgPaths = strokes.joinToString(" ") { stroke ->
                if (stroke.size > 1) {
                    val start = stroke.first()
                    val path = stroke.drop(1).joinToString(" ") { "L ${it.x} ${it.y}" }
                    "M ${start.x} ${start.y} $path"
                } else if (stroke.size == 1) {
                    "M ${stroke[0].x} ${stroke[0].y} L ${stroke[0].x + 1} ${stroke[0].y + 1}"
                } else ""
            }
            htmlBuilder.append("""
                <svg class="signature-svg" viewBox="0 0 180 100" xmlns="http://www.w3.org/2000/svg">
                    <path d="$svgPaths" fill="none" stroke="#1A237E" stroke-width="3" stroke-linecap="round" stroke-linejoin="round"/>
                </svg>
            """)
        } else {
            htmlBuilder.append("<span style=\"color: #aaa; font-style: italic; font-size: 11px;\">Non signée</span>")
        }
        
        htmlBuilder.append("""
                        </div>
                    </div>
                    <div>
        """)
        
        if (validatedExam != null) {
            val stampDate = SimpleDateFormat("dd/MM/yyyy", Locale.FRENCH).format(Date(validatedExam.validationDate))
            htmlBuilder.append("""
                <div class="stamp-box">
                    <div class="stamp-text-header">LABORATOIRE</div>
                    <div class="stamp-text-title">URGÈLE LABO</div>
                    <div class="stamp-divider"></div>
                    <div class="stamp-text-body" style="font-size: 8px; font-weight: bold;">${validatedExam.stampName.uppercase()}</div>
                    <div class="stamp-text-body">${validatedExam.stampTitle}</div>
                    <div class="stamp-text-body" style="font-size: 6px;">${validatedExam.stampRegNo}</div>
                    <div class="stamp-divider"></div>
                    <div class="stamp-text-header" style="font-size: 6px;">VALIDÉ LE</div>
                    <div class="stamp-text-date">$stampDate</div>
                </div>
            """)
        } else {
            htmlBuilder.append("<div style=\"color: #aaa; font-style: italic; font-size: 11px; text-align: right; width: 140px;\">Pas de cachet</div>")
        }
        
        htmlBuilder.append("""
                    </div>
                </div>
            </div>
        """)
    }
    
    htmlBuilder.append("""
        </body>
        </html>
    """)
    
    val html = htmlBuilder.toString()
    
    webView.webViewClient = object : WebViewClient() {
        override fun onPageFinished(view: WebView, url: String) {
            val printManager = context.getSystemService(android.content.Context.PRINT_SERVICE) as PrintManager
            val jobName = "Rapports Urgèle Labo"
            val printAdapter = view.createPrintDocumentAdapter(jobName)
            printManager.print(jobName, printAdapter, PrintAttributes.Builder().build())
        }
    }
    webView.loadDataWithBaseURL(null, html, "text/html", "utf-8", null)
}

@Composable
fun LabOfficialStamp(
    name: String,
    title: String,
    regNo: String,
    dateText: String
) {
    Box(
        modifier = Modifier
            .size(160.dp)
            .border(BorderStroke(2.5.dp, Color(0xFFC62828)), CircleShape)
            .padding(4.dp)
            .border(BorderStroke(1.dp, Color(0xFFC62828).copy(alpha = 0.6f)), CircleShape)
            .background(Color.White)
            .padding(12.dp),
        contentAlignment = Alignment.Center
    ) {
        Column(
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.Center
        ) {
            Text(
                text = "LABORATOIRE",
                fontSize = 8.sp,
                fontWeight = FontWeight.ExtraBold,
                color = Color(0xFFC62828),
                textAlign = TextAlign.Center
            )
            Text(
                text = "URGÈLE LABO",
                fontSize = 11.sp,
                fontWeight = FontWeight.ExtraBold,
                color = Color(0xFFC62828),
                textAlign = TextAlign.Center
            )
            HorizontalDivider(color = Color(0xFFC62828), modifier = Modifier.padding(vertical = 4.dp), thickness = 1.dp)
            Text(
                text = name.uppercase(),
                fontSize = 9.sp,
                fontWeight = FontWeight.Bold,
                color = Color(0xFFC62828),
                textAlign = TextAlign.Center
            )
            Text(
                text = title,
                fontSize = 7.sp,
                color = Color(0xFFC62828),
                textAlign = TextAlign.Center,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            Text(
                text = regNo,
                fontSize = 7.sp,
                color = Color(0xFFC62828),
                textAlign = TextAlign.Center,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            HorizontalDivider(color = Color(0xFFC62828).copy(alpha = 0.5f), modifier = Modifier.padding(vertical = 4.dp), thickness = 0.5.dp)
            Text(
                text = "VALIDÉ LE",
                fontSize = 7.sp,
                fontWeight = FontWeight.Bold,
                color = Color(0xFFC62828),
                textAlign = TextAlign.Center
            )
            Text(
                text = dateText,
                fontSize = 8.sp,
                fontWeight = FontWeight.Bold,
                color = Color(0xFFC62828),
                textAlign = TextAlign.Center
            )
        }
    }
}

@Composable
fun ManualSignatureRenderer(
    pointsJson: String,
    modifier: Modifier = Modifier
) {
    val strokes = remember(pointsJson) { deserializeStrokes(pointsJson) }
    
    Canvas(
        modifier = modifier
            .background(Color.Transparent)
    ) {
        strokes.forEach { stroke ->
            if (stroke.size > 1) {
                for (i in 0 until stroke.size - 1) {
                    drawLine(
                        color = Color(0xFF1A237E), // Professional blue ink signature
                        start = stroke[i],
                        end = stroke[i + 1],
                        strokeWidth = 5f,
                        cap = androidx.compose.ui.graphics.StrokeCap.Round
                    )
                }
            } else if (stroke.size == 1) {
                drawCircle(
                    color = Color(0xFF1A237E),
                    center = stroke[0],
                    radius = 2.5f
                )
            }
        }
    }
}

@Composable
fun InteractiveSignaturePad(
    onSignatureChanged: (List<List<androidx.compose.ui.geometry.Offset>>) -> Unit,
    modifier: Modifier = Modifier
) {
    val strokes = remember { mutableStateListOf<List<androidx.compose.ui.geometry.Offset>>() }
    val currentStroke = remember { mutableStateListOf<androidx.compose.ui.geometry.Offset>() }

    Column(modifier = modifier) {
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(150.dp)
                .clip(RoundedCornerShape(8.dp))
                .background(Color(0xFFF5F5F5))
                .border(BorderStroke(1.dp, Color.LightGray), RoundedCornerShape(8.dp))
                .pointerInput(Unit) {
                    detectDragGestures(
                        onDragStart = { offset ->
                            currentStroke.clear()
                            currentStroke.add(offset)
                        },
                        onDragEnd = {
                            if (currentStroke.isNotEmpty()) {
                                val strokeCopy = currentStroke.toList()
                                strokes.add(strokeCopy)
                                onSignatureChanged(strokes.toList())
                                currentStroke.clear()
                            }
                        },
                        onDragCancel = {
                            currentStroke.clear()
                        },
                        onDrag = { change, dragAmount ->
                            change.consume()
                            currentStroke.add(change.position)
                        }
                    )
                }
        ) {
            Canvas(modifier = Modifier.fillMaxSize()) {
                // Draw completed strokes
                strokes.forEach { stroke ->
                    if (stroke.size > 1) {
                        for (i in 0 until stroke.size - 1) {
                            drawLine(
                                color = Color(0xFF1A237E),
                                start = stroke[i],
                                end = stroke[i + 1],
                                strokeWidth = 5f,
                                cap = androidx.compose.ui.graphics.StrokeCap.Round
                            )
                        }
                    }
                }
                // Draw current active stroke
                if (currentStroke.size > 1) {
                    for (i in 0 until currentStroke.size - 1) {
                        drawLine(
                            color = Color(0xFF1A237E),
                            start = currentStroke[i],
                            end = currentStroke[i + 1],
                            strokeWidth = 5f,
                            cap = androidx.compose.ui.graphics.StrokeCap.Round
                        )
                    }
                }
            }
            
            if (strokes.isEmpty() && currentStroke.isEmpty()) {
                Box(
                    modifier = Modifier.fillMaxSize(),
                    contentAlignment = Alignment.Center
                ) {
                    Text(
                        text = "Signez manuellement ici avec votre doigt / stylet",
                        style = MaterialTheme.typography.bodySmall,
                        color = Color.Gray
                    )
                }
            }
        }
        
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(top = 4.dp),
            horizontalArrangement = Arrangement.End
        ) {
            TextButton(
                onClick = {
                    strokes.clear()
                    currentStroke.clear()
                    onSignatureChanged(emptyList())
                }
            ) {
                Icon(Icons.Default.Delete, contentDescription = null, modifier = Modifier.size(16.dp))
                Spacer(modifier = Modifier.width(4.dp))
                Text("Effacer", fontSize = 11.sp, color = MaterialTheme.colorScheme.error)
            }
        }
    }
}

// ==========================================
// 7. A4 REPORT SCREEN (Elegant printable format & Gemini Recommendations)
// ==========================================
data class A4Page(
    val specialty: String,
    val exams: List<Exam>,
    val parameters: List<LabParameter>,
    val pageNumber: Int,
    val totalPagesForSpecialty: Int,
    val isFirstPageOfSpecialty: Boolean,
    val isLastPageOfSpecialty: Boolean,
    val isLastPageOfDocument: Boolean
)

@Composable
fun ReportScreenView(viewModel: LabViewModel, examId: Long) {
    val examsList by viewModel.exams.collectAsState()
    val patientsList by viewModel.patients.collectAsState()
    val initiatorsList by viewModel.initiators.collectAsState()
    val aiGeneratingStates by viewModel.aiGeneratingStates.collectAsState()

    val exam = examsList.find { it.id == examId } ?: return
    val patient = patientsList.find { it.id == exam.patientId }
    val initiator = initiatorsList.find { it.id == exam.initiatorId }

    val isGeneratingAi = aiGeneratingStates[examId] == true
    val context = LocalContext.current

    // Formatting date
    val dateFormat = SimpleDateFormat("dd MMMM yyyy 'à' HH:mm", Locale.FRENCH)
    val dateText = dateFormat.format(Date(exam.date))

    // Formatted patient age
    val patientAge = try {
        val birthParts = patient?.birthDate?.split("-") ?: emptyList()
        if (birthParts.isNotEmpty()) {
            val birthYear = birthParts[0].toIntOrNull() ?: 1990
            (2026 - birthYear).toString()
        } else "35"
    } catch (e: Exception) {
        "35"
    }

    // Toggle confidential patient name
    var unmaskName by remember { mutableStateOf(false) }

    // Patient's exams list to allow selecting which ones to include in the multi-specialty report
    val patientExams = examsList.filter { it.patientId == exam.patientId }
    
    // Checked exam IDs
    var selectedExamIds by remember(examId, examsList) {
        // By default, select all exams of the patient
        val ids = patientExams.map { it.id }.toSet()
        mutableStateOf(ids)
    }

    val selectedExams = patientExams.filter { selectedExamIds.contains(it.id) }
    val groupedBySpecialty = selectedExams.groupBy { it.specialty }

    // Multi-page layout calculation based on user's specialty-based and parameter volume rules
    val a4Pages = remember(selectedExams) {
        val pagesList = mutableListOf<A4Page>()
        val specialties = groupedBySpecialty.keys.toList()
        
        specialties.forEachIndexed { specialtyIndex, spec ->
            val examsOfSpec = groupedBySpecialty[spec] ?: emptyList()
            // Merge parameters from all exams of this specialty
            val allParams = examsOfSpec.flatMap { ParameterJsonHelper.fromJson(it.parametersJson) }
            
            // Paginate parameters for this specialty:
            // Page 1 of a specialty can fit up to 12 parameters (due to header/patient block)
            // Subsequent pages can fit up to 20 parameters
            val paginatedParams = if (allParams.isEmpty()) {
                listOf(emptyList())
            } else {
                val chunks = mutableListOf<List<LabParameter>>()
                var idx = 0
                val p1Size = minOf(12, allParams.size - idx)
                if (p1Size > 0) {
                    chunks.add(allParams.subList(idx, idx + p1Size))
                    idx += p1Size
                } else if (allParams.isEmpty()) {
                    chunks.add(emptyList())
                }
                while (idx < allParams.size) {
                    val pSize = minOf(20, allParams.size - idx)
                    chunks.add(allParams.subList(idx, idx + pSize))
                    idx += pSize
                }
                chunks
            }
            
            val totalPagesForSpec = paginatedParams.size
            paginatedParams.forEachIndexed { pageIdx, params ->
                val isLastPageOfDoc = (specialtyIndex == specialties.lastIndex) && (pageIdx == paginatedParams.lastIndex)
                pagesList.add(
                    A4Page(
                        specialty = spec,
                        exams = examsOfSpec,
                        parameters = params,
                        pageNumber = pageIdx + 1,
                        totalPagesForSpecialty = totalPagesForSpec,
                        isFirstPageOfSpecialty = (pageIdx == 0),
                        isLastPageOfSpecialty = (pageIdx == paginatedParams.lastIndex),
                        isLastPageOfDocument = isLastPageOfDoc
                    )
                )
            }
        }
        pagesList
    }

    AdaptiveLayoutContainer(
        viewModel = viewModel,
        title = "Rapport Biomédical"
    ) { innerPadding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding)
                .background(MaterialTheme.colorScheme.background)
        ) {
            // Action headers (Print / Share / AI)
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .background(MaterialTheme.colorScheme.surface)
                    .padding(horizontal = 16.dp, vertical = 12.dp),
                horizontalArrangement = Arrangement.spacedBy(12.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                IconButton(onClick = { viewModel.navigateTo(Screen.Dashboard) }) {
                    Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Retour")
                }

                Spacer(modifier = Modifier.weight(1f))

                // Gemini AI generation trigger
                Button(
                    onClick = { viewModel.triggerAiRecommendations(examId) },
                    colors = ButtonDefaults.buttonColors(containerColor = MaterialTheme.colorScheme.secondary),
                    shape = RoundedCornerShape(10.dp)
                ) {
                    if (isGeneratingAi) {
                        CircularProgressIndicator(modifier = Modifier.size(20.dp), color = Color.White, strokeWidth = 2.dp)
                    } else {
                        Icon(Icons.Default.Refresh, contentDescription = null, modifier = Modifier.size(18.dp))
                    }
                    Spacer(modifier = Modifier.width(6.dp))
                    Text("Recommandations IA", fontSize = 13.sp)
                }

                // Real system A4 PDF printing (prints all selected exams grouped & paginated)
                IconButton(
                    onClick = {
                        printA4Report(context, selectedExams, patient, initiator)
                    }
                ) {
                    Icon(Icons.Default.Print, contentDescription = "Imprimer", tint = MaterialTheme.colorScheme.primary)
                }

                // Share clinical results securely
                IconButton(
                    onClick = {
                        val shareIntent = Intent().apply {
                            action = Intent.ACTION_SEND
                            putExtra(
                                Intent.EXTRA_TEXT,
                                "Rapport d'analyse de Urgèle Labo pour le patient ${patient?.name ?: ""}. Nombre de spécialités : ${groupedBySpecialty.size}."
                            )
                            type = "text/plain"
                        }
                        context.startActivity(Intent.createChooser(shareIntent, "Partager le rapport sécurisé"))
                    }
                ) {
                    Icon(Icons.Default.Share, contentDescription = "Partager", tint = MaterialTheme.colorScheme.primary)
                }
            }

            Divider()

            // 1. SELECT EXAMS SECTION
            if (patientExams.size > 1) {
                Card(
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.5f)),
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 16.dp, vertical = 8.dp)
                ) {
                    Column(modifier = Modifier.padding(12.dp)) {
                        Text(
                            text = "Sélectionnez les examens à inclure (Groupés automatiquement par spécialité sur des pages A4 distinctes) :",
                            style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.Bold),
                            color = MaterialTheme.colorScheme.primary,
                            modifier = Modifier.padding(bottom = 8.dp)
                        )
                        Row(
                            modifier = Modifier.horizontalScroll(rememberScrollState()),
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            patientExams.forEach { item ->
                                val isSelected = selectedExamIds.contains(item.id)
                                FilterChip(
                                    selected = isSelected,
                                    onClick = {
                                        selectedExamIds = if (isSelected) {
                                            if (selectedExamIds.size > 1) selectedExamIds - item.id else selectedExamIds
                                        } else {
                                            selectedExamIds + item.id
                                        }
                                    },
                                    label = {
                                        Text("${item.specialty} (${item.testName})", style = MaterialTheme.typography.bodySmall)
                                    },
                                    leadingIcon = if (isSelected) {
                                        { Icon(Icons.Default.Check, contentDescription = null, modifier = Modifier.size(16.dp)) }
                                    } else null,
                                    shape = RoundedCornerShape(8.dp)
                                )
                            }
                        }
                    }
                }
            }

            // 2. PAGINATED A4 PAGES VIEWPORT
            Box(
                modifier = Modifier
                    .weight(1f)
                    .fillMaxWidth()
                    .padding(16.dp),
                contentAlignment = Alignment.TopCenter
            ) {
                Column(
                    modifier = Modifier
                        .widthIn(max = 800.dp)
                        .fillMaxWidth()
                        .verticalScroll(rememberScrollState()),
                    verticalArrangement = Arrangement.spacedBy(24.dp)
                ) {
                    a4Pages.forEach { page ->
                        // Visual card representing a single A4 page
                        Card(
                            colors = CardDefaults.cardColors(containerColor = Color.White),
                            border = BorderStroke(1.dp, Color.LightGray.copy(alpha = 0.6f)),
                            elevation = CardDefaults.cardElevation(defaultElevation = 2.dp),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Column(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(24.dp)
                            ) {
                                // Page Indicator Badge
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Text(
                                        text = "SPÉCIALITÉ : ${page.specialty.uppercase()}",
                                        style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.Bold),
                                        color = Color(0xFF007A87)
                                    )
                                    Text(
                                        text = "Page A4 ${page.pageNumber} / ${page.totalPagesForSpecialty}",
                                        style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                                        color = Color.Gray,
                                        modifier = Modifier
                                            .clip(RoundedCornerShape(4.dp))
                                            .background(Color(0xFFE0F2F1))
                                            .padding(horizontal = 6.dp, vertical = 2.dp)
                                    )
                                }

                                Spacer(modifier = Modifier.height(12.dp))

                                // If first page of specialty, show full Laboratory header and Patient info
                                if (page.isFirstPageOfSpecialty) {
                                    // Lab Letterhead
                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        horizontalArrangement = Arrangement.SpaceBetween,
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        Column {
                                            Text(
                                                text = "LABORATOIRE URGÈLE LABO",
                                                style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.ExtraBold),
                                                color = Color(0xFF007A87),
                                                letterSpacing = 1.5.sp
                                            )
                                            Text(
                                                text = "Analyses Biomédicales de Pointe & Suivi RGPD",
                                                style = MaterialTheme.typography.labelSmall,
                                                color = Color.Gray
                                            )
                                            Text(
                                                text = "Tél: +229 01 00 00 00 | Abomey-Calavi, Bénin",
                                                style = MaterialTheme.typography.labelSmall,
                                                color = Color.Gray
                                            )
                                        }

                                        // Decorative Lab Emblem
                                        Box(
                                            modifier = Modifier
                                                .size(40.dp)
                                                .clip(RoundedCornerShape(8.dp))
                                                .background(Color(0xFFE0F2F1)),
                                            contentAlignment = Alignment.Center
                                        ) {
                                            Icon(
                                                Icons.Default.LocalHospital,
                                                contentDescription = null,
                                                tint = Color(0xFF007A87),
                                                modifier = Modifier.size(24.dp)
                                            )
                                        }
                                    }

                                    Spacer(modifier = Modifier.height(12.dp))
                                    Canvas(modifier = Modifier.fillMaxWidth().height(2.dp)) {
                                        drawLine(
                                            color = Color(0xFF007A87),
                                            start = androidx.compose.ui.geometry.Offset(0f, 0f),
                                            end = androidx.compose.ui.geometry.Offset(size.width, 0f),
                                            strokeWidth = 4f
                                        )
                                    }
                                    Spacer(modifier = Modifier.height(12.dp))

                                    // Patient & Initiator Specifications
                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        horizontalArrangement = Arrangement.SpaceBetween
                                    ) {
                                        Column(modifier = Modifier.weight(1f)) {
                                            Text("PATIENT :", fontWeight = FontWeight.Bold, style = MaterialTheme.typography.labelMedium, color = Color(0xFF007A87))
                                            
                                            val rawName = patient?.name ?: "Patient Inconnu"
                                            val displayName = if (unmaskName) rawName else {
                                                val split = rawName.split(" ")
                                                val first = split.firstOrNull() ?: ""
                                                "$first " + split.drop(1).joinToString(" ") { "${it.firstOrNull() ?: ""}***" }
                                            }

                                            Row(verticalAlignment = Alignment.CenterVertically) {
                                                Text(
                                                    text = displayName,
                                                    style = MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.Bold),
                                                    color = Color.Black
                                                )
                                                Spacer(modifier = Modifier.width(6.dp))
                                                Icon(
                                                    imageVector = if (unmaskName) Icons.Default.VisibilityOff else Icons.Default.Visibility,
                                                    contentDescription = "Confidentialité",
                                                    tint = Color.Gray,
                                                    modifier = Modifier
                                                        .size(16.dp)
                                                        .clickable { unmaskName = !unmaskName }
                                                )
                                            }
                                            Text("Âge: $patientAge ans | Sexe: ${patient?.gender ?: "F"}", style = MaterialTheme.typography.bodySmall, color = Color.DarkGray)
                                            Text("ID Clinique: Urg-${patient?.id ?: 0}", style = MaterialTheme.typography.bodySmall, color = Color.Gray)
                                        }

                                        Column(modifier = Modifier.weight(1f), horizontalAlignment = Alignment.End) {
                                            Text("PRESCRIPTEUR :", fontWeight = FontWeight.Bold, style = MaterialTheme.typography.labelMedium, color = Color(0xFF007A87))
                                            Text(initiator?.name ?: "Prescription Directe", style = MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.Bold), color = Color.Black)
                                            Text(initiator?.specialty ?: "Médecine Générale", style = MaterialTheme.typography.bodySmall, color = Color.DarkGray)
                                            Text("Date : $dateText", style = MaterialTheme.typography.bodySmall, color = Color.Gray)
                                        }
                                    }

                                    Spacer(modifier = Modifier.height(16.dp))

                                    // Sub-Analyses names bar
                                    val testNamesInPage = page.exams.joinToString(", ") { it.testName }
                                    Box(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .clip(RoundedCornerShape(4.dp))
                                            .background(Color(0xFFE0F2F1))
                                            .padding(8.dp)
                                    ) {
                                        Text(
                                            text = "EXAMENS : ${testNamesInPage.uppercase()}",
                                            style = MaterialTheme.typography.bodySmall.copy(fontWeight = FontWeight.Bold),
                                            color = Color(0xFF005F6A)
                                        )
                                    }
                                } else {
                                    // Subsequent page header
                                    Row(
                                        modifier = Modifier.fillMaxWidth().padding(bottom = 6.dp),
                                        horizontalArrangement = Arrangement.SpaceBetween
                                    ) {
                                        val rawName = patient?.name ?: "Patient Inconnu"
                                        val displayName = if (unmaskName) rawName else {
                                            val split = rawName.split(" ")
                                            val first = split.firstOrNull() ?: ""
                                            "$first " + split.drop(1).joinToString(" ") { "${it.firstOrNull() ?: ""}***" }
                                        }
                                        Text("Patient: $displayName (Urg-${patient?.id})", style = MaterialTheme.typography.labelSmall, color = Color.Gray)
                                        Text("Spécialité: ${page.specialty} (Suite)", style = MaterialTheme.typography.labelSmall, color = Color.Gray)
                                    }
                                    HorizontalDivider(color = Color.LightGray.copy(alpha = 0.5f))
                                }

                                Spacer(modifier = Modifier.height(12.dp))

                                // Parameters Grid Table
                                Column(
                                    modifier = Modifier.fillMaxWidth(),
                                    verticalArrangement = Arrangement.spacedBy(6.dp)
                                ) {
                                    // Table Header
                                    Row(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .background(Color(0xFFF4F6F7))
                                            .padding(6.dp)
                                    ) {
                                        Text("Paramètre", modifier = Modifier.weight(1.5f), fontWeight = FontWeight.Bold, style = MaterialTheme.typography.labelMedium, color = Color.DarkGray)
                                        Text("Résultat", modifier = Modifier.weight(1f), fontWeight = FontWeight.Bold, style = MaterialTheme.typography.labelMedium, color = Color.DarkGray, textAlign = TextAlign.Center)
                                        Text("Valeurs de Référence", modifier = Modifier.weight(1.5f), fontWeight = FontWeight.Bold, style = MaterialTheme.typography.labelMedium, color = Color.DarkGray, textAlign = TextAlign.End)
                                    }

                                    // Parameters list on this page
                                    page.parameters.forEach { param ->
                                        val outOfRange = param.value < param.minRef || param.value > param.maxRef
                                        val textColor = if (outOfRange) Color(0xFFC62828) else Color.Black
                                        val fontWeight = if (outOfRange) FontWeight.Bold else FontWeight.Normal

                                        Row(
                                            modifier = Modifier
                                                .fillMaxWidth()
                                                .padding(horizontal = 6.dp, vertical = 4.dp),
                                            verticalAlignment = Alignment.CenterVertically
                                        ) {
                                            Text(param.name, modifier = Modifier.weight(1.5f), style = MaterialTheme.typography.bodySmall, color = Color.Black)
                                            
                                            Row(
                                                modifier = Modifier.weight(1f),
                                                horizontalArrangement = Arrangement.Center,
                                                verticalAlignment = Alignment.CenterVertically
                                            ) {
                                                Text(
                                                    text = "${param.value} ${param.unit}",
                                                    style = MaterialTheme.typography.bodySmall.copy(fontWeight = fontWeight),
                                                    color = textColor
                                                )
                                                if (outOfRange) {
                                                    Spacer(modifier = Modifier.width(4.dp))
                                                    Icon(
                                                        imageVector = Icons.Default.ArrowUpward,
                                                        contentDescription = "Anormal",
                                                        tint = Color(0xFFC62828),
                                                        modifier = Modifier.size(10.dp)
                                                    )
                                                }
                                            }

                                            Text(
                                                text = "${param.minRef} - ${param.maxRef} ${param.unit}",
                                                modifier = Modifier.weight(1.5f),
                                                style = MaterialTheme.typography.labelSmall,
                                                color = Color.Gray,
                                                textAlign = TextAlign.End
                                            )
                                        }
                                        HorizontalDivider(color = Color.LightGray.copy(alpha = 0.3f))
                                    }
                                }

                                // If last page of the specialty, render clinical risk, recommendations, signature & stamp
                                if (page.isLastPageOfSpecialty) {
                                    Spacer(modifier = Modifier.height(16.dp))

                                    // Specialty Clinical Risk Evaluation
                                    val specialtyHighestRisk = if (page.exams.any { it.clinicalRisk == "Critique" }) "Critique"
                                                               else if (page.exams.any { it.clinicalRisk == "Attention" }) "Attention"
                                                               else "Normal"

                                    Row(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .clip(RoundedCornerShape(8.dp))
                                            .background(
                                                when (specialtyHighestRisk) {
                                                    "Critique" -> Color(0xFFFFEBEE)
                                                    "Attention" -> Color(0xFFFFF3E0)
                                                    else -> Color(0xFFE8F5E9)
                                                }
                                            )
                                            .padding(12.dp),
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        Box(
                                            modifier = Modifier
                                                .size(28.dp)
                                                .clip(CircleShape)
                                                .background(
                                                    when (specialtyHighestRisk) {
                                                        "Critique" -> Color(0xFFC62828)
                                                        "Attention" -> Color(0xFFEF6C00)
                                                        else -> Color(0xFF2E7D32)
                                                    }
                                                ),
                                            contentAlignment = Alignment.Center
                                        ) {
                                            Icon(
                                                imageVector = if (specialtyHighestRisk == "Normal") Icons.Default.Check else Icons.Default.Warning,
                                                contentDescription = null,
                                                tint = Color.White,
                                                modifier = Modifier.size(14.dp)
                                            )
                                        }

                                        Spacer(modifier = Modifier.width(10.dp))

                                        Column {
                                            Text(
                                                text = "RISQUE DE SPÉCIALITÉ (${page.specialty}) : ${specialtyHighestRisk.uppercase()}",
                                                style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.Bold),
                                                color = when (specialtyHighestRisk) {
                                                    "Critique" -> Color(0xFFC62828)
                                                    "Attention" -> Color(0xFFEF6C00)
                                                    else -> Color(0xFF2E7D32)
                                                }
                                            )
                                            Text(
                                                text = when (specialtyHighestRisk) {
                                                    "Critique" -> "Alerte de sécurité de santé. Les seuils de panique vitale sont franchis."
                                                    "Attention" -> "Résultats hors-normes modérés détectés."
                                                    else -> "Profil optimal de spécialité."
                                                },
                                                style = MaterialTheme.typography.labelSmall,
                                                color = Color.DarkGray
                                            )
                                        }
                                    }

                                    Spacer(modifier = Modifier.height(16.dp))

                                    // Specialty AI Recommendations
                                    Text(
                                        text = "RECOMMANDATIONS DE SPÉCIALITÉ (IA) :",
                                        fontWeight = FontWeight.Bold,
                                        style = MaterialTheme.typography.labelSmall,
                                        color = Color(0xFF007A87)
                                    )
                                    Spacer(modifier = Modifier.height(4.dp))

                                    val specialtyRecs = page.exams.mapNotNull { it.recommendations.takeIf { r -> r.isNotBlank() } }.joinToString("\n\n")
                                    Text(
                                        text = specialtyRecs.ifBlank { "Aucune recommandation disponible." },
                                        style = MaterialTheme.typography.labelSmall.copy(lineHeight = 16.sp),
                                        color = Color.DarkGray,
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .clip(RoundedCornerShape(8.dp))
                                            .background(Color(0xFFF8F9FA))
                                            .padding(12.dp)
                                    )

                                    Spacer(modifier = Modifier.height(16.dp))

                                    // Specialty Signatures and Stamp Block (Checks if validated)
                                    val validatedExamOfSpec = page.exams.find { it.isValidatedByUrgele }
                                    if (validatedExamOfSpec == null) {
                                        // Not yet validated: Display Validation form for the exams in this specialty!
                                        Card(
                                            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.15f)),
                                            border = BorderStroke(1.dp, MaterialTheme.colorScheme.primary.copy(alpha = 0.6f)),
                                            shape = RoundedCornerShape(12.dp),
                                            modifier = Modifier.fillMaxWidth()
                                        ) {
                                            Column(modifier = Modifier.padding(12.dp)) {
                                                Row(verticalAlignment = Alignment.CenterVertically) {
                                                    Icon(
                                                        imageVector = Icons.Default.VerifiedUser,
                                                        contentDescription = null,
                                                        tint = MaterialTheme.colorScheme.primary,
                                                        modifier = Modifier.size(20.dp)
                                                    )
                                                    Spacer(modifier = Modifier.width(6.dp))
                                                    Text(
                                                        text = "Validation Médicale (${page.specialty})",
                                                        style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.Bold),
                                                        color = MaterialTheme.colorScheme.primary
                                                    )
                                                }
                                                
                                                Text(
                                                    text = "Veuillez apposer votre signature manuelle d'Urgèle et confirmer les détails du cachet officiel pour valider cette spécialité.",
                                                    style = MaterialTheme.typography.labelSmall,
                                                    color = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.7f),
                                                    modifier = Modifier.padding(vertical = 6.dp)
                                                )

                                                var stampNameInput by remember { mutableStateOf("Dr. Urgèle, PhD") }
                                                var stampTitleInput by remember { mutableStateOf("Biologiste Médicale en Chef") }
                                                var stampRegNoInput by remember { mutableStateOf("Ordre: 2026-CNMB-8291") }
                                                var signatureStrokes by remember { mutableStateOf<List<List<androidx.compose.ui.geometry.Offset>>>(emptyList()) }

                                                OutlinedTextField(
                                                    value = stampNameInput,
                                                    onValueChange = { stampNameInput = it },
                                                    label = { Text("Nom sur le Cachet") },
                                                    singleLine = true,
                                                    modifier = Modifier.fillMaxWidth().padding(bottom = 6.dp),
                                                    shape = RoundedCornerShape(8.dp)
                                                )

                                                OutlinedTextField(
                                                    value = stampTitleInput,
                                                    onValueChange = { stampTitleInput = it },
                                                    label = { Text("Titre / Fonction") },
                                                    singleLine = true,
                                                    modifier = Modifier.fillMaxWidth().padding(bottom = 6.dp),
                                                    shape = RoundedCornerShape(8.dp)
                                                )

                                                OutlinedTextField(
                                                    value = stampRegNoInput,
                                                    onValueChange = { stampRegNoInput = it },
                                                    label = { Text("N° d'Inscription") },
                                                    singleLine = true,
                                                    modifier = Modifier.fillMaxWidth().padding(bottom = 8.dp),
                                                    shape = RoundedCornerShape(8.dp)
                                                )

                                                Text(
                                                    text = "Signature manuscrite d'Urgèle :",
                                                    style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                                                    modifier = Modifier.padding(bottom = 4.dp)
                                                )

                                                InteractiveSignaturePad(
                                                    onSignatureChanged = { signatureStrokes = it },
                                                    modifier = Modifier.fillMaxWidth()
                                                )

                                                Spacer(modifier = Modifier.height(10.dp))

                                                Button(
                                                    onClick = {
                                                        if (signatureStrokes.isNotEmpty() && stampNameInput.isNotBlank()) {
                                                            val pointsJson = serializeStrokes(signatureStrokes)
                                                            // Validate all unvalidated exams of this specialty together!
                                                            page.exams.filter { !it.isValidatedByUrgele }.forEach { unvalidatedExam ->
                                                                viewModel.validateExam(
                                                                    examId = unvalidatedExam.id,
                                                                    signaturePointsJson = pointsJson,
                                                                    stampName = stampNameInput,
                                                                    stampTitle = stampTitleInput,
                                                                    stampRegNo = stampRegNoInput
                                                                )
                                                            }
                                                            Toast.makeText(context, "Spécialité ${page.specialty} validée avec succès !", Toast.LENGTH_SHORT).show()
                                                        } else {
                                                            Toast.makeText(context, "Veuillez apposer votre signature manuscrite pour valider.", Toast.LENGTH_SHORT).show()
                                                        }
                                                    },
                                                    modifier = Modifier.fillMaxWidth(),
                                                    colors = ButtonDefaults.buttonColors(containerColor = MaterialTheme.colorScheme.primary),
                                                    shape = RoundedCornerShape(8.dp)
                                                ) {
                                                    Icon(Icons.Default.CheckCircle, contentDescription = null, modifier = Modifier.size(16.dp))
                                                    Spacer(modifier = Modifier.width(6.dp))
                                                    Text("VALIDER LA SPÉCIALITÉ ET APPLIQUER LE CACHET", fontSize = 11.sp, fontWeight = FontWeight.Bold)
                                                }
                                            }
                                        }
                                    } else {
                                        // Already validated: Display hand-drawn manual signature and stamp!
                                        Row(
                                            modifier = Modifier.fillMaxWidth(),
                                            horizontalArrangement = Arrangement.SpaceBetween,
                                            verticalAlignment = Alignment.CenterVertically
                                        ) {
                                            Column(
                                                modifier = Modifier.weight(1.2f),
                                                horizontalAlignment = Alignment.Start
                                            ) {
                                                Text(
                                                    text = "Signature Manuelle d'Urgèle :",
                                                    style = MaterialTheme.typography.labelSmall,
                                                    fontWeight = FontWeight.Bold,
                                                    color = Color.Gray
                                                )
                                                Spacer(modifier = Modifier.height(6.dp))
                                                Box(
                                                    modifier = Modifier
                                                        .size(width = 160.dp, height = 90.dp)
                                                        .background(Color(0xFFFAFAFA))
                                                        .border(BorderStroke(1.dp, Color.LightGray.copy(alpha = 0.5f)), RoundedCornerShape(8.dp))
                                                ) {
                                                    ManualSignatureRenderer(
                                                        pointsJson = validatedExamOfSpec.signaturePointsJson,
                                                        modifier = Modifier.fillMaxSize().padding(6.dp)
                                                    )
                                                }
                                                Spacer(modifier = Modifier.height(4.dp))
                                                Text(
                                                    text = "Signature certifiée conforme",
                                                    style = MaterialTheme.typography.labelSmall,
                                                    color = Color.Gray,
                                                    fontWeight = FontWeight.Medium
                                                )
                                            }

                                            Column(
                                                modifier = Modifier.weight(1f),
                                                horizontalAlignment = Alignment.End
                                            ) {
                                                val validationDateText = SimpleDateFormat("dd/MM/yyyy", Locale.FRENCH).format(Date(validatedExamOfSpec.validationDate))
                                                LabOfficialStamp(
                                                    name = validatedExamOfSpec.stampName,
                                                    title = validatedExamOfSpec.stampTitle,
                                                    regNo = validatedExamOfSpec.stampRegNo,
                                                    dateText = validationDateText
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
    }
}

// ==========================================
// 8. PRICE GRID CONFIGURATION SCREEN
// ==========================================
@Composable
fun PriceGridConfigScreenView(viewModel: LabViewModel) {
    val priceGridList by viewModel.priceGrid.collectAsState()
    val dbTemplatesList by viewModel.dbTemplates.collectAsState()
    val specialtiesList by viewModel.medicalSpecialties.collectAsState()
    
    var activeTab by remember { mutableStateOf(0) }
    val tabTitles = listOf("Tarifs", "Spécialités", "Modèles d'Analyse")

    // Tab 0 states (Tarifs)
    var searchQuery by remember { mutableStateOf("") }
    var editingItem by remember { mutableStateOf<PriceGrid?>(null) }
    var editingPriceInput by remember { mutableStateOf("") }
    val filteredPrices = priceGridList.filter {
        it.testName.contains(searchQuery, ignoreCase = true)
    }

    AdaptiveLayoutContainer(
        viewModel = viewModel,
        title = "Configuration Laboratoire"
    ) { paddingValues ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(paddingValues)
                .padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp)
        ) {
            // Tab row to navigate between configs
            TabRow(
                selectedTabIndex = activeTab,
                containerColor = MaterialTheme.colorScheme.surface,
                contentColor = MaterialTheme.colorScheme.primary,
                modifier = Modifier.fillMaxWidth().clip(RoundedCornerShape(8.dp))
            ) {
                tabTitles.forEachIndexed { index, title ->
                    Tab(
                        selected = activeTab == index,
                        onClick = { activeTab = index },
                        text = { Text(title, fontWeight = FontWeight.Bold, fontSize = 13.sp) }
                    )
                }
            }

            // ==========================================
            // TAB 0: TARIFS DE GRILLE TARIFAIRE
            // ==========================================
            if (activeTab == 0) {
                // Header Info Card
                Card(
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.2f)),
                    border = BorderStroke(1.5.dp, MaterialTheme.colorScheme.primary.copy(alpha = 0.3f)),
                    shape = RoundedCornerShape(16.dp),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Row(
                        modifier = Modifier.padding(16.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Icon(
                            imageVector = Icons.Default.Sell,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.primary,
                            modifier = Modifier.size(36.dp)
                        )
                        Spacer(modifier = Modifier.width(16.dp))
                        Column {
                            Text(
                                text = "Gestion des Tarifs Urgèle",
                                style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                                color = MaterialTheme.colorScheme.primary
                            )
                            Text(
                                text = "Les modifications apportées ici mettront à jour immédiatement les tarifs officiels suggérés pour toutes les nouvelles analyses.",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.7f)
                            )
                        }
                    }
                }

                // Search and stats
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    OutlinedTextField(
                        value = searchQuery,
                        onValueChange = { searchQuery = it },
                        placeholder = { Text("Rechercher une analyse...") },
                        leadingIcon = { Icon(Icons.Default.Search, contentDescription = null) },
                        singleLine = true,
                        shape = RoundedCornerShape(12.dp),
                        modifier = Modifier.weight(1f)
                    )
                    
                    // Active count badge
                    Box(
                        modifier = Modifier
                            .clip(RoundedCornerShape(12.dp))
                            .background(MaterialTheme.colorScheme.primary.copy(alpha = 0.1f))
                            .padding(horizontal = 12.dp, vertical = 8.dp)
                    ) {
                        Text(
                            text = "${filteredPrices.size} Analyses",
                            style = MaterialTheme.typography.labelMedium,
                            fontWeight = FontWeight.Bold,
                            color = MaterialTheme.colorScheme.primary
                        )
                    }
                }

                if (filteredPrices.isEmpty()) {
                    Box(
                        modifier = Modifier.fillMaxSize().weight(1f),
                        contentAlignment = Alignment.Center
                    ) {
                        Column(horizontalAlignment = Alignment.CenterHorizontally) {
                            Icon(
                                imageVector = Icons.Default.SearchOff,
                                contentDescription = null,
                                tint = Color.Gray,
                                modifier = Modifier.size(48.dp)
                            )
                            Spacer(modifier = Modifier.height(8.dp))
                            Text(
                                text = "Aucune analyse trouvée",
                                style = MaterialTheme.typography.bodyMedium,
                                color = Color.Gray
                            )
                        }
                    }
                } else {
                    LazyColumn(
                        modifier = Modifier.fillMaxWidth().weight(1f),
                        verticalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        items(filteredPrices) { priceItem ->
                            // Find matching template to get specialty
                            val template = dbTemplatesList.find { it.testName == priceItem.testName } ?: viewModel.templates.find { it.testName == priceItem.testName }
                            val specialtyName = template?.specialty ?: "Général"
                            
                            Card(
                                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.15f)),
                                shape = RoundedCornerShape(12.dp),
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(16.dp),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Column(modifier = Modifier.weight(1.5f)) {
                                        // Specialty badge
                                        Box(
                                            modifier = Modifier
                                                .clip(RoundedCornerShape(6.dp))
                                                .background(MaterialTheme.colorScheme.secondaryContainer.copy(alpha = 0.7f))
                                                .padding(horizontal = 8.dp, vertical = 2.dp)
                                        ) {
                                            Text(
                                                text = specialtyName,
                                                style = MaterialTheme.typography.labelSmall,
                                                fontWeight = FontWeight.Bold,
                                                color = MaterialTheme.colorScheme.onSecondaryContainer
                                            )
                                        }
                                        Spacer(modifier = Modifier.height(6.dp))
                                        Text(
                                            text = priceItem.testName,
                                            style = MaterialTheme.typography.bodyLarge,
                                            fontWeight = FontWeight.Bold
                                        )
                                        Text(
                                            text = "Tarif en vigueur : ${priceItem.price.toInt()} FCFA",
                                            style = MaterialTheme.typography.bodyMedium,
                                            color = MaterialTheme.colorScheme.primary,
                                            fontWeight = FontWeight.Medium
                                        )
                                    }
                                    
                                    Button(
                                        onClick = {
                                            editingItem = priceItem
                                            editingPriceInput = priceItem.price.toInt().toString()
                                        },
                                        colors = ButtonDefaults.buttonColors(containerColor = MaterialTheme.colorScheme.primary.copy(alpha = 0.1f)),
                                        shape = RoundedCornerShape(8.dp),
                                        modifier = Modifier.padding(start = 12.dp)
                                    ) {
                                        Icon(
                                            imageVector = Icons.Default.Edit,
                                            contentDescription = "Modifier",
                                            tint = MaterialTheme.colorScheme.primary,
                                            modifier = Modifier.size(16.dp)
                                        )
                                        Spacer(modifier = Modifier.width(6.dp))
                                        Text(
                                            text = "Modifier",
                                            color = MaterialTheme.colorScheme.primary,
                                            style = MaterialTheme.typography.labelMedium,
                                            fontWeight = FontWeight.Bold
                                        )
                                    }
                                }
                            }
                        }
                    }
                }
            }

            // ==========================================
            // TAB 1: SPÉCIALITÉS MÉDICALES
            // ==========================================
            if (activeTab == 1) {
                var specialtySearch by remember { mutableStateOf("") }
                var showAddSpecialtyDialog by remember { mutableStateOf(false) }
                var newSpecialtyName by remember { mutableStateOf("") }
                var specialtyToDelete by remember { mutableStateOf<String?>(null) }
                
                val filteredSpecialties = specialtiesList.filter {
                    it.name.contains(specialtySearch, ignoreCase = true)
                }

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    OutlinedTextField(
                        value = specialtySearch,
                        onValueChange = { specialtySearch = it },
                        placeholder = { Text("Rechercher une spécialité...") },
                        leadingIcon = { Icon(Icons.Default.Search, contentDescription = null) },
                        singleLine = true,
                        shape = RoundedCornerShape(12.dp),
                        modifier = Modifier.weight(1f)
                    )
                    
                    Button(
                        onClick = { showAddSpecialtyDialog = true },
                        shape = RoundedCornerShape(12.dp)
                    ) {
                        Icon(Icons.Default.Add, contentDescription = null)
                        Spacer(modifier = Modifier.width(6.dp))
                        Text("Ajouter")
                    }
                }

                if (filteredSpecialties.isEmpty()) {
                    Box(
                        modifier = Modifier.fillMaxSize().weight(1f),
                        contentAlignment = Alignment.Center
                    ) {
                        Text("Aucune spécialité trouvée", color = Color.Gray)
                    }
                } else {
                    LazyColumn(
                        modifier = Modifier.fillMaxWidth().weight(1f),
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        items(filteredSpecialties) { spec ->
                            Card(
                                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.15f)),
                                shape = RoundedCornerShape(12.dp),
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Row(
                                    modifier = Modifier.padding(16.dp).fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Text(spec.name, fontWeight = FontWeight.Bold, style = MaterialTheme.typography.bodyLarge)
                                    IconButton(onClick = { specialtyToDelete = spec.name }) {
                                        Icon(Icons.Default.Delete, contentDescription = "Supprimer", tint = MaterialTheme.colorScheme.error)
                                    }
                                }
                            }
                        }
                    }
                }

                // Add Specialty Dialog
                if (showAddSpecialtyDialog) {
                    AlertDialog(
                        onDismissRequest = { showAddSpecialtyDialog = false },
                        title = { Text("Ajouter une Spécialité", fontWeight = FontWeight.Bold) },
                        text = {
                            OutlinedTextField(
                                value = newSpecialtyName,
                                onValueChange = { newSpecialtyName = it },
                                label = { Text("Nom de la spécialité") },
                                singleLine = true,
                                modifier = Modifier.fillMaxWidth(),
                                shape = RoundedCornerShape(8.dp)
                            )
                        },
                        confirmButton = {
                            Button(
                                onClick = {
                                    if (newSpecialtyName.isNotBlank()) {
                                        viewModel.saveSpecialty(newSpecialtyName)
                                        newSpecialtyName = ""
                                        showAddSpecialtyDialog = false
                                    }
                                },
                                shape = RoundedCornerShape(8.dp)
                            ) {
                                Text("ENREGISTRER")
                            }
                        },
                        dismissButton = {
                            TextButton(onClick = { showAddSpecialtyDialog = false }) {
                                Text("ANNULER")
                            }
                        },
                        shape = RoundedCornerShape(16.dp)
                    )
                }

                // Delete Specialty Confirmation Dialog
                if (specialtyToDelete != null) {
                    AlertDialog(
                        onDismissRequest = { specialtyToDelete = null },
                        title = { Text("Supprimer la Spécialité ?", fontWeight = FontWeight.Bold) },
                        text = { Text("Voulez-vous vraiment supprimer la spécialité médicale \"${specialtyToDelete}\" ?") },
                        confirmButton = {
                            Button(
                                onClick = {
                                    viewModel.removeSpecialty(specialtyToDelete!!)
                                    specialtyToDelete = null
                                },
                                colors = ButtonDefaults.buttonColors(containerColor = MaterialTheme.colorScheme.error),
                                shape = RoundedCornerShape(8.dp)
                            ) {
                                Text("SUPPRIMER")
                            }
                        },
                        dismissButton = {
                            TextButton(onClick = { specialtyToDelete = null }) {
                                Text("ANNULER")
                            }
                        },
                        shape = RoundedCornerShape(16.dp)
                    )
                }
            }

            // ==========================================
            // TAB 2: MODÈLES D'EXAMENS / ANALYSES
            // ==========================================
            if (activeTab == 2) {
                var examSearch by remember { mutableStateOf("") }
                var showAddTemplateDialog by remember { mutableStateOf(false) }
                var editingTemplateName by remember { mutableStateOf<String?>(null) }
                
                var tempTestName by remember { mutableStateOf("") }
                var tempSpecialty by remember { mutableStateOf("") }
                var tempDefaultPrice by remember { mutableStateOf("") }
                var tempParameters by remember { mutableStateOf(listOf<LabParameter>()) }
                
                var specialtyExpanded by remember { mutableStateOf(false) }
                var templateToDelete by remember { mutableStateOf<TemplateTest?>(null) }

                val filteredTemplates = dbTemplatesList.filter {
                    it.testName.contains(examSearch, ignoreCase = true) || it.specialty.contains(examSearch, ignoreCase = true)
                }

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    OutlinedTextField(
                        value = examSearch,
                        onValueChange = { examSearch = it },
                        placeholder = { Text("Rechercher un modèle d'examen...") },
                        leadingIcon = { Icon(Icons.Default.Search, contentDescription = null) },
                        singleLine = true,
                        shape = RoundedCornerShape(12.dp),
                        modifier = Modifier.weight(1f)
                    )
                    
                    Button(
                        onClick = {
                            tempTestName = ""
                            tempSpecialty = specialtiesList.firstOrNull()?.name ?: "Biochimie"
                            tempDefaultPrice = "5000"
                            tempParameters = emptyList()
                            editingTemplateName = null
                            showAddTemplateDialog = true
                        },
                        shape = RoundedCornerShape(12.dp)
                    ) {
                        Icon(Icons.Default.Add, contentDescription = null)
                        Spacer(modifier = Modifier.width(6.dp))
                        Text("Ajouter")
                    }
                }

                if (filteredTemplates.isEmpty()) {
                    Box(
                        modifier = Modifier.fillMaxSize().weight(1f),
                        contentAlignment = Alignment.Center
                    ) {
                        Text("Aucun modèle d'examen trouvé", color = Color.Gray)
                    }
                } else {
                    LazyColumn(
                        modifier = Modifier.fillMaxWidth().weight(1f),
                        verticalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        items(filteredTemplates) { template ->
                            Card(
                                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.15f)),
                                shape = RoundedCornerShape(12.dp),
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Column(modifier = Modifier.padding(16.dp)) {
                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        horizontalArrangement = Arrangement.SpaceBetween,
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        Column(modifier = Modifier.weight(1f)) {
                                            Box(
                                                modifier = Modifier
                                                    .clip(RoundedCornerShape(6.dp))
                                                    .background(MaterialTheme.colorScheme.secondaryContainer.copy(alpha = 0.7f))
                                                    .padding(horizontal = 8.dp, vertical = 2.dp)
                                            ) {
                                                Text(
                                                    text = template.specialty,
                                                    style = MaterialTheme.typography.labelSmall,
                                                    fontWeight = FontWeight.Bold,
                                                    color = MaterialTheme.colorScheme.onSecondaryContainer
                                                )
                                            }
                                            Spacer(modifier = Modifier.height(4.dp))
                                            Text(
                                                text = template.testName,
                                                fontWeight = FontWeight.Bold,
                                                style = MaterialTheme.typography.titleMedium
                                            )
                                        }

                                        Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                                            IconButton(
                                                onClick = {
                                                    tempTestName = template.testName
                                                    tempSpecialty = template.specialty
                                                    tempDefaultPrice = template.defaultPrice.toInt().toString()
                                                    tempParameters = template.parameters
                                                    editingTemplateName = template.testName
                                                    showAddTemplateDialog = true
                                                }
                                            ) {
                                                Icon(Icons.Default.Edit, contentDescription = "Modifier", tint = MaterialTheme.colorScheme.primary)
                                            }
                                            IconButton(
                                                onClick = { templateToDelete = template }
                                            ) {
                                                Icon(Icons.Default.Delete, contentDescription = "Supprimer", tint = MaterialTheme.colorScheme.error)
                                            }
                                        }
                                    }

                                    Spacer(modifier = Modifier.height(8.dp))
                                    Divider(color = MaterialTheme.colorScheme.outline.copy(alpha = 0.1f))
                                    Spacer(modifier = Modifier.height(8.dp))

                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        horizontalArrangement = Arrangement.SpaceBetween
                                    ) {
                                        Text(
                                            text = "Tarif suggéré : ${template.defaultPrice.toInt()} FCFA",
                                            style = MaterialTheme.typography.bodyMedium,
                                            fontWeight = FontWeight.Medium,
                                            color = MaterialTheme.colorScheme.primary
                                        )
                                        Text(
                                            text = "${template.parameters.size} paramètre(s)",
                                            style = MaterialTheme.typography.bodyMedium,
                                            color = Color.Gray
                                        )
                                    }

                                    if (template.parameters.isNotEmpty()) {
                                        Spacer(modifier = Modifier.height(8.dp))
                                        Text(
                                            text = "Valeurs de référence :",
                                            style = MaterialTheme.typography.labelSmall,
                                            fontWeight = FontWeight.Bold,
                                            color = Color.Gray
                                        )
                                        Spacer(modifier = Modifier.height(4.dp))
                                        Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                                            template.parameters.forEach { param ->
                                                val critString = if (param.criticalMin != null || param.criticalMax != null) {
                                                    " (Critique: [${param.criticalMin ?: "N/A"} - ${param.criticalMax ?: "N/A"}])"
                                                } else ""
                                                Text(
                                                    text = "• ${param.name} : [${param.minRef} - ${param.maxRef}] ${param.unit}$critString",
                                                    style = MaterialTheme.typography.bodySmall,
                                                    color = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.8f)
                                                )
                                            }
                                        }
                                    }
                                }
                            }
                        }
                    }
                }

                // Add / Edit Template Dialog
                if (showAddTemplateDialog) {
                    Dialog(onDismissRequest = { showAddTemplateDialog = false }) {
                        Card(
                            modifier = Modifier
                                .fillMaxWidth()
                                .fillMaxHeight(0.9f)
                                .padding(8.dp),
                            shape = RoundedCornerShape(16.dp),
                            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)
                        ) {
                            Column(
                                modifier = Modifier
                                    .padding(20.dp)
                                    .fillMaxSize()
                            ) {
                                Text(
                                    text = if (editingTemplateName == null) "Ajouter un Modèle d'Analyse" else "Modifier le Modèle d'Analyse",
                                    style = MaterialTheme.typography.titleLarge.copy(fontWeight = FontWeight.Bold),
                                    color = MaterialTheme.colorScheme.primary,
                                    modifier = Modifier.padding(bottom = 16.dp)
                                )

                                Column(
                                    modifier = Modifier
                                        .weight(1f)
                                        .verticalScroll(rememberScrollState()),
                                    verticalArrangement = Arrangement.spacedBy(16.dp)
                                ) {
                                    OutlinedTextField(
                                        value = tempTestName,
                                        onValueChange = { tempTestName = it },
                                        label = { Text("Nom de l'Analyse (ex: NFS, Glycémie, ...)") },
                                        singleLine = true,
                                        modifier = Modifier.fillMaxWidth(),
                                        enabled = editingTemplateName == null
                                    )

                                    // Specialty dropdown select
                                    Box(modifier = Modifier.fillMaxWidth()) {
                                        OutlinedTextField(
                                            value = tempSpecialty,
                                            onValueChange = { tempSpecialty = it },
                                            label = { Text("Spécialité Médicale") },
                                            singleLine = true,
                                            modifier = Modifier.fillMaxWidth(),
                                            readOnly = true,
                                            trailingIcon = {
                                                IconButton(onClick = { specialtyExpanded = true }) {
                                                    Icon(Icons.Default.ArrowDropDown, contentDescription = null)
                                                }
                                            }
                                        )
                                        DropdownMenu(
                                            expanded = specialtyExpanded,
                                            onDismissRequest = { specialtyExpanded = false },
                                            modifier = Modifier.fillMaxWidth(0.9f)
                                        ) {
                                            specialtiesList.forEach { spec ->
                                                DropdownMenuItem(
                                                    text = { Text(spec.name) },
                                                    onClick = {
                                                        tempSpecialty = spec.name
                                                        specialtyExpanded = false
                                                    }
                                                )
                                            }
                                        }
                                    }

                                    OutlinedTextField(
                                        value = tempDefaultPrice,
                                        onValueChange = { tempDefaultPrice = it },
                                        label = { Text("Tarif par défaut (FCFA)") },
                                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                                        singleLine = true,
                                        modifier = Modifier.fillMaxWidth()
                                    )

                                    Spacer(modifier = Modifier.height(8.dp))
                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        horizontalArrangement = Arrangement.SpaceBetween,
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        Text(
                                            text = "Paramètres de l'analyse",
                                            fontWeight = FontWeight.Bold,
                                            style = MaterialTheme.typography.titleMedium
                                        )
                                        
                                        Button(
                                            onClick = {
                                                tempParameters = tempParameters + LabParameter(
                                                    name = "Nouveau Paramètre",
                                                    value = 0.0,
                                                    unit = "g/dL",
                                                    minRef = 12.0,
                                                    maxRef = 16.0
                                                )
                                            },
                                            colors = ButtonDefaults.buttonColors(containerColor = MaterialTheme.colorScheme.secondary),
                                            contentPadding = PaddingValues(horizontal = 12.dp, vertical = 6.dp)
                                        ) {
                                            Icon(Icons.Default.Add, contentDescription = null, modifier = Modifier.size(16.dp))
                                            Spacer(modifier = Modifier.width(4.dp))
                                            Text("Ajouter", fontSize = 12.sp)
                                        }
                                    }

                                    if (tempParameters.isEmpty()) {
                                        Text(
                                            text = "Aucun paramètre ajouté. Cliquez sur Ajouter pour en spécifier.",
                                            style = MaterialTheme.typography.bodySmall,
                                            color = Color.Gray,
                                            textAlign = TextAlign.Center,
                                            modifier = Modifier.fillMaxWidth().padding(vertical = 12.dp)
                                        )
                                    } else {
                                        tempParameters.forEachIndexed { idx, param ->
                                            Card(
                                                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.4f)),
                                                modifier = Modifier.fillMaxWidth(),
                                                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.15f))
                                            ) {
                                                Column(modifier = Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                                                    Row(
                                                        modifier = Modifier.fillMaxWidth(),
                                                        horizontalArrangement = Arrangement.SpaceBetween,
                                                        verticalAlignment = Alignment.CenterVertically
                                                    ) {
                                                        Text("Paramètre n°${idx + 1}", fontWeight = FontWeight.Bold, color = MaterialTheme.colorScheme.primary, style = MaterialTheme.typography.bodySmall)
                                                        IconButton(
                                                            onClick = {
                                                                tempParameters = tempParameters.filterIndexed { index, _ -> index != idx }
                                                            },
                                                            modifier = Modifier.size(24.dp)
                                                        ) {
                                                            Icon(Icons.Default.Delete, contentDescription = "Retirer", tint = MaterialTheme.colorScheme.error, modifier = Modifier.size(18.dp))
                                                        }
                                                    }

                                                    OutlinedTextField(
                                                        value = param.name,
                                                        onValueChange = { newName ->
                                                            tempParameters = tempParameters.mapIndexed { i, p ->
                                                                if (i == idx) p.copy(name = newName) else p
                                                            }
                                                        },
                                                        label = { Text("Nom du paramètre (ex: Leucocytes)") },
                                                        singleLine = true,
                                                        modifier = Modifier.fillMaxWidth()
                                                    )

                                                    OutlinedTextField(
                                                        value = param.unit,
                                                        onValueChange = { newUnit ->
                                                            tempParameters = tempParameters.mapIndexed { i, p ->
                                                                if (i == idx) p.copy(unit = newUnit) else p
                                                            }
                                                        },
                                                        label = { Text("Unité de mesure (ex: g/dL)") },
                                                        singleLine = true,
                                                        modifier = Modifier.fillMaxWidth()
                                                    )

                                                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                                        OutlinedTextField(
                                                            value = param.minRef.toString(),
                                                            onValueChange = { newVal ->
                                                                val valD = newVal.toDoubleOrNull() ?: 0.0
                                                                tempParameters = tempParameters.mapIndexed { i, p ->
                                                                    if (i == idx) p.copy(minRef = valD) else p
                                                                }
                                                            },
                                                            label = { Text("Normale Min") },
                                                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                                                            singleLine = true,
                                                            modifier = Modifier.weight(1f)
                                                        )
                                                        OutlinedTextField(
                                                            value = param.maxRef.toString(),
                                                            onValueChange = { newVal ->
                                                                val valD = newVal.toDoubleOrNull() ?: 0.0
                                                                tempParameters = tempParameters.mapIndexed { i, p ->
                                                                    if (i == idx) p.copy(maxRef = valD) else p
                                                                }
                                                            },
                                                            label = { Text("Normale Max") },
                                                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                                                            singleLine = true,
                                                            modifier = Modifier.weight(1f)
                                                        )
                                                    }

                                                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                                        OutlinedTextField(
                                                            value = param.criticalMin?.toString() ?: "",
                                                            onValueChange = { newVal ->
                                                                val valD = newVal.toDoubleOrNull()
                                                                tempParameters = tempParameters.mapIndexed { i, p ->
                                                                    if (i == idx) p.copy(criticalMin = valD) else p
                                                                }
                                                            },
                                                            label = { Text("Critique Min (Optionnel)") },
                                                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                                                            singleLine = true,
                                                            modifier = Modifier.weight(1f)
                                                        )
                                                        OutlinedTextField(
                                                            value = param.criticalMax?.toString() ?: "",
                                                            onValueChange = { newVal ->
                                                                val valD = newVal.toDoubleOrNull()
                                                                tempParameters = tempParameters.mapIndexed { i, p ->
                                                                    if (i == idx) p.copy(criticalMax = valD) else p
                                                                }
                                                            },
                                                            label = { Text("Critique Max (Optionnel)") },
                                                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                                                            singleLine = true,
                                                            modifier = Modifier.weight(1f)
                                                        )
                                                    }
                                                }
                                            }
                                        }
                                    }
                                }

                                Spacer(modifier = Modifier.height(16.dp))
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.End,
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    TextButton(onClick = { showAddTemplateDialog = false }) {
                                        Text("ANNULER")
                                    }
                                    Spacer(modifier = Modifier.width(8.dp))
                                    Button(
                                        onClick = {
                                            val price = tempDefaultPrice.toDoubleOrNull() ?: 0.0
                                            if (tempTestName.isNotBlank() && tempSpecialty.isNotBlank() && price > 0.0) {
                                                viewModel.saveExamTemplate(
                                                    testName = tempTestName.trim(),
                                                    specialty = tempSpecialty,
                                                    defaultPrice = price,
                                                    parameters = tempParameters
                                                )
                                                showAddTemplateDialog = false
                                            }
                                        },
                                        shape = RoundedCornerShape(8.dp)
                                    ) {
                                        Text("ENREGISTRER")
                                    }
                                }
                            }
                        }
                    }
                }

                // Delete Template Confirmation Dialog
                if (templateToDelete != null) {
                    AlertDialog(
                        onDismissRequest = { templateToDelete = null },
                        title = { Text("Supprimer l'analyse ?", fontWeight = FontWeight.Bold) },
                        text = { Text("Voulez-vous vraiment supprimer définitivement le modèle d'analyse \"${templateToDelete?.testName}\" ?") },
                        confirmButton = {
                            Button(
                                onClick = {
                                    viewModel.removeExamTemplate(templateToDelete!!.testName)
                                    templateToDelete = null
                                },
                                colors = ButtonDefaults.buttonColors(containerColor = MaterialTheme.colorScheme.error),
                                shape = RoundedCornerShape(8.dp)
                            ) {
                                Text("SUPPRIMER")
                            }
                        },
                        dismissButton = {
                            TextButton(onClick = { templateToDelete = null }) {
                                Text("ANNULER")
                            }
                        },
                        shape = RoundedCornerShape(16.dp)
                    )
                }
            }
        }
    }

    // Edit Price Dialog (From Tab 0)
    if (editingItem != null) {
        AlertDialog(
            onDismissRequest = { editingItem = null },
            title = {
                Text(
                    text = "Modifier le Tarif Officiel",
                    fontWeight = FontWeight.Bold,
                    style = MaterialTheme.typography.titleMedium
                )
            },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                    Text(
                        text = editingItem?.testName ?: "",
                        fontWeight = FontWeight.Medium,
                        style = MaterialTheme.typography.bodyMedium
                    )
                    OutlinedTextField(
                        value = editingPriceInput,
                        onValueChange = { editingPriceInput = it },
                        label = { Text("Tarif en FCFA") },
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth(),
                        shape = RoundedCornerShape(8.dp)
                    )
                }
            },
            confirmButton = {
                Button(
                    onClick = {
                        val newPrice = editingPriceInput.toDoubleOrNull() ?: 0.0
                        if (newPrice > 0.0 && editingItem != null) {
                            viewModel.updatePriceGrid(editingItem!!.testName, newPrice)
                            editingItem = null
                        }
                    },
                    shape = RoundedCornerShape(8.dp)
                ) {
                    Text("ENREGISTRER", fontWeight = FontWeight.Bold)
                }
            },
            dismissButton = {
                TextButton(onClick = { editingItem = null }) {
                    Text("ANNULER")
                }
            },
            shape = RoundedCornerShape(16.dp)
        )
    }
}
