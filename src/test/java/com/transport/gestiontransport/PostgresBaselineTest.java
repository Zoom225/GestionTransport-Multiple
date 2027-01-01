package com.transport.gestiontransport;

import java.math.BigDecimal;

import com.transport.gestiontransport.entity.*;
import com.transport.gestiontransport.entity.enums.*;
import com.transport.gestiontransport.exception.BusinessException;
import com.transport.gestiontransport.repository.*;
import com.transport.gestiontransport.service.ReservationService;
import com.transport.gestiontransport.service.PaiementService;
import com.transport.gestiontransport.service.TrajetService;
import java.util.List;
import java.time.Clock;
import java.time.Instant;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.condition.EnabledIfEnvironmentVariable;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.test.context.DynamicPropertyRegistry;
import org.springframework.test.context.DynamicPropertySource;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.transaction.PlatformTransactionManager;
import org.springframework.transaction.support.TransactionTemplate;

import java.time.LocalDateTime;
import java.time.LocalTime;
import java.util.UUID;
import java.util.concurrent.*;

import static com.transport.gestiontransport.config.TransportLocalisation.ZONE;
import static org.assertj.core.api.Assertions.*;
import static org.mockito.Mockito.when;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.user;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.patch;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/** Opt-in: only an explicitly named isolated PostgreSQL validation database is allowed. */
@SpringBootTest
@org.junit.jupiter.api.TestInstance(org.junit.jupiter.api.TestInstance.Lifecycle.PER_CLASS)
@org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc
@EnabledIfEnvironmentVariable(named = "POSTGRES_BASELINE_URL", matches = ".*/issue1_validation_[a-z0-9_]+")
class PostgresBaselineTest {
    @Autowired org.springframework.test.web.servlet.MockMvc mvc;
    @Autowired com.fasterxml.jackson.databind.ObjectMapper json;
    @DynamicPropertySource
    static void postgres(DynamicPropertyRegistry properties) {
        properties.add("spring.datasource.url", () -> System.getenv("POSTGRES_BASELINE_URL"));
        properties.add("spring.datasource.username", () -> System.getenv("DB_USER"));
        properties.add("spring.datasource.password", () -> System.getenv("DB_PASSWORD"));
        properties.add("spring.datasource.driver-class-name", () -> "org.postgresql.Driver");
        properties.add("spring.jpa.database-platform", () -> "org.hibernate.dialect.PostgreSQLDialect");
        properties.add("spring.jpa.hibernate.ddl-auto", () -> "validate");
    }

    @Autowired
    AgenceRepository agences;
    @Autowired
    VehiculeRepository vehicules;
    @Autowired
    VoyageurRepository voyageurs;
    @Autowired
    TrajetRepository trajets;
    @Autowired ReservationRepository reservations;
    @Autowired ReservationService reservationService;
    @Autowired PaiementService paiementService;
    @Autowired TrajetService trajetService;
    @Autowired com.transport.gestiontransport.service.impl.VoyageurEligibilityService eligibility;
    @Autowired com.transport.gestiontransport.service.VoyageurService voyageurService;
    @Autowired RestrictionRepository restrictions;
    @Autowired PlatformTransactionManager transactionManager;
    @Autowired org.springframework.jdbc.core.JdbcTemplate jdbc;
    @Autowired AdministrateurRepository administrateurs;
    @MockitoBean Clock clock;

    @BeforeEach
    void horlogeReelleParDefaut() {
        when(clock.getZone()).thenReturn(ZONE);
        when(clock.instant()).thenAnswer(invocation -> Instant.now());
    }

    @org.junit.jupiter.api.BeforeAll
    void appliquerLesInvariantsSurLaBasePostgresIsolee() throws java.io.IOException {
        jdbc.execute(java.nio.file.Files.readString(java.nio.file.Path.of("scripts/migrations/issue-3-invariants-transport.sql")));
    }

    @Test
    void postgresRefuseUneCinquiemePlaceEtUneSecondeDemandeActiveMemeHorsService() {
        Trajet trajet = trajetVide();
        Reservation demande = demande(trajet);
        assertThatThrownBy(() -> jdbc.update("UPDATE trajets SET nb_passagers_actuels = 5 WHERE id = ?", trajet.getId()))
                .isInstanceOf(DataIntegrityViolationException.class);
        assertThatThrownBy(() -> jdbc.update("INSERT INTO reservations(trajet_id,voyageur_id,statut) VALUES (?,?,'EN_ATTENTE')",
                trajet.getId(), demande.getVoyageur().getId())).isInstanceOf(DataIntegrityViolationException.class);
        assertThat(trajets.findById(trajet.getId()).orElseThrow().getNbPassagersActuels()).isZero();
    }

