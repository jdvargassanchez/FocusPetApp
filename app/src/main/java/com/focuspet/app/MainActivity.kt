package com.focuspet.app

import android.Manifest
import android.app.NotificationChannel
import android.app.NotificationManager
import android.content.Context
import android.content.pm.PackageManager
import android.net.Uri
import android.os.Build
import android.os.Bundle
import android.os.VibrationEffect
import android.os.Vibrator
import android.os.VibratorManager
import android.widget.Toast
import android.widget.Toast.makeText
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.*
import androidx.compose.animation.core.*
import androidx.compose.foundation.*
import androidx.compose.foundation.gestures.detectVerticalDragGestures
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material.icons.outlined.RadioButtonUnchecked
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.core.app.NotificationCompat
import androidx.core.content.ContextCompat
import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.navigation.NavType
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.currentBackStackEntryAsState
import androidx.navigation.compose.rememberNavController
import androidx.navigation.navArgument
import androidx.room.*
import coil.compose.AsyncImage
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.*
import kotlinx.coroutines.launch
import kotlin.math.roundToInt
import java.util.Calendar

//////////////////////////////////////////////////////////////
// 1. CAPA DE DATOS (ROOM DATABASE)
//////////////////////////////////////////////////////////////

@Entity(tableName = "user_progress")
data class UserProgressEntity(
    @PrimaryKey val id: Int = 1,
    val coins: Int = 200,
    val currentPetImage: Int = R.drawable.pet_base,
    val petName: String = "FocusPet"
)

@Entity(tableName = "pet_items")
data class PetItemEntity(
    @PrimaryKey val id: Int,
    val imageRes: Int,
    val price: Int,
    val unlocked: Boolean
)

@Entity(tableName = "focus_sessions")
data class SessionEntity(
    @PrimaryKey(autoGenerate = true) val id: Int = 0,
    val timestamp: Long,
    val durationSeconds: Long,
    val completed: Boolean
)

@Entity(tableName = "tasks")
data class TaskEntity(
    @PrimaryKey(autoGenerate = true) val id: Int = 0,
    val title: String,
    val priority: Int,
    val isCompleted: Boolean = false,
    val timestamp: Long = System.currentTimeMillis()
)

@Entity(tableName = "quiz_progress")
data class QuizProgressEntity(
    @PrimaryKey(autoGenerate = true) val id: Int = 0,
    val category: String,
    val level: Int,
    val isCompleted: Boolean = false
)

@Dao
interface FocusPetDao {
    @Query("SELECT * FROM user_progress WHERE id = 1")
    fun getUserProgress(): Flow<UserProgressEntity?>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun saveUserProgress(progress: UserProgressEntity)

    @Query("SELECT * FROM pet_items")
    fun getPetItems(): Flow<List<PetItemEntity>>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertPetItems(items: List<PetItemEntity>)

    @Update
    suspend fun updatePetItem(item: PetItemEntity)

    @Query("SELECT * FROM focus_sessions ORDER BY timestamp DESC")
    fun getAllSessions(): Flow<List<SessionEntity>>

    @Insert
    suspend fun insertSession(session: SessionEntity)

    @Query("SELECT * FROM tasks ORDER BY isCompleted ASC, priority DESC, timestamp DESC")
    fun getAllTasks(): Flow<List<TaskEntity>>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertTask(task: TaskEntity)

    @Update
    suspend fun updateTask(task: TaskEntity)

    @Delete
    suspend fun deleteTask(task: TaskEntity)

    @Query("SELECT * FROM quiz_progress")
    fun getAllQuizProgress(): Flow<List<QuizProgressEntity>>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertQuizProgress(progress: QuizProgressEntity)
}

@Database(entities = [UserProgressEntity::class, PetItemEntity::class, SessionEntity::class, TaskEntity::class, QuizProgressEntity::class], version = 9, exportSchema = false)
abstract class FocusPetDatabase : RoomDatabase() {
    abstract fun focusPetDao(): FocusPetDao

    companion object {
        @Volatile
        private var INSTANCE: FocusPetDatabase? = null

        fun getDatabase(context: Context): FocusPetDatabase {
            return INSTANCE ?: synchronized(this) {
                val instance = Room.databaseBuilder(
                    context.applicationContext,
                    FocusPetDatabase::class.java,
                    "focuspet_database"
                )
                    .fallbackToDestructiveMigration()
                    .build()
                INSTANCE = instance
                instance
            }
        }
    }
}

//////////////////////////////////////////////////////////////
// 2. CAPA LÓGICA (VIEWMODEL)
//////////////////////////////////////////////////////////////

class MainViewModel(private val dao: FocusPetDao) : ViewModel() {

    private val _coins = MutableStateFlow(200)
    val coins: StateFlow<Int> = _coins.asStateFlow()

    private val _currentPetImage = MutableStateFlow(R.drawable.pet_base)
    val currentPetImage: StateFlow<Int> = _currentPetImage.asStateFlow()

    private val _petName = MutableStateFlow("FocusPet")
    val petName: StateFlow<String> = _petName.asStateFlow()

    private val _petItems = MutableStateFlow<List<PetItemEntity>>(emptyList())
    val petItems: StateFlow<List<PetItemEntity>> = _petItems.asStateFlow()

    val sessionHistory: StateFlow<List<SessionEntity>> = dao.getAllSessions()
        .stateIn(viewModelScope, SharingStarted.Lazily, emptyList())

    val tasksList: StateFlow<List<TaskEntity>> = dao.getAllTasks()
        .stateIn(viewModelScope, SharingStarted.Lazily, emptyList())

    val quizProgress: StateFlow<List<QuizProgressEntity>> = dao.getAllQuizProgress()
        .stateIn(viewModelScope, SharingStarted.Lazily, emptyList())

    private val _triggerAlarmEvent = MutableSharedFlow<Unit>()
    val triggerAlarmEvent = _triggerAlarmEvent.asSharedFlow()

    var selectedItem by mutableStateOf<PetItemEntity?>(null)
    val selectedApps = mutableStateListOf<String>()

    var focusHours by mutableStateOf("0")
    var focusMinutes by mutableStateOf("25")
    var focusSeconds by mutableStateOf("0")

    var previewEnabled by mutableStateOf(true)
    var popupEnabled by mutableStateOf(true)
    var visibleCountdown by mutableStateOf(true)
    var vibrationEnabled by mutableStateOf(true)
    var rewardEnabled by mutableStateOf(true)

    var isFocusSessionRunning by mutableStateOf(false)
    var remainingTimeSeconds by mutableLongStateOf(0L)
    var initialConfiguredSeconds by mutableLongStateOf(0L)

    var showSessionCompleteDialog by mutableStateOf(false)

    var isPetOverlayVisible by mutableStateOf(false)
    var customPetMessage by mutableStateOf("")

    private var timerJob: Job? = null
    private var hidePetJob: Job? = null

    init {
        loadInitialData()
    }

    private fun loadInitialData() {
        viewModelScope.launch {
            dao.getUserProgress().collectLatest { progress ->
                if (progress == null) {
                    dao.saveUserProgress(UserProgressEntity(coins = 200, currentPetImage = R.drawable.pet_base, petName = "FocusPet"))
                } else {
                    _coins.value = progress.coins
                    _currentPetImage.value = progress.currentPetImage
                    _petName.value = progress.petName
                }
            }
        }

        viewModelScope.launch {
            dao.getPetItems().collectLatest { items ->
                if (items.isEmpty()) {
                    val defaultItems = listOf(
                        PetItemEntity(1, R.drawable.nada, 0, true),
                        PetItemEntity(2, R.drawable.tshirt, 100, false),
                        PetItemEntity(3, R.drawable.shirt, 200, false),
                        PetItemEntity(4, R.drawable.hoodie, 300, false),
                        PetItemEntity(5, R.drawable.jacket, 400, false)
                    )
                    dao.insertPetItems(defaultItems)
                } else {
                    _petItems.value = items
                }
            }
        }
    }

    fun addCoins(amount: Int) {
        viewModelScope.launch {
            val newCoins = _coins.value + amount
            dao.saveUserProgress(UserProgressEntity(coins = newCoins, currentPetImage = _currentPetImage.value, petName = _petName.value))
        }
    }

    fun buyItem(item: PetItemEntity) {
        viewModelScope.launch {
            if (_coins.value >= item.price && !item.unlocked) {
                val newCoins = _coins.value - item.price
                dao.saveUserProgress(UserProgressEntity(coins = newCoins, currentPetImage = _currentPetImage.value, petName = _petName.value))
                dao.updatePetItem(item.copy(unlocked = true))
            }
        }
    }

    fun equipItem(item: PetItemEntity?) {
        viewModelScope.launch {
            val newImage = if (item != null) getPetImageFromItem(item.id) else R.drawable.pet_base
            dao.saveUserProgress(UserProgressEntity(coins = _coins.value, currentPetImage = newImage, petName = _petName.value))
        }
    }

    fun updatePetName(newName: String) {
        if (newName.isNotBlank()) {
            viewModelScope.launch {
                dao.saveUserProgress(UserProgressEntity(coins = _coins.value, currentPetImage = _currentPetImage.value, petName = newName.trim()))
            }
        }
    }

    fun addTask(title: String, priority: Int) {
        if (title.isBlank()) return
        viewModelScope.launch {
            val newTask = TaskEntity(title = title.trim(), priority = priority)
            dao.insertTask(newTask)

            if (priority == 3) {
                delay(5000)
                if (!isFocusSessionRunning) {
                    customPetMessage = "¡Urgente! Tienes pendiente: ${newTask.title}. ¿Nos enfocamos?"
                    isPetOverlayVisible = true
                    hidePetJob?.cancel()
                    hidePetJob = launch {
                        delay(8000)
                        isPetOverlayVisible = false
                    }
                }
            }
        }
    }

    fun toggleTaskCompletion(task: TaskEntity) {
        viewModelScope.launch {
            dao.updateTask(task.copy(isCompleted = !task.isCompleted))
            if (!task.isCompleted) {
                addCoins(10)
            }
        }
    }

    fun deleteTask(task: TaskEntity) {
        viewModelScope.launch {
            dao.deleteTask(task)
        }
    }

    fun completeQuizLevel(category: String, level: Int) {
        viewModelScope.launch {
            val alreadyCompleted = isQuizLevelCompleted(category, level)
            if (!alreadyCompleted) {
                addCoins(level * 50)
                dao.insertQuizProgress(QuizProgressEntity(category = category, level = level, isCompleted = true))

                val completedInCat = quizProgress.value.filter { it.category == category && it.isCompleted }.map { it.level }.toMutableSet()
                completedInCat.add(level)

                if (completedInCat.containsAll(listOf(1, 2, 3))) {
                    if (!quizProgress.value.any { it.category == category && it.level == 100 }) {
                        addCoins(100)
                        dao.insertQuizProgress(QuizProgressEntity(category = category, level = 100, isCompleted = true))
                    }
                }
            }
        }
    }

    fun isQuizLevelCompleted(category: String, level: Int): Boolean {
        return quizProgress.value.any { it.category == category && it.level == level && it.isCompleted }
    }

    fun getCategoryProgress(category: String): Float {
        val completedLevels = quizProgress.value.count { it.category == category && it.level in 1..3 && it.isCompleted }
        return (completedLevels / 3f).coerceIn(0f, 1f)
    }

    fun getSessionsCompletedToday(): Int {
        val today = Calendar.getInstance()
        return sessionHistory.value.count {
            val sessionDate = Calendar.getInstance().apply { timeInMillis = it.timestamp }
            sessionDate.get(Calendar.DAY_OF_YEAR) == today.get(Calendar.DAY_OF_YEAR) &&
                    sessionDate.get(Calendar.YEAR) == today.get(Calendar.YEAR) &&
                    it.completed
        }
    }

    fun startTimer(seconds: Long) {
        if (seconds <= 0) return
        initialConfiguredSeconds = seconds
        remainingTimeSeconds = seconds
        isFocusSessionRunning = true

        customPetMessage = "¡Empezamos el enfoque!"
        showPetTemporarily(5000)

        timerJob?.cancel()
        timerJob = viewModelScope.launch {
            while (isFocusSessionRunning && remainingTimeSeconds > 0) {
                delay(1000)
                remainingTimeSeconds--

                if (remainingTimeSeconds == 60L) {
                    customPetMessage = "¡Solo queda 1 minuto, tú puedes!"
                    showPetTemporarily(5000)
                }

                if (remainingTimeSeconds == 10L) {
                    customPetMessage = "¡Conteo final!"
                    isPetOverlayVisible = true
                }

                if (remainingTimeSeconds <= 0L) {
                    finishTimer(completed = true)
                }
            }
        }
    }

    private fun finishTimer(completed: Boolean) {
        isFocusSessionRunning = false
        isPetOverlayVisible = false

        viewModelScope.launch {
            dao.insertSession(
                SessionEntity(
                    timestamp = System.currentTimeMillis(),
                    durationSeconds = initialConfiguredSeconds - remainingTimeSeconds,
                    completed = completed
                )
            )
        }

        if (completed) {
            if (rewardEnabled) addCoins(100)
            showSessionCompleteDialog = true

            viewModelScope.launch {
                _triggerAlarmEvent.emit(Unit)
            }
        }
    }

    fun stopTimer() {
        finishTimer(completed = false)
        remainingTimeSeconds = 0
        timerJob?.cancel()
        hidePetJob?.cancel()
    }

    fun togglePetVisibility() {
        isPetOverlayVisible = !isPetOverlayVisible
        if (isPetOverlayVisible) {
            customPetMessage = if (isFocusSessionRunning) "¡Vuelve al enfoque!" else "¡Hola! ¿Necesitas enfocar?"
            showPetTemporarily(5000)
        }
    }

    fun showPetTemporarily(durationMillis: Long) {
        isPetOverlayVisible = true
        hidePetJob?.cancel()
        hidePetJob = viewModelScope.launch {
            delay(durationMillis)
            if (!isFocusSessionRunning || remainingTimeSeconds > 10L) {
                isPetOverlayVisible = false
            }
        }
    }
}

//////////////////////////////////////////////////////////////
// 3. AUTH MANAGER
//////////////////////////////////////////////////////////////

class AuthManager(context: Context) {
    private val prefs = context.getSharedPreferences("focuspet_auth", Context.MODE_PRIVATE)

    fun registerUser(name: String, email: String, password: String): Boolean {
        val savedEmail = prefs.getString("email", null)
        return if (savedEmail == null) {
            prefs.edit().putString("name", name).putString("email", email).putString("password", password).putString("profile_photo_uri", "").apply()
            true
        } else false
    }

    fun login(email: String, password: String): Boolean {
        val savedEmail = prefs.getString("email", "")
        val savedPassword = prefs.getString("password", "")
        return if (email == savedEmail && password == savedPassword) {
            prefs.edit().putBoolean("logged_in", true).apply()
            true
        } else false
    }

