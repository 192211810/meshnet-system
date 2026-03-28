package com.simats.meshnetdisaster.network

import android.content.Context
import android.net.wifi.p2p.WifiP2pInfo
import com.simats.meshnetdisaster.data.db.DatabaseProvider
import com.simats.meshnetdisaster.data.entity.PeerEntity
import com.simats.meshnetdisaster.data.repo.LogRepository
import com.simats.meshnetdisaster.data.repo.MessageRepository
import com.simats.meshnetdisaster.data.repo.PeerRepository
import com.simats.meshnetdisaster.routing.MeshRouter
import com.simats.meshnetdisaster.routing.RelayEnvelope
import com.simats.meshnetdisaster.routing.SeenMessageStore
import com.simats.meshnetdisaster.service.MeshForegroundService
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

object MeshRuntimeManager {

    private var appContext: Context? = null
    private var initialized = false

    private lateinit var peerRepo: PeerRepository
    private lateinit var msgRepo: MessageRepository
    private lateinit var logRepo: LogRepository

    private lateinit var myNodeId: String
    private lateinit var myName: String
    private lateinit var myRole: String

    private val seenStore = SeenMessageStore()

    lateinit var connectionManager: WifiConnectionManager
        private set

    lateinit var meshRouter: MeshRouter
        private set

    private val alertedSosIds = mutableSetOf<String>()
    private var pendingConnectDeviceId: String? = null

    fun init(context: Context) {
        if (initialized) return

        val c = context.applicationContext
        appContext = c

        val db = DatabaseProvider.get(c)
        peerRepo = PeerRepository(db.peerDao())
        msgRepo = MessageRepository(db.messageDao())
        logRepo = LogRepository(db.logDao())

        val prefs = c.getSharedPreferences("meshnet_settings", Context.MODE_PRIVATE)

        myNodeId = NodeIdProvider.getOrCreate(c)

        myName = prefs.getString("display_name", null)
            ?.takeIf { it.isNotBlank() }
            ?: "User-${android.os.Build.MODEL.take(10)}"

        myRole = prefs.getString("user_role", "Civilian") ?: "Civilian"

        connectionManager = WifiConnectionManager(AppScope.scope)

        meshRouter = MeshRouter(
            myNodeId = myNodeId,
            msgRepo = msgRepo,
            logRepo = logRepo,
            link = connectionManager,
            seen = seenStore,
            shouldRelay = {
                val ctx = appContext ?: return@MeshRouter false
                ctx.getSharedPreferences("meshnet_settings", Context.MODE_PRIVATE)
                    .getBoolean("background_relay", true)
            }
        )

        connectionManager.onState = { state ->
            when (state) {
                is WifiConnectionManager.State.Listening -> {
                    AppScope.scope.launch {
                        logRepo.add("INFO", "SOCKET", "Server listening on current link")
                    }
                }

                is WifiConnectionManager.State.Connecting -> {
                    AppScope.scope.launch {
                        logRepo.add("INFO", "SOCKET", "Connecting to ${state.host}:${state.port}")
                    }
                }

                is WifiConnectionManager.State.Connected -> {
                    AppScope.scope.launch {
                        logRepo.add("INFO", "SOCKET", "Connected peer=${state.peerHost}:${state.port}")
                    }

                    ActiveLink.attach(connectionManager, meshRouter)
                    connectionManager.sendLine(myHelloJson())

                    AppScope.scope.launch {
                        logRepo.add(
                            "INFO",
                            "HELLO",
                            "HELLO sent name=${getCurrentDisplayName()} role=${getCurrentRole()} node=${myNodeId.take(8)}"
                        )
                        meshRouter.onConnectedSync()
                    }
                }

                is WifiConnectionManager.State.Error -> {
                    AppScope.scope.launch {
                        logRepo.add("ERROR", "SOCKET", state.message)
                    }
                }

                else -> Unit
            }
        }

        connectionManager.onLineReceived = { line ->
            handleIncomingLine(line)
        }

        initialized = true
    }

    fun getMyNodeId(): String = myNodeId

    fun setPendingConnectDeviceId(deviceId: String?) {
        pendingConnectDeviceId = deviceId
    }

