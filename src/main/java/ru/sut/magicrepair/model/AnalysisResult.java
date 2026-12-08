package ru.sut.magicrepair.model;

import java.nio.file.Path;
import java.util.Optional;

/**
 * Неизменяемый объект, содержащий подробный результат анализа одного файла.
 *
 * @author Рыбкин Артём Игоревич
 * @version 1.0.0
 */
public class AnalysisResult {

    private final Path filePath;
    private final String currentExtension;
    private final FileSignature detectedSignature;
    private final MatchStatus status;
    private final long fileSizeBytes;
    private final String hexPreview;
    private final String details;

    /**
     * Создает экземпляр результата анализа файла.
     *
     * @param filePath          путь к проанализированному файлу
     * @param currentExtension  исходное расширение файла (пустая строка, если отсутствует)
     * @param detectedSignature определенная сигнатура формата или {@code null}
     * @param status            итоговый статус анализа
     * @param fileSizeBytes     размер файла в байтах
     * @param hexPreview        шестнадцатеричный дамп первых байтов файла
     * @param details           дополнительное пояснение результата или текст ошибки
     */
    public AnalysisResult(Path filePath,
                          String currentExtension,
                          FileSignature detectedSignature,
                          MatchStatus status,
                          long fileSizeBytes,
                          String hexPreview,
                          String details) {
        this.filePath = filePath;
        this.currentExtension = currentExtension == null ? "" : currentExtension;
        this.detectedSignature = detectedSignature;
        this.status = status;
        this.fileSizeBytes = fileSizeBytes;
        this.hexPreview = hexPreview == null ? "" : hexPreview;
        this.details = details == null ? "" : details;
    }

    /**
     * Возвращает путь к проанализированному файлу.
     *
     * @return путь к файлу
     */
    public Path getFilePath() {
        return filePath;
    }

    /**
     * Возвращает имя файла без родительского пути.
     *
     * @return имя файла
     */
    public String getFileName() {
        return filePath != null && filePath.getFileName() != null
                ? filePath.getFileName().toString()
                : "";
    }

    /**
     * Возвращает текущее расширение файла (без точки).
     *
     * @return текущее расширение или пустая строка
     */
    public String getCurrentExtension() {
        return currentExtension;
    }

    /**
     * Возвращает найденную сигнатуру формата в обертке {@link Optional}.
     *
     * @return {@link Optional} с найденной сигнатурой
     */
    public Optional<FileSignature> getDetectedSignature() {
        return Optional.ofNullable(detectedSignature);
    }

    /**
     * Возвращает определенное расширение файла (без точки) либо пустую строку.
     *
     * @return определенное расширение
     */
    public String getDetectedExtension() {
        return detectedSignature != null ? detectedSignature.getExtension() : "";
    }

    /**
     * Возвращает наименование определенного формата или строку-заглушку.
     *
     * @return наименование формата
     */
    public String getDetectedTypeName() {
        return detectedSignature != null ? detectedSignature.getName() : "Неизвестный формат";
    }

    /**
     * Возвращает статус результата анализа.
     *
     * @return статус {@link MatchStatus}
     */
    public MatchStatus getStatus() {
        return status;
    }

    /**
     * Возвращает размер проанализированного файла в байтах.
     *
     * @return размер файла
     */
    public long getFileSizeBytes() {
        return fileSizeBytes;
    }

    /**
     * Возвращает шестнадцатеричный дамп заголовка файла.
     *
     * @return строка hex-дампа
     */
    public String getHexPreview() {
        return hexPreview;
    }

    /**
     * Возвращает подробное пояснение результата анализа.
     *
     * @return пояснение или описание ошибки
     */
    public String getDetails() {
        return details;
    }

    /**
     * Проверяет, можно ли восстановить расширение для данного файла.
     *
     * @return {@code true}, если формат определен и требуется восстановление
     */
    public boolean canRestore() {
        return detectedSignature != null && status.requiresRestoration();
    }
}
