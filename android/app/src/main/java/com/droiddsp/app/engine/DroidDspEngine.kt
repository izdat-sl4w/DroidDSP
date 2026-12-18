package com.droiddsp.app.engine

import android.content.Context
import android.media.audiofx.AudioEffect
import android.util.Log
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import java.lang.reflect.Constructor
import java.lang.reflect.InvocationTargetException
import java.lang.reflect.Method
import java.nio.ByteBuffer
import java.nio.ByteOrder
import java.util.UUID

data class EngineState(
    val effectAvailable: Boolean = false,
    val connected: Boolean = false,
    val enabled: Boolean = false,
    val sampleRate: Int = 0,
    val blockSize: Int = 0,
    val blockSizeMax: Int = 0,
    val pid: Int = 0,
    val commits: Int = 0,
    val lastError: String? = null,
    val config: DroidDspConfig? = null,
)

class DroidDspException(message: String) : Exception(message)

/**
 * Passerelle unique vers l'effet système AudioEffect (UUID JamesDSP/DroidDSP).
 * Toutes les méthodes sont synchronisées : le service et l'activité partagent le même processus.
 */
object DroidDspEngine {
    private const val TAG = "DroidDspEngine"
    private const val MSG_LIB_MISSING =
        "Bibliothèque droiddsp introuvable. Installe le module Magisk DroidDSP puis redémarre la Thor."

    private val lock = Any()
    private var effect: AudioEffect? = null

    private val _state = MutableStateFlow(EngineState())
    val state: StateFlow<EngineState> = _state.asStateFlow()

    private val ctor: Constructor<AudioEffect> by lazy {
        AudioEffect::class.java.getConstructor(
            UUID::class.java,
            UUID::class.java,
            Int::class.javaPrimitiveType,
            Int::class.javaPrimitiveType,
        )
    }
    private val setParameterMethod: Method by lazy {
        AudioEffect::class.java.getMethod(
            "setParameter", ByteArray::class.java, ByteArray::class.java,
        )
    }
    private val getParameterMethod: Method by lazy {
        AudioEffect::class.java.getMethod(
            "getParameter", ByteArray::class.java, ByteArray::class.java,
        )
    }

    val isConnected: Boolean
        get() = synchronized(lock) { effect != null }

    /** Interroge AudioFlinger pour savoir si la bibliothèque droiddsp est chargée. */
    fun refreshAvailability() {
        val available = try {
            AudioEffect.queryEffects().orEmpty().any { it.uuid == DroidDspProtocol.EFFECT_UUID }
        } catch (t: Throwable) {
            Log.w(TAG, "queryEffects a échoué", t)
            false
        }
        synchronized(lock) {
            val cur = _state.value
            val clearMissingLib = available && cur.lastError == MSG_LIB_MISSING
            _state.value = cur.copy(
                effectAvailable = available,
                lastError = if (clearMissingLib) null else cur.lastError,
            )
        }
    }

    /**
     * Crée l'effet (si besoin) et l'active/désactive. Retourne false et renseigne lastError
     * en cas d'échec (bibliothèque absente, effet refusé...).
     */
    fun connect(enabled: Boolean): Boolean = synchronized(lock) {
        try {
            val available = try {
                AudioEffect.queryEffects().orEmpty().any { it.uuid == DroidDspProtocol.EFFECT_UUID }
            } catch (t: Throwable) {
                Log.w(TAG, "queryEffects a échoué", t)
                false
            }
            if (!available) {
                releaseLocked()
                _state.value = _state.value.copy(
                    effectAvailable = false,
                    connected = false,
                    enabled = false,
                    lastError = MSG_LIB_MISSING,
                )
                return false
            }
            if (effect == null) {
                effect = ctor.newInstance(
                    DroidDspProtocol.EFFECT_TYPE,
                    DroidDspProtocol.EFFECT_UUID,
                    0, // priorité
                    0, // session 0 = sortie globale
                )
            }
            val eff = effect ?: throw DroidDspException("Effet indisponible")
            eff.enabled = enabled
            val info = readInfo(eff)
            _state.value = _state.value.copy(
                effectAvailable = true,
                connected = true,
                enabled = enabled,
                sampleRate = info.sampleRate,
                blockSize = info.blockSize,
                blockSizeMax = info.blockSizeMax,
                pid = info.pid,
                commits = info.commits,
                lastError = null,
            )
            true
        } catch (t: Throwable) {
            val msg = humanError(t)
            Log.e(TAG, "connect a échoué : $msg", t)
            releaseLocked()
            _state.value = _state.value.copy(
                connected = false,
                enabled = false,
                sampleRate = 0,
                blockSize = 0,
                blockSizeMax = 0,
                pid = 0,
                commits = 0,
                lastError = msg,
            )
            false
        }
    }

