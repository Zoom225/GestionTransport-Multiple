package com.transport.gestiontransport;

import java.math.BigDecimal;

import com.transport.gestiontransport.entity.*;
import com.transport.gestiontransport.repository.*;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.springframework.context.annotation.AnnotationConfigApplicationContext;
import org.springframework.core.env.Environment;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.test.util.ReflectionTestUtils;

import static org.assertj.core.api.Assertions.*;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class InitialisationDonneesTest {
    @Mock private AgenceRepository agenceRepository;
    @Mock private VehiculeRepository vehiculeRepository;
    @Mock private VoyageurRepository voyageurRepository;
    @Mock private AdministrateurRepository administrateurRepository;
    @Mock private IndisponibiliteServiceRepository indisponibiliteServiceRepository;
    @Mock private TrajetRepository trajetRepository;
    @Mock private ReservationRepository reservationRepository;
    @Mock private PaiementRepository paiementRepository;
    @Mock private RestrictionRepository restrictionRepository;
    @Mock private PasswordEncoder passwordEncoder;
    @Mock private Environment environment;
    @Mock private jakarta.persistence.EntityManager entityManager;
    @InjectMocks private InitialisationDonnees initialisationDonnees;

    @BeforeEach
    void activerValidation() {
        ReflectionTestUtils.setField(initialisationDonnees, "validationEnabled", true);
    }

    @ParameterizedTest
    @CsvSource({
            "dev, true",
            "demo-fixture, true",
            "production, false",
            "production+dev, false",
            "production+demo-fixture, false",
            "dev+demo-fixture, false",
            "dev-schema+demo-fixture, false",
            "dev-schema+dev, false",
            "default, false"
    })
    void limiteInitialisationAuxProfilsCompatibles(String profils, boolean attendu) {
        try (var contexte = new AnnotationConfigApplicationContext()) {
            contexte.getEnvironment().setActiveProfiles(profils.split("[+]"));
            contexte.register(InitialisationDonnees.class);
            assertThat(contexte.containsBeanDefinition("initialisationDonnees")).isEqualTo(attendu);
        }
    }

    @Test
    void aucuneLectureNiEcritureSansActivation() {
        ReflectionTestUtils.setField(initialisationDonnees, "validationEnabled", false);
        initialisationDonnees.run(null);
        verifyNoInteractions(agenceRepository, voyageurRepository, vehiculeRepository, passwordEncoder);
    }

    @Test
    void run_preserveLesComptesEtPaiementsDeTouteBaseNonVide() {
        when(agenceRepository.count()).thenReturn(1L);
        initialisationDonnees.run(null);
        verify(voyageurRepository, never()).save(any());
        verify(voyageurRepository, never()).saveAll(any());
        verify(administrateurRepository, never()).save(any());
        verify(paiementRepository, never()).save(any());
        verifyNoInteractions(passwordEncoder);
    }

    @Test
    void refuseUneBaseMetierMemeVide() {
        ReflectionTestUtils.setField(initialisationDonnees, "databaseUrl", "jdbc:postgresql://localhost:5440/transportService");
        assertThatThrownBy(() -> initialisationDonnees.run(null)).isInstanceOf(IllegalStateException.class);
        verifyNoInteractions(passwordEncoder);
    }

    @Test
    void demonstrationIsoleeNeReserveAucunePlacePourLeChauffeur() {
        ReflectionTestUtils.setField(initialisationDonnees, "databaseUrl", "jdbc:postgresql://localhost:5440/transport_demo_test");
        ReflectionTestUtils.setField(initialisationDonnees, "demoPassword", "OnlyForThisTest123!");
        when(passwordEncoder.encode(any())).thenReturn("hash-test");
        when(agenceRepository.save(any())).thenAnswer(i -> i.getArgument(0));
        when(vehiculeRepository.save(any())).thenAnswer(i -> i.getArgument(0));
        when(voyageurRepository.save(any())).thenAnswer(i -> i.getArgument(0));
        when(restrictionRepository.save(any())).thenAnswer(i -> i.getArgument(0));
        when(agenceRepository.count()).thenReturn(0L, 1L);
        initialisationDonnees.run(null);
        initialisationDonnees.run(null);
        verify(trajetRepository, times(9)).save(argThat(t -> t.getChauffeur() != null
                && Boolean.TRUE.equals(t.getChauffeur().getPeutProposerTrajet()) && t.getNbPassagersActuels() == 0
                && t.getVilleDepart() != t.getVilleArrivee() && t.getPrixParPassager().compareTo(new BigDecimal("2500.00")) == 0));
        verify(reservationRepository, never()).save(any());
        verify(paiementRepository, never()).save(any());
        verify(restrictionRepository).save(any());
    }

    @Test
    void demonstrationUtiliseLesTroisComptesTransportEtDesMotsDePasseDistinctsParRole() {
        ReflectionTestUtils.setField(initialisationDonnees, "databaseUrl", "jdbc:postgresql://localhost:5541/transport_demo_connexions");
        String adminFixture = "TestOnly-Admin-Placeholder";
        String voyageurFixture = "TestOnly-Voyageur-Placeholder";
        ReflectionTestUtils.setField(initialisationDonnees, "demoAdminPassword", adminFixture);
        ReflectionTestUtils.setField(initialisationDonnees, "demoVoyageurPassword", voyageurFixture);
        when(passwordEncoder.encode(adminFixture)).thenReturn("hash-admin");
        when(passwordEncoder.encode(voyageurFixture)).thenReturn("hash-voyageur");
        when(agenceRepository.save(any())).thenAnswer(i -> i.getArgument(0));
        when(vehiculeRepository.save(any())).thenAnswer(i -> i.getArgument(0));
        when(voyageurRepository.save(any())).thenAnswer(i -> i.getArgument(0));
        when(restrictionRepository.save(any())).thenAnswer(i -> i.getArgument(0));
        initialisationDonnees.run(null);
        for (String email : new String[]{"admin@transport.com", "admin.lyon@transport.com", "admin.paris@transport.com"}) {
            verify(administrateurRepository).save(argThat(a -> email.equals(a.getEmail()) && "hash-admin".equals(a.getPasswordHash())));
        }
        verify(voyageurRepository, times(4)).save(argThat(v -> "hash-voyageur".equals(v.getPasswordHash())));
        verify(voyageurRepository).save(argThat(v -> "G1001".equals(v.getMatricule()) && v.getTypeVoyageur() == com.transport.gestiontransport.entity.enums.TypeVoyageur.GLOBAL));
        verify(voyageurRepository).save(argThat(v -> "S10001".equals(v.getMatricule()) && v.getTypeVoyageur() == com.transport.gestiontransport.entity.enums.TypeVoyageur.AGENCE));
        verify(voyageurRepository).save(argThat(v -> "L10001".equals(v.getMatricule()) && v.getTypeVoyageur() == com.transport.gestiontransport.entity.enums.TypeVoyageur.LIBRE));
        verify(restrictionRepository).save(any());
    }

    @Test
    void demonstrationPenaliseOrganisateurF10002AvecChauffeurDistinctSansDette() {
        ReflectionTestUtils.setField(initialisationDonnees, "databaseUrl", "jdbc:postgresql://localhost:5542/transport_demo_coherence");
        ReflectionTestUtils.setField(initialisationDonnees, "demoPassword", "TestOnly-Demonstration-Placeholder");
        when(passwordEncoder.encode(any())).thenReturn("hash-demo");
        when(agenceRepository.save(any())).thenAnswer(i -> i.getArgument(0));
        when(vehiculeRepository.save(any())).thenAnswer(i -> i.getArgument(0));
        when(voyageurRepository.save(any())).thenAnswer(i -> i.getArgument(0));
        when(restrictionRepository.save(any())).thenAnswer(i -> i.getArgument(0));
        initialisationDonnees.run(null);
        var capteur = org.mockito.ArgumentCaptor.forClass(Trajet.class);
        verify(trajetRepository, times(9)).save(capteur.capture());
        var penalises = capteur.getAllValues().stream()
                .filter(t -> t.getSanctionIncompletImputeeLe() != null).toList();
        assertThat(penalises).hasSize(1);
        Trajet prive = penalises.getFirst();
        assertThat(prive.getOrganisateur()).isNotSameAs(prive.getChauffeur());
        assertThat(prive.getOrganisateur().getMatricule()).isEqualTo("F10002");
        assertThat(prive.getOrganisateur().getSolde()).isEqualByComparingTo("10000.00");
        assertThat(prive.getChauffeur().getMatricule()).isEqualTo("G1001");
        assertThat(prive.getChauffeur().getSolde()).isZero();
        assertThat(prive.getSanctionIncompletPayeeLe()).isNull();
        assertThat(prive.getTypeTrajet()).isEqualTo(com.transport.gestiontransport.entity.enums.TypeTrajet.PRIVE);
        assertThat(prive.getDateDebut()).isBefore(java.time.LocalDateTime.now(com.transport.gestiontransport.config.TransportLocalisation.ZONE));
        assertThat(capteur.getAllValues()).allSatisfy(t -> assertThat(t.getOrganisateur()).isNotNull());
    }

    @Test
    void refuseLaMiseAJourDesComptesSurLaBaseMetier() {
        when(agenceRepository.count()).thenReturn(1L);
        ReflectionTestUtils.setField(initialisationDonnees, "updateCredentials", true);
        ReflectionTestUtils.setField(initialisationDonnees, "databaseUrl", "jdbc:postgresql://localhost:5440/transportService");
        assertThatThrownBy(() -> initialisationDonnees.run(null)).isInstanceOf(IllegalStateException.class);
        verifyNoInteractions(passwordEncoder);
        verify(administrateurRepository, never()).findAll();
    }

    @Test
    void refuseUnDoublonDeMatriculeAvantTouteEcriture() {
        when(agenceRepository.count()).thenReturn(1L);
        ReflectionTestUtils.setField(initialisationDonnees, "updateCredentials", true);
        ReflectionTestUtils.setField(initialisationDonnees, "databaseUrl", "jdbc:postgresql://127.0.0.1:5541/transport_schema_copy_test");
        ReflectionTestUtils.setField(initialisationDonnees, "previousAdminDomain", "anciens-comptes.example.test");
        when(administrateurRepository.findAll()).thenReturn(java.util.List.of(
                Administrateur.builder().email("admin@anciens-comptes.example.test").build(),
                Administrateur.builder().email("admin.lyon@anciens-comptes.example.test").build(),
                Administrateur.builder().email("admin.paris@anciens-comptes.example.test").build()));
        Voyageur ancien = Voyageur.builder().matricule("G1001").typeVoyageur(com.transport.gestiontransport.entity.enums.TypeVoyageur.GLOBAL).build();
        ancien.setId(1L);
        Voyageur nouveau = Voyageur.builder().matricule("V1001").typeVoyageur(com.transport.gestiontransport.entity.enums.TypeVoyageur.GLOBAL).build();
        nouveau.setId(2L);
        when(voyageurRepository.findAll()).thenReturn(java.util.List.of(ancien, nouveau));
        assertThatThrownBy(() -> initialisationDonnees.run(null)).isInstanceOf(IllegalStateException.class).hasMessageContaining("doublon");
        verify(voyageurRepository, never()).saveAllAndFlush(any());
        verifyNoInteractions(passwordEncoder);
    }

    @Test
    void migreUniquementLesComptesDeValidationAvecLeDomaineConfigure() {
        when(administrateurRepository.count()).thenReturn(4L);
        ReflectionTestUtils.setField(initialisationDonnees, "updateCredentials", true);
        ReflectionTestUtils.setField(initialisationDonnees, "databaseUrl", "jdbc:postgresql://127.0.0.1:5541/transport_schema_copy_test");
        ReflectionTestUtils.setField(initialisationDonnees, "previousAdminDomain", "anciens-comptes.example.test");
        Administrateur global = Administrateur.builder().email("admin@anciens-comptes.example.test").build();
        Administrateur lyon = Administrateur.builder().email("admin.lyon@transport.com").build();
        Administrateur paris = Administrateur.builder().email("admin.paris@anciens-comptes.example.test").build();
        Administrateur autre = Administrateur.builder().email("admin@externe.example.test").build();
        when(administrateurRepository.findAll()).thenReturn(java.util.List.of(global, lyon, paris, autre));

        initialisationDonnees.run(null);
        ReflectionTestUtils.setField(initialisationDonnees, "previousAdminDomain", "");
        initialisationDonnees.run(null);

        assertThat(global.getEmail()).isEqualTo("admin@transport.com");
        assertThat(lyon.getEmail()).isEqualTo("admin.lyon@transport.com");
        assertThat(paris.getEmail()).isEqualTo("admin.paris@transport.com");
        assertThat(autre.getEmail()).isEqualTo("admin@externe.example.test");
        verify(administrateurRepository, times(2)).saveAllAndFlush(java.util.List.of(global, lyon, paris));
    }

    @Test
    void prepareDeuxVehiculesDeDemonstrationSansModifierLesRessourcesHistoriques() {
        when(agenceRepository.count()).thenReturn(1L);
        ReflectionTestUtils.setField(initialisationDonnees, "prepareVehicles", true);
        ReflectionTestUtils.setField(initialisationDonnees, "databaseUrl", "jdbc:postgresql://127.0.0.1:5541/transport_schema_copy_test");
        Agence agence = Agence.builder().nom("Agence test").build();
        agence.setId(1L);
        Vehicule historique = Vehicule.builder().nom("Ressource historique").disponible(false).build();
        var vehicules = new java.util.ArrayList<Vehicule>();
        vehicules.add(historique);
        when(agenceRepository.findAll()).thenReturn(java.util.List.of(agence));
        when(vehiculeRepository.findByAgenceId(1L)).thenReturn(vehicules);
        when(vehiculeRepository.save(any())).thenAnswer(i -> {Vehicule v=i.getArgument(0); vehicules.add(v); return v;});
        initialisationDonnees.run(null);
        initialisationDonnees.run(null);
        verify(vehiculeRepository, times(2)).save(argThat(v -> v.getDisponible() && v.getAgence()==agence));
        assertThat(historique.getDisponible()).isFalse();
        verifyNoInteractions(passwordEncoder);
        verify(administrateurRepository, never()).save(any());
    }

    @Test
    void renommeLesVoituresDeDemonstrationSansRecreationNiChangementDeDisponibilite() {
        when(agenceRepository.count()).thenReturn(1L);
        ReflectionTestUtils.setField(initialisationDonnees, "prepareVehicles", true);
        ReflectionTestUtils.setField(initialisationDonnees, "databaseUrl", "jdbc:postgresql://127.0.0.1:5541/transport_schema_copy_test");
        Agence agence = Agence.builder().nom("Agence test").build();
        agence.setId(1L);
        Vehicule clio = Vehicule.builder().nom("Voiture DÉMONSTRATION 1").disponible(false).agence(agence).build();
        clio.setId(10L);
        Vehicule peugeot = Vehicule.builder().nom("Voiture DÉMONSTRATION 2").disponible(true).agence(agence).build();
        peugeot.setId(11L);
        when(agenceRepository.findAll()).thenReturn(java.util.List.of(agence));
        when(vehiculeRepository.findByAgenceId(1L)).thenReturn(java.util.List.of(clio, peugeot));
        initialisationDonnees.run(null);
        initialisationDonnees.run(null);
        verify(vehiculeRepository).save(clio);
        verify(vehiculeRepository).save(peugeot);
        assertThat(clio.getId()).isEqualTo(10L);
        assertThat(clio.getNom()).isEqualTo("Renault Clio");
        assertThat(clio.getDisponible()).isFalse();
        assertThat(peugeot.getId()).isEqualTo(11L);
        assertThat(peugeot.getNom()).isEqualTo("Peugeot 308");
        assertThat(peugeot.getDisponible()).isTrue();
    }

    @Test
    void refuseLaPreparationDesVehiculesSurLaBaseMetier() {
        when(agenceRepository.count()).thenReturn(1L);
        ReflectionTestUtils.setField(initialisationDonnees, "prepareVehicles", true);
        ReflectionTestUtils.setField(initialisationDonnees, "databaseUrl", "jdbc:postgresql://localhost:5440/transportService");
        assertThatThrownBy(() -> initialisationDonnees.run(null)).isInstanceOf(IllegalStateException.class);
        verify(vehiculeRepository, never()).save(any());
    }

    @Test
    void renommeLesAgencesTransportSansChangerLeursRattachements() {
        when(agenceRepository.count()).thenReturn(2L);
        ReflectionTestUtils.setField(initialisationDonnees, "prepareAgencies", true);
        ReflectionTestUtils.setField(initialisationDonnees, "databaseUrl", "jdbc:postgresql://127.0.0.1:5541/transport_schema_copy_test");
        ReflectionTestUtils.setField(initialisationDonnees, "previousAgencyPrefix", "Ancienne Enseigne");
        Agence lyon = Agence.builder().nom("Ancienne Enseigne Lyon").adresse("Adresse conservée").build();
        lyon.setId(1L);
        Agence paris = Agence.builder().nom("Ancienne Enseigne Paris").build();
        paris.setId(2L);
        when(agenceRepository.findAll()).thenReturn(java.util.List.of(lyon, paris));
        initialisationDonnees.run(null);
        initialisationDonnees.run(null);
        verify(agenceRepository).save(lyon);
        verify(agenceRepository).save(paris);
        assertThat(lyon.getNom()).isEqualTo("Agence Mobilité Abidjan");
        assertThat(paris.getNom()).isEqualTo("Agence Mobilité Bouaké");
        assertThat(lyon.getId()).isEqualTo(1L);
        assertThat(paris.getId()).isEqualTo(2L);
        assertThat(lyon.getAdresse()).isEqualTo("Adresse conservée");
        verify(vehiculeRepository, never()).save(any());
        verifyNoInteractions(passwordEncoder);
    }

    @Test
    void renommeAussiLesAgencesDejaNommeesTransportSansToucherAuxAutres() {
        when(agenceRepository.count()).thenReturn(3L);
        ReflectionTestUtils.setField(initialisationDonnees, "prepareAgencies", true);
        ReflectionTestUtils.setField(initialisationDonnees, "databaseUrl", "jdbc:postgresql://127.0.0.1:5541/transport_schema_copy_test");
        Agence elegant = Agence.builder().nom("Agence Transport Lyon").build();
        Agence design = Agence.builder().nom("Agence Transport Paris").build();
        Agence autre = Agence.builder().nom("Agence indépendante").build();
        when(agenceRepository.findAll()).thenReturn(java.util.List.of(elegant, design, autre));
        initialisationDonnees.run(null);
        initialisationDonnees.run(null);
        assertThat(elegant.getNom()).isEqualTo("Agence Mobilité Abidjan");
        assertThat(design.getNom()).isEqualTo("Agence Mobilité Bouaké");
        assertThat(autre.getNom()).isEqualTo("Agence indépendante");
        verify(agenceRepository).save(elegant);
        verify(agenceRepository).save(design);
        verify(agenceRepository, never()).save(autre);
        verifyNoInteractions(passwordEncoder);
    }

    @Test
    void refuseLeRenommageDesAgencesSurLaBaseMetier() {
        when(agenceRepository.count()).thenReturn(1L);
        ReflectionTestUtils.setField(initialisationDonnees, "prepareAgencies", true);
        ReflectionTestUtils.setField(initialisationDonnees, "databaseUrl", "jdbc:postgresql://localhost:5440/transportService");
        assertThatThrownBy(() -> initialisationDonnees.run(null)).isInstanceOf(IllegalStateException.class);
        verify(agenceRepository, never()).save(any());
    }

    @Test
    void refuseUnMotDePasseDepassantLaLimiteBcryptAvantTouteInsertion() {
        ReflectionTestUtils.setField(initialisationDonnees, "databaseUrl", "jdbc:postgresql://localhost:5440/transport_demo_test");
        ReflectionTestUtils.setField(initialisationDonnees, "demoPassword", "a".repeat(73));
        assertThatThrownBy(() -> initialisationDonnees.run(null)).isInstanceOf(IllegalStateException.class).hasMessageContaining("72 octets");
        verify(agenceRepository, never()).save(any());
        verifyNoInteractions(passwordEncoder);
    }
}
