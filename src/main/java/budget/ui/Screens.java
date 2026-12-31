package budget.ui;

import budget.dao.MoneyDao;
import budget.dao.PlanDao;
import budget.model.Models.*;
import budget.util.Rules;
import javafx.collections.FXCollections;
import javafx.scene.Node;
import javafx.scene.chart.*;
import javafx.scene.control.*;
import javafx.scene.layout.*;

import java.math.BigDecimal;
import java.time.DayOfWeek;
import java.time.LocalDate;
import java.time.YearMonth;
import java.time.temporal.ChronoUnit;
import java.time.temporal.TemporalAdjusters;
import java.util.*;

import static budget.ui.Ui.*;

/** One method per screen. After a change, refresh rebuilds the current screen. */
class Screens {
    private final MoneyDao money;
    private final PlanDao plan;
    private final Runnable refresh;
    private final java.util.function.Consumer<String> go;

    private YearMonth month = YearMonth.now();
    private int flowMonths = 6;
    private boolean weekly = false;
    private int page = 0;
    private Integer walletFilter, categoryFilter;
    private LocalDate fromFilter, toFilter;

    Screens(MoneyDao money, PlanDao plan, Runnable refresh, java.util.function.Consumer<String> go) {
        this.go = go;
        this.money = money;
        this.plan = plan;
        this.refresh = refresh;
    }

    private void act(Runnable change) {
        change.run();
        refresh.run();
    }

    private ComboBox<YearMonth> monthPicker() {
        List<YearMonth> months = new ArrayList<>();
        for (int i = 0; i < 24; i++) months.add(YearMonth.now().minusMonths(i));
        ComboBox<YearMonth> c = combo("Month", months);
        c.setValue(month);
        c.setConverter(new javafx.util.StringConverter<>() {
            public String toString(YearMonth m) {
                return m == null ? "" : m.format(java.time.format.DateTimeFormatter.ofPattern("MMMM yyyy", Locale.US));
            }
            public YearMonth fromString(String text) { return month; }
        });
        c.setOnAction(e -> act(() -> month = c.getValue()));
        return c;
    }

    private static HBox stats(String[] names, BigDecimal... values) {
        HBox box = new HBox(12);
        for (int i = 0; i < names.length; i++) {
            VBox card = card(null, label(names[i], "muted"), label(taka(values[i]), "big"));
            card.getStyleClass().add("stat-" + i);
            HBox.setHgrow(card, Priority.ALWAYS);
            card.setMaxWidth(Double.MAX_VALUE);
            box.getChildren().add(card);
        }
        return box;
    }

    private VBox health() {
        Budget b = plan.activeBudget();
        if (b == null) return card("Budget health", label("No budget yet. Set one to track your spending.", "muted"),
                button("Set a budget", () -> go.accept("Budget")));
        var spent = plan.spentByGroup(b.start(), b.end());
        VBox box = card("Budget health  (" + b.start() + " to " + b.end() + ")");
        for (String g : PlanDao.GROUPS) {
            BigDecimal limit = Rules.allocation(b.income(), b.percent(g));
            double use = Rules.usage(spent.get(g), limit);
            ProgressBar bar = new ProgressBar(Math.min(use, 1));
            bar.setMaxWidth(Double.MAX_VALUE);
            bar.getStyleClass().add(Rules.status(use).toLowerCase());
            box.getChildren().addAll(label(g + ": " + taka(spent.get(g)) + " spent of " + taka(limit) + " (" + Rules.status(use) + ")", null), bar);
        }
        return box;
    }

