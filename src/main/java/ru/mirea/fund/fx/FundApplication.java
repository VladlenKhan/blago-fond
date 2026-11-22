package ru.mirea.fund.fx;

import javafx.application.Application;
import javafx.fxml.FXMLLoader;
import javafx.scene.Parent;
import javafx.scene.Scene;
import javafx.stage.Stage;
import ru.mirea.fund.util.DatabaseManager;

import java.sql.Connection;

public class FundApplication extends Application {

    public static final String STYLESHEET = "/fx/styles.css";

    @Override
    public void start(Stage stage) throws Exception {
        if (!databaseAvailable()) {
            Dialogs.error("Нет подключения к базе данных",
                    "Проверьте, что PostgreSQL запущен и параметры в файле db.properties указаны верно.");
            return;
        }

        FXMLLoader loader = new FXMLLoader(getClass().getResource("/fx/main.fxml"));
        Parent root = loader.load();

        Scene scene = new Scene(root, 1280, 760);
        scene.getStylesheets().add(getClass().getResource(STYLESHEET).toExternalForm());

        stage.setTitle("Благотворительный фонд — информационная система");
        stage.setScene(scene);
        stage.setMinWidth(1000);
        stage.setMinHeight(600);
        stage.show();
    }

    private boolean databaseAvailable() {
        try (Connection connection = DatabaseManager.getConnection()) {
            return connection != null;
        } catch (Exception e) {
            return false;
        }
    }

    public static void main(String[] args) {
        launch(args);
    }
}
