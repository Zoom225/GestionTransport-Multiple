package com.transport.gestiontransport.dto.response;

import java.math.BigDecimal;

import com.transport.gestiontransport.entity.enums.StatutTrajet;
import com.transport.gestiontransport.entity.enums.TypeTrajet;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.LocalTime;

public record TrajetDto(
Long id,
        Long vehiculeId,
        String vehiculeNom,
        String agenceNom,
        Long organisateurId,
        String organisateurNom,
        LocalDate date,
        LocalTime heureDebut,
        LocalTime heureFin,
        TypeTrajet typeTrajet,
        StatutTrajet statut,
        Integer nbPassagersActuels,
        BigDecimal prixParPassager,
        LocalDateTime dateConversionPublic,
        com.transport.gestiontransport.entity.enums.DestinationIvoirienne villeDepart,
        com.transport.gestiontransport.entity.enums.DestinationIvoirienne villeArrivee,
        Long agenceId,
        Long chauffeurId,
        String chauffeurNom,
        LocalDateTime sanctionImputeeLe,
        LocalDateTime sanctionPayeeLe,
        GeographieResume geographie,
        @com.fasterxml.jackson.annotation.JsonIgnore int placesBloquees
) {
    public TrajetDto(Long id,
        Long vehiculeId,
        String vehiculeNom,
        String agenceNom,
        Long organisateurId,
        String organisateurNom,
        LocalDate date,
        LocalTime heureDebut,
        LocalTime heureFin,
        TypeTrajet typeTrajet,
        StatutTrajet statut,
        Integer nbPassagersActuels,
        BigDecimal prixParPassager,
        LocalDateTime dateConversionPublic,
        com.transport.gestiontransport.entity.enums.DestinationIvoirienne villeDepart,
        com.transport.gestiontransport.entity.enums.DestinationIvoirienne villeArrivee,
        Long agenceId,
        Long chauffeurId,
        String chauffeurNom,
        LocalDateTime sanctionImputeeLe,
        LocalDateTime sanctionPayeeLe) {
        this(id, vehiculeId, vehiculeNom, agenceNom, organisateurId, organisateurNom, date, heureDebut, heureFin, typeTrajet, statut, nbPassagersActuels, prixParPassager, dateConversionPublic, villeDepart, villeArrivee, agenceId, chauffeurId, chauffeurNom, sanctionImputeeLe, sanctionPayeeLe, null, 0);
    }

    @com.fasterxml.jackson.annotation.JsonProperty
    public String villeDepartLibelle() { return villeDepart == null ? null : villeDepart.getLibelle(); }

    @com.fasterxml.jackson.annotation.JsonProperty
    public String villeArriveeLibelle() { return villeArrivee == null ? null : villeArrivee.getLibelle(); }

    // Backward-compatible constructor for historical trips and existing clients.
    public TrajetDto(Long id, Long vehiculeId, String vehiculeNom, String agenceNom,
            Long organisateurId, String organisateurNom, LocalDate date, LocalTime heureDebut,
            LocalTime heureFin, TypeTrajet typeTrajet, StatutTrajet statut, Integer nbPassagersActuels,
            BigDecimal prixParPassager, LocalDateTime dateConversionPublic,
            com.transport.gestiontransport.entity.enums.DestinationIvoirienne villeDepart,
            com.transport.gestiontransport.entity.enums.DestinationIvoirienne villeArrivee, Long agenceId) {
        this(id, vehiculeId, vehiculeNom, agenceNom, organisateurId, organisateurNom, date, heureDebut,
                heureFin, typeTrajet, statut, nbPassagersActuels, prixParPassager, dateConversionPublic,
                villeDepart, villeArrivee, agenceId, organisateurId, organisateurNom, null, null);
    }
    public TrajetDto(Long id, Long vehiculeId, String vehiculeNom, String agenceNom,
            Long organisateurId, String organisateurNom, LocalDate date, LocalTime heureDebut,
            LocalTime heureFin, TypeTrajet typeTrajet, StatutTrajet statut, Integer nbPassagersActuels,
            BigDecimal prixParPassager, LocalDateTime dateConversionPublic) {
        this(id, vehiculeId, vehiculeNom, agenceNom, organisateurId, organisateurNom, date, heureDebut,
                heureFin, typeTrajet, statut, nbPassagersActuels, prixParPassager, dateConversionPublic, null, null, null);
    }

    @com.fasterxml.jackson.annotation.JsonProperty
    public Long chauffeurId() { return chauffeurId; }

    @com.fasterxml.jackson.annotation.JsonProperty
    public String chauffeurNom() { return chauffeurNom; }

    @com.fasterxml.jackson.annotation.JsonProperty
    public int placesRestantes() {
        if (statut == StatutTrajet.ANNULE || statut == StatutTrajet.COMPLET) return 0;
        int confirmes = nbPassagersActuels == null ? 0 : nbPassagersActuels;
        return Math.max(0, placesMaximum() - confirmes - placesBloquees);
    }

    @com.fasterxml.jackson.annotation.JsonProperty
    public int placesMaximum() { return com.transport.gestiontransport.entity.Trajet.MAX_CLIENTS; }
}
