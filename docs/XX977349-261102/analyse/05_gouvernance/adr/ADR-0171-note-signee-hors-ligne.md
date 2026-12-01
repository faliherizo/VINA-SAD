# ADR-0171 — Note d'intervention signée hors ligne : empreinte figée sur l'appareil, vérifiée à la synchronisation

- **Statut** : Accepté, réalisé (2026-12-01).
- **Date** : 2026-12-01
- **Exigences** : addenda 1, Q24 (QM-15); devis 4.8 (signature), 6.8 (hors ligne sécurisé), 6.9 (synchronisation
  sans perte); story US-555
- **S'appuie sur** : ADR-0041 (signature des documents, `EmpreinteDuContenu`), ADR-0050 (tournée hors ligne,
  synchronisation idempotente), ADR-0078 (coffre mobile natif), ADR-0118 (session échue ou révoquée, preuve en file)

## Contexte et problème

L'addenda 1 répond à Q24 : une note clinique doit pouvoir être **documentée et signée hors ligne**, puis
synchronisée au retour du réseau, « avec identification du signataire, intégrité et traçabilité ». L'application de
l'intervenant documentait et mettait en file ses notes hors ligne (ADR-0050, coffre chiffré ADR-0078), mais ne les
signait pas : rien ne figeait le contenu sur l'appareil, rien n'attestait qui l'avait signé ni quand. Au serveur, la
note était consignée comme toute note de terrain, sans preuve.

Trois questions restaient : **quoi** figer sur l'appareil sans clé privée ni réseau; que faire de l'**instant de
l'appareil**, dont l'horloge n'est pas fiable; et que devient une note signée si la **session a expiré** entre la
signature et l'envoi. Le circuit de signature des documents (ADR-0041 : signature, cosignature, approbation après
preuve d'identité en ligne) ne devait pas bouger : US-556 le reprendra par groupes ordonnés.

## Facteurs de décision

