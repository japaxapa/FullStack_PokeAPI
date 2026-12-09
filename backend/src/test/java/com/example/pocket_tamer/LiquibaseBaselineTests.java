package com.example.pocket_tamer;

import static org.assertj.core.api.Assertions.assertThat;

import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;

import javax.sql.DataSource;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;

import com.example.pocket_tamer.support.JdbcTestSupport;

@SpringBootTest
class LiquibaseBaselineTests {

	// Must stay in sync with the changeset in
	// src/main/resources/db/changelog/db.changelog-001-baseline.yaml - YAML
	// cannot reference Java constants, so this coupling is asserted, not shared.
	private static final String BASELINE_CHANGESET_ID = "001-baseline";
	private static final String BASELINE_CHANGESET_AUTHOR = "pocket-tamer";

	private static final String COUNT_BASELINE_CHANGESET_SQL =
			"SELECT COUNT(*) FROM databasechangelog WHERE id = ? AND author = ?";

	@Autowired
	private DataSource dataSource;

	@Test
	void baselineChangesetIsRecordedInDatabaseChangeLog() throws SQLException {
		Integer recorded = JdbcTestSupport.withConnection(dataSource, connection -> {
			try (PreparedStatement statement = connection.prepareStatement(COUNT_BASELINE_CHANGESET_SQL)) {
				statement.setString(1, BASELINE_CHANGESET_ID);
				statement.setString(2, BASELINE_CHANGESET_AUTHOR);
				try (ResultSet resultSet = statement.executeQuery()) {
					assertThat(resultSet.next()).as("baseline changeset row exists").isTrue();
					return resultSet.getInt(1);
				}
			}
		});
		assertThat(recorded).isEqualTo(1);
	}

}
