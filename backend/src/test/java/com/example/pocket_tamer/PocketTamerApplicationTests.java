package com.example.pocket_tamer;

import static org.assertj.core.api.Assertions.assertThat;

import java.sql.SQLException;

import javax.sql.DataSource;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;

import com.example.pocket_tamer.support.JdbcTestSupport;

@SpringBootTest
class PocketTamerApplicationTests {

	@Autowired
	private DataSource dataSource;

	@Test
	void contextLoads() {
	}

	@Test
	void dataSourceConnectsToPostgres() throws SQLException {
		String productName = JdbcTestSupport.withConnection(dataSource, connection -> {
			assertThat(connection.isValid(5)).as("connection is valid").isTrue();
			return connection.getMetaData().getDatabaseProductName();
		});
		assertThat(productName).isEqualTo("PostgreSQL");
	}

}
