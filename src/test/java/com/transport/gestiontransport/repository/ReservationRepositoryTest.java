package com.transport.gestiontransport.repository;

import java.math.BigDecimal;
import com.transport.gestiontransport.entity.enums.StatutPaiement;

import com.transport.gestiontransport.entity.*;
import com.transport.gestiontransport.entity.enums.StatutTrajet;
import com.transport.gestiontransport.entity.enums.StatutReservation;
import com.transport.gestiontransport.entity.enums.TypeTrajet;
import com.transport.gestiontransport.entity.enums.TypeVoyageur;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.orm.jpa.DataJpaTest;

import java.time.LocalDateTime;
import java.time.LocalTime;

import static org.assertj.core.api.Assertions.assertThat;

@DataJpaTest
@DisplayName("Tests de ReservationRepository")
class ReservationRepositoryTest {

    @Autowired
    private ReservationRepository reservationRepository;

    @Autowired
    private PaiementRepository paiementRepository;

    @Autowired
    private TrajetRepository trajetRepository;

    @Autowired
    private VoyageurRepository voyageurRepository;

    @Autowired
    private AgenceRepository agenceRepository;

    @Autowired
    private VehiculeRepository vehiculeRepository;

    @Test
    @DisplayName("existsByTrajetIdAndVoyageurId détecte un voyageur déjà inscrit")
    void shouldFindExistingReservationForVoyageurAndTrajet() {
        Agence agence = agenceRepository.save(agence());
        Vehicule vehicule = vehiculeRepository.save(Vehicule.builder().nom("Peugeot 308").agence(agence).prix(new BigDecimal("60.00")).build());
        Voyageur organisateur = voyageurRepository.save(voyageur("G1001"));
        Voyageur passager = voyageurRepository.save(voyageur("G1002"));
        Trajet trajet = trajetRepository.save(trajet(vehicule, organisateur));

        var reservation = reservationRepository.save(Reservation.builder()
                .trajet(trajet)
                .voyageur(passager)
                .statut(StatutReservation.EN_ATTENTE)
                .build());

        assertThat(reservationRepository.existsByTrajetIdAndVoyageurId(trajet.getId(), passager.getId())).isTrue();
        var stats = reservationRepository.statistiques(false, agence.getId());
        assertThat(stats.total()).isOne();
        assertThat(stats.enAttente()).isOne();
        assertThat(stats.recettes()).isZero();
        assertThat(reservationRepository.statistiques(true, null).total()).isOne();
        assertThat(reservationRepository.statistiques(false, -1L).total()).isZero();
        assertThat(reservationRepository.statistiques(false, null).total()).isZero();
        var paiement = paiementRepository.save(Paiement.builder()
                .reservation(reservation).montant(new BigDecimal("1500"))
                .statut(StatutPaiement.PAYE).build());
        assertThat(reservationRepository.statistiques(false, agence.getId()).recettes())
                .isEqualByComparingTo("1500");
        assertThat(reservationRepository.statistiques(false, -1L).recettes()).isZero();
        paiement.setStatut(StatutPaiement.REMBOURSE);
        assertThat(reservationRepository.statistiques(true, null).recettes()).isZero();
    }

    @Test
    void vipAutoriseUniquementLesZonesAttribuees() {
        var zone = agenceRepository.save(agence());
        var vehicule = Vehicule.builder().agence(zone).build();
        var client = voyageurRepository.save(voyageur("G9001"));
        var admin = org.mockito.Mockito.mock(com.transport.gestiontransport.service.impl.AdminAuthorizationService.class);
        var service = new com.transport.gestiontransport.service.impl.ZonesVipService(
                admin, voyageurRepository, agenceRepository);
        assertThat(client.peutAccederZoneVip(vehicule)).isTrue();
        service.attribuer(client.getId(), new com.transport.gestiontransport.service.impl.ZonesVipService.Acces(
                true, java.util.Set.of(zone.getId())));
        voyageurRepository.flush();
        assertThat(service.consulter(client.getId()).agenceIds()).containsExactly(zone.getId());
        client.verifierZoneVip(vehicule);
        var autre = agence();
        autre.setId(-1L);
        assertThat(client.peutAccederZoneVip(Vehicule.builder().agence(autre).build())).isFalse();
        service.attribuer(client.getId(), new com.transport.gestiontransport.service.impl.ZonesVipService.Acces(
                true, java.util.Set.of()));
        org.assertj.core.api.Assertions.assertThatThrownBy(() -> client.verifierZoneVip(vehicule))
                .isInstanceOf(org.springframework.security.access.AccessDeniedException.class);
        org.mockito.Mockito.verify(admin, org.mockito.Mockito.times(3)).requireGlobalAdmin();
    }

    private Agence agence() {
        return Agence.builder()
                .nom("Agence Lyon")
                .adresse("12 rue de la République")
                .heureOuverture(LocalTime.of(8, 0))
                .heureFermeture(LocalTime.of(22, 0))
                .dureeTrajetMinutes(90)
                .dureeEntreTrajetMinutes(15)
                .anneeCivile(2026)
                .build();
    }

    private Voyageur voyageur(String matricule) {
        return Voyageur.builder()
                .matricule(matricule)
                .nom("Martin")
                .prenom("Lucas")
                .email(matricule.toLowerCase() + "@example.com")
                .typeVoyageur(TypeVoyageur.GLOBAL)
                .solde(new BigDecimal("0.00"))
                .build();
    }

    private Trajet trajet(Vehicule vehicule, Voyageur organisateur) {
        LocalDateTime start = LocalDateTime.of(2026, 7, 10, 10, 0);
        return Trajet.builder()
                .vehicule(vehicule)
                .chauffeur(organisateur)
                .dateDebut(start)
                .dateFin(start.plusMinutes(90))
                .typeTrajet(TypeTrajet.PUBLIC)
                .statut(StatutTrajet.PLANIFIE)
                .nbPassagersActuels(1)
                .prixTotal(new BigDecimal("60.00"))
                .prixParPassager(new BigDecimal("15.00"))
                .build();
    }
}
