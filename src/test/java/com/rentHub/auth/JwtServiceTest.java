package com.rentHub.auth;

import com.rentHub.auth.security.JwtService;
import io.jsonwebtoken.JwtException;
import org.junit.jupiter.api.Test;
import org.springframework.security.core.userdetails.User;
import org.springframework.security.core.userdetails.UserDetails;

import java.util.Base64;

import static org.junit.jupiter.api.Assertions.*;

class JwtServiceTest {

    private static final String SECRET = "a-test-secret-with-more-than-32-characters";
    private final JwtService jwt = new JwtService(SECRET, 60_000);

    private static UserDetails user(String email, String passwordHash) {
        return User.withUsername(email).password(passwordHash).roles("STUDENT").build();
    }

    @Test
    void token_belongsToItsOwner() {
        var claims = jwt.parse(jwt.generateToken(user("a@t.np", "hash")));
        assertTrue(jwt.belongsTo(claims, user("a@t.np", "hash")));
        assertFalse(jwt.belongsTo(claims, user("b@t.np", "hash")));
    }

    @Test
    void newPassword_endsOlderSessions() {
        var claims = jwt.parse(jwt.generateToken(user("a@t.np", "old")));
        assertFalse(jwt.belongsTo(claims, user("a@t.np", "new")));
    }

    @Test
    void forgedOrExpiredTokens_areRejected() {
        String otherKey = new JwtService("another-secret-with-more-than-32-characters", 60_000)
                .generateToken(user("a@t.np", "hash"));
        String unsigned = encode("{\"alg\":\"none\"}") + "." + encode("{\"sub\":\"a@t.np\"}") + ".";
        String expired = new JwtService(SECRET, -1_000).generateToken(user("a@t.np", "hash"));
        assertThrows(JwtException.class, () -> jwt.parse(otherKey));
        assertThrows(JwtException.class, () -> jwt.parse(unsigned));
        assertThrows(JwtException.class, () -> jwt.parse(expired));
    }

    private static String encode(String json) {
        return Base64.getUrlEncoder().withoutPadding().encodeToString(json.getBytes());
    }
}
