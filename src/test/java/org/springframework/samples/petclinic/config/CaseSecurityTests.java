package org.springframework.samples.petclinic.config;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

import java.util.Optional;

import org.junit.jupiter.api.Test;
import org.springframework.samples.petclinic.cases.Case;
import org.springframework.samples.petclinic.cases.CaseRepository;
import org.springframework.samples.petclinic.cases.CaseRole;
import org.springframework.samples.petclinic.cases.CaseRoleRepository;
import org.springframework.samples.petclinic.system.CustomUserPrincipal;
import org.springframework.samples.petclinic.system.Role;
import org.springframework.samples.petclinic.system.User;
import org.springframework.security.core.Authentication;
import org.springframework.test.util.ReflectionTestUtils;

class CaseSecurityTests {

	private final CaseRoleRepository repo = mock(CaseRoleRepository.class);

	private final CaseSecurity security = new CaseSecurity();

	private final CaseRepository cases = mock(CaseRepository.class);

	CaseSecurityTests() {
		ReflectionTestUtils.setField(security, "caseRoleRepository", repo);
		ReflectionTestUtils.setField(security, "caseRepository", cases);
		User creator = new User();
		creator.setId(2L);
		Case aCase = new Case();
		aCase.setUser(creator);
		when(cases.findById(1)).thenReturn(Optional.of(aCase));
	}

	@Test
	void creatorMayEditAndAccess() {
		Authentication auth = authWithRole(CaseRole.PLAINTIFF);

		assertThat(security.checkCaseOwner(1, auth)).isTrue();
		assertThat(security.checkCaseAccess(1, auth)).isTrue();
	}

	@Test
	void otherUsersWithARoleMayAccessButNotEdit() {
		for (String roleName : new String[] { CaseRole.JUDGE, CaseRole.DEFENDANT }) {
			User user = new User();
			user.setId(3L);
			Role role = new Role();
			role.setName(roleName);
			when(repo.findByCaseIdAndUserId(1, 3L)).thenReturn(Optional.of(new CaseRole(new Case(), user, role)));
			Authentication auth = auth(user);

			assertThat(security.checkCaseOwner(1, auth)).isFalse();
			assertThat(security.checkCaseAccess(1, auth)).isTrue();
		}
	}

	@Test
	void userWithoutRoleIsDenied() {
		User user = new User();
		user.setId(9L);
		Authentication auth = auth(user);
		when(repo.findByCaseIdAndUserId(1, 9L)).thenReturn(Optional.empty());

		assertThat(security.checkCaseOwner(1, auth)).isFalse();
		assertThat(security.checkCaseAccess(1, auth)).isFalse();
	}

	@Test
	void adminWithoutRoleMayViewButNotChange() {
		User admin = new User();
		admin.setId(7L);
		admin.setAdmin(true);
		when(repo.findByCaseIdAndUserId(1, 7L)).thenReturn(Optional.empty());
		Authentication auth = auth(admin);

		assertThat(security.checkCaseView(1, auth)).isTrue();
		assertThat(security.checkCaseAccess(1, auth)).isFalse();
		assertThat(security.checkCaseOwner(1, auth)).isFalse();
	}

	@Test
	void userWithoutRoleMayNotView() {
		User user = new User();
		user.setId(9L);
		when(repo.findByCaseIdAndUserId(1, 9L)).thenReturn(Optional.empty());

		assertThat(security.checkCaseView(1, auth(user))).isFalse();
	}

	private Authentication authWithRole(String roleName) {
		User user = new User();
		user.setId(2L);
		Role role = new Role();
		role.setName(roleName);
		when(repo.findByCaseIdAndUserId(1, 2L)).thenReturn(Optional.of(new CaseRole(new Case(), user, role)));
		return auth(user);
	}

	private Authentication auth(User user) {
		Authentication auth = mock(Authentication.class);
		CustomUserPrincipal principal = mock(CustomUserPrincipal.class);
		when(principal.getUser()).thenReturn(user);
		when(auth.isAuthenticated()).thenReturn(true);
		when(auth.getPrincipal()).thenReturn(principal);
		return auth;
	}

}