    Node dashboard() {
        List<Wallet> wallets = money.wallets();
        BigDecimal total = wallets.stream().map(Wallet::balance).reduce(BigDecimal.ZERO, BigDecimal::add);
        BigDecimal[] t = plan.totals(month.atDay(1), month.atEndOfMonth());

        FlowPane walletCards = row();
        wallets.forEach(w -> walletCards.getChildren().add(
                card(w.name(), label(w.type(), "muted"), label(taka(w.balance()), "big"))));

        ComboBox<Integer> span = combo("Months", List.of(2, 3, 6, 12));
        span.setValue(flowMonths);
        span.setOnAction(e -> act(() -> flowMonths = span.getValue()));

        VBox goals = card("Active savings goals");
        plan.goals().stream().filter(g -> g.status().equals("active")).forEach(g -> goals.getChildren().addAll(
                label(g.name() + ": " + taka(g.current()) + " of " + taka(g.target()), null), progress(g)));

        DatePicker from = new DatePicker(month.atDay(1)), to = new DatePicker(LocalDate.now());
        Label result = label("", null);
        Button show = button("Show totals", () -> {
            if (from.getValue() == null || to.getValue() == null) throw new IllegalArgumentException("Pick both dates.");
            BigDecimal[] r = plan.totals(from.getValue(), to.getValue());
            result.setText("Income " + taka(r[0]) + "   Expense " + taka(r[1]) + "   Savings " + taka(r[2]));
        });

        if (goals.getChildren().size() == 1)
            goals.getChildren().addAll(label("No active goals.", "muted"),
                    button("Create a goal", () -> go.accept("Savings Goals")));

        Button add = button("+ Add income or expense", () -> go.accept("Transactions"));
        add.getStyleClass().add("primary");
        Region gap = new Region();
        HBox.setHgrow(gap, Priority.ALWAYS);
        HBox bar = new HBox(10, monthPicker(), gap, add, button("Manage wallets", () -> go.accept("Wallets")));
        if (wallets.isEmpty())
            walletCards.getChildren().add(card("Start here", label("Create your first wallet.", "muted"),
                    button("Create wallet", () -> go.accept("Wallets"))));

        VBox budget = health();
        HBox middle = new HBox(14, budget, goals);
        HBox.setHgrow(budget, Priority.ALWAYS);
        HBox.setHgrow(goals, Priority.ALWAYS);
        budget.setPrefWidth(600);
        goals.setPrefWidth(400);

        return new VBox(14, bar,
                stats(new String[]{"Total balance", "Income", "Expense", "Savings"}, total, t[0], t[1], t[2]),
                walletCards, middle,
                card("Cash flow (months)", span, Charts.trend(plan, month, flowMonths, "")),
                card("Quick transfer", transferForm(wallets)),
                card("Totals for any date range", row(from, to, show), result));
    }

    private Node transferForm(List<Wallet> wallets) {
        ComboBox<Wallet> from = combo("From wallet", wallets), to = combo("To wallet", wallets);
        TextField amount = field("Amount"), fee = field("Fee (optional)"), note = field("Note");
        return row(from, to, amount, fee, note, button("Transfer", () -> act(() -> money.transfer(
                chosen(from).id(), chosen(to).id(), Rules.positive(amount.getText()),
                fee.getText().isBlank() ? BigDecimal.ZERO : Rules.money(fee.getText()), note.getText()))));
    }

    Node wallets() {
        List<Wallet> wallets = money.wallets();
        TableView<Wallet> table = table(wallets);
        table.setPrefHeight(200);
        column(table, "Name", Wallet::name);
        column(table, "Type", Wallet::type);
        column(table, "Balance (৳)", Wallet::balance);

        TableView<Txn> history = table(List.<Txn>of());
        column(history, "Date", Txn::date);
        column(history, "Type", Txn::type);
        column(history, "Category", Txn::category);
        column(history, "Amount (৳)", Txn::amount);
        column(history, "Note", Txn::note);
        table.getSelectionModel().selectedItemProperty().addListener((o, a, w) -> {
            if (w != null) guard(() -> history.getItems().setAll(money.history(w.id())));
        });

        TextField name = field("Wallet name"), opening = field("Opening balance");
        ComboBox<String> type = combo("Type", List.of("Cash", "Bank", "Mobile Banking"));
        Button add = button("Create wallet", () -> act(() -> money.addWallet(name.getText(), chosen(type),
                opening.getText().isBlank() ? BigDecimal.ZERO : Rules.money(opening.getText()))));
        Button topUp = button("Add money", () -> {
            Wallet w = selected(table);
            ask("Amount to add to " + w.name(), "").ifPresent(v -> guard(() -> act(() -> money.addTransaction(
                    w.id(), null, "income", Rules.positive(v), LocalDate.now(), "Money added"))));
        });
        Button rename = button("Rename", () -> {
            Wallet w = selected(table);
            ask("New name", w.name()).ifPresent(v -> guard(() -> act(() -> money.renameWallet(w.id(), v))));
        });
        Button delete = button("Delete", () -> {
            Wallet w = selected(table);
            if (confirm("Delete " + w.name() + " with its transactions and recurring bills?"))
                act(() -> money.deleteWallet(w.id()));
        });
        return new VBox(14, card("New wallet", row(name, type, opening, add)),
                card("Wallets", table, row(topUp, rename, delete)),
                card("Transfer between wallets", transferForm(wallets)),
                card("History of the selected wallet", history));
    }

