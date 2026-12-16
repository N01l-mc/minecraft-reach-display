package com.example.client;

import com.google.gson.Gson;
import net.fabricmc.api.ClientModInitializer;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientLifecycleEvents;
import net.fabricmc.fabric.api.client.keybinding.v1.KeyBindingHelper;
import net.fabricmc.fabric.api.client.rendering.v1.HudRenderCallback;
import net.minecraft.client.KeyMapping;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.input.KeyEvent;
import net.minecraft.network.chat.Component;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.Avatar;
import net.minecraft.world.entity.HumanoidArm;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.EntityHitResult;
import net.minecraft.world.phys.Vec3;
import org.lwjgl.glfw.GLFW;

import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Iterator;

public class TestModClient implements ClientModInitializer {
    private static final PvPOverlayConfig CONFIG = PvPOverlayConfig.load();
    private static final Gson SNAPSHOT_GSON = new Gson();

    private static double hitDistance = Double.NaN;
    private static double takenDistance = Double.NaN;

    private static HitAnalysis.Kind lastHitAnalysis;
    private static double lastHitCooldown = -1;
    private static long lastHitAnalysisTick = -1;
    private static HitAnalysisDisplay.Line hitAnalysisLineCache;
    private static long hitAnalysisLineTick = -1;
    private static net.minecraft.client.gui.Font hitAnalysisWidthFont;
    private static long hitAnalysisWidthTick = -1;
    private static int hitAnalysisWidth;

    private static double lastMissGap = Double.NaN;
    private static boolean lastGenericMiss = false;
    private static boolean lastAimMiss = false;
    private static double lastAimAngle = Double.NaN;
    private static long lastMissTick = -1;
    private static MissAnalysisDisplay.RenderLine missLineCache;
    private static long missLineTick = -1;
    private static net.minecraft.client.gui.Font missWidthFont;
    private static long missWidthTick = -1;
    private static int missWidth;

    private static Long jumpResetOffset;
    private static long hitDistanceTick=-1,takenDistanceTick=-1;

    private static boolean previousJumpDown = false;
    private static int previousHurtTime = 0;

    private static long clientTickCounter = 0L;
    private static long lastJumpResetUpdateTick = -1L;

    private static long lastEntityDamageTick = -1L;
    private static Player observedPlayer;
    private static Object observedLevel;

    private static final int ENTITY_DAMAGE_VALID_TICKS = 6;

    private static final ArrayDeque<Long> recentJumpTicks = new ArrayDeque<>();
    private static final ArrayDeque<Long> recentHurt9Ticks = new ArrayDeque<>();

    private static KeyMapping openConfigKey;
    private static final ThreadLocal<Avatar> RENDERED_AVATAR = new ThreadLocal<>();
    private static long pendingSaveTick = -1L;
    private static Object previousScreen;
    private static long widthCacheTick = -1L;
    private static long appearanceRevision=0, cachedAppearanceRevision=-1;
    private static long moduleCacheTick=-1;
    private static long distanceWidthTick=-1;
    private static net.minecraft.client.gui.Font distanceWidthFont;
    private static final java.util.Map<String,Integer> distanceWidths=new java.util.HashMap<>();
    private static final java.util.Map<String,MissAnalysisDisplay.RenderLine> moduleCache=new java.util.HashMap<>();
    private static net.minecraft.client.gui.Font widthCacheFont;
    private static int widthCacheValue;

    @Override
    public void onInitializeClient() {
        openConfigKey = KeyBindingHelper.registerKeyBinding(new KeyMapping(
                "key.pvp-overlay.open_config",
                GLFW.GLFW_KEY_O,
                KeyMapping.Category.MISC
        ));

        ClientTickEvents.END_CLIENT_TICK.register(client -> {
            clientTickCounter++;

            while (openConfigKey.consumeClick()) {
                if (client.screen == null) {
                    client.setScreen(new PvPOverlayConfigScreen());
                }
            }

            updateJumpReset(client);
            expireHitAnalysis();
            expireMissAnalysis();
            expireDistances();
            if (pendingSaveTick >= 0 && (clientTickCounter >= pendingSaveTick ||
                    previousScreen != client.screen)) {
                flushPendingConfigSave();
            }
            previousScreen = client.screen;
        });

        ClientLifecycleEvents.CLIENT_STOPPING.register(client -> flushPendingConfigSave());

        HudRenderCallback.EVENT.register((graphics, tickDelta) -> {
            if (!CONFIG.overlayEnabled) {
                return;
            }

            Minecraft minecraft = Minecraft.getInstance();
            if (!(minecraft.screen instanceof PvPOverlayPositionScreen)) {
                drawOverlay(graphics, minecraft, false);
            }
        });
    }

    public static void withMainHandRenderScope(Avatar avatar, Runnable render) {
        Minecraft minecraft = Minecraft.getInstance();
        Avatar previous = RENDERED_AVATAR.get();
        boolean override = getForcedOtherPlayerMainHandArm() != null
                && avatar instanceof Player
                && minecraft.player != null
                && avatar != minecraft.player
                && minecraft.level != null
                && avatar.level() == minecraft.level;
        try {
            if (override) {
                RENDERED_AVATAR.set(avatar);
            } else {
                RENDERED_AVATAR.remove();
            }
            render.run();
        } finally {
            if (previous == null) {
                RENDERED_AVATAR.remove();
            } else {
                RENDERED_AVATAR.set(previous);
            }
        }
    }

    public static HumanoidArm getRenderMainHandOverride(Avatar avatar) {
        return RENDERED_AVATAR.get() == avatar ? getForcedOtherPlayerMainHandArm() : null;
    }

    private static void synchronizeCombatSession(Minecraft minecraft) {
        if (observedPlayer == minecraft.player && observedLevel == minecraft.level) {
            return;
        }

        observedPlayer = minecraft.player;
        observedLevel = minecraft.level;
        previousJumpDown = minecraft.player != null && minecraft.options.keyJump.isDown();
        previousHurtTime = 0;
        clearJumpResetState();
        clearHitAnalysisState();
        clearMissResult();
        MissAnalysisHooks.clear();
        hitDistance = Double.NaN;
        takenDistance = Double.NaN;
        hitDistanceTick=takenDistanceTick=-1;
    }

    private static void clearJumpResetState() {
        lastEntityDamageTick = -1L;
        recentJumpTicks.clear();
        recentHurt9Ticks.clear();
        lastJumpResetUpdateTick = -1L;
        jumpResetOffset=null;moduleCache.clear();
    }

    private static void updateJumpReset(Minecraft minecraft) {
        synchronizeCombatSession(minecraft);
        if (minecraft.player == null || minecraft.level == null) {
            return;
        }

        boolean jumpDown = minecraft.options.keyJump.isDown();
        int hurtTime = minecraft.player.hurtTime;

        if (!CONFIG.showJumpReset || minecraft.screen != null) {
            recentJumpTicks.clear();
            recentHurt9Ticks.clear();
            lastEntityDamageTick = -1L;
        } else {
            pruneOldJumpResetTicks();

            if (jumpDown && !previousJumpDown) {
                recentJumpTicks.addLast(clientTickCounter);
            }

            if (hurtTime == 9 && previousHurtTime != 9) {
                if (isJumpResetSprintRequirementMet(minecraft.player) && wasRecentlyDamagedByEntity()) {
                    recentHurt9Ticks.addLast(clientTickCounter);
                }
                lastEntityDamageTick = -1L;
            }

            // Collect both events before matching, so a same-tick match has priority.
            tryPairJumpReset();
        }

        previousJumpDown = jumpDown;
        previousHurtTime = hurtTime;

        if (lastJumpResetUpdateTick >= 0 &&
                clientTickCounter - lastJumpResetUpdateTick >= CONFIG.jumpResetDisplayTicks) {
            lastJumpResetUpdateTick = -1L;
            jumpResetOffset=null;moduleCache.clear();
        }
    }

    private static boolean isJumpResetSprintRequirementMet(Player player) {
        return !CONFIG.jumpResetRequireSprint || player.isSprinting();
    }

