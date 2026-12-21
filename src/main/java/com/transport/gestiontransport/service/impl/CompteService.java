package com.transport.gestiontransport.service.impl;

import com.transport.gestiontransport.dto.response.CompteResponse;
import com.transport.gestiontransport.entity.*;
import com.transport.gestiontransport.entity.enums.StatutCompte;
import com.transport.gestiontransport.entity.enums.TypeAdministrateur;
import com.transport.gestiontransport.exception.ResourceNotFoundException;
import com.transport.gestiontransport.repository.AdministrateurRepository;
import com.transport.gestiontransport.repository.VoyageurRepository;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import lombok.RequiredArgsConstructor;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
@RequiredArgsConstructor
public class CompteService {
    private final jakarta.persistence.EntityManager entityManager;
    private final AdminAuthorizationService autorisation;
    private final VoyageurRepository voyageurs;
    private final AdministrateurRepository admins;

    @Transactional(readOnly = true)
    public List<CompteResponse> consulter() {
        var acteur = autorisation.currentAdmin();
        var resultats = new ArrayList<CompteResponse>();
        if (acteur.getTypeAdministrateur() == TypeAdministrateur.GLOBAL) {
            admins.findAll().forEach(a -> resultats.add(decrire(a, acteur)));
        }
        autorisation.filterVoyageurs(voyageurs.findAll()).forEach(v -> resultats.add(decrire(v)));
        resultats.sort(Comparator.comparing(CompteResponse::identifiant));
        return resultats;
    }

    // Modifie l’accès au compte voyageur indépendamment des sanctions de trajet.
    @Transactional
    public CompteResponse changerVoyageur(Long id, StatutCompte statut) {
        var acteur = autorisation.currentAdmin();
        var cible = voyageurs.findByIdForUpdate(id).orElseThrow(CompteService::introuvable);
        if (acteur.getTypeAdministrateur() != TypeAdministrateur.GLOBAL
                && (acteur.getAgence() == null || cible.getAgence() == null
                || !acteur.getAgence().getId().equals(cible.getAgence().getId()))) {
            throw new AccessDeniedException("Voyageur hors de votre agence.");
        }
        cible.changerStatut(statut);
        return decrire(cible);
    }

    // Contrôle et applique la modification du statut d’un compte administrateur.
    @Transactional
    public CompteResponse changerAdministrateur(Long id, StatutCompte statut) {
        var acteur = autorisation.currentAdmin();
        if (acteur.getTypeAdministrateur() != TypeAdministrateur.GLOBAL || acteur.getId().equals(id)) {
            throw new AccessDeniedException("Modification de ce compte interdite.");
        }
        // Verrouiller dans le même ordre pour deux changements simultanés entre administrateurs.
        var premier = admins.findByIdForUpdate(Math.min(id, acteur.getId())).orElseThrow(CompteService::introuvable);
        var second = admins.findByIdForUpdate(Math.max(id, acteur.getId())).orElseThrow(CompteService::introuvable);
        var cible = premier.getId().equals(id) ? premier : second;
        entityManager.refresh(acteur);
        if (!acteur.actif()) throw new AccessDeniedException("Compte inactif.");
        cible.changerStatut(statut);
        return decrire(cible, acteur);
    }

    private static ResourceNotFoundException introuvable() {
        return new ResourceNotFoundException("Compte introuvable.");
    }

    private CompteResponse decrire(Voyageur v) {
        return new CompteResponse(v.getId(), "voyageurs", v.getMatricule(), v.getPrenom() + " " + v.getNom(),
                nomAgence(v.getAgence()), v.getStatutCompte(), v.getStatutCompte() != StatutCompte.EN_ATTENTE_ACTIVATION);
    }

    private CompteResponse decrire(Administrateur a, Administrateur acteur) {
        return new CompteResponse(a.getId(), "administrateurs", a.getEmail(), a.getPrenom() + " " + a.getNom(),
                nomAgence(a.getAgence()), a.getStatutCompte(),
                !a.getId().equals(acteur.getId()) && a.getStatutCompte() != StatutCompte.EN_ATTENTE_ACTIVATION);
    }

    private String nomAgence(Agence agence) {
        return agence == null ? null : agence.getNom();
    }
}
