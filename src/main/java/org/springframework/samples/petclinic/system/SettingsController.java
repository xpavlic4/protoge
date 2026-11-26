package org.springframework.samples.petclinic.system;

import java.util.List;
import java.util.Locale;

import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.server.ResponseStatusException;
import org.springframework.web.servlet.LocaleResolver;
import org.springframework.web.servlet.mvc.support.RedirectAttributes;

import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;

/**
 * Per-user settings. Currently only the language, which is stored on the user by
 * {@link UserLocaleResolver}.
 */
@Controller
class SettingsController {

	static final List<String> LANGUAGES = List.of("en", "cs");

	private final LocaleResolver localeResolver;

	SettingsController(LocaleResolver localeResolver) {
		this.localeResolver = localeResolver;
	}

	@GetMapping("/settings")
	String showSettings(HttpServletRequest request, Model model) {
		model.addAttribute("language", localeResolver.resolveLocale(request).getLanguage());
		model.addAttribute("languages", LANGUAGES);
		return "settings";
	}

	@PostMapping("/settings")
	String saveSettings(@RequestParam String language, HttpServletRequest request, HttpServletResponse response,
			RedirectAttributes redirectAttributes) {
		if (!LANGUAGES.contains(language)) {
			throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Unsupported language");
		}
		localeResolver.setLocale(request, response, Locale.forLanguageTag(language));
		redirectAttributes.addFlashAttribute("saved", true);
		return "redirect:/settings";
	}

}
