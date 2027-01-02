package com.transport.gestiontransport.service;

import java.math.BigDecimal;

import com.transport.gestiontransport.entity.*;
import com.transport.gestiontransport.entity.enums.StatutTrajet;
import com.transport.gestiontransport.entity.enums.TypeTrajet;
import com.transport.gestiontransport.entity.enums.TypeVoyageur;
import com.transport.gestiontransport.exception.BusinessException;
import com.transport.gestiontransport.exception.ResourceNotFoundException;
import com.transport.gestiontransport.mapper.TrajetMapper;
import com.transport.gestiontransport.dto.request.CreateTrajetRequest;
import com.transport.gestiontransport.dto.request.TrajetRequest;
import com.transport.gestiontransport.dto.response.TrajetDto;
import com.transport.gestiontransport.repository.*;
import com.transport.gestiontransport.service.impl.TrajetServiceImpl;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;
import com.transport.gestiontransport.service.impl.VoyageurCourantService;
import com.transport.gestiontransport.repository.RestrictionRepository;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.security.access.AccessDeniedException;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.LocalTime;
import java.util.Collections;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.argThat;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
@DisplayName("Tests de TrajetServiceImpl")
class TrajetServiceTest {

    @Mock
    private TrajetRepository trajetRepository;
    @Mock
    private VoyageurRepository voyageurRepository;
    @Mock
    private ReservationRepository reservationRepository;
    @Mock
    private PaiementRepository paiementRepository;
    @Mock
    private IndisponibiliteServiceRepository indisponibiliteServiceRepository;
    @Mock
    private VehiculeService vehiculeService;
    @Mock
    private VoyageurService voyageurService;
    @Mock
    private TrajetMapper trajetMapper;

    @Mock private jakarta.persistence.EntityManager entityManager;
    @Mock private ReservationService reservationService;
    @Mock private com.transport.gestiontransport.service.impl.VoyageurEligibilityService eligibilityService;
    @Mock private com.transport.gestiontransport.service.impl.AdminAuthorizationService adminAuthorizationService;

    @Mock private VoyageurCourantService voyageurCourantService;
    @Mock private RestrictionRepository restrictionRepository;
    @Mock private ChauffeurAgenceRepository chauffeurs;
    private TrajetServiceImpl trajetService;

    private Voyageur organisateur;
    private Vehicule vehicule;
    private Agence agence;
    private CreateTrajetRequest createTrajetRequest;
    private TrajetDto trajetDto;

    @Test
    void refuseSuppressionVoyageur() {
        assertThrows(AccessDeniedException.class, () -> trajetService.deleteTrajet(7L));
        verifyNoInteractions(trajetRepository);
    }

    @ParameterizedTest
    @ValueSource(strings = {"libre", "agence", "annule", "depart", "reservation", "passager", "sanction", "restriction"})
    void suppressionProtegeHistoriqueEtAgence(String cas) {
        when(adminAuthorizationService.isAdmin()).thenReturn(true);
        Trajet trajet = new Trajet();
        trajet.setVehicule(vehicule);
        trajet.setStatut(StatutTrajet.PLANIFIE);
        trajet.setDateDebut(LocalDateTime.now().plusDays(2));
        trajet.setNbPassagersActuels(0);
        when(trajetRepository.findByIdForUpdate(7L)).thenReturn(Optional.of(trajet));
        switch (cas) {
            case "agence" -> doThrow(new BusinessException("Agence")).when(adminAuthorizationService).checkVehiculeAccess(vehicule);
            case "annule" -> trajet.setStatut(StatutTrajet.ANNULE);
            case "depart" -> trajet.setDateDebut(LocalDateTime.now().minusDays(1));
            case "reservation" -> when(reservationRepository.existsByTrajetId(7L)).thenReturn(true);
            case "passager" -> trajet.setNbPassagersActuels(1);
            case "sanction" -> trajet.setSanctionIncompletPayeeLe(LocalDateTime.now());
            case "restriction" -> when(restrictionRepository.existsByTrajetOrigineId(7L)).thenReturn(true);
        }
        if ("libre".equals(cas)) {
            trajetService.deleteTrajet(7L);
            verify(trajetRepository).delete(trajet);
        } else {
            assertThrows(BusinessException.class, () -> trajetService.deleteTrajet(7L));
            verify(trajetRepository, never()).delete(any());
        }
        verify(adminAuthorizationService).checkVehiculeAccess(vehicule);
    }

