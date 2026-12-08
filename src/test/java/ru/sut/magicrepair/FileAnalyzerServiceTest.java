package ru.sut.magicrepair;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import ru.sut.magicrepair.db.SignatureDatabase;
import ru.sut.magicrepair.model.AnalysisResult;
import ru.sut.magicrepair.model.MatchStatus;
import ru.sut.magicrepair.service.FileAnalyzerService;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import java.util.zip.ZipEntry;
import java.util.zip.ZipOutputStream;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * Модульные тесты для сервиса анализа файлов {@link FileAnalyzerService}.
 */
class FileAnalyzerServiceTest {

    private FileAnalyzerService analyzer;

    @BeforeEach
    void setUp() {
        analyzer = new FileAnalyzerService(new SignatureDatabase());
    }

    @Test
    void detectsPngWithMissingExtension(@TempDir Path tempDir) throws IOException {
        Path file = tempDir.resolve("image_without_ext");
        Files.write(file, new byte[]{(byte) 0x89, 0x50, 0x4E, 0x47, 0x0D, 0x0A, 0x1A, 0x0A, 0x00, 0x00});

        AnalysisResult result = analyzer.analyzeFile(file);
        assertEquals(MatchStatus.MISSING_EXTENSION, result.getStatus());
        assertEquals("png", result.getDetectedExtension());
        assertTrue(result.canRestore());
    }

    @Test
    void detectsPdfDisguisedAsTxt(@TempDir Path tempDir) throws IOException {
        Path file = tempDir.resolve("document.txt");
        Files.write(file, "%PDF-1.7\n1 0 obj\n".getBytes(StandardCharsets.US_ASCII));

        AnalysisResult result = analyzer.analyzeFile(file);
        assertEquals(MatchStatus.WRONG_EXTENSION, result.getStatus());
        assertEquals("pdf", result.getDetectedExtension());
    }

    @Test
    void detectsExactMatchForJpeg(@TempDir Path tempDir) throws IOException {
        Path file = tempDir.resolve("photo.jpeg");
        Files.write(file, new byte[]{(byte) 0xFF, (byte) 0xD8, (byte) 0xFF, (byte) 0xE0, 0x00, 0x10});

        AnalysisResult result = analyzer.analyzeFile(file);
        assertEquals(MatchStatus.EXACT_MATCH, result.getStatus());
        assertEquals("jpg", result.getDetectedExtension());
    }

    @Test
    void inspectsDocxInsideZipContainer(@TempDir Path tempDir) throws IOException {
        Path fakeDocx = tempDir.resolve("report_broken");
        try (ZipOutputStream zos = new ZipOutputStream(Files.newOutputStream(fakeDocx))) {
            zos.putNextEntry(new ZipEntry("word/document.xml"));
            zos.write("<w:document/>".getBytes(StandardCharsets.UTF_8));
            zos.closeEntry();
        }

        AnalysisResult result = analyzer.analyzeFile(fakeDocx);
        assertEquals(MatchStatus.MISSING_EXTENSION, result.getStatus());
        assertEquals("docx", result.getDetectedExtension());
    }

    @Test
    void handlesEmptyUnknownAndMissingFilesSafely(@TempDir Path tempDir) throws IOException {
        Path empty = tempDir.resolve("empty_file");
        Files.createFile(empty);
        assertEquals(MatchStatus.EMPTY_FILE, analyzer.analyzeFile(empty).getStatus());

        Path unknown = tempDir.resolve("random.bin");
        Files.write(unknown, new byte[]{0x00, 0x01, 0x02, 0x03, (byte) 0xFE, (byte) 0xED});
        assertEquals(MatchStatus.UNKNOWN_TYPE, analyzer.analyzeFile(unknown).getStatus());

        Path missing = tempDir.resolve("does_not_exist");
        assertEquals(MatchStatus.READ_ERROR, analyzer.analyzeFile(missing).getStatus());
    }

    @Test
    void analyzesDirectoryInBatch(@TempDir Path tempDir) throws IOException {
        Files.write(tempDir.resolve("a"), new byte[]{(byte) 0x89, 0x50, 0x4E, 0x47, 0x0D, 0x0A, 0x1A, 0x0A});
        Files.write(tempDir.resolve("b"), new byte[]{0x47, 0x49, 0x46, 0x38, 0x39, 0x61});

        List<AnalysisResult> results = analyzer.analyzeDirectory(tempDir, false);
        assertEquals(2, results.size());
    }
}
