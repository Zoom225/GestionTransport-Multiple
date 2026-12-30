package com.transport.gestiontransport;

import com.transport.gestiontransport.entity.enums.TypeCompte;
import com.transport.gestiontransport.config.IdentiteJwt;
import java.math.BigDecimal;

import com.transport.gestiontransport.config.JwtConfig;
import com.transport.gestiontransport.entity.*;
import com.transport.gestiontransport.entity.enums.*;
import com.transport.gestiontransport.repository.*;
import com.transport.gestiontransport.service.*;
import com.transport.gestiontransport.service.impl.VoyageurEligibilityService;
import com.transport.gestiontransport.dto.request.CreateTrajetRequest;
import org.junit.jupiter.api.*;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.TestConfiguration;
import org.springframework.context.annotation.*;
import org.springframework.test.web.servlet.MockMvc;
import com.fasterxml.jackson.databind.ObjectMapper;
import java.time.*;
import java.util.*;
import static org.assertj.core.api.Assertions.*;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.user;

@SpringBootTest
@AutoConfigureMockMvc
@Import(SuspensionParticipationTest.HeureTest.class)
class SuspensionParticipationTest {
    static class Horloge extends Clock {
        Instant instant = Instant.now().truncatedTo(java.time.temporal.ChronoUnit.MICROS);
        public ZoneId getZone() { return ZoneOffset.UTC; }
        public Clock withZone(ZoneId zone) { return Clock.fixed(instant, zone); }
        public Instant instant() { return instant; }
    }
    @TestConfiguration static class HeureTest {
        @Bean @Primary Horloge horlogeTest() { return new Horloge(); }
    }
    @Autowired com.transport.gestiontransport.repository.ChauffeurAgenceRepository equipe;
    @Autowired Horloge clock;
    @Autowired VoyageurRepository voyageurs;
    @Autowired AgenceRepository agences;
    @Autowired VehiculeRepository vehicules;
    @Autowired TrajetRepository trajets;
    @Autowired RestrictionRepository restrictions;
    @Autowired ReservationRepository reservations;
    @Autowired PaiementRepository paiements;
    @Autowired TrajetService trajetService;
    @Autowired ReservationService reservationService;
    @Autowired PaiementService paiementService;
    @Autowired VoyageurEligibilityService eligibility;
    @Autowired MockMvc mvc;
    @Autowired JwtConfig jwtConfig;
    @Autowired ObjectMapper json;
    Voyageur client, chauffeur;
    Vehicule voiture;
    Trajet prive, publicTrajet;
    Instant debut;

    @BeforeEach void preparer() {
        clock.instant = Instant.now().truncatedTo(java.time.temporal.ChronoUnit.MICROS);
        debut = clock.instant;
        client = voyageur(); chauffeur = voyageur();
        Agence agence = agences.saveAndFlush(Agence.builder().nom("Suspension test").adresse("Test")
                .heureOuverture(LocalTime.MIN).heureFermeture(LocalTime.of(23,59))
                .dureeTrajetMinutes(90).dureeEntreTrajetMinutes(15).anneeCivile(2026).build());
        voiture = vehicules.saveAndFlush(Vehicule.builder().nom("Voiture suspension").agence(agence).disponible(true).build());
        prive = trajet(client, TypeTrajet.PRIVE, LocalDateTime.now(com.transport.gestiontransport.config.TransportLocalisation.ZONE).plusHours(12));
        publicTrajet = trajet(chauffeur, TypeTrajet.PUBLIC, LocalDateTime.now(com.transport.gestiontransport.config.TransportLocalisation.ZONE).plusDays(10));
    }
    Voyageur voyageur() {
        return voyageurs.saveAndFlush(Voyageur.builder().matricule(UUID.randomUUID().toString())
                .nom("Test").prenom("Participation").typeVoyageur(TypeVoyageur.GLOBAL).solde(new BigDecimal("0.00")).peutProposerTrajet(true).build());
    }
    Trajet trajet(Voyageur organisateur, TypeTrajet type, LocalDateTime depart) {
        return trajets.saveAndFlush(Trajet.builder()
                .consentementFinancierLe(type == TypeTrajet.PRIVE ? clock.instant() : null).organisateur(organisateur).chauffeur(chauffeur).vehicule(voiture)
                .typeTrajet(type).statut(StatutTrajet.PLANIFIE).villeDepart(DestinationIvoirienne.YOPOUGON).villeArrivee(DestinationIvoirienne.PLATEAU)
                .dateDebut(depart).dateFin(depart.plusMinutes(90)).nbPassagersActuels(0).prixParPassager(new BigDecimal("2500.00")).prixTotal(new BigDecimal("10000.00")).build());
    }
    void emettre(Trajet trajet) {
        trajet.setDateDebut(LocalDateTime.now(clock).minusMinutes(1));
        trajet.setDateFin(trajet.getDateDebut().plusMinutes(90));
        trajet.setNbPassagersActuels(1);
        trajets.saveAndFlush(trajet);
        reservations.saveAndFlush(Reservation.builder().voyageur(client).trajet(trajet)
                .statut(StatutReservation.CONFIRMEE).build());
        trajetService.traiterComplementPrive(trajet.getId());
    }

