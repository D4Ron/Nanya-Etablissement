package com.nanya.etablissement.core.org;

import com.nanya.etablissement.core.common.ApiError;
import jakarta.servlet.FilterChain;
import jakarta.servlet.ServletException;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import org.springframework.http.MediaType;
import org.springframework.web.filter.OncePerRequestFilter;
import tools.jackson.databind.ObjectMapper;

import java.io.IOException;
import java.time.Instant;
import java.util.List;

/** Without the learning platform in this installation, its endpoints do not exist (404). */
public class EditionFilter extends OncePerRequestFilter {

    static final List<String> LEARNING_PLATFORM = List.of(
            "/api/learning", "/api/tutor", "/api/commerce", "/api/public/offers", "/api/admin/offers", "/api/admin/commerce",
            "/api/langues", "/api/success", "/api/university-online", "/api/family", "/api/auth/signup/learner",
            "/api/certificates", "/api/public/certificates");

    private final Installation installation;
    private final ObjectMapper json;

    public EditionFilter(Installation installation, ObjectMapper json) {
        this.installation = installation;
        this.json = json;
    }

    @Override
    protected void doFilterInternal(HttpServletRequest request, HttpServletResponse response, FilterChain chain)
            throws ServletException, IOException {
        String path = request.getRequestURI().substring(request.getContextPath().length());
        if (!installation.learningPlatform() && LEARNING_PLATFORM.stream().anyMatch(p -> path.equals(p) || path.startsWith(p + "/"))) {
            response.setStatus(404);
            response.setContentType(MediaType.APPLICATION_JSON_VALUE);
            response.setCharacterEncoding("UTF-8");
            json.writeValue(response.getOutputStream(), new ApiError(Instant.now(), 404, "Not Found", "Introuvable", path, null));
            return;
        }
        chain.doFilter(request, response);
    }
}
