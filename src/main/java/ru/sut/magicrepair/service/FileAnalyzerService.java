package ru.sut.magicrepair.service;

import org.apache.logging.log4j.LogManager;
import org.apache.logging.log4j.Logger;
import ru.sut.magicrepair.db.SignatureDatabase;
import ru.sut.magicrepair.model.AnalysisResult;
import ru.sut.magicrepair.model.FileSignature;
import ru.sut.magicrepair.model.MatchStatus;
import ru.sut.magicrepair.util.HexUtils;

import java.io.IOException;
import java.io.InputStream;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Collections;
import java.util.List;
import java.util.Optional;
import java.util.stream.Collectors;
import java.util.stream.Stream;

/**
 * Основной сервис анализа содержимого файлов и определения их реального типа.
 * <p>
 * Считывает заголовок файла, сопоставляет его с базой данных «магических чисел»
 * с применением Java Stream API, при необходимости уточняет контейнерный или
 * текстовый формат и формирует подробный объект {@link AnalysisResult}.
 * </p>
 *
 * @author Рыбкин Артём Игоревич
 * @version 1.0.0
 */
public class FileAnalyzerService {

    private static final Logger LOGGER = LogManager.getLogger(FileAnalyzerService.class);
    private static final int HEADER_BUFFER_SIZE = 1024;
    private static final int HEX_PREVIEW_BYTES = 64;

    private final SignatureDatabase database;
    private final MagicByteMatcher matcher;
    private final ContainerInspector containerInspector;

    /**
     * Создает сервис анализа с указанной базой данных сигнатур.
     *
     * @param database база данных сигнатур
     */
    public FileAnalyzerService(SignatureDatabase database) {
        this(database, new MagicByteMatcher(), new ContainerInspector());
    }

    /**
     * Создает сервис анализа с явным внедрением всех зависимостей.
     *
     * @param database           база данных сигнатур
     * @param matcher            компонент сопоставления байтов
     * @param containerInspector инспектор контейнерных и текстовых форматов
     */
    public FileAnalyzerService(SignatureDatabase database,
                               MagicByteMatcher matcher,
                               ContainerInspector containerInspector) {
        this.database = database;
        this.matcher = matcher;
        this.containerInspector = containerInspector;
    }

    /**
     * Анализирует один файл и определяет его реальный формат по содержимому.
     * Все ошибки чтения перехватываются и возвращаются в виде безопасного результата {@link MatchStatus#READ_ERROR}.
     *
     * @param filePath путь к анализируемому файлу
     * @return результат анализа {@link AnalysisResult}
     */
    public AnalysisResult analyzeFile(Path filePath) {
        if (filePath == null) {
            return createErrorResult(null, "Путь к файлу не указан");
        }
        String currentExt = extractExtension(filePath);
        if (!Files.exists(filePath)) {
            LOGGER.warn("Файл не найден: {}", filePath);
            return createErrorResult(filePath, "Файл не существует");
        }
        if (Files.isDirectory(filePath)) {
            LOGGER.warn("Указанный путь является каталогом: {}", filePath);
            return createErrorResult(filePath, "Указанный путь является каталогом, а не файлом");
        }
        if (!Files.isReadable(filePath)) {
            LOGGER.warn("Нет прав на чтение файла: {}", filePath);
            return createErrorResult(filePath, "Отсутствуют права на чтение файла");
        }

        try {
            long size = Files.size(filePath);
            if (size == 0) {
                LOGGER.info("Файл пустой (0 байт): {}", filePath);
                return new AnalysisResult(filePath, currentExt, null, MatchStatus.EMPTY_FILE,
                        0, "(пустой файл)", "Файл имеет нулевой размер — сигнатура отсутствует");
            }
            byte[] header = readHeaderBytes(filePath);
            String hexDump = HexUtils.formatHexDump(header, HEX_PREVIEW_BYTES);
            Optional<FileSignature> detected = detectSignature(filePath, header);
            return buildAnalysisResult(filePath, currentExt, detected.orElse(null), size, hexDump);
        } catch (IOException | SecurityException ex) {
            LOGGER.error("Ошибка чтения файла {}: {}", filePath, ex.getMessage(), ex);
            return createErrorResult(filePath, "Ошибка ввода-вывода: " + ex.getMessage());
        }
    }

