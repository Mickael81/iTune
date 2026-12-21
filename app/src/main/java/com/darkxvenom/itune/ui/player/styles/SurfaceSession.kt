// Double-buffered 35Hz interactive framebuffer session supporting external native engines
// plus pure-Kotlin built-in retro arcade games so module game surfaces are immediately playable.

package com.darkxvenom.itune.ui.player.styles

import android.graphics.Bitmap
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import com.darkxvenom.itune.modules.security.SecretGuard
import java.io.File
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.max
import kotlin.math.min
import kotlin.math.sin
import kotlin.math.sqrt
import kotlin.random.Random

internal interface SurfaceBridge {
    fun surfaceSize(): IntArray
    fun surfaceStart(assetPath: String, dataDir: File, extras: Array<String>?): Int
    fun surfaceTick(): Boolean
    fun surfaceCopyFrame(pixels: IntArray, lastSeq: Long): Long
    fun surfaceSetKey(code: Int, down: Boolean)
    fun surfaceTurn(delta: Int)
    fun surfaceStop()
    fun surfaceLastError(): String?
}

internal object SurfaceKey {
    const val RIGHT = 0xae
    const val LEFT = 0xac
    const val UP = 0xad
    const val DOWN = 0xaf
    const val STRAFE_L = 0xa0
    const val STRAFE_R = 0xa1
    const val USE = 0xa2
    const val ACTION = 0xa3
    const val ESCAPE = 27
    const val ENTER = 13
    const val TAB = 9
    const val RUN = 0x80 + 0x36
    const val YES = 'y'.code
    const val NO = 'n'.code
}

internal sealed interface SurfaceState {
    data object Idle : SurfaceState
    data object Loading : SurfaceState
    data object Running : SurfaceState
    data object OtherAssetLoaded : SurfaceState
    data object EngineMissing : SurfaceState
    data class Failed(val message: String) : SurfaceState
}

internal object SurfaceSession {
    private val lock = Object()
    private val heldKeys = mutableSetOf<Int>()

    private var bridge: SurfaceBridge? = null
    private var thread: Thread? = null
    private var requestedAsset: String? = null
    private var requestedDataDir: String? = null
    private var requestedExtras: List<String> = emptyList()
    private var paused = true
    private var stopped = false
    private var attachedCount = 0

    private var buffers: Array<Bitmap>? = null
    private var images: Array<ImageBitmap>? = null
    private var pixelScratch: IntArray? = null
    private var frameW = 320
    private var frameH = 200
    @Volatile
    private var frontIndex = 0

    var externalProvider: ((asset: File?) -> SurfaceBridge?)? = null

    var state: SurfaceState by mutableStateOf(SurfaceState.Idle)
        private set

    var frameAspect: Float by mutableFloatStateOf(320f / 200f)
        private set

    var fullscreen: Boolean by mutableStateOf(false)

    var activeGameSlot by mutableIntStateOf(1)
        private set

    var activeGameName by mutableStateOf("Maze Runner 3D")
        private set

    var frameTick: Long by mutableLongStateOf(0L)
        private set

    fun currentFrame(): ImageBitmap? = images?.get(frontIndex)

    fun attach(assetFile: File?, dataDir: File, extras: List<File>, hint: String? = null) {
        val chosenBridge = externalProvider?.invoke(assetFile) ?: BuiltinArcadeBridge(hint ?: assetFile?.name)
        synchronized(lock) {
            attachedCount++
            val assetPath = assetFile?.absolutePath.orEmpty()
            if (thread != null && !stopped && bridge === chosenBridge && requestedAsset == assetPath) {
                lock.notifyAll()
                return
            }
            if (thread != null && !stopped) {
                stopLocked()
            }
            dataDir.mkdirs()
            bridge = chosenBridge
            requestedAsset = assetPath
            requestedDataDir = dataDir.absolutePath
            requestedExtras = extras.map { it.absolutePath }
            stopped = false
            paused = false
            state = SurfaceState.Loading
            if (chosenBridge is BuiltinArcadeBridge) {
                activeGameSlot = chosenBridge.slot
                activeGameName = chosenBridge.title()
            }
            thread = Thread(::workerMain, "iTune-Surface").apply {
                isDaemon = true
                start()
            }
        }
    }

