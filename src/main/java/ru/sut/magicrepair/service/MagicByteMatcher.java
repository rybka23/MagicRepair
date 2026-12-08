package ru.sut.magicrepair.service;

import ru.sut.magicrepair.model.FileSignature;
import ru.sut.magicrepair.util.HexUtils;

/**
 * Компонент побайтового сопоставления заголовка файла с сигнатурой («магическими числами»).
 *
 * @author Рыбкин Артём Игоревич
 * @version 1.0.0
 */
public class MagicByteMatcher {

    /**
     * Проверяет, соответствует ли массив байтов файла заданной сигнатуре.
     * Учитывается смещение основной сигнатуры, а при наличии — и вторичной сигнатуры.
     *
     * @param fileHeader считанный буфер начала файла
     * @param signature  проверяемая сигнатура формата
     * @return {@code true}, если байты файла полностью совпадают с шаблоном сигнатуры
     */
    public boolean matches(byte[] fileHeader, FileSignature signature) {
        if (fileHeader == null || fileHeader.length == 0 || signature == null) {
            return false;
        }
        boolean primaryMatched = matchesPatternAt(fileHeader, signature.getMagicHex(), signature.getOffset());
        if (!primaryMatched) {
            return false;
        }
        if (signature.hasSecondarySignature()) {
            return matchesPatternAt(fileHeader, signature.getSecondaryHex(), signature.getSecondaryOffset());
        }
        return true;
    }

    /**
     * Проверяет совпадение hex-шаблона с буфером файла начиная с указанного смещения.
     *
     * @param data       буфер байтов файла
     * @param hexPattern шестнадцатеричный шаблон (поддерживает маску {@code ??})
     * @param offset     смещение в байтах от начала буфера
     * @return {@code true}, если шаблон совпадает
     */
    public boolean matchesPatternAt(byte[] data, String hexPattern, int offset) {
        if (data == null || offset < 0) {
            return false;
        }
        int[] pattern = HexUtils.parseHexPattern(hexPattern);
        if (offset + pattern.length > data.length) {
            return false;
        }
        for (int i = 0; i < pattern.length; i++) {
            int expected = pattern[i];
            int actual = data[offset + i] & 0xFF;
            if (expected != -1 && expected != actual) {
                return false;
            }
        }
        return true;
    }
}
