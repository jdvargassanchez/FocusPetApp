package com.focuspet.app

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.compose.runtime.*
import androidx.compose.foundation.*
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.unit.dp
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.sp
import androidx.compose.ui.Alignment
import androidx.compose.ui.tooling.preview.Preview
import kotlinx.coroutines.delay



//////////////////////////////////////////////////////////////
// MAIN
//////////////////////////////////////////////////////////////

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContent {
            FocusPetApp()
        }
    }
}

//////////////////////////////////////////////////////////////
// ESTADO GLOBAL
//////////////////////////////////////////////////////////////

class AppState {
    var coins by mutableStateOf(200)

    //////////////////////////////////////////////////////////
    // MASCOTA
    //////////////////////////////////////////////////////////
    val items = mutableStateListOf(
        PetItem(1, R.drawable.nada, 0, true),
        PetItem(2, R.drawable.tshirt, 100),
        PetItem(3, R.drawable.shirt, 200),
        PetItem(4, R.drawable.hoodie, 300),
        PetItem(5, R.drawable.jacket, 400)
    )

    var selectedItem by mutableStateOf<PetItem?>(null)
    var currentPetImage by mutableIntStateOf(R.drawable.pet_base)

    //////////////////////////////////////////////////////////
    // APPS CONFIG
    //////////////////////////////////////////////////////////
    val selectedApps = mutableStateListOf<String>()

    var strictMode by mutableStateOf(true)
    var allowEducationalApps by mutableStateOf(true)
    var showBlockNotification by mutableStateOf(true)

    //////////////////////////////////////////////////////////
    // TIMER CONFIG
    //////////////////////////////////////////////////////////
    var focusHours by mutableStateOf("0")
    var focusMinutes by mutableStateOf("25")
    var focusSeconds by mutableStateOf("0")

    var previewEnabled by mutableStateOf(true)
    var popupEnabled by mutableStateOf(true)
    var visibleCountdown by mutableStateOf(true)
    var vibrationEnabled by mutableStateOf(true)
    var rewardEnabled by mutableStateOf(true)

    //////////////////////////////////////////////////////////
    // SESIÓN ACTIVA
    //////////////////////////////////////////////////////////
    var isFocusSessionRunning by mutableStateOf(false)
    var remainingTimeSeconds by mutableLongStateOf(0L)
}

//////////////////////////////////////////////////////////////
// DATA
//////////////////////////////////////////////////////////////

data class PetItem(
    val id: Int,
    val imageRes: Int,
    val price: Int,
    var unlocked: Boolean = false
)

data class Question(val question: String, val options: List<String>, val correctIndex: Int)

data class TimerSettings(
    val hours: String = "0",
    val minutes: String = "30",
    val strictMode: Boolean = false,
    val soundEnabled: Boolean = true,
    val vibrationEnabled: Boolean = true,
    val reminderLevel: Float = 2f,
    val customMessage: String = "¡Hora de descansar un poco!",
    val reminderStyle: String = "Normal",
    val repeatReminder: Boolean = true
)

fun getQuestions(): List<Question> {
    return listOf(
        Question("¿Planeta más grande?", listOf("Tierra", "Júpiter", "Marte", "Venus"), 1),
        Question("¿Capital de Japón?", listOf("Seúl", "Tokio", "Pekín", "Bangkok"), 1),
        Question("¿Quién pintó la Mona Lisa?", listOf("Van Gogh", "Picasso", "Da Vinci", "Dalí"), 2),
        Question("¿Resultado de 8x7?", listOf("54", "56", "64", "48"), 1),
        Question("¿Océano más grande?", listOf("Atlántico", "Índico", "Pacífico", "Ártico"), 2),
        Question("¿Animal más rápido?", listOf("León", "Guepardo", "Tigre", "Lobo"), 1),
        Question("¿Lenguaje de Android?", listOf("Python", "Kotlin", "Swift", "C#"), 1),
        Question("¿Cuántos continentes hay?", listOf("5", "6", "7", "8"), 2),
        Question("¿Capital de Francia?", listOf("Roma", "Madrid", "París", "Berlín"), 2),
        Question("¿Metal líquido?", listOf("Oro", "Mercurio", "Hierro", "Plata"), 1),
        Question("¿Raíz de 81?", listOf("7", "8", "9", "6"), 2),
        Question("¿Color mezcla azul+amarillo?", listOf("Rojo", "Verde", "Morado", "Naranja"), 1),
        Question("¿Planeta rojo?", listOf("Marte", "Venus", "Júpiter", "Saturno"), 0),
        Question("¿Capital de Colombia?", listOf("Lima", "Bogotá", "Quito", "Caracas"), 1),
        Question("¿Sistema operativo de iPhone?", listOf("Android", "iOS", "Windows", "Linux"), 1)
    )
}

//////////////////////////////////////////////////////////////
// 🕒 FORMATO DE TIEMPO (AQUÍ VA)
//////////////////////////////////////////////////////////////

fun formatTime(seconds: Long): String {
    val h = seconds / 3600
    val m = (seconds % 3600) / 60
    val s = seconds % 60
    return "%02d:%02d:%02d".format(h, m, s)
}