    /**
     * Выполняет пакетный анализ всех обычных файлов в указанной директории.
     *
     * @param directoryPath путь к каталогу
     * @param recursive     если {@code true}, сканируются также вложенные подкаталоги
     * @return список результатов анализа
     */
    public List<AnalysisResult> analyzeDirectory(Path directoryPath, boolean recursive) {
        if (directoryPath == null || !Files.isDirectory(directoryPath)) {
            LOGGER.warn("Некорректная директория для пакетного анализа: {}", directoryPath);
            return Collections.emptyList();
        }
        int maxDepth = recursive ? Integer.MAX_VALUE : 1;
        try (Stream<Path> paths = Files.walk(directoryPath, maxDepth)) {
            List<AnalysisResult> results = paths
                    .filter(Files::isRegularFile)
                    .map(this::analyzeFile)
                    .collect(Collectors.toList());
            LOGGER.info("Пакетный анализ каталога {} завершен: обработано {} файлов", directoryPath, results.size());
            return results;
        } catch (IOException | SecurityException ex) {
            LOGGER.error("Ошибка обхода каталога {}: {}", directoryPath, ex.getMessage(), ex);
            return Collections.emptyList();
        }
    }

    /**
     * Извлекает текущее расширение файла в нижнем регистре без ведущей точки.
     *
     * @param filePath путь к файлу
     * @return расширение или пустая строка, если расширение отсутствует
     */
    public String extractExtension(Path filePath) {
        if (filePath == null || filePath.getFileName() == null) {
            return "";
        }
        String name = filePath.getFileName().toString();
        int lastDot = name.lastIndexOf('.');
        if (lastDot <= 0 || lastDot == name.length() - 1) {
            return "";
        }
        return FileSignature.normalizeExtension(name.substring(lastDot + 1));
    }

    /**
     * Определяет сигнатуру файла: сначала ищет совпадение по бинарным «магическим числам»,
     * для ZIP уточняет контейнерный формат, а при отсутствии совпадений запускает текстовую эвристику.
     *
     * @param filePath путь к анализируемому файлу
     * @param header   буфер первых байтов файла
     * @return {@link Optional} с найденной сигнатурой
     */
    private Optional<FileSignature> detectSignature(Path filePath, byte[] header) {
        Optional<FileSignature> binaryMatch = database.getAllSortedBySpecificity().stream()
                .filter(sig -> matcher.matches(header, sig))
                .findFirst();

        if (binaryMatch.isPresent()) {
            FileSignature matched = binaryMatch.get();
            if ("zip".equals(matched.getExtension())) {
                return containerInspector.inspectZipContainer(filePath).or(() -> binaryMatch);
            }
            return binaryMatch;
        }
        return containerInspector.inspectTextHeuristic(header);
    }

    /**
     * Формирует итоговый объект {@link AnalysisResult} на основании результатов сопоставления.
     *
     * @param filePath   путь к файлу
     * @param currentExt текущее расширение файла
     * @param signature  найденная сигнатура или {@code null}
     * @param size       размер файла в байтах
     * @param hexDump    шестнадцатеричный дамп заголовка
     * @return заполненный результат анализа
     */
    private AnalysisResult buildAnalysisResult(Path filePath,
                                               String currentExt,
                                               FileSignature signature,
                                               long size,
                                               String hexDump) {
        if (signature == null) {
            LOGGER.info("Формат файла {} не определен", filePath.getFileName());
            return new AnalysisResult(filePath, currentExt, null, MatchStatus.UNKNOWN_TYPE,
                    size, hexDump, "Сигнатура не найдена в базе данных");
        }
        MatchStatus status = resolveStatus(currentExt, signature.getExtension());
        String details = buildDetailsMessage(status, currentExt, signature);
        LOGGER.info("Анализ {}: статус={}, тип={} (.{})",
                filePath.getFileName(), status, signature.getName(), signature.getExtension());
        return new AnalysisResult(filePath, currentExt, signature, status, size, hexDump, details);
    }

