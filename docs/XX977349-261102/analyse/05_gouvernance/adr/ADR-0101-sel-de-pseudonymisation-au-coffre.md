# ADR-0101 — Sel de pseudonymisation au coffre, par établissement et versionné

- **Statut** : Proposé
- **Date** : 2026-11-24
- **Exigences** : Devis **16.10** (cycle de vie des clés et secrets : génération, stockage, accès, rotation,
  destruction), **18.11** (pseudonymisation des extractions d'évaluation), **22.4** (effacement sécurisé)
- **Story** : US-454
- **Prolonge** : ADR-0060 (service de clés, chiffrement en enveloppe, registre des clés)
- **Voisine** : ADR-0098 (sel des vues analytiques en base, Liquibase 139)
- **Migration** : Liquibase 142

## Contexte et problème

Les extractions d'évaluation remettent un pseudonyme par usager, `SHA-256(sel : usager)` tronqué (AD-14). Le sel
était **une variable d'environnement unique pour toute la plateforme** (`TELESOIN_SEL_PSEUDONYMISATION`) : lisible
par quiconque lit l'environnement du conteneur, commune à tous les établissements, sans rotation tracée ni
destruction à la fin du contrat. Le critère 16.10 demande que les secrets suivent le même cycle de vie documenté que
les clés.

## Facteurs de décision

- Le sel est un secret au même titre qu'une clé de données : il ne doit exister en clair ni en base, ni en
  configuration, ni dans une trace.
- **Stabilité** : deux extractions successives doivent se recouper (analyse longitudinale), et un renouvellement ne
  doit pas défaire les pseudonymes déjà remis.
- Un sel **par établissement** : la destruction de fin de contrat d'un établissement doit rendre ses pseudonymes
  irrecalculables sans toucher les autres; les pseudonymes de deux établissements ne doivent pas se recouper.
- Aucun changement du port du service de clés (ADR-0060) : il est déjà éprouvé par sa suite de contrat contre le
  double en mémoire et l'émulateur Lowkey Vault.

## Options considérées

1. **Sel tiré au hasard, enveloppé par la clé maîtresse de l'établissement au coffre, conservé enveloppé et
   versionné** (retenue).
2. Sel stocké comme *secret* du coffre (API Secrets d'Azure Key Vault) : un second port, un second adaptateur et un
   second contrat, et un émulateur à éprouver; aucun gain de protection sur l'enveloppe, qui ne quitte jamais le coffre
   en clair non plus. Écartée.
3. Garder la variable, une par établissement : la rotation et la destruction restent manuelles et invisibles au
   registre. Écartée.

## Décision

- **Génération** : au premier besoin (première extraction), 32 octets tirés au hasard (`SecureRandom`), enveloppés
  par la clé maîtresse de l'établissement (`ServiceDeCles.envelopper`, créée au besoin et consignée `GENEREE`),
  conservés **enveloppés** (`sel_de_pseudonymisation`, Liquibase 142, en ajout seul, cloisonnée par la sécurité au
  niveau des lignes); seul le coffre les rend lisibles. Consigné `SEL_GENERE` au registre des clés (`sel-v1`).
- **Version portée** : chaque extraction ajoute, après le pseudonyme, la colonne `version_du_sel` (dictionnaire
  engendré, `JeuDeDonnees`). Deux extractions se recoupent si elles portent la même version.
- **Rotation** : `POST /api/exploitation/etablissements/{code}/cles/sel/renouvellement` (exploitation seulement,
  motif obligatoire, journalisé `RENOUVELER_LE_SEL_DE_PSEUDONYMISATION`, écran d'exploitation des clés) ajoute une
  version; **les versions antérieures restent** — les pseudonymes déjà remis demeurent ce qu'ils sont et se
  recalculent sous leur version. Consigné `SEL_RENOUVELE`, en ajout seul. Une rotation de la clé maîtresse ne touche
  pas le sel : l'ancienne version de la clé désenveloppe toujours.
- **Destruction** : la destruction de la clé maîtresse (fin de contrat) rend toutes les versions du sel illisibles —
  effacement cryptographique; les lignes enveloppées sont aussi effacées avec l'établissement. Aucun sel ne se crée
  pour une clé détruite.
- **Concurrence** : deux premières extractions simultanées n'en gardent qu'une version (`on conflict do nothing`);
  un renouvellement doublé est refusé en clair.
- **Variable : repli de développement seulement**. `SelUniqueDeDeveloppement` (version 0) n'est choisi que sans coffre
  et hors production; **le profil `prod` refuse de démarrer si `TELESOIN_SEL_PSEUDONYMISATION` est définie**
  (`ConfigurationDesCles.choisirLesSels`), et la production utilise toujours le coffre. La variable est retirée de
  `docker-compose.yml` et de `.env.exemple`.
- **Pseudonymes déjà produits** : la plateforme n'est pas en production et aucune extraction n'a été remise sous un
  sel de production; il n'y a donc rien à reprendre. Si une reprise devenait nécessaire, la version 1 d'un
  établissement pourrait être créée en enveloppant l'ancien sel au lieu d'un sel aléatoire — décision à prendre avec
  l'organisme, non codée aujourd'hui.

### Sel des vues analytiques (ADR-0098) : distinct, et pourquoi

Le lot parallèle 11.3 (ADR-0098, Liquibase 139) sale les pseudonymes des vues `analytique.*` par un sel tiré à la
migration dans `secret_de_pseudonymisation`, **illisible par l'application**, calculé **dans PostgreSQL** par les
vues elles-mêmes. Les deux sels restent **distincts**, délibérément :

- le sel des vues doit être lu par la base (fonctions du propriétaire) et jamais par l'application; le sel des
  extractions est lu par l'application et jamais écrit en clair en base. Aligner l'un sur l'autre obligerait soit à
  écrire en clair dans la base un sel du coffre, soit à donner à l'application la lecture d'un secret que l'ADR-0098
  lui refuse — chaque alignement affaiblit l'une des deux protections;
- des pseudonymes distincts empêchent de **recouper** une extraction remise à l'équipe d'évaluation et une lecture
  BI des vues sans décision explicite : deux finalités, deux portées de pseudonymisation;
- les deux suivent la même règle : un sel secret, jamais recalculable depuis l'identifiant d'un usager, changé
  seulement sur décision (ici tracée au registre des clés).

Reste à décider avec l'organisme (non bloquant) : faire suivre au sel des vues le même cycle de vie (rotation tracée,
destruction par établissement), par exemple un sel par établissement dérivé côté base.

## Conséquences

- Positives : plus aucun secret de pseudonymisation dans l'environnement de production; un sel par établissement;
  cycle de vie complet tracé au registre (génération, renouvellement, destruction); stabilité préservée par la
  version portée.
- Négatives : chaque extraction ajoute une colonne (`version_du_sel`) — le dictionnaire la décrit; une extraction
  désenveloppe le sel au coffre (un appel par extraction, non par ligne).
- Risque : coffre indisponible = extraction refusée (comme le chiffrement au repos), plutôt qu'un sel de fortune.

## Conformité

- Domaine : `SelDePseudonymisationTest`, `PseudonymeTest`.
- Contrat du port `SelsDePseudonymisation` (`ContratDesSelsDePseudonymisation`) contre `SelsAuCoffre` (double en
  mémoire : `SelsAuCoffreTest`; **émulateur Lowkey Vault** : `SelsAuCoffreSurLowkeyVaultTest`) et
  `SelUniqueDeDeveloppement`.
- Contrat du dépôt `DepotSelsEnveloppes` (`ContratDuDepotDesSelsEnveloppes`) contre le double et l'adaptateur JDBC sur
  PostgreSQL (`SelsDePseudonymisationSurPostgresTest` : ajout seul imposé par la base, registre, point d'entrée).
- Choix de l'implémentation et refus en production : `ConfigurationDesClesTest`.
- BDD `US-454-sel-de-pseudonymisation-au-coffre`; Karma `cles-etablissement.spec.ts`; Playwright
  `cles-de-chiffrement.spec.ts` (axe, quatre largeurs, 24 px).

## Liens

ADR-0015 · ADR-0060 · ADR-0098 · AD-14 · Liquibase 104, 139, 142 · US-454 · Devis 16.10, 18.11, 22.4 · QR-19.
