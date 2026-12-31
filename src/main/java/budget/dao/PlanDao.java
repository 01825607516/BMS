package budget.dao;

import budget.db.Db;
import budget.model.Models.*;
import budget.util.Rules;

import java.math.BigDecimal;
import java.sql.Date;
import java.time.LocalDate;
import java.util.*;

/** Categories, budgets, savings goals, recurring expenses and report totals. */
public class PlanDao {
    public static final List<String> GROUPS = List.of("Needs", "Wants", "Savings");

    private final int userId;
    private final MoneyDao money;

    public PlanDao(int userId) {
        this.userId = userId;
        this.money = new MoneyDao(userId);
    }

    public List<Category> categories() {
        return Db.query(r -> new Category(r.getInt("category_id"), (Integer) r.getObject("user_id", Integer.class),
                r.getString("name"), r.getString("type"), r.getString("budget_group"), r.getString("icon")),
                "SELECT * FROM categories WHERE user_id IS NULL OR user_id=? ORDER BY type, budget_group, name", userId);
    }

    public void addCategory(String name, String type, String group, String icon) {
        if (type.equals("expense") && group == null) throw new IllegalArgumentException("Pick a budget group.");
        Db.update("INSERT INTO categories(user_id,name,type,budget_group,icon) VALUES(?,?,?,?,?)",
                userId, Rules.required(name, "Category name"), type, type.equals("expense") ? group : null, icon);
    }

    public void deleteCategory(int id) {
        Db.update("DELETE FROM categories WHERE category_id=? AND user_id=?", id, userId);
    }

    public List<Budget> budgets() {
        return Db.query(r -> new Budget(r.getInt("budget_id"), r.getString("timeframe"),
                r.getDate("start_date").toLocalDate(), r.getDate("end_date").toLocalDate(), r.getBigDecimal("income"),
                r.getInt("needs_pct"), r.getInt("wants_pct"), r.getInt("savings_pct"), r.getString("status")),
                "SELECT * FROM budgets WHERE user_id=? ORDER BY budget_id DESC", userId);
    }

    public Budget activeBudget() {
        return budgets().stream().filter(b -> b.status().equals("active")).findFirst().orElse(null);
    }

    public void saveBudget(String timeframe, LocalDate start, LocalDate end, BigDecimal income,
                           int needs, int wants, int savings) {
        if (start == null || end == null || end.isBefore(start)) throw new IllegalArgumentException("Check the dates.");
        if (income.signum() <= 0) throw new IllegalArgumentException("Income must be more than zero.");
        if (needs < 0 || wants < 0 || savings < 0 || needs + wants + savings != 100)
            throw new IllegalArgumentException("The three percentages must total 100.");
        Db.tx(c -> {
            Db.update(c, "UPDATE budgets SET status='archived' WHERE user_id=?", userId);
            int id = Db.insert(c, "INSERT INTO budgets(user_id,timeframe,start_date,end_date,income,needs_pct,wants_pct,"
                    + "savings_pct) VALUES(?,?,?,?,?,?,?,?)", userId, timeframe, start, end, income, needs, wants, savings);
            Db.update(c, "UPDATE transactions SET budget_id=? WHERE user_id=? AND date BETWEEN ? AND ?",
                    id, userId, start, end);
            return id;
        });
    }

    /** Expense total per budget group between two dates. */
    public Map<String, BigDecimal> spentByGroup(LocalDate from, LocalDate to) {
        Map<String, BigDecimal> out = new LinkedHashMap<>();
        GROUPS.forEach(g -> out.put(g, BigDecimal.ZERO));
        Db.query(r -> out.put(r.getString(1), r.getBigDecimal(2)),
                "SELECT c.budget_group, SUM(t.amount) FROM transactions t JOIN categories c ON c.category_id=t.category_id "
                        + "WHERE t.user_id=? AND t.type='expense' AND t.date BETWEEN ? AND ? GROUP BY c.budget_group",
                userId, from, to);
        return out;
    }

    public List<String> alerts() {
        List<String> out = new ArrayList<>();
        Budget b = activeBudget();
        if (b != null) {
            var spent = spentByGroup(b.start(), b.end());
            for (String g : GROUPS) {
                BigDecimal limit = Rules.allocation(b.income(), b.percent(g));
                String status = Rules.status(Rules.usage(spent.get(g), limit));
                if (!status.equals("Safe")) out.add(g + " " + status + ": ৳" + spent.get(g) + " of ৳" + limit);
            }
        }
        for (Recurring x : recurring())
            if (!x.due().isAfter(LocalDate.now())) out.add("Bill due: " + x.title() + " ৳" + x.amount() + " (" + x.due() + ")");
        return out;
    }

    /** Returns {income, expense, savings}. Opening balances are not counted as income. */
    public BigDecimal[] totals(LocalDate from, LocalDate to) {
        return Db.query(r -> new BigDecimal[]{r.getBigDecimal(1), r.getBigDecimal(2), r.getBigDecimal(3)},
                "SELECT COALESCE(SUM(IF(t.type='income' AND NOT t.is_opening,t.amount,0)),0),"
                        + "COALESCE(SUM(IF(t.type='expense' AND COALESCE(c.budget_group,'')<>'Savings',t.amount,0)),0),"
                        + "COALESCE(SUM(IF(t.type='expense' AND c.budget_group='Savings',t.amount,0)),0) "
                        + "FROM transactions t LEFT JOIN categories c ON c.category_id=t.category_id "
                        + "WHERE t.user_id=? AND t.date BETWEEN ? AND ?", userId, from, to).get(0);
    }

