package org.springframework.samples.petclinic.cases;

import static org.assertj.core.api.Assertions.assertThat;

import org.junit.jupiter.api.Test;

class ArgumentPathTests {

	private final Case aCase = new Case();

	@Test
	void leadsFromTheRootArgumentToTheAttack() {
		Argument root = argument(10, null);
		Argument attack = argument(11, 10);
		Argument counter = argument(12, 11);

		assertThat(aCase.getArgumentPath(12)).containsExactly(root, attack, counter);
		assertThat(aCase.getArgumentPath(10)).containsExactly(root);
	}

	@Test
	void isEmptyForAnUnknownOrNewArgument() {
		argument(10, null);

		assertThat(aCase.getArgumentPath(99)).isEmpty();
		assertThat(aCase.getArgumentPath(null)).isEmpty();
	}

	@Test
	void stopsOnACycleOfParents() {
		argument(10, 11);
		argument(11, 10);

		assertThat(aCase.getArgumentPath(10)).hasSize(2);
	}

	private Argument argument(int id, Integer parentId) {
		Argument argument = new Argument();
		argument.setId(id);
		argument.setParentId(parentId);
		aCase.addArgument(argument);
		return argument;
	}

}