    fun logout() { prefs.edit().putBoolean("logged_in", false).apply() }
    fun isLoggedIn(): Boolean = prefs.getBoolean("logged_in", false)
    fun getUserName(): String = prefs.getString("name", "Usuario") ?: "Usuario"
    fun getUserEmail(): String = prefs.getString("email", "Sin correo") ?: "Sin correo"
    fun hasAccount(): Boolean = prefs.getString("email", null) != null
    fun saveProfilePhoto(uri: String) { prefs.edit().putString("profile_photo_uri", uri).apply() }
    fun getProfilePhoto(): String = prefs.getString("profile_photo_uri", "") ?: ""
    fun deleteAccount() { prefs.edit().clear().apply() }
    fun hasCompletedTutorial(): Boolean = prefs.getBoolean("tutorial_completed", false)
    fun setTutorialCompleted() { prefs.edit().putBoolean("tutorial_completed", true).apply() }
}

//////////////////////////////////////////////////////////////
// 4. DATA & HELPERS
//////////////////////////////////////////////////////////////

data class Question(val question: String, val options: List<String>, val correctIndex: Int)

object QuizData {
    val math = mapOf(
        1 to listOf(
            Question("Si 3x - 7 = 14, ¿cuál es el valor de x?", listOf("5", "7", "9", "21"), 1),
            Question("¿Cuál es la probabilidad de sacar un 4 o un 5 en un dado estándar?", listOf("1/6", "1/3", "1/2", "1/4"), 1),
            Question("Calcula el área de un círculo de radio 3 (Aprox).", listOf("18.84", "9.42", "28.27", "27.28"), 2),
            Question("Simplifica la expresión: 4(x + 2) - 2x", listOf("2x + 8", "6x + 8", "2x + 2", "2x - 8"), 0),
            Question("¿Cuál es el mínimo común múltiplo (MCM) de 6 y 8?", listOf("12", "18", "24", "48"), 2),
            Question("Si un tren viaja a 60 km/h, ¿cuánto tardará en recorrer 150 km?", listOf("2 horas", "2.5 horas", "3 horas", "1.5 horas"), 1),
            Question("¿Qué tipo de ángulo mide más de 90° pero menos de 180°?", listOf("Agudo", "Recto", "Obtuso", "Llano"), 2)
        ),
        2 to listOf(
            Question("Calcula el límite de (x^2 - 1)/(x - 1) cuando x tiende a 1.", listOf("0", "1", "2", "Infinito"), 2),
            Question("¿Cuál es la derivada de f(x) = 3x^2 + 5x - 2?", listOf("6x + 5", "3x + 5", "6x - 2", "x^2 + 5"), 0),
            Question("Resuelve el logaritmo en base 2 de 32 (log2 32).", listOf("4", "5", "6", "8"), 1),
            Question("¿Cuál es el valor del Seno de 90 grados?", listOf("0", "0.5", "1", "-1"), 2),
            Question("Halla la hipotenusa de un triángulo rectángulo de catetos 3 y 4.", listOf("5", "6", "7", "25"), 0),
            Question("¿Cuál es la suma de los ángulos internos de un hexágono?", listOf("360°", "540°", "720°", "900°"), 2)
        ),
        3 to listOf(
            Question("¿Cuál es la integral indefinida de 2x dx?", listOf("x^2 + C", "2x^2 + C", "x^2", "2 + C"), 0),
            Question("¿Cuál es la forma exponencial del número complejo i?", listOf("e^(iπ)", "e^(iπ/2)", "e^(2iπ)", "1"), 1),
            Question("En cálculo, ¿qué representa la segunda derivada de una función de posición?", listOf("Velocidad", "Aceleración", "Impulso", "Área"), 1),
            Question("Resuelve la ecuación diferencial dy/dx = y.", listOf("y = x + C", "y = Ce^x", "y = ln(x) + C", "y = x^2/2"), 1),
            Question("¿Cuál es la suma de una serie geométrica infinita con a=1 y r=0.5?", listOf("1", "1.5", "2", "Infinito"), 2)
        )
    )

    val english = mapOf(
        1 to listOf(
            Question("Which sentence is in the Present Perfect?", listOf("I eat apples.", "I am eating apples.", "I have eaten apples.", "I ate apples."), 2),
            Question("Choose the correct form: 'If it rains, I ___ stay home.'", listOf("would", "will", "would have", "do"), 1),
            Question("What is the plural of 'Mouse'?", listOf("Mouses", "Mice", "Mice's", "Meese"), 1),
            Question("Which is a synonym for 'Huge'?", listOf("Tiny", "Small", "Enormous", "Thin"), 2),
            Question("Complete: 'She is looking ___ her lost keys.'", listOf("at", "for", "after", "into"), 1),
            Question("Select the uncountable noun:", listOf("Apples", "Cars", "Water", "Chairs"), 2)
        ),
        2 to listOf(
            Question("Complete the Third Conditional: 'If I had known, I ___ helped you.'", listOf("will have", "would have", "had", "have"), 1),
            Question("What does the phrasal verb 'Put off' mean?", listOf("To dress", "To postpone", "To cancel", "To wear"), 1),
            Question("Choose the correct relative pronoun: 'The man ___ car was stolen is angry.'", listOf("who", "whom", "whose", "which"), 2),
            Question("Which is an antonym for 'Abundant'?", listOf("Massive", "Scarce", "Plentiful", "Vast"), 1),
            Question("Identify the passive voice:", listOf("They built the house in 1990.", "The house built in 1990.", "The house was built in 1990.", "Building the house in 1990."), 2)
        ),
        3 to listOf(
            Question("What does the idiom 'Bite the bullet' imply?", listOf("To eat fast", "To accept a difficult situation", "To get angry", "To shoot a gun"), 1),
            Question("Complete with the correct subjunctive: 'I suggest that he ___ the report.'", listOf("reads", "read", "reading", "will read"), 1),
            Question("Which word is an oxymoron?", listOf("Beautifully ugly", "Jumbo shrimp", "Clearly visible", "Loud noise"), 1),
            Question("What does 'To play devil's advocate' mean?", listOf("To be evil", "To argue the opposing side", "To lie in court", "To win an argument"), 1),
            Question("Choose the correct inversion: 'Rarely ___ seen such a mess.'", listOf("I have", "have I", "did I", "I had"), 1)
        )
    )

    val culture = mapOf(
        1 to listOf(
            Question("¿En qué año llegó el hombre a la Luna?", listOf("1965", "1969", "1972", "1959"), 1),
            Question("¿Quién escribió 'Cien años de soledad'?", listOf("Mario Vargas Llosa", "Pablo Neruda", "Gabriel García Márquez", "Jorge Luis Borges"), 2),
            Question("¿Cuál es el hueso más largo del cuerpo humano?", listOf("Tibia", "Peroné", "Fémur", "Húmero"), 2),
            Question("¿Cuál es el río más largo del mundo?", listOf("Nilo", "Amazonas", "Misisipi", "Yangtsé"), 1),
            Question("¿Qué gas necesitan las plantas para hacer fotosíntesis?", listOf("Oxígeno", "Nitrógeno", "Helio", "Dióxido de Carbono"), 3)
        ),
        2 to listOf(
            Question("¿Cuál es el país más pequeño del mundo?", listOf("Mónaco", "Nauru", "Ciudad del Vaticano", "San Marino"), 2),
            Question("¿Quién formuló la teoría heliocéntrica del Sistema Solar?", listOf("Galileo Galilei", "Isaac Newton", "Nicolás Copérnico", "Johannes Kepler"), 2),
            Question("¿En qué museo se encuentra la pintura 'Guernica'?", listOf("El Louvre", "El Prado", "El Hermitage", "Reina Sofía"), 1),
            Question("¿Qué elemento químico tiene el símbolo 'K'?", listOf("Kriptón", "Potasio", "Fósforo", "Sodio"), 1),
            Question("¿Qué acontecimiento marcó el inicio de la Revolución Francesa?", listOf("Toma de la Bastilla", "Muerte de Luis XVI", "El Reinado del Terror", "Golpe de Napoleón"), 0)
        ),
        3 to listOf(
            Question("¿En qué capa de la atmósfera se encuentra la capa de ozono?", listOf("Troposfera", "Estratosfera", "Mesosfera", "Termosfera"), 1),
            Question("¿Quién es el autor de 'La Crítica de la Razón Pura'?", listOf("Friedrich Nietzsche", "Immanuel Kant", "René Descartes", "John Locke"), 1),
            Question("¿Qué emperador romano legalizó el cristianismo con el Edicto de Milán?", listOf("Nerón", "Augusto", "Constantino I", "Teodosio"), 2),
            Question("¿Qué partícula subatómica descubrió J.J. Thomson?", listOf("Protón", "Neutrón", "Electrón", "Quark"), 2),
            Question("En la mitología nórdica, ¿quién es el dios del engaño?", listOf("Odin", "Thor", "Freyr", "Loki"), 3)
        )
    )
}

fun formatTime(seconds: Long): String {
    val h = seconds / 3600
    val m = (seconds % 3600) / 60
    val s = seconds % 60
    return if (h > 0) "%02d:%02d:%02d".format(h, m, s) else "%02d:%02d".format(m, s)
}

fun getConfiguredFocusTimeInSeconds(viewModel: MainViewModel): Long {
    val h = viewModel.focusHours.toIntOrNull() ?: 0
    val m = viewModel.focusMinutes.toIntOrNull() ?: 0
    val s = viewModel.focusSeconds.toIntOrNull() ?: 0
    return (h * 3600 + m * 60 + s).toLong()
}

fun getPetImageFromItem(itemId: Int): Int {
    return when (itemId) {
        1 -> R.drawable.pet_base
        2 -> R.drawable.pet_tshirt
        3 -> R.drawable.pet_shirt
        4 -> R.drawable.pet_hoodie
        5 -> R.drawable.pet_jacket
        else -> R.drawable.pet_base
    }
}

fun triggerFocusCompleteAlarm(context: Context, vibrate: Boolean) {
    if (vibrate) {
        val vibrator = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
            val vibratorManager = context.getSystemService(Context.VIBRATOR_MANAGER_SERVICE) as VibratorManager
            vibratorManager.defaultVibrator
        } else {
            @Suppress("DEPRECATION")
            context.getSystemService(Context.VIBRATOR_SERVICE) as Vibrator
        }

        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            vibrator.vibrate(VibrationEffect.createOneShot(1000, VibrationEffect.DEFAULT_AMPLITUDE))
        } else {
            @Suppress("DEPRECATION")
            vibrator.vibrate(1000)
        }
    }

    val notificationManager = context.getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
    val channelId = "focus_pet_channel"

    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
        val channel = NotificationChannel(channelId, "Sesiones de Enfoque", NotificationManager.IMPORTANCE_HIGH).apply {
            description = "Notificaciones al finalizar el temporizador"
            enableVibration(vibrate)
        }
        notificationManager.createNotificationChannel(channel)
    }

    val builder = NotificationCompat.Builder(context, channelId)
        .setSmallIcon(android.R.drawable.ic_dialog_info)
        .setContentTitle("¡Sesión Completada! 🎉")
        .setContentText("Tu mascota está muy orgullosa de tu concentración.")
        .setPriority(NotificationCompat.PRIORITY_HIGH)
        .setAutoCancel(true)

    if (Build.VERSION.SDK_INT < Build.VERSION_CODES.TIRAMISU ||
        ContextCompat.checkSelfPermission(context, Manifest.permission.POST_NOTIFICATIONS) == PackageManager.PERMISSION_GRANTED) {
        notificationManager.notify(1001, builder.build())
    }
}

//////////////////////////////////////////////////////////////
// 5. MAIN ACTIVITY & NAVEGACIÓN GLOBAL
//////////////////////////////////////////////////////////////

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        val database = FocusPetDatabase.getDatabase(this)
        val dao = database.focusPetDao()

        setContent {
            val viewModel: MainViewModel = viewModel(
                factory = object : ViewModelProvider.Factory {
                    @Suppress("UNCHECKED_CAST")
                    override fun <T : ViewModel> create(modelClass: Class<T>): T {
                        return MainViewModel(dao) as T
                    }
                }
            )
            FocusPetAppNavigation(viewModel)
        }
    }
}

@Composable
fun FocusPetAppNavigation(viewModel: MainViewModel) {
    val context = LocalContext.current
    val authManager = remember { AuthManager(context) }
    val navController = rememberNavController()

    val navBackStackEntry by navController.currentBackStackEntryAsState()
    val currentRoute = navBackStackEntry?.destination?.route

    val authRoutes = listOf("splash", "auth", "login", "register", "tutorial")
    val showGlobalUI = currentRoute !in authRoutes && currentRoute?.startsWith("quiz_active") == false

    val startDestination = if (authManager.isLoggedIn()) {
        if (authManager.hasCompletedTutorial()) "home" else "tutorial"
    } else {
        "splash"
    }

    val permissionLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.RequestPermission()
    ) { }

    LaunchedEffect(Unit) {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            permissionLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
        }
    }

    LaunchedEffect(Unit) {
        viewModel.triggerAlarmEvent.collectLatest {
            triggerFocusCompleteAlarm(context, viewModel.vibrationEnabled)
        }
    }

    Box(modifier = Modifier.fillMaxSize()) {

        NavHost(navController = navController, startDestination = startDestination) {
            composable("splash") {
                SplashScreen(onStartClick = { navController.navigate("auth") { popUpTo("splash") { inclusive = true } } })
            }
            composable("auth") {
                AuthChoiceScreen(
                    onGoLogin = { navController.navigate("login") },
                    onGoRegister = { navController.navigate("register") }
                )
            }
            composable("login") {
                LoginScreen(
                    authManager = authManager,
                    onLoginSuccess = {
                        if (authManager.hasCompletedTutorial()) {
                            navController.navigate("home") { popUpTo(0) }
                        } else {
                            navController.navigate("tutorial") { popUpTo(0) }
                        }
                    },
                    onGoRegister = { navController.navigate("register") },
                    onBack = { navController.popBackStack() }
                )
            }
            composable("register") {
                RegisterScreen(
                    authManager = authManager,
                    onRegisterSuccess = { navController.navigate("login") },
                    onGoLogin = { navController.navigate("login") },
                    onBack = { navController.popBackStack() }
                )
            }
            composable("tutorial") {
                TutorialScreen(
                    authManager = authManager,
                    onFinishTutorial = {
                        authManager.setTutorialCompleted()
                        navController.navigate("home") { popUpTo(0) }
                    }
                )
            }
            composable("home") {
                HomeScreen(
                    viewModel = viewModel,
                    userName = authManager.getUserName(),
                    profileUri = authManager.getProfilePhoto(),
                    onNavigate = { route -> navController.navigate(route) }
                )
            }
            composable("apps") { AppsScreen(viewModel) { navController.popBackStack() } }
            composable("timer") { TimerScreen(viewModel) { navController.popBackStack() } }
            composable("pet") { PetScreen(viewModel) { navController.popBackStack() } }
            composable("tasks") { TasksScreen(viewModel) { navController.popBackStack() } }
            composable("assistant") { AssistantScreen(viewModel) { navController.popBackStack() } }

            composable("quiz_categories") { QuizCategoriesScreen(viewModel, onNavigate = { route -> navController.navigate(route) }, onBack = { navController.popBackStack() }) }
            composable("quiz_levels/{category}", arguments = listOf(navArgument("category") { type = NavType.StringType })) { backStackEntry ->
                val category = backStackEntry.arguments?.getString("category") ?: "mixed"
                QuizLevelsScreen(viewModel = viewModel, category = category, onNavigate = { route -> navController.navigate(route) }, onBack = { navController.popBackStack() })
            }
            composable("quiz_active/{category}/{level}", arguments = listOf(
                navArgument("category") { type = NavType.StringType },
                navArgument("level") { type = NavType.IntType }
            )) { backStackEntry ->
                val category = backStackEntry.arguments?.getString("category") ?: "mixed"
                val level = backStackEntry.arguments?.getInt("level") ?: 1
                ActiveQuizScreen(viewModel = viewModel, category = category, level = level, onFinish = { navController.popBackStack() })
            }

            composable("profile") {
                ProfileScreen(
                    viewModel = viewModel,
                    authManager = authManager,
                    onBack = { navController.popBackStack() },
                    onLogout = {
                        authManager.logout()
                        navController.navigate("login") { popUpTo(0) }
                    },
                    onDeleteAccount = {
                        authManager.deleteAccount()
                        navController.navigate("auth") { popUpTo(0) }
                    }
                )
            }
        }

        // MONEDAS GLOBALES
        if (showGlobalUI) {
            val coins by viewModel.coins.collectAsState()
            Card(
                modifier = Modifier
                    .align(Alignment.TopEnd)
                    .padding(top = 40.dp, end = 24.dp),
                colors = CardDefaults.cardColors(containerColor = Color(0xFFF5F5F5)),
                shape = RoundedCornerShape(50.dp),
                elevation = CardDefaults.cardElevation(4.dp)
            ) {
                Text(
                    text = "💰 $coins",
                    modifier = Modifier.padding(horizontal = 16.dp, vertical = 8.dp),
                    color = Color(0xFF2E5E3E),
                    fontWeight = FontWeight.ExtraBold,
                    fontSize = 16.sp
                )
            }
        }

        // OVERLAY MASCOTA (Solo si el timer está corriendo o se disparó una notificación/tarea)
        if (showGlobalUI && (viewModel.isFocusSessionRunning || viewModel.isPetOverlayVisible)) {
            ActiveSessionPetOverlay(viewModel)
        }

        if (viewModel.showSessionCompleteDialog) {
            SessionCompleteDialog(viewModel)
        }
    }
}

