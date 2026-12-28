package com.transport.gestiontransport.entity;

import jakarta.persistence.*;
import lombok.Getter;
import lombok.NoArgsConstructor;

@Entity
@Table(name = "chauffeurs_agence")
@Getter
@NoArgsConstructor
public class ChauffeurAgence {
    @Id
    @Column(length = 64)
    private String code;
    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "agence_id", nullable = false)
    private Agence agence;
    @Column(nullable = false, length = 120)
    private String nom;
    private boolean actif = true;

    public ChauffeurAgence(String code, Agence agence, String nom) {
        this.code = code;
        this.agence = agence;
        this.nom = nom;
    }
}