    private static boolean wasRecentlyDamagedByEntity() {
        return lastEntityDamageTick >= 0 &&
                clientTickCounter - lastEntityDamageTick <= ENTITY_DAMAGE_VALID_TICKS;
    }

    private static void tryPairJumpReset() {
        if (recentJumpTicks.isEmpty() || recentHurt9Ticks.isEmpty()) {
            return;
        }

        int maxWindowTicks = CONFIG.jumpResetPairWindowTicks;

        Long bestJumpTick = null;
        Long bestHurtTick = null;
        long bestAbsDiff = Long.MAX_VALUE;

        for (Long jumpTick : recentJumpTicks) {
            for (Long hurtTick : recentHurt9Ticks) {
                long diff = jumpTick - hurtTick;
                long absDiff = Math.abs(diff);

                if (absDiff <= maxWindowTicks && absDiff < bestAbsDiff) {
                    bestAbsDiff = absDiff;
                    bestJumpTick = jumpTick;
                    bestHurtTick = hurtTick;
                }
            }
        }

        if (bestJumpTick == null || bestHurtTick == null) {
            return;
        }

        recentJumpTicks.remove(bestJumpTick);
        recentHurt9Ticks.remove(bestHurtTick);

        long diffTicks = bestJumpTick - bestHurtTick;
        setJumpResetResult(diffTicks);
    }

    private static void setJumpResetResult(long diffTicks) {
        lastJumpResetUpdateTick = clientTickCounter;

        jumpResetOffset=diffTicks;moduleCache.clear();
    }

    private static void pruneOldJumpResetTicks() {
        long maxAge = CONFIG.jumpResetPairWindowTicks;

        pruneDequeOlderThan(recentJumpTicks, clientTickCounter - maxAge);
        pruneDequeOlderThan(recentHurt9Ticks, clientTickCounter - maxAge);
    }

    private static void pruneDequeOlderThan(ArrayDeque<Long> deque, long minAllowedTick) {
        Iterator<Long> iterator = deque.iterator();

        while (iterator.hasNext()) {
            long tick = iterator.next();

            if (tick < minAllowedTick) {
                iterator.remove();
            }
        }
    }

    public static boolean isOpenConfigKey(KeyEvent input) {
        return openConfigKey != null && openConfigKey.matches(input);
    }

    public static void recordOutgoingHit(Player player, Entity target) {
        Minecraft minecraft = Minecraft.getInstance();

        if (minecraft.player == null || player != minecraft.player) {
            return;
        }

        synchronizeCombatSession(minecraft);

        if (!(minecraft.hitResult instanceof EntityHitResult entityHitResult)) {
            return;
        }

        if (entityHitResult.getEntity() != target) {
            return;
        }

        Vec3 eyePosition = player.getEyePosition();
        Vec3 hitPosition = entityHitResult.getLocation();

        double distance = eyePosition.distanceTo(hitPosition);

        setHitDistance(distance);
    }

    /** Local special-weapon ray or damage-event distance estimate. */
    public static void recordSpecialHitDistance(Player player, double distance) {
        Minecraft minecraft = Minecraft.getInstance();
        if (!minecraft.isSameThread() || minecraft.level == null || minecraft.player != player
                || !CONFIG.overlayEnabled || !CONFIG.showHit || !Double.isFinite(distance) || distance < 0) return;
        synchronizeCombatSession(minecraft);
        setHitDistance(distance);
    }

    public static void recordIncomingHit(Player hurtEntity, DamageSource damageSource) {
        Minecraft minecraft = Minecraft.getInstance();

        if (minecraft.player == null || hurtEntity != minecraft.player) {
            return;
        }

        synchronizeCombatSession(minecraft);
        Entity attacker = damageSource.getEntity();

        // Environmental damage must invalidate an old entity-damage marker.
        lastEntityDamageTick = attacker != null ? clientTickCounter : -1L;

        if (attacker == null) {
            return;
        }

        Vec3 attackerEyes = attacker.getEyePosition();
        AABB myHitbox = minecraft.player.getBoundingBox();

        Vec3 closestPointOnMyHitbox = getClosestPointOnBox(attackerEyes, myHitbox);

        double distance = attackerEyes.distanceTo(closestPointOnMyHitbox);

        setTakenDistance(distance);
    }

    public static boolean isShowHitAnalysis() {
        return CONFIG.showHitAnalysis;
    }

    public static boolean isHitAnalysisActive() {
        return CONFIG.overlayEnabled && CONFIG.showHitAnalysis;
    }

    public static HitAnalysisSettings getHitAnalysisSettings() {
        return CONFIG.hitAnalysis;
    }

    public static void toggleShowHitAnalysis() {
        CONFIG.showHitAnalysis = !CONFIG.showHitAnalysis;
        clearHitAnalysisState();
        CONFIG.ensureEnabledModulesHaveGroups();
        saveConfig();
    }

    public static void hitAnalysisSettingsChanged() {
        CONFIG.hitAnalysis.repair();
        hitAnalysisLineCache = null;
        hitAnalysisWidthFont = null;
        expireHitAnalysis();
        scheduleConfigSave();
    }

    public static void resetHitAnalysisSettings() {
        CONFIG.hitAnalysis = new HitAnalysisSettings();
        hitAnalysisSettingsChanged();
        saveConfig();
    }

    public static void recordHitAnalysis(HitAnalysis.Kind kind, float cooldownScale) {
        Minecraft client = Minecraft.getInstance();
        if (!client.isSameThread() || client.player == null || client.level == null
                || !isHitAnalysisActive() || kind == null) return;
        synchronizeCombatSession(client);
        moduleCache.clear();
        lastHitAnalysis = kind;
        lastHitCooldown = Float.isFinite(cooldownScale)
                ? Math.max(0.0, Math.min(100.0, (double) cooldownScale * 100.0)) : -1;
        lastHitAnalysisTick = clientTickCounter;
        hitAnalysisLineCache = null;
    }

    private static void clearHitAnalysisState() {
        moduleCache.clear();
        lastHitAnalysis = null;
        lastHitCooldown = -1;
        lastHitAnalysisTick = -1;
        hitAnalysisLineCache = null;
        HitAnalysisHooks.clear();
    }

    private static void expireHitAnalysis() {
        if (lastHitAnalysisTick >= 0
                && clientTickCounter - lastHitAnalysisTick >= CONFIG.hitAnalysis.displayTicks) {
            clearHitAnalysisState();
        }
    }

    private static HitAnalysisDisplay.Line getHitAnalysisLine() {
        if (hitAnalysisLineCache == null || clientTickCounter - hitAnalysisLineTick >= 20) {
            hitAnalysisLineCache = HitAnalysisDisplay.line(CONFIG.hitAnalysis, lastHitAnalysis, lastHitCooldown);
            hitAnalysisLineTick = clientTickCounter;
        }
        return hitAnalysisLineCache;
    }

    private static int getHitAnalysisStableWidth(Minecraft minecraft) {
        if (hitAnalysisWidthFont != minecraft.font || clientTickCounter - hitAnalysisWidthTick >= 20) {
            hitAnalysisWidth = HitAnalysisDisplay.stableWidth(minecraft, CONFIG.hitAnalysis);
            hitAnalysisWidthFont = minecraft.font;
            hitAnalysisWidthTick = clientTickCounter;
        }
        return Math.max(hitAnalysisWidth, getHitAnalysisLine().width(minecraft));
    }

    public static boolean isShowMissAnalysis() {
        return CONFIG.showMissAnalysis;
    }

    public static boolean isMissAnalysisActive() {
        return CONFIG.overlayEnabled && CONFIG.showMissAnalysis;
    }

    public static MissAnalysisSettings getMissAnalysisSettings() {
        return CONFIG.missAnalysis;
    }

    public static void toggleShowMissAnalysis() {
        CONFIG.showMissAnalysis = !CONFIG.showMissAnalysis;
        clearMissResult();
        MissAnalysisHooks.clear();
        CONFIG.ensureEnabledModulesHaveGroups();
        saveConfig();
    }

    public static void missAnalysisSettingsChanged() {
        CONFIG.missAnalysis.repair();
        clearMissResult();
        missWidthFont = null;
        scheduleConfigSave();
    }

