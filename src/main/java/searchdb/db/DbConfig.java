package searchdb.db;

import java.sql.Connection;
import java.sql.DriverManager;
import java.sql.SQLException;

public final class DbConfig {
    private final String url;
    private final String user;
    private final String password;

    private DbConfig(String url, String user, String password) {
        this.url = url;
        this.user = user;
        this.password = password;
    }

    public static DbConfig fromEnvironment() {
        String url = required("DB_URL");
        if (!url.startsWith("jdbc:postgresql:")) {
            throw new IllegalArgumentException("DB_URL must be a PostgreSQL JDBC URL.");
        }
        return new DbConfig(url, required("DB_USER"), required("DB_PASSWORD"));
    }

    public Connection connect() throws SQLException {
        return DriverManager.getConnection(url, user, password);
    }

    private static String required(String name) {
        String value = System.getenv(name);
        if (value == null || value.isBlank()) {
            throw new IllegalArgumentException("Set the " + name + " environment variable.");
        }
        return value;
    }
}
