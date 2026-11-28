package com.becoder.config;

import java.io.IOException;
import java.net.URLEncoder;
import java.nio.charset.StandardCharsets;
import java.util.Optional;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.security.core.Authentication;
import org.springframework.security.web.authentication.AuthenticationSuccessHandler;
import org.springframework.security.oauth2.client.authentication.OAuth2AuthenticationToken;
import org.springframework.security.oauth2.core.user.OAuth2User;
import org.springframework.stereotype.Component;
import org.springframework.util.StringUtils;

import com.becoder.entity.User;
import com.becoder.repository.UserRepository;
import com.becoder.service.OAuth2AuthorizationCodeService;

import jakarta.servlet.ServletException;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;

@Component
public class OAuth2LoginSuccessHandler implements AuthenticationSuccessHandler {

	private final UserRepository userRepository;

	private final OAuth2AuthorizationCodeService authorizationCodeService;

	private final String frontendUrl;

	public OAuth2LoginSuccessHandler(UserRepository userRepository,
			OAuth2AuthorizationCodeService authorizationCodeService,
			@Value("${app.frontend-url:http://localhost:3000}") String frontendUrl) {

		this.userRepository = userRepository;
		this.authorizationCodeService = authorizationCodeService;
		this.frontendUrl = frontendUrl.replaceAll("/+$", "");
	}

	@Override
	public void onAuthenticationSuccess(HttpServletRequest request, HttpServletResponse response,
			Authentication authentication) throws IOException, ServletException {

		OAuth2AuthenticationToken oauthToken = (OAuth2AuthenticationToken) authentication;

		OAuth2User oauth2User = oauthToken.getPrincipal();

		String email = oauth2User.getAttribute("email");

		if (!StringUtils.hasText(email)) {
			redirectWithError(response, "Google account email is unavailable.");
			return;
		}

		Optional<User> optionalUser = userRepository.findByEmailIgnoreCase(email);

		if (optionalUser.isEmpty()) {
			redirectWithError(response,
					"No account exists with this Google email. Please register your pharmacy first.");
			return;
		}

		User user = optionalUser.get();

		if (!user.isActive() || !user.isEmailVerified()) {
			redirectWithError(response,
					"Your account is inactive or your email is not verified. Please contact your pharmacy administrator.");
			return;
		}

		// Generate a temporary, single-use authorization code.
		String authorizationCode = authorizationCodeService.generateAuthorizationCode(user);

		// Send only the temporary code to React, never the JWT.
		String redirectUrl = frontendUrl + "/oauth2/callback?code="+ URLEncoder.encode(authorizationCode, StandardCharsets.UTF_8);

		response.sendRedirect(redirectUrl);
	}

	private void redirectWithError(HttpServletResponse response, String message) throws IOException {
		String encodedMessage = URLEncoder.encode(message, StandardCharsets.UTF_8);
		response.sendRedirect(frontendUrl + "/oauth2/callback?error=" + encodedMessage);
	}
}
