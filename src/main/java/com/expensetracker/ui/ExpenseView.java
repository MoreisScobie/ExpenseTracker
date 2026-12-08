package com.expensetracker.ui;

import com.expensetracker.db.CategoryDAO;
import com.expensetracker.db.ExpenseDAO;
import com.expensetracker.model.Category;
import com.expensetracker.model.Expense;
import com.expensetracker.validation.ExpenseValidation;
import javafx.beans.binding.Bindings;
import javafx.beans.property.ReadOnlyStringWrapper;
import javafx.geometry.Insets;
import javafx.scene.control.*;
import javafx.scene.layout.BorderPane;
import javafx.scene.layout.HBox;
import javafx.scene.layout.Priority;
import javafx.scene.layout.VBox;
import javafx.util.StringConverter;

import java.sql.SQLException;
import java.text.NumberFormat;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.function.Function;

/** Expense entry and editing, with SQL-backed filtering and totals. */
public class ExpenseView extends BorderPane {
    private final ExpenseDAO expenseDAO;
    private final CategoryDAO categoryDAO;
    private final TableView<Expense> table = new TableView<>();
    private final TextField amountField = new TextField();
    private final TextField descriptionField = new TextField();
    private final DatePicker dateField = new DatePicker(LocalDate.now());
    private final ComboBox<Category> categoryField = new ComboBox<>();
    private final ComboBox<Category> categoryFilter = new ComboBox<>();
    private final Category allCategories = new Category(0, "All categories", null);
    private final Label formTitle = new Label("New expense");
    private final Label total = new Label();
    private final Label status = new Label("Add an expense, or select a row to edit.");
    private final Label categoryHint = new Label();
    private final NumberFormat currency = NumberFormat.getCurrencyInstance(Locale.US);
    private boolean refreshing;
    private String invalidDateText;
    private Runnable onExpensesChanged = () -> { };

    public ExpenseView() throws SQLException {
        this(new ExpenseDAO(), new CategoryDAO());
    }

    public ExpenseView(Runnable onExpensesChanged) throws SQLException {
        this();
        this.onExpensesChanged = java.util.Objects.requireNonNull(onExpensesChanged);
    }

    ExpenseView(ExpenseDAO expenseDAO, CategoryDAO categoryDAO) throws SQLException {
        this.expenseDAO = expenseDAO;
        this.categoryDAO = categoryDAO;
        setPadding(new Insets(24));
        setStyle("-fx-background-color: #f5f7fb; -fx-font-size: 14px;");
        Label heading = new Label("Expenses");
        heading.setStyle("-fx-font-size: 28px; -fx-font-weight: bold;");
        Label subtitle = new Label("Record your spending and review your expenses, newest first.");
        subtitle.setWrapText(true);
        total.setId("expense-total");
        total.setStyle("-fx-font-size: 17px; -fx-font-weight: bold;");
        categoryFilter.setId("expense-filter");
        categoryFilter.setPrefWidth(220);
        categoryFilter.setOnAction(event -> {
            if (!refreshing) {
                clearForm();
                try {
                    refreshData();
                    status.setText("Showing " + categoryFilter.getValue().getName() + ".");
                } catch (SQLException error) {
                    showDatabaseError("Expenses could not be loaded", error);
                }
            }
        });
        Label filterLabel = new Label("Filter by category");
        filterLabel.setLabelFor(categoryFilter);
        HBox filterRow = new HBox(12, filterLabel, categoryFilter);
        VBox header = new VBox(8, heading, subtitle, total, filterRow);
        header.setPadding(new Insets(0, 0, 18, 0));
        setTop(header);

        configureTable();
        ScrollPane formScroll = new ScrollPane(createForm());
        formScroll.setId("expense-form");
        formScroll.setFitToWidth(true);
        formScroll.setHbarPolicy(ScrollPane.ScrollBarPolicy.NEVER);
        formScroll.setPrefWidth(320);
        formScroll.setMinWidth(300);
        HBox content = new HBox(20, table, formScroll);
        HBox.setHgrow(table, Priority.ALWAYS);
        setCenter(content);
        status.setId("expense-status");
        status.setWrapText(true);
        status.setPadding(new Insets(14, 0, 0, 0));
        setBottom(status);
        refreshData();
    }

    private void configureTable() {
        table.setId("expense-table");
        table.setMinWidth(400);
        table.setColumnResizePolicy(TableView.CONSTRAINED_RESIZE_POLICY);
        table.setPlaceholder(new Label("No expenses match this category."));
        table.getColumns().add(column("Date", Expense::getDate, 110));
        table.getColumns().add(column("Description", Expense::getDescription, 210));
        table.getColumns().add(column("Category", Expense::getCategoryName, 130));
        table.getColumns().add(column("Amount", expense -> currency.format(expense.getAmount()), 100));
        table.getSelectionModel().selectedItemProperty().addListener((observable, old, selected) -> {
            if (!refreshing) {
                if (selected == null) {
                    resetFields();
                } else {
                    formTitle.setText("Edit expense");
                    amountField.setText(Double.toString(selected.getAmount()));
                    descriptionField.setText(selected.getDescription());
                    setDate(selected.getDate());
                    categoryField.setValue(findCategory(categoryField.getItems(), selected.getCategoryId()));
                }
            }
        });
    }

