package com.jayemceekay.shadowedhearts.gametest;

import com.cobblemon.mod.common.Cobblemon;
import com.cobblemon.mod.common.api.pokemon.PokemonProperties;
import com.cobblemon.mod.common.client.settings.ServerSettings;
import com.cobblemon.mod.common.pokemon.Pokemon;
import com.cobblemon.mod.common.util.DataKeys;
import com.jayemceekay.shadowedhearts.client.storage.ClientPurificationStorage;
import com.jayemceekay.shadowedhearts.common.shadow.ShadowAspectUtil;
import com.jayemceekay.shadowedhearts.common.shadow.ShadowProgressionBuffers;
import com.jayemceekay.shadowedhearts.common.shadow.ShadowService;
import com.jayemceekay.shadowedhearts.network.purification.client.PurificationChamberSyncPacket;
import com.jayemceekay.shadowedhearts.storage.purification.PurificationChamberPosition;
import com.jayemceekay.shadowedhearts.storage.purification.PurificationChamberStore;
import io.netty.buffer.Unpooled;
import net.fabricmc.fabric.api.gametest.v1.FabricGameTest;
import net.minecraft.core.RegistryAccess;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.network.RegistryFriendlyByteBuf;

import java.util.List;
import java.util.UUID;

public final class PurificationChamberSyncGameTests implements FabricGameTest {
    @GameTest(template = EMPTY_STRUCTURE)
    public void purifiedCharmanderStaysVisibleAboveTheLocalLevelCap(GameTestHelper helper) {
        var registries = helper.getLevel().registryAccess();
        var chamber = new PurificationChamberStore(UUID.randomUUID());
        var center = new PurificationChamberPosition(2, 0, true);
        var client = new ClientPurificationStorage(chamber.getUuid());
        var centerSlot = new ClientPurificationStorage.PurificationPosition(0);
        var config = Cobblemon.INSTANCE.getConfig();
        int originalCap = config.getMaxPokemonLevel();
        int originalSyncedCap = ServerSettings.INSTANCE.getMaxPokemonLevel();
        try {
            config.setMaxPokemonLevel(100);
            ServerSettings.INSTANCE.setMaxPokemonLevel(100);
            Pokemon charmander = PokemonProperties.Companion.parse("charmander level=8").create();
            ShadowAspectUtil.setShadowAspect(charmander, true, false);
            ShadowAspectUtil.setHeartGaugeValue(charmander, 0, false);
            chamber.set(center, charmander);
            var before = chamber.snapshot(registries);

            ShadowProgressionBuffers.setBufferedExp(charmander,
                    charmander.getExperienceGroup().getExperience(9) - charmander.getExperience());
            ShadowService.fullyPurify(charmander, null);
            helper.assertTrue(charmander.getLevel() == 9 && !ShadowAspectUtil.hasShadowAspect(charmander),
                    "expected purification to raise Charmander above the reader's level cap");
            var after = chamber.snapshot(registries);

            // A remote client can have a lower local cap than the one advertised by the server.
            config.setMaxPokemonLevel(8);
            applyOverWire(before, client, registries);
            Pokemon ready = client.getAt(2, centerSlot);
            helper.assertTrue(ready != null && ShadowAspectUtil.isReadyForPurification(ready),
                    "the ready Shadow Pokemon should be visible before purification");
            applyOverWire(after, client, registries);
            Pokemon purified = client.getAt(2, centerSlot);
            helper.assertTrue(purified != null && purified.getUuid().equals(charmander.getUuid())
                            && !ShadowAspectUtil.hasShadowAspect(purified),
                    "the refreshed center must show the same, now purified, Charmander");
            helper.assertTrue(client.getDisplayLevel(purified) == 9,
                    "the chamber preview should show the level reached during purification");

            var reopened = new ClientPurificationStorage(chamber.getUuid());
            applyOverWire(after, reopened, registries);
            Pokemon visible = reopened.getAt(2, centerSlot);
            helper.assertTrue(visible != null && visible.getUuid().equals(charmander.getUuid())
                            && reopened.getDisplayLevel(visible) == 9,
                    "reopening the chamber must show Charmander without any cached copy");
        } finally {
            config.setMaxPokemonLevel(originalCap);
            ServerSettings.INSTANCE.setMaxPokemonLevel(originalSyncedCap);
        }
        helper.succeed();
    }

    @GameTest(template = EMPTY_STRUCTURE)
    public void aBrokenEntryKeepsOnlyItsMatchingCachedOccupant(GameTestHelper helper) {
        var registries = helper.getLevel().registryAccess();
        var chamber = new PurificationChamberStore(UUID.randomUUID());
        var client = new ClientPurificationStorage(chamber.getUuid());
        var support = new PurificationChamberPosition(0, 0, false);
        var slot = new ClientPurificationStorage.PurificationPosition(1);
        Pokemon eevee = PokemonProperties.Companion.parse("eevee").create();
        chamber.set(support, eevee);
        var original = chamber.snapshot(registries);
        applyOverWire(original, client, registries);
        Pokemon visible = client.getAt(0, slot);
        helper.assertTrue(visible != null && visible.getUuid().equals(eevee.getUuid()), "missing original support");

        var broken = original.getEntries().getFirst().getPokemonNbt().copy();
        broken.remove(DataKeys.POKEMON_SPECIES_IDENTIFIER);
        var incomplete = new PurificationChamberSyncPacket(chamber.getUuid(), List.of(
                new PurificationChamberSyncPacket.Entry(0, 1, broken)));
        applyOverWire(incomplete, client, registries);
        helper.assertTrue(client.getAt(0, slot) == visible, "an unreadable update hid the same support");

        broken.putUUID(DataKeys.POKEMON_UUID, UUID.randomUUID());
        applyOverWire(incomplete, client, registries);
        helper.assertTrue(client.getAt(0, slot) == null, "a replaced support was shown as the new occupant");
        helper.succeed();
    }

    private static void applyOverWire(PurificationChamberSyncPacket snapshot,
                                      ClientPurificationStorage client, RegistryAccess registries) {
        var buffer = new RegistryFriendlyByteBuf(Unpooled.buffer(), registries);
        try {
            snapshot.encode(buffer);
            client.applySnapshot(PurificationChamberSyncPacket.Companion.decode(buffer), registries);
        } finally {
            buffer.release();
        }
    }
}
