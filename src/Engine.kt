package tm.oraz.personaj

import android.graphics.*
import androidx.compose.ui.graphics.asAndroidPath
import androidx.compose.ui.graphics.vector.PathParser
import org.json.JSONArray
import org.json.JSONObject
import kotlin.random.Random

class Engine {
    private fun load(n: String) = JSONObject(javaClass.classLoader!!.getResourceAsStream("$n.json")!!.bufferedReader().use { it.readText() })
    private fun JSONArray.objects() = List(length()) { getJSONObject(it) }
    private fun JSONArray.strings() = List(length()) { getString(it) }

    private val layout = load("layout").getJSONObject("layout")
    private val order = layout.getJSONArray("order").strings()
    private val parts = (order + "colors").associateWith { load(it).getJSONArray(it).objects() }
    private val words = load("words").getJSONArray("words").objects()

    private fun matches(text: String, tokens: List<String>, key: String) = when {
        ' ' in key -> key in text
        key.length <= 2 -> key in tokens
        else -> tokens.any { it.startsWith(key) }
    }

    fun make(command: String): Bitmap {
        val text = command.lowercase()
        val tokens = text.split(Regex("[^\\p{L}-]+")).filter { it.isNotEmpty() }
        val wanted = mutableMapOf<String, MutableList<String>>()
        words.forEach { w ->
            if (w.getJSONArray("words").strings().any { matches(text, tokens, it) })
                w.getJSONArray("use").objects().forEach {
                    wanted.getOrPut(it.getString("part")) { mutableListOf() }.add(it.getString("tag"))
                }
        }
        val rnd = Random(System.nanoTime() xor text.hashCode().toLong())
        fun pick(kind: String): JSONObject {
            var list = parts.getValue(kind)
            wanted[kind]?.forEach { tag ->
                val next = list.filter { tag in it.getJSONArray("tags").strings() }
                if (next.isNotEmpty()) list = next
            }
            return list.random(rnd)
        }

        val color = pick("colors")
        val fixed = layout.getJSONObject("fixedColors")
        fun rgb(n: String) = Color.parseColor(if (color.has(n)) color.getString(n) else fixed.getString(n))

        val box = layout.getJSONArray("canvas")
        val scale = 720f / box.getInt(2)
        val bmp = Bitmap.createBitmap(720, (box.getInt(3) * scale).toInt(), Bitmap.Config.ARGB_8888)
        val canvas = Canvas(bmp)
        canvas.scale(scale, scale)
        canvas.translate(-box.getInt(0).toFloat(), -box.getInt(1).toFloat())
        val paint = Paint(Paint.ANTI_ALIAS_FLAG).apply { strokeCap = Paint.Cap.ROUND; strokeJoin = Paint.Join.ROUND }
        val anchors = layout.getJSONObject("anchors")
        val mirror = layout.getJSONArray("mirrorLeft").strings()

        for (kind in order) {
            if (kind == "tails" && kind !in wanted && rnd.nextFloat() > .3f) continue
            if (kind == "accessories" && kind !in wanted && rnd.nextFloat() > .6f) continue
            val part = pick(kind)
            val a = anchors.getJSONArray(kind)
            val points = if (a.get(0) is JSONArray) List(a.length()) { a.getJSONArray(it) } else listOf(a)
            points.forEachIndexed { i, p ->
                canvas.save()
                canvas.translate(p.getInt(0).toFloat(), p.getInt(1).toFloat())
                if (i == 0 && kind in mirror) canvas.scale(-1f, 1f)
                part.getJSONArray("layers").objects().forEach { l ->
                    val path = PathParser().parsePathString(l.getString("d")).toPath().asAndroidPath()
                    if (l.has("fill")) {
                        paint.style = Paint.Style.FILL; paint.color = rgb(l.getString("fill"))
                        canvas.drawPath(path, paint)
                    }
                    val stroke = if (l.has("stroke")) l.getString("stroke") else if (kind == "heads") "dark" else null
                    if (stroke != null) {
                        paint.style = Paint.Style.STROKE; paint.color = rgb(stroke)
                        paint.strokeWidth = l.optInt("width", 10).toFloat()
                        canvas.drawPath(path, paint)
                    }
                }
                canvas.restore()
            }
        }
        return bmp
    }
}
