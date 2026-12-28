# Réservation, annulation et remboursement simulé

Le parcours utilise un montant de **2 500 FCFA par passager**. Le paiement et le
remboursement sont des changements d’état enregistrés dans PostgreSQL.
Aucun transfert bancaire réel n’est effectué.

## Règles et transitions

| Étape | Réservation | Paiement | Places confirmées |
| --- | --- | --- | --- |
| Rejoindre le voyage | `EN_ATTENTE` | `EN_ATTENTE` | Inchangées |
| Payer dans les 30 minutes, avant le départ et sous réserve de disponibilité | `CONFIRMEE` | `PAYE` | +1 |
| Annuler une réservation confirmée avant le départ | `ANNULEE` | `REMBOURSE` | −1 |
| Annuler une réservation impayée avant le départ | `ANNULEE` | `ANNULE` | Inchangées |

Une annulation conserve la réservation et son paiement, y compris le montant et
l’horodatage du paiement effectué. Le titulaire ou le chauffeur affecté peut
annuler une réservation avant le départ. L’organisateur responsable ou le
chauffeur affecté peut annuler le trajet entier avant le départ. Une annulation
déjà traitée et un paiement déjà traité sont refusés. Les administrateurs
conservent leurs droits de consultation selon leur rôle et leur agence.

## Démonstration avec G1001

Vérifier que les ports locaux `4200` et `8080` sont libres avant le lancement.
Exécuter depuis la racine du dépôt.

```powershell
.\demo.ps1 Prepare
.\demo.ps1 Start
.\demo.ps1 Status
```

`Status` indique la base isolée active. Si le jeu a déjà servi, arrêter la
démonstration et exécuter `.\demo.ps1 Reset` pour en préparer un nouveau.
Utiliser l’identifiant fictif `G1001` et le mot de passe local du lanceur.
Le lanceur fixe le fuseau JVM à `Africa/Abidjan` pendant la préparation et le
démarrage pour conserver le délai de paiement sur un poste configuré en Europe.

1. Dans **Trajets publics**, rechercher **Yamoussoukro → Bouaké** à **J+18**.
   Relever les places disponibles et cliquer sur **Rejoindre le voyage**.
2. Dans **Mes réservations**, ouvrir la demande et cliquer sur **Payer**.
   Vérifier les statuts **Confirmée** et **Payé**.
3. Cliquer sur **Annuler**, puis sur **Confirmer**. Vérifier les statuts **Annulée**
   et **Remboursé**, le montant de **2 500 FCFA** et le message de simulation.
4. Recharger la page et ouvrir **Paiements**. Retrouver la même opération.
   Revenir aux trajets publics et vérifier la place libérée.