    public static void resetMissAnalysisSettings() {
        CONFIG.missAnalysis = new MissAnalysisSettings();
        missAnalysisSettingsChanged();
        saveConfig();
    }

    public static void recordMissAnalysis(double gap, boolean genericMiss) {
        recordMissResult(gap, genericMiss, false, Double.NaN);
    }

    public static void recordAimMiss(double gap, double angle) {
        recordMissResult(gap, false, true, angle);
    }

    private static void recordMissResult(double gap, boolean genericMiss, boolean aim, double angle) {
        Minecraft client = Minecraft.getInstance();
        if (!client.isSameThread() || client.player == null || client.level == null
                || !isMissAnalysisActive()) return;
        synchronizeCombatSession(client);
        moduleCache.clear();
        lastMissGap = gap;
        lastGenericMiss = genericMiss;
        lastAimMiss = aim;
        lastAimAngle = angle;
        lastMissTick = clientTickCounter;
        missLineCache = null;
    }

    public static void clearMissResult() {
        moduleCache.clear();
        lastMissGap = Double.NaN;
        lastGenericMiss = false;
        lastAimMiss = false;
        lastAimAngle = Double.NaN;
        lastMissTick = -1;
        missLineCache = null;
    }

    private static void expireMissAnalysis() {
        if (lastMissTick >= 0 && clientTickCounter - lastMissTick >= CONFIG.missAnalysis.displayTicks)
            clearMissResult();
    }

    private static MissAnalysisDisplay.RenderLine getMissAnalysisLine() {
        if (missLineCache == null || clientTickCounter - missLineTick >= 20) {
            missLineCache = lastAimMiss
                    ? MissAnalysisDisplay.renderAim(CONFIG.missAnalysis, lastMissGap, lastAimAngle)
                    : MissAnalysisDisplay.renderDistance(CONFIG.missAnalysis, lastMissGap, lastGenericMiss);
            missLineTick = clientTickCounter;
        }
        return missLineCache;
    }

    private static int getMissAnalysisStableWidth(Minecraft minecraft) {
        if (missWidthFont != minecraft.font || clientTickCounter - missWidthTick >= 20) {
            missWidth = MissAnalysisDisplay.stableWidth(minecraft, CONFIG.missAnalysis);
            missWidthFont = minecraft.font;
            missWidthTick = clientTickCounter;
        }
        return Math.max(missWidth, getMissAnalysisLine().width(minecraft));
    }

    public static PvPOverlayConfig getConfig(){return CONFIG;}
    public static JumpResetSettings getJumpResetSettings(){return CONFIG.jumpText;}
    public static void jumpTextChanged(){
        CONFIG.jumpText.repair();invalidateTextCaches();scheduleConfigSave();
    }
    public static void missTextChanged(){
        CONFIG.missAnalysis.repair();invalidateTextCaches();scheduleConfigSave();
    }
    public static void resetJumpText(){
        CONFIG.jumpText=new JumpResetSettings();
        CONFIG.jumpResetUnitMode=PvPOverlayConfig.DEFAULT_JUMP_RESET_UNIT_MODE;
        CONFIG.jumpResetShowTimingLabels=PvPOverlayConfig.DEFAULT_JUMP_RESET_SHOW_TIMING_LABELS;
        CONFIG.jumpResetPerfectColor=PvPOverlayConfig.DEFAULT_JUMP_RESET_PERFECT_COLOR;
        CONFIG.jumpResetEarlyColor=PvPOverlayConfig.DEFAULT_JUMP_RESET_EARLY_COLOR;
        CONFIG.jumpResetLateColor=PvPOverlayConfig.DEFAULT_JUMP_RESET_LATE_COLOR;
        jumpTextChanged();saveConfig();
    }
    public static void resetJumpSettings(){
        resetJumpText();
        CONFIG.jumpResetPairWindowTicks=PvPOverlayConfig.DEFAULT_JUMP_RESET_PAIR_WINDOW_TICKS;
        CONFIG.jumpResetDisplayTicks=PvPOverlayConfig.DEFAULT_JUMP_RESET_DISPLAY_TICKS;
        CONFIG.jumpResetRequireSprint=PvPOverlayConfig.DEFAULT_JUMP_RESET_REQUIRE_SPRINT;
        clearJumpResetState();saveConfig();
    }
    public static TextAppearance getAppearance(String id){
        return switch(id){
            case PvPOverlayConfig.MODULE_HIT -> CONFIG.hitDisplay.appearance;
            case PvPOverlayConfig.MODULE_TAKEN -> CONFIG.takenDisplay.appearance;
            case PvPOverlayConfig.MODULE_JUMP_RESET -> CONFIG.jumpText.appearance;
            case PvPOverlayConfig.MODULE_HIT_ANALYSIS -> CONFIG.hitAnalysis.appearance;
            case PvPOverlayConfig.MODULE_MISS_ANALYSIS,MissAnalysisSettings.AIM_DISPLAY_ID -> CONFIG.missAnalysis.appearance;
            default -> throw new IllegalArgumentException(id);
        };
    }
    private static void invalidateTextCaches(){
        appearanceRevision++;moduleCache.clear();distanceWidths.clear();widthCacheFont=null;hitAnalysisWidthFont=null;missWidthFont=null;
        hitAnalysisLineCache=null;missLineCache=null;
    }
    public static void resetHitText(){
        int duration=CONFIG.hitAnalysis.displayTicks;CONFIG.hitAnalysis=new HitAnalysisSettings();
        CONFIG.hitAnalysis.displayTicks=duration;hitAnalysisSettingsChanged();saveConfig();
    }
    public static void resetMissText(){
        MissAnalysisSettings m=CONFIG.missAnalysis;
        m.display=MissAnalysisSettings.defaultDisplay();m.resetAimText();m.appearance=new TextAppearance();
        m.genericLabel="";m.genericOwnColor=false;m.genericColor="#FF5555";m.distanceShowSign=true;
        missTextChanged();saveConfig();
    }

    public static boolean isOverlayEnabled() {
        return CONFIG.overlayEnabled;
    }

    public static boolean isShowHit() {
        return CONFIG.showHit;
    }

    public static boolean isShowTaken() {
        return CONFIG.showTaken;
    }

    public static boolean isShowJumpReset() {
        return CONFIG.showJumpReset;
    }

    public static boolean isJumpResetRequireSprint() {
        return CONFIG.jumpResetRequireSprint;
    }

    public static boolean isJumpResetShowTimingLabels() {
        return CONFIG.jumpResetShowTimingLabels;
    }

    public static int getJumpResetPairWindowTicks() {
        return CONFIG.jumpResetPairWindowTicks;
    }

    public static int getJumpResetDisplayTicks() {
        return CONFIG.jumpResetDisplayTicks;
    }

    public static Component getJumpResetUnitText() {
        return switch (CONFIG.jumpResetUnitMode) {
            case 1 -> Component.literal("ticks");
            case 2 -> Component.literal("Ticks");
            case 3 -> Component.translatable("state.pvp-overlay.none");
            case 4 -> Component.literal("t");
            case 5 -> Component.literal(CONFIG.jumpText.customUnit);
            default -> Component.literal("T");
        };
    }

    public static String getJumpResetPerfectColorHex() {
        return CONFIG.jumpResetPerfectColor;
    }

    public static String getJumpResetEarlyColorHex() {
        return CONFIG.jumpResetEarlyColor;
    }

    public static String getJumpResetLateColorHex() {
        return CONFIG.jumpResetLateColor;
    }

    public static void toggleOverlayEnabled() {
        CONFIG.overlayEnabled = !CONFIG.overlayEnabled;
        clearHitAnalysisState();
        clearMissResult();
        MissAnalysisHooks.clear();
        saveConfig();
    }

    public static void toggleShowHit() {
        CONFIG.showHit = !CONFIG.showHit;
        CONFIG.ensureEnabledModulesHaveGroups();
        saveConfig();
    }

    public static void toggleShowTaken() {
        CONFIG.showTaken = !CONFIG.showTaken;
        CONFIG.ensureEnabledModulesHaveGroups();
        saveConfig();
    }

