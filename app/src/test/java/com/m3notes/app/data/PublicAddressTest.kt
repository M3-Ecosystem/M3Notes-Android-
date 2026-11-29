package com.m3notes.app.data

import org.junit.Assert.*
import org.junit.Test
import java.net.InetAddress

class PublicAddressTest {
    @Test fun blocksLocalAndPrivateAddresses() {
        listOf("127.0.0.1", "10.1.2.3", "192.168.1.1", "172.20.1.1", "169.254.169.254", "100.64.0.1", "::1", "fc00::1", "fe80::1").forEach {
            assertFalse(it, PublicAddress.isAllowed(InetAddress.getByName(it)))
        }
    }
    @Test fun permitsPublicInternetAddresses() {
        assertTrue(PublicAddress.isAllowed(InetAddress.getByName("8.8.8.8")))
        assertTrue(PublicAddress.isAllowed(InetAddress.getByName("2606:4700:4700::1111")))
    }
}
