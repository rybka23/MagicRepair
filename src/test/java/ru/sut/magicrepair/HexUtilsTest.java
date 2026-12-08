package ru.sut.magicrepair;

import org.junit.jupiter.api.Test;
import ru.sut.magicrepair.util.HexUtils;

import static org.junit.jupiter.api.Assertions.assertArrayEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * Модульные тесты для утилитного класса {@link HexUtils}.
 */
class HexUtilsTest {

    @Test
    void parseHexPatternParsesBytesAndWildcards() {
        int[] parsed = HexUtils.parseHexPattern("89 50 ?? 47");
        assertArrayEquals(new int[]{0x89, 0x50, -1, 0x47}, parsed);
    }

    @Test
    void parseHexPatternThrowsOnInvalidInput() {
        assertThrows(IllegalArgumentException.class, () -> HexUtils.parseHexPattern(""));
        assertThrows(IllegalArgumentException.class, () -> HexUtils.parseHexPattern("ZZ 00"));
        assertThrows(IllegalArgumentException.class, () -> HexUtils.parseHexPattern("123"));
    }

    @Test
    void formatHexDumpProducesHexAndAscii() {
        byte[] sample = new byte[]{(byte) 0x89, 0x50, 0x4E, 0x47};
        String dump = HexUtils.formatHexDump(sample, 16);
        assertTrue(dump.contains("89 50 4E 47"));
        assertTrue(dump.contains(".PNG"));
    }

    @Test
    void isValidHexPatternValidatesCorrectly() {
        assertTrue(HexUtils.isValidHexPattern("FF D8 FF"));
        assertFalse(HexUtils.isValidHexPattern("GG HH"));
    }
}
