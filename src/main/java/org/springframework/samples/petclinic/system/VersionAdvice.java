package org.springframework.samples.petclinic.system;

import org.springframework.beans.factory.ObjectProvider;
import org.springframework.boot.info.BuildProperties;
import org.springframework.web.bind.annotation.ControllerAdvice;
import org.springframework.web.bind.annotation.ModelAttribute;

/**
 * Exposes the application version to every view so the layout can show it.
 */
@ControllerAdvice
public class VersionAdvice {

	private final String version;

	VersionAdvice(ObjectProvider<BuildProperties> buildProperties) {
		BuildProperties properties = buildProperties.getIfAvailable();
		this.version = properties != null ? properties.getVersion() : null;
	}

	/**
	 * @return the build version, or {@code null} when no build info is on the classpath
	 * (e.g. when running from an IDE)
	 */
	@ModelAttribute("appVersion")
	String appVersion() {
		return version;
	}

}
