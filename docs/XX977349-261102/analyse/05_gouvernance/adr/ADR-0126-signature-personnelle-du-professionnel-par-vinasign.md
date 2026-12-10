# ADR-0126 — La signature personnelle du professionnel par VinaSign : session intégrée, identité attestée par Télésoin

- **Statut** : Proposé
- **Date** : 2026-11-26
- **Exigences** : Devis **4.8** (signature électronique, approbation, cosignature); point ambigu 4.8 (**D-04**, niveau
  LCCJTI) laissé ouvert : le niveau exigé se configure
- **Prolonge** : ADR-0041 (signature, cosignature, approbation; une preuve d'identité par acte), ADR-0093 (port
  `ServiceDeSignatureElectronique`, sceau VinaSign en mode « empreinte »), ADR-0025 (réauthentification), ADR-0090
  (sécurité au niveau des lignes); VinaSign VS-ADR-004, VS-ADR-005, VS-ADR-007 (VS-044, VS-046), VS-ADR-008 (VS-055)
- **Migration** : Liquibase 167 · **Story** : US-496

## Contexte et problème

L'ADR-0093 scelle chaque acte du **cachet de la plateforme** VinaSign : la preuve tierce porte sur l'empreinte, mais
c'est Télésoin seul qui atteste que telle personne a signé. Si l'organisme répond à D-04 qu'il faut une **signature
personnelle** du professionnel, celle-ci doit se faire chez VinaSign, par la personne elle-même, sans qu'aucun
renseignement de santé ne quitte Télésoin — et sans changer le comportement des établissements qui n'en demandent pas.

## Options envisagées

1. **Attendre la réponse à D-04.** Rien à refaire si la réponse surprend, mais une réponse « signature personnelle »
   exigerait un lot entier.
