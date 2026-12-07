package com.mobile.skwirl.core.domain.result

/**
 * Explicit typed outcome for domain operations that can fail without using exceptions for control flow.
 */
sealed interface DomainResult<out T, out E> {
    data class Success<out T>(
        val value: T,
    ) : DomainResult<T, Nothing>

    data class Failure<out E>(
        val error: E,
    ) : DomainResult<Nothing, E>

    val isSuccess: Boolean
        get() = this is Success

    val isFailure: Boolean
        get() = this is Failure

    fun getOrNull(): T? =
        when (this) {
            is Success -> value
            is Failure -> null
        }

    fun errorOrNull(): E? =
        when (this) {
            is Success -> null
            is Failure -> error
        }
}

inline fun <T, E, R> DomainResult<T, E>.map(transform: (T) -> R): DomainResult<R, E> =
    when (this) {
        is DomainResult.Success -> DomainResult.Success(transform(value))
        is DomainResult.Failure -> this
    }

inline fun <T, E, R> DomainResult<T, E>.mapError(transform: (E) -> R): DomainResult<T, R> =
    when (this) {
        is DomainResult.Success -> this
        is DomainResult.Failure -> DomainResult.Failure(transform(error))
    }

inline fun <T, E, R> DomainResult<T, E>.fold(
    onSuccess: (T) -> R,
    onFailure: (E) -> R,
): R =
    when (this) {
        is DomainResult.Success -> onSuccess(value)
        is DomainResult.Failure -> onFailure(error)
    }