    @Test
    void mesTrajetsIncluentLesTrajetsConduitsSansDoublon() {
        Trajet organise = new Trajet(); organise.setId(1L);
        Trajet conduit = new Trajet(); conduit.setId(2L);
        organise.setOrganisateur(organisateur);
        conduit.setChauffeur(organisateur);
        when(trajetRepository.findOrganisesPar(1L)).thenReturn(java.util.List.of(organise));
        when(trajetRepository.findByChauffeurId(1L)).thenReturn(java.util.List.of(organise, conduit));
        when(trajetMapper.toTrajetDto(organise)).thenReturn(trajetDto);
        when(trajetMapper.toTrajetDto(conduit)).thenReturn(new TrajetDto(2L, null, null, null,
                9L, null, null, null, null, TypeTrajet.PRIVE, StatutTrajet.PLANIFIE, 0, new BigDecimal("2500.0"), null));
        assertEquals(java.util.List.of(1L, 2L), trajetService.findByOrganisateur(1L).stream().map(TrajetDto::id).toList());
        verify(trajetMapper).toTrajetDto(organise);
        verify(trajetMapper).toTrajetDto(conduit);
    }

    @BeforeEach
    void setUp() {
        var planning = new PlanningVehicule(trajetRepository, indisponibiliteServiceRepository);
        trajetService = new TrajetServiceImpl(trajetRepository, voyageurRepository, reservationService,
                entityManager, adminAuthorizationService, voyageurCourantService, reservationRepository,
                planning, vehiculeService, voyageurService, trajetMapper, restrictionRepository, eligibilityService, chauffeurs,
                com.transport.gestiontransport.GeographieTestRequests.CATALOGUE);
        agence = new Agence();
        agence.setId(1L);
        agence.setDureeTrajetMinutes(90);
        agence.setDureeEntreTrajetMinutes(15);
        agence.setHeureOuverture(LocalTime.of(9, 0));
        agence.setHeureFermeture(LocalTime.of(22, 0));

        organisateur = new Voyageur();
        organisateur.setId(1L);
        organisateur.setMatricule("user123");
        organisateur.setPeutProposerTrajet(true);
        organisateur.setPrenom("John");
        organisateur.setNom("Doe");
        organisateur.setTypeVoyageur(TypeVoyageur.LIBRE);

        vehicule = new Vehicule();
        vehicule.setId(1L);
        vehicule.setNom("Renault Clio");
        vehicule.setDisponible(true);
        vehicule.setPrix(new BigDecimal("20.00"));
        vehicule.setAgence(agence);

        createTrajetRequest = com.transport.gestiontransport.GeographieTestRequests.create(
                vehicule.getId(),
                LocalDate.now(com.transport.gestiontransport.config.TransportLocalisation.ZONE).plusDays(5).atTime(10, 0),
                "PUBLIC", com.transport.gestiontransport.entity.enums.DestinationIvoirienne.YOPOUGON,
                com.transport.gestiontransport.entity.enums.DestinationIvoirienne.PLATEAU, false, null
        );

        trajetDto = new TrajetDto(
                1L,
                vehicule.getId(),
                vehicule.getNom(),
                null, // agenceNom
                organisateur.getId(),
                organisateur.getPrenom() + " " + organisateur.getNom(),
                createTrajetRequest.trajetDate().toLocalDate(),
                createTrajetRequest.trajetDate().toLocalTime(),
                createTrajetRequest.trajetDate().plusMinutes(90).toLocalTime(),
                TypeTrajet.PUBLIC,
                StatutTrajet.PLANIFIE,
                0,
                new BigDecimal("2500.0"),
                null  // dateConversionPublic
        );
    }

