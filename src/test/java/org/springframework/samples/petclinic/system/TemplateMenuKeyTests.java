package org.springframework.samples.petclinic.system;

import static org.assertj.core.api.Assertions.assertThat;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import java.util.stream.Stream;

import org.junit.jupiter.api.Test;

/**
 * Every page names the nav entry it highlights. Keys must match a menu entry in the
 * layout; a leftover PetClinic key such as 'owners' would highlight nothing.
 */
class TemplateMenuKeyTests {

	private static final Path TEMPLATES = Path.of("src/main/resources/templates");

	@Test
	void pagesUseKnownMenuKeys() throws IOException {
		// the keys the menu entries in the layout are registered under
		List<String> menuKeys = new java.util.ArrayList<>();
		var entry = java.util.regex.Pattern.compile("menuItem \\('[^']*','([^']*)'")
			.matcher(Files.readString(TEMPLATES.resolve("fragments/layout.html")));
		while (entry.find()) {
			menuKeys.add(entry.group(1));
		}
		assertThat(menuKeys).contains("cases", "home");

		try (Stream<Path> files = Files.walk(TEMPLATES)) {
			List<Path> pages = files.filter(f -> f.toString().endsWith(".html")).toList();
			for (Path page : pages) {
				String html = Files.readString(page);
				var matcher = java.util.regex.Pattern.compile("layout \\(~\\{::body\\},\\s*'([^']*)'\\)").matcher(html);
				while (matcher.find()) {
					assertThat(menuKeys).as("menu key in %s", page).contains(matcher.group(1));
				}
			}
		}
	}

}
