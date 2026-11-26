package org.springframework.samples.petclinic.cases;

import static org.hamcrest.Matchers.containsString;
import static org.hamcrest.Matchers.not;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyLong;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import java.util.List;
import java.util.Map;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.webmvc.test.autoconfigure.WebMvcTest;
import org.springframework.context.annotation.Import;
import org.springframework.data.domain.PageImpl;
import org.springframework.data.domain.Pageable;
import org.springframework.mock.web.MockHttpSession;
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

/** Empty states of the case list: nothing yet vs. search/filter without matches. */
@WebMvcTest(CaseController.class)
@Import({ SecurityConfig.class, UserLocaleResolver.class })
class CasesListEmptyStateTests {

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

	@BeforeEach
	void setUp() {
		when(cases.findByNameStartingWithAndMember(anyString(), anyLong(), any(Pageable.class)))
			.thenReturn(new PageImpl<>(List.of()));
		when(cases.findByNameStartingWithAndMemberRole(anyString(), anyLong(), anyString(), any(Pageable.class)))
			.thenReturn(new PageImpl<>(List.of()));
		User user = new User();
		user.setId(1L);
		user.setName("Alice");
		user.setEmail("alice@example.com");
		user.setLanguage("en");
		TestingAuthenticationToken auth = new TestingAuthenticationToken(
				CustomUserPrincipal.create(user, Map.of("name", "Alice")), null, List.of());
		auth.setAuthenticated(true);
		session = new MockHttpSession();
		session.setAttribute(HttpSessionSecurityContextRepository.SPRING_SECURITY_CONTEXT_KEY,
				new SecurityContextImpl(auth));
	}

	@Test
	void noCasesShowsNewCaseButton() throws Exception {
		mockMvc.perform(get("/cases").session(session))
			.andExpect(status().isOk())
			.andExpect(content().string(containsString("id=\"no-cases\"")))
			.andExpect(content().string(containsString("/cases/new")))
			.andExpect(content().string(not(containsString("no-matches"))));
	}

	@Test
	void queryWithoutMatchShowsClearLink() throws Exception {
		mockMvc.perform(get("/cases?name=xyz").session(session))
			.andExpect(content().string(containsString("id=\"no-matches\"")))
			.andExpect(content().string(containsString("xyz")))
			.andExpect(content().string(not(containsString("no-cases"))));
	}

	@Test
	void roleOnlyFilterNamesTheRoleWithoutEmptyQuotes() throws Exception {
		mockMvc.perform(get("/cases?role=ROLE_JUDGE").session(session))
			.andExpect(content().string(containsString("No cases in the role: Judge.")));
	}

	@Test
	void queryAndRoleAreBothNamed() throws Exception {
		mockMvc.perform(get("/cases?name=xyz&role=ROLE_DEFENDANT").session(session))
			.andExpect(content().string(containsString("in the role: Defendant")));
	}

}