    @ParameterizedTest
    @ValueSource(ints = {90, 180})
    void refuseUnTrajetQuiDepasseLaJourneeOuLesHorairesDeAgence(int dureeMinutes) {
        agence.setDureeTrajetMinutes(dureeMinutes);
        LocalTime depart = dureeMinutes == 90 ? LocalTime.of(23, 30) : LocalTime.of(21, 30);
        var demande = com.transport.gestiontransport.GeographieTestRequests.create(vehicule.getId(), LocalDate.now(com.transport.gestiontransport.config.TransportLocalisation.ZONE).plusDays(1).atTime(depart),
                "PUBLIC", com.transport.gestiontransport.entity.enums.DestinationIvoirienne.YOPOUGON,
                com.transport.gestiontransport.entity.enums.DestinationIvoirienne.PLATEAU, false, null);
        when(voyageurRepository.findByMatriculeIgnoreCase("user123")).thenReturn(Optional.of(organisateur));
        when(vehiculeService.getById(vehicule.getId())).thenReturn(vehicule);

        assertThrows(BusinessException.class, () -> trajetService.createTrajet(demande, "user123"));
        verify(trajetRepository, never()).save(any());
    }

    @ParameterizedTest
    @ValueSource(booleans = {true, false})
    void modificationRespecteAgenceDuResponsableEtDuChauffeur(boolean responsableAgence) {
        organisateur.setTypeVoyageur(responsableAgence ? TypeVoyageur.AGENCE : TypeVoyageur.GLOBAL);
        organisateur.setAgence(agence);
        Voyageur chauffeur = Voyageur.builder().agence(agence)
                .typeVoyageur(responsableAgence ? TypeVoyageur.GLOBAL : TypeVoyageur.AGENCE).build();
        chauffeur.setId(2L);
        Agence autreAgence = Agence.builder().dureeTrajetMinutes(90).dureeEntreTrajetMinutes(15)
                .heureOuverture(LocalTime.of(8, 0)).heureFermeture(LocalTime.of(22, 0)).build();
        autreAgence.setId(2L);
        Vehicule autreVehicule = Vehicule.builder().agence(autreAgence).disponible(true).build();
        autreVehicule.setId(2L);
        Trajet trajet = Trajet.builder().organisateur(organisateur).chauffeur(chauffeur)
                .vehicule(vehicule).typeTrajet(TypeTrajet.PRIVE).statut(StatutTrajet.PLANIFIE).build();
        trajet.setId(10L);
        when(trajetRepository.findById(10L)).thenReturn(Optional.of(trajet));
        when(vehiculeService.getById(2L)).thenReturn(autreVehicule);
        TrajetRequest demande = TrajetRequest.builder().organisateurId(organisateur.getId()).vehiculeId(2L)
                .date(LocalDate.now(com.transport.gestiontransport.config.TransportLocalisation.ZONE).plusDays(1)).heureDebut(LocalTime.of(10, 0)).typeTrajet(TypeTrajet.PRIVE).build();

        assertThrows(BusinessException.class, () -> trajetService.updateTrajet(10L, demande));
        assertEquals(vehicule, trajet.getVehicule());
        verify(trajetRepository, never()).save(any());
    }

    @Test
    void autoriseUnTrajetSeTerminantExactementALaFermeture() {
        var demande = com.transport.gestiontransport.GeographieTestRequests.create(vehicule.getId(), LocalDate.now(com.transport.gestiontransport.config.TransportLocalisation.ZONE).plusDays(1).atTime(20, 30),
                "PUBLIC", com.transport.gestiontransport.entity.enums.DestinationIvoirienne.YOPOUGON,
                com.transport.gestiontransport.entity.enums.DestinationIvoirienne.PLATEAU, false, null);
        when(voyageurRepository.findByMatriculeIgnoreCase("user123")).thenReturn(Optional.of(organisateur));
        when(vehiculeService.getById(vehicule.getId())).thenReturn(vehicule);
        when(chauffeurs.verrouillerEquipe(1L)).thenReturn(java.util.List.of(new ChauffeurAgence("C1", agence, "Aya")));
        when(trajetRepository.save(any())).thenAnswer(invocation -> {
            Trajet cree = invocation.getArgument(0);
            cree.setId(42L);
            return cree;
        });
        when(trajetMapper.toTrajetDto(any())).thenReturn(trajetDto);

        assertNotNull(trajetService.createTrajet(demande, "user123"));
        verify(trajetRepository).save(argThat(trajet -> trajet.getDateFin().toLocalTime().equals(LocalTime.of(22, 0))));
    }

