package ru.sut.magicrepair;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import ru.sut.magicrepair.db.SignatureDatabase;
import ru.sut.magicrepair.model.FileSignature;

import java.io.IOException;
import java.nio.file.Path;
import java.util.List;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * Модульные тесты для базы данных сигнатур {@link SignatureDatabase}.
 */
class SignatureDatabaseTest {

    @Test
    void loadsBuiltInSignaturesAndCategories() {
        SignatureDatabase db = new SignatureDatabase();
        assertTrue(db.size() >= 45, "Встроенная база должна содержать не менее 45 сигнатур");
        assertTrue(db.findByExtension("png").isPresent());
        assertTrue(db.findByExtension(".PDF").isPresent());
        assertFalse(db.getCategories().isEmpty());
    }

    @Test
    void searchesAndFiltersWithStreamApi() {
        SignatureDatabase db = new SignatureDatabase();
        List<FileSignature> images = db.findByCategory("Изображения");
        assertFalse(images.isEmpty());
        assertTrue(images.stream().allMatch(s -> "Изображения".equals(s.getCategory())));

        List<FileSignature> searchPdf = db.search("PDF");
        assertTrue(searchPdf.stream().anyMatch(s -> "pdf".equals(s.getExtension())));

        Map<String, Long> stats = db.getCategoryStatistics();
        assertTrue(stats.get("Архивы") >= 5);
    }

    @Test
    void addsSavesAndReloadsCustomSignature(@TempDir Path tempDir) throws IOException {
        SignatureDatabase db = new SignatureDatabase();
        FileSignature custom = new FileSignature("custom_test", "My Test Format", "mtf",
                "application/octet-stream", "Пользовательские", "AA BB CC DD", 0, null, 0, "Тест");
        db.addSignature(custom);

        Path savedFile = tempDir.resolve("custom.json");
        db.saveToFile(savedFile);

        SignatureDatabase reloaded = new SignatureDatabase(List.of());
        int loadedCount = reloaded.loadCustomSignatures(savedFile);
        assertEquals(db.size(), loadedCount);
        assertTrue(reloaded.findByExtension("mtf").isPresent());
    }

    @Test
    void rejectsInvalidSignature() {
        SignatureDatabase db = new SignatureDatabase(List.of());
        FileSignature invalid = new FileSignature("bad", "Bad", "bad", "text/plain",
                "Тест", "NOT_HEX", 0, null, 0, "");
        assertThrows(IllegalArgumentException.class, () -> db.addSignature(invalid));
    }
}
