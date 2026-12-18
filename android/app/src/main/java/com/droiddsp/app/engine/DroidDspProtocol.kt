package com.droiddsp.app.engine

import java.nio.ByteBuffer
import java.nio.ByteOrder
import java.nio.charset.StandardCharsets
import java.util.UUID
import java.util.zip.CRC32

/**
 * Protocole de contrôle du moteur DroidDSP (libdroiddsp.so, base JamesDSP).
 *
 * L'application ouvre l'effet système via AudioEffect puis échange des couples
 * (commande 32 bits, valeur binaire) avec EFFECT_CMD_SET_PARAM / EFFECT_CMD_GET_PARAM.
 */
object DroidDspProtocol {
    val EFFECT_TYPE: UUID = UUID.fromString("f98765f4-c321-5de6-9a45-123459495ab2")
    val EFFECT_UUID: UUID = UUID.fromString("f27317f4-c984-4de6-9a90-545759495bf2")

    // --- Paramètres de sortie / modules (SET_PARAM) ---
    const val CMD_OUTPUT_CONTROL = 1500          // float[3] : seuil (dB), release (ms), post-gain (dB)
    const val CMD_BASS_MAX_GAIN = 112            // short
    const val CMD_COMPANDER = 115                // float[17] : timeconstant, granularity, tfresolution + 14 bandes
    const val CMD_FIR_EQ = 116                   // float[32] : filtertype, interpolation + 15 fréquences + 15 gains
    const val CMD_REVERB_PRESET = 128            // short
    const val CMD_STEREO_WIDE_LEVEL = 137        // short (0..100 -> 0.00..1.00)
    const val CMD_ANALOG_DRIVE = 150             // short (x1000)
    const val CMD_BS2B_MODE = 188                // short

    const val CMD_SW_COMPANDER = 1200
    const val CMD_SW_BASS = 1201
    const val CMD_SW_FIR_EQ = 1202
    const val CMD_SW_REVERB = 1203
    const val CMD_SW_STEREO_WIDE = 1204
    const val CMD_SW_CONVOLVER = 1205
    const val CMD_SW_ANALOG = 1206
    const val CMD_SW_BS2B = 1208
    const val CMD_SW_ARB_EQ = 1210
    const val CMD_SW_DDC = 1212
    const val CMD_SW_LIVEPROG = 1213

    const val CMD_CHAR_BUFFER_INFO = 8888        // int[2] : nombre de blocs, taille d'un bloc (256)
    const val CMD_IR_BUFFER_INFO = 9999          // int[4] : frames, canaux, 0, nombre de blocs
    const val CMD_IR_PARTITION = 12000           // float[4096]
    const val CMD_CHAR_PARTITION = 12001         // char[256]
    const val CMD_COMMIT_IR = 10004              // short 1
    const val CMD_COMMIT_ARB_EQ = 10006          // short 1
    const val CMD_COMMIT_DDC = 10009             // short 1
    const val CMD_COMMIT_LIVEPROG = 10010        // short 1
    const val CMD_HASH_ARB_EQ = 25000            // int
    const val CMD_HASH_DDC = 25001               // int
    const val CMD_HASH_LIVEPROG = 25002          // int
    const val CMD_HASH_CONVOLVER = 25003         // int

    // --- Découverte / état (GET_PARAM) ---
    const val GET_PARAM_COMMITS = 19998
    const val GET_BLOCK_SIZE = 19999
    const val GET_BLOCK_SIZE_MAX = 20000
    const val GET_SAMPLE_RATE = 20001
    const val GET_PID = 20002
    const val GET_HASH_ARB_EQ = 30000
    const val GET_HASH_DDC = 30001
    const val GET_HASH_LIVEPROG = 30002
    const val GET_HASH_CONVOLVER = 30003

    const val CHAR_CHUNK_SIZE = 256
    const val IR_CHUNK_SIZE = 4096

    /** Interrupteurs à remettre à zéro avant d'appliquer une configuration. */
    val ALL_SWITCHES = intArrayOf(
        CMD_SW_COMPANDER,
        CMD_SW_BASS,
        CMD_SW_FIR_EQ,
        CMD_SW_REVERB,
        CMD_SW_STEREO_WIDE,
        CMD_SW_CONVOLVER,
        CMD_SW_ANALOG,
        CMD_SW_BS2B,
        CMD_SW_ARB_EQ,
        CMD_SW_DDC,
        CMD_SW_LIVEPROG,
    )

    fun paramBytes(cmd: Int): ByteArray =
        ByteBuffer.allocate(4).order(ByteOrder.LITTLE_ENDIAN).putInt(cmd).array()

    fun shorts(vararg values: Short): ByteArray {
        val buf = ByteBuffer.allocate(values.size * 2).order(ByteOrder.LITTLE_ENDIAN)
        values.forEach { buf.putShort(it) }
        return buf.array()
    }

    fun ints(vararg values: Int): ByteArray {
        val buf = ByteBuffer.allocate(values.size * 4).order(ByteOrder.LITTLE_ENDIAN)
        values.forEach { buf.putInt(it) }
        return buf.array()
    }

    fun floats(vararg values: Float): ByteArray {
        val buf = ByteBuffer.allocate(values.size * 4).order(ByteOrder.LITTLE_ENDIAN)
        values.forEach { buf.putFloat(it) }
        return buf.array()
    }

    /** Découpe une chaîne ASCII en blocs de 256 octets complétés par des zéros, comme l'app d'origine. */
    fun stringChunks(text: String): List<ByteArray> {
        val ascii = text.toByteArray(StandardCharsets.US_ASCII)
        val count = (ascii.size + CHAR_CHUNK_SIZE - 1) / CHAR_CHUNK_SIZE
        return (0 until count).map { i ->
            val chunk = ByteArray(CHAR_CHUNK_SIZE)
            val start = i * CHAR_CHUNK_SIZE
            val len = minOf(CHAR_CHUNK_SIZE, ascii.size - start)
            System.arraycopy(ascii, start, chunk, 0, len)
            chunk
        }
    }

    /** CRC32 identique à HashString() de l'application d'origine. */
    fun crc32(text: String): Int =
        CRC32().apply { update(text.toByteArray(StandardCharsets.UTF_8)) }.value.toInt()
}
