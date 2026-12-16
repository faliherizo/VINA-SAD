# Systèmes externes — démonstration

> Scénario de démonstration filmé de la campagne **US-628**. Méthode, ordre du film et contrôles : [README](README.md).
> Écrit par `outils/ecrire-les-scenarios-du-film.mjs` à partir de sa source unique,
> [`donnees/profil-systemes-externes.json`](donnees/profil-systemes-externes.json) : corriger le JSON, jamais ce fichier.

| | |
|---|---|
| Comptes | dr.gagnon, inf.tremblay et l'administration de l'établissement, selon la diapositive |
| Rôles | `ROLE_TS_PILOTAGE`, `ROLE_TS_INTERVENANT`, `ROLE_TS_ADMINISTRATION` |
| Surface | Application web, 1280 × 800 |
| Place dans le film | Acte 13 du film : les systèmes externes simulés, et la signature électronique |

**Préalables, hors champ** :

- La pile de tournage est montée avec `TELESOIN_TOURNAGE_SYSTEMES=oui` (`deploiement/pile-de-tournage.sh`) : systèmes simulés et VinaSign de bac à sable.
- Aucun système réel n'est joint. Chaque page d'un système simulé le dit, et dit ce qu'il remplace.

**Remise en état** :

- Le récepteur simulé, l'annuaire et les paramètres de signature reviennent à leur état d'origine.

## Plan de la présentation

| Diapositive | Exigence | Critère(s) | Écran | Durée cible |
|---:|---|---|---|---:|
| 1 | Transmission à I-CLSC | 2.6 | `/interfaces` | 1 min 15 s |
| 2 | Transmission à I-CLSC | 2.6 | `/interfaces` | 1 min 00 s |
| 3 | Interface avec I-CLSC, qui demeure le système source | 19.8 | `/faits-iclsc` | 1 min 15 s |
| 4 | Changements de situation venant des systèmes sources | 5.4 | `/changements-de-situation` | 1 min 10 s |
| 5 | Versement des notes au dossier clinique informatisé | 19.10 | `/interfaces` | 1 min 05 s |
| 6 | Identité de l'usager reçue de l'index patient | 19.9 | `/registre-usagers` | 1 min 10 s |
| 7 | Connexion par le service d'identité de l'organisme | 18.1 | `/connexion` | 1 min 10 s |
| 8 | Signature, approbation et cosignature | 4.8 | `/parametres` | 1 min 00 s |
| 9 | Signature, approbation et cosignature | 4.8 | `/usagers/11111111-1111-4111-8111-111111111111/plans` | 1 min 15 s |
| 10 | Plusieurs mécanismes de confirmation selon le profil | 7.6 | `/agenda/occurrences/:occurrence/service-rendu` | 1 min 15 s |
| 11 | Communications protégées, limitées aux destinataires autorisés | 10.1 | `/usagers/:identifiant/fiche` | 1 min 15 s |
| 12 | Réaffectation rapide d'une route | 6.5 | `/notifications` | 1 min 00 s |
| 13 | Routes sur une carte : séquence, distances et temps | 6.3 | `/routes` | 1 min 15 s |
| 14 | Documents et médias joints au dossier | 3.7 | `/usagers/11111111-1111-4111-8111-111111111111/documents` | 1 min 00 s |
| | **Total** | | | **16 min 05 s** |

## Diapositive 1 — Transmission à I-CLSC (critère 2.6)

**Ce que montre la diapositive** : Une intervention confirmée part à I-CLSC en un message HL7; I-CLSC simulé l'accuse, et son journal le prouve.

- **Carton-titre** (4 s, README § 4.1) : « 2.6 — Transmission à I-CLSC » — systèmes externes — DEMO-EXT-01.
- **Compte** : clé `pilote`.
- **Écran** : `/interfaces` — titre « Suivi des interfaces ».
- **État de départ** : Écran de connexion.

