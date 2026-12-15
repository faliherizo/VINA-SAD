# 10 — Exécution de la vague 4 (2026-12-15)

Télésoin branché à VHP comme module `SAD` sur la démonstration OVH (ADR-0271), avec l'accord du 2026-12-12.
Branche : `us-639-vague-4`. Version de Télésoin sur l'hôte : `0.0.0-develop.8e9133dbc293`.

**Résultat : vague verte.** VHP ouvre et ferme l'accès de `CISSS-DEMO` à Télésoin, y compris pour une session déjà
ouverte. Les autres établissements de la démonstration ne dépendent pas de VHP.

## 1. Ce qui a changé sur l'hôte

| Élément | Changement | Retour arrière |
|---|---|---|
| `~/telesoin/surcharge.yml` | Copie de `docker-compose.vague-4-telesoin.yml`, empilée par `ovh.mjs` à chaque livraison | Le retirer et recréer `api` débranche VHP |
| `~/telesoin/.env` | `VHP_DOMAINE_TENANTS`, `VHP_EMETTEUR`, `TELESOIN_VHP_RATTACHEMENTS` (un seul établissement : `CISSS-DEMO`) | `.env.avant-us639` |
| Royaume `vhp` | Client `vhp-sad-web` : revendications `amr` et `preferred_username` (G-4) | `vhp-realm-ovh.json.avant-vague-4`, sauvegarde Keycloak du script |
| Télésoin | Établissement `CISSS-DEMO`, administrateur `admin-tenant`, fournisseur `realms/vhp` avec MFA exigée, par `deposer-les-royaumes.sh declarer-le-cisss-de-demonstration` | Désactiver l'établissement à l'écran d'exploitation |
| VHP | Manifeste 0.1.0 enregistré; module `SAD` **actif** pour `cisss-demo` | `module-d-un-locataire.py … SAD inactif` |

## 2. Second facteur : suspension prolongée

La création de l'établissement a d'abord été refusée (403, `second-facteur-a-enroler`) : la suspension datée de
l'ADR-0168 était échue depuis le 2026-12-13, et le compte d'exploitation ne pouvait plus agir. Sur décision de
l'utilisateur du 2026-12-15, `TELESOIN_SECOND_FACTEUR_SUSPENDU_JUSQUA=2026-12-22` (copie : `.env.avant-prolongation-2fa`).

Jusqu'au 22 décembre inclus, les comptes privilégiés de ce serveur public, aux données fictives, s'ouvrent donc avec
leur seul mot de passe. L'obligation revient d'elle-même à minuit. La connexion par VHP, elle, exige toujours le code.

## 3. Contrôles

Parcours réel de `admin-tenant` (`eprouver-l-acces-sad.py` : Télésoin, mot de passe et code à usage unique chez
Keycloak, retour), après l'expiration de la minute de cache :

| Module `SAD` | Connexion | Session déjà ouverte (`/api/etablissement/modules`, `/api/administration/comptes`) |
|---|---|---|
| inactif (avant toute activation) | refusée, `module-vhp-inactif`, aucune session | — |
| actif | ouverte | 200 |
| inactif | refusée | **403**, « Le module Soutien à domicile n'est pas activé pour votre établissement… » |
| réactivé | ouverte | 200, sans se reconnecter |

Du portail vers Télésoin, dans un navigateur ([06](06-e2e-portail-vers-sad.md), critère d'acceptation de la story;
`telesoin-ui/e2e/ovh/portail-vhp-vers-sad.spec.ts`, filmé) :

| Cas | Résultat |
|---|---|
| PV-01 — le portail offre `SAD`, `/sad/` mène à Télésoin, la connexion aboutit **sans page de saisie** | réussi |
| PV-02 — module inactif : la page de connexion dit de s'adresser à l'administration de l'établissement; réactivé, l'accès revient | réussi |
| PV-03 — adresse de service de `plateforme-api` depuis l'Internet : 403 | réussi |

Accessibilité (axe), débordements, recouvrements et cibles de 44 px sont contrôlés à 360, 390, 768, 1280 et 1680 px sur
l'accueil ouvert depuis VHP et sur la page de refus.

**Étape absente du plan** : activer le module pour le locataire ne suffit pas, le portail ne l'offre qu'à qui tient
`sad.module.acceder`. `ouvrir-un-module-a-la-personne.py` crée le rôle `ACCES_SAD`, qui ne porte que cette permission,
et l'attribue à `admin-tenant`.

Non éprouvés sur l'hôte : la panne de VHP (503, refus par défaut), couverte par les essais automatisés seulement; la
tuile à l'écran (B-03, le portail n'a pas d'interface : c'est `moi/modules` qui est lu); le refus d'un jeton sans
second facteur, faute de compte de démonstration sans facteur.

## 4. Défaut trouvé pendant la vague

Le journal de l'API portait une erreur par minute : `OrdonnanceurDesDemandesDAcces` s'arrêtait au premier établissement
sans le module « usager », et les demandes d'accès au portail des établissements suivants n'étaient pas examinées. Sans
lien avec VHP. `OrdonnanceurDesRepresentations` (passage horaire) avait le même défaut : les échéances de représentation
des établissements suivants n'étaient pas traitées. Corrigé en un seul endroit, `EtablissementsServis`, qu'emploient ces
deux ordonnanceurs et celui de la fin des suivis : un établissement sans le module est passé (`EtablissementsServisTest`).

## 5. Reste

- Vague 6 : vitrine, puis bancs, selon la capacité (environ 2 Go de mémoire disponible, disque à 89 %).
- Les écarts de la phase B de l'ADR-0241.
