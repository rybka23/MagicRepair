package ru.sut.magicrepair.service;

import org.apache.logging.log4j.LogManager;
import org.apache.logging.log4j.Logger;
import ru.sut.magicrepair.model.FileSignature;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Path;
import java.util.Enumeration;
import java.util.HashSet;
import java.util.Optional;
import java.util.Set;
import java.util.zip.ZipEntry;
import java.util.zip.ZipFile;

/**
 * Инспектор контейнерных и текстовых форматов файлов.
 * <p>
 * Позволяет уточнить реальный тип файла для ZIP-контейнеров (DOCX, XLSX, PPTX, JAR, APK, EPUB, ODT)
 * и выполнить эвристический анализ текстовых форматов (JSON, HTML, XML, UTF-8 TXT),
 * которые не имеют фиксированных бинарных «магических чисел».
 * </p>
 *
 * @author Рыбкин Артём Игоревич
 * @version 1.0.0
 */
public class ContainerInspector {

    private static final Logger LOGGER = LogManager.getLogger(ContainerInspector.class);
    private static final int MAX_ZIP_ENTRIES_TO_SCAN = 200;

    /**
     * Уточняет тип файла, имеющего заголовок ZIP-архива, путем анализа его внутренних записей.
     *
     * @param filePath путь к анализируемому ZIP-файлу
     * @return уточненная сигнатура (например, DOCX или JAR), либо пустой {@link Optional}
     */
    public Optional<FileSignature> inspectZipContainer(Path filePath) {
        Set<String> entryNames = readZipEntryNames(filePath);
        if (entryNames.isEmpty()) {
            return Optional.empty();
        }
        if (entryNames.contains("word/document.xml")) {
            return Optional.of(createDerivedSignature("docx", "Microsoft Word Document (OOXML)",
                    "docx", "application/vnd.openxmlformats-officedocument.wordprocessingml.document",
                    "Документы", "Документ Microsoft Word на базе ZIP-контейнера"));
        }
        if (entryNames.contains("xl/workbook.xml")) {
            return Optional.of(createDerivedSignature("xlsx", "Microsoft Excel Workbook (OOXML)",
                    "xlsx", "application/vnd.openxmlformats-officedocument.spreadsheetml.sheet",
                    "Документы", "Электронная таблица Microsoft Excel на базе ZIP-контейнера"));
        }
        if (entryNames.contains("ppt/presentation.xml")) {
            return Optional.of(createDerivedSignature("pptx", "Microsoft PowerPoint Presentation (OOXML)",
                    "pptx", "application/vnd.openxmlformats-officedocument.presentationml.presentation",
                    "Документы", "Презентация Microsoft PowerPoint на базе ZIP-контейнера"));
        }
        if (entryNames.contains("AndroidManifest.xml")) {
            return Optional.of(createDerivedSignature("apk", "Android Application Package",
                    "apk", "application/vnd.android.package-archive",
                    "Исполняемые", "Установочный пакет приложения Android (APK)"));
        }
        if (entryNames.contains("META-INF/MANIFEST.MF")) {
            return Optional.of(createDerivedSignature("jar", "Java Archive (JAR)",
                    "jar", "application/java-archive",
                    "Исполняемые", "Исполняемый архив классов и ресурсов Java (JAR)"));
        }
        if (entryNames.contains("META-INF/container.xml") && entryNames.contains("mimetype")) {
            return Optional.of(createDerivedSignature("epub", "EPUB Electronic Book",
                    "epub", "application/epub+zip",
                    "Документы", "Электронная книга формата EPUB"));
        }
        if (entryNames.contains("content.xml") && entryNames.contains("mimetype")) {
            return Optional.of(createDerivedSignature("odt", "OpenDocument Text",
                    "odt", "application/vnd.oasis.opendocument.text",
                    "Документы", "Документ LibreOffice / OpenDocument"));
        }
        return Optional.empty();
    }

