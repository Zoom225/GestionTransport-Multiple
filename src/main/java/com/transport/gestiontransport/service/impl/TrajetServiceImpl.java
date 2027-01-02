package com.transport.gestiontransport.service.impl;

import com.transport.gestiontransport.dto.request.TrajetRequest;
import com.transport.gestiontransport.entity.*;
import com.transport.gestiontransport.entity.enums.*;
import com.transport.gestiontransport.exception.BusinessException;
import com.transport.gestiontransport.exception.ResourceNotFoundException;
import com.transport.gestiontransport.mapper.TrajetMapper;
import com.transport.gestiontransport.dto.request.CreateTrajetRequest;
import com.transport.gestiontransport.dto.response.TrajetDto;
import com.transport.gestiontransport.repository.*;
import com.transport.gestiontransport.service.CatalogueLieuxService;
import com.transport.gestiontransport.service.PlanningVehicule;
import com.transport.gestiontransport.service.TrajetService;
import com.transport.gestiontransport.service.VoyageurService;
import com.transport.gestiontransport.service.VehiculeService;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDate;
import java.time.LocalDateTime;
import jakarta.persistence.EntityManager;
import jakarta.persistence.LockModeType;
import com.transport.gestiontransport.service.ReservationService;
import java.util.List;
import java.util.stream.Collectors;

@Slf4j
@Service
@RequiredArgsConstructor
public class TrajetServiceImpl implements TrajetService {
    private static final String VILLES_DISTINCTES_MESSAGE = "Choisissez deux villes différentes : la ville de départ et la destination ne peuvent pas être identiques.";

    private final TrajetRepository trajetRepository;
    private final VoyageurRepository voyageurRepository;
    private final ReservationService reservationService;
    private final EntityManager entityManager;
    private final AdminAuthorizationService adminAuthorizationService;
    private final VoyageurCourantService voyageurCourantService;
    private final ReservationRepository reservationRepository;
    private final PlanningVehicule planning;
    private final VehiculeService vehiculeService;
    private final VoyageurService voyageurService;
    private final TrajetMapper trajetMapper;
    private final RestrictionRepository restrictionRepository;
    private final VoyageurEligibilityService eligibilityService;
    private java.time.Clock clock = java.time.Clock.system(com.transport.gestiontransport.config.TransportLocalisation.ZONE);
    @org.springframework.beans.factory.annotation.Autowired
    void configurerHorloge(java.time.Clock clock) { this.clock = clock; }

    private final ChauffeurAgenceRepository chauffeurs;
    private final CatalogueLieuxService catalogue;

    // L’identité de l’organisateur provient exclusivement de sa session.
    @Override
    @Transactional
    public TrajetDto createTrajet(CreateTrajetRequest request, String username) {
        Voyageur organisateur = voyageurRepository.findByMatriculeIgnoreCase(username)
                .orElseThrow(() -> new ResourceNotFoundException("Voyageur non trouvé pour l'utilisateur: " + username));
        return creerTrajet(request, organisateur);
    }

    private ChauffeurAgence affecter(Vehicule vehicule, LocalDateTime debut, LocalDateTime fin, Long exclu) {
        // Seul un chauffeur salarié/affecté à l'agence peut conduire un nouveau trajet.
        // Le voyageur reste organisateur et passager : jamais conducteur.
        Long agenceId = vehicule.getAgence().getId();
        return chauffeurs.verrouillerEquipe(agenceId).stream()
                .filter(c -> c.isActif() && c.getAgence() != null
                        && agenceId.equals(c.getAgence().getId()))
                .filter(c -> !trajetRepository.chauffeurOccupe(c.getCode(), debut, fin, exclu))
                .findFirst().orElseThrow(() -> new BusinessException("Aucun chauffeur de cette agence n’est disponible à cet horaire."));
    }

