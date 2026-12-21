package com.transport.gestiontransport.entity;

import java.math.BigDecimal;

import com.transport.gestiontransport.entity.enums.TypeVoyageur;
import jakarta.persistence.*;
import lombok.*;

import java.util.HashSet;
import java.util.Set;

@Entity
@org.hibernate.annotations.DynamicUpdate
@Table(name = "voyageurs")
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class Voyageur extends Compte {

    @Column(nullable = false, unique = true)
    private String matricule;

    @Column(nullable = false)
    private String nom;

    @Column(nullable = false)
    private String prenom;

    private String email;

    @Column
    private String passwordHash; // Added passwordHash field

    @Convert(converter = com.transport.gestiontransport.entity.converter.TypeVoyageurConverter.class)
    @Column(name = "type_voyageur", nullable = false)
    private TypeVoyageur typeVoyageur;

    @Builder.Default
    @Column(nullable = false, columnDefinition = "boolean default false")
    private Boolean peutProposerTrajet = false;

    @Column(nullable = false, precision = 19, scale = 2)
    private BigDecimal solde;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "agence_id")
    private Agence agence;

    @OneToMany(mappedBy = "chauffeur", cascade = CascadeType.ALL, fetch = FetchType.LAZY)
    @Builder.Default
    private Set<Trajet> trajetsOrganises = new HashSet<>();

    @OneToMany(mappedBy = "voyageur", cascade = CascadeType.ALL, fetch = FetchType.LAZY)
    @Builder.Default
    private Set<Reservation> reservations = new HashSet<>();

    @OneToMany(mappedBy = "voyageur", cascade = CascadeType.ALL, fetch = FetchType.LAZY)
    @Builder.Default
    private Set<Restriction> restrictions = new HashSet<>();

    @Column(nullable = false, columnDefinition = "boolean default false")
    private boolean vip;

    @ManyToMany
    @JoinTable(name = "voyageur_zones_vip",
            joinColumns = @JoinColumn(name = "voyageur_id"),
            inverseJoinColumns = @JoinColumn(name = "agence_id"))
    @Builder.Default
    private Set<Agence> zonesVip = new HashSet<>();

    public boolean peutAccederZoneVip(Vehicule vehicule) {
        if (!vip) return true;
        if (vehicule == null || vehicule.getAgence() == null) return false;
        Long zone = vehicule.getAgence().getId();
        return zone != null && zonesVip.stream().anyMatch(a -> zone.equals(a.getId()));
    }

    public void verifierZoneVip(Vehicule vehicule) {
        if (!peutAccederZoneVip(vehicule)) {
            throw new org.springframework.security.access.AccessDeniedException(
                    "Cette zone ne figure pas dans vos autorisations VIP.");
        }
    }
}
