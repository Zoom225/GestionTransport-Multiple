package com.transport.gestiontransport.service;

import com.transport.gestiontransport.dto.request.TrajetRequest;
import com.transport.gestiontransport.entity.Trajet;
import com.transport.gestiontransport.dto.request.CreateTrajetRequest;
import com.transport.gestiontransport.dto.response.TrajetDto;

import java.util.List;
import java.math.BigDecimal;
import com.transport.gestiontransport.entity.enums.DestinationIvoirienne;
import java.time.LocalDate;

public interface TrajetService {
    void checkReadAccess(Long trajetId);

    int REQUIRED_PASSAGERS_PER_TRAJET = Trajet.MAX_CLIENTS;
    BigDecimal PRIX_CLIENT_XOF = com.transport.gestiontransport.config.TransportLocalisation.PRIX_PASSAGER;
    BigDecimal PRIX_TRAJET_XOF = PRIX_CLIENT_XOF.multiply(BigDecimal.valueOf(REQUIRED_PASSAGERS_PER_TRAJET));

    static boolean estQualifiePourCovoiturage(Trajet trajet) {
        return trajet.getChauffeur() != null && trajet.getVilleDepart() != null
                && trajet.getVilleArrivee() != null && trajet.getVilleDepart() != trajet.getVilleArrivee()
                && trajet.getPrixParPassager() != null && PRIX_CLIENT_XOF.compareTo(trajet.getPrixParPassager()) == 0
                && trajet.getPrixTotal() != null && PRIX_TRAJET_XOF.compareTo(trajet.getPrixTotal()) == 0;
    }

    TrajetDto createTrajet(CreateTrajetRequest request, String username);
    TrajetDto createTrajetForAdmin(CreateTrajetRequest request);
    List<TrajetDto> searchPublicTrajets(DestinationIvoirienne depart, DestinationIvoirienne arrivee, LocalDate date);

    List<TrajetDto> findAllTrajets();

    List<TrajetDto> getPublicAvailableTrajets();

    List<TrajetDto> findByOrganisateur(Long organisateurId);

    List<TrajetDto> findByAgence(Long agenceId);

    Trajet getTrajetEntityById(Long id);

    TrajetDto getTrajetDtoById(Long id);

    TrajetDto updateTrajet(Long trajetId, TrajetRequest request);

    void deleteTrajet(Long trajetId);

    void cancelTrajet(Long trajetId, Long requesterId);

    void convertToPublic(Long trajetId);

    void checkAndConvertExpiredPrivateTrajets();

    /**
     * Règle métier : impute la sanction équivalente aux 4 places (10 000 FCFA) au voyageur organisateur.
     * Le chauffeur affecté n'est jamais débité du seul fait qu'il conduit.
     * lorsqu'un trajet privé arrive à échéance en restant incomplet sans conversion publique autorisée.
     */
    void imputerSanctionTrajetPriveIncomplet(Long trajetId);

    void payerSanction(Long trajetId, Long voyageurId);
}
