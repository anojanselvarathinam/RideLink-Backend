package com.ridelink.ride_management_service.config;

import java.awt.Desktop;
import java.net.URI;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.boot.context.event.ApplicationReadyEvent;
import org.springframework.context.event.EventListener;
import org.springframework.core.env.Environment;
import org.springframework.stereotype.Component;

/**
 * Developer convenience (mirrors account-service's SwaggerBrowserLauncher):
 * opens the Swagger UI in the default browser as soon as the service has
 * finished starting, at http://localhost:&lt;port&gt;/swagger-ui.html.
 *
 * Enabled only when the {@code ridelink.swagger.auto-open} property is true
 * and a real web server is running, so {@code mvn test} and CI never open a
 * browser window.
 */
@Component
public class SwaggerBrowserLauncher {

	private static final Logger log = LoggerFactory.getLogger(SwaggerBrowserLauncher.class);

	private final Environment environment;

	public SwaggerBrowserLauncher(Environment environment) {
		this.environment = environment;
	}

	@EventListener(ApplicationReadyEvent.class)
	public void openSwaggerUi() {
		boolean enabled = Boolean.parseBoolean(environment.getProperty("ridelink.swagger.auto-open", "false"));
		String port = environment.getProperty("local.server.port");
		if (!enabled || port == null) {
			return;
		}
		String url = "http://localhost:" + port + "/swagger-ui.html";
		if (openInBrowser(url)) {
			log.info("Swagger UI opened in the default browser: {}", url);
		} else {
			log.warn("Could not open the browser automatically. Open {} manually.", url);
		}
	}

	private boolean openInBrowser(String url) {
		try {
			new ProcessBuilder("explorer.exe", url).start();
			return true;
		} catch (Exception ex) {
			log.debug("explorer.exe could not open {}: {}", url, ex.toString());
		}
		try {
			Desktop.getDesktop().browse(URI.create(url));
			return true;
		} catch (Exception ex) {
			log.debug("Desktop.browse could not open {}: {}", url, ex.toString());
			return false;
		}
	}
}
