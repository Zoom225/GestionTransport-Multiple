package com.transport.gestiontransport.service.impl;

import com.transport.gestiontransport.entity.*;
import com.transport.gestiontransport.entity.enums.*;
import com.transport.gestiontransport.exception.*;
import com.transport.gestiontransport.repository.*;
import com.transport.gestiontransport.service.*;
import com.transport.gestiontransport.service.AlertesReservation;
import org.springframework.context.ApplicationEventPublisher;
import jakarta.persistence.EntityManager;
import jakarta.persistence.LockModeType;
import lombok.RequiredArgsConstructor;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.Clock;
import java.time.Duration;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;

@Service
@RequiredArgsConstructor
public class ReservationServiceImpl implements ReservationService {
    private static final List<StatutReservation> ACTIVES =
            List.of(StatutReservation.EN_ATTENTE, StatutReservation.CONFIRMEE);
    private final ReservationRepository reservationRepository;
    private final PaiementRepository paiementRepository;
    private final TrajetRepository trajetRepository;
    private final VoyageurService voyageurService;
    private final EntityManager entityManager;
    private final AdminAuthorizationService adminAuthorizationService;
    private final VoyageurCourantService voyageurCourantService;
    private final VoyageurEligibilityService eligibilityService;
    private final Clock clock;
    private final ApplicationEventPublisher evenements;

    @Value("${transport.reservation.delai-paiement:PT30M}")
    private Duration delaiPaiement = Duration.ofMinutes(30);

    @Value("${transport.sanctions.annulation-tardive.active:false}") private boolean annulationTardiveActive;
    @Value("${transport.sanctions.annulation-tardive.seuil-heures:0}") private int seuilAnnulationHeures;
    @Value("${transport.sanctions.absence.active:false}") private boolean absenceActive;
    @Value("${transport.sanctions.chauffeur.active:false}") private boolean annulationChauffeurActive;
    @Value("${transport.sanctions.chauffeur.seuil-nombre:0}") private int seuilAnnulationsChauffeur;
    @Value("${transport.sanctions.chauffeur.fenetre-jours:0}") private int fenetreChauffeurJours;

    @jakarta.annotation.PostConstruct
    void verifierDelaiPaiement() {
        if ((annulationTardiveActive && seuilAnnulationHeures < 1)
                || (annulationChauffeurActive && (seuilAnnulationsChauffeur < 1 || fenetreChauffeurJours < 1))) {
            throw new IllegalStateException("Les seuils des sanctions activées doivent être explicitement configurés et positifs.");
        }
        if (delaiPaiement.isZero() || delaiPaiement.isNegative()) {
            throw new IllegalStateException("Le délai de paiement doit être strictement positif.");
        }
    }

    // Contrôle la participation et prépare la réservation avec son paiement en attente.
    @Override
    @Transactional
    public Reservation create(Long trajetId, Long voyageurId, Long requesterId) {
        Trajet trajet = verrouillerTrajet(trajetId);
        Voyageur voyageur = voyageurService.getById(voyageurId);
        if (!trajet.avecChauffeur()) throw new BusinessException("Le chauffeur du trajet est obligatoire.");
        if (trajet.getTypeTrajet() == TypeTrajet.PRIVE
                && !peutInviter(trajet, requesterId)) {
            throw new org.springframework.security.access.AccessDeniedException("Seul l’organisateur ou le chauffeur affecté peut inviter.");
        }
        if (trajet.getTypeTrajet() == TypeTrajet.PUBLIC && !voyageurId.equals(requesterId)) {
            throw new BusinessException("Un voyageur ne peut réserver un trajet public que pour lui-même.");
        }
        eligibilityService.verifier(voyageurId, !voyageurId.equals(requesterId));
        ReglesParticipation.verifierConditionsTrajet(trajet, voyageur, maintenantAbidjan());
        verifierPlaceOrganisateur(trajet, voyageurId);
        expirerDemandesPubliquesEchues(trajet, voyageurId);
        if (reservationRepository.existsByTrajetIdAndVoyageurIdAndStatutIn(trajetId, voyageurId, ACTIVES)) {
            throw new BusinessException("Ce voyageur est déjà inscrit à ce trajet.");
        }
        // Une invitation privée consomme une des trois places restantes jusqu’à son expiration.
        if (trajet.getChauffeurAgence() != null && trajet.getTypeTrajet() == TypeTrajet.PRIVE
                && reservationRepository.countByTrajetIdAndStatutIn(trajetId, ACTIVES) >= Trajet.MAX_CLIENTS) {
            throw new BusinessException("Les quatre places sont déjà demandées.");
        }
        Reservation reservation = reservationRepository.save(Reservation.builder()
                .trajet(trajet).voyageur(voyageur).statut(StatutReservation.EN_ATTENTE).build());
        Paiement paiement = paiementRepository.save(Paiement.builder().reservation(reservation)
                .montant(TrajetService.PRIX_CLIENT_XOF).statut(StatutPaiement.EN_ATTENTE).build());
        reservation.setPaiement(paiement);
        evenements.publishEvent(AlertesReservation.Changement.de(reservation));
        return reservation;
    }

