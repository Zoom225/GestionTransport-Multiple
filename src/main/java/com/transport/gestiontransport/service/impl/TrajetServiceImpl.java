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
import java.time.LocalTime;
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
    private final IndisponibiliteServiceRepository indisponibiliteServiceRepository;
    private final VehiculeService vehiculeService;
    private final VoyageurService voyageurService;
    private final TrajetMapper trajetMapper;
    private final RestrictionRepository restrictionRepository;
    private final VoyageurEligibilityService eligibilityService;
    private java.time.Clock clock = java.time.Clock.system(com.transport.gestiontransport.config.TransportLocalisation.ZONE);
    @org.springframework.beans.factory.annotation.Autowired
    void configurerHorloge(java.time.Clock clock) { this.clock = clock; }

    // Prépare la création de trajet pour le voyageur identifié.
    @Override
    @Transactional
    public TrajetDto createTrajet(CreateTrajetRequest request, String username) {
        Voyageur chauffeur = voyageurRepository.findByMatriculeIgnoreCase(username)
                .orElseThrow(() -> new ResourceNotFoundException("Voyageur non trouvé pour l'utilisateur: " + username));
        if (request.chauffeurId() != null && !request.chauffeurId().equals(chauffeur.getId())) {
            throw new BusinessException("Le chauffeur est déterminé par votre authentification.");
        }
        return creerPourChauffeur(request, chauffeur, chauffeur);
    }

    // Prépare un trajet créé depuis le parcours administratif.
    @Override
    @Transactional
    public TrajetDto createTrajetForAdmin(CreateTrajetRequest request) {
        if (request.chauffeurId() == null) throw new BusinessException("Sélectionnez un chauffeur existant.");
        Voyageur chauffeur = voyageurService.getById(request.chauffeurId());
        adminAuthorizationService.checkVoyageurAccess(chauffeur);
        adminAuthorizationService.checkVehiculeAccess(vehiculeService.getById(request.vehiculeId()));
        return creerPourChauffeur(request, chauffeur, null);
    }

    // Contrôle les ressources et le créneau avant d’enregistrer le trajet.
    private TrajetDto creerPourChauffeur(CreateTrajetRequest request, Voyageur chauffeur, Voyageur organisateur) {
        if (request.villeDepart() == null || request.villeArrivee() == null) {
            throw new BusinessException("La ville de départ et la destination sont obligatoires.");
        }
        verifierVillesDistinctes(request.villeDepart(), request.villeArrivee());
        if (request.geographie() == null) throw new BusinessException("Les points de rendez-vous sont obligatoires pour un nouveau trajet.");
        request.geographie().valider(request.villeDepart(), request.villeArrivee());
        Vehicule vehicule = vehiculeService.getById(request.vehiculeId());
        entityManager.lock(chauffeur, LockModeType.PESSIMISTIC_WRITE);
        entityManager.refresh(chauffeur);
        eligibilityService.verifier(chauffeur.getId(), false);
        entityManager.lock(vehicule, LockModeType.PESSIMISTIC_WRITE);
        entityManager.refresh(vehicule);
        if (Boolean.FALSE.equals(vehicule.getDisponible())) throw new BusinessException("Ce véhicule est indisponible.");
        if (!Boolean.TRUE.equals(chauffeur.getPeutProposerTrajet())) {
            throw new BusinessException("Ce voyageur n'est pas autorisé à proposer un trajet.");
        }
        if (voyageurService.hasOutstandingBalance(chauffeur.getId())) {
            throw new BusinessException("Vous avez un solde impayé et ne pouvez pas créer de trajet.");
        }
        if (voyageurService.hasActiveRestriction(chauffeur.getId())) {
            throw new BusinessException("Vous avez une restriction active et ne pouvez pas créer de trajet.");
        }
        LocalDateTime debut = request.trajetDate();
        if (debut == null || !debut.isAfter(LocalDateTime.now(clock))) {
            throw new BusinessException("Le départ doit être futur.");
        }
        TypeTrajet type;
        try { type = TypeTrajet.valueOf(request.trajetType()); }
        catch (IllegalArgumentException | NullPointerException ex) { throw new BusinessException("Type de trajet invalide."); }
        validateAgenceAccessForOrganizer(chauffeur, vehicule);
        LocalDateTime fin = debut.plusMinutes(vehicule.getAgence().getDureeTrajetMinutes());
        validateAgenceNotClosed(vehicule, debut.toLocalDate());
        validateAgenceOpeningHours(vehicule, debut, fin);
        if (!isSlotAvailable(vehicule, debut, fin)) {
            throw new BusinessException("Ce créneau est déjà réservé sur le vehicule : " + vehicule.getId());
        }
        if (trajetRepository.existsChauffeurOverlap(chauffeur.getId(), debut, fin, 0L)) {
            throw new BusinessException("Le chauffeur effectue déjà un trajet à cet horaire.");
        }
        Trajet trajet = Trajet.builder().chauffeur(chauffeur).organisateur(organisateur).vehicule(vehicule)
                .dateDebut(debut).dateFin(fin).villeDepart(request.villeDepart()).villeArrivee(request.villeArrivee())
                .typeTrajet(type).statut(StatutTrajet.PLANIFIE).nbPassagersActuels(0)
                                .typeDeplacement(request.geographie().typeDeplacement())
                .pointDepart(request.geographie().depart().versEntite())
                .pointArrivee(request.geographie().arrivee().versEntite())
                .publicationAutomatiqueAutorisee(request.publicationAutomatiqueAutorisee())
                .prixTotal(PRIX_TRAJET_XOF).prixParPassager(PRIX_CLIENT_XOF).build();
        return trajetMapper.toTrajetDto(trajetRepository.save(trajet));
    }

    @Override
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
                .filter(t -> voyageur == null || voyageur.peutAccederZoneVip(t.getVehicule()))
                .filter(t -> voyageur == null || voyageur.getTypeVoyageur() != TypeVoyageur.AGENCE
                        || (voyageur.getAgence() != null && voyageur.getAgence().getId().equals(t.getVehicule().getAgence().getId())))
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
        if (trajet.estResponsable(voyageur.getId()) || trajet.getChauffeur().getId().equals(voyageur.getId())) return;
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
        entityManager.lock(trajet.getChauffeur(), LockModeType.PESSIMISTIC_WRITE);

        // Regle metier : un trajet annule ne peut plus etre modifie.
        if (trajet.getStatut() == StatutTrajet.ANNULE) {
            throw new BusinessException("Impossible de modifier un trajet annulé.");
        }
        // Les trajets historiques peuvent ne pas avoir d’organisateur renseigné.
        Voyageur organisateur = trajet.getOrganisateur() != null ? trajet.getOrganisateur() : trajet.getChauffeur();
        if (!organisateur.getId().equals(request.getOrganisateurId())) {
            throw new AccessDeniedException("Seul l’organisateur peut modifier ce trajet.");
        }

        if (trajet.getTypeTrajet() == TypeTrajet.PRIVE && request.getTypeTrajet() == TypeTrajet.PUBLIC) {
            throw new BusinessException("La conversion d’un trajet privé en trajet public doit suivre le parcours de publication.");
        }

        Vehicule vehicule = vehiculeService.getById(request.getVehiculeId());
        entityManager.lock(vehicule, LockModeType.PESSIMISTIC_WRITE);
        entityManager.refresh(vehicule);
        validateAgenceAccessForOrganizer(organisateur, vehicule);
        validateAgenceAccessForOrganizer(trajet.getChauffeur(), vehicule);
        LocalDateTime dateDebut = request.getDate().atTime(request.getHeureDebut());
        if (Boolean.FALSE.equals(vehicule.getDisponible())) throw new BusinessException("Ce véhicule est indisponible.");
        LocalDateTime dateFin = dateDebut.plusMinutes(vehicule.getAgence().getDureeTrajetMinutes());

        validateAgenceNotClosed(vehicule, dateDebut.toLocalDate());
        validateAgenceOpeningHours(vehicule, dateDebut, dateFin);

        // Regle metier : la modification ne doit pas creer de chevauchement de creneau.
        if (!isSlotAvailableExcluding(vehicule, dateDebut, dateFin, trajetId)) {
            throw new BusinessException("Ce créneau est déjà réservé sur le vehicule : " + vehicule.getId());
        }

        if (!dateDebut.isAfter(LocalDateTime.now(clock))
                || trajetRepository.existsChauffeurOverlap(trajet.getChauffeur().getId(), dateDebut, dateFin, trajetId)) {
            throw new BusinessException("Horaire passé ou incompatible pour ce chauffeur.");
        }
        if (request.getGeographie() != null) {
            var depart = request.getVilleDepart() == null ? trajet.getVilleDepart() : request.getVilleDepart();
            var arrivee = request.getVilleArrivee() == null ? trajet.getVilleArrivee() : request.getVilleArrivee();
            request.getGeographie().valider(depart, arrivee);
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
        trajet.setTypeTrajet(request.getTypeTrajet());

        return trajetMapper.toTrajetDto(trajetRepository.save(trajet));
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

        // 1. Conversion automatique si autorisée par le chauffeur
        trajets24h.stream()
                .filter(t -> t.getTypeTrajet() == TypeTrajet.PRIVE && t.isPublicationAutomatiqueAutorisee())
                .forEach(t -> convertToPublic(t.getId()));

        // 2. Trajet privé sans consentement de conversion restant incomplet (< 4 passagers) :
        // L'organisateur identifié est redevable des quatre places (10 000 FCFA), jamais le chauffeur affecté.
        trajets24h.stream()
                .filter(t -> t.getTypeTrajet() == TypeTrajet.PRIVE && !t.isPublicationAutomatiqueAutorisee())
                .filter(t -> t.getNbPassagersActuels() < Trajet.MAX_CLIENTS)
                .forEach(t -> imputerSanctionTrajetPriveIncomplet(t.getId()));
    }

    // Impute la pénalité prévue pour un trajet privé incomplet éligible.
    @Override
    @Transactional
    public void imputerSanctionTrajetPriveIncomplet(Long trajetId) {
        Trajet trajet = getTrajetEntityById(trajetId);
        entityManager.lock(trajet, LockModeType.PESSIMISTIC_WRITE);
        entityManager.refresh(trajet);
        java.time.Instant instantSanction = clock.instant().truncatedTo(java.time.temporal.ChronoUnit.MICROS);
        LocalDateTime maintenant = LocalDateTime.ofInstant(instantSanction, com.transport.gestiontransport.config.TransportLocalisation.ZONE);
        if (trajet.getOrganisateur() == null || trajet.getSanctionIncompletImputeeLe() != null
                || trajet.getTypeTrajet() != TypeTrajet.PRIVE || trajet.isPublicationAutomatiqueAutorisee()
                || trajet.getStatut() != StatutTrajet.PLANIFIE || !trajet.getDateDebut().isAfter(maintenant)
                || trajet.getDateDebut().isAfter(maintenant.plusHours(24))
                || trajet.getNbPassagersActuels() >= Trajet.MAX_CLIENTS) return;
        Voyageur organisateur = voyageurRepository.findByIdForUpdate(trajet.getOrganisateur().getId())
                .orElseThrow(() -> new ResourceNotFoundException("Organisateur introuvable."));
        entityManager.refresh(organisateur);
        // Timestamp the actual sanction after any wait for the organiser's lock.
        instantSanction = clock.instant().truncatedTo(java.time.temporal.ChronoUnit.MICROS);
        maintenant = LocalDateTime.ofInstant(instantSanction, com.transport.gestiontransport.config.TransportLocalisation.ZONE);
        organisateur.setSolde(organisateur.getSolde().add(PRIX_TRAJET_XOF));
        java.time.Instant finSuspension = instantSanction.plus(java.time.Duration.ofHours(168));
        restrictionRepository.save(Restriction.builder().voyageur(organisateur).trajetOrigine(trajet)
                .sourceEvenement("trajet-prive-incomplet:" + trajetId)
                .motif("Suspension automatique de 168 heures : trajet privé incomplet")
                .montantSanction(PRIX_TRAJET_XOF)
                .debutSuspension(instantSanction).finSuspension(finSuspension)
                .dateDebut(java.time.LocalDate.ofInstant(instantSanction, java.time.ZoneOffset.UTC))
                .dateFin(java.time.LocalDate.ofInstant(finSuspension, java.time.ZoneOffset.UTC)).build());
        trajet.setSanctionIncompletImputeeLe(maintenant);
        voyageurRepository.save(organisateur);
        trajetRepository.save(trajet);
    }

    // Enregistre le règlement de la sanction de l’organisateur.
    @Override
    @Transactional
    public void payerSanction(Long trajetId, Long voyageurId) {
        Trajet trajet = getTrajetEntityById(trajetId);
        entityManager.lock(trajet, LockModeType.PESSIMISTIC_WRITE);
        entityManager.refresh(trajet);
        if (trajet.getOrganisateur() == null || !trajet.getOrganisateur().getId().equals(voyageurId)) {
            throw new org.springframework.security.access.AccessDeniedException("Seul l'organisateur peut regler cette sanction.");
        }
        if (trajet.getSanctionIncompletImputeeLe() == null) throw new BusinessException("Aucune sanction a regler.");
        if (trajet.getSanctionIncompletPayeeLe() != null) return;
        Voyageur organisateur = voyageurRepository.findByIdForUpdate(voyageurId)
                .orElseThrow(() -> new ResourceNotFoundException("Organisateur introuvable."));
        entityManager.refresh(organisateur);
        if (organisateur.getSolde().compareTo(PRIX_TRAJET_XOF) < 0) {
            throw new BusinessException("Solde incoherent : regularisation necessaire.");
        }
        organisateur.setSolde(organisateur.getSolde().subtract(PRIX_TRAJET_XOF));
        trajet.setSanctionIncompletPayeeLe(LocalDateTime.ofInstant(clock.instant(), com.transport.gestiontransport.config.TransportLocalisation.ZONE));
        voyageurRepository.save(organisateur);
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
                || trajet.getStatut() != StatutTrajet.PLANIFIE
                || !trajet.getDateDebut().isAfter(maintenant) || trajet.getDateDebut().isAfter(maintenant.plusHours(24))) {
            throw new BusinessException("Publication autorisée uniquement avec le consentement du chauffeur dans les 24 heures avant départ.");
        }
        trajet.setTypeTrajet(TypeTrajet.PUBLIC);
        trajet.setDateConversionPublic(maintenant);
        trajetRepository.save(trajet);
    }

    //la règle des 15 minutes entre deux trajets
    // Recherche les conflits de planning du véhicule en tenant compte de la pause.
    private boolean isSlotAvailable(Vehicule vehicule, LocalDateTime start, LocalDateTime end) {
        int breakMinutes = vehicule.getAgence().getDureeEntreTrajetMinutes();
        List<Trajet> existingTrajets = trajetRepository.findOverlappingTrajets(
                vehicule.getId(),
                start.minusMinutes(breakMinutes),
                end.plusMinutes(breakMinutes),
                StatutTrajet.ANNULE
        );
        return existingTrajets.isEmpty();
    }

    private boolean isSlotAvailableExcluding(Vehicule vehicule, LocalDateTime start, LocalDateTime end, Long excludedTrajetId) {
        int breakMinutes = vehicule.getAgence().getDureeEntreTrajetMinutes();
        List<Trajet> existingTrajets = trajetRepository.findOverlappingTrajets(
                vehicule.getId(),
                start.minusMinutes(breakMinutes),
                end.plusMinutes(breakMinutes),
                StatutTrajet.ANNULE
        );
        return existingTrajets.stream().allMatch(m -> m.getId().equals(excludedTrajetId));
    }

    //methode fermeture globaux de agence
    private void validateAgenceNotClosed(Vehicule vehicule, LocalDate date) {
        boolean closedGlobally = indisponibiliteServiceRepository.existsByDateAndGlobalTrue(date);
        boolean closedForAgence = indisponibiliteServiceRepository.existsByDateAndAgenceId(date, vehicule.getAgence().getId());
        // Regle metier : aucun trajet ne peut etre cree sur une agence ferme .jour fermeture globaux.
        if (closedGlobally || closedForAgence) {
            throw new BusinessException("Le agence est fermé à la date : " + date);
        }
    }
        //methode les horaires d'ouverture propre pour une agence
    // Vérifie que le créneau respecte les horaires d’ouverture de l’agence.
    private void validateAgenceOpeningHours(Vehicule vehicule, LocalDateTime debut, LocalDateTime fin) {
        LocalTime openingTime = vehicule.getAgence().getHeureOuverture();
        LocalTime closingTime = vehicule.getAgence().getHeureFermeture();
        // Regle metier : le trajet doit respecter les horaires d'ouverture de cette agence.
        if (!debut.toLocalDate().equals(fin.toLocalDate())
                || debut.toLocalTime().isBefore(openingTime) || fin.toLocalTime().isAfter(closingTime)) {
            throw new BusinessException("Le trajet est en dehors des heures d'ouverture de cette agence (" + openingTime + " - " + closingTime + ").");
        }
    }

    // Vérifie que l’organisateur peut utiliser les véhicules de cette agence.
    private void validateAgenceAccessForOrganizer(Voyageur organisateur, Vehicule vehicule) {
        organisateur.verifierZoneVip(vehicule);
        if (organisateur.getTypeVoyageur() == TypeVoyageur.AGENCE) {
            // Regle metier : un voyageur AGENCE ne peut creer un trajet que sur sa propre agence.
            if (organisateur.getAgence() == null || !organisateur.getAgence().getId().equals(vehicule.getAgence().getId())) {
                throw new BusinessException("Un voyageur AGENCE ne peut créer un trajet que sur sa propre agence.");
            }
        }
    }
}
