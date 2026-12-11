package com.fistfight

import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.max
import kotlin.math.min
import kotlin.math.sin
import kotlin.random.Random

/* ---------- Dünýä ölçegi: ekranyň beýikligi = 1000 birlik ---------- */
const val WORLD_H = 1000f
const val FIGHTER_H = 560f      // gahrymanyň duran boýy (birlik)
const val ATLAS_CELL = 256      // atlasdaky bir kadryň ölçegi (px)
const val ATLAS_COLS = 8
const val ATLAS_STAND_PX = 208f // atlasda duran gahrymanyň boýy (px)

private const val WALK = 430f
private const val JUMP = 1650f
private const val GRAV = 4600f
private const val FALL_T = 0.6f
private const val GET_T = 0.6f

enum class St { Stand, Attack, Hit, Down, Win }
enum class Phase { Start, Fight, End, Over }

class Atk(
    val frames: IntArray, val durs: FloatArray,
    val from: Float, val to: Float,
    val dmg: Float, val x0: Float, val x1: Float, val y0: Float, val y1: Float,
    val stun: Float, val kb: Float, val knock: Boolean = false, val lunge: Float = 0f
) { val total = durs.sum() }

class Spec(
    val name: String, val file: String,
    val idle: IntArray, val run: IntArray,
    val jumpUp: Int, val jumpDown: Int, val land: Int, val crouch: Int, val guard: Int, val air: Int,
    val hit: IntArray, val fall: IntArray, val getup: IntArray,
    val winIntro: IntArray, val winLoop: IntArray,
    val jab: Atk, val kick: Atk, val strong: Atk
)

object Specs {
    val dali = Spec(
        name = "DÄLI DÄDE", file = "dali.webp",
        idle = intArrayOf(0, 1, 2, 1), run = intArrayOf(3, 4, 5, 6, 7),
        jumpUp = 8, jumpDown = 10, land = 11, crouch = 12, guard = 24, air = 23,
        hit = intArrayOf(25, 26, 27), fall = intArrayOf(28, 29, 30, 31, 32),
        getup = intArrayOf(33, 34, 35, 36),
        winIntro = intArrayOf(37, 38, 39), winLoop = intArrayOf(40, 41, 42, 41),
        jab = Atk(intArrayOf(1, 13, 14, 13, 1), floatArrayOf(.05f, .06f, .07f, .06f, .07f),
            .05f, .18f, 6f, 60f, 330f, 300f, 480f, .28f, 90f),
        kick = Atk(intArrayOf(20, 21, 22, 21, 1), floatArrayOf(.08f, .07f, .10f, .07f, .08f),
            .08f, .25f, 9f, 60f, 360f, 120f, 400f, .32f, 160f),
        strong = Atk(intArrayOf(15, 16, 17, 18, 19, 1), floatArrayOf(.10f, .10f, .07f, .08f, .09f, .12f),
            .20f, .36f, 14f, 60f, 400f, 240f, 500f, .5f, 330f, knock = true, lunge = 520f)
    )
    val ayday = Spec(
        name = "AÝDAÝÖZÜŇ", file = "ayday.webp",
        idle = intArrayOf(0, 1, 0, 2), run = intArrayOf(3, 4, 5, 6, 7),
        jumpUp = 8, jumpDown = 9, land = 12, crouch = 12, guard = 24, air = 23,
        hit = intArrayOf(25, 26, 27), fall = intArrayOf(28, 29, 30, 31, 32),
        getup = intArrayOf(33, 34, 35, 36),
        winIntro = intArrayOf(37, 38, 39), winLoop = intArrayOf(40, 41, 42, 41),
        jab = Atk(intArrayOf(0, 13, 14, 13, 0), floatArrayOf(.05f, .06f, .07f, .06f, .07f),
            .05f, .18f, 6f, 60f, 330f, 300f, 480f, .28f, 90f),
        kick = Atk(intArrayOf(20, 21, 22, 21, 0), floatArrayOf(.08f, .07f, .10f, .07f, .08f),
            .08f, .25f, 9f, 60f, 360f, 120f, 400f, .32f, 160f),
        strong = Atk(intArrayOf(15, 16, 17, 18, 19, 0), floatArrayOf(.10f, .10f, .07f, .08f, .09f, .12f),
            .20f, .36f, 14f, 60f, 400f, 240f, 500f, .5f, 330f, knock = true, lunge = 520f)
    )
}

