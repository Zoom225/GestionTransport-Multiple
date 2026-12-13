package com.transport.gestiontransport;

import com.transport.gestiontransport.entity.*;
import com.transport.gestiontransport.entity.enums.StatutReservation;
import com.transport.gestiontransport.repository.ReservationRepository;
import com.transport.gestiontransport.service.TrajetService;
import com.transport.gestiontransport.service.impl.*;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.security.access.AccessDeniedException;
import java.util.List;
import static org.assertj.core.api.Assertions.*;
import static org.mockito.Mockito.*;

class RendezVousServiceTest {
    final TrajetService trajets = mock(TrajetService.class);
    final ReservationRepository reservations = mock(ReservationRepository.class);
    final VoyageurCourantService voyageurs = mock(VoyageurCourantService.class);
    final AdminAuthorizationService admins = mock(AdminAuthorizationService.class);
    final RendezVousService service = new RendezVousService(trajets, reservations, voyageurs, admins);
    Trajet trajet;
    @BeforeEach void preparer() {
        var chauffeur = new Voyageur(); chauffeur.setId(1L);
        trajet = new Trajet(); trajet.setId(10L); trajet.setChauffeur(chauffeur);
        when(trajets.getTrajetEntityById(10L)).thenReturn(trajet);
        when(voyageurs.currentVoyageurId()).thenReturn(2L);
    }
    @Test void refusAvantConfirmationEtApresAnnulation() {
        assertThatThrownBy(() -> service.consulter(10L)).isInstanceOf(AccessDeniedException.class);
        verify(reservations).existsByTrajetIdAndVoyageurIdAndStatutIn(10L, 2L, List.of(StatutReservation.CONFIRMEE));
    }
    @Test void confirmeAccedeSansInventerAdresseHistorique() {
        when(reservations.existsByTrajetIdAndVoyageurIdAndStatutIn(10L, 2L, List.of(StatutReservation.CONFIRMEE))).thenReturn(true);
        assertThat(service.consulter(10L).depart()).isNull();
        assertThat(service.consulter(10L).arrivee()).isNull();
    }
    @Test void chauffeurEtOrganisateurAutorisés() {
        when(voyageurs.currentVoyageurId()).thenReturn(1L);
        assertThatCode(() -> service.consulter(10L)).doesNotThrowAnyException();
        var organisateur = new Voyageur(); organisateur.setId(2L); trajet.setOrganisateur(organisateur);
        when(voyageurs.currentVoyageurId()).thenReturn(2L);
        assertThatCode(() -> service.consulter(10L)).doesNotThrowAnyException();
        verifyNoInteractions(reservations);
    }
    @Test void administrateurToujoursSoumisAuPerimetre() {
        when(admins.isAdmin()).thenReturn(true);
        assertThatCode(() -> service.consulter(10L)).doesNotThrowAnyException();
        doThrow(new AccessDeniedException("Autre agence")).when(trajets).checkReadAccess(10L);
        assertThatThrownBy(() -> service.consulter(10L)).isInstanceOf(AccessDeniedException.class);
    }
    @Test void resumePublicSansLieuNiInstructions() throws Exception {
        trajet.setTypeDeplacement(com.transport.gestiontransport.entity.enums.TypeDeplacement.DISTRICT_ABIDJAN);
        trajet.setPointDepart(new PointTrajet(null, "Zone générale", "Adresse privée confidentielle", "Instruction privée"));
        String json = new com.fasterxml.jackson.databind.ObjectMapper().writeValueAsString(
                com.transport.gestiontransport.dto.response.GeographieResume.depuis(trajet));
        assertThat(json).contains("Zone générale").doesNotContain("Adresse privée", "Instruction privée");
    }
    @Test void refusDePerimetreMetierExposeCommeInterdiction() {
        when(admins.isAdmin()).thenReturn(true);
        doThrow(new com.transport.gestiontransport.exception.BusinessException("Autre agence"))
                .when(trajets).checkReadAccess(10L);
        assertThatThrownBy(() -> service.consulter(10L)).isInstanceOf(AccessDeniedException.class);
    }
}
