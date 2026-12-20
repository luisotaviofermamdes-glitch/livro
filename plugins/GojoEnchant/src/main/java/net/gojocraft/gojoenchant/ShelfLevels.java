package net.gojocraft.gojoenchant;

final class ShelfLevels {
    private ShelfLevels() {}
    static int calculate(int base, int perShelf, int count, int max) {
        long level = Math.max(1, base) + (long) Math.max(0, perShelf) * Math.max(0, count);
        return (int) Math.min(Math.max(1, max), level);
    }
}
