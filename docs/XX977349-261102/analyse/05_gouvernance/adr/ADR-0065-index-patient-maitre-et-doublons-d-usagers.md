# ADR-0065 — Index patient maître (ADT HL7 v2) et doublons d'usagers

- **Statut** : Proposé
- **Date** : 2026-11-23
- **Exigences** : Devis **3.1** (créer ou rapprocher le dossier à partir de l'index patient maître), **19.7**
  (identifiants des systèmes sources, prévention des doublons, rapprochement, fusion et annulation contrôlée),
  **19.9** (index patient maître : A28, A31, A04, A08, A24, A40, A47, A37, sans perte de données)
- **Story** : US-402 (lot B5 / J, partie J3)
- **Migration** : Liquibase 109
- **Questions ouvertes** : QR-24 — index patient régional (protocole, version, autorité de l'identifiant, règles
  d'appariement), environnement d'essai

## Contexte et problème

Les dossiers se créaient à la main, par rapatriement du DCI ou par fichier, rapprochés par le NAM. Aucun message de
l'index patient n'était reçu, et deux dossiers d'une même personne ne pouvaient être ni signalés ni fusionnés.

## Facteurs de décision

- L'index patient est la référence d'identité, mais rien ne s'écrase sans trace : chaque changement entre à
  l'historique de la fiche, et un NAM déjà porté par un autre dossier ne s'écrase pas.
- Aucune fusion d'office : une fusion annoncée par l'index se décide par une personne, et s'annule.
- Sans perte : la fusion n'efface ni ne déplace aucune donnée.
- Les mêmes ADT disent une situation sur le flux d'un hôpital (ADR-0063) et une identité sur celui de l'index : le flux
  nomme son traitement.

## Options considérées

1. **Traitement « index-patient » du moteur HL7 v2, doublons à décider, fusion logique annulable** (retenue).
2. Fusion physique (réécrire chaque table qui nomme le dossier versé) : écartée; irréversible en pratique, et contraire
   à l'annulation contrôlée qu'exige 19.7.
3. FHIR PIXm / PDQm : écartée pour l'instant; un traitement de plus s'y brancherait si l'index l'offre.

## Décision

Option 1.

- **Domaine** : `IdentiteRecue` (PID-3 avec autorités, NAM par type JHN ou autorité RAMQ, PID-5, PID-7, PID-13),
  `EvenementDIdentite` (enregistrement A28/A31/A04/A08, changement d'identifiant A47, fusion A40, lien A24,
  déliaison A37; MRG et second PID exigés), `DoublonDUsagers` (conservé, versé, origine A40 / A24 / rapprochement;
  proposé → fusionné ou écarté; fusionné → annulé; décisions motivées en ajout seul), `SourceUsager.INDEX_PATIENT`;
  `FluxHl7.traitement` et `TraitementDeMessage.code()` (routage par flux).
- **Application** : `SynchroniserAvecLIndexPatient` — retrouver par l'identifiant de l'index (système source `IPM`),
  sinon rapprocher par le NAM, sinon créer (identité complète exigée); mettre à jour l'identité et l'historiser; porter
  ou remplacer l'identifiant de l'index; un NAM d'un autre dossier propose un doublon sans rien écraser; A40 et A24
  proposent un doublon si les deux dossiers sont ici (si seul le versé l'est, il reçoit l'identifiant conservé);
  A37 annule la fusion ou écarte le doublon. `GererLesDoublonsDUsagers` — file, fusionner, écarter, annuler, motivés et
  journalisés (permission `usager.doublons.gerer`).
- **Infrastructure** : `DepotDoublonsDUsagersJdbc` (Liquibase 109, ajout seul, destruction avec l'un des usagers),
  `DoublonsDUsagersController`; écran « Doublons d'usagers ». Les semences d'un référentiel sont écrites dès leur
  création (`DepotReferentielsJpa.enregistrer` vide la session) : un dépôt JDBC de la même transaction y renvoie.

### Bac à sable

`IndexPatientSurPostgresTest` : un émetteur réel parle MLLP au flux « index-patient », sur PostgreSQL — A28 crée,
A31 met à jour, A40 propose un doublon fusionné puis défusionné par l'API, décisions en ajout seul.

## Conséquences

- Positives : 19.9 démontrable sur bac à sable; 19.7 et 3.1 avancés (identifiants de l'index, rapprochement,
  doublons, fusion et défusion contrôlées).
- Négatives : la fusion est logique — le dossier versé reste consultable sous son identifiant, et les vues ne
  regroupent pas encore les données des deux dossiers; à faire avec l'organisme (règle de consultation d'un dossier
  versé).
- Hors portée : interrogation de l'index (QBP^Q22) depuis l'inscription; appariement probabiliste.

## Décisions à faire valider

1. Index régional, protocole et autorité de l'identifiant (code du système source, ici `IPM`).
2. Effet d'une fusion sur la consultation : redirection vers le dossier conservé, ou vue regroupée.
3. Création automatique d'un dossier sur A28/A04, ou seulement mise à jour des dossiers déjà connus.