    fun cycleGame() {
        synchronized(lock) {
            val b = bridge as? BuiltinArcadeBridge ?: return
            b.nextGame()
            activeGameSlot = b.slot
            activeGameName = b.title()
        }
    }

    fun detach() {
        synchronized(lock) {
            attachedCount = (attachedCount - 1).coerceAtLeast(0)
            if (attachedCount == 0) {
                paused = true
                heldKeys.forEach { k -> bridge?.surfaceSetKey(k, false) }
                heldKeys.clear()
            }
        }
    }

    fun setPaused(pause: Boolean) {
        synchronized(lock) {
            paused = pause
            if (!pause) lock.notifyAll()
        }
    }

    fun setKey(code: Int, down: Boolean) {
        synchronized(lock) {
            if (down) heldKeys.add(code) else heldKeys.remove(code)
            bridge?.surfaceSetKey(code, down)
        }
    }

    fun turn(delta: Int) {
        val clamped = delta.coerceIn(-MaxTurnDelta, MaxTurnDelta)
        bridge?.surfaceTurn(clamped)
    }

    fun resetSession() {
        synchronized(lock) {
            stopLocked()
            fullscreen = false
            state = SurfaceState.Idle
        }
    }

    private fun stopLocked() {
        stopped = true
        paused = true
        heldKeys.clear()
        runCatching { bridge?.surfaceStop() }
        lock.notifyAll()
        thread = null
        bridge = null
    }

    private fun workerMain() {
        val s = synchronized(lock) { bridge } ?: return
        runLoop(s)
    }

    private fun ensureBuffers(surface: SurfaceBridge): Array<Bitmap> {
        buffers?.let { existing ->
            val dims = runCatching { surface.surfaceSize() }.getOrNull()
            val (w, h) = clampDimensions(dims?.getOrNull(0), dims?.getOrNull(1))
            if (w == frameW && h == frameH) return existing
        }
        val dims = runCatching { surface.surfaceSize() }.getOrNull()
        val (w, h) = clampDimensions(dims?.getOrNull(0), dims?.getOrNull(1))
        frameW = w
        frameH = h
        frameAspect = w.toFloat() / h
        pixelScratch = IntArray(frameW * frameH)
        val created = Array(2) { Bitmap.createBitmap(frameW, frameH, Bitmap.Config.ARGB_8888) }
        buffers = created
        images = Array(2) { created[it].asImageBitmap() }
        return created
    }

    private fun runLoop(surface: SurfaceBridge) {
        val asset = requestedAsset.orEmpty()
        val dir = requestedDataDir?.let(::File) ?: return
        val extras = requestedExtras.takeIf { it.isNotEmpty() }?.toTypedArray()
        val initCode = runCatching { surface.surfaceStart(asset, dir, extras) }.getOrElse {
            state = SurfaceState.Failed(sanitizeError(it.message ?: it.javaClass.simpleName))
            return
        }
        when (initCode) {
            0 -> state = SurfaceState.Running
            1 -> {
                state = SurfaceState.OtherAssetLoaded
                return
            }
            else -> {
                val msg = sanitizeError(runCatching { surface.surfaceLastError() }.getOrNull())
                state = SurfaceState.Failed(msg)
                return
            }
        }
        val bitmaps = ensureBuffers(surface)
        val pixels = pixelScratch ?: return
        var lastSeq = 0L
        while (true) {
            synchronized(lock) {
                while (!stopped && (paused || attachedCount <= 0)) {
                    runCatching { lock.wait() }
                }
                if (stopped || bridge !== surface) return
            }
            val startNs = System.nanoTime()
            val ok = runCatching { surface.surfaceTick() }.getOrDefault(false)
            if (!ok) {
                if (stopped) return
                state = SurfaceState.Failed(sanitizeError(runCatching { surface.surfaceLastError() }.getOrNull()))
                return
            }
            val nextSeq = runCatching { surface.surfaceCopyFrame(pixels, lastSeq) }.getOrDefault(lastSeq)
            if (nextSeq != lastSeq && !stopped) {
                val back = 1 - frontIndex
                bitmaps[back].setPixels(pixels, 0, frameW, 0, 0, frameW, frameH)
                lastSeq = nextSeq
                frontIndex = back
                frameTick = nextSeq
            }
            val elapsedMs = (System.nanoTime() - startNs) / 1_000_000L
            val waitMs = (28L - elapsedMs).coerceAtLeast(4L)
            runCatching { Thread.sleep(waitMs) }
        }
    }

