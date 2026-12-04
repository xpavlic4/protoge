package org.springframework.samples.petclinic.config;

import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.samples.petclinic.cases.CaseRepository;
import org.springframework.samples.petclinic.cases.CaseRoleRepository;
import org.springframework.samples.petclinic.system.CustomUserPrincipal;
import org.springframework.security.core.Authentication;
import org.springframework.stereotype.Component;

@Component
public class CaseSecurity {

	@Autowired
	private CaseRoleRepository caseRoleRepository;

	@Autowired
	private CaseRepository caseRepository;

	/**
	 * True when the user created the case (may edit it and manage parties).
	 */
	public boolean checkCaseOwner(Integer caseId, Authentication authentication) {
		Long userId = userIdOf(authentication);
		return userId != null && caseRepository.findById(caseId)
			.map(c -> c.getUser() != null && userId.equals(c.getUser().getId()))
			.orElse(false);
	}

	/**
	 * True when the user has any role (judge, plaintiff, defendant) in the case.
	 */
	public boolean checkCaseAccess(Integer caseId, Authentication authentication) {
		return roleOf(caseId, authentication) != null;
	}

	/**
	 * True when the user may read the case: any role in it, or an admin. Use only for
	 * read-only handlers; changes need {@link #checkCaseAccess} or
	 * {@link #checkCaseOwner}.
	 */
	public boolean checkCaseView(Integer caseId, Authentication authentication) {
		return isAdmin(authentication) || checkCaseAccess(caseId, authentication);
	}

	private static boolean isAdmin(Authentication authentication) {
		return userIdOf(authentication) != null
				&& ((CustomUserPrincipal) authentication.getPrincipal()).getUser().isAdmin();
	}

	private String roleOf(Integer caseId, Authentication authentication) {
		Long userId = userIdOf(authentication);
		if (userId == null) {
			return null;
		}
		return caseRoleRepository.findByCaseIdAndUserId(caseId, userId).map(r -> r.getRole().getName()).orElse(null);
	}

	private static Long userIdOf(Authentication authentication) {
		if (authentication == null || !authentication.isAuthenticated()
				|| !(authentication.getPrincipal() instanceof CustomUserPrincipal principal)) {
			return null;
		}
		return principal.getUser().getId();
	}

}
