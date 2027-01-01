package com.transport.gestiontransport;

import com.transport.gestiontransport.config.TransportLocalisation;
import com.transport.gestiontransport.dto.response.LieuRendezVousDto;
import com.transport.gestiontransport.entity.*;
import com.transport.gestiontransport.entity.enums.*;
import com.transport.gestiontransport.repository.*;
import com.transport.gestiontransport.service.CatalogueLieuxService;
import com.transport.gestiontransport.service.TrajetService;
import jakarta.persistence.EntityManager;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.hibernate.Session;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.ApplicationArguments;
import org.springframework.boot.ApplicationRunner;
import org.springframework.context.annotation.Profile;
import org.springframework.core.env.Environment;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Isolation;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.nio.charset.StandardCharsets;
import java.time.*;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.function.Function;
import java.util.stream.Collectors;

import static com.transport.gestiontransport.entity.enums.DestinationIvoirienne.*;
import static com.transport.gestiontransport.service.TrajetService.PRIX_TRAJET_XOF;

/** Initialisation explicite des bases isolées. Les modes sont mutuellement exclusifs. */
@Slf4j
@Component
@Profile({"demo-fixture & !production & !dev & !dev-schema", "dev & !production & !demo-fixture & !dev-schema"})
@RequiredArgsConstructor
public class InitialisationDonnees implements ApplicationRunner {
    private static final String AGENCE_ABIDJAN = "Agence Mobilité Abidjan";
    private static final String AGENCE_BOUAKE = "Agence Mobilité Bouaké";
    private static final String ADMIN_GLOBAL_EMAIL = "admin@transport.com";
    private static final String ADMIN_LYON_EMAIL = "admin.lyon@transport.com";
    private static final String ADMIN_PARIS_EMAIL = "admin.paris@transport.com";
    // Modèles d'exemple pour la validation locale, sans immatriculation inventée.
    private static final List<String> DEMO_VEHICLE_NAMES = List.of("Renault Clio", "Peugeot 308");
    private final AgenceRepository agenceRepository;
    private final VehiculeRepository vehiculeRepository;
    private final VoyageurRepository voyageurRepository;
    private final AdministrateurRepository administrateurRepository;
    private final IndisponibiliteServiceRepository indisponibiliteServiceRepository;
    private final TrajetRepository trajetRepository;
    private final ReservationRepository reservationRepository;
    private final PaiementRepository paiementRepository;
    private final RestrictionRepository restrictionRepository;
    private final PasswordEncoder passwordEncoder;

    private final EntityManager entityManager;
    private final CatalogueLieuxService catalogue;
    private final Clock clock;
    private final Environment environment;

    @Value("${app.demo-data.enabled:false}") private boolean validationEnabled;
    @Value("${DEMO_LOCAL_CREDENTIALS:false}") private boolean localCredentials;
    @Value("${spring.datasource.url:}") private String databaseUrl;
    @Value("${DEMO_PASSWORD:}") private String demoPassword;
    @Value("${DEMO_ADMIN_PASSWORD:}") private String demoAdminPassword;
    @Value("${DEMO_VOYAGEUR_PASSWORD:}") private String demoVoyageurPassword;
    @Value("${DEMO_UPDATE_CREDENTIALS:false}") private boolean updateCredentials;
    @Value("${DEMO_PREVIOUS_ADMIN_DOMAIN:}") private String previousAdminDomain = "";
    @Value("${DEMO_PREPARE_VEHICLES:false}") private boolean prepareVehicles;
    @Value("${DEMO_PREPARE_AGENCIES:false}") private boolean prepareAgencies;
    @Value("${DEMO_PREVIOUS_AGENCY_PREFIX:}") private String previousAgencyPrefix = "";

    @Override
    @Transactional(isolation = Isolation.SERIALIZABLE)
    public void run(ApplicationArguments arguments) {
        if (environment.matchesProfiles("demo-fixture")) {
            initialiserSoutenance();
        } else if (validationEnabled) {
            initialiserValidation();
        }
    }

    private boolean baseNonVide() {
        return List.of(agenceRepository, administrateurRepository, voyageurRepository, vehiculeRepository,
                indisponibiliteServiceRepository, trajetRepository, reservationRepository,
                paiementRepository, restrictionRepository).stream().anyMatch(repo -> repo.count() > 0);
    }

