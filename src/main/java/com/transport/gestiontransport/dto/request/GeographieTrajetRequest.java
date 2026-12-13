package com.transport.gestiontransport.dto.request;

import com.transport.gestiontransport.entity.PointTrajet;
import com.transport.gestiontransport.entity.enums.DestinationIvoirienne;
import com.transport.gestiontransport.entity.enums.TypeDeplacement;
import com.transport.gestiontransport.exception.BusinessException;
import jakarta.validation.Valid;
import jakarta.validation.constraints.NotNull;

public record GeographieTrajetRequest(@NotNull TypeDeplacement typeDeplacement,
        @NotNull @Valid Point depart, @NotNull @Valid Point arrivee) {

    public record Point(DestinationIvoirienne communePrecision,
            @jakarta.validation.constraints.Size(max = 120) String zone,
            @jakarta.validation.constraints.NotBlank @jakarta.validation.constraints.Size(max = 200) String lieu,
            @jakarta.validation.constraints.Size(max = 500) String instructions) {
        @com.fasterxml.jackson.annotation.JsonProperty(access = com.fasterxml.jackson.annotation.JsonProperty.Access.READ_ONLY)
        public String communePrecisionLibelle() {return communePrecision == null ? null : communePrecision.getLibelle();}
        public PointTrajet versEntite() { return new PointTrajet(communePrecision, zone, lieu, instructions); }

        void valider(DestinationIvoirienne destination) {
            texte(zone, 120, false);
            texte(lieu, 200, true);
            texte(instructions, 500, false);
            if (communePrecision != null && (destination != DestinationIvoirienne.ABIDJAN
                    || !communePrecision.estDansDistrictAbidjan())) {
                throw new BusinessException("La commune secondaire doit préciser Abidjan et appartenir au district.");
            }
        }

        private static void texte(String valeur, int maximum, boolean obligatoire) {
            if (obligatoire && (valeur == null || valeur.isBlank())) {
                throw new BusinessException("Les lieux exacts de départ et d’arrivée sont obligatoires.");
            }
            if (valeur != null && (valeur.length() > maximum || valeur.chars().anyMatch(Character::isISOControl)
                    || valeur.contains("<") || valeur.contains(">"))) {
                throw new BusinessException("Précision géographique trop longue ou contenant des caractères interdits.");
            }
        }

        public static Point depuis(PointTrajet point) {
            return point == null ? null : new Point(point.getCommunePrecision(), point.getZone(), point.getLieu(), point.getInstructions());
        }
    }

    public void valider(DestinationIvoirienne origine, DestinationIvoirienne destination) {
        if (typeDeplacement == null || !typeDeplacement.accepte(origine) || !typeDeplacement.accepte(destination)) {
            throw new BusinessException("Les deux destinations doivent appartenir au mode de déplacement sélectionné.");
        }
        if (origine == destination) throw new BusinessException("Choisissez deux destinations différentes.");
        if (depart == null || arrivee == null) throw new BusinessException("Renseignez les deux points du trajet.");
        depart.valider(origine);
        arrivee.valider(destination);
    }
}
