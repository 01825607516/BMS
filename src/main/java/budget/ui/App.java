package budget.ui;

import budget.dao.*;
import budget.model.Models.User;
import javafx.application.Application;
import javafx.scene.Node;
import javafx.scene.Scene;
import javafx.scene.control.*;
import javafx.scene.layout.*;
import javafx.stage.Stage;

import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.function.Supplier;

import static budget.ui.Ui.*;

public class App extends Application {
    private final UserDao users = new UserDao();
    private Scene scene;
    private User user;
    private PlanDao plan;
    private final Map<String, Supplier<Node>> pages = new LinkedHashMap<>();
    private String current;

    @Override
    public void start(Stage stage) {
        scene = new Scene(new Region(), 1000, 620);
        scene.getStylesheets().add(getClass().getResource("/style.css").toExternalForm());
        stage.setTitle("Personal Budget Manager");
        stage.setScene(scene);
        showLogin();
        stage.setMaximized(true);
        stage.show();
    }

    private void showLogin() {
        TextField name = field("Name"), email = field("Email");
        PasswordField pass = password("Password (8+ characters)");
        Button login = button("Log in", () -> open(users.login(email.getText(), pass.getText())));
        login.setDefaultButton(true);
        Button register = button("Register", () -> open(users.register(name.getText(), email.getText(), pass.getText())));
        VBox box = card("Personal Budget Manager", label("Plan Smart. Spend Wisely. Save More.", "muted"),
                label("Name is needed only for registration.", "muted"), name, email, pass, row(login, register));
        box.setMaxSize(380, VBox.USE_PREF_SIZE);
        scene.setRoot(new StackPane(box));
    }

    private void open(User u) {
        user = u;
        plan = new PlanDao(u.id());
        Screens screens = new Screens(new MoneyDao(u.id()), plan, () -> show(current), this::show);
        pages.clear();
        pages.put("Dashboard", screens::dashboard);
        pages.put("Wallets", screens::wallets);
        pages.put("Transactions", screens::transactions);
        pages.put("Budget", screens::budget);
        pages.put("Savings Goals", screens::goals);
        pages.put("Recurring", screens::recurring);
        pages.put("Categories", screens::categories);
        pages.put("Analytics", screens::analytics);
        pages.put("Profile", this::profile);
        show("Dashboard");
        List<String> due = plan.alerts().stream().filter(a -> a.startsWith("Bill due")).toList();
        if (!due.isEmpty()) javafx.application.Platform.runLater(() -> info(String.join("\n", due)));
    }

    private void show(String page) {
        guard(() -> {
            current = page;
            VBox side = new VBox(6, label("Budget Manager", "brand"));
            side.getStyleClass().add("sidebar");
            for (String name : pages.keySet()) {
                String icon = switch (name) {
                    case "Dashboard" -> "⌂";
                    case "Wallets" -> "▣";
                    case "Transactions" -> "⇄";
                    case "Budget" -> "◔";
                    case "Savings Goals" -> "★";
                    case "Recurring" -> "↻";
                    case "Categories" -> "☰";
                    case "Analytics" -> "▥";
                    default -> "☺";
                };
                Button b = button(icon + "   " + name, () -> show(name));
                b.setMaxWidth(Double.MAX_VALUE);
                if (name.equals(page)) b.getStyleClass().add("current");
                side.getChildren().add(b);
            }
            side.getChildren().add(button("Log out", this::showLogin));

            List<String> alerts = plan.alerts();
            MenuButton bell = new MenuButton("🔔 " + alerts.size());
            if (alerts.isEmpty()) bell.getItems().add(new MenuItem("No alerts"));
            alerts.forEach(a -> bell.getItems().add(new MenuItem(a)));
            Region gap = new Region();
            HBox.setHgrow(gap, Priority.ALWAYS);
            HBox top = new HBox(10, label(page, "page-title"), gap, label(user.name(), "muted"), bell);
            top.getStyleClass().add("topbar");

            Node content = pages.get(page).get();
            content.getStyleClass().add("content");
            ScrollPane scroll = new ScrollPane(content);
            scroll.setFitToWidth(true);

            BorderPane root = new BorderPane(scroll);
            root.setLeft(side);
            root.setTop(top);
            scene.setRoot(root);
        });
    }

    private Node profile() {
        TextField name = new TextField(user.name()), email = new TextField(user.email());
        PasswordField old = password("Current password"), next = password("New password");
        PasswordField confirmPass = password("Password to confirm deletion");
        return new VBox(14,
                card("Profile", row(name, email, button("Update", () -> {
                    user = users.update(user, name.getText(), email.getText());
                    show(current);
                }))),
                card("Change password", row(old, next, button("Change", () -> {
                    users.changePassword(user, old.getText(), next.getText());
                    old.clear();
                    next.clear();
                    info("Password changed.");
                }))),
                card("Delete account", row(confirmPass, button("Delete my account", () -> {
                    if (confirm("Delete your account and all its data? This cannot be undone.")) {
                        users.delete(user, confirmPass.getText());
                        showLogin();
                    }
                }))));
    }
}
