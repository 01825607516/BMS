package budget.dao;

import budget.db.Db;
import budget.model.Models.*;
import budget.util.Rules;

import java.math.BigDecimal;
import java.sql.Connection;
import java.sql.SQLException;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.List;

/** Wallets, transactions and transfers: everything that changes a balance. */
public class MoneyDao {
    private final int userId;

    public MoneyDao(int userId) { this.userId = userId; }

    public List<Wallet> wallets() {
        return Db.query(r -> new Wallet(r.getInt("wallet_id"), r.getString("name"), r.getString("type"),
                r.getBigDecimal("balance")), "SELECT * FROM wallets WHERE user_id=? ORDER BY wallet_id", userId);
    }

    public void addWallet(String name, String type, BigDecimal opening) {
        String n = Rules.required(name, "Wallet name");
        Db.tx(c -> {
            int id = Db.insert(c, "INSERT INTO wallets(user_id,name,type) VALUES(?,?,?)", userId, n, type);
            if (opening.signum() > 0)
                record(c, id, null, "income", opening, LocalDate.now(), "Opening balance", true);
            return id;
        });
    }

    public void renameWallet(int id, String name) {
        Db.update("UPDATE wallets SET name=? WHERE wallet_id=? AND user_id=?",
                Rules.required(name, "Wallet name"), id, userId);
    }

    public void deleteWallet(int id) {
        Db.update("DELETE FROM wallets WHERE wallet_id=? AND user_id=?", id, userId);
    }

    public void addTransaction(int walletId, Integer categoryId, String type, BigDecimal amount,
                               LocalDate date, String note) {
        Db.tx(c -> record(c, walletId, categoryId, type, amount, date, note, false));
    }

    /** Saves one transaction and moves the wallet balance, inside the caller's database transaction. */
    int record(Connection c, int walletId, Integer categoryId, String type, BigDecimal amount,
               LocalDate date, String note, boolean opening) throws SQLException {
        if (amount.signum() <= 0) throw new IllegalArgumentException("Amount must be more than zero.");
        if (date == null) throw new IllegalArgumentException("Pick a date.");
        changeBalance(c, walletId, type.equals("income") ? amount : amount.negate());
        List<Integer> budget = Db.query(c, r -> r.getInt(1),
                "SELECT budget_id FROM budgets WHERE user_id=? AND status='active' AND ? BETWEEN start_date AND end_date",
                userId, date);
        return Db.insert(c, "INSERT INTO transactions(user_id,wallet_id,category_id,budget_id,type,amount,date,note,is_opening)"
                        + " VALUES(?,?,?,?,?,?,?,?,?)",
                userId, walletId, categoryId, budget.isEmpty() ? null : budget.get(0), type, amount, date, note, opening);
    }

    /** Refuses a change that would make the balance negative, or touch another user's wallet. */
    private void changeBalance(Connection c, int walletId, BigDecimal delta) throws SQLException {
        int changed = Db.update(c,
                "UPDATE wallets SET balance=balance+? WHERE wallet_id=? AND user_id=? AND balance+?>=0",
                delta, walletId, userId, delta);
        if (changed == 0) throw new IllegalArgumentException("Not enough balance in the wallet.");
    }

    public void deleteTransaction(int id) {
        Db.tx(c -> {
            var rows = Db.query(c, r -> new Object[]{r.getInt("wallet_id"), r.getString("type"), r.getBigDecimal("amount")},
                    "SELECT * FROM transactions WHERE transaction_id=? AND user_id=? FOR UPDATE", id, userId);
            if (rows.isEmpty()) return null;
            Object[] t = rows.get(0);
            BigDecimal amount = (BigDecimal) t[2];
            changeBalance(c, (Integer) t[0], t[1].equals("income") ? amount.negate() : amount);
            // If this was a goal contribution, take the money back out of the goal too.
            Db.update(c, "UPDATE savings_goals g JOIN goal_contributions gc ON gc.goal_id=g.goal_id "
                    + "SET g.status=IF(g.current_amount-gc.amount>=g.target_amount,'completed','active'), "
                    + "g.current_amount=g.current_amount-gc.amount WHERE gc.transaction_id=?", id);
            Db.update(c, "DELETE FROM goal_contributions WHERE transaction_id=?", id);
            Db.update(c, "DELETE FROM transactions WHERE transaction_id=?", id);
            return null;
        });
    }

