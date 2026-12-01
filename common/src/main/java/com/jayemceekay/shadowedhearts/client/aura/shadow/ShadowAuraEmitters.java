package com.jayemceekay.shadowedhearts.client.aura.shadow;

import com.cobblemon.mod.common.client.gui.summary.widgets.ModelWidget;
import com.cobblemon.mod.common.entity.pokemon.PokemonEntity;
import com.cobblemon.mod.common.pokemon.RenderablePokemon;
import com.jayemceekay.shadowedhearts.client.ClientEffects;
import com.jayemceekay.shadowedhearts.client.ModShaders;
import com.jayemceekay.shadowedhearts.client.particle.LuminousMoteEmitters;
import com.jayemceekay.shadowedhearts.config.ShadowedHeartsConfigs;
import com.jayemceekay.shadowedhearts.integration.accessories.SnagAccessoryBridgeHolder;
import com.jayemceekay.shadowedhearts.network.aura.AuraLifecyclePacket;
import com.jayemceekay.shadowedhearts.network.aura.AuraStatePacket;
import com.jayemceekay.shadowedhearts.registry.ModItems;
import com.jayemceekay.shadowedhearts.client.sound.LoopingSoundHandle;
import com.mojang.blaze3d.shaders.Uniform;
import com.mojang.blaze3d.systems.RenderSystem;
import com.mojang.blaze3d.vertex.PoseStack;
import net.minecraft.client.Camera;
import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.sounds.SoundSource;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.ShaderInstance;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.Entity;
import org.joml.Matrix4f;

import java.lang.ref.WeakReference;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;

/**
 * AuraEmitter system that attaches an aura instance to a Pokémon when it is sent out.
 * Rendering is driven by this system, not by the Pokémon's own renderer.
 */
public final class ShadowAuraEmitters {
    private ShadowAuraEmitters() {
    }

    private static final Map<Integer, AuraInstance> ACTIVE = new ConcurrentHashMap<>();
    private static ClientLevel clientLevel;

    /** World ownership is checked on ticks as well as packets so title screens release old loops. */
    public static void onClientTick(Minecraft minecraft) {
        syncWorld(minecraft);
        if (clientLevel == null) return;
        long now = clientLevel.getGameTime();
        boolean enabled = ShadowedHeartsConfigs.getInstance().getClientConfig().enableShadowAura();
        ACTIVE.entrySet().removeIf(entry -> {
            AuraInstance aura = entry.getValue();
            if (aura.isExpired(now)) {
                aura.stopSound();
                if (!enabled || aura.bodySmokeFade(ShadowPokemonAuraSystem.worldSmokeTickForFrame(now), 0f) <= 0f) return true;
                Entity owner = aura.getEntity();
                return owner == null || owner != clientLevel.getEntity(entry.getKey())
                        || !ClientEffects.signatureBodyHaze() || !ClientEffects.auraVisible();
            }
            // Accessibility settings may hide only the visuals.
            if (enabled) aura.updateSound();
            else aura.stopSound();
            return false;
        });
    }

    private static void syncWorld(Minecraft minecraft) {
        if (minecraft.level != clientLevel) {
            ShadowPokemonAuraSystem.clear();
            ACTIVE.values().forEach(AuraInstance::stopSound);
            ACTIVE.clear();
            clientLevel = minecraft.level;
        }
    }


