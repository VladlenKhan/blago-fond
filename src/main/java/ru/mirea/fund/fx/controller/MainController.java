package ru.mirea.fund.fx.controller;

import javafx.beans.property.SimpleIntegerProperty;
import javafx.beans.property.SimpleObjectProperty;
import javafx.beans.property.SimpleStringProperty;
import javafx.collections.FXCollections;
import javafx.collections.ObservableList;
import javafx.fxml.FXML;
import javafx.scene.control.ChoiceDialog;
import javafx.scene.control.ComboBox;
import javafx.scene.control.DatePicker;
import javafx.scene.control.Label;
import javafx.scene.control.TableCell;
import javafx.scene.control.TableColumn;
import javafx.scene.control.TableView;
import javafx.scene.control.TextField;
import javafx.stage.FileChooser;
import javafx.stage.Window;
import javafx.util.StringConverter;
import ru.mirea.fund.exception.BusinessException;
import ru.mirea.fund.exception.DataAccessException;
import ru.mirea.fund.exception.EntityNotFoundException;
import ru.mirea.fund.fx.Dialogs;
import ru.mirea.fund.model.Donation;
import ru.mirea.fund.model.DonationCategory;
import ru.mirea.fund.model.DonationStatus;
import ru.mirea.fund.model.Donor;
import ru.mirea.fund.service.DonationFilter;
import ru.mirea.fund.service.DonationService;
import ru.mirea.fund.service.DonorService;
import ru.mirea.fund.util.CsvExporter;
import ru.mirea.fund.util.ExcelExporter;
import ru.mirea.fund.util.Exporter;

import java.io.File;
import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.util.Arrays;
import java.util.Comparator;
import java.util.List;
import java.util.Locale;
import java.util.Optional;
import java.util.stream.Collectors;

public class MainController {

    private static final DateTimeFormatter DATE_TIME = DateTimeFormatter.ofPattern("dd.MM.yyyy HH:mm");
    private static final DateTimeFormatter DATE = DateTimeFormatter.ofPattern("dd.MM.yyyy");

    private static final String SORT_DATE_DESC = "Дата — сначала новые";
    private static final String SORT_DATE_ASC = "Дата — сначала старые";
    private static final String SORT_AMOUNT_DESC = "Сумма — по убыванию";
    private static final String SORT_AMOUNT_ASC = "Сумма — по возрастанию";
    private static final String SORT_DONOR = "Донор — по алфавиту";
    private static final String SORT_PURPOSE = "Назначение — по алфавиту";

    private static final String SORT_DONOR_NAME = "ФИО — по алфавиту";
    private static final String SORT_DONOR_CITY = "Город — по алфавиту";
    private static final String SORT_DONOR_DATE = "Дата регистрации — сначала новые";

    @FXML
    private TextField searchField;
    @FXML
    private ComboBox<DonationCategory> categoryFilter;
    @FXML
    private ComboBox<DonationStatus> statusFilter;
    @FXML
    private ComboBox<Donor> donorFilter;
    @FXML
    private DatePicker dateFromPicker;
    @FXML
    private DatePicker dateToPicker;
    @FXML
    private TextField amountFromField;
    @FXML
    private TextField amountToField;
    @FXML
    private ComboBox<String> sortCombo;

    @FXML
    private TableView<Donation> donationsTable;
    @FXML
    private TableColumn<Donation, Number> donationIdColumn;
    @FXML
    private TableColumn<Donation, String> donationDonorColumn;
    @FXML
    private TableColumn<Donation, String> donationPurposeColumn;
    @FXML
    private TableColumn<Donation, String> donationCategoryColumn;
    @FXML
    private TableColumn<Donation, String> donationStatusColumn;
    @FXML
    private TableColumn<Donation, BigDecimal> donationAmountColumn;
    @FXML
    private TableColumn<Donation, LocalDateTime> donationDateColumn;

    @FXML
    private Label donationCountLabel;
    @FXML
    private Label donationSumLabel;
    @FXML
    private Label detailsLabel;

    @FXML
    private TextField donorSearchField;
    @FXML
    private ComboBox<String> cityFilter;
    @FXML
    private ComboBox<String> donorSortCombo;