    Node transactions() {
        List<Wallet> wallets = money.wallets();
        List<Category> categories = plan.categories();

        ComboBox<String> type = combo("Type", List.of("expense", "income"));
        type.setValue("expense");
        ComboBox<Wallet> wallet = combo("Wallet", wallets);
        ComboBox<Category> category = combo("Category", List.<Category>of());
        Runnable load = () -> category.getItems().setAll(
                categories.stream().filter(c -> c.type().equals(type.getValue())).toList());
        load.run();
        type.setOnAction(e -> load.run());
        TextField amount = field("Amount"), note = field("Note (optional)");
        DatePicker date = new DatePicker(LocalDate.now());
        Button save = button("Save", () -> act(() -> {
            money.addTransaction(chosen(wallet).id(), chosen(category).id(), type.getValue(),
                    Rules.positive(amount.getText()), date.getValue(), note.getText());
            page = 0;
        }));

        ComboBox<Wallet> fw = combo("All wallets", wallets);
        ComboBox<Category> fc = combo("All categories", categories);
        wallets.stream().filter(w -> Objects.equals(w.id(), walletFilter)).findFirst().ifPresent(fw::setValue);
        categories.stream().filter(c -> Objects.equals(c.id(), categoryFilter)).findFirst().ifPresent(fc::setValue);
        DatePicker from = new DatePicker(fromFilter), to = new DatePicker(toFilter);
        Button filter = button("Filter", () -> act(() -> {
            walletFilter = fw.getValue() == null ? null : fw.getValue().id();
            categoryFilter = fc.getValue() == null ? null : fc.getValue().id();
            fromFilter = from.getValue();
            toFilter = to.getValue();
            page = 0;
        }));
        Button clear = button("Clear", () -> act(() -> {
            walletFilter = categoryFilter = null;
            fromFilter = toFilter = null;
            page = 0;
        }));

        final int size = 15;
        List<Txn> rows = money.transactions(walletFilter, categoryFilter, fromFilter, toFilter, page, size);
        TableView<Txn> table = table(rows);
        column(table, "Date", Txn::date);
        column(table, "Type", Txn::type);
        column(table, "Wallet", Txn::wallet);
        column(table, "Category", Txn::category);
        column(table, "Amount (৳)", Txn::amount);
        column(table, "Note", Txn::note);

        Button prev = button("Previous", () -> act(() -> page--));
        prev.setDisable(page == 0);
        Button next = button("Next", () -> act(() -> page++));
        next.setDisable(rows.size() < size);
        Button delete = button("Delete selected", () -> {
            Txn x = selected(table);
            if (confirm("Delete this transaction?")) act(() -> money.deleteTransaction(x.id()));
        });
        return new VBox(14, card("New transaction", row(type, wallet, category, amount, date, note, save)),
                card("Filter", row(fw, fc, from, to, filter, clear)),
                card("Transactions", table, row(prev, label("Page " + (page + 1), null), next, delete)));
    }

