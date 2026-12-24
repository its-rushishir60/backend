package com.clienttrack.security;

import com.clienttrack.auth.repository.AdminRepository;
import jakarta.servlet.FilterChain;
import jakarta.servlet.ServletException;
import jakarta.servlet.http.Cookie;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.authority.AuthorityUtils;
import org.springframework.security.core.context.SecurityContext;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.security.oauth2.jwt.JwtException;
import org.springframework.web.filter.OncePerRequestFilter;

import java.io.IOException;

/** Signs the request in when its cookie holds a current token. Otherwise leaves it anonymous. */
public class JwtCookieFilter extends OncePerRequestFilter {

    private final JwtService jwt;
    private final AdminRepository admins;

    public JwtCookieFilter(JwtService jwt, AdminRepository admins) {
        this.jwt = jwt;
        this.admins = admins;
    }

    @Override
    protected void doFilterInternal(HttpServletRequest request, HttpServletResponse response, FilterChain chain)
            throws ServletException, IOException {
        String token = token(request);
        if (token != null) {
            authenticate(token);
        }
        chain.doFilter(request, response);
    }

    private void authenticate(String token) {
        try {
            Jwt parsed = jwt.parse(token);
            Number version = parsed.getClaim("ver");
            admins.findById(Long.valueOf(parsed.getSubject()))
                    // Logout and password changes raise the version, which retires older tokens.
                    .filter(admin -> version != null && version.intValue() == admin.getTokenVersion())
                    .ifPresent(admin -> {
                        SecurityContext context = SecurityContextHolder.createEmptyContext();
                        context.setAuthentication(UsernamePasswordAuthenticationToken.authenticated(
                                new AdminPrincipal(admin.getId(), admin.getEmail(), admin.getName()),
                                null,
                                AuthorityUtils.createAuthorityList("ROLE_ADMIN")));
                        SecurityContextHolder.setContext(context);
                    });
        } catch (JwtException ex) {
            logger.debug("Rejected token: " + ex.getMessage());
        }
    }

    private static String token(HttpServletRequest request) {
        if (request.getCookies() == null) {
            return null;
        }
        for (Cookie cookie : request.getCookies()) {
            if (AuthCookie.NAME.equals(cookie.getName())) {
                return cookie.getValue();
            }
        }
        return null;
    }
}
