package com.expensetracker.ui;

import javafx.geometry.Insets;
import javafx.geometry.Pos;
import javafx.scene.Node;
import javafx.scene.control.Button;
import javafx.scene.control.Label;
import javafx.scene.layout.BorderPane;
import javafx.scene.layout.HBox;
import javafx.scene.layout.Priority;
import javafx.scene.layout.Region;

import java.util.EnumMap;
import java.util.Map;

/** Keeps each screen alive while providing ordinary buttons to move between them. */
public class NavigationView extends BorderPane {
    private enum Screen {
        HOME("Home"), EXPENSES("Expenses"), CATEGORIES("Categories"), SUMMARY("Monthly summary");

        private final String label;

        Screen(String label) {
            this.label = label;
        }
    }

    private final Map<Screen, Node> screens = new EnumMap<>(Screen.class);
    private final Map<Screen, Button> buttons = new EnumMap<>(Screen.class);
    private final Label current = new Label();
    private final Runnable refreshExpenses;
    private final Runnable refreshSummary;

    public NavigationView(ExpenseView expenses, CategoryView categories, MonthlySummaryView summary,
                          Runnable refreshExpenses, Runnable refreshSummary, Runnable exit) {
        this.refreshExpenses = refreshExpenses;
        this.refreshSummary = refreshSummary;
        setId("application-navigation");
        screens.put(Screen.EXPENSES, expenses);
        screens.put(Screen.CATEGORIES, categories);
        screens.put(Screen.SUMMARY, summary);
        screens.put(Screen.HOME, new HomeView(() -> show(Screen.EXPENSES),
                () -> show(Screen.CATEGORIES), () -> show(Screen.SUMMARY), exit));

        HBox navigation = new HBox(8);
        navigation.setId("navigation-bar");
        navigation.setAlignment(Pos.CENTER_LEFT);
        navigation.setPadding(new Insets(10, 24, 10, 24));
        navigation.setStyle("-fx-background-color: white; -fx-border-color: transparent transparent #dce3ed transparent; "
                + "-fx-font-size: 14px;");
        for (Screen screen : Screen.values()) {
            Button button = new Button(screen.label);
            button.setId("nav-" + screen.name().toLowerCase(java.util.Locale.ROOT));
            button.setMinWidth(Region.USE_PREF_SIZE);
            button.setOnAction(event -> show(screen));
            buttons.put(screen, button);
            navigation.getChildren().add(button);
        }
        Region spacer = new Region();
        HBox.setHgrow(spacer, Priority.ALWAYS);
        current.setId("navigation-current");
        current.setMinWidth(Region.USE_PREF_SIZE);
        current.setStyle("-fx-font-weight: bold; -fx-text-fill: #526176;");
        navigation.getChildren().addAll(spacer, current);
        setTop(navigation);
        show(Screen.HOME);
    }

    private void show(Screen screen) {
        if (screen == Screen.EXPENSES) {
            refreshExpenses.run();
        } else if (screen == Screen.SUMMARY) {
            refreshSummary.run();
        }
        setCenter(screens.get(screen));
        current.setText(screen.label);
        buttons.forEach((name, button) -> button.setDisable(name == screen));
        // Leave the retained forms and selected month untouched when navigating.
        requestFocus();
    }
}
