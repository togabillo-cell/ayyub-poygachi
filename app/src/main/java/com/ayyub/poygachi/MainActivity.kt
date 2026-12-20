package com.ayyub.poygachi

import android.app.Activity
import android.content.Context
import android.graphics.*
import android.media.AudioAttributes
import android.media.AudioFormat
import android.media.AudioTrack
import android.os.Bundle
import android.view.MotionEvent
import android.view.SurfaceHolder
import android.view.SurfaceView
import android.view.View
import android.view.WindowManager
import kotlin.math.*
import kotlin.random.Random

class MainActivity : Activity() {
    private lateinit var gameView: GameView

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        window.addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
        hideSystemUI()
        gameView = GameView(this)
        setContentView(gameView)
    }

    override fun onResume() {
        super.onResume()
        hideSystemUI()
        gameView.resume()
    }

    override fun onPause() {
        super.onPause()
        gameView.pause()
    }

    private fun hideSystemUI() {
        @Suppress("DEPRECATION")
        window.decorView.systemUiVisibility = (
            View.SYSTEM_UI_FLAG_IMMERSIVE_STICKY
                or View.SYSTEM_UI_FLAG_FULLSCREEN
                or View.SYSTEM_UI_FLAG_HIDE_NAVIGATION
                or View.SYSTEM_UI_FLAG_LAYOUT_FULLSCREEN
                or View.SYSTEM_UI_FLAG_LAYOUT_HIDE_NAVIGATION
                or View.SYSTEM_UI_FLAG_LAYOUT_STABLE
            )
    }
}

class SoundEngine {
    private val sampleRate = 22050
    private var playing = false
    private var bgmThread: Thread? = null
    var speedRatio = 0f
    var drifting = false
    var turbo = false
    var inGame = false
    var onFoot = false

    fun start() {
        if (playing) return
        playing = true
        bgmThread = Thread {
            val bufferSize = AudioTrack.getMinBufferSize(
                sampleRate,
                AudioFormat.CHANNEL_OUT_MONO,
                AudioFormat.ENCODING_PCM_16BIT
            )
            val track = AudioTrack.Builder()
                .setAudioAttributes(
                    AudioAttributes.Builder()
                        .setUsage(AudioAttributes.USAGE_GAME)
                        .setContentType(AudioAttributes.CONTENT_TYPE_MUSIC)
                        .build()
                )
                .setAudioFormat(
                    AudioFormat.Builder()
                        .setEncoding(AudioFormat.ENCODING_PCM_16BIT)
                        .setSampleRate(sampleRate)
                        .setChannelMask(AudioFormat.CHANNEL_OUT_MONO)
                        .build()
                )
                .setBufferSizeInBytes(bufferSize)
                .setTransferMode(AudioTrack.MODE_STREAM)
                .build()
            track.play()

            val buf = ShortArray(512)
            var t = 0.0
            val bassNotes = doubleArrayOf(110.0, 110.0, 130.81, 98.0, 110.0, 146.83, 130.81, 98.0)

            while (playing) {
                for (i in buf.indices) {
                    val dt = 1.0 / sampleRate
                    t += dt
                    var s = 0.0

                    if (inGame) {
                        val step = (t * 4.0).toInt()
                        val note = bassNotes[step % bassNotes.size]
                        val env = 1.0 - ((t * 4.0) % 1.0)
                        s += sin(2.0 * PI * note * t) * 0.14 * env
                        if ((step % 2) == 0 && ((t * 4.0) % 1.0) < 0.25) {
                            val kEnv = 1.0 - ((t * 4.0) % 1.0) / 0.25
                            s += sin(2.0 * PI * (55.0 + 90.0 * kEnv) * t) * 0.22 * kEnv
                        }

                        if (!onFoot) {
                            val engFreq = 65.0 + speedRatio * 120.0 + (if (turbo) 45.0 else 0.0)
                            s += (sin(2.0 * PI * engFreq * t) + 0.4 * sin(4.0 * PI * engFreq * t)) * 0.09
                        }

                        if (drifting && !onFoot) {
                            s += (Random.nextDouble() * 2.0 - 1.0) * 0.08 * sin(2.0 * PI * 1800.0 * t)
                        }

                        if (turbo && !onFoot) {
                            s += (Random.nextDouble() * 2.0 - 1.0) * 0.07
                        }
                    } else {
                        val note = bassNotes[((t * 2.0).toInt()) % bassNotes.size] * 2.0
                        s += sin(2.0 * PI * note * t) * 0.05
                    }

                    buf[i] = (s.coerceIn(-1.0, 1.0) * 16000).toInt().toShort()
                }
                track.write(buf, 0, buf.size)
            }
            track.stop()
            track.release()
        }
        bgmThread?.start()
    }

