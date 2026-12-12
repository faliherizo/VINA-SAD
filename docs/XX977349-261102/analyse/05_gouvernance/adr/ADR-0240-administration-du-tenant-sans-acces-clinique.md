# ADR-0240 — L'administration de l'établissement détient toute l'administration, et rien du périmètre clinique

- **Statut** : Accepté
- **Date** : 2026-12-12
- **Story** : US-635 (d) — correction signalée le 2026-12-12
- **S'appuie sur** : ADR-0007 (rôles dynamiques composés de permissions), ADR-0082 (séparation des tâches), ADR-0237
  (paires de base), ADR-0181 et US-579 (espace « Administration » par familles)
- **Migrations** : aucune — les rôles de départ se réalignent sur leur modèle à la lecture
  (`ChargementDesRoles.alignerSurLesModeles`), dans chaque établissement déjà semé, OVH compris

## Contexte et problème

L'utilisatrice signale que le compte d'administration d'un établissement est « dans certains cas » refusé sur
l'administration. Le relevé sur OVH (compte `admin.capitale`, lecture seule) et l'inventaire du code le confirment :
la page « Administration » range 33 écrans en familles, mais le rôle de départ « Administration de l'établissement »
ne pouvait en ouvrir que 27. Six réglages restaient au seul pilotage clinique, et la garde répondait « Écran non
accessible » :

| Écran | Permissions manquantes |
|---|---|
| `/organisation` (territoires, points de service, équipes) | `organisation.organisation.consulter`, `.gerer`, `organisation.points-de-service.consulter` |
| `/horaire-des-rappels` | `telesurveillance.rappels.consulter`, `.regler` |
| `/questionnaires` (formulaires, gabarits de notes) | `questionnaires.questionnaires.consulter`, `.configurer`, `questionnaires.versions.retirer` |
| `/protocoles` | `telesurveillance.protocoles.consulter`, `.configurer` |
| `/parametrage/types-de-plan` | `dossier-sante.plans.configurer`; l'écran était gardé par la **consultation** des plans |
| `/interfaces` (suivi technique des flux) | `interfaces.suivi.consulter`, `interfaces.messages.reprendre` |

Sur un écran qu'il ouvrait, `/partenaires`, la lecture des territoires recevait un 403 silencieux (le champ devenait un
texte libre). Les formats d'import des factures (`/formats-de-factures`, `facturation.formats.administrer`), réglage
pur, lui étaient aussi refusés.

À l'inverse, l'utilisatrice exige que l'administration n'atteigne jamais une donnée clinique ni le périmètre clinique
d'un utilisateur. Aucune permission clinique n'était tenue, mais deux voies l'auraient ouverte si l'on avait accordé
les écrans tels quels : la garde de `/parametrage/types-de-plan` (consultation des plans, qui ouvre le plan de chaque
usager) et la lecture du contenu d'un message d'interface (qui nomme des usagers).

## Options considérées

1. **Accorder à l'administration toutes les permissions des écrans de la page « Administration »**, y compris la
   consultation des plans et la lecture des messages d'interface. Rejetée : ouvre des dossiers.
2. **Retirer de la page « Administration » les écrans qui ne lui reviennent pas.** Rejetée : l'exigence est que
   l'administration tienne toute l'administration; la structure, les formulaires et les protocoles sont du paramétrage.
3. **Classer chaque permission (administration, périmètre clinique, autre), accorder au modèle de l'administration
   exactement la classe « administration », et séparer la configuration de la lecture là où un écran les mêlait
   (retenue).**

## Décision

- **Classement exécutable** (`AdministrationDuTenantTest`) : chaque permission composable est classée une fois. Le
  modèle « Administration de l'établissement » est exactement la classe « administration » plus les deux permissions
  communes (`identite.profil.modifier`, `plateforme.billetterie.demander`); il ne contient aucune permission du
  périmètre clinique. Une permission nouvelle fait échouer la construction tant qu'elle n'est pas classée.
- **Permissions ajoutées au modèle** : celles du tableau ci-dessus, et `facturation.formats.administrer`. Chaque
  vérification `exigerPermission` qui les cite nomme désormais aussi `ROLE_TS_ADMINISTRATION`
  (`PermissionsDesModelesTest`), et les écrans correspondants l'ajoutent à leurs rôles (`NavigationParPermissionTest`).
- **Configuration séparée de la lecture** :
  - `/parametrage/types-de-plan` devient un écran du plan de navigation, ouvert par `dossier-sante.plans.configurer`;
    la liste des types se lit sous cette permission ou sous la consultation (`ConsulterLesPlansDIntervention.types`).
    La lecture d'un plan d'usager exige toujours la consultation.
  - `/interfaces` : l'administration suit les flux et reprend un message; « Lire le contenu » n'est offert qu'avec
    `interfaces.messages.lire`, que l'administration n'a pas (et que le serveur exige toujours).
  - La simulation d'un protocole rend ses décomptes à quiconque configure; l'échantillon d'explications, qui cite des
    valeurs mesurées et leur instant, n'est rendu qu'à qui lit les alertes (`telesurveillance.alertes.consulter`).
- **Accueil** : l'administration voit sa carte « Administration de l'établissement », non la carte du pilotage que
  ses nouveaux réglages auraient fait paraître.

## Séparation des tâches

Les paires de base (ADR-0237) sont `identite.roles.administrer` / `rapports.donnees.extraire` et
`identite.comptes.gerer` / `dossier-sante.dossier.consigner`. L'administration détient le premier membre de chacune,
jamais le second : l'extraction et la consignation au dossier sont classées « périmètre clinique ».
`AdministrationDuTenantTest.separationDesTaches` le vérifie à chaque construction, et la vérification d'ADR-0082 reste
appliquée à toute attribution.

## Conséquences

- Plus aucun écran de la page « Administration » n'est refusé à l'administration; aucune lecture clinique ne lui est
  servie (`AdministrationDuTenantHttpTest` : 57 lectures d'administration servies, 26 lectures cliniques refusées
  en 403; e2e `administration-du-tenant.spec.ts`).
- Les établissements existants, dont la démonstration OVH, reçoivent les permissions au premier chargement de leurs
  rôles après le déploiement : le modèle codé fait foi pour un rôle de départ. Aucun changeset Liquibase n'est requis.
- Le pilotage garde tout ce qu'il avait; il reçoit aussi l'entrée « Types et gabarits de plan » au menu.
- **Exposition résiduelle, signalée** : trois fonctions de garde des données restent à l'administration, parce qu'elles
  lui reviennent par contrat et ne présentent aucun dossier à l'écran : l'export complet de l'établissement
  (FONC-S03, `plateforme.donnees.exporter`), la relecture d'un paquet d'archive (ADR-0092,
  `conservation.archives.consulter`) et l'import de démarrage (ADR-0128). L'export et l'archive sont chiffrés pour la
  clé du destinataire lorsque l'établissement en a enregistré une (ADR-0083); sans clé, le paquet remis est en clair.
  Exiger la clé du destinataire pour l'administration est une décision de l'organisme, laissée ouverte.
- L'écran de rattachement des usagers (`usager.rattachements.gerer`) nomme les usagers pour leur donner un territoire
  et un programme : donnée administrative, sans renseignement clinique.