    void sanctionner() {
        if (sanctionExiste()) {
            trajetService.traiterComplementPrive(prive.getId());
            return;
        }
        clock.instant = debut.minus(Duration.ofHours(24));
        emettre(prive);
        clock.instant = debut;
        trajetService.traiterComplementPrive(prive.getId());
    }

    boolean sanctionExiste() {
        return trajets.findById(prive.getId()).orElseThrow().getSanctionIncompletImputeeLe() != null;
    }

    @Test void trajetPublicDesLaCreationEtPlaceOrganisateurNonPayeeRestentExempts() {
        var conducteur = equipe.saveAndFlush(new ChauffeurAgence(UUID.randomUUID().toString(), voiture.getAgence(), "Koffi"));
        var autre = voyageur();
        for (Trajet trajet : List.of(prive, publicTrajet)) {
            trajet.setChauffeurAgence(conducteur);
            trajet.setChauffeur(null);
            trajet.setDateDebut(LocalDateTime.now(clock).minusHours(2));
            trajet.setDateFin(trajet.getDateDebut().plusMinutes(90));
            trajet.setNbPassagersActuels(1);
            trajets.saveAndFlush(trajet);
            reservations.saveAndFlush(Reservation.builder().trajet(trajet)
                    .voyageur(trajet == prive ? autre : trajet.getOrganisateur()).statut(StatutReservation.CONFIRMEE).build());
        }
        trajetService.checkAndConvertExpiredPrivateTrajets();
        assertThat(eligibility.historique(client.getId())).isEmpty();
        assertThat(eligibility.historique(chauffeur.getId())).isEmpty();
    }

    @Test void historiqueAvecAncienChauffeurExcluDuRattrapage() {
        prive.setDateDebut(LocalDateTime.now(clock).minusDays(8));
        prive.setDateFin(prive.getDateDebut().plusMinutes(90));
        prive.setNbPassagersActuels(1);
        trajets.saveAndFlush(prive);
        reservations.saveAndFlush(Reservation.builder().voyageur(client).trajet(prive)
                .statut(StatutReservation.CONFIRMEE).build());
        trajetService.checkAndConvertExpiredPrivateTrajets();
        assertThat(eligibility.historique(client.getId())).isEmpty();
    }

    @Test void publicationSeuleOuAccordAbsentRefusesSansCreation() throws Exception {
        equipe.saveAndFlush(new ChauffeurAgence(UUID.randomUUID().toString(), voiture.getAgence(), "Koffi"));
        com.fasterxml.jackson.databind.node.ObjectNode corps = json.valueToTree(demandeCreation("PRIVE"));
        corps.put("publicationAutomatiqueAutorisee", true);
        corps.put("consentementFinancierLe", "2000-01-01T00:00:00Z");
        long avant = trajets.count();
        for (String valeur : List.of("absent", "false", "1", "\"true\"")) {
            if (valeur.equals("absent")) corps.remove("consentementFinancier");
            else corps.set("consentementFinancier", json.readTree(valeur));
            mvc.perform(post("/api/trajets").with(user(client.getMatricule()).roles("VOYAGEUR"))
                    .contentType("application/json").content(json.writeValueAsString(corps)))
                    .andExpect(status().isBadRequest());
        }
        assertThat(trajets.count()).isEqualTo(avant);
    }

