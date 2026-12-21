package com.transport.gestiontransport.service.impl;

import com.transport.gestiontransport.config.JwtConfig;
import com.transport.gestiontransport.dto.request.LoginRequest;
import com.transport.gestiontransport.dto.response.LoginResponse;
import com.transport.gestiontransport.entity.Administrateur;
import org.springframework.security.authentication.BadCredentialsException;
import com.transport.gestiontransport.repository.AdministrateurRepository;
import com.transport.gestiontransport.service.AuthService;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;

@Slf4j
@Service
@RequiredArgsConstructor
public class AuthServiceImpl implements AuthService {

    private final AdministrateurRepository administrateurRepository;
    private final PasswordEncoder passwordEncoder;
    private final JwtConfig jwtConfig;

    // Vérifie les identifiants administrateur et prépare la réponse de session.
    @Override
    public LoginResponse login(LoginRequest request) {
        Administrateur admin = administrateurRepository
                .findByEmail(request.getEmail())
                .orElseThrow(() -> new BadCredentialsException("Identifiants invalides."));

        // Regle metier : un administrateur doit fournir un mot de passe valide.
        if (!passwordEncoder.matches(request.getPassword(), admin.getPasswordHash()) || !admin.actif()) {
            throw new BadCredentialsException("Identifiants invalides.");
        }

        String token = jwtConfig.generateToken(
                admin.getEmail(),
                admin.getTypeAdministrateur().name(), admin.getId(), admin.getVersionSession()
        );

        log.info("Administrateur {} connecté avec succès", admin.getEmail());

        return LoginResponse.builder()
                .token(token)
                .email(admin.getEmail())
                .nom(admin.getNom())
                .prenom(admin.getPrenom())
                .role(admin.getTypeAdministrateur())
                .agenceId(admin.getAgence() != null ? admin.getAgence().getId() : null)
                .build();
    }
}