    public static void toggleShowJumpReset() {
        CONFIG.showJumpReset = !CONFIG.showJumpReset;
        clearJumpResetState();
        CONFIG.ensureEnabledModulesHaveGroups();
        saveConfig();
    }

    public static void toggleJumpResetRequireSprint() {
        CONFIG.jumpResetRequireSprint = !CONFIG.jumpResetRequireSprint;
        clearJumpResetState();
        saveConfig();
    }

    public static void toggleJumpResetShowTimingLabels() {
        CONFIG.jumpResetShowTimingLabels = !CONFIG.jumpResetShowTimingLabels;
        jumpTextChanged();
    }

    public static void setJumpResetPairWindowTicks(int ticks) {
        CONFIG.jumpResetPairWindowTicks = clampInt(
                ticks,
                PvPOverlayConfig.MIN_JUMP_RESET_PAIR_WINDOW_TICKS,
                PvPOverlayConfig.MAX_JUMP_RESET_PAIR_WINDOW_TICKS
        );
        scheduleConfigSave();
    }

    public static void resetJumpResetPairWindowTicks() {
        setJumpResetPairWindowTicks(PvPOverlayConfig.DEFAULT_JUMP_RESET_PAIR_WINDOW_TICKS);
    }

    public static void setJumpResetDisplayTicks(int ticks) {
        CONFIG.jumpResetDisplayTicks = clampInt(
                ticks,
                PvPOverlayConfig.MIN_JUMP_RESET_DISPLAY_TICKS,
                PvPOverlayConfig.MAX_JUMP_RESET_DISPLAY_TICKS
        );
        scheduleConfigSave();
    }

    public static void resetJumpResetDisplayTicks() {
        setJumpResetDisplayTicks(PvPOverlayConfig.DEFAULT_JUMP_RESET_DISPLAY_TICKS);
    }

    public static void cycleJumpResetUnitMode() {
        CONFIG.jumpResetUnitMode = switch (CONFIG.jumpResetUnitMode) {
            case 3 -> 0;
            case 0 -> 4;
            case 4 -> 2;
            case 2 -> 1;
            case 1 -> 5;
            case 5 -> 3;
            default -> 0;
        };

        saveConfig();
    }

    public static void setJumpResetPerfectColorHex(String value) {
        CONFIG.jumpResetPerfectColor = PvPOverlayConfig.normalizeColorHex(
                value,
                PvPOverlayConfig.DEFAULT_JUMP_RESET_PERFECT_COLOR
        );
        scheduleConfigSave();
    }

    public static void setJumpResetEarlyColorHex(String value) {
        CONFIG.jumpResetEarlyColor = PvPOverlayConfig.normalizeColorHex(
                value,
                PvPOverlayConfig.DEFAULT_JUMP_RESET_EARLY_COLOR
        );
        scheduleConfigSave();
    }

    public static void setJumpResetLateColorHex(String value) {
        CONFIG.jumpResetLateColor = PvPOverlayConfig.normalizeColorHex(
                value,
                PvPOverlayConfig.DEFAULT_JUMP_RESET_LATE_COLOR
        );
        scheduleConfigSave();
    }

    public static void resetJumpResetPerfectColor() {
        CONFIG.jumpResetPerfectColor = PvPOverlayConfig.DEFAULT_JUMP_RESET_PERFECT_COLOR;
        saveConfig();
    }

    public static void resetJumpResetEarlyColor() {
        CONFIG.jumpResetEarlyColor = PvPOverlayConfig.DEFAULT_JUMP_RESET_EARLY_COLOR;
        saveConfig();
    }

    public static void resetJumpResetLateColor() {
        CONFIG.jumpResetLateColor = PvPOverlayConfig.DEFAULT_JUMP_RESET_LATE_COLOR;
        saveConfig();
    }

    public static int getForcedOtherPlayerMainHand() {
        return CONFIG.forcedOtherPlayerMainHand;
    }

    public static void cycleForcedOtherPlayerMainHand() {
        CONFIG.forcedOtherPlayerMainHand++;

        if (CONFIG.forcedOtherPlayerMainHand > 2) {
            CONFIG.forcedOtherPlayerMainHand = 0;
        }

        saveConfig();
    }

    public static Component getForcedOtherPlayerMainHandText() {
        return switch (CONFIG.forcedOtherPlayerMainHand) {
            case 1 -> Component.translatable("state.pvp-overlay.left");
            case 2 -> Component.translatable("state.pvp-overlay.right");
            default -> Component.translatable("state.pvp-overlay.off");
        };
    }

    public static HumanoidArm getForcedOtherPlayerMainHandArm() {
        return switch (CONFIG.forcedOtherPlayerMainHand) {
            case 1 -> HumanoidArm.LEFT;
            case 2 -> HumanoidArm.RIGHT;
            default -> null;
        };
    }

    public static int getConfigMenuOpacityPercent() {
        return CONFIG.configMenuOpacityPercent;
    }

    public static void setConfigMenuOpacityPercent(int percent) {
        CONFIG.configMenuOpacityPercent = clampInt(percent, 0, 100);
        scheduleConfigSave();
    }

    public static int getConfigMenuBackgroundColor() {
        int alpha = Math.round(CONFIG.configMenuOpacityPercent * 255.0f / 100.0f);
        return (alpha << 24);
    }

    public static void drawConfigMenuBackdrop(GuiGraphics graphics, int width, int height) {
        graphics.fill(0, 0, width, height, getConfigMenuBackgroundColor());
    }

    public static ArrayList<PvPOverlayConfig.OverlayGroupConfig> getOverlayGroups() {
        return CONFIG.overlayGroups;
    }

    public static PvPOverlayConfig.OverlayGroupConfig findOverlayGroup(String groupId) {
        return CONFIG.findGroup(groupId);
    }

    public static void saveConfig() {
        CONFIG.clampAndRepair();
        invalidateTextCaches();
        CONFIG.ensureEnabledModulesHaveGroups();
        CONFIG.save();
        pendingSaveTick = -1L;
    }

    private static void scheduleConfigSave() {
        invalidateTextCaches();
        pendingSaveTick = clientTickCounter + 5;
    }

    private static void flushPendingConfigSave() {
        if (pendingSaveTick >= 0) {
            saveConfig();
        }
    }

    public static String createLayoutSnapshot() {
        return SNAPSHOT_GSON.toJson(CONFIG.overlayGroups);
    }

    public static void restoreLayoutSnapshot(String snapshot) {
        PvPOverlayConfig.OverlayGroupConfig[] groups = SNAPSHOT_GSON.fromJson(
                snapshot,
                PvPOverlayConfig.OverlayGroupConfig[].class
        );

        CONFIG.overlayGroups.clear();

        if (groups != null) {
            for (PvPOverlayConfig.OverlayGroupConfig group : groups) {
                CONFIG.overlayGroups.add(group);
            }
        }

        saveConfig();
    }

    public static void resetOverlayLayout() {
        CONFIG.overlayGroups.clear();

        PvPOverlayConfig.OverlayGroupConfig group = PvPOverlayConfig.OverlayGroupConfig.createDefault(
                "group-main",
                0,
                10
        );

        group.showBox = false;
        group.showBorder = false;
        group.modules.add(PvPOverlayConfig.MODULE_HIT);
        group.modules.add(PvPOverlayConfig.MODULE_TAKEN);
        group.modules.add(PvPOverlayConfig.MODULE_JUMP_RESET);
        if (CONFIG.showHitAnalysis) group.modules.add(PvPOverlayConfig.MODULE_HIT_ANALYSIS);
        if (CONFIG.showMissAnalysis) group.modules.add(PvPOverlayConfig.MODULE_MISS_ANALYSIS);

        CONFIG.overlayGroups.add(group);

        saveConfig();
    }

    public static void clampGroupToScreen(Minecraft minecraft, PvPOverlayConfig.OverlayGroupConfig group) {
        if (group == null) {
            return;
        }

        OverlayGroupBounds bounds = getGroupBounds(minecraft, group);

        if (!bounds.visibleModules().isEmpty()) {
            group.x = bounds.x();
            group.y = bounds.y();
        }
    }

