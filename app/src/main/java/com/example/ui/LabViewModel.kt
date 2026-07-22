package com.example.ui

import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import com.example.data.*
import kotlinx.coroutines.flow.*
import kotlinx.coroutines.launch

sealed class Screen {
    object Login : Screen()
    object Dashboard : Screen()
    object Patients : Screen()
    object Initiators : Screen()
    object PriceGridConfig : Screen()
    data class NewExam(val preselectedPatientId: Long? = null) : Screen()
    data class Report(val examId: Long) : Screen()
}

data class TemplateTest(
    val specialty: String,
    val testName: String,
    val defaultPrice: Double,
    val parameters: List<LabParameter>
)

class LabViewModel(private val repository: LabRepository) : ViewModel() {

    // Login security (GDPR Compliance)
    private val _isUnlocked = MutableStateFlow(false)
    val isUnlocked: StateFlow<Boolean> = _isUnlocked.asStateFlow()

    private val _loginError = MutableStateFlow<String?>(null)
    val loginError: StateFlow<String?> = _loginError.asStateFlow()

    // Navigation
    private val _currentScreen = MutableStateFlow<Screen>(Screen.Login)
    val currentScreen: StateFlow<Screen> = _currentScreen.asStateFlow()

    // Database Flows
    val patients: StateFlow<List<Patient>> = repository.allPatients
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val initiators: StateFlow<List<Initiator>> = repository.allInitiators
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val exams: StateFlow<List<Exam>> = repository.allExams
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val priceGrid: StateFlow<List<PriceGrid>> = repository.allPrices
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val medicalSpecialties: StateFlow<List<MedicalSpecialty>> = repository.allSpecialties
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val dbTemplates: StateFlow<List<TemplateTest>> = repository.allTemplates
        .map { list ->
            list.map { t ->
                TemplateTest(
                    specialty = t.specialty,
                    testName = t.testName,
                    defaultPrice = t.defaultPrice,
                    parameters = ParameterJsonHelper.fromJson(t.parametersJson)
                )
            }
        }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    // Filter states
    val searchKeyword = MutableStateFlow("")
    val selectedSpecialtyFilter = MutableStateFlow<String?>(null)
    val isUrgentOnlyFilter = MutableStateFlow(false)

