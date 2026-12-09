package com.example.pocket_tamer.support;

import java.sql.Connection;
import java.sql.SQLException;

import javax.sql.DataSource;

/**
 * Shared JDBC plumbing for tests: borrow a connection from the injected
 * {@link DataSource}, run the test's own work on it, and close it again.
 * Keeps each test focused on its assertions instead of connection handling.
 */
public final class JdbcTestSupport {

	@FunctionalInterface
	public interface ConnectionWork<T> {

		T doInConnection(Connection connection) throws SQLException;

	}

	private JdbcTestSupport() {
	}

	public static <T> T withConnection(DataSource dataSource, ConnectionWork<T> work) throws SQLException {
		try (Connection connection = dataSource.getConnection()) {
			return work.doInConnection(connection);
		}
	}

}
