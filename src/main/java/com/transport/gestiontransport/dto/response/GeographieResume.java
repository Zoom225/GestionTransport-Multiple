package com.transport.gestiontransport.dto.response;

import com.transport.gestiontransport.entity.Trajet;
import com.transport.gestiontransport.entity.enums.DestinationIvoirienne;
import com.transport.gestiontransport.entity.enums.TypeDeplacement;

/** Informations publiques, sans adresse précise ni instructions. */
public record GeographieResume(TypeDeplacement typeDeplacement,
        DestinationIvoirienne communeDepart, String zoneDepart,
        DestinationIvoirienne communeArrivee, String zoneArrivee) {
    @com.fasterxml.jackson.annotation.JsonProperty
    public String communeDepartLibelle() {return communeDepart == null ? null : communeDepart.getLibelle();}
    @com.fasterxml.jackson.annotation.JsonProperty
    public String communeArriveeLibelle() {return communeArrivee == null ? null : communeArrivee.getLibelle();}
    public static GeographieResume depuis(Trajet trajet) {
        if (trajet.getTypeDeplacement() == null) return null;
        var depart = trajet.getPointDepart();
        var arrivee = trajet.getPointArrivee();
        return new GeographieResume(trajet.getTypeDeplacement(),
                depart == null ? null : depart.getCommunePrecision(), depart == null ? null : depart.getZone(),
                arrivee == null ? null : arrivee.getCommunePrecision(), arrivee == null ? null : arrivee.getZone());
    }
}