    @org.junit.jupiter.params.ParameterizedTest
    @org.junit.jupiter.params.provider.CsvSource({"PUBLIC,false", "PUBLIC,true", "PRIVE,false", "PRIVE,true"})
    void horodatageServeurIndependantDeLaPublication(String type, boolean autorise) throws Exception {
        equipe.saveAndFlush(new ChauffeurAgence(UUID.randomUUID().toString(), voiture.getAgence(), "Koffi"));
        var demande = GeographieTestRequests.create(voiture.getId(), LocalDate.now(clock).plusDays(2).atTime(10, 0),
                type, DestinationIvoirienne.YOPOUGON, DestinationIvoirienne.PLATEAU, autorise, null);
        com.fasterxml.jackson.databind.node.ObjectNode corps = json.valueToTree(demande);
        if ("PUBLIC".equals(type) && !autorise) corps.remove("consentementFinancier");
        else corps.put("consentementFinancier", true);
        corps.put("consentementFinancierLe", "2000-01-01T00:00:00Z");
        var resultat = mvc.perform(post("/api/trajets").with(user(client.getMatricule()).roles("VOYAGEUR"))
                .contentType("application/json").content(json.writeValueAsString(corps)))
                .andExpect(status().isCreated()).andReturn();
        var id = json.readTree(resultat.getResponse().getContentAsByteArray()).get("id").asLong();
        var enregistre = trajets.findById(id).orElseThrow();
        assertThat(enregistre.getConsentementFinancierLe()).isEqualTo("PRIVE".equals(type) ? debut : null);
        assertThat(enregistre.isPublicationAutomatiqueAutorisee()).isEqualTo("PRIVE".equals(type) && autorise);
        if ("PRIVE".equals(type) && autorise) {
            clock.instant = demande.trajetDate().minusHours(12).toInstant(ZoneOffset.UTC);
            trajetService.convertToPublic(id);
            assertThat(trajets.findById(id).orElseThrow().getConsentementFinancierLe()).isEqualTo(debut);
        }
    }

    @Test void ancienPriveSansAccordNeGenerePasDeNouveauComplement() {
        var ancien = trajets.saveAndFlush(Trajet.builder().organisateur(client).vehicule(voiture)
                .chauffeurAgence(equipe.saveAndFlush(new ChauffeurAgence(UUID.randomUUID().toString(), voiture.getAgence(), "Koffi")))
                .typeTrajet(TypeTrajet.PRIVE).statut(StatutTrajet.PLANIFIE)
                .villeDepart(DestinationIvoirienne.YOPOUGON).villeArrivee(DestinationIvoirienne.PLATEAU)
                .dateDebut(LocalDateTime.now(clock).minusHours(3)).dateFin(LocalDateTime.now(clock).minusHours(1))
                .nbPassagersActuels(1).prixParPassager(new BigDecimal("2500")).prixTotal(new BigDecimal("10000")).build());
        reservations.saveAndFlush(Reservation.builder().voyageur(client).trajet(ancien).statut(StatutReservation.CONFIRMEE).build());
        trajetService.checkAndConvertExpiredPrivateTrajets();
        trajetService.traiterComplementPrive(ancien.getId());
        assertThat(eligibility.historique(client.getId())).isEmpty();
    }

    @Test void ouvertureAuPublicConserveLeComplementSansSuspendreAvantEcheance() {
        prive.setPublicationAutomatiqueAutorisee(true);
        trajets.saveAndFlush(prive);
        trajetService.convertToPublic(prive.getId());
        emettre(trajets.findById(prive.getId()).orElseThrow());
        var facture = eligibility.historique(client.getId()).getFirst();
        assertThat(facture.montant()).isEqualByComparingTo("7500");
        assertThat(facture.echeanceComplement()).isEqualTo(debut.plus(Duration.ofHours(24)));
        assertThat(facture.active()).isFalse();
        clock.instant = facture.echeanceComplement().minusSeconds(1);
        assertThat(eligibility.statut(client.getId()).peutParticiper()).isTrue();
        regler();
        regler();
        clock.instant = facture.echeanceComplement();
        trajetService.checkAndConvertExpiredPrivateTrajets();
        assertThat(sanction().getDebutSuspension()).isNull();
        assertThat(eligibility.statut(client.getId()).soldeDu()).isZero();
        assertThat(eligibility.historique(client.getId()).getFirst().payee()).isTrue();
    }

    @Test void paiementALaLimiteAvantLePassageDuPlanificateur() {
        emettre(prive);
        clock.instant = debut.plus(Duration.ofHours(24));
        regler();
        assertThat(eligibility.statut(client.getId()).suspensionActive()).isTrue();
        assertThat(eligibility.statut(client.getId()).soldeDu()).isZero();
    }
    void regler() { trajetService.payerSanction(prive.getId(), client.getId()); }
    Restriction sanction() { return restrictions.findByVoyageurIdOrderByDateFinDescIdDesc(client.getId()).getFirst(); }
    CreateTrajetRequest demandeCreation(String type) {
        return com.transport.gestiontransport.GeographieTestRequests.create(voiture.getId(), LocalDateTime.now(com.transport.gestiontransport.config.TransportLocalisation.ZONE).plusDays(10).withHour(10), type,
                DestinationIvoirienne.YOPOUGON, DestinationIvoirienne.PLATEAU, false, null);
    }