    public static void setOverlayPosition(int x, int y) {
        ArrayList<PvPOverlayConfig.OverlayGroupConfig> groups = getOverlayGroups();

        if (groups.isEmpty()) {
            resetOverlayLayout();
            groups = getOverlayGroups();
        }

        PvPOverlayConfig.OverlayGroupConfig group = groups.get(0);
        group.x = x;
        group.y = y;
        clampGroupToScreen(Minecraft.getInstance(), group);

        saveConfig();
    }

    public static void resetOverlayPosition() {
        resetOverlayLayout();
    }

    public static int getOverlayX(Minecraft minecraft) {
        ArrayList<PvPOverlayConfig.OverlayGroupConfig> groups = getOverlayGroups();

        if (groups.isEmpty()) {
            return 0;
        }

        return groups.get(0).x;
    }

    public static int getOverlayY(Minecraft minecraft) {
        ArrayList<PvPOverlayConfig.OverlayGroupConfig> groups = getOverlayGroups();

        if (groups.isEmpty()) {
            return 10;
        }

        return groups.get(0).y;
    }

    public static int getOverlayBoxWidth(Minecraft minecraft) {
        ArrayList<PvPOverlayConfig.OverlayGroupConfig> groups = getOverlayGroups();

        if (groups.isEmpty()) {
            return 0;
        }

        return getGroupBounds(minecraft, groups.get(0)).width;
    }

    public static int getOverlayBoxHeight(Minecraft minecraft) {
        ArrayList<PvPOverlayConfig.OverlayGroupConfig> groups = getOverlayGroups();

        if (groups.isEmpty()) {
            return 0;
        }

        return getGroupBounds(minecraft, groups.get(0)).height;
    }

    public static void drawOverlay(GuiGraphics graphics, Minecraft minecraft, boolean editorMode) {
        boolean playerListOpen = minecraft.options.keyPlayerList.isDown();

        for (PvPOverlayConfig.OverlayGroupConfig group : CONFIG.overlayGroups) {
            if (!editorMode && group.hideWhenPlayerListOpen && playerListOpen) {
                continue;
            }

            drawGroup(graphics, minecraft, group, editorMode, false, null);
        }
    }

    public static void drawGroupEditorPreview(
            GuiGraphics graphics,
            Minecraft minecraft,
            PvPOverlayConfig.OverlayGroupConfig group,
            boolean hovered,
            String hoveredModule
    ) {
        drawGroup(graphics, minecraft, group, true, hovered, hoveredModule);
    }

    private static void drawGroup(
            GuiGraphics graphics,
            Minecraft minecraft,
            PvPOverlayConfig.OverlayGroupConfig group,
            boolean editorMode,
            boolean hovered,
            String hoveredModule
    ) {
        drawGroup(graphics,minecraft,group,editorMode,hovered,hoveredModule,editorMode);
    }

    private static void drawGroup(GuiGraphics graphics,Minecraft minecraft,PvPOverlayConfig.OverlayGroupConfig group,
                                  boolean editorMode,boolean hovered,String hoveredModule,boolean editorOutline){
        OverlayGroupBounds bounds=getGroupBounds(minecraft,group,editorMode);
        if(bounds.visibleModules.isEmpty())return;
        int bg=group.showBox?PvPOverlayConfig.colorWithOpacity(group.backgroundColor,group.backgroundOpacityPercent,0xFF000000):0;
        int border=group.showBorder?PvPOverlayConfig.colorWithOpacity(group.borderColor,group.borderOpacityPercent,0xFFFFFFFF):0;
        RoundedGroupBox.draw(graphics,bounds.x,bounds.y,bounds.width,bounds.height,
                (int)Math.round(group.borderRadius*bounds.scale),bg,border);
        if(editorOutline)graphics.renderOutline(bounds.x-1,bounds.y-1,bounds.width+2,bounds.height+2,hovered?0xFF55AAFF:0x66FFFFFF);

        double scale = bounds.scale();

        for (OverlayModuleRow row : bounds.rows) {
            if (editorMode && row.moduleId.equals(hoveredModule)) {
                graphics.renderOutline(
                        row.x - 2,
                        row.y - 2,
                        row.width + 4,
                        row.height + 4,
                        0xFFFFFF55
                );
            }

            drawModuleTextScaled(graphics, minecraft, row.moduleId, row.x, row.y, scale, editorMode);
        }
    }

    public static void drawGroupSettingsPreview(GuiGraphics graphics,Minecraft mc,PvPOverlayConfig.OverlayGroupConfig group,int cx,int y,int maxWidth,int maxHeight){
        var b=getGroupBounds(mc,group,true);
        if(b.width<=0||b.height<=0)return;
        float scale=Math.min(1f,Math.min(maxWidth/(float)b.width,maxHeight/(float)b.height));
        if(scale<=0)return;
        graphics.pose().pushMatrix();
        graphics.pose().translate(cx-b.width*scale/2f,y);
        graphics.pose().scale(scale,scale);
        graphics.pose().translate(-b.x,-b.y);
        drawGroup(graphics,mc,group,true,false,null,false);
        graphics.pose().popMatrix();
    }
    public static void groupAppearanceChanged(String id){
        var group=CONFIG.findGroup(id);if(group!=null){group.repair();scheduleConfigSave();}
    }
    public static void resetGroupAppearance(String id){
        var group=CONFIG.findGroup(id);
        if(group==null)return;
        var defaults=new PvPOverlayConfig.OverlayGroupConfig();
        group.showBox=defaults.showBox;group.showBorder=defaults.showBorder;
        group.backgroundColor=defaults.backgroundColor;group.backgroundOpacityPercent=defaults.backgroundOpacityPercent;
        group.borderColor=defaults.borderColor;group.borderOpacityPercent=defaults.borderOpacityPercent;group.borderRadius=0;
        group.paddingX=defaults.paddingX;group.paddingY=defaults.paddingY;group.lineGap=defaults.lineGap;
        group.scalePercent=100;group.alignment="left";group.hideWhenPlayerListOpen=false;groupAppearanceChanged(id);
    }

    private static double getGroupScale(PvPOverlayConfig.OverlayGroupConfig group) {
        return Math.max(0.5, Math.min(2.0, group.scalePercent / 100.0));
    }

    private static void drawModuleTextScaled(
            GuiGraphics graphics,
            Minecraft minecraft,
            String moduleId,
            int x,
            int y,
            double scale,
            boolean editorMode
    ) {
        if (Math.abs(scale - 1.0) < 0.001) {
            drawModuleText(graphics, minecraft, moduleId, x, y, editorMode);
            return;
        }

        graphics.pose().pushMatrix();
        graphics.pose().translate((float) x, (float) y);
        graphics.pose().scale((float) scale, (float) scale);

        drawModuleText(graphics, minecraft, moduleId, 0, 0, editorMode);

        graphics.pose().popMatrix();
    }

    private static void drawModuleText(GuiGraphics graphics, Minecraft minecraft, String moduleId, int x, int y, boolean editorMode) {
        moduleLine(moduleId,editorMode).draw(graphics,minecraft,x,y,getAppearance(moduleId).opacityPercent);
    }