    /**
     * Выполняет эвристическое распознавание текстовых форматов (JSON, HTML, XML, TXT)
     * при отсутствии совпадений среди бинарных сигнатур.
     *
     * @param headerBytes первые байты файла
     * @return распознанная текстовая сигнатура или пустой {@link Optional}
     */
    public Optional<FileSignature> inspectTextHeuristic(byte[] headerBytes) {
        if (headerBytes == null || headerBytes.length == 0 || !isLikelyText(headerBytes)) {
            return Optional.empty();
        }
        String text = new String(headerBytes, StandardCharsets.UTF_8).trim();
        String lower = text.toLowerCase();
        if (lower.startsWith("<!doctype html") || lower.startsWith("<html")) {
            return Optional.of(createDerivedSignature("html", "HTML Document",
                    "html", "text/html", "Текст и веб", "Веб-страница HyperText Markup Language"));
        }
        if (lower.startsWith("<svg")) {
            return Optional.of(createDerivedSignature("svg", "SVG Vector Image",
                    "svg", "image/svg+xml", "Изображения", "Векторное изображение Scalable Vector Graphics"));
        }
        if ((text.startsWith("{") && text.contains(":")) || (text.startsWith("[") && text.contains("{"))) {
            return Optional.of(createDerivedSignature("json", "JSON Data File",
                    "json", "application/json", "Текст и веб", "Структурированные данные JavaScript Object Notation"));
        }
        return Optional.of(createDerivedSignature("txt", "Plain Text File (UTF-8)",
                "txt", "text/plain", "Текст и веб", "Текстовый файл в кодировке UTF-8 / ASCII"));
    }

    /**
     * Считывает имена записей оглавления ZIP-архива (не более {@code MAX_ZIP_ENTRIES_TO_SCAN}).
     *
     * @param filePath путь к ZIP-файлу
     * @return множество имен внутренних записей архива
     */
    private Set<String> readZipEntryNames(Path filePath) {
        Set<String> names = new HashSet<>();
        try (ZipFile zipFile = new ZipFile(filePath.toFile())) {
            Enumeration<? extends ZipEntry> entries = zipFile.entries();
            int count = 0;
            while (entries.hasMoreElements() && count < MAX_ZIP_ENTRIES_TO_SCAN) {
                names.add(entries.nextElement().getName());
                count++;
            }
        } catch (IOException | SecurityException ex) {
            LOGGER.debug("Не удалось открыть файл {} как ZIP-контейнер: {}", filePath, ex.getMessage());
        }
        return names;
    }

    /**
     * Проверяет, соответствует ли буфер байтов эвристике текстового файла
     * (отсутствие нулевых байтов и не менее 90% печатных или пробельных символов).
     *
     * @param data анализируемый массив байтов
     * @return {@code true}, если буфер вероятно содержит текст
     */
    private boolean isLikelyText(byte[] data) {
        int printableCount = 0;
        int checked = Math.min(data.length, 512);
        for (int i = 0; i < checked; i++) {
            int b = data[i] & 0xFF;
            if (b == 0) {
                return false;
            }
            if (b == '\n' || b == '\r' || b == '\t' || b >= 32) {
                printableCount++;
            }
        }
        return (double) printableCount / checked >= 0.90;
    }

    /**
     * Формирует производный объект {@link FileSignature} для контейнерного или текстового формата.
     *
     * @param id          идентификатор формата
     * @param name        название формата
     * @param extension   расширение без точки
     * @param mimeType    MIME-тип
     * @param category    категория формата
     * @param description текстовое описание
     * @return созданный экземпляр {@link FileSignature}
     */
    private FileSignature createDerivedSignature(String id,
                                                 String name,
                                                 String extension,
                                                 String mimeType,
                                                 String category,
                                                 String description) {
        return new FileSignature(id, name, extension, mimeType, category, "50 4B 03 04", 0, null, 0, description);
    }
}