    @FXML
    private TableView<Donor> donorsTable;
    @FXML
    private TableColumn<Donor, Number> donorIdColumn;
    @FXML
    private TableColumn<Donor, String> donorNameColumn;
    @FXML
    private TableColumn<Donor, String> donorEmailColumn;
    @FXML
    private TableColumn<Donor, String> donorPhoneColumn;
    @FXML
    private TableColumn<Donor, String> donorCityColumn;
    @FXML
    private TableColumn<Donor, LocalDate> donorRegisteredColumn;

    @FXML
    private TableView<Donation> donorDonationsTable;
    @FXML
    private TableColumn<Donation, String> linkedPurposeColumn;
    @FXML
    private TableColumn<Donation, String> linkedCategoryColumn;
    @FXML
    private TableColumn<Donation, String> linkedStatusColumn;
    @FXML
    private TableColumn<Donation, BigDecimal> linkedAmountColumn;
    @FXML
    private TableColumn<Donation, LocalDateTime> linkedDateColumn;

    @FXML
    private Label donorCountLabel;

    private final DonationService donationService = new DonationService();
    private final DonorService donorService = new DonorService();

    private final ObservableList<Donation> donations = FXCollections.observableArrayList();
    private final ObservableList<Donor> donors = FXCollections.observableArrayList();
    private final ObservableList<Donation> linkedDonations = FXCollections.observableArrayList();

    @FXML
    private void initialize() {
        setupDonationsTable();
        setupDonorsTable();
        setupFilters();

        donationsTable.getSelectionModel().selectedItemProperty()
                .addListener((observable, oldValue, newValue) -> showDetails(newValue));

        donorsTable.getSelectionModel().selectedItemProperty()
                .addListener((observable, oldValue, newValue) -> showLinkedDonations(newValue));

        reloadAll();
    }

    private void setupDonationsTable() {
        donationsTable.setItems(donations);
        donationsTable.setPlaceholder(new Label("Пожертвования не найдены"));

        donationIdColumn.setCellValueFactory(data -> new SimpleIntegerProperty(data.getValue().getId()));
        donationDonorColumn.setCellValueFactory(data -> new SimpleStringProperty(data.getValue().getDonorName()));
        donationPurposeColumn.setCellValueFactory(data -> new SimpleStringProperty(data.getValue().getPurpose()));
        donationCategoryColumn.setCellValueFactory(data ->
                new SimpleStringProperty(data.getValue().getCategory().getTitle()));
        donationStatusColumn.setCellValueFactory(data ->
                new SimpleStringProperty(data.getValue().getStatus().getTitle()));
        donationAmountColumn.setCellValueFactory(data -> new SimpleObjectProperty<>(data.getValue().getAmount()));
        donationDateColumn.setCellValueFactory(data -> new SimpleObjectProperty<>(data.getValue().getCreatedAt()));

        donationAmountColumn.setCellFactory(column -> moneyCell());
        donationDateColumn.setCellFactory(column -> dateTimeCell());

        donationStatusColumn.setCellFactory(column -> new TableCell<>() {
            @Override
            protected void updateItem(String value, boolean empty) {
                super.updateItem(value, empty);
                getStyleClass().removeAll("status-new", "status-confirmed", "status-completed", "status-cancelled");

                if (empty || value == null) {
                    setText(null);
                    return;
                }

                setText(value);
                getStyleClass().add(styleForStatus(value));
            }
        });

        linkedPurposeColumn.setCellValueFactory(data -> new SimpleStringProperty(data.getValue().getPurpose()));
        linkedCategoryColumn.setCellValueFactory(data ->
                new SimpleStringProperty(data.getValue().getCategory().getTitle()));
        linkedStatusColumn.setCellValueFactory(data ->
                new SimpleStringProperty(data.getValue().getStatus().getTitle()));
        linkedAmountColumn.setCellValueFactory(data -> new SimpleObjectProperty<>(data.getValue().getAmount()));
        linkedDateColumn.setCellValueFactory(data -> new SimpleObjectProperty<>(data.getValue().getCreatedAt()));

        linkedAmountColumn.setCellFactory(column -> moneyCell());
        linkedDateColumn.setCellFactory(column -> dateTimeCell());

        donorDonationsTable.setItems(linkedDonations);
        donorDonationsTable.setPlaceholder(new Label("Выберите донора, чтобы увидеть его пожертвования"));
    }

    private String styleForStatus(String title) {
        if (DonationStatus.NEW.getTitle().equals(title)) {
            return "status-new";
        }
        if (DonationStatus.CONFIRMED.getTitle().equals(title)) {
            return "status-confirmed";
        }
        if (DonationStatus.COMPLETED.getTitle().equals(title)) {
            return "status-completed";
        }
        return "status-cancelled";
    }

