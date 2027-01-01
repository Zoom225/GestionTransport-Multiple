package com.transport.gestiontransport.service;

import java.math.BigDecimal;

import com.transport.gestiontransport.entity.*;
import com.transport.gestiontransport.entity.enums.*;
import com.transport.gestiontransport.exception.BusinessException;
import com.transport.gestiontransport.exception.ResourceNotFoundException;
import com.transport.gestiontransport.repository.PaiementRepository;
import com.transport.gestiontransport.repository.ReservationRepository;
import com.transport.gestiontransport.service.impl.ReservationServiceImpl;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.time.LocalDate;
import java.time.LocalTime;
import java.time.Clock;
import java.time.Instant;
import java.time.LocalDateTime;
import java.util.List;
import java.util.Optional;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;

import static com.transport.gestiontransport.config.TransportLocalisation.ZONE;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.assertj.core.api.AssertionsForClassTypes.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.argThat;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
@DisplayName("Tests de ReservationService")
class ReservationServiceTest {

    @Mock
    private ReservationRepository reservationRepository;

    @Mock
    private PaiementRepository paiementRepository;

    @Mock
    private com.transport.gestiontransport.repository.TrajetRepository trajetRepository;

    @Mock
    private VoyageurService voyageurService;

    @Mock
    private jakarta.persistence.EntityManager entityManager;

    @Mock private com.transport.gestiontransport.service.impl.AdminAuthorizationService adminAuthorizationService;
    @Mock private com.transport.gestiontransport.service.impl.VoyageurEligibilityService eligibilityService;
    @Mock private Clock clock;

    @Mock org.springframework.context.ApplicationEventPublisher evenements;
    @InjectMocks
    private ReservationServiceImpl reservationService;

    private Agence agence;
    private Agence agenceB;
    private Vehicule vehicule;
    private Voyageur organisateur;
    private Voyageur passager;
    private Voyageur passagerAgenceB;
    private Trajet trajetPrive;
    private Trajet trajetPublic;
    private Trajet trajetComplet;

    @Nested
    class SanctionsTests {
        private Reservation reservationPayee() {
            Reservation reservation = Reservation.builder().trajet(trajetPublic).voyageur(passager)
                    .statut(StatutReservation.CONFIRMEE).paiement(com.transport.gestiontransport.entity.Paiement.builder()
                            .montant(new BigDecimal("2500.00")).statut(com.transport.gestiontransport.entity.enums.StatutPaiement.PAYE).build()).build();
            reservation.setId(90L);
            when(reservationRepository.findById(90L)).thenReturn(Optional.of(reservation));
            lenient().when(trajetRepository.findById(trajetPublic.getId())).thenReturn(Optional.of(trajetPublic));
            return reservation;
        }

        private void activer(String champ, Object valeur) {
            org.springframework.test.util.ReflectionTestUtils.setField(reservationService, champ, valeur);
        }

        @Test void absenceRefuseeSansAdministrateur() {
            assertThatThrownBy(() -> reservationService.declarerAbsence(90L, "Absence vérifiée"))
                    .isInstanceOf(org.springframework.security.access.AccessDeniedException.class);
            verifyNoInteractions(voyageurService, reservationRepository);
        }

        @Test void absenceFutureRefusee() {
            reservationPayee();
            when(adminAuthorizationService.isAdmin()).thenReturn(true);
            assertThatThrownBy(() -> reservationService.declarerAbsence(90L, "Absence vérifiée"))
                    .isInstanceOf(BusinessException.class);
            verifyNoInteractions(voyageurService);
        }

        @Test void declarationExpliciteIdempotenteSansSanctionParDefaut() {
            Reservation reservation = reservationPayee();
            trajetPublic.setDateDebut(java.time.LocalDateTime.now(com.transport.gestiontransport.config.TransportLocalisation.ZONE).minusHours(1));
            when(adminAuthorizationService.isAdmin()).thenReturn(true);
            reservationService.declarerAbsence(90L, "Absence vérifiée par téléphone");
            reservationService.declarerAbsence(90L, "Ne pas réécrire la première déclaration");
            assertThat(reservation.getMotifAbsence()).isEqualTo("Absence vérifiée par téléphone");
            assertThat(reservation.getAbsenceDeclareeLe()).isNotNull();
            verify(reservationRepository).save(reservation);
            verifyNoInteractions(voyageurService);
        }

        @Test void absenceAvecPolitiqueValideeAppliqueUneSeuleRestriction() {
            Reservation reservation = reservationPayee();
            trajetPublic.setDateDebut(java.time.LocalDateTime.now(com.transport.gestiontransport.config.TransportLocalisation.ZONE).minusHours(1));
            when(adminAuthorizationService.isAdmin()).thenReturn(true);
            activer("absenceActive", true);
            reservationService.declarerAbsence(90L, "Absence injustifiée vérifiée");
            reservationService.declarerAbsence(90L, "Absence injustifiée vérifiée");
            verify(voyageurService).addRestrictionPourEvenement(eq(passager.getId()), eq("absence:90"), anyString());
            assertThat(reservation.getStatut()).isEqualTo(StatutReservation.CONFIRMEE);
        }

