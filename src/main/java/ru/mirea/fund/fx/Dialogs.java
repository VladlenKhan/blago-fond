package ru.mirea.fund.fx;

import javafx.scene.control.Alert;
import javafx.scene.control.ButtonType;
import javafx.scene.control.TextArea;

import java.util.Optional;

public final class Dialogs {

    private Dialogs() {
    }

    public static void info(String header, String message) {
        show(Alert.AlertType.INFORMATION, "Информация", header, message);
    }

    public static void warning(String header, String message) {
        show(Alert.AlertType.WARNING, "Предупреждение", header, message);
    }

    public static void error(String header, String message) {
        show(Alert.AlertType.ERROR, "Ошибка", header, message);
    }

    public static boolean confirm(String header, String message) {
        Alert alert = new Alert(Alert.AlertType.CONFIRMATION);
        alert.setTitle("Подтверждение");
        alert.setHeaderText(header);
        alert.setContentText(message);

        Optional<ButtonType> answer = alert.showAndWait();
        return answer.isPresent() && answer.get() == ButtonType.OK;
    }

    private static void show(Alert.AlertType type, String title, String header, String message) {
        Alert alert = new Alert(type);
        alert.setTitle(title);
        alert.setHeaderText(header);

        TextArea area = new TextArea(message);
        area.setEditable(false);
        area.setWrapText(true);
        area.setPrefRowCount(Math.min(10, message.split("\n").length + 1));
        area.getStyleClass().add("dialog-text");

        alert.getDialogPane().setContent(area);
        alert.getDialogPane().setMinWidth(460);
        alert.showAndWait();
    }
}
