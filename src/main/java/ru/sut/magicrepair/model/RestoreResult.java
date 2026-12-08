package ru.sut.magicrepair.model;

import java.nio.file.Path;

/**
 * Неизменяемый результат операции восстановления расширения файла.
 *
 * @author Рыбкин Артём Игоревич
 * @version 1.0.0
 */
public class RestoreResult {

    private final Path sourcePath;
    private final Path targetPath;
    private final RestoreMode mode;
    private final boolean success;
    private final String message;

    /**
     * Создает объект результата восстановления расширения.
     *
     * @param sourcePath исходный путь к файлу
     * @param targetPath итоговый путь после переименования или копирования (может быть {@code null} при ошибке)
     * @param mode       использованный режим восстановления
     * @param success    флаг успешного выполнения операции
     * @param message    пояснительное сообщение
     */
    public RestoreResult(Path sourcePath,
                         Path targetPath,
                         RestoreMode mode,
                         boolean success,
                         String message) {
        this.sourcePath = sourcePath;
        this.targetPath = targetPath;
        this.mode = mode;
        this.success = success;
        this.message = message;
    }

    /**
     * Возвращает исходный путь файла.
     *
     * @return исходный путь
     */
    public Path getSourcePath() {
        return sourcePath;
    }

    /**
     * Возвращает итоговый путь восстановленного файла.
     *
     * @return целевой путь или {@code null} при неудаче
     */
    public Path getTargetPath() {
        return targetPath;
    }

    /**
     * Возвращает режим, в котором выполнялось восстановление.
     *
     * @return режим {@link RestoreMode}
     */
    public RestoreMode getMode() {
        return mode;
    }

    /**
     * Проверяет успешность операции восстановления.
     *
     * @return {@code true}, если расширение успешно восстановлено
     */
    public boolean isSuccess() {
        return success;
    }

    /**
     * Возвращает текстовое описание результата операции.
     *
     * @return сообщение о результате
     */
    public String getMessage() {
        return message;
    }
}
