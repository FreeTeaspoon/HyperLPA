package app.hyperlpa.ui.components

import java.io.File
import org.junit.Assert.assertEquals
import org.junit.Test

class ProfileArtworkSnapshotsTest {
    @Test
    fun sortingReadsEachTimestampOnceEvenWhenFilesChange() {
        val files = List(96) { index -> ChangingArtworkFile(index.toLong()) }
        val shuffled = files.shuffled(kotlin.random.Random(31))

        assertEquals(files.reversed(), newestArtworkSnapshots(shuffled))
        assertEquals(List(files.size) { 1 }, files.map { it.timestampReads })
    }

    private class ChangingArtworkFile(private val initialTimestamp: Long) : File("artwork-$initialTimestamp.png") {
        var timestampReads = 0
            private set

        override fun lastModified(): Long {
            timestampReads++
            return if (timestampReads == 1) initialTimestamp else 0L
        }
    }
}