    fun stop() {
        playing = false
        bgmThread?.join(200)
        bgmThread = null
    }

    fun playCrash() {
        Thread {
            val count = sampleRate / 3
            val data = ShortArray(count)
            for (i in 0 until count) {
                val env = 1.0 - i.toDouble() / count
                val noise = (Random.nextDouble() * 2.0 - 1.0) * env
                val boom = sin(2.0 * PI * (60.0 * env + 25.0) * i / sampleRate) * env
                data[i] = ((noise * 0.65 + boom * 0.65).coerceIn(-1.0, 1.0) * 24000).toInt().toShort()
            }
            playOneShot(data)
        }.start()
    }

    fun playJump() {
        Thread {
            val count = sampleRate / 4
            val data = ShortArray(count)
            for (i in 0 until count) {
                val p = i.toDouble() / count
                val freq = 220.0 + 480.0 * p
                val env = 1.0 - p
                data[i] = (sin(2.0 * PI * freq * i / sampleRate) * env * 14000).toInt().toShort()
            }
            playOneShot(data)
        }.start()
    }

    fun playDoor() {
        Thread {
            val count = sampleRate / 8
            val data = ShortArray(count)
            for (i in 0 until count) {
                val p = i.toDouble() / count
                val env = 1.0 - p
                data[i] = (sin(2.0 * PI * (180.0 - 80.0 * p) * i / sampleRate) * env * 18000).toInt().toShort()
            }
            playOneShot(data)
        }.start()
    }

    private fun playOneShot(data: ShortArray) {
        try {
            val t = AudioTrack.Builder()
                .setAudioAttributes(
                    AudioAttributes.Builder()
                        .setUsage(AudioAttributes.USAGE_GAME)
                        .setContentType(AudioAttributes.CONTENT_TYPE_SONIFICATION)
                        .build()
                )
                .setAudioFormat(
                    AudioFormat.Builder()
                        .setEncoding(AudioFormat.ENCODING_PCM_16BIT)
                        .setSampleRate(sampleRate)
                        .setChannelMask(AudioFormat.CHANNEL_OUT_MONO)
                        .build()
                )
                .setBufferSizeInBytes(data.size * 2)
                .setTransferMode(AudioTrack.MODE_STATIC)
                .build()
            t.write(data, 0, data.size)
            t.play()
            Thread.sleep((data.size * 1000L / sampleRate) + 50L)
            t.release()
        } catch (_: Exception) {
        }
    }
}

class GameView(context: Context) : SurfaceView(context), SurfaceHolder.Callback, Runnable {
    private var thread: Thread? = null
    @Volatile
    private var running = false
    private val prefs = context.getSharedPreferences("ayyub_mustafo_prefs", Context.MODE_PRIVATE)
    private val sound = SoundEngine()

    private val paint = Paint(Paint.ANTI_ALIAS_FLAG)
    private var w = 1280f
    private var h = 720f

    private enum class State { MENU, PLAYING, GAME_OVER }
    private var state = State.MENU
    private var driverName = "AYYUBHON"

    private var roadTop = 0f
    private var roadBottom = 0f
    private var roadHeight = 0f
    private val laneCount = 4

    private var carX = 240f
    private var carY = 0f
    private var carSpeed = 380f
    private var carZ = 0f
    private var carVZ = 0f
    private var flipAngle = 0f
    private var driftAngle = 0f
    private var isDrifting = false
    private var isTurbo = false
    private var turboFuel = 100f

    private var onFoot = false
    private var walkerX = 240f
    private var walkerY = 0f
    private var walkPhase = 0f

    private var score = 0f
    private var tricks = 0
    private var highScore = 0
    private var scrollX = 0f
    private var shake = 0f
    private var trafficLightTimer = 0f
    private var trafficLightState = 0

    private val touchMap = HashMap<Int, String>()
    private var btnUp = RectF()
    private var btnDown = RectF()
    private var btnLeft = RectF()
    private var btnRight = RectF()
    private var btnTurbo = RectF()
    private var btnDrift = RectF()
    private var btnJump = RectF()
    private var btnExitEnter = RectF()
    private var btnStart = RectF()
    private var btnDriverA = RectF()
    private var btnDriverM = RectF()
    private var btnRestart = RectF()

    private data class Building(var x: Float, var bw: Float, var bh: Float, var color: Int, var lit: Boolean)
    private data class Ped(var x: Float, var yOffset: Float, var dir: Float, var speed: Float, var shirt: Int, var phase: Float)
    private data class EnemyCar(var x: Float, var lane: Int, var speed: Float, var color: Int, var isRamp: Boolean = false)
    private data class Particle(var x: Float, var y: Float, var vx: Float, var vy: Float, var life: Float, var maxLife: Float, var size: Float, var color: Int)
    private data class Cloud(var x: Float, var y: Float, var s: Float)

