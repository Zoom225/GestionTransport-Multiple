package com.transport.gestiontransport.service.impl;

import com.transport.gestiontransport.dto.response.StatistiquesResponse;
import com.transport.gestiontransport.entity.enums.TypeAdministrateur;
import com.transport.gestiontransport.repository.ReservationRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
@RequiredArgsConstructor
public class StatistiquesService {
    private final AdminAuthorizationService autorisation;
    private final ReservationRepository reservations;

    // Regroupe les indicateurs consultables dans le périmètre administratif.
    @Transactional(readOnly = true)
    public StatistiquesResponse consulter() {
        var admin = autorisation.currentAdmin();
        boolean global = admin.getTypeAdministrateur() == TypeAdministrateur.GLOBAL;
        Long agenceId = admin.getAgence() == null ? null : admin.getAgence().getId();
        return reservations.statistiques(global, agenceId);
    }
}