//////////////////////////////////////////////////////////////
// OVERLAY GLOBAL DE LA MASCOTA
//////////////////////////////////////////////////////////////

@OptIn(ExperimentalAnimationApi::class)
@Composable
fun ActiveSessionPetOverlay(viewModel: MainViewModel) {
    var offsetY by remember { mutableFloatStateOf(0f) }

    Box(modifier = Modifier.fillMaxSize()) {
        Box(
            modifier = Modifier
                .align(Alignment.CenterEnd)
                .offset { IntOffset(0, offsetY.roundToInt()) }
                .pointerInput(Unit) {
                    detectVerticalDragGestures { change, dragAmount ->
                        change.consume()
                        offsetY += dragAmount
                    }
                }
        ) {
            AnimatedContent(
                targetState = viewModel.isPetOverlayVisible,
                transitionSpec = {
                    fadeIn(animationSpec = tween(300)) togetherWith fadeOut(animationSpec = tween(300))
                },
                label = "PetOverlayAnimation"
            ) { isVisible ->

                if (!isVisible) {
                    Image(
                        painter = painterResource(R.drawable.pet_hidden),
                        contentDescription = "Llamar mascota",
                        modifier = Modifier
                            .size(85.dp)
                            .graphicsLayer { translationX = 25.dp.toPx() }
                            .clickable { viewModel.togglePetVisibility() }
                    )
                } else {
                    Column(
                        horizontalAlignment = Alignment.End,
                        modifier = Modifier.clickable { viewModel.togglePetVisibility() }
                    ) {
                        Card(
                            colors = CardDefaults.cardColors(containerColor = Color.White),
                            shape = RoundedCornerShape(16.dp),
                            elevation = CardDefaults.cardElevation(defaultElevation = 8.dp),
                            modifier = Modifier.padding(end = 16.dp)
                        ) {
                            Column(
                                modifier = Modifier.padding(12.dp),
                                horizontalAlignment = Alignment.CenterHorizontally
                            ) {
                                Text(
                                    text = viewModel.customPetMessage,
                                    fontWeight = FontWeight.Bold,
                                    color = Color.Black,
                                    fontSize = 14.sp
                                )

                                if (viewModel.isFocusSessionRunning && viewModel.visibleCountdown) {
                                    Spacer(modifier = Modifier.height(4.dp))
                                    Text(
                                        text = formatTime(viewModel.remainingTimeSeconds),
                                        fontSize = 20.sp,
                                        fontWeight = FontWeight.Bold,
                                        color = Color(0xFF2E5E3E)
                                    )
                                }

                                Spacer(modifier = Modifier.height(4.dp))
                                Text("Toca para esconder", fontSize = 10.sp, color = Color.DarkGray)
                            }
                        }

                        Spacer(modifier = Modifier.height(4.dp))

                        Image(
                            painter = painterResource(R.drawable.pet_popup),
                            contentDescription = "Mascota alertando",
                            modifier = Modifier
                                .size(110.dp)
                                .graphicsLayer { translationX = 0f }
                        )
                    }
                }
            }
        }
    }
}

//////////////////////////////////////////////////////////////
// DIÁLOGO GLOBAL DE FELICITACIONES
//////////////////////////////////////////////////////////////

@Composable
fun SessionCompleteDialog(viewModel: MainViewModel) {
    val currentPetImage by viewModel.currentPetImage.collectAsState()

    Dialog(onDismissRequest = { viewModel.showSessionCompleteDialog = false }) {
        Card(
            modifier = Modifier.fillMaxWidth(),
            shape = RoundedCornerShape(24.dp),
            colors = CardDefaults.cardColors(containerColor = Color(0xFFF5F5F5))
        ) {
            Column(
                modifier = Modifier.padding(24.dp),
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                Text("¡Felicidades!", fontSize = 32.sp, fontWeight = FontWeight.Bold, color = Color(0xFF2E5E3E))
                Spacer(modifier = Modifier.height(16.dp))

                Image(
                    painter = painterResource(currentPetImage),
                    contentDescription = "Mascota feliz",
                    modifier = Modifier.size(150.dp)
                )

                Spacer(modifier = Modifier.height(16.dp))
                Text(
                    text = "¡Has completado tu sesión de enfoque con éxito! Qué gran disciplina.",
                    fontSize = 16.sp,
                    color = Color.Black,
                    textAlign = TextAlign.Center
                )

                if (viewModel.rewardEnabled) {
                    Spacer(modifier = Modifier.height(16.dp))
                    Card(
                        colors = CardDefaults.cardColors(containerColor = Color(0xFF91B58A)),
                        shape = RoundedCornerShape(12.dp)
                    ) {
                        Text(
                            text = "Has ganado +100 monedas 💰",
                            fontSize = 18.sp,
                            fontWeight = FontWeight.Bold,
                            color = Color.Black,
                            modifier = Modifier.padding(12.dp)
                        )
                    }
                }

                Spacer(modifier = Modifier.height(24.dp))

                Button(
                    onClick = { viewModel.showSessionCompleteDialog = false },
                    modifier = Modifier.fillMaxWidth().height(55.dp),
                    colors = ButtonDefaults.buttonColors(containerColor = Color(0xFF2E5E3E)),
                    shape = RoundedCornerShape(16.dp)
                ) {
                    Text("¡Genial!", fontSize = 18.sp, fontWeight = FontWeight.Bold, color = Color.White)
                }
            }
        }
    }
}

//////////////////////////////////////////////////////////////
// 6. BASE Y AUTH SCREENS
//////////////////////////////////////////////////////////////

@Composable
fun BaseScreen(background: Int, content: @Composable BoxScope.() -> Unit) {
    Box(modifier = Modifier.fillMaxSize()) {
        Image(
            painter = painterResource(id = background),
            contentDescription = null,
            contentScale = ContentScale.Crop,
            modifier = Modifier.fillMaxSize()
        )
        content()
    }
}

@Composable
fun SplashScreen(onStartClick: () -> Unit) {
    BaseScreen(background = R.drawable.focuspet) {
        Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.BottomCenter) {
            Button(onClick = onStartClick, modifier = Modifier.padding(bottom = 155.dp).width(270.dp).height(85.dp), colors = ButtonDefaults.buttonColors(containerColor = Color(0xFF91B58A)), shape = RoundedCornerShape(50.dp)) {
                Text("Empezar", fontSize = 50.sp, fontWeight = FontWeight.Bold, color = Color.Black)
            }
        }
    }
}

@Composable
fun AuthChoiceScreen(onGoLogin: () -> Unit, onGoRegister: () -> Unit) {
    BaseScreen(R.drawable.fondofocuspet) {
        Column(modifier = Modifier.fillMaxSize().padding(24.dp), horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.Center) {
            Card(modifier = Modifier.fillMaxWidth(), shape = RoundedCornerShape(28.dp), colors = CardDefaults.cardColors(containerColor = Color(0xFFF5F5F5))) {
                Column(modifier = Modifier.padding(24.dp), horizontalAlignment = Alignment.CenterHorizontally) {
                    Text("Bienvenido a FocusPet", fontSize = 28.sp, fontWeight = FontWeight.Bold, color = Color(0xFF2E5E3E))
                    Spacer(modifier = Modifier.height(10.dp))
                    Text("Inicia sesión o crea tu cuenta.", color = Color.DarkGray, fontSize = 15.sp)
                    Spacer(modifier = Modifier.height(28.dp))
                    Button(onClick = onGoLogin, modifier = Modifier.fillMaxWidth().height(58.dp), colors = ButtonDefaults.buttonColors(containerColor = Color(0xFF2E5E3E)), shape = RoundedCornerShape(18.dp)) { Text("Iniciar Sesión", color = Color.White, fontSize = 18.sp) }
                    Spacer(modifier = Modifier.height(14.dp))
                    Button(onClick = onGoRegister, modifier = Modifier.fillMaxWidth().height(58.dp), colors = ButtonDefaults.buttonColors(containerColor = Color(0xFF91B58A)), shape = RoundedCornerShape(18.dp)) { Text("Crear Cuenta", color = Color.Black, fontSize = 18.sp) }
                }
            }
        }
    }
}

@Composable
fun LoginScreen(authManager: AuthManager, onLoginSuccess: () -> Unit, onGoRegister: () -> Unit, onBack: () -> Unit) {
    val context = LocalContext.current
    var email by remember { mutableStateOf("") }
    var password by remember { mutableStateOf("") }

    BaseScreen(R.drawable.fondofocuspet) {
        Column(modifier = Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(24.dp), horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.Center) {
            Card(modifier = Modifier.fillMaxWidth(), shape = RoundedCornerShape(28.dp), colors = CardDefaults.cardColors(containerColor = Color(0xFFF5F5F5))) {
                Column(modifier = Modifier.padding(24.dp)) {
                    Text("Iniciar Sesión", fontSize = 28.sp, fontWeight = FontWeight.Bold, color = Color(0xFF2E5E3E))
                    Spacer(modifier = Modifier.height(20.dp))
                    OutlinedTextField(value = email, onValueChange = { email = it }, label = { Text("Correo electrónico") }, modifier = Modifier.fillMaxWidth(), singleLine = true, shape = RoundedCornerShape(16.dp), keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Email))
                    Spacer(modifier = Modifier.height(14.dp))
                    OutlinedTextField(value = password, onValueChange = { password = it }, label = { Text("Contraseña") }, modifier = Modifier.fillMaxWidth(), singleLine = true, shape = RoundedCornerShape(16.dp), visualTransformation = PasswordVisualTransformation())
                    Spacer(modifier = Modifier.height(22.dp))
                    Button(
                        onClick = {
                            if (email.isBlank() || password.isBlank()) makeText(context, "Completa campos", Toast.LENGTH_SHORT).show()
                            else if (authManager.login(email.trim(), password.trim())) { makeText(context, "Éxito", Toast.LENGTH_SHORT).show(); onLoginSuccess() }
                            else makeText(context, "Datos incorrectos", Toast.LENGTH_SHORT).show()
                        },
                        modifier = Modifier.fillMaxWidth().height(58.dp), colors = ButtonDefaults.buttonColors(containerColor = Color(0xFF2E5E3E)), shape = RoundedCornerShape(18.dp)
                    ) { Text("Entrar", color = Color.White, fontSize = 18.sp) }
                    Spacer(modifier = Modifier.height(12.dp))
                    Button(onClick = onGoRegister, modifier = Modifier.fillMaxWidth().height(58.dp), colors = ButtonDefaults.buttonColors(containerColor = Color(0xFF91B58A)), shape = RoundedCornerShape(18.dp)) { Text("Registrarme", color = Color.Black, fontSize = 18.sp) }
                    Spacer(modifier = Modifier.height(12.dp))
                    Button(onClick = onBack, modifier = Modifier.fillMaxWidth().height(58.dp), colors = ButtonDefaults.buttonColors(containerColor = Color(0xFFB85C5C)), shape = RoundedCornerShape(18.dp)) { Text("Volver", color = Color.White, fontSize = 18.sp) }
                }
            }
        }
    }
}

