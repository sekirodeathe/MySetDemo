package edu.vsu.cs.oop26.g91.andreev_n_v_my_set_demo;

import edu.vsu.cs.oop26.g91.andreev_n_v_my_password_manager.model.Entry;
import edu.vsu.cs.oop26.g91.andreev_n_v_my_password_manager.storage.VaultService;
import javafx.application.Application;
import javafx.geometry.Insets;
import javafx.scene.Scene;
import javafx.scene.control.*;
import javafx.scene.input.Clipboard;
import javafx.scene.input.ClipboardContent;
import javafx.scene.layout.*;
import javafx.stage.FileChooser;
import javafx.stage.Stage;

import java.io.File;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;

public class DemoApp extends Application {
    private VaultService service;
    private Path vaultPath;
    private byte[] key;
    private boolean dirty;

    @Override
    public void start(Stage stage) {
        stage.setTitle("Менеджер паролей");

        PasswordField masterPassword = new PasswordField();
        masterPassword.setPromptText("Мастер-пароль");

        Button create = new Button("Создать хранилище");
        Button open = new Button("Открыть хранилище");

        create.setOnAction(event -> chooseVault(stage, masterPassword, true));
        open.setOnAction(event -> chooseVault(stage, masterPassword, false));

        VBox layout = new VBox(12, new Label("Мастер-пароль"), masterPassword,
                new HBox(8, create, open));
        layout.setPadding(new Insets(20));

        stage.setScene(new Scene(layout, 380, 150));
        stage.setOnCloseRequest(event -> {
            if (dirty && !confirm("Выйти без сохранения изменений?")) {
                event.consume();
            }
        });
        stage.show();
    }

    private void chooseVault(Stage stage, PasswordField masterPassword, boolean create) {
        if (masterPassword.getText().isBlank()) {
            error("Введи мастер-пароль.");
            return;
        }

        FileChooser chooser = new FileChooser();
        chooser.setTitle(create ? "Создать хранилище" : "Открыть хранилище");
        chooser.getExtensionFilters().add(
                new FileChooser.ExtensionFilter("Файл хранилища (*.dat)", "*.dat"));
        if (create) {
            chooser.setInitialFileName("vault.dat");
        }

        File file = create ? chooser.showSaveDialog(stage) : chooser.showOpenDialog(stage);
        if (file == null) {
            return;
        }

        Path selectedPath = file.toPath();
        byte[] selectedKey = masterPassword.getText().getBytes(StandardCharsets.UTF_8);

        try {
            VaultService selectedService;
            if (create) {
                if (Files.exists(selectedPath)) {
                    error("Файл уже существует. Для нового хранилища выбери другое имя.");
                    return;
                }
                selectedService = new VaultService();
                selectedService.save(selectedPath, selectedKey);
            } else {
                selectedService = VaultService.open(selectedPath, selectedKey);
            }

            service = selectedService;
            vaultPath = selectedPath;
            key = selectedKey;
        } catch (IOException | IllegalArgumentException | java.time.DateTimeException exception) {
            error("Не удалось " + (create ? "создать" : "открыть") + " хранилище.");
            return;
        }

        masterPassword.clear();
        showVault(stage);
    }

