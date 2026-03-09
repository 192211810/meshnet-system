package com.simats.meshnetdisaster.network

import kotlinx.coroutines.*
import java.io.BufferedReader
import java.io.InputStreamReader
import java.io.PrintWriter
import java.net.InetAddress
import java.net.ServerSocket
import java.net.Socket

class WifiConnectionManager(
    private val scope: CoroutineScope
) {
    sealed class State {
        object Idle : State()
        data class Listening(val port: Int) : State()
        data class Connecting(val host: String, val port: Int) : State()
        data class Connected(val peerHost: String, val port: Int) : State()
        data class Error(val message: String) : State()
    }

    private var serverJob: Job? = null
    private var clientJob: Job? = null

    @Volatile private var socket: Socket? = null
    @Volatile private var writer: PrintWriter? = null
    @Volatile private var reader: BufferedReader? = null

    var onState: ((State) -> Unit)? = null
    var onLineReceived: ((String) -> Unit)? = null

    private fun emitState(state: State) {
        scope.launch(Dispatchers.Main.immediate) {
            onState?.invoke(state)
        }
    }

    private fun emitLine(line: String) {
        scope.launch(Dispatchers.Main.immediate) {
            onLineReceived?.invoke(line)
        }
    }

    /**
     * IMPORTANT: stop() must never block the main thread.
     * So we cancel jobs quickly, then close sockets on Dispatchers.IO.
     */
    fun stop() {
        serverJob?.cancel()
        clientJob?.cancel()
        serverJob = null
        clientJob = null

        val r = reader
        val w = writer
        val s = socket

        reader = null
        writer = null
        socket = null

        scope.launch(Dispatchers.IO) {
            try { r?.close() } catch (_: Exception) {}
            try { w?.close() } catch (_: Exception) {}
            try { s?.close() } catch (_: Exception) {}
            emitState(State.Idle)
        }
    }

    fun startAsGroupOwner(port: Int) {
        stop()
        emitState(State.Listening(port))

        serverJob = scope.launch(Dispatchers.IO) {
            try {
                ServerSocket(port).use { server ->
                    val s = server.accept()
                    setupSocket(s, port)
                }
            } catch (e: Exception) {
                emitState(State.Error("Server error: ${e.message}"))
            }
        }
    }

    fun startAsClient(groupOwnerAddress: InetAddress, port: Int) {
        stop()
        val host = groupOwnerAddress.hostAddress ?: groupOwnerAddress.toString()
        emitState(State.Connecting(host, port))

        clientJob = scope.launch(Dispatchers.IO) {
            try {
                val s = Socket(host, port)
                setupSocket(s, port)
            } catch (e: Exception) {
                emitState(State.Error("Client error: ${e.message}"))
            }
        }
    }

    fun sendLine(line: String) {
        scope.launch(Dispatchers.IO) {
            try {
                writer?.println(line)
                writer?.flush()
            } catch (_: Exception) {}
        }
    }

    private fun setupSocket(s: Socket, port: Int) {
        socket = s
        writer = PrintWriter(s.getOutputStream(), true)
        reader = BufferedReader(InputStreamReader(s.getInputStream()))

        val host = s.inetAddress?.hostAddress ?: "peer"
        emitState(State.Connected(host, port))

        try {
            while (true) {
                val line = reader?.readLine() ?: break
                emitLine(line)
            }
        } catch (_: Exception) {
            // ignore
        } finally {
            try { s.close() } catch (_: Exception) {}
            emitState(State.Idle)
        }
    }
}