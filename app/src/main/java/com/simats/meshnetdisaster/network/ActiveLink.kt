package com.simats.meshnetdisaster.network

import android.content.Context
import com.simats.meshnetdisaster.routing.MeshRouter
import com.simats.meshnetdisaster.routing.RelayEnvelope
import kotlinx.coroutines.launch

object ActiveLink {

    private var appContext: Context? = null
    private var connection: WifiConnectionManager? = null
    private var router: MeshRouter? = null

    fun init(context: Context) {
        appContext = context.applicationContext
    }

    fun attach(
        connectionManager: WifiConnectionManager,
        meshRouter: MeshRouter
    ) {
        connection = connectionManager
        router = meshRouter

        connectionManager.onLineReceived = { line ->
            val r = router
            if (r != null) {
                AppScope.scope.launch {
                    val ack = AckPacket.fromJsonLine(line)
                    if (ack != null) {
                        r.onAckReceived(ack)
                    } else {
                        val env = RelayEnvelope.fromJsonLine(line)
                        if (env != null) {
                            r.onEnvelopeReceived(env)
                        }
                    }
                }
            }
        }
    }

    fun detach() {
        connection?.onLineReceived = null
        connection = null
        router = null
    }

    fun isConnected(): Boolean = connection != null

    fun sendChat(body: String) {
        val r = router ?: return
        AppScope.scope.launch {
            r.sendBroadcast(body)
        }
    }
}