    private void verifierOrganisateur(Voyageur organisateur, Vehicule vehicule) {
        entityManager.lock(organisateur, LockModeType.PESSIMISTIC_WRITE);
        entityManager.refresh(organisateur);
        eligibilityService.verifier(organisateur.getId(), false);
        if (!Boolean.TRUE.equals(organisateur.getPeutProposerTrajet())) {
            throw new BusinessException("Ce voyageur n'est pas autorisé à proposer un trajet.");
        }
        if (voyageurService.hasOutstandingBalance(organisateur.getId())) {
            throw new BusinessException("Vous avez un solde impayé et ne pouvez pas créer de trajet.");
        }
        if (voyageurService.hasActiveRestriction(organisateur.getId())) {
            throw new BusinessException("Vous avez une restriction active et ne pouvez pas créer de trajet.");
        }
        ReglesParticipation.verifierAgenceOrganisateur(organisateur, vehicule);
    }

    private TrajetDto creerTrajet(CreateTrajetRequest request, Voyageur organisateur) {
        if ("PRIVE".equals(request.trajetType()) && !request.consentementFinancier()) {
            throw new BusinessException("Acceptez le paiement des places restantes pour créer un trajet privé.");
        }
        if (request.chauffeurId() != null) throw new BusinessException("Le chauffeur est affecté par l’agence.");
        if (request.villeDepart() == null || request.villeArrivee() == null) {
            throw new BusinessException("La ville de départ et la destination sont obligatoires.");
        }
        verifierVillesDistinctes(request.villeDepart(), request.villeArrivee());
        if (request.geographie() == null) throw new BusinessException("Les points de rendez-vous sont obligatoires pour un nouveau trajet.");
        request.geographie().valider(request.villeDepart(), request.villeArrivee());
        catalogue.verifier(request.villeDepart(), request.geographie().depart(), null, null);
        catalogue.verifier(request.villeArrivee(), request.geographie().arrivee(), null, null);
        Vehicule vehicule = vehiculeService.getById(request.vehiculeId());
        entityManager.lock(vehicule, LockModeType.PESSIMISTIC_WRITE);
        entityManager.refresh(vehicule);
        if (Boolean.FALSE.equals(vehicule.getDisponible())) throw new BusinessException("Ce véhicule est indisponible.");
        verifierOrganisateur(organisateur, vehicule);
        LocalDateTime debut = request.trajetDate();
        if (debut == null || !debut.isAfter(LocalDateTime.now(clock))) {
            throw new BusinessException("Le départ doit être futur.");
        }
        TypeTrajet type;
        try { type = TypeTrajet.valueOf(request.trajetType()); }
        catch (IllegalArgumentException | NullPointerException ex) { throw new BusinessException("Type de trajet invalide."); }
        LocalDateTime fin = planning.verifierCreneau(vehicule, debut, null);
        ChauffeurAgence chauffeur = affecter(vehicule, debut, fin, 0L);
        Trajet trajet = Trajet.builder().chauffeurAgence(chauffeur).organisateur(organisateur).vehicule(vehicule)
                .dateDebut(debut).dateFin(fin).villeDepart(request.villeDepart()).villeArrivee(request.villeArrivee())
                .typeTrajet(type).statut(StatutTrajet.PLANIFIE).nbPassagersActuels(0)
                                .typeDeplacement(request.geographie().typeDeplacement())
                .pointDepart(request.geographie().depart().versEntite())
                .pointArrivee(request.geographie().arrivee().versEntite())
                .publicationAutomatiqueAutorisee(type == TypeTrajet.PRIVE && request.publicationAutomatiqueAutorisee())
                .consentementFinancierLe(type == TypeTrajet.PRIVE ? instantCourant() : null)
                .prixTotal(PRIX_TRAJET_XOF).prixParPassager(PRIX_CLIENT_XOF).build();
        // La réservation et le paiement en attente sont atomiques avec le trajet.
        Trajet enregistre = trajetRepository.save(trajet);
        entityManager.flush();
        reservationService.create(enregistre.getId(), organisateur.getId(), organisateur.getId());
        return trajetMapper.toTrajetDto(enregistre);
    }

    @Override
    @Transactional(readOnly = true)
    public List<TrajetDto> findAllTrajets() {
        return trajetRepository.findAll().stream()
                .map(trajetMapper::toTrajetDto)
                .collect(Collectors.toList());
    }

    @Override
    @Transactional(readOnly = true)
    public List<TrajetDto> getPublicAvailableTrajets() {
        return searchPublicTrajets(null, null, null);
    }

