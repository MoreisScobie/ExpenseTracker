module com.example.expensetracker {
    requires javafx.controls;
    requires javafx.fxml;
    requires java.sql; // <-- Add this line

    opens com.expensetracker to javafx.fxml;
    exports com.expensetracker;
    exports com.expensetracker.db;
    opens com.expensetracker.db to javafx.fxml;
    exports com.expensetracker.model;
    opens com.expensetracker.model to javafx.fxml;
}