    private TableColumn<Expense, String> column(String title, Function<Expense, String> value, int width) {
        TableColumn<Expense, String> column = new TableColumn<>(title);
        column.setCellValueFactory(cell -> new ReadOnlyStringWrapper(value.apply(cell.getValue())));
        column.setPrefWidth(width);
        // The assignment's newest-first order is applied in the SQL query.
        column.setSortable(false);
        return column;
    }

    private VBox createForm() {
        formTitle.setStyle("-fx-font-size: 19px; -fx-font-weight: bold;");
        amountField.setId("expense-amount");
        amountField.setPromptText("For example, 12.50");
        descriptionField.setId("expense-description");
        descriptionField.setPromptText("For example, Lunch");
        dateField.setId("expense-date");
        dateField.getEditor().setId("expense-date-editor");
        dateField.setPromptText("YYYY-MM-DD");
        dateField.setMaxWidth(Double.MAX_VALUE);
        dateField.setConverter(new StringConverter<>() {
            @Override
            public String toString(LocalDate date) {
                return invalidDateText != null ? invalidDateText : date == null ? "" : date.toString();
            }

            @Override
            public LocalDate fromString(String text) {
                try {
                    String normalized = ExpenseValidation.normalizeDate(text);
                    invalidDateText = null;
                    return LocalDate.parse(normalized);
                } catch (IllegalArgumentException error) {
                    // Preserve a bad typed date when DatePicker commits on focus loss.
                    // Saving must reject this text instead of silently reusing the old date.
                    invalidDateText = text;
                    return dateField.getValue();
                }
            }
        });
        dateField.valueProperty().addListener(observable -> {
            LocalDate date = dateField.getValue();
            if (date != null) {
                invalidDateText = null;
                dateField.getEditor().setText(date.toString());
            }
        });
        dateField.getEditor().setText(LocalDate.now().toString());
        categoryField.setId("expense-category");
        categoryField.setPromptText("Choose a category");
        categoryField.setMaxWidth(Double.MAX_VALUE);
        categoryHint.setId("expense-category-hint");
        categoryHint.setWrapText(true);
        categoryHint.setMinHeight(VBox.USE_PREF_SIZE);
        categoryHint.setStyle("-fx-text-fill: #526176; -fx-font-size: 12px;");

        Button add = button("Add expense", "add-expense", () -> saveExpense(false));
        add.disableProperty().bind(table.getSelectionModel().selectedItemProperty().isNotNull()
                .or(Bindings.isEmpty(categoryField.getItems())));
        Button save = button("Save changes", "save-expense", () -> saveExpense(true));
        save.disableProperty().bind(table.getSelectionModel().selectedItemProperty().isNull()
                .or(Bindings.isEmpty(categoryField.getItems())));
        Button delete = button("Delete expense", "delete-expense", this::deleteExpense);
        delete.disableProperty().bind(table.getSelectionModel().selectedItemProperty().isNull());
        Button clear = button("Clear / new expense", "clear-expense", () -> {
            clearForm();
            status.setText("Enter the details of a new expense.");
        });

        VBox form = new VBox(8, formTitle, label("Amount ($)", amountField), amountField,
                label("Description", descriptionField), descriptionField,
                label("Date (YYYY-MM-DD)", dateField), dateField,
                label("Category", categoryField), categoryField, categoryHint,
                add, save, delete, clear);
        form.setPadding(new Insets(18));
        form.setStyle("-fx-background-color: white;");
        return form;
    }

    private Label label(String text, Control control) {
        Label label = new Label(text);
        label.setLabelFor(control);
        return label;
    }

    private Button button(String text, String id, Runnable action) {
        Button button = new Button(text);
        button.setId(id);
        button.setMaxWidth(Double.MAX_VALUE);
        button.setOnAction(event -> action.run());
        return button;
    }

    /** Refresh stored data after switching screens, preserving in-progress form edits. */
    public void refreshData() throws SQLException {
        List<Category> categories = categoryDAO.getAllCategories();
        Integer formCategoryId = categoryField.getValue() == null ? null : categoryField.getValue().getId();
        Integer filterId = categoryFilter.getValue() == null || categoryFilter.getValue().getId() == 0
                ? null : categoryFilter.getValue().getId();
        Category selectedFilter = findCategory(categories, filterId);
        Integer effectiveFilterId = selectedFilter == null ? null : selectedFilter.getId();
        Expense selectedExpense = table.getSelectionModel().getSelectedItem();
        List<Expense> expenses = expenseDAO.getExpenses(effectiveFilterId);
        double allTimeTotal = expenseDAO.getAllTimeTotal();

        refreshing = true;
        try {
            categoryField.getItems().setAll(categories);
            categoryField.setValue(findCategory(categories, formCategoryId));
            List<Category> filters = new ArrayList<>();
            filters.add(allCategories);
            filters.addAll(categories);
            categoryFilter.getItems().setAll(filters);
            categoryFilter.setValue(selectedFilter == null ? allCategories : selectedFilter);
            table.getItems().setAll(expenses);
            if (selectedExpense != null) {
                Expense replacement = expenses.stream().filter(expense -> expense.getId() == selectedExpense.getId())
                        .findFirst().orElse(null);
                table.getSelectionModel().select(replacement);
                if (replacement == null) {
                    resetFields();
                }
            }
            total.setText("All-time spending: " + currency.format(allTimeTotal));
            categoryHint.setText(categories.isEmpty()
                    ? "Create a category in the Categories screen before adding an expense."
                    : "Choose an existing category. A blank date uses today's date.");
        } finally {
            refreshing = false;
        }
    }

