package searchdb.search;

import java.sql.SQLException;

public final class SearchException extends RuntimeException {
    private final String sqlState;

    SearchException(SQLException cause) {
        super("Database search failed.", cause);
        this.sqlState = cause.getSQLState();
    }

    public String sqlState() {
        return sqlState;
    }
}
