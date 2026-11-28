package com.jayemceekay.shadowedhearts.network.purification.client

import com.cobblemon.mod.common.api.net.NetworkPacket
import com.cobblemon.mod.common.pokemon.Pokemon
import com.cobblemon.mod.common.util.DataKeys
import com.jayemceekay.shadowedhearts.Shadowedhearts
import com.jayemceekay.shadowedhearts.common.shadow.ShadowPokemonProperties
import net.minecraft.core.RegistryAccess
import net.minecraft.nbt.CompoundTag
import net.minecraft.nbt.NbtOps
import net.minecraft.network.RegistryFriendlyByteBuf
import net.minecraft.resources.ResourceLocation
import java.util.*

/**
 * Server -> Client: synchronize the contents of a PurificationChamberStore for a player.
 * Carries a compact list of occupied slots as (setIndex, slotIndex 0..4, pokemon NBT).
 */
class PurificationChamberSyncPacket(
    val storeID: UUID,
    val entries: List<Entry>
) : NetworkPacket<PurificationChamberSyncPacket> {
    override val id: ResourceLocation = ID

    data class Entry(val setIndex: Int, val slotIndex: Int, val pokemonNbt: CompoundTag) {
        constructor(setIndex: Int, slotIndex: Int, pokemon: Pokemon, registries: RegistryAccess) :
            this(setIndex, slotIndex, encodePokemon(pokemon, registries))

        fun decodePokemon(registries: RegistryAccess): Pokemon =
            Pokemon.CLIENT_CODEC.parse(registries.createSerializationContext(NbtOps.INSTANCE), pokemonNbt).orThrow
    }

    override fun encode(buffer: RegistryFriendlyByteBuf) {
        buffer.writeUUID(storeID)
        buffer.writeInt(entries.size)
        entries.forEach { e ->
            buffer.writeInt(e.setIndex)
            buffer.writeInt(e.slotIndex)
            buffer.writeNbt(e.pokemonNbt)
        }
    }

    companion object {
        val ID: ResourceLocation = ResourceLocation.fromNamespaceAndPath(Shadowedhearts.MOD_ID, "sync_purification_chamber")

        private fun encodePokemon(pokemon: Pokemon, registries: RegistryAccess): CompoundTag {
            val ops = registries.createSerializationContext(NbtOps.INSTANCE)
            val tag = Pokemon.CLIENT_CODEC.encodeStart(ops, pokemon).orThrow as CompoundTag
            // The client codec carries persistent data and aspects, but omits custom properties.
            // Older Shadows can keep their gauge only in those properties.
            if (pokemon.customProperties.isNotEmpty()) {
                val data = tag.getCompound(DataKeys.POKEMON_PERSISTENT_DATA).copy()
                ShadowPokemonProperties.writeHeartGaugeMirrors(pokemon, data)
                tag.put(DataKeys.POKEMON_PERSISTENT_DATA, data)
            }
            return tag
        }

        fun decode(buffer: RegistryFriendlyByteBuf): PurificationChamberSyncPacket {
            val store = buffer.readUUID()
            val count = buffer.readInt()
            val list = ArrayList<Entry>(count)
            repeat(count) {
                val setIdx = buffer.readInt()
                val slotIdx = buffer.readInt()
                val nbt = buffer.readNbt() ?: CompoundTag()
                list.add(Entry(setIdx, slotIdx, nbt))
            }
            return PurificationChamberSyncPacket(store, list)
        }
    }
}