    /**
     * Keep server state current even while the client has aura presentation disabled.
     */
    public static void receiveState(AuraStatePacket pkt) {
        var mc = Minecraft.getInstance();
        if (mc == null || mc.level == null) return;
        syncWorld(mc);
        AuraInstance inst = ACTIVE.getOrDefault(pkt.getEntityId(), null);
        if (inst == null) {
            return;
        }
        // ID reuse guard: ensure the entity UUID matches the instance's UUID; otherwise, ignore this state
        Entity cur = mc.level.getEntity(pkt.getEntityId());
        UUID curUuid = (cur != null) ? cur.getUUID() : null;
        if (inst.entityUuid != null && curUuid != null && !inst.entityUuid.equals(curUuid)) {
            return;
        }
        // Enforce ordering by server tick; ignore stale or duplicate packets
        if (pkt.getServerTick() <= inst.lastServerTick) {
            return;
        }
        inst.lastServerTick = pkt.getServerTick();
        // Update server-authoritative transform and bounding box
        // Teleport/jump snap: if movement between last and new is too large, snap to new to avoid long lerps
        double ddx = pkt.getX() - inst.x;
        double ddy = pkt.getY() - inst.y;
        double ddz = pkt.getZ() - inst.z;
        double dist2 = ddx * ddx + ddy * ddy + ddz * ddz;
        if (dist2 > TELEPORT_SNAP_DIST2) {
            inst.lastX = pkt.getX();
            inst.lastY = pkt.getY();
            inst.lastZ = pkt.getZ();
        } else {
            inst.lastX = inst.x;
            inst.lastY = inst.y;
            inst.lastZ = inst.z;
        }
        inst.x = pkt.getX();
        inst.y = pkt.getY();
        inst.z = pkt.getZ();
        inst.lastDeltaX = pkt.getDx();
        inst.lastDeltaY = pkt.getDy();
        inst.lastDeltaZ = pkt.getDz();
        // Smooth bbox and corruption by tracking previous values for interpolation
        inst.prevBbW = inst.lastBbW;
        inst.prevBbH = inst.lastBbH;
        inst.prevBbSize = inst.lastBbSize;
        inst.prevCorruption = inst.lastCorruption;
        inst.lastBbW = pkt.getBbw();
        inst.lastBbH = pkt.getBbh();
        inst.lastBbSize = pkt.getBbs();
        inst.lastCorruption = pkt.getCorruption();
    }

    /**
     * Called by networking handler when a lifecycle update arrives.
     */
    public static void receiveLifecycle(AuraLifecyclePacket pkt) {
        var mc = Minecraft.getInstance();
        if (mc == null || mc.level == null) return;
        syncWorld(mc);
        long now = mc.level.getGameTime();
        switch (pkt.getAction()) {
            case START -> {
                Entity ent = mc.level.getEntity(pkt.getEntityId());
                UUID newUuid = (ent != null) ? ent.getUUID() : null;
                if (newUuid != null) {
                    for (Map.Entry<Integer, AuraInstance> e : ACTIVE.entrySet()) {
                        AuraInstance ai = e.getValue();
                        if (ai != null && newUuid.equals(ai.entityUuid) && e.getKey() != pkt.getEntityId()) {
                            if (ACTIVE.remove(e.getKey(), ai)) {
                                ai.stopSound();
                                ShadowPokemonAuraSystem.onPokemonDespawn(e.getKey());
                                LuminousMoteEmitters.stopEmission(e.getKey());
                            }
                        }
                    }
                    // The send-out broadcast and tracking sync can both reach the same viewer.
                    AuraInstance current = ACTIVE.get(pkt.getEntityId());
                    if (pkt.getSustainOverride() == AuraLifecyclePacket.PERSISTENT_SUSTAIN_TICKS
                            && current != null && current.sustainTicks == AuraLifecyclePacket.PERSISTENT_SUSTAIN_TICKS
                            && current.getEntity() == ent && newUuid.equals(current.entityUuid)
                            && current.emission == Emission.ACTIVE && !current.isExpired(now)) return;
                }
                int sustainTicks = pkt.getSustainOverride() > 0 ? pkt.getSustainOverride() : DEFAULT_SUSTAIN_TICKS;
                AuraInstance previous = ACTIVE.put(pkt.getEntityId(), new AuraInstance(pkt.getEntityId(), ent,
                        now, FADE_IN, sustainTicks, FADE_OUT, pkt.getX(), pkt.getY(), pkt.getZ(),
                        pkt.getDx(), pkt.getDy(), pkt.getDz(), pkt.getBbw(), pkt.getBbh() * pkt.getHeightMultiplier(),
                        pkt.getBbs(), pkt.getCorruption()));
                if (previous != null) {
                    previous.stopSound();
                    ShadowPokemonAuraSystem.onPokemonDespawn(pkt.getEntityId());
                }
            }
            case FADE_OUT -> {
                boolean onModel = pkt.getFadeOnModel();
                if (!onModel) ShadowPokemonAuraSystem.onPokemonDespawn(pkt.getEntityId());
                LuminousMoteEmitters.stopEmission(pkt.getEntityId());
                ACTIVE.computeIfPresent(pkt.getEntityId(), (id, inst) -> {
                    inst.beginFadeOut(now, pkt.getOutTicks(), onModel);
                    return inst;
                });
            }
            default -> {
            }
        }
    }