        @Test void annulationTardiveClientConfirmeDeclencheLaPolitiqueActivee() {
            reservationPayee();
            trajetPublic.setDateDebut(java.time.LocalDateTime.now(com.transport.gestiontransport.config.TransportLocalisation.ZONE).plusHours(1));
            activer("annulationTardiveActive", true);
            activer("seuilAnnulationHeures", 2);
            reservationService.cancelForUser(90L, passager.getId());
            verify(voyageurService).addRestrictionPourEvenement(eq(passager.getId()), eq("annulation-client:90"), anyString());
        }

        @ParameterizedTest(name = "sanction active={0}, départ dans {1} s")
        @CsvSource({"false,1,false", "true,86401,false", "true,86400,true", "true,1,true", "true,0,false"})
        void sanctionFacultativeRespecteLesBornes(boolean active, long secondes, boolean sanction) {
            var instant = Instant.parse("2030-01-15T12:00:00Z");
            when(clock.instant()).thenReturn(instant);
            Reservation reservation = reservationPayee();
            trajetPublic.setDateDebut(LocalDateTime.ofInstant(instant.plusSeconds(secondes), ZONE));
            if (active) {
                activer("annulationTardiveActive", true);
                activer("seuilAnnulationHeures", 24);
            }

            if (secondes == 0) {
                assertThatThrownBy(() -> reservationService.cancelForUser(90L, passager.getId()))
                        .isInstanceOf(BusinessException.class).hasMessageContaining("dès le départ");
                assertThat(reservation.getStatut()).isEqualTo(StatutReservation.CONFIRMEE);
            } else {
                reservationService.cancelForUser(90L, passager.getId());
                assertThat(reservation.getStatut()).isEqualTo(StatutReservation.ANNULEE);
                assertThat(reservation.getPaiement().getStatut()).isEqualTo(StatutPaiement.REMBOURSE);
            }
            if (sanction) {
                verify(voyageurService).addRestrictionPourEvenement(eq(passager.getId()), eq("annulation-client:90"), anyString());
            } else {
                verifyNoInteractions(voyageurService);
            }
        }

        @Test void chauffeurAnnulantUnClientNeSanctionnePasCeClient() {
            reservationPayee();
            trajetPublic.setDateDebut(java.time.LocalDateTime.now(com.transport.gestiontransport.config.TransportLocalisation.ZONE).plusHours(1));
            activer("annulationTardiveActive", true);
            activer("seuilAnnulationHeures", 2);
            reservationService.cancelForUser(90L, organisateur.getId());
            verifyNoInteractions(voyageurService);
        }

        @Test void demandeNonPayeeAnnuleeNeCreePasDeDetteNiSanction() {
            Reservation reservation = reservationPayee();
            reservation.setStatut(StatutReservation.EN_ATTENTE);
            reservation.getPaiement().setStatut(com.transport.gestiontransport.entity.enums.StatutPaiement.EN_ATTENTE);
            trajetPublic.setDateDebut(java.time.LocalDateTime.now(com.transport.gestiontransport.config.TransportLocalisation.ZONE).plusHours(1));
            activer("annulationTardiveActive", true);
            activer("seuilAnnulationHeures", 2);
            reservationService.cancelForUser(90L, passager.getId());
            verifyNoInteractions(voyageurService);
            assertThat(reservation.getPaiement().getStatut()).isEqualTo(com.transport.gestiontransport.entity.enums.StatutPaiement.ANNULE);
        }

        @Test void annulationsChauffeurSanctionneesSeulementAuSeuilValide() {
            when(trajetRepository.findById(trajetPublic.getId())).thenReturn(Optional.of(trajetPublic));
            when(reservationRepository.findByTrajetId(trajetPublic.getId())).thenReturn(java.util.List.of());
            activer("annulationChauffeurActive", true);
            activer("seuilAnnulationsChauffeur", 3);
            activer("fenetreChauffeurJours", 30);
            when(trajetRepository.countByChauffeurIdAndStatutAndDateAnnulationAfter(eq(organisateur.getId()), any(), any())).thenReturn(3L);
            reservationService.cancelTrajet(trajetPublic.getId(), organisateur.getId());
            assertThat(trajetPublic.getDateAnnulation()).isNotNull();
            verify(voyageurService).addRestrictionPourEvenement(eq(organisateur.getId()), eq("annulation-chauffeur:" + trajetPublic.getId()), anyString());
        }
    }

