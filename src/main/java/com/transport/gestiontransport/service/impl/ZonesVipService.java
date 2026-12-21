package com.transport.gestiontransport.service.impl;

import com.transport.gestiontransport.entity.Agence;
import com.transport.gestiontransport.entity.Voyageur;
import com.transport.gestiontransport.entity.enums.TypeVoyageur;
import com.transport.gestiontransport.exception.BusinessException;
import com.transport.gestiontransport.exception.ResourceNotFoundException;
import com.transport.gestiontransport.repository.AgenceRepository;
import com.transport.gestiontransport.repository.VoyageurRepository;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Positive;
import java.util.Set;
import java.util.stream.Collectors;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
@RequiredArgsConstructor
public class ZonesVipService {
    private final AdminAuthorizationService autorisation;
    private final VoyageurRepository voyageurs;
    private final AgenceRepository agences;

    public record Acces(@NotNull Boolean vip, @NotNull Set<@NotNull @Positive Long> agenceIds) {}

    // Restitue le statut VIP et les identifiants des agences autorisées.
    @Transactional(readOnly = true)
    public Acces consulter(Long id) {
        autorisation.requireGlobalAdmin();
        return decrire(voyageurs.findById(id)
                .orElseThrow(() -> new ResourceNotFoundException("Voyageur introuvable.")));
    }

    // Enregistre les agences supplémentaires auxquelles le voyageur VIP peut accéder.
    @Transactional
    public Acces attribuer(Long id, Acces acces) {
        autorisation.requireGlobalAdmin();
        Voyageur voyageur = voyageurs.findByIdForUpdate(id)
                .orElseThrow(() -> new ResourceNotFoundException("Voyageur introuvable."));
        if (voyageur.getTypeVoyageur() != TypeVoyageur.GLOBAL) {
            throw new BusinessException("Le profil VIP est réservé aux voyageurs GLOBAL.");
        }
        if (!acces.vip() && !acces.agenceIds().isEmpty()) {
            throw new BusinessException("Retirez les zones avant de désactiver le profil VIP.");
        }
        var zones = agences.findAllById(acces.agenceIds());
        if (zones.size() != acces.agenceIds().size()) {
            throw new BusinessException("Une agence sélectionnée est introuvable.");
        }
        voyageur.setVip(acces.vip());
        voyageur.getZonesVip().clear();
        voyageur.getZonesVip().addAll(zones);
        return decrire(voyageur);
    }

    private Acces decrire(Voyageur voyageur) {
        return new Acces(voyageur.isVip(), voyageur.getZonesVip().stream()
                .map(Agence::getId).collect(Collectors.toSet()));
    }
}
