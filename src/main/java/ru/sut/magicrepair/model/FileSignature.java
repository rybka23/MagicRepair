package ru.sut.magicrepair.model;

import java.util.Objects;

/**
 * Модель записи базы данных сигнатур («магических чисел») файловых форматов.
 * <p>
 * Поддерживает основную последовательность байтов по заданному смещению, а также
 * опциональную вторичную сигнатуру (например, для контейнеров RIFF: WebP, WAV, AVI).
 * </p>
 *
 * @author Рыбкин Артём Игоревич
 * @version 1.0.0
 */
public class FileSignature {

    private String id;
    private String name;
    private String extension;
    private String mimeType;
    private String category;
    private String magicHex;
    private int offset;
    private String secondaryHex;
    private int secondaryOffset;
    private String description;

    /**
     * Конструктор по умолчанию для десериализации из JSON (Gson).
     */
    public FileSignature() {
    }

    /**
     * Создает новую сигнатуру файла с полным набором атрибутов.
     *
     * @param id              уникальный идентификатор записи
     * @param name            наименование формата файла
     * @param extension       расширение файла без точки (например, {@code "png"})
     * @param mimeType        MIME-тип формата
     * @param category        категория формата (например, «Изображения»)
     * @param magicHex        основная сигнатура в шестнадцатеричном виде (пробелы допускаются)
     * @param offset          смещение основной сигнатуры от начала файла в байтах
     * @param secondaryHex    опциональная вторичная сигнатура (может быть {@code null})
     * @param secondaryOffset смещение вторичной сигнатуры в байтах
     * @param description     краткое описание формата
     */
    public FileSignature(String id,
                         String name,
                         String extension,
                         String mimeType,
                         String category,
                         String magicHex,
                         int offset,
                         String secondaryHex,
                         int secondaryOffset,
                         String description) {
        this.id = id;
        this.name = name;
        this.extension = normalizeExtension(extension);
        this.mimeType = mimeType;
        this.category = category;
        this.magicHex = magicHex;
        this.offset = Math.max(0, offset);
        this.secondaryHex = secondaryHex;
        this.secondaryOffset = Math.max(0, secondaryOffset);
        this.description = description;
    }

    /**
     * Нормализует строку расширения: удаляет ведущую точку и приводит к нижнему регистру.
     *
     * @param rawExtension исходная строка расширения
     * @return нормализованное расширение без точки
     */
    public static String normalizeExtension(String rawExtension) {
        if (rawExtension == null) {
            return "";
        }
        String trimmed = rawExtension.trim().toLowerCase();
        return trimmed.startsWith(".") ? trimmed.substring(1) : trimmed;
    }

    /**
     * Возвращает уникальный идентификатор сигнатуры.
     *
     * @return идентификатор
     */
    public String getId() {
        return id;
    }

    /**
     * Возвращает наименование формата.
     *
     * @return наименование формата
     */
    public String getName() {
        return name;
    }

    /**
     * Возвращает нормализованное расширение файла (без точки).
     *
     * @return расширение в нижнем регистре
     */
    public String getExtension() {
        return normalizeExtension(extension);
    }

    /**
     * Возвращает MIME-тип формата.
     *
     * @return MIME-тип
     */
    public String getMimeType() {
        return mimeType;
    }

    /**
     * Возвращает категорию формата.
     *
     * @return категория
     */
    public String getCategory() {
        return category;
    }

    /**
     * Возвращает основную шестнадцатеричную сигнатуру.
     *
     * @return строка байтов в hex-формате
     */
    public String getMagicHex() {
        return magicHex;
    }

    /**
     * Возвращает смещение основной сигнатуры от начала файла.
     *
     * @return смещение в байтах
     */
    public int getOffset() {
        return offset;
    }

    /**
     * Возвращает вторичную шестнадцатеричную сигнатуру (если задана).
     *
     * @return строка вторичной сигнатуры или {@code null}
     */
    public String getSecondaryHex() {
        return secondaryHex;
    }

    /**
     * Возвращает смещение вторичной сигнатуры от начала файла.
     *
     * @return смещение в байтах
     */
    public int getSecondaryOffset() {
        return secondaryOffset;
    }

    /**
     * Возвращает описание формата файла.
     *
     * @return описание формата
     */
    public String getDescription() {
        return description;
    }

    /**
     * Проверяет, задана ли у сигнатуры вторичная последовательность байтов.
     *
     * @return {@code true}, если вторичная сигнатура присутствует
     */
    public boolean hasSecondarySignature() {
        return secondaryHex != null && !secondaryHex.isBlank();
    }

    /**
     * Вычисляет приоритет специфичности сигнатуры для сортировки при сопоставлении.
     * Более длинные сигнатуры и сигнатуры с вторичной проверкой имеют более высокий приоритет.
     *
     * @return целочисленный вес специфичности
     */
    public int getSpecificityScore() {
        int primaryTokens = countHexTokens(magicHex);
        int secondaryTokens = hasSecondarySignature() ? countHexTokens(secondaryHex) + 10 : 0;
        return primaryTokens + secondaryTokens;
    }

    /**
     * Подсчитывает количество байтовых токенов в шестнадцатеричной строке сигнатуры.
     *
     * @param hex строка сигнатуры в hex-формате
     * @return количество байтов в шаблоне
     */
    private int countHexTokens(String hex) {
        if (hex == null || hex.isBlank()) {
            return 0;
        }
        return hex.trim().split("\\s+").length;
    }

    /**
     * Сравнивает две сигнатуры по уникальному идентификатору {@code id}.
     *
     * @param o сравниваемый объект
     * @return {@code true}, если идентификаторы совпадают
     */
    @Override
    public boolean equals(Object o) {
        if (this == o) {
            return true;
        }
        if (!(o instanceof FileSignature)) {
            return false;
        }
        FileSignature that = (FileSignature) o;
        return Objects.equals(id, that.id);
    }

    /**
     * Вычисляет хэш-код сигнатуры на основе ее идентификатора {@code id}.
     *
     * @return целочисленный хэш-код
     */
    @Override
    public int hashCode() {
        return Objects.hash(id);
    }

    /**
     * Возвращает краткое текстовое представление сигнатуры.
     *
     * @return форматированная строка с названием, расширением, hex-магией и смещением
     */
    @Override
    public String toString() {
        return String.format("%s (.%s) [%s @%d]", name, getExtension(), magicHex, offset);
    }
}
