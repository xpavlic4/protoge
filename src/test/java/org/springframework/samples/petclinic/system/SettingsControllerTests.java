package org.springframework.samples.petclinic.system;

import static org.hamcrest.Matchers.containsString;
import static org.hamcrest.Matchers.not;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.redirectedUrl;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import java.util.List;
import java.util.Map;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.webmvc.test.autoconfigure.WebMvcTest;
import org.springframework.context.annotation.Import;
import org.springframework.mock.web.MockHttpSession;
import org.springframework.samples.petclinic.config.SecurityConfig;
import org.springframework.security.authentication.TestingAuthenticationToken;
import org.springframework.security.core.context.SecurityContextImpl;
import org.springframework.security.web.context.HttpSessionSecurityContextRepository;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;

/**
 * The settings page lets a logged-in user pick the language, which is stored on the user.
 */
@WebMvcTest(SettingsController.class)
@Import({ SecurityConfig.class, UserLocaleResolver.class })
class SettingsControllerTests {

	@Autowired
	private MockMvc mockMvc;

	@MockitoBean
	private UserRepository users;

	@MockitoBean
	private CustomOAuth2UserService oauth2UserService;

	@Test
	void settingsPageShowsLanguageSelectAndNoNavbarDropdown() throws Exception {
		mockMvc.perform(get("/settings").session(loggedIn(user())))
			.andExpect(status().isOk())
			.andExpect(content().string(containsString("id=\"language\"")))
			.andExpect(content().string(containsString("href=\"/settings\"")))
			.andExpect(content().string(not(containsString("?lang="))));
	}

	@Test
	void savingLanguagePersistsItOnTheUser() throws Exception {
		User user = user();

		mockMvc.perform(post("/settings").param("language", "cs").session(loggedIn(user)))
			.andExpect(status().is3xxRedirection())
			.andExpect(redirectedUrl("/settings"));

		org.assertj.core.api.Assertions.assertThat(user.getLanguage()).isEqualTo("cs");
		verify(users).save(user);
	}

	@Test
	void unsupportedLanguageIsRejected() throws Exception {
		User user = user();

		mockMvc.perform(post("/settings").param("language", "xx").session(loggedIn(user)))
			.andExpect(status().isBadRequest());

		verify(users, never()).save(org.mockito.ArgumentMatchers.any());
	}

	@Test
	void anonymousUserIsRedirectedToLogin() throws Exception {
		mockMvc.perform(get("/settings")).andExpect(status().is3xxRedirection());
	}

	private static MockHttpSession loggedIn(User user) {
		CustomUserPrincipal principal = CustomUserPrincipal.create(user, Map.of("name", user.getName()));
		TestingAuthenticationToken auth = new TestingAuthenticationToken(principal, null,
				List.copyOf(principal.getAuthorities()));
		auth.setAuthenticated(true);
		MockHttpSession session = new MockHttpSession();
		session.setAttribute(HttpSessionSecurityContextRepository.SPRING_SECURITY_CONTEXT_KEY,
				new SecurityContextImpl(auth));
		return session;
	}

	private static User user() {
		User user = new User();
		user.setId(1L);
		user.setName("Alice");
		user.setEmail("alice@example.com");
		user.setLanguage("en");
		return user;
	}

}
