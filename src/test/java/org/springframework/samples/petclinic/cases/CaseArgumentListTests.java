package org.springframework.samples.petclinic.cases;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Optional;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.webmvc.test.autoconfigure.WebMvcTest;
import org.springframework.context.annotation.ComponentScan;
import org.springframework.context.annotation.FilterType;
import org.springframework.context.annotation.Import;
import org.springframework.mock.web.MockHttpSession;
import org.springframework.samples.petclinic.config.CaseSecurity;
import org.springframework.samples.petclinic.config.SecurityConfig;
import org.springframework.samples.petclinic.export.ExcelExportService;
import org.springframework.samples.petclinic.export.TreeDiagramService;
import org.springframework.samples.petclinic.system.CustomOAuth2UserService;
import org.springframework.samples.petclinic.system.CustomUserPrincipal;
import org.springframework.samples.petclinic.system.LoginAuditService;
import org.springframework.samples.petclinic.system.User;
import org.springframework.samples.petclinic.system.UserLocaleResolver;
import org.springframework.samples.petclinic.system.UserRepository;
import org.springframework.security.authentication.TestingAuthenticationToken;
import org.springframework.security.core.context.SecurityContextImpl;
import org.springframework.security.web.context.HttpSessionSecurityContextRepository;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;

/** The argument list of the case page shows each argument with its evaluation status. */
@WebMvcTest(controllers = CaseController.class,
		includeFilters = @ComponentScan.Filter(type = FilterType.ASSIGNABLE_TYPE, classes = CaseSecurity.class))
@Import({ SecurityConfig.class, UserLocaleResolver.class })
class CaseArgumentListTests {

	@Autowired
	private MockMvc mockMvc;

	@MockitoBean
	private CaseRepository cases;

	@MockitoBean
	private CaseRoleRepository caseRoleRepository;

	@MockitoBean
	private CaseRoleService caseRoleService;

	@MockitoBean
	private ArgumentRepository argumentRepository;

	@MockitoBean
	private ExcelExportService excelExportService;

	@MockitoBean
	private TreeDiagramService treeService;

	@MockitoBean
	private UserRepository users;

	@MockitoBean
	private LoginAuditService loginAuditService;

	@MockitoBean
	private CustomOAuth2UserService oauth2UserService;

	private MockHttpSession session;

	@Test
	void showsStatusOfEachArgument() throws Exception {
		String html = render("en");

		assertThat(html).contains("data-status=\"NONE\"", "data-status=\"JUSTIFIED\"", "data-status=\"OVERRULED\"")
			.contains(">Not evaluated</span>", ">Justified</span>", ">Overruled</span>", "Attacks: 0")
			.contains("href=\"/cases/5/arguments/1/detail\"");
	}

	@Test
	void listIsTranslated() throws Exception {
		assertThat(render("cs")).contains(">Nevyhodnocený</span>", ">Prokázaný</span>", ">Zamítnutý</span>",
				"Útoky: 0");
	}

	@Test
	void treePageHasBreadcrumbs() throws Exception {
		render("en");
		when(treeService.generateTreeForCase(5))
			.thenReturn(new org.springframework.samples.petclinic.export.ArgumentView("Case five"));

		mockMvc.perform(get("/cases/5/tree").session(session))
			.andExpect(status().isOk())
			.andExpect(org.springframework.test.web.servlet.result.MockMvcResultMatchers.content()
				.string(org.hamcrest.Matchers.containsString("href=\"/cases/5\"")))
			.andExpect(org.springframework.test.web.servlet.result.MockMvcResultMatchers.content()
				.string(org.hamcrest.Matchers.containsString(">Case tree</li>")));
	}

	private String render(String language) throws Exception {
		User user = new User();
		user.setId(1L);
		user.setName("Alice");
		user.setEmail("alice@example.com");
		user.setLanguage(language);

		Case aCase = new Case();
		aCase.setId(5);
		aCase.setName("Case five");
		aCase.setUser(user);
		when(cases.findById(5)).thenReturn(Optional.of(aCase));
		when(argumentRepository.findRootAruments(5)).thenReturn(new ArrayList<>(List.of(argument(1, null),
				argument(2, VerificationStatus.JUSTIFIED), argument(3, VerificationStatus.OVERRULED))));

		org.springframework.samples.petclinic.system.Role role = new org.springframework.samples.petclinic.system.Role();
		role.setName(CaseRole.PLAINTIFF);
		when(caseRoleRepository.findByCaseIdAndUserId(5, 1L)).thenReturn(Optional.of(new CaseRole(aCase, user, role)));

		TestingAuthenticationToken auth = new TestingAuthenticationToken(
				CustomUserPrincipal.create(user, Map.of("name", "Alice")), null, List.of());
		auth.setAuthenticated(true);
		session = new MockHttpSession();
		session.setAttribute(HttpSessionSecurityContextRepository.SPRING_SECURITY_CONTEXT_KEY,
				new SecurityContextImpl(auth));

		return mockMvc.perform(get("/cases/5").session(session))
			.andExpect(status().isOk())
			.andReturn()
			.getResponse()
			.getContentAsString(StandardCharsets.UTF_8);
	}

	private static Argument argument(int id, VerificationStatus verificationStatus) {
		Argument argument = new Argument();
		argument.setId(id);
		argument.setPredicate("predicate " + id);
		argument.setPremise("premise " + id);
		if (verificationStatus != null) {
			Evaluation evaluation = new Evaluation();
			evaluation.setId(id);
			evaluation.setVerification_status(verificationStatus);
			argument.addEvaluation(evaluation);
		}
		return argument;
	}

}
