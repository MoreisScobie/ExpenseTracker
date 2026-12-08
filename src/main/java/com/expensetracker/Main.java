package com.expensetracker;

import com.expensetracker.db.DatabaseManager;
import com.expensetracker.db.SampleData;
import com.expensetracker.ui.CategoryView;
import com.expensetracker.ui.ExpenseView;
import com.expensetracker.ui.MonthlySummaryView;
import com.expensetracker.ui.NavigationView;
import javafx.application.Application;
import javafx.application.Platform;
import javafx.geometry.Rectangle2D;
import javafx.scene.Scene;
import javafx.scene.control.Alert;
import javafx.stage.Screen;
import javafx.stage.Stage;
import javafx.stage.StageStyle;

import java.sql.SQLException;

public class Main extends Application {

    @Override
    public void start(Stage primaryStage) {
        // Use the operating system's title bar, minimize/maximize buttons, and Close button.
        primaryStage.initStyle(StageStyle.DECORATED);
        Platform.setImplicitExit(true);
        try {
            // Create the database before loading the screens.
            DatabaseManager.initializeDatabase();
            if (getParameters().getRaw().contains("--sample-data")) {
                SampleData.seedIfEmpty();
            }
            MonthlySummaryView summary = new MonthlySummaryView();
            ExpenseView expenses = new ExpenseView(() -> refreshSummary(summary, primaryStage));
            CategoryView categories = new CategoryView(() -> {
                refreshExpenses(expenses, primaryStage);
                refreshSummary(summary, primaryStage);
            });
            NavigationView navigation = new NavigationView(expenses, categories, summary,
                    () -> refreshExpenses(expenses, primaryStage),
                    () -> refreshSummary(summary, primaryStage), primaryStage::close);
            Scene scene = new Scene(navigation, 1100, 760);
            primaryStage.setTitle("Student Expense Tracker");
            primaryStage.setScene(scene);
            // Size the whole native window, including its title bar, to the usable desktop.
            // A small margin keeps the Close button reachable even on a short display.
            Rectangle2D desktop = Screen.getPrimary().getVisualBounds();
            double availableWidth = Math.max(1, desktop.getWidth() - 24);
            double availableHeight = Math.max(1, desktop.getHeight() - 24);
            double windowWidth = Math.min(1120, availableWidth);
            double windowHeight = Math.min(800, availableHeight);
            primaryStage.setMinWidth(Math.min(1000, availableWidth));
            primaryStage.setMinHeight(Math.min(680, availableHeight));
            primaryStage.setWidth(windowWidth);
            primaryStage.setHeight(windowHeight);
            primaryStage.setX(desktop.getMinX() + (desktop.getWidth() - windowWidth) / 2);
            primaryStage.setY(desktop.getMinY() + (desktop.getHeight() - windowHeight) / 2);
            primaryStage.setOnCloseRequest(event -> Platform.exit());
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
                    + "is accessible, then return to the Expenses screen to try again.");
            alert.showAndWait();
        }
    }

    private void refreshSummary(MonthlySummaryView summary, Stage owner) {
        try {
            summary.refreshData();
        } catch (SQLException error) {
            error.printStackTrace();
            Alert alert = new Alert(Alert.AlertType.ERROR);
            alert.initOwner(owner);
            alert.setTitle("Unable to refresh monthly summary");
            alert.setHeaderText("The monthly summary could not be reloaded.");
            alert.setContentText("Any saved changes are still saved. Check that expenses.db "
                    + "is accessible, then return to Monthly summary or choose Refresh to try again.");
            alert.showAndWait();
        }
    }

    public static void main(String[] args) {
        launch(args);
    }
}