    private val buildingsFar = ArrayList<Building>()
    private val buildingsNear = ArrayList<Building>()
    private val peds = ArrayList<Ped>()
    private val enemies = ArrayList<EnemyCar>()
    private val particles = ArrayList<Particle>()
    private val clouds = ArrayList<Cloud>()
    private var spawnTimer = 0f

    init {
        holder.addCallback(this)
        highScore = prefs.getInt("high_score", 0)
        isFocusable = true
    }

    override fun surfaceCreated(holder: SurfaceHolder) {
        w = width.toFloat().coerceAtLeast(1f)
        h = height.toFloat().coerceAtLeast(1f)
        initWorld()
        sound.start()
        resume()
    }

    override fun surfaceChanged(holder: SurfaceHolder, format: Int, width: Int, height: Int) {
        w = width.toFloat().coerceAtLeast(1f)
        h = height.toFloat().coerceAtLeast(1f)
        layoutButtons()
    }

    override fun surfaceDestroyed(holder: SurfaceHolder) {
        pause()
        sound.stop()
    }

    fun resume() {
        if (running) return
        running = true
        thread = Thread(this)
        thread?.start()
    }

    fun pause() {
        running = false
        thread?.join(300)
        thread = null
    }

    private fun initWorld() {
        roadTop = h * 0.44f
        roadBottom = h * 0.86f
        roadHeight = roadBottom - roadTop
        carX = w * 0.22f
        carY = roadTop + roadHeight * 0.5f
        walkerX = carX
        walkerY = carY
        layoutButtons()

        buildingsFar.clear()
        buildingsNear.clear()
        peds.clear()
        clouds.clear()

        var x = 0f
        while (x < w + 600f) {
            val bw = Random.nextFloat() * 90f + 70f
            buildingsFar.add(Building(x, bw, Random.nextFloat() * h * 0.16f + h * 0.12f, Color.rgb(38, 52, 82), Random.nextBoolean()))
            x += bw + 12f
        }
        x = 0f
        while (x < w + 600f) {
            val bw = Random.nextFloat() * 110f + 85f
            val c = arrayOf(
                Color.rgb(66, 82, 110),
                Color.rgb(88, 72, 95),
                Color.rgb(55, 92, 102),
                Color.rgb(102, 84, 72)
            ).random()
            buildingsNear.add(Building(x, bw, Random.nextFloat() * h * 0.2f + h * 0.14f, c, true))
            x += bw + 18f
        }
        for (i in 0..10) {
            peds.add(
                Ped(
                    Random.nextFloat() * w * 1.3f,
                    if (Random.nextBoolean()) -22f else 18f,
                    if (Random.nextBoolean()) 1f else -1f,
                    Random.nextFloat() * 40f + 25f,
                    Color.rgb(Random.nextInt(120, 255), Random.nextInt(90, 230), Random.nextInt(90, 230)),
                    Random.nextFloat() * 6f
                )
            )
        }
        for (i in 0..5) {
            clouds.add(Cloud(Random.nextFloat() * w, Random.nextFloat() * h * 0.22f + 25f, Random.nextFloat() * 0.5f + 0.7f))
        }
    }

    private fun layoutButtons() {
        val b = min(w, h) * 0.125f
        val pad = 18f
        btnLeft.set(pad, h - b - pad, pad + b, h - pad)
        btnRight.set(pad + b + 12f, h - b - pad, pad + 2 * b + 12f, h - pad)
        btnUp.set(pad + b * 0.5f + 6f, h - 2 * b - pad - 12f, pad + b * 1.5f + 6f, h - b - pad - 12f)
        btnDown.set(pad + b * 0.5f + 6f, h - b - pad, pad + b * 1.5f + 6f, h - pad)

        val rx = w - pad - b
        btnTurbo.set(rx, h - b - pad, rx + b, h - pad)
        btnDrift.set(rx - b - 12f, h - b - pad, rx - 12f, h - pad)
        btnJump.set(rx, h - 2 * b - pad - 12f, rx + b, h - b - pad - 12f)
        btnExitEnter.set(rx - b - 12f, h - 2 * b - pad - 12f, rx - 12f, h - b - pad - 12f)

        btnDriverA.set(w * 0.5f - 250f, h * 0.52f, w * 0.5f - 20f, h * 0.64f)
        btnDriverM.set(w * 0.5f + 20f, h * 0.52f, w * 0.5f + 250f, h * 0.64f)
        btnStart.set(w * 0.5f - 170f, h * 0.70f, w * 0.5f + 170f, h * 0.84f)
        btnRestart.set(w * 0.5f - 180f, h * 0.66f, w * 0.5f + 180f, h * 0.80f)
    }

