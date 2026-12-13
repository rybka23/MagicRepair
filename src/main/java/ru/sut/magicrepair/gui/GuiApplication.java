package ru.sut.magicrepair.gui;

import javafx.application.Application;
import javafx.beans.property.SimpleStringProperty;
import javafx.collections.FXCollections;
import javafx.collections.ObservableList;
import javafx.geometry.Insets;
import javafx.geometry.Pos;
import javafx.scene.Scene;
import javafx.scene.control.Alert;
import javafx.scene.control.Button;
import javafx.scene.control.ComboBox;
import javafx.scene.control.Label;
import javafx.scene.control.RadioButton;
import javafx.scene.control.SplitPane;
import javafx.scene.control.TableCell;
import javafx.scene.control.TableColumn;
import javafx.scene.control.TableView;
import javafx.scene.control.TextArea;
import javafx.scene.control.TextField;
import javafx.scene.control.ToggleGroup;
import javafx.scene.input.Dragboard;
import javafx.scene.input.TransferMode;
import javafx.scene.layout.BorderPane;
import javafx.scene.layout.GridPane;
import javafx.scene.layout.HBox;
import javafx.scene.layout.Priority;
import javafx.scene.layout.VBox;
import javafx.stage.DirectoryChooser;
import javafx.stage.FileChooser;
import javafx.stage.Modality;
import javafx.stage.Stage;
import org.apache.logging.log4j.LogManager;
import org.apache.logging.log4j.Logger;
import ru.sut.magicrepair.db.SignatureDatabase;
import ru.sut.magicrepair.model.AnalysisResult;
import ru.sut.magicrepair.model.FileSignature;
import ru.sut.magicrepair.model.MatchStatus;
import ru.sut.magicrepair.model.RestoreMode;
import ru.sut.magicrepair.model.RestoreResult;
import ru.sut.magicrepair.service.ExtensionRestorerService;
import ru.sut.magicrepair.service.FileAnalyzerService;
import ru.sut.magicrepair.util.HexUtils;

import java.io.File;
import java.io.IOException;
import java.nio.file.Path;
import java.util.List;
import java.util.UUID;

/**
 * Графический пользовательский интерфейс (GUI) приложения MagicRepair на базе JavaFX.
 * <p>
 * Предоставляет выбор отдельного файла или каталога, перетаскивание файлов (Drag-and-Drop),
 * таблицу результатов анализа, просмотр шестнадцатеричного заголовка (HEX-дамп),
 * восстановление расширений (переименование или копирование) и окно управления базой сигнатур.
 * </p>
 *
 * @author Рыбкин Артём Игоревич
 * @version 1.0.0
 */
public class GuiApplication extends Application {

    private static final Logger LOGGER = LogManager.getLogger(GuiApplication.class);
    private static final Path CUSTOM_DB_PATH = Path.of("custom-signatures.json");

    private final SignatureDatabase database = new SignatureDatabase();
    private final FileAnalyzerService analyzerService = new FileAnalyzerService(database);
    private final ExtensionRestorerService restorerService = new ExtensionRestorerService();

    private final ObservableList<AnalysisResult> analysisItems = FXCollections.observableArrayList();
    private TableView<AnalysisResult> resultsTable;
    private TextArea detailsArea;
    private TextArea hexArea;
    private Label statusLabel;
    private RadioButton renameRadio;

    /**
     * Запускает JavaFX-приложение из внешнего класса-загрузчика.
     *
     * @param args аргументы командной строки
     */
    public static void launchApp(String[] args) {
        launch(GuiApplication.class, args);
    }

    /**
     * Инициализирует и отображает главное окно JavaFX-приложения.
     *
     * @param primaryStage главное окно приложения
     */
    @Override
    public void start(Stage primaryStage) {
        loadUserSignaturesSafely();

        BorderPane root = new BorderPane();
        root.setPadding(new Insets(12));
        root.setStyle("-fx-background-color: #f4f6f9;");

        root.setTop(createTopToolbar(primaryStage));
        root.setCenter(createMainContent());
        root.setBottom(createStatusBar());

        enableDragAndDrop(root);

        Scene scene = new Scene(root, 1080, 680);
        primaryStage.setTitle("MagicRepair — Анализ и восстановление расширений файлов");
        primaryStage.setScene(scene);
        primaryStage.setMinWidth(900);
        primaryStage.setMinHeight(560);
        primaryStage.show();

        LOGGER.info("Графический интерфейс JavaFX успешно инициализирован (сигнатур в базе: {})", database.size());
    }

