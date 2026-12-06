package com.expensetracker;

import com.expensetracker.db.DatabaseManager;
import com.expensetracker.ui.CategoryView;
import com.expensetracker.ui.ExpenseView;
import javafx.application.Application;
import javafx.application.Platform;
import javafx.scene.Scene;
import javafx.scene.control.Alert;
import javafx.scene.control.Tab;
import javafx.scene.control.TabPane;
import javafx.stage.Stage;

import java.sql.SQLException;

public class Main extends Application {

    @Override
    public void start(Stage primaryStage) {
        try {
            // Create the database before loading either screen.
            DatabaseManager.initializeDatabase();
            ExpenseView expenses = new ExpenseView();
            CategoryView categories = new CategoryView(() -> refreshExpenses(expenses, primaryStage));
            Tab expensesTab = new Tab("Expenses", expenses);
            Tab categoriesTab = new Tab("Categories", categories);
            TabPane tabs = new TabPane(expensesTab, categoriesTab);
            tabs.setTabClosingPolicy(TabPane.TabClosingPolicy.UNAVAILABLE);
            expensesTab.setOnSelectionChanged(event -> {
                if (expensesTab.isSelected()) {
                    refreshExpenses(expenses, primaryStage);
                }
            });
            Scene scene = new Scene(tabs, 1100, 760);
            primaryStage.setTitle("Student Expense Tracker");
            primaryStage.setMinWidth(1000);
            primaryStage.setMinHeight(680);
            primaryStage.setScene(scene);
            primaryStage.show();
        } catch (SQLException e) {
            e.printStackTrace();
            Alert alert = new Alert(Alert.AlertType.ERROR);
            alert.setTitle("Unable to open Expense Tracker");
            alert.setHeaderText("The database could not be opened.");
            alert.setContentText("Run the app from your project folder and make sure "
                    + "expenses.db is writable, then try again.");
            alert.showAndWait();
            Platform.exit();
        }
    }

    private void refreshExpenses(ExpenseView expenses, Stage owner) {
        try {
            expenses.refreshData();
        } catch (SQLException error) {
            error.printStackTrace();
            Alert alert = new Alert(Alert.AlertType.ERROR);
            alert.initOwner(owner);
            alert.setTitle("Unable to refresh expenses");
            alert.setHeaderText("The expense list could not be reloaded.");
            alert.setContentText("Any saved changes are still saved. Check that expenses.db "
                    + "is accessible, then return to the Expenses tab to try again.");
            alert.showAndWait();
        }
    }

    public static void main(String[] args) {
        launch(args);
    }
}