    private static MissAnalysisDisplay.RenderLine wrap(DistanceDisplay.Line line){
        return new MissAnalysisDisplay.RenderLine(java.util.List.of(line));
    }
    private static boolean isIdle(String id){
        return switch(id){
            case PvPOverlayConfig.MODULE_HIT -> !Double.isFinite(hitDistance);
            case PvPOverlayConfig.MODULE_TAKEN -> !Double.isFinite(takenDistance);
            case PvPOverlayConfig.MODULE_JUMP_RESET -> jumpResetOffset==null;
            case PvPOverlayConfig.MODULE_HIT_ANALYSIS -> lastHitAnalysis==null || (!CONFIG.hitAnalysis.showKind && (!Double.isFinite(lastHitCooldown)||lastHitCooldown<0));
            case PvPOverlayConfig.MODULE_MISS_ANALYSIS -> lastMissTick<0;
            default -> true;
        };
    }
    private static MissAnalysisDisplay.RenderLine moduleLine(String id,boolean preview){
        if(moduleCacheTick!=clientTickCounter){moduleCache.clear();moduleCacheTick=clientTickCounter;}
        String key=preview?id+"#preview":id;
        var cached=moduleCache.get(key);
        if(cached==null){cached=buildModuleLine(id,preview);moduleCache.put(key,cached);}
        return cached;
    }
    private static MissAnalysisDisplay.RenderLine buildModuleLine(String id,boolean preview){
        return switch(id){
            case PvPOverlayConfig.MODULE_HIT,PvPOverlayConfig.MODULE_TAKEN -> wrap(distanceLine(id,preview&&isIdle(id)?2.9876:
                    id.equals(PvPOverlayConfig.MODULE_HIT)?hitDistance:takenDistance));
            case PvPOverlayConfig.MODULE_JUMP_RESET -> wrap(JumpResetDisplay.line(CONFIG,preview&&jumpResetOffset==null?Long.valueOf(0):jumpResetOffset));
            case PvPOverlayConfig.MODULE_HIT_ANALYSIS -> (preview&&lastHitAnalysis==null?
                    HitAnalysisDisplay.line(CONFIG.hitAnalysis,HitAnalysis.Kind.SPRINT,100):getHitAnalysisLine()).rendered();
            case PvPOverlayConfig.MODULE_MISS_ANALYSIS -> preview&&lastMissTick<0?
                    (CONFIG.missAnalysis.aimEnabled?MissAnalysisDisplay.renderAim(CONFIG.missAnalysis,.083,2.37):
                    MissAnalysisDisplay.renderDistance(CONFIG.missAnalysis,.142,false)):getMissAnalysisLine();
            default -> new MissAnalysisDisplay.RenderLine(java.util.List.of());
        };
    }
    private static DistanceDisplay.Line distanceLine(String id,double value){
        var line=DistanceDisplay.line(id,getDistanceDisplaySettings(id),value);
        if(Double.isFinite(value))return line;
        return new DistanceDisplay.Line(line.prefix(),getAppearance(id).idleText(),"","",line.prefixColor(),line.valueColor(),line.lastColor(),line.suffixColor(),line.shadow());
    }

    public static OverlayGroupBounds getGroupBounds(Minecraft minecraft, PvPOverlayConfig.OverlayGroupConfig group) {
        return getGroupBounds(minecraft,group,minecraft.screen instanceof PvPOverlayPositionScreen || minecraft.screen instanceof OverlayGroupSettingsScreen);
    }
    private static OverlayGroupBounds getGroupBounds(Minecraft minecraft,PvPOverlayConfig.OverlayGroupConfig group,boolean editorMode){
        ArrayList<String> visibleModules = getVisibleModules(group);
        if(!editorMode)visibleModules.removeIf(id->isIdle(id)&&getAppearance(id).hideIdle());
        if (visibleModules.isEmpty()) {
            return new OverlayGroupBounds(group.id, group.x, group.y, 0, 0,
                    getGroupScale(group), visibleModules, new ArrayList<>());
        }

        int fontHeight = minecraft.font.lineHeight;
        for (String module : visibleModules) {
            if (((PvPOverlayConfig.MODULE_HIT.equals(module) || PvPOverlayConfig.MODULE_TAKEN.equals(module))
                    && getDistanceDisplaySettings(module).shadow)
                    || (PvPOverlayConfig.MODULE_JUMP_RESET.equals(module) && CONFIG.jumpText.shadow)
                    || (PvPOverlayConfig.MODULE_HIT_ANALYSIS.equals(module) && CONFIG.hitAnalysis.shadow)
                    || (PvPOverlayConfig.MODULE_MISS_ANALYSIS.equals(module) && (CONFIG.missAnalysis.display.shadow
                    || (CONFIG.missAnalysis.aimEnabled && CONFIG.missAnalysis.aimDisplay.shadow)))) {
                fontHeight++;
                break;
            }
        }
        int maxWidth = 0;
        int[] widths = new int[visibleModules.size()];
        for (int i = 0; i < visibleModules.size(); i++) {
            widths[i] = getModuleTextWidth(minecraft, visibleModules.get(i),editorMode);
            maxWidth = Math.max(maxWidth, widths[i]);
        }

        int cornerPadding=(group.showBox||group.showBorder)?group.borderRadius:0;
        int padX=Math.max(group.paddingX,cornerPadding),padY=Math.max(group.paddingY,cornerPadding);
        int unscaledWidth = maxWidth + padX * 2;
        int unscaledHeight = visibleModules.size() * fontHeight
                + (visibleModules.size() - 1) * group.lineGap + padY * 2;
        int screenWidth = Math.max(1, minecraft.getWindow().getGuiScaledWidth());
        int screenHeight = Math.max(1, minecraft.getWindow().getGuiScaledHeight());

        // Fit oversized groups without altering their saved scale.
        double scale = Math.min(getGroupScale(group), Math.min(
                screenWidth / (double) Math.max(1, unscaledWidth),
                screenHeight / (double) Math.max(1, unscaledHeight)
        ));
        int width = Math.min(screenWidth, scaled(unscaledWidth, scale));
        int height = Math.min(screenHeight, scaled(unscaledHeight, scale));
        int x = clampInt(group.x, 0, screenWidth - width);
        int y = clampInt(group.y, 0, screenHeight - height);

        ArrayList<OverlayModuleRow> rows = new ArrayList<>();
        int unscaledY = padY;
        for (int i = 0; i < visibleModules.size(); i++) {
            int alignOffset=switch(group.alignment){
                case "center" -> (maxWidth-moduleLine(visibleModules.get(i),editorMode).width(minecraft))/2;
                case "right" -> maxWidth-moduleLine(visibleModules.get(i),editorMode).width(minecraft);
                default -> 0;
            };
            // Row geometry follows the actual text for hit-testing and selection.
            int rowX = x + (int) Math.floor((padX+Math.max(0,alignOffset)) * scale);
            int rowY = y + (int) Math.floor(unscaledY * scale);
            int rowWidth = Math.min(scaled("left".equals(group.alignment)?widths[i]:moduleLine(visibleModules.get(i),editorMode).width(minecraft), scale), x + width - rowX);
            int rowHeight = Math.min(scaled(fontHeight, scale), y + height - rowY);
            rows.add(new OverlayModuleRow(visibleModules.get(i), rowX, rowY,
                    rowWidth, rowHeight));
            unscaledY += fontHeight + group.lineGap;
        }

        return new OverlayGroupBounds(group.id, x, y, width, height, scale, visibleModules, rows);
    }

    private static int scaled(int value, double scale) {
        return (int) Math.ceil(value * scale);
    }

    private static ArrayList<String> getVisibleModules(PvPOverlayConfig.OverlayGroupConfig group) {
        ArrayList<String> visibleModules = new ArrayList<>();

        if (group.modules == null) {
            return visibleModules;
        }

        for (String moduleId : group.modules) {
            if (isModuleVisible(moduleId)) {
                visibleModules.add(moduleId);
            }
        }

        return visibleModules;
    }

    private static boolean isModuleVisible(String moduleId) {
        return switch (moduleId) {
            case PvPOverlayConfig.MODULE_HIT -> CONFIG.showHit;
            case PvPOverlayConfig.MODULE_TAKEN -> CONFIG.showTaken;
            case PvPOverlayConfig.MODULE_JUMP_RESET -> CONFIG.showJumpReset;
            case PvPOverlayConfig.MODULE_HIT_ANALYSIS -> CONFIG.showHitAnalysis;
            case PvPOverlayConfig.MODULE_MISS_ANALYSIS -> CONFIG.showMissAnalysis;
            default -> false;
        };
    }

    public static String getModuleDisplayName(String moduleId) {
        return switch (moduleId) {
            case PvPOverlayConfig.MODULE_HIT -> Component.translatable("overlay.pvp-overlay.hit").getString();
            case PvPOverlayConfig.MODULE_TAKEN -> Component.translatable("overlay.pvp-overlay.taken").getString();
            case PvPOverlayConfig.MODULE_JUMP_RESET -> Component.translatable("overlay.pvp-overlay.jump_reset").getString();
            case PvPOverlayConfig.MODULE_HIT_ANALYSIS -> Component.translatable("overlay.pvp-overlay.hit_analysis").getString();
            case PvPOverlayConfig.MODULE_MISS_ANALYSIS -> Component.translatable("overlay.pvp-overlay.miss_analysis.module").getString();
            default -> moduleId;
        };
    }