@Composable
fun RegisterScreen(authManager: AuthManager, onRegisterSuccess: () -> Unit, onGoLogin: () -> Unit, onBack: () -> Unit) {
    val context = LocalContext.current
    var name by remember { mutableStateOf("") }
    var email by remember { mutableStateOf("") }
    var password by remember { mutableStateOf("") }
    var confirmPassword by remember { mutableStateOf("") }

    BaseScreen(R.drawable.fondofocuspet) {
        Column(modifier = Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(24.dp), horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.Center) {
            Card(modifier = Modifier.fillMaxWidth(), shape = RoundedCornerShape(28.dp), colors = CardDefaults.cardColors(containerColor = Color(0xFFF5F5F5))) {
                Column(modifier = Modifier.padding(24.dp)) {
                    Text("Crear Cuenta", fontSize = 28.sp, fontWeight = FontWeight.Bold, color = Color(0xFF2E5E3E))
                    Spacer(modifier = Modifier.height(20.dp))
                    OutlinedTextField(value = name, onValueChange = { name = it }, label = { Text("Nombre") }, modifier = Modifier.fillMaxWidth(), singleLine = true, shape = RoundedCornerShape(16.dp))
                    Spacer(modifier = Modifier.height(14.dp))
                    OutlinedTextField(value = email, onValueChange = { email = it }, label = { Text("Correo electrónico") }, modifier = Modifier.fillMaxWidth(), singleLine = true, shape = RoundedCornerShape(16.dp), keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Email))
                    Spacer(modifier = Modifier.height(14.dp))
                    OutlinedTextField(value = password, onValueChange = { password = it }, label = { Text("Contraseña") }, modifier = Modifier.fillMaxWidth(), singleLine = true, shape = RoundedCornerShape(16.dp), visualTransformation = PasswordVisualTransformation())
                    Spacer(modifier = Modifier.height(14.dp))
                    OutlinedTextField(value = confirmPassword, onValueChange = { confirmPassword = it }, label = { Text("Confirmar contraseña") }, modifier = Modifier.fillMaxWidth(), singleLine = true, shape = RoundedCornerShape(16.dp), visualTransformation = PasswordVisualTransformation())
                    Spacer(modifier = Modifier.height(22.dp))
                    Button(
                        onClick = {
                            if (name.isBlank() || email.isBlank() || password.isBlank() || confirmPassword.isBlank()) makeText(context, "Completa campos", Toast.LENGTH_SHORT).show()
                            else if (password != confirmPassword) makeText(context, "No coinciden", Toast.LENGTH_SHORT).show()
                            else if (password.length < 4) makeText(context, "Min 4 chars", Toast.LENGTH_SHORT).show()
                            else if (authManager.hasAccount()) makeText(context, "Ya hay cuenta", Toast.LENGTH_LONG).show()
                            else if (authManager.registerUser(name.trim(), email.trim(), password.trim())) { makeText(context, "Creada", Toast.LENGTH_SHORT).show(); onRegisterSuccess() }
                        },
                        modifier = Modifier.fillMaxWidth().height(58.dp), colors = ButtonDefaults.buttonColors(containerColor = Color(0xFF2E5E3E)), shape = RoundedCornerShape(18.dp)
                    ) { Text("Crear Cuenta", color = Color.White, fontSize = 18.sp) }
                    Spacer(modifier = Modifier.height(12.dp))
                    Button(onClick = onGoLogin, modifier = Modifier.fillMaxWidth().height(58.dp), colors = ButtonDefaults.buttonColors(containerColor = Color(0xFF91B58A)), shape = RoundedCornerShape(18.dp)) { Text("Ya tengo cuenta", color = Color.Black, fontSize = 18.sp) }
                    Spacer(modifier = Modifier.height(12.dp))
                    Button(onClick = onBack, modifier = Modifier.fillMaxWidth().height(58.dp), colors = ButtonDefaults.buttonColors(containerColor = Color(0xFFB85C5C)), shape = RoundedCornerShape(18.dp)) { Text("Volver", color = Color.White, fontSize = 18.sp) }
                }
            }
        }
    }
}

//////////////////////////////////////////////////////////////
// PANTALLA DE TUTORIAL
//////////////////////////////////////////////////////////////

data class TutorialStep(val title: String, val desc: String, val icon: ImageVector)

@OptIn(ExperimentalAnimationApi::class)
@Composable
fun TutorialScreen(authManager: AuthManager, onFinishTutorial: () -> Unit) {
    var currentStep by remember { mutableIntStateOf(0) }
    val userName = authManager.getUserName()

    val steps = listOf(
        TutorialStep("¡Hola, $userName!", "Soy tu nueva mascota y tu compañero de concentración. Mi misión es ayudarte a dejar de procrastinar.", Icons.Filled.Star),
        TutorialStep("1. Escudo Antidistracciones", "Selecciona en 'Apps a Bloquear' las redes sociales o juegos que te distraen. Yo vigilaré que no las abras.", Icons.Filled.Lock),
        TutorialStep("2. Temporizador", "Define cuánto tiempo quieres enfocarte. Mientras el tiempo corra, estaré asomándome para motivarte.", Icons.Filled.PlayArrow),
        TutorialStep("3. ¡Gana Monedas!", "Por cada sesión exitosa ganarás monedas. Úsalas en la Tienda para comprarme ropa y personalizarme.", Icons.Filled.Person)
    )

    val infiniteTransition = rememberInfiniteTransition(label = "floating_tutorial")
    val offsetY by infiniteTransition.animateFloat(
        initialValue = -10f, targetValue = 10f,
        animationSpec = infiniteRepeatable(animation = tween(2000, easing = EaseInOutSine), repeatMode = RepeatMode.Reverse),
        label = "offsetY_tutorial"
    )

    BaseScreen(R.drawable.fondofocuspet) {
        Column(modifier = Modifier.fillMaxSize().padding(24.dp), horizontalAlignment = Alignment.CenterHorizontally) {
            Spacer(modifier = Modifier.height(40.dp))
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.End) {
                TextButton(onClick = onFinishTutorial) { Text("Omitir", color = Color.DarkGray, fontWeight = FontWeight.Bold) }
            }
            Spacer(modifier = Modifier.weight(0.5f))

            AnimatedContent(
                targetState = currentStep,
                transitionSpec = {
                    if (targetState > initialState) {
                        slideInHorizontally(initialOffsetX = { width -> width }, animationSpec = tween(500)) + fadeIn() togetherWith slideOutHorizontally(targetOffsetX = { width -> -width }, animationSpec = tween(500)) + fadeOut()
                    } else {
                        slideInHorizontally(initialOffsetX = { width -> -width }, animationSpec = tween(500)) + fadeIn() togetherWith slideOutHorizontally(targetOffsetX = { width -> width }, animationSpec = tween(500)) + fadeOut()
                    }
                },
                label = "TutorialAnimation"
            ) { stepIndex ->
                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                    Card(modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp), shape = RoundedCornerShape(24.dp), colors = CardDefaults.cardColors(containerColor = Color.White), elevation = CardDefaults.cardElevation(8.dp)) {
                        Column(modifier = Modifier.padding(24.dp), horizontalAlignment = Alignment.CenterHorizontally) {
                            Box(modifier = Modifier.size(60.dp).background(Color(0xFFE8F0E6), CircleShape), contentAlignment = Alignment.Center) { Icon(steps[stepIndex].icon, contentDescription = null, tint = Color(0xFF2E5E3E), modifier = Modifier.size(32.dp)) }
                            Spacer(modifier = Modifier.height(16.dp))
                            Text(text = steps[stepIndex].title, fontSize = 22.sp, fontWeight = FontWeight.ExtraBold, color = Color(0xFF2E5E3E), textAlign = TextAlign.Center)
                            Spacer(modifier = Modifier.height(12.dp))
                            Text(text = steps[stepIndex].desc, fontSize = 16.sp, color = Color.DarkGray, textAlign = TextAlign.Center, lineHeight = 24.sp)
                        }
                    }
                    Spacer(modifier = Modifier.height(30.dp))
                    Image(painter = painterResource(R.drawable.pet_base), contentDescription = "Mascota Guía", modifier = Modifier.size(200.dp).offset(y = offsetY.dp))
                }
            }
            Spacer(modifier = Modifier.weight(1f))
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                steps.forEachIndexed { index, _ ->
                    val color = if (index == currentStep) Color(0xFF2E5E3E) else Color(0x662E5E3E)
                    val width = if (index == currentStep) 24.dp else 10.dp
                    Box(modifier = Modifier.height(10.dp).width(width).background(color, CircleShape))
                }
            }
            Spacer(modifier = Modifier.height(30.dp))
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                if (currentStep > 0) {
                    Button(onClick = { currentStep-- }, colors = ButtonDefaults.buttonColors(containerColor = Color(0xFFE8F0E6)), modifier = Modifier.height(55.dp).weight(1f), shape = RoundedCornerShape(16.dp)) { Text("Atrás", color = Color(0xFF2E5E3E), fontWeight = FontWeight.Bold) }
                    Spacer(modifier = Modifier.width(16.dp))
                }
                Button(onClick = { if (currentStep < steps.size - 1) currentStep++ else onFinishTutorial() }, colors = ButtonDefaults.buttonColors(containerColor = Color(0xFF2E5E3E)), modifier = Modifier.height(55.dp).weight(1f), shape = RoundedCornerShape(16.dp)) { Text(text = if (currentStep == steps.size - 1) "¡Comenzar!" else "Siguiente", color = Color.White, fontWeight = FontWeight.Bold, fontSize = 16.sp) }
            }
            Spacer(modifier = Modifier.height(40.dp))
        }
    }
}

//////////////////////////////////////////////////////////////
// 7. HOME REDISEÑADA
//////////////////////////////////////////////////////////////

@Composable
fun HomeScreen(viewModel: MainViewModel, userName: String, profileUri: String, onNavigate: (String) -> Unit) {
    val sessionHistory by viewModel.sessionHistory.collectAsState()
    val tasks by viewModel.tasksList.collectAsState()

    val frases = listOf(
        "Hoy es un buen día para brillar.",
        "El enfoque es tu superpoder.",
        "Paso a paso, meta a meta.",
        "Haz que las cosas sucedan.",
        "Tu mascota confía en ti."
    )
    val fraseDelDia = remember { frases[Calendar.getInstance().get(Calendar.DAY_OF_YEAR) % frases.size] }

    BaseScreen(R.drawable.fondofocuspet) {
        Column(
            modifier = Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(24.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Spacer(modifier = Modifier.height(40.dp))

            // HEADER
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Box(
                    modifier = Modifier.size(56.dp).clip(CircleShape).background(Color(0xFF2E5E3E)).clickable { onNavigate("profile") }.border(2.dp, Color.White, CircleShape),
                    contentAlignment = Alignment.Center
                ) {
                    if (profileUri.isNotEmpty()) {
                        AsyncImage(model = profileUri, contentDescription = "Perfil", contentScale = ContentScale.Crop, modifier = Modifier.fillMaxSize())
                    } else {
                        Icon(Icons.Filled.Person, contentDescription = "Perfil", tint = Color.White, modifier = Modifier.size(32.dp))
                    }
                }

                Spacer(modifier = Modifier.width(16.dp))

                Column {
                    Text(text = "Hola, $userName", color = Color(0xFF2E5E3E), fontSize = 24.sp, fontWeight = FontWeight.ExtraBold)
                    Text(text = fraseDelDia, color = Color.DarkGray, fontSize = 14.sp)
                }
            }

            Spacer(modifier = Modifier.height(24.dp))

            val urgentTask = tasks.firstOrNull { !it.isCompleted && it.priority == 3 }
            if (urgentTask != null) {
                Card(
                    modifier = Modifier.fillMaxWidth().padding(bottom = 20.dp),
                    colors = CardDefaults.cardColors(containerColor = Color(0xFFFFEBEB)),
                    border = BorderStroke(1.dp, Color(0xFFB85C5C)),
                    shape = RoundedCornerShape(16.dp)
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth().padding(16.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Box(modifier = Modifier.size(12.dp).background(Color(0xFFB85C5C), CircleShape))
                        Spacer(modifier = Modifier.width(12.dp))
                        Column(modifier = Modifier.weight(1f)) {
                            Text("TAREA URGENTE", color = Color(0xFFB85C5C), fontSize = 10.sp, fontWeight = FontWeight.Bold)
                            Text(urgentTask.title, color = Color.Black, fontWeight = FontWeight.Bold, fontSize = 16.sp)
                        }
                        IconButton(
                            onClick = { viewModel.toggleTaskCompletion(urgentTask) },
                            modifier = Modifier.background(Color.White, CircleShape).border(1.dp, Color(0xFFB85C5C), CircleShape).size(36.dp)
                        ) {
                            Icon(Icons.Filled.Check, contentDescription = "Hecho", tint = Color(0xFFB85C5C), modifier = Modifier.size(18.dp))
                        }
                    }
                }
            }

            val sesionesHoy = viewModel.getSessionsCompletedToday()
            val minutosHoy = sessionHistory.filter {
                val sessionDate = Calendar.getInstance().apply { timeInMillis = it.timestamp }
                val today = Calendar.getInstance()
                sessionDate.get(Calendar.DAY_OF_YEAR) == today.get(Calendar.DAY_OF_YEAR) && it.completed
            }.sumOf { it.durationSeconds } / 60f
            val metaDiaria = 60f

            Card(
                modifier = Modifier.fillMaxWidth(),
                colors = CardDefaults.cardColors(containerColor = Color.White),
                shape = RoundedCornerShape(24.dp),
                elevation = CardDefaults.cardElevation(4.dp)
            ) {
                Row(
                    modifier = Modifier.padding(20.dp).fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text("Resumen de hoy", fontWeight = FontWeight.Bold, color = Color.DarkGray, fontSize = 14.sp)
                        Spacer(modifier = Modifier.height(4.dp))
                        Text("${minutosHoy.toInt()} mins", fontWeight = FontWeight.ExtraBold, color = Color(0xFF2E5E3E), fontSize = 28.sp)
                        Text("enfocados ($sesionesHoy sesiones)", color = Color.Gray, fontSize = 12.sp)
                    }

                    Box(contentAlignment = Alignment.Center, modifier = Modifier.size(70.dp)) {
                        CircularProgressIndicator(
                            progress = (minutosHoy / metaDiaria).coerceIn(0f, 1f),
                            modifier = Modifier.fillMaxSize(),
                            color = Color(0xFF91B58A),
                            trackColor = Color(0xFFF5F5F5),
                            strokeWidth = 8.dp,
                            strokeCap = StrokeCap.Round
                        )
                        Icon(Icons.Filled.Star, contentDescription = null, tint = Color(0xFFFFD700), modifier = Modifier.size(24.dp))
                    }
                }
            }

            Spacer(modifier = Modifier.height(20.dp))

            if (viewModel.isFocusSessionRunning) {
                Card(
                    modifier = Modifier.fillMaxWidth().padding(bottom = 20.dp),
                    colors = CardDefaults.cardColors(containerColor = Color(0xFFB85C5C)),
                    elevation = CardDefaults.cardElevation(8.dp),
                    shape = RoundedCornerShape(16.dp)
                ) {
                    Row(
                        modifier = Modifier.padding(16.dp).fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Column {
                            Text("Enfoque Activo", color = Color.White, fontWeight = FontWeight.Bold, fontSize = 18.sp)
                            Text("¡No te distraigas!", color = Color(0xFFFFD1D1), fontSize = 14.sp)
                        }
                        Text(
                            text = formatTime(viewModel.remainingTimeSeconds),
                            color = Color.White,
                            fontSize = 24.sp,
                            fontWeight = FontWeight.ExtraBold
                        )
                    }
                }
            }

            Card(
                modifier = Modifier.fillMaxWidth().clickable { onNavigate("quiz_categories") },
                shape = RoundedCornerShape(24.dp),
                elevation = CardDefaults.cardElevation(6.dp)
            ) {
                Box(
                    modifier = Modifier.background(Brush.horizontalGradient(listOf(Color(0xFF2E5E3E), Color(0xFF5A9B6B)))).padding(24.dp).fillMaxWidth(),
                    contentAlignment = Alignment.Center
                ) {
                    Column(horizontalAlignment = Alignment.CenterHorizontally) {
                        Icon(Icons.Filled.Star, contentDescription = null, tint = Color(0xFFFFD700), modifier = Modifier.size(48.dp))
                        Spacer(modifier = Modifier.height(12.dp))
                        Text("Entrena tu Mente", color = Color.White, fontSize = 24.sp, fontWeight = FontWeight.ExtraBold)
                        Spacer(modifier = Modifier.height(4.dp))
                        Text("Desafíos diarios para ganar monedas", color = Color(0xFFD4E6D1), fontSize = 14.sp, textAlign = TextAlign.Center)
                    }
                }
            }

            Spacer(modifier = Modifier.height(24.dp))

            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(16.dp)) {
                DashboardCard(title = "Bloquear Apps", icon = Icons.Filled.Lock, color = Color.White, modifier = Modifier.weight(1f)) { onNavigate("apps") }
                DashboardCard(title = "Temporizador", icon = Icons.Filled.PlayArrow, color = Color.White, modifier = Modifier.weight(1f)) { onNavigate("timer") }
            }
            Spacer(modifier = Modifier.height(16.dp))
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(16.dp)) {
                DashboardCard(title = "Tareas", icon = Icons.Filled.CheckCircle, color = Color(0xFFF3C623), modifier = Modifier.weight(1f)) { onNavigate("tasks") }
                DashboardCard(title = "Asistente", icon = Icons.Filled.Face, color = Color(0xFF91B58A), modifier = Modifier.weight(1f)) { onNavigate("assistant") }
            }
            Spacer(modifier = Modifier.height(16.dp))
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(16.dp)) {
                DashboardCard(title = "Tienda", icon = Icons.Filled.ShoppingCart, color = Color.White, modifier = Modifier.weight(1f)) { onNavigate("pet") }
                DashboardCard(title = "Perfil", icon = Icons.Filled.Person, color = Color(0xFF2E5E3E), textColor = Color.White, modifier = Modifier.weight(1f)) { onNavigate("profile") }
            }

            Spacer(modifier = Modifier.height(40.dp))
        }
    }
}

