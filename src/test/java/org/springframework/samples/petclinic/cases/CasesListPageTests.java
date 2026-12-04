package org.springframework.samples.petclinic.cases;

import static org.assertj.core.api.Assertions.assertThat;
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
import org.springframework.data.domain.PageRequest;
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
class CasesListPageTests {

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
		when(cases.searchByNameAndMember(anyString(), anyLong(), any(Pageable.class)))
			.thenReturn(new PageImpl<>(List.of()));
		when(cases.searchByNameAndMemberRole(anyString(), anyLong(), anyString(), any(Pageable.class)))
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
	void paginationKeepsSearchAndRoleAndShowsPosition() throws Exception {
		List<Case> content = List.of(named(1, "Contract A"), named(2, "Contract B"));
		when(cases.searchByNameAndMemberRole(anyString(), anyLong(), anyString(), any(Pageable.class)))
			.thenReturn(new PageImpl<>(content, PageRequest.of(1, 10), 25));

		String html = mockMvc.perform(get("/cases?name=contract&role=ROLE_JUDGE&page=2").session(session))
			.andExpect(status().isOk())
			.andExpect(content().string(containsString("Page 2 of 3")))
			.andReturn()
			.getResponse()
			.getContentAsString();

		// previous and next keep both filters; one pager above and one below the table
		assertThat(html).contains("href=\"/cases?page=1&amp;name=contract&amp;role=ROLE_JUDGE\"")
			.contains("href=\"/cases?page=3&amp;name=contract&amp;role=ROLE_JUDGE\"");
		assertThat(html.split("Page 2 of 3", -1)).hasSize(3);
	}

	@Test
	void firstPageDisablesPreviousAndSinglePageHasNoPager() throws Exception {
		when(cases.searchByNameAndMember(anyString(), anyLong(), any(Pageable.class)))
			.thenReturn(new PageImpl<>(List.of(named(1, "A")), PageRequest.of(0, 10), 25));
		String first = mockMvc.perform(get("/cases").session(session)).andReturn().getResponse().getContentAsString();
		assertThat(first).contains("href=\"/cases?page=1\"")
			.contains("href=\"/cases?page=2\"")
			.doesNotContain("page=0")
			.doesNotContain("name=&");
		mockMvc.perform(get("/cases").session(session))
			.andExpect(content().string(containsString("page-item disabled")))
			.andExpect(content().string(containsString("Page 1 of 3")));

		when(cases.searchByNameAndMember(anyString(), anyLong(), any(Pageable.class)))
			.thenReturn(new PageImpl<>(List.of(named(1, "A")), PageRequest.of(0, 10), 1));
		mockMvc.perform(get("/cases").session(session)).andExpect(content().string(not(containsString("Page 1 of"))));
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

	@Test
	void adminSeesCasesOfOtherUsersWithoutARoleBadge() throws Exception {
		User admin = new User();
		admin.setId(2L);
		admin.setName("Root");
		admin.setEmail("root@example.com");
		admin.setLanguage("en");
		admin.setAdmin(true);
		TestingAuthenticationToken auth = new TestingAuthenticationToken(
				CustomUserPrincipal.create(admin, Map.of("name", "Root")), null, List.of());
		auth.setAuthenticated(true);
		session.setAttribute(HttpSessionSecurityContextRepository.SPRING_SECURITY_CONTEXT_KEY,
				new SecurityContextImpl(auth));
		when(cases.searchByName(anyString(), any(Pageable.class)))
			.thenReturn(new PageImpl<>(List.of(named(8, "Other case"))));

		mockMvc.perform(get("/cases").session(session))
			.andExpect(status().isOk())
			.andExpect(content().string(containsString("href=\"/cases/8\"")))
			.andExpect(content().string(not(containsString("class=\"badge"))));
	}

	private static Case named(int id, String name) {
		Case c = new Case();
		c.setId(id);
		c.setName(name);
		return c;
	}

}
