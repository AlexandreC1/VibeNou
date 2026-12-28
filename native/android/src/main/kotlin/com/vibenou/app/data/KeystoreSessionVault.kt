package com.vibenou.app.data

import android.content.Context
import android.security.keystore.KeyGenParameterSpec
import android.security.keystore.KeyProperties
import android.util.Base64
import com.vibenou.core.auth.Session
import com.vibenou.core.auth.SessionVault
import com.vibenou.core.auth.Step
import java.security.KeyStore
import javax.crypto.Cipher
import javax.crypto.KeyGenerator
import javax.crypto.SecretKey
import javax.crypto.spec.GCMParameterSpec

class KeystoreSessionVault(context: Context) : SessionVault {
    private val prefs = context.getSharedPreferences("session", Context.MODE_PRIVATE)

    override fun read(): Session? = runCatching {
        val stored = prefs.getString(NAME, null) ?: return null
        val bytes = Base64.decode(stored, Base64.NO_WRAP)
        val cipher = Cipher.getInstance(MODE)
        cipher.init(Cipher.DECRYPT_MODE, key(), GCMParameterSpec(128, bytes, 0, IV_SIZE))
        val parts = String(cipher.doFinal(bytes, IV_SIZE, bytes.size - IV_SIZE)).split('\n')
        Session(parts[0], parts[1], parts[2], Step.valueOf(parts[3]))
    }.getOrElse {
        clear()
        null
    }

    override fun write(session: Session) {
        val cipher = Cipher.getInstance(MODE)
        cipher.init(Cipher.ENCRYPT_MODE, key())
        val plain = listOf(session.userId, session.email, session.token, session.step.name).joinToString("\n")
        val sealed = cipher.iv + cipher.doFinal(plain.toByteArray())
        prefs.edit().putString(NAME, Base64.encodeToString(sealed, Base64.NO_WRAP)).apply()
    }

    override fun clear() {
        prefs.edit().remove(NAME).apply()
    }

    private fun key(): SecretKey {
        val store = KeyStore.getInstance(STORE).apply { load(null) }
        (store.getKey(NAME, null) as? SecretKey)?.let { return it }
        val spec = KeyGenParameterSpec.Builder(NAME, KeyProperties.PURPOSE_ENCRYPT or KeyProperties.PURPOSE_DECRYPT)
            .setBlockModes(KeyProperties.BLOCK_MODE_GCM)
            .setEncryptionPaddings(KeyProperties.ENCRYPTION_PADDING_NONE)
            .build()
        return KeyGenerator.getInstance(KeyProperties.KEY_ALGORITHM_AES, STORE).apply { init(spec) }.generateKey()
    }

    private companion object {
        const val STORE = "AndroidKeyStore"
        const val NAME = "session"
        const val MODE = "AES/GCM/NoPadding"
        const val IV_SIZE = 12
    }
}
