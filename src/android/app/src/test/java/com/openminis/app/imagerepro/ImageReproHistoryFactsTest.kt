package com.openminis.app.imagerepro

import com.openminis.app.ProductionSources
import com.openminis.app.data.ContextSizeMeter
import com.openminis.app.data.model.AgentContentPart
import com.openminis.app.data.model.LLMMessage
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Ignore
import org.junit.Test

/**
 * Image-pipeline repro, Android: history — what the live turn holds, what is
 * persisted, what a reload rebuilds — and the facts behind P-a1/2/3/8/9.
 *
 * ChatViewModel cannot be constructed in a JVM test (Room + Context), and its
 * send / persist / rebuild functions are private. So each fact is pinned two
 * ways: the real downstream function where one exists (ContextSizeMeter), and
 * the exact production lines as anchors. An anchor that no longer exists
 * fails the test, so these never silently describe code that has moved on;
 * they also pin the shapes ImageReproWire builds for the wire tests.
 */
class ImageReproHistoryFactsTest {

    private val vm by lazy { ProductionSources.read("ui/chat/ChatViewModel.kt") }

    private fun fn(signature: String): String {
        val start = vm.indexOf(signature)
        assertTrue("anchor missing: $signature", start >= 0)
        return vm.substring(start).substringBefore("\n    }\n")
    }

    private fun assertOrdered(src: String, vararg anchors: String) {
        var at = -1
        for (a in anchors) {
            val i = src.indexOf(a, at + 1)
            assertTrue("anchor missing or out of order: $a", i > at)
            at = i
        }
    }

    // ── P-a1: one image, two holders, counted twice ─────────────────────────

    /** (A) P-a1: the live and rebuilt user turns put the SAME array in imageParts and contentParts.ImageData. */
    @Test fun `P-a1 shape - send path and rebuild both hold each image twice`() {
        // The model-image builder moved verbatim to ChatAttachmentIngest.
        val helper = fn("fun addModelImage(\n        parts: MutableList<AgentContentPart>,")
        assertOrdered(helper,
            "if (path != null) add(AgentContentPart.Text(\"[attached image: \$path]\"))",
            "add(AgentContentPart.ImageData(part.data, part.mimeType, linuxPath = path",
            "if (note != null) add(AgentContentPart.Text(note))")
        // The live user turn is ChatAttachmentIngest.liveUserTurn: one
        // LLMMessage carrying the same arrays in imageParts and contentParts.
        assertOrdered(vm,
            "addModelImage(userContentParts, part, imageUploadPaths.getOrNull(idx), imageModelNotes.getOrNull(idx), visionPlaceholderFor)",
            "imageParts = imageParts,",
            "contentParts = userContentParts,")
        // The reload rebuild moved verbatim to ChatHistoryRebuild.toLLMMessage.
        val rebuild = fn("fun toLLMMessage(\n        entity: MessageEntity,")
        assertOrdered(rebuild,
            "imageParts.add(LLMMessage.ImagePart(bytes, sendMime, linuxPath = restoredPath",
            "contentParts.add(AgentContentPart.ImageData(bytes, sendMime, linuxPath = restoredPath")
    }

    /** (A) P-a1: ContextSizeMeter counts that image twice (real function, live-shaped message). */
    @Test fun `P-a1 estimateTokens counts a user image twice`() {
        val img = ImageReproFixtures.jpeg(64, 32)
        val live = ImageReproWire.liveUserTurn("look", img, "image/jpeg", "/var/minis/attachments/uploads/a.jpg")
        val once = live.copy(imageParts = emptyList())
        val perImage = ContextSizeMeter.imageTokens(img)
        val both = ContextSizeMeter.estimateTokens(live)
        val single = ContextSizeMeter.estimateTokens(once)
        println("[REPRO] P-a1 tokens | live-shaped=$both without-imageParts=$single imageTokens=$perImage (JVM: BitmapFactory stub → fallback ${perImage})")
        assertTrue(perImage > 0)
        assertEquals(single + perImage, both)
    }

