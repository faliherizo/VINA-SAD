# ADR-0066 — Versement des notes au DCI (MDM) et appel contextuel

- **Statut** : Proposé
- **Date** : 2026-11-23
- **Exigences** : Devis **19.10** (échanger avec le DCI/DPE les données cliniques autorisées; appel contextuel de
  l'utilisateur et de l'usager sans nouvelle authentification)
- **Story** : US-409 (lot J, partie J4)
- **Migration** : Liquibase 110
- **Questions ouvertes** : QR-24 — DCI de l'organisme (point d'entrée HL7 ou FHIR, version, types de documents
  acceptés), mécanisme d'appel contextuel offert par le DCI (URL, paramètres)

## Contexte et problème

La plateforme lisait l'identité au DCI (FHIR `Patient`), sans rien y verser et sans pouvoir être ouverte depuis lui
sur l'usager affiché.

## Facteurs de décision

- Un versement n'est réussi que si le DCI l'accepte (AA); un refus garde son explication et se reprend.
- Une note, un message : rien n'est versé deux fois.
- L'appel contextuel ne donne aucun droit : la permission et la portée restent celles de la personne.
- Pas de nouvel échange de jetons à éprouver contre un DCI inconnu : la session vient de la fédération d'identité
  partagée (ADR-0025).

## Options considérées

1. **MDM^T02 / T10 sur MLLP, accusé exigé; appel contextuel par NAM sous la session fédérée** (retenue).
2. FHIR `DocumentReference` : écartée pour l'instant; un adaptateur de `EmetteurHl7` voisin s'y substituerait.
3. Lancement SMART on FHIR (EHR launch, jeton de contexte) : à retenir si le DCI l'offre; il remplacerait le NAM en
   clair dans l'adresse par un contexte signé.

## Décision

Option 1.

- **Domaine** : `NoteATransmettre`, `DocumentMdm` (MSH, EVN, PID avec le NAM sous l'autorité RAMQ, TXA authentifié,
  OBX TX échappé, NTE de durée; T10 et TXA-13 pour une rectification), `AccuseHl7.lire` (MSA-1, ERR-8 ou MSA-3;
  illisible = rejet); ports `SourcesDCI`, `EmetteurHl7`.
- **Application** : `TransmettreAuDci` — consigner chaque note au journal d'interface (flux `dci`, sortant, chiffrée)
  et la réserver dans une même transaction, l'émettre; AA → traitée, AE/AR → en erreur avec l'explication du DCI,
  injoignable → en erreur; reprise au passage suivant ou par le tableau de suivi. `OuvrirLeDossierEnContexte` —
  le dossier désigné par le NAM, sous la permission de consultation du registre, journalisé.
- **Infrastructure** : `SourcesDCIJdbc` (notes consignées non versées, type par code externe), `note_versee_au_dci`,
  `EmetteurMllp` (trame, accusé dans le délai, TLS par la fabrique de sockets), `AppelContextuelController`
  (`GET /api/registre-usagers/contexte?nam=`); écran `/lancement-contextuel?nam=`.
- **Bootstrap** : `OrdonnanceurDuVersementAuDci` (toutes les cinq minutes, sous verrou), réglages
  `telesoin.interfaces.dci.*`.

### Bac à sable

`VersementAuDciSurPostgresTest` : une note réelle, PostgreSQL, et un DCI simulé à l'écoute MLLP (`EcouteurMllp`) qui
accuse AA — la note part une fois en MDM^T02 sous le NAM; l'appel contextuel ouvre le dossier par le NAM.
`EmetteurMllpTest` : accusé, injoignable, connexion close, accusé tronqué.

## Conséquences

- Positives : 19.10 démontrable sur bac à sable (versement des notes, appel contextuel).
- Négatives : seules les notes d'intervention sont versées (ni plans, ni mesures); le NAM paraît dans l'adresse de
  l'appel contextuel (journalisé, sous session) — un contexte signé (SMART) l'éviterait.
- Hors portée : réception de données cliniques du DCI (au-delà de l'identité), appel contextuel de la plateforme vers
  le DCI.

## Décisions à faire valider

1. Point d'entrée du DCI (MLLP ou FHIR), types de documents et codes attendus.
2. Données cliniques autorisées à verser (notes seulement, ou plans et mesures).
3. Appel contextuel : NAM sous session fédérée, ou lancement SMART on FHIR avec contexte signé.
