package com.openminis.app.tools

import org.junit.Assert.assertEquals
import org.junit.Test

/**
 * [T-batch-same-path-writers] Two file_edit / file_write calls to the same
 * file in one batch ran concurrently: both read the original, each wrote its
 * own result, and the loser's edit silently never took effect (the upstream
 * beta's "several edits to one file in the same turn where only some took
 * effect"). Same-path writers must serialize; independent files stay
 * concurrent.
 */
class BatchSamePathWritersTest {

    @Test
    fun `a second edit to the same path waits for the first`() {
        val names = listOf("file_edit", "file_edit")
        val paths = listOf("/a/x.txt", "/a/x.txt")
        assertEquals(listOf(0), BatchToolOrder.samePathWritersBefore(1, names, paths))
    }

    @Test
    fun `edits to different paths do not wait`() {
        val names = listOf("file_edit", "file_edit")
        val paths = listOf("/a/x.txt", "/a/y.txt")
        assertEquals(emptyList<Int>(), BatchToolOrder.samePathWritersBefore(1, names, paths))
    }

    @Test
    fun `file_write waits for an earlier edit of the same file`() {
        val names = listOf("file_edit", "shell_execute", "file_write")
        val paths = listOf("/a/x.txt", null, "/a/x.txt")
        assertEquals(listOf(0), BatchToolOrder.samePathWritersBefore(2, names, paths))
    }

    @Test
    fun `shell_execute never path-orders`() {
        val names = listOf("shell_execute", "shell_execute")
        val paths = listOf("/a/x.txt", "/a/x.txt")
        assertEquals(emptyList<Int>(), BatchToolOrder.samePathWritersBefore(1, names, paths))
    }

    @Test
    fun `a missing path opts out`() {
        val names = listOf("file_edit", "file_edit")
        val paths = listOf("/a/x.txt", null)
        assertEquals(emptyList<Int>(), BatchToolOrder.samePathWritersBefore(1, names, paths))
    }
}
