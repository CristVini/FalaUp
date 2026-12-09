package com.example

import android.content.Context
import android.speech.SpeechRecognizer
import androidx.test.core.app.ApplicationProvider
import com.example.model.VoiceAccent
import com.example.voice.SpeechRecognitionCallbacks
import com.example.voice.SpeechRecognizerGateway
import com.example.voice.VoiceCaptureState
import com.example.voice.VoiceController
import com.example.voice.VoiceResponseOrigin
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.advanceTimeBy
import kotlinx.coroutines.test.runCurrent
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@OptIn(ExperimentalCoroutinesApi::class)
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class VoiceControllerTest {

    private class FakeSpeechRecognizerGateway(
        var available: Boolean = true
    ) : SpeechRecognizerGateway {
        val capturedCallbacks = mutableListOf<SpeechRecognitionCallbacks>()
        val lastBiasingPhrases = mutableListOf<List<String>>()
        var stopListeningCalls = 0
        var cancelCalls = 0
        var destroyCalls = 0

        val latestCallbacks: SpeechRecognitionCallbacks
            get() = capturedCallbacks.last()

        override fun isAvailable(): Boolean = available

        override fun startListening(
            accent: VoiceAccent,
            biasingPhrases: List<String>,
            callbacks: SpeechRecognitionCallbacks
        ) {
            lastBiasingPhrases.add(biasingPhrases)
            capturedCallbacks.add(callbacks)
        }

        override fun stopListening() {
            stopListeningCalls++
        }

        override fun cancel() {
            cancelCalls++
        }

        override fun destroy() {
            destroyCalls++
        }
    }

    private fun createController(
        gateway: FakeSpeechRecognizerGateway,
        testScope: TestScope
    ): VoiceController {
        val context = ApplicationProvider.getApplicationContext<Context>()
        return VoiceController(
            appContext = context,
            gateway = gateway,
            scope = testScope.backgroundScope,
            enableTts = false
        )
    }

    @Test
    fun `partial results never send turn or enter reviewing before capture ends`() = runTest {
        val gateway = FakeSpeechRecognizerGateway()
        val controller = createController(gateway, this)

        controller.startListening(
            accent = VoiceAccent.US,
            sessionId = "s1",
            turnRevision = 1,
            expectedPhrase = "I'd like a coffee."
        )
        assertEquals(VoiceCaptureState.LISTENING, controller.state.value.captureState)

        gateway.latestCallbacks.onPartialResults(listOf("I'd like a"))
        assertEquals("I'd like a", controller.state.value.partialTranscript)
        assertEquals(VoiceCaptureState.LISTENING, controller.state.value.captureState)
        assertFalse(controller.state.value.draft.confirmed)
        assertNull(controller.prepareSend())
    }

    @Test
    fun `finishListeningAndWaitForFinal moves to PROCESSING and waits for final onResults to enter REVIEWING`() = runTest {
        val gateway = FakeSpeechRecognizerGateway()
        val controller = createController(gateway, this)

        controller.startListening(VoiceAccent.US, sessionId = "s1", turnRevision = 1)
        gateway.latestCallbacks.onPartialResults(listOf("Can I have"))

        controller.finishListeningAndWaitForFinal(timeoutMs = 1500L)
        assertEquals(1, gateway.stopListeningCalls)
        assertEquals(VoiceCaptureState.PROCESSING, controller.state.value.captureState)
        assertFalse(controller.state.value.draft.confirmed)

        gateway.latestCallbacks.onResults(
            matches = listOf(
                "Can I have a large latte?",
                "Can I have a large letter?",
                "Can I have a large latte please?",
                "Can I half a large latte?",
                "Could I have a large latte?",
                "Sixth item clipped"
            ),
            confidences = emptyList() // Missing CONFIDENCE_SCORES must be safe
        )

        val st = controller.state.value
        assertEquals(VoiceCaptureState.REVIEWING, st.captureState)
        assertEquals("Can I have a large latte?", st.draft.finalTranscriptOriginal)
        assertEquals("Can I have a large latte?", st.draft.editedText)
        assertEquals(5, st.draft.alternatives.size)
        assertTrue(st.draft.confidenceScores.isEmpty())
        assertFalse(st.draft.confirmed)
        assertFalse(st.draft.isPartialFallback)
    }

    @Test
    fun `timeout and error with partial enter REVIEWING as incomplete draft, blank partial enters FAILED`() = runTest {
        val dispatcher = StandardTestDispatcher(testScheduler)
        val gateway = FakeSpeechRecognizerGateway()
        val context = ApplicationProvider.getApplicationContext<Context>()
        val controller = VoiceController(
            appContext = context,
            gateway = gateway,
            scope = TestScope(dispatcher),
            enableTts = false
        )

        // 1. Timeout with non-blank partial -> REVIEWING with isPartialFallback = true
        controller.startListening(VoiceAccent.US, sessionId = "s1", turnRevision = 1, finalWaitTimeoutMs = 800L)
        gateway.latestCallbacks.onPartialResults(listOf("I want a tea"))
        controller.finishListeningAndWaitForFinal(timeoutMs = 800L)
        assertEquals(VoiceCaptureState.PROCESSING, controller.state.value.captureState)

        advanceTimeBy(850L)
        runCurrent()
        assertEquals(VoiceCaptureState.REVIEWING, controller.state.value.captureState)
        assertTrue(controller.state.value.draft.isPartialFallback)
        assertEquals("I want a tea", controller.state.value.draft.editedText)
        assertFalse(controller.state.value.draft.confirmed)

        // 2. Timeout with blank partial -> FAILED
        controller.discardDraft()
        controller.startListening(VoiceAccent.US, sessionId = "s1", turnRevision = 1, finalWaitTimeoutMs = 800L)
        controller.finishListeningAndWaitForFinal(timeoutMs = 800L)
        advanceTimeBy(850L)
        runCurrent()
        assertEquals(VoiceCaptureState.FAILED, controller.state.value.captureState)
        assertNotNull(controller.state.value.statusError)

        // 3. onError with non-blank partial -> REVIEWING fallback, never auto-confirmed
        controller.startListening(VoiceAccent.US, sessionId = "s1", turnRevision = 2)
        gateway.latestCallbacks.onPartialResults(listOf("By card please"))
        gateway.latestCallbacks.onError(SpeechRecognizer.ERROR_SPEECH_TIMEOUT)
        assertEquals(VoiceCaptureState.REVIEWING, controller.state.value.captureState)
        assertTrue(controller.state.value.draft.isPartialFallback)
        assertFalse(controller.state.value.draft.confirmed)

        // 4. onError with blank partial -> FAILED
        controller.startListening(VoiceAccent.US, sessionId = "s1", turnRevision = 3)
        gateway.latestCallbacks.onError(SpeechRecognizer.ERROR_NO_MATCH)
        assertEquals(VoiceCaptureState.FAILED, controller.state.value.captureState)
    }

    @Test
    fun `editing, selecting alternative, retrying, and discarding draft behave deterministically`() = runTest {
        val gateway = FakeSpeechRecognizerGateway()
        val controller = createController(gateway, this)

        controller.startListening(
            accent = VoiceAccent.US,
            sessionId = "s1",
            turnRevision = 1,
            expectedPhrase = "I'd like a latte."
        )
        gateway.latestCallbacks.onResults(
            matches = listOf("I like a latte", "I'd like a latte"),
            confidences = listOf(0.8f, 0.7f)
        )
        assertEquals(VoiceResponseOrigin.SPOKEN_WITH_GUIDED_REFERENCE, controller.state.value.draft.origin)
        assertFalse(controller.state.value.draft.wasEditedByStudent)

        controller.selectAlternativeHypothesis("I'd like a latte")
        assertTrue(controller.state.value.draft.wasEditedByStudent)
        assertEquals(VoiceResponseOrigin.EDITED_TRANSCRIPT, controller.state.value.draft.origin)

        controller.updateDraftText("I'd like a large latte please")
        assertTrue(controller.state.value.draft.wasEditedByStudent)
        assertEquals("I like a latte", controller.state.value.draft.finalTranscriptOriginal)

        val prepared = controller.prepareSend()
        assertNotNull(prepared)
        assertEquals(VoiceCaptureState.SENDING, controller.state.value.captureState)
        assertTrue(prepared!!.confirmed)

        controller.markSendFailed("Erro de disco")
        assertEquals(VoiceCaptureState.REVIEWING, controller.state.value.captureState)
        assertFalse(controller.state.value.draft.confirmed)

        // Retry replaces previous draft completely
        controller.startListening(VoiceAccent.US, sessionId = "s1", turnRevision = 1)
        assertEquals(VoiceCaptureState.LISTENING, controller.state.value.captureState)
        assertEquals("", controller.state.value.draft.editedText)

        // Discard clears back to IDLE
        gateway.latestCallbacks.onResults(listOf("One espresso"), listOf(0.9f))
        controller.discardDraft(keepGuidedSelection = false)
        assertEquals(VoiceCaptureState.IDLE, controller.state.value.captureState)
        assertEquals("", controller.state.value.draft.editedText)
        assertNull(controller.state.value.draft.expectedPhrase)
    }

    @Test
    fun `delayed, duplicate, and cross-turn callbacks are strictly ignored`() = runTest {
        val gateway = FakeSpeechRecognizerGateway()
        val controller = createController(gateway, this)

        // Recording #1
        controller.startListening(VoiceAccent.US, sessionId = "s1", turnRevision = 1)
        val rec1Callbacks = gateway.capturedCallbacks[0]

        // Recording #2 supersedes Recording #1
        controller.startListening(VoiceAccent.US, sessionId = "s1", turnRevision = 1)
        val rec2Callbacks = gateway.capturedCallbacks[1]

        // Delayed result from Recording #1 MUST be ignored
        rec1Callbacks.onResults(listOf("Stale recording one"), listOf(0.99f))
        assertEquals(VoiceCaptureState.LISTENING, controller.state.value.captureState)
        assertEquals("", controller.state.value.draft.editedText)

        // Valid result from Recording #2 finalizes it
        rec2Callbacks.onResults(listOf("Fresh recording two"), listOf(0.95f))
        assertEquals(VoiceCaptureState.REVIEWING, controller.state.value.captureState)
        assertEquals("Fresh recording two", controller.state.value.draft.editedText)

        // Duplicate onResults or late onError on finalized Recording #2 MUST be ignored
        rec2Callbacks.onResults(listOf("Overwriting duplicate"), listOf(0.5f))
        rec2Callbacks.onError(SpeechRecognizer.ERROR_AUDIO)
        assertEquals(VoiceCaptureState.REVIEWING, controller.state.value.captureState)
        assertEquals("Fresh recording two", controller.state.value.draft.editedText)

        // Turn change invalidates Recording #3 callbacks
        controller.startListening(VoiceAccent.US, sessionId = "s1", turnRevision = 2)
        val rec3Callbacks = gateway.capturedCallbacks[2]
        controller.syncSessionTurnContext(sessionId = "s1", turnRevision = 3)
        rec3Callbacks.onResults(listOf("Old turn answer"), listOf(0.9f))
        assertEquals(VoiceCaptureState.IDLE, controller.state.value.captureState)
        assertEquals("", controller.state.value.draft.editedText)
    }

    @Test
    fun `tts playback is blocked during active capture and unavailable recognizer transitions to FAILED`() = runTest {
        val gateway = FakeSpeechRecognizerGateway(available = true)
        val controller = createController(gateway, this)

        controller.startListening(VoiceAccent.US, sessionId = "s1", turnRevision = 1)
        // Must not set speakingId while LISTENING
        controller.speak("msg-1", "Hello there!", VoiceAccent.US, 1.0f)
        assertNull(controller.state.value.speakingId)

        controller.finishListeningAndWaitForFinal()
        controller.speak("msg-2", "Still processing!", VoiceAccent.US, 1.0f)
        assertNull(controller.state.value.speakingId)
        controller.cancelListening()

        // Unavailable STT transitions cleanly to FAILED with keyboard fallback message
        val unavailableGateway = FakeSpeechRecognizerGateway(available = false)
        val unavailableController = createController(unavailableGateway, this)
        assertFalse(unavailableController.state.value.sttAvailable)
        unavailableController.startListening(VoiceAccent.US, sessionId = "s1", turnRevision = 1)
        assertEquals(VoiceCaptureState.FAILED, unavailableController.state.value.captureState)
        assertTrue(unavailableController.state.value.statusError?.contains("teclado") == true)
    }
}
