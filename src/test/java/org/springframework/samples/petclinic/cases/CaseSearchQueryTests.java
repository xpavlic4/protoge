package org.springframework.samples.petclinic.cases;

import static org.assertj.core.api.Assertions.assertThat;
import static org.junit.jupiter.api.Assumptions.assumeTrue;

import java.util.List;

import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.data.jpa.test.autoconfigure.DataJpaTest;
import org.springframework.boot.jdbc.test.autoconfigure.AutoConfigureTestDatabase;
import org.springframework.boot.jdbc.test.autoconfigure.AutoConfigureTestDatabase.Replace;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Pageable;
import org.springframework.samples.petclinic.system.Role;
import org.springframework.samples.petclinic.system.User;
import org.springframework.test.context.DynamicPropertyRegistry;
import org.springframework.test.context.DynamicPropertySource;
import org.springframework.test.context.jdbc.Sql;
import org.testcontainers.DockerClientFactory;
import org.testcontainers.containers.GenericContainer;
import org.testcontainers.junit.jupiter.Container;
import org.testcontainers.junit.jupiter.Testcontainers;

import jakarta.persistence.EntityManager;

/**
 * Runs the case search queries against a real PostgreSQL built from the production
 * {@code schema.sql} (skipped when Docker is not available).
 */
@DataJpaTest(properties = { "spring.jpa.hibernate.ddl-auto=none", "spring.sql.init.mode=never" })
@AutoConfigureTestDatabase(replace = Replace.NONE)
@Testcontainers(disabledWithoutDocker = true)
@Sql(scripts = "classpath:db/postgres/schema.sql")
class CaseSearchQueryTests {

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

	@BeforeAll
	static void docker() {
		assumeTrue(DockerClientFactory.instance().isDockerAvailable(), "Docker not available");
	}

	@Autowired
	private CaseRepository cases;

	@Autowired
	private EntityManager em;

	private static final Pageable PAGE = PageRequest.of(0, 10);

	@Test
	void searchesByContainsIgnoringCaseAndMembership() {
		User alice = user("alice@example.com");
		User bob = user("bob@example.com");
		Role judge = role("ROLE_JUDGE");
		Role plaintiff = role("ROLE_PLAINTIFF");
		Case smith = aCase("Smith Contract", alice);
		Case other = aCase("Other", alice);
		Case bobs = aCase("Bob contract", bob);
		em.persist(new CaseRole(smith, alice, judge));
		em.persist(new CaseRole(other, alice, judge));
		em.persist(new CaseRole(smith, bob, plaintiff));
		em.persist(new CaseRole(bobs, bob, judge));
		em.flush();
		em.clear();

		assertThat(names(cases.searchByNameAndMember("contract", alice.getId(), PAGE)))
			.containsExactly("Smith Contract");
		assertThat(names(cases.searchByNameAndMember("CONTRACT", bob.getId(), PAGE)))
			.containsExactlyInAnyOrder("Smith Contract", "Bob contract");
		assertThat(names(cases.searchByNameAndMember("", alice.getId(), PAGE)))
			.containsExactlyInAnyOrder("Smith Contract", "Other");
		assertThat(names(cases.searchByNameAndMemberRole("contract", bob.getId(), "ROLE_PLAINTIFF", PAGE)))
			.containsExactly("Smith Contract");
		assertThat(names(cases.searchByNameAndMemberRole("contract", bob.getId(), "ROLE_DEFENDANT", PAGE))).isEmpty();
	}

	@Test
	void wildcardsAreMatchedLiterally() {
		User alice = user("alice@example.com");
		Role judge = role("ROLE_JUDGE");
		Case percent = aCase("100% done", alice);
		Case underscore = aCase("a_b", alice);
		Case plain = aCase("axb", alice);
		Case backslash = aCase("c:\\dir", alice);
		for (Case c : List.of(percent, underscore, plain, backslash)) {
			em.persist(new CaseRole(c, alice, judge));
		}
		em.flush();
		em.clear();

		assertThat(names(cases.searchByNameAndMember(CaseController.escapeLike("%"), alice.getId(), PAGE)))
			.containsExactly("100% done");
		assertThat(names(cases.searchByNameAndMember(CaseController.escapeLike("a_b"), alice.getId(), PAGE)))
			.containsExactly("a_b");
		assertThat(names(cases.searchByNameAndMember(CaseController.escapeLike("c:\\d"), alice.getId(), PAGE)))
			.containsExactly("c:\\dir");
	}

	private static List<String> names(org.springframework.data.domain.Page<Case> page) {
		return page.getContent().stream().map(Case::getName).toList();
	}

	private User user(String email) {
		User u = new User();
		u.setEmail(email);
		u.setName(email);
		u.setLanguage("en");
		em.persist(u);
		return u;
	}

	private Role role(String name) {
		Role r = new Role();
		r.setName(name);
		em.persist(r);
		return r;
	}

	private Case aCase(String name, User owner) {
		Case c = new Case();
		c.setName(name);
		c.setUser(owner);
		em.persist(c);
		return c;
	}

}
