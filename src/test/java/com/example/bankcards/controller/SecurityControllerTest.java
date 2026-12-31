package com.example.bankcards.controller;

import com.example.bankcards.entity.User;
import com.example.bankcards.security.JWT;
import com.example.bankcards.security.UserDetailsImpl;
import com.example.bankcards.service.UserService;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.http.MediaType;
import org.springframework.security.authentication.BadCredentialsException;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.security.authentication.AuthenticationManager;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.cookie;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@ExtendWith(MockitoExtension.class)
class SecurityControllerTest {

    @Mock
    private UserService userService;
    @Mock
    private JWT jwt;
    @Mock
    private PasswordEncoder passwordEncoder;
    @Mock
    private AuthenticationManager authenticationManager;

    private MockMvc mockMvc;

    @BeforeEach
    void setUp() {
        SecurityController controller =
                new SecurityController(userService, jwt, passwordEncoder, authenticationManager);
        mockMvc = MockMvcBuilders.standaloneSetup(controller).build();
    }

    @AfterEach
    void clearContext() {
        SecurityContextHolder.clearContext();
    }

    @Test
    void signUpRejectsExistingEmail() throws Exception {
        when(userService.existsByEmail("ivan@example.com")).thenReturn(true);

        mockMvc.perform(post("/auth/signUp")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"name\":\"ivan\",\"email\":\"ivan@example.com\",\"password\":\"secret\"}"))
                .andExpect(status().isBadRequest())
                .andExpect(content().string("Email already exists"));

        verify(userService, never()).addUser(any());
    }

    @Test
    void signUpCreatesUserWithHashedPasswordAndUserRole() throws Exception {
        when(userService.existsByEmail("ivan@example.com")).thenReturn(false);
        when(passwordEncoder.encode("secret")).thenReturn("hashed");
        when(userService.addUser(any(User.class))).thenAnswer(invocation -> invocation.getArgument(0));

        mockMvc.perform(post("/auth/signUp")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"name\":\"ivan\",\"email\":\"ivan@example.com\",\"password\":\"secret\"}"))
                .andExpect(status().isCreated());

        ArgumentCaptor<User> captor = ArgumentCaptor.forClass(User.class);
        verify(userService).addUser(captor.capture());
        User saved = captor.getValue();
        assertThat(saved.getName()).isEqualTo("ivan");
        assertThat(saved.getEmail()).isEqualTo("ivan@example.com");
        assertThat(saved.getPassword()).isEqualTo("hashed");
        assertThat(saved.getRoleId()).isEqualTo(1);
    }

    @Test
    void signInStoresJwtCookie() throws Exception {
        UserDetailsImpl principal =
                new UserDetailsImpl(7L, "ivan", "ivan@example.com", "hashed", 1);
        Authentication authentication =
                new UsernamePasswordAuthenticationToken(principal, null, principal.getAuthorities());
        when(authenticationManager.authenticate(any(Authentication.class))).thenReturn(authentication);
        when(jwt.generateToken(authentication)).thenReturn("signed-token");
        when(jwt.getLifeTime()).thenReturn(7200);

        mockMvc.perform(post("/auth/signIn")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"username\":\"ivan\",\"password\":\"secret\"}"))
                .andExpect(status().isOk())
                .andExpect(cookie().value("JWT", "signed-token"))
                .andExpect(cookie().maxAge("JWT", 7200))
                .andExpect(cookie().path("JWT", "/"));
    }

    @Test
    void signInReturnsUnauthorizedOnBadCredentials() throws Exception {
        when(authenticationManager.authenticate(any(Authentication.class)))
                .thenThrow(new BadCredentialsException("bad credentials"));

        mockMvc.perform(post("/auth/signIn")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"username\":\"ivan\",\"password\":\"wrong\"}"))
                .andExpect(status().isUnauthorized())
                .andExpect(cookie().doesNotExist("JWT"));

        verify(jwt, never()).generateToken(any());
    }
}