    @BeforeEach
    void setUp() {
        lenient().when(clock.instant()).thenAnswer(invocation -> Instant.now());
        lenient().when(clock.getZone()).thenReturn(ZONE);
        agenceB = Agence.builder()
                .nom("Agence Paris")
                .build();
        agenceB.setId(2L);

        agence = Agence.builder()
                .nom("Agence Lyon")
                .build();
        agence.setId(1L);

        vehicule = Vehicule.builder()
                .nom("Peugeot 308")
                .agence(agence)
                .build();
        vehicule.setId(1L);

        organisateur = Voyageur.builder()
                .matricule("G1001")
                .nom("Martin")
                .prenom("Lucas")
                .typeVoyageur(TypeVoyageur.GLOBAL)
                .solde(new BigDecimal("0.00"))
                .agence(null)
                .build();
        organisateur.setId(1L);

        passager = Voyageur.builder()
                .matricule("G1002")
                .nom("Dupont")
                .prenom("Julie")
                .typeVoyageur(TypeVoyageur.GLOBAL)
                .solde(new BigDecimal("0.00"))
                .agence(null)
                .build();
        passager.setId(2L);

        // voyageur rattaché à un autre agence → ne peut pas réserver sur agenceLyon
        passagerAgenceB = Voyageur.builder()
                .matricule("S20001")
                .nom("Leclerc")
                .prenom("Paul")
                .typeVoyageur(TypeVoyageur.AGENCE)
                .solde(new BigDecimal("0.00"))
                .agence(agenceB)
                .build();
        passagerAgenceB.setId(3L);

        trajetPrive = Trajet.builder()
                .vehicule(vehicule)
                .chauffeur(organisateur)
                .villeDepart(DestinationIvoirienne.YOPOUGON).villeArrivee(DestinationIvoirienne.PLATEAU)
                .dateDebut(java.time.LocalDateTime.of(LocalDate.now(com.transport.gestiontransport.config.TransportLocalisation.ZONE).plusDays(3), LocalTime.of(15, 0)))
                .dateFin(java.time.LocalDateTime.of(LocalDate.now(com.transport.gestiontransport.config.TransportLocalisation.ZONE).plusDays(3), LocalTime.of(16, 30)))
                .typeTrajet(TypeTrajet.PRIVE)
                .statut(StatutTrajet.PLANIFIE)
                .nbPassagersActuels(1)
                .prixTotal(new BigDecimal("10000.00"))
                .prixParPassager(new BigDecimal("2500.00"))
                .build();
        trajetPrive.setId(10L);

        trajetPublic = Trajet.builder()
                .vehicule(vehicule)
                .chauffeur(organisateur)
                .villeDepart(DestinationIvoirienne.YOPOUGON).villeArrivee(DestinationIvoirienne.PLATEAU)
                .dateDebut(java.time.LocalDateTime.of(LocalDate.now(com.transport.gestiontransport.config.TransportLocalisation.ZONE).plusDays(3), LocalTime.of(17, 0)))
                .dateFin(java.time.LocalDateTime.of(LocalDate.now(com.transport.gestiontransport.config.TransportLocalisation.ZONE).plusDays(3), LocalTime.of(18, 30)))
                .typeTrajet(TypeTrajet.PUBLIC)
                .statut(StatutTrajet.PLANIFIE)
                .nbPassagersActuels(1)
                .prixTotal(new BigDecimal("10000.00"))
                .prixParPassager(new BigDecimal("2500.00"))
                .build();
        trajetPublic.setId(11L);

        trajetComplet = Trajet.builder()
                .vehicule(vehicule)
                .chauffeur(organisateur)
                .villeDepart(DestinationIvoirienne.YOPOUGON).villeArrivee(DestinationIvoirienne.PLATEAU)
                .dateDebut(java.time.LocalDateTime.of(LocalDate.now(com.transport.gestiontransport.config.TransportLocalisation.ZONE).plusDays(3), LocalTime.of(19, 0)))
                .dateFin(java.time.LocalDateTime.of(LocalDate.now(com.transport.gestiontransport.config.TransportLocalisation.ZONE).plusDays(3), LocalTime.of(20, 30)))
                .typeTrajet(TypeTrajet.PUBLIC)
                .statut(StatutTrajet.COMPLET)
                .nbPassagersActuels(4)
                .prixTotal(new BigDecimal("10000.00"))
                .prixParPassager(new BigDecimal("2500.00"))
                .build();
        trajetComplet.setId(12L);
    }