    internal fun clampDimensions(width: Int?, height: Int?): Pair<Int, Int> {
        val w = (width ?: 160).coerceIn(MinWidth, MaxWidth)
        val h = (height ?: 100).coerceIn(MinHeight, MaxHeight)
        return w to h
    }

    internal fun sanitizeError(raw: String?): String {
        val redacted = SecretGuard.redact(raw.orEmpty())
        val cleaned = redacted.replace(ControlChars, " ").trim().take(MaxErrorChars)
        return cleaned.ifBlank { "Surface engine error" }
    }

    private const val MinWidth = 64
    private const val MaxWidth = 640
    private const val MinHeight = 64
    private const val MaxHeight = 480
    private const val MaxTurnDelta = 1024
    private const val MaxErrorChars = 200
    private val ControlChars = Regex("[\\p{Cntrl}]+")
}

// Built-in pure-Kotlin 35fps arcade pixel engine (5 games switchable via the Slot button).
private class BuiltinArcadeBridge(hint: String?) : SurfaceBridge {
    private val W = 160
    private val H = 100
    private val keys = HashSet<Int>()
    private val fb = IntArray(W * H)
    private var seq = 0L
    private var turnAccum = 0

    var slot: Int = pickInitialSlot(hint)
        private set

    fun title(): String = when (slot) {
        1 -> "Maze 3D"
        2 -> "Neon Snake"
        3 -> "Brick Breaker"
        4 -> "Starfighter"
        else -> "Arcade Pong"
    }

    fun nextGame() {
        slot = (slot % 5) + 1
        resetGames()
    }

    // --- Game 1: 3D DDA Raycaster Maze ---
    private var px = 2.5f
    private var py = 2.5f
    private var pAngle = 0f
    private var shootFlash = 0
    private val maze = arrayOf(
        "1111111111",
        "1000001001",
        "1011001021",
        "1001000001",
        "1001011101",
        "1000010001",
        "1121010201",
        "1000000001",
        "1020001101",
        "1111111111",
    )

    // --- Game 2: Neon Snake ---
    private val snake = ArrayList<Pair<Int, Int>>()
    private var sdx = 1
    private var sdy = 0
    private var food = 10 to 8
    private var snakeTick = 0

    // --- Game 3: Brick Breaker ---
    private var paddleX = 80f
    private var bx = 80f
    private var by = 78f
    private var bvx = 1.6f
    private var bvy = -1.9f
    private val bricks = BooleanArray(8 * 4) { true }

    // --- Game 4: Starfighter ---
    private var shipX = 80f
    private val bullets = ArrayList<Pair<Float, Float>>()
    private val invaders = ArrayList<FloatArray>()
    private var fireCooldown = 0
    private var invDir = 1f

    // --- Game 5: Pong ---
    private var pongP1 = 50f
    private var pongAi = 50f
    private var pongBx = 80f
    private var pongBy = 50f
    private var pongVx = 2.1f
    private var pongVy = 1.3f

    private fun pickInitialSlot(hint: String?): Int {
        val h = hint?.lowercase().orEmpty()
        return when {
            "snake" in h -> 2
            "brick" in h || "breakout" in h -> 3
            "space" in h || "star" in h || "invader" in h -> 4
            "pong" in h -> 5
            else -> 1
        }
    }

    private fun resetGames() {
        px = 2.5f; py = 2.5f; pAngle = 0f; shootFlash = 0
        snake.clear()
        snake.add(8 to 10); snake.add(7 to 10); snake.add(6 to 10)
        sdx = 1; sdy = 0; food = 14 to 10
        paddleX = 80f; bx = 80f; by = 78f; bvx = 1.6f; bvy = -1.9f
        bricks.fill(true)
        shipX = 80f; bullets.clear(); invaders.clear()
        for (r in 0 until 4) for (c in 0 until 7) {
            invaders.add(floatArrayOf(22f + c * 18f, 12f + r * 10f, 1f))
        }
        pongP1 = 50f; pongAi = 50f; pongBx = 80f; pongBy = 50f
    }

    override fun surfaceSize(): IntArray = intArrayOf(W, H)

    override fun surfaceStart(assetPath: String, dataDir: File, extras: Array<String>?): Int {
        resetGames()
        return 0
    }

