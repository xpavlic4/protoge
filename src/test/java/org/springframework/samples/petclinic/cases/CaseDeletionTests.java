package org.springframework.samples.petclinic.cases;

import static org.assertj.core.api.Assertions.assertThat;

import java.util.List;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.data.jpa.test.autoconfigure.DataJpaTest;
import org.springframework.boot.jdbc.test.autoconfigure.AutoConfigureTestDatabase;
import org.springframework.boot.jdbc.test.autoconfigure.AutoConfigureTestDatabase.Replace;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.context.DynamicPropertyRegistry;
import org.springframework.test.context.DynamicPropertySource;
import org.springframework.test.context.jdbc.Sql;
import org.testcontainers.containers.GenericContainer;
import org.testcontainers.junit.jupiter.Container;
import org.testcontainers.junit.jupiter.Testcontainers;

/** Deleting a case on PostgreSQL built from {@code schema.sql} (needs Docker). */
@DataJpaTest(properties = { "spring.jpa.hibernate.ddl-auto=none", "spring.sql.init.mode=never" })
@AutoConfigureTestDatabase(replace = Replace.NONE)
@Testcontainers(disabledWithoutDocker = true)
@Sql(scripts = "classpath:db/postgres/schema.sql")
class CaseDeletionTests {

	@Container
	static GenericContainer<?> postgres = new GenericContainer<>("postgres:18.4").withEnv("POSTGRES_PASSWORD", "test")
		.withEnv("POSTGRES_USER", "test")
		.withEnv("POSTGRES_DB", "test")
		.withExposedPorts(5432);

	@DynamicPropertySource
	static void datasource(DynamicPropertyRegistry registry) {
		registry.add("spring.datasource.url",
				() -> "jdbc:postgresql://" + postgres.getHost() + ":" + postgres.getMappedPort(5432) + "/test");
		registry.add("spring.datasource.username", () -> "test");
		registry.add("spring.datasource.password", () -> "test");
	}

	@Autowired
	private CaseRepository cases;

	@Autowired
	private JdbcTemplate sql;

	@Test
	void removesTheCaseWithEverythingThatReferencesItAndNothingElse() {
		sql.execute("INSERT INTO users (id, email) VALUES (1, 'a@x.cz')");
		sql.execute("INSERT INTO roles (id, name) VALUES (10, 'ROLE_PLAINTIFF')");
		sql.execute("INSERT INTO source_types (id, name) VALUES (0, 'none')");
		sql.execute("INSERT INTO cases (id, name, user_id) VALUES (1, 'delete', 1), (2, 'keep', 1)");
		sql.execute("INSERT INTO user_roles (user_id, role_id, case_id) VALUES (1, 10, 1), (1, 10, 2)");
		// arguments 2 and 3 are nested attacks
		sql.execute("INSERT INTO arguments (id, case_id, parent_id) VALUES (1, 1, NULL), (2, 1, 1), (3, 1, 2), "
				+ "(4, 2, NULL)");
		sql.execute("INSERT INTO evaluations (argument_id) VALUES (1), (3), (4)");

		cases.deleteWithContents(1);

		assertThat(ids("SELECT id FROM cases")).containsExactly(2);
		assertThat(ids("SELECT id FROM arguments")).containsExactly(4);
		assertThat(ids("SELECT argument_id FROM evaluations")).containsExactly(4);
		assertThat(ids("SELECT case_id FROM user_roles")).containsExactly(2);
	}

	private List<Integer> ids(String query) {
		return sql.queryForList(query, Integer.class);
	}

}