    @org.junit.jupiter.params.ParameterizedTest
    @org.junit.jupiter.params.provider.CsvSource({"GLOBAL,21,true", "GLOBAL,22,false", "AGENCE,14,true", "AGENCE,15,false", "LIBRE,5,true", "LIBRE,6,false"})
    void respecteLaFenetreDeChaqueCategorie(TypeVoyageur categorie, int jours, boolean autorisee) {
        passager.setTypeVoyageur(categorie);
        passager.setAgence(agence);
        trajetPublic.setDateDebut(LocalDate.now(com.transport.gestiontransport.config.TransportLocalisation.ZONE).plusDays(jours).atTime(12, 0));
        when(trajetRepository.findById(11L)).thenReturn(Optional.of(trajetPublic));
        when(voyageurService.getById(2L)).thenReturn(passager);
        if (autorisee) {
            when(reservationRepository.save(any())).thenAnswer(inv -> inv.getArgument(0));
            when(paiementRepository.save(any())).thenAnswer(inv -> inv.getArgument(0));
            assertThat(reservationService.create(11L, 2L, 2L).getStatut()).isEqualTo(StatutReservation.EN_ATTENTE);
            assertThat(trajetPublic.getNbPassagersActuels()).isEqualTo(1);
        } else {
            assertThatThrownBy(() -> reservationService.create(11L, 2L, 2L))
                    .isInstanceOf(BusinessException.class).hasMessageContaining("jours à l'avance");
            verifyNoInteractions(reservationRepository, paiementRepository);
        }
    }

    @Test
    void leChauffeurNeReservePasUnePlaceClient() {
        when(trajetRepository.findById(11L)).thenReturn(Optional.of(trajetPublic));
        when(voyageurService.getById(1L)).thenReturn(organisateur);
        assertThatThrownBy(() -> reservationService.create(11L, 1L, 1L))
                .isInstanceOf(BusinessException.class).hasMessageContaining("chauffeur ne réserve");
        verifyNoInteractions(reservationRepository, paiementRepository);
    }

    @Test
    void unAncienTarifNestPasRevenduAutomatiquementAuNouveauPrix() {
        trajetPublic.setPrixParPassager(new BigDecimal("15.00"));
        when(trajetRepository.findById(11L)).thenReturn(Optional.of(trajetPublic));
        when(voyageurService.getById(2L)).thenReturn(passager);
        assertThatThrownBy(() -> reservationService.create(11L, 2L, 2L))
                .isInstanceOf(BusinessException.class).hasMessageContaining("historique");
        verifyNoInteractions(reservationRepository, paiementRepository);
        assertThat(trajetPublic.getPrixParPassager()).isEqualByComparingTo("15.00");
    }

    @Test
    void uneDemandeExpireSansDetteEtSansModifierLesPlacesConfirmees() {
        Reservation demande = Reservation.builder().trajet(trajetPublic).voyageur(passager)
                .statut(StatutReservation.EN_ATTENTE)
                .paiement(Paiement.builder().montant(new BigDecimal("2500.00")).statut(StatutPaiement.EN_ATTENTE).build()).build();
        demande.setCreatedAt(java.time.LocalDateTime.now(com.transport.gestiontransport.config.TransportLocalisation.ZONE).minusHours(1));
        when(reservationRepository.findByStatutOrderByTrajetIdAscIdAsc(StatutReservation.EN_ATTENTE))
                .thenReturn(java.util.List.of(demande));
        when(trajetRepository.findById(11L)).thenReturn(Optional.of(trajetPublic));
        reservationService.expirePendingReservations();
        assertThat(demande.getStatut()).isEqualTo(StatutReservation.EXPIREE);
        assertThat(demande.getPaiement().getStatut()).isEqualTo(StatutPaiement.ANNULE);
        assertThat(trajetPublic.getNbPassagersActuels()).isEqualTo(1);
        assertThat(organisateur.getSolde()).isZero();
    }

    @Test
    void renouvelleUneDemandePubliqueEchueSansModifierLeTrajetNiLesPlacesConfirmees() {
        Reservation ancienne = Reservation.builder().trajet(trajetPublic).voyageur(passager)
                .statut(StatutReservation.EN_ATTENTE)
                .paiement(Paiement.builder().montant(new BigDecimal("2500.00")).statut(StatutPaiement.EN_ATTENTE).build()).build();
        ancienne.setCreatedAt(LocalDateTime.now(com.transport.gestiontransport.config.TransportLocalisation.ZONE).minusHours(1));
        when(trajetRepository.findById(11L)).thenReturn(Optional.of(trajetPublic));
        when(voyageurService.getById(2L)).thenReturn(passager);
        when(reservationRepository.findByTrajetIdAndVoyageurIdAndStatutIn(eq(11L), eq(2L), any()))
                .thenReturn(List.of(ancienne));
        when(reservationRepository.save(any())).thenAnswer(inv -> inv.getArgument(0));
        when(paiementRepository.save(any())).thenAnswer(inv -> inv.getArgument(0));

        Reservation nouvelle = reservationService.create(11L, 2L, 2L);

        assertThat(ancienne.getStatut()).isEqualTo(StatutReservation.EXPIREE);
        assertThat(ancienne.getPaiement().getStatut()).isEqualTo(StatutPaiement.ANNULE);
        assertThat(nouvelle).isNotSameAs(ancienne);
        assertThat(nouvelle.getStatut()).isEqualTo(StatutReservation.EN_ATTENTE);
        assertThat(nouvelle.getPaiement().getMontant()).isEqualByComparingTo("2500");
        assertThat(trajetPublic.getNbPassagersActuels()).isEqualTo(1);
        assertThat(trajetPublic.getStatut()).isEqualTo(StatutTrajet.PLANIFIE);
        verify(reservationRepository).flush();
    }

