package com.clickwise.nutria

import org.junit.Assert.assertArrayEquals
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertThrows
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder
import java.io.File
import java.io.IOException
import java.net.InetAddress
import java.net.ServerSocket
import kotlin.concurrent.thread

class UpdaterTest {
    @get:Rule
    val folder = TemporaryFolder()

    private fun latest(code: Int, body: String): Int? = FakeServer().use { server ->
        server.responses.add(code to body)
        Updater(server.url).latestVersion().also {
            assertEquals("GET /latest/download/version.txt HTTP/1.1", server.requests.single().line)
        }
    }

    @Test
    fun readsPublishedVersion() {
        assertEquals(12, latest(200, "12\n"))
        assertEquals(1, latest(200, "1"))
    }

    @Test
    fun unusableReplyIsNoVersion() {
        assertNull(latest(200, "<html>"))
        assertNull(latest(200, "1".repeat(40)))
        assertNull(latest(404, "12"))
        assertNull(Updater("http://127.0.0.1:1").latestVersion())
        assertNull(Updater("").latestVersion())
    }

    @Test
    fun downloadsOnceAndDropsOtherVersions() {
        val old = folder.newFile("nutria-1.apk")
        val apk = File(folder.root, "nutria-2.apk")
        FakeServer().use { server ->
            server.responses.add(200 to "apk")
            val percents = mutableListOf<Int?>()
            Updater(server.url).download(2, apk) { percents.add(it) }
            // Ya está: no hay segunda petición (el servidor no tiene más respuestas).
            Updater(server.url).download(2, apk) {}

            assertEquals("GET /download/beta-2/nutria.apk HTTP/1.1", server.requests.single().line)
            assertEquals(100, percents.last())
        }
        assertEquals("apk", apk.readText())
        assertArrayEquals(arrayOf("nutria-2.apk"), folder.root.list())
        assertEquals(false, old.exists())
    }

    @Test
    fun cutDownloadLeavesNoApk() {
        ServerSocket(0, 1, InetAddress.getByName("127.0.0.1")).use { server ->
            thread {
                server.accept().use {
                    val input = it.getInputStream().bufferedReader()
                    while (!input.readLine().isNullOrEmpty()) Unit
                    it.getOutputStream().write("HTTP/1.1 200 X\r\nContent-Length: 100\r\n\r\napk".toByteArray())
                }
            }
            val apk = File(folder.root, "nutria-2.apk")
            assertThrows(IOException::class.java) {
                Updater("http://127.0.0.1:${server.localPort}").download(2, apk) {}
            }
        }
        assertArrayEquals(emptyArray<String>(), folder.root.list())
    }
}