@Composable
fun DashboardCard(title: String, icon: ImageVector, color: Color, textColor: Color = Color(0xFF2E5E3E), modifier: Modifier, onClick: () -> Unit) {
    Card(
        modifier = modifier.height(110.dp).clickable { onClick() },
        colors = CardDefaults.cardColors(containerColor = color),
        shape = RoundedCornerShape(24.dp),
        elevation = CardDefaults.cardElevation(2.dp)
    ) {
        Column(
            modifier = Modifier.fillMaxSize().padding(16.dp),
            verticalArrangement = Arrangement.Center,
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Box(
                modifier = Modifier.size(40.dp).background(if(color == Color.White) Color(0xFFF5F5F5) else Color(0x33FFFFFF), CircleShape),
                contentAlignment = Alignment.Center
            ) {
                Icon(icon, contentDescription = title, tint = textColor, modifier = Modifier.size(20.dp))
            }
            Spacer(modifier = Modifier.height(8.dp))
            Text(title, color = textColor, fontWeight = FontWeight.Bold, fontSize = 13.sp, textAlign = TextAlign.Center)
        }
    }
}

//////////////////////////////////////////////////////////////
// PANTALLA: PERFIL
//////////////////////////////////////////////////////////////

@Composable
fun ProfileScreen(viewModel: MainViewModel, authManager: AuthManager, onBack: () -> Unit, onLogout: () -> Unit, onDeleteAccount: () -> Unit) {
    val context = LocalContext.current
    var profilePhotoUri by remember { mutableStateOf(authManager.getProfilePhoto()) }
    var showDeleteDialog by remember { mutableStateOf(false) }

    val sessionHistory by viewModel.sessionHistory.collectAsState()

    val imagePickerLauncher = rememberLauncherForActivityResult(contract = ActivityResultContracts.GetContent()) { uri: Uri? ->
        uri?.let {
            try { context.contentResolver.takePersistableUriPermission(it, android.content.Intent.FLAG_GRANT_READ_URI_PERMISSION) } catch (_: Exception) { }
            profilePhotoUri = it.toString()
            authManager.saveProfilePhoto(it.toString())
        }
    }

    BaseScreen(R.drawable.fondofocuspet) {
        Column(modifier = Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(24.dp), horizontalAlignment = Alignment.CenterHorizontally) {
            Spacer(modifier = Modifier.height(70.dp))
            Text("Mi Perfil", fontSize = 30.sp, fontWeight = FontWeight.Bold, color = Color(0xFF2E5E3E), textAlign = TextAlign.Center)
            Spacer(modifier = Modifier.height(25.dp))

            Card(modifier = Modifier.fillMaxWidth(), shape = RoundedCornerShape(28.dp), colors = CardDefaults.cardColors(containerColor = Color(0xFFF5F5F5))) {
                Column(modifier = Modifier.fillMaxWidth().padding(24.dp), horizontalAlignment = Alignment.CenterHorizontally) {
                    if (profilePhotoUri.isNotEmpty()) {
                        AsyncImage(model = profilePhotoUri, contentDescription = null, modifier = Modifier.size(140.dp).clip(CircleShape).border(3.dp, Color(0xFF2E5E3E), CircleShape), contentScale = ContentScale.Crop)
                    } else {
                        Image(painter = painterResource(id = R.drawable.pet_base), contentDescription = null, modifier = Modifier.size(140.dp).clip(CircleShape).border(3.dp, Color(0xFF2E5E3E), CircleShape), contentScale = ContentScale.Crop)
                    }

                    Spacer(modifier = Modifier.height(16.dp))
                    Button(onClick = { imagePickerLauncher.launch("image/*") }, colors = ButtonDefaults.buttonColors(containerColor = Color(0xFF91B58A))) { Text("Elegir foto", color = Color.Black) }
                    Spacer(modifier = Modifier.height(24.dp))
                    Text("Nombre", fontWeight = FontWeight.Bold, fontSize = 16.sp, color = Color.DarkGray, textAlign = TextAlign.Center)
                    Text(authManager.getUserName(), fontSize = 22.sp, fontWeight = FontWeight.Bold, color = Color(0xFF2E5E3E), textAlign = TextAlign.Center)
                    Spacer(modifier = Modifier.height(16.dp))
                    Text("Correo electrónico", fontWeight = FontWeight.Bold, fontSize = 16.sp, color = Color.DarkGray, textAlign = TextAlign.Center)
                    Text(authManager.getUserEmail(), fontSize = 18.sp, color = Color.Black, textAlign = TextAlign.Center)
                }
            }

            Spacer(modifier = Modifier.height(24.dp))

            Card(modifier = Modifier.fillMaxWidth(), shape = RoundedCornerShape(28.dp), colors = CardDefaults.cardColors(containerColor = Color(0xFF2E5E3E))) {
                Column(modifier = Modifier.fillMaxWidth().padding(24.dp), horizontalAlignment = Alignment.CenterHorizontally) {
                    Text("Estadísticas", fontSize = 22.sp, fontWeight = FontWeight.Bold, color = Color.White)
                    Spacer(modifier = Modifier.height(16.dp))

                    val completedSessions = sessionHistory.filter { it.completed }
                    val totalSeconds = completedSessions.sumOf { it.durationSeconds }

                    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceEvenly) {
                        Column(horizontalAlignment = Alignment.CenterHorizontally) {
                            Text("Sesiones", color = Color(0xFF91B58A), fontWeight = FontWeight.Bold)
                            Text("${completedSessions.size}", color = Color.White, fontSize = 24.sp, fontWeight = FontWeight.Bold)
                        }
                        Column(horizontalAlignment = Alignment.CenterHorizontally) {
                            Text("Tiempo Total", color = Color(0xFF91B58A), fontWeight = FontWeight.Bold)
                            Text(formatTime(totalSeconds), color = Color.White, fontSize = 24.sp, fontWeight = FontWeight.Bold)
                        }
                    }

                    Spacer(modifier = Modifier.height(24.dp))

                    if (completedSessions.isNotEmpty()) {
                        Text("Últimas 7 sesiones", color = Color.White, fontSize = 14.sp)
                        Spacer(modifier = Modifier.height(12.dp))
                        val recentSessions = completedSessions.take(7).reversed()
                        val maxDuration = recentSessions.maxOfOrNull { it.durationSeconds }?.toFloat() ?: 1f

                        Row(modifier = Modifier.fillMaxWidth().height(100.dp), horizontalArrangement = Arrangement.SpaceEvenly, verticalAlignment = Alignment.Bottom) {
                            recentSessions.forEach { session ->
                                val heightPercent = (session.durationSeconds / maxDuration).coerceIn(0.1f, 1f)
                                Box(modifier = Modifier.width(30.dp).fillMaxHeight(heightPercent).background(Color(0xFF91B58A), RoundedCornerShape(topStart = 8.dp, topEnd = 8.dp)))
                            }
                        }
                    } else {
                        Text("Aún no hay sesiones completadas.", color = Color.LightGray, fontSize = 14.sp)
                    }
                }
            }

            Spacer(modifier = Modifier.height(30.dp))
            Button(onClick = onLogout, modifier = Modifier.fillMaxWidth().height(58.dp), colors = ButtonDefaults.buttonColors(containerColor = Color(0xFFB85C5C)), shape = RoundedCornerShape(18.dp)) { Text("Cerrar sesión", color = Color.White) }
            Spacer(modifier = Modifier.height(12.dp))
            Button(onClick = { showDeleteDialog = true }, modifier = Modifier.fillMaxWidth().height(58.dp), colors = ButtonDefaults.buttonColors(containerColor = Color(0xFF8A2A2A)), shape = RoundedCornerShape(18.dp)) { Text("Eliminar cuenta", color = Color.White) }
            Spacer(modifier = Modifier.height(12.dp))
            Button(onClick = onBack, modifier = Modifier.fillMaxWidth().height(58.dp), colors = ButtonDefaults.buttonColors(containerColor = Color(0xFF91B58A)), shape = RoundedCornerShape(18.dp)) { Text("Volver", color = Color.Black) }
            Spacer(modifier = Modifier.height(30.dp))
        }

        if (showDeleteDialog) {
            AlertDialog(onDismissRequest = { showDeleteDialog = false }, confirmButton = { TextButton(onClick = { showDeleteDialog = false; onDeleteAccount() }) { Text("Sí, eliminar", color = Color.Red) } }, dismissButton = { TextButton(onClick = { showDeleteDialog = false }) { Text("Cancelar") } }, title = { Text("Eliminar cuenta") }, text = { Text("Esta acción no se puede deshacer.") })
        }
    }
}

//////////////////////////////////////////////////////////////
// PANTALLA: APPS
//////////////////////////////////////////////////////////////

@Composable
fun AppsScreen(viewModel: MainViewModel, onBack: () -> Unit) {
    var searchText by remember { mutableStateOf("") }
    val allApps = remember {
        listOf("TikTok", "Instagram", "Facebook", "YouTube", "X (Twitter)", "WhatsApp", "Telegram", "Snapchat", "Netflix", "Discord", "Pinterest", "Reddit", "Twitch", "Spotify", "Chrome", "Google", "CapCut", "Messenger", "Threads", "Prime Video", "Clash Royale", "Brawl Stars", "Free Fire", "Call of Duty Mobile", "Roblox").sorted()
    }

    val filteredApps = allApps.filter { it.contains(searchText, ignoreCase = true) }
    val progressAnim by animateFloatAsState(targetValue = viewModel.selectedApps.size.toFloat() / allApps.size.toFloat(), animationSpec = tween(1000))

    BaseScreen(R.drawable.fondofocuspet) {
        Box(modifier = Modifier.fillMaxSize()) {
            Column(modifier = Modifier.fillMaxSize().padding(horizontal = 16.dp)) {
                Spacer(modifier = Modifier.height(80.dp))
                Text(text = "Proteger Apps", fontSize = 28.sp, fontWeight = FontWeight.ExtraBold, color = Color(0xFF2E5E3E))
                Spacer(modifier = Modifier.height(8.dp))
                Text(text = "Selecciona qué aplicaciones quieres bloquear.", fontSize = 14.sp, color = Color.DarkGray)
                Spacer(modifier = Modifier.height(20.dp))

                Card(modifier = Modifier.fillMaxWidth(), colors = CardDefaults.cardColors(containerColor = Color.White), shape = RoundedCornerShape(24.dp), elevation = CardDefaults.cardElevation(4.dp)) {
                    Row(modifier = Modifier.padding(20.dp).fillMaxWidth(), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.SpaceBetween) {
                        Column {
                            Text("Nivel de Escudo", color = Color.DarkGray, fontSize = 14.sp, fontWeight = FontWeight.Bold)
                            Text("${viewModel.selectedApps.size} apps", color = Color(0xFF2E5E3E), fontSize = 28.sp, fontWeight = FontWeight.ExtraBold)
                            Text("protegidas de ${allApps.size}", color = Color.Gray, fontSize = 12.sp)
                        }
                        Box(contentAlignment = Alignment.Center, modifier = Modifier.size(70.dp)) {
                            CircularProgressIndicator(progress = progressAnim, modifier = Modifier.fillMaxSize(), color = Color(0xFF2E5E3E), trackColor = Color(0xFFF5F5F5), strokeWidth = 8.dp, strokeCap = StrokeCap.Round)
                            Icon(Icons.Filled.Lock, contentDescription = null, tint = Color(0xFF91B58A), modifier = Modifier.size(24.dp))
                        }
                    }
                }
                Spacer(modifier = Modifier.height(20.dp))
                OutlinedTextField(value = searchText, onValueChange = { searchText = it }, placeholder = { Text("Buscar aplicación...") }, modifier = Modifier.fillMaxWidth(), shape = RoundedCornerShape(16.dp), singleLine = true, colors = OutlinedTextFieldDefaults.colors(focusedBorderColor = Color(0xFF2E5E3E), unfocusedBorderColor = Color.Transparent, focusedContainerColor = Color.White, unfocusedContainerColor = Color(0x99FFFFFF)))
                Spacer(modifier = Modifier.height(16.dp))
                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    Button(onClick = { viewModel.selectedApps.clear(); viewModel.selectedApps.addAll(allApps) }, modifier = Modifier.weight(1f), colors = ButtonDefaults.buttonColors(containerColor = Color(0xFF2E5E3E)), shape = RoundedCornerShape(12.dp)) { Text("Bloquear Todas", color = Color.White, fontWeight = FontWeight.Bold) }
                    Button(onClick = { viewModel.selectedApps.clear() }, modifier = Modifier.weight(1f), colors = ButtonDefaults.buttonColors(containerColor = Color(0xFFE0E0E0)), shape = RoundedCornerShape(12.dp)) { Text("Ninguna", color = Color.DarkGray, fontWeight = FontWeight.Bold) }
                }
                Spacer(modifier = Modifier.height(12.dp))

                LazyColumn(modifier = Modifier.weight(1f).fillMaxWidth(), contentPadding = PaddingValues(bottom = 90.dp)) {
                    items(filteredApps.size) { index ->
                        val appName = filteredApps[index]
                        val isSelected = viewModel.selectedApps.contains(appName)
                        Card(modifier = Modifier.fillMaxWidth().padding(vertical = 6.dp).clickable { if (isSelected) viewModel.selectedApps.remove(appName) else viewModel.selectedApps.add(appName) }, colors = CardDefaults.cardColors(containerColor = if (isSelected) Color(0xFFE8F0E6) else Color.White), shape = RoundedCornerShape(16.dp), border = if(isSelected) BorderStroke(1.dp, Color(0xFF91B58A)) else null) {
                            Row(modifier = Modifier.fillMaxWidth().padding(16.dp), verticalAlignment = Alignment.CenterVertically) {
                                Box(modifier = Modifier.size(45.dp).background(color = if (isSelected) Color(0xFF2E5E3E) else Color(0xFFF5F5F5), shape = CircleShape), contentAlignment = Alignment.Center) { Text(text = appName.take(1).uppercase(), color = if (isSelected) Color.White else Color.DarkGray, fontWeight = FontWeight.Bold, fontSize = 20.sp) }
                                Spacer(modifier = Modifier.width(16.dp))
                                Column(modifier = Modifier.weight(1f)) { Text(appName, fontSize = 16.sp, fontWeight = FontWeight.Bold, color = if(isSelected) Color(0xFF2E5E3E) else Color.Black) }
                                Icon(imageVector = if (isSelected) Icons.Filled.CheckCircle else Icons.Outlined.RadioButtonUnchecked, contentDescription = null, tint = if (isSelected) Color(0xFF2E5E3E) else Color.LightGray, modifier = Modifier.size(28.dp))
                            }
                        }
                    }
                }
            }
            Button(onClick = onBack, modifier = Modifier.align(Alignment.BottomCenter).fillMaxWidth().padding(16.dp).height(65.dp), colors = ButtonDefaults.buttonColors(containerColor = Color(0xFF2E5E3E)), shape = RoundedCornerShape(18.dp)) { Text("Guardar Cambios", fontSize = 18.sp, fontWeight = FontWeight.Bold, color = Color.White) }
        }
    }
}

