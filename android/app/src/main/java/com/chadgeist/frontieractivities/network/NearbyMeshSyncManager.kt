package com.chadgeist.frontieractivities.network

import android.Manifest
import android.content.Context
import android.content.pm.PackageManager
import android.os.Build
import androidx.core.content.ContextCompat
import com.chadgeist.frontieractivities.model.ActivitiesHubState
import com.chadgeist.frontieractivities.util.MeshMergeOutcome
import com.chadgeist.frontieractivities.util.MeshPeerRole
import com.chadgeist.frontieractivities.util.V1200CommandSuite
import com.google.android.gms.nearby.Nearby
import com.google.android.gms.nearby.connection.AdvertisingOptions
import com.google.android.gms.nearby.connection.ConnectionInfo
import com.google.android.gms.nearby.connection.ConnectionLifecycleCallback
import com.google.android.gms.nearby.connection.ConnectionResolution
import com.google.android.gms.nearby.connection.ConnectionsStatusCodes
import com.google.android.gms.nearby.connection.DiscoveredEndpointInfo
import com.google.android.gms.nearby.connection.DiscoveryOptions
import com.google.android.gms.nearby.connection.EndpointDiscoveryCallback
import com.google.android.gms.nearby.connection.Payload
import com.google.android.gms.nearby.connection.PayloadCallback
import com.google.android.gms.nearby.connection.PayloadTransferUpdate
import com.google.android.gms.nearby.connection.Strategy
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.time.LocalTime
import java.time.format.DateTimeFormatter

data class ConnectedMeshPeer(
    val endpointId: String,
    val peerName: String,
    val authDigits: String = "",
    val connectedAtLabel: String = "",
    val packetsExchanged: Int = 0,
)

data class MeshRuntimeUiState(
    val isAdvertising: Boolean = false,
    val isDiscovering: Boolean = false,
    val localNodeName: String = "",
    val localRole: String = MeshPeerRole.HQ_CHIEF_JUDGE,
    val connectedPeers: List<ConnectedMeshPeer> = emptyList(),
    val pendingPeerNames: Map<String, String> = emptyMap(),
    val statusBanner: String = "Mesh Radio Standby (0 cell bars needed)",
    val syncLog: List<String> = emptyList(),
)

/**
 * Wave 4 (v12.0.0) Zero-Cell-Signal Peer-to-Peer Nearby Mesh Sync Manager.
 * Uses Google Nearby Connections API (Strategy.P2P_CLUSTER over Bluetooth + Wi-Fi Direct)
 * to beam First Aid scores, Klondike town runs, Custom Competition scores, Gate Check-Ins,
 * Pinewood Derby Pit-Repair Queue, Timed Orienteering runs, and Tactical Dispatches with
 * zero internet and strictly zero main-thread blocking.
 */
object NearbyMeshSyncManager {

    private val meshScope = CoroutineScope(SupervisorJob() + Dispatchers.Default)
    private val _uiState = MutableStateFlow(MeshRuntimeUiState())
    val uiState: StateFlow<MeshRuntimeUiState> = _uiState.asStateFlow()

    @Volatile
    private var latestWorkspaceProvider: (() -> ActivitiesHubState)? = null

    @Volatile
    private var onMergedCallback: ((MeshMergeOutcome) -> Unit)? = null

    fun requiredPermissionsForCurrentSdk(): List<String> = when {
        Build.VERSION.SDK_INT >= 33 -> listOf(
            Manifest.permission.BLUETOOTH_SCAN,
            Manifest.permission.BLUETOOTH_ADVERTISE,
            Manifest.permission.BLUETOOTH_CONNECT,
            Manifest.permission.NEARBY_WIFI_DEVICES,
        )
        Build.VERSION.SDK_INT >= 31 -> listOf(
            Manifest.permission.BLUETOOTH_SCAN,
            Manifest.permission.BLUETOOTH_ADVERTISE,
            Manifest.permission.BLUETOOTH_CONNECT,
            Manifest.permission.ACCESS_FINE_LOCATION,
        )
        else -> listOf(
            Manifest.permission.ACCESS_FINE_LOCATION,
            Manifest.permission.ACCESS_COARSE_LOCATION,
        )
    }

    fun hasAllPermissions(context: Context): Boolean =
        requiredPermissionsForCurrentSdk().all { perm ->
            ContextCompat.checkSelfPermission(context, perm) == PackageManager.PERMISSION_GRANTED
        }

    fun bindStateCallbacks(
        stateProvider: () -> ActivitiesHubState,
        onPacketMerged: (MeshMergeOutcome) -> Unit,
    ) {
        latestWorkspaceProvider = stateProvider
        onMergedCallback = onPacketMerged
    }

    private fun nowClockLabel(): String =
        LocalTime.now().format(DateTimeFormatter.ofPattern("h:mm:ss a"))

    private fun appendLog(entry: String) {
        val stamped = "[${nowClockLabel()}] $entry"
        _uiState.update { cur ->
            cur.copy(
                statusBanner = entry,
                syncLog = (listOf(stamped) + cur.syncLog).take(18),
            )
        }
    }