    // Traite les invitations de voyageurs identifiés par leur matricule.
    @Override
    @Transactional
    public List<Reservation> createForInvites(Long trajetId, Long requesterId, List<String> matricules) {
        if (matricules == null || matricules.isEmpty()) return List.of();
        Trajet trajet = verrouillerTrajet(trajetId);
        if (trajet.getTypeTrajet() != TypeTrajet.PRIVE || !peutInviter(trajet, requesterId)) {
            throw new org.springframework.security.access.AccessDeniedException("Seul l’organisateur ou le chauffeur affecté peut inviter sur un trajet privé.");
        }
        List<Long> invites = matricules.stream().filter(java.util.Objects::nonNull)
                .map(String::trim).filter(value -> !value.isEmpty()).distinct()
                .map(voyageurService::getByMatricule).map(Voyageur::getId).distinct().sorted().toList();
        List<Reservation> result = new ArrayList<>();
        for (Long inviteId : invites) {
            result.add(create(trajetId, inviteId, requesterId));
        }
        return result;
    }

    // Le droit de gestion du voyageur organisateur se limite à ses propres trajets privés.
    private boolean gereInvitations(Trajet trajet, Long id) {
        return trajet.conduitPar(id)
                || (trajet.getTypeTrajet() == TypeTrajet.PRIVE && trajet.organisateurPayant(id));
    }

    private boolean peutInviter(Trajet trajet, Long auteurId) {
        Voyageur auteur = trajet.getOrganisateur();
        if (auteur == null || !auteur.getId().equals(auteurId)) auteur = trajet.getChauffeur();
        return auteur != null && auteur.getId().equals(auteurId)
                && auteur.peutAccederZoneVip(trajet.getVehicule());
    }

    @Override
    public Reservation getById(Long id) {
        return reservationRepository.findById(id)
                .orElseThrow(() -> new ResourceNotFoundException("Réservation introuvable avec l'ID : " + id));
    }

    @Override
    @Transactional(readOnly = true)
    public List<Reservation> getByTrajetId(Long trajetId) {
        if (adminAuthorizationService.isAdmin()) {
            adminAuthorizationService.checkTrajetAccess(trajetId);
            return reservationRepository.findByTrajetId(trajetId);
        }
        Voyageur voyageur = voyageurCourantService.currentVoyageur();
        Trajet trajet = trajetRepository.findById(trajetId)
                .orElseThrow(() -> new ResourceNotFoundException("Trajet introuvable."));
        voyageur.verifierZoneVip(trajet.getVehicule());
        return reservationRepository.findByTrajetId(trajetId).stream()
                .filter(r -> gereInvitations(trajet, voyageur.getId())
                        || r.getVoyageur().getId().equals(voyageur.getId())).toList();
    }

    @Override
    public List<Reservation> getByVoyageurId(Long voyageurId) { return reservationRepository.findByVoyageurId(voyageurId); }

    @Override
    public void checkReservationOwner(Long reservationId, Long voyageurId) {
        if (!getById(reservationId).getVoyageur().getId().equals(voyageurId)) {
            throw new BusinessException("Accès refusé : cette réservation appartient à un autre voyageur.");
        }
    }

