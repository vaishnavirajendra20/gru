package com.gru.app.core.model

import java.io.DataInputStream
import java.io.DataOutputStream
import java.io.IOException
import java.io.InputStream
import java.io.OutputStream
import java.util.zip.CRC32
import java.util.zip.CheckedInputStream
import java.util.zip.CheckedOutputStream

/** What a stroke was drawn with. The order is part of the file format: add at the end only. */
enum class InkTool { PEN, HIGHLIGHTER }

/**
 * One sample of the pen. [x] and [y] are in sheet units, [pressure] from 0 to 1, [tilt] in radians from upright, [time]
 * in milliseconds since the stroke began.
 */
data class InkPoint(
    val x: Float,
    val y: Float,
    val pressure: Float = 1f,
    val tilt: Float = 0f,
    val time: Int = 0,
)

/** One line as it was drawn. It is never changed; editing replaces it. */
data class InkStroke(
    val tool: InkTool,
    /** As 0xAARRGGBB. */
    val colour: Int,
    val width: Float,
    val points: List<InkPoint>,
    /** When it was begun, in milliseconds since 1970. */
    val startedAt: Long = 0,
)

/**
 * A drawing: its strokes in the order they were drawn, on a sheet [WIDTH] units wide and [height] high. Units do not
 * depend on the screen, so ink stays where it was put at any zoom.
 */
data class InkSheet(
    val strokes: List<InkStroke> = emptyList(),
    val height: Float = PAGE_HEIGHT,
    /** Strokes that were rubbed out or moved since, each as it was first drawn. Nothing drawn is ever thrown away. */
    val past: List<InkStroke> = emptyList(),
) {
    companion object {
        const val WIDTH = 1000f

        /** The height of an A4 sheet of that width. */
        const val PAGE_HEIGHT = 1414f
        const val MORE_HEIGHT = 707f
        const val MOST_HEIGHT = 20 * PAGE_HEIGHT
    }
}

/**
 * The stroke file, version 2, big-endian: a header, the strokes on the sheet, the strokes taken off it, and a CRC-32 of
 * everything before it. Version 1, which had neither of the last two, is still read and is rewritten as 2.
 */
object InkFile {
    private const val MAGIC = 0x4752494B // "GRIK"
    private const val VERSION = 2

    // Far more than a sheet holds; a damaged file must not make the app ask for all the memory there is.
    private const val MOST = 1_000_000

    fun write(
        sheet: InkSheet,
        out: OutputStream,
    ) {
        val sum = CRC32()
        val data = DataOutputStream(CheckedOutputStream(out, sum).buffered())
        data.writeInt(MAGIC)
        data.writeInt(VERSION)
        data.writeFloat(sheet.height)
        data.strokes(sheet.strokes)
        data.strokes(sheet.past)
        data.flush()
        DataOutputStream(out).apply {
            writeInt(sum.value.toInt())
            flush()
        }
    }

    /** Throws [IOException] for a file that is not a whole, unchanged stroke file. */
    fun read(input: InputStream): InkSheet {
        val sum = CRC32()
        val buffered = input.buffered()
        val data = DataInputStream(CheckedInputStream(buffered, sum))
        if (data.readInt() != MAGIC) throw IOException("not a stroke file")
        val version = data.readInt()
        if (version !in 1..VERSION) throw IOException("not a stroke file this app can read")
        val height = data.readFloat()
        val strokes = data.strokes()
        if (version == 1) return InkSheet(strokes, height)
        val past = data.strokes()
        val expected = sum.value.toInt()
        if (DataInputStream(buffered).readInt() != expected) throw IOException("damaged stroke file")
        return InkSheet(strokes, height, past)
    }

    private fun DataOutputStream.strokes(strokes: List<InkStroke>) {
        writeInt(strokes.size)
        strokes.forEach { stroke ->
            writeByte(stroke.tool.ordinal)
            writeInt(stroke.colour)
            writeFloat(stroke.width)
            writeLong(stroke.startedAt)
            writeInt(stroke.points.size)
            stroke.points.forEach {
                writeFloat(it.x)
                writeFloat(it.y)
                writeFloat(it.pressure)
                writeFloat(it.tilt)
                writeInt(it.time)
            }
        }
    }

    private fun DataInputStream.strokes(): List<InkStroke> = List(count()) { stroke() }

    private fun DataInputStream.count(): Int = readInt().also { if (it !in 0..MOST) throw IOException("damaged stroke file") }

    private fun DataInputStream.stroke(): InkStroke {
        val tool = InkTool.entries.getOrNull(readByte().toInt()) ?: throw IOException("unknown pen")
        val colour = readInt()
        val width = readFloat()
        val startedAt = readLong()
        val points = List(count()) { InkPoint(readFloat(), readFloat(), readFloat(), readFloat(), readInt()) }
        return InkStroke(tool, colour, width, points, startedAt)
    }
}