    @Test
    void neRenouvellePasUneDemandePubliqueEncoreDansSonDelai() {
        Reservation ancienne = Reservation.builder().trajet(trajetPublic).voyageur(passager)
                .statut(StatutReservation.EN_ATTENTE).build();
        ancienne.setCreatedAt(LocalDateTime.now(com.transport.gestiontransport.config.TransportLocalisation.ZONE).minusMinutes(5));
        when(trajetRepository.findById(11L)).thenReturn(Optional.of(trajetPublic));
        when(voyageurService.getById(2L)).thenReturn(passager);
        when(reservationRepository.findByTrajetIdAndVoyageurIdAndStatutIn(eq(11L), eq(2L), any()))
                .thenReturn(List.of(ancienne));
        when(reservationRepository.existsByTrajetIdAndVoyageurIdAndStatutIn(eq(11L), eq(2L), any())).thenReturn(true);

        assertThatThrownBy(() -> reservationService.create(11L, 2L, 2L))
                .isInstanceOf(BusinessException.class).hasMessageContaining("déjà inscrit");
        assertThat(ancienne.getStatut()).isEqualTo(StatutReservation.EN_ATTENTE);
        verify(reservationRepository, never()).save(any());
        verifyNoInteractions(paiementRepository);
    }

    // ================================================================
    // CREATE
    // ================================================================
    @Nested
    @DisplayName("create()")
    class CreateTests {

        @Test
        @DisplayName("✅ doit créer une réservation pour un trajet PUBLIC avec un voyageur valide")
        void shouldCreateReservationForPublicTrajet() {
            when(trajetRepository.findById(11L)).thenReturn(Optional.of(trajetPublic)); // MODIFIÉ
            when(voyageurService.getById(2L)).thenReturn(passager);
                        when(reservationRepository.save(any())).thenAnswer(inv -> inv.getArgument(0));
            when(paiementRepository.save(any())).thenAnswer(inv -> inv.getArgument(0));

            Reservation result = reservationService.create(11L, 2L, 2L);

            assertThat(result).isNotNull();
            assertThat(result.getStatut()).isEqualTo(StatutReservation.EN_ATTENTE);
            assertThat(result.getVoyageur()).isEqualTo(passager);
            assertThat(result.getTrajet()).isEqualTo(trajetPublic);

            // vérifier que le paiement EN_ATTENTE est créé automatiquement
            verify(paiementRepository, times(1)).save(argThat(paiement ->
                    paiement.getMontant().compareTo(new BigDecimal("2500.00")) == 0 &&
                            paiement.getStatut() == StatutPaiement.EN_ATTENTE
            ));
            verify(trajetRepository, never()).save(any());
        }

        @Test
        @DisplayName("✅ doit créer une réservation pour un trajet PRIVE quand l'organisateur ajoute un passager")
        void shouldCreateReservationForPriveTrajetByOrganizer() {
            when(trajetRepository.findById(10L)).thenReturn(Optional.of(trajetPrive)); // MODIFIÉ
            when(voyageurService.getById(2L)).thenReturn(passager);
                        when(reservationRepository.save(any())).thenAnswer(inv -> inv.getArgument(0));
            when(paiementRepository.save(any())).thenAnswer(inv -> inv.getArgument(0));

            // l'organisateur (id=1) ajoute passager (id=2) → autorisé
            Reservation result = reservationService.create(10L, 2L, 1L);

            assertThat(result).isNotNull();
            assertThat(result.getStatut()).isEqualTo(StatutReservation.EN_ATTENTE);
            verify(trajetRepository, never()).save(any());
        }

