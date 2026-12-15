package com.nanya.platform.core.auth;

import com.nanya.platform.core.identity.AccountRepository;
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
import java.util.UUID;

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
            UUID id = jwt.accountId(header.substring(7));
            if (id != null) {
                accounts.findById(id).filter(a -> a.isEnabled()).ifPresent(account -> {
                    var principal = AuthenticatedAccount.of(account);
                    var authorities = principal.superAdmin() ? List.of(new SimpleGrantedAuthority("ROLE_SUPER_ADMIN")) : List.<SimpleGrantedAuthority>of();
                    SecurityContextHolder.getContext().setAuthentication(new UsernamePasswordAuthenticationToken(principal, null, authorities));
                });
            }
        }
        chain.doFilter(request, response);
    }
}
