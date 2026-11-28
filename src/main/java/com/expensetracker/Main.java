

package com.expensetracker;

import com.expensetracker.db.DatabaseManager;
import javafx.application.Application;
import javafx.scene.Scene;
import javafx.scene.control.Label;
import javafx.scene.layout.BorderPane;
import javafx.stage.Stage;

public class Main extends Application {

    @Override
    public void start(Stage primaryStage) {
        // Ensure SQLite file and tables exist before rendering UI
        DatabaseManager.initializeDatabase();

        BorderPane root = new BorderPane();
        root.setCenter(new Label("Expense Tracker initialized — build your tabs/views here!"));

        Scene scene = new Scene(root, 900, 600);
        primaryStage.setTitle("Student Expense Tracker");
        primaryStage.setScene(scene);
        primaryStage.show();
    }

    public static void main(String[] args) {
        launch(args);
    }
}