    /** (B) P-a1: an image is counted once. */
    @Ignore("known gap P-a1: ContextPolicy.estimateTokens adds imageParts on top of contentParts.ImageData")
    @Test fun `desired - a user image is counted once`() {
        val img = ImageReproFixtures.jpeg(64, 32)
        val live = ImageReproWire.liveUserTurn("look", img, "image/jpeg", "/var/minis/attachments/uploads/a.jpg")
        assertEquals(ContextSizeMeter.estimateTokens(live.copy(imageParts = emptyList())), ContextSizeMeter.estimateTokens(live))
    }

    /** (A) the agent loop never passes a top-level imageParts, so the OpenAI Responses duplicate (wire test) does not occur there. */
    @Test fun `agent loop streamMessage call passes no top-level imageParts`() {
        val loop = vm.substring(vm.indexOf("suspend fun runAgentLoop"))
        val call = loop.substring(loop.indexOf("currentProvider.streamMessage(")).substringBefore("\n                        )\n")
        // The request (with the image budget already applied by the context
        // builder) goes in as requestMessages; no top-level imageParts.
        assertTrue(call.contains("requestMessages"))
        assertFalse(call.contains("imageParts"))
        assertTrue("the budget runs when the request context is built",
            vm.contains("RequestContextBuilder.applyRequestBudget(messages, ::requestBudgetSpillRoot, ::onRequestBudgetPlan)"))
    }

    // ── P-a2 / S7: tool images are not persisted ────────────────────────────

    /** (A) P-a2 / S7: live tool results carry the image; persistence writes text only; reload restores text only. */
    @Test fun `P-a2 tool images reach the live history but are neither persisted nor rebuilt`() {
        assertTrue("live: the tool's image goes into the ToolResult", vm.contains("imageData = result.imageData,"))
        // The persisted JSON is built by ChatPartsJson.toolResultPartsJson.
        val persist = fn("fun toolResultPartsJson(")
        val json = persist.substringAfter("append(\"\"\"").substringBefore("\"\"\")")
        assertTrue(json.contains("\"type\":\"toolResult\""))
        for (key in listOf("image", "Image", "mediaRef", "linuxPath")) {
            assertFalse("persisted toolResult JSON has '$key'", json.contains(key))
        }
        val rebuild = fn("fun toLLMMessage(\n        entity: MessageEntity,")
        val branch = rebuild.substringAfter("\"toolResult\" -> {").substringBefore("\"mediaRef\" -> {")
        assertTrue(branch.contains("AgentContentPart.ToolResult("))
        assertFalse("rebuilt ToolResult has no image", branch.contains("imageData"))
    }

    /** (B) P-a2: the tool image is written somewhere a reload can find it. */
    @Ignore("known gap #412 / P-a2: persistToolResultMessage stores output text only")
    @Test fun `desired - persisted tool result references its image`() {
        val json = fn("private suspend fun persistToolResultMessage(")
        assertTrue(json.contains("image"))
    }

    // ── P-a3: rebuild reads the whole original; a missing file is skipped ──

    /** (A) P-a3: exists-check → continue, full readBytes, THEN the (path,size,mtime)-cached downscale. */
    @Test fun `P-a3 rebuild reads the full original before the cache, and skips a missing file silently`() {
        // The rebuild moved verbatim to ChatHistoryRebuild.toLLMMessage.
        val rebuild = fn("fun toLLMMessage(\n        entity: MessageEntity,")
        assertOrdered(rebuild,
            "if (!mime.startsWith(\"image/\")) continue",
            "if (!file.exists()) continue",
            "val original = try { file.readBytes() } catch (_: Exception) { continue }",
            "val downscaled = ImageBudget.downscaleForModel(file, original)")
        val image = rebuild.substringAfter("if (!mime.startsWith(\"image/\")) continue").substringBefore("val downscaled =")
        assertFalse("no placeholder for a missing image", image.contains("Text("))
        // The cache needs the bytes already read: they are a parameter.
        val budget = ProductionSources.read("provider/ImageBudget.kt")
        assertTrue(budget.contains("fun downscaleForModel(file: java.io.File, bytes: ByteArray): Downscaled? {"))
        // Contrast: a missing PASTED file does get a placeholder (T-android-paste-missing-file).
        assertTrue(rebuild.contains("val resolved = body ?: PastedMedia.MISSING_PLACEHOLDER"))
    }

