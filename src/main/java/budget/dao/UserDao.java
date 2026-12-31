package budget.dao;

import budget.db.Db;
import budget.model.Models.User;
import budget.util.Passwords;
import budget.util.Rules;

public class UserDao {
    public User register(String name, String email, String password) {
        name = Rules.required(name, "Name");
        email = validEmail(email);
        check(password);
        if (!Db.query(r -> 1, "SELECT 1 FROM users WHERE email=?", email).isEmpty())
            throw new IllegalArgumentException("This email is already registered.");
        String n = name, e = email;
        int id = Db.tx(c -> Db.insert(c, "INSERT INTO users(name,email,password_hash) VALUES(?,?,?)",
                n, e, Passwords.hash(password)));
        return new User(id, n, e);
    }

    public User login(String email, String password) {
        var rows = Db.query(r -> Passwords.matches(password, r.getString("password_hash"))
                        ? new User(r.getInt("user_id"), r.getString("name"), r.getString("email")) : null,
                "SELECT * FROM users WHERE email=?", email.trim().toLowerCase());
        if (rows.isEmpty() || rows.get(0) == null) throw new IllegalArgumentException("Wrong email or password.");
        return rows.get(0);
    }

    public User update(User u, String name, String email) {
        name = Rules.required(name, "Name");
        email = validEmail(email);
        if (!Db.query(r -> 1, "SELECT 1 FROM users WHERE email=? AND user_id<>?", email, u.id()).isEmpty())
            throw new IllegalArgumentException("This email is already registered.");
        Db.update("UPDATE users SET name=?, email=? WHERE user_id=?", name, email, u.id());
        return new User(u.id(), name, email);
    }

    public void changePassword(User u, String old, String next) {
        login(u.email(), old);
        check(next);
        Db.update("UPDATE users SET password_hash=? WHERE user_id=?", Passwords.hash(next), u.id());
    }

    public void delete(User u, String password) {
        login(u.email(), password);
        Db.update("DELETE FROM users WHERE user_id=?", u.id());
    }

    private static String validEmail(String email) {
        String e = Rules.required(email, "Email").toLowerCase();
        if (!e.matches("[^@\\s]+@[^@\\s]+\\.[^@\\s]+")) throw new IllegalArgumentException("Enter a valid email.");
        return e;
    }

    private static void check(String password) {
        if (password.length() < 8) throw new IllegalArgumentException("Password needs at least 8 characters.");
    }
}