| # | Geste | Ce que l'on doit voir | Narration (voix « Amélie ») |
|---:|---|---|---|
| 1 | Se connecter, puis ouvrir la page de la connexion à I-CLSC simulé | Le schéma : Télésoin, le protocole, le système simulé; puis les réglages de la connexion | Aucun accès au vrai I-CLSC n'est encore fourni. Un I-CLSC simulé par VINA tient sa place. Télésoin s'y connecte par le protocole hospitalier usuel, HL7 sur MLLP. |
| 2 | « Suivi des interfaces », ligne du flux `iclsc` | Le flux sortant, ses messages traités et leurs délais | Une visite vient d'être confirmée chez Louise Tremblay. Au suivi des interfaces, le flux vers I-CLSC compte le message. |
| 3 | Flux `iclsc`, « Afficher les messages », « Lire le contenu » | Le message accepté, puis son texte | Le message est traité : I-CLSC l'a accepté. Voici son contenu exact. |
| 4 | Ouvrir le journal d'I-CLSC simulé | Le même message, reçu et accusé | De l'autre côté, le journal d'I-CLSC simulé montre le même message, reçu et accusé. |

**Contrôles** :

- Hors champ : le journal montré est celui du système simulé, lu à l'instant; vide, la diapositive échoue.
- Le contenu reçu porte l'identifiant I-CLSC de l'usagère.
- Commun à toutes les diapositives : README § 6.1.

**Fin et suite** : Le dernier écran reste affiché; la diapositive suivante rouvre Télésoin.

## Diapositive 2 — Transmission à I-CLSC (critère 2.6)

**Ce que montre la diapositive** : L'engin d'intégration ne répond plus : les messages partent en fichier, rien n'est perdu.

- **Carton-titre** (4 s, README § 4.1) : « 2.6 — Transmission à I-CLSC » — systèmes externes — DEMO-EXT-02.
- **Compte** : clé `pilote`.
- **Écran** : `/interfaces` — titre « Suivi des interfaces ».
- **État de départ** : L'écran de la diapositive, ouvert hors champ : la précédente finit chez un système simulé.

| # | Geste | Ce que l'on doit voir | Narration (voix « Amélie ») |
|---:|---|---|---|
| 1 | Ouvrir la page de la connexion par fichier | Le schéma : Télésoin, le protocole, le système simulé; puis les réglages de la connexion | Et si le canal tombe en panne ? On coupe la liaison. Télésoin dépose alors ses messages dans un fichier, par transfert protégé SFTP. |
| 2 | « Suivi des interfaces », ligne du flux `iclsc` | Les compteurs du flux | Le suivi montre le flux : le message de la seconde visite est parti quand même. |
| 3 | Ouvrir le journal du dépôt simulé | Le fichier relevé et son verdict | Chez I-CLSC simulé, le fichier est arrivé : il est relevé et vérifié. |

**Contrôles** :

- Hors champ : le journal montré est celui du système simulé, lu à l'instant; vide, la diapositive échoue.
- Le récepteur simulé est réglé sur « coupure » avant la visite, puis rétabli.
- Commun à toutes les diapositives : README § 6.1.

**Fin et suite** : Le dernier écran reste affiché; la diapositive suivante rouvre Télésoin.

## Diapositive 3 — Interface avec I-CLSC, qui demeure le système source (critère 19.8)

**Ce que montre la diapositive** : I-CLSC dépose un lot de faits; Télésoin le relève, et l'équipe décide de chacun.

- **Carton-titre** (4 s, README § 4.1) : « 19.8 — Interface avec I-CLSC, qui demeure le système source » — systèmes externes — DEMO-EXT-03.
- **Compte** : clé `pilote`.
- **Écran** : `/faits-iclsc` — titre « Reçus d’I-CLSC ».
- **État de départ** : L'écran de la diapositive, ouvert hors champ : la précédente finit chez un système simulé.