    @Test
    void refuseDeuxVillesIdentiquesAvantVerrouillageOuEnregistrement() {
        var ville = com.transport.gestiontransport.entity.enums.DestinationIvoirienne.YOPOUGON;
        var request = com.transport.gestiontransport.GeographieTestRequests.create(1L, LocalDateTime.now(com.transport.gestiontransport.config.TransportLocalisation.ZONE).plusDays(2), "PUBLIC", ville, ville, false, null);
        when(voyageurRepository.findByMatriculeIgnoreCase("V1001")).thenReturn(Optional.of(organisateur));
        BusinessException error = assertThrows(BusinessException.class, () -> trajetService.createTrajet(request, "V1001"));
        assertTrue(error.getMessage().contains("la ville de départ et la destination ne peuvent pas être identiques"));
        verifyNoInteractions(entityManager, vehiculeService);
        verify(trajetRepository, never()).save(any());
    }

    @Test
    void creationVoyageurConserveSonIdentiteCommeOrganisateurPourLaSanction() {
        when(voyageurRepository.findByMatriculeIgnoreCase("user123")).thenReturn(Optional.of(organisateur));
        when(vehiculeService.getById(1L)).thenReturn(vehicule);
        when(trajetRepository.save(any())).thenAnswer(i -> i.getArgument(0));
        when(chauffeurs.verrouillerEquipe(1L)).thenReturn(java.util.List.of(new ChauffeurAgence("C1", agence, "Aya")));
        trajetService.createTrajet(createTrajetRequest, "user123");
        verify(trajetRepository).save(argThat(t -> t.getOrganisateur() == organisateur));
    }

    @Test
    void refuseUneRechercheAvecDeuxVillesIdentiques() {
        var ville = com.transport.gestiontransport.entity.enums.DestinationIvoirienne.PLATEAU;
        assertThrows(BusinessException.class, () -> trajetService.searchPublicTrajets(ville, ville, null));
        verifyNoInteractions(trajetRepository);
    }

    @Test
    void conserveLaRechercheSansDestinationImposee() {
        org.springframework.security.core.context.SecurityContextHolder.clearContext();
        when(trajetRepository.findByTypeTrajetAndStatut(TypeTrajet.PUBLIC, StatutTrajet.PLANIFIE)).thenReturn(java.util.List.of());
        assertTrue(trajetService.searchPublicTrajets(com.transport.gestiontransport.entity.enums.DestinationIvoirienne.YOPOUGON, null, null).isEmpty());
    }

    @Test
    void neReprogrammePasUnTrajetDejaParti() {
        Trajet passe = Trajet.builder().organisateur(organisateur).statut(StatutTrajet.PLANIFIE)
                .dateDebut(LocalDateTime.now().minusDays(1)).build();
        when(trajetRepository.findById(10L)).thenReturn(Optional.of(passe));
        var demande = TrajetRequest.builder().organisateurId(organisateur.getId()).build();
        assertThrows(BusinessException.class, () -> trajetService.updateTrajet(10L, demande));
        verify(trajetRepository, never()).save(any());
    }

    @Test
    void nePublieJamaisUnTrajetPriveSansConsentement() {
        Trajet prive = Trajet.builder().typeTrajet(TypeTrajet.PRIVE).statut(StatutTrajet.PLANIFIE)
                .dateDebut(LocalDateTime.now(com.transport.gestiontransport.config.TransportLocalisation.ZONE).plusHours(12)).publicationAutomatiqueAutorisee(false).build();
        when(trajetRepository.findById(10L)).thenReturn(Optional.of(prive));
        var erreur = assertThrows(BusinessException.class, () -> trajetService.convertToPublic(10L));
        assertTrue(erreur.getMessage().contains("consentement de l’organisateur"));
        assertEquals(TypeTrajet.PRIVE, prive.getTypeTrajet());
        verifyNoInteractions(voyageurService);
        verify(trajetRepository, never()).save(any());
    }

