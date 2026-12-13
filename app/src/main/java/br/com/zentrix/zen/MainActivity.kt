package br.com.zentrix.zen

import android.Manifest
import android.content.pm.PackageManager
import android.graphics.Color as AndroidColor
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.SystemBarStyle
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.launch
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.sin

private val Night = Color(0xFF080B12)
private val Graphite = Color(0xFF141C2C)
private val Cyan = Color(0xFF00E5FF)
private val Silver = Color(0xFFC0C7D1)
private val White = Color(0xFFF5F7FA)

private enum class ZenState(val label: String) {
    IDLE("Aguardando comandos"),
    LISTENING("Escutando…"),
    THINKING("Processando…"),
    SPEAKING("Falando…"),
}

class MainActivity : ComponentActivity() {
    private lateinit var store: Store
    private lateinit var voice: Voice
    private lateinit var phone: Phone

    private var messages by mutableStateOf(listOf<Message>())
    private var listening by mutableStateOf(false)
    private var thinking by mutableStateOf(false)
    private var speaking by mutableStateOf(false)
    private var notice by mutableStateOf("")

    override fun onCreate(savedInstanceState: Bundle?) {
        enableEdgeToEdge(
            statusBarStyle = SystemBarStyle.dark(AndroidColor.TRANSPARENT),
            navigationBarStyle = SystemBarStyle.dark(AndroidColor.TRANSPARENT),
        )
        super.onCreate(savedInstanceState)
        store = Store(this)
        phone = Phone(this)
        messages = store.load()
        voice = Voice(
            context = this,
            onHeard = ::send,
            onListening = { listening = it },
            onSpeaking = { speaking = it },
            onFail = { notice = it },
        )
        setContent {
            MaterialTheme(
                colorScheme = darkColorScheme(
                    primary = Cyan, onPrimary = Night, background = Night,
                    surface = Graphite, onSurface = White, onBackground = White,
                )
            ) { Screen() }
        }
    }

    override fun onStop() {
        voice.pause()
        super.onStop()
    }

    override fun onDestroy() {
        voice.release()
        super.onDestroy()
    }

    private fun send(text: String) {
        val clean = text.trim()
        if (clean.isEmpty() || thinking) return
        Command.parse(clean)?.let { command ->
            voice.stopSpeaking()
            notice = ""
            val reply = phone.run(command)
            messages = messages + Message(true, clean) + Message(false, reply)
            store.save(messages)
            if (store.speak) voice.speak(reply)
            return
        }
        if (store.serverUrl.isEmpty() || store.accessToken.isEmpty()) {
            notice = "Configure o endereço do servidor e o código de acesso em Ajustes."
            return
        }
        voice.stopSpeaking()
        notice = ""
        messages = messages + Message(true, clean)
        store.save(messages)
        thinking = true
        val sent = messages
        lifecycleScope {
            try {
                val reply = Api.chat(store.serverUrl, store.accessToken, sent)
                // Se o historico foi apagado durante a espera, descarta a resposta.
                if (messages === sent) {
                    messages = sent + Message(false, reply)
                    store.save(messages)
                    if (store.speak) voice.speak(reply)
                }
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                notice = e.message ?: "Falha de conexão."
            } finally {
                thinking = false
            }
        }
    }

    private fun lifecycleScope(block: suspend () -> Unit) {
        scope?.launch { block() }
    }

    private var scope: kotlinx.coroutines.CoroutineScope? = null

    @Composable
    private fun Screen() {
        val composeScope = rememberCoroutineScope()
        SideEffect { scope = composeScope }
        var draft by remember { mutableStateOf("") }
        var settings by remember { mutableStateOf(false) }
        val list = rememberLazyListState()
        val askMicrophone = rememberLauncherForActivityResult(
            ActivityResultContracts.RequestPermission()
        ) { granted ->
            if (granted) voice.listen() else notice = "Sem permissão de microfone. Você ainda pode digitar."
        }
        val state = when {
            listening -> ZenState.LISTENING
            thinking -> ZenState.THINKING
            speaking -> ZenState.SPEAKING
            else -> ZenState.IDLE
        }
        LaunchedEffect(messages.size) {
            if (messages.isNotEmpty()) list.animateScrollToItem(messages.lastIndex)
        }

        Column(
            Modifier.fillMaxSize().background(Night).safeDrawingPadding().padding(horizontal = 16.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                Text("ZEN AI", color = Cyan, fontSize = 20.sp, modifier = Modifier.weight(1f))
                TextButton(onClick = { settings = true }) { Text("Ajustes", color = Silver) }
            }
            Zen(state)
            Text(state.label, color = Silver, fontSize = 13.sp)
            Wave(state)
            LazyColumn(
                state = list,
                modifier = Modifier.weight(1f).fillMaxWidth(),
                verticalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                items(messages) { Bubble(it) }
            }
            if (notice.isNotEmpty()) Text(notice, color = Cyan, fontSize = 13.sp)
            Row(Modifier.fillMaxWidth().padding(vertical = 8.dp), verticalAlignment = Alignment.CenterVertically) {
                OutlinedTextField(
                    value = draft,
                    onValueChange = { draft = it },
                    placeholder = { Text("Escreva para o ZEN") },
                    modifier = Modifier.weight(1f),
                    maxLines = 3,
                )
                Spacer(Modifier.width(8.dp))
                Button(enabled = !thinking, onClick = {
                    when {
                        draft.isNotBlank() -> {
                            val before = messages.size
                            send(draft)
                            if (messages.size != before) draft = ""
                        }
                        speaking -> voice.stopSpeaking()
                        checkSelfPermission(Manifest.permission.RECORD_AUDIO) ==
                            PackageManager.PERMISSION_GRANTED -> { notice = ""; voice.listen() }
                        else -> askMicrophone.launch(Manifest.permission.RECORD_AUDIO)
                    }
                }) {
                    Text(if (draft.isNotBlank()) "Enviar" else if (speaking) "Parar" else "Falar")
                }
            }
        }
        if (settings) Settings { settings = false }
    }

