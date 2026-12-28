package com.transport.gestiontransport.dto.response;

import com.transport.gestiontransport.entity.enums.StatutReservation;
import lombok.*;

import java.time.LocalDateTime;

@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class ReservationResponse {
    public String getVilleDepartLibelle() { return villeDepart == null ? null : villeDepart.getLibelle(); }
    public String getVilleArriveeLibelle() { return villeArrivee == null ? null : villeArrivee.getLibelle(); }
    private Long id;
    private LocalDateTime absenceDeclareeLe;
    private String motifAbsence;
    private LocalDateTime limitePaiement;
    private boolean placeOrganisateur;
    private Long trajetId;
    private LocalDateTime trajetDateTime;
    private Long voyageurId;
    private String voyageurNom;
    private StatutReservation statut;
    private PaiementResponse paiement;
    private com.transport.gestiontransport.entity.enums.DestinationIvoirienne villeDepart;
    private com.transport.gestiontransport.entity.enums.DestinationIvoirienne villeArrivee;
}