    @Test
    void sanctionConcurrenteEtPaiementNeDebitentQueOrganisateurUneSeuleFois() throws Exception {
        Trajet trajet = trajetVide(true);
        Voyageur organisateur = voyageur();
        trajet.setOrganisateur(organisateur);
        trajet.setTypeTrajet(TypeTrajet.PRIVE);
        trajet.setDateDebut(LocalDateTime.now(com.transport.gestiontransport.config.TransportLocalisation.ZONE).minusHours(26));
        trajet.setDateFin(trajet.getDateDebut().plusMinutes(90));
        trajet.setNbPassagersActuels(1);
        trajets.saveAndFlush(trajet);
        reservations.saveAndFlush(Reservation.builder().trajet(trajet).voyageur(organisateur).statut(StatutReservation.CONFIRMEE).build());
        Long trajetId = trajet.getId();
        Long organisateurId = organisateur.getId();
        Long chauffeurId = trajet.getChauffeur().getId();
        assertThat(organisateurId).isNotEqualTo(chauffeurId);
        ExecutorService pool = Executors.newFixedThreadPool(2);
        try {
            executerSimultanement(pool, () -> trajetService.traiterComplementPrive(trajetId));
            assertThat(voyageurs.findById(organisateurId).orElseThrow().getSolde()).isZero();
            var facture = restrictions.findByTrajetOrigineId(trajetId).orElseThrow();
            assertThat(facture.getMontantSanction()).isEqualByComparingTo("7500");
            assertThat(facture.getDebutSuspension()).isNull();
            assertThat(voyageurs.findById(chauffeurId).orElseThrow().getSolde()).isZero();
            assertThat(trajets.findById(trajetId).orElseThrow().getSanctionIncompletImputeeLe()).isNotNull();

            executerSimultanement(pool, () -> trajetService.payerSanction(trajetId, organisateurId));
            assertThat(voyageurs.findById(organisateurId).orElseThrow().getSolde()).isZero();
            assertThat(voyageurs.findById(chauffeurId).orElseThrow().getSolde()).isZero();
            assertThat(trajets.findById(trajetId).orElseThrow().getSanctionIncompletPayeeLe()).isNotNull();
        } finally {
            pool.shutdownNow();
        }
    }

    private void executerSimultanement(ExecutorService pool, Runnable action) throws Exception {
        CyclicBarrier depart = new CyclicBarrier(2);
        Callable<Void> travail = () -> {
            depart.await(10, TimeUnit.SECONDS);
            action.run();
            return null;
        };
        Future<Void> premier = pool.submit(travail);
        Future<Void> second = pool.submit(travail);
        premier.get(30, TimeUnit.SECONDS);
        second.get(30, TimeUnit.SECONDS);
    }

    @Test
    void T17_sanctionPaiementEtInscriptionConcurrentsRespectentLaSuspension() throws Exception {
        Trajet prive = trajetVide(true);
        Voyageur client = voyageur();
        prive.setOrganisateur(client);
        prive.setTypeTrajet(TypeTrajet.PRIVE);
        prive.setDateDebut(LocalDateTime.now(com.transport.gestiontransport.config.TransportLocalisation.ZONE).minusHours(26));
        prive.setDateFin(prive.getDateDebut().plusMinutes(90));
        prive.setNbPassagersActuels(1);
        trajets.saveAndFlush(prive);
        reservations.saveAndFlush(Reservation.builder().trajet(prive).voyageur(client).statut(StatutReservation.CONFIRMEE).build());
        trajetService.traiterComplementPrive(prive.getId());
        jdbc.update("update trajets set sanction_incomplet_imputee_le = date_debut where id = ?", prive.getId());
        Trajet publicTrajet = trajetVide();
        CyclicBarrier depart = new CyclicBarrier(3);
        ExecutorService pool = Executors.newFixedThreadPool(3);
        try {
            Future<?> sanction = pool.submit(() -> {
                depart.await(10, TimeUnit.SECONDS);
                trajetService.traiterComplementPrive(prive.getId());
                return null;
            });
            Future<Boolean> paiement = pool.submit(() -> {
                depart.await(10, TimeUnit.SECONDS);
                try { trajetService.payerSanction(prive.getId(), client.getId()); return true; }
                catch (BusinessException avantCreationSanction) { return false; }
            });
            Future<?> inscription = pool.submit(() -> {
                depart.await(10, TimeUnit.SECONDS);
                try { reservationService.create(publicTrajet.getId(), client.getId(), client.getId()); }
                catch (BusinessException sanctionDejaCreee) { /* Allowed before the sanction, refused afterwards. */ }
                return null;
            });
            sanction.get(30, TimeUnit.SECONDS);
            boolean reglee = paiement.get(30, TimeUnit.SECONDS);
            inscription.get(30, TimeUnit.SECONDS);
            assertThat(voyageurs.findById(client.getId()).orElseThrow().getSolde()).isEqualByComparingTo(reglee ? "0.00" : "7500.00");
            var historique = restrictions.findByVoyageurIdOrderByDateFinDescIdDesc(client.getId());
            assertThat(historique).hasSize(1);
            assertThat(java.time.Duration.between(historique.getFirst().getDebutSuspension(), historique.getFirst().getFinSuspension()))
                    .isEqualTo(java.time.Duration.ofHours(168));
            assertThat(eligibility.statut(client.getId()).suspensionActive()).isTrue();
            assertThatThrownBy(() -> reservationService.create(publicTrajet.getId(), client.getId(), client.getId()))
                    .isInstanceOf(com.transport.gestiontransport.exception.ParticipationException.class);
        } finally { pool.shutdownNow(); }
    }

