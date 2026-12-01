# ADR-0170 — Statistiques à I-CLSC en HL7 v2.x vers Mirth, repli par fichier; périmètre SAD des intervenants assignés

- **Statut** : Accepté, réalisé (2026-12-01). Remplace, pour le sens sortant, le format TSI1 et le périmètre de
  l'ADR-0064; le sens entrant (ADR-0112) est inchangé.
- **Date** : 2026-12-01
- **Exigences** : devis **2.6** et **19.8**, précisés par l'addenda 1 (**Q6**, **Q7**, **Q22**, **Q23**); 19.3, 19.5,
  19.6
- **Story** : US-554
- **Migration** : Liquibase 206 (commentaires seulement)
- **S'appuie sur** : ADR-0063 (moteur HL7 v2, journal d'interface), ADR-0064 (réservation, dépôt SFTP), ADR-0066
  (émission MLLP), ADR-0152 (TLS mutuel, accusé borné), ADR-0169 (programmes-services du cadre normatif)

## Contexte et problème

L'addenda 1 précise l'interopérabilité avec I-CLSC :

- **Q6, Q7** — données statistiques; mode privilégié : **transmission directe vers l'engin d'intégration Mirth
  Connect**; à défaut, **transmission par fichier**; messages au standard **HL7 v2.x**.
- **Q22** — le périmètre vise les **activités SAD**; les autres programmes CLSC sont hors périmètre, sauf s'ils sont
  associés à une prestation SAD.
- **Q23** — la **création d'une demande ne génère pas de statistique**; seules les **interventions directes ou
  indirectes des intervenants assignés** en produisent.

Le lot J2 (ADR-0064) transmettait par lots TSI1 en SFTP les ouvertures, statuts, assignations et fermetures des
demandes, et les interventions. Il manquait la transmission directe en HL7 v2.x, le repli, et il transmettait trop.

Le **profil HL7 attendu par I-CLSC (types de messages, segments, nomenclatures) n'est pas public** : aucun document
de l'appel d'offres ni de l'addenda ne le donne. Il ne peut pas être présenté comme connu.

## Facteurs de décision

- Une statistique part une fois, et rien ne se perd si l'engin ou le serveur de fichiers est indisponible.
- Le canal direct est le mode privilégié; le fichier n'est qu'un repli, et un **refus** de l'engin (AE, AR) n'est pas
  une indisponibilité : le contourner par un fichier masquerait l'erreur.
- Le format est une hypothèse : il doit se régler sans livraison, et se remplacer sans toucher à la réservation, au
  journal ni au transport.
- Le contenu envoyé par MLLP et celui déposé par fichier doivent être les mêmes, pour qu'un message reçu deux fois se
  reconnaisse.
- Le périmètre SAD est réglable par l'établissement (mandat « tout dynamique »), sans code en dur.

## Options considérées

### Transport

1. **Un message HL7 par statistique, MLLP vers Mirth; repli : les messages non partis, déposés en un fichier de lot
   HL7 v2 (FHS/BHS … BTS/FTS) par SFTP** — retenue.
2. Garder le lot TSI1 en SFTP comme repli, et ajouter HL7 en direct. Écartée : deux contenus pour la même statistique,
   impossibles à rapprocher par l'identifiant de contrôle; Q7 demande des messages HL7 v2.x.
3. Un lot HL7 entier par MLLP (mode lot). Écartée : un accusé pour tout le lot, et un refus partiel forcerait à tout
   renvoyer; Mirth traite plus simplement un message par trame.

### Format (hypothèse)

1. **DFT^P03 (transaction financière détaillée), version 2.5, segment FT1 et un segment local ZIC** — retenue comme
   hypothèse par défaut, réglable. FT1 est la structure HL7 v2 consacrée au relevé d'une activité réalisée : date,
   type de transaction, code de l'acte, quantité, exécutant, référence commune aux corrections.
2. ADT^A08 avec un segment Z. Écartée par défaut : ADT décrit une visite, non une activité comptée; reste possible
   par réglage du type.
3. ORU^R01 (observation). Écartée : une statistique n'est pas un résultat clinique.

