package com.expensetracker;

import com.expensetracker.db.DatabaseManager;
import com.expensetracker.ui.CategoryView;
import javafx.application.Application;
import javafx.application.Platform;
import javafx.scene.Scene;
import javafx.scene.control.Alert;
import javafx.stage.Stage;

import java.sql.SQLException;

public class Main extends Application {

    @Override
    public void start(Stage primaryStage) {
        try {
            // Create the database before loading the saved categories.
            DatabaseManager.initializeDatabase();
            Scene scene = new Scene(new CategoryView(), 900, 600);
            primaryStage.setTitle("Student Expense Tracker");
            primaryStage.setMinWidth(780);
            primaryStage.setMinHeight(600);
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

    public static void main(String[] args) {
        launch(args);
    }
}