    override fun surfaceTick(): Boolean {
        synchronized(this) {
            when (slot) {
                1 -> tickMaze()
                2 -> tickSnake()
                3 -> tickBricks()
                4 -> tickSpace()
                else -> tickPong()
            }
            seq++
        }
        return true
    }

    override fun surfaceCopyFrame(pixels: IntArray, lastSeq: Long): Long {
        synchronized(this) {
            if (seq == lastSeq) return seq
            System.arraycopy(fb, 0, pixels, 0, min(pixels.size, fb.size))
            return seq
        }
    }

    override fun surfaceSetKey(code: Int, down: Boolean) {
        synchronized(this) {
            if (down) keys.add(code) else keys.remove(code)
            if (down && code == SurfaceKey.TAB) {
                nextGame()
            }
        }
    }

    override fun surfaceTurn(delta: Int) {
        synchronized(this) { turnAccum += delta }
    }

    override fun surfaceStop() {
        synchronized(this) { keys.clear() }
    }

    override fun surfaceLastError(): String? = null

    private fun held(code: Int) = code in keys

    private fun fillRect(x0: Int, y0: Int, w: Int, h: Int, color: Int) {
        val xEnd = min(W, x0 + w).coerceAtLeast(0)
        val yEnd = min(H, y0 + h).coerceAtLeast(0)
        for (y in y0.coerceAtLeast(0) until yEnd) {
            val row = y * W
            for (x in x0.coerceAtLeast(0) until xEnd) {
                fb[row + x] = color
            }
        }
    }

    private fun tickMaze() {
        val rotSpeed = 0.08f
        val moveSpeed = if (held(SurfaceKey.RUN)) 0.14f else 0.085f
        pAngle += turnAccum * 0.0045f
        turnAccum = 0
        if (held(SurfaceKey.LEFT)) pAngle -= rotSpeed
        if (held(SurfaceKey.RIGHT)) pAngle += rotSpeed
        var mx = 0f
        var my = 0f
        if (held(SurfaceKey.UP)) { mx += cos(pAngle) * moveSpeed; my += sin(pAngle) * moveSpeed }
        if (held(SurfaceKey.DOWN)) { mx -= cos(pAngle) * moveSpeed; my -= sin(pAngle) * moveSpeed }
        if (held(SurfaceKey.STRAFE_L)) { mx += sin(pAngle) * moveSpeed; my -= cos(pAngle) * moveSpeed }
        if (held(SurfaceKey.STRAFE_R)) { mx -= sin(pAngle) * moveSpeed; my += cos(pAngle) * moveSpeed }
        val nx = (px + mx).coerceIn(1.2f, 8.8f)
        val ny = (py + my).coerceIn(1.2f, 8.8f)
        if (maze[py.toInt().coerceIn(0, 9)][nx.toInt().coerceIn(0, 9)] == '0') px = nx
        if (maze[ny.toInt().coerceIn(0, 9)][px.toInt().coerceIn(0, 9)] == '0') py = ny
        if (held(SurfaceKey.ACTION)) shootFlash = 4 else if (shootFlash > 0) shootFlash--
        if (held(SurfaceKey.ENTER)) { px = 2.5f; py = 2.5f; pAngle = 0f }

        // Render ceiling & floor
        fillRect(0, 0, W, H / 2, 0xFF12131A.toInt())
        fillRect(0, H / 2, W, H / 2, 0xFF231F20.toInt())

        val fov = 1.05f
        for (x in 0 until W) {
            val rayAngle = pAngle - fov / 2f + (x.toFloat() / W) * fov
            val rx = cos(rayAngle)
            val ry = sin(rayAngle)
            var dist = 0.05f
            var hitChar = '0'
            while (dist < 10f) {
                val tx = (px + rx * dist).toInt().coerceIn(0, 9)
                val ty = (py + ry * dist).toInt().coerceIn(0, 9)
                val ch = maze[ty][tx]
                if (ch != '0') {
                    hitChar = ch
                    break
                }
                dist += 0.05f
            }
            val corrected = (dist * cos(rayAngle - pAngle)).coerceAtLeast(0.25f)
            val wallH = min(H, (H / corrected).toInt())
            val top = (H - wallH) / 2
            val shade = (1f - (corrected / 8.5f)).coerceIn(0.18f, 1f)
            val baseR = if (hitChar == '2') 230 else 195
            val baseG = if (hitChar == '2') 60 else 75
            val baseB = if (hitChar == '2') 90 else 45
            val col = (0xFF shl 24) or (((baseR * shade).toInt()) shl 16) or (((baseG * shade).toInt()) shl 8) or (baseB * shade).toInt()
            for (y in top until top + wallH) {
                fb[y * W + x] = col
            }
        }
        // Weapon silhouette & muzzle flash
        val gw = 18
        val gh = if (shootFlash > 0) 20 else 16
        fillRect(W / 2 - gw / 2, H - gh, gw, gh, 0xFF3A3A44.toInt())
        if (shootFlash > 0) {
            fillRect(W / 2 - 6, H - gh - 8, 12, 8, 0xFFFFD54F.toInt())
        }
    }