    // Empêche la réinitialisation des données lorsque la base est déjà alimentée.
    private void initialiserSoutenance() {
        verifierBaseSoutenance();
        if (baseNonVide()) {
            log.info("Initialisation ignorée, la base contient déjà des données.");
            return;
        }
        String adminHash = hash(demoAdminPassword, localCredentials ? 10 : 12);
        String voyageurHash = hash(demoVoyageurPassword, localCredentials ? 11 : 12);
        LocalDateTime maintenant = LocalDateTime.now(clock);
        LocalDate jour = maintenant.toLocalDate();
        List<Agence> reseau = creerAgences(jour);
        reseau.forEach(this::creerEquipe);
        creerAdministrateurs(reseau.get(0), adminHash);
        var personnes = creerVoyageurs(reseau.get(0), voyageurHash);
        var voitures = creerVehicules(reseau);
        creerFermetures(jour, reseau);
        var parcours = creerTrajets(jour, personnes, voitures);
        creerReservations(maintenant, personnes, parcours);
        creerRestriction(parcours.get(7));
        if (localCredentials) verifierComptesLocaux();
        log.info("Jeu de démonstration ivoirien initialisé via JPA.");
    }

    private String hash(String password, int minimum) {
        if (password.length() < minimum || password.getBytes(StandardCharsets.UTF_8).length > 72) {
            throw new IllegalStateException("Mot de passe de démonstration attendu : au moins " + minimum
                    + " caractères et au plus 72 octets UTF-8.");
        }
        return passwordEncoder.encode(password);
    }

    private void verifierBaseSoutenance() {
        entityManager.unwrap(Session.class).doWork(connection -> {
            var metadata = connection.getMetaData();
            var user = metadata.getUserName();
            var database = connection.getCatalog();
            boolean local = "transport".equals(user)
                    && database.matches("tranport_multiples|transport_demo_ci_[0-9a-f]{12}");
            boolean isolated = "transport_demo".equals(user)
                    && database.matches("gestiontransport_ci(?:_tfe)?|transport_demo_ci_[0-9a-f]{12}");
            if (!"PostgreSQL".equals(metadata.getDatabaseProductName()) || !(local || isolated)) {
                throw new IllegalStateException("Initialisation réservée à une base ivoirienne de démonstration.");
            }
            if (localCredentials && (!database.matches("transport_demo_ci_[0-9a-f]{12}")
                    || !metadata.getURL().matches("jdbc:postgresql://(?:localhost|127\\.0\\.0\\.1):[0-9]+/"
                    + database + "(?:\\?.*)?"))) {
                throw new IllegalStateException("Identifiants locaux réservés à une nouvelle copie de démonstration sur la boucle locale.");
            }
        });
    }

    private List<Agence> creerAgences(LocalDate jour) {
        return List.of("Abidjan", "Bouaké", "Yamoussoukro", "San-Pédro", "Korhogo").stream()
                .map(ville -> agenceRepository.save(Agence.builder()
                        .nom("Agence Mobilité " + ville).adresse(ville + ", Côte d’Ivoire")
                        .anneeCivile(jour.getYear()).heureOuverture(LocalTime.of(8, 0)).heureFermeture(LocalTime.of(22, 0))
                        .dureeTrajetMinutes(90).dureeEntreTrajetMinutes(15).build()))
                .toList();
    }

    private void creerAdministrateurs(Agence abidjan, String adminHash) {
        administrateurRepository.saveAll(List.of(
                Administrateur.builder().matricule("AD1001").nom("Démo").prenom("Ariane")
                        .email(ADMIN_GLOBAL_EMAIL).passwordHash(adminHash).typeAdministrateur(TypeAdministrateur.GLOBAL).build(),
                Administrateur.builder().matricule("AD1002").nom("Démo").prenom("Camille")
                        .email(ADMIN_LYON_EMAIL).passwordHash(adminHash).typeAdministrateur(TypeAdministrateur.AGENCE)
                        .agence(abidjan).build()));
    }

    // Deux chauffeurs de démonstration par agence, sans identifiant de connexion client.
    private void creerEquipe(Agence agence) {
        for (int numero = 1; numero <= 2; numero++) {
            String code = "AG" + agence.getId() + "-" + numero;
            entityManager.persist(new com.transport.gestiontransport.entity.ChauffeurAgence(
                    code, agence, "Chauffeur " + code));
        }
    }