//////////////////////////////////////////////////////////////
// PANTALLA: TEMPORIZADOR
//////////////////////////////////////////////////////////////

@Composable
fun TimerScreen(viewModel: MainViewModel, onBack: () -> Unit) {
    var petVisiblePreview by remember { mutableStateOf(false) }

    @Composable
    fun ModernTimerSwitch(title: String, subtitle: String, checked: Boolean, onCheckedChange: (Boolean) -> Unit) {
        Card(colors = CardDefaults.cardColors(containerColor = Color.White), shape = RoundedCornerShape(16.dp), modifier = Modifier.fillMaxWidth().padding(vertical = 6.dp)) {
            Row(modifier = Modifier.fillMaxWidth().padding(16.dp), verticalAlignment = Alignment.CenterVertically) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(title, fontWeight = FontWeight.Bold, color = Color.Black)
                    Text(subtitle, fontSize = 12.sp, color = Color.Gray)
                }
                Switch(checked = checked, onCheckedChange = onCheckedChange, colors = SwitchDefaults.colors(checkedThumbColor = Color.White, checkedTrackColor = Color(0xFF2E5E3E)))
            }
        }
    }

    BaseScreen(R.drawable.fondofocuspet) {
        Column(modifier = Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(horizontal = 16.dp)) {
            Spacer(modifier = Modifier.height(80.dp))
            Text("Temporizador", fontSize = 28.sp, fontWeight = FontWeight.ExtraBold, color = Color(0xFF2E5E3E))
            Spacer(modifier = Modifier.height(8.dp))
            Text("Establece tu meta de concentración.", fontSize = 14.sp, color = Color.DarkGray)
            Spacer(modifier = Modifier.height(24.dp))

            Card(modifier = Modifier.fillMaxWidth(), colors = CardDefaults.cardColors(containerColor = if (viewModel.isFocusSessionRunning) Color(0xFF2E5E3E) else Color.White), shape = RoundedCornerShape(24.dp), elevation = CardDefaults.cardElevation(8.dp)) {
                Column(modifier = Modifier.padding(24.dp).fillMaxWidth(), horizontalAlignment = Alignment.CenterHorizontally) {
                    if (viewModel.isFocusSessionRunning) {
                        Text("ENFOQUE ACTIVO", color = Color(0xFF91B58A), fontWeight = FontWeight.Bold, fontSize = 14.sp)
                        Spacer(modifier = Modifier.height(16.dp))
                        Text(formatTime(viewModel.remainingTimeSeconds), fontSize = 56.sp, fontWeight = FontWeight.ExtraBold, color = Color.White)
                    } else {
                        Text("TIEMPO A ENFOCAR", color = Color.Gray, fontWeight = FontWeight.Bold, fontSize = 14.sp)
                        Spacer(modifier = Modifier.height(16.dp))
                        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.Center, verticalAlignment = Alignment.CenterVertically) {
                            OutlinedTextField(value = viewModel.focusHours, onValueChange = { viewModel.focusHours = it.filter { c -> c.isDigit() }.take(2) }, modifier = Modifier.width(80.dp), textStyle = TextStyle(fontSize = 32.sp, fontWeight = FontWeight.Bold, textAlign = TextAlign.Center), colors = OutlinedTextFieldDefaults.colors(unfocusedBorderColor = Color.Transparent, focusedBorderColor = Color.Transparent, unfocusedContainerColor = Color(0xFFF5F5F5), focusedContainerColor = Color(0xFFE8F0E6)), shape = RoundedCornerShape(16.dp), keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number))
                            Text(" : ", fontSize = 32.sp, fontWeight = FontWeight.Bold, color = Color.Gray, modifier = Modifier.padding(horizontal = 8.dp))
                            OutlinedTextField(value = viewModel.focusMinutes, onValueChange = { viewModel.focusMinutes = it.filter { c -> c.isDigit() }.take(2) }, modifier = Modifier.width(80.dp), textStyle = TextStyle(fontSize = 32.sp, fontWeight = FontWeight.Bold, textAlign = TextAlign.Center), colors = OutlinedTextFieldDefaults.colors(unfocusedBorderColor = Color.Transparent, focusedBorderColor = Color.Transparent, unfocusedContainerColor = Color(0xFFF5F5F5), focusedContainerColor = Color(0xFFE8F0E6)), shape = RoundedCornerShape(16.dp), keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number))
                        }
                        Spacer(modifier = Modifier.height(8.dp))
                        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.Center) {
                            Text("Horas", color = Color.Gray, fontSize = 12.sp, modifier = Modifier.width(80.dp), textAlign = TextAlign.Center)
                            Spacer(modifier = Modifier.width(32.dp))
                            Text("Minutos", color = Color.Gray, fontSize = 12.sp, modifier = Modifier.width(80.dp), textAlign = TextAlign.Center)
                        }
                    }

                    Spacer(modifier = Modifier.height(20.dp))
                    val configuredTime = getConfiguredFocusTimeInSeconds(viewModel)
                    val context = LocalContext.current
                    if (!viewModel.isFocusSessionRunning) {
                        Button(onClick = { if (configuredTime > 0 && viewModel.selectedApps.isNotEmpty()) { viewModel.startTimer(configuredTime) } else if (viewModel.selectedApps.isEmpty()) Toast.makeText(context, "Selecciona al menos 1 app", Toast.LENGTH_SHORT).show() }, modifier = Modifier.fillMaxWidth().height(55.dp), colors = ButtonDefaults.buttonColors(containerColor = Color(0xFF2E5E3E)), shape = RoundedCornerShape(16.dp)) { Text("Iniciar Enfoque", fontSize = 16.sp, fontWeight = FontWeight.Bold, color = Color.White) }
                    } else {
                        Button(onClick = { viewModel.stopTimer() }, modifier = Modifier.fillMaxWidth().height(55.dp), colors = ButtonDefaults.buttonColors(containerColor = Color(0xFFB85C5C)), shape = RoundedCornerShape(16.dp)) { Text("Detener Enfoque", fontSize = 16.sp, fontWeight = FontWeight.Bold, color = Color.White) }
                    }
                }
            }

            Spacer(modifier = Modifier.height(24.dp))
            Text("Reglas de la sesión", fontSize = 18.sp, fontWeight = FontWeight.Bold, color = Color(0xFF2E5E3E))
            Spacer(modifier = Modifier.height(8.dp))

            ModernTimerSwitch("Popup de mascota", "Muestra la mascota al intentar abrir una app bloqueada.", viewModel.popupEnabled) { viewModel.popupEnabled = it }
            ModernTimerSwitch("Contador visible", "Muestra el tiempo restante en la alerta.", viewModel.visibleCountdown) { viewModel.visibleCountdown = it }
            ModernTimerSwitch("Vibración", "Alerta vibratoria al terminar.", viewModel.vibrationEnabled) { viewModel.vibrationEnabled = it }
            ModernTimerSwitch("Recompensa", "Otorga +100 monedas al finalizar la sesión.", viewModel.rewardEnabled) { viewModel.rewardEnabled = it }

            Spacer(modifier = Modifier.height(24.dp))

            if (viewModel.previewEnabled) {
                Card(modifier = Modifier.fillMaxWidth(), colors = CardDefaults.cardColors(containerColor = Color(0xFFBFD8B8)), shape = RoundedCornerShape(20.dp)) {
                    Column(modifier = Modifier.padding(16.dp)) {
                        Text("Previsualización (Simulada)", fontSize = 18.sp, fontWeight = FontWeight.Bold)
                        Spacer(modifier = Modifier.height(12.dp))
                        Box(modifier = Modifier.fillMaxWidth().height(250.dp).background(Color(0xFF7EA172), RoundedCornerShape(20.dp)).padding(12.dp)) {
                            if (!petVisiblePreview) {
                                Image(painter = painterResource(R.drawable.pet_hidden), contentDescription = null, modifier = Modifier.size(100.dp).align(Alignment.BottomEnd).clickable { petVisiblePreview = true })
                            } else {
                                Column(modifier = Modifier.align(Alignment.BottomEnd).clickable { petVisiblePreview = false }, horizontalAlignment = Alignment.CenterHorizontally) {
                                    Image(painter = painterResource(R.drawable.pet_popup), contentDescription = null, modifier = Modifier.size(100.dp))
                                    Spacer(modifier = Modifier.height(8.dp))
                                    Card(colors = CardDefaults.cardColors(containerColor = Color.White), shape = RoundedCornerShape(16.dp)) {
                                        Column(modifier = Modifier.padding(14.dp), horizontalAlignment = Alignment.CenterHorizontally) {
                                            Text("¡Vuelve al enfoque!", fontWeight = FontWeight.Bold, color = Color.Black)
                                            if (viewModel.visibleCountdown) {
                                                Spacer(modifier = Modifier.height(6.dp))
                                                Text(text = formatTime(if (viewModel.isFocusSessionRunning) viewModel.remainingTimeSeconds else getConfiguredFocusTimeInSeconds(viewModel)), fontSize = 20.sp, fontWeight = FontWeight.Bold, color = Color(0xFF2E5E3E))
                                            }
                                            Spacer(modifier = Modifier.height(6.dp))
                                            Text("Toca para esconder", fontSize = 12.sp, color = Color.DarkGray)
                                        }
                                    }
                                }
                            }
                        }
                    }
                }
                Spacer(modifier = Modifier.height(18.dp))
            }
            Button(onClick = onBack, modifier = Modifier.fillMaxWidth().height(58.dp), colors = ButtonDefaults.buttonColors(containerColor = Color(0xFF91B58A)), shape = RoundedCornerShape(18.dp)) { Text("Volver", fontSize = 20.sp, fontWeight = FontWeight.Bold, color = Color.Black) }
            Spacer(modifier = Modifier.height(30.dp))
        }
    }
}

//////////////////////////////////////////////////////////////
// PANTALLA: TIENDA / MASCOTA
//////////////////////////////////////////////////////////////