fun getConfiguredFocusTimeInSeconds(appState: AppState): Long {
    val h = appState.focusHours.toIntOrNull() ?: 0
    val m = appState.focusMinutes.toIntOrNull() ?: 0
    val s = appState.focusSeconds.toIntOrNull() ?: 0
    return (h * 3600 + m * 60 + s).toLong()
}


//////////////////////////////////////////////////////////////
// MAPEO ACCESORIOS → MASCOTA
//////////////////////////////////////////////////////////////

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

//////////////////////////////////////////////////////////////
// APP
//////////////////////////////////////////////////////////////

@Composable
fun FocusPetApp() {

    val appState = remember { AppState() }
    var currentScreen by remember { mutableStateOf("splash") }

    when (currentScreen) {

        "splash" -> SplashScreen { currentScreen = "home" }

        "home" -> HomeScreen(appState) { currentScreen = it }

        "apps" -> AppsScreen(appState) { currentScreen = "home" }

        "timer" -> TimerScreen(appState) { currentScreen = "home" }

        "pet" -> PetScreen(appState) { currentScreen = "home" }
    }
}

//////////////////////////////////////////////////////////////
// BASE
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

//////////////////////////////////////////////////////////////
// SPLASH
//////////////////////////////////////////////////////////////

@Composable
fun SplashScreen(onStartClick: () -> Unit) {

    BaseScreen(background = R.drawable.focuspet) {

        Box(
            modifier = Modifier.fillMaxSize(),
            contentAlignment = Alignment.BottomCenter
        ) {

            Button(
                onClick = { onStartClick() },
                modifier = Modifier
                    .padding(bottom = 155.dp) // 🔥 ajusta este valor fino
                    .width(270.dp)
                    .height(85.dp),

                colors = ButtonDefaults.buttonColors(
                    containerColor = Color(0xFF91B58A)
                ),
                shape = RoundedCornerShape(50.dp)
            ) {
                Text(
                    "Empezar",
                    fontSize = 50.sp,
                    fontWeight = FontWeight.Bold,
                    color = Color.Black
                )
            }
        }
    }
}

//////////////////////////////////////////////////////////////
// HOME
//////////////////////////////////////////////////////////////