    private static int getModuleTextWidth(Minecraft mc,String id,boolean preview){
        int actual=moduleLine(id,preview).width(mc);
        if(!getAppearance(id).stableWidth)return actual;
        int reserved=switch(id){
            case PvPOverlayConfig.MODULE_HIT,PvPOverlayConfig.MODULE_TAKEN -> {
                if(distanceWidthFont!=mc.font||clientTickCounter-distanceWidthTick>=20){
                    distanceWidths.clear();distanceWidthTick=clientTickCounter;distanceWidthFont=mc.font;
                }
                yield distanceWidths.computeIfAbsent(id,key->{
                    var sample=distanceLine(key,99.0);
                    int maxDigit=0;for(int d=0;d<10;d++)maxDigit=Math.max(maxDigit,mc.font.width(Integer.toString(d)));
                    var st=getDistanceDisplaySettings(key);
                    return Math.max(distanceLine(key,Double.NaN).width(mc),
                      mc.font.width(sample.prefix())+mc.font.width(sample.suffix())+(2+st.decimals)*maxDigit+
                      (st.decimals>0?mc.font.width("."):0)+(st.shadow?1:0));
                });
            }
            case PvPOverlayConfig.MODULE_HIT_ANALYSIS -> getHitAnalysisStableWidth(mc);
            case PvPOverlayConfig.MODULE_MISS_ANALYSIS -> getMissAnalysisStableWidth(mc);
            case PvPOverlayConfig.MODULE_JUMP_RESET -> {
                if(widthCacheFont!=mc.font||cachedAppearanceRevision!=appearanceRevision||clientTickCounter-widthCacheTick>=20){
                    widthCacheValue=JumpResetDisplay.stableWidth(mc,CONFIG);widthCacheFont=mc.font;
                    widthCacheTick=clientTickCounter;cachedAppearanceRevision=appearanceRevision;
                }
                yield widthCacheValue;
            }
            default -> 0;
        };
        return Math.max(actual,reserved);
    }

    public static void moveModuleToNewGroup(String moduleId, int x, int y) {
        removeModuleFromAllGroups(moduleId);

        PvPOverlayConfig.OverlayGroupConfig group = PvPOverlayConfig.OverlayGroupConfig.createDefault(
                "group-" + moduleId + "-" + System.currentTimeMillis(),
                x,
                y
        );

        group.showBox = false;
        group.showBorder = false;
        group.modules.add(moduleId);

        CONFIG.overlayGroups.add(group);
        clampGroupToScreen(Minecraft.getInstance(), group);

        saveConfig();
    }

    public static void mergeOverlayGroups(String sourceId, String targetId, int visibleInsertIndex) {
        PvPOverlayConfig.OverlayGroupConfig source = CONFIG.findGroup(sourceId);
        PvPOverlayConfig.OverlayGroupConfig target = CONFIG.findGroup(targetId);
        if (source == null || target == null || source == target) {
            return;
        }

        ArrayList<String> visible = getVisibleModules(target);
        int insertIndex = visibleInsertIndex >= visible.size()
                ? target.modules.size()
                : target.modules.indexOf(visible.get(Math.max(0, visibleInsertIndex)));

        target.modules.addAll(insertIndex, source.modules);
        CONFIG.overlayGroups.remove(source);
        clampGroupToScreen(Minecraft.getInstance(), target);
        saveConfig();
    }

    public static void moveModuleToGroup(String moduleId, String targetGroupId, int insertIndex) {
        PvPOverlayConfig.OverlayGroupConfig target = CONFIG.findGroup(targetGroupId);

        if (target == null) {
            return;
        }

        removeModuleFromAllGroups(moduleId);

        insertIndex = clampInt(insertIndex, 0, target.modules.size());
        target.modules.add(insertIndex, moduleId);

        saveConfig();
    }

    public static void removeModuleFromGroupToNewGroup(String moduleId, String groupId) {
        PvPOverlayConfig.OverlayGroupConfig group = CONFIG.findGroup(groupId);

        if (group == null || group.modules == null || !group.modules.contains(moduleId)) {
            return;
        }

        int x = group.x + 16;
        int y = group.y + 16;

        group.modules.remove(moduleId);
        CONFIG.removeEmptyGroups();

        PvPOverlayConfig.OverlayGroupConfig newGroup = PvPOverlayConfig.OverlayGroupConfig.createDefault(
                "group-" + moduleId + "-" + System.currentTimeMillis(),
                x,
                y
        );

        newGroup.showBox = false;
        newGroup.showBorder = false;
        newGroup.modules.add(moduleId);
        CONFIG.overlayGroups.add(newGroup);

        clampGroupToScreen(Minecraft.getInstance(), newGroup);

        saveConfig();
    }

    private static void removeModuleFromAllGroups(String moduleId) {
        for (PvPOverlayConfig.OverlayGroupConfig group : CONFIG.overlayGroups) {
            if (group.modules != null) {
                group.modules.remove(moduleId);
            }
        }

        CONFIG.removeEmptyGroups();
    }

    public static void moveModuleUp(String groupId, String moduleId) {
        PvPOverlayConfig.OverlayGroupConfig group = CONFIG.findGroup(groupId);

        if (group == null || group.modules == null) {
            return;
        }

        int index = group.modules.indexOf(moduleId);

        if (index <= 0) {
            return;
        }

        group.modules.remove(index);
        group.modules.add(index - 1, moduleId);

        saveConfig();
    }

    public static void moveModuleDown(String groupId, String moduleId) {
        PvPOverlayConfig.OverlayGroupConfig group = CONFIG.findGroup(groupId);

        if (group == null || group.modules == null) {
            return;
        }

        int index = group.modules.indexOf(moduleId);

        if (index < 0 || index >= group.modules.size() - 1) {
            return;
        }

        group.modules.remove(index);
        group.modules.add(index + 1, moduleId);

        saveConfig();
    }

    public static void ungroupAll(String groupId) {
        PvPOverlayConfig.OverlayGroupConfig group = CONFIG.findGroup(groupId);

        if (group == null || group.modules == null || group.modules.size() <= 1) {
            return;
        }

        ArrayList<String> modules = new ArrayList<>(group.modules);
        int startX = group.x;
        int startY = group.y;

        CONFIG.overlayGroups.remove(group);

        for (int i = 0; i < modules.size(); i++) {
            PvPOverlayConfig.OverlayGroupConfig newGroup = PvPOverlayConfig.OverlayGroupConfig.createDefault(
                    "group-" + modules.get(i) + "-" + System.currentTimeMillis() + "-" + i,
                    startX,
                    startY + i * 24
            );

            newGroup.showBox = false;
            newGroup.showBorder = false;
            newGroup.modules.add(modules.get(i));
            CONFIG.overlayGroups.add(newGroup);
            clampGroupToScreen(Minecraft.getInstance(), newGroup);
        }

        saveConfig();
    }

    public static void setGroupShowBox(String groupId, boolean value) {
        PvPOverlayConfig.OverlayGroupConfig group = CONFIG.findGroup(groupId);

        if (group != null) {
            group.showBox = value;
            saveConfig();
        }
    }

    public static void setGroupShowBorder(String groupId, boolean value) {
        PvPOverlayConfig.OverlayGroupConfig group = CONFIG.findGroup(groupId);

        if (group != null) {
            group.showBorder = value;
            saveConfig();
        }
    }

    public static void setGroupHideWhenPlayerListOpen(String groupId, boolean value) {
        PvPOverlayConfig.OverlayGroupConfig group = CONFIG.findGroup(groupId);

        if (group != null) {
            group.hideWhenPlayerListOpen = value;
            saveConfig();
        }
    }