@Composable
fun PetScreen(viewModel: MainViewModel, onBack: () -> Unit) {
    val coins by viewModel.coins.collectAsState()
    val currentPetImage by viewModel.currentPetImage.collectAsState()
    val items by viewModel.petItems.collectAsState()
    val petName by viewModel.petName.collectAsState()

    var showNameDialog by remember { mutableStateOf(false) }
    var tempName by remember { mutableStateOf("") }

    val infiniteTransition = rememberInfiniteTransition(label = "floating")
    val offsetY by infiniteTransition.animateFloat(
        initialValue = -5f, targetValue = 5f,
        animationSpec = infiniteRepeatable(animation = tween(1500, easing = EaseInOutSine), repeatMode = RepeatMode.Reverse),
        label = "offsetY"
    )

    BaseScreen(R.drawable.fondofocuspet) {
        Column(modifier = Modifier.fillMaxSize().padding(16.dp), horizontalAlignment = Alignment.CenterHorizontally) {
            Spacer(modifier = Modifier.height(80.dp))
            Row(modifier = Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.Center) {
                Text(text = petName, fontSize = 32.sp, fontWeight = FontWeight.ExtraBold, color = Color(0xFF2E5E3E))
                Spacer(modifier = Modifier.width(8.dp))
                IconButton(onClick = { tempName = petName; showNameDialog = true }) { Icon(Icons.Filled.Edit, contentDescription = "Editar nombre", tint = Color.Gray) }
            }
            Spacer(modifier = Modifier.height(8.dp))

            Card(modifier = Modifier.fillMaxWidth().height(280.dp), shape = RoundedCornerShape(32.dp), colors = CardDefaults.cardColors(containerColor = Color.Transparent), border = BorderStroke(2.dp, Color(0xFF91B58A))) {
                Box(modifier = Modifier.fillMaxSize().background(Brush.radialGradient(listOf(Color(0x99FFFFFF), Color(0x33FFFFFF)))), contentAlignment = Alignment.Center) {
                    Image(painter = painterResource(currentPetImage), contentDescription = "Tu Mascota", modifier = Modifier.size(240.dp).offset(y = offsetY.dp), contentScale = ContentScale.Fit)
                }
            }

            Spacer(modifier = Modifier.height(24.dp))
            Text("Boutique de Mascotas", fontSize = 20.sp, fontWeight = FontWeight.Bold, color = Color(0xFF2E5E3E), modifier = Modifier.align(Alignment.Start).padding(start = 8.dp))
            Spacer(modifier = Modifier.height(12.dp))

            LazyVerticalGrid(columns = GridCells.Fixed(3), modifier = Modifier.weight(1f).fillMaxWidth(), contentPadding = PaddingValues(bottom = 20.dp), horizontalArrangement = Arrangement.spacedBy(16.dp), verticalArrangement = Arrangement.spacedBy(16.dp)) {
                items(items.size) { index ->
                    val item = items[index]
                    val isSelected = viewModel.selectedItem == item || (item.id == 1 && viewModel.selectedItem == null)
                    Card(
                        modifier = Modifier.aspectRatio(0.80f).clickable {
                            if (item.unlocked) {
                                if (isSelected && item.id != 1) { viewModel.selectedItem = null; viewModel.equipItem(null) } else { viewModel.selectedItem = item; viewModel.equipItem(item) }
                            } else if (coins >= item.price) { viewModel.buyItem(item) }
                        },
                        shape = RoundedCornerShape(20.dp), colors = CardDefaults.cardColors(containerColor = if (isSelected) Color(0xFFD4E6D1) else if (item.unlocked) Color.White else Color(0xFFF5F5F5)), elevation = CardDefaults.cardElevation(if (isSelected) 8.dp else 4.dp), border = if (isSelected) BorderStroke(2.dp, Color(0xFF2E5E3E)) else null
                    ) {
                        Column(modifier = Modifier.fillMaxSize().padding(10.dp), horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.SpaceBetween) {
                            Box(modifier = Modifier.fillMaxWidth(), contentAlignment = Alignment.TopEnd) {
                                if (!item.unlocked) { Icon(Icons.Filled.Lock, contentDescription = "Bloqueado", modifier = Modifier.size(16.dp), tint = Color.Gray) }
                                else if (isSelected) { Box(modifier = Modifier.size(22.dp).background(Color(0xFF2E5E3E), CircleShape), contentAlignment = Alignment.Center) { Text("✓", fontSize = 12.sp, color = Color.White, fontWeight = FontWeight.Bold) } }
                            }
                            Image(painter = painterResource(item.imageRes), contentDescription = null, modifier = Modifier.size(60.dp).weight(1f))
                            if (!item.unlocked) {
                                Card(colors = CardDefaults.cardColors(Color(0xFFB85C5C)), shape = RoundedCornerShape(12.dp)) { Text("💰 ${item.price}", fontSize = 13.sp, fontWeight = FontWeight.Bold, color = Color.White, modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)) }
                            } else if (isSelected && item.id != 1) { Text("Quitar", fontSize = 13.sp, color = Color(0xFFB85C5C), fontWeight = FontWeight.Bold) }
                            else { Text(if(item.id == 1) "Original" else "Adquirido", fontSize = 12.sp, color = Color.DarkGray, fontWeight = FontWeight.Bold) }
                        }
                    }
                }
            }
            Button(onClick = onBack, modifier = Modifier.fillMaxWidth().height(58.dp), colors = ButtonDefaults.buttonColors(containerColor = Color(0xFF91B58A)), shape = RoundedCornerShape(18.dp)) { Text("Volver", fontSize = 18.sp, fontWeight = FontWeight.Bold, color = Color.Black) }
            Spacer(modifier = Modifier.height(20.dp))
        }

        if (showNameDialog) {
            AlertDialog(onDismissRequest = { showNameDialog = false }, title = { Text("Nombrar Mascota") }, text = { OutlinedTextField(value = tempName, onValueChange = { if(it.length <= 15) tempName = it }, singleLine = true, placeholder = { Text("Escribe un nombre...") }, shape = RoundedCornerShape(12.dp)) }, confirmButton = { Button(onClick = { viewModel.updatePetName(tempName); showNameDialog = false }, colors = ButtonDefaults.buttonColors(containerColor = Color(0xFF2E5E3E))) { Text("Guardar", color = Color.White) } }, dismissButton = { TextButton(onClick = { showNameDialog = false }) { Text("Cancelar", color = Color.Gray) } }, containerColor = Color(0xFFF5F5F5))
        }
    }
}

//////////////////////////////////////////////////////////////
// PANTALLA: GESTOR DE TAREAS
//////////////////////////////////////////////////////////////

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun TasksScreen(viewModel: MainViewModel, onBack: () -> Unit) {
    val tasks by viewModel.tasksList.collectAsState()
    var newTaskTitle by remember { mutableStateOf("") }
    var selectedPriority by remember { mutableIntStateOf(2) }

    BaseScreen(R.drawable.fondofocuspet) {
        Column(modifier = Modifier.fillMaxSize().padding(16.dp)) {
            Spacer(modifier = Modifier.height(80.dp))

            Text("Gestor de Tareas", fontSize = 28.sp, fontWeight = FontWeight.ExtraBold, color = Color(0xFF2E5E3E))
            Spacer(modifier = Modifier.height(8.dp))
            Text("Añade prioridades altas para que tu mascota te lo recuerde.", fontSize = 14.sp, color = Color.DarkGray)
            Spacer(modifier = Modifier.height(20.dp))

            Card(
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(20.dp),
                colors = CardDefaults.cardColors(containerColor = Color.White),
                elevation = CardDefaults.cardElevation(4.dp)
            ) {
                Column(modifier = Modifier.padding(16.dp)) {
                    OutlinedTextField(
                        value = newTaskTitle,
                        onValueChange = { newTaskTitle = it },
                        placeholder = { Text("Ej: Terminar ensayo de historia...") },
                        modifier = Modifier.fillMaxWidth(),
                        shape = RoundedCornerShape(12.dp),
                        colors = OutlinedTextFieldDefaults.colors(
                            focusedBorderColor = Color(0xFF2E5E3E), unfocusedBorderColor = Color.LightGray
                        )
                    )
                    Spacer(modifier = Modifier.height(12.dp))
                    Text("Prioridad:", fontWeight = FontWeight.Bold, color = Color.DarkGray, fontSize = 14.sp)
                    Spacer(modifier = Modifier.height(8.dp))
                    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceEvenly) {
                        PriorityButton("Baja", Color(0xFF91B58A), selectedPriority == 1) { selectedPriority = 1 }
                        PriorityButton("Media", Color(0xFFF3C623), selectedPriority == 2) { selectedPriority = 2 }
                        PriorityButton("Alta", Color(0xFFB85C5C), selectedPriority == 3) { selectedPriority = 3 }
                    }
                    Spacer(modifier = Modifier.height(16.dp))
                    Button(
                        onClick = {
                            viewModel.addTask(newTaskTitle, selectedPriority)
                            newTaskTitle = ""
                        },
                        modifier = Modifier.fillMaxWidth().height(50.dp),
                        colors = ButtonDefaults.buttonColors(containerColor = Color(0xFF2E5E3E)),
                        shape = RoundedCornerShape(12.dp)
                    ) {
                        Text("Añadir Tarea", fontWeight = FontWeight.Bold, color = Color.White)
                    }
                }
            }

            Spacer(modifier = Modifier.height(20.dp))

            LazyColumn(modifier = Modifier.weight(1f)) {
                items(tasks) { task ->
                    val priorityColor = when(task.priority) {
                        1 -> Color(0xFF91B58A)
                        2 -> Color(0xFFF3C623)
                        else -> Color(0xFFB85C5C)
                    }

                    Card(
                        modifier = Modifier.fillMaxWidth().padding(vertical = 6.dp),
                        colors = CardDefaults.cardColors(containerColor = if (task.isCompleted) Color(0xFFE8F0E6) else Color.White),
                        shape = RoundedCornerShape(16.dp)
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth().padding(16.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Box(modifier = Modifier.width(6.dp).height(40.dp).clip(RoundedCornerShape(3.dp)).background(priorityColor))
                            Spacer(modifier = Modifier.width(12.dp))

                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = task.title,
                                    fontWeight = FontWeight.Bold,
                                    color = if(task.isCompleted) Color.Gray else Color.Black,
                                    textDecoration = if(task.isCompleted) androidx.compose.ui.text.style.TextDecoration.LineThrough else null
                                )
                                Text(text = if(task.isCompleted) "Completada" else "Pendiente", fontSize = 12.sp, color = Color.Gray)
                            }

                            Checkbox(
                                checked = task.isCompleted,
                                onCheckedChange = { viewModel.toggleTaskCompletion(task) },
                                colors = CheckboxDefaults.colors(checkedColor = Color(0xFF2E5E3E))
                            )
                            IconButton(onClick = { viewModel.deleteTask(task) }) {
                                Icon(Icons.Filled.Delete, contentDescription = "Borrar", tint = Color.LightGray)
                            }
                        }
                    }
                }
            }

            Button(onClick = onBack, modifier = Modifier.fillMaxWidth().height(58.dp).padding(vertical = 4.dp), colors = ButtonDefaults.buttonColors(containerColor = Color(0xFF91B58A)), shape = RoundedCornerShape(18.dp)) {
                Text("Volver", fontSize = 18.sp, fontWeight = FontWeight.Bold, color = Color.Black)
            }
        }
    }
}

@Composable
fun PriorityButton(text: String, color: Color, isSelected: Boolean, onClick: () -> Unit) {
    Button(
        onClick = onClick,
        colors = ButtonDefaults.buttonColors(containerColor = if (isSelected) color else Color(0xFFF5F5F5)),
        shape = RoundedCornerShape(12.dp),
        border = if(!isSelected) BorderStroke(1.dp, color) else null
    ) {
        Text(text, color = if(isSelected) Color.White else color, fontWeight = FontWeight.Bold)
    }
}

//////////////////////////////////////////////////////////////
// PANTALLA: ASISTENTE VIRTUAL
//////////////////////////////////////////////////////////////

@Composable
fun AssistantScreen(viewModel: MainViewModel, onBack: () -> Unit) {
    val petName by viewModel.petName.collectAsState()
    val petImage by viewModel.currentPetImage.collectAsState()
    val tasksList by viewModel.tasksList.collectAsState()

    var messages by remember { mutableStateOf(listOf(Pair("Pet", "¡Hola! Soy $petName. ¿En qué te puedo ayudar hoy?"))) }
    var isTyping by remember { mutableStateOf(false) }
    var currentMenu by remember { mutableStateOf("main") }

    val productivityTips = listOf(
        "Técnica Pomodoro: Trabaja 25 min y descansa 5 min. ¡Es magia pura!",
        "La regla de los 2 minutos: Si una tarea toma menos de 2 minutos, ¡hazla ya mismo!",
        "Divide y vencerás: Un proyecto grande asusta, pero 10 tareas pequeñas son fáciles de hacer.",
        "Aleja tu celular: El simple hecho de no verlo reduce tu necesidad de revisarlo.",
        "Bebe agua: Un cerebro hidratado se concentra mucho mejor."
    )

    fun sendBotMessage(msg: String, nextMenu: String = "none") {
        isTyping = true
        android.os.Handler(android.os.Looper.getMainLooper()).postDelayed({
            messages = messages + Pair("Pet", msg)
            isTyping = false
            currentMenu = nextMenu
        }, 1200)
    }

    fun handleUserChoice(choice: String, menuType: String) {
        messages = messages + Pair("User", choice)
        currentMenu = "hidden"

        when (menuType) {
            "feelings" -> {
                when (choice) {
                    "Abrumado" -> sendBotMessage("Respira hondo. Si la montaña es muy alta, divídela en piedras pequeñas. Pon un timer de 15 minutos en el panel principal y arranca.", "main")
                    "Distraído" -> sendBotMessage("¡Es normal! Activa el Escudo Antidistracciones en el menú principal y pon el teléfono lejos de tu mano. Yo vigilaré tus apps.", "main")
                    "Sin Motivación" -> sendBotMessage("La motivación se crea actuando. Oblígate a trabajar solo 5 minutos. La inercia te ayudará a seguir. ¡Tú puedes!", "main")
                }
            }
            "main" -> {
                when (choice) {
                    "¿Qué debo hacer hoy?" -> {
                        val pendingTasks = tasksList.filter { !it.isCompleted }
                        if (pendingTasks.isEmpty()) {
                            sendBotMessage("¡No tienes tareas pendientes en tu lista! Puedes descansar tranquilo o añadir nuevas metas.", "main")
                        } else {
                            val highPriority = pendingTasks.filter { it.priority == 3 }.size
                            var response = "Tienes ${pendingTasks.size} tareas pendientes."
                            if (highPriority > 0) response += "\n⚠️ ¡Ojo! $highPriority de ellas son de prioridad ALTA. Te sugiero empezar por ahí."
                            sendBotMessage(response, "main")
                        }
                    }
                    "Dame un consejo" -> {
                        val randomTip = productivityTips.random()
                        sendBotMessage("Aquí tienes un buen tip:\n\n$randomTip", "main")
                    }
                    "Quiero desahogarme" -> {
                        sendBotMessage("Claro, te escucho. ¿Qué es lo que más te está costando trabajo ahora mismo?", "feelings")
                    }
                }
            }
        }
    }

    BaseScreen(R.drawable.fondofocuspet) {
        Column(modifier = Modifier.fillMaxSize()) {
            Row(
                modifier = Modifier.fillMaxWidth().background(Color(0xFF2E5E3E)).padding(top = 50.dp, bottom = 16.dp, start = 16.dp, end = 16.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                IconButton(onClick = onBack) { Icon(Icons.Filled.ArrowBack, contentDescription = "Volver", tint = Color.White) }
                Image(painter = painterResource(petImage), contentDescription = null, modifier = Modifier.size(44.dp).clip(CircleShape).background(Color.White))
                Spacer(modifier = Modifier.width(12.dp))
                Column {
                    Text("Asistente $petName", color = Color.White, fontWeight = FontWeight.Bold, fontSize = 18.sp)
                    Text(if (isTyping) "Escribiendo..." else "En línea", color = Color(0xFF91B58A), fontSize = 12.sp)
                }
            }

            LazyColumn(
                modifier = Modifier.weight(1f).padding(horizontal = 16.dp),
                contentPadding = PaddingValues(vertical = 16.dp)
            ) {
                items(messages) { msg ->
                    val isPet = msg.first == "Pet"
                    Row(
                        modifier = Modifier.fillMaxWidth().padding(vertical = 4.dp),
                        horizontalArrangement = if(isPet) Arrangement.Start else Arrangement.End
                    ) {
                        Card(
                            colors = CardDefaults.cardColors(containerColor = if(isPet) Color.White else Color(0xFFD4E6D1)),
                            shape = RoundedCornerShape(
                                topStart = 16.dp, topEnd = 16.dp,
                                bottomStart = if (isPet) 4.dp else 16.dp,
                                bottomEnd = if (isPet) 16.dp else 4.dp
                            ),
                            modifier = Modifier.widthIn(max = 280.dp),
                            elevation = CardDefaults.cardElevation(2.dp)
                        ) {
                            Text(msg.second, modifier = Modifier.padding(14.dp), color = Color.Black, fontSize = 15.sp)
                        }
                    }
                }
            }

            AnimatedVisibility(
                visible = !isTyping && currentMenu != "hidden",
                enter = slideInVertically(initialOffsetY = { it }) + fadeIn(),
                exit = slideOutVertically(targetOffsetY = { it }) + fadeOut()
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .background(Color.White, RoundedCornerShape(topStart = 24.dp, topEnd = 24.dp))
                        .padding(20.dp)
                ) {
                    Text("Selecciona una opción:", fontWeight = FontWeight.Bold, color = Color.Gray, fontSize = 12.sp)
                    Spacer(modifier = Modifier.height(12.dp))

                    if (currentMenu == "main") {
                        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                            ChatOptionButton("¿Qué debo hacer hoy?") { handleUserChoice("¿Qué debo hacer hoy?", "main") }
                            ChatOptionButton("Dame un consejo") { handleUserChoice("Dame un consejo", "main") }
                            ChatOptionButton("Quiero desahogarme") { handleUserChoice("Quiero desahogarme", "main") }
                        }
                    } else if (currentMenu == "feelings") {
                        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                            ChatOptionButton("Estoy abrumado") { handleUserChoice("Abrumado", "feelings") }
                            ChatOptionButton("Me distraigo mucho") { handleUserChoice("Distraído", "feelings") }
                            ChatOptionButton("No tengo motivación") { handleUserChoice("Sin Motivación", "feelings") }
                        }
                    }
                }
            }
        }
    }
}

