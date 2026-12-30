package com.transport.gestiontransport.dto.request;

import jakarta.validation.constraints.FutureOrPresent;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Pattern;
import java.time.LocalDateTime;
import com.transport.gestiontransport.entity.enums.DestinationIvoirienne;

public record CreateTrajetRequest(
    @NotNull(message = "L'ID du vehicule est obligatoire")
    Long vehiculeId,

    @NotNull(message = "La date et l'heure du trajet sont obligatoires")
    @FutureOrPresent(message = "La date du trajet doit etre dans le futur ou le present")
    LocalDateTime trajetDate,

    @NotBlank(message = "Le type de trajet est obligatoire")
    @Pattern(regexp = "PUBLIC|PRIVE", message = "Le type de trajet doit etre PUBLIC ou PRIVE")
    String trajetType,
    @NotNull(message = "La ville de départ est obligatoire") DestinationIvoirienne villeDepart,
    @NotNull(message = "La destination est obligatoire") DestinationIvoirienne villeArrivee,
    boolean publicationAutomatiqueAutorisee,
    @com.fasterxml.jackson.databind.annotation.JsonDeserialize(using = AccordExplicite.class)
    boolean consentementFinancier,
    Long chauffeurId,
    @jakarta.validation.Valid @NotNull GeographieTrajetRequest geographie
) {
    // Une chaîne ou un nombre ne valent pas une acceptation explicite du client.
    public static final class AccordExplicite extends com.fasterxml.jackson.databind.JsonDeserializer<Boolean> {
        @Override
        public Boolean getNullValue(com.fasterxml.jackson.databind.DeserializationContext contexte) {
            return false;
        }

        @Override
        public Boolean deserialize(com.fasterxml.jackson.core.JsonParser parser,
                                   com.fasterxml.jackson.databind.DeserializationContext contexte) throws java.io.IOException {
            if (parser.hasToken(com.fasterxml.jackson.core.JsonToken.VALUE_TRUE)) return true;
            parser.skipChildren();
            return false;
        }
    }

    public CreateTrajetRequest(Long vehiculeId, LocalDateTime trajetDate, String trajetType,
            DestinationIvoirienne villeDepart, DestinationIvoirienne villeArrivee,
            boolean publicationAutomatiqueAutorisee, Long chauffeurId) {
        this(vehiculeId, trajetDate, trajetType, villeDepart, villeArrivee,
                publicationAutomatiqueAutorisee, false, chauffeurId, null);
    }
    public CreateTrajetRequest(Long vehiculeId, LocalDateTime trajetDate, String trajetType) {
        this(vehiculeId, trajetDate, trajetType, null, null, false, null);
    }
}