    /** (B) P-a3: a missing image becomes visible text, like a missing pasted file. */
    @Ignore("known gap P-a3: toLLMMessage `if (!file.exists()) continue` drops the image with no trace")
    @Test fun `desired - a missing image file leaves a placeholder`() {
        val rebuild = fn("private fun MessageEntity.toLLMMessage(): LLMMessage {")
        assertFalse(rebuild.contains("if (!file.exists()) continue"))
    }

    // ── N1: caption only on the live turn ───────────────────────────────────

    /** (A) N1: the "[attached image: <path>]" caption is built live, never persisted, never rebuilt. */
    @Test fun `N1 attached-image caption exists only on the live turn`() {
        // Persisted JSON is built by ChatPartsJson.buildUserPartsJson (the
        // ChatViewModel member of the same name now delegates there).
        val persisted = fn("fun buildUserPartsJson(\n        text: String,\n        mediaRefPartsJson: List<String>,\n        // [T-android-retry-attachment-loss]")
        assertFalse(persisted.contains("attached image"))
        assertTrue(persisted.contains("parts.addAll(mediaRefPartsJson)"))
        val rebuild = fn("fun toLLMMessage(\n        entity: MessageEntity,")
        assertFalse(rebuild.contains("attached image"))
        assertTrue(fn("fun addModelImage(\n        parts: MutableList<AgentContentPart>,").contains("[attached image: \$path]"))
    }

    // ── S6: one producer for every send path ────────────────────────────────

    /**
     * (A) S6: Android has no separate queue serializer. The three send entries
     * — sendMessage (normal + edit-resend), drainQueuedPrompts (queue flush
     * mid-run) and injectQueuedPromptsAsNewTurn (queue flush as a new turn) —
     * each call prepareUserAttachments and then addModelImage, so a queued
     * image and a normally sent image are built by the same two functions.
     */
    @Test fun `S6 every send path builds images through the same two functions`() {
        // The image-building half is shared in ChatAttachmentIngest: the live
        // turn (sendMessage) and the queued-turn builder (drain + inject)
        // call the one addModelImage; every entry first runs
        // prepareUserAttachments.
        val calls = Regex(Regex.escape("addModelImage(userContentParts, part, imageUploadPaths.getOrNull(idx), imageModelNotes.getOrNull(idx), visionPlaceholderFor)")).findAll(vm).count() +
            Regex(Regex.escape("addModelImage(combinedParts, part, prepared.imageUploadPaths.getOrNull(idx), prepared.imageModelNotes.getOrNull(idx), visionPlaceholderFor)")).findAll(vm).count()
        val prepares = Regex(Regex.escape("val prepared = prepareUserAttachments(")).findAll(vm).count()
        println("[REPRO] S6 addModelImage call sites=$calls prepareUserAttachments call sites=$prepares")
        assertEquals("live turn + queued turn via ChatAttachmentIngest.addModelImage", 2, calls)
        assertEquals(3, prepares)
        for (entry in listOf("private fun sendMessage(", "private suspend fun drainQueuedPrompts(", "private suspend fun injectQueuedPromptsAsNewTurn(")) assertTrue("send entry missing: $entry", vm.contains(entry))
        // The only two places that create a user ImageData part.
        val ctor = Regex(Regex.escape("AgentContentPart.ImageData(")).findAll(vm).count()
        assertEquals("addModelImage + toLLMMessage", 2, ctor)
        val prepare = fn("fun ingestImage(")
        assertOrdered(prepare,
            "mediaStore.saveMedia(",
            "val downscaled = ImageBudget.downscaleForModel(rawBytes)",
            "val uploadOk = try { dest.writeBytes(rawBytes); true }",
            "val inferenceMime = ImageBudget.sniffFormat(inferenceBytes).mimeType ?: mimeType")
    }

    // ── disk copies per source ──────────────────────────────────────────────

