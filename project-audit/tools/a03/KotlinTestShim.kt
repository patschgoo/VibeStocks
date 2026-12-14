// AUDIT SHIM (A03): minimal stand-in for kotlin.test, because kotlin-test/junit jars are not in the
// local Gradle cache and Maven Central returns HTTP 429. Lets the repo's own core tests run unmodified.
@file:Suppress("unused")
package kotlin.test

import kotlin.contracts.ExperimentalContracts
import kotlin.contracts.contract
import kotlin.math.abs

@Target(AnnotationTarget.FUNCTION) @Retention(AnnotationRetention.RUNTIME) annotation class Test

class ShimAssertionError(msg: String) : AssertionError(msg)

fun <T> assertEquals(expected: T, actual: T, message: String? = null) {
    if (expected != actual) throw ShimAssertionError("${message ?: ""} expected:<$expected> but was:<$actual>")
}
fun assertEquals(expected: Double, actual: Double, absoluteTolerance: Double, message: String? = null) {
    if (abs(expected - actual) > absoluteTolerance) throw ShimAssertionError("${message ?: ""} expected:<$expected> but was:<$actual> (tol $absoluteTolerance)")
}
@OptIn(ExperimentalContracts::class)
fun <T : Any> assertNotNull(actual: T?, message: String? = null): T {
    contract { returns() implies (actual != null) }
    if (actual == null) throw ShimAssertionError(message ?: "expected non-null"); return actual
}
fun assertNull(actual: Any?, message: String? = null) { if (actual != null) throw ShimAssertionError("${message ?: ""} expected null but was $actual") }
fun assertTrue(actual: Boolean, message: String? = null) { if (!actual) throw ShimAssertionError(message ?: "expected true") }
inline fun <reified T : Throwable> assertFailsWith(message: String? = null, block: () -> Unit): T {
    try { block() } catch (e: Throwable) { if (e is T) return e; throw ShimAssertionError("wrong exception $e") }
    throw ShimAssertionError(message ?: "expected ${T::class.java.name}")
}