    @Composable
    private fun Zen(state: ZenState) {
        val breath = rememberInfiniteTransition(label = "zen")
        val scale by breath.animateFloat(
            initialValue = 1f,
            targetValue = if (state == ZenState.IDLE) 1.015f else 1.05f,
            animationSpec = infiniteRepeatable(
                tween(if (state == ZenState.IDLE) 2200 else 700), RepeatMode.Reverse
            ),
            label = "scale",
        )
        Image(
            painter = painterResource(R.drawable.zen),
            contentDescription = "ZEN",
            modifier = Modifier.height(170.dp).graphicsLayer { scaleX = scale; scaleY = scale },
        )
    }

    /** Ondas apenas enquanto ha atividade, para nao gastar bateria em repouso. */
    @Composable
    private fun Wave(state: ZenState) {
        if (state == ZenState.IDLE) {
            Spacer(Modifier.height(28.dp))
            return
        }
        val transition = rememberInfiniteTransition(label = "wave")
        val phase by transition.animateFloat(
            initialValue = 0f,
            targetValue = (2 * PI).toFloat(),
            animationSpec = infiniteRepeatable(tween(900)),
            label = "phase",
        )
        Canvas(Modifier.width(200.dp).height(28.dp)) {
            val bars = 21
            val step = size.width / bars
            repeat(bars) {
                val h = size.height * (0.15f + 0.85f * abs(sin(phase + it * 0.55f)))
                val x = step * it + step / 2
                drawLine(
                    Cyan, Offset(x, (size.height - h) / 2), Offset(x, (size.height + h) / 2),
                    strokeWidth = step / 3, cap = StrokeCap.Round,
                )
            }
        }
    }

    @Composable
    private fun Bubble(message: Message) {
        Box(Modifier.fillMaxWidth()) {
            Surface(
                color = if (message.fromUser) Color(0xFF0C3A46) else Graphite,
                shape = RoundedCornerShape(14.dp),
                modifier = Modifier
                    .align(if (message.fromUser) Alignment.CenterEnd else Alignment.CenterStart)
                    .widthIn(max = 300.dp),
            ) {
                Text(message.text, color = White, modifier = Modifier.padding(12.dp))
            }
        }
    }

    @Composable
    private fun Settings(close: () -> Unit) {
        var url by remember { mutableStateOf(store.serverUrl) }
        var token by remember { mutableStateOf(store.accessToken) }
        var speak by remember { mutableStateOf(store.speak) }
        AlertDialog(
            onDismissRequest = close,
            title = { Text("Ajustes") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(url, { url = it }, label = { Text("Endereço do servidor") }, singleLine = true)
                    OutlinedTextField(
                        token, { token = it }, label = { Text("Código de acesso") },
                        singleLine = true, visualTransformation = PasswordVisualTransformation(),
                    )
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Text("Responder em voz alta", Modifier.weight(1f))
                        Switch(speak, { speak = it })
                    }
                    TextButton(onClick = {
                        messages = emptyList()
                        store.save(messages)
                        close()
                    }) { Text("Apagar histórico") }
                }
            },
            confirmButton = {
                TextButton(onClick = {
                    store.serverUrl = url
                    store.accessToken = token
                    store.speak = speak
                    if (!speak) voice.stopSpeaking()
                    notice = ""
                    close()
                }) { Text("Salvar") }
            },
            dismissButton = { TextButton(onClick = close) { Text("Cancelar") } },
        )
    }
}