    /**
     * Règle métier : Préparation et vérification d'éligibilité avant paiement d'une place.
     * Le voyageur ne paie pas le trajet entier en un bloc, mais sa place individuelle (2 500 FCFA).
     * Une demande EN_ATTENTE ne garantit pas la place tant que le paiement n'est pas validé.
     * Seul le titulaire de la réservation peut procéder au règlement dans le délai imparti.
     */
    // Vérifie que la réservation peut encore être réglée par ce voyageur.
    @Override
    @Transactional
    public Reservation preparePaiement(Long reservationId, Long voyageurId) {
        Reservation reservation = getById(reservationId);
        Trajet trajet = verrouillerTrajet(reservation.getTrajet().getId());
        entityManager.refresh(reservation);
        if (!reservation.getVoyageur().getId().equals(voyageurId)) {
            throw new BusinessException("Seul le voyageur associé à cette réservation peut payer.");
        }
        if (reservation.getStatut() != StatutReservation.EN_ATTENTE) {
            throw new BusinessException("Seules les réservations en attente peuvent être payées.");
        }
        Paiement paiement = reservation.getPaiement();
        if (paiement == null || paiement.getStatut() != StatutPaiement.EN_ATTENTE) {
            throw new BusinessException("Ce paiement ne peut pas être validé une seconde fois.");
        }
        eligibilityService.verifier(voyageurId, false);
        ReglesParticipation.verifierConditionsTrajet(trajet, reservation.getVoyageur(), maintenantAbidjan());
        verifierPlaceOrganisateur(trajet, voyageurId);
        if (estExpiree(reservation)) throw new BusinessException("Le délai de paiement de cette réservation est expiré.");
        if (paiement.getMontant().compareTo(TrajetService.PRIX_CLIENT_XOF) != 0) {
            throw new BusinessException("Ce montant historique nécessite une régularisation ; il ne sera pas modifié automatiquement.");
        }
        return reservation;
    }

    /**
     * Règle métier : Confirmation de réservation et attribution définitive de la place.
     * Principe « Premier payé, premier servi » :
     * 1. La place n'est confirmée qu'après validation effective du paiement (statut PAYE).
     * 2. L'incrémentation du compteur passagers (nbPassagersActuels) attribue formellement la place.
     * 3. Si les 4 places clients sont confirmées, le trajet passe automatiquement au statut COMPLET.
     * 4. Toute tentative ultérieure de confirmation sur ce trajet sera rejetée.
     */
    // Confirme la place et met à jour le nombre de passagers du trajet.
    @Override
    @Transactional
    public void confirm(Long reservationId) {
        Reservation reservation = getById(reservationId);
        Trajet trajet = verrouillerTrajet(reservation.getTrajet().getId());
        if (reservation.getStatut() != StatutReservation.EN_ATTENTE
                || reservation.getPaiement() == null || reservation.getPaiement().getStatut() != StatutPaiement.PAYE) {
            throw new BusinessException("Une réservation n'est confirmée qu'après paiement validé.");
        }
        if (estExpiree(reservation)) throw new BusinessException("Le délai de paiement est expiré.");
        eligibilityService.verifier(reservation.getVoyageur().getId(), false);
        ReglesParticipation.verifierConditionsTrajet(trajet, reservation.getVoyageur(), maintenantAbidjan());
        verifierPlaceOrganisateur(trajet, reservation.getVoyageur().getId());
        reservation.setStatut(StatutReservation.CONFIRMEE);
        modifierCompteur(trajet, 1);
        reservationRepository.save(reservation);
        evenements.publishEvent(AlertesReservation.Changement.de(reservation));
    }

    // La dernière place reste disponible pour l’organisateur tant qu’il n’a pas payé.
    private void verifierPlaceOrganisateur(Trajet trajet, Long client) {
        Voyageur organisateur = trajet.getOrganisateur();
        if (trajet.getChauffeurAgence() != null && organisateur != null && !trajet.organisateurPayant(client)
                && trajet.getNbPassagersActuels() >= Trajet.MAX_CLIENTS - 1
                && !reservationRepository.existsByTrajetIdAndVoyageurIdAndStatutIn(
                        trajet.getId(), organisateur.getId(), List.of(StatutReservation.CONFIRMEE))) {
            throw new BusinessException("La dernière place est réservée à l’organisateur.");
        }
    }