    private fun startGame() {
        state = State.PLAYING
        score = 0f
        tricks = 0
        carSpeed = 420f
        turboFuel = 100f
        carX = w * 0.22f
        carY = roadTop + roadHeight * 0.5f
        carZ = 0f
        carVZ = 0f
        flipAngle = 0f
        onFoot = false
        walkerX = carX
        walkerY = carY
        enemies.clear()
        particles.clear()
        spawnTimer = 0.8f
        shake = 0f
        sound.inGame = true
    }

    override fun run() {
        var lastTime = System.nanoTime()
        while (running) {
            val now = System.nanoTime()
            val dt = ((now - lastTime) / 1_000_000_000f).coerceIn(0f, 0.05f)
            lastTime = now

            update(dt)
            draw()
        }
    }

    private fun update(dt: Float) {
        sound.inGame = (state == State.PLAYING)
        sound.onFoot = onFoot
        if (state != State.PLAYING) {
            scrollX += 60f * dt
            return
        }

        val holdingUp = touchMap.values.contains("UP")
        val holdingDown = touchMap.values.contains("DOWN")
        val holdingLeft = touchMap.values.contains("LEFT")
        val holdingRight = touchMap.values.contains("RIGHT")
        val holdingTurbo = touchMap.values.contains("TURBO")
        val holdingDrift = touchMap.values.contains("DRIFT")

        isTurbo = holdingTurbo && turboFuel > 5f && !onFoot
        isDrifting = holdingDrift && !onFoot && carZ <= 1f

        if (isTurbo) {
            turboFuel = (turboFuel - 35f * dt).coerceAtLeast(0f)
            carSpeed = (carSpeed + 420f * dt).coerceAtMost(1050f)
            shake = max(shake, 4f)
            spawnParticle(carX - 58f, carY + 12f - carZ, -260f, Random.nextFloat() * 40f - 20f, 0.25f, 14f, Color.rgb(0, 195, 255))
        } else {
            turboFuel = (turboFuel + 12f * dt).coerceAtMost(100f)
            val baseSpeed = 420f + min(score * 0.15f, 380f)
            carSpeed += (baseSpeed - carSpeed) * dt * 2f
        }

        val roadMove = if (onFoot) 0f else carSpeed * dt
        scrollX += roadMove
        score += (if (onFoot) 5f else carSpeed * 0.06f) * dt

        trafficLightTimer += dt
        if (trafficLightTimer > 4f) {
            trafficLightTimer = 0f
            trafficLightState = (trafficLightState + 1) % 3
        }

        if (!onFoot) {
            val steer = 340f * dt
            if (holdingUp) carY -= steer
            if (holdingDown) carY += steer
            if (holdingLeft) carX -= steer * 0.7f
            if (holdingRight) carX += steer * 0.8f
            carY = carY.coerceIn(roadTop + 26f, roadBottom - 26f)
            carX = carX.coerceIn(85f, w * 0.55f)

            if (isDrifting) {
                driftAngle = (driftAngle + (18f - driftAngle) * dt * 10f)
                spawnParticle(carX - 45f, carY + 18f, -150f, Random.nextFloat() * 30f - 15f, 0.38f, 12f, Color.argb(180, 230, 230, 230))
                score += 18f * dt
            } else {
                driftAngle *= 0.85f
            }

            if (carZ > 0f || carVZ > 0f) {
                carVZ -= 980f * dt
                carZ += carVZ * dt
                flipAngle += 460f * dt
                if (carZ <= 0f) {
                    carZ = 0f
                    carVZ = 0f
                    flipAngle = 0f
                    tricks++
                    score += 150f
                    shake = 7f
                    for (i in 0..8) {
                        spawnParticle(carX, carY + 15f, Random.nextFloat() * 180f - 90f, Random.nextFloat() * -120f, 0.45f, 10f, Color.YELLOW)
                    }
                }
            }
            walkerX = carX
            walkerY = carY
        } else {
            val ws = 260f * dt
            var moved = false
            if (holdingUp) { walkerY -= ws; moved = true }
            if (holdingDown) { walkerY += ws; moved = true }
            if (holdingLeft) { walkerX -= ws; moved = true }
            if (holdingRight) { walkerX += ws; moved = true }
            walkerY = walkerY.coerceIn(roadTop - 36f, roadBottom + 36f)
            walkerX = walkerX.coerceIn(40f, w - 40f)
            if (moved) walkPhase += dt * 14f
        }

        sound.speedRatio = ((carSpeed - 300f) / 700f).coerceIn(0f, 1f)
        sound.drifting = isDrifting
        sound.turbo = isTurbo

        spawnTimer -= dt
        if (spawnTimer <= 0f) {
            spawnTimer = (1.5f - min(score * 0.0005f, 0.8f)).coerceAtLeast(0.55f)
            val lane = Random.nextInt(laneCount)
            val isRamp = Random.nextFloat() < 0.22f
            val ec = EnemyCar(
                w + 140f,
                lane,
                if (isRamp) 0f else Random.nextFloat() * 130f + 160f,
                Color.rgb(Random.nextInt(80, 240), Random.nextInt(60, 220), Random.nextInt(60, 240)),
                isRamp
            )
            enemies.add(ec)
        }

        val laneH = roadHeight / laneCount
        val it = enemies.iterator()
        while (it.hasNext()) {
            val e = it.next()
            e.x -= (roadMove + e.speed * dt)
            val ey = roadTop + e.lane * laneH + laneH * 0.5f

            if (e.x < -160f) {
                it.remove()
                continue
            }

            if (!onFoot) {
                val dx = abs(carX - e.x)
                val dy = abs(carY - ey)
                if (e.isRamp) {
                    if (dx < 68f && dy < 38f && carZ < 20f) {
                        carVZ = 430f
                        sound.playJump()
                    }
                } else {
                    if (dx < 76f && dy < 36f && carZ < 32f) {
                        sound.playCrash()
                        shake = 22f
                        state = State.GAME_OVER
                        if (score.toInt() > highScore) {
                            highScore = score.toInt()
                            prefs.edit().putInt("high_score", highScore).apply()
                        }
                    }
                }
            }
        }

        for (p in peds) {
            p.x += p.dir * p.speed * dt - roadMove * 0.7f
            p.phase += dt * 8f
            if (p.x < -50f) p.x = w + Random.nextFloat() * 150f
            if (p.x > w + 200f) p.x = -30f
        }

        val pit = particles.iterator()
        while (pit.hasNext()) {
            val p = pit.next()
            p.x += p.vx * dt
            p.y += p.vy * dt
            p.life -= dt
            if (p.life <= 0f) pit.remove()
        }

        if (shake > 0f) shake = (shake - 35f * dt).coerceAtLeast(0f)
    }

