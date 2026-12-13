package ru.sut.magicrepair.model;

/**
 * Режим восстановления расширения файла.
 *
 * @author Рыбкин Артём Игоревич
 * @version 1.0.0
 */
public enum RestoreMode {

    /**
     * Переименование исходного файла с добавлением или заменой расширения.
     */
    RENAME("Переименовать исходный файл"),

    /**
     * Создание копии файла с восстановленным расширением (исходный файл сохраняется).
     */
    COPY("Создать копию с новым расширением");

    private final String displayName;

    /**
     * Создает режим восстановления с описанием.
     *
     * @param displayName отображаемое название режима
     */
    RestoreMode(String displayName) {
        this.displayName = displayName;
    }

    /**
     * Возвращает отображаемое описание режима восстановления.
     *
     * @return название режима
     */
    public String getDisplayName() {
        return displayName;
    }
}
