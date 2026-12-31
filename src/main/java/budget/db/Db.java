package budget.db;

import java.io.IOException;
import java.io.InputStream;
import java.sql.*;
import java.util.*;

/** Small JDBC helper. Every statement is a PreparedStatement. */
public final class Db {
    private static final Properties CONFIG = new Properties();
    static {
        try (InputStream in = Db.class.getResourceAsStream("/db.properties")) {
            CONFIG.load(in);
        } catch (IOException e) {
            throw new ExceptionInInitializerError(e);
        }
    }

    public interface Mapper<T> { T map(ResultSet r) throws SQLException; }
    public interface Work<T> { T run(Connection c) throws SQLException; }

    private static String setting(String key) {
        return System.getProperty(key, CONFIG.getProperty(key));
    }

    private static Connection open() throws SQLException {
        return DriverManager.getConnection(setting("db.url"), setting("db.user"), setting("db.password"));
    }

    /** Runs the work as one unit: all of it is committed, or none of it. */
    public static <T> T tx(Work<T> work) {
        try (Connection c = open()) {
            c.setAutoCommit(false);
            try {
                T result = work.run(c);
                c.commit();
                return result;
            } catch (SQLException | RuntimeException e) {
                c.rollback();
                throw e;
            }
        } catch (SQLException e) {
            throw new IllegalStateException("Database error: " + e.getMessage(), e);
        }
    }

    public static <T> List<T> query(Connection c, Mapper<T> mapper, String sql, Object... args) throws SQLException {
        try (PreparedStatement s = c.prepareStatement(sql)) {
            bind(s, args);
            try (ResultSet r = s.executeQuery()) {
                List<T> out = new ArrayList<>();
                while (r.next()) out.add(mapper.map(r));
                return out;
            }
        }
    }

    public static <T> List<T> query(Mapper<T> mapper, String sql, Object... args) {
        return tx(c -> query(c, mapper, sql, args));
    }

    public static int update(Connection c, String sql, Object... args) throws SQLException {
        try (PreparedStatement s = c.prepareStatement(sql)) {
            bind(s, args);
            return s.executeUpdate();
        }
    }

    public static int update(String sql, Object... args) {
        return tx(c -> update(c, sql, args));
    }

    public static int insert(Connection c, String sql, Object... args) throws SQLException {
        try (PreparedStatement s = c.prepareStatement(sql, Statement.RETURN_GENERATED_KEYS)) {
            bind(s, args);
            s.executeUpdate();
            try (ResultSet keys = s.getGeneratedKeys()) {
                keys.next();
                return keys.getInt(1);
            }
        }
    }

    private static void bind(PreparedStatement s, Object... args) throws SQLException {
        for (int i = 0; i < args.length; i++) s.setObject(i + 1, args[i]);
    }
}
