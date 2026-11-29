package com.openminis.app.tools

/**
 * [T-batch-read-after-write] Which calls of one tool batch must wait for which
 * (iOS BatchToolOrder, 1eb3e2bef; Windows `writers_before`). A reader
 * (`read_image`, `file_read`) waits for every writer (`shell_execute`,
 * `file_write`, `file_edit`) that precedes it in the batch, because models
 * routinely write a file and read it in the same turn. Nothing else is
 * ordered: writers, browser calls, sub agents and readers with no writer
 * before them still start together.
 */
object BatchToolOrder {
    val WRITERS: Set<String> = setOf("shell_execute", FileWriteTool.NAME, FileEditTool.NAME)
    val READERS: Set<String> = setOf(ReadImageTool.NAME, FileReadTool.NAME)

    /** Writers whose target is a single file named in the call args. */
    val PATH_WRITERS: Set<String> = setOf(FileWriteTool.NAME, FileEditTool.NAME)

    /** Indices of the writers the call at [index] must wait for (empty unless it is a reader). */
    fun writersBefore(index: Int, names: List<String>): List<Int> {
        if (index !in names.indices || names[index] !in READERS) return emptyList()
        return (0 until index).filter { names[it] in WRITERS }
    }

    /**
     * [T-batch-same-path-writers] Indices of earlier same-path writers the
     * call at [index] must wait for. Two file_edit / file_write calls to the
     * SAME file in one batch otherwise run concurrently: both read the
     * original, each writes its own result, and the loser's edit silently
     * never took effect ("several edits to one file in the same turn where
     * only some took effect", fixed in the upstream beta too). shell_execute
     * is excluded - its targets are opaque. Paths compare as exact arg
     * strings; models repeat the same literal for the same file.
     */
    fun samePathWritersBefore(index: Int, names: List<String>, paths: List<String?>): List<Int> {
        if (index !in names.indices || names[index] !in PATH_WRITERS) return emptyList()
        val target = paths.getOrNull(index)?.takeIf { it.isNotBlank() } ?: return emptyList()
        return (0 until index).filter { names[it] in PATH_WRITERS && paths.getOrNull(it) == target }
    }
}
