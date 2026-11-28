package com.example.engine

import android.content.res.AssetManager
import android.media.AudioAttributes
import android.media.SoundPool
import com.example.domain.model.GameSettings
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.launch
import java.io.File
import java.io.FileOutputStream
import java.util.concurrent.ConcurrentHashMap
import kotlin.math.PI
import kotlin.math.exp
import kotlin.math.sin
import kotlin.random.Random

enum class SoundCue(
    val startFreq: Double,
    val endFreq: Double,
    val durationSec: Double,
    val noiseMix: Double,
    val priority: Int,
    val minGapMs: Long
) {
    STEP_HEAVY(95.0, 42.0, 0.18, 0.35, 1, 260L),
    WEAPON_AUTOCANNON(240.0, 80.0, 0.11, 0.55, 2, 90L),
    WEAPON_PLASMA(880.0, 260.0, 0.22, 0.12, 2, 110L),
    MELEE_IMPACT(140.0, 45.0, 0.24, 0.60, 3, 140L),
    COCKPIT_SEAL(320.0, 620.0, 0.35, 0.10, 4, 300L),
    PART_FAILURE(720.0, 480.0, 0.30, 0.18, 5, 350L),
    PICKUP_CHIME(540.0, 960.0, 0.16, 0.02, 2, 120L),
    BOSS_ROAR(110.0, 38.0, 0.55, 0.45, 5, 500L),
    SHIELD_PULSE(420.0, 760.0, 0.28, 0.05, 3, 200L),
    DISTANT_ARTILLERY(72.0, 34.0, 0.82, 0.72, 2, 900L),
    RADIO_STATIC(1500.0, 420.0, 0.38, 0.78, 1, 1400L),
    SERVO_HISS(460.0, 150.0, 0.24, 0.38, 2, 180L)
}

