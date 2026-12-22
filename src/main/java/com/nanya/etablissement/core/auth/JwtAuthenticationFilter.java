package com.nanya.etablissement.core.auth;

import com.nanya.etablissement.core.identity.AccountRepository;
import jakarta.servlet.FilterChain;
import jakarta.servlet.ServletException;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.web.filter.OncePerRequestFilter;

import java.io.IOException;
import java.util.List;

/** Reads "Authorization: Bearer <token>". Registered in SecurityConfig only (not as a servlet filter). */
public class JwtAuthenticationFilter extends OncePerRequestFilter {

    private final JwtService jwt;
    private final AccountRepository accounts;

    public JwtAuthenticationFilter(JwtService jwt, AccountRepository accounts) {
        this.jwt = jwt;
        this.accounts = accounts;
    }

    @Override
    protected void doFilterInternal(HttpServletRequest request, HttpServletResponse response, FilterChain chain)
            throws ServletException, IOException {
        String header = request.getHeader("Authorization");
        if (header != null && header.startsWith("Bearer ")) {
            JwtService.Session session = jwt.session(header.substring(7));
            if (session != null) {
                accounts.findById(session.accountId()).filter(a -> a.isEnabled() && a.getSessionVersion() == session.version()).ifPresent(account -> {
                    if (session.dueForRenewal()) {
                        response.setHeader(JwtService.RENEWED, jwt.issue(account.getId(), account.getSessionVersion(), true));
                    }
                    var principal = AuthenticatedAccount.of(account);
                    var authorities = principal.platformAuthorities();
                    SecurityContextHolder.getContext().setAuthentication(new UsernamePasswordAuthenticationToken(principal, null, authorities));
                });
            }
        }
        chain.doFilter(request, response);
    }
}
