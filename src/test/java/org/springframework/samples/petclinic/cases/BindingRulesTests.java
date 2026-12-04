package org.springframework.samples.petclinic.cases;

import static org.assertj.core.api.Assertions.assertThat;

import java.util.Map;

import org.junit.jupiter.api.Test;
import org.springframework.beans.MutablePropertyValues;
import org.springframework.samples.petclinic.system.User;
import org.springframework.web.bind.WebDataBinder;

/**
 * No controller may let request parameters reach the user attached to a domain object.
 */
class BindingRulesTests {

	private final User user = new User();

	@Test
	void argumentAndCaseBindersOfArgumentsController() {
		ArgumentsController controller = new ArgumentsController(null, null, null);
		Argument argument = argument();
		WebDataBinder argumentBinder = new WebDataBinder(argument, "argument");
		controller.initPetBinder(argumentBinder);
		bindAdmin(argumentBinder, "user.admin", "case.user.admin");

		WebDataBinder caseBinder = new WebDataBinder(argument.getCase(), "case");
		controller.initCaseBinder(caseBinder);
		bindAdmin(caseBinder, "user.admin");
	}

	@Test
	void attackEvaluationAndCaseControllers() {
		WebDataBinder attack = new WebDataBinder(argument(), "attack");
		new AttackController(null, null).setAllowedFields(attack);
		bindAdmin(attack, "user.admin", "case.user.admin");

		Evaluation evaluation = new Evaluation();
		evaluation.setUser(user);
		WebDataBinder evaluationBinder = new WebDataBinder(evaluation, "evaluation");
		new EvaluationController(null).setAllowedFields(evaluationBinder);
		bindAdmin(evaluationBinder, "user.admin");

		WebDataBinder caseBinder = new WebDataBinder(argument().getCase(), "case");
		new CaseController(null, null, null, null, null, null).setAllowedFields(caseBinder);
		bindAdmin(caseBinder, "user.admin");
	}

	private Argument argument() {
		Case aCase = new Case();
		aCase.setUser(user);
		Argument argument = new Argument();
		argument.setCase(aCase);
		argument.setUser(user);
		return argument;
	}

	private void bindAdmin(WebDataBinder binder, String... paths) {
		for (String path : paths) {
			binder.bind(new MutablePropertyValues(Map.of(path, "true")));
			assertThat(user.isAdmin()).as(path).isFalse();
		}
	}

}
