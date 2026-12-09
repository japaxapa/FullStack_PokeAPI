package com.example.pocket_tamer;

import static org.assertj.core.api.Assertions.assertThat;

import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;

import javax.sql.DataSource;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;

@SpringBootTest
class LiquibaseBaselineTests {

	private static final String BASELINE_CHANGESET_ID = "001-baseline";
	private static final String BASELINE_CHANGESET_AUTHOR = "pocket-tamer";

	@Autowired
	private DataSource dataSource;

	@Test
	void baselineChangesetIsRecordedInDatabaseChangeLog() throws SQLException {
		String sql = "SELECT COUNT(*) FROM databasechangelog WHERE id = ? AND author = ?";
		try (Connection connection = dataSource.getConnection();
				PreparedStatement statement = connection.prepareStatement(sql)) {
			statement.setString(1, BASELINE_CHANGESET_ID);
			statement.setString(2, BASELINE_CHANGESET_AUTHOR);
			try (ResultSet resultSet = statement.executeQuery()) {
				assertThat(resultSet.next()).as("baseline changeset row exists").isTrue();
				assertThat(resultSet.getInt(1)).isEqualTo(1);
			}
		}
	}

}
