package ru.sut.magicrepair.db;

import com.google.gson.Gson;
import com.google.gson.GsonBuilder;
import com.google.gson.JsonParseException;
import com.google.gson.reflect.TypeToken;
import org.apache.logging.log4j.LogManager;
import org.apache.logging.log4j.Logger;
import ru.sut.magicrepair.model.FileSignature;
import ru.sut.magicrepair.util.HexUtils;

import java.io.IOException;
import java.io.InputStream;
import java.io.InputStreamReader;
import java.io.Reader;
import java.io.Writer;
import java.lang.reflect.Type;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.stream.Collectors;

/**
 * База данных сигнатур файловых форматов («магических чисел»).
 * <p>
 * Загружает встроенный JSON-каталог сигнатур из ресурсов приложения и позволяет
 * подгружать, добавлять и сохранять пользовательские сигнатуры. Для поиска,
 * фильтрации, сортировки и сбора статистики используется Java Stream API.
 * </p>
 *
 * @author Рыбкин Артём Игоревич
 * @version 1.0.0
 */
public class SignatureDatabase {

    private static final Logger LOGGER = LogManager.getLogger(SignatureDatabase.class);
    private static final String DEFAULT_RESOURCE_PATH = "/signatures/signatures.json";
    private static final Type SIGNATURE_LIST_TYPE = new TypeToken<List<FileSignature>>() { }.getType();

    private final List<FileSignature> signatures = new ArrayList<>();
    private final Gson gson = new GsonBuilder().setPrettyPrinting().create();

    /**
     * Создает базу данных и загружает встроенный набор сигнатур из ресурсов.
     */
    public SignatureDatabase() {
        loadBuiltInSignatures();
    }

    /**
     * Создает базу данных из переданного списка сигнатур (удобно для модульного тестирования).
     *
     * @param initialSignatures начальный список сигнатур
     */
    public SignatureDatabase(List<FileSignature> initialSignatures) {
        if (initialSignatures != null) {
            initialSignatures.stream()
                    .filter(this::isValidSignature)
                    .forEach(signatures::add);
        }
    }

    /**
     * Загружает встроенные сигнатуры из файла ресурсов {@code /signatures/signatures.json}.
     */
    public final void loadBuiltInSignatures() {
        try (InputStream stream = getClass().getResourceAsStream(DEFAULT_RESOURCE_PATH)) {
            if (stream == null) {
                LOGGER.error("Не найден встроенный файл базы сигнатур: {}", DEFAULT_RESOURCE_PATH);
                return;
            }
            try (Reader reader = new InputStreamReader(stream, StandardCharsets.UTF_8)) {
                List<FileSignature> loaded = gson.fromJson(reader, SIGNATURE_LIST_TYPE);
                if (loaded != null) {
                    loaded.stream()
                            .filter(this::isValidSignature)
                            .forEach(this::addOrReplaceSignature);
                }
                LOGGER.info("Загружено {} встроенных сигнатур файловых форматов", signatures.size());
            }
        } catch (Exception ex) {
            LOGGER.error("Ошибка загрузки встроенной базы сигнатур: {}", ex.getMessage(), ex);
        }
    }

    /**
     * Загружает дополнительные пользовательские сигнатуры из внешнего JSON-файла.
     *
     * @param jsonFile путь к JSON-файлу с пользовательскими сигнатурами
     * @return количество успешно добавленных записей
     * @throws IOException при ошибке чтения файла
     */
    public int loadCustomSignatures(Path jsonFile) throws IOException {
        if (jsonFile == null || !Files.exists(jsonFile)) {
            return 0;
        }
        try (Reader reader = Files.newBufferedReader(jsonFile, StandardCharsets.UTF_8)) {
            List<FileSignature> loaded = gson.fromJson(reader, SIGNATURE_LIST_TYPE);
            if (loaded == null) {
                return 0;
            }
            List<FileSignature> valid = loaded.stream()
                    .filter(this::isValidSignature)
                    .collect(Collectors.toList());
            valid.forEach(this::addOrReplaceSignature);
            LOGGER.info("Загружено {} пользовательских сигнатур из {}", valid.size(), jsonFile);
            return valid.size();
        } catch (JsonParseException ex) {
            LOGGER.error("Поврежденный JSON в пользовательской базе сигнатур {}: {}", jsonFile, ex.getMessage());
            throw new IOException("Некорректный формат JSON в файле " + jsonFile + ": " + ex.getMessage(), ex);
        }
    }

    /**
     * Сохраняет текущую базу сигнатур в указанный JSON-файл.
     *
     * @param targetFile путь к целевому файлу
     * @throws IOException при ошибке записи файла
     */
    public void saveToFile(Path targetFile) throws IOException {
        if (targetFile.getParent() != null) {
            Files.createDirectories(targetFile.getParent());
        }
        try (Writer writer = Files.newBufferedWriter(targetFile, StandardCharsets.UTF_8)) {
            gson.toJson(signatures, writer);
            LOGGER.info("База сигнатур ({} записей) сохранена в {}", signatures.size(), targetFile);
        }
    }

