# Géographie et points de rendez-vous — Issue #120

## Catalogue et modes

Base fonctionnelle `27e84fa`, PR #119, issue de la localisation #117.
Sauvegarde `sauvegarde/avant-geographie-27e84fa`, branche
`feature/trajets-geographiques-points-rendez-vous`.

Le catalogue backend conserve ses **40 codes**. Le mode unique du trajet filtre
simultanément les deux extrémités. `PUBLIC` / `PRIVE` reste une autre dimension.

- `DISTRICT_ABIDJAN` autorise les treize communes existantes du catalogue,
  Abobo, Adjamé, Anyama, Attécoubé, Bingerville, Cocody, Koumassi, Marcory,
  Plateau, Port-Bouët, Songon, Treichville et Yopougon. Abidjan générique est exclu.
- `INTERURBAIN` autorise les 27 autres destinations nationales, dont Abidjan
  générique. Les treize communes précédentes sont exclues des listes principales.
  La nature `LOCALITE` d’Assinie-Mafia est conservée, sans la qualifier de commune.

Le district distingue communes et sous-préfectures. Le catalogue n’est pas un
répertoire exhaustif des villages du district. Il ne rajoute pas Brofodoumé.
Les treize communes sont confirmées par le
[District autonome d’Abidjan](https://www.abidjan.district.gouv.ci/accueil) et le
[portail Économie ivoirienne](https://www.economie-ivoirienne.ci/pole-competitif/district-autonome-dabidjan.html).

`GET /api/trajets/villes` expose `code`, `libelle`, `nature`, `groupe` et
`typeDeplacement`. Angular exploite cette réponse partagée et ses métadonnées.
Aucun second catalogue de quartiers n’est créé.

## Points du trajet

Chaque point contient une commune secondaire facultative, une zone libre de
120 caractères maximum, un lieu exact obligatoire de 200 caractères maximum
pour une nouvelle création, et des instructions facultatives de 500 caractères.
Une commune secondaire est acceptée seulement pour Abidjan générique et doit
appartenir au district. Les instructions restent du texte informatif.

Le backend refuse les destinations identiques, les mélanges de groupes, les
lieux blancs, les longueurs excessives, les caractères de contrôle et les signes
HTML `<` / `>`. L’affichage Angular utilise l’interpolation textuelle.
Les changements de mode effacent les destinations incompatibles et leurs points.
L’inversion de création échange destinations, communes secondaires, zones, lieux
et instructions, en conservant la date, le véhicule et les autres champs métier.

Exemple de fragment de création, en complément des champs métier existants

```json
{
  "villeDepart": "ABIDJAN",
  "villeArrivee": "BOUAKE",
  "geographie": {
    "typeDeplacement": "INTERURBAIN",
    "depart": {"communePrecision": "ADJAME", "zone": "220 Logements, secteur des gares", "lieu": "Gare UTB d’Adjamé"},
    "arrivee": {"zone": "Commerce", "lieu": "Gare UTB de Bouaké"}
  }
}
```

## Confidentialité et API

Les endpoints existants restent disponibles. La recherche publique accepte le
filtre facultatif `typeDeplacement`. Une combinaison incompatible renvoie HTTP 400.
Sans ce filtre, les anciens trajets mixtes restent recherchables et consultables
selon leurs autorisations existantes.

`TrajetDto.geographie` contient uniquement le mode, les communes secondaires et
les zones générales. Les lieux exacts et instructions sont absents de ces réponses,
y compris dans les listes publiques. Les champs embarqués sont aussi exclus de
la sérialisation directe de l’entité.

`GET /api/trajets/{id}/rendez-vous` fournit les lieux précis au responsable, au
chauffeur, aux administrateurs dans leur périmètre et aux voyageurs dont la
réservation est `CONFIRMEE`. Une réservation en attente, expirée ou annulée ne
donne pas cet accès. Le contrôle utilise les services d’autorisation existants.
Le frontend ne remplace pas ce contrôle. Les réservations confirmées proposent
une section de rendez-vous et la copie des lieux avec retour accessible.

```mermaid
flowchart LR
    Recherche[Recherche publique] --> Resume[Mode et zones générales]
    Details[Demande des lieux exacts] --> Controle[Contrôle backend et périmètre]
    Controle -->|Responsable ou chauffeur| Lieux[Lieux et instructions]
    Controle -->|Administrateur autorisé| Lieux
    Controle -->|Réservation confirmée| Lieux
    Controle -->|Autre voyageur| Refus[Accès refusé]
```

## Persistance et compatibilité

Le [schéma actuel](covoiturage/modele-donnees.md) compte dix tables et quinze clés étrangères. Deux `PointTrajet` JPA embarqués
dans `Trajet` ajoutent les colonnes suivantes, toutes facultatives pour l’historique.

| Colonne | Type |
| --- | --- |
| type_deplacement | varchar(255) |
| depart_commune_precision / arrivee_commune_precision | varchar(255) |
| depart_zone / arrivee_zone | varchar(120) |
| depart_lieu / arrivee_lieu | varchar(200) |
| depart_instructions / arrivee_instructions | varchar(500) |

Les nouveaux champs sont exigés pour une création par le backend. Les anciens
clients créateurs doivent enrichir leur requête. La compatibilité de consultation
et de gestion des trajets existants est conservée. Les constructeurs Java historiques
restent disponibles, mais ne permettent pas de contourner la validation de création.

Un trajet ancien peut garder mode et points absents. L’interface indique
« Lieu de rendez-vous non renseigné ». Aucune adresse, destination ou devise
n’est transformée automatiquement. La modification des anciens champs reste
possible selon les conditions existantes. Compléter ou changer les points exige
de fournir une géographie complète valide. Une nouvelle destination seule est refusée.
Réservations et paiements ne sont pas annulés automatiquement.

## Migration et retour arrière

Script transactionnel `scripts/migrations/issue-120-points-rendez-vous.sql`, destiné
aux démonstrations ivoiriennes isolées. Précontrôles de base et de catalogue,
ajout conditionnel des colonnes et contrainte `ck_trajets_geographie_120`.
Le schéma de démonstration est actualisé. Les migrations historiques restent conservées.
La fixture ivoirienne réutilise les lieux exacts du
[catalogue des lieux vérifiés](catalogue-lieux-reels-cote-ivoire.md) pour chaque scénario.

Validation historique avant les zones VIP sur copie `transport_demo_ci_75e43e6e1fac`, sauvegarde SQL locale
ignorée par Git, deux exécutions réussies, empreintes des données initiales des
neuf tables identiques avant/après, neuf tables et treize clés étrangères.
La démonstration source `transport_demo_ci_5522af1491a2` est conservée.
La CI répète la migration sur une autre copie ivoirienne isolée.

Pour revenir au candidat précédent, conserver les colonnes et les nouvelles données
et utiliser le code `27e84fa` dans un environnement isolé. Si une restauration est
nécessaire, charger la sauvegarde dans une nouvelle base, puis vérifier les empreintes
avant de sélectionner cette copie. Ne pas effacer de colonnes remplies ni écraser
une base en place. Toute migration métier réelle nécessite une stratégie et une
autorisation séparées.

## Fichiers et vérifications

- `DestinationIvoirienne`, `TypeDeplacement`, méthode `accepte` et métadonnées des options.
- `Trajet`, `PointTrajet`, `GeographieTrajetRequest.valider`, DTO publics et privés.
- `TrajetServiceImpl.creerPourChauffeur` / `updateTrajet`, mapper, contrôleur et
  `RendezVousService.consulter` avec contrôle de réservation et de périmètre.
- Composants Angular de recherche, création, détails et réservations,
  `LocationDetailsComponent`, `TrajetLocalisationEditorComponent`, `RendezVousComponent`.
- `scripts/test-geographie-browser.cjs`, scripts de démonstration et workflow CI.

Validation générale locale avec `compile-all.ps1`, **296 tests backend sans échec,
erreur ni ignoré**, **110 tests frontend**, compilation Angular et image Docker.
Les tests couvrent les groupes, les communes secondaires, les lieux, les longueurs,
l’inversion, la réinitialisation, les anciennes données et la confidentialité.
Les parcours navigateur et captures de la tête finale complètent ces résultats.

La démonstration active créée pour cette évolution est `transport_demo_ci_9bb5f8e00533`
sur le port 5545. `demo.ps1 Test -Parcours` et le navigateur existant passent pour
les six profils. Le navigateur géographique a réellement créé les quatre parcours
demandés et vérifié 44 vues aux onze largeurs. Les informations exactes sont
absentes des listes, refusées avant confirmation, lisibles après paiement de
2 500 FCFA et refusées après annulation/remboursement. Une modification privée
depuis Angular est persistée. Une modification géographique conserve aussi la
réservation confirmée et son paiement avant le remboursement final.

Le formulaire passe axe à 375 et 1440 pixels sans violation détectée. Cette
vérification ne constitue pas une certification WCAG exhaustive. Les captures
sont regroupées dans [docs/images/geographie](images/geographie/), avec les
scénarios de test explicitement fictifs. Rapports complets et sauvegardes locales
dans `.local-validation/geographie/`, ignoré par Git.

![Formulaire géographique sur ordinateur](images/geographie/formulaire-1440.png)

L’administration affiche les zones, propose un filtre par mode et charge les
lieux exacts via le même endpoint contrôlé. L’admin AGENCE conserve son périmètre,
y compris pendant le filtrage. Les refus de périmètre du nouvel endpoint sont
exposés en HTTP 403. Les autres contrats d’autorisation restent inchangés.

Les durées demeurent des créneaux de gestion simulés. Les horaires de fin ne
constituent pas des estimations routières entre les destinations. Tarifs XOF,
transactions, verrouillages, restrictions, JWT et BCrypt conservés.

Aucun Skill Java, Angular, PostgreSQL, UI UX Pro Max ou Playwright dans le catalogue
disponible. Bonnes pratiques appliquées directement, sans nouvelle dépendance.
