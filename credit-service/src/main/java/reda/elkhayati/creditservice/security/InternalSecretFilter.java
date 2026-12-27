package reda.elkhayati.creditservice.security;

import jakarta.servlet.FilterChain;
import jakarta.servlet.ServletException;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import org.springframework.web.filter.OncePerRequestFilter;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;

/** N'autorise que les appels du chatbot, authentifiés par le secret inter-services. */
class InternalSecretFilter extends OncePerRequestFilter {

    static final String HEADER = "X-Internal-Secret";

    private final byte[] expectedSecret;

    InternalSecretFilter(String expectedSecret) {
        if (expectedSecret == null || expectedSecret.isBlank()) {
            throw new IllegalStateException("ebank.internal.secret (INTERNAL_SERVICE_SECRET) doit être renseigné.");
        }
        this.expectedSecret = expectedSecret.getBytes(StandardCharsets.UTF_8);
    }

    @Override
    protected void doFilterInternal(HttpServletRequest request, HttpServletResponse response, FilterChain chain)
            throws ServletException, IOException {
        String secret = request.getHeader(HEADER);
        if (secret == null || !MessageDigest.isEqual(expectedSecret, secret.getBytes(StandardCharsets.UTF_8))) {
            response.setStatus(HttpServletResponse.SC_UNAUTHORIZED);
            return;
        }
        chain.doFilter(request, response);
    }
}
