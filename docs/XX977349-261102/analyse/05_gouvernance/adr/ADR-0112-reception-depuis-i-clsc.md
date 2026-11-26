# ADR-0112 — Réception depuis I-CLSC : lots TSI1 entrants, proposés à l'équipe

- **Statut** : Proposé
- **Date** : 2026-11-25
- **Exigences** : Devis **19.8** (les demandes, épisodes, assignations, statuts et informations connexes créés ou reçus
  dans I-CLSC sont rendus disponibles dans la SOLUTION; I-CLSC reste système source), **3.1** (identifiants I-CLSC)
- **Story** : US-467
- **Migration** : Liquibase 151
- **S'appuie sur** : ADR-0063 (journal d'interface), ADR-0064 (lots TSI1 sortants, SFTP)
- **Questions ouvertes** : QR-24 — cadre normatif 22-855-01W, format et transport réels d'I-CLSC; Q-19.8 (double
  saisie)

## Contexte et problème

Le sens sortant existe (ADR-0064). Le sens entrant manquait : ce qui naît dans I-CLSC (demandes, épisodes,
assignations, statuts) et l'identifiant I-CLSC de chaque personne n'arrivaient pas dans la plateforme. Le format et le
transport réels d'I-CLSC ne sont pas connus.

## Facteurs de décision

- I-CLSC reste le système source : rien de ce qu'il envoie ne modifie le dossier sans l'équipe.
- Idempotent (un lot, un fait, une fois) et rejouable (un fait qui attend son usager se reprend), tracé au journal.
- Le format réel s'adoptera par un nouveau lecteur, sans toucher au journal ni aux propositions.

## Options considérées

1. **Format d'hypothèse TSI1 symétrique du sortant, déposé par I-CLSC en SFTP, faits proposés à l'équipe** (retenue).
2. Créer d'office demandes et épisodes dans la plateforme : écartée — doublerait la source, et la correspondance des
   nomenclatures (services, statuts) n'est pas connue.
3. Messages HL7 v2 entrants : écartée tant qu'I-CLSC ne déclare pas d'émetteur HL7 (le moteur d'ADR-0063 les recevrait).

## Décision

Option 1.

- **Domaine** : `LotRecuDICLSC` lit un lot `EN|TSI1|établissement|numéro|instant|nombre`, des lignes
  `FA|nature|clé|identifiant I-CLSC|objet|survenu|service|détail`, une fin `FIN|nombre|SHA-256 des lignes`; en-tête,
  nombre ou empreinte discordants : lot **rejeté entier**; ligne fautive : **refusée seule**, avec son numéro.
  `FaitRecuDICLSC` (DEMANDE, EPISODE, ASSIGNATION, STATUT, IDENTIFIANT — ce dernier porte le NAM), `FaitICLSCPropose`
  (une décision : accepté, ou écarté avec un motif). Ports `SourceDeFichiers` (à recevoir, lire, classer) et
  `DepotFaitsICLSC` (proposer est idempotent par la clé du fait).
- **Application** : `RecevoirDICLSC` — chaque fichier est lu, consigné chiffré au journal (flux `iclsc-entrant`,
  ENTRANT, provenance `ICLSC` et numéro du lot) dans la **même transaction** que les faits proposés, puis classé. Un
  numéro déjà reçu est un doublon (même contenu) ou refusé (autre contenu). Un fait est rapproché par l'identifiant
  I-CLSC porté à la fiche (système source `ICLSC`), un identifiant reçu par le NAM; un fait sans usager laisse le lot
  **en erreur**, et sa **reprise** depuis le suivi des interfaces propose ce qui se rapproche désormais.
  `TraiterLesFaitsDICLSC` — liste à portée d'équipe, accepter (un identifiant est porté à la fiche; s'il l'est déjà
  par une autre, refus : doublon à examiner), écarter avec motif; actes journalisés.
- **Infrastructure** : `SourceDeFichiersSftp` (mêmes accès et empreinte d'hôte que le dépôt; répertoire
  `telesoin.interfaces.iclsc.repertoire-entrant`; un fichier reçu passe dans `recus/`), `DepotFaitsICLSCJdbc`,
  `GET /api/interfaces/iclsc/faits`, `POST …/{fait}/acceptation`, `POST …/{fait}/ecart`; tables
  `fait_recu_d_iclsc` et `decision_sur_fait_iclsc` (ajout seul, cloisonnées, effacées avec l'usager).
- **Bootstrap** : la réception passe chaque heure dans l'ordonnanceur d'I-CLSC (sous verrou).
- **Interface** : écran « Reçus d'I-CLSC » (`/faits-iclsc`), permission des changements de situation.

### Bac à sable

`TransmissionICLSCSurPostgresTest` › réception : serveur SFTP réel (Apache MINA SSHD embarqué) où un lot est déposé, PostgreSQL;
le lot est consigné, ses faits proposés, le fichier classé, un redépôt est un doublon.

## Conséquences

- Positives : 19.8 couvre les deux sens; 3.1 reçoit les identifiants I-CLSC.
- Négatives : un fait accepté est « pris en compte » — il ne crée ni demande ni épisode dans la plateforme tant que la
  correspondance des nomenclatures n'est pas fixée; TSI1 reste une hypothèse.

## Décisions à faire valider

1. Format, transport, fréquence et répertoire des lots d'I-CLSC; nomenclature des natures et des statuts.
2. Faut-il, une fois la correspondance connue, créer d'office les demandes reçues (Q-19.8, double saisie)?
