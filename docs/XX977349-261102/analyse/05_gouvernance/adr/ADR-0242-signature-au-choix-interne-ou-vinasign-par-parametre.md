# ADR-0242 — Signature au choix : interne ou VinaSign, par paramètre de l'établissement

- **Statut** : Accepté
- **Date** : 2026-12-12
- **Story** : US-636 (ligne « 26 septies » de `03_roadmap_stories/05_stories_restantes.md`)
- **Exigences** : Devis 20.2 (export sécurisé), 22.1 (remise en fin de contrat), 4.8 (signature des documents),
  7.6 (confirmation par la signature de l'usager)
- **S'appuie sur** : ADR-0024 (paramètres datés de l'établissement, DYN-05), ADR-0093 (sceau VinaSign en mode
  empreinte), ADR-0113 (manifeste d'export scellé), ADR-0126 (signature personnelle par VinaSign), ADR-0209 (signature
  de l'usager sur place), ADR-0237 (paramétrage de base conforme)
- **Migrations** : aucune. Les valeurs s'inscrivent dans la table existante `parametre_etablissement` (ajout seul);
  les trois paramètres sont déclarés par le code du module socle « plateforme ». Le numéro Liquibase 372 réservé à la
  story reste libre.

## Contexte et problème

Décision du 2026-12-12 sur 20.2 et 22.1 : VinaSign est en production (`vinasign.vinaitsolution.com`). Les deux voies
de signature doivent être livrées, et **l'établissement bascule de l'une à l'autre par paramètre, sans code** :
scellement du manifeste d'export, signature des documents, signature de l'usager sur place.

Jusqu'ici le choix était une **propriété de déploiement** (`telesoin.signature-electronique.fournisseur`,
`…par-etablissement.<code>`, `…personnelle.par-etablissement.<code>`, `…sur-place.par-etablissement.<code>`) : il
fallait l'exploitation et un redémarrage pour qu'un établissement change de voie, ce que le critère 1.2 (paramétrage
sans développement) et la décision du 2026-12-12 refusent.

Trois questions restaient à trancher :

1. où vit le paramètre, et dans quel ordre il se combine avec les propriétés existantes;
2. que faire d'une valeur qui nomme un fournisseur que la plateforme n'offre pas;
3. que faire d'une valeur **déjà en vigueur** qui nomme un fournisseur retiré depuis de la configuration.

## Options considérées

### Où vit le choix

1. **Garder les propriétés seules.** Écartée : c'est l'état qui ne répond pas à la décision.
2. **Remplacer les propriétés par le paramètre.** Écartée : une installation qui nomme VinaSign aujourd'hui changerait
   de voie à la mise à jour, et l'exploitation perdrait son défaut global.
