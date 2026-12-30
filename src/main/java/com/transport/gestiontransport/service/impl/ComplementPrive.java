package com.transport.gestiontransport.service.impl;

import com.transport.gestiontransport.entity.Restriction;
import com.transport.gestiontransport.entity.Trajet;
import com.transport.gestiontransport.entity.enums.StatutTrajet;
import com.transport.gestiontransport.entity.enums.TypeTrajet;
import java.math.BigDecimal;
import java.time.Duration;
import java.time.Instant;
import java.time.LocalDate;
import java.time.LocalDateTime;
import static com.transport.gestiontransport.config.TransportLocalisation.ZONE;
import static com.transport.gestiontransport.service.TrajetService.PRIX_CLIENT_XOF;

final class ComplementPrive {
    static final Duration DELAI = Duration.ofHours(24);
    private static final String SOURCE = "complement-prive:";

    private ComplementPrive() {}

    static boolean concerne(Trajet t, LocalDateTime maintenant) {
        return t.getConsentementFinancierLe() != null && t.getOrganisateur() != null && t.getStatut() == StatutTrajet.PLANIFIE
                && (t.getTypeTrajet() == TypeTrajet.PRIVE || t.getDateConversionPublic() != null)
                && !t.getDateDebut().isAfter(maintenant)
                && t.getNbPassagersActuels() > 0 && t.getNbPassagersActuels() < Trajet.MAX_CLIENTS;
    }

    // Le montant est figé au départ. Aucune période de suspension pendant le délai de paiement.
    static Restriction emettre(Trajet trajet, LocalDateTime emission) {
        int places = Trajet.MAX_CLIENTS - trajet.getNbPassagersActuels();
        trajet.setSanctionIncompletImputeeLe(emission);
        return Restriction.builder().trajetOrigine(trajet).voyageur(trajet.getOrganisateur())
                .sourceEvenement(SOURCE + trajet.getId())
                .motif("Complément du trajet privé · " + places + (places == 1 ? " place restante" : " places restantes"))
                .montantSanction(PRIX_CLIENT_XOF.multiply(BigDecimal.valueOf(places)))
                .dateDebut(emission.toLocalDate()).dateFin(emission.toLocalDate()).build();
    }

    static Instant echeance(Restriction ligne) {
        if (ligne == null || ligne.getSourceEvenement() == null || !ligne.getSourceEvenement().startsWith(SOURCE)) {
            return null;
        }
        return ligne.getTrajetOrigine().getSanctionIncompletImputeeLe().atZone(ZONE).toInstant().plus(DELAI);
    }

    // Le paiement tardif doit appliquer la même règle même si le planificateur est en retard.
    static void verifierRetard(Restriction ligne, Instant maintenant) {
        Instant limite = echeance(ligne);
        if (limite == null || maintenant.isBefore(limite) || ligne.getDebutSuspension() != null
                || ligne.getTrajetOrigine().getSanctionIncompletPayeeLe() != null) return;
        Instant fin = limite.plus(Duration.ofDays(7));
        ligne.setDebutSuspension(limite);
        ligne.setFinSuspension(fin);
        ligne.setDateDebut(LocalDate.ofInstant(limite, ZONE));
        ligne.setDateFin(LocalDate.ofInstant(fin, ZONE));
        ligne.setMotif(ligne.getMotif() + " · délai de paiement dépassé");
        var organisateur = ligne.getVoyageur();
        organisateur.setSolde(organisateur.getSolde().add(ligne.getMontantSanction()));
    }
}