    fun startMeshCluster(
        context: Context,
        nodeName: String,
        role: String,
    ) {
        val appCtx = context.applicationContext
        if (!hasAllPermissions(appCtx)) {
            appendLog("Grant Nearby Bluetooth / Wi-Fi permissions first to start P2P Mesh.")
            return
        }
        val cleanName = nodeName.trim().ifBlank { "Frontier Pixel" }.take(38)
        val client = Nearby.getConnectionsClient(appCtx)
        client.stopAdvertising()
        client.stopDiscovery()

        _uiState.update {
            it.copy(
                localNodeName = cleanName,
                localRole = role,
                statusBanner = "Starting P2P Cluster Radio as $cleanName…",
            )
        }

        val payloadCallback = buildPayloadCallback()
        val lifecycleCallback = buildConnectionLifecycleCallback(appCtx, payloadCallback)
        val discoveryCallback = buildDiscoveryCallback(appCtx, cleanName, lifecycleCallback)

        val advOpts = AdvertisingOptions.Builder()
            .setStrategy(Strategy.P2P_CLUSTER)
            .build()
        val discOpts = DiscoveryOptions.Builder()
            .setStrategy(Strategy.P2P_CLUSTER)
            .build()

        client.startAdvertising(
            cleanName,
            V1200CommandSuite.NEARBY_SERVICE_ID,
            lifecycleCallback,
            advOpts,
        ).addOnSuccessListener {
            _uiState.update { it.copy(isAdvertising = true) }
            appendLog("Mesh Advertising ON ($cleanName)")
        }.addOnFailureListener { err ->
            _uiState.update { it.copy(isAdvertising = false) }
            appendLog("Advertising warning: ${err.localizedMessage ?: "busy"}")
        }

        client.startDiscovery(
            V1200CommandSuite.NEARBY_SERVICE_ID,
            discoveryCallback,
            discOpts,
        ).addOnSuccessListener {
            _uiState.update { it.copy(isDiscovering = true) }
            appendLog("Scanning camp valley for Frontier Judge / Gate Pixels…")
        }.addOnFailureListener { err ->
            _uiState.update { it.copy(isDiscovering = false) }
            appendLog("Discovery warning: ${err.localizedMessage ?: "busy"}")
        }
    }

    fun stopMeshCluster(context: Context) {
        val client = Nearby.getConnectionsClient(context.applicationContext)
        client.stopAdvertising()
        client.stopDiscovery()
        client.stopAllEndpoints()
        _uiState.update {
            it.copy(
                isAdvertising = false,
                isDiscovering = false,
                connectedPeers = emptyList(),
                pendingPeerNames = emptyMap(),
                statusBanner = "Mesh Radio Standby",
            )
        }
        appendLog("Stopped P2P Mesh Radio & disconnected all endpoints.")
    }

    fun beamLatestPacketToAllPeers(
        context: Context,
        stateSnapshot: ActivitiesHubState,
        focusedActivityId: String = "",
    ) {
        val peers = _uiState.value.connectedPeers
        if (peers.isEmpty()) {
            appendLog("0 peers connected yet — turn on Mesh on another Support Team phone nearby.")
            return
        }
        val appCtx = context.applicationContext
        val localName = _uiState.value.localNodeName.ifBlank {
            stateSnapshot.profile.name.ifBlank { "Frontier HQ Pixel" }
        }
        val localRole = _uiState.value.localRole
        meshScope.launch {
            val jsonBytes = V1200CommandSuite.encodeMeshSyncPacket(
                state = stateSnapshot,
                senderNodeName = localName,
                senderRole = localRole,
                focusedActivityId = focusedActivityId,
            ).toByteArray(Charsets.UTF_8)

            if (jsonBytes.size > 32_000) {
                appendLog("Mesh packet trimmed check (${jsonBytes.size} B)")
            }
            val payload = Payload.fromBytes(jsonBytes)
            val endpointIds = peers.map { it.endpointId }
            Nearby.getConnectionsClient(appCtx)
                .sendPayload(endpointIds, payload)
                .addOnSuccessListener {
                    _uiState.update { cur ->
                        cur.copy(
                            connectedPeers = cur.connectedPeers.map {
                                it.copy(packetsExchanged = it.packetsExchanged + 1)
                            }
                        )
                    }
                    appendLog("Beamed ${jsonBytes.size} B field mesh packet to ${endpointIds.size} peer(s) ✓")
                }
                .addOnFailureListener { err ->
                    appendLog("Beam failed: ${err.localizedMessage ?: "connection lost"}")
                }
        }
    }

