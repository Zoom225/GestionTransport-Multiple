package com.transport.gestiontransport.service;

import java.math.BigDecimal;

import com.transport.gestiontransport.entity.*;
import com.transport.gestiontransport.entity.enums.*;
import com.transport.gestiontransport.repository.*;
import com.transport.gestiontransport.service.impl.TrajetServiceImpl;
import jakarta.persistence.EntityManager;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.*;
import org.mockito.junit.jupiter.MockitoExtension;
import java.time.LocalDateTime;
import java.util.Optional;
import static org.assertj.core.api.Assertions.*;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class PenaliteOrganisateurTest {
    @Mock ReservationRepository reservations;
    @Mock TrajetRepository trajets;
    @Mock VoyageurRepository voyageurs;
    @Mock EntityManager entityManager;
    @Mock RestrictionRepository restrictionRepository;
    @InjectMocks TrajetServiceImpl service;
    Voyageur organisateur;
    Voyageur chauffeur;
    Trajet trajet;

    @BeforeEach void preparer() {
        organisateur = Voyageur.builder().solde(new BigDecimal("2500.00")).build();
        organisateur.setId(1L);
        chauffeur = Voyageur.builder().solde(new BigDecimal("0.00")).build();
        chauffeur.setId(2L);
        trajet = Trajet.builder().consentementFinancierLe(java.time.Instant.now().minusSeconds(7200)).organisateur(organisateur).chauffeur(chauffeur)
                .typeTrajet(TypeTrajet.PRIVE).statut(StatutTrajet.PLANIFIE)
                .dateDebut(LocalDateTime.now(com.transport.gestiontransport.config.TransportLocalisation.ZONE).minusMinutes(1)).nbPassagersActuels(2).build();
        trajet.setId(10L);
        lenient().when(reservations.existsByTrajetIdAndVoyageurIdAndStatutIn(eq(10L), eq(1L), any())).thenReturn(true);
        lenient().when(restrictionRepository.save(any())).thenAnswer(invocation -> {
            Restriction ligne = invocation.getArgument(0);
            lenient().when(restrictionRepository.findByTrajetOrigineId(10L)).thenReturn(Optional.of(ligne));
            return ligne;
        });
        when(trajets.findById(10L)).thenReturn(Optional.of(trajet));
        lenient().when(voyageurs.findByIdForUpdate(1L)).thenReturn(Optional.of(organisateur));
    }

    @org.junit.jupiter.params.ParameterizedTest
    @org.junit.jupiter.params.provider.CsvSource({"1,7500", "2,5000", "3,2500"})
    void factureSeulementLesPlacesRestantes(int confirmes, String montant) {
        trajet.setNbPassagersActuels(confirmes);
        service.traiterComplementPrive(10L);
        service.traiterComplementPrive(10L);
        var capture = ArgumentCaptor.forClass(Restriction.class);
        verify(restrictionRepository).save(capture.capture());
        var ligne = capture.getValue();
        assertThat(ligne.getMontantSanction()).isEqualByComparingTo(montant);
        assertThat(ligne.getDebutSuspension()).isNull();
        assertThat(ligne.getVoyageur()).isSameAs(organisateur);
        assertThat(organisateur.getSolde()).isEqualByComparingTo("2500");
        assertThat(chauffeur.getSolde()).isZero();
    }

    @Test void ancienneSanctionForfaitaireConserveSonMontant() {
        trajet.setSanctionIncompletImputeeLe(LocalDateTime.now().minusDays(10));
        organisateur.setSolde(new BigDecimal("12500"));
        service.payerSanction(10L, 1L);
        assertThat(organisateur.getSolde()).isEqualByComparingTo("2500");
    }

    @Test void ancienTrajetSansOrganisateurNeDebiteJamaisLeChauffeur() {
        trajet.setOrganisateur(null);
        service.traiterComplementPrive(10L);
        assertThat(chauffeur.getSolde()).isZero();
        assertThat(trajet.getSanctionIncompletImputeeLe()).isNull();
        verifyNoInteractions(voyageurs);
    }

    @Test void paiementSimuleUniqueSansEffacerAutreDette() {
        service.traiterComplementPrive(10L);
        service.payerSanction(10L, organisateur.getId());
        service.payerSanction(10L, organisateur.getId());
        assertThat(organisateur.getSolde()).isEqualByComparingTo("2500.00");
        assertThat(chauffeur.getSolde()).isZero();
        assertThat(trajet.getSanctionIncompletPayeeLe()).isNotNull();
        service.traiterComplementPrive(10L);
        assertThat(organisateur.getSolde()).isEqualByComparingTo("2500.00");
    }

    @Test void chauffeurNePeutPasPayerLaPenaliteDUnAutreVoyageur() {
        service.traiterComplementPrive(10L);
        assertThatThrownBy(() -> service.payerSanction(10L, chauffeur.getId()))
                .isInstanceOf(org.springframework.security.access.AccessDeniedException.class);
        assertThat(organisateur.getSolde()).isEqualByComparingTo("2500.00");
    }

    @Test void neFactureNiTrajetCompletNiPublicInitialNiAnnuleNiAvantDepartNiSansPlaceConfirmee() {
        trajet.setNbPassagersActuels(4);
        service.traiterComplementPrive(10L);
        trajet.setNbPassagersActuels(2);
        trajet.setTypeTrajet(TypeTrajet.PUBLIC);
        service.traiterComplementPrive(10L);
        trajet.setTypeTrajet(TypeTrajet.PRIVE);
        trajet.setStatut(StatutTrajet.ANNULE);
        service.traiterComplementPrive(10L);
        trajet.setStatut(StatutTrajet.PLANIFIE);
        trajet.setDateDebut(LocalDateTime.now(com.transport.gestiontransport.config.TransportLocalisation.ZONE).plusHours(25));
        service.traiterComplementPrive(10L);
        trajet.setNbPassagersActuels(0);
        trajet.setDateDebut(LocalDateTime.now(com.transport.gestiontransport.config.TransportLocalisation.ZONE).minusHours(1));
        service.traiterComplementPrive(10L);
        trajet.setDateDebut(LocalDateTime.now(com.transport.gestiontransport.config.TransportLocalisation.ZONE).plusHours(12));
        trajet.setPublicationAutomatiqueAutorisee(true);
        service.traiterComplementPrive(10L);
        verifyNoInteractions(voyageurs);
        verify(restrictionRepository, never()).save(any());
    }
}