    fun handleConnectionInfo(info: WifiP2pInfo) {
        val port = 8988

        AppScope.scope.launch {
            logRepo.add(
                "INFO",
                "GROUP",
                "Group formed. isGO=${info.isGroupOwner} address=${info.groupOwnerAddress?.hostAddress}"
            )
        }

        if (info.isGroupOwner) {
            connectionManager.startAsGroupOwner(port)
        } else {
            val goAddr = info.groupOwnerAddress
            if (goAddr != null) {
                AppScope.scope.launch {
                    delay(1000)
                    connectionManager.startAsClient(goAddr, port)
                }
            } else {
                AppScope.scope.launch {
                    logRepo.add("ERROR", "GROUP", "No GroupOwner address")
                }
            }
        }
    }

    fun handleDisconnected() {
        ActiveLink.detach()
        connectionManager.stop()

        AppScope.scope.launch {
            peerRepo.clearConnectedFlags()
            msgRepo.markAllSentOutAsFailed()
            logRepo.add("WARN", "WIFIDIRECT", "Disconnected from current group")
            logRepo.add("WARN", "OUTBOX", "Marked in-flight SENT messages as FAILED after disconnect")
        }
    }

    fun sendSosFromAnywhere() {
        ActiveLink.sendSos("SOS EMERGENCY: User needs help")
    }

    private fun handleIncomingLine(line: String) {
        val ack = AckPacket.fromJsonLine(line)
        if (ack != null) {
            AppScope.scope.launch {
                meshRouter.onAckReceived(ack)
            }
            return
        }

        val hello = HelloMessage.fromJsonLine(line)
        if (hello != null) {
            AppScope.scope.launch {
                peerRepo.clearConnectedFlags()

                val mappedDeviceId = pendingConnectDeviceId
                    ?: peerRepo.getLatestPeer()?.deviceId

                if (mappedDeviceId != null) {
                    peerRepo.upsert(
                        PeerEntity(
                            deviceId = mappedDeviceId,
                            nodeId = hello.deviceId,
                            displayName = hello.name,
                            role = hello.role,
                            isConnected = true,
                            lastSeenAt = System.currentTimeMillis()
                        )
                    )

                    logRepo.add(
                        "INFO",
                        "HELLO",
                        "HELLO received from name=${hello.name} role=${hello.role} node=${hello.deviceId.take(8)} mappedDevice=${mappedDeviceId.takeLast(6)}"
                    )
                } else {
                    logRepo.add(
                        "WARN",
                        "HELLO",
                        "HELLO received but no peer row available to map for node=${hello.deviceId.take(8)}"
                    )
                }
            }
            return
        }

        val env = RelayEnvelope.fromJsonLine(line)
        if (env != null) {
            if (env.type.equals("SOS", ignoreCase = true)) {
                handleSosAlert(env)
            }

            AppScope.scope.launch {
                logRepo.add(
                    "INFO",
                    "ENVELOPE",
                    "Envelope line received msg=${env.messageId} ttl=${env.ttl} hop=${env.hopCount}"
                )
                meshRouter.onEnvelopeReceived(env)
            }
            return
        }

        val oldChat = ChatPacket.fromJsonLine(line)
        if (oldChat != null) {
            AppScope.scope.launch {
                logRepo.add("WARN", "LEGACY", "Old ChatPacket received msg=${oldChat.messageId}")
            }
        }
    }

    private fun handleSosAlert(env: RelayEnvelope) {
        if (env.senderNodeId == myNodeId) return
        if (seenStore.hasSeen(env.messageId)) return
        if (!alertedSosIds.add(env.messageId)) return

        val ctx = appContext ?: return
        MeshForegroundService.showSosNotification(
            ctx,
            env.senderNodeId,
            env.body
        )
    }

    private fun myHelloJson(): String {
        return HelloMessage(
            deviceId = myNodeId,
            name = getCurrentDisplayName(),
            role = getCurrentRole()
        ).toJsonLine()
    }

    private fun getCurrentDisplayName(): String {
        val ctx = appContext ?: return myName
        val prefs = ctx.getSharedPreferences("meshnet_settings", Context.MODE_PRIVATE)
        return prefs.getString("display_name", null)
            ?.takeIf { it.isNotBlank() }
            ?: myName
    }

    private fun getCurrentRole(): String {
        val ctx = appContext ?: return myRole
        val prefs = ctx.getSharedPreferences("meshnet_settings", Context.MODE_PRIVATE)
        return prefs.getString("user_role", "Civilian") ?: myRole
    }
}