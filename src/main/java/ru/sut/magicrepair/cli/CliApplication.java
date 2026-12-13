package ru.sut.magicrepair.cli;

import org.apache.logging.log4j.LogManager;
import org.apache.logging.log4j.Logger;
import ru.sut.magicrepair.db.SignatureDatabase;
import ru.sut.magicrepair.model.AnalysisResult;
import ru.sut.magicrepair.model.FileSignature;
import ru.sut.magicrepair.model.RestoreMode;
import ru.sut.magicrepair.model.RestoreResult;
import ru.sut.magicrepair.service.ExtensionRestorerService;
import ru.sut.magicrepair.service.FileAnalyzerService;

import java.nio.file.Files;
import java.nio.file.InvalidPathException;
import java.nio.file.Path;
import java.util.List;
import java.util.Optional;
import java.util.Scanner;

/**
 * Консольный интерфейс (CLI) приложения MagicRepair.
 * <p>
 * Поддерживает как прямой запуск с ключами командной строки (удобно для скриптов и проверки
 * запуска JAR-файла из консоли), так и интерактивное текстовое меню ({@code --cli}).
 * </p>
 *
 * @author Рыбкин Артём Игоревич
 * @version 1.0.0
 */
public class CliApplication {

    private static final Logger LOGGER = LogManager.getLogger(CliApplication.class);

    private final SignatureDatabase database;
    private final FileAnalyzerService analyzerService;
    private final ExtensionRestorerService restorerService;

    /**
     * Создает консольное приложение со стандартной базой сигнатур и сервисами.
     */
    public CliApplication() {
        this.database = new SignatureDatabase();
        this.analyzerService = new FileAnalyzerService(database);
        this.restorerService = new ExtensionRestorerService();
    }

    /**
     * Разбирает аргументы командной строки и выполняет соответствующую команду.
     *
     * @param args аргументы командной строки
     */
    public void run(String[] args) {
        if (args == null || args.length == 0) {
            printUsage();
            return;
        }
        String command = args[0].toLowerCase();
        switch (command) {
            case "-h":
            case "--help":
                printUsage();
                break;
            case "--list-db":
                printSignatureDatabase(args.length > 1 ? args[1] : "");
                break;
            case "-a":
            case "--analyze":
                handleAnalyzeCommand(args);
                break;
            case "-r":
            case "--restore":
                handleRestoreCommand(args, RestoreMode.RENAME);
                break;
            case "-c":
            case "--copy":
                handleRestoreCommand(args, RestoreMode.COPY);
                break;
            case "--cli":
                runInteractiveMenu();
                break;
            default:
                Optional<Path> directPath = parsePathSafely(args[0]);
                if (directPath.isPresent() && Files.exists(directPath.get())) {
                    analyzePathAndPrint(directPath.get(), false);
                } else {
                    System.out.println("Неизвестная команда или некорректный путь: " + args[0]);
                    printUsage();
                }
                break;
        }
    }

    /**
     * Обрабатывает команду анализа файла или каталога ({@code -a} / {@code --analyze}).
     *
     * @param args аргументы командной строки
     */
    private void handleAnalyzeCommand(String[] args) {
        if (args.length < 2) {
            System.out.println("Укажите путь к файлу или каталогу после ключа " + args[0]);
            return;
        }
        boolean recursive = hasFlag(args, "--recursive");
        parsePathSafely(args[1]).ifPresent(path -> analyzePathAndPrint(path, recursive));
    }

    /**
     * Обрабатывает команду анализа и восстановления расширения ({@code -r} / {@code -c}).
     *
     * @param args аргументы командной строки
     * @param mode режим восстановления (переименование или копирование)
     */
    private void handleRestoreCommand(String[] args, RestoreMode mode) {
        if (args.length < 2) {
            System.out.println("Укажите путь к файлу или каталогу после ключа " + args[0]);
            return;
        }
        Optional<Path> parsed = parsePathSafely(args[1]);
        if (parsed.isEmpty()) {
            return;
        }
        Path target = parsed.get();
        boolean recursive = hasFlag(args, "--recursive");
        if (Files.isDirectory(target)) {
            List<AnalysisResult> results = analyzerService.analyzeDirectory(target, recursive);
            results.forEach(this::printAnalysisResult);
            List<RestoreResult> restored = restorerService.restoreBatch(results, mode);
            printBatchRestoreSummary(restored);
        } else {
            AnalysisResult analysis = analyzerService.analyzeFile(target);
            printAnalysisResult(analysis);
            RestoreResult restoreResult = restorerService.restore(analysis, mode);
            printRestoreResult(restoreResult);
        }
    }