    private fun spawnParticle(x: Float, y: Float, vx: Float, vy: Float, life: Float, size: Float, color: Int) {
        if (particles.size < 90) {
            particles.add(Particle(x, y, vx, vy, life, life, size, color))
        }
    }

    private fun draw() {
        val canvas = holder.lockCanvas() ?: return
        try {
            canvas.save()
            if (shake > 0f) {
                canvas.translate(Random.nextFloat() * shake - shake / 2f, Random.nextFloat() * shake - shake / 2f)
            }

            val skyGrad = LinearGradient(0f, 0f, 0f, roadTop, Color.rgb(32, 92, 178), Color.rgb(255, 168, 92), Shader.TileMode.CLAMP)
            paint.shader = skyGrad
            canvas.drawRect(0f, 0f, w, roadTop, paint)
            paint.shader = null

            paint.color = Color.rgb(255, 232, 130)
            canvas.drawCircle(w * 0.78f, roadTop * 0.42f, h * 0.1f, paint)

            paint.color = Color.argb(215, 255, 248, 235)
            for (c in clouds) {
                val cx = ((c.x - scrollX * 0.05f) % (w + 260f) + (w + 260f)) % (w + 260f) - 130f
                canvas.drawCircle(cx, c.y, 28f * c.s, paint)
                canvas.drawCircle(cx + 26f * c.s, c.y - 8f * c.s, 32f * c.s, paint)
                canvas.drawCircle(cx + 56f * c.s, c.y, 24f * c.s, paint)
            }

            drawBuildings(canvas, buildingsFar, scrollX * 0.16f)
            drawBuildings(canvas, buildingsNear, scrollX * 0.36f)

            paint.color = Color.rgb(168, 172, 178)
            canvas.drawRect(0f, roadTop - 42f, w, roadTop, paint)
            canvas.drawRect(0f, roadBottom, w, h, paint)

            val treeStep = 260f
            val treeOff = (scrollX * 0.8f) % treeStep
            var tx = -treeOff
            while (tx < w + treeStep) {
                paint.color = Color.rgb(92, 60, 38)
                canvas.drawRect(tx + 12f, roadTop - 76f, tx + 24f, roadTop - 22f, paint)
                paint.color = Color.rgb(34, 138, 62)
                canvas.drawCircle(tx + 18f, roadTop - 88f, 30f, paint)
                paint.color = Color.rgb(52, 168, 78)
                canvas.drawCircle(tx + 6f, roadTop - 82f, 20f, paint)
                tx += treeStep
            }

            val lightStep = 760f
            val lx = lightStep - ((scrollX * 0.9f) % lightStep)
            drawTrafficLight(canvas, lx, roadTop - 10f)

            paint.color = Color.rgb(42, 45, 52)
            canvas.drawRect(0f, roadTop, w, roadBottom, paint)

            paint.color = Color.rgb(255, 210, 60)
            canvas.drawRect(0f, roadTop, w, roadTop + 6f, paint)
            canvas.drawRect(0f, roadBottom - 6f, w, roadBottom, paint)

            val laneH = roadHeight / laneCount
            paint.color = Color.argb(200, 240, 240, 240)
            val dashOff = scrollX % 110f
            for (l in 1 until laneCount) {
                val ly = roadTop + l * laneH
                var dx = -dashOff
                while (dx < w + 110f) {
                    canvas.drawRect(dx, ly - 3f, dx + 56f, ly + 3f, paint)
                    dx += 110f
                }
            }

            for (p in peds) {
                val py = if (p.yOffset < 0) roadTop + p.yOffset else roadBottom + p.yOffset + 12f
                drawPerson(canvas, p.x, py, p.shirt, p.phase, false, "")
            }

            for (e in enemies) {
                val ey = roadTop + e.lane * laneH + laneH * 0.5f
                if (e.isRamp) {
                    paint.color = Color.rgb(255, 190, 0)
                    val path = Path()
                    path.moveTo(e.x - 45f, ey + 18f)
                    path.lineTo(e.x + 45f, ey + 18f)
                    path.lineTo(e.x + 45f, ey - 14f)
                    path.close()
                    canvas.drawPath(path, paint)
                    paint.color = Color.BLACK
                    paint.textSize = 18f
                    paint.textAlign = Paint.Align.CENTER
                    canvas.drawText("TRYUK", e.x + 12f, ey + 12f, paint)
                } else {
                    drawCar(canvas, e.x, ey, e.color, 0f, 0f, false, "")
                }
            }

            val mainColor = if (driverName == "AYYUBHON") Color.rgb(235, 45, 55) else Color.rgb(25, 145, 255)
            paint.color = Color.argb(120, 0, 0, 0)
            canvas.drawOval(carX - 56f, carY + 8f, carX + 56f, carY + 26f, paint)
            drawCar(canvas, carX, carY - carZ, mainColor, driftAngle, flipAngle, isTurbo, if (onFoot) "" else driverName)

            if (onFoot) {
                val suit = if (driverName == "AYYUBHON") Color.rgb(255, 70, 70) else Color.rgb(55, 180, 255)
                drawPerson(canvas, walkerX, walkerY, suit, walkPhase, true, driverName)
            }

            for (p in particles) {
                paint.color = Color.argb((255 * (p.life / p.maxLife)).toInt().coerceIn(0, 255), Color.red(p.color), Color.green(p.color), Color.blue(p.color))
                canvas.drawCircle(p.x, p.y, p.size * (p.life / p.maxLife), paint)
            }

            if (state == State.PLAYING) {
                drawHUD(canvas)
                drawControls(canvas)
            } else if (state == State.MENU) {
                drawMenu(canvas)
            } else {
                drawGameOver(canvas)
            }

            canvas.restore()
        } finally {
            holder.unlockCanvasAndPost(canvas)
        }
    }