| # | Geste | Ce que l'on doit voir | Narration (voix « Amélie ») |
|---:|---|---|---|
| 1 | Ouvrir la page des lots d'I-CLSC simulé | Le schéma : Télésoin, le protocole, le système simulé; puis les réglages de la connexion | La connexion marche aussi dans l'autre sens. I-CLSC dépose des lots; Télésoin les relève et en vérifie l'empreinte. |
| 2 | Ouvrir le journal du lot déposé | Le lot, ligne par ligne, avec son empreinte | Voici le lot déposé par I-CLSC simulé : une demande et un statut, pour Louise Tremblay. |
| 3 | « Reçus d'I-CLSC » | Les faits reçus, rapprochés de l'usagère | Dans Télésoin, les deux faits sont arrivés, rapprochés du bon dossier. |
| 4 | « Accepter », puis afficher les faits décidés | Le fait accepté, par qui et quand | I-CLSC reste le système source : rien ne s'applique d'office. Le pilote accepte, et sa décision est consignée. |

**Contrôles** :

- Le nombre de faits à décider baisse d'un après l'acceptation.
- Commun à toutes les diapositives : README § 6.1.

**Fin et suite** : Le dernier écran reste affiché; la diapositive suivante rouvre Télésoin.

## Diapositive 4 — Changements de situation venant des systèmes sources (critère 5.4)

**Ce que montre la diapositive** : Un hôpital simulé annonce une admission; l'équipe suspend les services.

- **Carton-titre** (4 s, README § 4.1) : « 5.4 — Changements de situation venant des systèmes sources » — systèmes externes — DEMO-EXT-04.
- **Compte** : clé `pilote`.
- **Écran** : `/changements-de-situation`.
- **État de départ** : L'écran de la diapositive, ouvert hors champ : la précédente finit chez un système simulé.

| # | Geste | Ce que l'on doit voir | Narration (voix « Amélie ») |
|---:|---|---|---|
| 1 | Ouvrir la page de la connexion à l'hôpital simulé | Le schéma : Télésoin, le protocole, le système simulé; puis les réglages de la connexion | Un hôpital simulé, maintenant. C'est lui qui appelle Télésoin, par un message d'admission. |
| 2 | Ouvrir le journal de l'hôpital simulé | Le message d'admission et l'accusé de Télésoin | L'hôpital annonce que Louise Tremblay est admise. Télésoin accuse réception. |
| 3 | « Changements de situation » | Hospitalisation — Tremblay, Louise | Le changement paraît aussitôt à l'écran de l'équipe. |
| 4 | Motif de suspension, précision, « Suspendre les services », puis afficher les décidés | Les services suspendus, par qui et pourquoi | L'équipe décide : elle suspend les services, motif à l'appui. |

**Contrôles** :

- Hors champ : le journal montré est celui du système simulé, lu à l'instant; vide, la diapositive échoue.
- La suspension nomme son auteur.
- Commun à toutes les diapositives : README § 6.1.

**Fin et suite** : Le dernier écran reste affiché; la diapositive suivante rouvre Télésoin.

## Diapositive 5 — Versement des notes au dossier clinique informatisé (critère 19.10)

**Ce que montre la diapositive** : Une note consignée est versée au dossier clinique simulé.

- **Carton-titre** (4 s, README § 4.1) : « 19.10 — Versement des notes au dossier clinique informatisé » — systèmes externes — DEMO-EXT-05.
- **Compte** : clé `pilote`.
- **Écran** : `/interfaces` — titre « Suivi des interfaces ».
- **État de départ** : L'écran de la diapositive, ouvert hors champ : la précédente finit chez un système simulé.

| # | Geste | Ce que l'on doit voir | Narration (voix « Amélie ») |
|---:|---|---|---|
| 1 | Ouvrir la page de la connexion au dossier clinique simulé | Le schéma : Télésoin, le protocole, le système simulé; puis les réglages de la connexion | Le dossier clinique informatisé de l'organisme est simulé lui aussi. Télésoin lui verse chaque note d'intervention. |
| 2 | « Suivi des interfaces », ligne du flux `dci` | Le flux du dossier clinique | L'infirmière vient de consigner une note. Le flux du dossier clinique l'a transmise. |
| 3 | Flux `dci`, « Afficher les messages », « Lire le contenu » | Le document transmis | On lit le document envoyé. |
| 4 | Ouvrir le journal du dossier clinique simulé | La même note, reçue et accusée | Le dossier clinique simulé l'a reçue, et l'a accusée. |

