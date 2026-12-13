package ru.sut.magicrepair;

import org.junit.jupiter.api.Test;
import ru.sut.magicrepair.model.FileSignature;
import ru.sut.magicrepair.service.MagicByteMatcher;

import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * Модульные тесты для сопоставления сигнатур {@link MagicByteMatcher}.
 */
class MagicByteMatcherTest {

    private final MagicByteMatcher matcher = new MagicByteMatcher();

    @Test
    void matchesPrimarySignatureAtZeroOffset() {
        FileSignature png = new FileSignature("png", "PNG", "png", "image/png",
                "Изображения", "89 50 4E 47 0D 0A 1A 0A", 0, null, 0, "");
        byte[] header = new byte[]{(byte) 0x89, 0x50, 0x4E, 0x47, 0x0D, 0x0A, 0x1A, 0x0A, 0x00, 0x00};
        assertTrue(matcher.matches(header, png));
    }

    @Test
    void matchesSignatureWithSecondaryPattern() {
        FileSignature webp = new FileSignature("webp", "WebP", "webp", "image/webp",
                "Изображения", "52 49 46 46", 0, "57 45 42 50", 8, "");
        byte[] validWebp = new byte[]{
                'R', 'I', 'F', 'F', 0x24, 0x00, 0x00, 0x00, 'W', 'E', 'B', 'P'
        };
        byte[] wavHeader = new byte[]{
                'R', 'I', 'F', 'F', 0x24, 0x00, 0x00, 0x00, 'W', 'A', 'V', 'E'
        };
        assertTrue(matcher.matches(validWebp, webp));
        assertFalse(matcher.matches(wavHeader, webp));
    }

    @Test
    void matchesSignatureAtNonZeroOffset() {
        FileSignature mp4 = new FileSignature("mp4", "MP4", "mp4", "video/mp4",
                "Видео", "66 74 79 70 69 73 6F 6D", 4, null, 0, "");
        byte[] mp4Bytes = new byte[]{0x00, 0x00, 0x00, 0x18, 'f', 't', 'y', 'p', 'i', 's', 'o', 'm'};
        assertTrue(matcher.matches(mp4Bytes, mp4));
    }

    @Test
    void returnsFalseWhenBufferTooShort() {
        FileSignature pdf = new FileSignature("pdf", "PDF", "pdf", "application/pdf",
                "Документы", "25 50 44 46 2D", 0, null, 0, "");
        assertFalse(matcher.matches(new byte[]{0x25, 0x50}, pdf));
    }

    @Test
    void handlesIntegerOverflowOffsetSafely() {
        assertFalse(matcher.matchesPatternAt(new byte[]{0x4D, 0x5A, 0x00, 0x00}, "4D 5A", Integer.MAX_VALUE));
    }
}