class Fighter(val spec: Spec) {
    var x = 0f; var y = 0f; var vx = 0f; var vy = 0f
    var face = 1
    var hp = 100f; var lagHp = 100f
    var st = St.Stand; var t = 0f; var anim = 0f
    var atk: Atk? = null; var hitDone = false; var airAtk = false
    var stun = 0.3f
    var guard = false; var crouch = false
    var invuln = 0f; var flash = 0f; var landT = 0f

    fun reset(px: Float, f: Int) {
        x = px; y = 0f; vx = 0f; vy = 0f; face = f; hp = 100f; lagHp = 100f
        st = St.Stand; t = 0f; atk = null; hitDone = false; airAtk = false
        guard = false; crouch = false; invuln = 0f; flash = 0f; landT = 0f
    }

    /** Atlasdaky kadr belgisi */
    fun frame(): Int {
        val s = spec
        return when (st) {
            St.Stand -> when {
                y > 1f -> if (airAtk) s.air else if (vy > 0f) s.jumpUp else s.jumpDown
                landT > 0f -> s.land
                guard -> s.guard
                crouch -> s.crouch
                abs(vx) > 20f -> s.run[(anim * 12f).toInt() % s.run.size]
                else -> s.idle[(anim * 5.5f).toInt() % s.idle.size]
            }
            St.Attack -> {
                val a = atk ?: return s.idle[0]
                var acc = 0f
                var r = a.frames[a.frames.size - 1]
                for (i in a.frames.indices) { acc += a.durs[i]; if (t < acc) { r = a.frames[i]; break } }
                r
            }
            St.Hit -> s.hit[min(s.hit.size - 1, (t / (stun / s.hit.size)).toInt())]
            St.Down -> {
                val lie = if (hp <= 0f) 1e9f else 0.55f
                when {
                    t < FALL_T -> s.fall[min(3, (t / 0.15f).toInt())]
                    t < FALL_T + lie -> s.fall[4]
                    else -> s.getup[min(3, ((t - FALL_T - lie) / 0.15f).toInt())]
                }
            }
            St.Win -> if (t < 0.5f) s.winIntro[min(s.winIntro.size - 1, (t / 0.17f).toInt())]
            else s.winLoop[((t - 0.5f) * 6.5f).toInt() % s.winLoop.size]
        }
    }
}

class Ctl {
    var mx = 0f; var jump = false; var crouch = false; var block = false
    var jab = false; var kick = false; var strong = false
    fun clearAtk() { jab = false; kick = false; strong = false }
    fun wantsAtk() = jab || kick || strong
}

/** Ekrandan gelýän dolandyryş (buferli basyşlar) */
class Input {
    var mx = 0f; var my = 0f; var block = false
    var jabB = 0f; var kickB = 0f; var strongB = 0f
}

class Fx(
    var x: Float, var y: Float, var vx: Float, var vy: Float,
    var life: Float, val max: Float, val kind: Int, val text: String = "", val big: Boolean = false
)

class Game(playerSpec: Spec, aiSpec: Spec, val worldW: Float) {
    val p = Fighter(playerSpec)
    val e = Fighter(aiSpec)
    val input = Input()
    val fx = ArrayList<Fx>()

    var phase = Phase.Start; var bannerT = 0f
    var round = 1; var pWins = 0; var eWins = 0
    var timer = 60f
    var shake = 0f; var hitStop = 0f; var slowT = 0f
    /** Ses wakasy: "punch", "kick", "ko" we ş.m. (UI tarapy çalýar) */
    var sfx: (String) -> Unit = {}
    private var sndRound = false; private var sndFight = false
    private var endTitle = ""; private var endWinner = ""

    init { startRound() }

    private fun startRound() {
        p.reset(worldW / 2f - 340f, 1); e.reset(worldW / 2f + 340f, -1)
        timer = 60f; phase = Phase.Start; bannerT = 0f; fx.clear()
        aiThink = 0.6f; aiBlockT = 0f; aiSeen = false
        sndRound = false; sndFight = false
    }

    fun bannerText(): String = when (phase) {
        Phase.Start -> if (bannerT < 1.1f) "RAUNT $round" else "URUŞ!"
        Phase.Fight -> if (bannerT < 0.5f) "URUŞ!" else ""
        Phase.End -> if (bannerT < 1.4f) endTitle else endWinner
        Phase.Over -> endWinner
    }

