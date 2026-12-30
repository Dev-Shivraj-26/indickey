package com.example.indickeyboard

import android.Manifest
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Bundle
import android.speech.RecognitionListener
import android.speech.RecognizerIntent
import android.speech.SpeechRecognizer
import androidx.activity.ComponentActivity

/** Voice typing through the system speech recogniser (no network permission needed in this app). */
class VoiceInput(
    private val ctx: Context,
    private val onResult: (text: String, final: Boolean) -> Unit,
    private val onState: (listening: Boolean) -> Unit,
    private val onMessage: (String) -> Unit,
) {
    private var rec: SpeechRecognizer? = null

    fun start(langTag: String) {
        if (ctx.checkSelfPermission(Manifest.permission.RECORD_AUDIO) != PackageManager.PERMISSION_GRANTED) {
            ctx.startActivity(Intent(ctx, PermissionActivity::class.java).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
            onMessage("माइक्रोफ़ोन की अनुमति दें, फिर दोबारा दबाएँ")
            return
        }
        if (!SpeechRecognizer.isRecognitionAvailable(ctx)) {
            onMessage("इस फ़ोन में वॉयस सेवा उपलब्ध नहीं है")
            return
        }
        release()
        val r = SpeechRecognizer.createSpeechRecognizer(ctx)
        rec = r
        r.setRecognitionListener(object : RecognitionListener {
            override fun onReadyForSpeech(params: Bundle?) { onState(true) }
            override fun onBeginningOfSpeech() {}
            override fun onRmsChanged(rmsdB: Float) {}
            override fun onBufferReceived(buffer: ByteArray?) {}
            override fun onEndOfSpeech() {}
            override fun onError(error: Int) {
                onState(false)
                onMessage(
                    when (error) {
                        SpeechRecognizer.ERROR_NO_MATCH, SpeechRecognizer.ERROR_SPEECH_TIMEOUT -> "सुनाई नहीं दिया, फिर बोलें"
                        SpeechRecognizer.ERROR_NETWORK, SpeechRecognizer.ERROR_NETWORK_TIMEOUT -> "नेटवर्क की समस्या"
                        SpeechRecognizer.ERROR_INSUFFICIENT_PERMISSIONS -> "माइक्रोफ़ोन की अनुमति नहीं है"
                        else -> "वॉयस टाइपिंग विफल ($error)"
                    }
                )
                release()
            }
            override fun onResults(results: Bundle?) {
                val t = results?.getStringArrayList(SpeechRecognizer.RESULTS_RECOGNITION)?.firstOrNull()
                if (!t.isNullOrEmpty()) onResult(t, true)
                onState(false)
                release()
            }
            override fun onPartialResults(partialResults: Bundle?) {
                val t = partialResults?.getStringArrayList(SpeechRecognizer.RESULTS_RECOGNITION)?.firstOrNull()
                if (!t.isNullOrEmpty()) onResult(t, false)
            }
            override fun onEvent(eventType: Int, params: Bundle?) {}
        })
        val i = Intent(RecognizerIntent.ACTION_RECOGNIZE_SPEECH).apply {
            putExtra(RecognizerIntent.EXTRA_LANGUAGE_MODEL, RecognizerIntent.LANGUAGE_MODEL_FREE_FORM)
            putExtra(RecognizerIntent.EXTRA_LANGUAGE, langTag)
            putExtra(RecognizerIntent.EXTRA_PARTIAL_RESULTS, true)
            putExtra(RecognizerIntent.EXTRA_MAX_RESULTS, 1)
            putExtra(RecognizerIntent.EXTRA_CALLING_PACKAGE, ctx.packageName)
        }
        onState(true)
        r.startListening(i)
    }

    /** Ask the recogniser to finish; the final result still arrives through the listener. */
    fun stop() {
        rec?.stopListening()
    }

    fun release() {
        rec?.let {
            try { it.destroy() } catch (_: Exception) {}
        }
        rec = null
    }
}

/** Invisible activity used only to show the microphone permission dialog (an IME cannot ask by itself). */
class PermissionActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        requestPermissions(arrayOf(Manifest.permission.RECORD_AUDIO), 1)
    }

    override fun onRequestPermissionsResult(requestCode: Int, permissions: Array<out String>, grantResults: IntArray) {
        super.onRequestPermissionsResult(requestCode, permissions, grantResults)
        finish()
    }
}
