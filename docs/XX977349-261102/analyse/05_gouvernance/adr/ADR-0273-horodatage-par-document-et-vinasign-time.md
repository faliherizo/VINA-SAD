# ADR-0273 — Horodaté ou simplement signé : une règle par document, et VinaSign Time comme autorité

- **Statut** : Proposé
- **Date** : 2026-12-15
- **Exigences** : Devis **4.8** (signature, approbation, cosignature), **7.6** (confirmation du service), **20.2** et
  **22.1** (données remises et vérifiables hors de la solution)
- **S'appuie sur** : ADR-0041, ADR-0093 (sceau VinaSign sur l'empreinte), ADR-0103 (signature de l'usager), ADR-0113
  (manifeste d'export scellé), ADR-0126 (signature personnelle), ADR-0242 (voies de signature par paramètre)
- **Story** : US-653 · **Migration** : aucune

## Contexte et problème

Télésoin scelle ses signatures de deux façons (ADR-0242) : en interne, ou par VinaSign. Mais la question « faut-il un
horodatage par un tiers? » suivait ce choix sans être posée : jamais en interne, toujours avec VinaSign, quel que soit le
document. Or ce sont deux questions distinctes :

- **signer** dit *qui* s'engage;
- **horodater** prouve *quand*, sans s'en remettre à l'horloge de Télésoin.

VinaSign offre depuis décembre 2026 son autorité d'horodatage, **VinaSign Time** : elle reçoit une empreinte SHA-256 et
rend un jeton RFC 3161. Il faut l'intégrer, et décider document par document.

## Analyse : chaque document que Télésoin fait signer ou remet

Le critère : **la date est-elle elle-même un enjeu de preuve, et l'horloge de Télésoin pourrait-elle être contestée?**

| Document | Qui signe | Décision | Pourquoi |
|---|---|---|---|
| Version de plan d'intervention | Professionnel, puis cosignataires | **Horodaté** | Le plan engage à compter d'une date; ses versions s'opposent par leur date |
| Addenda de note | Auteur | **Horodaté** | Écrit après coup : c'est sa date qui se conteste |
| Manifeste d'une archive d'export (dossier, fin de contrat) | Sceau de la plateforme | **Horodaté** | L'archive quitte Télésoin et se vérifie sans lui, parfois des années plus tard |
| Note d'intervention | Auteur | Signature seule | Datée, signée, puis figée par son empreinte |
| Fiche de formulaire clinique | Auteur | Signature seule | Évaluation de son auteur; si un formulaire recueille un consentement, l'établissement peut exiger l'horodatage |
| Confirmation d'un service rendu | Usager ou représentant, **à la main**, sur place | Signature seule | Signée devant l'intervenant; l'heure de l'appareil et celle du serveur sont déjà consignées |
| Plan remis à l'usager (PDF) | Personne | Ni l'un ni l'autre | Copie de lecture; la version signée fait foi |
| Relevé de facturation (PDF) | Personne | Ni l'un ni l'autre | Document calculé, reproductible à partir des données |
| Attestation de destruction (PDF) | Personne | Ni l'un ni l'autre | Tirée du journal d'effacement, déjà chaîné et ancré chez des témoins externes (ADR-0115) |
| Pièce jointe déposée (partenaire, usager) | Hors de Télésoin | Ni l'un ni l'autre | Télésoin ne signe pas à la place d'un tiers; l'instant du dépôt est journalisé |

Ces décisions sont des **recommandations de la solution**, non un avis juridique : l'établissement les confirme ou les
change. Le Devis ne demande nulle part un horodatage par un tiers.

## Options considérées

### Qui horodate un document signé en interne

1. **Tout sceller par VinaSign.** Écartée : l'établissement qui a choisi la signature interne l'a choisie.
2. **Une colonne « jeton » de plus à côté du sceau.** Écartée : une migration et un second chemin de vérification.
3. **VinaSign Time comme fournisseur de sceau de plus (retenue).** Un jeton RFC 3161 est lui-même un CMS signé : il se
   range à la place de la signature du sceau. Le registre des fournisseurs (ADR-0093) s'étend par ajout, et le sceau est
   vérifié par celui qui l'a apposé, comme les autres.

### Quand l'autorité ne répond pas

1. **Toujours refuser.** Écartée par défaut : un plan de soins n'attend pas une autorité d'horodatage.
2. **Signer sans rien dire.** Écartée : le sceau doit dire vrai.
3. **Trois exigences, au choix de l'établissement (retenue)** : `non-requis`, `si-offert` (signé quand même en cas de
   panne, et le sceau porte « non horodaté »), `requis` (rien n'est signé sans jeton).

### Comment vérifier un jeton

1. **Par VinaSign.** Écartée : sa route publique vérifie des signatures, non des jetons nus, et il faudrait être en ligne.
2. **Dans Télésoin, hors ligne (retenue)** : l'empreinte, la signature, puis la chaîne de certificats jusqu'à une
   autorité **déclarée** dans la configuration. Sans cette dernière condition, n'importe qui fabriquerait un jeton valide.

## Décision

- **Domaine** : `DocumentAHorodater` (ce qui se signe, et la recommandation), `ExigenceDHorodatage`,
  `HorodatageNonOffert`; le port `ServiceDeSignatureElectronique` dit s'il horodate (`horodate()`).
- **Application** : `FournisseursDeSignatureElectronique.sceller(établissement, document, empreinte)` applique la règle;
  `ExigencesDHorodatageParParametre` lit six paramètres DYN-05 du module « plateforme ». « Obligatoire » n'est proposé
  que si un fournisseur tiers est configuré.
- **Infrastructure** : `HorodatageVinaSignTime` (`POST /api/v1/timestamps`, portée OAuth `horodatage`), `JetonRfc3161`,
  `AncresDHorodatage`. **Seule l'empreinte sort de Télésoin.** Le jeton reçu est vérifié avant d'être conservé.
- **Configuration** : `TELESOIN_VINASIGN_ANCRES_HORODATAGE`, un ou plusieurs certificats publics en PEM. Vide : VinaSign
  Time n'est pas offert, et rien ne change.

## Conséquences

- L'établissement qui n'a rien réglé garde la signature interne; ses plans, addenda et archives gagnent un horodatage dès
  que la plateforme configure VinaSign Time.
- Un établissement qui scelle par VinaSign garde un sceau toujours horodaté : `non-requis` ne retire rien.
- Un type de document ajouté sans règle d'horodatage fait échouer `HorodatageDesDocumentsArchitectureTest`.
- `bcpkix` (Bouncy Castle), déjà présent pour les essais, entre au livrable.
- **Limites** : la révocation du certificat de l'autorité n'est pas interrogée. Un jeton se juge à l'instant qu'il atteste;
  le renouvellement de la preuve au-delà de la vie des algorithmes n'est pas traité. Sur la démonstration, VinaSign Time
  signe avec une clé logicielle et une autorité de démonstration (VS-ADR-018) : ses jetons prouvent le fonctionnement, non
  une valeur juridique.
- **Reste à l'organisme** : confirmer le tableau ci-dessus.