@Composable
fun HomeScreen(appState: AppState, onNavigate: (String) -> Unit) {

    val allQuestions = remember { getQuestions() }

    var dailyQuestions by remember {
        mutableStateOf(allQuestions.shuffled().take(5))
    }

    var currentIndex by remember { mutableIntStateOf(0) }
    var finished by remember { mutableStateOf(false) }

    var selectedAnswer by remember { mutableIntStateOf(-1) }
    var showResult by remember { mutableStateOf(false) }

    var triggerNext by remember { mutableStateOf(false) }

    //////////////////////////////////////////////////////////
    // ⏳ TIMER
    //////////////////////////////////////////////////////////
    var timeLeft by remember { mutableLongStateOf(86400) }

    LaunchedEffect(timeLeft, finished) {
        if (finished && timeLeft > 0) {
            delay(1000)
            timeLeft--
        }

        if (timeLeft == 0L) {
            dailyQuestions = allQuestions.shuffled().take(5)
            currentIndex = 0
            finished = false
            timeLeft = 86400
        }
    }

    //////////////////////////////////////////////////////////
    // 📱 VARIABLES DE POSICIÓN (AQUÍ AJUSTAS TODO)
    //////////////////////////////////////////////////////////

    val questionX = 30.dp

    // 🔽 BAJA o sube el recuadro de preguntas aquí
    val questionY = 120.dp   // ← cambia este valor

    // 🔽 SUBE o baja los botones aquí
    val btnAppsX = 50.dp
    val btnAppsY = 480.dp   // ← cambia este valor

    val btnTimerX = 50.dp
    val btnTimerY = 560.dp  // ← cambia este valor

    val btnPetX = 50.dp
    val btnPetY = 640.dp    // ← cambia este valor

    //////////////////////////////////////////////////////////
    // UI
    //////////////////////////////////////////////////////////

    BaseScreen(background = R.drawable.fondofocuspet) {

        val question = dailyQuestions[currentIndex]

        //////////////////////////////////////////////////////////
        // 🧠 RECUADRO DE PREGUNTAS (NO TOCAR)
        //////////////////////////////////////////////////////////
        Card(
            modifier = Modifier
                .offset(questionX, questionY)
                .width(340.dp),

            colors = CardDefaults.cardColors(Color(0xFF2E5E3E))
        ) {
            Column(modifier = Modifier.padding(16.dp)) {

                if (!finished) {
                    Text(
                        "Pregunta ${currentIndex + 1}/5",
                        color = Color.White
                    )

                    Text(
                        question.question,
                        color = Color.White
                    )
                }

                Spacer(modifier = Modifier.height(10.dp))

                //////////////////////////////////////////////////////////
                // OPCIONES
                //////////////////////////////////////////////////////////
                if (!finished) {
                    question.options.forEachIndexed { index, option ->

                        Button(
                            onClick = {
                                selectedAnswer = index
                                showResult = true

                                if (index == question.correctIndex) {
                                    appState.coins += 50
                                }

                                triggerNext = true
                            },
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(vertical = 4.dp),

                            colors = ButtonDefaults.buttonColors(
                                containerColor = Color(0xFF91B58A)
                            )
                        ) {
                            Text(option, color = Color.Black)
                        }
                    }
                }

                //////////////////////////////////////////////////////////
                // RESULTADO
                //////////////////////////////////////////////////////////
                if (showResult && !finished) {
                    val correct = selectedAnswer == question.correctIndex
                    Text(
                        if (correct) "✅ +50 monedas" else "❌ Incorrecto",
                        color = Color.White,
                        fontWeight = FontWeight.Bold
                    )
                }

                //////////////////////////////////////////////////////////
                // 🟢 CUANDO TERMINA EL TEST (AQUÍ SE MUESTRA)
                //////////////////////////////////////////////////////////
                if (finished) {

                    Spacer(modifier = Modifier.height(20.dp))

                    Text(
                        "🎉 Test terminado",
                        color = Color.White,
                        fontWeight = FontWeight.Bold
                    )

                    Text(
                        "Vuelve mañana para un nuevo test",
                        color = Color.White
                    )

                    Spacer(modifier = Modifier.height(10.dp))

                    Text(
                        "Nuevo test en:",
                        color = Color.White
                    )

                    Text(
                        formatTime(timeLeft),
                        color = Color.White,
                        fontWeight = FontWeight.Bold
                    )
                }
            }
        }

        //////////////////////////////////////////////////////////
        // 💰 MONEDAS
        //////////////////////////////////////////////////////////
        Text(
            text = "Monedas: ${appState.coins}",
            modifier = Modifier.offset(16.dp, 70.dp),
            color = Color.Black,
            fontSize = 18.sp,
            fontWeight = FontWeight.Bold
        )

        //////////////////////////////////////////////////////////
        // ⏱️ ESTADO DEL MODO ENFOQUE
        //////////////////////////////////////////////////////////
        if (appState.isFocusSessionRunning) {
            Text(
                text = "Modo enfoque activo: ${formatTime(appState.remainingTimeSeconds)}",
                modifier = Modifier.offset(16.dp, 45.dp),
                color = Color(0xFF2E5E3E),
                fontSize = 16.sp,
                fontWeight = FontWeight.Bold
            )
        }

        //////////////////////////////////////////////////////////
        // 🔘 BOTONES
        //////////////////////////////////////////////////////////

        Button(
            onClick = { onNavigate("apps") },
            modifier = Modifier
                .offset(btnAppsX, btnAppsY)
                .width(250.dp)
                .height(55.dp),
            colors = ButtonDefaults.buttonColors(
                containerColor = Color(0xFF91B58A)
            )
        ) {
            Text("Configurar Apps", color = Color.Black)
        }

        Button(
            onClick = { onNavigate("timer") },
            modifier = Modifier
                .offset(btnTimerX, btnTimerY)
                .width(250.dp)
                .height(55.dp),
            colors = ButtonDefaults.buttonColors(
                containerColor = Color(0xFF91B58A)
            )
        ) {
            Text("Configurar Timer", color = Color.Black)
        }

        Button(
            onClick = { onNavigate("pet") },
            modifier = Modifier
                .offset(btnPetX, btnPetY)
                .width(250.dp)
                .height(55.dp),
            colors = ButtonDefaults.buttonColors(
                containerColor = Color(0xFF91B58A)
            )
        ) {
            Text("Configurar Mascota", color = Color.Black)
        }

        //////////////////////////////////////////////////////////
        // ⏱️ CAMBIO AUTOMÁTICO DE PREGUNTA
        //////////////////////////////////////////////////////////
        if (triggerNext) {
            LaunchedEffect(triggerNext) {

                delay(1000)

                if (currentIndex < 4) {
                    currentIndex++
                } else {
                    finished = true
                }

                selectedAnswer = -1
                showResult = false
                triggerNext = false
            }
        }
    }
}


//////////////////////////////////////////////////////////////
// APPS (CONECTADA REAL AL APPSTATE)
//////////////////////////////////////////////////////////////