    fun playerWonMatch() = pWins > eWins

    /* ---------------------------- esasy täzeleme ---------------------------- */
    fun update(raw: Float) {
        var dt = min(raw, 0.034f)
        updateFx(dt)
        if (shake > 0f) shake = max(0f, shake - 60f * dt)
        if (hitStop > 0f) { hitStop -= dt; return }
        if (slowT > 0f) { slowT -= dt; dt *= 0.35f }
        bannerT += dt
        when (phase) {
            Phase.Start -> {
                step(p, e, Ctl(), dt); step(e, p, Ctl(), dt)
                if (!sndRound) { sndRound = true; sfx("round") }
                if (!sndFight && bannerT >= 1.1f) { sndFight = true; sfx("fight") }
                if (bannerT > 2.0f) { phase = Phase.Fight; bannerT = 0f }
            }
            Phase.Fight -> {
                timer -= dt
                val pc = playerCtl(dt)
                aiUpdate(dt)
                step(p, e, pc, dt)
                step(e, p, ai, dt)
                if (!pc.wantsAtk()) { input.jabB = 0f; input.kickB = 0f; input.strongB = 0f }
                resolve(p, e); resolve(e, p)
                pushApart()
                if (p.hp <= 0f || e.hp <= 0f || timer <= 0f) endRound()
            }
            Phase.End, Phase.Over -> {
                step(p, e, Ctl(), dt); step(e, p, Ctl(), dt)
                if (phase == Phase.End) {
                    if (bannerT > 1.3f) {
                        val w = winner()
                        if (w != null && w.st != St.Win && w.st != St.Down && w.hp > 0f) { w.st = St.Win; w.t = 0f; w.vx = 0f; sfx(if (w === p) "win" else "lose") }
                    }
                    if (bannerT > 3.6f) {
                        if (pWins >= 2 || eWins >= 2) phase = Phase.Over else { round++; startRound() }
                    }
                }
            }
        }
        p.lagHp = max(p.hp, p.lagHp - 30f * dt)
        e.lagHp = max(e.hp, e.lagHp - 30f * dt)
    }

    private fun winner(): Fighter? = when {
        p.hp > e.hp -> p
        e.hp > p.hp -> e
        else -> null
    }

    private fun endRound() {
        phase = Phase.End; bannerT = 0f
        val ko = p.hp <= 0f || e.hp <= 0f
        endTitle = if (ko) "K.O.!" else "WAGT GEÇDI"
        if (ko) { slowT = 0.9f; shake = 20f; sfx("ko") } else sfx("timeup")
        val w = winner()
        if (w == null) endWinner = "DÖWÜŞIK!"
        else {
            endWinner = w.spec.name + " ÝEŇDI!"
            if (w === p) pWins++ else eWins++
        }
        p.guard = false; e.guard = false; p.crouch = false; e.crouch = false
    }

    /* ---------------------------- dolandyryş ---------------------------- */
    private fun playerCtl(dt: Float): Ctl {
        val c = Ctl(); val i = input
        c.mx = if (abs(i.mx) < 0.25f) 0f else if (i.mx > 0) 1f else -1f
        c.jump = i.my < -0.55f; c.crouch = i.my > 0.55f; c.block = i.block
        c.jab = i.jabB > 0f; c.kick = i.kickB > 0f; c.strong = i.strongB > 0f
        i.jabB = max(0f, i.jabB - dt); i.kickB = max(0f, i.kickB - dt); i.strongB = max(0f, i.strongB - dt)
        return c
    }

    private val ai = Ctl()
    private var aiThink = 0f; private var aiBlockT = 0f; private var aiSeen = false