    @Test
    void jwtAuthentifieLeVoyageurEtDistingueLesRefus() throws Exception {
        String tokenVoyageur = jwtConfig.generateToken(IdentiteJwt.de(client));
        mvc.perform(get("/api/voyageurs/me").header("Authorization", "Bearer " + tokenVoyageur))
                .andExpect(status().isOk());
        mvc.perform(get("/api/trajets").header("Authorization", "Bearer " + tokenVoyageur))
                .andExpect(status().isForbidden());
        mvc.perform(get("/api/voyageurs/me").header("Authorization", "Bearer format-invalide"))
                .andExpect(status().isUnauthorized());
        String tokenRoleIncoherent = jwtConfig.generateToken(new IdentiteJwt(TypeCompte.VOYAGEUR,
                client.getMatricule(), TypeVoyageur.AGENCE.name(), client.getId(), client.getVersionSession()));
        mvc.perform(get("/api/voyageurs/me").header("Authorization", "Bearer " + tokenRoleIncoherent))
                .andExpect(status().isUnauthorized());
    }

    @Test void T01_detteCreee() { sanctionner(); assertThat(voyageurs.findById(client.getId()).orElseThrow().getSolde()).isEqualByComparingTo("7500.00"); }
    @Test void T02_suspensionExactement168HeuresEtOrigineConservee() {
        sanctionner(); Restriction r = sanction();
        assertThat(r.getDebutSuspension()).isEqualTo(debut);
        assertThat(r.getFinSuspension()).isEqualTo(debut.plus(Duration.ofHours(168)));
        assertThat(r.getTrajetOrigine().getId()).isEqualTo(prive.getId());
        assertThat(r.getMontantSanction()).isEqualByComparingTo("7500.00");
    }
    @Test void T03_creationPriveeRefusee() {
        sanctionner(); assertThatThrownBy(() -> trajetService.createTrajet(demandeCreation("PRIVE"), client.getMatricule())).hasMessageContaining("suspendu");
    }
    @Test void T04_creationPubliqueRefusee() {
        sanctionner(); assertThatThrownBy(() -> trajetService.createTrajet(demandeCreation("PUBLIC"), client.getMatricule())).hasMessageContaining("suspendu");
    }
    @Test void T05_inscriptionRefusee() {
        sanctionner(); assertThatThrownBy(() -> reservationService.create(publicTrajet.getId(), client.getId(), client.getId())).hasMessageContaining("suspendu");
    }
    @Test void T06_invitationParAutreOrganisateurRefuseeSansDetailsFinanciers() {
        sanctionner(); Voyageur autre = voyageur();
        Trajet invite = trajet(autre, TypeTrajet.PRIVE, LocalDateTime.now(com.transport.gestiontransport.config.TransportLocalisation.ZONE).plusDays(10));
        assertThatThrownBy(() -> reservationService.createForInvites(invite.getId(), autre.getId(), List.of(client.getMatricule())))
                .hasMessageContaining("Ce voyageur").hasMessageNotContaining("10000").hasMessageNotContaining("solde");
    }
    @Test void T19_chauffeurAffectePeutInviterViaEndpointPrive() throws Exception {
        Voyageur invite = voyageur();
        mvc.perform(post("/api/reservations/private-invites")
                .with(user(chauffeur.getMatricule()).roles("VOYAGEUR"))
                .contentType("application/json").content(json.writeValueAsString(Map.of(
                        "trajetId", prive.getId(), "inviteeMatricules", List.of(invite.getMatricule())))))
                .andExpect(status().isCreated()).andExpect(jsonPath("$[0].voyageurId").value(invite.getId()));
    }
    @Test void T07_paiementEtConfirmationRefuses() {
        Reservation r = reservationService.create(publicTrajet.getId(), client.getId(), client.getId());
        sanctionner();
        assertThatThrownBy(() -> paiementService.pay(r.getId(), client.getId())).hasMessageContaining("suspendu");
        Paiement p = paiements.findByReservationId(r.getId()).orElseThrow(); p.setStatut(StatutPaiement.PAYE); paiements.saveAndFlush(p);
        assertThatThrownBy(() -> reservationService.confirm(r.getId())).hasMessageContaining("suspendu");
        assertThat(reservations.findById(r.getId()).orElseThrow().getStatut()).isEqualTo(StatutReservation.EN_ATTENTE);
    }
    @Test void T08_paiementAnticipeNeChangePasFin() {
        sanctionner(); Instant fin = sanction().getFinSuspension(); regler();
        assertThat(eligibility.statut(client.getId()).peutParticiper()).isFalse();
        assertThat(sanction().getFinSuspension()).isEqualTo(fin);
    }
    @Test void T09_expirationAvecDetteBloque() {
        sanctionner(); clock.instant = debut.plus(Duration.ofHours(168));
        assertThat(eligibility.statut(client.getId()).code()).isEqualTo("SANCTION_IMPAYEE");
    }
    @Test void T10_expirationAvecDetteRegleeAutoriseSansRedemarrage() {
        sanctionner(); regler(); clock.instant = debut.plus(Duration.ofHours(168));
        assertThat(eligibility.statut(client.getId()).peutParticiper()).isTrue();
        assertThat(reservationService.create(publicTrajet.getId(), client.getId(), client.getId()).getStatut()).isEqualTo(StatutReservation.EN_ATTENTE);
    }
    @Test void T11_borneExclusiveExacte() {
        sanctionner(); regler(); clock.instant = debut.plus(Duration.ofHours(168)).minusNanos(1000);
        assertThat(eligibility.statut(client.getId()).suspensionActive()).isTrue();
        clock.instant = debut.plus(Duration.ofHours(168));
        assertThat(eligibility.statut(client.getId()).suspensionActive()).isFalse();
    }
    @Test void T12_reexecutionIdempotente() {
        sanctionner(); sanctionner();
        assertThat(restrictions.findByVoyageurIdOrderByDateFinDescIdDesc(client.getId())).hasSize(1);
        assertThat(voyageurs.findById(client.getId()).orElseThrow().getSolde()).isEqualByComparingTo("7500.00");
    }
    @Test void T13_deuxSanctionsConserventHistoriqueEtFinLaPlusTardive() {
        sanctionner(); clock.instant = debut.plusSeconds(3600);
        Trajet second = trajet(client, TypeTrajet.PRIVE, LocalDateTime.now(com.transport.gestiontransport.config.TransportLocalisation.ZONE).plusHours(13));
        clock.instant = debut.minus(Duration.ofHours(23));
        emettre(second);
        clock.instant = debut.plusSeconds(3600);
        trajetService.traiterComplementPrive(second.getId());
        assertThat(restrictions.findByVoyageurIdOrderByDateFinDescIdDesc(client.getId())).hasSize(2);
        assertThat(eligibility.statut(client.getId()).finSuspension()).isEqualTo(clock.instant.plus(Duration.ofHours(168)));
        assertThat(voyageurs.findById(client.getId()).orElseThrow().getSolde()).isEqualByComparingTo("15000.00");
    }
    @Test void T14_messageFrancaisEtCodeStables() {
        sanctionner(); regler();
        assertThat(eligibility.statut(client.getId()).code()).isEqualTo("VOYAGEUR_SUSPENDU");
        assertThat(eligibility.statut(client.getId()).message()).contains("solde est réglé", "suspension reste toutefois active", "jusqu'au");
    }
    @Test void T15_consultationEtReglementAccessibles() throws Exception {
        sanctionner();
        mvc.perform(get("/api/voyageurs/me").with(user(client.getMatricule()).roles("VOYAGEUR")))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.participation.suspensionActive").value(true))
                .andExpect(jsonPath("$.participation.debutSuspension").value(debut.toString()))
                .andExpect(jsonPath("$.participation.finSuspension").value(debut.plus(Duration.ofHours(168)).toString()))
                .andExpect(jsonPath("$.participation.soldeDu").value(7500))
                .andExpect(jsonPath("$.participation.detteBloquante").value(true))
                .andExpect(jsonPath("$.participation.peutCreerTrajet").value(false))
                .andExpect(jsonPath("$.participation.peutRejoindreTrajet").value(false))
                .andExpect(jsonPath("$.participation.motifRestriction").isNotEmpty());
        mvc.perform(get("/api/voyageurs/me/sanctions").with(user(client.getMatricule()).roles("VOYAGEUR")))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$[0].trajetId").value(prive.getId()))
                .andExpect(jsonPath("$[0].motif").value("Complément du trajet privé · 3 places restantes · délai de paiement dépassé"));
        mvc.perform(post("/api/trajets/" + prive.getId() + "/sanction/pay").with(user(client.getMatricule()).roles("VOYAGEUR")))
                .andExpect(status().isNoContent());
        assertThat(voyageurs.findById(client.getId()).orElseThrow().getSolde()).isZero();
        assertThat(eligibility.statut(client.getId()).suspensionActive()).isTrue();
        mvc.perform(post("/api/trajets/" + prive.getId() + "/sanction/pay").with(user(client.getMatricule()).roles("VOYAGEUR")))
                .andExpect(status().isNoContent());
        clock.instant = debut.plus(Duration.ofHours(168));
        mvc.perform(get("/api/voyageurs/me").with(user(client.getMatricule()).roles("VOYAGEUR")))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.participation.suspensionActive").value(false))
                .andExpect(jsonPath("$.participation.peutRejoindreTrajet").value(true));
    }
    @Test void T18_paiementHTTPReserveAuProprietaireEtHistoriquePrive() throws Exception {
        sanctionner(); Voyageur autre = voyageur();
        String url = "/api/trajets/" + prive.getId() + "/sanction/pay";
        mvc.perform(post(url).with(user(autre.getMatricule()).roles("VOYAGEUR"))).andExpect(status().isForbidden());
        mvc.perform(post(url).with(user("admin").roles("ADMIN"))).andExpect(status().isForbidden());
        mvc.perform(post(url)).andExpect(status().isUnauthorized());
        mvc.perform(get("/api/voyageurs/me/sanctions").with(user(autre.getMatricule()).roles("VOYAGEUR")))
                .andExpect(status().isOk()).andExpect(jsonPath("$").isEmpty());
    }
    @Test void T16_endpointsCreationEtInscriptionNonContournables() throws Exception {
        sanctionner();
        for (String type : List.of("PRIVE", "PUBLIC")) {
            mvc.perform(post("/api/trajets").with(user(client.getMatricule()).roles("VOYAGEUR"))
                    .contentType("application/json").content(json.writeValueAsString(demandeCreation(type))))
                    .andExpect(status().isBadRequest()).andExpect(jsonPath("$.code").value("VOYAGEUR_SUSPENDU"));
        }
        mvc.perform(post("/api/reservations").with(user(client.getMatricule()).roles("VOYAGEUR"))
                .contentType("application/json").content(json.writeValueAsString(Map.of("trajetId",publicTrajet.getId(),"voyageurId",client.getId()))))
                .andExpect(status().isBadRequest()).andExpect(jsonPath("$.code").value("VOYAGEUR_SUSPENDU"));
    }