    private void verifierAnnulationIndividuelle(Reservation reservation, Trajet trajet) {
        if (trajet.organisateurPayant(reservation.getVoyageur().getId())) {
            throw new BusinessException("Pour retirer votre place d’organisateur, annulez le trajet entier.");
        }
    }

    // Applique l’annulation de la réservation et ses effets sur la place.
    @Override
    @Transactional
    public void cancel(Long reservationId) {
        Reservation reservation = getById(reservationId);
        Trajet trajet = verrouillerTrajet(reservation.getTrajet().getId());
        entityManager.refresh(reservation);
        verifierAnnulationIndividuelle(reservation, trajet);
        annulerReservation(reservation, trajet, LocalDateTime.now(clock));
    }

    private void annulerReservation(Reservation reservation, Trajet trajet, LocalDateTime maintenant) {
        if (!ACTIVES.contains(reservation.getStatut())) {
            throw new BusinessException("La réservation est déjà annulée ou expirée.");
        }
        if (!trajet.getDateDebut().isAfter(maintenant)) {
            throw new BusinessException("L'annulation n'est plus autorisée dès le départ.");
        }
        solderAnnulation(reservation, trajet);
    }

    private void solderAnnulation(Reservation reservation, Trajet trajet) {
        boolean confirmee = reservation.getStatut() == StatutReservation.CONFIRMEE;
        reservation.setStatut(StatutReservation.ANNULEE);
        annulerPaiement(reservation);
        if (confirmee) modifierCompteur(trajet, -1);
        reservationRepository.save(reservation);
        evenements.publishEvent(AlertesReservation.Changement.de(reservation));
    }

    // Vérifie les droits du demandeur avant de traiter son annulation.
    @Override
    @Transactional
    public void cancelForUser(Long reservationId, Long voyageurId) {
        Reservation reservation = getById(reservationId);
        Trajet trajet = verrouillerTrajet(reservation.getTrajet().getId());
        entityManager.refresh(reservation);
        if (!reservation.getVoyageur().getId().equals(voyageurId)
                && !gereInvitations(trajet, voyageurId)) {
            throw new org.springframework.security.access.AccessDeniedException("Vous ne pouvez pas annuler cette réservation.");
        }
        LocalDateTime maintenant = LocalDateTime.now(clock);
        verifierAnnulationIndividuelle(reservation, trajet);
        boolean tardive = annulationTardiveActive
                && reservation.getVoyageur().getId().equals(voyageurId)
                && reservation.getStatut() == StatutReservation.CONFIRMEE
                && !trajet.getDateDebut().isAfter(maintenant.plusHours(seuilAnnulationHeures));
        annulerReservation(reservation, trajet, maintenant);
        if (tardive) voyageurService.addRestrictionPourEvenement(voyageurId,
                "annulation-client:" + reservationId, "Annulation tardive d'une réservation confirmée");
    }

