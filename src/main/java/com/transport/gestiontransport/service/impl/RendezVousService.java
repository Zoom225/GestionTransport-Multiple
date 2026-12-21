package com.transport.gestiontransport.service.impl;

import com.transport.gestiontransport.dto.request.GeographieTrajetRequest;
import com.transport.gestiontransport.entity.enums.StatutReservation;
import com.transport.gestiontransport.repository.ReservationRepository;
import com.transport.gestiontransport.service.TrajetService;
import lombok.RequiredArgsConstructor;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import java.util.List;

@Service
@RequiredArgsConstructor
public class RendezVousService {
    private final TrajetService trajets;
    private final ReservationRepository reservations;
    private final VoyageurCourantService voyageurs;
    private final AdminAuthorizationService administrateurs;

    // Restitue les informations de rendez-vous selon les droits de consultation.
    @Transactional(readOnly = true)
    public com.transport.gestiontransport.dto.response.RendezVousDto consulter(Long trajetId) {
        try {
            trajets.checkReadAccess(trajetId);
        } catch (com.transport.gestiontransport.exception.BusinessException ex) {
            if (administrateurs.isAdmin()) {
                throw new AccessDeniedException("Ce trajet est hors de votre périmètre administratif.", ex);
            }
            throw ex;
        }
        var trajet = trajets.getTrajetEntityById(trajetId);
        if (!administrateurs.isAdmin()) {
            Long voyageurId = voyageurs.currentVoyageurId();
            boolean responsable = trajet.estResponsable(voyageurId)
                    || trajet.getChauffeur().getId().equals(voyageurId);
            if (!responsable && !reservations.existsByTrajetIdAndVoyageurIdAndStatutIn(
                    trajetId, voyageurId, List.of(StatutReservation.CONFIRMEE))) {
                throw new AccessDeniedException("Les lieux exacts sont disponibles après confirmation de votre réservation.");
            }
        }
        return new com.transport.gestiontransport.dto.response.RendezVousDto(trajet.getTypeDeplacement(),
                GeographieTrajetRequest.Point.depuis(trajet.getPointDepart()),
                GeographieTrajetRequest.Point.depuis(trajet.getPointArrivee()));
    }
}