    /**
     * Выполняет анализ одного файла или каталога и выводит результаты в консоль.
     *
     * @param target    путь к файлу или каталогу
     * @param recursive флаг рекурсивного обхода подкаталогов
     */
    private void analyzePathAndPrint(Path target, boolean recursive) {
        if (Files.isDirectory(target)) {
            List<AnalysisResult> results = analyzerService.analyzeDirectory(target, recursive);
            System.out.printf("Проанализировано файлов в каталоге: %d%n%n", results.size());
            results.forEach(this::printAnalysisResult);
        } else {
            AnalysisResult result = analyzerService.analyzeFile(target);
            printAnalysisResult(result);
        }
    }

    /**
     * Запускает интерактивное текстовое меню в консоли ({@code --cli}).
     */
    private void runInteractiveMenu() {
        Scanner scanner = new Scanner(System.in);
        boolean running = true;
        System.out.println("=== MagicRepair — Анализ и восстановление расширений файлов ===");
        while (running) {
            printMenuOptions();
            if (!scanner.hasNextLine()) {
                break;
            }
            String choice = scanner.nextLine().trim();
            switch (choice) {
                case "1":
                    System.out.print("Введите путь к файлу или каталогу: ");
                    String analyzeInput = scanner.nextLine().trim();
                    if (!analyzeInput.isEmpty()) {
                        parsePathSafely(analyzeInput).ifPresent(p -> analyzePathAndPrint(p, false));
                    }
                    break;
                case "2":
                    promptAndRestore(scanner, RestoreMode.RENAME);
                    break;
                case "3":
                    promptAndRestore(scanner, RestoreMode.COPY);
                    break;
                case "4":
                    System.out.print("Фильтр поиска (Enter — показать все): ");
                    printSignatureDatabase(scanner.nextLine().trim());
                    break;
                case "0":
                    running = false;
                    System.out.println("Завершение работы MagicRepair.");
                    break;
                default:
                    System.out.println("Неверный пункт меню. Повторите ввод.");
                    break;
            }
        }
        LOGGER.info("Интерактивный режим CLI завершен пользователем");
    }

    /**
     * Запрашивает у пользователя путь к файлу и выполняет восстановление в заданном режиме.
     *
     * @param scanner источник пользовательского ввода
     * @param mode    режим восстановления
     */
    private void promptAndRestore(Scanner scanner, RestoreMode mode) {
        System.out.print("Введите путь к файлу: ");
        String input = scanner.nextLine().trim();
        if (input.isEmpty()) {
            return;
        }
        parsePathSafely(input).ifPresent(path -> {
            AnalysisResult analysis = analyzerService.analyzeFile(path);
            printAnalysisResult(analysis);
            RestoreResult restored = restorerService.restore(analysis, mode);
            printRestoreResult(restored);
        });
    }

    /**
     * Безопасно преобразует строку в {@link Path}, перехватывая {@link InvalidPathException}.
     *
     * @param rawPath исходная строка пути
     * @return {@link Optional} с корректным путем либо пустой при ошибке синтаксиса
     */
    private Optional<Path> parsePathSafely(String rawPath) {
        try {
            return Optional.of(Path.of(rawPath));
        } catch (InvalidPathException ex) {
            LOGGER.warn("Передан некорректный путь '{}': {}", rawPath, ex.getMessage());
            System.out.println("Ошибка: некорректный синтаксис пути: " + ex.getMessage());
            return Optional.empty();
        }
    }

    /**
     * Печатает список доступных пунктов интерактивного меню.
     */
    private void printMenuOptions() {
        System.out.println();
        System.out.println("1. Анализировать файл или каталог");
        System.out.println("2. Восстановить расширение файла (переименование)");
        System.out.println("3. Восстановить расширение файла (создать копию)");
        System.out.println("4. Показать базу сигнатур (магических чисел)");
        System.out.println("0. Выход");
        System.out.print("Выберите действие: ");
    }

