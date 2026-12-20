package net.gojocraft.gojoenchant;

import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.assertEquals;

class EnchantLevelsTest {
    @Test void capsRequestedLevel() {
        assertEquals(255, EnchantLevels.clamp(1000, 1000));
        assertEquals(100, EnchantLevels.clamp(255, 100));
        assertEquals(1, EnchantLevels.clamp(-1, 255));
    }

    @Test void combinesEqualLevels() {
        assertEquals(101, EnchantLevels.merge(100, 100, 255));
        assertEquals(255, EnchantLevels.merge(255, 255, 255));
        assertEquals(100, EnchantLevels.merge(100, 100, 100));
    }

    @Test void preservesHigherLevel() {
        assertEquals(100, EnchantLevels.merge(100, 50, 255));
        assertEquals(100, EnchantLevels.merge(50, 100, 255));
        assertEquals(40, EnchantLevels.merge(0, 40, 255));
    }
}