    @Test
    void agencyTypesRemainCompatibleWithLegacySqlValues() {
        Voyageur voyageur = voyageur();
        voyageur.setTypeVoyageur(TypeVoyageur.AGENCE);
        voyageurs.saveAndFlush(voyageur);
        assertThat(jdbc.queryForObject("SELECT type_voyageur FROM voyageurs WHERE id = ?", String.class, voyageur.getId()))
                .isEqualTo("AGENCE");
        assertThat(voyageurs.findById(voyageur.getId()).orElseThrow().getTypeVoyageur()).isEqualTo(TypeVoyageur.AGENCE);
        Administrateur admin = administrateurs.saveAndFlush(Administrateur.builder()
                .matricule(UUID.randomUUID().toString()).nom("Baseline").prenom("Agency")
                .email(UUID.randomUUID() + "@example.test").passwordHash("not-used-for-login")
                .typeAdministrateur(TypeAdministrateur.AGENCE).build());
        assertThat(jdbc.queryForObject("SELECT type_administrateur FROM administrateurs WHERE id = ?", String.class, admin.getId()))
                .isEqualTo("AGENCE");
        assertThat(administrateurs.findById(admin.getId()).orElseThrow().getTypeAdministrateur())
                .isEqualTo(TypeAdministrateur.AGENCE);
    }

    private Voyageur voyageur() {
        return voyageurs.saveAndFlush(Voyageur.builder().matricule(UUID.randomUUID().toString())
                .nom("Baseline").prenom("Test").typeVoyageur(TypeVoyageur.GLOBAL).solde(new BigDecimal("0.00")).build());
    }

    @Test
    void restrictionsEvenementiellesIdempotentesEtHistoriqueExpireConserve() {
        Voyageur client = voyageur();
        String source = "absence:test:" + UUID.randomUUID();
        voyageurService.addRestrictionPourEvenement(client.getId(), source, "Absence déclarée et vérifiée");
        voyageurService.addRestrictionPourEvenement(client.getId(), source, "Autre texte à ignorer");
        assertThat(voyageurService.getRestrictions(client.getId())).hasSize(1);
        Restriction restriction = voyageurService.getRestrictions(client.getId()).getFirst();
        assertThat(restriction.getDateDebut()).isEqualTo(java.time.LocalDate.now(com.transport.gestiontransport.config.TransportLocalisation.ZONE));
        assertThat(restriction.getDateFin()).isEqualTo(java.time.LocalDate.now(com.transport.gestiontransport.config.TransportLocalisation.ZONE).plusDays(7));
        assertThat(voyageurService.hasActiveRestriction(client.getId())).isTrue();
        restriction.setDateFin(java.time.LocalDate.now(com.transport.gestiontransport.config.TransportLocalisation.ZONE));
        restrictions.saveAndFlush(restriction);
        assertThat(voyageurService.hasActiveRestriction(client.getId())).isFalse();
        assertThat(voyageurService.getRestrictions(client.getId())).hasSize(1);
        restriction.setDateDebut(java.time.LocalDate.now(com.transport.gestiontransport.config.TransportLocalisation.ZONE).plusDays(1));
        restriction.setDateFin(java.time.LocalDate.now(com.transport.gestiontransport.config.TransportLocalisation.ZONE).plusDays(8));
        restrictions.saveAndFlush(restriction);
        assertThat(voyageurService.hasActiveRestriction(client.getId())).isFalse();
    }

    @Test
    void restrictionsExpireesSontLeveesEtUneRestrictionActiveNestPasDupliquee() {
        Voyageur voyageur = voyageur();
        restrictions.saveAndFlush(Restriction.builder().voyageur(voyageur).dateFin(java.time.LocalDate.now(com.transport.gestiontransport.config.TransportLocalisation.ZONE).minusDays(1))
                .motif("Ancienne restriction de test").build());
        assertThat(voyageurService.hasActiveRestriction(voyageur.getId())).isFalse();
        voyageurService.addRestriction(voyageur.getId());
        voyageurService.addRestriction(voyageur.getId());
        assertThat(voyageurService.hasActiveRestriction(voyageur.getId())).isTrue();
        assertThat(jdbc.queryForObject("SELECT count(*) FROM restrictions WHERE voyageur_id = ?", Long.class, voyageur.getId())).isEqualTo(2L);
    }

    @Test
    void postgresEnforcesUniqueVoyageurAndReservationForeignKeys() {
        Voyageur first = voyageur();
        assertThatThrownBy(() -> voyageurs.saveAndFlush(Voyageur.builder().matricule(first.getMatricule())
                .nom("Duplicate").prenom("Test").typeVoyageur(TypeVoyageur.GLOBAL).solde(new BigDecimal("0.00")).build()))
                .isInstanceOf(DataIntegrityViolationException.class);
        assertThatThrownBy(() -> new TransactionTemplate(transactionManager).execute(status -> {
            Reservation invalid = Reservation.builder().voyageur(first)
                    .trajet(trajets.getReferenceById(Long.MAX_VALUE)).statut(StatutReservation.EN_ATTENTE).build();
            return reservations.saveAndFlush(invalid);
        })).isInstanceOf(DataIntegrityViolationException.class);
    }