    // START packets without an explicit sustain use the legacy three-minute duration.
    private static final int FADE_IN = 10;
    private static final int DEFAULT_SUSTAIN_TICKS = 3600;
    private static final int FADE_OUT = 10;
    // If a position update jumps farther than this squared distance, snap to avoid long lerp streaks
    private static final double TELEPORT_SNAP_DIST2 = 36.0; // 6 blocks squared

    public static void init() {
        // Server is authoritative for aura lifecycle now. Client no longer subscribes to Cobblemon send/recall events.
    }

    public static void onPokemonDespawn(Entity entity) {
        if (!(entity instanceof PokemonEntity)) return;
        AuraInstance instance = ACTIVE.get(entity.getId());
        if (instance != null && instance.entityUuid != null
                && !instance.entityUuid.equals(entity.getUUID())) return;
        Entity owner = instance == null ? null : instance.getEntity();
        if (owner != null && owner != entity) return;
        onPokemonDespawn(entity.getId());
    }

    public static void onPokemonDespawn(int entityId) {
        // Start a quick fade-out if we still have an instance; if missing, nothing to do
        var mc = Minecraft.getInstance();
        ShadowPokemonAuraSystem.onPokemonDespawn(entityId);
        LuminousMoteEmitters.stopEmission(entityId);
        long now = (mc != null && mc.level != null) ? mc.level.getGameTime() : 0L;
        ACTIVE.computeIfPresent(entityId, (id, inst) -> {
            inst.stopSound();
            inst.beginFadeOut(now, 10, false);
            return inst;
        });
    }

    public static float getFboAuraMaskStrength(PokemonEntity entity) {
        AuraInstance aura = visibleModelAura(entity);
        if (aura == null) return 0f;
        var mc = Minecraft.getInstance();
        return aura.maskStrength(aura.fadeFactor(mc.level.getGameTime()), mc.getTimer().getGameTimeDeltaPartialTick(true));
    }

    static AuraInstance visibleModelAura(PokemonEntity entity) {
        if (entity == null || !com.jayemceekay.shadowedhearts.client.ClientEffects.auraVisible()) {
            return null;
        }

        var mc = Minecraft.getInstance();
        if (mc == null || mc.level == null) {
            return null;
        }

        AuraInstance inst = ACTIVE.get(entity.getId());
        if (inst == null || !inst.canFollowModel(entity)) {
            return null;
        }

        // Removing the shard also removes its reader exemption. Finish the haze that was already visible.
        if (inst.fadingOnModel()) return inst;
        boolean auraReaderRequired = ShadowedHeartsConfigs.getInstance().getShadowConfig().auraReaderRequiredForAura();
        if (auraReaderRequired && !SnagAccessoryBridgeHolder.INSTANCE.isAuraReaderEquipped(mc.player)) {
            if (!entity.getPokemon().cosmeticItem().is(ModItems.SHADOW_SHARD.get())) {
                return null;
            }
        }

        return inst;
    }

    /** Compatibility entry point; GUI preview layout is owned by {@link ShadowPokemonAuraGuiRenderer}. */
    public static void renderInSummaryGUI(GuiGraphics context,
                                          MultiBufferSource bufferSource,
                                          float corruption,
                                          float partialTicks,
                                          RenderablePokemon pokemon,
                                          ModelWidget widget,
                                          ShadowPokemonAuraSystem.PreviewInstance previewAura) {
        ShadowPokemonAuraGuiRenderer.renderInSummaryGUI(
                context, bufferSource, corruption, partialTicks, pokemon, widget, previewAura);
    }

    /** Compatibility entry point; GUI preview layout is owned by {@link ShadowPokemonAuraGuiRenderer}. */
    public static void renderInPcGUI(GuiGraphics context,
                                     MultiBufferSource bufferSource,
                                     float corruption,
                                     float partialTicks,
                                     RenderablePokemon pokemon,
                                     ModelWidget widget,
                                     ShadowPokemonAuraSystem.PreviewInstance previewAura) {
        ShadowPokemonAuraGuiRenderer.renderInPcGUI(
                context, bufferSource, corruption, partialTicks, pokemon, widget, previewAura);
    }

    /** Compatibility entry point; GUI preview layout is owned by {@link ShadowPokemonAuraGuiRenderer}. */
    public static void renderInPurificationGUI(GuiGraphics context,
                                               PoseStack matrices,
                                               MultiBufferSource bufferSource,
                                               float corruption,
                                               float partialTicks,
                                               RenderablePokemon pokemon,
                                               com.cobblemon.mod.common.client.render.models.blockbench.PosableState state,
                                               float x, float y, float width, float height,
                                               ShadowPokemonAuraSystem.PreviewInstance previewAura) {
        ShadowPokemonAuraGuiRenderer.renderInPurificationGUI(
                context, matrices, bufferSource, corruption, partialTicks, pokemon, state,
                x, y, width, height, previewAura);
    }