    // Filtre les trajets publics par origine, destination et date.
    @Override
    @Transactional(readOnly = true)
    public List<TrajetDto> searchPublicTrajets(DestinationIvoirienne depart, DestinationIvoirienne arrivee, LocalDate date) {
        verifierVillesDistinctes(depart, arrivee);
        var authentication = org.springframework.security.core.context.SecurityContextHolder.getContext().getAuthentication();
        Voyageur voyageur = authentication != null && authentication.getAuthorities().stream()
                .anyMatch(a -> "ROLE_VOYAGEUR".equals(a.getAuthority())) ? voyageurCourantService.currentVoyageur() : null;
        return trajetRepository.findByTypeTrajetAndStatut(TypeTrajet.PUBLIC, StatutTrajet.PLANIFIE).stream()
                .filter(TrajetService::estQualifiePourCovoiturage)
                .filter(t -> t.getDateDebut().isAfter(LocalDateTime.now(clock)) && t.getNbPassagersActuels() < Trajet.MAX_CLIENTS)
                .filter(t -> depart == null || t.getVilleDepart() == depart)
                .filter(t -> arrivee == null || t.getVilleArrivee() == arrivee)
                .filter(t -> date == null || t.getDateDebut().toLocalDate().equals(date))
                .filter(t -> ReglesParticipation.visibleAuCatalogue(voyageur, t.getVehicule()))
                .map(trajetMapper::toTrajetDto).toList();
    }

    private void verifierVillesDistinctes(DestinationIvoirienne depart, DestinationIvoirienne arrivee) {
        if (depart != null && depart == arrivee) throw new BusinessException(VILLES_DISTINCTES_MESSAGE);
    }

    @Override
    @Transactional(readOnly = true)
    public List<TrajetDto> findByOrganisateur(Long organisateurId) {
        java.util.Map<Long, Trajet> mesTrajets = new java.util.LinkedHashMap<>();
        trajetRepository.findOrganisesPar(organisateurId).forEach(t -> mesTrajets.put(t.getId(), t));
        trajetRepository.findByChauffeurId(organisateurId).forEach(t -> mesTrajets.putIfAbsent(t.getId(), t));
        return mesTrajets.values().stream()
                .filter(t -> {
                    Voyageur auteur = t.getOrganisateur();
                    if (auteur == null || !organisateurId.equals(auteur.getId())) auteur = t.getChauffeur();
                    return auteur != null && auteur.peutAccederZoneVip(t.getVehicule());
                })
                .map(trajetMapper::toTrajetDto)
                .collect(Collectors.toList());
    }

    @Override
    @Transactional(readOnly = true)
    public List<TrajetDto> findByAgence(Long agenceId) {
        return trajetRepository.findByVehiculeAgenceId(agenceId)
                .stream()
                .map(trajetMapper::toTrajetDto)
                .collect(Collectors.toList());
    }

    @Override
    public Trajet getTrajetEntityById(Long id) {
        return trajetRepository.findById(id)
                .orElseThrow(() -> new ResourceNotFoundException("Trajet non trouvé avec l'ID : " + id));
    }

    @Override
    @Transactional(readOnly = true)
    public TrajetDto getTrajetDtoById(Long id) {
        checkReadAccess(id);
        return trajetMapper.toTrajetDto(getTrajetEntityById(id));
    }

    @Override
    @Transactional(readOnly = true)
    public void checkReadAccess(Long trajetId) {
        Trajet trajet = getTrajetEntityById(trajetId);
        if (adminAuthorizationService.isAdmin()) {
            adminAuthorizationService.checkTrajetAccess(trajetId);
            return;
        }
        Voyageur voyageur = voyageurCourantService.currentVoyageur();
        voyageur.verifierZoneVip(trajet.getVehicule());
        if (trajet.estResponsable(voyageur.getId()) || trajet.conduitPar(voyageur.getId())) return;
        if (trajet.getTypeTrajet() == TypeTrajet.PRIVE
                && !reservationRepository.existsByTrajetIdAndVoyageurId(trajetId, voyageur.getId())) {
            throw new org.springframework.security.access.AccessDeniedException("Ce trajet privé nécessite une invitation.");
        }
        if (voyageur.getTypeVoyageur() == TypeVoyageur.AGENCE && (voyageur.getAgence() == null
                || !voyageur.getAgence().getId().equals(trajet.getVehicule().getAgence().getId()))) {
            throw new org.springframework.security.access.AccessDeniedException("Ce trajet se situe hors de votre zone autorisée.");
        }
    }

