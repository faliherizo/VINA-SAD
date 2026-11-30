# ADR-0166 — Prise en charge SAD indépendante de la télésurveillance

- **Statut** : Accepté, en cours de réalisation (US-565).
- **Date** : 2026-11-30
- **Exigences** : addenda no 1, réponse 14 (télésurveillance et objets connectés hors périmètre); Contrat 13.03 d)
  (un module désactivé à la demande de l'établissement n'est pas un retrait de fonctionnalité, réponse 4); critères
  2.7, 4.2, 4.8, 5.6, 5.12, 19.13, qui reposent sur la prise en charge
- **S'appuie sur** : ADR-0005 (catalogue de modules, garde par paquet), ADR-0007 (permissions déclarées par les
  modules, portée d'équipe), ADR-0044 (transferts de charge), ADR-0128 (import de démarrage), ADR-0155 (écriture
  réservée aux usagers inscrits)
- **Migration** : Liquibase 204

## Contexte et problème

La plateforme est née de la télésurveillance. Le SAD s'est construit sur ses fondations, si bien que :

1. L'**épisode de suivi** (`EpisodeSuivi`) porte l'équipe responsable de l'usager. Cette équipe fonde la **portée
   d'équipe** du dossier (`PorteeDuDossier`) : notes, plans, signatures, pièces jointes, chronologie, messages. Or
   l'épisode **exige un protocole de télésurveillance** (`OuvertureEpisode` : « toujours rattaché à un protocole »).
2. Le module `telesurveillance` possède à la fois ce qui relève de la télésurveillance (mesures, protocoles, alertes,
   cohortes, file des alertes) et ce qui relève de toute prise en charge (épisodes, tâches, import de démarrage).
   `dossier-sante`, `communication` et `espace-usager` en dépendent; `rapports` dépend d'`objets-connectes`;
   `terrain` dépend de `dossier-sante`.

Désactiver la télésurveillance, que l'addenda retire du périmètre, couperait donc le dossier, les plans, la tournée et
les rapports. Pour les deux établissements de l'appel d'offres, il fallait l'activer sans l'offrir.

## Options considérées

1. **Découpler** : la prise en charge devient un module à part, sans protocole obligatoire; la télésurveillance
   s'appuie sur elle et redevient facultative. **Retenue** (choix de l'utilisateur, 2026-11-30).
2. Corriger seulement les dépendances du catalogue (rapports et communication). **Écartée** : la télésurveillance
   reste obligatoire pour le dossier, et l'épisode exige toujours un protocole que le SAD n'a pas.
3. Garder la structure et déclarer la télésurveillance « incluse, non exigée ». **Écartée** : un établissement ne peut
   toujours pas la désactiver sans perdre le dossier; des données de santé non demandées restent collectables.

## Décision

1. **Protocole facultatif.** L'ouverture d'un épisode porte un `ProtocoleDuSuivi` (code et version) **facultatif**.
   Un épisode sans protocole est une **prise en charge** : un usager, une équipe responsable, des états et leur
   historique. Il ne produit aucune occurrence attendue. Avec un protocole, c'est un télésuivi, comme avant.
   L'invariant d'un seul épisode actif par usager est conservé.
2. **Nouveau module `prise-en-charge`** (non socle), qui dépend d'`usager` et de `questionnaires`. Il possède les
   contextes `suivi`, `tache` et `demarrage`, ainsi que les permissions `suivis.gerer`, `suivis.inscrire`,
   `suivis.reattribuer`, `taches.consulter`, `taches.gerer`, `taches.compter` et `demarrage.importer`. Il porte aussi
   le paramètre de motif de réassignation des tâches (critères 2.7, 5.5).
3. **`telesurveillance` réduit** à `mesure`, `protocole`, `alerte`, `cohorte` et `tableaubord`, et dépend de
   `prise-en-charge`. Ouvrir un épisode **avec** protocole exige en plus la télésurveillance active (garde explicite).
4. **Dépendances corrigées** : `dossier-sante` et `communication` dépendent de `prise-en-charge`; `rapports` dépend
   de `prise-en-charge`, et chaque type de rapport propre à la télésurveillance (adhésion, alertes) ou au parc
   d'appareils déclare son module : il n'est offert que si ce module est actif. `espace-usager` et
   `objets-connectes` restent sur `telesurveillance`.
5. **Migration 204**, sans perte et dans la même transaction :
   - toute activation de `telesurveillance` reçoit son activation `prise-en-charge`, aux mêmes dates;
   - les permissions déplacées (`telesurveillance.X` → `prise-en-charge.X`) sont renommées partout où elles sont
     stockées : rôles, versions de rôles, incompatibilités, transitions des cycles de vie;
   - le paramètre et les réglages déplacés changent de module;
   - les colonnes du protocole de l'épisode deviennent facultatives.
   Un établissement qui avait la télésurveillance la garde : rien ne change pour lui.

## Conséquences

- La télésurveillance et les objets connectés se **désactivent** sans toucher au SAD. Les deux établissements de
  l'appel d'offres peuvent les laisser inactifs.
- Les lectures du dossier qui montrent mesures, protocole ou alertes les montrent **s'il y en a** : un épisode sans
  protocole n'en a pas.
- Les clés de permission changent (`prise-en-charge.taches.gerer`, etc.). Interface, essais, rôles de départ et
  libellés sont mis à jour dans le même changement.
- Un essai d'architecture vérifie qu'aucun module du SAD ne dépend, directement ou non, de `telesurveillance` ni
  d'`objets-connectes`.

## Preuves

À compléter à la fin de US-565 : essais du domaine (épisode sans protocole), essais d'application (garde du
protocole), essai d'architecture des dépendances, migration 204 éprouvée sur PostgreSQL réel, e2e d'un établissement
sans télésurveillance (dossier, plans, tâches, tournée, rapports).