    private List<Voyageur> creerVoyageurs(Agence abidjan, String voyageurHash) {
        return List.of(
                voyageur("G1001", "Alex", TypeVoyageur.GLOBAL, abidjan, voyageurHash, BigDecimal.ZERO, true),
                voyageur("S10001", "Sam", TypeVoyageur.AGENCE, abidjan, voyageurHash, BigDecimal.ZERO, true),
                voyageur("L10001", "Lou", TypeVoyageur.LIBRE, null, voyageurHash, BigDecimal.ZERO, true),
                voyageur("F10002", "Charlie", TypeVoyageur.LIBRE, abidjan, voyageurHash, PRIX_TRAJET_XOF, true));
    }

    private List<Vehicule> creerVehicules(List<Agence> reseau) {
        Agence abidjan = reseau.get(0);
        Agence bouake = reseau.get(1);
        return List.of(
                voiture("Renault Clio", abidjan, true), voiture("Peugeot 308", abidjan, true),
                voiture("Toyota Yaris", bouake, true), voiture("Citroën C3", abidjan, true),
                voiture("Nissan Qashqai · YAK-01", reseau.get(2), false),
                voiture("Toyota RAV4 · ABJ-04", reseau.get(0), true),
                voiture("Hyundai Tucson · BKE-02", reseau.get(1), true),
                voiture("Kia Sportage · BKE-03", reseau.get(1), true),
                voiture("Toyota Corolla Cross · YAK-02", reseau.get(2), true),
                voiture("Hyundai Creta · YAK-03", reseau.get(2), true),
                voiture("Renault Duster · SPD-01", reseau.get(3), true),
                voiture("Toyota RAV4 · SPD-02", reseau.get(3), true),
                voiture("Suzuki Vitara · SPD-03", reseau.get(3), true),
                voiture("Hyundai Tucson · KGO-01", reseau.get(4), true),
                voiture("Kia Sportage · KGO-02", reseau.get(4), true),
                voiture("Nissan Qashqai · KGO-03", reseau.get(4), true));
    }

    private void creerFermetures(LocalDate jour, List<Agence> reseau) {
        Agence bouake = reseau.get(1);
        indisponibiliteServiceRepository.saveAll(List.of(
                fermeture(jour.plusDays(9), bouake, "Entretien des véhicules de démonstration"),
                fermeture(jour.plusDays(12), null, "Fermeture de démonstration"),
                fermeture(jour.plusDays(1), reseau.get(4), "Agence fermée — scénario académique")));
    }

    private void creerRestriction(Trajet sanctionne) {
        LocalDateTime debut = sanctionne.getSanctionIncompletImputeeLe();
        restrictionRepository.save(Restriction.builder().voyageur(sanctionne.getOrganisateur()).trajetOrigine(sanctionne)
                .dateDebut(debut.toLocalDate()).dateFin(debut.plusDays(7).toLocalDate())
                .debutSuspension(debut.atZone(TransportLocalisation.ZONE).toInstant())
                .finSuspension(debut.plusDays(7).atZone(TransportLocalisation.ZONE).toInstant())
                .motif("Trajet privé incomplet").montantSanction(PRIX_TRAJET_XOF)
                .sourceEvenement("demo:tfe:trajet-incomplet").build());
    }

    private void verifierComptesLocaux() {
        entityManager.flush();
        entityManager.clear();
        var admins = administrateurRepository.findAll();
        var passagers = voyageurRepository.findAll();
        if (admins.size() != 2 || passagers.size() != 4
                || !admins.stream().allMatch(admin -> passwordEncoder.matches(demoAdminPassword, admin.getPasswordHash()))
                || !passagers.stream().allMatch(voyageur -> passwordEncoder.matches(demoVoyageurPassword, voyageur.getPasswordHash()))) {
            throw new IllegalStateException("La vérification BCrypt des six comptes de la copie a échoué.");
        }
    }

    private Voyageur voyageur(String matricule, String prenom, TypeVoyageur type, Agence agence,
                              String hash, BigDecimal solde, boolean peutProposer) {
        return voyageurRepository.save(Voyageur.builder().matricule(matricule).nom("Démo").prenom(prenom)
                .email(matricule.toLowerCase(Locale.ROOT) + "@example.test").typeVoyageur(type)
                .agence(agence).passwordHash(hash).solde(solde).peutProposerTrajet(peutProposer).build());
    }

