package com.hemant.htmlreader

import java.net.InetAddress
import java.net.ServerSocket
import java.net.Socket
import kotlin.concurrent.thread

/**
 * Tiny loopback HTTP server. It serves the current preview page on
 * http://127.0.0.1:<port>/ so Chrome (or any browser) can open it.
 */
object LocalServer {

    private var server: ServerSocket? = null
    @Volatile
    private var page: ByteArray = ByteArray(0)

    @Synchronized
    fun serve(html: String): Int {
        page = html.toByteArray(Charsets.UTF_8)
        val s = server
        if (s != null && !s.isClosed) return s.localPort

        val fresh = ServerSocket(0, 8, InetAddress.getByName("127.0.0.1"))
        server = fresh
        thread(name = "htmlreader-server", isDaemon = true) {
            while (!fresh.isClosed) {
                try {
                    val client = fresh.accept()
                    handle(client)
                } catch (e: Exception) {
                    if (fresh.isClosed) break
                }
            }
        }
        return fresh.localPort
    }

    private fun handle(client: Socket) {
        thread(isDaemon = true) {
            try {
                client.use { c ->
                    c.soTimeout = 3000
                    val reader = c.getInputStream().bufferedReader(Charsets.UTF_8)
                    var line = reader.readLine()
                    while (line != null && line.isNotEmpty()) line = reader.readLine()

                    val body = page
                    val out = c.getOutputStream()
                    val head = "HTTP/1.1 200 OK\r\n" +
                        "Content-Type: text/html; charset=utf-8\r\n" +
                        "Content-Length: " + body.size + "\r\n" +
                        "Cache-Control: no-store\r\n" +
                        "Connection: close\r\n\r\n"
                    out.write(head.toByteArray(Charsets.UTF_8))
                    out.write(body)
                    out.flush()
                }
            } catch (e: Exception) {
                // client went away; nothing to do
            }
        }
    }
}
