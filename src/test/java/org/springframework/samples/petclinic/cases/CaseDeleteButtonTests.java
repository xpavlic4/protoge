package org.springframework.samples.petclinic.cases;

import static org.hamcrest.Matchers.containsString;
import static org.hamcrest.Matchers.not;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.redirectedUrl;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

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

/** Only the creator sees the delete button and may delete the case. */
@WebMvcTest(controllers = CaseController.class,
		includeFilters = @ComponentScan.Filter(type = FilterType.ASSIGNABLE_TYPE, classes = CaseSecurity.class))
@Import({ SecurityConfig.class, UserLocaleResolver.class })
class CaseDeleteButtonTests {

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

	@Test
	void creatorSeesTheButtonAndDeletes() throws Exception {
		givenCaseCreatedBy(1L);
		givenParticipant(1L);

		mockMvc.perform(get("/cases/5").session(loggedIn(1L)))
			.andExpect(status().isOk())
			.andExpect(content().string(containsString("action=\"/cases/5/delete\"")));
		mockMvc.perform(post("/cases/5/delete").session(loggedIn(1L))).andExpect(redirectedUrl("/cases"));

		verify(cases).deleteWithContents(5);
	}

	@Test
	void otherParticipantsNeitherSeeTheButtonNorDelete() throws Exception {
		givenCaseCreatedBy(1L);
		givenParticipant(2L);

		mockMvc.perform(get("/cases/5").session(loggedIn(2L)))
			.andExpect(status().isOk())
			.andExpect(content().string(not(containsString("delete-case-form"))));
		mockMvc.perform(post("/cases/5/delete").session(loggedIn(2L))).andExpect(status().isForbidden());

		verify(cases, never()).deleteWithContents(any());
	}

	@Test
	void adminWithoutRoleReadsTheCaseButCannotChangeIt() throws Exception {
		givenCaseCreatedBy(1L);
		User admin = user(3L);
		admin.setAdmin(true);

		mockMvc.perform(get("/cases/5").session(loggedIn(admin)))
			.andExpect(status().isOk())
			.andExpect(content().string(not(containsString("delete-case-form"))))
			.andExpect(content().string(not(containsString("arguments/new"))));
		mockMvc.perform(get("/cases/5/edit").session(loggedIn(admin))).andExpect(status().isForbidden());
		mockMvc.perform(post("/cases/5/delete").session(loggedIn(admin))).andExpect(status().isForbidden());

		verify(cases, never()).deleteWithContents(any());
	}

	@Test
	void confirmationAfterCreatingIsShownInTheUsersLanguage() throws Exception {
		givenCaseCreatedBy(1L);
		givenParticipant(1L);
		User czech = user(1L);
		czech.setLanguage("cs");

		mockMvc.perform(get("/cases/5").session(loggedIn(czech)).flashAttr("message", "flash.created"))
			.andExpect(status().isOk())
			.andExpect(content().string(containsString("<span>Vytvořeno.</span>")));
	}

	private void givenCaseCreatedBy(long userId) {
		Case aCase = new Case();
		aCase.setId(5);
		aCase.setName("Case five");
		aCase.setUser(user(userId));
		when(cases.findById(5)).thenReturn(Optional.of(aCase));
		when(argumentRepository.findRootAruments(5)).thenReturn(new ArrayList<>());
	}

	private void givenParticipant(long userId) {
		org.springframework.samples.petclinic.system.Role role = new org.springframework.samples.petclinic.system.Role();
		role.setName(CaseRole.DEFENDANT);
		when(caseRoleRepository.findByCaseIdAndUserId(5, userId))
			.thenReturn(Optional.of(new CaseRole(new Case(), user(userId), role)));
	}

	private static User user(long id) {
		User user = new User();
		user.setId(id);
		user.setName("User " + id);
		user.setEmail(id + "@example.com");
		user.setLanguage("en");
		return user;
	}

	private static MockHttpSession loggedIn(long id) {
		return loggedIn(user(id));
	}

	private static MockHttpSession loggedIn(User user) {
		TestingAuthenticationToken auth = new TestingAuthenticationToken(
				CustomUserPrincipal.create(user, Map.of("name", "User")), null, List.of());
		auth.setAuthenticated(true);
		MockHttpSession session = new MockHttpSession();
		session.setAttribute(HttpSessionSecurityContextRepository.SPRING_SECURITY_CONTEXT_KEY,
				new SecurityContextImpl(auth));
		return session;
	}

}
