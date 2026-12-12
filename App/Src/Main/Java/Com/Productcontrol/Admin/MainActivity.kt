package com.productcontrol.admin

import android.Manifest
import android.content.pm.PackageManager
import android.os.Build
import android.os.Bundle
import android.widget.Button
import android.widget.LinearLayout
import android.widget.TextView
import androidx.activity.result.contract.ActivityResultContracts
import androidx.appcompat.app.AppCompatActivity
import androidx.biometric.BiometricManager
import androidx.biometric.BiometricPrompt
import androidx.core.content.ContextCompat

class MainActivity : AppCompatActivity() {

    private lateinit var status: TextView
    private lateinit var recognized: TextView
    private lateinit var voice: OfflineSpanishVoice

    private val micPermission =
        registerForActivityResult(ActivityResultContracts.RequestPermission()) { granted ->
            if (granted) voice.start()
            else status.text = "Sin permiso de micrófono no se puede usar la voz."
        }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)

        val layout = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(28, 28, 28, 28)
        }

        layout.addView(TextView(this).apply {
            text = "PRODUCT CONTROL · ADMINISTRACIÓN"
            textSize = 21f
        })

        status = TextView(this).apply { text = "Panel administrativo protegido" }
        layout.addView(status)

        recognized = TextView(this).apply {
            text = "Texto reconocido: (vacío)"
            textSize = 16f
            setPadding(0, 16, 0, 16)
        }
        layout.addView(recognized)

        voice = OfflineSpanishVoice(
            this,
            { phrase -> runOnUiThread { recognized.text = "Texto reconocido: $phrase" } },
            { message -> runOnUiThread { status.text = message } }
        )

        layout.addView(Button(this).apply {
            text = "Introducir datos por voz (sin Internet)"
            setOnClickListener { startVoice() }
        })

        layout.addView(Button(this).apply {
            text = "Desbloquear administración con biometría"
            setOnClickListener { authenticate() }
        })

        layout.addView(TextView(this).apply {
            text = "Después de la verificación, esta app deberá iniciar sesión como " +
                "administrador en el servidor. La biometría local no sustituye los " +
                "permisos del servidor."
            setPadding(0, 24, 0, 0)
        })

        setContentView(layout)
    }

    override fun onDestroy() {
        voice.destroy()
        super.onDestroy()
    }

    private fun startVoice() {
        val granted = ContextCompat.checkSelfPermission(
            this, Manifest.permission.RECORD_AUDIO
        ) == PackageManager.PERMISSION_GRANTED
        if (granted) voice.start() else micPermission.launch(Manifest.permission.RECORD_AUDIO)
    }

    private fun authenticate() {
        // BIOMETRIC_STRONG + DEVICE_CREDENTIAL solo es válido desde Android 11 (API 30).
        val authenticators = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
            BiometricManager.Authenticators.BIOMETRIC_STRONG or
                BiometricManager.Authenticators.DEVICE_CREDENTIAL
        } else {
            BiometricManager.Authenticators.BIOMETRIC_WEAK
        }

        val manager = BiometricManager.from(this)
        if (manager.canAuthenticate(authenticators) != BiometricManager.BIOMETRIC_SUCCESS) {
            status.text = "Configura huella/rostro o credencial de pantalla en Android"
            return
        }

        val prompt = BiometricPrompt(
            this,
            ContextCompat.getMainExecutor(this),
            object : BiometricPrompt.AuthenticationCallback() {
                override fun onAuthenticationSucceeded(result: BiometricPrompt.AuthenticationResult) {
                    status.text = "Biometría correcta. Falta validar la sesión y el rol administrador en el servidor."
                }

                override fun onAuthenticationError(errorCode: Int, errString: CharSequence) {
                    status.text = "Autenticación cancelada: $errString"
                }

                override fun onAuthenticationFailed() {
                    status.text = "No se reconoció la biometría"
                }
            }
        )

        val info = BiometricPrompt.PromptInfo.Builder()
            .setTitle("Acceso de administrador")
            .setSubtitle("Confirma tu identidad para abrir Product Control")
            .setAllowedAuthenticators(authenticators)
            .build()
        prompt.authenticate(info)
    }
}