    private fun aiUpdate(dt: Float) {
        val c = ai
        c.clearAtk(); c.jump = false
        aiThink -= dt
        if (aiBlockT > 0f) { aiBlockT -= dt; if (aiBlockT <= 0f) c.block = false }
        val dist = abs(p.x - e.x); val dir = if (p.x >= e.x) 1f else -1f
        // oýunçy urmaga başlanda: goranmak ýa-da eglip geçmek
        if (p.st == St.Attack) {
            if (!aiSeen && dist < 480f && e.st == St.Stand) {
                aiSeen = true
                val r = Random.nextFloat(); val skill = min(0.7f, 0.3f + 0.1f * round)
                if (r < skill) { c.block = true; aiBlockT = 0.45f; c.mx = 0f }
                else if (r < skill + 0.15f) { c.crouch = true; aiThink = 0.35f }
            }
        } else aiSeen = false
        if (aiThink <= 0f && e.st == St.Stand) {
            aiThink = 0.10f + Random.nextFloat() * 0.22f
            c.mx = 0f; c.crouch = false
            if (aiBlockT <= 0f) c.block = false
            val r = Random.nextFloat()
            when {
                dist > 480f -> { c.mx = dir; if (r < 0.07f) c.jump = true }
                dist > 350f -> when {
                    r < 0.55f -> c.mx = dir
                    r < 0.70f -> c.strong = true
                    r < 0.80f -> c.kick = true
                }
                dist > 230f -> when {
                    r < 0.28f -> c.jab = true
                    r < 0.50f -> c.kick = true
                    r < 0.62f -> c.strong = true
                    r < 0.80f -> c.mx = -dir * 0.9f
                    else -> c.mx = dir
                }
                else -> when {
                    r < 0.35f -> c.jab = true
                    r < 0.55f -> c.kick = true
                    r < 0.68f -> c.strong = true
                    r < 0.82f -> c.mx = -dir
                    r < 0.90f -> { c.block = true; aiBlockT = 0.4f }
                    else -> c.crouch = true
                }
            }
        }
    }

    /* ---------------------------- gahryman fizikasy ---------------------------- */
    private fun step(f: Fighter, o: Fighter, c: Ctl, dt: Float) {
        f.anim += dt
        if (f.flash > 0f) f.flash -= dt
        if (f.invuln > 0f) f.invuln -= dt
        if (f.y > 0f || f.vy > 0f) {
            f.vy -= GRAV * dt; f.y += f.vy * dt
            if (f.y <= 0f) {
                if (f.vy < -600f) { dust(f.x, 0f); if (f.st != St.Down) sfx("land") }
                if (f.st == St.Down) sfx("fall")
                f.y = 0f; f.vy = 0f; f.airAtk = false
                if (f.st == St.Stand) f.landT = 0.1f
            }
        }
        when (f.st) {
            St.Stand -> {
                if (f.y <= 0f) {
                    if (f.landT > 0f) f.landT -= dt
                    f.face = if (o.x >= f.x) 1 else -1
                    f.guard = c.block; f.crouch = c.crouch && !c.block
                    val free = !f.guard && !f.crouch && f.landT <= 0f
                    f.vx = if (free) c.mx * WALK else 0f
                    if (c.jump && free) { f.vy = JUMP; f.vx = c.mx * WALK * 1.15f; dust(f.x, 0f); sfx("jump") }
                    else if (c.wantsAtk() && !f.guard) {
                        val a = if (c.strong) f.spec.strong else if (c.kick) f.spec.kick else f.spec.jab
                        f.st = St.Attack; f.t = 0f; f.atk = a; f.hitDone = false; f.vx = 0f
                        f.crouch = false; c.clearAtk(); sfx("swing")
                    }
                } else {
                    f.guard = false; f.crouch = false
                    f.vx += (c.mx * WALK - f.vx) * min(1f, 4f * dt)
                    if (c.wantsAtk() && !f.airAtk) { f.airAtk = true; f.hitDone = false; c.clearAtk(); sfx("swing") }
                }
            }
            St.Attack -> {
                val a = f.atk
                f.t += dt
                if (a == null || f.t >= a.total) { f.st = St.Stand; f.atk = null; f.t = 0f }
                else f.vx = if (f.t >= a.from && f.t <= a.to) f.face * a.lunge else 0f
            }
            St.Hit -> {
                f.t += dt; f.vx /= (1f + 7f * dt)
                if (f.t >= f.stun) { f.st = St.Stand; f.t = 0f }
            }
            St.Down -> {
                f.t += dt; f.vx /= (1f + 6f * dt)
                val lie = if (f.hp <= 0f) 1e9f else 0.55f
                if (f.t >= FALL_T + lie + GET_T) { f.st = St.Stand; f.t = 0f; f.invuln = 0.4f; sfx("getup") }
            }
            St.Win -> { f.t += dt; f.vx = 0f }
        }
        f.x = min(worldW - 150f, max(150f, f.x + f.vx * dt))
    }