**Contrôles** :

- Hors champ : le journal montré est celui du système simulé, lu à l'instant; vide, la diapositive échoue.
- Commun à toutes les diapositives : README § 6.1.

**Fin et suite** : Le dernier écran reste affiché; la diapositive suivante rouvre Télésoin.

## Diapositive 6 — Identité de l'usager reçue de l'index patient (critère 19.9)

**Ce que montre la diapositive** : À l'inscription, l'index patient simulé propose l'identité; la personne choisit.

- **Carton-titre** (4 s, README § 4.1) : « 19.9 — Identité de l'usager reçue de l'index patient » — systèmes externes — DEMO-EXT-06.
- **Compte** : clé `intervenante`.
- **Écran** : `/registre-usagers` — titre « Registre des usagers ».
- **État de départ** : L'écran de la diapositive, ouvert hors champ : la précédente finit chez un système simulé.

| # | Geste | Ce que l'on doit voir | Narration (voix « Amélie ») |
|---:|---|---|---|
| 1 | Ouvrir la page de la connexion à l'index patient simulé | Le schéma : Télésoin, le protocole, le système simulé; puis les réglages de la connexion | Pour inscrire la bonne personne, Télésoin interroge l'index patient. Celui-ci est simulé. |
| 2 | Registre des usagers, onglet « Index patient » : nom, prénom, date de naissance, « Interroger l'index » | Morin, Yvette — pas encore au registre | L'infirmière cherche Yvette Morin. L'index la connaît et propose son identité complète. |
| 3 | « Inscrire » | « Fiche créée depuis l'index patient » | Elle l'inscrit d'un geste, sans rien retaper. |
| 4 | « Interroger l'index » de nouveau | « Déjà au registre, sans écart » | Interrogé de nouveau, l'index confirme : déjà au registre, sans écart. |

**Contrôles** :

- La fiche est créée par la réponse de l'index, jamais saisie à la main.
- Commun à toutes les diapositives : README § 6.1.

**Fin et suite** : Le dernier écran reste affiché; la diapositive suivante rouvre Télésoin.

## Diapositive 7 — Connexion par le service d'identité de l'organisme (critère 18.1)

**Ce que montre la diapositive** : Le personnel se connecte par l'annuaire simulé; un compte inconnu de Télésoin est refusé.

- **Carton-titre** (4 s, README § 4.1) : « 18.1 — Connexion par le service d'identité de l'organisme » — systèmes externes — DEMO-EXT-07.
- **Compte** : clé `intervenante`.
- **Écran** : `/connexion`.
- **État de départ** : L'écran de la diapositive, ouvert hors champ : la précédente finit chez un système simulé.

| # | Geste | Ce que l'on doit voir | Narration (voix « Amélie ») |
|---:|---|---|---|
| 1 | Ouvrir la page de la connexion à l'annuaire simulé | Le schéma : Télésoin, le protocole, le système simulé; puis les réglages de la connexion | Le personnel se connecte avec son compte de travail. L'annuaire de l'organisme est simulé, à la forme d'Entra ID. |
| 2 | « Se connecter » par l'annuaire, choisir « Stagiaire sans compte Télésoin » | Le refus, sur l'écran de connexion | Une stagiaire figure à l'annuaire, mais n'a pas de compte dans Télésoin : elle est refusée. |
| 3 | « Se connecter » par l'annuaire, choisir Julie Tremblay | L'accueil de Julie Tremblay | Julie Tremblay y a un compte : elle entre, sans donner de mot de passe à Télésoin. |

**Contrôles** :

- La page de l'annuaire dit elle-même qu'elle est simulée.
- L'annuaire est désactivé après la diapositive.
- Commun à toutes les diapositives : README § 6.1.

**Fin et suite** : Le dernier écran reste affiché; la diapositive suivante rouvre Télésoin.