    // Revalide les contraintes du trajet avant de modifier sa planification.
    @Override
    @Transactional
    public TrajetDto updateTrajet(Long trajetId, TrajetRequest request) {
        Trajet trajet = getTrajetEntityById(trajetId);
        entityManager.lock(trajet, LockModeType.PESSIMISTIC_WRITE);
        entityManager.refresh(trajet);
        if (trajet.getChauffeur() != null) entityManager.lock(trajet.getChauffeur(), LockModeType.PESSIMISTIC_WRITE);

        // Regle metier : un trajet annule ne peut plus etre modifie.
        if (trajet.getStatut() == StatutTrajet.ANNULE) {
            throw new BusinessException("Impossible de modifier un trajet annulé.");
        }
        // Les trajets historiques peuvent ne pas avoir d’organisateur renseigné.
        Voyageur organisateur = trajet.getOrganisateur() != null ? trajet.getOrganisateur() : trajet.getChauffeur();
        if (organisateur == null || !organisateur.getId().equals(request.getOrganisateurId())) {
            throw new AccessDeniedException("Seul l’organisateur peut modifier ce trajet.");
        }

        if (trajet.getDateDebut() != null && !trajet.getDateDebut().isAfter(LocalDateTime.now(clock))) {
            throw new BusinessException("Impossible de modifier un trajet après son départ.");
        }

        if (trajet.getTypeTrajet() == TypeTrajet.PUBLIC && request.getTypeTrajet() == TypeTrajet.PRIVE
                && trajet.getDateConversionPublic() == null) {
            throw new BusinessException("Un trajet créé public ne peut pas devenir un engagement privé.");
        }
        if (trajet.getTypeTrajet() == TypeTrajet.PRIVE && request.getTypeTrajet() == TypeTrajet.PUBLIC) {
            throw new BusinessException("La conversion d’un trajet privé en trajet public doit suivre le parcours de publication.");
        }

        Vehicule vehicule = vehiculeService.getById(request.getVehiculeId());
        entityManager.lock(vehicule, LockModeType.PESSIMISTIC_WRITE);
        entityManager.refresh(vehicule);
        ReglesParticipation.verifierAgenceOrganisateur(organisateur, vehicule);
        if (trajet.getChauffeur() != null) ReglesParticipation.verifierAgenceOrganisateur(trajet.getChauffeur(), vehicule);
        LocalDateTime dateDebut = request.getDate().atTime(request.getHeureDebut());
        if (Boolean.FALSE.equals(vehicule.getDisponible())) throw new BusinessException("Ce véhicule est indisponible.");
        LocalDateTime dateFin = planning.verifierCreneau(vehicule, dateDebut, trajetId);
        if (!dateDebut.isAfter(LocalDateTime.now(clock))
                || trajet.getChauffeur() != null && trajetRepository.existsChauffeurOverlap(trajet.getChauffeur().getId(), dateDebut, dateFin, trajetId)) {
            throw new BusinessException("Horaire passé ou incompatible pour ce chauffeur.");
        }
        if (trajet.getChauffeurAgence() != null) {
            trajet.setChauffeurAgence(affecter(vehicule, dateDebut, dateFin, trajetId));
        }
        if (request.getGeographie() != null) {
            var depart = request.getVilleDepart() == null ? trajet.getVilleDepart() : request.getVilleDepart();
            var arrivee = request.getVilleArrivee() == null ? trajet.getVilleArrivee() : request.getVilleArrivee();
            request.getGeographie().valider(depart, arrivee);
            catalogue.verifier(depart, request.getGeographie().depart(), trajet.getVilleDepart(), trajet.getPointDepart());
            catalogue.verifier(arrivee, request.getGeographie().arrivee(), trajet.getVilleArrivee(), trajet.getPointArrivee());
            trajet.setVilleDepart(depart);
            trajet.setVilleArrivee(arrivee);
            trajet.setTypeDeplacement(request.getGeographie().typeDeplacement());
            trajet.setPointDepart(request.getGeographie().depart().versEntite());
            trajet.setPointArrivee(request.getGeographie().arrivee().versEntite());
        } else if (request.getVilleDepart() != null || request.getVilleArrivee() != null) {
            throw new BusinessException("Une modification des destinations exige les deux points de rendez-vous.");
        }
        trajet.setVehicule(vehicule);
        trajet.setDateDebut(dateDebut);
        trajet.setDateFin(dateFin);
        if (trajet.getTypeTrajet() != request.getTypeTrajet()) {
            trajet.setPublicationAutomatiqueAutorisee(false);
        }
        trajet.setTypeTrajet(request.getTypeTrajet());

        return trajetMapper.toTrajetDto(trajetRepository.save(trajet));
    }