    // Filtered Exams Flow
    val filteredExams: StateFlow<List<Exam>> = combine(
        exams, searchKeyword, selectedSpecialtyFilter, isUrgentOnlyFilter
    ) { examsList, keyword, specialty, urgentOnly ->
        val patientList = patients.value
        val initiatorList = initiators.value
        examsList.filter { exam ->
            val patient = patientList.find { it.id == exam.patientId }
            val initiator = initiatorList.find { it.id == exam.initiatorId }
            
            val matchKeyword = keyword.isEmpty() || 
                (patient?.name?.contains(keyword, ignoreCase = true) ?: false) ||
                (initiator?.name?.contains(keyword, ignoreCase = true) ?: false) ||
                exam.testName.contains(keyword, ignoreCase = true)

            val matchSpecialty = specialty == null || exam.specialty == specialty
            val matchUrgent = !urgentOnly || exam.isUrgent

            matchKeyword && matchSpecialty && matchUrgent
        }
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    // Selected Patient details (for history screen)
    val selectedPatientIdForDetail = MutableStateFlow<Long?>(null)
    val selectedPatientExams: StateFlow<List<Exam>> = selectedPatientIdForDetail
        .flatMapLatest { id ->
            if (id != null) repository.getExamsForPatient(id) else flowOf(emptyList())
        }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    // Active AI Recommendation process status
    private val _aiGeneratingStates = MutableStateFlow<Map<Long, Boolean>>(emptyMap())
    val aiGeneratingStates: StateFlow<Map<Long, Boolean>> = _aiGeneratingStates.asStateFlow()

    // Notification states
    private val _urgentNotificationsCount = MutableStateFlow(0)
    val urgentNotificationsCount: StateFlow<Int> = _urgentNotificationsCount.asStateFlow()

    init {
        // Observe exams to keep track of urgent notification count
        viewModelScope.launch {
            exams.collect { examsList ->
                _urgentNotificationsCount.value = examsList.count { it.isUrgent && it.status == "Completed" }
            }
        }

        // Seed or update price grid with defaults if missing
        viewModelScope.launch {
            val currentPricesMap = repository.allPrices.first().associateBy { it.testName }
            templates.forEach { temp ->
                if (!currentPricesMap.containsKey(temp.testName)) {
                    repository.insertOrUpdatePrice(PriceGrid(testName = temp.testName, price = temp.defaultPrice))
                }
            }
        }

        // Seed or update specialties with defaults if missing
        viewModelScope.launch {
            val currentSpecsSet = repository.allSpecialties.first().map { it.name }.toSet()
            specialties.forEach { spec ->
                if (!currentSpecsSet.contains(spec)) {
                    repository.insertSpecialty(MedicalSpecialty(name = spec))
                }
            }
        }

        // Seed or update templates with defaults if missing
        viewModelScope.launch {
            val currentTemplatesMap = repository.allTemplates.first().associateBy { it.testName }
            templates.forEach { temp ->
                if (!currentTemplatesMap.containsKey(temp.testName)) {
                    repository.insertTemplate(
                        ExamTemplate(
                            testName = temp.testName,
                            specialty = temp.specialty,
                            defaultPrice = temp.defaultPrice,
                            parametersJson = ParameterJsonHelper.toJson(temp.parameters)
                        )
                    )
                }
            }
        }

        // Clear initial clinical database as requested by user
        viewModelScope.launch {
            repository.clearAllClinicalData()
        }
    }

    // Preconfigured Templates
    val specialties = listOf(
        "Biochimie",
        "LCR (Liquide Céphalo-Rachidien)",
        "SANG (Hématologie)",
        "SÉROLOGIE (SANG)",
        "Parasitologie",
        "Bactériologie",
        "Hématologie",
        "Immunologie",
        "Biologie de la reproduction Humaine",
        "Toxicologie",
        "Hémostase",
        "Virologie"
    )

    val templates = listOf(
        // === BIOCHIMIE ===
        TemplateTest(
            specialty = "Biochimie",
            testName = "GLYCÉMIE À JEUN",
            defaultPrice = 1000.0,
            parameters = listOf(
                LabParameter("Glycémie à jeun", 0.95, "g/L", 0.70, 1.10, 0.50, 2.50)
            )
        ),
        TemplateTest(
            specialty = "Biochimie",
            testName = "GLYCÉMIE POST PRANDIALE",
            defaultPrice = 1500.0,
            parameters = listOf(
                LabParameter("Glycémie post-prandiale", 1.20, "g/L", 0.70, 1.40, 0.50, 3.00)
            )
        ),
        TemplateTest(
            specialty = "Biochimie",
            testName = "HYPER GLYCÉMIE PROVOQUÉE PAR VOIE ORALE",
            defaultPrice = 5000.0,
            parameters = listOf(
                LabParameter("T0", 0.90, "g/L", 0.70, 1.10, 0.50, 2.50),
                LabParameter("T60", 1.40, "g/L", 0.80, 1.60, null, null),
                LabParameter("T120", 1.15, "g/L", 0.70, 1.40, null, null)
            )
        ),
        TemplateTest(
            specialty = "Biochimie",
            testName = "URÉMIE OU AZOTÉMIE",
            defaultPrice = 1500.0,
            parameters = listOf(
                LabParameter("Urée", 0.35, "g/L", 0.15, 0.45, 0.10, 1.50)
            )
        ),
        TemplateTest(
            specialty = "Biochimie",
            testName = "CRÉATINÉMIE",
            defaultPrice = 1500.0,
            parameters = listOf(
                LabParameter("Créatinine", 9.0, "mg/L", 6.0, 12.0, 3.0, 50.0)
            )
        ),
        TemplateTest(
            specialty = "Biochimie",
            testName = "URICÉMIE (ACIDE URIQUE)",
            defaultPrice = 2000.0,
            parameters = listOf(
                LabParameter("Acide Urique", 50.0, "mg/L", 35.0, 70.0, 20.0, 120.0)
            )
        ),
        TemplateTest(
            specialty = "Biochimie",
            testName = "CALCÉMIE",
            defaultPrice = 2000.0,
            parameters = listOf(
                LabParameter("Calcium", 95.0, "mg/L", 88.0, 102.0, 60.0, 140.0)
            )
        ),
        TemplateTest(
            specialty = "Biochimie",
            testName = "MAGNÉSÉMIE",
            defaultPrice = 2000.0,
            parameters = listOf(
                LabParameter("Magnésium", 20.0, "mg/L", 17.0, 24.0, 10.0, 40.0)
            )
        ),
        TemplateTest(
            specialty = "Biochimie",
            testName = "IONOGRAMME SANGUIN (K⁺, Na⁺, Cl⁻)",
            defaultPrice = 5000.0,
            parameters = listOf(
                LabParameter("Sodium (Na+)", 140.0, "mEq/L", 135.0, 145.0, 120.0, 160.0),
                LabParameter("Potassium (K+)", 4.0, "mEq/L", 3.5, 5.0, 2.5, 7.0),
                LabParameter("Chlore (Cl-)", 102.0, "mEq/L", 95.0, 105.0, 80.0, 120.0)
            )
        ),
        TemplateTest(
            specialty = "Biochimie",
            testName = "TRIGLYCÉRIDES",
            defaultPrice = 2500.0,
            parameters = listOf(
                LabParameter("Triglycérides", 1.10, "g/L", 0.50, 1.50, null, 4.00)
            )
        ),
        TemplateTest(
            specialty = "Biochimie",
            testName = "CHOLESTÉROL TOTAL + HDL",
            defaultPrice = 3000.0,
            parameters = listOf(
                LabParameter("Cholestérol Total", 1.80, "g/L", 1.50, 2.00, null, 3.50),
                LabParameter("Cholestérol HDL", 0.55, "g/L", 0.40, 0.65, 0.30, null)
            )
        ),
        TemplateTest(
            specialty = "Biochimie",
            testName = "BILIRUBINE (DIRECTE + CONJUGUÉE)",
            defaultPrice = 4000.0,
            parameters = listOf(
                LabParameter("Bilirubine Libre (Indirecte)", 6.0, "mg/L", 1.0, 10.0, null, 30.0),
                LabParameter("Bilirubine Conjuguée (Directe)", 2.0, "mg/L", 0.0, 3.0, null, 15.0)
            )
        ),
        TemplateTest(
            specialty = "Biochimie",
            testName = "GAMMA GT",
            defaultPrice = 5000.0,
            parameters = listOf(
                LabParameter("Gamma GT", 25.0, "UI/L", 10.0, 50.0, null, 300.0)
            )
        ),
        TemplateTest(
            specialty = "Biochimie",
            testName = "PHOSPHATASE ALCALINE (PAL)",
            defaultPrice = 5000.0,
            parameters = listOf(
                LabParameter("PAL", 80.0, "UI/L", 40.0, 130.0, null, 600.0)
            )
        ),
        TemplateTest(
            specialty = "Biochimie",
            testName = "LIPIDES TOTAUX",
            defaultPrice = 12000.0,
            parameters = listOf(
                LabParameter("Lipides Totaux", 6.5, "g/L", 5.0, 8.0, null, 15.0)
            )
        ),
        TemplateTest(
            specialty = "Biochimie",
            testName = "PROTIDES TOTAUX",
            defaultPrice = 5000.0,
            parameters = listOf(
                LabParameter("Protides Totaux", 72.0, "g/L", 65.0, 80.0, 45.0, 100.0)
            )
        ),
        TemplateTest(
            specialty = "Biochimie",
            testName = "TRANSAMINASES (TGO + TGP)",
            defaultPrice = 4000.0,
            parameters = listOf(
                LabParameter("TGO (AST)", 22.0, "UI/L", 5.0, 40.0, null, 400.0),
                LabParameter("TGP (ALT)", 24.0, "UI/L", 5.0, 45.0, null, 450.0)
            )
        ),
        TemplateTest(
            specialty = "Biochimie",
            testName = "PHOSPHATASES ACIDES PROSTATIQUES",
            defaultPrice = 15000.0,
            parameters = listOf(
                LabParameter("PAP", 2.0, "U/L", 0.0, 3.5, null, 20.0)
            )
        ),
        TemplateTest(
            specialty = "Biochimie",
            testName = "PHOSPHOLIPIDES",
            defaultPrice = 4000.0,
            parameters = listOf(
                LabParameter("Phospholipides", 2.10, "g/L", 1.50, 2.50, null, 5.00)
            )
        ),
        TemplateTest(
            specialty = "Biochimie",
            testName = "PHOSPHORE",
            defaultPrice = 5000.0,
            parameters = listOf(
                LabParameter("Phosphore", 35.0, "mg/L", 25.0, 45.0, 15.0, 80.0)
            )
        ),
        TemplateTest(
            specialty = "Biochimie",
            testName = "AMYLASÉMIE",
            defaultPrice = 5000.0,
            parameters = listOf(
                LabParameter("Amylase Sérique", 60.0, "U/L", 20.0, 100.0, null, 500.0)
            )
        ),
        TemplateTest(
            specialty = "Biochimie",
            testName = "FIBRINOGÈNE",
            defaultPrice = 4500.0,
            parameters = listOf(
                LabParameter("Fibrinogène", 3.0, "g/L", 2.0, 4.0, 1.0, 10.0)
            )
        ),
        TemplateTest(
            specialty = "Biochimie",
            testName = "CPK",
            defaultPrice = 5000.0,
            parameters = listOf(
                LabParameter("CPK Totale", 120.0, "U/L", 30.0, 190.0, null, 1000.0)
            )
        ),
        TemplateTest(
            specialty = "Biochimie",
            testName = "FER SÉRIQUE",
            defaultPrice = 4000.0,
            parameters = listOf(
                LabParameter("Fer Sérique", 1.10, "mg/L", 0.60, 1.60, 0.30, 3.00)
            )
        ),
        TemplateTest(
            specialty = "Biochimie",
            testName = "ÉLECTROPHORÈSE DE PROTÉINE",
            defaultPrice = 12000.0,
            parameters = listOf(
                LabParameter("Albumine", 60.0, "%", 55.0, 68.0, null, null),
                LabParameter("Alpha-1-globulines", 3.0, "%", 1.5, 4.0, null, null),
                LabParameter("Alpha-2-globulines", 8.5, "%", 6.0, 11.0, null, null),
                LabParameter("Beta-globulines", 11.0, "%", 8.0, 14.0, null, null),
                LabParameter("Gamma-globulines", 16.0, "%", 10.0, 20.0, null, null)
            )
        ),
        TemplateTest(
            specialty = "Biochimie",
            testName = "G6PD",
            defaultPrice = 5000.0,
            parameters = listOf(
                LabParameter("Activité G6PD", 12.0, "U/g Hb", 8.0, 18.0, 4.0, null)
            )
        ),
        TemplateTest(
            specialty = "Biochimie",
            testName = "A FOETO PROTÉINES",
            defaultPrice = 15000.0,
            parameters = listOf(
                LabParameter("Alpha-Foetoprotéine (AFP)", 4.0, "ng/mL", 0.0, 10.0, null, 200.0)
            )
        ),
        TemplateTest(
            specialty = "Biochimie",
            testName = "GROUPE SANGUIN RHÉSUS + DU",
            defaultPrice = 3000.0,
            parameters = listOf(
                LabParameter("Groupe ABO (A=1, B=2, AB=3, O=4)", 4.0, "code", 1.0, 4.0, null, null),
                LabParameter("Facteur Rhésus (Positif=1, Négatif=0)", 1.0, "code", 0.0, 1.0, null, null)
            )
        ),
        TemplateTest(
            specialty = "Biochimie",
            testName = "ÉLECTROPHORÈSE DE L'HÉMOGLOBINE",
            defaultPrice = 3000.0,
            parameters = listOf(
                LabParameter("Fraction Hb A1", 97.0, "%", 95.0, 99.0, null, null),
                LabParameter("Fraction Hb A2", 2.5, "%", 1.5, 3.5, null, null),
                LabParameter("Fraction Hb F", 0.5, "%", 0.0, 2.0, null, null)
            )
        ),
        TemplateTest(
            specialty = "Biochimie",
            testName = "GLYCOSURIE",
            defaultPrice = 500.0,
            parameters = listOf(
                LabParameter("Glucose Urinaire", 0.0, "g/L", 0.0, 0.0, null, 5.0)
            )
        ),
        TemplateTest(
            specialty = "Biochimie",
            testName = "ACÉTONURIE",
            defaultPrice = 500.0,
            parameters = listOf(
                LabParameter("Corps Cétoniques", 0.0, "mg/dL", 0.0, 0.0, null, 50.0)
            )
        ),
        TemplateTest(
            specialty = "Biochimie",
            testName = "MICRO ALBUMINURIE",
            defaultPrice = 8000.0,
            parameters = listOf(
                LabParameter("Micro-albuminurie", 15.0, "mg/24h", 0.0, 30.0, null, 300.0)
            )
        ),
        TemplateTest(
            specialty = "Biochimie",
            testName = "SELS ET PIGMENTS BILIAIRES",
            defaultPrice = 2000.0,
            parameters = listOf(
                LabParameter("Sels Biliaires (Abs=0, Pres=1)", 0.0, "code", 0.0, 0.0, null, 1.0),
                LabParameter("Pigments Biliaires (Abs=0, Pres=1)", 0.0, "code", 0.0, 0.0, null, 1.0)
            )
        ),
        TemplateTest(
            specialty = "Biochimie",
            testName = "DENSITÉ URINAIRE",
            defaultPrice = 700.0,
            parameters = listOf(
                LabParameter("Densité Urinaire", 1015.0, "sans unité", 1005.0, 1030.0, null, null)
            )
        ),
        TemplateTest(
            specialty = "Biochimie",
            testName = "ALBUMINURIE",
            defaultPrice = 500.0,
            parameters = listOf(
                LabParameter("Albuminurie qualitative (Abs=0, Pres=1)", 0.0, "code", 0.0, 0.0, null, 1.0)
            )
        ),
        TemplateTest(
            specialty = "Biochimie",
            testName = "PROTÉINURIE DES 24 HEURES",
            defaultPrice = 3000.0,
            parameters = listOf(
                LabParameter("Protéinurie des 24h", 0.12, "g/24h", 0.0, 0.15, null, 3.0)
            )
        ),
        TemplateTest(
            specialty = "Biochimie",
            testName = "AMYLASURIE",
            defaultPrice = 1500.0,
            parameters = listOf(
                LabParameter("Amylasurie", 250.0, "U/L", 0.0, 500.0, null, 2000.0)
            )
        ),

        // === LCR (Liquide Céphalo-Rachidien) ===
        TemplateTest(
            specialty = "LCR (Liquide Céphalo-Rachidien)",
            testName = "CHLORE",
            defaultPrice = 3000.0,
            parameters = listOf(
                LabParameter("Chlorurachie", 120.0, "mEq/L", 115.0, 130.0, 100.0, 140.0)
            )
        ),
        TemplateTest(
            specialty = "LCR (Liquide Céphalo-Rachidien)",
            testName = "GLUCOSE",
            defaultPrice = 3000.0,
            parameters = listOf(
                LabParameter("Glycorachie", 0.60, "g/L", 0.50, 0.70, 0.20, 1.50)
            )
        ),
        TemplateTest(
            specialty = "LCR (Liquide Céphalo-Rachidien)",
            testName = "PROTÉINE",
            defaultPrice = 3000.0,
            parameters = listOf(
                LabParameter("Protéinorachie", 0.30, "g/L", 0.15, 0.45, 0.05, 3.00)
            )
        ),

        // === SANG (Hématologie) ===
        TemplateTest(
            specialty = "SANG (Hématologie)",
            testName = "NFS",
            defaultPrice = 3000.0,
            parameters = listOf(
                LabParameter("Hémoglobine", 14.0, "g/dL", 12.0, 16.0, 9.0, 18.0),
                LabParameter("Leucocytes", 6500.0, "/mm3", 4000.0, 10000.0, 2000.0, 20000.0)
            )
        ),
        TemplateTest(
            specialty = "SANG (Hématologie)",
            testName = "NFS COMPLÈTE (NFS + PLAQUETTE)",
            defaultPrice = 4000.0,
            parameters = listOf(
                LabParameter("Hémoglobine", 14.0, "g/dL", 12.0, 16.0, 9.0, 18.0),
                LabParameter("Leucocytes", 6500.0, "/mm3", 4000.0, 10000.0, 2000.0, 20000.0),
                LabParameter("Plaquettes", 250000.0, "/mm3", 150000.0, 450000.0, 50000.0, 800000.0)
            )
        ),
        TemplateTest(
            specialty = "SANG (Hématologie)",
            testName = "HÉMOGRAMME (NFS + PLAQUETTE + RÉTICULOCYTES)",
            defaultPrice = 5000.0,
            parameters = listOf(
                LabParameter("Hémoglobine", 14.0, "g/dL", 12.0, 16.0, 9.0, 18.0),
                LabParameter("Leucocytes", 6500.0, "/mm3", 4000.0, 10000.0, 2000.0, 20000.0),
                LabParameter("Plaquettes", 250000.0, "/mm3", 150000.0, 450000.0, 50000.0, 800000.0),
                LabParameter("Réticulocytes", 60000.0, "/mm3", 20000.0, 120000.0, 10000.0, 250000.0)
            )
        ),
        TemplateTest(
            specialty = "SANG (Hématologie)",
            testName = "NOMBRES DE BLANCS",
            defaultPrice = 1000.0,
            parameters = listOf(
                LabParameter("Leucocytes (Globules Blancs)", 6500.0, "/mm3", 4000.0, 10000.0, 2000.0, 20000.0)
            )
        ),
        TemplateTest(
            specialty = "SANG (Hématologie)",
            testName = "PLAQUETTES",
            defaultPrice = 1000.0,
            parameters = listOf(
                LabParameter("Plaquettes", 250000.0, "/mm3", 150000.0, 450000.0, 50000.0, 800000.0)
            )
        ),
        TemplateTest(
            specialty = "SANG (Hématologie)",
            testName = "RÉTICULOCYTES",
            defaultPrice = 1500.0,
            parameters = listOf(
                LabParameter("Réticulocytes", 60000.0, "/mm3", 20000.0, 120000.0, 10000.0, 250000.0)
            )
        ),
        TemplateTest(
            specialty = "SANG (Hématologie)",
            testName = "HÉMATOCRITE",
            defaultPrice = 500.0,
            parameters = listOf(
                LabParameter("Hématocrite", 42.0, "%", 37.0, 52.0, 25.0, 65.0)
            )
        ),
        TemplateTest(
            specialty = "SANG (Hématologie)",
            testName = "TAUX D'HÉMOGLOBINE",
            defaultPrice = 1000.0,
            parameters = listOf(
                LabParameter("Taux d'Hémoglobine", 14.0, "g/dL", 12.0, 16.0, 9.0, 18.0)
            )
        ),
        TemplateTest(
            specialty = "SANG (Hématologie)",
            testName = "FORMULES LEUCOCYTAIRES",
            defaultPrice = 5000.0,
            parameters = listOf(
                LabParameter("Polynucléaires Neutrophiles", 60.0, "%", 45.0, 70.0, null, null),
                LabParameter("Polynucléaires Éosinophiles", 2.0, "%", 1.0, 4.0, null, null),
                LabParameter("Polynucléaires Basophiles", 0.5, "%", 0.0, 1.0, null, null),
                LabParameter("Lymphocytes", 30.0, "%", 20.0, 40.0, null, null),
                LabParameter("Monocytes", 7.5, "%", 3.0, 10.0, null, null)
            )
        ),
        TemplateTest(
            specialty = "SANG (Hématologie)",
            testName = "VITESSE DE SÉDIMENTATION (VS)",
            defaultPrice = 1500.0,
            parameters = listOf(
                LabParameter("VS 1ère heure", 8.0, "mm", 2.0, 15.0, null, 80.0),
                LabParameter("VS 2ème heure", 18.0, "mm", 5.0, 30.0, null, 150.0)
            )
        ),

        // === SÉROLOGIE (SANG) ===
        TemplateTest(
            specialty = "SÉROLOGIE (SANG)",
            testName = "TPHA",
            defaultPrice = 2500.0,
            parameters = listOf(
                LabParameter("Sérodiagnostic TPHA (Négatif=0, Positif=1)", 0.0, "code", 0.0, 0.0, null, 1.0)
            )
        ),
        TemplateTest(
            specialty = "SÉROLOGIE (SANG)",
            testName = "VDRL",
            defaultPrice = 2000.0,
            parameters = listOf(
                LabParameter("Sérodiagnostic VDRL (Négatif=0, Positif=1)", 0.0, "code", 0.0, 0.0, null, 1.0)
            )
        ),
        TemplateTest(
            specialty = "SÉROLOGIE (SANG)",
            testName = "AGHBS",
            defaultPrice = 3000.0,
            parameters = listOf(
                LabParameter("Antigène HBs (Négatif=0, Positif=1)", 0.0, "code", 0.0, 0.0, null, 1.0)
            )
        ),
        TemplateTest(
            specialty = "SÉROLOGIE (SANG)",
            testName = "HCV",
            defaultPrice = 3000.0,
            parameters = listOf(
                LabParameter("Anticorps Anti-HCV (Négatif=0, Positif=1)", 0.0, "code", 0.0, 0.0, null, 1.0)
            )
        ),
        TemplateTest(
            specialty = "SÉROLOGIE (SANG)",
            testName = "ASLO",
            defaultPrice = 3000.0,
            parameters = listOf(
                LabParameter("Antistreptolysines O (ASLO)", 120.0, "UI/mL", 0.0, 200.0, null, 1000.0)
            )
        ),
        TemplateTest(
            specialty = "SÉROLOGIE (SANG)",
            testName = "SDW",
            defaultPrice = 3000.0,
            parameters = listOf(
                LabParameter("Sérodiagnostic de Widal (Négatif=0, Positif=1)", 0.0, "code", 0.0, 0.0, null, 1.0)
            )
        ),
        TemplateTest(
            specialty = "SÉROLOGIE (SANG)",
            testName = "VIH",
            defaultPrice = 1000.0,
            parameters = listOf(
                LabParameter("Sérodiagnostic VIH (Négatif=0, Positif=1)", 0.0, "code", 0.0, 0.0, null, 1.0)
            )
        ),
        TemplateTest(
            specialty = "SÉROLOGIE (SANG)",
            testName = "TBG SÉRIQUE",
            defaultPrice = 2000.0,
            parameters = listOf(
                LabParameter("TBG Sérique", 22.0, "mg/L", 12.0, 30.0, null, null)
            )
        ),
        TemplateTest(
            specialty = "SÉROLOGIE (SANG)",
            testName = "CRP",
            defaultPrice = 2500.0,
            parameters = listOf(
                LabParameter("Protéine C Réactive (CRP)", 4.0, "mg/L", 0.0, 6.0, null, 150.0)
            )
        ),
        TemplateTest(
            specialty = "SÉROLOGIE (SANG)",
            testName = "TBG URINAIRE",
            defaultPrice = 1500.0,
            parameters = listOf(
                LabParameter("TBG Urinaire", 5.0, "mg/L", 0.0, 10.0, null, null)
            )
        ),
        TemplateTest(
            specialty = "SÉROLOGIE (SANG)",
            testName = "SÉROLOGIE CHLAMYDIAE",
            defaultPrice = 14000.0,
            parameters = listOf(
                LabParameter("IgG Chlamydia", 8.0, "U/mL", 0.0, 10.0, null, null),
                LabParameter("IgA Chlamydia", 4.0, "U/mL", 0.0, 10.0, null, null)
            )
        ),
        TemplateTest(
            specialty = "SÉROLOGIE (SANG)",
            testName = "SÉROLOGIE DE LA RUBÉOLE (IGG + IGM)",
            defaultPrice = 14000.0,
            parameters = listOf(
                LabParameter("IgG Rubéole", 15.0, "UI/mL", 0.0, 10.0, null, null),
                LabParameter("IgM Rubéole", 0.2, "index", 0.0, 0.8, null, 1.2)
            )
        ),
        TemplateTest(
            specialty = "SÉROLOGIE (SANG)",
            testName = "SÉROLOGIE TOXOPLASMOSE (IGG + IGM)",
            defaultPrice = 14000.0,
            parameters = listOf(
                LabParameter("IgG Toxoplasmose", 8.0, "UI/mL", 0.0, 10.0, null, null),
                LabParameter("IgM Toxoplasmose", 0.1, "index", 0.0, 0.8, null, 1.2)
            )
        ),

        // === PARASITOLOGIE ===
        TemplateTest(
            specialty = "Parasitologie",
            testName = "KOP / AKOP",
            defaultPrice = 1000.0,
            parameters = listOf(
                LabParameter("KOP (Négatif=0, Positif=1)", 0.0, "code", 0.0, 0.0, null, 1.0)
            )
        ),
        TemplateTest(
            specialty = "Parasitologie",
            testName = "GE + DG = FSDP + IDENTIFICATION D'ESPÈCES PLASMODIALES",
            defaultPrice = 1000.0,
            parameters = listOf(
                LabParameter("Goutte Épaisse (Densité Parasitaire)", 0.0, "p/µL", 0.0, 0.0, null, 500.0),
                LabParameter("Diagnostic Genre/Espèce (Négatif=0, Pf=1, Pv=2, Po=3, Pm=4)", 0.0, "code", 0.0, 0.0, null, null)
            )
        ),
        TemplateTest(
            specialty = "Parasitologie",
            testName = "RECHERCHE DES MICROFILAIRES",
            defaultPrice = 2000.0,
            parameters = listOf(
                LabParameter("Microfilaires (Négatif=0, Positif=1)", 0.0, "code", 0.0, 0.0, null, 1.0)
            )
        ),
        TemplateTest(
            specialty = "Parasitologie",
            testName = "RECHERCHE DES ŒUFS DE BILHARZIE",
            defaultPrice = 2000.0,
            parameters = listOf(
                LabParameter("Œufs de Bilharzie (Abs=0, Prés=1)", 0.0, "code", 0.0, 0.0, null, 1.0)
            )
        ),
        TemplateTest(
            specialty = "Parasitologie",
            testName = "SCOTH TEST",
            defaultPrice = 2000.0,
            parameters = listOf(
                LabParameter("Scotch Test Oxyures (Abs=0, Prés=1)", 0.0, "code", 0.0, 0.0, null, 1.0)
            )
        ),

        // === BACTÉRIOLOGIE ===
        TemplateTest(
            specialty = "Bactériologie",
            testName = "ECBU SIMPLE",
            defaultPrice = 1500.0,
            parameters = listOf(
                LabParameter("Leucocyturie", 5000.0, "/mL", 0.0, 10000.0, null, 100000.0),
                LabParameter("Hématurie", 2000.0, "/mL", 0.0, 10000.0, null, 50000.0)
            )
        ),
        TemplateTest(
            specialty = "Bactériologie",
            testName = "ECBU + ATB",
            defaultPrice = 8000.0,
            parameters = listOf(
                LabParameter("Culture (UFC/mL)", 100.0, "UFC/mL", 0.0, 100000.0, null, null),
                LabParameter("Nombre d'Antibiotiques sensibles", 5.0, "sensibles", 1.0, 15.0, null, null)
            )
        ),
        TemplateTest(
            specialty = "Bactériologie",
            testName = "PV + ATB",
            defaultPrice = 8000.0,
            parameters = listOf(
                LabParameter("Flore de Doderlein (N=1, Ab=0)", 1.0, "code", 1.0, 1.0, null, null),
                LabParameter("Trichomonas (Abs=0, Pres=1)", 0.0, "code", 0.0, 0.0, null, 1.0)
            )
        ),
        TemplateTest(
            specialty = "Bactériologie",
            testName = "PU + ATB",
            defaultPrice = 8000.0,
            parameters = listOf(
                LabParameter("Leucocytes (Abs=0, Pres=1)", 0.0, "code", 0.0, 0.0, null, 1.0),
                LabParameter("Gonocoque (Abs=0, Pres=1)", 0.0, "code", 0.0, 0.0, null, 1.0)
            )
        ),
        TemplateTest(
            specialty = "Bactériologie",
            testName = "ECBU DU LIQUIDE D'ASCITE",
            defaultPrice = 15000.0,
            parameters = listOf(
                LabParameter("Liquide d'Ascite : Cellularité", 150.0, "/mm3", 0.0, 250.0, null, 500.0),
                LabParameter("Liquide d'Ascite : Culture positive (Abs=0, Pres=1)", 0.0, "code", 0.0, 0.0, null, 1.0)
            )
        ),
        TemplateTest(
            specialty = "Bactériologie",
            testName = "COPROCULTURE + ATB",
            defaultPrice = 8000.0,
            parameters = listOf(
                LabParameter("Coproculture : Salmonella (Abs=0, Pres=1)", 0.0, "code", 0.0, 0.0, null, 1.0),
                LabParameter("Coproculture : Shigella (Abs=0, Pres=1)", 0.0, "code", 0.0, 0.0, null, 1.0)
            )
        ),
        TemplateTest(
            specialty = "Bactériologie",
            testName = "SPERMOGRAMME + SPERMOCYTOGRAMME + SPERMOCULTURE + ATB",
            defaultPrice = 10000.0,
            parameters = listOf(
                LabParameter("Concentration Spermatique", 45.0, "millions/mL", 15.0, 200.0, 5.0, null),
                LabParameter("Mobilité Progressive", 40.0, "%", 32.0, 100.0, 10.0, null),
                LabParameter("Formes Typiques", 18.0, "%", 4.0, 100.0, null, null),
                LabParameter("Spermoculture positive (Abs=0, Pres=1)", 0.0, "code", 0.0, 0.0, null, 1.0)
            )
        ),

        // === OTHER DEFAULT TEMPLATES FOR COMPATIBILITY ===
        TemplateTest(
            specialty = "Immunologie",
            testName = "Bilan Thyroïdien (TSH)",
            defaultPrice = 15000.0,
            parameters = listOf(
                LabParameter("TSH ultra-sensible", 2.1, "µUI/mL", 0.4, 4.4, 0.1, 10.0)
            )
        ),
        TemplateTest(
            specialty = "Toxicologie",
            testName = "Dépistage Multi-drogues",
            defaultPrice = 18000.0,
            parameters = listOf(
                LabParameter("Cannabis (THC)", 0.0, "ng/mL", 0.0, 50.0, null, 50.0),
                LabParameter("Opiacés", 0.0, "ng/mL", 0.0, 300.0, null, 300.0)
            )
        ),
        TemplateTest(
            specialty = "Hémostase",
            testName = "Taux de Prothrombine (TP / INR)",
            defaultPrice = 12000.0,
            parameters = listOf(
                LabParameter("Temps de Quick", 12.5, "sec", 11.0, 14.0, null, 25.0),
                LabParameter("INR", 1.0, "ratio", 0.8, 1.2, null, 4.5)
            )
        ),
        TemplateTest(
            specialty = "Virologie",
            testName = "Charge Virale VIH",
            defaultPrice = 30000.0,
            parameters = listOf(
                LabParameter("Charge virale plasmatique", 0.0, "copies/mL", 0.0, 50.0, null, 1000.0)
            )
        )
    )

    // Security Unlock Flow
    fun unlockApp(pin: String) {
        // Urgèle's secure local PIN is 2026 or a standard lab code
        if (pin == "2026" || pin == "urgele") {
            _isUnlocked.value = true
            _loginError.value = null
            _currentScreen.value = Screen.Dashboard
        } else {
            _loginError.value = "Code d'accès incorrect. Veuillez réessayer."
        }
    }

    fun unlockWithBiometrics() {
        _isUnlocked.value = true
        _loginError.value = null
        _currentScreen.value = Screen.Dashboard
    }

    fun setLoginError(error: String?) {
        _loginError.value = error
    }

    fun lockApp() {
        _isUnlocked.value = false
        _currentScreen.value = Screen.Login
    }

    // Navigation Methods
    fun navigateTo(screen: Screen) {
        if (!_isUnlocked.value && screen != Screen.Login) {
            _currentScreen.value = Screen.Login
        } else {
            _currentScreen.value = screen
        }
    }

    // Clear entire clinical database
    fun clearDatabase() {
        viewModelScope.launch {
            repository.clearAllClinicalData()
        }
    }

    // CRUD Patient
    fun savePatient(name: String, birthDate: String, gender: String, phone: String, email: String, nationalId: String, id: Long = 0L) {
        viewModelScope.launch {
            val patient = Patient(
                id = id,
                name = name.trim(),
                birthDate = birthDate.trim(),
                gender = gender,
                phone = phone.trim(),
                email = email.trim(),
                nationalId = nationalId.trim()
            )
            repository.insertPatient(patient)
        }
    }

    fun removePatient(patient: Patient) {
        viewModelScope.launch {
            repository.deletePatient(patient)
        }
    }

    // CRUD Medical Specialties
    fun saveSpecialty(name: String) {
        viewModelScope.launch {
            repository.insertSpecialty(MedicalSpecialty(name = name.trim()))
        }
    }

    fun removeSpecialty(name: String) {
        viewModelScope.launch {
            repository.deleteSpecialty(MedicalSpecialty(name = name))
        }
    }

    // CRUD Exam Templates
    fun saveExamTemplate(testName: String, specialty: String, defaultPrice: Double, parameters: List<LabParameter>) {
        viewModelScope.launch {
            val template = ExamTemplate(
                testName = testName.trim(),
                specialty = specialty,
                defaultPrice = defaultPrice,
                parametersJson = ParameterJsonHelper.toJson(parameters)
            )
            repository.insertTemplate(template)
            // Automatically ensure price grid has this test name and price as well
            repository.insertOrUpdatePrice(PriceGrid(testName = testName.trim(), price = defaultPrice))
        }
    }

    fun removeExamTemplate(testName: String) {
        viewModelScope.launch {
            repository.deleteTemplate(ExamTemplate(testName = testName, specialty = "", defaultPrice = 0.0, parametersJson = ""))
        }
    }

    // CRUD Price Grid
    fun updatePriceGrid(testName: String, price: Double) {
        viewModelScope.launch {
            repository.insertOrUpdatePrice(PriceGrid(testName = testName, price = price))
        }
    }

    // CRUD Initiator
    fun saveInitiator(name: String, specialty: String, commissionPercentage: Double, phone: String, email: String) {
        viewModelScope.launch {
            val initiator = Initiator(
                name = name.trim(),
                specialty = specialty.trim(),
                commissionPercentage = commissionPercentage,
                phone = phone.trim(),
                email = email.trim()
            )
            repository.insertInitiator(initiator)
        }
    }

    fun updateInitiator(id: Long, name: String, specialty: String, commissionPercentage: Double, phone: String, email: String) {
        viewModelScope.launch {
            val initiator = Initiator(
                id = id,
                name = name.trim(),
                specialty = specialty.trim(),
                commissionPercentage = commissionPercentage,
                phone = phone.trim(),
                email = email.trim()
            )
            repository.insertInitiator(initiator)
        }
    }

    fun removeInitiator(initiator: Initiator) {
        viewModelScope.launch {
            repository.deleteInitiator(initiator)
        }
    }

    // Real-time calculation of clinical risk
    fun calculateClinicalRiskAndUrgency(parameters: List<LabParameter>): Pair<String, Boolean> {
        var overallRisk = "Normal"
        var isUrgent = false

        for (p in parameters) {
            // Check critical first
            val criticalMin = p.criticalMin
            val criticalMax = p.criticalMax
            if ((criticalMin != null && p.value < criticalMin) || (criticalMax != null && p.value > criticalMax)) {
                overallRisk = "Critique"
                isUrgent = true
                break // Highest critical state found
            }

            // Check normal reference ranges
            if (p.value < p.minRef || p.value > p.maxRef) {
                overallRisk = "Attention"
            }
        }
        return Pair(overallRisk, isUrgent)
    }

    // Add New Exam
    fun createExam(
        patientId: Long,
        initiatorId: Long,
        specialty: String,
        testName: String,
        parameters: List<LabParameter>,
        price: Double,
        commissionPct: Double
    ) {
        viewModelScope.launch {
            val (risk, isUrgent) = calculateClinicalRiskAndUrgency(parameters)
            val commissionAmount = price * commissionPct / 100.0
            val parametersJson = ParameterJsonHelper.toJson(parameters)

            val exam = Exam(
                patientId = patientId,
                initiatorId = initiatorId,
                specialty = specialty,
                testName = testName,
                parametersJson = parametersJson,
                totalPrice = price,
                commissionAmount = commissionAmount,
                clinicalRisk = risk,
                isUrgent = isUrgent,
                isCommissionPaid = false,
                status = "Completed"
            )
            val examId = repository.insertExam(exam)
            
            // Auto trigger AI recommendation on creation in background to satisfy instant personalized recommendation
            triggerAiRecommendations(examId)
            
            // Navigate back to Dashboard
            _currentScreen.value = Screen.Dashboard
        }
    }

    fun toggleCommissionPaid(exam: Exam) {
        viewModelScope.launch {
            repository.updateExam(exam.copy(isCommissionPaid = !exam.isCommissionPaid))
        }
    }

    fun deleteExam(exam: Exam) {
        viewModelScope.launch {
            repository.deleteExam(exam)
        }
    }

    // Trigger AI Recommendations securely
    fun triggerAiRecommendations(examId: Long) {
        viewModelScope.launch {
            _aiGeneratingStates.value = _aiGeneratingStates.value + (examId to true)
            try {
                repository.generateRecommendationsForExam(examId)
            } catch (e: Exception) {
                e.printStackTrace()
            } finally {
                _aiGeneratingStates.value = _aiGeneratingStates.value + (examId to false)
            }
        }
    }

    // Validate an exam by Urgèle with manual signature and cachet
    fun validateExam(
        examId: Long,
        signaturePointsJson: String,
        stampName: String,
        stampTitle: String,
        stampRegNo: String
    ) {
        viewModelScope.launch {
            val exam = repository.getExamById(examId)
            if (exam != null) {
                val updated = exam.copy(
                    isValidatedByUrgele = true,
                    signaturePointsJson = signaturePointsJson,
                    stampName = stampName,
                    stampTitle = stampTitle,
                    stampRegNo = stampRegNo,
                    validationDate = System.currentTimeMillis()
                )
                repository.updateExam(updated)
            }
        }
    }
}

class LabViewModelFactory(private val repository: LabRepository) : ViewModelProvider.Factory {
    override fun <T : ViewModel> create(modelClass: Class<T>): T {
        if (modelClass.isAssignableFrom(LabViewModel::class.java)) {
            @Suppress("UNCHECKED_CAST")
            return LabViewModel(repository) as T
        }
        throw IllegalArgumentException("Unknown ViewModel class")
    }
}
