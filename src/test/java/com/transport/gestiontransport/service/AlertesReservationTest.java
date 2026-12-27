package com.transport.gestiontransport.service;

import org.junit.jupiter.api.Test;

import java.util.Set;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;

class AlertesReservationTest {
    private final AlertesReservation service = new AlertesReservation();

    @Test
    void seulsLesParticipantsRecoiventLeChangementEtLeCurseurEviteLesDoublons() {
        var debut = ((AlertesReservation.Alerte) service.attendre(1L, null).getResult()).curseur();
        var client = service.attendre(1L, debut);
        var chauffeur = service.attendre(2L, debut);
        var tiers = service.attendre(3L, debut);
        var alerte = new AlertesReservation.Alerte(UUID.randomUUID(), "CONFIRMEE", 9L);
        service.publier(new AlertesReservation.Changement(Set.of(1L, 2L), alerte));
        assertThat(client.getResult()).isEqualTo(alerte);
        assertThat(chauffeur.getResult()).isEqualTo(alerte);
        assertThat(tiers.hasResult()).isFalse();
        assertThat(service.attendre(3L, debut).hasResult()).isFalse();
        assertThat(service.attendre(1L, debut).getResult()).isEqualTo(alerte);
        assertThat(service.attendre(1L, alerte.curseur()).hasResult()).isFalse();
    }

    @Test
    void unCurseurInconnuDemandeUneRelectureSansDetail() {
        var reponse = (AlertesReservation.Alerte) service.attendre(4L, UUID.randomUUID()).getResult();
        assertThat(reponse.statut()).isEqualTo("RESYNC");
        assertThat(reponse.trajetId()).isNull();
    }
}