## Diapositive 8 — Signature, approbation et cosignature (critère 4.8)

**Ce que montre la diapositive** : L'établissement choisit sa voie de signature : interne à Télésoin, ou VinaSign.

- **Carton-titre** (4 s, README § 4.1) : « 4.8 — Signature, approbation et cosignature » — systèmes externes — DEMO-EXT-08.
- **Compte** : clé `administration`.
- **Écran** : `/parametres` — titre « Paramètres ».
- **État de départ** : L'écran de la diapositive, ouvert hors champ : la précédente finit chez un système simulé.

| # | Geste | Ce que l'on doit voir | Narration (voix « Amélie ») |
|---:|---|---|---|
| 1 | Ouvrir la page de la connexion à VinaSign | Le schéma : Télésoin, le protocole, le système simulé; puis les réglages de la connexion | La signature électronique, maintenant. Télésoin signe lui-même, ou fait sceller par VinaSign, qui ne reçoit que l'empreinte du document. |
| 2 | « Paramètres », « Signature des actes et du manifeste d'export » | La voie en vigueur : signature interne | Pour l'instant, l'établissement emploie la signature interne de Télésoin. |
| 3 | Choisir « VinaSign », « Fixer » | La voie en vigueur : VinaSign | L'administratrice choisit VinaSign. Le changement vaut tout de suite, et reste à l'historique. |

**Contrôles** :

- La valeur en vigueur affichée est « VinaSign ».
- Commun à toutes les diapositives : README § 6.1.

**Fin et suite** : Le dernier écran reste affiché; la diapositive suivante rouvre Télésoin.

## Diapositive 9 — Signature, approbation et cosignature (critère 4.8)

**Ce que montre la diapositive** : Un plan se signe par VinaSign, avec horodatage; la signature se vérifie, et VinaSign n'a reçu qu'une empreinte.

- **Carton-titre** (4 s, README § 4.1) : « 4.8 — Signature, approbation et cosignature » — systèmes externes — DEMO-EXT-09.
- **Compte** : clé `intervenante`.
- **Écran** : `/usagers/11111111-1111-4111-8111-111111111111/plans` — titre « Tremblay, Louise ».
- **État de départ** : L'écran de la diapositive, ouvert hors champ : la précédente finit chez un système simulé.

| # | Geste | Ce que l'on doit voir | Narration (voix « Amélie ») |
|---:|---|---|---|
| 1 | « Lire le plan » | Le plan et son panneau « Signature » | L'infirmière ouvre un plan thérapeutique à signer. |
| 2 | « Signer le document », confirmer l'identité si demandé | La signature faite, et l'empreinte du contenu | Elle signe. Le contenu est figé, et son empreinte part chez VinaSign. |
| 3 | « Vérifier la signature » | Contenu intact; sceau VinaSign valide, horodaté par une autorité tierce | Elle vérifie : le contenu est intact, le sceau de VinaSign est valide, et l'heure est attestée par une autorité d'horodatage. |
| 4 | Ouvrir le journal de VinaSign | L'empreinte reçue, seule | Au journal de VinaSign, une seule chose est arrivée : l'empreinte. Ni le texte, ni le nom de l'usagère. |

**Contrôles** :

- Hors champ : le journal montré est celui du système simulé, lu à l'instant; vide, la diapositive échoue.
- Le texte du verdict nomme VinaSign et l'autorité tierce.
- Commun à toutes les diapositives : README § 6.1.

**Fin et suite** : Le dernier écran reste affiché; la diapositive suivante rouvre Télésoin.

## Diapositive 10 — Plusieurs mécanismes de confirmation selon le profil (critère 7.6)

**Ce que montre la diapositive** : L'usagère signe à la main, à l'écran; sa signature est scellée avec ce qu'elle a lu.

- **Carton-titre** (4 s, README § 4.1) : « 7.6 — Plusieurs mécanismes de confirmation selon le profil » — systèmes externes — DEMO-EXT-10.
- **Compte** : clé `intervenante`.
- **Écran** : `/agenda/occurrences/:occurrence/service-rendu` — titre « Service rendu ».
- **État de départ** : L'écran de la diapositive, ouvert hors champ : la précédente finit chez un système simulé.