    public static void onRender(Camera camera, float partialTicks) {
        if (!com.jayemceekay.shadowedhearts.client.ClientEffects.auraVisible()) return;
        var mc = Minecraft.getInstance();
        if (mc == null || mc.level == null) return;

        //xd aura not implemented yet
        boolean useXd = false;
        var activeShader = useXd ? ModShaders.SHADOW_AURA_XD_CYLINDER : ModShaders.SHADOW_AURA_FOG_CYLINDER;
        var activeUniforms = useXd ? ModShaders.SHADOW_AURA_XD_CYLINDER_UNIFORMS : ModShaders.SHADOW_AURA_FOG_CYLINDER_UNIFORMS;

        // Cache per-frame matrices for the retained shader uniform setup
        Matrix4f view = RenderSystem.getModelViewMatrix();
        Matrix4f proj = RenderSystem.getProjectionMatrix();
        Matrix4f invView = new Matrix4f(view).invert();
        Matrix4f invProj = new Matrix4f(proj).invert();
        long now = mc.level.getGameTime();

        boolean auraReaderRequired = ShadowedHeartsConfigs.getInstance().getShadowConfig().auraReaderRequiredForAura();
        boolean hasAuraReader = auraReaderRequired && SnagAccessoryBridgeHolder.INSTANCE.isAuraReaderEquipped(mc.player);

        // Hoist per-frame uniforms (view/proj/inverses, time) out of the per-instance loop
        var shFrame = activeShader;
        var uuFrame = activeUniforms;
        float timeValFrame = (System.currentTimeMillis() % 100000) / 1000.0f * 2.0f;
        if (shFrame != null) {
            RenderSystem.setShader(() -> shFrame);
            if (uuFrame != null) {
                if (uuFrame.uView() != null) uuFrame.uView().set(view);
                if (uuFrame.uProj() != null) uuFrame.uProj().set(proj);
                if (uuFrame.uInvView() != null) uuFrame.uInvView().set(invView);
                if (uuFrame.uInvProj() != null) uuFrame.uInvProj().set(invProj);
                if (uuFrame.uTime() != null) uuFrame.uTime().set(timeValFrame);
            } else {
                setMat4(shFrame, "uView", view);
                setMat4(shFrame, "uProj", proj);
                shFrame.safeGetUniform("uInvView").set(invView);
                shFrame.safeGetUniform("uInvProj").set(invProj);
                set1f(shFrame, "uTime", timeValFrame);
            }
        }

        for (Map.Entry<Integer, AuraInstance> en : ACTIVE.entrySet()) {
            AuraInstance inst = en.getValue();
            if (inst == null) {
                ACTIVE.remove(en.getKey());
                continue;
            }
            if (inst.emission != Emission.ACTIVE || inst.isExpired(now)) continue;


            if (!(mc.level.getEntity(inst.entityId) instanceof PokemonEntity pokemon) || !inst.canFollowModel(pokemon)) continue;
            double ix = Mth.lerp(partialTicks, pokemon.xOld, pokemon.getX());
            double iy = Mth.lerp(partialTicks, pokemon.yOld, pokemon.getY());
            double iz = Mth.lerp(partialTicks, pokemon.zOld, pokemon.getZ());
            float fade = inst.fadeFactor(now);
            // Interpolate corruption
            float corruption = Mth.lerp(partialTicks, inst.prevCorruption, inst.lastCorruption);

            // Debug handling: if not debugging, completely skip when invisible; otherwise, proceed so the trail can render
            boolean hasVisibility = fade > 0.001f && corruption > 0.01f;
            if (!hasVisibility) continue;

            if (auraReaderRequired && !hasAuraReader && !pokemon.getPokemon().cosmeticItem().is(ModItems.SHADOW_SHARD.get())) continue;

            float entityHeight = Math.max(0.1f, Mth.lerp(partialTicks, inst.prevBbH, inst.lastBbH));
            float radius = Math.max(0.25f, Mth.lerp(partialTicks, (float) inst.prevBbSize, (float) inst.lastBbSize));
            ShadowPokemonAuraSystem.observe(pokemon, ix, iy, iz, radius, entityHeight, fade, corruption, partialTicks);
        }
    }