    @Test
    void refuseLaPublicationParModificationGenerique() {
        Trajet prive = Trajet.builder()
                .typeTrajet(TypeTrajet.PRIVE)
                .statut(StatutTrajet.PLANIFIE)
                .chauffeur(organisateur)
                .organisateur(organisateur)
                .publicationAutomatiqueAutorisee(false)
                .build();
        when(trajetRepository.findById(10L)).thenReturn(Optional.of(prive));
        when(vehiculeService.getById(vehicule.getId())).thenReturn(vehicule);
        TrajetRequest demande = TrajetRequest.builder()
                .organisateurId(organisateur.getId())
                .vehiculeId(vehicule.getId())
                .date(LocalDate.now(com.transport.gestiontransport.config.TransportLocalisation.ZONE).plusDays(1))
                .heureDebut(LocalTime.of(10, 0))
                .typeTrajet(TypeTrajet.PRIVE)
                .build();

        trajetService.updateTrajet(10L, demande);
        demande.setTypeTrajet(TypeTrajet.PUBLIC);

        BusinessException erreur = assertThrows(BusinessException.class,
                () -> trajetService.updateTrajet(10L, demande));

        assertTrue(erreur.getMessage().contains("parcours de publication"));
        assertEquals(TypeTrajet.PRIVE, prive.getTypeTrajet());
        verify(trajetRepository).save(prive);
    }

    @ParameterizedTest
    @ValueSource(booleans = {true, false})
    void modificationReserveeAOrganisateurOuAuChauffeurHistorique(boolean organisateurDesigne) {
        Voyageur chauffeur = new Voyageur();
        chauffeur.setId(2L);
        Trajet trajet = Trajet.builder()
                .typeTrajet(TypeTrajet.PRIVE)
                .statut(StatutTrajet.PLANIFIE)
                .chauffeur(chauffeur)
                .organisateur(organisateurDesigne ? organisateur : null)
                .build();
        when(trajetRepository.findById(10L)).thenReturn(Optional.of(trajet));
        when(vehiculeService.getById(vehicule.getId())).thenReturn(vehicule);
        TrajetRequest demande = TrajetRequest.builder()
                .organisateurId(organisateurDesigne ? organisateur.getId() : chauffeur.getId())
                .vehiculeId(vehicule.getId())
                .date(LocalDate.now(com.transport.gestiontransport.config.TransportLocalisation.ZONE).plusDays(1))
                .heureDebut(LocalTime.of(10, 0))
                .typeTrajet(TypeTrajet.PRIVE)
                .build();

        trajetService.updateTrajet(10L, demande);
        demande.setOrganisateurId(organisateurDesigne ? chauffeur.getId() : organisateur.getId());

        assertThrows(AccessDeniedException.class, () -> trajetService.updateTrajet(10L, demande));
        verify(trajetRepository).save(trajet);
    }

    @Test
    void refuseUnChauffeurNonAutorise() {
        organisateur.setPeutProposerTrajet(false);
        when(voyageurRepository.findByMatriculeIgnoreCase("user123")).thenReturn(Optional.of(organisateur));
        when(vehiculeService.getById(1L)).thenReturn(vehicule);
        assertThrows(BusinessException.class, () -> trajetService.createTrajet(createTrajetRequest, "user123"));
        verify(trajetRepository, never()).save(any());
    }

    @Test
    void refuseUnVehiculeIndisponible() {
        vehicule.setDisponible(false);
        when(voyageurRepository.findByMatriculeIgnoreCase("user123")).thenReturn(Optional.of(organisateur));
        when(vehiculeService.getById(1L)).thenReturn(vehicule);
        BusinessException erreur = assertThrows(BusinessException.class,
                () -> trajetService.createTrajet(createTrajetRequest, "user123"));
        assertTrue(erreur.getMessage().contains("véhicule est indisponible"));
        verify(trajetRepository, never()).save(any());
    }

    @Test
    void publicationConsentanteDansLes24HeuresNePenalisePasLeChauffeur() {
        Trajet prive = Trajet.builder().typeTrajet(TypeTrajet.PRIVE).statut(StatutTrajet.PLANIFIE)
                .dateDebut(LocalDateTime.now(com.transport.gestiontransport.config.TransportLocalisation.ZONE).plusHours(12)).publicationAutomatiqueAutorisee(true).build();
        when(trajetRepository.findById(10L)).thenReturn(Optional.of(prive));
        trajetService.convertToPublic(10L);
        assertEquals(TypeTrajet.PUBLIC, prive.getTypeTrajet());
        verifyNoInteractions(voyageurService);
    }

    @Test
    void refuseDeuxVillesIdentiques() {
        when(voyageurRepository.findByMatriculeIgnoreCase("user123")).thenReturn(Optional.of(organisateur));
        var request = com.transport.gestiontransport.GeographieTestRequests.create(1L, createTrajetRequest.trajetDate(), "PUBLIC",
                com.transport.gestiontransport.entity.enums.DestinationIvoirienne.YOPOUGON,
                com.transport.gestiontransport.entity.enums.DestinationIvoirienne.YOPOUGON, false, null);
        assertThrows(BusinessException.class, () -> trajetService.createTrajet(request, "user123"));
        verify(trajetRepository, never()).save(any());
    }

