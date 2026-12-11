package com.fistfight

import android.content.Context
import android.graphics.BitmapFactory
import android.os.Bundle
import android.view.WindowManager
import androidx.activity.ComponentActivity
import androidx.activity.compose.BackHandler
import androidx.activity.compose.setContent
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.gestures.drag
import androidx.compose.foundation.gestures.waitForUpOrCancellation
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.FilterQuality
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.Shadow
import androidx.compose.ui.graphics.TransformOrigin
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.withTransform
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.TextMeasurer
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.drawText
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.view.WindowCompat
import androidx.core.view.WindowInsetsCompat
import androidx.core.view.WindowInsetsControllerCompat
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.ceil
import kotlin.math.cos
import kotlin.math.max
import kotlin.math.min
import kotlin.math.roundToInt
import kotlin.math.sin
import kotlin.random.Random

private val Gold = Color(0xFFFFC857)

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        WindowCompat.setDecorFitsSystemWindows(window, false)
        val lp = window.attributes
        lp.layoutInDisplayCutoutMode = WindowManager.LayoutParams.LAYOUT_IN_DISPLAY_CUTOUT_MODE_SHORT_EDGES
        window.attributes = lp
        window.addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
        WindowInsetsControllerCompat(window, window.decorView).apply {
            systemBarsBehavior = WindowInsetsControllerCompat.BEHAVIOR_SHOW_TRANSIENT_BARS_BY_SWIPE
            hide(WindowInsetsCompat.Type.systemBars())
        }
        Snd.init(this)
        setContent { App() }
    }

    override fun onPause() { super.onPause(); Snd.pause() }
    override fun onResume() { super.onResume(); Snd.resume() }
}

class Assets(
    val arena: ImageBitmap, val dali: ImageBitmap, val ayday: ImageBitmap,
    val introAyday: ImageBitmap, val introDali: ImageBitmap
)

private fun load(ctx: Context, name: String): ImageBitmap =
    ctx.assets.open(name).use { BitmapFactory.decodeStream(it)!!.asImageBitmap() }

private fun loadAssets(ctx: Context) = Assets(
    load(ctx, "arena.webp"), load(ctx, "dali.webp"), load(ctx, "ayday.webp"),
    load(ctx, "intro_ayday.webp"), load(ctx, "intro_dali.webp")
)

@Composable
fun App() {
    val ctx = LocalContext.current
    val assets by produceState<Assets?>(null) { value = withContext(Dispatchers.Default) { loadAssets(ctx) } }
    MaterialTheme(colorScheme = darkColorScheme(primary = Gold)) {
        Box(Modifier.fillMaxSize().background(Color.Black)) {
            val a = assets
            if (a == null) {
                CircularProgressIndicator(Modifier.align(Alignment.Center), color = Gold)
            } else {
                var pick by remember { mutableStateOf<Boolean?>(null) } // true = Däli Däde
                val choice = pick
                LaunchedEffect(choice) { Snd.music(if (choice == null) "menu_music" else "fight_music") }
                if (choice == null) IntroScreen(a) { pick = it }
                else FightScreen(a, choice) { pick = null }
            }
        }
    }
}

/* ================================ GIRIŞ EKRANY ================================ */