### Périmètre SAD (Q22)

1. **Attribut booléen `prestationSad` du service offert, vrai par défaut** — retenu. Dans Télésoin, une intervention
   est une prestation : c'est le service rendu qui dit si l'activité est du SAD, ce qui couvre « sauf s'ils sont
   associés à une prestation SAD ».
2. Filtrer par programme de la demande. Écartée : une intervention n'a pas toujours de demande, et un programme hors
   SAD peut porter une prestation SAD (la réponse à Q22 le dit); le programme ne décide donc pas.

## Décision

### Domaine (`domain.interfacage`)

- `FaitICLSC` devient une **statistique** : natures `INTERVENTION` et `CORRECTION` seulement (les natures de demande
  sont retirées : Q23), `Prestation` (type `DIRECTE`/`INDIRECTE`, intervenant assigné, issue, durée); refus à clé.
- `GabaritHl7ICLSC` — l'hypothèse réglable : en-tête (MSH-9 type, MSH-12 version, MSH-5 application, MSH-6
  installation), autorité de l'identifiant I-CLSC (PID-3.4), nom du segment local; chaque réglage validé pour qu'il ne
  casse pas le message. `hypotheseParDefaut()` : `DFT^P03^DFT_P03`, `2.5`, `ICLSC`, `MIRTH`, `ICLSC`, `ZIC`.
- `MessageStatistiqueICLSC` — le message :

  | Segment | Contenu (hypothèse) |
  |---|---|
  | MSH | `TELESOIN`, établissement, destinataire du gabarit, horodatage au fuseau de l'établissement, type, identifiant de contrôle (20 caractères), `P`, version |
  | EVN | déclencheur (MSH-9.2), horodatage |
  | PID | PID-3 = identifiant I-CLSC `^^^<autorité>^PI` — ni nom ni NAM |
  | PV1 | PV1-2 = `O` (prestation externe), sans séjour |
  | FT1 | FT1-2 clé de la version; FT1-4 date de l'intervention; FT1-5 date d'envoi; FT1-6 `CG` (intervention) ou `AJ` (correction); FT1-7 code du service (code externe, à défaut code); FT1-10 durée en minutes; FT1-20 intervenant assigné; FT1-23 service rendu, commun à l'intervention et à ses corrections |
  | ZIC | `DIRECTE`/`INDIRECTE`, `INTERVENTION`/`CORRECTION`, issue consignée |

- `LotHl7ICLSC` — le fichier de repli : `FHS`, `BHS`, les messages tels quels, `BTS` (nombre), `FTS`; nommé
  `<numéro>.hl7`, idempotent.
- `LotICLSC` (TSI1 sortant) est retiré; le format TSI1 et son empreinte passent à `LotRecuDICLSC` (sens entrant).
- Port `SourcesICLSC` : `reserver(établissement, statistique, identifiant de contrôle, message)`.

### Application

`TransmettreAICLSC` : chaque passage consigne au journal (flux `iclsc`, sortant, chiffré) chaque statistique nouvelle
en message HL7, la réserve **dans la même transaction**, puis remet les messages en souffrance et les nouveaux : AA →
traité; AE → en erreur (remis au passage suivant), AR → rejeté, avec l'explication de l'engin, **sans repli**; engin
injoignable → ce message et les suivants du passage partent ensemble dans **un fichier de repli** (l'engin n'est plus
tenté avant le passage suivant); dépôt impossible → en erreur, remis à l'identique, même identifiant de contrôle. Les
lots TSI1 consignés avant cette décision se redéposent tels quels (`.tsi`), jamais par MLLP.

### Infrastructure

`SourcesICLSCJdbc` : une version de service rendu produit une statistique si elle **vaut** (confirmation, ou correction
**approuvée**), si le service a été **réalisé** (en tout ou en partie) à cette version ou avant, si l'occurrence a un
**intervenant assigné** (l'auteur s'il est assigné, sinon le premier assigné), et si le service offert n'est pas marqué
**hors SAD**; directe ou indirecte selon l'attribut `direct` du mode d'intervention planifié (ADR-0045). Les
événements de demande ne sont plus lus (Q23). Seuls les usagers qui portent l'identifiant I-CLSC (ADR-0064).