        @Test
        @DisplayName("✅ doit créer des réservations à partir de matricules invités")
        void shouldCreateReservationsForInvites() {
            when(trajetRepository.findById(10L)).thenReturn(Optional.of(trajetPrive));
            when(voyageurService.getByMatricule("g1002")).thenReturn(passager);
            when(voyageurService.getById(2L)).thenReturn(passager);
                        when(reservationRepository.save(any())).thenAnswer(inv -> inv.getArgument(0));
            when(paiementRepository.save(any())).thenAnswer(inv -> inv.getArgument(0));

            var result = reservationService.createForInvites(10L, 1L, java.util.List.of("g1002"));

            assertThat(result.size()).isEqualTo(1);
            verify(voyageurService).getByMatricule("g1002");
            verify(trajetRepository, never()).save(any());
        }

        @Test
        @DisplayName("❌ doit lever une BusinessException quand le trajet est COMPLET")
        void shouldThrowWhenTrajetIsFull() {
            when(trajetRepository.findById(12L)).thenReturn(Optional.of(trajetComplet)); // MODIFIÉ
            when(voyageurService.getById(2L)).thenReturn(passager);

            assertThatThrownBy(() -> reservationService.create(12L, 2L, 2L))
                    .isInstanceOf(BusinessException.class)
                    .hasMessageContaining("déjà complet");

            verify(reservationRepository, never()).save(any());
        }

        @Test
        @DisplayName("❌ doit lever une BusinessException quand le trajet est ANNULE")
        void shouldThrowWhenTrajetIsCancelled() {
            trajetPublic.setStatut(StatutTrajet.ANNULE);
            when(trajetRepository.findById(11L)).thenReturn(Optional.of(trajetPublic)); // MODIFIÉ
            when(voyageurService.getById(2L)).thenReturn(passager);

            assertThatThrownBy(() -> reservationService.create(11L, 2L, 2L))
                    .isInstanceOf(BusinessException.class)
                    .hasMessageContaining("annulé");

            verify(reservationRepository, never()).save(any());
        }

        @Test
        @DisplayName("❌ doit lever une BusinessException quand le voyageur est déjà inscrit au trajet")
        void shouldThrowWhenVoyageurAlreadyRegistered() {
            when(trajetRepository.findById(11L)).thenReturn(Optional.of(trajetPublic)); // MODIFIÉ
            when(voyageurService.getById(2L)).thenReturn(passager);
            when(reservationRepository.existsByTrajetIdAndVoyageurIdAndStatutIn(eq(11L), eq(2L), any())).thenReturn(true);

            assertThatThrownBy(() -> reservationService.create(11L, 2L, 2L))
                    .isInstanceOf(BusinessException.class)
                    .hasMessageContaining("déjà inscrit");

            verify(reservationRepository, never()).save(any());
        }

        @Test
        @DisplayName("❌ doit lever une BusinessException quand le voyageur a une restriction active")
        void shouldThrowWhenVoyageurHasActiveRestriction() {
            when(trajetRepository.findById(11L)).thenReturn(Optional.of(trajetPublic)); // MODIFIÉ
            when(voyageurService.getById(2L)).thenReturn(passager);
            doThrow(new BusinessException("restriction active")).when(eligibilityService).verifier(2L, false);

            assertThatThrownBy(() -> reservationService.create(11L, 2L, 2L))
                    .isInstanceOf(BusinessException.class)
                    .hasMessageContaining("restriction active");

            verify(reservationRepository, never()).save(any());
        }

        @Test
        @DisplayName("❌ doit lever une BusinessException quand le voyageur a un solde impayé")
        void shouldThrowWhenVoyageurHasOutstandingBalance() {
            when(trajetRepository.findById(11L)).thenReturn(Optional.of(trajetPublic)); // MODIFIÉ
            when(voyageurService.getById(2L)).thenReturn(passager);
            doThrow(new BusinessException("solde impayé")).when(eligibilityService).verifier(2L, false);

            assertThatThrownBy(() -> reservationService.create(11L, 2L, 2L))
                    .isInstanceOf(BusinessException.class)
                    .hasMessageContaining("solde impayé");

            verify(reservationRepository, never()).save(any());
        }

        @Test
        @DisplayName("❌ doit lever une BusinessException quand un non-organisateur tente de rejoindre un trajet PRIVE")
        void shouldThrowWhenNonOrganizerJoinsPriveTrajet() {
            // passager (id=2) essaie de rejoindre directement un trajet privé
            // sans passer par l'organisateur (id=1)
            when(trajetRepository.findById(10L)).thenReturn(Optional.of(trajetPrive)); // MODIFIÉ
            when(voyageurService.getById(2L)).thenReturn(passager);

            assertThatThrownBy(() -> reservationService.create(10L, 2L, 2L))
                    .isInstanceOf(org.springframework.security.access.AccessDeniedException.class)
                    .hasMessageContaining("chauffeur affecté");

            verify(reservationRepository, never()).save(any());
        }