    /**
     * Добавляет новую сигнатуру или обновляет существующую с тем же идентификатором.
     *
     * @param signature добавляемая сигнатура
     * @throws IllegalArgumentException если сигнатура не прошла валидацию
     */
    public void addSignature(FileSignature signature) {
        if (!isValidSignature(signature)) {
            throw new IllegalArgumentException("Некорректные данные сигнатуры (проверьте расширение и hex-последовательность)");
        }
        addOrReplaceSignature(signature);
        LOGGER.info("Добавлена сигнатура: {}", signature);
    }

    /**
     * Возвращает список всех сигнатур, отсортированных по убыванию специфичности
     * (сначала проверяются более длинные и составные сигнатуры).
     *
     * @return отсортированный список сигнатур
     */
    public List<FileSignature> getAllSortedBySpecificity() {
        return signatures.stream()
                .sorted(Comparator.comparingInt(FileSignature::getSpecificityScore).reversed()
                        .thenComparing(FileSignature::getName))
                .collect(Collectors.toList());
    }

    /**
     * Выполняет поиск сигнатур по текстовому запросу (имя, расширение, категория, hex или описание).
     *
     * @param query поисковый запрос
     * @return список подходящих сигнатур
     */
    public List<FileSignature> search(String query) {
        if (query == null || query.isBlank()) {
            return getAllSortedBySpecificity();
        }
        String normalized = query.trim().toLowerCase();
        return signatures.stream()
                .filter(sig -> matchesQuery(sig, normalized))
                .sorted(Comparator.comparing(FileSignature::getCategory)
                        .thenComparing(FileSignature::getName))
                .collect(Collectors.toList());
    }

    /**
     * Фильтрует сигнатуры по заданной категории.
     *
     * @param category название категории (или «Все» для получения полного списка)
     * @return список сигнатур указанной категории
     */
    public List<FileSignature> findByCategory(String category) {
        if (category == null || category.isBlank() || "Все".equalsIgnoreCase(category)) {
            return getAllSortedBySpecificity();
        }
        return signatures.stream()
                .filter(sig -> category.equalsIgnoreCase(sig.getCategory()))
                .sorted(Comparator.comparing(FileSignature::getName))
                .collect(Collectors.toList());
    }

    /**
     * Возвращает уникальные категории форматов в алфавитном порядке.
     *
     * @return список категорий
     */
    public List<String> getCategories() {
        return signatures.stream()
                .map(FileSignature::getCategory)
                .filter(cat -> cat != null && !cat.isBlank())
                .distinct()
                .sorted()
                .collect(Collectors.toList());
    }

    /**
     * Ищет сигнатуру по расширению файла.
     *
     * @param extension расширение файла (с точкой или без)
     * @return {@link Optional} с первой найденной сигнатурой
     */
    public Optional<FileSignature> findByExtension(String extension) {
        String normalized = FileSignature.normalizeExtension(extension);
        return signatures.stream()
                .filter(sig -> sig.getExtension().equals(normalized))
                .findFirst();
    }

    /**
     * Возвращает статистику количества сигнатур по каждой категории.
     *
     * @return отображение «категория -> количество сигнатур»
     */
    public Map<String, Long> getCategoryStatistics() {
        return signatures.stream()
                .collect(Collectors.groupingBy(FileSignature::getCategory, Collectors.counting()));
    }

    /**
     * Возвращает общее количество загруженных сигнатур.
     *
     * @return число записей в базе
     */
    public int size() {
        return signatures.size();
    }

    /**
     * Добавляет сигнатуру в список, предварительно удаляя существующую запись с таким же {@code id}.
     *
     * @param signature добавляемая или обновляемая сигнатура
     */
    private void addOrReplaceSignature(FileSignature signature) {
        signatures.removeIf(existing -> existing.getId() != null && existing.getId().equals(signature.getId()));
        signatures.add(signature);
    }

    /**
     * Проверяет корректность обязательных полей сигнатуры и валидность hex-шаблонов.
     *
     * @param sig проверяемая сигнатура
     * @return {@code true}, если сигнатура валидна
     */
    private boolean isValidSignature(FileSignature sig) {
        if (sig == null || sig.getName() == null || sig.getName().isBlank()) {
            return false;
        }
        if (sig.getExtension().isBlank() || !HexUtils.isValidHexPattern(sig.getMagicHex())) {
            return false;
        }
        return !sig.hasSecondarySignature() || HexUtils.isValidHexPattern(sig.getSecondaryHex());
    }

    /**
     * Проверяет соответствие сигнатуры поисковому запросу по основным текстовым полям.
     *
     * @param sig   проверяемая сигнатура
     * @param query нормализованный запрос в нижнем регистре
     * @return {@code true}, если найдено совпадение хотя бы по одному полю
     */
    private boolean matchesQuery(FileSignature sig, String query) {
        return containsIgnoreCase(sig.getName(), query)
                || containsIgnoreCase(sig.getExtension(), query)
                || containsIgnoreCase(sig.getCategory(), query)
                || containsIgnoreCase(sig.getMagicHex(), query)
                || containsIgnoreCase(sig.getDescription(), query);
    }

    /**
     * Выполняет регистронезависимую проверку вхождения подстроки с защитой от {@code null}.
     *
     * @param field значение поля
     * @param query искомая подстрока в нижнем регистре
     * @return {@code true}, если подстрока содержится в поле
     */
    private boolean containsIgnoreCase(String field, String query) {
        return field != null && field.toLowerCase().contains(query);
    }
}