    private Vehicule voiture(String nom, Agence agence, boolean disponible) {
        return vehiculeRepository.save(Vehicule.builder().nom(nom).agence(agence).disponible(disponible).prix(PRIX_TRAJET_XOF).build());
    }

    private IndisponibiliteService fermeture(LocalDate date, Agence agence, String raison) {
        return IndisponibiliteService.builder().date(date).agence(agence).global(agence == null).raison(raison).build();
    }

    private List<Trajet> creerTrajets(LocalDate jour, List<Voyageur> personnes, List<Vehicule> voitures) {
        List<Creneau> creneaux = List.of(
                new Creneau(1, 10, YOPOUGON, PLATEAU, 1, 1, 1, false, 0, "osm-w302522522", "osm-w331571796"),
                new Creneau(3, 14, PLATEAU, COCODY, 2, 2, 2, false, 1, "osm-n4787169222", "osm-w329167781"),
                new Creneau(7, 10, BOUAKE, KORHOGO, 1, 1, 3, false, 0, "osm-w484678225", "osm-w386078875"),
                new Creneau(3, 17, COCODY, PLATEAU, 1, 1, 4, true, 1, "osm-n773848861", "osm-n3784811219"),
                new Creneau(1, 14, KOUMASSI, TREICHVILLE, 1, 1, 1, false, 2, "osm-w240003199", "osm-w147068724"),
                new Creneau(-2, 10, PLATEAU, MARCORY, 2, 2, 2, false, 1, "osm-n3784811219", "osm-w331986589"),
                new Creneau(18, 10, YAMOUSSOUKRO, BOUAKE, 3, 3, 3, false, 0, "osm-w72065966", "osm-n4053875665"),
                new Creneau(-2, 16, YOPOUGON, PLATEAU, 1, 4, 1, true, 0, "osm-n5076674130", "osm-w331571796"),
                new Creneau(1, 20, ATTECOUBE, PLATEAU, 2, 2, 2, false, 0, "osm-n2364395466", "osm-n4787169222"),
                new Creneau(4, 11, PLATEAU, YOPOUGON, 1, 1, 1, false, 0, "osm-w331571796", "osm-w639813739"),
                new Creneau(6, 9, ABIDJAN, BOUAKE, 1, 1, 1, false, 0, "osm-w1284522079", "osm-w484678225"),
                new Creneau(8, 14, YAMOUSSOUKRO, ABIDJAN, 2, 2, 2, false, 0, "osm-w1146111722", "osm-w331986589"));
        Map<String, LieuRendezVousDto> lieux = catalogue.lister().stream()
                .collect(Collectors.toMap(LieuRendezVousDto::id, Function.identity()));
        List<Trajet> parcours = new ArrayList<>();
        for (Creneau c : creneaux) {
            LocalDateTime depart = jour.plusDays(c.jours()).atTime(c.heure(), 0);
            Trajet trajet = Trajet.builder().villeDepart(c.depart()).villeArrivee(c.arrivee())
                    .dateDebut(depart).dateFin(depart.plusMinutes(90))
                    .chauffeur(personnes.get(c.chauffeur() - 1)).organisateur(personnes.get(c.organisateur() - 1))
                    .vehicule(voitures.get(c.voiture() - 1)).typeTrajet(c.prive() ? TypeTrajet.PRIVE : TypeTrajet.PUBLIC)
                    .statut(c.places() == 4 ? StatutTrajet.COMPLET : StatutTrajet.PLANIFIE)
                    .nbPassagersActuels(c.places()).prixTotal(PRIX_TRAJET_XOF).prixParPassager(TrajetService.PRIX_CLIENT_XOF)
                    .typeDeplacement(c.depart().estDansDistrictAbidjan() && c.arrivee().estDansDistrictAbidjan()
                            ? TypeDeplacement.DISTRICT_ABIDJAN : TypeDeplacement.INTERURBAIN)
                    .pointDepart(point(c.depart(), lieux.get(c.lieuDepart()), "Retrouvez le chauffeur à l’extérieur du site, côté accès public."))
                    .pointArrivee(point(c.arrivee(), lieux.get(c.lieuArrivee()), null))
                    .sanctionIncompletImputeeLe(c.organisateur() == 4 ? depart.minusHours(12) : null)
                    .build();
            parcours.add(trajetRepository.save(trajet));
        }
        return parcours;
    }