    @org.junit.jupiter.params.ParameterizedTest
    @org.junit.jupiter.params.provider.ValueSource(strings = {"PUBLIC", "PRIVE"})
    void quatreClientsPayantsEtUnChauffeurAgence(String type) throws Exception {
        equipe.saveAndFlush(new com.transport.gestiontransport.entity.ChauffeurAgence(
                UUID.randomUUID().toString(), voiture.getAgence(), "Koffi"));
        var demande = com.transport.gestiontransport.GeographieTestRequests.create(voiture.getId(),
                LocalDate.now(com.transport.gestiontransport.config.TransportLocalisation.ZONE).plusDays(3).atTime(10, 0),
                type, DestinationIvoirienne.YOPOUGON, DestinationIvoirienne.PLATEAU, false, null);
        mvc.perform(post("/api/trajets").with(user("admin").roles("ADMIN"))
                        .contentType("application/json").content(json.writeValueAsString(demande)))
                .andExpect(status().isForbidden());
        var cree = trajetService.createTrajet(demande, client.getMatricule());
        assertThat(cree.organisateurId()).isEqualTo(client.getId());
        assertThat(cree.chauffeurNom()).isEqualTo("Koffi");
        assertThat(cree.nbPassagersActuels()).isZero();
        var place = reservations.findByTrajetId(cree.id()).get(0);
        assertThatThrownBy(() -> reservationService.cancelForUser(place.getId(), client.getId()))
                .hasMessageContaining("trajet entier");
        paiementService.pay(place.getId(), client.getId());
        for (int i = 0; i < 3; i++) {
            Long id = voyageur().getId();
            var reservation = reservationService.create(cree.id(), id, type.equals("PUBLIC") ? id : client.getId());
            paiementService.pay(reservation.getId(), id);
        }
        var complet = trajets.findById(cree.id()).orElseThrow();
        assertThat(complet.getNbPassagersActuels()).isEqualTo(4);
        assertThat(complet.getStatut()).isEqualTo(StatutTrajet.COMPLET);
        Long cinquieme = voyageur().getId();
        assertThatThrownBy(() -> reservationService.create(cree.id(), cinquieme,
                type.equals("PUBLIC") ? cinquieme : client.getId())).hasMessageContaining("complet");
        reservationService.cancelTrajet(cree.id(), client.getId());
        assertThat(reservations.findByTrajetId(cree.id())).hasSize(4)
                .allMatch(r -> r.getStatut() == StatutReservation.ANNULEE);
    }

