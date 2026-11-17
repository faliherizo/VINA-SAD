# 8. Exigences de la plateforme dynamique (MANDAT)

> Source : mandat du 2026-11-16 — « tout doit être dynamique, pas de paramètre statique, pas de
> référence d'objet/table statique; les select box et lookups sont gérés depuis l'espace admin du
> tenant; les tenants sont gérés depuis l'espace super-admin avec leurs modules activables /
> désactivables par tenant ».
> Ces exigences valent pour la solution entière, quel que soit le contenu du Devis.

## 8.1 Définitions

| Terme | Définition |
|---|---|
| **Plateforme** | L'instance exploitée par le fournisseur. Un seul déploiement sert tous les tenants. |
| **Tenant** (locataire) | Un établissement client lié par un contrat (ex. Santé Québec Gaspésie = lot 1). Toutes ses données sont cloisonnées. |
| **Super-administrateur** | Exploitant de la plateforme. Gère tenants, modules, modèles. **N'accède à aucune donnée de santé.** |
| **Administrateur du tenant** | Personne de l'établissement. Gère comptes, rôles, référentiels, paramètres, formulaires, workflows **de son tenant seulement**. |
| **Module** | Ensemble cohérent de fonctions (écrans + API + référentiels + permissions) déclaré par le code et activable par tenant. |
| **Capacité** | Ce que le logiciel sait faire : une permission ou un attribut sémantique. Seules les capacités existent dans le code. |
| **Référentiel** | Liste de valeurs administrable (type d'intervention, profession, motif de refus…). Remplace toute énumération métier. |
| **Attribut sémantique** | Propriété typée d'une valeur de référentiel sur laquelle le code s'appuie (ex. `est_terminal`, `requiert_cosignature`). Le code lit l'attribut, jamais le code de la valeur. |
| **Modèle** (gabarit) | Jeu de référentiels, rôles, formulaires et workflows préparé par le super-admin, copié dans un tenant à son ouverture. |

## 8.2 Ce qui peut rester dans le code — et ce qui ne le peut pas

| Reste dans le code (capacité) | Ne reste **jamais** dans le code (donnée) |
|---|---|
| Clés de permissions (`intervention.documenter`) déclarées par un module | Rôles et leur composition |
| Clés de modules et leurs dépendances | Activation d'un module pour un tenant |
| Types de référentiels et le **schéma** de leurs attributs sémantiques | Valeurs, libellés, ordre, couleurs, codes externes |
| Types de paramètres (type, bornes, défaut technique) | Valeur d'un paramètre pour un tenant |
| Moteurs (formulaire, workflow, règles, notification) | Définitions de formulaires, workflows, règles, gabarits de messages |
| Protocoles techniques (MQTT, ZCL, TOTP…) | Appareils, modèles d'appareils commercialisés |
| Chaînes d'interface (fichiers de traduction i18n) | Libellés métier (stockés par valeur de référentiel, par langue) |

Règle de décision : **si un administrateur d'établissement pourrait raisonnablement vouloir la changer
sans livraison logicielle, c'est une donnée.** Voir [ADR-0004](../05_gouvernance/adr/ADR-0004-attributs-semantiques-plutot-que-codes.md).

## 8.3 Exigences — espace super-administrateur

| ID | Exigence | Critère d'acceptation | Story |
|---|---|---|---|
| DYN-SA-01 | Inscrire un tenant : code immuable, nom, région d'hébergement (référentiel plateforme), contrat (lot, dates, options), contacts | Le code n'est plus modifiable après inscription; le nom l'est | US-101 |
| DYN-SA-02 | Cycle de vie du tenant : `en préparation → actif → suspendu → en clôture → clôturé` (workflow plateforme) | Suspendu : aucune session ne s'ouvre, données intactes; en clôture : export puis destruction pilotés (US-304, US-305) | US-101 |
| DYN-SA-03 | Ouvrir le premier compte administrateur d'un tenant | Le super-admin ne peut se donner aucun rôle dans le tenant | US-102 |
| DYN-SA-04 | Consulter le catalogue des modules (version, dépendances, permissions, référentiels fournis) | Le catalogue est produit par le code au démarrage, jamais saisi | US-103 |
| DYN-SA-05 | Activer / désactiver un module par tenant, avec date d'effet et configuration validée par schéma | Dépendances vérifiées (activer `sad-terrain` exige `sad-planification`); désactiver un module dont dépend un module actif est refusé avec message explicite | US-104 |
| DYN-SA-06 | Désactivation sans perte : écrans masqués, API refusées (erreur typée `ModuleInactif`), données conservées et exportables | Test : désactiver puis réactiver restitue les données à l'identique | US-104 |
| DYN-SA-07 | Gérer les **modèles** (jeux de référentiels, rôles, formulaires, workflows) et les appliquer à un tenant | Application idempotente; le tenant peut ensuite diverger librement | US-106 |
| DYN-SA-08 | Plafonds de licences par tenant (selon bons de commande) et suivi de consommation | Alerte à un seuil paramétrable; aucune création de compte au-delà du plafond sans dérogation tracée | US-107 |
| DYN-SA-09 | Journal plateforme de toutes les actions du super-admin | Consultable par le tenant concerné pour les actions qui le visent | US-301 |
| DYN-SA-10 | Aucune donnée de santé visible depuis l'espace super-admin | Test d'architecture : aucun cas d'utilisation clinique n'accepte la permission plateforme | US-101 |

## 8.4 Exigences — espace administrateur du tenant

| ID | Exigence | Critère d'acceptation | Story |
|---|---|---|---|
| DYN-TA-01 | Gérer les valeurs de tout référentiel des modules actifs : ajouter, renommer (fr/en), réordonner, désactiver, dates de validité, attributs sémantiques, code externe (I-CLSC, SNOMED…) | Une valeur utilisée ne peut être supprimée, seulement désactivée; la désactivation la retire des listes de saisie mais pas de l'affichage historique | US-202 |
| DYN-TA-02 | Référentiels hiérarchiques (ex. catégorie → sous-catégorie) et dépendants (liste filtrée par une autre valeur) | Le composant de sélection filtre selon le parent choisi | US-202 |
| DYN-TA-03 | Importer / exporter un référentiel (CSV UTF-8) avec rapport d'erreurs ligne à ligne | Import en simulation (aperçu) avant application | US-202 |
| DYN-TA-04 | Toute select box, liste déroulante, autocomplétion, filtre, pastille de statut de l'interface est alimentée par l'API référentiel | Test automatisé : aucun `<option value=` littéral ni tableau constant de valeurs métier dans `src/app` | US-203 |
| DYN-TA-05 | Créer des rôles = ensembles de permissions des modules actifs, avec portée (tenant, territoire, équipe, relation de soins) | Un rôle ne peut contenir une permission d'un module inactif; la désactivation d'un module suspend les permissions concernées | US-204 |
| DYN-TA-06 | Paramètres typés (délai de verrouillage d'une note, fuseau, avance des rappels, seuils d'attente…) | Valeur validée contre le type et les bornes déclarés; historique des changements | US-205 |
| DYN-TA-07 | Structure organisationnelle (installations, territoires, équipes, points de service) hiérarchique et datée | Aucune liste d'équipes en dur; affectations datées | US-206 |
| DYN-TA-08 | Formulaires et workflows versionnés publiables par le tenant | Voir US-207, US-208 | US-207, US-208 |
| DYN-TA-09 | Gabarits de notifications et règles d'envoi | Destinataires désignés par rôle ou relation, jamais par compte codé | US-209 |

## 8.5 Exigences techniques transverses

| ID | Exigence | Vérification automatisée |
|---|---|---|
| DYN-TX-01 | Aucune énumération Java métier dans `domain/`; seuls des types de capacités | Test ArchUnit : liste blanche d'énumérations techniques autorisées, toute autre échoue |
| DYN-TX-02 | Aucune contrainte `CHECK (... IN (...))` ni colonne `varchar` contenant un code métier : clé étrangère vers `valeur_referentiel` | Test de schéma (requête sur `information_schema`) |
| DYN-TX-03 | Aucune donnée de référence en migration Liquibase; seul le **schéma** y est | Revue + test : les changelogs ne contiennent aucun `insert` hors table `module_catalogue` vide |
| DYN-TX-04 | Navigation calculée par le serveur (`GET /api/moi/navigation`) | Test E2E : désactiver un module retire son entrée de menu et son URL renvoie la page « module indisponible » |
| DYN-TX-05 | Chaque requête porte le tenant issu de la **session** (jamais d'un paramètre) et la base l'applique (RLS PostgreSQL) en défense en profondeur | Test d'intégration Testcontainers : une requête sans tenant positionné ne lit rien |
| DYN-TX-06 | Cache des référentiels par tenant, invalidé à la publication | Test : une valeur ajoutée est visible au prochain chargement sans redémarrage |
| DYN-TX-07 | Accessibilité SGQRI 008 3.0 / WCAG 2.2 AA de tous les nouveaux écrans, axe-core sans violation dans chaque état, 4 largeurs, sans chevauchement | E2E Playwright existants étendus |
