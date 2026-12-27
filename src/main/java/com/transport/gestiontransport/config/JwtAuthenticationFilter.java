package com.transport.gestiontransport.config;

import com.transport.gestiontransport.repository.AdministrateurRepository;
import com.transport.gestiontransport.repository.VoyageurRepository;
import com.transport.gestiontransport.entity.Compte;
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

    // Le type signé sélectionne la table. Le compte actif doit encore correspondre au jeton.
    private void authenticate(IdentiteJwt identite) {
        var compte = switch (identite.typeCompte()) {
            case ADMIN -> administrateurRepository.findByEmail(identite.subject())
                    .filter(Compte::actif).map(IdentiteJwt::de);
            case VOYAGEUR -> voyageurRepository.findByMatriculeIgnoreCase(identite.subject())
                    .filter(Compte::actif).map(IdentiteJwt::de);
        };
        compte.filter(identite::equals).ifPresent(this::setAuthentication);
    }

    private void setAuthentication(IdentiteJwt identite) {
        var authorities = List.of(
                new SimpleGrantedAuthority("ROLE_" + identite.typeCompte().name()),
                new SimpleGrantedAuthority("ROLE_" + identite.role()));
        SecurityContextHolder.getContext().setAuthentication(
                UsernamePasswordAuthenticationToken.authenticated(identite.subject(), null, authorities));
    }

    // Revérifie le jeton au retour de l’attente, y compris si la session a été révoquée.
    @Override
    protected boolean shouldNotFilterAsyncDispatch() {
        return false;
    }
}