    /**
     * Создает верхнюю панель инструментов с кнопками управления и выбором режима восстановления.
     *
     * @param stage главное окно для привязки диалогов выбора файлов
     * @return контейнер верхней панели
     */
    private VBox createTopToolbar(Stage stage) {
        Label title = new Label("MagicRepair — Определение типа файла по «магическим числам»");
        title.setStyle("-fx-font-size: 16px; -fx-font-weight: bold; -fx-text-fill: #1b2a4a;");

        Button openFileBtn = new Button("Выбрать файл");
        openFileBtn.setStyle("-fx-background-color: #2563eb; -fx-text-fill: white; -fx-font-weight: bold;");
        openFileBtn.setOnAction(e -> handleChooseFile(stage));

        Button openDirBtn = new Button("Выбрать папку");
        openDirBtn.setOnAction(e -> handleChooseDirectory(stage));

        Button restoreSelectedBtn = new Button("Восстановить выбранный");
        restoreSelectedBtn.setStyle("-fx-background-color: #059669; -fx-text-fill: white; -fx-font-weight: bold;");
        restoreSelectedBtn.setOnAction(e -> handleRestoreSelected());

        Button restoreAllBtn = new Button("Восстановить все");
        restoreAllBtn.setOnAction(e -> handleRestoreAll());

        Button dbBtn = new Button("База сигнатур (" + database.size() + ")");
        dbBtn.setOnAction(e -> openSignatureDatabaseDialog(stage, dbBtn));

        Button clearBtn = new Button("Очистить");
        clearBtn.setOnAction(e -> {
            analysisItems.clear();
            detailsArea.clear();
            hexArea.clear();
            updateStatus("Список очищен. Перетащите файл в окно или нажмите «Выбрать файл».");
        });

        ToggleGroup modeGroup = new ToggleGroup();
        renameRadio = new RadioButton("Переименовать");
        renameRadio.setToggleGroup(modeGroup);
        renameRadio.setSelected(true);
        RadioButton copyRadio = new RadioButton("Создать копию");
        copyRadio.setToggleGroup(modeGroup);

        HBox controls = new HBox(8, openFileBtn, openDirBtn, restoreSelectedBtn, restoreAllBtn,
                dbBtn, clearBtn, new Label("  Режим:"), renameRadio, copyRadio);
        controls.setAlignment(Pos.CENTER_LEFT);

        VBox header = new VBox(8, title, controls);
        header.setPadding(new Insets(0, 0, 10, 0));
        return header;
    }

    /**
     * Создает центральную область окна с таблицей результатов анализа и инспектором HEX-дампа.
     *
     * @return разделительная панель {@link SplitPane}
     */
    private SplitPane createMainContent() {
        resultsTable = createResultsTable();
        resultsTable.getSelectionModel().selectedItemProperty().addListener(
                (obs, oldVal, newVal) -> showResultDetails(newVal));

        detailsArea = new TextArea();
        detailsArea.setEditable(false);
        detailsArea.setWrapText(true);
        detailsArea.setPrefRowCount(7);
        detailsArea.setStyle("-fx-font-family: 'Segoe UI'; -fx-font-size: 13px;");

        hexArea = new TextArea();
        hexArea.setEditable(false);
        hexArea.setStyle("-fx-font-family: 'Consolas', 'Courier New', monospace; -fx-font-size: 12px;");

        VBox inspectorPane = new VBox(8,
                new Label("Подробности анализа:"), detailsArea,
                new Label("HEX-дамп заголовка файла (первые 64 байта):"), hexArea);
        inspectorPane.setPadding(new Insets(8));
        VBox.setVgrow(hexArea, Priority.ALWAYS);

        SplitPane splitPane = new SplitPane(resultsTable, inspectorPane);
        splitPane.setDividerPositions(0.60);
        return splitPane;
    }