    private enum Emission { ACTIVE, FADING_ON_MODEL, DETACHED }

    public static final class AuraInstance {
        private final long startTick;
        private final int fadeInTicks;
        private final int sustainTicks;
        private int fadeOutTicks;
        private Emission emission = Emission.ACTIVE;
        private long fadeOutStarted;
        private float fadeOutStartStrength;
        private double bodySmokeUntil = Double.NEGATIVE_INFINITY;

        // Entity reference for client-side interpolation
        private int entityId;
        private WeakReference<Entity> entityRef;
        private UUID entityUuid;
        private final LoopingSoundHandle<ShadowAuraSoundInstance> sound = new LoopingSoundHandle<>();

        // Cached transform/state updated from server (used as fallback/smoothing for size & corruption)
        public double x, y, z;
        double lastX, lastY, lastZ;
        double lastDeltaX, lastDeltaY, lastDeltaZ;
        float lastBbH, lastBbW;
        float prevBbH, prevBbW;
        double lastBbSize;
        double prevBbSize;
        float lastCorruption = 1.0f;
        float prevCorruption = 1.0f;
        long lastServerTick = -1L;
        private long lastDetectedTick = -1L;


        AuraInstance(int entityId, Entity ent, long startTick, int fadeInTicks, int sustainTicks, int fadeOutTicks, double x, double y, double z, double dx, double dy, double dz, float bbw, float bbh, double bbs, float lastCorruption) {
            this.entityId = entityId;
            this.entityRef = new WeakReference<>(ent);
            this.entityUuid = (ent != null) ? ent.getUUID() : null;
            this.startTick = startTick;
            this.fadeInTicks = Math.max(1, fadeInTicks);
            this.sustainTicks = Math.max(0, sustainTicks);
            this.fadeOutTicks = Math.max(1, fadeOutTicks);
            this.x = x;
            this.y = y;
            this.z = z;
            this.lastX = x;
            this.lastY = y;
            this.lastZ = z;
            this.lastDeltaX = dx;
            this.lastDeltaY = dy;
            this.lastDeltaZ = dz;
            this.lastBbH = bbh;
            this.prevBbH = bbh;
            this.lastBbW = bbw;
            this.prevBbW = bbw;
            this.lastBbSize = bbs;
            this.prevBbSize = bbs;
            this.lastCorruption = lastCorruption;
            this.prevCorruption = lastCorruption;
        }

        public Entity getEntity() {
            return (entityRef != null) ? entityRef.get() : null;
        }

        boolean canFollowModel(PokemonEntity pokemon) {
            if (emission == Emission.DETACHED || (entityUuid != null && !entityUuid.equals(pokemon.getUUID()))) return false;
            // Cobblemon begins shrinking before the authoritative FADE_OUT arrives.
            // Release this pose now; the already-emitted puffs finish their own simulation.
            if (!pokemon.isAlive() || pokemon.getBeamMode() == 3) {
                ShadowPokemonAuraSystem.onPokemonDespawn(entityId);
                return false;
            }
            if (entityUuid == null) {
                entityUuid = pokemon.getUUID();
                entityRef = new WeakReference<>(pokemon);
            }
            return true;
        }

        public void updateSound() {
            if (emission != Emission.ACTIVE && sound.sound() == null) return;
            var mc = Minecraft.getInstance();
            if (mc == null || mc.level == null || mc.isPaused()) return;

            boolean auraReaderRequired = ShadowedHeartsConfigs.getInstance().getShadowConfig().auraReaderRequiredForAura();
            boolean hasAuraReader = auraReaderRequired && SnagAccessoryBridgeHolder.INSTANCE.isAuraReaderEquipped(mc.player);

            if (auraReaderRequired && !hasAuraReader) {
                stopSound();
                return;
            }

            boolean audible = mc.options.getSoundSourceVolume(SoundSource.MASTER) > 0
                    && mc.options.getSoundSourceVolume(SoundSource.NEUTRAL) > 0
                    && ShadowedHeartsConfigs.getInstance().getClientConfig().soundConfig().shadowAuraLoopVolume() > 0;
            // Allow an existing loop to finish fading, but never restart it during fade-out.
            if (emission != Emission.ACTIVE && audible) return;
            sound.update(mc.level.getGameTime(), audible, () -> new ShadowAuraSoundInstance(this),
                    instance -> !instance.isStopped() && mc.getSoundManager().isActive(instance),
                    mc.getSoundManager()::play, AuraInstance::disposeSound);
        }

