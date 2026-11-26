# ADR-0111 — Interrogation de l'index patient à l'inscription (QBP^Q22 / RSP^K22)

- **Statut** : Proposé
- **Date** : 2026-11-25
- **Exigences** : Devis **19.9** (rechercher, créer ou rapprocher l'identité de l'usager auprès de l'index patient
  maître), **3.1** (prévention des doublons)
- **Story** : US-466
- **Migration** : aucune (le journal d'interface d'ADR-0063 suffit)
- **Questions ouvertes** : QR-24 — protocole, autorité et critères de l'index régional (PDQ HL7 v2, profil IHE PDQ)

## Contexte et problème

L'index patient pousse déjà ses identités (A28, A31, A04, A08, A40, A24, A37 — ADR-0065). Il manquait l'interrogation
au moment où l'on inscrit une personne : savoir si l'index la connaît, sous quelle identité, avant de créer une fiche.

## Facteurs de décision

- La personne qui inscrit choisit; aucune fusion, aucune mise à jour d'identité d'office.
- Chaque interrogation est tracée, sans laisser le nom cherché dans les journaux d'adresses.
- Un index muet ou en refus ne bloque pas l'inscription à la main.

## Options considérées

1. **QBP^Q22 / RSP^K22 (PDQ HL7 v2) par MLLP** (retenue), derrière le port `EmetteurHl7` d'ADR-0066.
2. FHIR `Patient/$match` : écartée tant que l'index régional ne déclare pas de point FHIR.
3. Recherche dans l'annuaire du DCI (`AnnuaireDossierClinique`) : déjà offerte, mais ce n'est pas l'index maître.

## Décision

Option 1.

- **Domaine** : `InterrogationQbp` compose le QBP^Q22 (QPD : `@PID.3.1`/`@PID.3.4`/`@PID.3.5` pour le NAM sous
  l'autorité RAMQ, ou l'identifiant de l'index; `@PID.5.1.1`, `@PID.5.2`, `@PID.7.1`; RCP : 20 réponses au plus) et lit
  le RSP^K22 : MSA-1 = AA et MSA-2 = la demande, QAK-2 `OK` (personnes) ou `NF` (aucune); tout autre statut, type ou
  accusé est un refus (`IndexPatientIndisponible`, HTTP 503) qui reprend l'explication de l'index. Une identité
  illisible n'est pas proposée et se compte.
- **Application** : `InterrogerLIndexPatient` — `chercher` compare chaque personne au registre par le NAM (`NOUVEAU`,
  `IDENTIQUE`, `DIVERGENT` avec ses écarts, `INCOMPLET`); `retenir` **relit la personne à l'index** par son identifiant
  (jamais l'écran), puis crée la fiche ou porte l'identifiant de l'index à une fiche identique. Une fiche qui diffère,
  ou un identifiant déjà porté par une autre fiche, est refusé : rien n'est écrasé ni fusionné. Chaque interrogation
  est consignée chiffrée au journal d'interface (flux `index-patient-interrogation`, sortant), traitée ou en erreur
  (refus, délai), et se reprend depuis le suivi des interfaces. Acte `INTERROGER_L_INDEX_PATIENT` journalisé.
- **Infrastructure** : `POST /api/registre-usagers/index-patient/recherche` et `/retenue`; `EmetteurMllp` vers l'index
  (`telesoin.interfaces.index-patient.*` : hôte, port, TLS, encodage, délai, 10 s par défaut). Sans hôte, l'écran dit
  que l'index n'est pas configuré.
- **Interface** : onglet « Index patient » du registre des usagers.

### Simulateur

`IndexPatientSimule` (essais d'application et scénarios BDD) et un index MLLP simulé dans
`IndexPatientSurPostgresTest` (réponse, aucune, délai dépassé) : aucun index réel n'est joint.

## Conséquences

- Positives : 19.9 couvre l'interrogation depuis l'inscription; 3.1 évite le doublon avant même la création.
- Négatives : l'appariement reste celui de l'index (aucun score n'est calculé ici); les paramètres QPD suivent le
  profil IHE PDQ, à confirmer avec l'index régional.

## Décisions à faire valider

1. Critères QPD acceptés par l'index régional, autorité du NAM, nombre de réponses.
2. Délai d'attente acceptable à l'inscription.
