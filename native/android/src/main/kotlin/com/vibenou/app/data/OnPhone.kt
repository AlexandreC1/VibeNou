package com.vibenou.app.data

import android.content.Context
import android.util.Base64
import com.vibenou.core.auth.AuthGateway
import com.vibenou.core.auth.AuthProblem
import com.vibenou.core.auth.AuthResult
import com.vibenou.core.auth.ProofNotice
import com.vibenou.core.auth.Session
import com.vibenou.core.me.AccountEraser
import com.vibenou.core.me.Kept
import com.vibenou.core.me.MyPhoto
import com.vibenou.core.me.MyProfile
import com.vibenou.core.me.ProfileStore
import com.vibenou.core.me.decodeProfile
import com.vibenou.core.me.encodeProfile
import java.io.File
import java.security.MessageDigest
import java.security.SecureRandom
import java.util.UUID
import javax.crypto.SecretKeyFactory
import javax.crypto.spec.PBEKeySpec
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

private const val MARK = "phone-"

class OnPhoneAuth(context: Context) : AuthGateway {
    private val prefs = context.getSharedPreferences("phone_accounts", Context.MODE_PRIVATE)

    override suspend fun signUp(email: String, password: String): AuthResult = withContext(Dispatchers.Default) {
        val name = email.lowercase()
        if (prefs.contains(name)) return@withContext AuthResult.Failure(AuthProblem.EmailTaken)
        val salt = ByteArray(16).also { SecureRandom().nextBytes(it) }
        val id = MARK + UUID.randomUUID()
        prefs.edit().putString(name, listOf(id, text(salt), text(hash(password, salt))).joinToString("|")).apply()
        AuthResult.Success(Session(id, email, MARK))
    }

    override suspend fun signIn(email: String, password: String): AuthResult {
        val kept = prefs.getString(email.lowercase(), null)?.split('|')
            ?: return AuthResult.Failure(AuthProblem.WrongCredentials)
        return withContext(Dispatchers.Default) {
            val same = MessageDigest.isEqual(hash(password, bytes(kept[1])), bytes(kept[2]))
            if (same) AuthResult.Success(Session(kept[0], email, MARK))
            else AuthResult.Failure(AuthProblem.WrongCredentials)
        }
    }

    override suspend fun signOut(session: Session) = Unit
    override suspend fun forgot(email: String, language: String): AuthProblem? = AuthProblem.Unknown
    override suspend fun reset(email: String, code: String, password: String): AuthProblem? = AuthProblem.Unknown
    override suspend fun sendConfirmation(session: Session, language: String): AuthProblem? = null
    override suspend fun confirm(session: Session, code: String): AuthProblem? = null
    override suspend fun confirmed(session: Session): Boolean = true

    override suspend fun prove(session: Session, password: String, code: String?): ProofNotice? =
        if (signIn(session.email, password) is AuthResult.Success) null else ProofNotice.WrongPassword

    fun erase(userId: String): Boolean {
        val name = prefs.all.entries.firstOrNull { (it.value as? String)?.startsWith("$userId|") == true }?.key ?: return false
        prefs.edit().remove(name).apply()
        return true
    }

    private fun hash(password: String, salt: ByteArray) =
        SecretKeyFactory.getInstance("PBKDF2WithHmacSHA256")
            .generateSecret(PBEKeySpec(password.toCharArray(), salt, 60_000, 256)).encoded

    private fun text(bytes: ByteArray) = Base64.encodeToString(bytes, Base64.NO_WRAP)
    private fun bytes(text: String) = Base64.decode(text, Base64.NO_WRAP)
}

fun Session.isOnPhone() = userId.startsWith(MARK)

class OnPhoneEraser(private val auth: OnPhoneAuth, private val store: OnPhoneProfileStore) : AccountEraser {
    override suspend fun erase(session: Session): Kept<Unit> {
        if (!session.isOnPhone()) return Kept.No(offline = false)
        store.erase(session.userId)
        return if (auth.erase(session.userId)) Kept.Yes(Unit) else Kept.No(offline = false)
    }
}

class OnPhoneProfileStore(context: Context) : ProfileStore {
    private val folder = File(context.filesDir, "me")

    fun erase(userId: String) = listOf("json", "webp").forEach { file(userId, it).delete() }

    override suspend fun load(userId: String): Kept<MyProfile?> = guarded {
        file(userId, "json").takeIf { it.exists() }?.readText()?.let(::decodeProfile)
    }

    override suspend fun photo(userId: String): Kept<ByteArray?> = guarded {
        file(userId, "webp").takeIf { it.exists() }?.readBytes()
    }

    override suspend fun save(userId: String, email: String, profile: MyProfile, photo: MyPhoto?, isNew: Boolean): Kept<Unit> =
        guarded {
            folder.mkdirs()
            photo?.let { file(userId, "webp").writeBytes(it.card) }
            file(userId, "json").writeText(encodeProfile(profile))
        }

    private fun file(userId: String, kind: String) = File(folder, "$userId.$kind")

    private suspend fun <T> guarded(block: () -> T): Kept<T> = withContext(Dispatchers.IO) {
        runCatching { Kept.Yes(block()) }.getOrElse { Kept.No(offline = false) }
    }
}
