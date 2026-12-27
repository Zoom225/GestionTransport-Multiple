package com.transport.gestiontransport;

import com.transport.gestiontransport.config.JwtConfig;
import com.transport.gestiontransport.config.IdentiteJwt;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.transport.gestiontransport.entity.*;
import com.transport.gestiontransport.entity.enums.*;
import com.transport.gestiontransport.repository.*;
import org.junit.jupiter.api.*;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.transaction.annotation.Transactional;
import java.math.BigDecimal;
import java.time.LocalTime;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

@SpringBootTest
@AutoConfigureMockMvc
@Transactional
class CompteHttpTest {
    @Autowired MockMvc mvc;
    @Autowired JwtConfig jwtConfig;
    @Autowired ObjectMapper json;
    @Autowired VoyageurRepository voyageurs;
    @Autowired AdministrateurRepository admins;
    @Autowired AgenceRepository agences;
    @Autowired PasswordEncoder encoder;
    private static final String API = "/api/admin/comptes";
    private Administrateur global, local;
    private Voyageur client;
    private String session, hash;

    @BeforeEach void preparer() throws Exception {
        hash = encoder.encode("Test-comptes-136!");
        var agence = agences.save(Agence.builder().nom("Agence test 136").adresse("Test")
                .heureOuverture(LocalTime.MIN).heureFermeture(LocalTime.of(23,59))
                .dureeTrajetMinutes(90).dureeEntreTrajetMinutes(15).anneeCivile(2026).build());
        global = admin("AD9136", null);
        local = admin("AD9137", agence);
        client = voyageurs.saveAndFlush(Voyageur.builder().matricule("G9136").nom("Test").prenom("Client")
                .passwordHash(hash).typeVoyageur(TypeVoyageur.GLOBAL).solde(BigDecimal.ZERO).build());
        session = connexion(global, 200);
    }

    private Administrateur admin(String code, Agence agence) {
        return admins.save(Administrateur.builder().nom("Test").prenom("Admin").matricule(code)
                .email(code.toLowerCase() + "@example.org").passwordHash(hash).agence(agence)
                .typeAdministrateur(agence == null ? TypeAdministrateur.GLOBAL : TypeAdministrateur.AGENCE).build());
    }

    private String connexion(Compte compte, int attendu) throws Exception {
        var identite = compte instanceof Administrateur a ? IdentiteJwt.de(a) : IdentiteJwt.de((Voyageur) compte);
        boolean admin = identite.typeCompte() == TypeCompte.ADMIN;
        String identifiant = identite.subject();
        var payload = java.util.Map.of(admin ? "email" : "matricule", identifiant, "password", "Test-comptes-136!");
        var corps = mvc.perform(post(admin ? "/api/auth/login" : "/api/voyageurs/login")
                .contentType("application/json").content(json.writeValueAsBytes(payload)))
                .andExpect(status().is(attendu)).andReturn().getResponse().getContentAsByteArray();
        return "Bearer " + json.readTree(corps).path("token").asText();
    }

    private void changer(String jwt, String cible, String statut, int code) throws Exception {
        mvc.perform(patch(API + cible).header("Authorization", jwt).contentType("application/json")
                .content(json.writeValueAsBytes(java.util.Map.of("statut", statut))))
                .andExpect(status().is(code));
    }

    @Test void unTypeIncoherentNePermetPasDeChangerDeReferentiel() throws Exception {
        var fauxAdmin = new IdentiteJwt(TypeCompte.ADMIN, client.getMatricule(), "GLOBAL",
                client.getId(), client.getVersionSession());
        var fauxVoyageur = new IdentiteJwt(TypeCompte.VOYAGEUR, global.getEmail(), "GLOBAL",
                global.getId(), global.getVersionSession());
        mvc.perform(get("/api/voyageurs/me").header("Authorization", "Bearer " + jwtConfig.generateToken(fauxAdmin)))
                .andExpect(status().isUnauthorized());
        mvc.perform(get(API).header("Authorization", "Bearer " + jwtConfig.generateToken(fauxVoyageur)))
                .andExpect(status().isUnauthorized());
    }