    @Test
    void conserveInstantConsentementAvecFuseauEtNullHistorique() {
        var prive = trajetVide(true);
        var instant = jdbc.queryForObject("SELECT consentement_financier_le FROM trajets WHERE id = ?",
                java.time.OffsetDateTime.class, prive.getId());
        assertThat(instant.toInstant()).isEqualTo(prive.getConsentementFinancierLe());
        assertThat(trajets.findById(trajetVide().getId()).orElseThrow().getConsentementFinancierLe()).isNull();
    }

    private Trajet trajetVide() {
        return trajetVide(false);
    }

    private Trajet trajetVide(boolean accepte) {
        Agence agence = agences.saveAndFlush(Agence.builder().nom("Validation Mons").adresse("Test")
                .heureOuverture(LocalTime.MIN).heureFermeture(LocalTime.of(23, 59))
                .dureeTrajetMinutes(90).dureeEntreTrajetMinutes(15).anneeCivile(2030).build());
        Vehicule vehicule = vehicules.saveAndFlush(Vehicule.builder().nom("Voiture test").agence(agence).disponible(true).build());
        Voyageur chauffeur = voyageur();
        chauffeur.setPeutProposerTrajet(true);
        voyageurs.saveAndFlush(chauffeur);
        LocalDateTime debut = LocalDateTime.now(com.transport.gestiontransport.config.TransportLocalisation.ZONE).plusDays(3);
        return trajets.saveAndFlush(Trajet.builder().vehicule(vehicule).chauffeur(chauffeur)
                .consentementFinancierLe(accepte ? Instant.now().minusSeconds(100000).truncatedTo(java.time.temporal.ChronoUnit.MICROS) : null)
                .villeDepart(DestinationIvoirienne.YOPOUGON).villeArrivee(DestinationIvoirienne.PLATEAU)
                .dateDebut(debut).dateFin(debut.plusMinutes(90)).typeTrajet(accepte ? TypeTrajet.PRIVE : TypeTrajet.PUBLIC)
                .statut(StatutTrajet.PLANIFIE).nbPassagersActuels(0).prixTotal(new BigDecimal("10000.00")).prixParPassager(new BigDecimal("2500.00")).build());
    }

    private Reservation demande(Trajet trajet) {
        Long client = voyageur().getId();
        return reservationService.create(trajet.getId(), client, client);
    }

    @Test
    void deuxRestrictionsConcurrentesPourLeMemeFaitNeCreentQuUneLigne() throws Exception {
        Voyageur client = voyageur();
        String source = "absence:concurrence:" + UUID.randomUUID();
        CyclicBarrier barriere = new CyclicBarrier(2);
        ExecutorService executor = Executors.newFixedThreadPool(2);
        try {
            Callable<Void> action = () -> {
                barriere.await(10, TimeUnit.SECONDS);
                voyageurService.addRestrictionPourEvenement(client.getId(), source, "Même fait vérifié");
                return null;
            };
            Future<Void> a = executor.submit(action);
            Future<Void> b = executor.submit(action);
            a.get(30, TimeUnit.SECONDS);
            b.get(30, TimeUnit.SECONDS);
            assertThat(voyageurService.getRestrictions(client.getId())).hasSize(1);
        } finally { executor.shutdownNow(); }
    }

    @Test
    void apiAbsenceExigeUnAdministrateurDeLaBonneAgenceEtConserveLaDeclaration() throws Exception {
        Trajet trajet = trajetVide();
        Reservation reservation = demande(trajet);
        paiementService.pay(reservation.getId(), reservation.getVoyageur().getId());
        Administrateur admin = administrateurs.saveAndFlush(Administrateur.builder().matricule(UUID.randomUUID().toString())
                .nom("Validation").prenom("Administrateur").email(UUID.randomUUID() + "@example.test")
                .passwordHash("not-used-for-login").typeAdministrateur(TypeAdministrateur.AGENCE)
                .agence(trajet.getVehicule().getAgence()).build());
        String endpoint = "/api/reservations/" + reservation.getId() + "/absence";
        var post = org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post(endpoint);
        mvc.perform(post.with(org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.user("client").roles("VOYAGEUR"))
                .contentType("application/json").content("{\"motif\":\"Absence vérifiée\"}"))
                .andExpect(org.springframework.test.web.servlet.result.MockMvcResultMatchers.status().isForbidden());
        mvc.perform(org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post(endpoint)
                .with(org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.user(admin.getEmail()).roles("ADMIN"))
                .contentType("application/json").content("{\"motif\":\"Absence vérifiée\"}"))
                .andExpect(org.springframework.test.web.servlet.result.MockMvcResultMatchers.status().isBadRequest());
        jdbc.update("UPDATE trajets SET date_debut = ?, date_fin = ? WHERE id = ?",
                java.sql.Timestamp.valueOf(LocalDateTime.now(com.transport.gestiontransport.config.TransportLocalisation.ZONE).minusHours(2)), java.sql.Timestamp.valueOf(LocalDateTime.now(com.transport.gestiontransport.config.TransportLocalisation.ZONE).minusMinutes(30)), trajet.getId());
        for (int i = 0; i < 2; i++) {
            mvc.perform(org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post(endpoint)
                    .with(org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.user(admin.getEmail()).roles("ADMIN"))
                    .contentType("application/json").content("{\"motif\":\"Absence vérifiée\"}"))
                    .andExpect(org.springframework.test.web.servlet.result.MockMvcResultMatchers.status().isOk())
                    .andExpect(org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath("$.motifAbsence").value("Absence vérifiée"));
        }
        assertThat(jdbc.queryForObject("SELECT absence_admin_id FROM reservations WHERE id = ?", Long.class, reservation.getId())).isEqualTo(admin.getId());
        assertThat(voyageurService.getRestrictions(reservation.getVoyageur().getId())).isEmpty();
        Administrateur autre = administrateurs.saveAndFlush(Administrateur.builder().matricule(UUID.randomUUID().toString())
                .nom("Autre").prenom("Agence").email(UUID.randomUUID() + "@example.test")
                .passwordHash("not-used-for-login").typeAdministrateur(TypeAdministrateur.AGENCE).build());
        mvc.perform(org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post(endpoint)
                .with(org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.user(autre.getEmail()).roles("ADMIN"))
                .contentType("application/json").content("{\"motif\":\"Non autorisé\"}"))
                .andExpect(org.springframework.test.web.servlet.result.MockMvcResultMatchers.status().isBadRequest());
        mvc.perform(org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get("/api/voyageurs/" + reservation.getVoyageur().getId() + "/restrictions")
                .with(org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.user("client").roles("VOYAGEUR")))
                .andExpect(org.springframework.test.web.servlet.result.MockMvcResultMatchers.status().isForbidden());
    }

