package com.transport.gestiontransport.service;

import com.transport.gestiontransport.entity.Trajet;
import com.transport.gestiontransport.entity.Vehicule;
import com.transport.gestiontransport.entity.enums.StatutTrajet;
import com.transport.gestiontransport.exception.BusinessException;
import com.transport.gestiontransport.repository.IndisponibiliteServiceRepository;
import com.transport.gestiontransport.repository.TrajetRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.LocalTime;

@Service
@RequiredArgsConstructor
public class PlanningVehicule {
    private final TrajetRepository trajets;
    private final IndisponibiliteServiceRepository fermetures;

    // En modification, seul le trajet en cours peut occuper son propre créneau.
    public LocalDateTime verifierCreneau(Vehicule vehicule, LocalDateTime debut, Long trajetModifieId) {
        var agence = vehicule.getAgence();
        LocalDateTime fin = debut.plusMinutes(agence.getDureeTrajetMinutes());
        verifierFermeture(vehicule, debut.toLocalDate());
        verifierHoraires(vehicule, debut, fin);

        int pause = agence.getDureeEntreTrajetMinutes();
        var conflits = trajets.findOverlappingTrajets(
                vehicule.getId(), debut.minusMinutes(pause), fin.plusMinutes(pause), StatutTrajet.ANNULE);
        for (Trajet conflit : conflits) {
            if (trajetModifieId == null || !trajetModifieId.equals(conflit.getId())) {
                throw new BusinessException("Ce créneau est déjà réservé sur le vehicule : " + vehicule.getId());
            }
        }
        return fin;
    }

    private void verifierFermeture(Vehicule vehicule, LocalDate date) {
        boolean closedGlobally = fermetures.existsByDateAndGlobalTrue(date);
        boolean closedForAgence = fermetures.existsByDateAndAgenceId(date, vehicule.getAgence().getId());
        if (closedGlobally || closedForAgence) {
            throw new BusinessException("Le agence est fermé à la date : " + date);
        }
    }

    private void verifierHoraires(Vehicule vehicule, LocalDateTime debut, LocalDateTime fin) {
        LocalTime openingTime = vehicule.getAgence().getHeureOuverture();
        LocalTime closingTime = vehicule.getAgence().getHeureFermeture();
        if (!debut.toLocalDate().equals(fin.toLocalDate())
                || debut.toLocalTime().isBefore(openingTime) || fin.toLocalTime().isAfter(closingTime)) {
            throw new BusinessException("Le trajet est en dehors des heures d'ouverture de cette agence (" + openingTime + " - " + closingTime + ").");
        }
    }
}
