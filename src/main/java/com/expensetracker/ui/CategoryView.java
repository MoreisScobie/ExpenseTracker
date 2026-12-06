package com.expensetracker.ui;

import com.expensetracker.db.CategoryDAO;
import com.expensetracker.model.Category;
import javafx.beans.property.ReadOnlyStringWrapper;
import javafx.geometry.Insets;
import javafx.scene.control.Alert;
import javafx.scene.control.Button;
import javafx.scene.control.ButtonType;
import javafx.scene.control.Label;
import javafx.scene.control.ScrollPane;
import javafx.scene.control.TableColumn;
import javafx.scene.control.TableView;
import javafx.scene.control.TextField;
import javafx.scene.layout.BorderPane;
import javafx.scene.layout.HBox;
import javafx.scene.layout.Priority;
import javafx.scene.layout.VBox;

import java.sql.SQLException;
import java.text.NumberFormat;
import java.util.Locale;

/** Category management; database work stays in CategoryDAO. */
public class CategoryView extends BorderPane {
    private final CategoryDAO categoryDAO = new CategoryDAO();
    private final Runnable onCategoriesChanged;
    private final TableView<Category> table = new TableView<>();
    private final TextField nameField = new TextField();
    private final TextField limitField = new TextField();
    private final Label formTitle = new Label("New category");
    private final Label status = new Label("Add a category, or select one to edit.");
    private final NumberFormat currency = NumberFormat.getCurrencyInstance(Locale.US);

    public CategoryView() throws SQLException {
        this(() -> { });
    }

    public CategoryView(Runnable onCategoriesChanged) throws SQLException {
        this.onCategoriesChanged = onCategoriesChanged;
        setPadding(new Insets(24));
        setStyle("-fx-background-color: #f5f7fb; -fx-font-size: 14px;");

        Label heading = new Label("Categories");
        heading.setStyle("-fx-font-size: 28px; -fx-font-weight: bold;");
        Label subtitle = new Label("Organize your spending and set optional monthly limits.");
        subtitle.setWrapText(true);
        VBox header = new VBox(6, heading, subtitle);
        header.setPadding(new Insets(0, 0, 22, 0));
        setTop(header);

        configureTable();
        VBox form = createForm();
        ScrollPane formScroll = new ScrollPane(form);
        formScroll.setFitToWidth(true);
        formScroll.setHbarPolicy(ScrollPane.ScrollBarPolicy.NEVER);
        formScroll.setPrefWidth(330);
        formScroll.setMinWidth(330);
        HBox content = new HBox(20, table, formScroll);
        HBox.setHgrow(table, Priority.ALWAYS);
        setCenter(content);

        status.setId("category-status");
        status.setWrapText(true);
        status.setPadding(new Insets(16, 0, 0, 0));
        setBottom(status);
        table.getItems().setAll(categoryDAO.getAllCategories());
    }

    private void configureTable() {
        table.setId("category-table");
        table.setPlaceholder(new Label("No categories yet. Add your first category."));
        table.setColumnResizePolicy(TableView.CONSTRAINED_RESIZE_POLICY);
        table.setMinWidth(340);

        TableColumn<Category, String> name = new TableColumn<>("Category");
        name.setCellValueFactory(cell -> new ReadOnlyStringWrapper(cell.getValue().getName()));
        name.setPrefWidth(240);

        TableColumn<Category, String> limit = new TableColumn<>("Monthly limit");
        limit.setCellValueFactory(cell -> new ReadOnlyStringWrapper(
                cell.getValue().getMonthlyLimit() == null ? "No limit"
                        : currency.format(cell.getValue().getMonthlyLimit())));
        limit.setPrefWidth(160);
        limit.setSortable(false);
        table.getColumns().add(name);
        table.getColumns().add(limit);

        table.getSelectionModel().selectedItemProperty().addListener((observable, old, selected) -> {
            formTitle.setText(selected == null ? "New category" : "Edit category");
            nameField.setText(selected == null ? "" : selected.getName());
            limitField.setText(selected == null || selected.getMonthlyLimit() == null
                    ? "" : Double.toString(selected.getMonthlyLimit()));
        });
    }