    @Test
    void detteExigibleBloqueLePaiementSansConfondreLesDemandesEnAttente() {
        Trajet trajet = trajetVide();
        Reservation demande = demande(trajet);
        Long clientId = demande.getVoyageur().getId();
        assertThat(voyageurService.hasOutstandingBalance(clientId)).isFalse();
        jdbc.update("UPDATE voyageurs SET solde = 25 WHERE id = ?", clientId);
        assertThatThrownBy(() -> paiementService.pay(demande.getId(), clientId)).isInstanceOf(BusinessException.class).hasMessageContaining("impayé");
        assertThat(jdbc.queryForObject("SELECT statut FROM paiements WHERE reservation_id = ?", String.class, demande.getId())).isEqualTo("EN_ATTENTE");
        assertThat(voyageurService.getRestrictions(clientId)).isEmpty();
    }

    @Test
    void quatrePaiementsPuisAnnulationLiberentUnePlaceSansFacturerLeChauffeur() {
        Trajet trajet = trajetVide();
        List<Reservation> demandes = java.util.stream.IntStream.range(0, 5).mapToObj(i -> demande(trajet)).toList();
        assertThat(trajets.findById(trajet.getId()).orElseThrow().getNbPassagersActuels()).isZero();
        for (int i = 0; i < 4; i++) paiementService.pay(demandes.get(i).getId(), demandes.get(i).getVoyageur().getId());
        assertThat(trajets.findById(trajet.getId()).orElseThrow().getNbPassagersActuels()).isEqualTo(4);
        assertThat(jdbc.queryForObject("SELECT sum(p.montant) FROM paiements p JOIN reservations r ON r.id = p.reservation_id WHERE r.trajet_id = ? AND p.statut = 'PAYE'",
                java.math.BigDecimal.class, trajet.getId())).isEqualByComparingTo("10000.00");
        Reservation cinquieme = demandes.get(4);
        assertThatThrownBy(() -> paiementService.pay(cinquieme.getId(), cinquieme.getVoyageur().getId()))
                .isInstanceOf(BusinessException.class).hasMessageContaining("complet");
        assertThat(reservations.findById(cinquieme.getId()).orElseThrow().getStatut()).isEqualTo(StatutReservation.EN_ATTENTE);
        assertThatThrownBy(() -> reservationService.cancelForUser(demandes.get(0).getId(), voyageur().getId()))
                .isInstanceOf(org.springframework.security.access.AccessDeniedException.class);
        reservationService.cancelForUser(demandes.get(0).getId(), trajet.getChauffeur().getId());
        assertThat(trajets.findById(trajet.getId()).orElseThrow().getNbPassagersActuels()).isEqualTo(3);
        paiementService.pay(cinquieme.getId(), cinquieme.getVoyageur().getId());
        assertThat(trajets.findById(trajet.getId()).orElseThrow().getNbPassagersActuels()).isEqualTo(4);
        assertThat(reservations.findByTrajetId(trajet.getId())).hasSize(5);
        assertThat(reservations.existsByTrajetIdAndVoyageurId(trajet.getId(), trajet.getChauffeur().getId())).isFalse();
    }