2. **Mode « document » de VinaSign** (PDF déposé) : VinaSign deviendrait dépositaire de dossiers de santé (écarté par
   l'ADR-0093 et VS-ADR-005).
3. **Une enveloppe VinaSign à plusieurs signataires ordonnés par document** (auteur, puis cosignataire) : le
   cosignataire n'est connu qu'au moment de son acte (le **rôle** décide, ADR-0041), pas à la signature de l'auteur.
4. **Une enveloppe « empreinte » par acte, signataire « utilisateur de l'application » attesté par Télésoin, session
   intégrée en iframe, choix par établissement (retenue).**

## Décision

- **Port du domaine `ServiceDeSignaturePersonnelle`** (`ouvrir`, `issue`, `annuler`), objets valeur
  `DemandeDeSignaturePersonnelle` (empreinte, référence opaque, `SignataireAtteste`, `NiveauDeSignature`, langue),
  `PreuveDAuthentification` (`auth_time`, `amr`), `SessionDeSignaturePersonnelle`, `IssueDeSignaturePersonnelle`;
  agrégat `SignaturePersonnelleEnCours` (ce qui a été demandé et son état : `EN_COURS`, `SIGNEE`, `CONCLUE`,
  `REFUSEE`, `EXPIREE`, `ANNULEE`); `PreuveDeSignaturePersonnelle` conservée avec l'acte.
- **Adaptateur `SignaturePersonnelleVinaSign`** (RestClient, contrat OpenAPI v1, sans le SDK — même raison qu'à
  l'ADR-0093) :
  - jeton *client credentials* `private_key_jwt` aux portées `enveloppes-creer signataires-gerer enveloppes-envoyer
    enveloppes-lire sessions-creer empreintes-signer`;
  - `POST /api/v1/envelopes` (mode `empreinte`, `Idempotency-Key`, référence externe
    `telesoin-sha256-<empreinte>-<référence>` : **seule l'empreinte part**), `PUT …/signers` (type
    `utilisateur-application`, `sujetExterne` = compte Télésoin, niveau), `POST …/send`, puis
    `POST …/sessions` (`signer`, `refuser`) avec l'**attestation** (`AttestationsVinaSign`) : JWT RS256 de la clé de
    Télésoin, `iss` = client_id, `aud` = émetteur + `/attestations`, `sub`, **`amr` réel** de la session, `auth_time`,
    `jti`, 60 s;
  - à la conclusion, `GET /api/v1/envelopes/{id}` : la référence externe doit porter l'empreinte demandée; signée,
    l'empreinte est scellée par le cachet horodaté (CMS CAdES, RFC 3161, `POST /api/v1/empreintes/signature`);
    `POST …/cancel` pour l'abandon (un 409 — enveloppe déjà close — est acquis).
- **`amr` réel** : la session HTTP retient les méthodes que Télésoin a vérifiées lui-même — `pwd` (mot de passe),
  `otp` (code temporel du second facteur; un code de secours n'en est pas un), rien pour l'identité d'un fournisseur
  fédéré — à la connexion et à chaque réauthentification (`OuvrirUneSession.reauthentifierAvecLesMethodes`,
  `EtablirLaSessionHttp.constaterLesMethodes`). L'ouverture est un **acte de signature** pour la porte du transport
  (`POST …/signature-personnelle` : preuve fraîche exigée et consommée, ADR-0041); c'est cette preuve qui est attestée.
- **Choix par configuration, jamais par condition métier** : `telesoin.signature-electronique.personnelle.par-etablissement.<code>=vinasign`,
  niveau `…personnelle.niveau` (défaut **`renforce`**, D-04 reste ouverte) et `…personnelle.niveau-par-etablissement.<code>`;
  VinaSign n'est offert que si `…vinasign.serveur` **et** `…vinasign.origine-signataire` sont renseignés; une exigence
  sans fournisseur configuré **fait refuser le démarrage**. **Défaut : aucune exigence**, comportement de l'ADR-0093.
- **Cas d'utilisation `SignerEnPersonne`** : `ouvrir` (mêmes contrôles que l'acte, sans écrire —
  `SignerLesDocuments.preparer` —, puis enveloppe et session), `conclure` (état relu chez VinaSign, **jamais l'avis du
  navigateur seul**; empreinte scellée = empreinte demandée = empreinte du contenu relu; acte, sceau, preuve et
  clôture **dans une même transaction**, `ScellementDesSignatures.consignerEnPersonne`), `annuler`. Un établissement
  qui exige la signature personnelle **refuse l'acte direct** (409). L'état du document (`VueDuDocument`) porte
  l'exigence, le niveau, l'origine et la dernière signature personnelle de la personne.
- **Webhooks** (`POST /api/integrations/vinasign/evenements`) : signature `t=…,v1=HMAC-SHA256(t.corps)` vérifiée
  contre un ou deux secrets actifs (rotation), tolérance 5 min, comparaison en temps constant (`EvenementsVinaSign`);
  sans secret configuré, 404. Chaque événement est consigné **une fois** (`evenement_de_signature_recu`, clé fournisseur
  × identifiant : idempotent), puis l'état annoncé (`signer.signed`, `signer.declined`, `envelope.expired`,
  `envelope.cancelled`) s'applique à la signature désignée. **Un webhook ne consigne jamais d'acte.** Motif de
  contournement `fournisseur-de-signature` (l'enveloppe désigne la signature avant que son établissement soit connu).
- **Persistance** (Liquibase 167) : `signature_personnelle` (état), `preuve_de_signature_personnelle` (ajout seul,
  `signatures_en_ajout_seul`), `evenement_de_signature_recu` (ajout seul, sauf fin de contrat); cloisonnées
  (ADR-0090), emportées par l'export, effacées par les destructions.
- **Interface** : le panneau « Signature » ouvre, quand l'établissement l'exige, la fenêtre « Signer avec VinaSign »
  (dialogue natif) qui intègre l'iframe selon le contrat de `@vinasign/embed` (reproduit, non publié) : adresse
  vérifiée (origine configurée, https, `/integre/{jeton}`), iframe titrée, `referrerpolicy="origin"`, `allow=""`, avis
  écoutés **de la seule origine configurée et de la seule iframe créée**. `signed` → conclusion par le serveur; refus,
  erreur, fermeture → abandon. Une signature faite chez VinaSign mais non consignée se consigne depuis le panneau. La
  vérification dit la preuve personnelle (enveloppe, niveau, méthodes, instants). CSP : `frame-src 'self'` plus
  `TELESOIN_VINASIGN_ORIGINE` (point d'entrée de l'image).

## Options écartées

- Croire l'avis `signed` du navigateur : un message `postMessage` se forge; la conclusion relit l'état par l'API.
- Consigner l'acte à la réception du webhook : il faudrait reconstituer le contexte d'autorisation de la personne
  hors de sa requête; le webhook ne fait que tenir l'état à jour.
- Une seule enveloppe à signataires ordonnés pour signature et cosignature (option 3).

## Conséquences

- Positives : l'organisme choisit, par établissement et sans livraison, entre sceau de plateforme et signature
  personnelle, et le niveau; la preuve personnelle (enveloppe, CMS horodaté, niveau, `amr`, `auth_time`) est
  conservée en ajout seul et vérifiable au panneau; aucun renseignement de santé transmis.
- Essais : contrat du port (`ContratDuServiceDeSignaturePersonnelle`) contre le **vrai serveur VinaSign en
  conteneurs** (`SignaturePersonnelleVinaSignContratTest` : 11 essais, dont niveau renforcé refusé sans `otp`, simple
  accepté, CMS vérifiable) et contre le simulateur étendu (`SignaturePersonnelleVinaSignSimuleeTest`); domaine
  `SignaturePersonnelleTest`; application `SignerEnPersonneTest`; BDD US-496 (CE-01 à CE-08); points d'entrée et
  webhooks sur PostgreSQL (`SignaturesPersonnellesSurPostgresTest`); Karma; e2e
  `signature-personnelle-vinasign.spec.ts` (iframe simulée sur l'origine VinaSign).
- **Défauts et limites de VinaSign relevés** (non corrigés dans son dépôt) :
  1. **L'écran du signataire ne sait pas signer une enveloppe « empreinte »** : `parcours.ts` charge toujours
     `GET /api/v1/signataire/document` avant d'offrir la signature; pour une enveloppe sans document, le serveur
     répond 4xx (`document-absent`) et le parcours passe en erreur. L'API du signataire, elle, accepte la signature.
     Bloquant pour l'usage réel de l'iframe; les essais jouent le signataire par l'API. Éprouvé par
     `SignaturePersonnelleVinaSignContratTest.documentAbsentDUneEnveloppeEmpreinte`.
  2. **Une enveloppe « empreinte » ne porte pas d'empreinte** : `NouvelleEnveloppe` n'a pas de champ `sha256`; la
     finalisation d'une enveloppe « empreinte » ne produit **aucun CMS par signataire** (VS-ADR-005 l'annonce). Télésoin
     lie l'enveloppe au contenu par la référence externe et scelle l'empreinte par le cachet à la conclusion.
  3. **Contrat OpenAPI erroné** : le corps de `POST /envelopes/{id}/sessions` y est décrit par un schéma `Demande` de
     la marque (`couleurPrimaire`, `logo`…), collision de noms des records `Demande`; un SDK engendré enverrait un
     mauvais corps.
  4. **Aucun type de signataire « sur place » sans courriel ni attestation** (`invite` exige un courriel, qui déclenche
     une invitation; `utilisateur-application` exige une attestation), et aucune API pour en déclarer un par
     organisation : bloque la signature de l'usager en session intégrée (voir « Reste »).
- **Reste** :
  - **Signature de l'usager** sur place, représentant légal compris : **livrée pour la confirmation de service 7.6
    par ADR-0209** (US-606), derrière le même port (`SignatairePersonnel` s'ouvre à `SignataireSurPlace`), une fois
    les défauts 1 à 4 ci-dessus corrigés sur la branche `correctifs-telesoin` de VinaSign (VS-ADR-010, VS-142,
    VS-143). Le consentement par finalité (ADR-0028) par la même voie reste à faire.
  - Le niveau exigé (D-04) et l'enregistrement de Télésoin chez VinaSign (portées, JWKS, origine déclarée, destination
    de webhooks et secret) : exploitation et organisme.
  - Une identité fédérée n'atteste aucune méthode : au niveau renforcé, elle passe par la réauthentification locale
    (mot de passe et code) ou attend que l'`amr` du fournisseur d'identités soit relayé.
  - La CSP `frame-src` n'est éprouvée que par lecture du point d'entrée, pas dans un navigateur sous la politique de
    production; la livraison réelle des webhooks par le serveur VinaSign en conteneur n'est pas éprouvée (format
    vérifié contre `SignatureWebhook` de VinaSign).