    fun disconnect() {
        synchronized(lock) {
            releaseLocked()
            _state.value = _state.value.copy(
                connected = false,
                enabled = false,
                sampleRate = 0,
                blockSize = 0,
                blockSizeMax = 0,
                pid = 0,
                commits = 0,
            )
        }
    }

    fun updateConfigMirror(config: DroidDspConfig) {
        synchronized(lock) {
            _state.value = _state.value.copy(config = config)
        }
    }

    fun reportError(message: String) {
        synchronized(lock) {
            _state.value = _state.value.copy(lastError = message)
        }
    }

    /**
     * Relit sample rate / block size / PID sans recréer l'effet.
     * Retourne false si le moteur a disparu (audioserver redémarré, bibliothèque retirée...).
     */
    fun refreshInfo(): Boolean {
        synchronized(lock) {
            val eff = effect ?: return false
            return try {
                val info = readInfo(eff)
                if (info.pid <= 0 && info.sampleRate <= 0) {
                    releaseLocked()
                    _state.value = _state.value.copy(
                        connected = false,
                        enabled = false,
                        sampleRate = 0,
                        blockSize = 0,
                        blockSizeMax = 0,
                        pid = 0,
                        commits = 0,
                        lastError = "Connexion au moteur perdue. Réactive DroidDSP.",
                    )
                    return false
                }
                _state.value = _state.value.copy(
                    connected = true,
                    enabled = eff.enabled,
                    sampleRate = info.sampleRate,
                    blockSize = info.blockSize,
                    blockSizeMax = info.blockSizeMax,
                    pid = info.pid,
                    commits = info.commits,
                    lastError = null,
                )
                true
            } catch (t: Throwable) {
                Log.w(TAG, "refreshInfo a échoué", t)
                false
            }
        }
    }

    /**
     * Envoie toute la configuration au moteur : limiteur + post-gain, puis modules.
     * L'effet doit être connecté (connect(true) au préalable).
     */
    fun applyConfig(context: Context, config: DroidDspConfig): Boolean = synchronized(lock) {
        val eff = effect ?: return false
        try {
            if (!eff.enabled) eff.enabled = true

            // 1. Limiteur + post-gain (commande 1500 : seuil dB, release ms, post-gain dB)
            sendOutputControl(eff, config.limiterThresholdDb, config.limiterReleaseMs, config.postGainDb)

            // 2. Remise à zéro de tous les modules avant d'appliquer le preset
            DroidDspProtocol.ALL_SWITCHES.forEach { setShort(eff, it, 0) }
            eff.enabled = true

            // 3. EQ à réponse arbitraire (GraphicEQ)
            if (config.graphicEqEnabled && config.graphicEq.isNotBlank()) {
                sendCharBuffer(eff, DroidDspProtocol.CMD_COMMIT_ARB_EQ, config.graphicEq)
                setInt(eff, DroidDspProtocol.CMD_HASH_ARB_EQ, DroidDspProtocol.crc32(config.graphicEq))
                setShort(eff, DroidDspProtocol.CMD_SW_ARB_EQ, 1)
            }

            // 4. Liveprog (script EEL, ici l'élargisseur stéréo)
            val liveprogPath = config.liveprogPath
            if (config.liveprogEnabled && !liveprogPath.isNullOrBlank()) {
                val script = PresetRepository.loadLiveProg(context, liveprogPath)
                sendCharBuffer(eff, DroidDspProtocol.CMD_COMMIT_LIVEPROG, script)
                setInt(eff, DroidDspProtocol.CMD_HASH_LIVEPROG, DroidDspProtocol.crc32(script))
                setShort(eff, DroidDspProtocol.CMD_SW_LIVEPROG, 1)
            }

            val info = readInfo(eff)
            _state.value = _state.value.copy(
                connected = true,
                enabled = true,
                config = config,
                sampleRate = info.sampleRate,
                blockSize = info.blockSize,
                blockSizeMax = info.blockSizeMax,
                pid = info.pid,
                commits = info.commits,
                lastError = null,
            )
            true
        } catch (t: Throwable) {
            val msg = humanError(t)
            Log.e(TAG, "applyConfig a échoué : $msg", t)
            _state.value = _state.value.copy(lastError = msg)
            false
        }
    }

