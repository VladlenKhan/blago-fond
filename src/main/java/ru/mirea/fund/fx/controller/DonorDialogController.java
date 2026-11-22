package ru.mirea.fund.fx.controller;

import javafx.fxml.FXML;
import javafx.fxml.FXMLLoader;
import javafx.scene.Parent;
import javafx.scene.Scene;
import javafx.scene.control.Label;
import javafx.scene.control.TextField;
import javafx.stage.Modality;
import javafx.stage.Stage;
import javafx.stage.Window;
import ru.mirea.fund.exception.BusinessException;
import ru.mirea.fund.exception.DataAccessException;
import ru.mirea.fund.exception.EntityNotFoundException;
import ru.mirea.fund.fx.Dialogs;
import ru.mirea.fund.fx.FundApplication;
import ru.mirea.fund.model.Donor;
import ru.mirea.fund.service.DonorService;

import java.io.IOException;

public class DonorDialogController {

    private static final int NAME_MIN_LENGTH = 3;
    private static final int NAME_MAX_LENGTH = 100;
    private static final String PHONE_PATTERN = "\\+?[0-9\\- ()]{6,20}";

    @FXML
    private Label titleLabel;
    @FXML
    private TextField nameField;
    @FXML
    private TextField emailField;
    @FXML
    private TextField phoneField;
    @FXML
    private TextField cityField;
    @FXML
    private Label errorLabel;

    private final DonorService donorService = new DonorService();

    private Donor editable;
    private boolean saved;

    public static boolean open(Window owner, Donor donor) {
        try {
            FXMLLoader loader = new FXMLLoader(DonorDialogController.class.getResource("/fx/donor-dialog.fxml"));
            Parent root = loader.load();

            DonorDialogController controller = loader.getController();
            controller.setDonor(donor);

            Stage stage = new Stage();
            stage.initOwner(owner);
            stage.initModality(Modality.APPLICATION_MODAL);
            stage.setTitle(donor == null ? "Новый донор" : "Редактирование донора");

            Scene scene = new Scene(root);
            scene.getStylesheets().add(DonorDialogController.class.getResource(FundApplication.STYLESHEET).toExternalForm());
            stage.setScene(scene);
            stage.showAndWait();

            return controller.saved;
        } catch (IOException e) {
            Dialogs.error("Не удалось открыть форму донора", e.getMessage());
            return false;
        }
    }

    private void setDonor(Donor donor) {
        this.editable = donor;

        if (donor == null) {
            titleLabel.setText("Новый донор");
            return;
        }

        titleLabel.setText("Донор №" + donor.getId());
        nameField.setText(donor.getFullName());
        emailField.setText(donor.getEmail());
        phoneField.setText(donor.getPhone());
        cityField.setText(donor.getCity());
    }

    @FXML
    private void onSave() {
        hideError();

        String name = text(nameField);
        if (name.length() < NAME_MIN_LENGTH) {
            showError("ФИО обязательно и должно содержать минимум " + NAME_MIN_LENGTH + " символа");
            return;
        }
        if (name.length() > NAME_MAX_LENGTH) {
            showError("ФИО не может быть длиннее " + NAME_MAX_LENGTH + " символов");
            return;
        }

        String email = text(emailField);
        if (email.isEmpty()) {
            showError("Email обязателен для заполнения");
            return;
        }

        String phone = text(phoneField);
        if (!phone.matches(PHONE_PATTERN)) {
            showError("Телефон указан неверно, пример: +7-900-111-22-33");
            return;
        }

        String city = text(cityField);
        if (city.isEmpty()) {
            showError("Город обязателен для заполнения");
            return;
        }

        try {
            if (editable == null) {
                donorService.create(name, email, phone, city);
            } else {
                donorService.update(editable.getId(), name, email, phone, city);
            }
            saved = true;
            close();
        } catch (BusinessException | EntityNotFoundException e) {
            showError(e.getMessage());
        } catch (DataAccessException e) {
            showError("Ошибка обращения к базе данных: " + e.getMessage());
        }
    }

    @FXML
    private void onCancel() {
        close();
    }

    private String text(TextField field) {
        return field.getText() == null ? "" : field.getText().trim();
    }

    private void showError(String message) {
        errorLabel.setText(message);
        errorLabel.setVisible(true);
        errorLabel.setManaged(true);
    }

    private void hideError() {
        errorLabel.setVisible(false);
        errorLabel.setManaged(false);
    }

    private void close() {
        ((Stage) nameField.getScene().getWindow()).close();
    }
}
