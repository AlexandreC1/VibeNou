package com.vibenou.core.me

sealed interface Kept<out T> {
    data class Yes<T>(val value: T) : Kept<T>
    data class No(val offline: Boolean, val refused: Boolean = false, val reason: String = "") : Kept<Nothing>
}
