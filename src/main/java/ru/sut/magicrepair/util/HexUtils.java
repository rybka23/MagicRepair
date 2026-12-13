package ru.sut.magicrepair.util;

/**
 * Утилитный класс для работы с шестнадцатеричным представлением байтов
 * и парсинга строковых шаблонов сигнатур.
 *
 * @author Рыбкин Артём Игоревич
 * @version 1.0.0
 */
public final class HexUtils {

    private static final int BYTES_PER_ROW = 16;

    private HexUtils() {
        // Утилитный класс не предназначен для создания экземпляров
    }

    /**
     * Преобразует строку hex-сигнатуры (например, {@code "89 50 4E 47"} или {@code "52 49 ?? ??"})
     * в массив целых чисел, где {@code -1} обозначает маску произвольного байта ({@code ??}).
     *
     * @param hexPattern строка шестнадцатеричной сигнатуры
     * @return массив значений байтов в диапазоне {@code 0..255} или {@code -1} для маски
     * @throws IllegalArgumentException если строка пуста или содержит некорректные hex-токены
     */
    public static int[] parseHexPattern(String hexPattern) {
        if (hexPattern == null || hexPattern.isBlank()) {
            throw new IllegalArgumentException("Сигнатура не может быть пустой");
        }
        String[] tokens = hexPattern.trim().split("\\s+");
        int[] result = new int[tokens.length];
        for (int i = 0; i < tokens.length; i++) {
            String token = tokens[i];
            if ("??".equals(token)) {
                result[i] = -1;
            } else if (token.length() == 2) {
                try {
                    result[i] = Integer.parseInt(token, 16);
                } catch (NumberFormatException ex) {
                    throw new IllegalArgumentException("Некорректный hex-байт: " + token, ex);
                }
            } else {
                throw new IllegalArgumentException("Каждый токен сигнатуры должен состоять из 2 символов: " + token);
            }
        }
        return result;
    }

    /**
     * Форматирует массив байтов в классический шестнадцатеричный дамп (смещение, hex-байты, ASCII).
     *
     * @param data     массив байтов файла
     * @param maxBytes максимальное количество отображаемых байтов
     * @return отформатированный многострочный дамп
     */
    public static String formatHexDump(byte[] data, int maxBytes) {
        if (data == null || data.length == 0) {
            return "(нет данных)";
        }
        int limit = Math.min(data.length, Math.max(1, maxBytes));
        StringBuilder sb = new StringBuilder();
        for (int offset = 0; offset < limit; offset += BYTES_PER_ROW) {
            sb.append(String.format("%04X: ", offset));
            appendHexRow(sb, data, offset, limit);
            sb.append(" | ");
            appendAsciiRow(sb, data, offset, limit);
            if (offset + BYTES_PER_ROW < limit) {
                sb.append(System.lineSeparator());
            }
        }
        return sb.toString();
    }

    /**
     * Проверяет, является ли строка корректным hex-шаблоном сигнатуры.
     *
     * @param hexPattern проверяемая строка
     * @return {@code true}, если строка корректна
     */
    public static boolean isValidHexPattern(String hexPattern) {
        try {
            parseHexPattern(hexPattern);
            return true;
        } catch (IllegalArgumentException ex) {
            return false;
        }
    }

    /**
     * Добавляет в буфер строку шестнадцатеричных значений байтов длиной до 16 байт.
     *
     * @param sb     целевой строковый буфер
     * @param data   исходный массив байтов
     * @param offset начальное смещение текущей строки
     * @param limit  верхняя граница отображаемых байтов
     */
    private static void appendHexRow(StringBuilder sb, byte[] data, int offset, int limit) {
        for (int i = 0; i < BYTES_PER_ROW; i++) {
            if (offset + i < limit) {
                sb.append(String.format("%02X ", data[offset + i] & 0xFF));
            } else {
                sb.append("   ");
            }
        }
    }

    /**
     * Добавляет в буфер ASCII-представление текущей строки байтов (непечатные байты заменяются точкой).
     *
     * @param sb     целевой строковый буфер
     * @param data   исходный массив байтов
     * @param offset начальное смещение текущей строки
     * @param limit  верхняя граница отображаемых байтов
     */
    private static void appendAsciiRow(StringBuilder sb, byte[] data, int offset, int limit) {
        for (int i = 0; i < BYTES_PER_ROW && offset + i < limit; i++) {
            int value = data[offset + i] & 0xFF;
            char ch = (value >= 32 && value <= 126) ? (char) value : '.';
            sb.append(ch);
        }
    }
}