    /**
     * Règle métier : Annulation intégrale du trajet.
     * - Autorisation : Seul l'organisateur responsable ou le chauffeur affecté peut annuler le trajet entier.
     * - Horaire : L'annulation est strictement interdite dès l'horaire de départ, même si le trajet est vide.
     * - Réservations : Toutes les réservations actives passent à ANNULEE et les paiements confirmés sont marqués REMBOURSE.
     * - Dettes / sanctions : Aucune dette préexistante n'est supprimée ou modifiée.
     * - Traçabilité : La date et l'identifiant de l'auteur de l'annulation sont enregistrés dans l'entité.
     */
    @Override
    @Transactional
    public void cancelTrajet(Long trajetId, Long chauffeurId) {
        Trajet trajet = verrouillerTrajet(trajetId);
        boolean chauffeurAffecte = trajet.getChauffeur() != null && trajet.getChauffeur().getId().equals(chauffeurId);
        if (!trajet.estResponsable(chauffeurId) && !chauffeurAffecte) {
            throw new BusinessException("Vous n'êtes pas autorisé à annuler ce trajet.");
        }
        if (trajet.getStatut() == StatutTrajet.ANNULE) throw new BusinessException("Ce trajet est déjà annulé.");
        LocalDateTime maintenant = LocalDateTime.now(clock);
        if (!trajet.getDateDebut().isAfter(maintenant)) {
            throw new BusinessException("L'annulation n'est plus autorisée dès le départ du trajet.");
        }
        for (Reservation reservation : reservationRepository.findByTrajetId(trajetId)) {
            if (ACTIVES.contains(reservation.getStatut())) {
                entityManager.refresh(reservation);
                annulerReservation(reservation, trajet, maintenant);
            }
        }
        trajet.setStatut(StatutTrajet.ANNULE);
        trajet.setDateAnnulation(maintenant);
        trajet.setAnnuleParVoyageurId(chauffeurId);
        trajetRepository.save(trajet);
        if (annulationChauffeurActive && chauffeurAffecte && trajetRepository.countByChauffeurIdAndStatutAndDateAnnulationAfter(
                chauffeurId, StatutTrajet.ANNULE, maintenant.minusDays(fenetreChauffeurJours)) >= seuilAnnulationsChauffeur) {
            voyageurService.addRestrictionPourEvenement(chauffeurId, "annulation-chauffeur:" + trajetId,
                    "Seuil validé d'annulations de trajets par le chauffeur atteint");
        }
    }

    // Enregistre l’absence et le motif déclarés par l’administration.
    @Override
    @Transactional
    public Reservation declarerAbsence(Long reservationId, String motif) {
        if (!adminAuthorizationService.isAdmin()) {
            throw new org.springframework.security.access.AccessDeniedException("Déclaration réservée aux administrateurs autorisés.");
        }
        if (motif == null || motif.isBlank() || motif.trim().length() > 500) {
            throw new BusinessException("Le motif de l'absence est obligatoire (500 caractères maximum).");
        }
        Reservation reservation = getById(reservationId);
        adminAuthorizationService.checkTrajetAccess(reservation.getTrajet().getId());
        Trajet trajet = verrouillerTrajet(reservation.getTrajet().getId());
        entityManager.refresh(reservation);
        if (trajet.getStatut() == StatutTrajet.ANNULE || trajet.getDateDebut().isAfter(maintenantAbidjan())) {
            throw new BusinessException("Une absence exige un départ passé et une réservation confirmée et payée sur un trajet non annulé.");
        }
        if (reservation.getStatut() != StatutReservation.CONFIRMEE || reservation.getPaiement() == null
                || reservation.getPaiement().getStatut() != StatutPaiement.PAYE) {
            throw new BusinessException("Une absence exige un départ passé et une réservation confirmée et payée sur un trajet non annulé.");
        }
        if (reservation.getAbsenceDeclareeLe() != null) return reservation;
        reservation.setAbsenceDeclareeLe(maintenantAbidjan());
        reservation.setMotifAbsence(motif.trim());
        reservation.setAbsenceDeclareePar(adminAuthorizationService.currentAdmin());
        reservationRepository.save(reservation);
        if (absenceActive) voyageurService.addRestrictionPourEvenement(reservation.getVoyageur().getId(),
                "absence:" + reservationId, "Absence injustifiée déclarée par un administrateur autorisé");
        return reservation;
    }

    // Repère les demandes restées impayées au-delà du délai prévu.
    @Override
    @Transactional
    public void expirePendingReservations() {
        for (Reservation reservation : reservationRepository.findByStatutOrderByTrajetIdAscIdAsc(StatutReservation.EN_ATTENTE)) {
            if (!TrajetService.estQualifiePourCovoiturage(reservation.getTrajet())) continue;
            Trajet trajet = reservation.getTrajet();
            boolean responsable = trajet.organisateurPayant(reservation.getVoyageur().getId());
            if (!estExpiree(reservation) && !(responsable && !trajet.getDateDebut().isAfter(maintenantAbidjan()))) continue;
            trajet = verrouillerTrajet(trajet.getId());
            entityManager.refresh(reservation);
            if (reservation.getStatut() == StatutReservation.EN_ATTENTE
                    && (estExpiree(reservation) || responsable && !trajet.getDateDebut().isAfter(maintenantAbidjan()))) {
                if (responsable) annulerTrajetImpaye(trajet, reservation.getId());
                expirerReservation(reservation);
            }
        }
    }

