package com.example.privatediary
import android.app.Activity
import android.content.*
import android.hardware.*
import android.hardware.biometrics.BiometricPrompt
import android.os.*
import android.security.keystore.*
import android.speech.RecognizerIntent
import android.speech.tts.TextToSpeech
import android.util.Base64
import androidx.activity.compose.*
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.core.*
import androidx.compose.foundation.*
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.*
import androidx.compose.ui.draw.*
import androidx.compose.ui.geometry.*
import androidx.compose.ui.graphics.*
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.*
import kotlinx.coroutines.delay
import java.time.LocalDate
import javax.crypto.*
import javax.crypto.spec.GCMParameterSpec

/** Stores the Lock 1 passphrase, encrypted by a key that only your fingerprint opens. */
object Finger {
    var error = ""
    private fun prefs(c: Context) = c.getSharedPreferences("finger", 0)
    fun isOn(c: Context) = prefs(c).contains("data")
    fun off(c: Context) = prefs(c).edit().clear().apply()

    private fun newKey(): SecretKey {
        val g = KeyGenerator.getInstance("AES", "AndroidKeyStore")
        g.init(KeyGenParameterSpec.Builder("finger", KeyProperties.PURPOSE_ENCRYPT or KeyProperties.PURPOSE_DECRYPT)
            .setBlockModes("GCM").setEncryptionPaddings("NoPadding")
            .setUserAuthenticationRequired(true).build())
        return g.generateKey()
    }

    /** Pass a passphrase to turn fingerprint on, or null to read it back. */
    fun ask(c: Context, save: String?, done: (String?) -> Unit) {
        if (Build.VERSION.SDK_INT < 28) return done(null)
        error = ""
        try {
            val cipher = Cipher.getInstance("AES/GCM/NoPadding")
            if (save != null) cipher.init(Cipher.ENCRYPT_MODE, newKey()) else {
                val ks = java.security.KeyStore.getInstance("AndroidKeyStore").apply { load(null) }
                val iv = Base64.decode(prefs(c).getString("iv", ""), 0)
                cipher.init(Cipher.DECRYPT_MODE, ks.getKey("finger", null) as SecretKey, GCMParameterSpec(128, iv))
            }
            BiometricPrompt.Builder(c).setTitle("Private Diary")
                .apply { if (Build.VERSION.SDK_INT >= 30) setAllowedAuthenticators(android.hardware.biometrics.BiometricManager.Authenticators.BIOMETRIC_STRONG) }
                .setNegativeButton("Cancel", c.mainExecutor) { _, _ -> done(null) }
                .build()
                .authenticate(BiometricPrompt.CryptoObject(cipher), CancellationSignal(), c.mainExecutor,
                    object : BiometricPrompt.AuthenticationCallback() {
                        override fun onAuthenticationSucceeded(r: BiometricPrompt.AuthenticationResult) {
                            val ci = r.cryptoObject?.cipher ?: return done(null)
                            try {
                                if (save != null) {
                                    prefs(c).edit()
                                        .putString("iv", Base64.encodeToString(ci.iv, 0))
                                        .putString("data", Base64.encodeToString(ci.doFinal(save.toByteArray()), 0))
                                        .apply()
                                    done(save)
                                } else done(String(ci.doFinal(Base64.decode(prefs(c).getString("data", ""), 0))))
                            } catch (e: Exception) { done(null) }
                        }
                        override fun onAuthenticationError(code: Int, msg: CharSequence) { error = msg.toString(); done(null) }
                    })
        } catch (e: Exception) {
            // Key is invalid (for example a new fingerprint was added) or none is enrolled.
            error = e.message ?: e.javaClass.simpleName; off(c); done(null)
        }
    }
}

@Composable
fun FingerSetting(space: SpaceState) {
    val c = LocalContext.current
    var on by remember { mutableStateOf(Finger.isOn(c)) }
    var pass by remember { mutableStateOf("") }
    var msg by remember { mutableStateOf("") }
    if (on) CuteChip("Turn off fingerprint unlock", false, Ic.LOCK) { Finger.off(c); on = false }
    else {
        CuteField(pass, { pass = it }, "passphrase, to enable fingerprint", Modifier.fillMaxWidth(), password = true)
        CuteChip("Enable fingerprint unlock", false, Ic.LOCK) {
            if (!space.vault.unlock(pass.toCharArray())) msg = "Wrong passphrase."
            else Finger.ask(c, pass) { on = it != null; pass = ""; msg = if (on) "" else "Fingerprint not set up." }
        }
    }
    if (msg.isNotEmpty()) Text(msg, color = LocalPalette.current.ink)
}
