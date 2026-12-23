# Problèmes et solutions

## Départ identique à la destination

Un trajet entre deux lieux identiques ne décrit aucun déplacement. La validation refuse cette combinaison. Pour le démontrer, utiliser deux fois le même lieu. [db91cec](https://github.com/Zoom225/GestionTransport-Multiple/commit/db91cec341b92ea3a0a51cd6a15be8b97d8ce9e7)

## Décalage de date

Une date sans heure doit garder le jour retenu en Côte d’Ivoire. Le correctif conserve ce jour. Le test [0316fc6](https://github.com/Zoom225/GestionTransport-Multiple/commit/0316fc6e315cd36deb3dd196ce402552c0afcdf7) illustre le contrôle depuis un autre fuseau. [be4708f](https://github.com/Zoom225/GestionTransport-Multiple/commit/be4708f8ca4ddd8c13e9322e339ee287b3d5df29)

## Ancien point de rendez-vous

Après un changement de commune, un test pouvait lire le lieu avant sa remise à zéro. Il attend désormais la fin de cette mise à jour. [9aa87d7](https://github.com/Zoom225/GestionTransport-Multiple/commit/9aa87d773005f7b3826c938ed8b061aa67e9f0ec)

## Données de démonstration

La préparation des quatre voyageurs utilise une base isolée pour éviter de modifier les données de travail. Vérifier la cible avant de préparer la démonstration. [43c8107](https://github.com/Zoom225/GestionTransport-Multiple/commit/43c8107c3aa3fd5c2d89a9d5570305a5d08af00f)

[Retour au journal](journal-de-developpement.md)
