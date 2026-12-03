package org.springframework.samples.petclinic.cases;

import static org.hamcrest.Matchers.containsString;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyLong;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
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

/** The case form offers existing users for judge and defendant. */
@WebMvcTest(CaseController.class)
@Import({ SecurityConfig.class, UserLocaleResolver.class })
class CaseFormPageTests {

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

	private User user;

	@BeforeEach
	void setUp() {
		when(cases.searchByNameAndMember(anyString(), anyLong(), any(Pageable.class)))
			.thenReturn(new PageImpl<>(List.of()));
		when(cases.searchByNameAndMemberRole(anyString(), anyLong(), anyString(), any(Pageable.class)))
			.thenReturn(new PageImpl<>(List.of()));
		user = new User();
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
	void partiesAreChosenFromExistingEmails() throws Exception {
		when(caseRoleService.selectableEmails(any())).thenReturn(List.of("bob@example.com"));

		mockMvc.perform(get("/cases/new").session(session))
			.andExpect(status().isOk())
			.andExpect(content().string(containsString("name=\"judgeEmail\"")))
			.andExpect(content().string(containsString("name=\"defendantEmail\"")))
			.andExpect(content().string(containsString("<option value=\"bob@example.com\">bob@example.com</option>")));
	}

	@Test
	void rejectedFormKeepsTheListAndTheSelection() throws Exception {
		when(caseRoleService.selectableEmails(any())).thenReturn(List.of("bob@example.com"));
		when(caseRoleService.validateParties(any(), any(), any()))
			.thenReturn(Map.of("defendantEmail", "role.duplicate"));

		mockMvc
			.perform(post("/cases/new").session(session)
				.param("name", "x")
				.param("judgeEmail", "bob@example.com")
				.param("defendantEmail", "bob@example.com"))
			.andExpect(status().isOk())
			.andExpect(content().string(containsString("selected=\"selected\">bob@example.com</option>")))
			.andExpect(content().string(containsString("must be different users")));
	}

}
