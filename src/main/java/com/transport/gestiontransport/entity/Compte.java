package com.transport.gestiontransport.entity;

import com.transport.gestiontransport.entity.enums.StatutCompte;
import com.transport.gestiontransport.exception.BusinessException;
import jakarta.persistence.*;
import lombok.Getter;

@Getter
@MappedSuperclass
public abstract class Compte extends BaseEntity {
    @Enumerated(EnumType.STRING)
    @Column(name = "statut_compte", nullable = false, length = 32)
    private StatutCompte statutCompte = StatutCompte.ACTIF;

    @Column(name = "version_session", nullable = false)
    private long versionSession;

    public boolean actif() {
        return statutCompte == StatutCompte.ACTIF;
    }

    public void changerStatut(StatutCompte cible) {
        if (statutCompte == StatutCompte.EN_ATTENTE_ACTIVATION
                || cible == null || cible == StatutCompte.EN_ATTENTE_ACTIVATION) {
            throw new BusinessException("Une activation nécessite une invitation.");
        }
        if (statutCompte != cible) {
            statutCompte = cible;
            versionSession++;
        }
    }
}