    private Category findCategory(List<Category> categories, Integer id) {
        return id == null ? null : categories.stream().filter(category -> category.getId() == id)
                .findFirst().orElse(null);
    }

    private void saveExpense(boolean editing) {
        Expense selected = table.getSelectionModel().getSelectedItem();
        if (editing && selected == null) {
            return;
        }
        try {
            double amount = ExpenseValidation.parseAmount(amountField.getText());
            String description = ExpenseValidation.normalizeDescription(descriptionField.getText());
            String date = ExpenseValidation.normalizeDate(dateField.getEditor().getText());
            Category category = categoryField.getValue();
            if (category == null) {
                throw new IllegalArgumentException("Choose an existing category. Create one in the Categories screen if needed.");
            }
            if (editing) {
                expenseDAO.updateExpense(new Expense(selected.getId(), amount, date, description,
                        category.getId(), category.getName()));
            } else {
                expenseDAO.addExpense(amount, date, description, category.getId());
            }
            refreshAfterChange(editing ? "Expense updated." : "Expense added.");
        } catch (IllegalArgumentException error) {
            showError("Check the expense details", error.getMessage());
        } catch (SQLException error) {
            showDatabaseError("Expense could not be saved", error);
        }
    }

    private void deleteExpense() {
        Expense selected = table.getSelectionModel().getSelectedItem();
        if (selected == null) {
            return;
        }
        Alert confirmation = new Alert(Alert.AlertType.CONFIRMATION);
        confirmation.initOwner(getScene().getWindow());
        confirmation.setTitle("Delete expense");
        confirmation.setHeaderText("Delete this " + currency.format(selected.getAmount()) + " expense?");
        confirmation.setContentText(selected.getDate() + " - " + selected.getDescription() + "\nThis cannot be undone.");
        if (confirmation.showAndWait().orElse(ButtonType.CANCEL) != ButtonType.OK) {
            return;
        }
        try {
            expenseDAO.deleteExpense(selected.getId());
            refreshAfterChange("Expense deleted.");
        } catch (IllegalArgumentException error) {
            showError("Expense could not be deleted", error.getMessage());
        } catch (SQLException error) {
            showDatabaseError("Expense could not be deleted", error);
        }
    }

    private void refreshAfterChange(String message) {
        clearForm();
        try {
            refreshData();
            status.setText(message + (categoryFilter.getValue().getId() == 0 ? ""
                    : " The list is filtered by " + categoryFilter.getValue().getName() + "."));
        } catch (SQLException error) {
            error.printStackTrace();
            status.setText(message + " Restart the app to reload the list and total.");
            showError("Expense list could not be refreshed",
                    "Your change was saved, but the list and total could not be reloaded. Please restart the app.");
        }
        // The monthly summary refreshes only after a successful database change.
        onExpensesChanged.run();
    }

    private void clearForm() {
        table.getSelectionModel().clearSelection();
        resetFields();
        amountField.requestFocus();
    }

    private void resetFields() {
        formTitle.setText("New expense");
        amountField.clear();
        descriptionField.clear();
        setDate(LocalDate.now().toString());
        categoryField.getSelectionModel().clearSelection();
    }

    private void setDate(String text) {
        invalidDateText = null;
        try {
            dateField.setValue(LocalDate.parse(text));
        } catch (RuntimeException error) {
            // Leave malformed dates from an older database visible so the user can correct them.
            dateField.setValue(LocalDate.now());
            invalidDateText = text;
        }
        dateField.getEditor().setText(text);
    }

    private void showDatabaseError(String heading, SQLException error) {
        error.printStackTrace();
        String details = String.valueOf(error.getMessage()).toLowerCase(Locale.ROOT);
        showError(heading, details.contains("foreign key")
                ? "That category is no longer available. Return to the Expenses screen and choose an existing category."
                : "Please try again. If this continues, check that expenses.db is writable.");
    }

    private void showError(String heading, String message) {
        Alert alert = new Alert(Alert.AlertType.ERROR);
        alert.initOwner(getScene().getWindow());
        alert.setTitle("Expense management");
        alert.setHeaderText(heading);
        alert.setContentText(message);
        alert.showAndWait();
    }
}