    private TableCell<Donation, BigDecimal> moneyCell() {
        TableCell<Donation, BigDecimal> cell = new TableCell<>() {
            @Override
            protected void updateItem(BigDecimal value, boolean empty) {
                super.updateItem(value, empty);
                setText(empty || value == null ? null : String.format(Locale.FRANCE, "%,.2f", value));
            }
        };
        cell.getStyleClass().add("money-cell");
        return cell;
    }

    private TableCell<Donation, LocalDateTime> dateTimeCell() {
        return new TableCell<>() {
            @Override
            protected void updateItem(LocalDateTime value, boolean empty) {
                super.updateItem(value, empty);
                setText(empty || value == null ? null : value.format(DATE_TIME));
            }
        };
    }

    private void setupDonorsTable() {
        donorsTable.setItems(donors);
        donorsTable.setPlaceholder(new Label("Доноры не найдены"));

        donorIdColumn.setCellValueFactory(data -> new SimpleIntegerProperty(data.getValue().getId()));
        donorNameColumn.setCellValueFactory(data -> new SimpleStringProperty(data.getValue().getFullName()));
        donorEmailColumn.setCellValueFactory(data -> new SimpleStringProperty(data.getValue().getEmail()));
        donorPhoneColumn.setCellValueFactory(data -> new SimpleStringProperty(data.getValue().getPhone()));
        donorCityColumn.setCellValueFactory(data -> new SimpleStringProperty(data.getValue().getCity()));
        donorRegisteredColumn.setCellValueFactory(data -> new SimpleObjectProperty<>(data.getValue().getRegisteredAt()));

        donorRegisteredColumn.setCellFactory(column -> new TableCell<>() {
            @Override
            protected void updateItem(LocalDate value, boolean empty) {
                super.updateItem(value, empty);
                setText(empty || value == null ? null : value.format(DATE));
            }
        });
    }

    private void setupFilters() {
        categoryFilter.setItems(FXCollections.observableArrayList(DonationCategory.values()));
        categoryFilter.setConverter(new StringConverter<>() {
            @Override
            public String toString(DonationCategory category) {
                return category == null ? "Все направления" : category.getTitle();
            }

            @Override
            public DonationCategory fromString(String string) {
                return null;
            }
        });

        statusFilter.setItems(FXCollections.observableArrayList(DonationStatus.values()));
        statusFilter.setConverter(new StringConverter<>() {
            @Override
            public String toString(DonationStatus status) {
                return status == null ? "Все статусы" : status.getTitle();
            }

            @Override
            public DonationStatus fromString(String string) {
                return null;
            }
        });

        donorFilter.setConverter(new StringConverter<>() {
            @Override
            public String toString(Donor donor) {
                return donor == null ? "Все доноры" : donor.getFullName();
            }

            @Override
            public Donor fromString(String string) {
                return null;
            }
        });

        sortCombo.setItems(FXCollections.observableArrayList(
                SORT_DATE_DESC, SORT_DATE_ASC, SORT_AMOUNT_DESC, SORT_AMOUNT_ASC, SORT_DONOR, SORT_PURPOSE));
        sortCombo.setValue(SORT_DATE_DESC);
        sortCombo.valueProperty().addListener((observable, oldValue, newValue) -> applySort());

        donorSortCombo.setItems(FXCollections.observableArrayList(
                SORT_DONOR_NAME, SORT_DONOR_CITY, SORT_DONOR_DATE));
        donorSortCombo.setValue(SORT_DONOR_NAME);
        donorSortCombo.valueProperty().addListener((observable, oldValue, newValue) -> onDonorSearch());
    }

    private void reloadAll() {
        reloadDonors();
        onApplyFilters();
    }

    private void reloadDonors() {
        try {
            List<Donor> loaded = donorService.sortedByName();
            donors.setAll(loaded);
            donorCountLabel.setText("Доноров: " + loaded.size());

            Donor selectedFilterDonor = donorFilter.getValue();
            donorFilter.setItems(FXCollections.observableArrayList(loaded));
            if (selectedFilterDonor != null) {
                loaded.stream()
                        .filter(donor -> donor.getId() == selectedFilterDonor.getId())
                        .findFirst()
                        .ifPresent(donorFilter::setValue);
            }

            String selectedCity = cityFilter.getValue();
            cityFilter.setItems(FXCollections.observableArrayList(loaded.stream()
                    .map(Donor::getCity)
                    .distinct()
                    .sorted()
                    .collect(Collectors.toList())));
            cityFilter.setValue(selectedCity);
        } catch (DataAccessException e) {
            Dialogs.error("Не удалось загрузить доноров", e.getMessage());
        }
    }