        @Test
        @DisplayName("❌ doit lever une BusinessException quand un voyageur AGENCE réserve sur le mauvais agence")
        void shouldThrowWhenAgenceVoyageurBooksOnWrongAgence() {
            // passagerAgenceB est rattaché à Paris → ne peut pas réserver sur Lyon
            when(trajetRepository.findById(11L)).thenReturn(Optional.of(trajetPublic)); // MODIFIÉ
            when(voyageurService.getById(3L)).thenReturn(passagerAgenceB);

            assertThatThrownBy(() -> reservationService.create(11L, 3L, 3L))
                    .isInstanceOf(BusinessException.class)
                    .hasMessageContaining("agence autorisée");

            verify(reservationRepository, never()).save(any());
        }

        @Test
        @DisplayName("✅ paiement créé avec le montant correct = prixParPassager du trajet")
        void shouldCreatePaiementWithCorrectAmount() {
            when(trajetRepository.findById(11L)).thenReturn(Optional.of(trajetPublic)); // MODIFIÉ
            when(voyageurService.getById(2L)).thenReturn(passager);
            when(reservationRepository.save(any())).thenAnswer(inv -> inv.getArgument(0));
            when(paiementRepository.save(any())).thenAnswer(inv -> inv.getArgument(0));

            reservationService.create(11L, 2L, 2L);

            // prixParPassager = 60€ / 4 = 15€
            verify(paiementRepository).save(argThat(p ->
                    p.getMontant().compareTo(new BigDecimal("2500.00")) == 0 &&
                            p.getStatut() == StatutPaiement.EN_ATTENTE
            ));
            verify(trajetRepository, never()).save(any());
        }
    }

    // ================================================================
    // CANCEL
    // ================================================================
    @Nested
    @DisplayName("cancel()")
    class CancelTests {

        @Test
        @DisplayName("✅ doit annuler la réservation en attente et décrémenter le nombre de passagers")
        void shouldCancelReservation() {
            Paiement paiement = Paiement.builder()
                    .montant(new BigDecimal("2500.00"))
                    .statut(StatutPaiement.EN_ATTENTE)
                    .build();

            Reservation reservation = Reservation.builder()
                    .trajet(trajetPublic)
                    .voyageur(passager)
                    .statut(StatutReservation.EN_ATTENTE)
                    .paiement(paiement)
                    .build();
            reservation.setId(1L);

            when(reservationRepository.findById(1L)).thenReturn(Optional.of(reservation));
            lenient().when(trajetRepository.findById(11L)).thenReturn(Optional.of(trajetPublic));
            when(reservationRepository.save(any())).thenAnswer(inv -> inv.getArgument(0));

            reservationService.cancel(1L);

            assertThat(reservation.getStatut()).isEqualTo(StatutReservation.ANNULEE);
            assertThat(trajetPublic.getNbPassagersActuels()).isEqualTo(1);
        }

        @Test
        @DisplayName("✅ doit rembourser le paiement quand la réservation est annulée après paiement")
        void shouldRefundPaymentWhenCancelledAfterPayment() {
            Paiement paiement = Paiement.builder()
                    .montant(new BigDecimal("2500.00"))
                    .statut(StatutPaiement.PAYE) // déjà payé
                    .build();

            Reservation reservation = Reservation.builder()
                    .trajet(trajetPublic)
                    .voyageur(passager)
                    .statut(StatutReservation.CONFIRMEE)
                    .paiement(paiement)
                    .build();
            reservation.setId(1L);

            when(reservationRepository.findById(1L)).thenReturn(Optional.of(reservation));
            lenient().when(trajetRepository.findById(11L)).thenReturn(Optional.of(trajetPublic));
            when(reservationRepository.save(any())).thenAnswer(inv -> inv.getArgument(0));

            reservationService.cancel(1L);

            // paiement doit passer à REMBOURSE
            assertThat(paiement.getStatut()).isEqualTo(StatutPaiement.REMBOURSE);
            verify(paiementRepository, times(1)).save(paiement);
            assertThat(trajetPublic.getNbPassagersActuels()).isZero();
        }

        @Test
        @DisplayName("✅ doit annuler le paiement quand la réservation est annulée avant paiement")
        void shouldCancelPaymentWhenNotYetPaid() {
            Paiement paiement = Paiement.builder()
                    .montant(new BigDecimal("2500.00"))
                    .statut(StatutPaiement.EN_ATTENTE) // pas encore payé
                    .build();

            Reservation reservation = Reservation.builder()
                    .trajet(trajetPublic)
                    .voyageur(passager)
                    .statut(StatutReservation.EN_ATTENTE)
                    .paiement(paiement)
                    .build();
            reservation.setId(1L);

            when(reservationRepository.findById(1L)).thenReturn(Optional.of(reservation));
            lenient().when(trajetRepository.findById(11L)).thenReturn(Optional.of(trajetPublic));
            when(reservationRepository.save(any())).thenAnswer(inv -> inv.getArgument(0));

            reservationService.cancel(1L);

            // paiement passe à ANNULE — réservation annulée avant paiement
            assertThat(paiement.getStatut()).isEqualTo(StatutPaiement.ANNULE);
            verify(paiementRepository, times(1)).save(paiement);
        }

