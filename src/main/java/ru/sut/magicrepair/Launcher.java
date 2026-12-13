package ru.sut.magicrepair;

import org.apache.logging.log4j.LogManager;
import org.apache.logging.log4j.Logger;
import ru.sut.magicrepair.cli.CliApplication;
import ru.sut.magicrepair.gui.GuiApplication;

/**
 * Главная точка входа приложения MagicRepair.
 * <p>
 * Класс намеренно не наследует {@code javafx.application.Application}, чтобы
 * обеспечивать корректный запуск автономного JAR-файла командой {@code java -jar}
 * без дополнительных флагов модульной системы JavaFX.
 * </p>
 * <ul>
 *     <li>Запуск без аргументов или с флагом {@code --gui} открывает графический интерфейс JavaFX.</li>
 *     <li>Запуск с аргументами командной строки (например, {@code --analyze}, {@code --restore},
 *         {@code --cli}, {@code --help}) переводит приложение в консольный режим.</li>
 * </ul>
 *
 * @author Рыбкин Артём Игоревич
 * @version 1.0.0
 */
public final class Launcher {

    private static final Logger LOGGER = LogManager.getLogger(Launcher.class);

    private Launcher() {
        // Точка входа не требует создания экземпляров
    }

    /**
     * Точка входа JVM.
     *
     * @param args аргументы командной строки
     */
    public static void main(String[] args) {
        LOGGER.info("Запуск MagicRepair v1.0.0 (аргументов: {})", args.length);
        try {
            if (shouldLaunchGui(args)) {
                LOGGER.info("Выбран режим графического интерфейса (JavaFX)");
                GuiApplication.launchApp(args);
            } else {
                LOGGER.info("Выбран консольный режим (CLI)");
                CliApplication cli = new CliApplication();
                cli.run(args);
            }
        } catch (Throwable ex) {
            LOGGER.fatal("Критическая необработанная ошибка при работе приложения: {}", ex.getMessage(), ex);
            System.err.println("Ошибка запуска приложения: " + ex.getMessage());
        }
    }

    /**
     * Определяет, следует ли запускать графический интерфейс JavaFX
     * исходя из переданных аргументов командной строки.
     *
     * @param args аргументы командной строки
     * @return {@code true}, если аргументы отсутствуют или передан флаг {@code --gui}
     */
    private static boolean shouldLaunchGui(String[] args) {
        if (args == null || args.length == 0) {
            return true;
        }
        return args.length == 1 && "--gui".equalsIgnoreCase(args[0]);
    }
}