    /**
     * Создает и настраивает таблицу результатов анализа с цветовой индикацией статусов.
     *
     * @return настроенный компонент {@link TableView}
     */
    @SuppressWarnings("unchecked")
    private TableView<AnalysisResult> createResultsTable() {
        TableView<AnalysisResult> table = new TableView<>(analysisItems);
        table.setPlaceholder(new Label("Выберите файл или перетащите его сюда для анализа"));
        table.setColumnResizePolicy(TableView.CONSTRAINED_RESIZE_POLICY_FLEX_LAST_COLUMN);

        TableColumn<AnalysisResult, String> nameCol = new TableColumn<>("Файл");
        nameCol.setCellValueFactory(c -> new SimpleStringProperty(c.getValue().getFileName()));

        TableColumn<AnalysisResult, String> curExtCol = new TableColumn<>("Текущее");
        curExtCol.setCellValueFactory(c -> new SimpleStringProperty(formatExt(c.getValue().getCurrentExtension())));

        TableColumn<AnalysisResult, String> detExtCol = new TableColumn<>("Определено");
        detExtCol.setCellValueFactory(c -> new SimpleStringProperty(formatExt(c.getValue().getDetectedExtension())));

        TableColumn<AnalysisResult, String> typeCol = new TableColumn<>("Формат файла");
        typeCol.setCellValueFactory(c -> new SimpleStringProperty(c.getValue().getDetectedTypeName()));

        TableColumn<AnalysisResult, String> statusCol = new TableColumn<>("Статус");
        statusCol.setCellValueFactory(c -> new SimpleStringProperty(c.getValue().getStatus().getDisplayName()));
        statusCol.setCellFactory(col -> new TableCell<>() {
            /**
             * Обновляет текст и цветовой стиль ячейки колонки статуса.
             *
             * @param item  текст статуса
             * @param empty признак пустой ячейки
             */
            @Override
            protected void updateItem(String item, boolean empty) {
                super.updateItem(item, empty);
                if (empty || item == null) {
                    setText(null);
                    setStyle("");
                    return;
                }
                setText(item);
                AnalysisResult row = getTableView().getItems().get(getIndex());
                setStyle(resolveStatusStyle(row.getStatus()));
            }
        });

        table.getColumns().addAll(nameCol, curExtCol, detExtCol, typeCol, statusCol);
        return table;
    }

    /**
     * Создает нижнюю строку состояния приложения.
     *
     * @return панель строки состояния
     */
    private HBox createStatusBar() {
        statusLabel = new Label("Готово к работе. База сигнатур загружена (" + database.size() + " форматов).");
        statusLabel.setStyle("-fx-text-fill: #334155; -fx-font-size: 12px;");
        HBox bar = new HBox(statusLabel);
        bar.setPadding(new Insets(8, 0, 0, 0));
        return bar;
    }

    /**
     * Включает поддержку перетаскивания файлов и каталогов (Drag-and-Drop) в окно приложения.
     *
     * @param root корневой контейнер сцены
     */
    private void enableDragAndDrop(BorderPane root) {
        root.setOnDragOver(event -> {
            if (event.getDragboard().hasFiles()) {
                event.acceptTransferModes(TransferMode.COPY);
            }
            event.consume();
        });
        root.setOnDragDropped(event -> {
            Dragboard db = event.getDragboard();
            if (db.hasFiles()) {
                for (File file : db.getFiles()) {
                    analyzeTarget(file.toPath());
                }
                event.setDropCompleted(true);
            } else {
                event.setDropCompleted(false);
            }
            event.consume();
        });
    }

    /**
     * Открывает системный диалог выбора одного файла для анализа.
     *
     * @param stage родительское окно
     */
    private void handleChooseFile(Stage stage) {
        try {
            FileChooser chooser = new FileChooser();
            chooser.setTitle("Выберите файл для анализа");
            File file = chooser.showOpenDialog(stage);
            if (file != null) {
                analyzeTarget(file.toPath());
            }
        } catch (Exception ex) {
            LOGGER.error("Ошибка выбора файла: {}", ex.getMessage(), ex);
            showWarning("Ошибка выбора файла", ex.getMessage());
        }
    }

    /**
     * Открывает системный диалог выбора каталога для пакетного анализа.
     *
     * @param stage родительское окно
     */
    private void handleChooseDirectory(Stage stage) {
        try {
            DirectoryChooser chooser = new DirectoryChooser();
            chooser.setTitle("Выберите каталог для анализа");
            File dir = chooser.showDialog(stage);
            if (dir != null) {
                analyzeTarget(dir.toPath());
            }
        } catch (Exception ex) {
            LOGGER.error("Ошибка выбора каталога: {}", ex.getMessage(), ex);
            showWarning("Ошибка выбора каталога", ex.getMessage());
        }
    }