    private PointTrajet point(DestinationIvoirienne destination, LieuRendezVousDto lieu, String instructions) {
        if (lieu == null || (destination != lieu.destination() && (destination != ABIDJAN || lieu.commune() == null))) {
            throw new IllegalStateException("Le lieu de démonstration ne correspond plus à la destination.");
        }
        return new PointTrajet(destination == ABIDJAN ? lieu.destination() : null, lieu.zone(), lieu.nom(), instructions);
    }

    private void creerReservations(LocalDateTime maintenant, List<Voyageur> personnes, List<Trajet> parcours) {
        List<Place> places = List.of(
                new Place(1, 3, StatutReservation.EN_ATTENTE, Duration.ZERO),
                new Place(2, 1, StatutReservation.CONFIRMEE, Duration.ZERO),
                new Place(4, 3, StatutReservation.CONFIRMEE, Duration.ZERO),
                new Place(5, 2, StatutReservation.CONFIRMEE, Duration.ZERO),
                new Place(5, 3, StatutReservation.CONFIRMEE, Duration.ZERO),
                new Place(6, 1, StatutReservation.CONFIRMEE, Duration.ofDays(3)),
                new Place(10, 3, StatutReservation.EXPIREE, Duration.ofMinutes(45)),
                new Place(10, 2, StatutReservation.ANNULEE, Duration.ofDays(1)),
                new Place(10, 2, StatutReservation.EN_ATTENTE, Duration.ofMinutes(45)));
        for (Place place : places) {
            Reservation reservation = reservationRepository.save(Reservation.builder()
                    .trajet(parcours.get(place.trajet() - 1)).voyageur(personnes.get(place.voyageur() - 1))
                    .statut(place.statut()).build());
            LocalDateTime creation = maintenant.minus(place.age());
            StatutPaiement statut = switch (place.statut()) {
                case CONFIRMEE -> StatutPaiement.PAYE;
                case ANNULEE -> StatutPaiement.REMBOURSE;
                case EXPIREE -> StatutPaiement.ANNULE;
                default -> StatutPaiement.EN_ATTENTE;
            };
            boolean paye = statut == StatutPaiement.PAYE || statut == StatutPaiement.REMBOURSE;
            paiementRepository.save(Paiement.builder().reservation(reservation).montant(TrajetService.PRIX_CLIENT_XOF)
                    .statut(statut).datePaiement(paye ? creation : null).build());
            if (!place.age().isZero()) {
                // L’audit JPA utilise l’heure actuelle. Ces dates historiques sont propres à la fixture.
                entityManager.createQuery("update Reservation r set r.createdAt = :creation where r.id = :id")
                        .setParameter("creation", creation).setParameter("id", reservation.getId()).executeUpdate();
            }
        }
    }

    private record Creneau(int jours, int heure, DestinationIvoirienne depart, DestinationIvoirienne arrivee,
                           int chauffeur, int organisateur, int voiture, boolean prive, int places,
                           String lieuDepart, String lieuArrivee) {}

    private record Place(int trajet, int voyageur, StatutReservation statut, Duration age) {}