    @FXML
    private void onApplyFilters() {
        BigDecimal amountFrom = parseOptionalAmount(amountFromField, "минимальной");
        if (amountFrom == null && !isBlank(amountFromField)) {
            return;
        }

        BigDecimal amountTo = parseOptionalAmount(amountToField, "максимальной");
        if (amountTo == null && !isBlank(amountToField)) {
            return;
        }

        DonationFilter criteria = new DonationFilter()
                .setText(searchField.getText())
                .setCategory(categoryFilter.getValue())
                .setStatus(statusFilter.getValue())
                .setDonorId(donorFilter.getValue() == null ? null : donorFilter.getValue().getId())
                .setDateFrom(dateFromPicker.getValue())
                .setDateTo(dateToPicker.getValue())
                .setAmountFrom(amountFrom)
                .setAmountTo(amountTo);

        try {
            donations.setAll(donationService.filter(criteria));
            applySort();
            updateSummary();
        } catch (BusinessException e) {
            Dialogs.warning("Некорректные условия отбора", e.getMessage());
        } catch (DataAccessException e) {
            Dialogs.error("Не удалось загрузить пожертвования", e.getMessage());
        }
    }

    @FXML
    private void onResetFilters() {
        searchField.clear();
        categoryFilter.setValue(null);
        statusFilter.setValue(null);
        donorFilter.setValue(null);
        dateFromPicker.setValue(null);
        dateToPicker.setValue(null);
        amountFromField.clear();
        amountToField.clear();
        sortCombo.setValue(SORT_DATE_DESC);

        onApplyFilters();
    }

    @FXML
    private void onRefresh() {
        donationsTable.getSortOrder().clear();
        reloadAll();
    }

    private void applySort() {
        donationsTable.getSortOrder().clear();

        Comparator<Donation> comparator = switch (sortCombo.getValue() == null ? SORT_DATE_DESC : sortCombo.getValue()) {
            case SORT_DATE_ASC -> Comparator.comparing(Donation::getCreatedAt);
            case SORT_AMOUNT_DESC -> Comparator.comparing(Donation::getAmount).reversed();
            case SORT_AMOUNT_ASC -> Comparator.comparing(Donation::getAmount);
            case SORT_DONOR -> Comparator.comparing(Donation::getDonorName)
                    .thenComparing(Donation::getAmount, Comparator.reverseOrder());
            case SORT_PURPOSE -> Comparator.comparing(Donation::getPurpose, String.CASE_INSENSITIVE_ORDER);
            default -> Comparator.comparing(Donation::getCreatedAt).reversed();
        };

        FXCollections.sort(donations, comparator);
    }

    private void updateSummary() {
        BigDecimal sum = donations.stream()
                .map(Donation::getAmount)
                .reduce(BigDecimal.ZERO, BigDecimal::add);

        donationCountLabel.setText("Записей в таблице: " + donations.size());
        donationSumLabel.setText("Сумма по выборке: " + String.format(Locale.FRANCE, "%,.2f", sum) + " руб.");
    }

    private void showDetails(Donation donation) {
        if (donation == null) {
            detailsLabel.setText("Выберите пожертвование в таблице, чтобы увидеть подробности.");
            return;
        }

        try {
            Donor donor = donorService.findById(donation.getDonorId());
            detailsLabel.setText(String.format(
                    "Пожертвование №%d от %s%nНазначение: %s%nНаправление: %s    Статус: %s    Сумма: %s руб.%n"
                            + "Донор: %s    Город: %s    Email: %s    Телефон: %s",
                    donation.getId(), donation.getCreatedAt().format(DATE_TIME), donation.getPurpose(),
                    donation.getCategory().getTitle(), donation.getStatus().getTitle(),
                    String.format(Locale.FRANCE, "%,.2f", donation.getAmount()),
                    donor.getFullName(), donor.getCity(), donor.getEmail(), donor.getPhone()));
        } catch (EntityNotFoundException | DataAccessException e) {
            detailsLabel.setText("Не удалось загрузить сведения о доноре: " + e.getMessage());
        }
    }

