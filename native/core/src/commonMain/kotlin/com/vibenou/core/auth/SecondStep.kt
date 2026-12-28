package com.vibenou.core.auth

import com.vibenou.core.me.Kept

data class StepKey(val secret: String, val link: String)

data class StepAnswer(
    val done: Boolean = false,
    val codes: List<String> = emptyList(),
    val left: Int? = null,
    val wait: Int? = null,
)

interface SecondStep {
    suspend fun start(session: Session): Kept<StepKey>
    suspend fun confirm(session: Session, code: String): Kept<StepAnswer>
    suspend fun pass(session: Session, code: String): Kept<StepAnswer>
    suspend fun stop(session: Session, code: String): Kept<StepAnswer>
}

sealed interface ProofNotice {
    data object WrongPassword : ProofNotice
    data class WrongCode(val left: Int?) : ProofNotice
    data class Wait(val minutes: Int) : ProofNotice
    data object Offline : ProofNotice
    data object Failed : ProofNotice
    data object Unsure : ProofNotice
    data object SignedOut : ProofNotice
}

internal fun StepAnswer.problem(): ProofNotice? = when {
    done -> null
    wait != null -> ProofNotice.Wait(wait)
    else -> ProofNotice.WrongCode(left)
}

internal fun Kept.No.problem(): ProofNotice = if (offline) ProofNotice.Offline else ProofNotice.Failed
