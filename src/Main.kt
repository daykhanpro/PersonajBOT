package tm.oraz.personaj

import android.content.ContentValues
import android.content.Context
import android.graphics.Bitmap
import android.os.Bundle
import android.provider.MediaStore
import android.widget.Toast
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.animation.core.*
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlinx.coroutines.*
import kotlin.math.cos
import kotlin.math.sin

private val Bg = Color(0xFF232427)
private val Card = Color(0xFF2E3034)
private val Mine = Color(0xFF44474E)
private val Accent = Color(0xFFFF8A3D)

data class Msg(val text: String? = null, val bmp: Bitmap? = null, val mine: Boolean = false, val loading: Boolean = false)

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        setContent {
            MaterialTheme(darkColorScheme(primary = Accent, background = Bg, surface = Card)) { Chat() }
        }
    }
}

private val engine by lazy { Engine() }

@Composable
fun Chat() {
    val msgs = remember { mutableStateListOf(Msg("Salam! Nähili personaj gerek? Meselem: “mämişi, täçli, gülýän”.")) }
    var input by remember { mutableStateOf("") }
    var busy by remember { mutableStateOf(false) }
    val scope = rememberCoroutineScope()
    val list = rememberLazyListState()
    val context = LocalContext.current
    LaunchedEffect(msgs.size, busy) { list.animateScrollToItem(msgs.lastIndex) }

    fun send() {
        val t = input.trim()
        if (t.isEmpty() || busy) return
        input = ""; busy = true
        msgs.add(Msg(t, mine = true)); msgs.add(Msg(loading = true))
        val slot = msgs.lastIndex
        scope.launch {
            val result = runCatching { withContext(Dispatchers.Default) { engine.make(t) } }
            delay(2200)
            msgs[slot] = result.fold({ Msg(bmp = it) }, { Msg("Döredip bolmady: ${it.message}") })
            busy = false
        }
    }

    Column(Modifier.fillMaxSize().background(Bg).systemBarsPadding().imePadding()) {
        Text("● Personaj Bot", Modifier.padding(16.dp, 10.dp), Accent, 18.sp, fontWeight = FontWeight.Bold)
        LazyColumn(Modifier.weight(1f).fillMaxWidth(), list, PaddingValues(12.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
            itemsIndexed(msgs) { _, m ->
                Box(Modifier.fillMaxWidth(), if (m.mine) Alignment.CenterEnd else Alignment.CenterStart) {
                    Surface(color = if (m.mine) Mine else Card, shape = RoundedCornerShape(18.dp), modifier = Modifier.widthIn(max = 280.dp)) {
                        when {
                            m.loading -> Loading()
                            m.bmp != null -> Column(Modifier.padding(10.dp), horizontalAlignment = Alignment.CenterHorizontally) {
                                Image(m.bmp.asImageBitmap(), "Personaj", Modifier.width(220.dp).aspectRatio(m.bmp.width.toFloat() / m.bmp.height))
                                FilledTonalButton({ save(context, m.bmp) }) { Text("↓ Ýüklemek") }
                            }
                            else -> Text(m.text.orEmpty(), Modifier.padding(14.dp, 10.dp), Color.White)
                        }
                    }
                }
            }
        }
        Row(Modifier.padding(10.dp), verticalAlignment = Alignment.CenterVertically) {
            TextField(
                input, { input = it }, Modifier.weight(1f), placeholder = { Text("Buýruk ýazyň…") }, maxLines = 3,
                shape = RoundedCornerShape(24.dp),
                colors = TextFieldDefaults.colors(focusedContainerColor = Card, unfocusedContainerColor = Card,
                    focusedIndicatorColor = Color.Transparent, unfocusedIndicatorColor = Color.Transparent)
            )
            Spacer(Modifier.width(8.dp))
            FilledIconButton(::send, Modifier.size(52.dp), enabled = !busy, shape = CircleShape) { Text("➤", fontSize = 20.sp) }
        }
    }
}

@Composable
fun Loading() {
    val t by rememberInfiniteTransition(label = "l").animateFloat(0f, 360f,
        infiniteRepeatable(tween(1400, easing = LinearEasing)), label = "a")
    Row(Modifier.padding(16.dp), verticalAlignment = Alignment.CenterVertically) {
        Canvas(Modifier.size(38.dp)) {
            fun shape(n: Int, r: Float) = Path().apply {
                for (i in 0 until n) {
                    val a = i * 6.2831855f / n
                    val x = center.x + r * cos(a); val y = center.y + r * sin(a)
                    if (i == 0) moveTo(x, y) else lineTo(x, y)
                }
                close()
            }
            rotate(t) { drawPath(shape(6, size.minDimension / 2), Accent, style = Stroke(3.dp.toPx())) }
            rotate(-t * 2) { drawPath(shape(3, size.minDimension / 3.5f), Color(0xFF5FD3C4)) }
        }
        Spacer(Modifier.width(12.dp))
        Text("Döredýär…", color = Color.White)
    }
}

fun save(context: Context, bmp: Bitmap) {
    val values = ContentValues().apply {
        put(MediaStore.Images.Media.DISPLAY_NAME, "personaj_${System.currentTimeMillis()}.png")
        put(MediaStore.Images.Media.MIME_TYPE, "image/png")
        put(MediaStore.Images.Media.RELATIVE_PATH, "Pictures/PersonajBot")
    }
    val ok = runCatching {
        val uri = context.contentResolver.insert(MediaStore.Images.Media.EXTERNAL_CONTENT_URI, values)!!
        context.contentResolver.openOutputStream(uri)!!.use { check(bmp.compress(Bitmap.CompressFormat.PNG, 100, it)) }
    }.isSuccess
    Toast.makeText(context, if (ok) "Galereýa ýüklendi" else "Ýüklenmedi", Toast.LENGTH_SHORT).show()
}
