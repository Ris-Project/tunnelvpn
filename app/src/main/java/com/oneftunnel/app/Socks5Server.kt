package com.oneftunnel.app

import java.io.BufferedInputStream
import java.io.EOFException
import java.io.InputStream
import java.io.OutputStream
import java.net.InetAddress
import java.net.InetSocketAddress
import java.net.ServerSocket
import java.net.Socket
import kotlin.concurrent.thread

/**
 * SOCKS5 server minimal (hanya CONNECT, UDP ASSOCIATE ditolak) yang mem-proxy
 * setiap koneksi ke channel `direct-tcpip` sesi SSH. Ini pengganti `ssh -D`
 * yang tidak dimiliki JSch, sehingga hev-socks5-tunnel bisa memakainya
 * sebagai upstream.
 */
class Socks5Server(
    /** Buka stream ke host:port melalui SSH; kembalikan (remoteIn, remoteOut). */
    private val opener: (host: String, port: Int) -> Pair<InputStream, OutputStream>,
    private val log: (String) -> Unit
) {
    private var server: ServerSocket? = null
    @Volatile private var stopped = false

    fun start(): Int {
        val ss = ServerSocket()
        ss.bind(InetSocketAddress(InetAddress.getByName("127.0.0.1"), 0))
        server = ss
        stopped = false
        thread(name = "socks5-accept", isDaemon = true) {
            while (!stopped) {
                val client = try { ss.accept() } catch (_: Exception) { break }
                thread(name = "socks5-conn", isDaemon = true) { handle(client) }
            }
        }
        return ss.localPort
    }

    fun stop() {
        stopped = true
        runCatching { server?.close() }
    }

    private fun handle(client: Socket) {
        try {
            client.tcpNoDelay = true
            val ins = BufferedInputStream(client.getInputStream())
            val out = client.getOutputStream()

            // Greeting: VER | NMETHODS | METHODS
            val h = ByteArray(2)
            readFully(ins, h)
            val n = h[1].toInt() and 0xFF
            if (n > 0) readFully(ins, ByteArray(n))
            out.write(byteArrayOf(5, 0)) // pilih: tanpa autentikasi
            out.flush()

            // Request: VER | CMD | RSV | ATYP | ADDR | PORT
            val req = ByteArray(4)
            readFully(ins, req)
            val cmd = req[1].toInt() and 0xFF
            val atyp = req[3].toInt() and 0xFF
            if (cmd != 1) { // hanya CONNECT (UDP ASSOCIATE ditolak)
                reply(out, 7)
                return
            }
            val host: String = when (atyp) {
                1 -> { val b = ByteArray(4); readFully(ins, b); b.joinToString(".") { (it.toInt() and 0xFF).toString() } }
                3 -> {
                    val l = ByteArray(1); readFully(ins, l)
                    val b = ByteArray(l[0].toInt() and 0xFF); readFully(ins, b); String(b)
                }
                4 -> { val b = ByteArray(16); readFully(ins, b); InetAddress.getByAddress(b).hostAddress ?: "" }
                else -> { reply(out, 8); return }
            }
            val pb = ByteArray(2); readFully(ins, pb)
            val port = ((pb[0].toInt() and 0xFF) shl 8) or (pb[1].toInt() and 0xFF)
            if (host.isEmpty() || port <= 0) { reply(out, 8); return }

            val (remoteIn, remoteOut) = try {
                opener(host, port)
            } catch (e: Exception) {
                log("SOCKS5: gagal buka channel ke $host:$port — ${e.message}")
                reply(out, 1); return
            }
            reply(out, 0)
            pump(client.getInputStream(), remoteOut)
            pump(remoteIn, client.getOutputStream())
        } catch (e: Exception) {
            log("SOCKS5: koneksi ditutup (${e.message ?: "error"})")
        } finally {
            runCatching { client.close() }
        }
    }

    private fun reply(out: OutputStream, code: Int) {
        runCatching {
            out.write(byteArrayOf(5, code.toByte(), 0, 1, 0, 0, 0, 0, 0, 0))
            out.flush()
        }
    }

    private fun pump(src: InputStream, dst: OutputStream) = thread(name = "socks5-pump", isDaemon = true) {
        try {
            src.copyTo(dst, 16384)
            dst.flush()
        } catch (_: Exception) {
        } finally {
            runCatching { src.close() }
            runCatching { dst.close() }
        }
    }

    private fun readFully(ins: InputStream, buf: ByteArray) {
        var off = 0
        while (off < buf.size) {
            val r = ins.read(buf, off, buf.size - off)
            if (r < 0) throw EOFException("socks5: stream berakhir")
            off += r
        }
    }
}