@Composable
fun ChatOptionButton(text: String, onClick: () -> Unit) {
    Button(
        onClick = onClick,
        modifier = Modifier.fillMaxWidth().height(48.dp),
        colors = ButtonDefaults.buttonColors(containerColor = Color(0xFFF5F5F5)),
        shape = RoundedCornerShape(12.dp),
        contentPadding = PaddingValues(horizontal = 16.dp)
    ) {
        Text(text, color = Color(0xFF2E5E3E), fontWeight = FontWeight.Bold, modifier = Modifier.fillMaxWidth(), textAlign = TextAlign.Start)
    }
}

//////////////////////////////////////////////////////////////
// SISTEMA DE QUIZZES
//////////////////////////////////////////////////////////////

@Composable
fun QuizCategoriesScreen(viewModel: MainViewModel, onNavigate: (String) -> Unit, onBack: () -> Unit) {
    val quizProgress by viewModel.quizProgress.collectAsState()

    BaseScreen(R.drawable.fondofocuspet) {
        Column(modifier = Modifier.fillMaxSize().padding(16.dp)) {
            Spacer(modifier = Modifier.height(80.dp))

            Text("Entrena tu Mente", fontSize = 28.sp, fontWeight = FontWeight.ExtraBold, color = Color(0xFF2E5E3E))
            Spacer(modifier = Modifier.height(8.dp))
            Text("Elige una categoría para ponerte a prueba.", fontSize = 14.sp, color = Color.DarkGray)
            Spacer(modifier = Modifier.height(24.dp))

            LazyVerticalGrid(
                columns = GridCells.Fixed(2),
                modifier = Modifier.weight(1f),
                horizontalArrangement = Arrangement.spacedBy(16.dp),
                verticalArrangement = Arrangement.spacedBy(16.dp)
            ) {
                item { CategoryCard("Matemáticas", "🧮", Color(0xFFB85C5C), viewModel.getCategoryProgress("math")) { onNavigate("quiz_levels/math") } }
                item { CategoryCard("Inglés", "🇬🇧", Color(0xFF5A9B6B), viewModel.getCategoryProgress("english")) { onNavigate("quiz_levels/english") } }
                item { CategoryCard("Cultura General", "🌍", Color(0xFFF3C623), viewModel.getCategoryProgress("culture")) { onNavigate("quiz_levels/culture") } }
                item { CategoryCard("Mixto", "🎲", Color(0xFF2E5E3E), viewModel.getCategoryProgress("mixed")) { onNavigate("quiz_levels/mixed") } }
            }

            Button(onClick = onBack, modifier = Modifier.fillMaxWidth().height(58.dp).padding(vertical = 4.dp), colors = ButtonDefaults.buttonColors(containerColor = Color(0xFF91B58A)), shape = RoundedCornerShape(18.dp)) {
                Text("Volver al Inicio", fontSize = 18.sp, fontWeight = FontWeight.Bold, color = Color.Black)
            }
        }
    }
}

@Composable
fun CategoryCard(title: String, emoji: String, bgColor: Color, progress: Float, onClick: () -> Unit) {
    val progressAnim by animateFloatAsState(targetValue = progress, animationSpec = tween(1000))
    Card(
        modifier = Modifier.aspectRatio(1f).clickable { onClick() },
        shape = RoundedCornerShape(24.dp),
        colors = CardDefaults.cardColors(containerColor = bgColor),
        elevation = CardDefaults.cardElevation(4.dp)
    ) {
        Column(
            modifier = Modifier.fillMaxSize().padding(16.dp),
            verticalArrangement = Arrangement.Center,
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Box(contentAlignment = Alignment.Center, modifier = Modifier.size(60.dp)) {
                CircularProgressIndicator(
                    progress = progressAnim,
                    modifier = Modifier.fillMaxSize(),
                    color = Color.White,
                    trackColor = Color(0x33FFFFFF),
                    strokeWidth = 6.dp,
                    strokeCap = StrokeCap.Round
                )
                Text(emoji, fontSize = 28.sp)
            }
            Spacer(modifier = Modifier.height(12.dp))
            Text(title, color = Color.White, fontWeight = FontWeight.Bold, fontSize = 16.sp, textAlign = TextAlign.Center)
        }
    }
}

@Composable
fun QuizLevelsScreen(viewModel: MainViewModel, category: String, onNavigate: (String) -> Unit, onBack: () -> Unit) {
    val context = LocalContext.current
    val quizProgress by viewModel.quizProgress.collectAsState()
    val sessionsToday = viewModel.getSessionsCompletedToday()

    val categoryName = when(category) {
        "math" -> "Matemáticas"
        "english" -> "Inglés"
        "culture" -> "Cultura General"
        else -> "Mixto"
    }

    BaseScreen(R.drawable.fondofocuspet) {
        Column(modifier = Modifier.fillMaxSize().padding(16.dp)) {
            Spacer(modifier = Modifier.height(80.dp))

            Text(categoryName, fontSize = 28.sp, fontWeight = FontWeight.ExtraBold, color = Color(0xFF2E5E3E))
            Spacer(modifier = Modifier.height(8.dp))
            Text("Sesiones de enfoque hoy: $sessionsToday/2", fontSize = 14.sp, color = if(sessionsToday >= 2) Color(0xFF5A9B6B) else Color(0xFFB85C5C), fontWeight = FontWeight.Bold)
            Spacer(modifier = Modifier.height(24.dp))

            LazyColumn(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(16.dp)) {
                items(3) { index ->
                    val level = index + 1
                    val isUnlocked = when (level) {
                        1 -> true
                        2 -> viewModel.isQuizLevelCompleted(category, 1) && sessionsToday >= 2
                        3 -> viewModel.isQuizLevelCompleted(category, 2) && sessionsToday >= 2
                        else -> false
                    }
                    val isCompleted = viewModel.isQuizLevelCompleted(category, level)

                    val reqText = when(level) {
                        2 -> "Requiere Nivel 1 y 2 sesiones hoy"
                        3 -> "Requiere Nivel 2 y 2 sesiones hoy"
                        else -> "Nivel Básico"
                    }

                    Card(
                        modifier = Modifier.fillMaxWidth().clickable {
                            if (isUnlocked) onNavigate("quiz_active/$category/$level")
                            else makeText(context, "Aún no has desbloqueado este nivel", Toast.LENGTH_SHORT).show()
                        },
                        shape = RoundedCornerShape(20.dp),
                        colors = CardDefaults.cardColors(containerColor = if (isUnlocked) Color.White else Color(0xFFE0E0E0)),
                        elevation = CardDefaults.cardElevation(if(isUnlocked) 4.dp else 0.dp)
                    ) {
                        Row(modifier = Modifier.fillMaxWidth().padding(20.dp), verticalAlignment = Alignment.CenterVertically) {
                            Box(
                                modifier = Modifier.size(50.dp).background(if (isUnlocked) Color(0xFF2E5E3E) else Color.Gray, CircleShape),
                                contentAlignment = Alignment.Center
                            ) {
                                if (isCompleted) Icon(Icons.Filled.Check, contentDescription = null, tint = Color.White)
                                else Text("$level", color = Color.White, fontWeight = FontWeight.Bold, fontSize = 20.sp)
                            }
                            Spacer(modifier = Modifier.width(16.dp))
                            Column(modifier = Modifier.weight(1f)) {
                                Text(if(isCompleted) "Nivel $level (Completado ✅)" else "Nivel $level", fontWeight = FontWeight.Bold, fontSize = 16.sp, color = if(isUnlocked) Color.Black else Color.Gray)
                                Text(reqText, fontSize = 12.sp, color = Color.Gray)
                            }
                            if (!isUnlocked) {
                                Icon(Icons.Filled.Lock, contentDescription = "Bloqueado", tint = Color.Gray)
                            }
                        }
                    }
                }
            }

            Button(onClick = onBack, modifier = Modifier.fillMaxWidth().height(58.dp).padding(vertical = 4.dp), colors = ButtonDefaults.buttonColors(containerColor = Color(0xFF91B58A)), shape = RoundedCornerShape(18.dp)) {
                Text("Volver", fontSize = 18.sp, fontWeight = FontWeight.Bold, color = Color.Black)
            }
        }
    }
}

@Composable
fun ActiveQuizScreen(viewModel: MainViewModel, category: String, level: Int, onFinish: () -> Unit) {
    val questionsList = remember {
        if (category == "mixed") {
            val qMath = QuizData.math[level] ?: emptyList()
            val qEng = QuizData.english[level] ?: emptyList()
            val qCult = QuizData.culture[level] ?: emptyList()
            (qMath + qEng + qCult).shuffled().take(5)
        } else {
            val map = when (category) {
                "math" -> QuizData.math
                "english" -> QuizData.english
                "culture" -> QuizData.culture
                else -> QuizData.culture
            }
            map[level]?.shuffled()?.take(5) ?: emptyList()
        }
    }

    var currentIndex by remember { mutableIntStateOf(0) }
    var selectedAnswer by remember { mutableIntStateOf(-1) }
    var showResult by remember { mutableStateOf(false) }
    var triggerNext by remember { mutableStateOf(false) }
    var score by remember { mutableIntStateOf(0) }
    var quizFinished by remember { mutableStateOf(false) }

    BaseScreen(R.drawable.fondofocuspet) {
        Column(modifier = Modifier.fillMaxSize().padding(24.dp), horizontalAlignment = Alignment.CenterHorizontally) {
            Spacer(modifier = Modifier.height(60.dp))

            if (!quizFinished) {
                Text("Pregunta ${currentIndex + 1} de ${questionsList.size}", color = Color.DarkGray, fontWeight = FontWeight.Bold)
                Spacer(modifier = Modifier.height(8.dp))
                LinearProgressIndicator(progress = (currentIndex + 1) / questionsList.size.toFloat(), modifier = Modifier.fillMaxWidth().height(8.dp).clip(RoundedCornerShape(4.dp)), color = Color(0xFF2E5E3E), trackColor = Color(0xFFD4E6D1))
                Spacer(modifier = Modifier.height(24.dp))

                Card(modifier = Modifier.fillMaxWidth(), shape = RoundedCornerShape(24.dp), colors = CardDefaults.cardColors(containerColor = Color.White), elevation = CardDefaults.cardElevation(4.dp)) {
                    Column(modifier = Modifier.padding(24.dp).fillMaxWidth()) {
                        val question = questionsList.getOrNull(currentIndex)

                        if (question != null) {
                            Text(question.question, fontSize = 20.sp, fontWeight = FontWeight.ExtraBold, color = Color(0xFF2E5E3E), textAlign = TextAlign.Center, modifier = Modifier.fillMaxWidth(), lineHeight = 26.sp)
                            Spacer(modifier = Modifier.height(24.dp))

                            question.options.forEachIndexed { index, option ->
                                val isSelectedThisOption = selectedAnswer == index
                                val isCorrectOption = index == question.correctIndex

                                val buttonColor = if (showResult) {
                                    if (isCorrectOption) Color(0xFF91B58A) else if (isSelectedThisOption) Color(0xFFB85C5C) else Color(0xFFF5F5F5)
                                } else Color(0xFFF5F5F5)

                                val textColor = if (showResult && (isCorrectOption || isSelectedThisOption)) Color.White else Color.Black

                                Button(
                                    onClick = {
                                        if (!showResult) {
                                            selectedAnswer = index
                                            showResult = true
                                            if (index == question.correctIndex) score++
                                            triggerNext = true
                                        }
                                    },
                                    modifier = Modifier.fillMaxWidth().padding(vertical = 6.dp).height(55.dp),
                                    colors = ButtonDefaults.buttonColors(containerColor = buttonColor),
                                    shape = RoundedCornerShape(16.dp)
                                ) {
                                    Text(option, color = textColor, fontWeight = FontWeight.Bold, fontSize = 15.sp, textAlign = TextAlign.Center)
                                }
                            }
                        }
                    }
                }
            } else {
                Card(modifier = Modifier.fillMaxWidth(), shape = RoundedCornerShape(24.dp), colors = CardDefaults.cardColors(containerColor = Color.White), elevation = CardDefaults.cardElevation(8.dp)) {
                    Column(modifier = Modifier.padding(32.dp).fillMaxWidth(), horizontalAlignment = Alignment.CenterHorizontally) {
                        val passed = score == questionsList.size
                        Text(if (passed) "¡Nivel Superado!" else "Sigue Intentando", fontSize = 28.sp, fontWeight = FontWeight.ExtraBold, color = if(passed) Color(0xFF2E5E3E) else Color(0xFFB85C5C), textAlign = TextAlign.Center)
                        Spacer(modifier = Modifier.height(16.dp))
                        Text("Aciertos: $score / ${questionsList.size}", fontSize = 18.sp, color = Color.DarkGray)
                        Spacer(modifier = Modifier.height(24.dp))

                        if (passed) {
                            val monedasGanadas = level * 50
                            Card(colors = CardDefaults.cardColors(Color(0xFF91B58A)), shape = RoundedCornerShape(12.dp)) {
                                Text("+ $monedasGanadas monedas 💰", fontWeight = FontWeight.Bold, color = Color.Black, modifier = Modifier.padding(16.dp))
                            }
                            Spacer(modifier = Modifier.height(8.dp))
                            Text("¡Felicidades, todo correcto!", color = Color(0xFF5A9B6B), fontWeight = FontWeight.Bold, textAlign = TextAlign.Center)
                        } else {
                            Text("Debes acertar las 5 preguntas para pasar el nivel.", color = Color(0xFFB85C5C), fontWeight = FontWeight.Bold, textAlign = TextAlign.Center)
                        }

                        Spacer(modifier = Modifier.height(32.dp))
                        Button(
                            onClick = {
                                if (passed) viewModel.completeQuizLevel(category, level)
                                onFinish()
                            },
                            modifier = Modifier.fillMaxWidth().height(55.dp),
                            colors = ButtonDefaults.buttonColors(containerColor = Color(0xFF2E5E3E)),
                            shape = RoundedCornerShape(16.dp)
                        ) {
                            Text("Continuar", color = Color.White, fontWeight = FontWeight.Bold)
                        }
                    }
                }
            }
        }

        if (triggerNext) {
            LaunchedEffect(triggerNext) {
                delay(1500)
                if (currentIndex < questionsList.size - 1) {
                    currentIndex++
                } else {
                    quizFinished = true
                }
                selectedAnswer = -1
                showResult = false
                triggerNext = false
            }
        }
    }
}