    // Les opérations de maintenance exigent une activation explicite sur une base de validation.
    private void initialiserValidation() {
        if (baseNonVide()) {
            if (updateCredentials) {
                updateValidationCredentials();
            }
            if (prepareVehicles) prepareValidationVehicles();
            if (prepareAgencies) prepareValidationAgencies();
            if (!updateCredentials && !prepareVehicles && !prepareAgencies) {
                log.info("Démonstration ignorée : la base contient déjà des données. Aucun compte ni paiement modifié.");
            }
            return;
        }
        if (databaseUrl == null || !databaseUrl.matches("jdbc:postgresql://[^/]+/(issue1_validation_[a-z0-9_]+|transport_demo_[a-z0-9_]+)(\\\\?.*)?")) {
            throw new IllegalStateException("La démonstration exige une base isolée explicitement nommée.");
        }
        if (demoPassword != null && !demoPassword.isBlank()
                && (demoPassword.length() < 12 || demoPassword.getBytes(StandardCharsets.UTF_8).length > 72)) {
            throw new IllegalStateException("DEMO_PASSWORD doit contenir au moins 12 caractères et au maximum 72 octets UTF-8 pour BCrypt.");
        }
        String adminPassword = demoPassword != null && !demoPassword.isBlank() ? demoPassword : demoAdminPassword;
        String voyageurPassword = demoPassword != null && !demoPassword.isBlank() ? demoPassword : demoVoyageurPassword;
        for (String password : new String[]{adminPassword, voyageurPassword}) {
            if (password == null || password.length() < 10 || password.getBytes(StandardCharsets.UTF_8).length > 72) {
                throw new IllegalStateException("Les mots de passe de démonstration exigent au moins 10 caractères et au maximum 72 octets UTF-8.");
            }
        }
        Agence agence = agenceRepository.save(Agence.builder().nom(AGENCE_ABIDJAN + " — DÉMONSTRATION")
                .adresse("Abidjan, Côte d’Ivoire").heureOuverture(LocalTime.of(6, 0)).heureFermeture(LocalTime.of(23, 0))
                .dureeTrajetMinutes(90).dureeEntreTrajetMinutes(15).anneeCivile(LocalDate.now(TransportLocalisation.ZONE).getYear()).build());
        creerEquipe(agence);
        Vehicule voiture = vehiculeRepository.save(Vehicule.builder().nom(DEMO_VEHICLE_NAMES.get(0)).agence(agence).disponible(true).build());
        vehiculeRepository.save(Vehicule.builder().nom(DEMO_VEHICLE_NAMES.get(1)).agence(agence).disponible(true).build());
        String hash = passwordEncoder.encode(voyageurPassword);
        String adminHash = passwordEncoder.encode(adminPassword);
        Voyageur chauffeur = voyageurRepository.save(Voyageur.builder().matricule("G1001").nom("Démo").prenom("Alice")
                .email("chauffeur@example.test").passwordHash(hash).typeVoyageur(TypeVoyageur.GLOBAL)
                .solde(BigDecimal.ZERO.setScale(2)).peutProposerTrajet(true).agence(agence).build());
        Voyageur organisateurDemo = voyageurRepository.save(Voyageur.builder().matricule("S10001").nom("Démo").prenom("Client local")
                .email("local@example.test").passwordHash(hash).typeVoyageur(TypeVoyageur.AGENCE)
                .solde(BigDecimal.ZERO.setScale(2)).peutProposerTrajet(true).agence(agence).build());
        voyageurRepository.save(Voyageur.builder().matricule("L10001").nom("Démo").prenom("Client libre")
                .email("libre@example.test").passwordHash(hash).typeVoyageur(TypeVoyageur.LIBRE)
                .solde(BigDecimal.ZERO.setScale(2)).agence(agence).build());
        Voyageur penalise = voyageurRepository.save(Voyageur.builder().matricule("F10002").nom("Démo").prenom("Client pénalisé")
                .email("penalise@example.test").passwordHash(hash).typeVoyageur(TypeVoyageur.LIBRE)
                .solde(TrajetService.PRIX_TRAJET_XOF).peutProposerTrajet(true).agence(agence).build());
        restrictionRepository.save(Restriction.builder().voyageur(penalise)
                .motif("Suspension de réservation : trajet privé resté incomplet (solde débiteur de 10 000 FCFA)")
                .dateDebut(LocalDate.now(TransportLocalisation.ZONE))
                .dateFin(LocalDate.now(TransportLocalisation.ZONE).plusDays(7))
                .sourceEvenement("demo:sanction:trajet-prive-incomplet")
                .build());
        administrateurRepository.save(Administrateur.builder().matricule("AD1001").nom("Démo").prenom("Admin global")
                .email(ADMIN_GLOBAL_EMAIL).passwordHash(adminHash).typeAdministrateur(TypeAdministrateur.GLOBAL).build());
        administrateurRepository.save(Administrateur.builder().matricule("AD1002").nom("Démo").prenom("Admin local")
                .email(ADMIN_LYON_EMAIL).passwordHash(adminHash).typeAdministrateur(TypeAdministrateur.AGENCE).agence(agence).build());
        administrateurRepository.save(Administrateur.builder().matricule("AD1003").nom("Démo").prenom("Admin local 2")
                .email(ADMIN_PARIS_EMAIL).passwordHash(adminHash).typeAdministrateur(TypeAdministrateur.AGENCE).agence(agence).build());
        LocalDate jour = LocalDate.now(TransportLocalisation.ZONE).plusDays(2);
        DestinationIvoirienne[][] parcours = {
                {DestinationIvoirienne.YOPOUGON, DestinationIvoirienne.PLATEAU}, {DestinationIvoirienne.PLATEAU, DestinationIvoirienne.YOPOUGON},
                {DestinationIvoirienne.ABOBO, DestinationIvoirienne.PLATEAU}, {DestinationIvoirienne.COCODY, DestinationIvoirienne.PLATEAU},
                {DestinationIvoirienne.ADJAME, DestinationIvoirienne.PLATEAU}, {DestinationIvoirienne.PLATEAU, DestinationIvoirienne.MARCORY},
                {DestinationIvoirienne.KOUMASSI, DestinationIvoirienne.PLATEAU}, {DestinationIvoirienne.TREICHVILLE, DestinationIvoirienne.PLATEAU}};
        for (int i = 0; i < parcours.length; i++) {
            java.time.LocalDateTime depart = jour.atTime(7 + 2 * i, 0);
            trajetRepository.save(Trajet.builder().chauffeur(chauffeur).organisateur(organisateurDemo).vehicule(voiture)
                .villeDepart(parcours[i][0]).villeArrivee(parcours[i][1])
                .dateDebut(depart).dateFin(depart.plusMinutes(90)).typeTrajet(i == 1 || i == 7 ? TypeTrajet.PRIVE : TypeTrajet.PUBLIC)
                .statut(StatutTrajet.PLANIFIE).nbPassagersActuels(0)
                .prixTotal(TrajetService.PRIX_TRAJET_XOF)
                .prixParPassager(TrajetService.PRIX_CLIENT_XOF).build());
        }
        // Historical demo debt: the organiser owes 10 000 XOF, the assigned driver owes nothing.
        java.time.LocalDateTime departPriveIncomplet = LocalDate.now(TransportLocalisation.ZONE).minusDays(1).atTime(10, 0);
        trajetRepository.save(Trajet.builder().chauffeur(chauffeur).organisateur(penalise).vehicule(voiture)
                .villeDepart(DestinationIvoirienne.YOPOUGON).villeArrivee(DestinationIvoirienne.PLATEAU)
                .dateDebut(departPriveIncomplet).dateFin(departPriveIncomplet.plusMinutes(90))
                .typeTrajet(TypeTrajet.PRIVE).statut(StatutTrajet.PLANIFIE).nbPassagersActuels(0)
                .publicationAutomatiqueAutorisee(false)
                .sanctionIncompletImputeeLe(departPriveIncomplet.minusHours(24))
                .prixTotal(TrajetService.PRIX_TRAJET_XOF)
                .prixParPassager(TrajetService.PRIX_CLIENT_XOF).build());

        log.info("Démonstration créée sur base isolée vide : voyageur pénalisé F10002 créé avec solde impayé de 10 000 FCFA et restriction active.");
    }

