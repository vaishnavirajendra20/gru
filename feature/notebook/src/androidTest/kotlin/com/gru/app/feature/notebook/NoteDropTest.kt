package com.gru.app.feature.notebook

import android.content.ClipData
import android.os.PersistableBundle
import com.gru.app.core.model.NoteDrag
import com.gru.app.core.model.SourceLink
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class NoteDropTest {
    @Test
    fun wordsFromAFileKeepWhereTheyAreFrom() {
        val clip = ClipData.newPlainText(null, "osmosis")
        clip.description.extras =
            PersistableBundle().apply {
                putString(NoteDrag.DOCUMENT, "doc")
                putInt(NoteDrag.PAGE, 4)
            }
        assertEquals("osmosis" to SourceLink("doc", 4), dropped(clip))
    }

    @Test
    fun wordsFromElsewhereHaveNoSourceAndNothingIsNotDropped() {
        assertEquals("hello" to null, dropped(ClipData.newPlainText(null, "hello")))
        assertNull(dropped(ClipData.newPlainText(null, "  ")))
    }
}
