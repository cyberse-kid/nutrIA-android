package com.clickwise.nutria

import java.io.Closeable
import java.io.InputStream
import java.net.InetAddress
import java.net.ServerSocket
import java.util.concurrent.ConcurrentLinkedQueue
import kotlin.concurrent.thread

/** Servidor HTTP mínimo en el propio móvil: contesta en orden con [responses]. */
class FakeServer : Closeable {
    class Request(val line: String, val headers: Map<String, String>, val body: String)

    val responses = ConcurrentLinkedQueue<Pair<Int, String>>()
    val requests = ConcurrentLinkedQueue<Request>()
    private val server = ServerSocket(0, 10, InetAddress.getByName("127.0.0.1"))
    val url = "http://127.0.0.1:${server.localPort}"

    init {
        thread {
            while (!server.isClosed) {
                val socket = runCatching { server.accept() }.getOrNull() ?: break
                socket.use {
                    val input = it.getInputStream().buffered()
                    val line = input.readLine()
                    val headers = generateSequence { input.readLine().ifEmpty { null } }
                        .associate { header -> header.substringBefore(": ").lowercase() to header.substringAfter(": ") }
                    val body = ByteArray(headers["content-length"]?.toInt() ?: 0)
                    var read = 0
                    while (read < body.size) read += input.read(body, read, body.size - read)
                    requests.add(Request(line, headers, String(body)))
                    val (code, reply) = responses.remove()
                    it.getOutputStream().write(
                        "HTTP/1.1 $code X\r\nContent-Length: ${reply.toByteArray().size}\r\nConnection: close\r\n\r\n$reply"
                            .toByteArray(),
                    )
                }
            }
        }
    }

    private fun InputStream.readLine(): String {
        val line = StringBuilder()
        while (true) {
            val byte = read()
            if (byte == -1 || byte == '\n'.code) return line.toString().trimEnd('\r')
            line.append(byte.toChar())
        }
    }

    override fun close() = server.close()
}
