package com.jhw.noorquran.analytics

import java.util.Collections
import java.util.IdentityHashMap

/**
 * A crash without its messages. An exception's text can quote what the app was working on (a city,
 * a search, a position), so only the type and the stack trace leave the phone,
 * for the exception and all its causes.
 */
fun withoutMessages(error: Throwable): Throwable {
    val chain = chainOf(error)
    return if (chain.all(::clearMessage)) error else copyWithoutMessage(error, chain.size)
}

private fun chainOf(error: Throwable): List<Throwable> {
    val seen = Collections.newSetFromMap(IdentityHashMap<Throwable, Boolean>())
    val open = ArrayDeque(listOf(error))
    while (open.isNotEmpty()) {
        val next = open.removeFirst()
        if (!seen.add(next)) continue
        next.cause?.let(open::add)
        open.addAll(next.suppressed)
    }
    return seen.toList()
}

/** In place, so the report keeps the real type. False when this exception builds its own text. */
private fun clearMessage(error: Throwable): Boolean = try {
    MESSAGE?.set(error, null)
    error.message == null && error.localizedMessage == null
} catch (_: Throwable) {
    false
}

private val MESSAGE = runCatching {
    Throwable::class.java.getDeclaredField("detailMessage").apply { isAccessible = true }
}.getOrNull()

/** The second way: our own exception that names the real type and has its stack trace. */
private fun copyWithoutMessage(error: Throwable, depth: Int): Throwable {
    val cause = error.cause?.takeIf { depth > 1 && it !== error }?.let { copyWithoutMessage(it, depth - 1) }
    return CleanedCrash(error.javaClass.name, cause).apply { stackTrace = error.stackTrace }
}

class CleanedCrash(type: String, cause: Throwable?) : RuntimeException(type, cause)