    @Test
    void refuseSansChauffeurAgenceDisponible() {
        when(vehiculeService.getById(vehicule.getId())).thenReturn(vehicule);
        when(voyageurRepository.findByMatriculeIgnoreCase("user123")).thenReturn(Optional.of(organisateur));
        assertThrows(BusinessException.class, () -> trajetService.createTrajet(createTrajetRequest, "user123"));
        verifyNoInteractions(reservationService);
        verify(chauffeurs).verrouillerEquipe(agence.getId());
        verify(trajetRepository, never()).save(any());
    }

    @Test
    @DisplayName("Seul un chauffeur actif de l'agence du vehicule peut etre affecte")
    void refuseChauffeurInactifOuAutreAgence() {
        when(voyageurRepository.findByMatriculeIgnoreCase("user123"))
                .thenReturn(Optional.of(organisateur));
        when(vehiculeService.getById(vehicule.getId())).thenReturn(vehicule);
        Agence autreAgence = new Agence();
        autreAgence.setId(2L);
        ChauffeurAgence mauvaisRattachement = new ChauffeurAgence("C2", autreAgence, "Autre agence");
        ChauffeurAgence inactif = new ChauffeurAgence("C3", agence, "Inactif");
        // Le repository ne devrait jamais retourner ces profils, mais le service
        // protege egalement l'invariant si son resultat est incorrect.
        try {
            var champ = ChauffeurAgence.class.getDeclaredField("actif");
            champ.setAccessible(true);
            champ.set(inactif, false);
        } catch (ReflectiveOperationException e) {
            throw new AssertionError(e);
        }
        when(chauffeurs.verrouillerEquipe(agence.getId()))
                .thenReturn(java.util.List.of(mauvaisRattachement, inactif));

        assertThrows(BusinessException.class,
                () -> trajetService.createTrajet(createTrajetRequest, "user123"));
        verify(trajetRepository, never()).save(any());
        verifyNoInteractions(reservationService);
    }

    @Test
    @DisplayName("createTrajet - Succès")
    void createTrajet_ShouldSucceed_WhenAllRulesAreMet() {
        // Arrange
        when(voyageurRepository.findByMatriculeIgnoreCase("user123")).thenReturn(Optional.of(organisateur));
        when(vehiculeService.getById(vehicule.getId())).thenReturn(vehicule);
        when(voyageurService.hasOutstandingBalance(organisateur.getId())).thenReturn(false);
        when(voyageurService.hasActiveRestriction(organisateur.getId())).thenReturn(false);
        when(trajetRepository.findOverlappingTrajets(any(), any(), any(), any())).thenReturn(Collections.emptyList());
        when(chauffeurs.verrouillerEquipe(1L)).thenReturn(java.util.List.of(new ChauffeurAgence("C1", agence, "Aya")));
        when(trajetRepository.save(any())).thenAnswer(invocation -> {
            Trajet cree = invocation.getArgument(0);
            cree.setId(42L);
            return cree;
        });
        when(trajetMapper.toTrajetDto(any(Trajet.class))).thenReturn(trajetDto); // Utiliser le DTO corrigé

        // Act
        TrajetDto result = trajetService.createTrajet(createTrajetRequest, "user123");

        // Assert
        assertNotNull(result);
        verify(reservationService).create(42L, organisateur.getId(), organisateur.getId());
        verify(trajetRepository).save(argThat(t -> t.getChauffeur() == null && t.getChauffeurAgence() != null
                && t.getOrganisateur() == organisateur));
        assertEquals(0, result.nbPassagersActuels());
        assertEquals(TypeTrajet.PUBLIC, result.typeTrajet());
        assertEquals(0, new BigDecimal("2500.00").compareTo(result.prixParPassager()));
        verify(trajetRepository, times(1)).save(argThat(trajet ->
                new BigDecimal("10000.00").compareTo(trajet.getPrixTotal()) == 0
                        && new BigDecimal("2500.00").compareTo(trajet.getPrixParPassager()) == 0));
        verifyNoInteractions(reservationRepository, paiementRepository);
    }

