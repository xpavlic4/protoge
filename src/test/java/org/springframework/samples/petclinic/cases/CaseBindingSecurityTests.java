package org.springframework.samples.petclinic.cases;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyLong;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;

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

/** Request parameters must not bind onto the logged-in user through the case form. */
@WebMvcTest(CaseController.class)
@Import({ SecurityConfig.class, UserLocaleResolver.class })
class CaseBindingSecurityTests {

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
	void requestParametersCannotChangeTheLoggedInUser() throws Exception {
		for (var request : List.of(get("/cases"), get("/cases/new"), post("/cases/new").param("name", "x"))) {
			mockMvc.perform(request.session(session)
				.param("user.admin", "true")
				.param("user.email", "other@example.com")
				.param("user.id", "99"));

			assertThat(user.isAdmin()).isFalse();
			assertThat(user.getEmail()).isEqualTo("alice@example.com");
			assertThat(user.getId()).isEqualTo(1L);
		}
	}

}