    public List<Txn> transactions(Integer walletId, Integer categoryId, LocalDate from, LocalDate to, int page, int size) {
        StringBuilder sql = new StringBuilder("SELECT t.*, w.name wallet, c.name category FROM transactions t "
                + "JOIN wallets w ON w.wallet_id=t.wallet_id LEFT JOIN categories c ON c.category_id=t.category_id "
                + "WHERE t.user_id=?");
        List<Object> args = new ArrayList<>(List.of(userId));
        if (walletId != null) { sql.append(" AND t.wallet_id=?"); args.add(walletId); }
        if (categoryId != null) { sql.append(" AND t.category_id=?"); args.add(categoryId); }
        if (from != null) { sql.append(" AND t.date>=?"); args.add(from); }
        if (to != null) { sql.append(" AND t.date<=?"); args.add(to); }
        sql.append(" ORDER BY t.date DESC, t.transaction_id DESC LIMIT ? OFFSET ?");
        args.add(size);
        args.add(page * size);
        return Db.query(r -> new Txn(r.getInt("transaction_id"), r.getDate("date").toLocalDate(), r.getString("type"),
                r.getString("wallet"), r.getString("category"), r.getBigDecimal("amount"), r.getString("note")),
                sql.toString(), args.toArray());
    }

    public void transfer(int from, int to, BigDecimal amount, BigDecimal fee, String note) {
        if (from == to) throw new IllegalArgumentException("Choose two different wallets.");
        if (amount.signum() <= 0 || fee.signum() < 0) throw new IllegalArgumentException("Check the amount and fee.");
        Db.tx(c -> {
            changeBalance(c, from, amount.add(fee).negate());
            changeBalance(c, to, amount);
            return Db.insert(c, "INSERT INTO wallet_transfers(from_wallet_id,to_wallet_id,amount,fee,date,note) "
                    + "VALUES(?,?,?,?,?,?)", from, to, amount, fee, LocalDate.now(), note);
        });
    }

    /** Income, expenses and transfers of one wallet, newest first. */
    public List<Txn> history(int walletId) {
        String sql = "SELECT * FROM ("
                + "SELECT t.transaction_id id, t.date, t.type, c.name category, "
                + " IF(t.type='income',t.amount,-t.amount) amount, t.note FROM transactions t "
                + " LEFT JOIN categories c ON c.category_id=t.category_id WHERE t.wallet_id=? AND t.user_id=? "
                + "UNION ALL SELECT x.transfer_id, x.date, 'transfer', NULL, -(x.amount+x.fee), "
                + " CONCAT('To ', COALESCE(w.name,'deleted wallet'), ' (fee ', x.fee, ') ', COALESCE(x.note,'')) "
                + " FROM wallet_transfers x LEFT JOIN wallets w ON w.wallet_id=x.to_wallet_id "
                + " JOIN wallets me ON me.wallet_id=x.from_wallet_id WHERE me.wallet_id=? AND me.user_id=? "
                + "UNION ALL SELECT x.transfer_id, x.date, 'transfer', NULL, x.amount, "
                + " CONCAT('From ', COALESCE(w.name,'deleted wallet'), ' ', COALESCE(x.note,'')) "
                + " FROM wallet_transfers x LEFT JOIN wallets w ON w.wallet_id=x.from_wallet_id "
                + " JOIN wallets me ON me.wallet_id=x.to_wallet_id WHERE me.wallet_id=? AND me.user_id=?) h "
                + "ORDER BY date DESC, id DESC";
        return Db.query(r -> new Txn(r.getInt("id"), r.getDate("date").toLocalDate(), r.getString("type"), null,
                r.getString("category"), r.getBigDecimal("amount"), r.getString("note")),
                sql, walletId, userId, walletId, userId, walletId, userId);
    }
}
