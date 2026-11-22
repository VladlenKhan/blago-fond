package ru.mirea.fund.fx.controller;

import javafx.beans.property.SimpleStringProperty;
import javafx.collections.FXCollections;
import javafx.fxml.FXML;
import javafx.fxml.FXMLLoader;
import javafx.scene.Parent;
import javafx.scene.Scene;
import javafx.scene.control.Label;
import javafx.scene.control.TableColumn;
import javafx.scene.control.TableView;
import javafx.stage.Modality;
import javafx.stage.Stage;
import javafx.stage.Window;
import ru.mirea.fund.exception.DataAccessException;
import ru.mirea.fund.fx.Dialogs;
import ru.mirea.fund.fx.FundApplication;
import ru.mirea.fund.model.Donation;
import ru.mirea.fund.service.Metric;
import ru.mirea.fund.service.StatisticsService;

import java.io.IOException;
import java.util.List;

public class StatisticsController {

    @FXML
    private Label subtitleLabel;
    @FXML
    private TableView<Metric> metricsTable;
    @FXML
    private TableColumn<Metric, String> nameColumn;
    @FXML
    private TableColumn<Metric, String> valueColumn;

    private final StatisticsService statisticsService = new StatisticsService();

    public static void open(Window owner, List<Donation> donations) {
        try {
            FXMLLoader loader = new FXMLLoader(StatisticsController.class.getResource("/fx/statistics.fxml"));
            Parent root = loader.load();

            StatisticsController controller = loader.getController();
            controller.showFor(donations);

            Stage stage = new Stage();
            stage.initOwner(owner);
            stage.initModality(Modality.APPLICATION_MODAL);
            stage.setTitle("Статистика фонда");

            Scene scene = new Scene(root, 640, 620);
            scene.getStylesheets().add(StatisticsController.class.getResource(FundApplication.STYLESHEET).toExternalForm());
            stage.setScene(scene);
            stage.showAndWait();
        } catch (IOException e) {
            Dialogs.error("Не удалось открыть окно статистики", e.getMessage());
        }
    }

    @FXML
    private void initialize() {
        nameColumn.setCellValueFactory(data -> new SimpleStringProperty(data.getValue().getName()));
        valueColumn.setCellValueFactory(data -> new SimpleStringProperty(data.getValue().getValue()));
    }

    private void showFor(List<Donation> donations) {
        subtitleLabel.setText("Показатели рассчитаны по текущей выборке: " + donations.size() + " пожертвований");

        try {
            metricsTable.setItems(FXCollections.observableArrayList(statisticsService.buildMetrics(donations)));
        } catch (DataAccessException e) {
            Dialogs.error("Не удалось рассчитать статистику", e.getMessage());
        }
    }

    @FXML
    private void onClose() {
        ((Stage) metricsTable.getScene().getWindow()).close();
    }
}
