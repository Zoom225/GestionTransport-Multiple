package com.transport.gestiontransport.config;

import com.transport.gestiontransport.entity.Administrateur;
import com.transport.gestiontransport.entity.Voyageur;
import com.transport.gestiontransport.entity.enums.TypeCompte;

// Même représentation à la connexion et lors de la relecture du compte en base.
public record IdentiteJwt(TypeCompte typeCompte, String subject, String role, Long compteId, long versionSession) {
    public static IdentiteJwt de(Administrateur admin) {
        return new IdentiteJwt(TypeCompte.ADMIN, admin.getEmail(), admin.getTypeAdministrateur().name(),
                admin.getId(), admin.getVersionSession());
    }

    public static IdentiteJwt de(Voyageur voyageur) {
        return new IdentiteJwt(TypeCompte.VOYAGEUR, voyageur.getMatricule(), voyageur.getTypeVoyageur().name(),
                voyageur.getId(), voyageur.getVersionSession());
    }
}