@Composable
fun IntroScreen(a: Assets, onPick: (Boolean) -> Unit) {
    BoxWithConstraints(Modifier.fillMaxSize().background(Color.Black)) {
        val figH = maxHeight * 0.84f
        val wA = figH * (a.introAyday.width.toFloat() / a.introAyday.height)
        val wD = figH * (a.introDali.width.toFloat() / a.introDali.height)
        val inf = rememberInfiniteTransition(label = "intro")
        val sway by inf.animateFloat(
            0f, 1f, infiniteRepeatable(tween(950, easing = FastOutSlowInEasing), RepeatMode.Reverse), label = "sway"
        )
        val bob by inf.animateFloat(
            0f, 1f, infiniteRepeatable(tween(480, easing = FastOutSlowInEasing), RepeatMode.Reverse), label = "bob"
        )
        val riseA = remember { Animatable(0f) }
        val riseD = remember { Animatable(0f) }
        LaunchedEffect(Unit) {
            launch { riseA.animateTo(1f, tween(950, easing = FastOutSlowInEasing)) }
            launch { delay(280); riseD.animateTo(1f, tween(950, easing = FastOutSlowInEasing)) }
        }
        Row(
            Modifier.fillMaxSize(), horizontalArrangement = Arrangement.Center, verticalAlignment = Alignment.Bottom
        ) {
            // Aýdaýözüň (çepde): öňe urýar, yzyna çekilýär
            Image(
                a.introAyday, null,
                Modifier.size(wA, figH).graphicsLayer {
                    translationY = (1f - riseA.value) * size.height * 1.08f - bob * 7.dp.toPx()
                    translationX = (sway * 30.dp.toPx() - 6.dp.toPx()) * riseA.value
                    rotationZ = (sway * 2.6f - 1f) * riseA.value
                    transformOrigin = TransformOrigin(0.5f, 1f)
                    scaleY = 1f + 0.015f * sway
                },
                contentScale = ContentScale.Fit, filterQuality = FilterQuality.Medium
            )
            Spacer(Modifier.width(6.dp))
            // Däli Däde (sagda): garşy tarapa çalyşyp urýar
            Image(
                a.introDali, null,
                Modifier.size(wD, figH).graphicsLayer {
                    translationY = (1f - riseD.value) * size.height * 1.08f - (1f - bob) * 7.dp.toPx()
                    translationX = (-(1f - sway) * 30.dp.toPx() + 6.dp.toPx()) * riseD.value
                    rotationZ = -((1f - sway) * 2.6f - 1f) * riseD.value
                    transformOrigin = TransformOrigin(0.5f, 1f)
                    scaleY = 1f + 0.015f * (1f - sway)
                },
                contentScale = ContentScale.Fit, filterQuality = FilterQuality.Medium
            )
        }
        Column(
            Modifier.align(Alignment.TopCenter).windowInsetsPadding(WindowInsets.safeDrawing).padding(top = 6.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Text(
                "DÄLI DÄDE  VS  AÝDAÝÖZÜŇ", color = Gold, fontSize = 26.sp, fontWeight = FontWeight.Black,
                letterSpacing = 2.sp, textAlign = TextAlign.Center,
                style = TextStyle(shadow = Shadow(Color.Black, Offset(3f, 3f), 8f))
            )
            Text("Gahrymanyňy saýla", color = Color.White.copy(alpha = 0.75f), fontSize = 13.sp)
        }
        Row(
            Modifier.align(Alignment.BottomCenter).windowInsetsPadding(WindowInsets.safeDrawing).padding(bottom = 14.dp),
            horizontalArrangement = Arrangement.spacedBy(28.dp)
        ) {
            Button(
                onClick = { Snd.play("start"); onPick(false) },
                colors = ButtonDefaults.buttonColors(containerColor = Color(0xFF111111), contentColor = Color.White),
                border = BorderStroke(2.dp, Color.White), shape = RoundedCornerShape(50)
            ) { Text("AÝDAÝÖZÜŇ", fontWeight = FontWeight.Bold) }
            Button(
                onClick = { Snd.play("start"); onPick(true) },
                colors = ButtonDefaults.buttonColors(containerColor = Color.White, contentColor = Color.Black),
                border = BorderStroke(2.dp, Color(0xFF111111)), shape = RoundedCornerShape(50)
            ) { Text("DÄLI DÄDE", fontWeight = FontWeight.Bold) }
        }
    }
}

/* ================================ SÖWEŞ EKRANY ================================ */

@Composable
fun FightScreen(a: Assets, asDali: Boolean, onExit: () -> Unit) {
    BoxWithConstraints(Modifier.fillMaxSize()) {
        val wPx = constraints.maxWidth.toFloat()
        val hPx = constraints.maxHeight.toFloat()
        var restart by remember { mutableIntStateOf(0) }
        val game = remember(restart) {
            Game(
                if (asDali) Specs.dali else Specs.ayday,
                if (asDali) Specs.ayday else Specs.dali,
                WORLD_H * wPx / hPx
            ).also { it.sfx = { n -> Snd.play(n) } }
        }
        var tick by remember { mutableIntStateOf(0) }
        var paused by remember { mutableStateOf(false) }
        var over by remember(restart) { mutableStateOf(false) }
        val tm = rememberTextMeasurer()

        BackHandler(enabled = !paused) { paused = true; releaseInput(game) }

        LaunchedEffect(game) {
            var last = 0L
            while (true) {
                withFrameNanos { now ->
                    if (last != 0L && !paused) game.update((now - last) / 1_000_000_000f)
                    last = now
                    tick++
                    if (game.phase == Phase.Over && !over) over = true
                }
            }
        }

        Canvas(Modifier.fillMaxSize()) {
            tick // her kadrda täzeden çyz
            drawGame(game, a, tm)
        }

        if (!paused && !over) {
            Box(
                Modifier.fillMaxSize().windowInsetsPadding(WindowInsets.safeDrawing)
                    .padding(horizontal = 22.dp, vertical = 14.dp)
            ) {
                Joystick(Modifier.align(Alignment.BottomStart).size(150.dp)) { x, y ->
                    game.input.mx = x; game.input.my = y
                }
                Column(
                    Modifier.align(Alignment.BottomEnd),
                    horizontalAlignment = Alignment.End, verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Row(Modifier.padding(end = 40.dp), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                        ActBtn("🛡️", "Gorag", Color(0xFF1E88E5), { game.input.block = true }, { game.input.block = false })
                        ActBtn("💥", "Güýçli", Color(0xFF8E24AA), { game.input.strongB = 0.22f }, {})
                    }
                    Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                        ActBtn("🦵", "Depgi", Color(0xFFF57C00), { game.input.kickB = 0.22f }, {})
                        ActBtn("👊", "Ýumruk", Color(0xFFE53935), { game.input.jabB = 0.22f }, {})
                    }
                }
                OutlinedButton(
                    onClick = { Snd.play("click"); paused = true; releaseInput(game) },
                    modifier = Modifier.align(Alignment.TopCenter).padding(top = 40.dp),
                    contentPadding = PaddingValues(horizontal = 14.dp, vertical = 0.dp),
                    colors = ButtonDefaults.outlinedButtonColors(contentColor = Color.White.copy(alpha = 0.8f))
                ) { Text("II  MENÝU", fontSize = 11.sp) }
            }
        }

        if (paused) {
            Overlay(
                "PAUZA", "", "DOWAM ET", { paused = false }, "MENÝU", onExit
            )
        } else if (over) {
            val won = game.playerWonMatch()
            Overlay(
                if (won) "SEN ÝEŇDIŇ!" else "SEN ÝEŇILDIŇ", "${game.pWins} : ${game.eWins}",
                "TÄZEDEN", { restart++ }, "MENÝU", onExit
            )
        }
    }
}