    private void updateValidationCredentials() {
        requireLocalValidationDatabase();
        Map<String, String> emails = new HashMap<>();
        String domainePrecedent = previousAdminDomain.strip();
        for (String email : List.of(ADMIN_GLOBAL_EMAIL, ADMIN_LYON_EMAIL, ADMIN_PARIS_EMAIL)) {
            emails.put(email, email);
            if (!domainePrecedent.isEmpty()) {
                emails.put(email.substring(0, email.indexOf('@') + 1) + domainePrecedent, email);
            }
        }
        var admins = administrateurRepository.findAll().stream()
                .filter(a -> emails.containsKey(a.getEmail())).toList();
        if (admins.size() != 3 || admins.stream().map(a -> emails.get(a.getEmail())).distinct().count() != 3) {
            throw new IllegalStateException("Les trois comptes administrateur attendus doivent être présents sans doublon.");
        }
        var voyageurs = voyageurRepository.findAll();
        Map<Long, String> matricules = new HashMap<>();
        for (Voyageur voyageur : voyageurs) {
            String ancien = voyageur.getMatricule();
            int chiffres = voyageur.getTypeVoyageur() == TypeVoyageur.GLOBAL ? 4 : 5;
            if (ancien == null || !ancien.matches("[A-Z]\\d{" + chiffres + "}")) {
                throw new IllegalStateException("Matricule historique à examiner avant la mise à jour des comptes.");
            }
            String prefixe = switch (voyageur.getTypeVoyageur()) {
                case GLOBAL -> "V";
                case AGENCE -> "L";
                case LIBRE -> "F";
            };
            matricules.put(voyageur.getId(), prefixe + ancien.substring(1));
        }
        if (matricules.values().stream().distinct().count() != voyageurs.size()) {
            throw new IllegalStateException("Les nouveaux matricules créeraient un doublon : aucune mise à jour effectuée.");
        }
        // Libérer les anciens L des voyageurs libres avant de les affecter aux locaux.
        if (voyageurs.stream().anyMatch(v -> !v.getMatricule().equals(matricules.get(v.getId())))) {
            voyageurs.forEach(v -> v.setMatricule("__validation_" + v.getId()));
            voyageurRepository.saveAllAndFlush(voyageurs);
            voyageurs.forEach(v -> v.setMatricule(matricules.get(v.getId())));
        }
        for (Voyageur voyageur : voyageurs) {
            if (!passwordMatches(demoVoyageurPassword, voyageur.getPasswordHash())) {
                voyageur.setPasswordHash(passwordEncoder.encode(demoVoyageurPassword));
            }
        }
        voyageurRepository.saveAllAndFlush(voyageurs);
        for (Administrateur admin : admins) {
            admin.setEmail(emails.get(admin.getEmail()));
            if (!passwordMatches(demoAdminPassword, admin.getPasswordHash())) {
                admin.setPasswordHash(passwordEncoder.encode(demoAdminPassword));
            }
        }
        administrateurRepository.saveAllAndFlush(admins);
        log.info("Comptes de validation mis à jour : identifiants et mots de passe uniquement, relations et historiques conservés.");
    }

