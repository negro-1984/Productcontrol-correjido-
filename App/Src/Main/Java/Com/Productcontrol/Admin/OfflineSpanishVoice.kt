package com.productcontrol.admin

import android.Manifest
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Build
import android.os.Bundle
import android.speech.RecognitionListener
import android.speech.RecognizerIntent
import android.speech.SpeechRecognizer
import androidx.core.content.ContextCompat

/**
 * Reconocimiento de voz estrictamente local. No utiliza servicios de Internet.
 * Requiere Android 12+ y un modelo de español sin conexión instalado.
 * El permiso de micrófono lo solicita MainActivity antes de llamar a start().
 */
class OfflineSpanishVoice(
    private val context: Context,
    private val onText: (String) -> Unit,
    private val onStatus: (String) -> Unit
) {
    private var recognizer: SpeechRecognizer? = null

    fun start() {
        if (ContextCompat.checkSelfPermission(context, Manifest.permission.RECORD_AUDIO)
            != PackageManager.PERMISSION_GRANTED
        ) {
            onStatus("Falta el permiso de micrófono.")
            return
        }
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.S) {
            onStatus("El reconocimiento local integrado requiere Android 12 o superior.")
            return
        }
        startOnDevice()
    }

    @androidx.annotation.RequiresApi(Build.VERSION_CODES.S)
    private fun startOnDevice() {
        if (!SpeechRecognizer.isOnDeviceRecognitionAvailable(context)) {
            onStatus("Este teléfono no tiene reconocimiento de voz local disponible. Instala un paquete de español sin conexión compatible.")
            return
        }
        try {
            recognizer?.destroy()
            val rec = SpeechRecognizer.createOnDeviceSpeechRecognizer(context)
            recognizer = rec
            rec.setRecognitionListener(object : RecognitionListener {
                override fun onReadyForSpeech(params: Bundle?) {
                    onStatus("Escuchando en español, sin Internet…")
                }
                override fun onBeginningOfSpeech() {}
                override fun onRmsChanged(rmsdB: Float) {}
                override fun onBufferReceived(buffer: ByteArray?) {}
                override fun onEndOfSpeech() {
                    onStatus("Procesando voz en el teléfono…")
                }
                override fun onError(error: Int) {
                    onStatus("No se pudo reconocer la voz sin conexión (código $error). Puedes intentarlo otra vez o escribir los datos.")
                }
                override fun onResults(results: Bundle?) {
                    val phrase = results
                        ?.getStringArrayList(SpeechRecognizer.RESULTS_RECOGNITION)
                        ?.firstOrNull()
                    if (phrase.isNullOrBlank()) {
                        onStatus("No se reconoció ninguna frase.")
                    } else {
                        onText(phrase)
                        onStatus("Texto reconocido. Revisa y confirma antes de guardar.")
                    }
                }
                override fun onPartialResults(partialResults: Bundle?) {}
                override fun onEvent(eventType: Int, params: Bundle?) {}
            })
            val intent = Intent(RecognizerIntent.ACTION_RECOGNIZE_SPEECH).apply {
                putExtra(RecognizerIntent.EXTRA_LANGUAGE_MODEL, RecognizerIntent.LANGUAGE_MODEL_FREE_FORM)
                putExtra(RecognizerIntent.EXTRA_LANGUAGE, "es-ES")
                putExtra(RecognizerIntent.EXTRA_LANGUAGE_PREFERENCE, "es-ES")
                putExtra(RecognizerIntent.EXTRA_PREFER_OFFLINE, true)
                putExtra(RecognizerIntent.EXTRA_MAX_RESULTS, 3)
            }
            rec.startListening(intent)
        } catch (e: Exception) {
            onStatus("No se pudo iniciar el reconocimiento local: ${e.message}")
        }
    }

    fun destroy() {
        recognizer?.destroy()
        recognizer = null
    }
}
