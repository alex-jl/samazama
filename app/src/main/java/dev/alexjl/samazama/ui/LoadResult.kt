package dev.alexjl.samazama.ui

import android.util.Log
import kotlinx.coroutines.CancellationException

internal suspend fun <T> loadResult(tag: String, failure: String, block: suspend () -> T): Result<T> =
    try {
        Result.success(block())
    } catch (e: CancellationException) {
        throw e
    } catch (e: Exception) {
        Log.e(tag, "$failure: ${e::class.qualifiedName}: ${e.message}")
        Result.failure(e)
    }

/** A failed refresh keeps what's already on screen rather than replacing it with an error. */
internal fun <T> Result<T>?.refreshedWith(result: Result<T>): Result<T> =
    if (result.isFailure && this?.isSuccess == true) this else result
