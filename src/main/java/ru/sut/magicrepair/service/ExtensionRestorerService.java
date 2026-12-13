package ru.sut.magicrepair.service;

import org.apache.logging.log4j.LogManager;
import org.apache.logging.log4j.Logger;
import ru.sut.magicrepair.model.AnalysisResult;
import ru.sut.magicrepair.model.RestoreMode;
import ru.sut.magicrepair.model.RestoreResult;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import java.util.stream.Collectors;

/**
 * Сервис безопасного восстановления расширений файлов на основании результатов анализа.
 * <p>
 * Поддерживает два режима работы: переименование исходного файла ({@link RestoreMode#RENAME})
 * и создание копии с восстановленным расширением ({@link RestoreMode#COPY}). При совпадении
 * имени с уже существующим файлом автоматически подбирается уникальное имя без перезаписи.
 * </p>
 *
 * @author Рыбкин Артём Игоревич
 * @version 1.0.0
 */
public class ExtensionRestorerService {

    private static final Logger LOGGER = LogManager.getLogger(ExtensionRestorerService.class);

    /**
     * Восстанавливает расширение одного файла по результату его анализа.
     *
     * @param analysisResult результат предварительного анализа
     * @param mode           режим восстановления (переименование или копирование)
     * @return результат операции {@link RestoreResult}
     */
    public RestoreResult restore(AnalysisResult analysisResult, RestoreMode mode) {
        if (analysisResult == null || analysisResult.getFilePath() == null) {
            return new RestoreResult(null, null, mode, false, "Результат анализа отсутствует");
        }
        Path source = analysisResult.getFilePath();
        if (!analysisResult.canRestore()) {
            String reason = "Восстановление не требуется или формат не определен (" + analysisResult.getStatus().getDisplayName() + ")";
            LOGGER.info("Пропуск восстановления для {}: {}", source.getFileName(), reason);
            return new RestoreResult(source, null, mode, false, reason);
        }

        String newExtension = analysisResult.getDetectedExtension();
        Path targetPath = buildUniqueTargetPath(source, newExtension);

        try {
            if (mode == RestoreMode.COPY) {
                Files.copy(source, targetPath);
                LOGGER.info("Создана копия с восстановленным расширением: {} -> {}", source, targetPath);
                return new RestoreResult(source, targetPath, mode, true,
                        "Создана копия файла: " + targetPath.getFileName());
            }
            Files.move(source, targetPath);
            LOGGER.info("Файл успешно переименован: {} -> {}", source, targetPath);
            return new RestoreResult(source, targetPath, mode, true,
                    "Файл переименован в: " + targetPath.getFileName());
        } catch (IOException | SecurityException ex) {
            LOGGER.error("Ошибка при восстановлении расширения файла {}: {}", source, ex.getMessage(), ex);
            return new RestoreResult(source, null, mode, false,
                    "Ошибка файловой системы: " + ex.getMessage());
        }
    }

    /**
     * Выполняет пакетное восстановление всех файлов из списка результатов, для которых это требуется.
     *
     * @param results список результатов анализа
     * @param mode    режим восстановления
     * @return список результатов восстановления
     */
    public List<RestoreResult> restoreBatch(List<AnalysisResult> results, RestoreMode mode) {
        return results.stream()
                .filter(AnalysisResult::canRestore)
                .map(result -> restore(result, mode))
                .collect(Collectors.toList());
    }

    /**
     * Вычисляет безопасный целевой путь с новым расширением, не перезаписывая существующие файлы.
     *
     * @param source       исходный путь файла
     * @param newExtension новое расширение без точки
     * @return уникальный целевой путь
     */
    public Path buildUniqueTargetPath(Path source, String newExtension) {
        String baseName = stripExtension(source.getFileName().toString());
        Path parent = source.getParent();
        Path candidate = resolveSibling(parent, baseName + "." + newExtension);
        if (!Files.exists(candidate)) {
            return candidate;
        }
        for (int counter = 1; counter < Integer.MAX_VALUE; counter++) {
            String suffix = counter == 1 ? "_restored" : "_restored_" + counter;
            Path alternative = resolveSibling(parent, baseName + suffix + "." + newExtension);
            if (!Files.exists(alternative)) {
                return alternative;
            }
        }
        throw new IllegalStateException("Не удалось подобрать свободное имя файла для " + source.getFileName());
    }

    /**
     * Формирует путь к файлу в той же родительской директории.
     *
     * @param parent   родительская директория (может быть {@code null})
     * @param fileName имя целевого файла
     * @return итоговый путь {@link Path}
     */
    private Path resolveSibling(Path parent, String fileName) {
        return parent != null ? parent.resolve(fileName) : Path.of(fileName);
    }

    /**
     * Удаляет текущее расширение из имени файла, сохраняя скрытые файлы (начинающиеся с точки).
     *
     * @param fileName исходное имя файла
     * @return базовое имя файла без расширения
     */
    private String stripExtension(String fileName) {
        int lastDot = fileName.lastIndexOf('.');
        if (lastDot <= 0) {
            return fileName;
        }
        return fileName.substring(0, lastDot);
    }
}
