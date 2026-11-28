package com.jayemceekay.shadowedhearts.network.purification.server

import com.cobblemon.mod.common.Cobblemon
import com.cobblemon.mod.common.api.net.ServerNetworkPacketHandler
import com.cobblemon.mod.common.api.toast.Toast
import com.cobblemon.mod.common.net.messages.client.toast.ToastPacket
import com.jayemceekay.shadowedhearts.common.shadow.ShadowAspectUtil
import com.jayemceekay.shadowedhearts.config.GameplayTuningConfig
import com.jayemceekay.shadowedhearts.network.purification.MovePurificationToPCPacket
import com.jayemceekay.shadowedhearts.registry.ModItems
import com.jayemceekay.shadowedhearts.storage.purification.link.PurificationLinkManager
import net.minecraft.network.chat.Component
import net.minecraft.server.MinecraftServer
import net.minecraft.server.level.ServerPlayer
import java.util.UUID

/**
 * Server handler: moves or swaps a Pokémon from the player's PurificationChamberStore (specified setIndex) to their linked PC.
 */
object MovePurificationToPCHandler : ServerNetworkPacketHandler<MovePurificationToPCPacket> {
    private val swapRejectedToastID = UUID.nameUUIDFromBytes("shadowedhearts:chamber_swap_rejected".toByteArray())

    override fun handle(packet: MovePurificationToPCPacket, server: MinecraftServer, player: ServerPlayer) {
        val from = PurificationTransfers.position(
            player.uuid, packet.purificationStoreID, packet.setIndex, packet.fromIndex
        ) ?: return
        val purification = PurificationLinkManager.getStore(player) ?: return
        // Obtain the player's PC directly from storage; the player may not be linked to a PC block
        val pc = Cobblemon.storage.getPC(player)

        // Retrieval to an empty PC slot remains available when chamber deposits are disabled.
        val allowSwap = GameplayTuningConfig.INSTANCE.chamberPurificationEnabled()
        val moved = PurificationTransfers.transfer(
            source = PurificationTransfers.slot(purification, from) {
                from.isShadow == ShadowAspectUtil.hasShadowAspect(it)
            },
            destination = PurificationTransfers.slot(pc, packet.pcPosition),
            allowSwap = allowSwap
        )
        if (moved) {
            purification.sendTo(player)
        } else if (pc.isValidPosition(packet.pcPosition) && pc[packet.pcPosition] != null) {
            val guidance = when {
                !allowSwap -> "message.shadowedhearts.chamber.swap_disabled"
                from.isShadow -> "message.shadowedhearts.chamber.swap_center"
                else -> "message.shadowedhearts.chamber.swap_support"
            }
            ToastPacket(
                title = Component.translatable("message.shadowedhearts.chamber.swap_rejected"),
                description = Component.translatable(guidance),
                icons = listOf(ModItems.PURIFICATION_PC_ITEM.get().defaultInstance),
                frameTexture = Toast.VANILLA_BACKGROUND_SPRITE,
                progress = -1F,
                progressColor = Toast.VANILLA_PROGRESS_COLOR,
                uuid = swapRejectedToastID,
                behaviour = ToastPacket.Behaviour.SHOW_OR_UPDATE,
                durationMs = 5000L
            ).sendToPlayer(player)
        }
    }
}