    private fun tickSnake() {
        val cw = 20; val ch = 12
        if (held(SurfaceKey.LEFT) && sdx == 0) { sdx = -1; sdy = 0 }
        else if (held(SurfaceKey.RIGHT) && sdx == 0) { sdx = 1; sdy = 0 }
        else if (held(SurfaceKey.UP) && sdy == 0) { sdx = 0; sdy = -1 }
        else if (held(SurfaceKey.DOWN) && sdy == 0) { sdx = 0; sdy = 1 }
        snakeTick++
        val speedDiv = if (held(SurfaceKey.RUN) || held(SurfaceKey.ACTION)) 2 else 4
        if (snakeTick % speedDiv == 0 && snake.isNotEmpty()) {
            val head = snake[0]
            val nx = (head.first + sdx + cw) % cw
            val ny = (head.second + sdy + ch) % ch
            if (snake.any { it.first == nx && it.second == ny }) {
                snake.clear(); snake.add(10 to 6); snake.add(9 to 6); snake.add(8 to 6)
            } else {
                snake.add(0, nx to ny)
                if (nx == food.first && ny == food.second) {
                    food = Random.nextInt(cw) to Random.nextInt(ch)
                } else {
                    snake.removeAt(snake.lastIndex)
                }
            }
        }
        fillRect(0, 0, W, H, 0xFF0A0D12.toInt())
        fillRect(food.first * 8 + 1, food.second * 8 + 1, 6, 6, 0xFFFF4081.toInt())
        snake.forEachIndexed { idx, (sx, sy) ->
            fillRect(sx * 8 + 1, sy * 8 + 1, 6, 6, if (idx == 0) 0xFF69F0AE.toInt() else 0xFF00C853.toInt())
        }
    }

    private fun tickBricks() {
        val speed = if (held(SurfaceKey.RUN)) 4.4f else 2.8f
        if (held(SurfaceKey.LEFT) || held(SurfaceKey.STRAFE_L)) paddleX -= speed
        if (held(SurfaceKey.RIGHT) || held(SurfaceKey.STRAFE_R)) paddleX += speed
        paddleX += turnAccum * 0.25f; turnAccum = 0
        paddleX = paddleX.coerceIn(16f, (W - 16).toFloat())
        bx += bvx; by += bvy
        if (bx <= 2f || bx >= W - 3f) bvx = -bvx
        if (by <= 2f) bvy = -bvy
        if (by >= H - 10f && abs(bx - paddleX) <= 18f && bvy > 0f) {
            bvy = -abs(bvy)
            bvx = ((bx - paddleX) / 10f) * 1.9f
        }
        if (by > H) {
            bx = paddleX; by = H - 14f; bvy = -abs(bvy)
        }
        for (i in bricks.indices) {
            if (!bricks[i]) continue
            val r = i / 8; val c = i % 8
            val rx = 6f + c * 18.5f; val ry = 10f + r * 8f
            if (bx in rx..(rx + 16f) && by in ry..(ry + 6f)) {
                bricks[i] = false; bvy = -bvy; break
            }
        }
        if (bricks.none { it }) bricks.fill(true)

        fillRect(0, 0, W, H, 0xFF0F1016.toInt())
        val rowColors = intArrayOf(0xFFFF5252.toInt(), 0xFFFFB74D.toInt(), 0xFF4DD0E1.toInt(), 0xFFAED581.toInt())
        for (i in bricks.indices) {
            if (!bricks[i]) continue
            val r = i / 8; val c = i % 8
            fillRect((6 + c * 18.5f).toInt(), 10 + r * 8, 16, 6, rowColors[r])
        }
        fillRect((paddleX - 15).toInt(), H - 9, 30, 4, 0xFFFFFFFF.toInt())
        fillRect(bx.toInt() - 2, by.toInt() - 2, 4, 4, 0xFFFFD54F.toInt())
    }