    /** Mise à jour à chaud du limiteur / post-gain (sans renvoyer l'EQ). */
    fun updateOutputControl(thresholdDb: Float, releaseMs: Float, postGainDb: Float): Boolean =
        synchronized(lock) {
            val eff = effect ?: return false
            return try {
                sendOutputControl(eff, thresholdDb, releaseMs, postGainDb)
                val cfg = _state.value.config?.copy(
                    limiterThresholdDb = thresholdDb,
                    limiterReleaseMs = releaseMs,
                    postGainDb = postGainDb,
                )
                _state.value = _state.value.copy(config = cfg, lastError = null)
                true
            } catch (t: Throwable) {
                val msg = humanError(t)
                Log.e(TAG, "updateOutputControl a échoué : $msg", t)
                _state.value = _state.value.copy(lastError = msg)
                false
            }
        }

    // ---------------------------------------------------------------------------------------------
    // Détails protocole
    // ---------------------------------------------------------------------------------------------

    private data class Info(
        val sampleRate: Int = 0,
        val blockSize: Int = 0,
        val blockSizeMax: Int = 0,
        val pid: Int = 0,
        val commits: Int = 0,
    )

    private fun readInfo(eff: AudioEffect): Info = Info(
        sampleRate = getIntOrZero(eff, DroidDspProtocol.GET_SAMPLE_RATE),
        blockSize = getIntOrZero(eff, DroidDspProtocol.GET_BLOCK_SIZE),
        blockSizeMax = getIntOrZero(eff, DroidDspProtocol.GET_BLOCK_SIZE_MAX),
        pid = getIntOrZero(eff, DroidDspProtocol.GET_PID),
        commits = getIntOrZero(eff, DroidDspProtocol.GET_PARAM_COMMITS),
    )

    private fun sendOutputControl(eff: AudioEffect, thresholdDb: Float, releaseMs: Float, postGainDb: Float) {
        setFloats(
            eff,
            DroidDspProtocol.CMD_OUTPUT_CONTROL,
            floatArrayOf(thresholdDb, releaseMs, postGainDb),
        )
    }

    /** Envoie une chaîne au moteur : 8888 (allocation) -> 12001 x N (blocs) -> commit -> hash. */
    private fun sendCharBuffer(eff: AudioEffect, commitCmd: Int, text: String) {
        val chunks = DroidDspProtocol.stringChunks(text)
        setInts(eff, DroidDspProtocol.CMD_CHAR_BUFFER_INFO, intArrayOf(chunks.size, DroidDspProtocol.CHAR_CHUNK_SIZE))
        chunks.forEach { chunk -> setBytes(eff, DroidDspProtocol.CMD_CHAR_PARTITION, chunk) }
        setShort(eff, commitCmd, 1)
    }

    private fun invokeSet(eff: AudioEffect, cmd: Int, value: ByteArray): Int {
        val ret = setParameterMethod.invoke(eff, DroidDspProtocol.paramBytes(cmd), value) as Int
        if (ret != AudioEffect.SUCCESS) {
            throw DroidDspException("setParameter($cmd) a renvoyé $ret")
        }
        return ret
    }

    private fun setShort(eff: AudioEffect, cmd: Int, value: Int) =
        invokeSet(eff, cmd, DroidDspProtocol.shorts(value.toShort()))

    private fun setInt(eff: AudioEffect, cmd: Int, value: Int) =
        invokeSet(eff, cmd, DroidDspProtocol.ints(value))

    private fun setInts(eff: AudioEffect, cmd: Int, values: IntArray) =
        invokeSet(eff, cmd, DroidDspProtocol.ints(*values))

    private fun setFloats(eff: AudioEffect, cmd: Int, values: FloatArray) =
        invokeSet(eff, cmd, DroidDspProtocol.floats(*values))

    private fun setBytes(eff: AudioEffect, cmd: Int, value: ByteArray) =
        invokeSet(eff, cmd, value)

    private fun getIntOrZero(eff: AudioEffect, cmd: Int): Int {
        return try {
            val out = ByteArray(4)
            val ret = getParameterMethod.invoke(eff, DroidDspProtocol.paramBytes(cmd), out) as Int
            if (ret < 0) 0 else ByteBuffer.wrap(out).order(ByteOrder.LITTLE_ENDIAN).int
        } catch (t: Throwable) {
            Log.w(TAG, "getParameter($cmd) a échoué", t)
            0
        }
    }

    private fun releaseLocked() {
        runCatching { effect?.enabled = false }
        runCatching { effect?.release() }
        effect = null
    }

    private fun humanError(t: Throwable): String {
        var root: Throwable = t
        while (root is InvocationTargetException && root.targetException != null) {
            root = root.targetException
        }
        val detail = root.message ?: root.javaClass.simpleName
        return "Erreur moteur : $detail"
    }
}