    /**
     * Выводит в консоль отфильтрованную таблицу сигнатур из базы данных.
     *
     * @param query строка поиска (пустая строка — вывести всю базу)
     */
    private void printSignatureDatabase(String query) {
        List<FileSignature> list = database.search(query);
        System.out.printf("Найдено сигнатур: %d (всего в базе: %d)%n", list.size(), database.size());
        System.out.println("--------------------------------------------------------------------------------");
        System.out.printf("%-8s | %-18s | %-30s | %s%n", "Расш.", "Категория", "Формат", "Магические числа");
        System.out.println("--------------------------------------------------------------------------------");
        for (FileSignature sig : list) {
            System.out.printf(".%-7s | %-18s | %-30s | %s (смещ. %d)%n",
                    sig.getExtension(), sig.getCategory(), sig.getName(), sig.getMagicHex(), sig.getOffset());
        }
    }

    /**
     * Выводит в консоль подробный отчет по результату анализа одного файла.
     *
     * @param result результат анализа файла
     */
    private void printAnalysisResult(AnalysisResult result) {
        System.out.println("========================================================================");
        System.out.println("Файл:               " + result.getFilePath());
        System.out.println("Размер:             " + result.getFileSizeBytes() + " байт");
        System.out.println("Текущее расширение: " + (result.getCurrentExtension().isEmpty()
                ? "(отсутствует)" : "." + result.getCurrentExtension()));
        System.out.println("Определенный тип:   " + result.getDetectedTypeName());
        System.out.println("Опред. расширение:  " + (result.getDetectedExtension().isEmpty()
                ? "(не определено)" : "." + result.getDetectedExtension()));
        System.out.println("Статус:             " + result.getStatus().getDisplayName());
        System.out.println("Пояснение:          " + result.getDetails());
        if (!result.getHexPreview().isEmpty()) {
            System.out.println("Заголовок (HEX):");
            System.out.println(result.getHexPreview());
        }
    }

    /**
     * Выводит в консоль результат операции восстановления расширения одного файла.
     *
     * @param result результат восстановления
     */
    private void printRestoreResult(RestoreResult result) {
        System.out.println("------------------------------------------------------------------------");
        System.out.println("Результат восстановления: " + (result.isSuccess() ? "УСПЕШНО" : "ПРОПУЩЕНО/ОШИБКА"));
        System.out.println("Сообщение: " + result.getMessage());
        if (result.getTargetPath() != null) {
            System.out.println("Итоговый файл: " + result.getTargetPath());
        }
    }

    /**
     * Выводит сводку по пакетному восстановлению расширений нескольких файлов.
     *
     * @param results список результатов восстановления
     */
    private void printBatchRestoreSummary(List<RestoreResult> results) {
        long succeeded = results.stream().filter(RestoreResult::isSuccess).count();
        System.out.printf("%nПакетное восстановление завершено: успешно %d из %d%n", succeeded, results.size());
    }

    /**
     * Проверяет наличие указанного флага среди аргументов командной строки.
     *
     * @param args массив аргументов
     * @param flag искомый флаг
     * @return {@code true}, если флаг присутствует
     */
    private boolean hasFlag(String[] args, String flag) {
        for (String arg : args) {
            if (flag.equalsIgnoreCase(arg)) {
                return true;
            }
        }
        return false;
    }

    /**
     * Печатает справочную информацию по использованию консольных команд.
     */
    private void printUsage() {
        System.out.println("MagicRepair v1.0.0 — Анализатор и восстановитель расширений файлов");
        System.out.println("Использование:");
        System.out.println("  java -jar MagicRepair-1.0.0-all.jar                 Запуск графического интерфейса (JavaFX)");
        System.out.println("  java -jar MagicRepair-1.0.0-all.jar --cli           Запуск интерактивного консольного меню");
        System.out.println("  java -jar MagicRepair-1.0.0-all.jar -a <путь>       Анализ файла или каталога");
        System.out.println("  java -jar MagicRepair-1.0.0-all.jar -r <путь>       Анализ и восстановление (переименование)");
        System.out.println("  java -jar MagicRepair-1.0.0-all.jar -c <путь>       Анализ и восстановление (копия файла)");
        System.out.println("  java -jar MagicRepair-1.0.0-all.jar --list-db [q]   Вывод базы сигнатур (с фильтром)");
        System.out.println("  java -jar MagicRepair-1.0.0-all.jar -h | --help     Показать справку");
    }
}
