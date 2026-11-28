package com.becoder.service;

import org.springframework.security.oauth2.client.userinfo.DefaultOAuth2UserService;
import org.springframework.security.oauth2.client.userinfo.OAuth2UserRequest;
import org.springframework.security.oauth2.core.OAuth2AuthenticationException;
import org.springframework.security.oauth2.core.OAuth2Error;
import org.springframework.security.oauth2.core.user.OAuth2User;
import org.springframework.stereotype.Service;

@Service
public class CustomOAuth2UserService extends DefaultOAuth2UserService {

	@Override
	public OAuth2User loadUser(OAuth2UserRequest userRequest) throws OAuth2AuthenticationException {

		OAuth2User oauth2User = super.loadUser(userRequest);

		Boolean emailVerified = oauth2User.getAttribute("email_verified");

		if (!Boolean.TRUE.equals(emailVerified)) {
			throw new OAuth2AuthenticationException(new OAuth2Error("email_not_verified"),
					"Google email is not verified");
		}

		String email = oauth2User.getAttribute("email");

		if (email == null || email.isBlank()) {
			throw new OAuth2AuthenticationException(new OAuth2Error("email_missing"),
					"Google account does not provide an email address");
		}

		return oauth2User;
	}
}