    @Test void fluxDeReservationsLimiteAuVoyageurConnecte() throws Exception {
        String url = "/api/reservations/voyageur/alertes";
        mvc.perform(get(url)).andExpect(status().isUnauthorized());
        mvc.perform(get(url).header("Authorization", session)).andExpect(status().isForbidden());
        var premiere = mvc.perform(get(url).header("Authorization", connexion(client, 200)))
                .andExpect(request().asyncStarted()).andReturn();
        mvc.perform(asyncDispatch(premiere)).andExpect(status().isOk())
                .andExpect(jsonPath("$.statut").value("REPOS"))
                .andExpect(jsonPath("$.curseur").isNotEmpty());
    }

    @Test void sessionRevoqueeAvantLaLivraisonDeLAlerte() throws Exception {
        var resultat = mvc.perform(get("/api/reservations/voyageur/alertes")
                        .header("Authorization", connexion(client, 200)))
                .andExpect(request().asyncStarted()).andReturn();
        changer(session, "/voyageurs/" + client.getId(), "DESACTIVE", 200);
        mvc.perform(asyncDispatch(resultat)).andExpect(status().isUnauthorized());
    }

    @Test void seuleLaConnexionAdminEstPubliqueDansAuth() throws Exception {
        mvc.perform(get("/api/auth/login")).andExpect(status().isUnauthorized());
        mvc.perform(get(API)).andExpect(status().isUnauthorized());
        mvc.perform(get(API).header("Authorization", connexion(client, 200)))
                .andExpect(status().isForbidden());
    }

    @Test void voyageurReactivationNeRestaurePasLeJeton() throws Exception {
        var ancien = connexion(client, 200);
        var cible = "/voyageurs/" + client.getId();
        changer(ancien, cible, "DESACTIVE", 403);
        changer(session, cible, "DESACTIVE", 200);
        changer(session, cible, "DESACTIVE", 200);
        assertThat(client.getVersionSession()).isEqualTo(1);
        connexion(client, 401);
        mvc.perform(get("/api/voyageurs/me").header("Authorization", ancien)).andExpect(status().isUnauthorized());
        changer(session, cible, "ACTIF", 200);
        mvc.perform(get("/api/voyageurs/me").header("Authorization", ancien)).andExpect(status().isUnauthorized());
        mvc.perform(get("/api/voyageurs/me").header("Authorization", connexion(client, 200)))
                .andExpect(status().isOk());
        assertThat(client.getPasswordHash()).isEqualTo(hash);
    }

    @Test void administrateurEtAgenceRespectentLePerimetre() throws Exception {
        String agence = connexion(local, 200);
        var cible = "/voyageurs/" + client.getId();
        changer(agence, cible, "DESACTIVE", 403);
        mvc.perform(get(API).header("Authorization", agence)).andExpect(jsonPath("$").isEmpty());
        client.setAgence(local.getAgence());
        changer(agence, cible, "DESACTIVE", 200);
        changer(agence, cible, "ACTIF", 200);
        changer(agence, "/administrateurs/" + global.getId(), "DESACTIVE", 403);
        changer(session, "/administrateurs/" + global.getId(), "DESACTIVE", 403);
        changer(session, cible, "EN_ATTENTE_ACTIVATION", 400);
        changer(session, "/administrateurs/" + local.getId(), "DESACTIVE", 200);
        connexion(local, 401);
        changer(session, "/administrateurs/" + local.getId(), "ACTIF", 200);
        mvc.perform(get(API).header("Authorization", agence)).andExpect(status().isUnauthorized());
        mvc.perform(get(API).header("Authorization", connexion(local, 200))).andExpect(status().isOk());
    }
}