    /** (A) Disk: attachments = 2 copies of the ORIGINAL; screenshots = 2 copies of the original JPEG; the model copy is never written. */
    @Test fun `disk copies - originals only, never the model copy`() {
        // The image half of the old prepareUserAttachments moved verbatim to
        // ChatAttachmentIngest.ingestImage.
        val prepare = fn("fun ingestImage(")
        assertTrue(prepare.contains("data = rawBytes,"))                 // media/yyyy/MM/dd/<sid>/<uuid>.<ext>
        assertTrue(prepare.contains("dest.writeBytes(rawBytes)"))        // minis-sessions/<sid>/attachments/uploads/<name>
        assertFalse(prepare.contains("writeBytes(inferenceBytes)"))
        // Browser screenshot persistence moved to BrowserArtifacts.toolResult.
        val browserTool = fn("fun toolResult(\n        result: com.openminis.app.browser.BrowserActionResult,")
        assertTrue(browserTool.contains("val persistPath = persist(filename, raw)"))
        assertFalse(browserTool.contains("persist(filename, inferenceBytes)"))
        val manager = ProductionSources.read("browser/BrowserUseManager.kt")
        assertTrue(manager.contains("File(webView.context.cacheDir, \"browser_screenshots\")"))
        assertTrue(manager.contains("val file = saveBitmapToFile(bitmap, \"screenshot\")"))
        val read = ProductionSources.read("tools/ReadImageTool.kt")
        assertFalse("read_image writes nothing", read.contains("writeBytes") || read.contains("outputStream()"))
    }

    /** (A) N3: the persisted screenshot name has 1-second resolution, so two shots in one second share a file. */
    @Test fun `N3 two screenshots in the same second overwrite one persisted file`() {
        // Screenshot naming/persistence moved to BrowserArtifacts (toolResult
        // names the file; persist writes it without an exists() guard).
        val browserTool = fn("fun toolResult(\n        result: com.openminis.app.browser.BrowserActionResult,")
        assertTrue(browserTool.contains("val filename = \"screenshot_\${clockMs() / 1000}.jpg\""))
        val artifact = fn("fun persist(sessionId: String, filesDir: () -> java.io.File, filename: String, data: ByteArray): String? {")
        assertTrue(artifact.contains("file.writeBytes(data)"))
        assertFalse("no exists()/unique-name guard", artifact.contains("exists()"))
    }

    // ── P-a8 / P-a9 ─────────────────────────────────────────────────────────

    /**
     * (A) P-a8: the loop dispatches requestMessages derived from the built
     * request context; no history re-read inside the call window. (Previously
     * pinned the 7b960155e `outboundHistory` val binding, replaced by the
     * T-ctx-builder request-context flow.)
     */
    @Test fun `P-a8 the loop sends requestMessages built from the request context`() {
        val loop = vm.substring(vm.indexOf("suspend fun runAgentLoop"))
        val callIdx = loop.indexOf("currentProvider.streamMessage(")
        val window = loop.substring(callIdx, callIdx + 700)
        assertTrue(window.contains("requestMessages"))
        assertFalse("no history read inside the call", window.contains("effectiveAgentHistory()"))
        assertTrue(loop.substring(0, callIdx).contains("var requestMessages = requestContext.messages"))
    }

    /** (A) P-a9: no takeover image source — takeover hands the tab back; no takeover path builds an image part. */
    @Test fun `P-a9 Android has no takeover image source`() {
        val pool = ProductionSources.read("browser/BrowserTabPool.kt")
        assertTrue(pool.contains("This is the \"Takeover\" action"))
        val takeover = pool.substringAfter("This is the \"Takeover\" action").substringBefore("\n    }\n")
        for (t in listOf("base64", "Bitmap", "screenshot", "ImageData", "imageData")) assertFalse(takeover.contains(t))
        val imageProducers = ProductionSources.allKotlinFiles()
            .filter { f -> f.readText().let { it.contains("ImageData(") || Regex("imageData = [a-zA-Z]").containsMatchIn(it) } }
            .map { it.name }
        println("[REPRO] P-a9 files that build image parts: $imageProducers")
        assertFalse(imageProducers.any { it.contains("Takeover", ignoreCase = true) })
        assertFalse(vm.contains("takeover", ignoreCase = true) && vm.substringAfter("takeover").contains("ImageData("))
    }
}