        @Test
        @DisplayName("❌ doit lever une BusinessException quand la réservation est déjà annulée")
        void shouldThrowWhenAlreadyCancelled() {
            Reservation reservation = Reservation.builder()
                    .trajet(trajetPublic)
                    .voyageur(passager)
                    .statut(StatutReservation.ANNULEE)
                    .build();
            reservation.setId(1L);

            when(reservationRepository.findById(1L)).thenReturn(Optional.of(reservation));
            lenient().when(trajetRepository.findById(11L)).thenReturn(Optional.of(trajetPublic));

            assertThatThrownBy(() -> reservationService.cancel(1L))
                    .isInstanceOf(BusinessException.class)
                    .hasMessageContaining("déjà annulée");

            verify(trajetRepository, never()).save(any());
        }

        @Test
        @DisplayName("❌ doit lever une ResourceNotFoundException quand la réservation n'est pas trouvée")
        void shouldThrowWhenReservationNotFound() {
            when(reservationRepository.findById(99L)).thenReturn(Optional.empty());

            assertThatThrownBy(() -> reservationService.cancel(99L))
                    .isInstanceOf(ResourceNotFoundException.class)
                    .hasMessageContaining("Réservation introuvable");
        }
    }

    // ================================================================
    // CONFIRM
    // ================================================================
    @Nested
    @DisplayName("confirm()")
    class ConfirmTests {

        @Test
        @DisplayName("✅ doit confirmer la réservation sans incrémenter à nouveau les passagers du trajet")
        void shouldConfirmReservation() {
            Reservation reservation = Reservation.builder()
                    .trajet(trajetPublic)
                    .voyageur(passager)
                    .statut(StatutReservation.EN_ATTENTE)
                    .paiement(Paiement.builder().statut(StatutPaiement.PAYE).montant(new BigDecimal("2500.00")).build())
                    .build();
            reservation.setId(1L);

            when(reservationRepository.findById(1L)).thenReturn(Optional.of(reservation));
            lenient().when(trajetRepository.findById(11L)).thenReturn(Optional.of(trajetPublic));
            when(reservationRepository.save(any())).thenAnswer(inv -> inv.getArgument(0));

            reservationService.confirm(1L);

            assertThat(reservation.getStatut()).isEqualTo(StatutReservation.CONFIRMEE);
            assertThat(trajetPublic.getNbPassagersActuels()).isEqualTo(2);
        }

        @Test
        @DisplayName("❌ doit lever une BusinessException quand la réservation est déjà confirmée")
        void shouldThrowWhenAlreadyConfirmed() {
            Reservation reservation = Reservation.builder()
                    .trajet(trajetPublic)
                    .voyageur(passager)
                    .statut(StatutReservation.CONFIRMEE)
                    .build();
            reservation.setId(1L);

            when(reservationRepository.findById(1L)).thenReturn(Optional.of(reservation));
            lenient().when(trajetRepository.findById(11L)).thenReturn(Optional.of(trajetPublic));

            assertThatThrownBy(() -> reservationService.confirm(1L))
                    .isInstanceOf(BusinessException.class)
                    .hasMessageContaining("après paiement validé");

            verify(trajetRepository, never()).save(any());
        }
    }

    // ================================================================
    // GET
    // ================================================================
    @Nested
    @DisplayName("getById()")
    class GetTests {

        @Test
        @DisplayName("✅ doit retourner la réservation quand l'id existe")
        void shouldReturnReservationById() {
            Reservation reservation = Reservation.builder()
                    .trajet(trajetPublic)
                    .voyageur(passager)
                    .statut(StatutReservation.EN_ATTENTE)
                    .build();
            reservation.setId(1L);

            when(reservationRepository.findById(1L)).thenReturn(Optional.of(reservation));
            lenient().when(trajetRepository.findById(11L)).thenReturn(Optional.of(trajetPublic));

            Reservation result = reservationService.getById(1L);

            assertThat(result).isNotNull();
            assertThat(result.getStatut()).isEqualTo(StatutReservation.EN_ATTENTE);
        }

        @Test
        @DisplayName("❌ doit lever une ResourceNotFoundException quand l'id n'est pas trouvé")
        void shouldThrowWhenReservationNotFound() {
            when(reservationRepository.findById(99L)).thenReturn(Optional.empty());

            assertThatThrownBy(() -> reservationService.getById(99L))
                    .isInstanceOf(ResourceNotFoundException.class)
                    .hasMessageContaining("Réservation introuvable");
        }
    }
}
