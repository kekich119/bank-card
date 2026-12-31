package com.example.bankcards.security;

import io.jsonwebtoken.ExpiredJwtException;
import io.jsonwebtoken.JwtException;
import jakarta.servlet.http.Cookie;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.mock.web.MockHttpServletRequest;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.Authentication;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

class JwtTest {

    private static final String SECRET =
            "2d5c19105c36aa0523beaefe1387b0d586a59bbff3d3436791221071ab6e6dbe";
    private static final String OTHER_SECRET =
            "aaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaa";

    private JWT jwt;

    @BeforeEach
    void setUp() {
        jwt = newJwt(SECRET, 3_600_000);
    }

    private static JWT newJwt(String secret, int lifeTime) {
        JWT instance = new JWT();
        instance.setSecret(secret);
        instance.setLifeTime(lifeTime);
        return instance;
    }

    private static Authentication authentication(UserDetailsImpl principal) {
        return new UsernamePasswordAuthenticationToken(principal, null, principal.getAuthorities());
    }

    @Test
    void generateTokenStoresSubjectAndEmail() {
        UserDetailsImpl principal = new UserDetailsImpl(7L, "ivan", "ivan@example.com", "hash", 1);

        String token = jwt.generateToken(authentication(principal));

        assertThat(token).isNotBlank();
        assertThat(jwt.getNameFromToken(token)).isEqualTo("ivan");
        assertThat(jwt.getEmailFromToken(token)).isEqualTo("ivan@example.com");
    }

    @Test
    void expiredTokenIsRejected() {
        JWT expired = newJwt(SECRET, -60_000);
        UserDetailsImpl principal = new UserDetailsImpl(7L, "ivan", "ivan@example.com", "hash", 1);
        String token = expired.generateToken(authentication(principal));

        assertThatThrownBy(() -> jwt.getNameFromToken(token))
                .isInstanceOf(ExpiredJwtException.class);
    }

    @Test
    void tokenSignedWithAnotherKeyIsRejected() {
        JWT foreign = newJwt(OTHER_SECRET, 3_600_000);
        UserDetailsImpl principal = new UserDetailsImpl(7L, "ivan", "ivan@example.com", "hash", 1);
        String token = foreign.generateToken(authentication(principal));

        assertThatThrownBy(() -> jwt.getNameFromToken(token))
                .isInstanceOf(JwtException.class);
    }

    @Test
    void tamperedSignatureIsRejected() {
        UserDetailsImpl principal = new UserDetailsImpl(7L, "ivan", "ivan@example.com", "hash", 1);
        String token = jwt.generateToken(authentication(principal));
        String[] parts = token.split("\\.");
        char first = parts[2].charAt(0);
        char flipped = first == 'A' ? 'B' : 'A';
        String tampered = parts[0] + "." + parts[1] + "." + flipped + parts[2].substring(1);

        assertThatThrownBy(() -> jwt.getNameFromToken(tampered))
                .isInstanceOf(JwtException.class);
    }

    @Test
    void getTokenReadsJwtCookie() {
        MockHttpServletRequest request = new MockHttpServletRequest();
        request.setCookies(new Cookie("other", "x"), new Cookie("JWT", "token-value"));

        assertThat(jwt.getToken(request)).isEqualTo("token-value");
    }

    @Test
    void getTokenReturnsNullWithoutJwtCookie() {
        MockHttpServletRequest request = new MockHttpServletRequest();
        assertThat(jwt.getToken(request)).isNull();

        request.setCookies(new Cookie("other", "x"));
        assertThat(jwt.getToken(request)).isNull();
    }
}