    Node budget() {
        ComboBox<String> time = combo("Timeframe", List.of("weekly", "monthly", "yearly", "custom"));
        DatePicker start = new DatePicker(), end = new DatePicker();
        Runnable dates = () -> {
            LocalDate s = start.getValue();
            end.setDisable(!"custom".equals(time.getValue()));
            if (s == null || "custom".equals(time.getValue())) return;
            end.setValue(switch (time.getValue()) {
                case "weekly" -> s.plusWeeks(1).minusDays(1);
                case "yearly" -> s.plusYears(1).minusDays(1);
                default -> s.plusMonths(1).minusDays(1);
            });
        };
        time.setValue("monthly");
        start.setValue(LocalDate.now().withDayOfMonth(1));
        dates.run();
        time.setOnAction(e -> dates.run());
        start.setOnAction(e -> dates.run());
        TextField income = field("Income for the period");
        TextField needs = field("Needs %"), wants = field("Wants %"), savings = field("Savings %");
        needs.setText("50");
        wants.setText("30");
        savings.setText("20");
        Button save = button("Save and activate", () -> act(() -> {
            int n, w, s;
            try {
                n = Integer.parseInt(needs.getText().trim());
                w = Integer.parseInt(wants.getText().trim());
                s = Integer.parseInt(savings.getText().trim());
            } catch (NumberFormatException e) {
                throw new IllegalArgumentException("Percentages must be whole numbers.");
            }
            plan.saveBudget(time.getValue(), start.getValue(), end.getValue(), Rules.positive(income.getText()), n, w, s);
        }));

        TableView<Budget> history = table(plan.budgets());
        column(history, "Timeframe", Budget::timeframe);
        column(history, "Start", Budget::start);
        column(history, "End", Budget::end);
        column(history, "Income (৳)", Budget::income);
        column(history, "N / W / S", b -> b.needs() + " / " + b.wants() + " / " + b.savings());
        column(history, "Status", Budget::status);
        return new VBox(14, card("New 50/30/20 plan", row(time, start, end, income),
                row(label("Needs %", null), needs, label("Wants %", null), wants, label("Savings %", null), savings, save)),
                health(), card("Budget history", history));
    }

    private static ProgressBar progress(Goal g) {
        ProgressBar p = new ProgressBar(Math.min(1, g.current().doubleValue() / g.target().doubleValue()));
        p.setMaxWidth(Double.MAX_VALUE);
        return p;
    }

    Node goals() {
        List<Wallet> wallets = money.wallets();
        TextField name = field("Goal name"), target = field("Target amount");
        DatePicker deadline = new DatePicker();
        deadline.setPromptText("Deadline (optional)");
        Button add = button("Create goal", () -> act(() ->
                plan.addGoal(name.getText(), Rules.positive(target.getText()), deadline.getValue())));

        VBox active = card("Active goals"), done = card("Completed goals");
        for (Goal g : plan.goals()) {
            int percent = (int) (100 * g.current().doubleValue() / g.target().doubleValue());
            Label title = label(g.name() + ": ৳" + g.current() + " of ৳" + g.target() + " (" + percent + "%)"
                    + (g.deadline() == null ? "" : "  •  by " + g.deadline()), null);
            if (g.status().equals("completed")) {
                done.getChildren().add(title);
                continue;
            }
            ComboBox<Wallet> wallet = combo("From wallet", wallets);
            TextField amount = field("Amount");
            active.getChildren().addAll(title, progress(g), row(wallet, amount, button("Contribute", () ->
                    act(() -> plan.contribute(g.id(), chosen(wallet).id(), Rules.positive(amount.getText()))))));
        }
        return new VBox(14, card("New savings goal", row(name, target, deadline, add)), active, done);
    }

    Node recurring() {
        TextField title = field("Title (e.g. Rent)"), amount = field("Amount");
        ComboBox<Category> category = combo("Category",
                plan.categories().stream().filter(c -> c.type().equals("expense")).toList());
        ComboBox<Wallet> wallet = combo("Wallet", money.wallets());
        ComboBox<String> every = combo("Frequency", List.of("weekly", "monthly"));
        DatePicker due = new DatePicker(LocalDate.now());
        Button add = button("Add", () -> act(() -> plan.addRecurring(title.getText(), Rules.positive(amount.getText()),
                chosen(category).id(), chosen(wallet).id(), chosen(every), due.getValue())));

        TableView<Recurring> table = table(plan.recurring());
        column(table, "Title", Recurring::title);
        column(table, "Amount (৳)", Recurring::amount);
        column(table, "Wallet", Recurring::wallet);
        column(table, "Frequency", Recurring::frequency);
        column(table, "Next due", Recurring::due);
        column(table, "Status", x -> x.due().isAfter(LocalDate.now()) ? "Upcoming" : "DUE");
        Button pay = button("Record payment", () -> {
            Recurring x = selected(table);
            if (confirm("Record ৳" + x.amount() + " for " + x.title() + "?")) act(() -> plan.pay(x));
        });
        Button delete = button("Delete", () -> {
            Recurring x = selected(table);
            if (confirm("Delete " + x.title() + "?")) act(() -> plan.deleteRecurring(x.id()));
        });
        return new VBox(14, card("New recurring expense", row(title, amount, category, wallet, every, due, add)),
                card("Recurring expenses", table, row(pay, delete)));
    }