class ProceduralAudioEngine(
    private val cacheDir: File? = null,
    private val assetManager: AssetManager? = null
) {
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    private var soundPool: SoundPool? = null
    private val soundIds = ConcurrentHashMap<SoundCue, Int>()
    private val loadedIds = ConcurrentHashMap<Int, Boolean>()
    private val lastPlayedMs = ConcurrentHashMap<SoundCue, Long>()
    @Volatile private var settings = GameSettings()
    @Volatile private var initialized = false
    @Volatile private var mutedByLifecycle = false

    fun init() {
        if (initialized) return
        initialized = true
        val dir = cacheDir

        try {
            val attrs = AudioAttributes.Builder()
                .setUsage(AudioAttributes.USAGE_GAME)
                .setContentType(AudioAttributes.CONTENT_TYPE_SONIFICATION)
                .build()
            val pool = SoundPool.Builder()
                .setMaxStreams(8)
                .setAudioAttributes(attrs)
                .build()
            pool.setOnLoadCompleteListener { _, sampleId, status ->
                if (status == 0) loadedIds[sampleId] = true
            }
            soundPool = pool

            scope.launch {
                val sfxDir = dir?.let { File(it, "sfx_bank").apply { mkdirs() } }
                for (cue in SoundCue.entries) {
                    // Prefer the bundled CC0 recording; fall back to the synthesized cue
                    // when the asset is missing or cannot be opened.
                    val assetId = loadAssetCue(pool, cue)
                    if (assetId > 0) {
                        soundIds[cue] = assetId
                        continue
                    }
                    if (sfxDir == null) continue
                    val wavFile = File(sfxDir, "cue_${cue.name.lowercase()}.wav")
                    if (!wavFile.exists() || wavFile.length() < 128L) {
                        val pcm = synthesizeTone(cue.startFreq, cue.endFreq, cue.durationSec, cue.noiseMix)
                        writeWavFile(wavFile, pcm, 22050)
                    }
                    val id = pool.load(wavFile.absolutePath, 1)
                    soundIds[cue] = id
                }
            }
        } catch (_: Throwable) {
            // Safe fallback when running on JVM unit tests without Android audio service
        }
    }

    fun updateSettings(newSettings: GameSettings) {
        settings = newSettings
    }

    fun onLifecyclePause() {
        mutedByLifecycle = true
        try {
            soundPool?.autoPause()
        } catch (_: Throwable) {
        }
    }

    fun onLifecycleResume() {
        mutedByLifecycle = false
        try {
            soundPool?.autoResume()
        } catch (_: Throwable) {
        }
    }

    fun play(
        cue: SoundCue,
        distance: Float = 0f,
        stereoPan: Float = 0f,
        isNovaAlert: Boolean = false
    ) {
        if (mutedByLifecycle) return
        val pool = soundPool ?: return
        val sampleId = soundIds[cue] ?: return
        if (loadedIds[sampleId] != true) return

        val now = System.currentTimeMillis()
        val prev = lastPlayedMs[cue] ?: 0L
        if (now - prev < cue.minGapMs) return
        lastPlayedMs[cue] = now

        val attenuation = (1f / (1f + (distance * 0.04f))).coerceIn(0.12f, 1f)
        val busVol = if (isNovaAlert) settings.novaVolume else settings.sfxVolume
        val baseVol = (settings.masterVolume * busVol * attenuation).coerceIn(0f, 1f)
        if (baseVol <= 0.01f) return

        val pan = stereoPan.coerceIn(-1f, 1f)
        val leftVol = (baseVol * (1f - pan.coerceAtLeast(0f) * 0.65f)).coerceIn(0f, 1f)
        val rightVol = (baseVol * (1f - (-pan).coerceAtLeast(0f) * 0.65f)).coerceIn(0f, 1f)
        val rate = 0.94f + Random.nextFloat() * 0.12f // Subtle pitch variation

        try {
            pool.play(sampleId, leftVol, rightVol, cue.priority, 0, rate)
        } catch (_: Throwable) {
        }
    }

    private fun loadAssetCue(pool: SoundPool, cue: SoundCue): Int {
        val manager = assetManager ?: return -1
        val path = ASSET_CUES[cue] ?: return -1
        return try {
            manager.openFd(path).use { descriptor -> pool.load(descriptor, 1) }
        } catch (_: Throwable) {
            -1
        }
    }

    private fun synthesizeTone(
        startFreq: Double,
        endFreq: Double,
        durationSec: Double,
        noiseMix: Double
    ): ByteArray {
        val sampleRate = 22050
        val count = (sampleRate * durationSec).toInt().coerceAtLeast(256)
        val out = ByteArray(count * 2)
        var phase = 0.0
        for (i in 0 until count) {
            val t = i.toDouble() / count
            val freq = startFreq + (endFreq - startFreq) * t
            phase += 2.0 * PI * freq / sampleRate
            val env = exp(-4.2 * t) * (1.0 - t * 0.15)
            val tone = sin(phase)
            val noise = (Random.nextDouble() * 2.0 - 1.0)
            val sample = ((tone * (1.0 - noiseMix) + noise * noiseMix) * env * 0.65)
            val pcmVal = (sample.coerceIn(-1.0, 1.0) * Short.MAX_VALUE).toInt().toShort()
            out[i * 2] = (pcmVal.toInt() and 0xFF).toByte()
            out[i * 2 + 1] = ((pcmVal.toInt() shr 8) and 0xFF).toByte()
        }
        return out
    }

    private fun writeWavFile(file: File, pcmData: ByteArray, sampleRate: Int) {
        val totalDataLen = pcmData.size + 36
        val byteRate = sampleRate * 2
        val header = ByteArray(44)
        header[0] = 'R'.code.toByte(); header[1] = 'I'.code.toByte(); header[2] = 'F'.code.toByte(); header[3] = 'F'.code.toByte()
        writeIntLE(header, 4, totalDataLen)
        header[8] = 'W'.code.toByte(); header[9] = 'A'.code.toByte(); header[10] = 'V'.code.toByte(); header[11] = 'E'.code.toByte()
        header[12] = 'f'.code.toByte(); header[13] = 'm'.code.toByte(); header[14] = 't'.code.toByte(); header[15] = ' '.code.toByte()
        writeIntLE(header, 16, 16) // PCM chunk size
        writeShortLE(header, 20, 1) // PCM format
        writeShortLE(header, 22, 1) // Mono
        writeIntLE(header, 24, sampleRate)
        writeIntLE(header, 28, byteRate)
        writeShortLE(header, 32, 2) // Block align
        writeShortLE(header, 34, 16) // Bits per sample
        header[36] = 'd'.code.toByte(); header[37] = 'a'.code.toByte(); header[38] = 't'.code.toByte(); header[39] = 'a'.code.toByte()
        writeIntLE(header, 40, pcmData.size)

        FileOutputStream(file).use { fos ->
            fos.write(header)
            fos.write(pcmData)
        }
    }

    private fun writeIntLE(buf: ByteArray, offset: Int, value: Int) {
        buf[offset] = (value and 0xFF).toByte()
        buf[offset + 1] = ((value shr 8) and 0xFF).toByte()
        buf[offset + 2] = ((value shr 16) and 0xFF).toByte()
        buf[offset + 3] = ((value shr 24) and 0xFF).toByte()
    }

    private fun writeShortLE(buf: ByteArray, offset: Int, value: Int) {
        buf[offset] = (value and 0xFF).toByte()
        buf[offset + 1] = ((value shr 8) and 0xFF).toByte()
    }

    fun release() {
        try {
            soundPool?.release()
        } catch (_: Throwable) {
        }
        soundPool = null
        soundIds.clear()
        loadedIds.clear()
        scope.cancel()
    }

    private companion object {
        // CC0 1.0 recordings from "50 CC0 Sci-Fi SFX" by rubberduck (OpenGameArt).
        // Cues without an entry keep the synthesized fallback.
        val ASSET_CUES: Map<SoundCue, String> = mapOf(
            SoundCue.WEAPON_AUTOCANNON to "sfx/shoot_01.ogg",
            SoundCue.WEAPON_PLASMA to "sfx/retro_laser_01.ogg",
            SoundCue.MELEE_IMPACT to "sfx/retro_explosion.ogg",
            SoundCue.COCKPIT_SEAL to "sfx/terminal_01.ogg",
            SoundCue.PART_FAILURE to "sfx/beep_03.ogg",
            SoundCue.PICKUP_CHIME to "sfx/retro_beep_01.ogg",
            SoundCue.BOSS_ROAR to "sfx/weird_05.ogg",
            SoundCue.SHIELD_PULSE to "sfx/retro_beep_02.ogg",
            SoundCue.DISTANT_ARTILLERY to "sfx/explosion_01.ogg"
        )
    }
}
