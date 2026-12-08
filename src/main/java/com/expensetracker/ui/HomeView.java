package com.expensetracker.ui;

import javafx.geometry.Insets;
import javafx.geometry.Pos;
import javafx.scene.control.Button;
import javafx.scene.control.Label;
import javafx.scene.layout.BorderPane;
import javafx.scene.layout.HBox;
import javafx.scene.layout.Priority;
import javafx.scene.layout.Region;
import javafx.scene.layout.VBox;

/** The opening screen, with a clear entry point for each task. */
public class HomeView extends BorderPane {
    public HomeView(Runnable openExpenses, Runnable openCategories,
                    Runnable openSummary, Runnable exit) {
        setId("home-screen");
        setPadding(new Insets(36));
        setStyle("-fx-background-color: #f5f7fb; -fx-font-size: 14px;");

        Label heading = new Label("Student Expense Tracker");
        heading.setStyle("-fx-font-size: 30px; -fx-font-weight: bold; -fx-text-fill: #17263b;");
        heading.setWrapText(true);
        Label subtitle = new Label("Keep track of everyday expenses and see where your money goes.");
        subtitle.setWrapText(true);
        subtitle.setStyle("-fx-text-fill: #526176; -fx-font-size: 16px;");
        VBox intro = new VBox(10, heading, subtitle);
        intro.setPadding(new Insets(10, 0, 32, 0));
        setTop(intro);

        VBox expenses = card("Expenses", "Record a purchase, edit saved expenses, or filter your spending by category.",
                "Open expenses", "home-expenses", openExpenses);
        VBox categories = card("Categories", "Organize your spending and choose optional monthly limits for each category.",
                "Open categories", "home-categories", openCategories);
        VBox summary = card("Monthly summary", "Review a month's total, compare spending with limits, and see every expense.",
                "Open monthly summary", "home-summary", openSummary);
        HBox choices = new HBox(18, expenses, categories, summary);
        choices.setAlignment(Pos.TOP_CENTER);
        choices.setFillHeight(false);
        setCenter(choices);

        Label help = new Label("New here? Create your categories first, then add your expenses.");
        help.setWrapText(true);
        help.setStyle("-fx-text-fill: #526176;");
        HBox.setHgrow(help, Priority.ALWAYS);
        help.setMaxWidth(Double.MAX_VALUE);
        Button close = new Button("Exit application");
        close.setId("home-exit");
        close.setMinWidth(Region.USE_PREF_SIZE);
        close.setOnAction(event -> exit.run());
        HBox footer = new HBox(20, help, close);
        footer.setAlignment(Pos.CENTER_LEFT);
        footer.setPadding(new Insets(28, 0, 0, 0));
        setBottom(footer);
    }

    private VBox card(String title, String description, String action, String id, Runnable open) {
        Label heading = new Label(title);
        heading.setWrapText(true);
        heading.setStyle("-fx-font-size: 21px; -fx-font-weight: bold; -fx-text-fill: #17263b;");
        Label details = new Label(description);
        details.setWrapText(true);
        details.setStyle("-fx-text-fill: #526176;");
        details.setMinHeight(Region.USE_PREF_SIZE);
        Region spacer = new Region();
        VBox.setVgrow(spacer, Priority.ALWAYS);
        Button button = new Button(action);
        button.setId(id);
        button.setMaxWidth(Double.MAX_VALUE);
        button.setMinHeight(38);
        button.setOnAction(event -> open.run());

        VBox card = new VBox(16, heading, details, spacer, button);
        card.setPadding(new Insets(24));
        card.setPrefWidth(300);
        card.setMinWidth(0);
        card.setMinHeight(260);
        card.setPrefHeight(260);
        card.setStyle("-fx-background-color: white; -fx-background-radius: 10; "
                + "-fx-border-color: #dce3ed; -fx-border-radius: 10;");
        HBox.setHgrow(card, Priority.ALWAYS);
        return card;
    }
}
