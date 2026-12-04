package org.springframework.samples.petclinic.cases;

import static org.assertj.core.api.Assertions.assertThat;
import static org.hamcrest.Matchers.containsString;
import static org.hamcrest.Matchers.not;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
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
 * Renders the new evaluation page. Access checks are covered elsewhere; security filters
 * are off here and the case check is mocked.
 */
@WebMvcTest(EvaluationController.class)
@AutoConfigureMockMvc(addFilters = false)
@Import({ SecurityConfig.class, UserLocaleResolver.class })
class EvaluationFormPageTests {

	@Autowired
	private MockMvc mockMvc;

	@MockitoBean
	private CaseRepository cases;

	@MockitoBean
	private UserRepository users;

	@MockitoBean(name = "caseSecurity")
	private CaseSecurity caseSecurity;

	@MockitoBean
	private LoginAuditService loginAuditService;

	@MockitoBean
	private CustomOAuth2UserService oauth2UserService;

	@Test
	void listsPastEvaluationsTranslated() throws Exception {
		Case aCase = new Case();
		aCase.setId(1);
		Argument argument = argument(10, aCase);
		Evaluation evaluation = new Evaluation();
		evaluation.setId(30);
		evaluation.setVerification_status(VerificationStatus.OVERRULED);
		evaluation.setIntensity(IntensityType.LOW);
		argument.addEvaluation(evaluation);
		aCase.addArgument(argument);
		when(cases.findById(1)).thenReturn(Optional.of(aCase));
		when(caseSecurity.checkCaseAccess(eq(1), any())).thenReturn(true);

		String html = mockMvc.perform(get("/cases/1/arguments/10/evaluations/new").principal(loggedIn()))
			.andExpect(status().isOk())
			.andExpect(content().string(containsString(">Overruled</span>")))
			.andExpect(content().string(containsString(">Low</td>")))
			.andExpect(content().string(not(containsString("/evaluations/30/delete"))))
			.andReturn()
			.getResponse()
			.getContentAsString();

		// cancel leads back to the argument
		assertThat(html).contains("href=\"/cases/1/arguments/10/detail\"", ">Cancel</a>");

		// exactly one dropdown per field
		assertThat(html.split("name=\"verification_status\"", -1)).hasSize(2);
		assertThat(html.split("name=\"intensity\"", -1)).hasSize(2);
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