    // Permet de renouveler sa demande publique échue, même entre deux passages du scheduler.
    private void expirerDemandesPubliquesEchues(Trajet trajet, Long voyageurId) {
        if (trajet.getTypeTrajet() != TypeTrajet.PUBLIC || trajet.organisateurPayant(voyageurId)) return;
        for (Reservation demande : reservationRepository.findByTrajetIdAndVoyageurIdAndStatutIn(
                trajet.getId(), voyageurId, List.of(StatutReservation.EN_ATTENTE))) {
            entityManager.refresh(demande);
            if (demande.getStatut() == StatutReservation.EN_ATTENTE && estExpiree(demande)
                    && (demande.getPaiement() == null || demande.getPaiement().getStatut() == StatutPaiement.EN_ATTENTE)) {
                expirerReservation(demande);
                // Libère l'index unique des réservations actives avant la nouvelle insertion.
                reservationRepository.flush();
            }
        }
    }

    private void expirerReservation(Reservation reservation) {
        reservation.setStatut(StatutReservation.EXPIREE);
        annulerPaiement(reservation);
        reservationRepository.save(reservation);
        evenements.publishEvent(AlertesReservation.Changement.de(reservation));
    }

    // Un départ sans organisateur payé est annulé, les paiements des autres passagers sont remboursés.
    private void annulerTrajetImpaye(Trajet trajet, Long demande) {
        for (Reservation autre : reservationRepository.findByTrajetId(trajet.getId())) {
            if (demande.equals(autre.getId())) continue;
            entityManager.refresh(autre);
            if (ACTIVES.contains(autre.getStatut())) solderAnnulation(autre, trajet);
        }
        trajet.setStatut(StatutTrajet.ANNULE);
        trajet.setDateAnnulation(maintenantAbidjan());
        trajetRepository.save(trajet);
    }

    private Trajet verrouillerTrajet(Long id) {
        Trajet trajet = trajetRepository.findById(id)
                .orElseThrow(() -> new ResourceNotFoundException("Trajet introuvable avec l'ID : " + id));
        if (entityManager.getLockMode(trajet) != LockModeType.PESSIMISTIC_WRITE) {
            entityManager.lock(trajet, LockModeType.PESSIMISTIC_WRITE);
            entityManager.refresh(trajet);
        }
        return trajet;
    }

    private static LocalDateTime maintenantAbidjan() {
        return LocalDateTime.now(com.transport.gestiontransport.config.TransportLocalisation.ZONE);
    }

    private boolean estExpiree(Reservation reservation) {
        return reservation.getCreatedAt() != null
                && !reservation.getCreatedAt().plus(delaiPaiement).isAfter(maintenantAbidjan());
    }

    private void modifierCompteur(Trajet trajet, int delta) {
        int nouveau = trajet.getNbPassagersActuels() + delta;
        if (nouveau < 0 || nouveau > Trajet.MAX_CLIENTS) throw new BusinessException("Capacité clients incohérente.");
        trajet.setNbPassagersActuels(nouveau);
        trajet.setStatut(nouveau == Trajet.MAX_CLIENTS ? StatutTrajet.COMPLET : StatutTrajet.PLANIFIE);
        trajetRepository.save(trajet);
    }

    private void annulerPaiement(Reservation reservation) {
        Paiement paiement = reservation.getPaiement();
        if (paiement == null) return;
        if (paiement.getStatut() == StatutPaiement.PAYE) paiement.setStatut(StatutPaiement.REMBOURSE);
        else if (paiement.getStatut() == StatutPaiement.EN_ATTENTE) paiement.setStatut(StatutPaiement.ANNULE);
        paiementRepository.save(paiement);
    }
}