    /**
     * Вычисляет статус соответствия текущего и определенного расширений файла.
     *
     * @param currentExt  текущее расширение из имени файла
     * @param detectedExt определенное по содержимому расширение
     * @return статус {@link MatchStatus}
     */
    private MatchStatus resolveStatus(String currentExt, String detectedExt) {
        if (currentExt.isBlank()) {
            return MatchStatus.MISSING_EXTENSION;
        }
        if (areEquivalentExtensions(currentExt, detectedExt)) {
            return MatchStatus.EXACT_MATCH;
        }
        return MatchStatus.WRONG_EXTENSION;
    }

    /**
     * Проверяет эквивалентность расширений, относящихся к одной бинарной сигнатуре
     * (например, {@code jpg}/{@code jpeg}, {@code exe}/{@code dll}/{@code sys}).
     *
     * @param currentExt  текущее расширение
     * @param detectedExt определенное расширение
     * @return {@code true}, если расширения считаются эквивалентными
     */
    private boolean areEquivalentExtensions(String currentExt, String detectedExt) {
        if (currentExt.equalsIgnoreCase(detectedExt)) {
            return true;
        }
        if ("jpg".equals(detectedExt) && "jpeg".equals(currentExt)) {
            return true;
        }
        if ("tif".equals(detectedExt) && "tiff".equals(currentExt)) {
            return true;
        }
        if ("exe".equals(detectedExt) && ("dll".equals(currentExt) || "sys".equals(currentExt))) {
            return true;
        }
        if ("doc".equals(detectedExt) && ("xls".equals(currentExt) || "ppt".equals(currentExt))) {
            return true;
        }
        return "html".equals(detectedExt) && "htm".equals(currentExt);
    }

    /**
     * Формирует человекочитаемое текстовое заключение по итогам анализа файла.
     *
     * @param status     статус анализа
     * @param currentExt текущее расширение
     * @param signature  определенная сигнатура
     * @return строка с пояснением результата
     */
    private String buildDetailsMessage(MatchStatus status, String currentExt, FileSignature signature) {
        switch (status) {
            case EXACT_MATCH:
                return String.format("Расширение .%s соответствует формату %s", currentExt, signature.getName());
            case MISSING_EXTENSION:
                return String.format("У файла отсутствует расширение. Рекомендуется восстановить: .%s (%s)",
                        signature.getExtension(), signature.getName());
            case WRONG_EXTENSION:
                return String.format("Текущее расширение .%s не совпадает с содержимым (%s, рекомендуется .%s)",
                        currentExt, signature.getName(), signature.getExtension());
            default:
                return signature.getDescription();
        }
    }

    /**
     * Безопасно считывает первые байты файла (не более {@code HEADER_BUFFER_SIZE})
     * и обрезает буфер до фактически прочитанной длины.
     *
     * @param filePath путь к читаемому файлу
     * @return массив считанных байтов заголовка
     * @throws IOException при ошибке чтения файла
     */
    private byte[] readHeaderBytes(Path filePath) throws IOException {
        try (InputStream in = Files.newInputStream(filePath)) {
            byte[] buffer = new byte[HEADER_BUFFER_SIZE];
            int totalRead = 0;
            int bytesRead;
            while (totalRead < buffer.length
                    && (bytesRead = in.read(buffer, totalRead, buffer.length - totalRead)) != -1) {
                totalRead += bytesRead;
            }
            if (totalRead == buffer.length) {
                return buffer;
            }
            byte[] exact = new byte[totalRead];
            System.arraycopy(buffer, 0, exact, 0, totalRead);
            return exact;
        }
    }

    /**
     * Создает объект результата анализа со статусом ошибки чтения {@link MatchStatus#READ_ERROR}.
     *
     * @param filePath путь к файлу
     * @param message  описание причины ошибки
     * @return результат с информацией об ошибке
     */
    private AnalysisResult createErrorResult(Path filePath, String message) {
        return new AnalysisResult(filePath, extractExtension(filePath), null,
                MatchStatus.READ_ERROR, 0, "", message);
    }
}
