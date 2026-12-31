package budget.ui;

import javafx.beans.property.SimpleStringProperty;
import javafx.scene.Node;
import javafx.scene.control.*;
import javafx.scene.layout.*;

import java.util.Arrays;
import java.util.List;
import java.util.Optional;
import java.util.function.Function;

/** Shared building blocks for the screens. */
final class Ui {
    private Ui() {}

    static String taka(java.math.BigDecimal v) {
        return "৳" + String.format(java.util.Locale.US, "%,.2f", v);
    }

    static Label label(String text, String style) {
        Label l = new Label(text);
        if (style != null) l.getStyleClass().add(style);
        return l;
    }

    static Button button(String text, Runnable action) {
        Button b = new Button(text);
        b.setOnAction(e -> guard(action));
        return b;
    }

    /** Runs an action and shows any problem as a message instead of crashing. */
    static void guard(Runnable action) {
        try {
            action.run();
        } catch (IllegalArgumentException | IllegalStateException e) {
            new Alert(Alert.AlertType.ERROR, e.getMessage()).showAndWait();
        }
    }

    static void info(String message) {
        new Alert(Alert.AlertType.INFORMATION, message).showAndWait();
    }

    static boolean confirm(String message) {
        return new Alert(Alert.AlertType.CONFIRMATION, message, ButtonType.OK, ButtonType.CANCEL)
                .showAndWait().filter(b -> b == ButtonType.OK).isPresent();
    }

    static Optional<String> ask(String title, String initial) {
        TextInputDialog d = new TextInputDialog(initial);
        d.setHeaderText(title);
        return d.showAndWait();
    }

    static TextField field(String prompt) {
        TextField f = new TextField();
        f.setPromptText(prompt);
        return f;
    }

    static PasswordField password(String prompt) {
        PasswordField f = new PasswordField();
        f.setPromptText(prompt);
        return f;
    }

    static <T> ComboBox<T> combo(String prompt, List<T> items) {
        ComboBox<T> c = new ComboBox<>();
        c.getItems().setAll(items);
        c.setPromptText(prompt);
        return c;
    }

    static <T> T chosen(ComboBox<T> c) {
        if (c.getValue() == null) throw new IllegalArgumentException("Choose: " + c.getPromptText());
        return c.getValue();
    }

    static FlowPane row(Node... nodes) {
        FlowPane p = new FlowPane(10, 10, nodes);
        p.getStyleClass().add("row");
        return p;
    }

    static VBox card(String title, Node... nodes) {
        VBox box = new VBox(10);
        box.getStyleClass().add("card");
        if (title != null) box.getChildren().add(label(title, "card-title"));
        box.getChildren().addAll(Arrays.asList(nodes));
        return box;
    }

    static <T> TableView<T> table(List<T> items) {
        TableView<T> t = new TableView<>();
        t.setPlaceholder(new Label("Nothing here yet"));
        t.getItems().setAll(items);
        t.setColumnResizePolicy(TableView.CONSTRAINED_RESIZE_POLICY);
        t.setPrefHeight(360);
        return t;
    }

    static <T> void column(TableView<T> table, String title, Function<T, Object> value) {
        TableColumn<T, String> c = new TableColumn<>(title);
        c.setCellValueFactory(d -> {
            Object v = value.apply(d.getValue());
            return new SimpleStringProperty(v == null ? "" : v.toString());
        });
        table.getColumns().add(c);
    }

    static <T> T selected(TableView<T> table) {
        T item = table.getSelectionModel().getSelectedItem();
        if (item == null) throw new IllegalArgumentException("Select a row first.");
        return item;
    }
}