    // Le verrou sérialise la suppression et les réservations concurrentes sur ce trajet.
    @Override
    @Transactional
    public void deleteTrajet(Long trajetId) {
        if (!adminAuthorizationService.isAdmin()) {
            throw new AccessDeniedException("Accès administrateur requis.");
        }
        Trajet trajet = trajetRepository.findByIdForUpdate(trajetId)
                .orElseThrow(() -> new ResourceNotFoundException("Trajet introuvable."));
        adminAuthorizationService.checkVehiculeAccess(trajet.getVehicule());
        LocalDateTime maintenant = LocalDateTime.ofInstant(clock.instant(),
                com.transport.gestiontransport.config.TransportLocalisation.ZONE);
        if (trajet.getStatut() != StatutTrajet.PLANIFIE || !trajet.getDateDebut().isAfter(maintenant)
                || trajet.getDateAnnulation() != null) {
            throw new BusinessException("Seul un trajet planifié avant son départ peut être supprimé.");
        }
        // Les paiements dépendent des réservations, y compris celles déjà annulées.
        if (!Integer.valueOf(0).equals(trajet.getNbPassagersActuels())
                || trajet.getSanctionIncompletImputeeLe() != null || trajet.getSanctionIncompletPayeeLe() != null
                || reservationRepository.existsByTrajetId(trajetId)
                || restrictionRepository.existsByTrajetOrigineId(trajetId)) {
            throw new BusinessException("Suppression impossible. Ce trajet possède un historique à conserver.");
        }
        trajetRepository.delete(trajet);
    }

    // Contrôle la demande d’annulation et applique ses conséquences au trajet.
    @Override
    @Transactional
    public void cancelTrajet(Long trajetId, Long requesterId) {
        reservationService.cancelTrajet(trajetId, requesterId);
    }

    // Recherche les trajets privés arrivés à échéance pour traiter leur conversion.
    @Override
    @Transactional
    public void checkAndConvertExpiredPrivateTrajets() {
        LocalDateTime maintenant = LocalDateTime.ofInstant(clock.instant(), com.transport.gestiontransport.config.TransportLocalisation.ZONE);
        List<Trajet> trajets24h = trajetRepository.findByDateDebutBetweenAndStatut(maintenant, maintenant.plusHours(24), StatutTrajet.PLANIFIE);

        // La publication à H-24 et le règlement après départ sont indépendants.
        trajets24h.stream()
                .filter(t -> t.getTypeTrajet() == TypeTrajet.PRIVE && t.isPublicationAutomatiqueAutorisee())
                .filter(t -> t.getDateDebut().isAfter(maintenant) && t.getNbPassagersActuels() < Trajet.MAX_CLIENTS)
                .forEach(t -> convertToPublic(t.getId()));

        trajetRepository.departsIncomplets(maintenant).forEach(this::traiterComplementPrive);
        trajetRepository.complementsEchus(maintenant.minus(ComplementPrive.DELAI))
                .forEach(this::traiterComplementPrive);
    }

    private Trajet verrouillerComplement(Long id) {
        Trajet trajet = getTrajetEntityById(id);
        entityManager.lock(trajet, LockModeType.PESSIMISTIC_WRITE);
        entityManager.refresh(trajet);
        return trajet;
    }

    private Voyageur verrouillerOrganisateur(Long id) {
        Voyageur organisateur = voyageurRepository.findByIdForUpdate(id)
                .orElseThrow(() -> new ResourceNotFoundException("Organisateur introuvable."));
        entityManager.refresh(organisateur);
        return organisateur;
    }

