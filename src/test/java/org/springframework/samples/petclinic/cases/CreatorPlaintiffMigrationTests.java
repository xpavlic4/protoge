package org.springframework.samples.petclinic.cases;

import static org.assertj.core.api.Assertions.assertThat;

import java.sql.Connection;
import java.sql.DriverManager;
import java.sql.SQLException;
import java.sql.Statement;
import java.util.ArrayList;
import java.util.List;

import org.junit.jupiter.api.Test;
import org.springframework.core.io.ClassPathResource;
import org.springframework.jdbc.datasource.init.ScriptUtils;
import org.testcontainers.containers.GenericContainer;
import org.testcontainers.junit.jupiter.Container;
import org.testcontainers.junit.jupiter.Testcontainers;

/** Runs migration 005 on PostgreSQL (skipped when Docker is not available). */
@Testcontainers(disabledWithoutDocker = true)
class CreatorPlaintiffMigrationTests {

	@Container
	static GenericContainer<?> postgres = new GenericContainer<>("postgres:18.4").withEnv("POSTGRES_PASSWORD", "test")
		.withEnv("POSTGRES_USER", "test")
		.withEnv("POSTGRES_DB", "test")
		.withExposedPorts(5432);

	@Test
	void creatorBecomesPlaintiffAndOtherPlaintiffIsRemoved() throws SQLException {
		String url = "jdbc:postgresql://" + postgres.getHost() + ":" + postgres.getMappedPort(5432) + "/test";
		try (Connection db = DriverManager.getConnection(url, "test", "test"); Statement sql = db.createStatement()) {
			ScriptUtils.executeSqlScript(db, new ClassPathResource("db/postgres/schema.sql"));
			sql.execute("INSERT INTO roles (id, name) VALUES (10,'ROLE_PLAINTIFF'), (11,'ROLE_DEFENDANT'), "
					+ "(12,'ROLE_JUDGE')");
			sql.execute("INSERT INTO users (id, email) VALUES (1,'a@x.cz'), (2,'b@x.cz'), (3,'c@x.cz')");
			sql.execute("INSERT INTO cases (id, name, user_id) VALUES (1,'plain',1), (2,'with plaintiff',1)");
			sql.execute("INSERT INTO user_roles (case_id, user_id, role_id) VALUES "
					+ "(1,1,12), (1,3,11), (2,1,12), (2,2,10), (2,3,11)");

			// user 2, the other plaintiff of case 2, is gone
			List<String> expected = List.of("1:1:10", "1:3:11", "2:1:10", "2:3:11");
			ClassPathResource migration = new ClassPathResource("db/postgres/migrations/005_creator_is_plaintiff.sql");
			ScriptUtils.executeSqlScript(db, migration);
			assertThat(roles(sql)).isEqualTo(expected);

			ScriptUtils.executeSqlScript(db, migration);
			assertThat(roles(sql)).isEqualTo(expected);
		}
	}

	private static List<String> roles(Statement sql) throws SQLException {
		List<String> rows = new ArrayList<>();
		try (var result = sql
			.executeQuery("SELECT case_id, user_id, role_id FROM user_roles ORDER BY case_id, user_id")) {
			while (result.next()) {
				rows.add(result.getInt(1) + ":" + result.getInt(2) + ":" + result.getInt(3));
			}
		}
		return rows;
	}

}