    @Test void seulOrganisateurPriveGereSesInvites() throws Exception {
        equipe.saveAndFlush(new com.transport.gestiontransport.entity.ChauffeurAgence(
                UUID.randomUUID().toString(), voiture.getAgence(), "Koffi"));
        var demande = com.transport.gestiontransport.GeographieTestRequests.create(voiture.getId(),
                LocalDate.now(com.transport.gestiontransport.config.TransportLocalisation.ZONE).plusDays(3).atTime(10, 0),
                "PRIVE", DestinationIvoirienne.YOPOUGON, DestinationIvoirienne.PLATEAU, false, null);
        var cree = trajetService.createTrajet(demande, client.getMatricule());
        assertThat(cree.placesRestantes()).isEqualTo(3);
        Voyageur invite = voyageur();
        var place = reservationService.create(cree.id(), invite.getId(), client.getId());
        var tiers = voyageur();
        var autre = reservationService.create(cree.id(), tiers.getId(), client.getId());
        String liste = "/api/reservations/trajet/" + cree.id();
        mvc.perform(get(liste).with(user(client.getMatricule()).roles("VOYAGEUR")))
                .andExpect(status().isOk()).andExpect(jsonPath("$.length()").value(3));
        mvc.perform(get(liste).with(user(invite.getMatricule()).roles("VOYAGEUR")))
                .andExpect(status().isOk()).andExpect(jsonPath("$.length()").value(1))
                .andExpect(jsonPath("$[0].id").value(place.getId()));
        assertThatThrownBy(() -> reservationService.cancelForUser(autre.getId(), invite.getId()))
                .isInstanceOf(org.springframework.security.access.AccessDeniedException.class);
        reservationService.cancelForUser(autre.getId(), client.getId());
        assertThat(reservations.findById(autre.getId()).orElseThrow().getStatut()).isEqualTo(StatutReservation.ANNULEE);
    }