### Bootstrap

- `emetteurVersICLSC` : `EmetteurMllp` sous `telesoin.interfaces.iclsc.mllp.*` (hôte, port, encodage, délai, TLS
  mutuel, ADR-0152); sans hôte, chaque envoi échoue et tout part par le repli.
- `gabaritHl7ICLSC` : `telesoin.interfaces.iclsc.hl7.{type,version,application,installation,autorite,segment-z}`;
  un réglage invalide fait refuser le démarrage.
- `OrdonnanceurDeLaTransmissionICLSC` : toutes les **15 minutes** par défaut (`telesoin.interfaces.iclsc.horaire`),
  au lieu d'une fois la nuit — une transmission directe n'attend pas le lendemain.
- Référentiel `service-offert` : attribut `prestationSad` (booléen, vrai par défaut), libellé fr/en.

### Bac à sable

Mirth et I-CLSC ne sont **pas joints** : ils sont simulés par du code. `TransmissionICLSCSurPostgresTest` démarre un
**écouteur MLLP réel** (`EcouteurMllp`) qui accuse AA ou se tait au-delà du délai, et un **serveur SFTP réel** (Apache
MINA SSHD). Le banc `vina-banc-hl7` (récepteur MLLP à accusé réglable, banc SFTP) peut tenir le même rôle hors essais.

## Conséquences

- Positives : Q6, Q7, Q22 et Q23 sont couverts sur bac à sable; un même identifiant de contrôle par MLLP et par
  fichier rend le doublon reconnaissable; le format se règle sans livraison; le suivi des interfaces et la reprise
  (`RepriseSortante`) restent ceux de l'ADR-0063.
- Négatives : le **format est une hypothèse**; si I-CLSC impose un autre profil que ce que le gabarit sait régler (par
  exemple d'autres segments), un nouvel adaptateur de format est à écrire — la réservation, le journal et le transport
  restent. Les ouvertures, statuts, assignations et fermetures de demandes ne sont plus transmis : Q23 dit qu'ils ne
  sont pas des statistiques; si le cadre normatif exige ces dates pour un autre usage que les statistiques, une source
  de plus se rattachera au même port.
- Un message reçu par MLLP dont l'accusé se perd est déposé aussi par fichier : le destinataire reconnaît le doublon
  par MSH-10 (même contenu).
- Les réservations faites sous TSI1 restent valides : une version de service rendu déjà transmise ne repart pas.

## Décisions à faire valider (⛔ externe)

1. **Profil HL7 v2.x d'I-CLSC via Mirth** : type de message, version, segments, nomenclature des services et des
   types d'intervention, champ de l'intervenant, identifiant de l'usager et son autorité (QR-24).
2. **Point MLLP de l'engin Mirth** de l'organisme (hôte, port, TLS, certificat client) et **dépôt de fichiers** de
   repli (serveur, répertoire, format de fichier accepté).
3. **Fréquence** attendue (15 minutes par défaut).
4. **Services hors SAD** : liste à marquer par l'établissement (attribut `prestationSad`).

## Preuves

- Domaine : `StatistiquesICLSCTest` (statistique, gabarit, message lu par `MessageHl7`, fichier de repli),
  `ReceptionICLSCTest` (format TSI1 entrant déplacé).
- Application : `TransmettreAICLSCTest` (MLLP AA, AE/AR sans repli, repli par fichier, engin et dépôt muets puis
  reprise, suivi et reprise par le pilote, lot TSI1 antérieur, identifiant en double); BDD
  `statistiques-iclsc.feature` (US-554 CE-01 à CE-04).
- Bootstrap : `OrdonnanceurDeLaTransmissionICLSCTest` (engin, gabarit réglé et refusé, ordonnanceur);
  `TransmissionICLSCSurPostgresTest` (PostgreSQL, MLLP et SFTP réels); BDD
  `perimetre-des-statistiques-iclsc.feature` sur PostgreSQL (US-554 CE-01 à CE-08 : demande, directe, indirecte, sans
  assigné, hors SAD, non réalisée, corrections, sans identifiant).