    private java.time.Instant instantCourant() {
        return clock.instant().truncatedTo(java.time.temporal.ChronoUnit.MICROS);
    }

    @Override
    @Transactional
    public void traiterComplementPrive(Long trajetId) {
        Trajet trajet = verrouillerComplement(trajetId);
        if (trajet.getSanctionIncompletPayeeLe() != null) return;
        if (trajet.getSanctionIncompletImputeeLe() != null) {
            var ligne = restrictionRepository.findByTrajetOrigineId(trajetId).orElse(null);
            if (ComplementPrive.echeance(ligne) != null && ligne.getDebutSuspension() == null) {
                verrouillerOrganisateur(trajet.getOrganisateur().getId());
                ComplementPrive.verifierRetard(ligne, instantCourant());
            }
            return;
        }
        LocalDateTime emission = LocalDateTime.ofInstant(instantCourant(),
                com.transport.gestiontransport.config.TransportLocalisation.ZONE);
        if (!ComplementPrive.concerne(trajet, emission)) return;
        // Un organisateur qui n’a jamais payé sa place relève de l’expiration de réservation.
        if (!reservationRepository.existsByTrajetIdAndVoyageurIdAndStatutIn(
                trajetId, trajet.getOrganisateur().getId(), List.of(StatutReservation.CONFIRMEE))) return;
        restrictionRepository.save(ComplementPrive.emettre(trajet, emission));
        trajetRepository.save(trajet);
    }

    // Le solde bloquant ne contient que les impayés échus et les sanctions historiques.
    @Override
    @Transactional
    public void payerSanction(Long trajetId, Long voyageurId) {
        Trajet trajet = verrouillerComplement(trajetId);
        if (trajet.getOrganisateur() == null || !trajet.getOrganisateur().getId().equals(voyageurId)) {
            throw new AccessDeniedException("Seul l’organisateur peut régler ce montant.");
        }
        if (trajet.getSanctionIncompletImputeeLe() == null) throw new BusinessException("Aucun montant à régler.");
        if (trajet.getSanctionIncompletPayeeLe() != null) return;
        Voyageur organisateur = verrouillerOrganisateur(voyageurId);
        var ligne = restrictionRepository.findByTrajetOrigineId(trajetId).orElse(null);
        var instant = instantCourant();
        ComplementPrive.verifierRetard(ligne, instant);
        if (ComplementPrive.echeance(ligne) == null || ligne.getDebutSuspension() != null) {
            var montant = ligne == null || ligne.getMontantSanction() == null ? PRIX_TRAJET_XOF : ligne.getMontantSanction();
            if (organisateur.getSolde().compareTo(montant) < 0) {
                throw new BusinessException("Solde incohérent, régularisation nécessaire.");
            }
            organisateur.setSolde(organisateur.getSolde().subtract(montant));
            voyageurRepository.save(organisateur);
        }
        trajet.setSanctionIncompletPayeeLe(LocalDateTime.ofInstant(instant,
                com.transport.gestiontransport.config.TransportLocalisation.ZONE));
        trajetRepository.save(trajet);
    }

    // Rend un trajet privé accessible aux autres voyageurs selon les règles prévues.
    @Override
    @Transactional
    public void convertToPublic(Long trajetId) {
        Trajet trajet = getTrajetEntityById(trajetId);
        entityManager.lock(trajet, LockModeType.PESSIMISTIC_WRITE);
        entityManager.refresh(trajet);
        LocalDateTime maintenant = LocalDateTime.now(clock);
        if (trajet.getTypeTrajet() != TypeTrajet.PRIVE || !trajet.isPublicationAutomatiqueAutorisee()
                || Integer.valueOf(Trajet.MAX_CLIENTS).equals(trajet.getNbPassagersActuels())
                || trajet.getStatut() != StatutTrajet.PLANIFIE
                || !trajet.getDateDebut().isAfter(maintenant) || trajet.getDateDebut().isAfter(maintenant.plusHours(24))) {
            throw new BusinessException("La publication nécessite le consentement de l’organisateur et un départ dans les prochaines 24 h.");
        }
        trajet.setTypeTrajet(TypeTrajet.PUBLIC);
        trajet.setDateConversionPublic(maintenant);
        trajetRepository.save(trajet);
    }
}
