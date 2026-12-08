package ru.sut.magicrepair;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import ru.sut.magicrepair.db.SignatureDatabase;
import ru.sut.magicrepair.model.AnalysisResult;
import ru.sut.magicrepair.model.RestoreMode;
import ru.sut.magicrepair.model.RestoreResult;
import ru.sut.magicrepair.service.ExtensionRestorerService;
import ru.sut.magicrepair.service.FileAnalyzerService;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * Модульные тесты для сервиса восстановления расширений {@link ExtensionRestorerService}.
 */
class ExtensionRestorerServiceTest {

    private final FileAnalyzerService analyzer = new FileAnalyzerService(new SignatureDatabase());
    private final ExtensionRestorerService restorer = new ExtensionRestorerService();

    @Test
    void restoresExtensionByRenaming(@TempDir Path tempDir) throws IOException {
        Path file = tempDir.resolve("picture_no_ext");
        Files.write(file, new byte[]{(byte) 0x89, 0x50, 0x4E, 0x47, 0x0D, 0x0A, 0x1A, 0x0A});

        AnalysisResult analysis = analyzer.analyzeFile(file);
        RestoreResult result = restorer.restore(analysis, RestoreMode.RENAME);

        assertTrue(result.isSuccess());
        assertEquals("picture_no_ext.png", result.getTargetPath().getFileName().toString());
        assertFalse(Files.exists(file));
        assertTrue(Files.exists(result.getTargetPath()));
    }

    @Test
    void restoresExtensionByCopyingWithoutOverwritingExisting(@TempDir Path tempDir) throws IOException {
        Path file = tempDir.resolve("sample.txt");
        Files.write(file, new byte[]{(byte) 0xFF, (byte) 0xD8, (byte) 0xFF, (byte) 0xE0});
        // Создаем конфликтующий файл sample.jpg, чтобы проверить защиту от перезаписи
        Files.write(tempDir.resolve("sample.jpg"), new byte[]{0x01, 0x02});

        AnalysisResult analysis = analyzer.analyzeFile(file);
        RestoreResult result = restorer.restore(analysis, RestoreMode.COPY);

        assertTrue(result.isSuccess());
        assertEquals("sample_restored.jpg", result.getTargetPath().getFileName().toString());
        assertTrue(Files.exists(file));
        assertTrue(Files.exists(result.getTargetPath()));
    }

    @Test
    void skipsRestorationWhenAlreadyMatched(@TempDir Path tempDir) throws IOException {
        Path file = tempDir.resolve("ok.png");
        Files.write(file, new byte[]{(byte) 0x89, 0x50, 0x4E, 0x47, 0x0D, 0x0A, 0x1A, 0x0A});

        AnalysisResult analysis = analyzer.analyzeFile(file);
        RestoreResult result = restorer.restore(analysis, RestoreMode.RENAME);

        assertFalse(result.isSuccess());
        assertTrue(Files.exists(file));
    }
}