    @Autowired org.springframework.jdbc.core.JdbcTemplate jdbc;

    @Test void expirationOrganisateurAnnuleTrajetEtRembourseAutreClient() {
        equipe.saveAndFlush(new com.transport.gestiontransport.entity.ChauffeurAgence(
                UUID.randomUUID().toString(), voiture.getAgence(), "Koffi"));
        var demande = com.transport.gestiontransport.GeographieTestRequests.create(voiture.getId(),
                LocalDate.now(com.transport.gestiontransport.config.TransportLocalisation.ZONE).plusDays(3).atTime(10, 0),
                "PUBLIC", DestinationIvoirienne.YOPOUGON, DestinationIvoirienne.PLATEAU, false, null);
        var cree = trajetService.createTrajet(demande, client.getMatricule());
        var place = reservations.findByTrajetId(cree.id()).get(0);
        Long autre = voyageur().getId();
        var seconde = reservationService.create(cree.id(), autre, autre);
        paiementService.pay(seconde.getId(), autre);
        jdbc.update("update reservations set created_at = ? where id = ?", LocalDateTime.now().minusDays(1), place.getId());
        reservationService.expirePendingReservations();
        assertThat(trajets.findById(cree.id()).orElseThrow().getStatut()).isEqualTo(StatutTrajet.ANNULE);
        assertThat(reservations.findById(place.getId()).orElseThrow().getStatut()).isEqualTo(StatutReservation.EXPIREE);
        assertThat(reservations.findById(seconde.getId()).orElseThrow().getStatut()).isEqualTo(StatutReservation.ANNULEE);
        assertThat(jdbc.queryForObject("select statut from paiements where reservation_id = ?", String.class,
                seconde.getId())).isEqualTo("REMBOURSE");
    }