    /**
     * Запускает анализ выбранного файла или каталога и обновляет таблицу результатов.
     *
     * @param path путь к файлу или каталогу
     */
    private void analyzeTarget(Path path) {
        try {
            if (path.toFile().isDirectory()) {
                List<AnalysisResult> results = analyzerService.analyzeDirectory(path, false);
                analysisItems.setAll(results);
                updateStatus("Проанализирован каталог: " + path.getFileName() + " (" + results.size() + " файлов)");
            } else {
                AnalysisResult result = analyzerService.analyzeFile(path);
                analysisItems.add(0, result);
                resultsTable.getSelectionModel().select(0);
                updateStatus("Файл проанализирован: " + result.getFileName() + " — " + result.getStatus().getDisplayName());
            }
        } catch (Exception ex) {
            LOGGER.error("Ошибка анализа {}: {}", path, ex.getMessage(), ex);
            showWarning("Ошибка анализа", ex.getMessage());
        }
    }

    /**
     * Восстанавливает расширение выделенного в таблице файла и обновляет его статус.
     */
    private void handleRestoreSelected() {
        AnalysisResult selected = resultsTable.getSelectionModel().getSelectedItem();
        if (selected == null) {
            showInfo("Выбор файла", "Сначала выберите файл в таблице результатов.");
            return;
        }
        try {
            RestoreMode mode = getSelectedRestoreMode();
            RestoreResult restoreResult = restorerService.restore(selected, mode);
            if (restoreResult.isSuccess()) {
                int idx = analysisItems.indexOf(selected);
                AnalysisResult refreshed = analyzerService.analyzeFile(restoreResult.getTargetPath());
                if (idx >= 0) {
                    analysisItems.set(idx, refreshed);
                    resultsTable.getSelectionModel().select(idx);
                }
                updateStatus(restoreResult.getMessage());
                showInfo("Восстановление завершено", restoreResult.getMessage());
            } else {
                updateStatus("Восстановление не выполнено: " + restoreResult.getMessage());
                showWarning("Восстановление не выполнено", restoreResult.getMessage());
            }
        } catch (Exception ex) {
            LOGGER.error("Ошибка восстановления файла: {}", ex.getMessage(), ex);
            showWarning("Ошибка восстановления", ex.getMessage());
        }
    }

    /**
     * Выполняет пакетное восстановление всех файлов в таблице, требующих восстановления.
     */
    private void handleRestoreAll() {
        if (analysisItems.isEmpty()) {
            showInfo("Нет данных", "Таблица анализа пуста.");
            return;
        }
        try {
            RestoreMode mode = getSelectedRestoreMode();
            List<RestoreResult> results = restorerService.restoreBatch(analysisItems, mode);
            long okCount = results.stream().filter(RestoreResult::isSuccess).count();
            updateStatus(String.format("Пакетное восстановление: успешно %d из %d", okCount, results.size()));
            showInfo("Пакетное восстановление",
                    String.format("Успешно восстановлено файлов: %d из %d", okCount, results.size()));
        } catch (Exception ex) {
            LOGGER.error("Ошибка пакетного восстановления: {}", ex.getMessage(), ex);
            showWarning("Ошибка восстановления", ex.getMessage());
        }
    }