@Composable
fun AppsScreen(appState: AppState, onBack: () -> Unit) {

    var searchText by remember { mutableStateOf("") }

    val allApps = listOf(
        "TikTok",
        "Instagram",
        "Facebook",
        "YouTube",
        "X (Twitter)",
        "WhatsApp",
        "Telegram",
        "Snapchat",
        "Netflix",
        "Discord",
        "Pinterest",
        "Reddit",
        "Twitch",
        "Spotify",
        "Chrome",
        "Google",
        "CapCut",
        "Messenger",
        "Threads",
        "Prime Video",
        "Clash Royale",
        "Brawl Stars",
        "Free Fire",
        "Call of Duty Mobile",
        "Roblox"
    )

    val filteredApps = allApps.filter {
        it.contains(searchText, ignoreCase = true)
    }

    BaseScreen(R.drawable.fondofocuspet) {

        Column(
            modifier = Modifier
                .fillMaxSize()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 16.dp)
        ) {

            Spacer(modifier = Modifier.height(30.dp))

            Text(
                text = "Configurar Apps",
                fontSize = 28.sp,
                fontWeight = FontWeight.Bold,
                color = Color.Black
            )

            Spacer(modifier = Modifier.height(10.dp))

            Text(
                text = "Selecciona las aplicaciones que FocusPet va a controlar.",
                fontSize = 14.sp,
                color = Color.Black
            )

            Spacer(modifier = Modifier.height(16.dp))

            //////////////////////////////////////////////////////
            // RESUMEN
            //////////////////////////////////////////////////////
            Card(
                modifier = Modifier.fillMaxWidth(),
                colors = CardDefaults.cardColors(
                    containerColor = Color(0xFF2E5E3E)
                ),
                shape = RoundedCornerShape(20.dp)
            ) {
                Column(modifier = Modifier.padding(16.dp)) {

                    Text(
                        text = "Apps protegidas",
                        color = Color.White,
                        fontSize = 16.sp
                    )

                    Spacer(modifier = Modifier.height(6.dp))

                    Text(
                        text = "${appState.selectedApps.size}",
                        color = Color.White,
                        fontSize = 34.sp,
                        fontWeight = FontWeight.Bold
                    )

                    Spacer(modifier = Modifier.height(6.dp))

                    Text(
                        text = if (appState.selectedApps.isEmpty())
                            "Aún no has seleccionado aplicaciones."
                        else
                            "FocusPet vigilará ${appState.selectedApps.size} app(s).",
                        color = Color.White,
                        fontSize = 14.sp
                    )
                }
            }

            Spacer(modifier = Modifier.height(18.dp))

            //////////////////////////////////////////////////////
            // BUSCADOR
            //////////////////////////////////////////////////////
            OutlinedTextField(
                value = searchText,
                onValueChange = { searchText = it },
                label = { Text("Buscar aplicación") },
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(16.dp),
                singleLine = true,
                colors = OutlinedTextFieldDefaults.colors(
                    focusedBorderColor = Color(0xFF2E5E3E),
                    unfocusedBorderColor = Color(0xFF91B58A),
                    focusedLabelColor = Color(0xFF2E5E3E)
                )
            )

            Spacer(modifier = Modifier.height(18.dp))

            //////////////////////////////////////////////////////
            // OPCIONES DE CONFIGURACIÓN
            //////////////////////////////////////////////////////
            Card(
                modifier = Modifier.fillMaxWidth(),
                colors = CardDefaults.cardColors(
                    containerColor = Color(0xFFEAF4E4)
                ),
                shape = RoundedCornerShape(20.dp)
            ) {
                Column(modifier = Modifier.padding(16.dp)) {

                    Text(
                        text = "Opciones de bloqueo",
                        fontSize = 18.sp,
                        fontWeight = FontWeight.Bold,
                        color = Color.Black
                    )

                    Spacer(modifier = Modifier.height(12.dp))

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text("Modo estricto", fontWeight = FontWeight.Bold)
                            Text(
                                "Impide ignorar fácilmente el bloqueo.",
                                fontSize = 12.sp,
                                color = Color.DarkGray
                            )
                        }
                        Switch(
                            checked = appState.strictMode,
                            onCheckedChange = { appState.strictMode = it }
                        )
                    }

                    Spacer(modifier = Modifier.height(10.dp))

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text("Permitir apps educativas", fontWeight = FontWeight.Bold)
                            Text(
                                "Evita bloquear apps útiles para estudiar.",
                                fontSize = 12.sp,
                                color = Color.DarkGray
                            )
                        }
                        Switch(
                            checked = appState.allowEducationalApps,
                            onCheckedChange = { appState.allowEducationalApps = it }
                        )
                    }

                    Spacer(modifier = Modifier.height(10.dp))

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text("Mostrar aviso al bloquear", fontWeight = FontWeight.Bold)
                            Text(
                                "Muestra a la mascota cuando se intente abrir una app bloqueada.",
                                fontSize = 12.sp,
                                color = Color.DarkGray
                            )
                        }
                        Switch(
                            checked = appState.showBlockNotification,
                            onCheckedChange = { appState.showBlockNotification = it }
                        )
                    }
                }
            }

            Spacer(modifier = Modifier.height(18.dp))

            //////////////////////////////////////////////////////
            // LISTA DE APPS
            //////////////////////////////////////////////////////
            Text(
                text = "Selecciona apps",
                fontSize = 20.sp,
                fontWeight = FontWeight.Bold,
                color = Color.Black
            )

            Spacer(modifier = Modifier.height(10.dp))

            filteredApps.forEach { appName ->

                val isSelected = appState.selectedApps.contains(appName)

                Card(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(vertical = 6.dp)
                        .clickable {
                            if (isSelected) {
                                appState.selectedApps.remove(appName)
                            } else {
                                appState.selectedApps.add(appName)
                            }
                        },
                    colors = CardDefaults.cardColors(
                        containerColor = if (isSelected)
                            Color(0xFF91B58A)
                        else
                            Color(0xFFF5F5F5)
                    ),
                    shape = RoundedCornerShape(18.dp)
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(16.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {

                        Box(
                            modifier = Modifier
                                .size(52.dp)
                                .background(
                                    color = if (isSelected) Color(0xFF2E5E3E) else Color(0xFFD9D9D9),
                                    shape = RoundedCornerShape(14.dp)
                                ),
                            contentAlignment = Alignment.Center
                        ) {
                            Text(
                                text = appName.take(2).uppercase(),
                                color = if (isSelected) Color.White else Color.Black,
                                fontWeight = FontWeight.Bold
                            )
                        }

                        Spacer(modifier = Modifier.width(14.dp))

                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = appName,
                                fontSize = 18.sp,
                                fontWeight = FontWeight.Bold,
                                color = Color.Black
                            )

                            Text(
                                text = if (isSelected)
                                    "Esta app será controlada por FocusPet"
                                else
                                    "Toca para añadirla al control",
                                fontSize = 12.sp,
                                color = Color.DarkGray
                            )
                        }

                        Text(
                            text = if (isSelected) "✅" else "⬜",
                            fontSize = 26.sp
                        )
                    }
                }
            }

            Spacer(modifier = Modifier.height(20.dp))

            //////////////////////////////////////////////////////
            // GUARDADO VISUAL
            //////////////////////////////////////////////////////
            Button(
                onClick = { },
                modifier = Modifier
                    .fillMaxWidth()
                    .height(58.dp),
                colors = ButtonDefaults.buttonColors(
                    containerColor = Color(0xFF2E5E3E)
                ),
                shape = RoundedCornerShape(18.dp)
            ) {
                Text(
                    text = "Guardar configuración",
                    fontSize = 18.sp,
                    fontWeight = FontWeight.Bold,
                    color = Color.White
                )
            }

            Spacer(modifier = Modifier.height(14.dp))

            //////////////////////////////////////////////////////
            // VOLVER
            //////////////////////////////////////////////////////
            Button(
                onClick = onBack,
                modifier = Modifier
                    .fillMaxWidth()
                    .height(58.dp),
                colors = ButtonDefaults.buttonColors(
                    containerColor = Color(0xFF91B58A)
                ),
                shape = RoundedCornerShape(18.dp)
            ) {
                Text(
                    "Volver",
                    fontSize = 20.sp,
                    fontWeight = FontWeight.Bold,
                    color = Color.Black
                )
            }

            Spacer(modifier = Modifier.height(30.dp))
        }
    }
}

