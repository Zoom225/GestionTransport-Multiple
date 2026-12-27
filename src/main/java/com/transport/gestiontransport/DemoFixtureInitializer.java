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
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Isolation;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.nio.charset.StandardCharsets;
import java.time.*;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.function.Function;
import java.util.stream.Collectors;

import static com.transport.gestiontransport.entity.enums.DestinationIvoirienne.*;
import static com.transport.gestiontransport.service.TrajetService.PRIX_TRAJET_XOF;

@Slf4j
@Component
@Profile("demo-fixture & !production & !dev & !dev-schema")
@RequiredArgsConstructor
class DemoFixtureInitializer implements ApplicationRunner {
    private final EntityManager entityManager;
    private final AgenceRepository agences;
    private final AdministrateurRepository administrateurs;
    private final VoyageurRepository voyageurs;
    private final VehiculeRepository vehicules;
    private final IndisponibiliteServiceRepository indisponibilites;
    private final TrajetRepository trajets;
    private final ReservationRepository reservations;
    private final PaiementRepository paiements;
    private final RestrictionRepository restrictions;
    private final CatalogueLieuxService catalogue;
    private final PasswordEncoder encoder;
    private final Clock clock;

    @Value("${DEMO_ADMIN_PASSWORD:}") private String adminPassword;
    @Value("${DEMO_VOYAGEUR_PASSWORD:}") private String voyageurPassword;
    @Value("${DEMO_LOCAL_CREDENTIALS:false}") private boolean localCredentials;

    @Override
    @Transactional(isolation = Isolation.SERIALIZABLE)
    public void run(ApplicationArguments arguments) {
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
        if (List.of(agences, administrateurs, voyageurs, vehicules, indisponibilites,
                trajets, reservations, paiements, restrictions).stream().anyMatch(repo -> repo.count() != 0)) {
            log.info("Jeu ivoirien déjà présent ou base non vide. Initialisation ignorée.");
            return;
        }

        String adminHash = hash(adminPassword, localCredentials ? 10 : 12);
        String voyageurHash = hash(voyageurPassword, localCredentials ? 11 : 12);
        LocalDateTime maintenant = LocalDateTime.now(clock);
        LocalDate jour = maintenant.toLocalDate();
        List<Agence> reseau = List.of("Abidjan", "Bouaké", "Yamoussoukro", "San-Pédro", "Korhogo").stream()
                .map(ville -> agences.save(Agence.builder()
                        .nom("Agence Mobilité " + ville).adresse(ville + ", Côte d’Ivoire")
                        .anneeCivile(jour.getYear()).heureOuverture(LocalTime.of(8, 0)).heureFermeture(LocalTime.of(22, 0))
                        .dureeTrajetMinutes(90).dureeEntreTrajetMinutes(15).build()))
                .toList();
        Agence abidjan = reseau.get(0);
        Agence bouake = reseau.get(1);
        administrateurs.saveAll(List.of(
                Administrateur.builder().matricule("AD1001").nom("Démo").prenom("Ariane")
                        .email("admin@transport.com").passwordHash(adminHash).typeAdministrateur(TypeAdministrateur.GLOBAL).build(),
                Administrateur.builder().matricule("AD1002").nom("Démo").prenom("Camille")
                        .email("admin.lyon@transport.com").passwordHash(adminHash).typeAdministrateur(TypeAdministrateur.AGENCE)
                        .agence(abidjan).build()));
        List<Voyageur> personnes = List.of(
                voyageur("G1001", "Alex", TypeVoyageur.GLOBAL, abidjan, voyageurHash, BigDecimal.ZERO, true),
                voyageur("S10001", "Sam", TypeVoyageur.AGENCE, abidjan, voyageurHash, BigDecimal.ZERO, true),
                voyageur("L10001", "Lou", TypeVoyageur.LIBRE, null, voyageurHash, BigDecimal.ZERO, true),
                voyageur("F10002", "Charlie", TypeVoyageur.LIBRE, abidjan, voyageurHash, PRIX_TRAJET_XOF, true));
        List<Vehicule> voitures = List.of(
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
        indisponibilites.saveAll(List.of(
                fermeture(jour.plusDays(9), bouake, "Entretien des véhicules de démonstration"),
                fermeture(jour.plusDays(12), null, "Fermeture de démonstration"),
                fermeture(jour.plusDays(1), reseau.get(4), "Agence fermée — scénario académique")));

        List<Trajet> parcours = creerTrajets(jour, personnes, voitures);
        creerReservations(maintenant, personnes, parcours);
        Trajet sanctionne = parcours.get(7);
        LocalDateTime debut = sanctionne.getSanctionIncompletImputeeLe();
        restrictions.save(Restriction.builder().voyageur(sanctionne.getOrganisateur()).trajetOrigine(sanctionne)
                .dateDebut(debut.toLocalDate()).dateFin(debut.plusDays(7).toLocalDate())
                .debutSuspension(debut.atZone(TransportLocalisation.ZONE).toInstant())
                .finSuspension(debut.plusDays(7).atZone(TransportLocalisation.ZONE).toInstant())
                .motif("Trajet privé incomplet").montantSanction(PRIX_TRAJET_XOF)
                .sourceEvenement("demo:tfe:trajet-incomplet").build());
        if (localCredentials) verifierComptesLocaux();
        log.info("Jeu de démonstration ivoirien initialisé via JPA.");
    }

    private String hash(String password, int minimum) {
        if (password.length() < minimum || password.getBytes(StandardCharsets.UTF_8).length > 72) {
            throw new IllegalStateException("Mot de passe de démonstration attendu : au moins " + minimum
                    + " caractères et au plus 72 octets UTF-8.");
        }
        return encoder.encode(password);
    }

    private void verifierComptesLocaux() {
        entityManager.flush();
        entityManager.clear();
        var admins = administrateurs.findAll();
        var passagers = voyageurs.findAll();
        if (admins.size() != 2 || passagers.size() != 4
                || !admins.stream().allMatch(admin -> encoder.matches(adminPassword, admin.getPasswordHash()))
                || !passagers.stream().allMatch(voyageur -> encoder.matches(voyageurPassword, voyageur.getPasswordHash()))) {
            throw new IllegalStateException("La vérification BCrypt des six comptes de la copie a échoué.");
        }
    }

    private Voyageur voyageur(String matricule, String prenom, TypeVoyageur type, Agence agence,
                              String hash, BigDecimal solde, boolean peutProposer) {
        return voyageurs.save(Voyageur.builder().matricule(matricule).nom("Démo").prenom(prenom)
                .email(matricule.toLowerCase(Locale.ROOT) + "@example.test").typeVoyageur(type)
                .agence(agence).passwordHash(hash).solde(solde).peutProposerTrajet(peutProposer).build());
    }

    private Vehicule voiture(String nom, Agence agence, boolean disponible) {
        return vehicules.save(Vehicule.builder().nom(nom).agence(agence).disponible(disponible).prix(PRIX_TRAJET_XOF).build());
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
            parcours.add(trajets.save(trajet));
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
            Reservation reservation = reservations.save(Reservation.builder()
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
            paiements.save(Paiement.builder().reservation(reservation).montant(TrajetService.PRIX_CLIENT_XOF)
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
}