    /**
     * Открывает модальное окно просмотра, поиска и пополнения базы данных сигнатур.
     *
     * @param owner    главное окно-владелец
     * @param dbButton кнопка на панели инструментов для обновления счетчика сигнатур
     */
    @SuppressWarnings("unchecked")
    private void openSignatureDatabaseDialog(Stage owner, Button dbButton) {
        Stage dialog = new Stage();
        dialog.initOwner(owner);
        dialog.initModality(Modality.WINDOW_MODAL);
        dialog.setTitle("База данных сигнатур (магических чисел)");

        ObservableList<FileSignature> sigItems = FXCollections.observableArrayList(database.getAllSortedBySpecificity());
        TableView<FileSignature> sigTable = new TableView<>(sigItems);
        sigTable.setColumnResizePolicy(TableView.CONSTRAINED_RESIZE_POLICY_FLEX_LAST_COLUMN);

        TableColumn<FileSignature, String> extCol = new TableColumn<>("Расширение");
        extCol.setCellValueFactory(c -> new SimpleStringProperty("." + c.getValue().getExtension()));
        TableColumn<FileSignature, String> catCol = new TableColumn<>("Категория");
        catCol.setCellValueFactory(c -> new SimpleStringProperty(c.getValue().getCategory()));
        TableColumn<FileSignature, String> nameCol = new TableColumn<>("Формат");
        nameCol.setCellValueFactory(c -> new SimpleStringProperty(c.getValue().getName()));
        TableColumn<FileSignature, String> hexCol = new TableColumn<>("Магические числа (HEX)");
        hexCol.setCellValueFactory(c -> new SimpleStringProperty(c.getValue().getMagicHex()
                + " (смещ. " + c.getValue().getOffset() + ")"));
        sigTable.getColumns().addAll(extCol, catCol, nameCol, hexCol);

        TextField searchField = new TextField();
        searchField.setPromptText("Поиск по имени, расширению или HEX...");
        ComboBox<String> categoryBox = new ComboBox<>();
        categoryBox.getItems().add("Все");
        categoryBox.getItems().addAll(database.getCategories());
        categoryBox.setValue("Все");

        Runnable applyFilter = () -> {
            String query = searchField.getText();
            String cat = categoryBox.getValue();
            List<FileSignature> filtered = database.search(query).stream()
                    .filter(s -> "Все".equals(cat) || cat.equalsIgnoreCase(s.getCategory()))
                    .toList();
            sigItems.setAll(filtered);
        };
        searchField.textProperty().addListener((o, oldV, newV) -> applyFilter.run());
        categoryBox.setOnAction(e -> applyFilter.run());

        HBox filterBar = new HBox(8, new Label("Поиск:"), searchField, new Label("Категория:"), categoryBox);
        filterBar.setAlignment(Pos.CENTER_LEFT);
        HBox.setHgrow(searchField, Priority.ALWAYS);

        GridPane addForm = createAddSignatureForm(sigItems, dbButton);

        VBox layout = new VBox(10, filterBar, sigTable, new Label("Добавить пользовательскую сигнатуру:"), addForm);
        layout.setPadding(new Insets(12));
        VBox.setVgrow(sigTable, Priority.ALWAYS);

        dialog.setScene(new Scene(layout, 820, 560));
        dialog.show();
    }

    /**
     * Создает форму добавления новой пользовательской сигнатуры в JSON-базу.
     *
     * @param sigItems наблюдаемый список сигнатур таблицы
     * @param dbButton кнопка панели инструментов для обновления числа записей
     * @return сеточная панель с полями ввода
     */
    private GridPane createAddSignatureForm(ObservableList<FileSignature> sigItems, Button dbButton) {
        TextField nameField = new TextField();
        nameField.setPromptText("Например: Custom Binary");
        TextField extField = new TextField();
        extField.setPromptText("Например: dat");
        TextField hexField = new TextField();
        hexField.setPromptText("Например: 4D 59 46 4D");
        TextField offsetField = new TextField("0");
        offsetField.setPrefWidth(70);
        TextField catField = new TextField("Пользовательские");

        Button addBtn = new Button("Добавить в базу");
        addBtn.setStyle("-fx-background-color: #2563eb; -fx-text-fill: white;");
        addBtn.setOnAction(e -> {
            try {
                int offset = Integer.parseInt(offsetField.getText().trim());
                if (!HexUtils.isValidHexPattern(hexField.getText())) {
                    showWarning("Ошибка ввода", "Некорректная HEX-последовательность (пример: 89 50 4E 47).");
                    return;
                }
                FileSignature sig = new FileSignature(
                        "custom_" + UUID.randomUUID().toString().substring(0, 8),
                        nameField.getText().trim(),
                        extField.getText().trim(),
                        "application/octet-stream",
                        catField.getText().trim(),
                        hexField.getText().trim().toUpperCase(),
                        offset,
                        null,
                        0,
                        "Пользовательская сигнатура"
                );
                database.addSignature(sig);
                database.saveToFile(CUSTOM_DB_PATH);
                sigItems.setAll(database.getAllSortedBySpecificity());
                dbButton.setText("База сигнатур (" + database.size() + ")");
                nameField.clear();
                extField.clear();
                hexField.clear();
                updateStatus("Добавлена новая сигнатура: " + sig.getName());
            } catch (Exception ex) {
                showWarning("Ошибка добавления", ex.getMessage());
            }
        });

        GridPane grid = new GridPane();
        grid.setHgap(8);
        grid.setVgap(6);
        grid.addRow(0, new Label("Название:"), nameField, new Label("Расширение:"), extField);
        grid.addRow(1, new Label("HEX-магия:"), hexField, new Label("Смещение:"), offsetField);
        grid.addRow(2, new Label("Категория:"), catField, addBtn);
        return grid;
    }

