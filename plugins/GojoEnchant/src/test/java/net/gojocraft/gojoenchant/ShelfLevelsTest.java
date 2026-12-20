package net.gojocraft.gojoenchant;
import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.assertEquals;
class ShelfLevelsTest {
    @Test void scalesAndCaps() {
        assertEquals(30, ShelfLevels.calculate(30, 15, 0, 255));
        assertEquals(45, ShelfLevels.calculate(30, 15, 1, 255));
        assertEquals(105, ShelfLevels.calculate(30, 15, 5, 255));
        assertEquals(255, ShelfLevels.calculate(30, 15, 15, 255));
        assertEquals(100, ShelfLevels.calculate(30, 15, 15, 100));
        assertEquals(255, ShelfLevels.calculate(Integer.MAX_VALUE, Integer.MAX_VALUE, 32, 255));
    }
}
