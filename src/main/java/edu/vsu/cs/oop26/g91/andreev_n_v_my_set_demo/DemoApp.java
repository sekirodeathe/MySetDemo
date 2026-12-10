package edu.vsu.cs.oop26.g91.andreev_n_v_my_set_demo;

import edu.vsu.cs.oop26.g91.andreev_n_v_my_password_manager.storage.VaultService;
import javafx.application.Application;
import javafx.scene.Scene;
import javafx.scene.control.Button;
import javafx.scene.control.Label;
import javafx.scene.layout.VBox;
import javafx.stage.Stage;

public class DemoApp extends Application {
    @Override
    public void start(Stage stage) {
        VaultService service = new VaultService();

        Label result = new Label("Нажми кнопку, чтобы получить пароль");
        Button generateButton = new Button("Сгенерировать пароль");

        generateButton.setOnAction(event -> {
            String password = service.generatePassword(16);
            result.setText(password);
        });

        VBox layout = new VBox(12, generateButton, result);
        stage.setTitle("Менеджер паролей");
        stage.setScene(new Scene(layout, 360, 140));
        stage.show();
    }
}