# ADR-0197 — Accès au dossier limité au territoire : réglage d'établissement éteint par défaut, en plus de l'équipe

- **Statut** : Accepté — intégré (US-600)
- **Date** : 2026-12-07
- **Exigences** : Devis 1.3 (paramétrage par territoire), 18.8 (moindre privilège); QR-06, question 5 de la lettre
  de l'addenda 2 (« l'accès d'un intervenant au dossier doit-il être limité à son territoire, en plus de son
  équipe? »)
- **S'appuie sur** : ADR-0007 (rôles et portée d'équipe, FONC-T01), ADR-0024 (territoires, unités, ports d'attache),
  DYN-05 (paramètres datés de l'établissement), C-2026-006 / ADR-0155 (portée du dossier à l'écriture)
- **Remplace** : la règle AD-05 « le territoire n'ouvre ni ne ferme l'accès », qui devient la valeur par défaut du
  réglage

## Contexte et problème

La portée d'équipe borne déjà tout le dossier : une personne qui tient la consultation d'un rôle limité à l'équipe ne
lit que les usagers dont l'épisode ouvert relève de l'une de ses équipes actives (`PorteeDuDossier`). Le territoire,
lui, n'est qu'un axe de répartition (charge des territoires, paramètres locaux) : la question QR-06 reste sans
réponse de l'organisme, et la lettre de l'addenda 2 la repose (question 5). Les deux réponses sont défendables : un
CISSS peut vouloir qu'une équipe qui déborde sur un territoire voisin n'en lise pas les dossiers, un autre jugera que
l'équipe suffit et qu'une barrière de plus retarderait les remplacements.

## Options envisagées

1. **Attendre la réponse** à QR-06 — l'exigence reste non conforme, et la réponse peut différer d'un établissement
   à l'autre.
2. **Limiter toujours** au territoire — tranche à la place de l'organisme et ferme, le jour de la livraison, des
   dossiers que les équipes lisent aujourd'hui.
3. **Un réglage de l'établissement, éteint par défaut**, qui s'ajoute à la portée d'équipe — **retenue**.
4. Un rôle ou une permission de plus (« lire hors territoire ») — multiplie les rôles à tenir, et le droit d'équipe
   déjà donné ne dirait plus ce qu'il ouvre.

## Décision

- **Réglage** : paramètre booléen `accesAuDossierLimiteAuTerritoire` du module « usager », éteint par défaut, daté
  comme tout paramètre d'établissement (DYN-05) — il vaut dès sa date d'effet, sans redémarrage, et son historique
  dit qui l'a allumé et quand. Il vaut pour tout l'établissement : il ne se surcharge ni par territoire ni par unité.
- **Règle du domaine** (`LimitationAuTerritoire`, pure) : allumée, elle admet l'usager qui réside dans l'un des
  territoires de la personne; elle admet aussi l'**usager sans territoire**, que l'équipe qui le suit doit pouvoir
  lire (les usagers inscrits avant le rattachement n'en ont pas); elle refuse tout usager rattaché à la personne que
  **rien ne situe**, en disant quoi corriger.
- **Territoires de la personne** : celui de son port d'attache et ceux des points de service de ses équipes actives
  (`BorneTerritorialeParReglage`). Une équipe désactivée cesse aussitôt d'ouvrir son territoire.
- **Où elle s'applique** : dans `PorteeDuDossier.exiger`, **après** la portée d'équipe et seulement pour une
  permission tenue d'un rôle limité à l'équipe — c'est le passage obligé de toutes les lectures et écritures du
  dossier (santé, chronologie, notes, messagerie, appels, éducation, synthèses). L'usager lui-même, le proche
  consenti et les rôles qui s'exercent sur tout l'établissement ne sont pas bornés.
- **Port** : `BorneTerritorialeDuDossier` (couche application), une seule implémentation par réglage; le choix ne
  se fait pas par condition dans le code métier.

## Conséquences

- Positives : QR-06 n'est plus bloquante — chaque établissement choisit, et la valeur par défaut ne change rien à ce
  qui est livré; le refus est dit en clair (« cet usager réside hors de vos territoires »), en français et en
  anglais; éteint, le réglage ne coûte qu'une lecture de paramètre.
- Négatives : allumé, il coûte par lecture du dossier un port d'attache, les équipes de la personne et le
  rattachement de l'usager — trois lectures indexées. Les **listes** (cohorte, file des alertes) restent filtrées par
  équipe seulement : un usager hors territoire peut y paraître, et son dossier se refuse à l'ouverture. Filtrer les
  listes en base demande d'étendre `PorteeDeLecture` au territoire; c'est un lot distinct si l'organisme allume le
  réglage.
- Essais : `LimitationAuTerritoireTest` (domaine), `BorneTerritorialeParReglageTest` et `PorteeDuDossierTest`
  (application), BDD US-600 CE-01 à CE-08 sur PostgreSQL (`acces-au-dossier-limite-au-territoire.feature`).
