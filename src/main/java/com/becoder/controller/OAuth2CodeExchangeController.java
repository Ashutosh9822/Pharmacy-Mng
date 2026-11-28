package com.becoder.controller;

import java.util.Optional;

import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.userdetails.UserDetails;
import org.springframework.security.core.userdetails.UserDetailsService;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import com.becoder.dto.OAuth2CodeExchangeRequest;
import com.becoder.dto.OAuth2CodeExchangeResponse;
import com.becoder.entity.User;
import com.becoder.service.JwtService;
import com.becoder.service.OAuth2AuthorizationCodeService;

import jakarta.validation.Valid;

@RestController
@RequestMapping("/api/auth")
public class OAuth2CodeExchangeController {

	private final OAuth2AuthorizationCodeService authorizationCodeService;

	private final UserDetailsService userDetailsService;

	private final JwtService jwtService;

	public OAuth2CodeExchangeController(OAuth2AuthorizationCodeService authorizationCodeService,
			UserDetailsService userDetailsService, JwtService jwtService) {

		this.authorizationCodeService = authorizationCodeService;
		this.userDetailsService = userDetailsService;
		this.jwtService = jwtService;
	}

	@PostMapping("/oauth2/exchange")
	public ResponseEntity<?> exchangeAuthorizationCode(@Valid @RequestBody OAuth2CodeExchangeRequest request) {
		System.out.println(">>> GOOGLE EXCHANGE CONTROLLER REACHED <<<");
		Optional<User> optionalUser = authorizationCodeService.consumeAuthorizationCode(request.getCode());

		if (optionalUser.isEmpty()) {
			return ResponseEntity.status(HttpStatus.UNAUTHORIZED).body("Invalid or expired Google authorization code.");
		}

		User user = optionalUser.get();

		UserDetails userDetails = userDetailsService.loadUserByUsername(user.getEmail());

		String token = jwtService.generateToken(userDetails);
		
		OAuth2CodeExchangeResponse.UserInfo userInfo = new OAuth2CodeExchangeResponse.UserInfo(user.getId(),
				user.getFullName(), user.getEmail(), user.getRole());

		OAuth2CodeExchangeResponse response = new OAuth2CodeExchangeResponse(token, userInfo);

		return ResponseEntity.ok(response);
	}
}
