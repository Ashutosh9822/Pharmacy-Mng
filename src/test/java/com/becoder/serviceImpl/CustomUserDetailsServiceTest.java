package com.becoder.serviceImpl;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;

import java.util.Optional;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.security.authentication.DisabledException;
import org.springframework.security.core.userdetails.UserDetails;
import org.springframework.security.core.userdetails.UsernameNotFoundException;
import com.becoder.entity.User;
import com.becoder.repository.UserRepository;

@ExtendWith(MockitoExtension.class)
class CustomUserDetailsServiceTest {

	@Mock
	private UserRepository userRepository;

	@InjectMocks
	private CustomUserDetailsService customUserDetailsService;

	@Test
	void loadUserByUsername_ShouldReturnUserDetailsForActiveVerifiedUser() {

		com.becoder.entity.User appUser = new com.becoder.entity.User();

		appUser.setEmail("owner@example.com");
		appUser.setPassword("encoded-password");
		appUser.setRole("ADMIN");
		appUser.setActive(true);
		appUser.setEmailVerified(true);

		when(userRepository.findByEmailIgnoreCase("owner@example.com")).thenReturn(Optional.of(appUser));

		UserDetails userDetails = customUserDetailsService.loadUserByUsername("owner@example.com");

		assertNotNull(userDetails);

		assertEquals("owner@example.com", userDetails.getUsername());

		assertEquals("encoded-password", userDetails.getPassword());

		assertTrue(userDetails.isEnabled());

		assertTrue(userDetails.getAuthorities().stream()
				.anyMatch(authority -> authority.getAuthority().equals("ROLE_ADMIN")));

		verify(userRepository).findByEmailIgnoreCase("owner@example.com");
	}

	@Test
	void loadUserByUsername_ShouldThrowExceptionForUnknownEmail() {

		String email = "unknown@example.com";

		when(userRepository.findByEmailIgnoreCase(email)).thenReturn(Optional.empty());

		UsernameNotFoundException exception = assertThrows(UsernameNotFoundException.class,
				() -> customUserDetailsService.loadUserByUsername(email));

		assertEquals("No account found with email: " + email, exception.getMessage());

		verify(userRepository).findByEmailIgnoreCase(email);
	}

	@Test
	void loadUserByUsername_ShouldRejectInactiveUser() {

		String email = "owner@example.com";

		com.becoder.entity.User appUser = new com.becoder.entity.User();

		appUser.setEmail(email);
		appUser.setPassword("encoded-password");
		appUser.setRole("ADMIN");
		appUser.setActive(false);
		appUser.setEmailVerified(true);

		when(userRepository.findByEmailIgnoreCase(email)).thenReturn(Optional.of(appUser));

		DisabledException exception = assertThrows(DisabledException.class,
				() -> customUserDetailsService.loadUserByUsername(email));

		assertEquals("This account is disabled", exception.getMessage());

		verify(userRepository).findByEmailIgnoreCase(email);
	}

	@Test
	void loadUserByUsername_ShouldRejectUnverifiedEmail() {

		String email = "owner@example.com";

		User appUser = new User();

		appUser.setEmail(email);
		appUser.setPassword("encoded-password");
		appUser.setRole("ADMIN");
		appUser.setActive(true);
		appUser.setEmailVerified(false);

		when(userRepository.findByEmailIgnoreCase(email)).thenReturn(Optional.of(appUser));

		DisabledException exception = assertThrows(DisabledException.class,
				() -> customUserDetailsService.loadUserByUsername(email));

		assertEquals("Please verify your email before logging in", exception.getMessage());

		verify(userRepository).findByEmailIgnoreCase(email);
	}

	
	
}