    private fun pushApart() {
        val d = abs(p.x - e.x)
        if (d < 170f && p.y < 40f && e.y < 40f && p.st != St.Down && e.st != St.Down) {
            val push = (170f - d) / 2f; val dir = if (p.x <= e.x) -1f else 1f
            p.x = min(worldW - 150f, max(150f, p.x + dir * push))
            e.x = min(worldW - 150f, max(150f, e.x - dir * push))
        }
    }

    /* ---------------------------- urgy barlagy ---------------------------- */
    private fun resolve(a: Fighter, d: Fighter) {
        if (a.hitDone) return
        var x0 = 40f; var x1 = 300f; var y0 = 0f; var y1 = 420f
        var dmg = 8f; var stun = 0.3f; var kb = 140f; var knock = false
        val at = a.atk
        when {
            a.st == St.Attack && at != null && a.t >= at.from && a.t <= at.to -> {
                x0 = at.x0; x1 = at.x1; y0 = at.y0; y1 = at.y1
                dmg = at.dmg; stun = at.stun; kb = at.kb; knock = at.knock
            }
            a.st == St.Stand && a.airAtk && a.y > 0f -> {}
            else -> return
        }
        if (d.invuln > 0f || d.st == St.Down || d.st == St.Win) return
        val ax0 = a.x + a.face * x0; val ax1 = a.x + a.face * x1
        val lo = min(ax0, ax1); val hi = max(ax0, ax1)
        val topD = d.y + (if (d.crouch && d.y <= 0f) 300f else 540f)
        if (hi < d.x - 80f || lo > d.x + 80f) return
        if (a.y + y1 < d.y || a.y + y0 > topD) return
        a.hitDone = true
        val blocked = d.guard && d.st == St.Stand && d.y <= 0f && d.face == -a.face
        val cx = d.x - a.face * 30f
        val cy = min(d.y + 480f, max(d.y + 120f, a.y + (y0 + y1) / 2f))
        val big = knock
        if (blocked) {
            d.hp -= dmg * 0.12f; d.vx = a.face * kb * 0.7f; d.flash = 0.05f
            burst(cx, cy, false, true); hitStop = 0.04f; shake = max(shake, 4f)
            sfx("block")
            text(cx, cy + 90f, "GORAG", false)
        } else {
            d.hp -= dmg; d.flash = 0.12f
            if (d.st == St.Attack) { d.atk = null }
            d.airAtk = false; d.guard = false; d.crouch = false
            if (knock || d.hp <= 0f) {
                d.st = St.Down; d.t = 0f; d.vx = a.face * kb * 1.3f; d.vy = 420f; d.y = max(d.y, 1f)
            } else {
                d.st = St.Hit; d.t = 0f; d.stun = stun; d.vx = a.face * kb
            }
            burst(cx, cy, big, false)
            sfx(if (at == null) "punch" else if (at === a.spec.strong) "strong" else if (at === a.spec.kick) "kick" else "punch")
            text(cx, cy + 110f, "-" + dmg.toInt(), big)
            hitStop = if (big) 0.10f else 0.055f
            shake = max(shake, if (big) 22f else 9f)
        }
    }

    /* ---------------------------- effektler ---------------------------- */
    private fun burst(x: Float, y: Float, big: Boolean, block: Boolean) {
        fx.add(Fx(x, y, 0f, 0f, 0.22f, 0.22f, if (block) 3 else 0, "", big))
        repeat(if (big) 10 else 6) {
            val ang = Random.nextFloat() * 6.2832f; val s = 300f + Random.nextFloat() * 600f
            fx.add(Fx(x, y, cos(ang) * s, sin(ang) * s, 0.35f, 0.35f, 2))
        }
    }

    private fun dust(x: Float, y: Float) {
        repeat(4) {
            val s = (Random.nextFloat() - 0.5f) * 500f
            fx.add(Fx(x, y + 10f, s, 80f + Random.nextFloat() * 120f, 0.4f, 0.4f, 4))
        }
    }

    private fun text(x: Float, y: Float, s: String, big: Boolean) {
        fx.add(Fx(x, y, 0f, 220f, 0.7f, 0.7f, 1, s, big))
    }

    private fun updateFx(dt: Float) {
        var i = 0
        while (i < fx.size) {
            val f = fx[i]
            f.life -= dt
            if (f.life <= 0f) { fx.removeAt(i); continue }
            f.x += f.vx * dt; f.y += f.vy * dt
            if (f.kind == 2) { f.vx *= 0.93f; f.vy *= 0.93f }
            i++
        }
    }
}
