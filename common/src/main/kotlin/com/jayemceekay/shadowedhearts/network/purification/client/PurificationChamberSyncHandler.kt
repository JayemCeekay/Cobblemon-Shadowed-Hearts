package com.jayemceekay.shadowedhearts.network.purification.client

import com.cobblemon.mod.common.api.net.ClientNetworkPacketHandler
import com.jayemceekay.shadowedhearts.client.storage.ClientPurificationStorageManager
import net.minecraft.client.Minecraft

/**
 * Applies a full snapshot of a PurificationChamberStore to the client-side storage for UI rendering.
 */
object PurificationChamberSyncHandler : ClientNetworkPacketHandler<PurificationChamberSyncPacket> {
    override fun handle(packet: PurificationChamberSyncPacket, client: Minecraft) {
        val registries = client.level?.registryAccess() ?: return
        ClientPurificationStorageManager.getOrCreate(packet.storeID).applySnapshot(packet, registries)
    }
}
