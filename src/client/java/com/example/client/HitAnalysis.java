package com.example.client;

/** The observed client-side attack decision, not a server damage confirmation. */
public final class HitAnalysis {
    private HitAnalysis() {}

    public enum Kind {
        SPRINT("sprint", "#55FF55"),
        CRITICAL("critical", "#FFAA00"),
        SWEEP("sweep", "#55FFFF"),
        STRONG("strong", "#FFFFFF"),
        WEAK("weak", "#FF5555"),
        MISS("miss", "#AAAAAA"),
        UNKNOWN("unknown", "#AAAAAA"),
        SPEAR_JAB("spear_jab", "#55FFFF"),
        SPEAR_JAB_MISS("spear_jab_miss", "#FF5555"),
        SPEAR_CHARGE("spear_charge", "#FFAA00"),
        SPEAR_CHARGE_HIT("spear_charge_hit", "#55FF55");

        public final String id;
        public final String defaultColor;
        Kind(String id, String defaultColor) {
            this.id = id;
            this.defaultColor = defaultColor;
        }

        /** Kinetic charge uses speed and elapsed use time, not melee cooldown. */
        public boolean supportsCooldown() {
            return this != SPEAR_CHARGE && this != SPEAR_CHARGE_HIT;
        }
    }

    /** Use the booleans already computed by vanilla, not a hardcoded cooldown threshold. */
    public static Kind classify(boolean cooldownPassed, boolean critical,
                                boolean knockback, boolean sweeping) {
        if (!cooldownPassed) return Kind.WEAK;
        if (knockback) return Kind.SPRINT;
        if (critical) return Kind.CRITICAL;
        if (sweeping) return Kind.SWEEP;
        return Kind.STRONG;
    }

    /** Returns null for a blocked input or an ordinary block attack. */
    public static Kind classifyWithoutPlayerAttack(boolean swing, boolean block,
                                                   boolean miss, boolean specialWeapon,
                                                   boolean specialReturn) {
        if (!swing || block) return null;
        if (specialWeapon || specialReturn || !miss) return Kind.UNKNOWN;
        return Kind.MISS;
    }

    public static int cooldownPercent(float scale) {
        return Float.isFinite(scale) ? Math.min(100, Math.max(0, Math.round(scale * 100))) : -1;
    }
}
