# ADR-0110 — Le format d'import des factures, configuré par l'établissement

- **Statut** : Proposé
- **Date** : 2026-11-25
- **Exigences** : Devis **9.1** (concordance du facturé, de l'autorisé et du réalisé), **1.2** (configurer sans
  développement du fournisseur)
- **S'appuie sur** : ADR-0067 (facturation et format TFP1), ADR-0071 (facture dans la file des écarts), ADR-0087
  (configuration en ajout seul), ADR-0090 (cloisonnement), ADR-0108 (libellés par clés)
- **Migration** : Liquibase 146
- **Story** : US-463
- **Question ouverte** : 9.1 — format réel des factures et grilles tarifaires de l'organisme

## Contexte et problème

ADR-0067 lit les factures dans un format d'hypothèse, TFP1, écrit dans le code. Le format réel — un par type de
prestataire, sans doute — n'est pas connu; le recevoir aurait exigé un développement et une livraison par format.

## Facteurs de décision

- Le format réel doit n'être qu'un choix de configuration, essayé avant de faire foi.
- Une ligne fautive n'est jamais devinée (ADR-0067); un fichier hostile ne peut ni épuiser la mémoire, ni faire
  évaluer un motif, ni porter une formule dans un tableur.
- Une configuration qui change la lecture d'une pièce comptable est versionnée, motivée, tracée.

## Décision

1. **Une description fermée** (`D/facturation/DescriptionDeFormat`) : structure du fichier (encodage UTF-8,
   Windows-1252 ou ISO-8859-1; séparateur; guillemets; en-tête; lignes à ignorer en tête, en pied, ou par leur début);
   colonne de chaque champ, **par nom ou par position**; écriture des dates (AAAA ou AA, MM, JJ), des décimales, des
   milliers, du signe $; unité du montant (dollars ou cents) et de la quantité (heure, quart d'heure, minute, visite,
   ou celle du tarif); **correspondance** des codes d'unité, de service et de prestataire. TFP1 en est une instance :
   un seul lecteur, `LectureDeFacture`, les lit tous.
2. **Aucune expression fournie par l'usager n'est évaluée** : ni expression régulière, ni motif de date libre, ni
   formule; les motifs du lecteur sont fixes et linéaires.
3. **Bornes** : 2 Mio, 10 000 lignes, 4 000 caractères et 200 champs par ligne, 12 chiffres par nombre (pas d'exposant),
   100 lignes fautives puis arrêt, 500 codes par table. L'encodage est strict : un octet étranger fait refuser le
   fichier. Les octets arrivent tels quels (base64) : c'est le serveur qui décode.
4. **Formules de tableur** : un code de service commence par une lettre ou un chiffre, un NAM n'a que lettres et
   chiffres; les textes de la configuration ne commencent pas par =, +, - ou @. Un message d'erreur donne le numéro de
   la ligne sans recopier ce qu'elle porte.
5. **Versions, essai, mise en vigueur** (`RegistreDesFormats`) : une version ne se modifie pas; elle ne s'active
   qu'après un **essai à blanc réussi** (au moins une ligne, aucune fautive), pour **un prestataire ou pour tous**, avec
   un motif; on revient au format hérité de même. Le prestataire l'emporte sur l'établissement, qui l'emporte sur TFP1.
   Une version déjà essayée se remet en vigueur. Un essai n'enregistre que l'empreinte du fichier et ses comptes : le
   fichier nomme des usagers.
6. **Traçabilité** : la facture porte la version qui l'a lue (`facture_de_prestataire.format_id`); l'unité déclarée
   par la ligne est conservée, et une unité autre que celle du tarif est un écart de plus (`UNITE_DIFFERENTE`). Une
   quantité convertie garde six décimales pour le montant au tarif, et se compare au réalisé au centième. Une ligne au
   code d'un autre prestataire que celui de la facture est refusée.
7. **Autorisation** : permission `facturation.formats.administrer`, en refus par défaut, donnée au rôle de départ
   « pilotage », qui tient déjà les tarifs et voit les NAM qu'un essai affiche; l'établissement peut la donner à un
   autre rôle (DYN-04). Gestes journalisés (`DECRIRE_UN_FORMAT_DE_FACTURE`, `ESSAYER_UN_FORMAT_DE_FACTURE` — clinique —,
   `CHANGER_LE_FORMAT_DES_FACTURES`).
8. **Écran** `/formats-de-factures`, entièrement par clés, en français et en anglais.

Adresses : `GET|POST /api/facturation/formats`, `POST /api/facturation/formats/{format}/essais`,
`POST /api/facturation/formats/{format}/activation`, `POST /api/facturation/formats/retours`,
`GET /api/facturation/partenaires/{partenaire}/format`. `POST /api/facturation/factures` reçoit désormais `fichier`
(base64) au lieu de `contenu`.

## Options écartées

- **Un lecteur codé par format reçu** : une livraison par prestataire; c'est le problème, pas la solution.
- **Expressions régulières ou gabarits saisis** : plus souples, mais exposés à l'épuisement (ReDoS) et illisibles pour
  un pilote.
- **Deviner le séparateur, l'encodage ou la date** : 03/02 se lit de deux façons; une facture ne se devine pas.
- **Format par entente** : une facture nomme son prestataire, non une entente (ADR-0067); à reprendre si l'organisme
  facture par entente.
- **Classeurs Excel, XML, EDI, PDF** : aucun besoin connu; un classeur s'exporte en texte. Un autre lecteur s'ajouterait
  derrière la même description versionnée.
- **Conserver les fichiers essayés** : renseignements personnels sans nécessité.

## Conséquences

- Positives : un format texte délimité reçu de l'organisme se configure en quelques minutes, s'éprouve avant de faire
  foi et se retire aussi vite. Preuves : `LectureDeFactureTest`, `DescriptionDeFormatTest`, `RegistreDesFormatsTest`,
  `FacturationTest`, `GererLesFormatsDeFactureTest`, `RapprocherLesFacturesTest`, `FormatsDeFactureControllerTest`,
  `FormatsDeFactureSurPostgresTest`, `FacturationSurPostgresTest`, `DestructionSurPostgresTest`,
  `DonneesDeLEtablissementSurPostgresTest`, BDD US-463, Karma `formats-de-factures.spec.ts` et
  `modele-de-format.spec.ts`, e2e `formats-de-factures.spec.ts`, EF-9.1-6 à 8.
- Négatives : TFP1 tolère désormais un ordre de colonnes libre et des colonnes de trop, et refuse une ligne dont le NAM
  ou le code porte des signes étrangers; un corps `contenu` n'est plus accepté. Un format dont une cellule s'étend sur
  plusieurs lignes n'est pas lu. Les messages de refus du serveur restent en français.
- Reste (9.1 toujours 🟡) : le **format réel** et un **fichier d'exemple** de chaque prestataire, à décrire à l'écran;
  les **grilles tarifaires** réelles, saisies une à une (un import de grille est proposé, non livré); le réalisé rattaché
  au prestataire (ADR-0067).

## Décisions à faire valider

1. La permission au pilotage plutôt qu'à l'administration (un essai montre des NAM).
2. Le refus, plutôt que l'omission, d'une ligne au code d'un autre prestataire.
3. L'année à deux chiffres lue de 2000 à 2099.