    private void showVault(Stage stage) {
        TextField search = new TextField();
        search.setPromptText("Поиск по названию, логину или URL");

        ListView<Entry> list = new ListView<>();
        list.setCellFactory(view -> new ListCell<>() {
            @Override
            protected void updateItem(Entry entry, boolean empty) {
                super.updateItem(entry, empty);
                setText(empty || entry == null
                        ? null
                        : entry.getTitle() + " — " + entry.getUsername());
            }
        });

        Runnable refreshList = () ->
                list.getItems().setAll(service.search(search.getText()));

        TextField title = new TextField();
        TextField username = new TextField();
        PasswordField password = new PasswordField();
        TextField visiblePassword = new TextField();
        TextField url = new TextField();
        TextArea notes = new TextArea();
        notes.setPrefRowCount(3);

        CheckBox showPassword = new CheckBox("Показать пароль");
        visiblePassword.textProperty().bindBidirectional(password.textProperty());
        visiblePassword.visibleProperty().bind(showPassword.selectedProperty());
        password.visibleProperty().bind(showPassword.selectedProperty().not());
        visiblePassword.managedProperty().bind(visiblePassword.visibleProperty());
        password.managedProperty().bind(password.visibleProperty());

        Button generate = new Button("Сгенерировать");
        generate.setOnAction(event -> password.setText(service.generatePassword(16)));

        Button copy = new Button("Копировать");
        copy.setOnAction(event -> {
            if (!password.getText().isEmpty()) {
                ClipboardContent content = new ClipboardContent();
                content.putString(password.getText());
                Clipboard.getSystemClipboard().setContent(content);
            }
        });

        Label status = new Label();
        Button apply = new Button("Добавить запись");
        Button remove = new Button("Удалить");
        remove.disableProperty().bind(list.getSelectionModel().selectedItemProperty().isNull());

        Runnable clearForm = () -> {
            list.getSelectionModel().clearSelection();
            title.clear();
            username.clear();
            password.clear();
            url.clear();
            notes.clear();
            showPassword.setSelected(false);
            apply.setText("Добавить запись");
        };

        list.getSelectionModel().selectedItemProperty().addListener((observable, old, entry) -> {
            if (entry == null) {
                return;
            }
            title.setText(entry.getTitle());
            username.setText(entry.getUsername());
            password.setText(entry.getPassword());
            url.setText(entry.getUrl());
            notes.setText(entry.getNotes());
            showPassword.setSelected(false);
            apply.setText("Применить изменения");
        });

        search.textProperty().addListener((observable, old, query) -> {
            refreshList.run();
            clearForm.run();
        });

        apply.setOnAction(event -> {
            Entry selected = list.getSelectionModel().getSelectedItem();
            String login = username.getText().strip();

            try {
                if (selected == null) {
                    service.addEntry(new Entry(title.getText(), login,
                            password.getText(), url.getText(), notes.getText()));
                } else {
                    Entry replacement = new Entry(selected.getId(), title.getText(), login,
                            password.getText(), url.getText(), notes.getText(),
                            selected.getCreatedAt(), java.time.Instant.now());
                    service.updateEntry(replacement);
                }
            } catch (IllegalArgumentException exception) {
                error(exception.getMessage());
                return;
            }

            dirty = true;
            refreshList.run();
            clearForm.run();
            status.setText("Изменения добавлены. Нажми «Сохранить в файл».");
        });

        remove.setOnAction(event -> {
            Entry selected = list.getSelectionModel().getSelectedItem();
            if (selected != null && confirm("Удалить выбранную запись?")
                    && service.removeEntry(selected.getId())) {
                dirty = true;
                refreshList.run();
                clearForm.run();
                status.setText("Запись удалена. Нажми «Сохранить в файл».");
            }
        });

        Button newEntry = new Button("Новая запись");
        newEntry.setOnAction(event -> clearForm.run());

        Button save = new Button("Сохранить в файл");
        save.setOnAction(event -> {
            try {
                service.save(vaultPath, key);
                dirty = false;
                status.setText("Сохранено в " + vaultPath.getFileName());
            } catch (IOException exception) {
                error("Не удалось сохранить файл. " + exception.getMessage());
            }
        });

        VBox left = new VBox(8, search, list, new HBox(8, newEntry, remove));
        left.setPrefWidth(300);
        VBox.setVgrow(list, Priority.ALWAYS);

        VBox form = new VBox(6,
                new Label("Название"), title,
                new Label("Логин"), username,
                new Label("Пароль"), new StackPane(password, visiblePassword),
                new HBox(8, showPassword, generate, copy),
                new Label("URL"), url,
                new Label("Заметки"), notes,
                apply);
        HBox.setHgrow(form, Priority.ALWAYS);

        HBox content = new HBox(16, left, form);
        VBox layout = new VBox(12, content, new HBox(12, save, status));
        layout.setPadding(new Insets(16));
        VBox.setVgrow(content, Priority.ALWAYS);

        refreshList.run();
        stage.setTitle("Менеджер паролей — " + vaultPath.getFileName());
        stage.setScene(new Scene(layout, 800, 500));
    }

    private void error(String message) {
        new Alert(Alert.AlertType.ERROR, message, ButtonType.OK).showAndWait();
    }

    private boolean confirm(String message) {
        return new Alert(Alert.AlertType.CONFIRMATION, message, ButtonType.YES, ButtonType.NO)
                .showAndWait()
                .orElse(ButtonType.NO) == ButtonType.YES;
    }

    public static void main(String[] args) {
        launch(args);
    }
}