package com.transport.gestiontransport.service.impl;

import com.transport.gestiontransport.entity.Agence;
import com.transport.gestiontransport.entity.Trajet;
import com.transport.gestiontransport.entity.Vehicule;
import com.transport.gestiontransport.entity.Voyageur;
import com.transport.gestiontransport.entity.enums.StatutTrajet;
import com.transport.gestiontransport.entity.enums.TypeVoyageur;
import com.transport.gestiontransport.exception.BusinessException;
import com.transport.gestiontransport.service.TrajetService;

import java.time.LocalDateTime;
import java.time.temporal.ChronoUnit;

// Règles sans écriture en base. Les services appelants conservent leurs transactions et leurs verrous.
final class ReglesParticipation {
    private ReglesParticipation() {}

    // La consultation publique reste possible avant la connexion.
    static boolean visibleAuCatalogue(Voyageur voyageur, Vehicule vehicule) {
        if (voyageur == null) return true;
        if (!voyageur.peutAccederZoneVip(vehicule)) return false;
        return voyageur.getTypeVoyageur() != TypeVoyageur.AGENCE
                || (voyageur.getAgence() != null && voyageur.getAgence().getId().equals(vehicule.getAgence().getId()));
    }

    // Recontrôler le trajet lors de la demande, de la préparation du règlement et de la confirmation.
    static void verifierConditionsTrajet(Trajet trajet, Voyageur voyageur, LocalDateTime maintenant) {
        voyageur.verifierZoneVip(trajet.getVehicule());
        if (!trajet.avecChauffeur()) throw new BusinessException("Le chauffeur du trajet est obligatoire.");
        if (trajet.conduitPar(voyageur.getId())) {
            throw new BusinessException("Le chauffeur ne réserve aucune des quatre places clients.");
        }
        if (!TrajetService.estQualifiePourCovoiturage(trajet)) {
            throw new BusinessException("Ce trajet historique n'est pas encore qualifié pour le covoiturage.");
        }
        if (trajet.getStatut() == StatutTrajet.ANNULE) throw new BusinessException("Le trajet est annulé.");
        if (trajet.getStatut() == StatutTrajet.COMPLET || trajet.getNbPassagersActuels() >= Trajet.MAX_CLIENTS) {
            throw new BusinessException("Le trajet est déjà complet.");
        }
        if (!trajet.getDateDebut().isAfter(maintenant)) throw new BusinessException("Le départ doit être futur.");
        int maximum = switch (voyageur.getTypeVoyageur()) { case GLOBAL -> 21; case AGENCE -> 14; case LIBRE -> 5; };
        long jours = ChronoUnit.DAYS.between(maintenant.toLocalDate(), trajet.getDateDebut().toLocalDate());
        if (jours > maximum) throw new BusinessException("Ce profil ne peut réserver plus de " + maximum + " jours à l'avance.");
        Agence agence = trajet.getVehicule().getAgence() != null ? trajet.getVehicule().getAgence() : trajet.getChauffeur() == null ? null : trajet.getChauffeur().getAgence();
        if (voyageur.getTypeVoyageur() == TypeVoyageur.AGENCE && (voyageur.getAgence() == null || agence == null
                || !voyageur.getAgence().getId().equals(agence.getId()))) {
            throw new BusinessException("Un voyageur AGENCE ne peut réserver que dans son agence autorisée.");
        }
    }

    // Vérifie que l’organisateur peut utiliser les véhicules de cette agence.
    static void verifierAgenceOrganisateur(Voyageur organisateur, Vehicule vehicule) {
        organisateur.verifierZoneVip(vehicule);
        if (organisateur.getTypeVoyageur() == TypeVoyageur.AGENCE) {
            // Regle metier : un voyageur AGENCE ne peut creer un trajet que sur sa propre agence.
            if (organisateur.getAgence() == null || !organisateur.getAgence().getId().equals(vehicule.getAgence().getId())) {
                throw new BusinessException("Un voyageur AGENCE ne peut créer un trajet que sur sa propre agence.");
            }
        }
    }
}
