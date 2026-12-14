# Interface premium Côte d’Ivoire — Issue #118

## Base et design

Branche `feature/ui-ux-premium-cote-ivoire`, issue de `688f439`. Sauvegarde Git
`sauvegarde/avant-ui-premium-688f439`. Les corrections Docker et `compile-all.ps1`
sont conservés dans cette base. Les routes et règles métier restent celles du candidat.

Tokens centralisés dans `frontend/src/styles.scss`, vert #00875A et #006B47 pour
les actions, orange #F77F00 pour les accents, bleu nuit #0F172A, texte #1E293B,
secondaire #64748B et bordures #E2E8F0. Inter et les alternatives système existantes
sont conservés. Les champs et boutons des espaces privés partagent ces styles.

Hero photographique, hauteur mobile réduite, pause et clavier conservés. Recherche
avec ses trois critères existants. Cartes de trajets centrées sur le parcours,
les places et le prix FCFA. Badges d’illustration supprimés. Les paiements simulés
restent identifiés dans les écrans concernés. Six cartes photographiques déclenchent
la recherche par arrivée. Les cinq agences et leurs horaires proviennent de l’API.
Le lien Destinations rejoint l’accueil. Connexion voyageur et bandeau partagé
utilisent la photographie locale du Plateau.

## Photographies

Six fichiers WebP locaux dans `frontend/public/images/hero/`, environ 52 à 422 Ko.
Hero prioritaire, destinations différées, dimensions réservées. Aucune dépendance
de production ajoutée. Sources et adaptations dans
[LICENCES.md](../frontend/public/images/LICENCES.md).

| Sujet | Auteur Commons | Licence |
| --- | --- | --- |
| Plateau, Abidjan | ព្រះមហាក្សត្ររាជ | CC0 |
| Mairie de Yamoussoukro | Koume marcel | CC0 |
| Bouaké | Yolande N’zi | CC0 |
| Port de San-Pédro | Dadrik | CC0 |
| Mont Korhogo | Yaomathurin | CC BY-SA 4.0 |
| Grand-Bassam, 2018 | Kateregga1 | CC BY-SA 4.0 |

Crédits CC BY-SA visibles sous les destinations. La conversion conserve cette
licence. Le téléchargement de l’original de Grand-Bassam recevait HTTP 429,
la miniature autorisée de 500 pixels a été obtenue et convertie sans agrandissement.

## Tests et preuves

- 98 tests frontend réussis dans 17 fichiers. Assertion du chemin de la deuxième
  image du carrousel adaptée. Compilation Angular et postbuild réussis.
- Parcours Chrome/Playwright réel sur API ivoirienne, six profils et 18 vues
  authentifiées, connexions/reconnexions, création, réservation, paiement de
  2 500 FCFA, confirmation, annulation et remboursement réussis. Heure ivoirienne
  vérifiée depuis Europe/Brussels. Zéro erreur console inattendue, 23 captures.
- Accueil contrôlé à 320/360/375/390/430/768/1024/1280/1440/1920/2560 pixels.
  Aucun débordement horizontal ni fichier image manquant. Six destinations et
  cinq agences vérifiées. Menu mobile et fermeture Échap vérifiés.
- Axe à 375 et 1440 pixels. Contrastes FCFA et horaires d’agence corrigés après
  détection. Rapports et journaux ignorés dans `.local-validation/premium/`.
  Comparaisons sélectionnées dans `docs/images/premium/`.

Le backend est conservé et sa validation complète relève de la CI finale.
Le parcours local choisit un jour libre supplémentaire pour préserver les trajets
créés par les précédentes validations. Base métier historique préservée.

## Limites et reprise

La matrice détaillée de onze largeurs concerne l’accueil. Les espaces authentifiés
sont contrôlés à 375/768/1440 pixels par le parcours existant. Une vérification
exhaustive de chaque dialogue/tableau à onze largeurs reste à compléter. Les
contrôles axe ne constituent pas une certification WCAG complète. LCP, CLS, INP
et score Lighthouse de production ne sont pas mesurés sur le serveur de développement.

Skills UI UX Pro Max, Angular, Frontend Design et Playwright absents du catalogue.
Pratiques appliquées directement, sans installation de Skill. Services existants
sur 4200/8080 et PostgreSQL ivoirien sur 5545. Contrôle avec `demo.ps1 Status`,
compilation séquentielle avec `compile-all.ps1`. Les parcours consomment les
scénarios fictifs et s’exécutent exclusivement sur la démonstration isolée.
