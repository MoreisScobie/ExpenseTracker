package com.expensetracker.ui;

import com.expensetracker.db.ExpenseDAO;
import com.expensetracker.model.CategorySummary;
import com.expensetracker.model.Expense;
import javafx.beans.property.ReadOnlyStringWrapper;
import javafx.geometry.Insets;
import javafx.geometry.Orientation;
import javafx.scene.control.Alert;
import javafx.scene.control.Button;
import javafx.scene.control.ComboBox;
import javafx.scene.control.Label;
import javafx.scene.control.Spinner;
import javafx.scene.control.SplitPane;
import javafx.scene.control.TableCell;
import javafx.scene.control.TableColumn;
import javafx.scene.control.TableView;
import javafx.scene.layout.BorderPane;
import javafx.scene.layout.HBox;
import javafx.scene.layout.Priority;
import javafx.scene.layout.VBox;
import javafx.util.StringConverter;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.sql.SQLException;
import java.text.NumberFormat;
import java.time.Month;
import java.time.YearMonth;
import java.time.format.DateTimeFormatter;
import java.time.format.TextStyle;
import java.util.List;
import java.util.Locale;
import java.util.Objects;
import java.util.function.Function;

/** A read-only monthly view; totals and month filtering are computed in SQL. */
public class MonthlySummaryView extends BorderPane {
    private static final YearMonth FIRST_MONTH = YearMonth.of(1, 1);
    private static final YearMonth LAST_MONTH = YearMonth.of(9999, 12);
    private static final DateTimeFormatter MONTH_LABEL = DateTimeFormatter.ofPattern("MMMM uuuu", Locale.US);

    private final ExpenseDAO expenseDAO;
    private final ComboBox<Month> monthPicker = new ComboBox<>();
    private final Spinner<Integer> yearPicker = new Spinner<>(1, 9999, YearMonth.now().getYear());
    private final TableView<CategorySummary> categoryTable = new TableView<>();
    private final TableView<Expense> expenseTable = new TableView<>();
    private final Label total = new Label();
    private final Label status = new Label();
    private final Button previous = new Button("Previous month");
    private final Button next = new Button("Next month");
    private final NumberFormat currency = NumberFormat.getCurrencyInstance(Locale.US);
    private YearMonth selectedMonth = YearMonth.now();
    private boolean updatingSelectors;

    public MonthlySummaryView() throws SQLException {
        this(new ExpenseDAO());
    }

    /** Uses an isolated database in GUI integration checks. */
    MonthlySummaryView(ExpenseDAO expenseDAO) throws SQLException {
        this.expenseDAO = Objects.requireNonNull(expenseDAO);
        currency.setRoundingMode(RoundingMode.HALF_UP);
        setPadding(new Insets(24));
        setStyle("-fx-background-color: #f5f7fb; -fx-font-size: 14px;");

        Label heading = new Label("Monthly Summary");
        heading.setStyle("-fx-font-size: 28px; -fx-font-weight: bold;");
        Label subtitle = new Label("Review monthly spending and compare it with your category limits.");
        subtitle.setWrapText(true);
        total.setId("summary-total");
        total.setStyle("-fx-font-size: 19px; -fx-font-weight: bold;");
        VBox header = new VBox(8, heading, subtitle, createMonthControls(), total);
        header.setPadding(new Insets(0, 0, 18, 0));
        setTop(header);

        configureCategoryTable();
        configureExpenseTable();
        VBox categorySection = section("Spending by category", categoryTable);
        VBox expenseSection = section("Expenses for this month — newest first", expenseTable);
        SplitPane details = new SplitPane(categorySection, expenseSection);
        details.setOrientation(Orientation.VERTICAL);
        details.setDividerPositions(0.48);
        details.setId("summary-details");
        setCenter(details);

        status.setId("summary-status");
        status.setWrapText(true);
        status.setPadding(new Insets(12, 0, 0, 0));
        setBottom(status);
        refreshData();
    }