    private fun drawBuildings(canvas: Canvas, list: ArrayList<Building>, offset: Float) {
        val total = w + 600f
        for (b in list) {
            val bx = ((b.x - offset) % total + total) % total - 150f
            paint.color = b.color
            canvas.drawRect(bx, roadTop - 42f - b.bh, bx + b.bw, roadTop - 42f, paint)
            if (b.lit) {
                paint.color = Color.rgb(255, 228, 125)
                var wy = roadTop - 42f - b.bh + 14f
                while (wy < roadTop - 58f) {
                    var wx = bx + 12f
                    while (wx < bx + b.bw - 18f) {
                        canvas.drawRect(wx, wy, wx + 12f, wy + 16f, paint)
                        wx += 22f
                    }
                    wy += 26f
                }
            }
        }
    }

    private fun drawTrafficLight(canvas: Canvas, x: Float, baseY: Float) {
        paint.color = Color.rgb(55, 58, 65)
        canvas.drawRect(x - 5f, baseY - 120f, x + 5f, baseY, paint)
        paint.color = Color.rgb(28, 30, 34)
        canvas.drawRoundRect(x - 16f, baseY - 148f, x + 16f, baseY - 78f, 6f, 6f, paint)

        paint.color = if (trafficLightState == 2) Color.RED else Color.rgb(70, 20, 20)
        canvas.drawCircle(x, baseY - 134f, 8f, paint)
        paint.color = if (trafficLightState == 1) Color.YELLOW else Color.rgb(70, 65, 20)
        canvas.drawCircle(x, baseY - 113f, 8f, paint)
        paint.color = if (trafficLightState == 0) Color.GREEN else Color.rgb(20, 70, 25)
        canvas.drawCircle(x, baseY - 92f, 8f, paint)
    }