    @Test void parcoursDemonstrationDeLEcheanceALaReactivation() throws Exception {
        Voyageur organisateurScenario = voyageur();
        var demande = com.transport.gestiontransport.GeographieTestRequests.create(voiture.getId(), LocalDate.now(com.transport.gestiontransport.config.TransportLocalisation.ZONE).plusDays(2).atTime(10, 0),
                "PRIVE", DestinationIvoirienne.YOPOUGON, DestinationIvoirienne.PLATEAU, false, null);
        equipe.saveAndFlush(new com.transport.gestiontransport.entity.ChauffeurAgence(
                UUID.randomUUID().toString(), voiture.getAgence(), "Aya"));
        var trajetCree = trajetService.createTrajet(demande, organisateurScenario.getMatricule());
        assertThat(trajetCree.chauffeurNom()).isEqualTo("Aya");
        assertThat(trajetCree.chauffeurId()).isNull();
        var places = reservations.findByTrajetId(trajetCree.id());
        assertThat(places).hasSize(1);
        assertThat(places.get(0).getStatut()).isEqualTo(StatutReservation.EN_ATTENTE);
        paiementService.pay(places.get(0).getId(), organisateurScenario.getId());
        assertThat(trajets.findById(trajetCree.id()).orElseThrow().getNbPassagersActuels()).isOne();
        clock.instant = demande.trajetDate().minusHours(24).plusSeconds(1)
                .atZone(com.transport.gestiontransport.config.TransportLocalisation.ZONE).toInstant();
        trajetService.checkAndConvertExpiredPrivateTrajets();
        assertThat(eligibility.historique(organisateurScenario.getId())).isEmpty();
        clock.instant = demande.trajetDate().atZone(clock.getZone()).toInstant();
        trajetService.checkAndConvertExpiredPrivateTrajets();
        assertThat(eligibility.statut(organisateurScenario.getId()).peutParticiper()).isTrue();
        assertThat(eligibility.historique(organisateurScenario.getId()).getFirst().montant()).isEqualByComparingTo("7500");
        clock.instant = clock.instant.plus(Duration.ofHours(24));
        Instant imputation = clock.instant;
        trajetService.checkAndConvertExpiredPrivateTrajets();
        trajetService.checkAndConvertExpiredPrivateTrajets();
        assertThat(eligibility.statut(organisateurScenario.getId()).soldeDu()).isEqualByComparingTo("7500.00");
        assertThat(eligibility.statut(organisateurScenario.getId()).finSuspension()).isEqualTo(imputation.plus(Duration.ofHours(168)));
        assertThat(restrictions.findByVoyageurIdOrderByDateFinDescIdDesc(organisateurScenario.getId())).hasSize(1);

        var principal = user(organisateurScenario.getMatricule()).roles("VOYAGEUR");
        for (String type : List.of("PRIVE", "PUBLIC")) {
            mvc.perform(post("/api/trajets").with(principal).contentType("application/json")
                    .content(json.writeValueAsString(demandeCreation(type))))
                    .andExpect(status().isBadRequest()).andExpect(jsonPath("$.code").value("VOYAGEUR_SUSPENDU"));
        }
        var organisateur = voyageur();
        Trajet autreTrajet = trajet(organisateur, TypeTrajet.PRIVE, LocalDateTime.now(com.transport.gestiontransport.config.TransportLocalisation.ZONE).plusDays(12));
        String invitation = json.writeValueAsString(Map.of("trajetId", autreTrajet.getId(),
                "inviteeMatricules", List.of(organisateurScenario.getMatricule())));
        for (Voyageur auteur : List.of(organisateur, chauffeur)) {
            mvc.perform(post("/api/reservations/private-invites").with(user(auteur.getMatricule()).roles("VOYAGEUR"))
                    .contentType("application/json").content(invitation))
                    .andExpect(status().isBadRequest()).andExpect(jsonPath("$.code").value("VOYAGEUR_NON_ELIGIBLE"));
        }
        mvc.perform(post("/api/reservations/private-invites").with(user(voyageur().getMatricule()).roles("VOYAGEUR"))
                .contentType("application/json").content(invitation)).andExpect(status().isForbidden());

        mvc.perform(post("/api/trajets/" + trajetCree.id() + "/sanction/pay").with(principal))
                .andExpect(status().isNoContent());
        String inscription = json.writeValueAsString(Map.of("trajetId", publicTrajet.getId(), "voyageurId", organisateurScenario.getId()));
        mvc.perform(post("/api/reservations").with(principal).contentType("application/json").content(inscription))
                .andExpect(status().isBadRequest()).andExpect(jsonPath("$.code").value("VOYAGEUR_SUSPENDU"));
        clock.instant = imputation.plus(Duration.ofHours(168));
        mvc.perform(get("/api/voyageurs/me").with(principal))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.participation.peutCreerTrajet").value(true));
        mvc.perform(post("/api/reservations").with(principal).contentType("application/json").content(inscription))
                .andExpect(status().isCreated());
    }
}