    private boolean passwordMatches(String password, String hash) {
        return hash != null && !hash.isBlank() && passwordEncoder.matches(password, hash);
    }

    private void requireLocalValidationDatabase() {
        if (databaseUrl == null || !databaseUrl.matches("jdbc:postgresql://(localhost|127\\.0\\.0\\.1):\\d+/(transport_schema_copy_[a-z0-9_]+|transport_demo_[a-z0-9_]+)")) {
            throw new IllegalStateException("Préparation autorisée uniquement sur une copie locale de validation.");
        }
    }

    private void prepareValidationVehicles() {
        requireLocalValidationDatabase();
        for (Agence agence : agenceRepository.findAll()) {
            var existants = vehiculeRepository.findByAgenceId(agence.getId());
            for (int numero = 0; numero < DEMO_VEHICLE_NAMES.size(); numero++) {
                String nom = DEMO_VEHICLE_NAMES.get(numero);
                if (existants.stream().noneMatch(v -> nom.equals(v.getNom()))) {
                    String ancienNom = "Voiture DÉMONSTRATION " + (numero + 1);
                    Vehicule voiture = existants.stream().filter(v -> ancienNom.equals(v.getNom())).findFirst().orElse(null);
                    if (voiture == null) {
                        voiture = Vehicule.builder().nom(nom).agence(agence).disponible(true).build();
                    } else {
                        voiture.setNom(nom);
                    }
                    vehiculeRepository.save(voiture);
                }
            }
        }
        log.info("Véhicules de démonstration préparés sur copie locale ; ressources historiques et comptes inchangés.");
    }

    private void prepareValidationAgencies() {
        requireLocalValidationDatabase();
        String ancienPrefixe = previousAgencyPrefix.strip();
        if (!ancienPrefixe.isEmpty()) ancienPrefixe += " ";
        for (Agence agence : agenceRepository.findAll()) {
            String nom = agence.getNom();
            if (nom == null) continue;
            String nomTransport = nom;
            if (!ancienPrefixe.isEmpty() && nom.regionMatches(true, 0, ancienPrefixe, 0, ancienPrefixe.length())) {
                nomTransport = "Agence Transport " + nom.substring(ancienPrefixe.length()).strip();
            }
            String nouveauNom = switch (nomTransport) {
                case "Agence Transport Lyon" -> AGENCE_ABIDJAN;
                case "Agence Transport Paris" -> AGENCE_BOUAKE;
                default -> nomTransport;
            };
            if (!nom.equals(nouveauNom)) {
                agence.setNom(nouveauNom);
                agenceRepository.save(agence);
            }
        }
        log.info("Noms des agences Transport préparés sur copie locale ; identifiants et rattachements inchangés.");
    }
}
