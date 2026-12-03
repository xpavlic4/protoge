package org.springframework.samples.petclinic.cases;

import java.util.Arrays;
import java.util.stream.Stream;

/** Request binding restrictions shared by the controllers that bind domain objects. */
public final class BindingRules {

	/**
	 * Cases, arguments and evaluations carry a {@code User} (often the logged-in one,
	 * whose admin flag grants access), so no request parameter may reach it.
	 */
	private static final String[] USER_FIELDS = { "user", "user.*", "*.user", "*.user.*" };

	private BindingRules() {
	}

	/** The user fields plus any other fields to be disallowed. */
	public static String[] disallowed(String... others) {
		return Stream.concat(Arrays.stream(USER_FIELDS), Arrays.stream(others)).toArray(String[]::new);
	}

}