3. **Un paramètre DYN-05 par usage, au module socle « plateforme », valeur de base « plateforme » (retenue).** Trois
   champs à choix : `signatureFournisseur` (sceau des actes et du manifeste d'export), `signaturePersonnelleFournisseur`
   (signature personnelle des documents), `signatureSurPlaceFournisseur` (signature de l'usager sur place). Choix
   déclarés : `plateforme`, `interne`, `vinasign`. « plateforme » s'en remet à la configuration, comme avant : rien ne
   change pour un établissement qui n'a rien fixé, et l'administration peut toujours y revenir (un paramètre DYN-05 ne
   s'efface pas, il se remplace).
   - **Ordre de résolution** : paramètre en vigueur (au calendrier de l'établissement) → propriété de l'établissement
     → propriété globale → `interne`.
   - Le module socle plutôt que « dossier-sante » : le sceau sert aussi l'export (plateforme) et la confirmation des
     services rendus; un module désactivé ne doit pas rendre le choix inaccessible.
4. **Un seul paramètre pour les trois usages.** Écartée : la signature personnelle et la signature sur place exigent
   l'interface intégrée de VinaSign (`origine-signataire`), le sceau non; un établissement peut vouloir sceller par
   VinaSign sans imposer la signature en personne.

### Valeur non offerte à la saisie

1. **Déclarer au schéma les seuls choix offerts par la configuration.** Écartée : une valeur fixée quand VinaSign était
   configuré deviendrait invalide au schéma, et la lecture de **tout** le module « plateforme » (fuseau horaire
   compris) échouerait.
2. **Schéma stable, offre restreinte à l'exécution (retenue).** Un port `ValeursOffertes` (application) restreint les
   choix d'un champ à ce que la plateforme offre; `GererLesParametres` l'applique à la liste (l'écran ne propose que
   les voies offertes) et à la saisie (refus typé `ValeurDeParametreNonOfferte`, clé
   `refus.domaine.plateforme.valeur-non-offerte`, 422, rien n'est inscrit). L'implémentation des voies de signature
   (`ValeursOffertesDesVoiesDeSignature`) lit l'offre du domaine `OffreDesVoiesDeSignature` : « plateforme » et
   « interne » toujours, VinaSign pour sceller s'il a son adresse, en personne et sur place s'il a aussi l'origine de
   son interface du signataire. Les autres paramètres gardent tous leurs choix (`ValeursOffertes.toutes()`).

### Valeur en vigueur devenue non offerte

1. **Basculer en silence sur la voie de la configuration.** Écartée : un sceau interne là où l'établissement a exigé
   VinaSign n'a pas la valeur probante qu'il a choisie; la personne croirait l'acte scellé comme convenu.
2. **Refuser le démarrage.** Écartée : les paramètres sont par établissement et en base; un établissement mal réglé
   empêcherait tous les autres de travailler, et la vérification exigerait de lire tous les établissements au
   démarrage.
3. **Refuser à l'usage, en disant quoi corriger (retenue).** `VoiesDeSignatureParParametre` lève
   `VoieDeSignatureNonOfferte` (clé `refus.domaine.signature.voie-non-offerte`) : rien n'est signé par une autre voie,
   le message nomme la voie et le paramètre à corriger. Le contrôle au démarrage des **propriétés** est conservé : un
   fournisseur nommé en propriété mais non configuré refuse toujours le démarrage (ADR-0093, 0126, 0209).

## Conception

- **Domaine** (`domain.signature`, sans dépendance) : `UsageDeSignature` (trois usages, leur clé de paramètre),
  `VoieDeSignature` (objet valeur : code de fournisseur, `plateforme` ou `interne`), `OffreDesVoiesDeSignature`,
  `VoieDeSignatureNonOfferte`; `domain.plateforme.ValeurDeParametreNonOfferte`.
- **Application** : port `VoiesDeSignatureRetenues` (lecture DYN-05 `VoiesDeSignatureParParametre`, ou
  `selonLaPlateforme()`); décorateurs des ports existants, chacun avec la configuration pour repli —
  `ChoixDuFournisseurParParametre` (sceau, donc aussi `ScellementDesArchivesParLeFournisseur`),
  `ChoixDeLaSignaturePersonnelleParParametre` (« interne » retire la signature personnelle; un fournisseur la règle
  par le port `ReglagesDeSignaturePersonnelle` : niveau de l'établissement, origine de l'interface),
  `ChoixDeLaSignatureSurPlaceParParametre` (« interne » : l'usager signe sur l'appareil, ADR-0103). Port
  `ValeursOffertes` au module plateforme.
- **Infrastructure** : `ChoixDeLaSignaturePersonnelleParConfiguration` réalise aussi `ReglagesDeSignaturePersonnelle`;
  `SignaturesSurPlaceParLeFournisseur` reçoit le port `ChoixDeLaSignatureSurPlace` (son constructeur à table de
  propriétés est gardé, avec le même refus au démarrage).
- **Composition** (`ConfigurationSignatureElectronique`) : l'offre se lit des propriétés VinaSign; les trois choix sont
  décorés; `ConfigurationModules` déclare les trois champs au module « plateforme » et passe `ValeursOffertes` à
  `GererLesParametres`.
- **Vérification** : un sceau se vérifie toujours par le fournisseur qui l'a apposé (ADR-0093) : une bascule ne rend
  pas invalides les actes déjà scellés.
- **Interface** : aucun nouvel écran ni point d'entrée. L'écran « Paramètres » existant montre les trois champs par
  leur libellé (`parametre.<cle>.libelle`, fr-CA et en-CA) et chaque voie en mots (`ecran.parametres.choix.plateforme`,
  `.interne`, `.vinasign`). L'OpenAPI ne change pas (`GET`/`PUT /api/administration/parametres…`, même forme; le refus
  422 existant porte la nouvelle clé).

## Conséquences

- L'établissement bascule seul, à une date d'effet, entre la signature interne et VinaSign, pour chacun des trois
  usages; l'historique dit qui a choisi quoi, et à partir de quand.
- Rien ne change pour les établissements existants : la valeur de base « plateforme » reproduit la résolution par
  propriétés.
- Un retrait de VinaSign de la configuration, alors qu'un établissement l'a retenu, bloque la signature de cet
  établissement avec un refus explicite jusqu'à ce que son administration choisisse une voie offerte — volontairement :
  aucune bascule silencieuse.
- Le paramétrage de base (`01_analyse/parametrage-de-base.md`, ADR-0237) documente la valeur de base et
  `ParametrageDeBaseTest` › voiesDeSignature l'épingle.
- Essais : domaine (`VoiesDeSignatureTest`), application (`VoiesDeSignatureApplicationTest`, contrat
  `ValeursOffertesContratTest`), composition (`SignatureAuChoixParParametreTest`), BDD
  (`signature-au-choix.feature`, cas d'essai `US-636-signature-au-choix.md`), contrat sur PostgreSQL et SQL Server
  réels (`SignatureAuChoixSurPostgresTest`, `SignatureAuChoixSurSqlServerTest`), Karma (`parametres.spec.ts`) et e2e
  (EF-4.8-8, EF-4.8-9).

## Suite à donner : offrir VinaSign sur la plateforme OVH

Rien n'a été déployé ni modifié sur OVH ni dans la configuration de production de VinaSign. Pour qu'un établissement
de démonstration puisse choisir VinaSign :

1. **Inscrire Télésoin comme application cliente dans VinaSign production** (`vinasign.vinaitsolution.com`, par
   l'administration de VinaSign) : authentification `private_key_jwt`, portée `empreintes-signer` pour le sceau; pour
   la signature en personne et sur place, les portées de `SignaturePersonnelleVinaSign.PORTEES` et l'origine de
   l'interface du signataire autorisée à s'intégrer à Télésoin.
2. **Générer la paire de clés RSA** du client côté Télésoin; déposer la clé publique (JWK, avec son `kid`) dans
   l'inscription VinaSign; garder la clé privée au coffre, jamais au dépôt.
3. **Renseigner les variables du `.env` OVH** (hors dépôt) : `TELESOIN_VINASIGN_SERVEUR`, `TELESOIN_VINASIGN_EMETTEUR`,
   `TELESOIN_VINASIGN_CLIENT_ID`, `TELESOIN_VINASIGN_CLE_PRIVEE`, `TELESOIN_VINASIGN_KID`, et, pour la signature en
   personne, `telesoin.signature-electronique.vinasign.origine-signataire` et les secrets du webhook
   (`…vinasign.secrets-webhook`); les relayer dans `deploiement/ovh/docker-compose.production.yml`, qui ne les passe
   pas encore au conteneur de l'API.
4. **Redémarrer l'API** : VinaSign apparaît alors dans les choix de l'écran « Paramètres »; laisser
   `TELESOIN_SIGNATURE_FOURNISSEUR` à `interne` — c'est l'établissement qui choisit.
