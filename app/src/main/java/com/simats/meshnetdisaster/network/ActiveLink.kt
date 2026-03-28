package com.simats.meshnetdisaster.network

import android.content.Context
import com.simats.meshnetdisaster.data.entity.MessageEntity
import com.simats.meshnetdisaster.routing.MeshRouter
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch

object ActiveLink {

    private var appContext: Context? = null
    private var connection: WifiConnectionManager? = null
    private var router: MeshRouter? = null
    
    private val _connectionState = MutableStateFlow(false)
    val connectionState: StateFlow<Boolean> = _connectionState.asStateFlow()

    fun init(context: Context) {
        appContext = context.applicationContext
    }

    fun attach(
        connectionManager: WifiConnectionManager,
        meshRouter: MeshRouter
    ) {
        connection = connectionManager
        router = meshRouter
        _connectionState.value = true
    }

    fun detach() {
        connection = null
        router = null
        _connectionState.value = false
    }

    fun isConnected(): Boolean = connection != null

    fun sendChat(body: String) {
        val r = router ?: return
        AppScope.scope.launch {
            r.sendBroadcast(body)
        }
    }

    fun sendDirect(body: String, receiverNodeId: String) {
        val r = router ?: return
        AppScope.scope.launch {
            r.sendDirect(body, receiverNodeId)
        }
    }

    fun sendSos(body: String) {
        val r = router ?: return
        AppScope.scope.launch {
            r.sendBroadcast(body = body, type = "SOS")
        }
    }

    fun retryMessage(message: MessageEntity) {
        val r = router ?: return
        AppScope.scope.launch {
            r.retryExisting(message)
        }
    }
}