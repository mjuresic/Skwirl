package com.mobile.skwirl.core.domain

/**
 * Wiring marker for the pure-Kotlin domain module (T-007): gives the module a compiled class so its test, Detekt and
 * coverage gates are exercised before the first real contracts land. Delete it once the module has real types (W-001).
 */
object DomainLayer {
    /** Name of this layer in docs/ARCHITECTURE.md. Not `const`: an inlined constant leaves no code for Kover to report. */
    @Suppress("MayBeConst")
    val name: String = "domain"
}