//////////////////////////////////////////////////////////////
// TIMER (CONECTADO REAL AL APPSTATE)
//////////////////////////////////////////////////////////////

@Composable
fun TimerScreen(appState: AppState, onBack: () -> Unit) {

    var petVisible by remember { mutableStateOf(false) }

    @Composable
    fun TimerSwitchRow(
        title: String,
        subtitle: String,
        checked: Boolean,
        onCheckedChange: (Boolean) -> Unit
    ) {
        Spacer(modifier = Modifier.height(8.dp))

        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Column(modifier = Modifier.weight(1f)) {
                Text(title, fontWeight = FontWeight.Bold)
                Text(
                    subtitle,
                    fontSize = 12.sp,
                    color = Color.DarkGray
                )
            }

            Switch(
                checked = checked,
                onCheckedChange = onCheckedChange
            )
        }

        Spacer(modifier = Modifier.height(8.dp))
    }

    //////////////////////////////////////////////////////////
    // TIMER DE SESIÓN ACTIVA
    //////////////////////////////////////////////////////////
    LaunchedEffect(appState.isFocusSessionRunning) {
        while (appState.isFocusSessionRunning && appState.remainingTimeSeconds > 0) {
            delay(1000)
            appState.remainingTimeSeconds--

            if (appState.remainingTimeSeconds <= 0) {
                appState.isFocusSessionRunning = false

                //////////////////////////////////////////////////
                // RECOMPENSA AL TERMINAR
                //////////////////////////////////////////////////
                if (appState.rewardEnabled) {
                    appState.coins += 100
                }
            }
        }
    }

    BaseScreen(R.drawable.fondofocuspet) {

        Column(
            modifier = Modifier
                .fillMaxSize()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 16.dp)
        ) {

            Spacer(modifier = Modifier.height(30.dp))

            //////////////////////////////////////////////////////
            // TÍTULO
            //////////////////////////////////////////////////////
            Text(
                text = "Configurar Timer",
                fontSize = 28.sp,
                fontWeight = FontWeight.Bold,
                color = Color.Black
            )

            Spacer(modifier = Modifier.height(8.dp))

            Text(
                text = "Define cuánto tiempo quieres enfocarte.",
                fontSize = 14.sp,
                color = Color.Black
            )

            Spacer(modifier = Modifier.height(18.dp))

            //////////////////////////////////////////////////////
            // ESTADO DE SESIÓN
            //////////////////////////////////////////////////////
            Card(
                modifier = Modifier.fillMaxWidth(),
                colors = CardDefaults.cardColors(
                    containerColor = if (appState.isFocusSessionRunning)
                        Color(0xFF2E5E3E)
                    else
                        Color(0xFFEAF4E4)
                ),
                shape = RoundedCornerShape(20.dp)
            ) {
                Column(modifier = Modifier.padding(16.dp)) {

                    Text(
                        text = if (appState.isFocusSessionRunning) "Sesión activa" else "Sesión inactiva",
                        fontSize = 18.sp,
                        fontWeight = FontWeight.Bold,
                        color = if (appState.isFocusSessionRunning) Color.White else Color.Black
                    )

                    Spacer(modifier = Modifier.height(8.dp))

                    Text(
                        text = if (appState.isFocusSessionRunning)
                            formatTime(appState.remainingTimeSeconds)
                        else
                            "Aún no has iniciado el temporizador",
                        fontSize = 24.sp,
                        fontWeight = FontWeight.Bold,
                        color = if (appState.isFocusSessionRunning) Color.White else Color.Black
                    )

                    Spacer(modifier = Modifier.height(8.dp))

                    Text(
                        text = if (appState.selectedApps.isEmpty())
                            "⚠️ No has seleccionado apps todavía"
                        else
                            "Apps protegidas: ${appState.selectedApps.size}",
                        color = if (appState.isFocusSessionRunning) Color.White else Color.Black,
                        fontSize = 14.sp
                    )
                }
            }

            Spacer(modifier = Modifier.height(18.dp))

            //////////////////////////////////////////////////////
            // INGRESO DE TIEMPO
            //////////////////////////////////////////////////////
            Card(
                modifier = Modifier.fillMaxWidth(),
                colors = CardDefaults.cardColors(
                    containerColor = Color(0xFFF5F5F5)
                ),
                shape = RoundedCornerShape(20.dp)
            ) {
                Column(modifier = Modifier.padding(16.dp)) {

                    Text(
                        text = "Tiempo de enfoque",
                        fontSize = 18.sp,
                        fontWeight = FontWeight.Bold
                    )

                    Spacer(modifier = Modifier.height(14.dp))

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        OutlinedTextField(
                            value = appState.focusHours,
                            onValueChange = { appState.focusHours = it.filter { c -> c.isDigit() }.take(2) },
                            label = { Text("Horas") },
                            modifier = Modifier.weight(1f),
                            singleLine = true,
                            shape = RoundedCornerShape(16.dp)
                        )

                        OutlinedTextField(
                            value = appState.focusMinutes,
                            onValueChange = { appState.focusMinutes = it.filter { c -> c.isDigit() }.take(2) },
                            label = { Text("Min") },
                            modifier = Modifier.weight(1f),
                            singleLine = true,
                            shape = RoundedCornerShape(16.dp)
                        )

                        OutlinedTextField(
                            value = appState.focusSeconds,
                            onValueChange = { appState.focusSeconds = it.filter { c -> c.isDigit() }.take(2) },
                            label = { Text("Seg") },
                            modifier = Modifier.weight(1f),
                            singleLine = true,
                            shape = RoundedCornerShape(16.dp)
                        )
                    }
                }
            }

            Spacer(modifier = Modifier.height(18.dp))

            //////////////////////////////////////////////////////
            // OPCIONES INTERACTIVAS
            //////////////////////////////////////////////////////
            Card(
                modifier = Modifier.fillMaxWidth(),
                colors = CardDefaults.cardColors(
                    containerColor = Color(0xFFEAF4E4)
                ),
                shape = RoundedCornerShape(20.dp)
            ) {
                Column(modifier = Modifier.padding(16.dp)) {

                    Text(
                        text = "Comportamiento del bloqueo",
                        fontSize = 18.sp,
                        fontWeight = FontWeight.Bold
                    )

                    Spacer(modifier = Modifier.height(12.dp))

                    TimerSwitchRow(
                        title = "Mostrar preview",
                        subtitle = "Activa la simulación visual de la mascota.",
                        checked = appState.previewEnabled,
                        onCheckedChange = { appState.previewEnabled = it }
                    )

                    TimerSwitchRow(
                        title = "Popup de mascota",
                        subtitle = "Muestra la mascota al intentar abrir una app bloqueada.",
                        checked = appState.popupEnabled,
                        onCheckedChange = { appState.popupEnabled = it }
                    )

                    TimerSwitchRow(
                        title = "Contador visible",
                        subtitle = "Muestra el tiempo restante en la alerta.",
                        checked = appState.visibleCountdown,
                        onCheckedChange = { appState.visibleCountdown = it }
                    )

                    TimerSwitchRow(
                        title = "Vibración",
                        subtitle = "Simulación de alerta vibratoria.",
                        checked = appState.vibrationEnabled,
                        onCheckedChange = { appState.vibrationEnabled = it }
                    )

                    TimerSwitchRow(
                        title = "Dar recompensa al terminar",
                        subtitle = "Otorga monedas al completar la sesión.",
                        checked = appState.rewardEnabled,
                        onCheckedChange = { appState.rewardEnabled = it }
                    )
                }
            }

            Spacer(modifier = Modifier.height(18.dp))

            //////////////////////////////////////////////////////
            // PREVIEW VISUAL
            //////////////////////////////////////////////////////
            if (appState.previewEnabled) {
                Card(
                    modifier = Modifier.fillMaxWidth(),
                    colors = CardDefaults.cardColors(
                        containerColor = Color(0xFFBFD8B8)
                    ),
                    shape = RoundedCornerShape(20.dp)
                ) {
                    Column(modifier = Modifier.padding(16.dp)) {

                        Text(
                            text = "Previsualización",
                            fontSize = 18.sp,
                            fontWeight = FontWeight.Bold
                        )

                        Spacer(modifier = Modifier.height(12.dp))

                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(250.dp)
                                .background(
                                    color = Color(0xFF7EA172),
                                    shape = RoundedCornerShape(20.dp)
                                )
                                .padding(12.dp)
                        ) {

                            if (!petVisible) {
                                Image(
                                    painter = painterResource(R.drawable.pet_hidden),
                                    contentDescription = null,
                                    modifier = Modifier
                                        .size(140.dp)
                                        .align(Alignment.BottomEnd)
                                        .clickable {
                                            petVisible = true
                                        }
                                )
                            } else {
                                Column(
                                    modifier = Modifier
                                        .align(Alignment.BottomEnd)
                                        .clickable { petVisible = false },
                                    horizontalAlignment = Alignment.CenterHorizontally
                                ) {
                                    Image(
                                        painter = painterResource(R.drawable.pet_popup),
                                        contentDescription = null,
                                        modifier = Modifier
                                            .size(140.dp)
                                    )

                                    Spacer(modifier = Modifier.height(8.dp))

                                    Card(
                                        colors = CardDefaults.cardColors(
                                            containerColor = Color.White
                                        ),
                                        shape = RoundedCornerShape(16.dp)
                                    ) {
                                        Column(
                                            modifier = Modifier.padding(14.dp),
                                            horizontalAlignment = Alignment.CenterHorizontally
                                        ) {
                                            Text(
                                                "¡Vuelve al enfoque!",
                                                fontWeight = FontWeight.Bold,
                                                color = Color.Black
                                            )

                                            if (appState.visibleCountdown) {
                                                Spacer(modifier = Modifier.height(6.dp))
                                                Text(
                                                    text = formatTime(
                                                        if (appState.isFocusSessionRunning)
                                                            appState.remainingTimeSeconds
                                                        else
                                                            getConfiguredFocusTimeInSeconds(appState)
                                                    ),
                                                    fontSize = 20.sp,
                                                    fontWeight = FontWeight.Bold,
                                                    color = Color(0xFF2E5E3E)
                                                )
                                            }

                                            Spacer(modifier = Modifier.height(6.dp))

                                            Text(
                                                "Toca la mascota para esconderla",
                                                fontSize = 12.sp,
                                                color = Color.DarkGray
                                            )
                                        }
                                    }
                                }
                            }
                        }
                    }
                }

                Spacer(modifier = Modifier.height(18.dp))
            }

            //////////////////////////////////////////////////////
            // BOTONES DE ACCIÓN
            //////////////////////////////////////////////////////
            val configuredTime = getConfiguredFocusTimeInSeconds(appState)

            Button(
                onClick = {
                    if (configuredTime > 0 && appState.selectedApps.isNotEmpty()) {
                        appState.remainingTimeSeconds = configuredTime
                        appState.isFocusSessionRunning = true
                    }
                },
                modifier = Modifier
                    .fillMaxWidth()
                    .height(58.dp),
                colors = ButtonDefaults.buttonColors(
                    containerColor = Color(0xFF2E5E3E)
                ),
                shape = RoundedCornerShape(18.dp)
            ) {
                Text(
                    "Iniciar sesión de enfoque",
                    fontSize = 18.sp,
                    fontWeight = FontWeight.Bold,
                    color = Color.White
                )
            }

            Spacer(modifier = Modifier.height(12.dp))

            Button(
                onClick = {
                    appState.isFocusSessionRunning = false
                    appState.remainingTimeSeconds = 0
                },
                modifier = Modifier
                    .fillMaxWidth()
                    .height(58.dp),
                colors = ButtonDefaults.buttonColors(
                    containerColor = Color(0xFFB85C5C)
                ),
                shape = RoundedCornerShape(18.dp)
            ) {
                Text(
                    "Detener sesión",
                    fontSize = 18.sp,
                    fontWeight = FontWeight.Bold,
                    color = Color.White
                )
            }

            Spacer(modifier = Modifier.height(12.dp))

            Button(
                onClick = onBack,
                modifier = Modifier
                    .fillMaxWidth()
                    .height(58.dp),
                colors = ButtonDefaults.buttonColors(
                    containerColor = Color(0xFF91B58A)
                ),
                shape = RoundedCornerShape(18.dp)
            ) {
                Text(
                    "Volver",
                    fontSize = 20.sp,
                    fontWeight = FontWeight.Bold,
                    color = Color.Black
                )
            }

            Spacer(modifier = Modifier.height(30.dp))
        }
    }
}
//////////////////////////////////////////////////////////////
// PET (PERSONALIZACIÓN)
//////////////////////////////////////////////////////////////

