package com.transport.gestiontransport.service;

import com.transport.gestiontransport.entity.Agence;
import com.transport.gestiontransport.entity.Trajet;
import com.transport.gestiontransport.entity.Vehicule;
import com.transport.gestiontransport.entity.enums.StatutTrajet;
import com.transport.gestiontransport.exception.BusinessException;
import com.transport.gestiontransport.repository.IndisponibiliteServiceRepository;
import com.transport.gestiontransport.repository.TrajetRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import java.time.LocalDateTime;
import java.time.LocalTime;
import java.util.List;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;

class PlanningVehiculeTest {
    private final TrajetRepository trajets = mock(TrajetRepository.class);
    private final IndisponibiliteServiceRepository fermetures = mock(IndisponibiliteServiceRepository.class);
    private final PlanningVehicule planning = new PlanningVehicule(trajets, fermetures);
    private final LocalDateTime debut = LocalDateTime.of(2030, 3, 5, 9, 0);
    private final Vehicule vehicule = new Vehicule();

    @BeforeEach
    void configurerAgence() {
        Agence agence = new Agence();
        agence.setId(9L);
        agence.setHeureOuverture(LocalTime.of(9, 0));
        agence.setHeureFermeture(LocalTime.of(18, 0));
        agence.setDureeTrajetMinutes(75);
        agence.setDureeEntreTrajetMinutes(10);
        vehicule.setAgence(agence);
        vehicule.setId(7L);
    }

    @Test
    void respecteLesParametresDeChaqueAgence() {
        assertEquals(debut.plusMinutes(75), planning.verifierCreneau(vehicule, debut, null));
        verify(trajets).findOverlappingTrajets(7L, debut.minusMinutes(10), debut.plusMinutes(85), StatutTrajet.ANNULE);
        assertEquals(debut.withHour(18), planning.verifierCreneau(vehicule, debut.plusMinutes(465), null));
    }

    @Test
    void seuleLaModificationPeutConserverSonPropreCreneau() {
        Trajet actuel = new Trajet();
        actuel.setId(42L);
        Trajet autre = new Trajet();
        autre.setId(43L);
        when(trajets.findOverlappingTrajets(any(), any(), any(), any())).thenReturn(List.of(actuel));
        assertThrows(BusinessException.class, () -> planning.verifierCreneau(vehicule, debut, null));
        assertDoesNotThrow(() -> planning.verifierCreneau(vehicule, debut, 42L));
        when(trajets.findOverlappingTrajets(any(), any(), any(), any())).thenReturn(List.of(actuel, autre));
        assertThrows(BusinessException.class, () -> planning.verifierCreneau(vehicule, debut, 42L));
    }

    @Test
    void refuseLesFermeturesAvantDeChercherUnVehiculeLibre() {
        when(fermetures.existsByDateAndGlobalTrue(debut.toLocalDate())).thenReturn(true, false);
        when(fermetures.existsByDateAndAgenceId(debut.toLocalDate(), 9L)).thenReturn(false, true);
        assertThrows(BusinessException.class, () -> planning.verifierCreneau(vehicule, debut, null));
        assertThrows(BusinessException.class, () -> planning.verifierCreneau(vehicule, debut, 42L));
        verifyNoInteractions(trajets);
    }
}