    private fun buildDiscoveryCallback(
        appCtx: Context,
        localName: String,
        lifecycleCallback: ConnectionLifecycleCallback,
    ): EndpointDiscoveryCallback = object : EndpointDiscoveryCallback() {
        override fun onEndpointFound(endpointId: String, info: DiscoveredEndpointInfo) {
            if (info.serviceId != V1200CommandSuite.NEARBY_SERVICE_ID) return
            val alreadyConnected = _uiState.value.connectedPeers.any { it.endpointId == endpointId }
            if (alreadyConnected) return
            appendLog("Found peer '${info.endpointName}' — requesting P2P handshake…")
            Nearby.getConnectionsClient(appCtx)
                .requestConnection(localName, endpointId, lifecycleCallback)
                .addOnFailureListener {
                    // Normal in P2P_CLUSTER when both sides request simultaneously; one side wins cleanly
                }
        }

        override fun onEndpointLost(endpointId: String) {
            _uiState.update { cur ->
                cur.copy(pendingPeerNames = cur.pendingPeerNames - endpointId)
            }
        }
    }

    private fun buildConnectionLifecycleCallback(
        appCtx: Context,
        payloadCallback: PayloadCallback,
    ): ConnectionLifecycleCallback = object : ConnectionLifecycleCallback() {
        override fun onConnectionInitiated(endpointId: String, connectionInfo: ConnectionInfo) {
            val peerName = connectionInfo.endpointName.ifBlank { "Frontier Peer" }
            val digits = connectionInfo.authenticationDigits
            _uiState.update { cur ->
                cur.copy(pendingPeerNames = cur.pendingPeerNames + (endpointId to "$peerName|$digits"))
            }
            Nearby.getConnectionsClient(appCtx)
                .acceptConnection(endpointId, payloadCallback)
                .addOnFailureListener { err ->
                    appendLog("Handshake reject ($peerName): ${err.localizedMessage}")
                }
        }

        override fun onConnectionResult(endpointId: String, result: ConnectionResolution) {
            val meta = _uiState.value.pendingPeerNames[endpointId].orEmpty()
            val peerName = meta.substringBefore("|").ifBlank { "Frontier Peer" }
            val digits = meta.substringAfter("|", "")
            if (result.status.statusCode == ConnectionsStatusCodes.STATUS_OK) {
                val peer = ConnectedMeshPeer(
                    endpointId = endpointId,
                    peerName = peerName,
                    authDigits = digits,
                    connectedAtLabel = nowClockLabel(),
                    packetsExchanged = 1,
                )
                _uiState.update { cur ->
                    cur.copy(
                        pendingPeerNames = cur.pendingPeerNames - endpointId,
                        connectedPeers = (cur.connectedPeers.filterNot { it.endpointId == endpointId } + peer),
                    )
                }
                appendLog("Connected to $peerName (PIN $digits) — auto-exchanging scores…")
                // Immediately send our current field snapshot to the newly connected peer on background thread
                val snap = latestWorkspaceProvider?.invoke()
                if (snap != null) {
                    meshScope.launch {
                        val bytes = V1200CommandSuite.encodeMeshSyncPacket(
                            state = snap,
                            senderNodeName = _uiState.value.localNodeName.ifBlank { "Frontier Pixel" },
                            senderRole = _uiState.value.localRole,
                        ).toByteArray(Charsets.UTF_8)
                        Nearby.getConnectionsClient(appCtx)
                            .sendPayload(endpointId, Payload.fromBytes(bytes))
                    }
                }
            } else {
                _uiState.update { cur ->
                    cur.copy(pendingPeerNames = cur.pendingPeerNames - endpointId)
                }
                appendLog("Peer $peerName handshake declined (${result.status.statusCode}).")
            }
        }

        override fun onDisconnected(endpointId: String) {
            val gone = _uiState.value.connectedPeers.firstOrNull { it.endpointId == endpointId }
            _uiState.update { cur ->
                cur.copy(
                    connectedPeers = cur.connectedPeers.filterNot { it.endpointId == endpointId },
                    pendingPeerNames = cur.pendingPeerNames - endpointId,
                )
            }
            if (gone != null) {
                appendLog("Peer ${gone.peerName} moved out of range.")
            }
        }
    }

    private fun buildPayloadCallback(): PayloadCallback = object : PayloadCallback() {
        override fun onPayloadReceived(endpointId: String, payload: Payload) {
            if (payload.type != Payload.Type.BYTES) return
            val bytes = payload.asBytes() ?: return
            meshScope.launch {
                val jsonStr = runCatching { String(bytes, Charsets.UTF_8) }.getOrNull() ?: return@launch
                val current = latestWorkspaceProvider?.invoke() ?: return@launch
                val outcome = V1200CommandSuite.mergeMeshSyncPacket(current, jsonStr)
                _uiState.update { cur ->
                    cur.copy(
                        connectedPeers = cur.connectedPeers.map {
                            if (it.endpointId == endpointId) {
                                it.copy(packetsExchanged = it.packetsExchanged + 1)
                            } else it
                        }
                    )
                }
                appendLog(outcome.summaryLine)
                withContext(Dispatchers.Main) {
                    onMergedCallback?.invoke(outcome)
                }
            }
        }

        override fun onPayloadTransferUpdate(endpointId: String, update: PayloadTransferUpdate) {
            // Byte payloads arrive atomically in onPayloadReceived
        }
    }
}