- Intégrité vérifiable au serveur, sans faire confiance à l'appareil ni au transport.
- Signataire identifié par le compte de la session, et seulement lui.
- Aucune dépendance mobile nouvelle (l'aléa et l'empreinte viennent déjà de WebCrypto ou d'`expo-crypto`).
- Jamais de note consignée sans sa preuve, jamais de preuve sans sa note; aucune saisie perdue (6.9).
- Le circuit en ligne d'ADR-0041 et ses tables restent intouchés.

## Options envisagées

1. **Empreinte SHA-256 d'un contenu canonique qui inclut le signataire et l'instant, recalculée au serveur, lot
   refusé sous clé en cas d'écart; attestation conservée avec la note, en ajout seul** (retenue).
2. **Signature asymétrique par une clé de l'appareil** (paire générée au trousseau, clé publique enrôlée au serveur) :
   la non-répudiation serait plus forte, mais il faudrait un enrôlement des appareils, un module natif de signature
   (Hermes n'a pas `crypto.subtle`, `expo-crypto` ne signe pas) et une révocation des clés. Écartée pour ce lot; la
   forme versionnée (`v1`) laisse la place à une `v2` signée par clé.
3. **Signer au serveur, à la réception** (sceau VinaSign, ADR-0093) : la signature daterait de la synchronisation, pas
   de l'acte; un contenu altéré sur l'appareil ou en route serait scellé tel quel. Écartée : c'est l'inverse de Q24.
4. **Faire de la note un document du circuit d'ADR-0041** (`TypeDeDocument` « note ») : l'acte de signature y exige
   une preuve d'identité fraîche, en ligne, et toucherait le circuit que US-556 reprend. Écartée.
5. **Ne vérifier qu'au rejeu, la note en conflit si l'empreinte diffère** : la note altérée serait gardée et
   réconciliable comme une note ordinaire, sans signature valable. Écartée : un écart d'empreinte n'est pas un
   conflit métier, c'est une altération.

## Décision

**Sur l'appareil (`telesoin-mobile`)** — `SignataireHorsLigne` signe la note au moment de la mise en file
(« Signer et mettre la note en file », ce que signer engage étant dit avant le bouton) :

- signataire : le compte que nomme le paquet de tournée (`intervenant`), c'est-à-dire celui de la session qui l'a
  téléchargé; sans lui, la signature est impossible et l'écran le dit;
- instant : l'horloge de l'appareil, en ISO 8601 à la milliseconde;
- empreinte : SHA-256 en hexadécimal minuscule du **contenu canonique** `telesoin/note-hors-ligne/v1` — lignes
  `occurrence`, `type`, `dureeMinutes`, `realiseeA` (millisecondes depuis l'époque), `signataire`, `signeeA`
  (millisecondes), puis `resume` en dernier, tel quel. Les instants en millisecondes rendent l'empreinte indifférente
  à l'écriture d'une date; le texte en dernier empêche qu'il se fasse passer pour un autre champ. Un **vecteur
  partagé** (mêmes entrées, même empreinte) est éprouvé des deux côtés (`NoteSigneeHorsLigneTest`,
  `signature-hors-ligne.test.ts`).
- La signature voyage dans la note (`note.signature`), dans la file chiffrée du coffre; la trace dit « Signée sur
  l'appareil » sans montrer le contenu. Empreinte : WebCrypto là où il existe, `expo-crypto` sur Hermes.

**Au serveur** — domaine `tournee` : `SignatureHorsLigne`, `NoteSigneeHorsLigne`, `AttestationDeSignatureHorsLigne`,
port `DepotAttestationsDeSignatureHorsLigne`; application : `SignatureDeTerrain` (contrat), `SaisieDeNote.signee(…)`,
port `SignaturesDeTerrain` et cas `ConserverLesSignaturesHorsLigne`.

- **Vérification avant tout rejeu**, au même endroit que la saisie datée dans l'avenir : pour chaque note signée du
  lot, `exigerIntegre(expéditeur, maintenant)` — le signataire est la personne de la session qui transmet, l'instant
  est plausible, l'empreinte recalculée est celle reçue. Sinon le **lot entier** est refusé (422) sous une clé
  traduite (`refus.domaine.tournee.empreinte-de-la-note-differente`, `…signataire-autre-que-l-expediteur`,
  `…signature-datee-dans-l-avenir`, `…signature-anterieure-a-l-intervention`, `…empreinte-de-signature-mal-formee`).
  Rien n'est consigné ni inscrit au journal des saisies : l'appareil garde sa file et l'écran dit le refus. Un écart
  ne naît que d'un appareil ou d'un transport altéré — le coffre est authentifié (AES-GCM) —, d'où un refus et non
  un conflit.
- **Consignation, puis attestation, dans la même transaction** : la note passe par `DocumenterUneIntervention`
  (droits, portée, suivi ouvert, champ d'exercice inchangés); `NotesDeTerrain.consigner` rend désormais l'identifiant
  de la note, que l'attestation désigne. `ConserverLesSignaturesHorsLigne` vérifie encore que l'attestation est au
  nom de la personne, dans son établissement, pour l'usager de la note, puis l'écrit. Il porte
  `@Journalise(CONSERVER_UNE_SIGNATURE_HORS_LIGNE)` (acte clinique, au nom de l'usager), et sa précision au journal
  dit la note, l'empreinte et les deux instants — jamais le texte.
- **Persistance (Liquibase 208)** : `signature_de_note_hors_ligne` (établissement, usager, note, identifiant client,
  signataire, `signee_a`, empreinte, `recue_a`), une par note (unicité établissement × note), en ajout seul par le
  déclencheur du journal des saisies de terrain (seules les destructions consignées effacent), cloisonnée par
  établissement (ADR-0090), export et destructions sans classement particulier.
- **Renvoi** : une note déjà reçue (même identifiant client) est reconnue (`dejaRecue`) sans seconde attestation.
- **Conflit** : si la note signée est refusée par une règle du dossier au rejeu, elle entre en conflit comme avant;
  sa signature est gardée dans le contenu en clair et la forme rejouable. Aucune attestation n'est écrite tant que la
  note n'est pas au dossier.
- **Note non signée** (appareil antérieur) : reçue comme avant, sans attestation.

### Instant de l'appareil (horloge non fiable)

L'instant de signature est **déclaré** par l'appareil. Il fait partie du contenu signé (on ne peut pas le reculer
après coup sans changer l'empreinte), il est **borné** à la réception — pas plus de cinq minutes dans l'avenir du
serveur, pas plus de cinq minutes avant l'intervention documentée (`OperationDeTerrain.DERIVE_TOLEREE`) — et il est
**conservé tel quel à côté de l'instant de réception du serveur**, le seul sûr. L'attestation se lit ainsi : signée
au plus tard à `recue_a`, et à `signee_a` si l'horloge de l'appareil était juste; `delaiDeTransmission()` dit combien
la note a attendu le réseau, nul si l'horloge avançait dans la dérive tolérée. Aucun instant n'est corrigé ni
inventé.

### Session expirée entre la signature et l'envoi

La signature ne dépend pas de la session encore ouverte : elle atteste le compte qui a signé. Une session échue fait
répondre 401 à la synchronisation; la file la garde sans compter (ADR-0118). La **même personne** se reconnecte et la
file repart : la note est reçue, puisque le signataire est l'expéditeur. Le coffre de la tournée appartient à une
personne (ADR-0118) : une autre qui se connecte le trouve vide, et si une note signée par une autre arrivait quand
même, elle serait refusée (`…signataire-autre-que-l-expediteur`). Un compte **révoqué** efface l'appareil
(ADR-0118) : ses notes non transmises sont perdues avec lui, ce qui est voulu. Les droits sont ceux de la personne
**à la réception** : si elle a perdu le droit d'écrire au dossier entre-temps, la note entre en conflit comme toute
saisie.

## Conséquences

**Positives** : Q24 est couverte de bout en bout — signataire, intégrité, traçabilité; le circuit d'ADR-0041 et ses
tables ne changent pas (US-556 libre); le refus est traduit (fr/en) et ne consigne rien; l'attestation et la note
vont ensemble.

**Négatives et écarts assumés** :

- **Force probante** : l'empreinte n'est pas une signature à clé; la preuve d'identité repose sur la session
  authentifiée (second facteur à la connexion, ADR-0168) et sur le contrôle « signataire = expéditeur » au serveur.
  Une signature asymétrique par l'appareil (option 2) reste une évolution, à décider avec l'organisme et la
  qualification LCCJTI (Q8 a jugé l'authentification forte suffisante pour signer).
- Un lot qui contient une note altérée est refusé en entier : les autres saisies attendent avec lui. L'écart ne
  survient qu'en cas d'altération; l'appareil le dit (« Le serveur a refusé l'envoi (422) »).
- L'espace intervenant mobile n'a qu'un jeu de libellés français (ADR-0050); les refus du serveur, eux, sont
  traduits.
- L'attestation se lit au serveur (table, journal, export); aucun écran du dossier ne l'affiche encore.
- Non éprouvé sur appareil physique : l'empreinte par `expo-crypto` sur Hermes (Android, iOS) suit le même vecteur,
  mais n'a pas été constatée sur un téléphone réel.

## Preuves

- Domaine : `NoteSigneeHorsLigneTest` (forme canonique, vecteur partagé, bornes de l'horloge, signataire, forme),
  BDD `note-signee-hors-ligne.feature` (CE-01 à CE-07, cas `US-555-note-signee-hors-ligne.md`).
- Application : `NoteSigneeHorsLigneApplicationTest` (lot refusé avant rejeu, session rouverte, renvoi, attestation
  au nom du signataire, précision au journal, forme rejouable), `AttestationsHorsLigneEnMemoireTest` (contrat).
- Démarrage, PostgreSQL : `TourneeSurPostgresTest` › note signée hors ligne (attestation jointe à la note, acte
  journalisé, 422 en anglais, ajout seul) et › contrat du dépôt (`ContratDuDepotDesAttestationsHorsLigne`); BDD
  `points-d-entree-de-la-note-signee-hors-ligne.feature` (200, 422, 422, 400, 403, 404).
- Mobile : `signature-hors-ligne.test.ts` (forme, vecteur partagé, file chiffrée, trace), couverture par fichier.
- Architecture : `RefusDuDomaineArchitectureTest` (clés déclarées et traduites).

## Liens

ADR-0041, ADR-0050, ADR-0078, ADR-0090, ADR-0118, ADR-0168 · US-555 · Liquibase 208 · addenda 1 Q24.
