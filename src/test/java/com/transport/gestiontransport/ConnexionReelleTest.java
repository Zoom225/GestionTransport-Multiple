package com.transport.gestiontransport;

import com.fasterxml.jackson.databind.JsonNode;
import com.transport.gestiontransport.entity.Administrateur;
import com.transport.gestiontransport.entity.Voyageur;
import com.transport.gestiontransport.entity.enums.TypeAdministrateur;
import com.transport.gestiontransport.entity.enums.TypeVoyageur;
import com.transport.gestiontransport.repository.AdministrateurRepository;
import com.transport.gestiontransport.repository.VoyageurRepository;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.web.client.TestRestTemplate;
import org.springframework.http.HttpEntity;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpMethod;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.crypto.password.PasswordEncoder;

import java.math.BigDecimal;
import java.util.Map;

import static org.assertj.core.api.Assertions.assertThat;

@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT)
class ConnexionReelleTest {
    private static final String ADMIN = "administration-validation@example.test";
    private static final String VOYAGEUR = "VALIDATION-CONNEXION";
    private static final String MOT_DE_PASSE = "Fixture-Connexion-2026";

    @Autowired
    TestRestTemplate http;
    @Autowired
    PasswordEncoder passwordEncoder;
    @Autowired
    AdministrateurRepository administrateurs;
    @Autowired
    VoyageurRepository voyageurs;

    @BeforeEach
    void creerLesComptesDeTest() {
        String hash = passwordEncoder.encode(MOT_DE_PASSE);
        administrateurs.saveAndFlush(Administrateur.builder()
                .matricule("ADMIN-VALIDATION").nom("Validation").prenom("Administration")
                .email(ADMIN).typeAdministrateur(TypeAdministrateur.GLOBAL).passwordHash(hash).build());
        voyageurs.saveAndFlush(Voyageur.builder()
                .matricule(VOYAGEUR).nom("Validation").prenom("Voyageur")
                .solde(BigDecimal.ZERO).typeVoyageur(TypeVoyageur.GLOBAL).passwordHash(hash).build());
    }

    @AfterEach
    void supprimerLesComptesDeTest() {
        administrateurs.findByEmail(ADMIN).ifPresent(administrateurs::delete);
        voyageurs.findByMatriculeIgnoreCase(VOYAGEUR).ifPresent(voyageurs::delete);
    }

    @Test
    void connexionAdministrateurVerifieBcryptEtDonneLePerimetreAdministrateur() throws Exception {
        var refus = connexion("/api/auth/login", "email", ADMIN, "mot-invalide");
        assertThat(refus.getStatusCode()).isEqualTo(HttpStatus.UNAUTHORIZED);
        assertThat(refus.getBody().has("token")).isFalse();
        var session = connexion("/api/auth/login", "email", ADMIN, MOT_DE_PASSE);
        String jeton = jeton(session);
        assertThat(session.getBody().path("role").asText()).isEqualTo("GLOBAL");
        assertThat(get("/api/voyageurs", jeton).getStatusCode()).isEqualTo(HttpStatus.OK);
        assertThat(get("/api/voyageurs/me", jeton).getStatusCode()).isEqualTo(HttpStatus.FORBIDDEN);
    }

    @Test
    void connexionVoyageurVerifieBcryptEtDonneAccesAuProfilPersonnel() throws Exception {
        var refus = connexion("/api/voyageurs/login", "matricule", VOYAGEUR, "mot-invalide");
        assertThat(refus.getStatusCode()).isEqualTo(HttpStatus.UNAUTHORIZED);
        assertThat(refus.getBody().has("token")).isFalse();
        var session = connexion("/api/voyageurs/login", "matricule", VOYAGEUR, MOT_DE_PASSE);
        String jeton = jeton(session);
        assertThat(session.getBody().path("matricule").asText()).isEqualTo(VOYAGEUR);
        var profil = get("/api/voyageurs/me", jeton);
        assertThat(profil.getStatusCode()).isEqualTo(HttpStatus.OK);
        assertThat(profil.getBody().path("matricule").asText()).isEqualTo(VOYAGEUR);
        assertThat(get("/api/voyageurs", jeton).getStatusCode()).isEqualTo(HttpStatus.FORBIDDEN);
    }

    private ResponseEntity<JsonNode> connexion(String route, String champ, String identifiant, String motDePasse) {
        return http.postForEntity(route, Map.of(champ, identifiant, "password", motDePasse), JsonNode.class);
    }

    private ResponseEntity<JsonNode> get(String route, String jeton) {
        HttpHeaders headers = new HttpHeaders();
        headers.setBearerAuth(jeton);
        return http.exchange(route, HttpMethod.GET, new HttpEntity<>(headers), JsonNode.class);
    }

    private String jeton(ResponseEntity<JsonNode> reponse) {
        assertThat(reponse.getStatusCode()).isEqualTo(HttpStatus.OK);
        assertThat(reponse.getBody()).isNotNull();
        String token = reponse.getBody().path("token").asText();
        assertThat(token.isBlank()).isFalse();
        return token;
    }
}