    private void showLinkedDonations(Donor donor) {
        if (donor == null) {
            linkedDonations.clear();
            return;
        }

        try {
            linkedDonations.setAll(donationService.filterByDonor(donor.getId()));
        } catch (EntityNotFoundException | DataAccessException e) {
            linkedDonations.clear();
            Dialogs.error("Не удалось загрузить пожертвования донора", e.getMessage());
        }
    }

    @FXML
    private void onAddDonation() {
        if (donorFilterSourceEmpty()) {
            return;
        }

        if (DonationDialogController.open(window(), null)) {
            onRefresh();
            Dialogs.info("Пожертвование добавлено", "Новая запись сохранена в базе данных.");
        }
    }

    private boolean donorFilterSourceEmpty() {
        if (donors.isEmpty()) {
            Dialogs.warning("Нет доноров",
                    "Сначала добавьте хотя бы одного донора на вкладке «Доноры»: "
                            + "пожертвование всегда привязано к донору.");
            return true;
        }
        return false;
    }

    @FXML
    private void onEditDonation() {
        Donation selected = selectedDonation();
        if (selected == null) {
            return;
        }

        if (DonationDialogController.open(window(), selected)) {
            onRefresh();
        }
    }

    @FXML
    private void onChangeStatus() {
        Donation selected = selectedDonation();
        if (selected == null) {
            return;
        }

        List<DonationStatus> allowed = Arrays.stream(DonationStatus.values())
                .filter(status -> selected.getStatus().canChangeTo(status))
                .collect(Collectors.toList());

        if (allowed.isEmpty()) {
            Dialogs.warning("Статус изменить нельзя",
                    "Пожертвование в статусе «" + selected.getStatus().getTitle() + "» является окончательным.");
            return;
        }

        ChoiceDialog<DonationStatus> dialog = new ChoiceDialog<>(allowed.get(0), allowed);
        dialog.initOwner(window());
        dialog.setTitle("Смена статуса");
        dialog.setHeaderText("Пожертвование №" + selected.getId()
                + ", текущий статус: " + selected.getStatus().getTitle());
        dialog.setContentText("Новый статус:");

        Optional<DonationStatus> answer = dialog.showAndWait();
        if (answer.isEmpty()) {
            return;
        }

        try {
            donationService.changeStatus(selected.getId(), answer.get());
            onRefresh();
        } catch (BusinessException | EntityNotFoundException e) {
            Dialogs.warning("Статус не изменён", e.getMessage());
        } catch (DataAccessException e) {
            Dialogs.error("Ошибка базы данных", e.getMessage());
        }
    }

    @FXML
    private void onDeleteDonation() {
        Donation selected = selectedDonation();
        if (selected == null) {
            return;
        }

        boolean confirmed = Dialogs.confirm("Удалить пожертвование №" + selected.getId() + "?",
                "Назначение: " + selected.getPurpose() + "\nСумма: " + selected.getAmount()
                        + " руб.\n\nДействие нельзя отменить.");

        if (!confirmed) {
            return;
        }

        try {
            donationService.delete(selected.getId());
            onRefresh();
        } catch (BusinessException | EntityNotFoundException e) {
            Dialogs.warning("Удаление отклонено", e.getMessage());
        } catch (DataAccessException e) {
            Dialogs.error("Ошибка базы данных", e.getMessage());
        }
    }

    @FXML
    private void onShowStatistics() {
        StatisticsController.open(window(), donations);
    }

    @FXML
    private void onExport() {
        if (donations.isEmpty()) {
            Dialogs.warning("Нечего выгружать", "В текущей выборке нет ни одного пожертвования.");
            return;
        }

        FileChooser chooser = new FileChooser();
        chooser.setTitle("Экспорт данных фонда");
        chooser.setInitialFileName("export_fund.xlsx");
        chooser.getExtensionFilters().addAll(
                new FileChooser.ExtensionFilter("Книга Excel (*.xlsx)", "*.xlsx"),
                new FileChooser.ExtensionFilter("Таблица CSV (*.csv)", "*.csv"));

        File target = chooser.showSaveDialog(window());
        if (target == null) {
            return;
        }

        Exporter exporter = target.getName().toLowerCase(Locale.ROOT).endsWith(".csv")
                ? new CsvExporter()
                : new ExcelExporter();

        try {
            String path = exporter.export(donorService.findAll(), donations, target);
            Dialogs.info("Экспорт выполнен", "Формат: " + exporter.getFormatName() + "\nФайл: " + path);
        } catch (RuntimeException e) {
            Dialogs.error("Не удалось выполнить экспорт", e.getMessage());
        }
    }