    @Test
    void deuxAnnulationsConcurrentesNeRemboursentEtNeLiberentLaPlaceQuUneFois() throws Exception {
        Trajet trajet = trajetVide();
        Reservation demande = demande(trajet);
        Long clientId = demande.getVoyageur().getId();
        var paiement = paiementService.pay(demande.getId(), clientId);
        assertThat(paiement.getMontant()).isEqualByComparingTo("2500");
        assertThatThrownBy(() -> paiementService.pay(demande.getId(), clientId))
                .isInstanceOf(BusinessException.class);
        CyclicBarrier barrier = new CyclicBarrier(2);
        Callable<Boolean> annuler = () -> {
            try {
                new TransactionTemplate(transactionManager).executeWithoutResult(status -> {
                    reservations.findById(demande.getId()).orElseThrow();
                    try {
                        barrier.await(10, TimeUnit.SECONDS);
                    } catch (InterruptedException exception) {
                        Thread.currentThread().interrupt();
                        throw new IllegalStateException(exception);
                    } catch (BrokenBarrierException | TimeoutException exception) {
                        throw new IllegalStateException(exception);
                    }
                    reservationService.cancelForUser(demande.getId(), clientId);
                });
                return true;
            } catch (BusinessException exception) {
                assertThat(exception).hasMessageContaining("déjà annulée");
                return false;
            }
        };
        try (ExecutorService executor = Executors.newFixedThreadPool(2)) {
            Future<Boolean> premier = executor.submit(annuler);
            Future<Boolean> second = executor.submit(annuler);
            assertThat(List.of(premier.get(30, TimeUnit.SECONDS), second.get(30, TimeUnit.SECONDS)))
                    .containsExactlyInAnyOrder(true, false);
        }
        assertThat(reservations.findByVoyageurId(clientId)).singleElement().satisfies(historique -> {
            assertThat(historique.getId()).isEqualTo(demande.getId());
            assertThat(historique.getStatut()).isEqualTo(StatutReservation.ANNULEE);
        });
        var rembourse = paiementService.getByReservationId(demande.getId());
        assertThat(rembourse.getId()).isEqualTo(paiement.getId());
        assertThat(rembourse.getStatut()).isEqualTo(StatutPaiement.REMBOURSE);
        assertThat(rembourse.getMontant()).isEqualByComparingTo("2500");
        assertThat(trajets.findById(trajet.getId()).orElseThrow().getNbPassagersActuels()).isZero();
    }

    @Test
    void annulationSansPaiementConserveHistoriqueSansRemboursement() {
        Trajet trajet = trajetVide();
        Reservation demande = demande(trajet);
        reservationService.cancelForUser(demande.getId(), demande.getVoyageur().getId());

        assertThat(reservations.findById(demande.getId()).orElseThrow().getStatut())
                .isEqualTo(StatutReservation.ANNULEE);
        var paiement = paiementService.getByReservationId(demande.getId());
        assertThat(paiement.getStatut()).isEqualTo(StatutPaiement.ANNULE);
        assertThat(paiement.getDatePaiement()).isNull();
        assertThat(trajets.findById(trajet.getId()).orElseThrow().getNbPassagersActuels()).isZero();
    }

    @Test
    void rollbackAnnulationConserveReservationPaiementEtPlaceConfirmes() {
        Trajet trajet = trajetVide();
        Reservation demande = demande(trajet);
        Long clientId = demande.getVoyageur().getId();
        paiementService.pay(demande.getId(), clientId);

        var transaction = new TransactionTemplate(transactionManager);
        transaction.executeWithoutResult(status -> {
            reservationService.cancelForUser(demande.getId(), clientId);
            assertThat(reservations.findById(demande.getId()).orElseThrow().getStatut())
                    .isEqualTo(StatutReservation.ANNULEE);
            assertThat(paiementService.getByReservationId(demande.getId()).getStatut())
                    .isEqualTo(StatutPaiement.REMBOURSE);
            assertThat(trajets.findById(trajet.getId()).orElseThrow().getNbPassagersActuels()).isZero();
            status.setRollbackOnly();
        });

        assertThat(reservations.findById(demande.getId()).orElseThrow().getStatut())
                .isEqualTo(StatutReservation.CONFIRMEE);
        assertThat(paiementService.getByReservationId(demande.getId()).getStatut())
                .isEqualTo(StatutPaiement.PAYE);
        assertThat(trajets.findById(trajet.getId()).orElseThrow().getNbPassagersActuels()).isEqualTo(1);
    }

    @ParameterizedTest(name = "{0} → HTTP {2}")
    @CsvSource({
            "24 heures avant,86400,204",
            "1 heure avant,3600,204",
            "1 minute avant,60,204",
            "1 seconde avant,1,204",
            "au départ,0,400",
            "1 seconde après,-1,400",
            "après la fin,-5401,400"
    })
    void delaiAnnulationAbidjan(String cas, long secondesAvantDepart, int statutHttp) throws Exception {
        Trajet trajet = trajetVide();
        Reservation demande = demande(trajet);
        paiementService.pay(demande.getId(), demande.getVoyageur().getId());
        var paiementAvant = paiementService.getByReservationId(demande.getId());
        var trajetPersistant = trajets.findById(trajet.getId()).orElseThrow();
        Instant instant = trajetPersistant.getDateDebut().atZone(ZONE).toInstant().minusSeconds(secondesAvantDepart);
        when(clock.instant()).thenReturn(instant);

        mvc.perform(patch("/api/reservations/{id}/cancel", demande.getId())
                        .with(user(demande.getVoyageur().getMatricule()).roles("VOYAGEUR")))
                .andExpect(status().is(statutHttp));

        boolean annulee = statutHttp == 204;
        var paiementApres = paiementService.getByReservationId(demande.getId());
        assertThat(reservations.findById(demande.getId()).orElseThrow().getStatut())
                .as(cas).isEqualTo(annulee ? StatutReservation.ANNULEE : StatutReservation.CONFIRMEE);
        assertThat(paiementApres.getStatut()).isEqualTo(annulee ? StatutPaiement.REMBOURSE : StatutPaiement.PAYE);
        assertThat(paiementApres.getId()).isEqualTo(paiementAvant.getId());
        assertThat(paiementApres.getMontant()).isEqualByComparingTo("2500");
        assertThat(paiementApres.getDatePaiement()).isEqualTo(paiementAvant.getDatePaiement());
        assertThat(trajets.findById(trajet.getId()).orElseThrow().getNbPassagersActuels())
                .isEqualTo(annulee ? 0 : 1);
        assertThat(restrictions.findByVoyageurIdOrderByDateFinDescIdDesc(demande.getVoyageur().getId())).isEmpty();
    }

