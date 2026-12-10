# ADR-0204 — Espace de super-administration de l'établissement : ses modules, son soutien P1 à P4, ses comptes

- **Statut** : Accepté
- **Date** : 2026-12-09
- **Exigences** : demande de l'utilisateur du 2026-12-09 (« espace superadmin du tenant : gérer les modules, les
  demandes P1 … P4 des supports utilisateurs »); Devis 14.1 et 14.2 (demandes de soutien, priorités P1 à P4);
  critère 1.2 (configuration sans développement); addenda no 1, réponse 39 (chaque établissement a son paramétrage);
  WCAG 2.2 AA / SGQRI 008 3.0
- **S'appuie sur** : US-104 (modules par établissement), ADR-0005 (catalogue et garde des modules), ADR-0105
  (billetterie du soutien), ADR-0167 (fonctionnalités retirables, espace de l'exploitation), DYN-04 (rôles
  dynamiques)
- **Revient sur** : la règle de US-104 « seule l'exploitation de la plateforme active les modules »
- **Migration** : aucune

## Contexte et problème

L'« espace super-administrateur des tenants » d'ADR-0167 est l'espace de l'**exploitation** de la plateforme : il
traverse les établissements. L'utilisateur a précisé (2026-12-09) qu'il veut en plus un espace **propre à chaque
établissement**, tenu par son administration, qui active et désactive les modules de l'établissement, ouvre et
suit ses demandes de soutien par priorité P1 à P4, et gère ses comptes; l'exploitation garde son espace.

Les demandes de soutien (ADR-0105) et les comptes (US-102) étaient déjà ouverts à l'administration de
l'établissement, sur deux écrans séparés. L'activation des modules, elle, était réservée au rôle codé
`ROLE_TS_SUPER_ADMIN` : l'établissement ne pouvait rien y faire.

Les niveaux N1 à N4 évoqués dans la demande ne figurent dans aucune exigence du dossier (Devis, Contrat, addenda) :
seules les priorités P1 à P4 (Contrat 10.19.01) y sont définies. Ils ne sont pas inventés ici.

## Options envisagées

1. **Ouvrir les adresses de l'exploitation à l'administration de l'établissement** (`/api/exploitation/etablissements/{code}/modules`)
   en vérifiant que le code est le sien. Rejetée : l'adresse porterait un code d'établissement saisi, dont la
   vérification serait la seule barrière, et la porte du transport `/api/exploitation/**` cesserait d'être réservée
   à l'exploitation.
2. **Un nouveau rôle codé** `ROLE_TS_SUPER_ADMIN_ETABLISSEMENT`. Rejetée : un rôle de plus à répercuter dans la
   fédération, les licences, les modèles et la navigation, alors que DYN-04 permet déjà de composer un rôle
   personnalisé à partir de permissions.
3. **Une permission `plateforme.modules.activer`, accordée par défaut au rôle « Administration de l'établissement »**,
   des adresses sans code (`/api/etablissement/modules`) où l'établissement est celui du contexte, et un écran qui
   réunit modules, soutien et comptes (retenue).

## Décision

- **Permission** `plateforme.modules.activer`, déclarée par le module `plateforme` et accordée au modèle de rôle
  `ROLE_TS_ADMINISTRATION`; un rôle personnalisé peut la porter (DYN-04).
- **Cas d'utilisation** : `GererLesModulesDuTenant.listerLesMiens`, `activerLeMien`, `desactiverLeMien` — même domaine
  que l'exploitation (`ModulesDuTenant` garde le socle, les dépendances et les dates), même acte journalisé
  (`ADMINISTRER_LES_MODULES`), établissement tiré du contexte. `ConsulterLeCatalogue.libellesPourMonEtablissement`
  ne rend que la clé et le nom traduit de chaque module en vigueur, jamais ses permissions ni ses réglages.
- **Adresses** : `GET /api/etablissement/modules`, `GET /api/etablissement/modules/libelles`,
  `POST /api/etablissement/modules/{cle}/activation` et `/desactivation`. Les adresses de l'exploitation restent
  fermées à l'établissement.
- **Écran** `/super-administration` (menu Administration, en tête) : demandes de soutien en cours comptées par
  priorité **attribuée par le soutien**, qui fait foi (une demande pas encore qualifiée est « à qualifier », quelle
  que soit la gravité déclarée; une demande fermée ne compte plus), lien vers les demandes; comptes actifs et
  verrouillés, lien vers leur gestion; modules avec leur état, ce qu'ils requièrent, activation et désactivation
  confirmée. Cibles de 44 px, aucune règle recopiée : le refus du serveur s'affiche tel quel.
- **Réglages d'un module et fonctionnalités retirables** (ADR-0167) : restent à l'exploitation.

## Conséquences

- Positives : l'établissement règle lui-même ce qu'il offre à son personnel, sans livraison ni demande à
  l'exploitation; les mêmes règles de domaine s'appliquent quel que soit l'auteur, et chaque bascule est journalisée
  au nom de qui l'a faite.
- Négatives : l'activation d'un module n'est plus seulement l'objet du contrat; l'exploitation le lit au journal
  (`ADMINISTRER_LES_MODULES`) et dans sa vue des modules de l'établissement, mais aucune facturation ne s'en déduit
  automatiquement. Un module que l'exploitation a retiré peut être réactivé par l'établissement : si le contrat doit
  borner ce que l'établissement peut activer, une « offre contractuelle » par établissement sera à ajouter (non
  demandée à ce jour).
- Vérification : `ModulesDuTenantApplicationTest` (« ADR-0204 », 4 essais), `CatalogueDesModulesApplicationTest`
  (libellés pour l'établissement), `ModulesDesEtablissementsSurPostgresTest.parLEtablissementLuiMeme` (PostgreSQL
  réel, HTTP : voisin intact, socle et dépendances refusés, intervenant et pilote refusés),
  `super-administration.spec.ts` (Karma, 9 essais), scénario e2e `super-administration.spec.ts` (cas SA-1 à SA-8,
  données `donnees/super-administration.json`, axe-core et quatre largeurs), contrôles de mise en page de
  `ecrans-de-la-navigation.ts`, campagne OVH (OVH-A-1 et OVH-A-4 à rejouer après déploiement).
