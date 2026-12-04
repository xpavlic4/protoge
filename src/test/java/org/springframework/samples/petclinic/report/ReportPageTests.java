package org.springframework.samples.petclinic.report;

import static org.hamcrest.Matchers.containsString;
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
import org.springframework.samples.petclinic.cases.Argument;
import org.springframework.samples.petclinic.cases.ArgumentRepository;
import org.springframework.samples.petclinic.cases.Case;
import org.springframework.samples.petclinic.cases.CaseRepository;
import org.springframework.samples.petclinic.cases.Evaluation;
import org.springframework.samples.petclinic.cases.VerificationStatus;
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
 * Renders the report page. Access checks are covered elsewhere; security filters are off
 * here and the case check is mocked.
 */
@WebMvcTest(controllers = ReportController.class)
@AutoConfigureMockMvc(addFilters = false)
@Import({ SecurityConfig.class, UserLocaleResolver.class })
class ReportPageTests {

	@Autowired
	private MockMvc mockMvc;

	@MockitoBean
	private CaseRepository cases;

	@MockitoBean
	private ArgumentRepository arguments;

	@MockitoBean
	private UserRepository users;

	@MockitoBean(name = "caseSecurity")
	private CaseSecurity caseSecurity;

	@MockitoBean
	private LoginAuditService loginAuditService;

	@MockitoBean
	private CustomOAuth2UserService oauth2UserService;

	@Test
	void showsStatusesTranslated() throws Exception {
		Case aCase = new Case();
		aCase.setId(1);
		when(cases.findById(1)).thenReturn(Optional.of(aCase));
		when(arguments.findByACaseId(1)).thenReturn(
				List.of(argument(10, VerificationStatus.JUSTIFIED), argument(11, VerificationStatus.DEFENSIBLE)));
		when(caseSecurity.checkCaseView(eq(1), any())).thenReturn(true);

		mockMvc.perform(get("/reports/1").principal(loggedIn()))
			.andExpect(status().isOk())
			.andExpect(content().string(containsString(">Justified</td>")))
			.andExpect(content().string(containsString(">Defensible</td>")));
	}

	@Test
	void showsHeadingsInCzech() throws Exception {
		Case aCase = new Case();
		aCase.setId(1);
		when(cases.findById(1)).thenReturn(Optional.of(aCase));
		when(caseSecurity.checkCaseView(eq(1), any())).thenReturn(true);
		TestingAuthenticationToken auth = loggedIn();
		((CustomUserPrincipal) auth.getPrincipal()).getUser().setLanguage("cs");

		mockMvc.perform(get("/reports/1").principal(auth))
			.andExpect(status().isOk())
			.andExpect(content().string(containsString(">Report případu</h2>")))
			.andExpect(content().string(containsString(">Zpět</a>")))
			.andExpect(content().string(containsString(">Premisa</th>")))
			.andExpect(content().string(containsString(">Stav</th>")))
			.andExpect(content().string(containsString(">Zamítnuté a obhajitelné</h3>")));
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

	private static Argument argument(int id, VerificationStatus verificationStatus) {
		Argument argument = new Argument();
		argument.setId(id);
		Evaluation evaluation = new Evaluation();
		evaluation.setVerification_status(verificationStatus);
		argument.addEvaluation(evaluation);
		return argument;
	}

}