    @FXML
    private void onDonorSearch() {
        try {
            String text = donorSearchField.getText() == null ? "" : donorSearchField.getText().trim();
            String city = cityFilter.getValue();

            List<Donor> found = text.isEmpty() ? donorService.findAll() : donorService.search(text);

            List<Donor> result = found.stream()
                    .filter(donor -> city == null || donor.getCity().equalsIgnoreCase(city))
                    .sorted(donorComparator())
                    .collect(Collectors.toList());

            donors.setAll(result);
            donorCountLabel.setText("Доноров: " + result.size());
        } catch (BusinessException e) {
            Dialogs.warning("Некорректный поиск", e.getMessage());
        } catch (DataAccessException e) {
            Dialogs.error("Не удалось выполнить поиск", e.getMessage());
        }
    }

    private Comparator<Donor> donorComparator() {
        String selected = donorSortCombo.getValue() == null ? SORT_DONOR_NAME : donorSortCombo.getValue();

        return switch (selected) {
            case SORT_DONOR_CITY -> Comparator.comparing(Donor::getCity, String.CASE_INSENSITIVE_ORDER)
                    .thenComparing(Donor::getFullName, String.CASE_INSENSITIVE_ORDER);
            case SORT_DONOR_DATE -> Comparator.comparing(Donor::getRegisteredAt).reversed();
            default -> Comparator.comparing(Donor::getFullName, String.CASE_INSENSITIVE_ORDER);
        };
    }

    @FXML
    private void onResetDonorFilters() {
        donorSearchField.clear();
        cityFilter.setValue(null);
        donorSortCombo.setValue(SORT_DONOR_NAME);
        reloadDonors();
    }

    @FXML
    private void onAddDonor() {
        if (DonorDialogController.open(window(), null)) {
            reloadDonors();
            Dialogs.info("Донор добавлен", "Новый донор сохранён в базе данных.");
        }
    }

    @FXML
    private void onEditDonor() {
        Donor selected = selectedDonor();
        if (selected == null) {
            return;
        }

        if (DonorDialogController.open(window(), selected)) {
            reloadAll();
        }
    }

    @FXML
    private void onDeleteDonor() {
        Donor selected = selectedDonor();
        if (selected == null) {
            return;
        }

        int linked = linkedDonations.size();
        boolean confirmed = Dialogs.confirm("Удалить донора «" + selected.getFullName() + "»?",
                linked > 0
                        ? "Вместе с донором будут удалены все его пожертвования (" + linked + " шт.).\n\n"
                        + "Действие нельзя отменить."
                        : "Действие нельзя отменить.");

        if (!confirmed) {
            return;
        }

        try {
            donorService.delete(selected.getId());
            linkedDonations.clear();
            reloadAll();
        } catch (BusinessException | EntityNotFoundException e) {
            Dialogs.warning("Удаление отклонено", e.getMessage());
        } catch (DataAccessException e) {
            Dialogs.error("Ошибка базы данных", e.getMessage());
        }
    }

    private Donation selectedDonation() {
        Donation selected = donationsTable.getSelectionModel().getSelectedItem();
        if (selected == null) {
            Dialogs.warning("Запись не выбрана", "Выделите пожертвование в таблице и повторите действие.");
        }
        return selected;
    }

    private Donor selectedDonor() {
        Donor selected = donorsTable.getSelectionModel().getSelectedItem();
        if (selected == null) {
            Dialogs.warning("Запись не выбрана", "Выделите донора в таблице и повторите действие.");
        }
        return selected;
    }

    private BigDecimal parseOptionalAmount(TextField field, String name) {
        if (isBlank(field)) {
            return null;
        }

        try {
            return new BigDecimal(field.getText().trim().replace(',', '.').replace(" ", ""));
        } catch (NumberFormatException e) {
            Dialogs.warning("Некорректная сумма",
                    "Значение " + name + " суммы должно быть числом, например 1000 или 7500.50");
            return null;
        }
    }

    private boolean isBlank(TextField field) {
        return field.getText() == null || field.getText().trim().isEmpty();
    }

    private Window window() {
        return donationsTable.getScene().getWindow();
    }
}