5. Ouvrir [Swagger](http://127.0.0.1:8080/swagger-ui/index.html) pour consulter
   les opérations REST. Utiliser une console SQL en lecture seule sur la base
   indiquée par `Status` pour vérifier la réservation.

`.\demo.ps1 Test -Parcours` modifie le jeu fictif. Après une répétition,
exécuter `.\demo.ps1 Stop` puis `.\demo.ps1 Reset` et `.\demo.ps1 Prepare`
pour rendre un jeu frais disponible au jury.

## Points d’entrée

| Appel REST | Méthode Java |
| --- | --- |
| `POST /api/reservations` | `ReservationController.create`, `ReservationServiceImpl.create` |
| `POST /api/paiements/reservation/{reservationId}/pay` | `PaiementController.payCurrentVoyageur`, `PaiementServiceImpl.pay`, `ReservationServiceImpl.preparePaiement` et `confirm` |
| `PATCH /api/reservations/{id}/cancel` | `ReservationController.cancel`, `ReservationServiceImpl.cancelForUser` et `cancel` |
| `PATCH /api/trajets/{id}/cancel` | `TrajetController.cancelTrajet`, `ReservationServiceImpl.cancelTrajet` |
| `GET /api/reservations/voyageur/{voyageurId}` | `ReservationController.getByVoyageurId` |
| `GET /api/paiements/voyageur/{voyageurId}` | `PaiementController.getByVoyageurId` |

La transaction couvre la réservation, le paiement et le compteur. Le service
prend un verrou pessimiste sur le trajet et rafraîchit la réservation avant
de décider de son annulation. Les liens permettent de suivre les mises à jour
jusqu’aux repositories et leur représentation dans Angular.

- [Service réservation](../../src/main/java/com/transport/gestiontransport/service/impl/ReservationServiceImpl.java)
- [Service paiement](../../src/main/java/com/transport/gestiontransport/service/impl/PaiementServiceImpl.java)
- [Repository réservation](../../src/main/java/com/transport/gestiontransport/repository/ReservationRepository.java) et [repository paiement](../../src/main/java/com/transport/gestiontransport/repository/PaiementRepository.java)
- [Trajets publics](../../frontend/src/app/features/voyageur/pages/voyageur-public-trajets-page.component.ts), [Mes réservations](../../frontend/src/app/features/voyageur/pages/voyageur-reservations-page.component.ts) et [Paiements](../../frontend/src/app/features/voyageur/pages/voyageur-payments-page.component.ts)

## Vérification PostgreSQL

Remplacer `123` par le numéro de réservation affiché dans Angular et vérifier
que `current_database()` correspond à la base de démonstration isolée.

```sql
BEGIN READ ONLY;
SELECT current_database(), current_user;

SELECT r.id, v.matricule, r.statut AS reservation, p.id AS paiement_id,
       p.statut AS paiement, p.montant, p.date_paiement,
       t.nb_passagers_actuels,
       (SELECT COUNT(*) FROM reservations c
        WHERE c.trajet_id = t.id AND c.statut = 'CONFIRMEE') AS confirmations,
       (SELECT COUNT(*) FROM paiements h
        WHERE h.reservation_id = r.id) AS paiements_conserves
FROM reservations r
JOIN voyageurs v ON v.id = r.voyageur_id
JOIN trajets t ON t.id = r.trajet_id
LEFT JOIN paiements p ON p.reservation_id = r.id
WHERE r.id = 123 AND v.matricule = 'G1001';

ROLLBACK;
```

Le compteur doit correspondre au nombre de réservations confirmées.
Le même identifiant de paiement doit rester associé à la réservation.

## Tests

| Cas | Preuve |
| --- | --- |
| T01 à T07 | Parcours G1001 dans Chrome et lectures PostgreSQL après réservation, paiement et annulation. Le paiement a conservé son identifiant et son montant de 2 500 FCFA. Le compteur et le nombre de confirmations ont évolué de 0 à 1 puis à 0. |
| T08 à T10 | Refus HTTP 400 lors d'un second paiement, d'une seconde annulation ou de l'annulation d'une réservation dont le départ est passé. État PostgreSQL comparé après chaque refus. |
| T11 à T14 | `PostgresBaselineTest` couvre l'annulation impayée, le refus par un voyageur tiers, le rollback des trois écritures et les annulations concurrentes. |
| T15 à T17 | Vitest vérifie les statuts et les messages d’erreur. Le navigateur vérifie la persistance du remboursement après rechargement, l’historique des paiements et la place disponible. |
| T18 | `AnnulationTrajetTest` couvre les droits de l’organisateur et du chauffeur, ainsi que l’annulation des demandes et le remboursement des paiements du trajet. |

Validation locale du 18 décembre 2026 avec `mvnw.cmd clean verify` sur des bases
PostgreSQL de test isolées. **302 tests backend, dont 23 PostgreSQL**, et
**118 tests Angular** réussis. Compilation de production Angular réussie.
`demo.ps1 Test -Parcours` et le parcours navigateur de non-régression des six
comptes ont réussi sur la base de démonstration isolée. Les états du remboursement
ont été vérifiés visuellement sur les captures Chrome à 375 et 1 440 pixels.

Sur le trajet interurbain vérifié, l’administrateur GLOBAL a obtenu HTTP 200
en lecture et l’administrateur AGENCE hors périmètre a reçu HTTP 400. La demande
d’annulation d’un administrateur ou d’un autre voyageur a reçu HTTP 403.

Le [test navigateur G1001](../../scripts/test-remboursement-browser.cjs) traverse
Angular et le backend réels, puis lit PostgreSQL à chaque étape. Le résultat et
les captures sont écrits sous `.local-validation/remboursement-tfe/`.
Lancer ce test sur un jeu frais, avant `Test -Parcours`. Il utilise le module
Playwright local existant ou celui pointé par `PLAYWRIGHT_MODULE`. Si Chromium
n’est pas installé par Playwright, `EDGE_PATH` peut désigner un exécutable local
de Chrome ou Edge.

```powershell
$db = (Get-Content .local-validation/ci-demo/database.txt -Raw).Trim()
$fichier = ".local-validation/ci-demo/identifiants-$db.clixml"
if (!(Test-Path -LiteralPath $fichier)) { $fichier = '.local-validation/ci-demo/identifiants.clixml' }
$secrets = Import-Clixml -LiteralPath $fichier
$env:DEMO_VOYAGEUR_PASSWORD = [Net.NetworkCredential]::new('', $secrets['Voyageur']).Password
$env:DEMO_VALIDATION_BASE_URL = 'http://127.0.0.1:4200'
$env:DEMO_VALIDATION_BACKEND_URL = 'http://127.0.0.1:8080'
try {
    node scripts/test-remboursement-browser.cjs
} finally {
    Remove-Item Env:DEMO_VOYAGEUR_PASSWORD,Env:DEMO_VALIDATION_BASE_URL,Env:DEMO_VALIDATION_BACKEND_URL
}
```