    public Map<String, BigDecimal> byCategory(LocalDate from, LocalDate to) {
        return pairs("SELECT COALESCE(c.name,'Other') k, SUM(t.amount) FROM transactions t LEFT JOIN categories c "
                + "ON c.category_id=t.category_id WHERE t.user_id=? AND t.type='expense' AND t.date BETWEEN ? AND ? "
                + "GROUP BY k ORDER BY 2 DESC", from, to);
    }

    public Map<String, BigDecimal> byDay(LocalDate from, LocalDate to) {
        return pairs("SELECT DAYOFMONTH(date) k, SUM(amount) FROM transactions WHERE user_id=? AND type='expense' "
                + "AND date BETWEEN ? AND ? GROUP BY k ORDER BY k", from, to);
    }

    private Map<String, BigDecimal> pairs(String sql, LocalDate from, LocalDate to) {
        Map<String, BigDecimal> out = new LinkedHashMap<>();
        Db.query(r -> out.put(r.getString(1), r.getBigDecimal(2)), sql, userId, from, to);
        return out;
    }

    public List<Goal> goals() {
        return Db.query(r -> {
            Date d = r.getDate("deadline");
            return new Goal(r.getInt("goal_id"), r.getString("name"), r.getBigDecimal("target_amount"),
                    r.getBigDecimal("current_amount"), d == null ? null : d.toLocalDate(), r.getString("status"));
        }, "SELECT * FROM savings_goals WHERE user_id=? ORDER BY status, goal_id", userId);
    }

    public void addGoal(String name, BigDecimal target, LocalDate deadline) {
        if (target.signum() <= 0) throw new IllegalArgumentException("Target must be more than zero.");
        if (deadline != null && deadline.isBefore(LocalDate.now())) throw new IllegalArgumentException("Deadline is in the past.");
        Db.update("INSERT INTO savings_goals(user_id,name,target_amount,deadline) VALUES(?,?,?,?)",
                userId, Rules.required(name, "Goal name"), target, deadline);
    }

    public void contribute(int goalId, int walletId, BigDecimal amount) {
        Db.tx(c -> {
            var goal = Db.query(c, r -> r.getString(1),
                    "SELECT name FROM savings_goals WHERE goal_id=? AND user_id=? AND status='active' FOR UPDATE", goalId, userId);
            if (goal.isEmpty()) throw new IllegalArgumentException("This goal is already completed.");
            var category = Db.query(c, r -> r.getInt(1),
                    "SELECT category_id FROM categories WHERE user_id IS NULL AND name='Savings Transfer'");
            int txn = money.record(c, walletId, category.isEmpty() ? null : category.get(0), "expense", amount,
                    LocalDate.now(), "Savings goal: " + goal.get(0), false);
            Db.update(c, "INSERT INTO goal_contributions(goal_id,wallet_id,transaction_id,amount,date) VALUES(?,?,?,?,?)",
                    goalId, walletId, txn, amount, LocalDate.now());
            Db.update(c, "UPDATE savings_goals SET status=IF(current_amount+?>=target_amount,'completed','active'), "
                    + "current_amount=current_amount+? WHERE goal_id=?", amount, amount, goalId);
            return null;
        });
    }

    public List<Recurring> recurring() {
        return Db.query(r -> new Recurring(r.getInt("recurring_id"), r.getInt("wallet_id"),
                r.getObject("category_id", Integer.class), r.getString("title"), r.getBigDecimal("amount"),
                r.getString("frequency"), r.getDate("next_due_date").toLocalDate(), r.getString("wallet")),
                "SELECT x.*, w.name wallet FROM recurring_expenses x JOIN wallets w ON w.wallet_id=x.wallet_id "
                        + "WHERE x.user_id=? ORDER BY next_due_date", userId);
    }

    public void addRecurring(String title, BigDecimal amount, int categoryId, int walletId, String frequency, LocalDate due) {
        if (amount.signum() <= 0 || due == null) throw new IllegalArgumentException("Enter an amount and due date.");
        Db.update("INSERT INTO recurring_expenses(user_id,wallet_id,category_id,title,amount,frequency,next_due_date) "
                        + "SELECT user_id,wallet_id,?,?,?,?,? FROM wallets WHERE wallet_id=? AND user_id=?",
                categoryId, Rules.required(title, "Title"), amount, frequency, due, walletId, userId);
    }

    /** Records a due bill as a normal expense and moves the due date forward. */
    public void pay(Recurring x) {
        Db.tx(c -> {
            int moved = Db.update(c, "UPDATE recurring_expenses SET next_due_date=? WHERE recurring_id=? AND user_id=? "
                    + "AND next_due_date=?", Rules.nextDue(x.due(), x.frequency()), x.id(), userId, x.due());
            if (moved == 0) throw new IllegalArgumentException("This bill was already recorded.");
            return money.record(c, x.walletId(), x.categoryId(), "expense", x.amount(), LocalDate.now(), x.title(), false);
        });
    }

    public void deleteRecurring(int id) {
        Db.update("DELETE FROM recurring_expenses WHERE recurring_id=? AND user_id=?", id, userId);
    }
}
