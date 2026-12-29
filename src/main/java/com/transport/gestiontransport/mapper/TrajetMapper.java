package com.transport.gestiontransport.mapper;

import com.transport.gestiontransport.entity.Trajet;
import com.transport.gestiontransport.entity.Voyageur;
import com.transport.gestiontransport.entity.Agence;
import com.transport.gestiontransport.entity.Vehicule;
import com.transport.gestiontransport.dto.response.TrajetDto;
import com.transport.gestiontransport.entity.enums.StatutReservation;
import com.transport.gestiontransport.entity.enums.StatutTrajet;
import com.transport.gestiontransport.entity.enums.TypeTrajet;
import org.springframework.stereotype.Service;

@Service
public class TrajetMapper {

    public TrajetDto toTrajetDto(Trajet trajet) {
        if (trajet == null) {
            return null;
        }

        Vehicule vehicule = trajet.getVehicule();
        Voyageur organisateur = trajet.getOrganisateur() != null ? trajet.getOrganisateur() : trajet.getChauffeur();
        Agence agence = (vehicule != null) ? vehicule.getAgence() : null;

        Long vehiculeId = (vehicule != null) ? vehicule.getId() : null;
        String vehiculeNom = (vehicule != null) ? vehicule.getNom() : null;
        String agenceNom = (agence != null) ? agence.getNom() : null;
        Long organisateurId = (organisateur != null) ? organisateur.getId() : null;
        String organisateurNom = (organisateur != null && organisateur.getPrenom() != null && organisateur.getNom() != null)
                ? organisateur.getPrenom() + " " + organisateur.getNom()
                : null;

        return new TrajetDto(
                trajet.getId(),
                vehiculeId,
                vehiculeNom,
                agenceNom,
                organisateurId,
                organisateurNom,
                trajet.getDateDebut() != null ? trajet.getDateDebut().toLocalDate() : null,
                trajet.getDateDebut() != null ? trajet.getDateDebut().toLocalTime() : null,
                trajet.getDateFin() != null ? trajet.getDateFin().toLocalTime() : null,
                trajet.getTypeTrajet(),
                trajet.getStatut(),
                trajet.getNbPassagersActuels(),
                trajet.getPrixParPassager(),
                trajet.getDateConversionPublic(),
                trajet.getVilleDepart(),
                trajet.getVilleArrivee(),
                agence != null ? agence.getId() : null,
                trajet.getChauffeur() != null ? trajet.getChauffeur().getId() : null,
                trajet.getChauffeurAgence() != null ? trajet.getChauffeurAgence().getNom() :
                        trajet.getChauffeur() != null ? trajet.getChauffeur().getPrenom() + " " + trajet.getChauffeur().getNom() : null,
                trajet.getSanctionIncompletImputeeLe(),
                trajet.getSanctionIncompletPayeeLe(), com.transport.gestiontransport.dto.response.GeographieResume.depuis(trajet),
                placesBloquees(trajet)
        );
    }

    // Une demande publique ordinaire ne bloque pas une place avant le paiement.
    private int placesBloquees(Trajet trajet) {
        if (trajet.getStatut() != StatutTrajet.PLANIFIE || trajet.getChauffeurAgence() == null
                || trajet.getOrganisateur() == null) return 0;
        int bloquees = 1;
        if (trajet.getReservations() == null) return bloquees;
        for (var reservation : trajet.getReservations()) {
            if (trajet.organisateurPayant(reservation.getVoyageur().getId())) {
                if (reservation.getStatut() == StatutReservation.CONFIRMEE) bloquees--;
            } else if (trajet.getTypeTrajet() == TypeTrajet.PRIVE
                    && reservation.getStatut() == StatutReservation.EN_ATTENTE) {
                bloquees++;
            }
        }
        return bloquees;
    }
}
