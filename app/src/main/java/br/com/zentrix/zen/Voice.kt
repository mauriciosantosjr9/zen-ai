package br.com.zentrix.zen

import android.content.Context
import android.content.Intent
import android.os.Bundle
import android.speech.RecognitionListener
import android.speech.RecognizerIntent
import android.speech.SpeechRecognizer
import android.speech.tts.TextToSpeech
import android.speech.tts.UtteranceProgressListener
import java.util.Locale

/** Reconhecimento e fala nativos do Android, em portugues do Brasil. */
class Voice(
    private val context: Context,
    private val onHeard: (String) -> Unit,
    private val onListening: (Boolean) -> Unit,
    private val onSpeaking: (Boolean) -> Unit,
    private val onFail: (String) -> Unit,
    private val onFinished: () -> Unit,
) {
    private val brazil = Locale("pt", "BR")
    private var recognizer: SpeechRecognizer? = null
    private var ready = false
    private lateinit var tts: TextToSpeech

    init {
        tts = TextToSpeech(context) { status ->
            if (status == TextToSpeech.SUCCESS) {
                ready = tts.setLanguage(brazil) >= TextToSpeech.LANG_AVAILABLE
                tts.setPitch(0.85f)
            }
        }
        tts.setOnUtteranceProgressListener(object : UtteranceProgressListener() {
            override fun onStart(id: String?) = post { onSpeaking(true) }
            override fun onDone(id: String?) = post {
                onSpeaking(false)
                onFinished()
            }
            @Deprecated("Deprecated in Java")
            override fun onError(id: String?) = post { onSpeaking(false) }
            override fun onStop(id: String?, interrupted: Boolean) = post { onSpeaking(false) }
        })
    }

    private fun post(block: () -> Unit) {
        context.mainExecutor.execute(block)
    }

    fun speak(text: String) {
        if (ready) tts.speak(text, TextToSpeech.QUEUE_FLUSH, null, "zen")
    }

    fun stopSpeaking() {
        tts.stop()
        onSpeaking(false)
    }

    fun listen() {
        if (!SpeechRecognizer.isRecognitionAvailable(context)) {
            onFail("Este aparelho não tem reconhecimento de voz disponível.")
            return
        }
        stopSpeaking()
        recognizer?.destroy()
        recognizer = SpeechRecognizer.createSpeechRecognizer(context).apply {
            setRecognitionListener(object : RecognitionListener {
                override fun onReadyForSpeech(params: Bundle?) = onListening(true)
                override fun onEndOfSpeech() = onListening(false)
                override fun onResults(results: Bundle?) {
                    onListening(false)
                    results?.getStringArrayList(SpeechRecognizer.RESULTS_RECOGNITION)
                        ?.firstOrNull()?.let(onHeard)
                }
                override fun onError(error: Int) {
                    onListening(false)
                    onFail(
                        when (error) {
                            SpeechRecognizer.ERROR_NO_MATCH,
                            SpeechRecognizer.ERROR_SPEECH_TIMEOUT -> "Não ouvi nada. Toque no microfone e fale."
                            SpeechRecognizer.ERROR_NETWORK,
                            SpeechRecognizer.ERROR_NETWORK_TIMEOUT -> "Sem conexão para reconhecer a voz."
                            else -> "Falha no reconhecimento de voz ($error)."
                        }
                    )
                }
                override fun onBeginningOfSpeech() {}
                override fun onRmsChanged(rmsdB: Float) {}
                override fun onBufferReceived(buffer: ByteArray?) {}
                override fun onPartialResults(partialResults: Bundle?) {}
                override fun onEvent(eventType: Int, params: Bundle?) {}
            })
            startListening(
                Intent(RecognizerIntent.ACTION_RECOGNIZE_SPEECH)
                    .putExtra(RecognizerIntent.EXTRA_LANGUAGE_MODEL, RecognizerIntent.LANGUAGE_MODEL_FREE_FORM)
                    .putExtra(RecognizerIntent.EXTRA_LANGUAGE, "pt-BR")
            )
        }
    }

    /** Desliga o microfone e a fala (usado quando o app sai da tela). */
    fun pause() {
        recognizer?.destroy()
        recognizer = null
        onListening(false)
        stopSpeaking()
    }

    fun release() {
        pause()
        tts.shutdown()
    }
}