    @Test
    void uneDemandePostgresExpireSansModifierLesPaiementsHistoriques() {
        Trajet trajet = trajetVide();
        Reservation r = demande(trajet);
        jdbc.update("UPDATE reservations SET created_at = ? WHERE id = ?",
                java.sql.Timestamp.valueOf(LocalDateTime.now(com.transport.gestiontransport.config.TransportLocalisation.ZONE).minusHours(1)), r.getId());
        reservationService.expirePendingReservations();
        assertThat(reservations.findById(r.getId()).orElseThrow().getStatut()).isEqualTo(StatutReservation.EXPIREE);
        assertThat(trajets.findById(trajet.getId()).orElseThrow().getNbPassagersActuels()).isZero();
        assertThat(jdbc.queryForObject("SELECT statut FROM paiements WHERE reservation_id = ?", String.class, r.getId()))
                .isEqualTo("ANNULE");
        assertThat(voyageurs.findById(trajet.getChauffeur().getId()).orElseThrow().getSolde()).isZero();
    }

    @Test
    void renouvelleLaDemandeEchueSurPostgresPuisConfirmeUneSeulePlace() {
        Trajet trajet = trajetVide();
        Reservation ancienne = demande(trajet);
        jdbc.update("UPDATE reservations SET created_at = ? WHERE id = ?",
                java.sql.Timestamp.valueOf(LocalDateTime.now(ZONE).minusHours(1)), ancienne.getId());

        Reservation nouvelle = reservationService.create(trajet.getId(), ancienne.getVoyageur().getId(), ancienne.getVoyageur().getId());

        assertThat(nouvelle.getId()).isNotEqualTo(ancienne.getId());
        assertThat(reservations.findById(ancienne.getId()).orElseThrow().getStatut()).isEqualTo(StatutReservation.EXPIREE);
        assertThat(paiementService.getByReservationId(ancienne.getId()).getStatut()).isEqualTo(StatutPaiement.ANNULE);
        assertThat(reservations.countByTrajetIdAndStatutIn(trajet.getId(), List.of(StatutReservation.EN_ATTENTE, StatutReservation.CONFIRMEE))).isEqualTo(1);
        assertThat(trajets.findById(trajet.getId()).orElseThrow().getNbPassagersActuels()).isZero();

        paiementService.pay(nouvelle.getId(), nouvelle.getVoyageur().getId());
        assertThat(reservations.findById(nouvelle.getId()).orElseThrow().getStatut()).isEqualTo(StatutReservation.CONFIRMEE);
        assertThat(trajets.findById(trajet.getId()).orElseThrow().getNbPassagersActuels()).isEqualTo(1);
        assertThat(paiementService.getByReservationId(nouvelle.getId()).getMontant()).isEqualByComparingTo("2500");
    }

    @Test
    void concurrentReservationsMustNotSellTheLastPlaceTwice() throws Exception {
        Trajet trajet = trajetVide();
        for (int i = 0; i < 3; i++) {
            Reservation r = demande(trajet);
            paiementService.pay(r.getId(), r.getVoyageur().getId());
        }
        Reservation premier = demande(trajet);
        Reservation second = demande(trajet);
        CyclicBarrier readBarrier = new CyclicBarrier(2);
        ExecutorService executor = Executors.newFixedThreadPool(2);
        try {
            Future<Boolean> a = executor.submit(() -> payer(trajet.getId(), premier, readBarrier));
            Future<Boolean> b = executor.submit(() -> payer(trajet.getId(), second, readBarrier));
            int successes = (a.get(30, TimeUnit.SECONDS) ? 1 : 0) + (b.get(30, TimeUnit.SECONDS) ? 1 : 0);
            assertThat(successes).as("un seul paiement peut confirmer la dernière place").isEqualTo(1);
            assertThat(reservations.findByTrajetId(trajet.getId()).stream()
                    .filter(r -> r.getStatut() == StatutReservation.CONFIRMEE)).hasSize(4);
            assertThat(trajets.findById(trajet.getId()).orElseThrow().getNbPassagersActuels()).isEqualTo(4);
        } finally {
            executor.shutdownNow();
        }
    }

