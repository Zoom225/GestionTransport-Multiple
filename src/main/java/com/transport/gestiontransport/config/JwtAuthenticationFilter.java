package com.transport.gestiontransport.config;

import com.transport.gestiontransport.repository.AdministrateurRepository;
import com.transport.gestiontransport.repository.VoyageurRepository;
import io.jsonwebtoken.Claims;
import jakarta.servlet.FilterChain;
import jakarta.servlet.ServletException;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import lombok.NonNull;
import lombok.RequiredArgsConstructor;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.stereotype.Component;
import org.springframework.web.filter.OncePerRequestFilter;

import java.io.IOException;
import java.util.List;

@Component
@RequiredArgsConstructor
public class JwtAuthenticationFilter extends OncePerRequestFilter {

    private final JwtConfig jwtConfig;
    private final AdministrateurRepository administrateurRepository;
    private final VoyageurRepository voyageurRepository;

    // Examine le jeton de la requête avant de transmettre le contrôle à Spring Security.
    @Override
    protected void doFilterInternal(
            HttpServletRequest request,
            @NonNull HttpServletResponse response,
            @NonNull FilterChain filterChain) throws ServletException, IOException {
        String authHeader = request.getHeader("Authorization");
        if (authHeader != null && authHeader.startsWith("Bearer ")) {
            jwtConfig.readVerifiedClaims(authHeader.substring(7)).ifPresent(this::authenticate);
        }
        filterChain.doFilter(request, response);
    }

    private boolean sessionValide(Claims claims, com.transport.gestiontransport.entity.Compte compte) {
        return compte.actif()
                && compte.getId().equals(claims.get("compteId", Long.class))
                && Long.valueOf(compte.getVersionSession()).equals(claims.get("versionSession", Long.class));
    }

    private void authenticate(Claims claims) {
        String subject = claims.getSubject();
        String role = claims.get("role", String.class);
        if (subject.contains("@")) {
            administrateurRepository.findByEmail(subject)
                    .filter(admin -> sessionValide(claims, admin) && admin.getTypeAdministrateur().name().equals(role))
                    .ifPresent(admin -> setAuthentication(subject, "ADMIN", role));
            return;
        }
        voyageurRepository.findByMatriculeIgnoreCase(subject)
                .filter(voyageur -> sessionValide(claims, voyageur) && voyageur.getTypeVoyageur().name().equals(role))
                .ifPresent(voyageur -> setAuthentication(subject, "VOYAGEUR", role));
    }

    private void setAuthentication(String subject, String accountRole, String domainRole) {
        var authorities = List.of(
                new SimpleGrantedAuthority("ROLE_" + accountRole),
                new SimpleGrantedAuthority("ROLE_" + domainRole));
        SecurityContextHolder.getContext().setAuthentication(
                UsernamePasswordAuthenticationToken.authenticated(subject, null, authorities));
    }

    // Revérifie le jeton au retour de l’attente, y compris si la session a été révoquée.
    @Override
    protected boolean shouldNotFilterAsyncDispatch() {
        return false;
    }
}