| # | Geste | Ce que l'on doit voir | Narration (voix « Amélie ») |
|---:|---|---|---|
| 1 | Mécanisme « Signature de l'usager », statut « Réalisé » | La zone de signature paraît | L'usagère peut aussi signer elle-même. L'infirmière choisit la signature de l'usager. |
| 2 | Pointer le récapitulatif, écrire le nom de qui signe | Ce que l'usagère confirme, en clair | L'usagère relit ce qu'elle confirme : la visite, l'heure, le service. |
| 3 | Tracer la signature dans la zone | Le tracé, puis « Signature tracée » | Puis elle signe, avec le doigt ou un stylet. |
| 4 | « Confirmer le service » | Le tracé conservé et le sceau horodaté | Le service est confirmé. Le tracé est conservé, scellé et horodaté avec le récapitulatif. |

**Contrôles** :

- Le tracé et le sceau sont relus à l'écran.
- Les paramètres de signature reviennent à leur valeur d'origine.
- Commun à toutes les diapositives : README § 6.1.

**Fin et suite** : Le dernier écran reste affiché; la diapositive suivante rouvre Télésoin.

## Diapositive 11 — Communications protégées, limitées aux destinataires autorisés (critère 10.1)

**Ce que montre la diapositive** : L'invitation au portail part par courriel, et son code par texto : jamais ensemble.

- **Carton-titre** (4 s, README § 4.1) : « 10.1 — Communications protégées, limitées aux destinataires autorisés » — systèmes externes — DEMO-EXT-11.
- **Compte** : clé `intervenante`.
- **Écran** : `/usagers/:identifiant/fiche` — titre « Lavoie, Rita ».
- **État de départ** : L'écran de la diapositive, ouvert hors champ : la précédente finit chez un système simulé.

| # | Geste | Ce que l'on doit voir | Narration (voix « Amélie ») |
|---:|---|---|---|
| 1 | « Accès au portail », « Inviter au portail » : lien par courriel, code par texto | Les deux choix de remise | L'infirmière invite Rita Lavoie au portail : le lien par courriel, le code par texto. |
| 2 | « Émettre l'invitation » | « Le lien d'activation est parti par courriel » | Elle émet l'invitation : les deux messages partent. |
| 3 | Ouvrir la page du relais simulé | Le schéma : Télésoin, le protocole, le système simulé; puis les réglages de la connexion | Le relais de courriels et le fournisseur de textos sont simulés : aucun vrai téléphone ne reçoit rien. |
| 4 | Ouvrir la boîte du relais simulé | Le courriel et le texto reçus, liens et codes masqués | Les deux messages sont arrivés, séparément. Aucun ne contient de renseignement de santé. |

**Contrôles** :

- Hors champ : le journal montré est celui du système simulé, lu à l'instant; vide, la diapositive échoue.
- Le lien et le code d'activation sont masqués à l'image.
- Commun à toutes les diapositives : README § 6.1.

**Fin et suite** : Le dernier écran reste affiché; la diapositive suivante rouvre Télésoin.

## Diapositive 12 — Réaffectation rapide d'une route (critère 6.5)

**Ce que montre la diapositive** : Une route modifiée avise l'intervenante sur son téléphone, par une passerelle simulée.

- **Carton-titre** (4 s, README § 4.1) : « 6.5 — Réaffectation rapide d'une route » — systèmes externes — DEMO-EXT-12.
- **Compte** : clé `intervenante`.
- **Écran** : `/notifications`.
- **État de départ** : L'écran de la diapositive, ouvert hors champ : la précédente finit chez un système simulé.