    Node categories() {
        TextField name = field("Category name"), icon = field("Icon (emoji)");
        ComboBox<String> type = combo("Type", List.of("expense", "income"));
        ComboBox<String> group = combo("Budget group", PlanDao.GROUPS);
        type.setValue("expense");
        type.setOnAction(e -> group.setDisable(type.getValue().equals("income")));
        Button add = button("Add category", () -> act(() ->
                plan.addCategory(name.getText(), type.getValue(), group.getValue(), icon.getText().trim())));
        TableView<Category> table = table(plan.categories());
        column(table, "Name", Category::toString);
        column(table, "Type", Category::type);
        column(table, "Group", Category::group);
        column(table, "Owner", c -> c.userId() == null ? "Default" : "Mine");
        Button delete = button("Delete", () -> {
            Category c = selected(table);
            if (c.userId() == null) throw new IllegalArgumentException("Default categories cannot be deleted.");
            if (confirm("Delete " + c.name() + "?")) act(() -> plan.deleteCategory(c.id()));
        });
        return new VBox(14, card("New category", row(name, type, group, icon, add)),
                card("Categories", table, row(delete)));
    }

    Node analytics() {
        LocalDate from = month.atDay(1), to = month.atEndOfMonth();
        BigDecimal[] t = plan.totals(from, to);
        Map<String, BigDecimal> summary = new LinkedHashMap<>();
        summary.put("Income", t[0]);
        summary.put("Expense", t[1]);
        summary.put("Savings", t[2]);

        PieChart pie = new PieChart(FXCollections.observableArrayList());
        plan.byCategory(from, to).forEach((k, v) -> pie.getData().add(new PieChart.Data(k, v.doubleValue())));
        pie.setTitle("Expenses by category");
        pie.setAnimated(false);

        ComboBox<String> mode = combo("Ratio", List.of("weekly", "monthly"));
        mode.setValue(weekly ? "weekly" : "monthly");
        mode.setOnAction(e -> act(() -> weekly = mode.getValue().equals("weekly")));

        return new VBox(14, row(monthPicker()),
                card(null, Charts.fill(new BarChart<>(new CategoryAxis(), new NumberAxis()),
                        "Income vs expense vs savings", Charts.series("৳", summary))),
                card(null, Charts.trend(plan, month, 12, "12-month trend")),
                card("Budget maintenance ratio (100% = spent exactly the planned amount)", mode, maintenance()),
                card(null, Charts.fill(new AreaChart<>(new CategoryAxis(), new NumberAxis()),
                        "Daily spending", Charts.series("Spent", plan.byDay(from, to)))),
                card(null, pie));
    }

    /** Spending against the active plan's Needs + Wants + Savings, spread evenly over its days. */
    private Node maintenance() {
        Budget b = plan.activeBudget();
        if (b == null) return label("Create a budget to see this chart.", "muted");
        double perDay = b.income().doubleValue() / (ChronoUnit.DAYS.between(b.start(), b.end()) + 1);
        Map<String, BigDecimal> ratio = new LinkedHashMap<>();
        for (int i = 5; i >= 0; i--) {
            LocalDate start = weekly
                    ? LocalDate.now().with(TemporalAdjusters.previousOrSame(DayOfWeek.SATURDAY)).minusWeeks(i)
                    : YearMonth.now().minusMonths(i).atDay(1);
            LocalDate end = weekly ? start.plusDays(6) : start.plusMonths(1).minusDays(1);
            double spent = plan.spentByGroup(start, end).values().stream().mapToDouble(BigDecimal::doubleValue).sum();
            double planned = perDay * (ChronoUnit.DAYS.between(start, end) + 1);
            ratio.put(start.toString(), BigDecimal.valueOf(Math.round(100 * spent / planned)));
        }
        return Charts.fill(new BarChart<>(new CategoryAxis(), new NumberAxis()), "", Charts.series("% of plan", ratio));
    }
}
