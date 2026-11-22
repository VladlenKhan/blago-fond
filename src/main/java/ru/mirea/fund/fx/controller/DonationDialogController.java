package ru.mirea.fund.fx.controller;

import javafx.collections.FXCollections;
import javafx.fxml.FXML;
import javafx.fxml.FXMLLoader;
import javafx.scene.Parent;
import javafx.scene.Scene;
import javafx.scene.control.ComboBox;
import javafx.scene.control.Label;
import javafx.scene.control.TextField;
import javafx.stage.Modality;
import javafx.stage.Stage;
import javafx.stage.Window;
import javafx.util.StringConverter;
import ru.mirea.fund.exception.BusinessException;
import ru.mirea.fund.exception.DataAccessException;
import ru.mirea.fund.exception.EntityNotFoundException;
import ru.mirea.fund.fx.Dialogs;
import ru.mirea.fund.fx.FundApplication;
import ru.mirea.fund.model.Donation;
import ru.mirea.fund.model.DonationCategory;
import ru.mirea.fund.model.Donor;
import ru.mirea.fund.service.DonationService;
import ru.mirea.fund.service.DonorService;

import java.io.IOException;
import java.math.BigDecimal;

public class DonationDialogController {

    private static final int PURPOSE_MIN_LENGTH = 3;
    private static final int PURPOSE_MAX_LENGTH = 150;

    @FXML
    private Label titleLabel;
    @FXML
    private ComboBox<Donor> donorCombo;
    @FXML
    private TextField purposeField;
    @FXML
    private ComboBox<DonationCategory> categoryCombo;
    @FXML
    private TextField amountField;
    @FXML
    private Label errorLabel;

    private final DonorService donorService = new DonorService();
    private final DonationService donationService = new DonationService();

    private Donation editable;
    private boolean saved;

    public static boolean open(Window owner, Donation donation) {
        try {
            FXMLLoader loader = new FXMLLoader(DonationDialogController.class.getResource("/fx/donation-dialog.fxml"));
            Parent root = loader.load();

            DonationDialogController controller = loader.getController();
            controller.setDonation(donation);

            Stage stage = new Stage();
            stage.initOwner(owner);
            stage.initModality(Modality.APPLICATION_MODAL);
            stage.setTitle(donation == null ? "Новое пожертвование" : "Редактирование пожертвования");

            Scene scene = new Scene(root);
            scene.getStylesheets().add(DonationDialogController.class.getResource(FundApplication.STYLESHEET).toExternalForm());
            stage.setScene(scene);
            stage.showAndWait();

            return controller.saved;
        } catch (IOException e) {
            Dialogs.error("Не удалось открыть форму пожертвования", e.getMessage());
            return false;
        }
    }

    @FXML
    private void initialize() {
        categoryCombo.setItems(FXCollections.observableArrayList(DonationCategory.values()));
        categoryCombo.setConverter(new StringConverter<>() {
            @Override
            public String toString(DonationCategory category) {
                return category == null ? "" : category.getTitle();
            }

            @Override
            public DonationCategory fromString(String string) {
                return null;
            }
        });

        donorCombo.setConverter(new StringConverter<>() {
            @Override
            public String toString(Donor donor) {
                return donor == null ? "" : donor.getFullName() + " (" + donor.getCity() + ")";
            }

            @Override
            public Donor fromString(String string) {
                return null;
            }
        });

        try {
            donorCombo.setItems(FXCollections.observableArrayList(donorService.sortedByName()));
        } catch (DataAccessException e) {
            showError("Не удалось загрузить список доноров: " + e.getMessage());
        }
    }

    private void setDonation(Donation donation) {
        this.editable = donation;

        if (donation == null) {
            titleLabel.setText("Новое пожертвование");
            categoryCombo.getSelectionModel().selectFirst();
            return;
        }

        titleLabel.setText("Пожертвование №" + donation.getId());
        purposeField.setText(donation.getPurpose());
        categoryCombo.setValue(donation.getCategory());
        amountField.setText(donation.getAmount().toPlainString());

        donorCombo.getItems().stream()
                .filter(donor -> donor.getId() == donation.getDonorId())
                .findFirst()
                .ifPresent(donorCombo::setValue);

        donorCombo.setDisable(true);
    }

    @FXML
    private void onSave() {
        hideError();

        Donor donor = donorCombo.getValue();
        if (editable == null && donor == null) {
            showError("Выберите донора из списка");
            return;
        }

        String purpose = purposeField.getText() == null ? "" : purposeField.getText().trim();
        if (purpose.length() < PURPOSE_MIN_LENGTH) {
            showError("Назначение обязательно и должно содержать минимум " + PURPOSE_MIN_LENGTH + " символа");
            return;
        }
        if (purpose.length() > PURPOSE_MAX_LENGTH) {
            showError("Назначение не может быть длиннее " + PURPOSE_MAX_LENGTH + " символов");
            return;
        }

        DonationCategory category = categoryCombo.getValue();
        if (category == null) {
            showError("Выберите направление помощи");
            return;
        }

        BigDecimal amount = parseAmount(amountField.getText());
        if (amount == null) {
            return;
        }

        try {
            if (editable == null) {
                donationService.create(donor.getId(), purpose, category, amount);
            } else {
                donationService.update(editable.getId(), purpose, category, amount);
            }
            saved = true;
            close();
        } catch (BusinessException | EntityNotFoundException e) {
            showError(e.getMessage());
        } catch (DataAccessException e) {
            showError("Ошибка обращения к базе данных: " + e.getMessage());
        }
    }

    private BigDecimal parseAmount(String text) {
        if (text == null || text.trim().isEmpty()) {
            showError("Укажите сумму пожертвования");
            return null;
        }

        try {
            BigDecimal amount = new BigDecimal(text.trim().replace(',', '.').replace(" ", ""));
            if (amount.compareTo(BigDecimal.ZERO) <= 0) {
                showError("Сумма должна быть больше нуля");
                return null;
            }
            return amount.setScale(2, java.math.RoundingMode.HALF_UP);
        } catch (NumberFormatException e) {
            showError("Сумма должна быть числом, например 15000 или 7500.50");
            return null;
        }
    }

    @FXML
    private void onCancel() {
        close();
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
        ((Stage) purposeField.getScene().getWindow()).close();
    }
}