    private HBox createMonthControls() {
        monthPicker.setId("summary-month");
        monthPicker.getItems().setAll(Month.values());
        monthPicker.setEditable(false);
        monthPicker.setPrefWidth(145);
        monthPicker.setConverter(new StringConverter<>() {
            @Override
            public String toString(Month month) {
                return month == null ? "" : month.getDisplayName(TextStyle.FULL, Locale.US);
            }

            @Override
            public Month fromString(String text) {
                // The picker is not editable; only the listed months can be chosen.
                return null;
            }
        });
        yearPicker.setId("summary-year");
        yearPicker.setEditable(false);
        yearPicker.setPrefWidth(100);
        restoreSelectors();
        monthPicker.setOnAction(event -> selectedControlsChanged());
        yearPicker.valueProperty().addListener((observable, old, value) -> selectedControlsChanged());

        Label monthLabel = new Label("Month");
        monthLabel.setLabelFor(monthPicker);
        Label yearLabel = new Label("Year");
        yearLabel.setLabelFor(yearPicker);
        previous.setId("summary-previous");
        previous.setOnAction(event -> requestMonth(selectedMonth.minusMonths(1)));
        next.setId("summary-next");
        next.setOnAction(event -> requestMonth(selectedMonth.plusMonths(1)));
        Button current = new Button("Current month");
        current.setId("summary-current");
        current.setOnAction(event -> requestMonth(YearMonth.now()));
        Button refresh = new Button("Refresh");
        refresh.setId("summary-refresh");
        refresh.setOnAction(event -> requestMonth(selectedMonth));
        HBox controls = new HBox(8, monthLabel, monthPicker, yearLabel, yearPicker,
                previous, next, current, refresh);
        controls.setStyle("-fx-alignment: center-left;");
        return controls;
    }

    private void configureCategoryTable() {
        categoryTable.setId("summary-categories");
        categoryTable.setColumnResizePolicy(TableView.CONSTRAINED_RESIZE_POLICY_FLEX_LAST_COLUMN);
        categoryTable.setPlaceholder(new Label("Create spending categories in the Categories screen."));
        categoryTable.getColumns().add(column("Category", CategorySummary::getCategoryName, 210));
        categoryTable.getColumns().add(column("Spent", row -> formatMoney(row.getTotalSpent()), 150));
        categoryTable.getColumns().add(column("Monthly limit", row -> row.getMonthlyLimit() == null
                ? "No limit" : formatMoney(row.getMonthlyLimit()), 150));
        TableColumn<CategorySummary, String> limitStatus = column("Limit status", this::limitStatus, 250);
        limitStatus.setCellFactory(ignored -> new TableCell<>() {
            @Override
            protected void updateItem(String value, boolean empty) {
                super.updateItem(value, empty);
                setText(empty ? null : value);
                // Text states the overage, so the warning does not depend on color alone.
                setStyle(!empty && value != null && value.startsWith("Over ")
                        ? "-fx-text-fill: #a32121; -fx-font-weight: bold;" : "");
            }
        });
        categoryTable.getColumns().add(limitStatus);
    }

    private void configureExpenseTable() {
        expenseTable.setId("summary-expenses");
        expenseTable.setColumnResizePolicy(TableView.CONSTRAINED_RESIZE_POLICY_FLEX_LAST_COLUMN);
        expenseTable.setPlaceholder(new Label("No expenses were recorded in this month."));
        expenseTable.getColumns().add(column("Date", Expense::getDate, 140));
        expenseTable.getColumns().add(column("Description", Expense::getDescription, 340));
        expenseTable.getColumns().add(column("Category", Expense::getCategoryName, 210));
        expenseTable.getColumns().add(column("Amount", row -> formatMoney(row.getAmount()), 140));
    }

    private <T> TableColumn<T, String> column(String title, Function<T, String> text, int width) {
        TableColumn<T, String> column = new TableColumn<>(title);
        column.setCellValueFactory(cell -> new ReadOnlyStringWrapper(text.apply(cell.getValue())));
        column.setPrefWidth(width);
        column.setSortable(false);
        return column;
    }

    private VBox section(String title, TableView<?> table) {
        Label label = new Label(title);
        label.setStyle("-fx-font-size: 16px; -fx-font-weight: bold;");
        VBox section = new VBox(8, label, table);
        section.setPadding(new Insets(8));
        section.setMinHeight(150);
        VBox.setVgrow(table, Priority.ALWAYS);
        return section;
    }