    private VBox createForm() {
        formTitle.setStyle("-fx-font-size: 19px; -fx-font-weight: bold;");
        nameField.setId("category-name");
        nameField.setPromptText("For example, Food");
        limitField.setId("category-limit");
        limitField.setPromptText("For example, 200.00");

        Label nameLabel = new Label("Category name");
        nameLabel.setLabelFor(nameField);
        Label limitLabel = new Label("Monthly limit ($, optional)");
        limitLabel.setLabelFor(limitField);
        Label hint = new Label("Leave the limit blank for no limit. Clear it when editing to remove a limit.");
        hint.setWrapText(true);
        hint.setStyle("-fx-text-fill: #526176; -fx-font-size: 12px;");

        Button add = new Button("Add category");
        add.setId("add-category");
        add.setMaxWidth(Double.MAX_VALUE);
        add.disableProperty().bind(table.getSelectionModel().selectedItemProperty().isNotNull());
        add.setOnAction(event -> saveCategory(false));

        Button save = new Button("Save changes");
        save.setId("save-category");
        save.setMaxWidth(Double.MAX_VALUE);
        save.disableProperty().bind(table.getSelectionModel().selectedItemProperty().isNull());
        save.setOnAction(event -> saveCategory(true));

        Button delete = new Button("Delete category");
        delete.setId("delete-category");
        delete.setMaxWidth(Double.MAX_VALUE);
        delete.disableProperty().bind(table.getSelectionModel().selectedItemProperty().isNull());
        delete.setOnAction(event -> deleteCategory());

        Button clear = new Button("Clear / new category");
        clear.setId("clear-category");
        clear.setMaxWidth(Double.MAX_VALUE);
        clear.setOnAction(event -> {
            clearForm();
            status.setText("Enter a name to add a new category.");
        });

        VBox fields = new VBox(7, nameLabel, nameField, limitLabel, limitField, hint);
        VBox buttons = new VBox(8, add, save, delete, clear);
        VBox form = new VBox(18, formTitle, fields, buttons);
        form.setPadding(new Insets(18));
        form.setPrefWidth(310);
        form.setMinWidth(310);
        form.setStyle("-fx-background-color: white; -fx-background-radius: 8;");
        return form;
    }

    private void saveCategory(boolean editing) {
        Category selected = table.getSelectionModel().getSelectedItem();
        if (editing && selected == null) {
            return;
        }
        try {
            String name = nameField.getText().strip();
            if (name.isEmpty()) {
                throw new IllegalArgumentException("Enter a category name.");
            }
            Double limit = parseLimit();
            // Give immediate feedback; the database also enforces unique names.
            for (Category category : table.getItems()) {
                if ((!editing || category.getId() != selected.getId())
                        && category.getName().equalsIgnoreCase(name)) {
                    throw new IllegalArgumentException("A category with that name already exists. "
                            + "Names must be unique, regardless of capitalization.");
                }
            }
            if (editing) {
                categoryDAO.updateCategory(selected.getId(), name, limit);
            } else {
                categoryDAO.addCategory(name, limit);
            }
            refreshAfterChange(editing ? "Category updated." : "Category added.");
        } catch (IllegalArgumentException e) {
            showError("Check the category details", e.getMessage());
        } catch (SQLException e) {
            showDatabaseError(e);
        }
    }

    private Double parseLimit() {
        String text = limitField.getText().strip();
        if (text.isEmpty()) {
            return null;
        }
        double limit;
        try {
            limit = Double.parseDouble(text);
        } catch (NumberFormatException e) {
            throw new IllegalArgumentException("Enter a numeric monthly limit, such as 200.00, or leave it blank.");
        }
        if (!Double.isFinite(limit) || limit <= 0) {
            throw new IllegalArgumentException("The monthly limit must be greater than $0, or left blank.");
        }
        return limit;
    }

    private void deleteCategory() {
        Category selected = table.getSelectionModel().getSelectedItem();
        if (selected == null) {
            return;
        }
        try {
            if (categoryDAO.hasExpenses(selected.getId())) {
                showError("Category cannot be deleted", "This category still has expenses. "
                        + "Move or delete those expenses before deleting the category.");
                return;
            }
            Alert confirmation = new Alert(Alert.AlertType.CONFIRMATION);
            confirmation.initOwner(getScene().getWindow());
            confirmation.setTitle("Delete category");
            confirmation.setHeaderText("Delete \"" + selected.getName() + "\"?");
            confirmation.setContentText("This cannot be undone.");
            if (confirmation.showAndWait().orElse(ButtonType.CANCEL) == ButtonType.OK) {
                categoryDAO.deleteCategory(selected.getId());
                refreshAfterChange("Category deleted.");
            }
        } catch (SQLException e) {
            showDatabaseError(e);
        }
    }

    private void refreshAfterChange(String message) {
        clearForm();
        try {
            table.getItems().setAll(categoryDAO.getAllCategories());
            status.setText(message);
        } catch (SQLException e) {
            e.printStackTrace();
            status.setText(message + " Restart the app to reload the category list.");
            showError("Category list could not be refreshed",
                    "Your change was saved, but the list could not be reloaded. Please restart the app.");
        }
        // Refresh category names and choices in the Expenses screen after a saved change.
        onCategoriesChanged.run();
    }

    private void clearForm() {
        table.getSelectionModel().clearSelection();
        nameField.clear();
        limitField.clear();
        nameField.requestFocus();
    }

    private void showDatabaseError(SQLException error) {
        error.printStackTrace();
        String details = String.valueOf(error.getMessage()).toLowerCase(Locale.ROOT);
        if (details.contains("unique constraint")) {
            showError("Category name already exists", "Choose a different name. "
                    + "Names must be unique, regardless of capitalization.");
        } else if (details.contains("foreign key")) {
            showError("Category cannot be deleted", "This category still has expenses. "
                    + "Move or delete those expenses before deleting the category.");
        } else {
            showError("Category could not be saved", "Please try again. "
                    + "If this continues, check that expenses.db is writable.");
        }
    }

    private void showError(String heading, String message) {
        Alert alert = new Alert(Alert.AlertType.ERROR);
        alert.initOwner(getScene().getWindow());
        alert.setTitle("Category management");
        alert.setHeaderText(heading);
        alert.setContentText(message);
        alert.showAndWait();
    }
}
