package com.transport.gestiontransport.service;

import com.transport.gestiontransport.entity.Reservation;
import org.springframework.stereotype.Service;
import org.springframework.transaction.event.TransactionalEventListener;
import org.springframework.web.context.request.async.DeferredResult;

import java.util.ArrayDeque;
import java.util.HashMap;
import java.util.HashSet;
import java.util.Map;
import java.util.Set;
import java.util.UUID;

@Service
public class AlertesReservation {
    public record Alerte(UUID curseur, String statut, Long trajetId) {}
    public record Changement(Set<Long> destinataires, Alerte alerte) {
        // Capture les identifiants avant la fermeture du contexte JPA.
        public static Changement de(Reservation reservation) {
            var trajet = reservation.getTrajet();
            var ids = new HashSet<Long>();
            if (reservation.getVoyageur() != null) ids.add(reservation.getVoyageur().getId());
            if (trajet.getChauffeur() != null) ids.add(trajet.getChauffeur().getId());
            if (trajet.getOrganisateur() != null) ids.add(trajet.getOrganisateur().getId());
            ids.remove(null);
            return new Changement(Set.copyOf(ids), new Alerte(UUID.randomUUID(),
                    reservation.getStatut().name(), trajet.getId()));
        }
    }

    private final Map<Long, Set<DeferredResult<Alerte>>> attentes = new HashMap<>();
    private final ArrayDeque<Changement> recents = new ArrayDeque<>();
    private final UUID origine = UUID.randomUUID();

    // Le curseur couvre les événements entre deux requêtes du même navigateur.
    public synchronized DeferredResult<Alerte> attendre(Long compte, UUID depuis) {
        var dernier = recents.isEmpty() ? origine : recents.getLast().alerte().curseur();
        var repos = new Alerte(dernier, "REPOS", null);
        var resultat = new DeferredResult<Alerte>(20_000L, repos);
        if (depuis == null) {
            resultat.setResult(repos);
            return resultat;
        }
        boolean connu = origine.equals(depuis) && recents.size() < 128;
        for (var changement : recents) {
            if (connu && changement.destinataires().contains(compte)) {
                resultat.setResult(changement.alerte());
                return resultat;
            }
            if (depuis.equals(changement.alerte().curseur())) connu = true;
        }
        if (!connu) {
            resultat.setResult(new Alerte(dernier, "RESYNC", null));
            return resultat;
        }
        var groupe = attentes.computeIfAbsent(compte, id -> new HashSet<>());
        if (groupe.size() >= 5) {
            resultat.setErrorResult(new org.springframework.web.server.ResponseStatusException(
                    org.springframework.http.HttpStatus.TOO_MANY_REQUESTS));
            return resultat;
        }
        groupe.add(resultat);
        resultat.onCompletion(() -> retirer(compte, resultat));
        return resultat;
    }

    private synchronized void retirer(Long compte, DeferredResult<Alerte> resultat) {
        var groupe = attentes.get(compte);
        if (groupe != null && groupe.remove(resultat) && groupe.isEmpty()) attentes.remove(compte);
    }

    // Spring déclenche cet écouteur après commit, jamais après rollback.
    @TransactionalEventListener
    public synchronized void publier(Changement changement) {
        recents.addLast(changement);
        if (recents.size() > 128) recents.removeFirst();
        for (Long id : changement.destinataires()) {
            var groupe = attentes.remove(id);
            if (groupe != null) groupe.forEach(r -> r.setResult(changement.alerte()));
        }
    }
}