private fun releaseInput(g: Game) {
    g.input.mx = 0f; g.input.my = 0f; g.input.block = false
}

@Composable
private fun Overlay(
    title: String, sub: String, primary: String, onPrimary: () -> Unit, secondary: String, onSecondary: () -> Unit
) {
    Box(
        Modifier.fillMaxSize().background(Color(0xB3000000)).pointerInput(Unit) { },
        contentAlignment = Alignment.Center
    ) {
        Card(colors = CardDefaults.cardColors(containerColor = Color(0xFF1B1B1F))) {
            Column(Modifier.padding(horizontal = 36.dp, vertical = 22.dp), horizontalAlignment = Alignment.CenterHorizontally) {
                Text(title, color = Gold, fontSize = 30.sp, fontWeight = FontWeight.Black)
                if (sub.isNotEmpty()) Text(sub, color = Color.White, fontSize = 22.sp, fontWeight = FontWeight.Bold)
                Spacer(Modifier.height(16.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(14.dp)) {
                    Button(onClick = { Snd.play("click"); onPrimary() }) { Text(primary, fontWeight = FontWeight.Bold) }
                    OutlinedButton(onClick = { Snd.play("click"); onSecondary() }) { Text(secondary) }
                }
            }
        }
    }
}

/* ================================ DOLANDYRYŞ ================================ */

@Composable
fun Joystick(modifier: Modifier, onChange: (Float, Float) -> Unit) {
    val cb by rememberUpdatedState(onChange)
    var knob by remember { mutableStateOf(Offset.Zero) }
    Canvas(
        modifier.pointerInput(Unit) {
            awaitEachGesture {
                val down = awaitFirstDown()
                val r = size.width / 2f
                val c = Offset(r, r)
                fun upd(p: Offset) {
                    var v = (p - c) / r
                    val l = v.getDistance()
                    if (l > 1f) v /= l
                    knob = v
                    cb(v.x, v.y)
                }
                upd(down.position)
                drag(down.id) { ch -> upd(ch.position); ch.consume() }
                knob = Offset.Zero
                cb(0f, 0f)
            }
        }
    ) {
        val r = size.minDimension / 2f
        drawCircle(Color.White.copy(alpha = 0.10f), r)
        drawCircle(Color.White.copy(alpha = 0.45f), r - 2f, style = Stroke(3.dp.toPx()))
        drawLine(Color.White.copy(alpha = 0.18f), Offset(r * 0.25f, r), Offset(r * 1.75f, r), 2.dp.toPx())
        drawLine(Color.White.copy(alpha = 0.18f), Offset(r, r * 0.25f), Offset(r, r * 1.75f), 2.dp.toPx())
        val k = Offset(r + knob.x * r * 0.55f, r + knob.y * r * 0.55f)
        drawCircle(Color.White.copy(alpha = 0.45f), r * 0.40f, k)
        drawCircle(Color.White.copy(alpha = 0.85f), r * 0.40f, k, style = Stroke(3.dp.toPx()))
    }
}

@Composable
fun ActBtn(icon: String, label: String, color: Color, onDown: () -> Unit, onUp: () -> Unit) {
    val down by rememberUpdatedState(onDown)
    val up by rememberUpdatedState(onUp)
    var pressed by remember { mutableStateOf(false) }
    Box(
        Modifier.size(68.dp).clip(CircleShape)
            .background(color.copy(alpha = if (pressed) 0.95f else 0.55f))
            .border(3.dp, Color.White.copy(alpha = 0.75f), CircleShape)
            .pointerInput(Unit) {
                awaitEachGesture {
                    awaitFirstDown()
                    pressed = true; down()
                    waitForUpOrCancellation()
                    pressed = false; up()
                }
            },
        contentAlignment = Alignment.Center
    ) {
        Column(horizontalAlignment = Alignment.CenterHorizontally) {
            Text(icon, fontSize = 22.sp)
            Text(label, color = Color.White, fontSize = 9.sp, fontWeight = FontWeight.Bold)
        }
    }
}

/* ================================ ÇYZGY ================================ */

private fun DrawScope.drawGame(g: Game, a: Assets, tm: TextMeasurer) {
    val w = size.width; val h = size.height; val s = h / WORLD_H
    // fon: ekrany doly örtýär, aşagy bilen deňleşýär
    val bw = a.arena.width.toFloat(); val bh = a.arena.height.toFloat()
    val sc = max(w / bw, h / bh) * 1.06f
    val dw = bw * sc; val dh = bh * sc
    val top = h - dh + 0.03f * dh
    val ground = top + 0.91f * dh
    val shx = if (g.shake > 0f) (Random.nextFloat() - 0.5f) * g.shake * s * 1.6f else 0f
    val shy = if (g.shake > 0f) (Random.nextFloat() - 0.5f) * g.shake * s * 1.6f else 0f
    withTransform({ translate(shx, shy) }) {
        drawImage(
            a.arena,
            dstOffset = IntOffset(((w - dw) / 2f).roundToInt(), top.roundToInt()),
            dstSize = IntSize(dw.roundToInt(), dh.roundToInt()),
            filterQuality = FilterQuality.Medium
        )
        val pImg = if (g.p.spec === Specs.dali) a.dali else a.ayday
        val eImg = if (g.e.spec === Specs.dali) a.dali else a.ayday
        // kim ýokarda bolsa şol soňra çyzylýar
        if (g.p.st == St.Attack || g.p.st == St.Win) {
            drawFighter(g.e, eImg, s, ground); drawFighter(g.p, pImg, s, ground)
        } else {
            drawFighter(g.p, pImg, s, ground); drawFighter(g.e, eImg, s, ground)
        }
        drawFx(g, s, ground, tm)
    }
    drawHud(g, tm)
}

private fun DrawScope.drawFighter(f: Fighter, img: ImageBitmap, s: Float, ground: Float) {
    val idx = f.frame()
    val col = idx % ATLAS_COLS; val row = idx / ATLAS_COLS
    val dsc = FIGHTER_H * s / ATLAS_STAND_PX
    val ds = ATLAS_CELL * dsc
    val feet = ground - f.y * s
    val px = f.x * s
    val shadow = 1f - min(1f, f.y / 450f)
    drawOval(
        Color.Black.copy(alpha = 0.38f * shadow),
        Offset(px - 120f * s, ground - 16f * s), Size(240f * s, 32f * s)
    )
    val breathe = if (f.st == St.Stand && f.y <= 0f && abs(f.vx) < 20f && !f.guard && !f.crouch)
        1f + 0.014f * sin(f.anim * 5f) else 1f
    // ýeňiş kadrlarynda tagtadaky ýazgy tersine bolmasyn diýip aýna ýasamaýarys
    val flip = if (f.st == St.Win) 1f else f.face.toFloat()
    // urgy degende ak reňk ýerine ýuwaşja yza serpilýär
    val recoil = -f.face * f.flash * 90f * s
    withTransform({
        translate(px + recoil, feet + 2f * dsc)
        scale(flip, breathe, Offset.Zero)
    }) {
        drawImage(
            img,
            srcOffset = IntOffset(col * ATLAS_CELL, row * ATLAS_CELL),
            srcSize = IntSize(ATLAS_CELL, ATLAS_CELL),
            dstOffset = IntOffset((-ds / 2f).roundToInt(), (-ds).roundToInt()),
            dstSize = IntSize(ds.roundToInt(), ds.roundToInt()),
            filterQuality = FilterQuality.Medium
        )
    }
}

private fun DrawScope.drawFx(g: Game, s: Float, ground: Float, tm: TextMeasurer) {
    for (f in g.fx) {
        val p = f.life / f.max
        val cx = f.x * s; val cy = ground - f.y * s
        when (f.kind) {
            0 -> {
                val q = 1f - p
                val r = (if (f.big) 210f else 130f) * s * (0.35f + 0.65f * q)
                for (i in 0 until 8) {
                    val ang = i * (PI / 4).toFloat() + 0.3f
                    drawLine(
                        Color(0xFFFFE082).copy(alpha = p),
                        Offset(cx + cos(ang) * r * 0.45f, cy + sin(ang) * r * 0.45f),
                        Offset(cx + cos(ang) * r, cy + sin(ang) * r),
                        strokeWidth = 12f * s * p + 2f
                    )
                }
                drawCircle(Color.White.copy(alpha = p), r * 0.28f * p + 2f, Offset(cx, cy))
            }
            3 -> drawCircle(
                Color(0xFF4FC3F7).copy(alpha = p), 150f * s * (1.1f - p * 0.6f), Offset(cx, cy),
                style = Stroke(8f * s * p + 1f)
            )
            2 -> drawCircle(Color(0xFFFFB74D).copy(alpha = p), 9f * s * p + 2f, Offset(cx, cy))
            4 -> drawCircle(Color(0xFFD7CCC8).copy(alpha = p * 0.6f), 26f * s * (1.5f - p) + 4f, Offset(cx, cy))
            1 -> {
                val red = f.text.startsWith("-")
                val lay = tm.measure(
                    f.text,
                    TextStyle(
                        fontSize = ((if (f.big) 72f else 50f) * s).toSp(), fontWeight = FontWeight.Black,
                        color = if (red) Color(0xFFFF5252) else Color(0xFF4FC3F7),
                        shadow = Shadow(Color.Black, Offset(3f, 3f), 6f)
                    )
                )
                drawText(
                    lay, topLeft = Offset(cx - lay.size.width / 2f, cy - lay.size.height / 2f),
                    alpha = min(1f, p * 2f)
                )
            }
        }
    }
}

private fun DrawScope.drawHud(g: Game, tm: TextMeasurer) {
    val w = size.width; val h = size.height
    val bw = w * 0.38f; val bh = h * 0.055f; val top = h * 0.035f; val m = w * 0.03f

    fun txt(t: String, px: Float, color: Color, weight: FontWeight = FontWeight.Black) =
        tm.measure(
            t, TextStyle(
                fontSize = px.toSp(), fontWeight = weight, color = color,
                shadow = Shadow(Color.Black, Offset(3f, 3f), 6f)
            )
        )

    fun bar(x: Float, f: Fighter, right: Boolean, wins: Int) {
        val rr = androidx.compose.ui.geometry.CornerRadius(bh * 0.3f)
        drawRoundRect(Color(0xAA000000), Offset(x, top), Size(bw, bh), rr)
        val lag = (f.lagHp / 100f).coerceIn(0f, 1f); val hp = (f.hp / 100f).coerceIn(0f, 1f)
        val col = if (hp > 0.5f) Color(0xFF66BB6A) else if (hp > 0.25f) Color(0xFFFFCA28) else Color(0xFFEF5350)
        fun fill(frac: Float, c: Color) {
            val fw = bw * frac
            drawRoundRect(c, Offset(if (right) x + bw - fw else x, top), Size(fw, bh), rr)
        }
        fill(lag, Color(0xFFFFF59D)); fill(hp, col)
        drawRoundRect(Color.White, Offset(x, top), Size(bw, bh), rr, style = Stroke(2.5f))
        val name = txt(f.spec.name, bh * 0.62f, Color.White)
        val nx = if (right) x + bw - name.size.width - bh * 0.4f else x + bh * 0.4f
        drawText(name, topLeft = Offset(nx, top + (bh - name.size.height) / 2f))
        for (i in 0 until 2) {
            val cx = if (right) x + bw - bh * 0.5f - i * bh * 0.7f else x + bh * 0.5f + i * bh * 0.7f
            val cy = top + bh + bh * 0.5f
            if (i < wins) drawCircle(Gold, bh * 0.22f, Offset(cx, cy))
            else drawCircle(Color.White.copy(alpha = 0.5f), bh * 0.22f, Offset(cx, cy), style = Stroke(2.5f))
        }
    }
    bar(m, g.p, false, g.pWins)
    bar(w - m - bw, g.e, true, g.eWins)

    // sagat
    val tw = w * 0.085f; val th = bh * 1.7f
    drawRoundRect(
        Color(0xCC000000), Offset((w - tw) / 2f, top - bh * 0.1f), Size(tw, th),
        androidx.compose.ui.geometry.CornerRadius(bh * 0.4f)
    )
    val tl = txt(max(0, ceil(g.timer).toInt()).toString(), bh * 1.1f, Gold)
    drawText(tl, topLeft = Offset((w - tl.size.width) / 2f, top - bh * 0.1f + (th - tl.size.height) / 2f))

    // baner
    val bt = g.bannerText()
    if (bt.isNotEmpty()) {
        val k = min(1f, g.bannerT / 0.25f)
        val pop = 0.55f + 0.45f * (1f - (1f - k) * (1f - k))
        val color = when {
            bt.startsWith("RAUNT") -> Color.White
            bt.startsWith("URUŞ") || bt.startsWith("K.O") -> Color(0xFFFF5252)
            else -> Gold
        }
        val big = if (bt.length > 12) h * 0.11f else h * 0.19f
        val lay = txt(bt, big, color)
        withTransform({ scale(pop, pop, Offset(w / 2f, h * 0.36f)) }) {
            drawText(lay, topLeft = Offset((w - lay.size.width) / 2f, h * 0.36f - lay.size.height / 2f))
        }
    }
}