    private fun drawCar(canvas: Canvas, x: Float, y: Float, bodyColor: Int, drift: Float, flip: Float, turboOn: Boolean, label: String) {
        canvas.save()
        canvas.translate(x, y)
        canvas.rotate(drift + flip)

        paint.color = bodyColor
        canvas.drawRoundRect(-56f, -20f, 56f, 16f, 12f, 12f, paint)
        paint.color = Color.rgb(25, 35, 52)
        canvas.drawRoundRect(-28f, -34f, 26f, -14f, 8f, 8f, paint)
        paint.color = Color.rgb(120, 210, 255)
        canvas.drawRect(-18f, -30f, 20f, -16f, paint)
        paint.color = Color.rgb(255, 245, 160)
        canvas.drawRect(48f, -12f, 56f, -2f, paint)
        paint.color = Color.rgb(255, 40, 40)
        canvas.drawRect(-56f, -12f, -49f, -2f, paint)
        paint.color = Color.BLACK
        canvas.drawCircle(-32f, 16f, 13f, paint)
        canvas.drawCircle(32f, 16f, 13f, paint)
        paint.color = Color.LTGRAY
        canvas.drawCircle(-32f, 16f, 6f, paint)
        canvas.drawCircle(32f, 16f, 6f, paint)

        if (turboOn) {
            paint.color = Color.rgb(0, 220, 255)
            val p = Path()
            p.moveTo(-56f, 2f)
            p.lineTo(-96f - Random.nextFloat() * 18f, 8f)
            p.lineTo(-56f, 14f)
            p.close()
            canvas.drawPath(p, paint)
        }

        if (label.isNotEmpty()) {
            paint.color = Color.WHITE
            paint.textSize = 18f
            paint.textAlign = Paint.Align.CENTER
            paint.typeface = Typeface.DEFAULT_BOLD
            canvas.drawText(label, 0f, -40f, paint)
        }
        canvas.restore()
    }

    private fun drawPerson(canvas: Canvas, x: Float, y: Float, shirt: Int, phase: Float, isPlayer: Boolean, name: String) {
        val leg = sin(phase) * (if (isPlayer) 8f else 5f)
        paint.color = Color.rgb(255, 214, 170)
        canvas.drawCircle(x, y - 34f, 8f, paint)
        paint.color = shirt
        canvas.drawRoundRect(x - 7f, y - 26f, x + 7f, y - 8f, 4f, 4f, paint)
        paint.strokeWidth = 5f
        paint.color = Color.rgb(35, 45, 70)
        canvas.drawLine(x - 3f, y - 8f, x - 3f - leg, y + 6f, paint)
        canvas.drawLine(x + 3f, y - 8f, x + 3f + leg, y + 6f, paint)
        if (name.isNotEmpty()) {
            paint.color = Color.YELLOW
            paint.textSize = 16f
            paint.textAlign = Paint.Align.CENTER
            canvas.drawText(name, x, y - 48f, paint)
        }
    }

    private fun drawHUD(canvas: Canvas) {
        paint.color = Color.argb(155, 10, 14, 24)
        canvas.drawRoundRect(16f, 16f, 340f, 118f, 14f, 14f, paint)
        paint.color = Color.WHITE
        paint.textAlign = Paint.Align.LEFT
        paint.textSize = 24f
        paint.typeface = Typeface.DEFAULT_BOLD
        canvas.drawText("Haydovchi: $driverName", 30f, 48f, paint)
        paint.textSize = 21f
        paint.color = Color.YELLOW
        canvas.drawText("Ball: ${score.toInt()}   Tryuk: $tricks", 30f, 78f, paint)
        paint.color = Color.rgb(120, 235, 255)
        canvas.drawText("Rekord: $highScore", 30f, 106f, paint)

        paint.color = Color.argb(160, 0, 0, 0)
        canvas.drawRoundRect(w - 230f, 24f, w - 20f, 52f, 10f, 10f, paint)
        paint.color = Color.rgb(0, 210, 255)
        canvas.drawRoundRect(w - 226f, 28f, w - 226f + (202f * turboFuel / 100f), 48f, 8f, 8f, paint)
        paint.color = Color.WHITE
        paint.textSize = 16f
        paint.textAlign = Paint.Align.CENTER
        canvas.drawText("TURBO", w - 125f, 44f, paint)
    }

    private fun drawControls(canvas: Canvas) {
        drawBtn(canvas, btnUp, "▲", Color.argb(120, 255, 255, 255))
        drawBtn(canvas, btnLeft, "◀", Color.argb(120, 255, 255, 255))
        drawBtn(canvas, btnRight, "▶", Color.argb(120, 255, 255, 255))
        drawBtn(canvas, btnTurbo, "NITRO", Color.argb(150, 0, 175, 255))
        drawBtn(canvas, btnDrift, "DRIFT", Color.argb(150, 255, 165, 0))
        drawBtn(canvas, btnJump, "TRYUK", Color.argb(150, 80, 220, 110))
        drawBtn(canvas, btnExitEnter, if (onFoot) "MIN" else "TUSH", Color.argb(170, 230, 60, 90))
    }

