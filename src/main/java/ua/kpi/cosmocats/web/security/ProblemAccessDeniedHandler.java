package ua.kpi.cosmocats.web.security;

import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import java.io.IOException;
import org.springframework.http.HttpStatus;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.security.web.access.AccessDeniedHandler;
import ua.kpi.cosmocats.web.exception.ProblemType;

/**
 * Answers an authenticated caller that may not use a resource with 403 and a {@code forbidden}
 * problem detail.
 */
public class ProblemAccessDeniedHandler implements AccessDeniedHandler {

    static final String DETAIL = "You are not allowed to access this resource.";

    private final ProblemResponseWriter writer;

    public ProblemAccessDeniedHandler(ProblemResponseWriter writer) {
        this.writer = writer;
    }

    @Override
    public void handle(HttpServletRequest request, HttpServletResponse response,
                       AccessDeniedException exception) throws IOException {
        writer.write(request, response, ProblemType.FORBIDDEN, HttpStatus.FORBIDDEN, DETAIL);
    }
}