    /**
     * Отображает подробные сведения и HEX-дамп выбранного результата анализа.
     *
     * @param result выбранный в таблице результат или {@code null}
     */
    private void showResultDetails(AnalysisResult result) {
        if (result == null) {
            detailsArea.clear();
            hexArea.clear();
            return;
        }
        StringBuilder sb = new StringBuilder();
        sb.append("Путь: ").append(result.getFilePath()).append('\n');
        sb.append("Размер: ").append(result.getFileSizeBytes()).append(" байт\n");
        sb.append("Текущее расширение: ").append(formatExt(result.getCurrentExtension())).append('\n');
        sb.append("Определенный формат: ").append(result.getDetectedTypeName()).append('\n');
        result.getDetectedSignature().ifPresent(sig -> {
            sb.append("MIME-тип: ").append(sig.getMimeType()).append('\n');
            sb.append("Категория: ").append(sig.getCategory()).append('\n');
            sb.append("Сигнатура: ").append(sig.getMagicHex()).append(" (смещение ").append(sig.getOffset()).append(")\n");
        });
        sb.append("Статус: ").append(result.getStatus().getDisplayName()).append('\n');
        sb.append("Заключение: ").append(result.getDetails());

        detailsArea.setText(sb.toString());
        hexArea.setText(result.getHexPreview());
    }

    /**
     * Безопасно подгружает пользовательские сигнатуры из {@code custom-signatures.json} при старте.
     */
    private void loadUserSignaturesSafely() {
        try {
            database.loadCustomSignatures(CUSTOM_DB_PATH);
        } catch (IOException ex) {
            LOGGER.warn("Не удалось загрузить пользовательские сигнатуры: {}", ex.getMessage());
        }
    }

    /**
     * Возвращает выбранный пользователем режим восстановления расширения.
     *
     * @return режим {@link RestoreMode}
     */
    private RestoreMode getSelectedRestoreMode() {
        return renameRadio.isSelected() ? RestoreMode.RENAME : RestoreMode.COPY;
    }

    /**
     * Форматирует расширение для отображения в таблице (добавляет точку или прочерк).
     *
     * @param ext расширение без точки
     * @return отформатированная строка
     */
    private String formatExt(String ext) {
        return (ext == null || ext.isBlank()) ? "—" : "." + ext;
    }

    /**
     * Возвращает CSS-стиль цвета текста для указанного статуса анализа.
     *
     * @param status статус результата анализа
     * @return строка inline-стиля JavaFX CSS
     */
    private String resolveStatusStyle(MatchStatus status) {
        switch (status) {
            case EXACT_MATCH:
                return "-fx-text-fill: #047857; -fx-font-weight: bold;";
            case MISSING_EXTENSION:
            case WRONG_EXTENSION:
                return "-fx-text-fill: #b45309; -fx-font-weight: bold;";
            case UNKNOWN_TYPE:
            case EMPTY_FILE:
            case READ_ERROR:
                return "-fx-text-fill: #b91c1c; -fx-font-weight: bold;";
            default:
                return "";
        }
    }

    /**
     * Обновляет текст в нижней строке состояния окна.
     *
     * @param text новое сообщение состояния
     */
    private void updateStatus(String text) {
        if (statusLabel != null) {
            statusLabel.setText(text);
        }
    }

    /**
     * Показывает информационное диалоговое окно.
     *
     * @param title   заголовок окна
     * @param message текст сообщения
     */
    private void showInfo(String title, String message) {
        Alert alert = new Alert(Alert.AlertType.INFORMATION);
        alert.setTitle(title);
        alert.setHeaderText(null);
        alert.setContentText(message);
        alert.showAndWait();
    }

    /**
     * Показывает предупреждающее диалоговое окно.
     *
     * @param title   заголовок окна
     * @param message текст предупреждения
     */
    private void showWarning(String title, String message) {
        Alert alert = new Alert(Alert.AlertType.WARNING);
        alert.setTitle(title);
        alert.setHeaderText(null);
        alert.setContentText(message);
        alert.showAndWait();
    }
}