    private fun drawBtn(canvas: Canvas, r: RectF, text: String, bg: Int) {
        paint.color = bg
        canvas.drawRoundRect(r, 18f, 18f, paint)
        paint.color = Color.WHITE
        paint.textSize = 20f
        paint.textAlign = Paint.Align.CENTER
        paint.typeface = Typeface.DEFAULT_BOLD
        canvas.drawText(text, r.centerX(), r.centerY() + 7f, paint)
    }

    private fun drawMenu(canvas: Canvas) {
        paint.color = Color.argb(175, 10, 16, 30)
        canvas.drawRect(0f, 0f, w, h, paint)
        paint.color = Color.YELLOW
        paint.textSize = 54f
        paint.textAlign = Paint.Align.CENTER
        paint.typeface = Typeface.DEFAULT_BOLD
        canvas.drawText("AYYUBHON & MUSTAFO", w * 0.5f, h * 0.30f, paint)
        paint.color = Color.WHITE
        paint.textSize = 28f
        canvas.drawText("SHAHAR POYGASI • 16:9", w * 0.5f, h * 0.39f, paint)

        drawBtn(canvas, btnDriverA, "AYYUBHON", if (driverName == "AYYUBHON") Color.rgb(235, 45, 55) else Color.rgb(70, 75, 90))
        drawBtn(canvas, btnDriverM, "MUSTAFO", if (driverName == "MUSTAFO") Color.rgb(25, 145, 255) else Color.rgb(70, 75, 90))
        drawBtn(canvas, btnStart, "O‘YINNI BOSHLASH", Color.rgb(40, 195, 85))
    }

    private fun drawGameOver(canvas: Canvas) {
        paint.color = Color.argb(190, 20, 8, 12)
        canvas.drawRect(0f, 0f, w, h, paint)
        paint.color = Color.rgb(255, 70, 70)
        paint.textSize = 56f
        paint.textAlign = Paint.Align.CENTER
        paint.typeface = Typeface.DEFAULT_BOLD
        canvas.drawText("AVARIYA!", w * 0.5f, h * 0.32f, paint)
        paint.color = Color.WHITE
        paint.textSize = 30f
        canvas.drawText("Ball: ${score.toInt()}   Tryuk: $tricks   Rekord: $highScore", w * 0.5f, h * 0.46f, paint)
        drawBtn(canvas, btnRestart, "QAYTA BOSHLASH", Color.rgb(40, 195, 85))
    }

    override fun onTouchEvent(event: MotionEvent): Boolean {
        val action = event.actionMasked
        val idx = event.actionIndex
        val id = event.getPointerId(idx)
        val x = event.getX(idx)
        val y = event.getY(idx)

        if (state == State.MENU) {
            if (action == MotionEvent.ACTION_DOWN) {
                when {
                    btnDriverA.contains(x, y) -> driverName = "AYYUBHON"
                    btnDriverM.contains(x, y) -> driverName = "MUSTAFO"
                    btnStart.contains(x, y) -> startGame()
                }
            }
            return true
        }

        if (state == State.GAME_OVER) {
            if (action == MotionEvent.ACTION_DOWN && btnRestart.contains(x, y)) {
                startGame()
            }
            return true
        }

        when (action) {
            MotionEvent.ACTION_DOWN, MotionEvent.ACTION_POINTER_DOWN -> {
                when {
                    btnExitEnter.contains(x, y) -> {
                        if (!onFoot) {
                            onFoot = true
                            walkerX = carX
                            walkerY = carY + 34f
                            sound.playDoor()
                        } else if (hypot((walkerX - carX).toDouble(), (walkerY - carY).toDouble()) < 150.0) {
                            onFoot = false
                            sound.playDoor()
                        }
                    }
                    btnJump.contains(x, y) && !onFoot && carZ <= 1f -> {
                        carVZ = 390f
                        sound.playJump()
                    }
                    btnUp.contains(x, y) -> touchMap[id] = "UP"
                    btnLeft.contains(x, y) -> touchMap[id] = "LEFT"
                    btnRight.contains(x, y) -> touchMap[id] = "RIGHT"
                    btnTurbo.contains(x, y) -> touchMap[id] = "TURBO"
                    btnDrift.contains(x, y) -> touchMap[id] = "DRIFT"
                }
            }
            MotionEvent.ACTION_UP, MotionEvent.ACTION_POINTER_UP, MotionEvent.ACTION_CANCEL -> {
                touchMap.remove(id)
            }
        }
        return true
    }
}
