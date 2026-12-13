# MagicRepair — Анализатор и восстановитель расширений файлов

Курсовая работа по дисциплине «Разработка защищенных сетевых приложений» (СПбГУТ, Факультет Кибербезопасности, кафедра Защищенных систем связи).

**Автор:** Рыбкин Артём Игоревич, группа ИБТС-2511  
**Преподаватель:** Саух И.А.  
**Репозиторий:** https://github.com/rybka23/MagicRepair

## Возможности
- Определение реального типа файла по его содержимому («магическим числам») на основе JSON-базы из 50 форматов (изображения, документы, архивы, аудио, видео, исполняемые, БД, дампы трафика PCAP, шрифты, веб/текст).
- Инспекция ZIP-контейнеров для точного распознавания `DOCX`, `XLSX`, `PPTX`, `JAR`, `APK`, `EPUB`, `ODT`.
- Эвристическое определение текстовых форматов (`HTML`, `SVG`, `JSON`, `TXT`).
- Безопасное восстановление утерянного или подмененного расширения (переименование или создание копии без перезаписи существующих файлов).
- Графический интерфейс на **JavaFX** (выбор файла/папки, Drag-and-Drop, просмотр HEX-дампа, управление базой сигнатур).
- Консольный режим (CLI) для запуска JAR-файла из терминала и интерактивного меню.
- Логирование в консоль и в файл (`logs/magic-repair.log`) с использованием **Log4j2**.
- Сборка **Gradle**, модульные тесты **JUnit 5**, документация **JavaDoc (HTML)**, обработка коллекций через **Stream API**.

## Сборка и запуск (Java 21 LTS)

```bash
# Сборка проекта, прогон тестов и генерация fat-JAR
./gradlew build

# Генерация HTML-документации JavaDoc (результат в build/docs/javadoc)
./gradlew javadoc

# Запуск графического интерфейса (JavaFX) — на Windows можно просто запустить run_gui.bat
run_gui.bat
# или вручную:
chcp 65001
java -Dfile.encoding=UTF-8 -jar build/libs/MagicRepair-1.0.0-all.jar

# Запуск консольной справки и анализа файла
java -Dfile.encoding=UTF-8 -jar build/libs/MagicRepair-1.0.0-all.jar --help
java -Dfile.encoding=UTF-8 -jar build/libs/MagicRepair-1.0.0-all.jar -a demo_files/secret_photo
java -Dfile.encoding=UTF-8 -jar build/libs/MagicRepair-1.0.0-all.jar -c demo_files/contract.txt
java -Dfile.encoding=UTF-8 -jar build/libs/MagicRepair-1.0.0-all.jar --cli
```
