package org.springframework.samples.petclinic.cases;

import static org.hamcrest.Matchers.containsString;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.model;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.redirectedUrl;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.view;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import java.util.List;
import java.util.Map;
import java.util.Optional;

import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.boot.webmvc.test.autoconfigure.WebMvcTest;
import org.springframework.context.annotation.Import;
import org.springframework.samples.petclinic.config.CaseSecurity;
import org.springframework.samples.petclinic.config.SecurityConfig;
import org.springframework.samples.petclinic.system.CustomOAuth2UserService;
import org.springframework.samples.petclinic.system.CustomUserPrincipal;
import org.springframework.samples.petclinic.system.LoginAuditService;
import org.springframework.samples.petclinic.system.User;
import org.springframework.samples.petclinic.system.UserLocaleResolver;
import org.springframework.samples.petclinic.system.UserRepository;
import org.springframework.security.authentication.TestingAuthenticationToken;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;

/**
 * Renders the argument and attack forms and follows where saving leads. Access checks are
 * covered elsewhere; security filters are off here and the case check is mocked.
 */
@WebMvcTest({ ArgumentsController.class, AttackController.class })
@AutoConfigureMockMvc(addFilters = false)
@Import({ SecurityConfig.class, UserLocaleResolver.class })
class ArgumentFormPagesTests {

	@Autowired
	private MockMvc mockMvc;

	@MockitoBean
	private CaseRepository cases;

	@MockitoBean
	private ArgumentRepository arguments;

	@MockitoBean
	private UserRepository users;

	@MockitoBean
	private CaseRoleRepository caseRoles;

	@MockitoBean(name = "caseSecurity")
	private CaseSecurity caseSecurity;

	@MockitoBean
	private LoginAuditService loginAuditService;

	@MockitoBean
	private CustomOAuth2UserService oauth2UserService;

	@Test
	void formsHaveBreadcrumbsAndCancelBackToWhereSavingLeads() throws Exception {
		givenCaseWithArgument();

		// new argument: back to the case
		mockMvc.perform(get("/cases/1/arguments/new").principal(loggedIn()))
			.andExpect(status().isOk())
			.andExpect(content().string(containsString("href=\"/cases/1\">Cancel</a>")));
		for (String url : new String[] { "/cases/1/arguments/10/edit", "/cases/1/arguments/10/rebutting/new" }) {
			mockMvc.perform(get(url).principal(loggedIn()))
				.andExpect(status().isOk())
				.andExpect(content().string(containsString(">Argument 10</a>")))
				.andExpect(content().string(containsString("href=\"/cases/1/arguments/10/detail\">Cancel</a>")));
		}
	}

	@Test
	void savingReturnsToTheArgument() throws Exception {
		givenCaseWithArgument();

		for (String url : new String[] { "/cases/1/arguments/10/edit", "/cases/1/arguments/10/rebutting/new" }) {
			mockMvc.perform(post(url).param("predicate", "p").param("premise", "z").principal(loggedIn()))
				.andExpect(redirectedUrl("/cases/1/arguments/10/detail"));
		}
	}

	@Test
	void invalidEditShowsTheFormAgainAndSavesNothing() throws Exception {
		givenCaseWithArgument();

		mockMvc.perform(
				post("/cases/1/arguments/10/edit").param("predicate", "").param("premise", "z").principal(loggedIn()))
			.andExpect(status().isOk())
			.andExpect(view().name("arguments/createOrUpdateArgumentForm"))
			.andExpect(model().attributeHasFieldErrors("argument", "predicate"))
			.andExpect(content().string(containsString("href=\"/cases/1/arguments/10/detail\">Cancel</a>")));

		verify(arguments, never()).save(any());
	}

	@Test
	void emptyAttackShowsTheFormAgainAndSavesNothing() throws Exception {
		givenCaseWithArgument();

		for (String type : new String[] { "rebutting", "undercutting", "undermining" }) {
			mockMvc
				.perform(post("/cases/1/arguments/10/" + type + "/new").param("predicate", " ")
					.param("premise", "typed premise")
					.principal(loggedIn()))
				.andExpect(status().isOk())
				.andExpect(view().name("arguments/createOrUpdateAttackForm"))
				.andExpect(model().attributeHasFieldErrors("attack", "predicate"))
				.andExpect(content().string(containsString("is required")))
				// what was typed stays, and the attacked argument is shown unchanged
				.andExpect(content().string(containsString("typed premise</textarea>")))
				.andExpect(content().string(containsString("<td>predicate 10</td>")));
		}

		verify(arguments, never()).saveAndFlush(any());
	}

	private void givenCaseWithArgument() {
		Case aCase = new Case();
		aCase.setId(1);
		aCase.setName("Case one");
		Argument argument = argument(10, aCase);
		aCase.addArgument(argument);
		when(cases.findById(1)).thenReturn(Optional.of(aCase));
		when(arguments.findById(10)).thenReturn(Optional.of(argument));
		when(caseSecurity.checkCaseAccess(eq(1), any())).thenReturn(true);
	}

	@AfterEach
	void clearContext() {
		SecurityContextHolder.clearContext();
	}

	/** The layout shows the logged-in user's name, so the page needs a principal. */
	private static TestingAuthenticationToken loggedIn() {
		User user = new User();
		user.setId(1L);
		user.setName("Alice");
		user.setEmail("alice@example.com");
		user.setLanguage("en");
		TestingAuthenticationToken auth = new TestingAuthenticationToken(
				CustomUserPrincipal.create(user, Map.of("name", "Alice")), null, List.of());
		auth.setAuthenticated(true);
		SecurityContextHolder.getContext().setAuthentication(auth);
		return auth;
	}

	private static Argument argument(int id, Case aCase) {
		Argument argument = new Argument();
		argument.setId(id);
		argument.setCase(aCase);
		argument.setPredicate("predicate " + id);
		argument.setPremise("premise " + id);
		return argument;
	}

}