    @Test
    void apiReserveOrganisateurEtAffecteChauffeurAgencePourLePrive() throws Exception {
        Trajet existant = trajetVide();
        Voyageur chauffeur = voyageurs.findById(existant.getChauffeur().getId()).orElseThrow();
        jdbc.update("INSERT INTO chauffeurs_agence(code, agence_id, nom) SELECT ?, agence_id, ? FROM vehicules WHERE id = ?",
                UUID.randomUUID().toString(), "Aya", existant.getVehicule().getId());
        var request = com.transport.gestiontransport.GeographieTestRequests.create(existant.getVehicule().getId(),
                LocalDateTime.now(com.transport.gestiontransport.config.TransportLocalisation.ZONE).plusDays(4).withHour(10).withMinute(0), "PRIVE", DestinationIvoirienne.YOPOUGON, DestinationIvoirienne.PLATEAU, false, null);
        mvc.perform(org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post("/api/trajets")
                .with(org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.user(chauffeur.getMatricule()).roles("VOYAGEUR"))
                .contentType("application/json").content(json.writeValueAsString(request)))
                .andExpect(org.springframework.test.web.servlet.result.MockMvcResultMatchers.status().isCreated())
                .andExpect(org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath("$.organisateurId").value(chauffeur.getId()))
                .andExpect(org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath("$.chauffeurNom").value("Aya"))
                .andExpect(org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath("$.chauffeurId").doesNotExist())
                .andExpect(org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath("$.placesRestantes").value(3))
                .andExpect(org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath("$.villeDepart").value("YOPOUGON"));
        existant.setTypeTrajet(TypeTrajet.PRIVE);
        trajets.saveAndFlush(existant);
        mvc.perform(org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get("/api/trajets/" + existant.getId())
                .with(org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.user(voyageur().getMatricule()).roles("VOYAGEUR")))
                .andExpect(org.springframework.test.web.servlet.result.MockMvcResultMatchers.status().isForbidden());
        mvc.perform(org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post("/api/trajets")
                .contentType("application/json").content(json.writeValueAsString(request)))
                .andExpect(org.springframework.test.web.servlet.result.MockMvcResultMatchers.status().isUnauthorized());
    }

    @Test
    void uneRessourceHistoriqueNestPasMiseEnServiceAutomatiquement() {
        Trajet trajet = trajetVide();
        Long id = jdbc.queryForObject("INSERT INTO vehicules(nom, agence_id) VALUES ('Ressource historique à qualifier', ?) RETURNING id",
                Long.class, trajet.getVehicule().getAgence().getId());
        assertThat(jdbc.queryForObject("SELECT disponible FROM vehicules WHERE id = ?", Boolean.class, id)).isFalse();
    }

    @Test
    void organisateurDistinctConsulteSonTrajetPriveAvecLeBonChauffeur() throws Exception {
        Trajet trajet = trajetVide();
        Voyageur client = voyageur();
        trajet.setOrganisateur(client);
        trajet.setTypeTrajet(TypeTrajet.PRIVE);
        trajets.saveAndFlush(trajet);
        mvc.perform(org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get("/api/trajets/" + trajet.getId())
                .with(org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.user(client.getMatricule()).roles("VOYAGEUR")))
                .andExpect(org.springframework.test.web.servlet.result.MockMvcResultMatchers.status().isOk())
                .andExpect(org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath("$.organisateurId").value(client.getId()))
                .andExpect(org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath("$.chauffeurId").value(trajet.getChauffeur().getId()));
    }

    @Test
    void apiReserveSansIdentifiantDemandeurFourniParLeNavigateur() throws Exception {
        Trajet trajet = trajetVide();
        Voyageur client = voyageur();
        mvc.perform(org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post("/api/reservations")
                .with(org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.user(client.getMatricule()).roles("VOYAGEUR"))
                .contentType("application/json").content(json.writeValueAsString(java.util.Map.of("trajetId", trajet.getId(), "voyageurId", client.getId()))))
                .andExpect(org.springframework.test.web.servlet.result.MockMvcResultMatchers.status().isCreated())
                .andExpect(org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath("$.paiement.montant").value(2500));
    }

    @Test
    void apiRechercheMonsBruxellesEtExposeLaListeDesVilles() throws Exception {
        trajetVide();
        mvc.perform(org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get("/api/trajets/public")
                .param("depart", "YOPOUGON").param("arrivee", "PLATEAU"))
                .andExpect(org.springframework.test.web.servlet.result.MockMvcResultMatchers.status().isOk())
                .andExpect(org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath("$[0].villeDepart").value("YOPOUGON"));
        mvc.perform(org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get("/api/trajets/villes"))
                .andExpect(org.springframework.test.web.servlet.result.MockMvcResultMatchers.status().isOk())
                .andExpect(org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath("$.length()").value(40))
                .andExpect(org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath("$[0].code").value("ABIDJAN"))
                .andExpect(org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath("$[0].groupe").value("ABIDJAN"));
        mvc.perform(org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get("/api/trajets/public").param("depart", "INCONNU"))
                .andExpect(org.springframework.test.web.servlet.result.MockMvcResultMatchers.status().isBadRequest());
    }

    private boolean payer(Long trajetId, Reservation demande, CyclicBarrier barrier) {
        try {
            new TransactionTemplate(transactionManager).executeWithoutResult(status -> {
                trajets.findById(trajetId).orElseThrow();
                try { barrier.await(10, TimeUnit.SECONDS); }
                catch (Exception ex) { throw new IllegalStateException(ex); }
                paiementService.pay(demande.getId(), demande.getVoyageur().getId());
            });
            return true;
        } catch (BusinessException ex) {
            return false;
        }
    }
}
