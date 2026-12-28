package com.vibenou.core.me

import com.vibenou.core.auth.AuthGateway
import com.vibenou.core.auth.AuthResult
import com.vibenou.core.auth.Session
import com.vibenou.core.auth.SessionVault
import com.vibenou.core.people.PhotoChoice
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update

data class MeState(
    val email: String? = null,
    val profile: MyProfile? = null,
    val photo: ByteArray? = null,
    val loading: Boolean = false,
    val unreachable: Boolean = false,
    val unconfirmed: Boolean = false,
    val saveFailed: Boolean = false,
)

class MeModel(private val auth: AuthGateway, private val store: ProfileStore, private val vault: SessionVault) {
    private val mutable = MutableStateFlow(MeState())
    val state: StateFlow<MeState> = mutable.asStateFlow()

    suspend fun load() {
        val session = vault.read()
        if (session == null) {
            clear()
            return
        }
        mutable.value = MeState(email = session.email, loading = true)
        val kept = store.load(session.userId)
        if (kept !is Kept.Yes) {
            mutable.update { it.copy(loading = false, unreachable = true) }
            return
        }
        val confirmed = vault.read()?.let { auth.confirmed(it) }
        if (confirmed == true) (auth.renew(session) as? AuthResult.Success)?.let { vault.write(it.session) }
        mutable.update { it.copy(loading = false, profile = kept.value, unconfirmed = confirmed == false) }
        val photo = if (kept.value == null) null else (store.photo(session.userId) as? Kept.Yes)?.value
        mutable.update { it.copy(photo = photo) }
    }

    fun keep(session: Session, profile: MyProfile, photo: MyPhoto?) = mutable.update {
        it.copy(email = session.email, profile = profile, photo = photo?.card ?: it.photo, loading = false, unreachable = false)
    }

    fun confirmed() = mutable.update { it.copy(unconfirmed = false) }

    fun waitingToConfirm() = mutable.update { it.copy(unconfirmed = true) }

    suspend fun choose(choice: PhotoChoice): Boolean {
        val profile = mutable.value.profile ?: return true
        val session = vault.read() ?: return true
        val changed = profile.copy(photoChoice = choice)
        mutable.update { it.copy(saveFailed = false) }
        val saved = store.save(session.userId, session.email, changed, null, isNew = false) is Kept.Yes
        mutable.update { if (saved) it.copy(profile = changed) else it.copy(saveFailed = true) }
        return saved
    }

    fun clear() {
        mutable.value = MeState()
    }
}