    private String formatMoney(double amount) {
        return Double.isFinite(amount) ? currency.format(BigDecimal.valueOf(amount)) : "Too large to display";
    }

    private String limitStatus(CategorySummary row) {
        if (!Double.isFinite(row.getTotalSpent())) {
            return row.isOverLimit() ? "Over limit; total too large to display" : "Total too large to display";
        }
        if (row.getMonthlyLimit() == null) {
            return "No limit set";
        }
        if (!Double.isFinite(row.getMonthlyLimit())) {
            return "Limit too large to display";
        }
        if (row.isOverLimit()) {
            return "Over by " + formatMoney(row.getAmountOverLimit());
        }
        BigDecimal spent = BigDecimal.valueOf(row.getTotalSpent()).setScale(2, RoundingMode.HALF_UP);
        BigDecimal limit = BigDecimal.valueOf(row.getMonthlyLimit()).setScale(2, RoundingMode.HALF_UP);
        return spent.compareTo(limit) == 0 ? "At limit" : "Within limit";
    }

    /** Reloads the same selected month after category, limit, or expense changes. */
    public void refreshData() throws SQLException {
        selectMonth(selectedMonth);
    }

    /** Selects and loads a complete month without exposing partially refreshed results. */
    public void selectMonth(YearMonth month) throws SQLException {
        if (month == null || month.isBefore(FIRST_MONTH) || month.isAfter(LAST_MONTH)) {
            throw new IllegalArgumentException("Choose a month in a year from 1 through 9999.");
        }
        try {
            String yearMonth = month.toString();
            List<CategorySummary> categories = expenseDAO.getMonthlySummary(yearMonth);
            List<Expense> expenses = expenseDAO.getExpensesByMonth(yearMonth, null);
            double monthlyTotal = expenseDAO.getMonthlyTotal(yearMonth);
            // All reads succeeded: the tables and label can now switch together.
            categoryTable.getItems().setAll(categories);
            expenseTable.getItems().setAll(expenses);
            selectedMonth = month;
            restoreSelectors();
            total.setText(month.format(MONTH_LABEL) + " spending: " + formatMoney(monthlyTotal));
            long overLimit = categories.stream().filter(CategorySummary::isOverLimit).count();
            status.setText(expenses.size() + (expenses.size() == 1 ? " expense" : " expenses") + " in "
                    + month.format(MONTH_LABEL) + ". " + (overLimit == 0
                    ? "No categories are over their monthly limit."
                    : overLimit + (overLimit == 1 ? " category is" : " categories are") + " over the monthly limit."));
            if (!Double.isFinite(monthlyTotal)) {
                status.setText(status.getText() + " Some totals exceed the supported range. "
                        + "Edit or delete unusually large amounts in the Expenses screen.");
            }
        } catch (SQLException error) {
            restoreSelectors();
            status.setText("Could not load " + month.format(MONTH_LABEL) + ". Showing the previous results for "
                    + selectedMonth.format(MONTH_LABEL) + "; use Refresh to try again.");
            throw error;
        }
    }

    private void selectedControlsChanged() {
        if (!updatingSelectors && monthPicker.getValue() != null && yearPicker.getValue() != null) {
            requestMonth(YearMonth.of(yearPicker.getValue(), monthPicker.getValue()));
        }
    }

    private void requestMonth(YearMonth month) {
        try {
            selectMonth(month);
        } catch (SQLException error) {
            error.printStackTrace();
            Alert alert = new Alert(Alert.AlertType.ERROR);
            if (getScene() != null) {
                alert.initOwner(getScene().getWindow());
            }
            alert.setTitle("Unable to load monthly summary");
            alert.setHeaderText("The monthly summary could not be refreshed.");
            alert.setContentText("The previous results are still shown. Check that expenses.db is accessible, "
                    + "then use Refresh to try again.");
            alert.showAndWait();
        }
    }

    private void restoreSelectors() {
        updatingSelectors = true;
        try {
            monthPicker.setValue(selectedMonth.getMonth());
            yearPicker.getValueFactory().setValue(selectedMonth.getYear());
            previous.setDisable(selectedMonth.equals(FIRST_MONTH));
            next.setDisable(selectedMonth.equals(LAST_MONTH));
        } finally {
            updatingSelectors = false;
        }
    }
}
