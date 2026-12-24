package com.gru.app.core.model

import java.io.DataInputStream
import java.io.DataOutputStream
import java.io.IOException
import java.io.InputStream
import java.io.OutputStream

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
) {
    companion object {
        const val WIDTH = 1000f

        /** The height of an A4 sheet of that width. */
        const val PAGE_HEIGHT = 1414f
        const val MORE_HEIGHT = 707f
        const val MOST_HEIGHT = 20 * PAGE_HEIGHT
    }
}

/** The stroke file, version 1: a header, then each stroke with its points, big-endian. */
object InkFile {
    private const val MAGIC = 0x4752494B // "GRIK"
    private const val VERSION = 1

    // Far more than a sheet holds; a damaged file must not make the app ask for all the memory there is.
    private const val MOST = 1_000_000

    fun write(
        sheet: InkSheet,
        out: OutputStream,
    ) {
        DataOutputStream(out.buffered()).apply {
            writeInt(MAGIC)
            writeInt(VERSION)
            writeFloat(sheet.height)
            writeInt(sheet.strokes.size)
            sheet.strokes.forEach { stroke ->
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
            flush()
        }
    }

    /** Throws [IOException] for a file that is not a whole stroke file. */
    fun read(input: InputStream): InkSheet {
        val data = DataInputStream(input.buffered())
        if (data.readInt() != MAGIC || data.readInt() != VERSION) throw IOException("not a stroke file")
        val height = data.readFloat()
        val strokes = List(data.count()) { data.stroke() }
        return InkSheet(strokes, height)
    }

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