@Composable
fun PetScreen(appState: AppState, onBack: () -> Unit) {

    BaseScreen(R.drawable.fondofocuspet) {

        //////////////////////////////////////////////////////////
        // 🐶 MASCOTA (CAMBIA SEGÚN ACCESORIO)
        //////////////////////////////////////////////////////////
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .offset(y = 80.dp),
            contentAlignment = Alignment.Center
        ) {

            Image(
                painter = painterResource(appState.currentPetImage),
                contentDescription = null,
                modifier = Modifier.size(600.dp)
            )
        }

        //////////////////////////////////////////////////////////
        // 💰 MONEDAS
        //////////////////////////////////////////////////////////
        Text(
            "Monedas: ${appState.coins}",
            modifier = Modifier.offset(20.dp, 40.dp),
            color = Color.Black
        )

        //////////////////////////////////////////////////////////
        // 🎨 GRID 3x3
        //////////////////////////////////////////////////////////
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .offset(y = 700.dp)
                .padding(10.dp)
                .verticalScroll(rememberScrollState())
        ) {

            val rows = appState.items.chunked(3)

            rows.forEach { rowItems ->

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceEvenly
                ) {

                    rowItems.forEach { item ->

                        Card(
                            modifier = Modifier
                                .padding(8.dp)
                                .size(100.dp),
                            colors = CardDefaults.cardColors(
                                if (item.unlocked) Color(0xFF91B58A)
                                else Color.Gray
                            )
                        ) {

                            Box(
                                contentAlignment = Alignment.Center,
                                modifier = Modifier
                                    .fillMaxSize()
                                    .clickable {

                                        //////////////////////////////////////////////////////////
                                        // SI ESTÁ DESBLOQUEADO
                                        //////////////////////////////////////////////////////////
                                        if (item.unlocked) {

                                            if (appState.selectedItem == item) {
                                                // 🔄 QUITAR ACCESORIO
                                                appState.selectedItem = null
                                                appState.currentPetImage = R.drawable.pet_base
                                            } else {
                                                // ✅ PONER ACCESORIO
                                                appState.selectedItem = item
                                                appState.currentPetImage =
                                                    getPetImageFromItem(item.id)
                                            }

                                        }
                                        //////////////////////////////////////////////////////////
                                        // SI ESTÁ BLOQUEADO
                                        //////////////////////////////////////////////////////////
                                        else if (appState.coins >= item.price) {

                                            appState.coins -= item.price
                                            item.unlocked = true

                                            appState.selectedItem = item
                                            appState.currentPetImage =
                                                getPetImageFromItem(item.id)
                                        }
                                    }
                            ) {

                                //////////////////////////////////////////////////////////
                                // ICONO DEL ACCESORIO (NO CAMBIA)
                                //////////////////////////////////////////////////////////
                                Box(
                                    modifier = Modifier.fillMaxSize(),
                                    contentAlignment = Alignment.Center
                                ) {

                                    //////////////////////////////////////////////////////////
                                    // ICONO DEL ACCESORIO
                                    //////////////////////////////////////////////////////////
                                    Image(
                                        painter = painterResource(item.imageRes),
                                        contentDescription = null,
                                        modifier = Modifier.size(70.dp)
                                    )

                                    //////////////////////////////////////////////////////////
                                    // SI ESTÁ BLOQUEADO → CANDADO + PRECIO
                                    //////////////////////////////////////////////////////////
                                    if (!item.unlocked) {
                                        Box(
                                            modifier = Modifier
                                                .fillMaxSize()
                                                .background(Color(0x66000000))
                                        ) {

                                            Text(
                                                text = "🔒",
                                                fontSize = 30.sp,
                                                fontWeight = FontWeight.Bold,
                                                color = Color.White,
                                                modifier = Modifier.align(Alignment.Center)
                                            )

                                            Text(
                                                text = "💰 ${item.price}",
                                                fontSize = 16.sp,
                                                fontWeight = FontWeight.Bold,
                                                color = Color.White,
                                                modifier = Modifier
                                                    .align(Alignment.BottomCenter)
                                                    .padding(bottom = 6.dp)
                                            )
                                        }
                                    }

                                    //////////////////////////////////////////////////////////
                                    // SI ESTÁ EQUIPADO → CHECK
                                    //////////////////////////////////////////////////////////
                                    if (item.unlocked && appState.selectedItem == item) {
                                        Box(
                                            modifier = Modifier
                                                .fillMaxSize()
                                                .background(Color(0x3300FF00))
                                        ) {
                                            Text(
                                                text = "✅",
                                                fontSize = 28.sp,
                                                modifier = Modifier
                                                    .align(Alignment.TopEnd)
                                                    .padding(6.dp)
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
        //////////////////////////////////////////////////////////
        // 🔙 VOLVER
        //////////////////////////////////////////////////////////
        Button(
            onClick = onBack,
            modifier = Modifier
                .offset(150.dp, 1000.dp)
                .width(210.dp)
                .height(65.dp),
            colors = ButtonDefaults.buttonColors(
                containerColor = Color(0xFF91B58A)
            ),
            shape = RoundedCornerShape(50.dp)
        ) {
            Text(
                "Volver",
                fontSize = 20.sp,
                fontWeight = FontWeight.Bold,
                color = Color.Black
            )
        }
    }
}

//////////////////////////////////////////////////////////////
// PREVIEWS (ARREGLADOS)
//////////////////////////////////////////////////////////////

@Preview(showBackground = true)
@Composable fun PreviewSplash() { SplashScreen {} }

@Preview(showBackground = true)
@Composable fun PreviewHome() { HomeScreen(AppState()) {} }

@Preview(showBackground = true)
@Composable fun PreviewApps() { AppsScreen(AppState()) {} }

@Preview(showBackground = true)
@Composable fun PreviewTimer() { TimerScreen(AppState()) {} }

@Preview(showBackground = true)
@Composable fun PreviewPet() { PetScreen(AppState()) {} }