    public static void setGroupBackgroundColor(String groupId, String value) {
        PvPOverlayConfig.OverlayGroupConfig group = CONFIG.findGroup(groupId);

        if (group != null) {
            group.backgroundColor = PvPOverlayConfig.normalizeColorHex(value, PvPOverlayConfig.DEFAULT_GROUP_BACKGROUND_COLOR);
            scheduleConfigSave();
        }
    }

    public static void setGroupBorderColor(String groupId, String value) {
        PvPOverlayConfig.OverlayGroupConfig group = CONFIG.findGroup(groupId);

        if (group != null) {
            group.borderColor = PvPOverlayConfig.normalizeColorHex(value, PvPOverlayConfig.DEFAULT_GROUP_BORDER_COLOR);
            scheduleConfigSave();
        }
    }

    public static void setGroupBackgroundOpacityPercent(String groupId, int percent) {
        PvPOverlayConfig.OverlayGroupConfig group = CONFIG.findGroup(groupId);

        if (group != null) {
            group.backgroundOpacityPercent = clampInt(percent, 0, 100);
            scheduleConfigSave();
        }
    }

    public static void setGroupBorderOpacityPercent(String groupId, int percent) {
        PvPOverlayConfig.OverlayGroupConfig group = CONFIG.findGroup(groupId);

        if (group != null) {
            group.borderOpacityPercent = clampInt(percent, 0, 100);
            scheduleConfigSave();
        }
    }

    public static void setGroupPadding(String groupId, int value) {
        PvPOverlayConfig.OverlayGroupConfig group = CONFIG.findGroup(groupId);

        if (group != null) {
            int padding = clampInt(value, 0, 32);
            group.paddingX = padding;
            group.paddingY = padding;
            scheduleConfigSave();
        }
    }

    public static void setGroupLineGap(String groupId, int value) {
        PvPOverlayConfig.OverlayGroupConfig group = CONFIG.findGroup(groupId);

        if (group != null) {
            group.lineGap = clampInt(value, 0, 20);
            scheduleConfigSave();
        }
    }

    public static void setGroupScalePercent(String groupId, int value) {
        PvPOverlayConfig.OverlayGroupConfig group = CONFIG.findGroup(groupId);

        if (group != null) {
            group.scalePercent = clampInt(value, 50, 200);
            clampGroupToScreen(Minecraft.getInstance(), group);
            scheduleConfigSave();
        }
    }

    public static DistanceDisplaySettings getDistanceDisplaySettings(String moduleId) {
        return switch (moduleId) {
            case PvPOverlayConfig.MODULE_HIT -> CONFIG.hitDisplay;
            case PvPOverlayConfig.MODULE_TAKEN -> CONFIG.takenDisplay;
            case PvPOverlayConfig.MODULE_MISS_ANALYSIS -> CONFIG.missAnalysis.display;
            case MissAnalysisSettings.AIM_DISPLAY_ID -> CONFIG.missAnalysis.aimDisplay;
            default -> throw new IllegalArgumentException("Not a distance module: " + moduleId);
        };
    }

    public static void distanceDisplayChanged(String moduleId) {
        getDistanceDisplaySettings(moduleId).repair();
        expireDistances();
        if (PvPOverlayConfig.MODULE_MISS_ANALYSIS.equals(moduleId) || MissAnalysisSettings.AIM_DISPLAY_ID.equals(moduleId)) {
            CONFIG.missAnalysis.repair();
            missLineCache = null;
            missWidthFont = null;
        }
        scheduleConfigSave();
    }

    public static void resetDistanceDisplay(String moduleId) {
        switch (moduleId) {
            case PvPOverlayConfig.MODULE_HIT -> {int ticks=CONFIG.hitDisplay.expireTicks;CONFIG.hitDisplay=new DistanceDisplaySettings();CONFIG.hitDisplay.expireTicks=ticks;}
            case PvPOverlayConfig.MODULE_TAKEN -> {int ticks=CONFIG.takenDisplay.expireTicks;CONFIG.takenDisplay=new DistanceDisplaySettings();CONFIG.takenDisplay.expireTicks=ticks;}
            case PvPOverlayConfig.MODULE_MISS_ANALYSIS -> {
                CONFIG.missAnalysis.display = MissAnalysisSettings.defaultDisplay();
                CONFIG.missAnalysis.distanceShowSign=true;
                missLineCache = null;
                missWidthFont = null;
            }
            case MissAnalysisSettings.AIM_DISPLAY_ID -> {
                CONFIG.missAnalysis.resetAimText();
                missLineCache = null;
                missWidthFont = null;
            }
            default -> throw new IllegalArgumentException("Not a distance module: " + moduleId);
        }
        saveConfig();
    }

    public static void resetDistanceModule(String id){
        if(PvPOverlayConfig.MODULE_HIT.equals(id))CONFIG.hitDisplay=new DistanceDisplaySettings();
        else if(PvPOverlayConfig.MODULE_TAKEN.equals(id))CONFIG.takenDisplay=new DistanceDisplaySettings();
        saveConfig();
    }

    private static DistanceDisplay.Line getDistanceLine(String moduleId) {
        double distance = PvPOverlayConfig.MODULE_HIT.equals(moduleId) ? hitDistance : takenDistance;
        return DistanceDisplay.line(moduleId, getDistanceDisplaySettings(moduleId), distance);
    }

    private static void setHitDistance(double distance) {
        hitDistance=distance;hitDistanceTick=clientTickCounter;moduleCache.clear();
    }
    private static void setTakenDistance(double distance) {
        takenDistance=distance;takenDistanceTick=clientTickCounter;moduleCache.clear();
    }
    private static void expireDistances(){
        if(CONFIG.hitDisplay.expireTicks>0&&hitDistanceTick>=0&&clientTickCounter-hitDistanceTick>=CONFIG.hitDisplay.expireTicks){hitDistance=Double.NaN;hitDistanceTick=-1;moduleCache.clear();}
        if(CONFIG.takenDisplay.expireTicks>0&&takenDistanceTick>=0&&clientTickCounter-takenDistanceTick>=CONFIG.takenDisplay.expireTicks){takenDistance=Double.NaN;takenDistanceTick=-1;moduleCache.clear();}
    }

    private static Vec3 getClosestPointOnBox(Vec3 point, AABB box) {
        double x = clamp(point.x, box.minX, box.maxX);
        double y = clamp(point.y, box.minY, box.maxY);
        double z = clamp(point.z, box.minZ, box.maxZ);

        return new Vec3(x, y, z);
    }

    private static int parseColorHex(String value, int fallback) {
        if (!PvPOverlayConfig.isValidColorHex(value)) {
            return fallback;
        }

        String normalized = value.trim();

        if (normalized.startsWith("#")) {
            normalized = normalized.substring(1);
        }

        return 0xFF000000 | Integer.parseInt(normalized, 16);
    }

    private static double clamp(double value, double min, double max) {
        return Math.max(min, Math.min(max, value));
    }

    private static int clampInt(int value, int min, int max) {
        return Math.max(min, Math.min(max, value));
    }

    private static void drawSimpleLine(
            GuiGraphics graphics,
            Minecraft minecraft,
            int x,
            int y,
            String prefix,
            String value,
            int valueColor
    ) {
        int textX = x;

        graphics.drawString(minecraft.font, prefix, textX, y, 0xFFFFFFFF, false);
        textX += minecraft.font.width(prefix);

        graphics.drawString(minecraft.font, value, textX, y, valueColor, false);
    }

    public record OverlayGroupBounds(
            String groupId,
            int x,
            int y,
            int width,
            int height,
            double scale,
            ArrayList<String> visibleModules,
            ArrayList<OverlayModuleRow> rows
    ) {
        public boolean contains(double mouseX, double mouseY) {
            return mouseX >= x &&
                    mouseX <= x + width &&
                    mouseY >= y &&
                    mouseY <= y + height;
        }
    }

    public record OverlayModuleRow(
            String moduleId,
            int x,
            int y,
            int width,
            int height
    ) {
        public boolean contains(double mouseX, double mouseY) {
            return mouseX >= x &&
                    mouseX <= x + width &&
                    mouseY >= y &&
                    mouseY <= y + height;
        }
    }
}
