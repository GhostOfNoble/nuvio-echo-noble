package com.nuvio.tv.ui.screens.player

import okhttp3.internal.tls.OkHostnameVerifier
import org.junit.Assert.assertEquals
import org.junit.Assert.assertSame
import org.junit.Assert.assertTrue
import org.junit.Test

class PlaybackNetworkingSslVerificationTest {

    @Test
    fun `playback client checks certificates and host names normally`() {
        val client = PlayerPlaybackNetworking.playbackHttpClient

        // Noble fork: no trust-all fallback. The default verifier rejects mismatched host names.
        assertSame(OkHostnameVerifier, client.hostnameVerifier)
        assertTrue(client.interceptors.isEmpty())

        assertEquals(15_000, client.connectTimeoutMillis.toLong())
        assertEquals(15_000, client.readTimeoutMillis.toLong())
        assertTrue(client.retryOnConnectionFailure)
    }
}