    @Test
    @DisplayName("createTrajet - Échoue si le voyageur a un solde impayé")
    void createTrajet_ShouldFail_WhenVoyageurHasOutstandingBalance() {
        // Arrange
        when(voyageurRepository.findByMatriculeIgnoreCase("user123")).thenReturn(Optional.of(organisateur));
        when(vehiculeService.getById(vehicule.getId())).thenReturn(vehicule);
        when(voyageurService.hasOutstandingBalance(organisateur.getId())).thenReturn(true);

        // Act & Assert
        BusinessException exception = assertThrows(BusinessException.class, () -> {
            trajetService.createTrajet(createTrajetRequest, "user123");
        });
        assertEquals("Vous avez un solde impayé et ne pouvez pas créer de trajet.", exception.getMessage());
        verify(trajetRepository, never()).save(any());
    }

    @Test
    @DisplayName("createTrajet - Échoue si le voyageur a une restriction active")
    void createTrajet_ShouldFail_WhenVoyageurHasActiveRestriction() {
        // Arrange
        when(voyageurRepository.findByMatriculeIgnoreCase("user123")).thenReturn(Optional.of(organisateur));
        when(vehiculeService.getById(vehicule.getId())).thenReturn(vehicule);
        when(voyageurService.hasOutstandingBalance(organisateur.getId())).thenReturn(false);
        when(voyageurService.hasActiveRestriction(organisateur.getId())).thenReturn(true);

        // Act & Assert
        BusinessException exception = assertThrows(BusinessException.class, () -> {
            trajetService.createTrajet(createTrajetRequest, "user123");
        });
        assertEquals("Vous avez une restriction active et ne pouvez pas créer de trajet.", exception.getMessage());
    }

    @Test
    @DisplayName("createTrajet - Échoue si le départ est passé")
    void createTrajet_ShouldFail_WhenDepartureIsPast() {
        // Arrange
        CreateTrajetRequest tooFarRequest = com.transport.gestiontransport.GeographieTestRequests.create(vehicule.getId(), LocalDateTime.now(com.transport.gestiontransport.config.TransportLocalisation.ZONE).minusDays(1), "PUBLIC", com.transport.gestiontransport.entity.enums.DestinationIvoirienne.YOPOUGON, com.transport.gestiontransport.entity.enums.DestinationIvoirienne.PLATEAU, false, null);
        when(voyageurRepository.findByMatriculeIgnoreCase("user123")).thenReturn(Optional.of(organisateur));
        when(vehiculeService.getById(vehicule.getId())).thenReturn(vehicule);

        // Act & Assert
        BusinessException exception = assertThrows(BusinessException.class, () -> {
            trajetService.createTrajet(tooFarRequest, "user123");
        });
        assertTrue(exception.getMessage().contains("départ doit être futur"));
    }

    @Test
    @DisplayName("createTrajet - Échoue si le créneau est déjà pris")
    void createTrajet_ShouldFail_WhenSlotIsAlreadyBooked() {
        // Arrange
        when(voyageurRepository.findByMatriculeIgnoreCase("user123")).thenReturn(Optional.of(organisateur));
        when(vehiculeService.getById(vehicule.getId())).thenReturn(vehicule);
        when(trajetRepository.findOverlappingTrajets(any(), any(), any(), any())).thenReturn(Collections.singletonList(new Trajet()));

        // Act & Assert
        BusinessException exception = assertThrows(BusinessException.class, () -> {
            trajetService.createTrajet(createTrajetRequest, "user123");
        });
        assertEquals("Ce créneau est déjà réservé sur le vehicule : " + vehicule.getId(), exception.getMessage());
    }

    @Test
    @DisplayName("createTrajet - Échoue si le voyageur n'est pas trouvé")
    void createTrajet_ShouldFail_WhenVoyageurNotFound() {
        // Arrange
        when(voyageurRepository.findByMatriculeIgnoreCase("unknownUser")).thenReturn(Optional.empty());

        // Act & Assert
        ResourceNotFoundException exception = assertThrows(ResourceNotFoundException.class, () -> {
            trajetService.createTrajet(createTrajetRequest, "unknownUser");
        });
        assertEquals("Voyageur non trouvé pour l'utilisateur: unknownUser", exception.getMessage());
    }
}
