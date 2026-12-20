package net.gojocraft.gojoenchant;

final class EnchantLevels {
    static final int VANILLA_MAX = 255;

    private EnchantLevels() {}

    static int clamp(int level, int maximum) {
        return Math.max(1, Math.min(Math.min(VANILLA_MAX, maximum), level));
    }

    static int merge(int first, int second, int maximum) {
        int level = first == second && first > 0
            ? (int) Math.min((long) first + 1, VANILLA_MAX)
            : Math.max(first, second);
        return clamp(level, maximum);
    }
}