| # | Geste | Ce que l'on doit voir | Narration (voix « Amélie ») |
|---:|---|---|---|
| 1 | Ouvrir la page de la passerelle simulée | Le schéma : Télésoin, le protocole, le système simulé; puis les réglages de la connexion | Les avis sur téléphone passent par Apple et Google. Une passerelle simulée les remplace. |
| 2 | Ouvrir les notifications de l'intervenante | L'avis : sa tournée a changé | La route de l'infirmière vient de changer : elle en est avisée dans Télésoin. |
| 3 | Ouvrir le journal de la passerelle | L'avis reçu pour son téléphone | La passerelle a reçu le même avis pour son téléphone, sans aucun nom d'usager. |

**Contrôles** :

- Hors champ : le journal montré est celui du système simulé, lu à l'instant; vide, la diapositive échoue.
- Commun à toutes les diapositives : README § 6.1.

**Fin et suite** : Le dernier écran reste affiché; la diapositive suivante rouvre Télésoin.

## Diapositive 13 — Routes sur une carte : séquence, distances et temps (critère 6.3)

**Ce que montre la diapositive** : Trois services de cartographie calculent la route : adresses, trajets, ordre des visites.

- **Carton-titre** (4 s, README § 4.1) : « 6.3 — Routes sur une carte : séquence, distances et temps » — systèmes externes — DEMO-EXT-13.
- **Compte** : clé `pilote`.
- **Écran** : `/routes` — titre « Routes ».
- **État de départ** : L'écran de la diapositive, ouvert hors champ : la précédente finit chez un système simulé.

| # | Geste | Ce que l'on doit voir | Narration (voix « Amélie ») |
|---:|---|---|---|
| 1 | Ouvrir la page des services de cartographie | Le schéma : Télésoin, le protocole, le système simulé; puis les réglages de la connexion | Trois services de cartographie tiennent la place de celui que l'organisme retiendra. Ils sont hébergés avec Télésoin : aucune adresse ne sort. |
| 2 | Choisir l'équipe de Rimouski et la journée | La journée à planifier | Le pilote choisit une journée de cinq visites à Rimouski. |
| 3 | « Optimiser les routes » | Le plan et la séquence des visites | Les adresses deviennent des points, les trajets sont mesurés, et l'ordre des visites est calculé. |
| 4 | Pointer la carte | La route dessinée | La route s'affiche sur la carte. |

**Contrôles** :

- Le plan a une version neuve.
- Commun à toutes les diapositives : README § 6.1.

**Fin et suite** : Le dernier écran reste affiché; la diapositive suivante rouvre Télésoin.

## Diapositive 14 — Documents et médias joints au dossier (critère 3.7)

**Ce que montre la diapositive** : Un fichier infecté est refusé par l'antivirus avant d'entrer au dossier.

- **Carton-titre** (4 s, README § 4.1) : « 3.7 — Documents et médias joints au dossier » — systèmes externes — DEMO-EXT-14.
- **Compte** : clé `intervenante`.
- **Écran** : `/usagers/11111111-1111-4111-8111-111111111111/documents` — titre « Tremblay, Louise ».
- **État de départ** : L'écran de la diapositive, ouvert hors champ : la précédente finit chez un système simulé.

| # | Geste | Ce que l'on doit voir | Narration (voix « Amélie ») |
|---:|---|---|---|
| 1 | Ouvrir la page de l'antivirus | Le schéma : Télésoin, le protocole, le système simulé; puis les réglages de la connexion | Dernier système : l'antivirus. Il analyse chaque fichier avant qu'il n'entre au dossier. |
| 2 | Onglet « Documents » : type, titre, fichier d'essai | Le formulaire rempli | L'infirmière joint un fichier d'essai, inoffensif, que tout antivirus reconnaît comme une menace. |
| 3 | « Joindre au dossier » | Le refus, et sa raison | Le fichier est refusé, et l'écran dit pourquoi. Rien n'entre au dossier. |

**Contrôles** :

- La pièce n'est pas dans la liste.
- Le fichier d'essai est la signature EICAR, composée à l'exécution.
- Commun à toutes les diapositives : README § 6.1.

**Fin et suite** : Le dernier écran reste affiché; la diapositive suivante rouvre Télésoin.
