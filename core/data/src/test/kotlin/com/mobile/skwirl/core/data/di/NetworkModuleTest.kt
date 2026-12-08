package com.mobile.skwirl.core.data.di

import org.junit.Assert.assertEquals
import org.junit.Test
import java.util.Optional

class NetworkModuleTest {
    private fun interceptors(flag: Optional<Boolean>) = NetworkModule.provideOpenMeteoHttpClient(flag).interceptors.size

    @Test
    fun `debug logging is installed only when the app binds true`() {
        assertEquals(0, interceptors(Optional.empty()))
        assertEquals(0, interceptors(Optional.of(false)))
        assertEquals(1, interceptors(Optional.of(true)))
    }
}