        public void stopSound() {
            sound.stop(AuraInstance::disposeSound);
        }

        private static void disposeSound(ShadowAuraSoundInstance sound) {
            sound.stopSound();
            Minecraft.getInstance().getSoundManager().stop(sound);
        }

        void beginFadeOut(long now, int outTicks, boolean onModel) {
            if (emission == Emission.ACTIVE) {
                fadeOutStartStrength = fadeFactor(now);
                fadeOutStarted = now;
                fadeOutTicks = Math.max(1, outTicks);
                emission = onModel ? Emission.FADING_ON_MODEL : Emission.DETACHED;
            } else if (!onModel) {
                emission = Emission.DETACHED;
            }
            clearBodySmoke();
        }

        boolean fadingOnModel() {
            return emission == Emission.FADING_ON_MODEL;
        }

        private float remainingFade(long now, float partialTicks) {
            return Mth.clamp(1f - ((now - fadeOutStarted) + partialTicks) / fadeOutTicks, 0f, 1f);
        }

        void clearBodySmoke() {
            bodySmokeUntil = Double.NEGATIVE_INFINITY;
        }

        // A weak puff born late in the reveal contributes a shorter, fainter body fade.
        // Store one deadline per source so rendering the tail never has to scan live puffs.
        void recordBodySmoke(long gameTime, long smokeTick, int lifetime) {
            if (emission == Emission.ACTIVE && lifetime > 0) {
                bodySmokeUntil = Math.max(bodySmokeUntil, smokeTick + lifetime * (double) fadeFactor(gameTime));
            }
        }

        float bodySmokeFade(long smokeTick, float partialTicks) {
            float remaining = (float) (bodySmokeUntil - smokeTick - partialTicks);
            float fraction = Mth.clamp(remaining / ShadowPokemonAuraSystem.MAX_SIGNATURE_SMOKE_LIFETIME, 0f, 1f);
            return fraction * fraction;
        }

        float modelMaskStrength(long now, long smokeTick, float partialTicks) {
            if (fadingOnModel()) {
                return maskStrength(fadeOutStartStrength, partialTicks) * remainingFade(now, partialTicks);
            }
            return maskStrength(Math.max(fadeFactor(now), bodySmokeFade(smokeTick, partialTicks)), partialTicks);
        }

        float maskStrength(float fade, float partialTicks) {
            float corruption = Mth.lerp(partialTicks, prevCorruption, lastCorruption);
            if (fade <= 0.001f || corruption <= 0.01f) return 0f;
            return Mth.clamp(fade * (0.55f + corruption * 0.65f), 0f, 1f);
        }

        public boolean isExpired(long now) {
            if (emission != Emission.ACTIVE) return now - fadeOutStarted >= fadeOutTicks;
            long total = (long) fadeInTicks + (long) sustainTicks + (long) fadeOutTicks;
            boolean originalExpired = now - startTick >= total;
            if (originalExpired) {
                if (lastDetectedTick != -1L && now - lastDetectedTick < fadeOutTicks) return false;
                return true;
            }
            return false;
        }

        public float fadeFactor(long now) {
            if (emission != Emission.ACTIVE) return fadeOutStartStrength * remainingFade(now, 0f);
            float normalFade = 0f;
            long age = Math.max(0, now - startTick);
            long fi = this.fadeInTicks;
            long sus = this.sustainTicks;
            long fo = this.fadeOutTicks;
            if (age < fi) normalFade = (float) age / (float) fi;
            else {
                age -= fi;
                if (age < sus) normalFade = 1f;
                else {
                    age -= sus;
                    if (age < fo) normalFade = 1f - (float) age / (float) fo;
                }
            }

            float pulseFade = 0f;
            if (lastDetectedTick != -1L) {
                long pulseAge = now - lastDetectedTick;
                if (pulseAge < fo) {
                    pulseFade = 1.0f - (float) pulseAge / (float) fo;
                }
            }

            return Math.max(normalFade, pulseFade);
        }

        float getCorruption() {
            return lastCorruption;
        }
    }

    // --- small uniform helpers ---
    private static void set1f(ShaderInstance sh, String name, float v) {
        final Uniform u = sh.getUniform(name);
        if (u != null) u.set(v);
    }

    private static void setMat4(ShaderInstance sh, String name, Matrix4f m) {
        final Uniform u = sh.getUniform(name);
        if (u != null) u.set(m);
    }
}