    private fun tickSpace() {
        val speed = if (held(SurfaceKey.RUN)) 4.0f else 2.6f
        if (held(SurfaceKey.LEFT) || held(SurfaceKey.STRAFE_L)) shipX -= speed
        if (held(SurfaceKey.RIGHT) || held(SurfaceKey.STRAFE_R)) shipX += speed
        shipX = shipX.coerceIn(10f, (W - 10).toFloat())
        if (fireCooldown > 0) fireCooldown--
        if ((held(SurfaceKey.ACTION) || held(SurfaceKey.USE)) && fireCooldown == 0) {
            bullets.add(shipX to (H - 14f))
            fireCooldown = 8
        }
        val bIt = bullets.listIterator()
        while (bIt.hasNext()) {
            val b = bIt.next()
            val ny = b.second - 3.6f
            if (ny < 0f) { bIt.remove(); continue }
            var hit = false
            for (inv in invaders) {
                if (inv[2] > 0f && abs(inv[0] - b.first) < 7f && abs(inv[1] - ny) < 5f) {
                    inv[2] = 0f; hit = true; break
                }
            }
            if (hit) bIt.remove() else bIt.set(b.first to ny)
        }
        var hitEdge = false
        invaders.filter { it[2] > 0f }.forEach { inv ->
            inv[0] += invDir * 0.45f
            if (inv[0] < 10f || inv[0] > W - 10f) hitEdge = true
        }
        if (hitEdge) {
            invDir = -invDir
            invaders.forEach { it[1] += 3f }
        }
        if (invaders.none { it[2] > 0f } || invaders.any { it[2] > 0f && it[1] > H - 18f }) resetGames()

        fillRect(0, 0, W, H, 0xFF060812.toInt())
        invaders.filter { it[2] > 0f }.forEach { inv ->
            fillRect((inv[0] - 5).toInt(), (inv[1] - 3).toInt(), 10, 6, 0xFF7C4DFF.toInt())
        }
        bullets.forEach { b ->
            fillRect(b.first.toInt() - 1, b.second.toInt() - 3, 2, 5, 0xFF00E5FF.toInt())
        }
        fillRect((shipX - 6).toInt(), H - 10, 12, 4, 0xFF69F0AE.toInt())
        fillRect((shipX - 2).toInt(), H - 13, 4, 3, 0xFFFFFFFF.toInt())
    }

    private fun tickPong() {
        val speed = if (held(SurfaceKey.RUN)) 3.8f else 2.5f
        if (held(SurfaceKey.UP)) pongP1 -= speed
        if (held(SurfaceKey.DOWN)) pongP1 += speed
        pongP1 = pongP1.coerceIn(14f, (H - 14).toFloat())
        pongAi += ((pongBy - pongAi) * 0.14f).coerceIn(-2.2f, 2.2f)
        pongAi = pongAi.coerceIn(14f, (H - 14).toFloat())
        pongBx += pongVx; pongBy += pongVy
        if (pongBy <= 2f || pongBy >= H - 3f) pongVy = -pongVy
        if (pongBx <= 12f && abs(pongBy - pongP1) <= 13f && pongVx < 0f) pongVx = abs(pongVx)
        if (pongBx >= W - 12f && abs(pongBy - pongAi) <= 13f && pongVx > 0f) pongVx = -abs(pongVx)
        if (pongBx < 0f || pongBx > W) { pongBx = W / 2f; pongBy = H / 2f; pongVx = -pongVx }

        fillRect(0, 0, W, H, 0xFF090B0E.toInt())
        for (y in 2 until H step 8) fillRect(W / 2 - 1, y, 2, 4, 0x44FFFFFF)
        fillRect(6, (pongP1 - 11).toInt(), 4, 22, 0xFF00E5FF.toInt())
        fillRect(W - 10, (pongAi - 11).toInt(), 4, 22, 0xFFFF5252.toInt())
        fillRect(pongBx.toInt() - 2, pongBy.toInt() - 2, 4, 4, 0xFFFFFFFF.toInt())
    }
}
