# ADR-0094 — L'analyse antivirus des fichiers reçus, à la réception, par ClamAV

- **Statut** : Proposé
- **Date** : 2026-11-24
- **Exigence** : Devis **3.7** (joindre au dossier des documents, photos et autres médias autorisés) et **8.4**
  (échanges bidirectionnels avec les partenaires, pièces jointes comprises)
- **S'appuie sur** : ADR-0061 (pièces jointes du dossier — « analyse antivirus à l'entrepôt » restée à décider),
  ADR-0089 (pièces déposées par les partenaires — port `AnalyseurDeFichiers`, « non analysé » par défaut), ADR-0083
  (précision au journal), ADR-0090 (sécurité au niveau des lignes)
- **Dépendance externe** : D-11 (produit antivirus et mise à jour des signatures retenus par l'organisme), E-12
  (stockage objet réel)
- **Migration** : Liquibase 135
- **Story** : US-445

## Contexte et problème

Deux chemins font entrer un fichier venu de l'extérieur : la pièce jointe au dossier, déposée par l'intervenante
(ADR-0061), et la pièce déposée par un partenaire au portail (ADR-0089). Le second passait déjà par un port
`AnalyseurDeFichiers` dont la seule implémentation répondait « non analysé »; le premier n'avait aucune analyse —
ADR-0061 la renvoyait à « l'entrepôt de l'hébergeur ». Le produit antivirus reste une décision de l'organisme (D-11),
mais rien n'empêchait de livrer, derrière le port, un adaptateur réel, éprouvé, et une règle claire pour le cas où
l'analyse est impossible.

## Décision

1. **Le port devient transversal.** `AnalyseurDeFichiers`, `Analyse` (verdict et détail borné à 500 signes) et
   `EtatDAnalyse` (`NON_ANALYSE`, `SAIN`, `MENACE`) quittent le contexte `partenaire` pour un contexte `antivirus` du
   socle (module `plateforme`), que les pièces jointes et les pièces déposées utilisent toutes deux. Le contrat du port
   est écrit et vérifié : l'analyse **ne lève jamais** d'exception pour un service indisponible, un délai dépassé ou
   un fichier trop gros — elle répond `NON_ANALYSE` et dit pourquoi; elle ne répond jamais `SAIN` pour un fichier
   qu'elle n'a pas lu en entier.
2. **Adaptateur ClamAV, sans bibliothèque tierce** (`infrastructure/antivirus/AnalyseurClamAv`) : protocole `clamd`
   `zINSTREAM` en TCP — morceaux de 64 Kio préfixés de leur longueur sur quatre octets, clos par un morceau vide;
   réponse `stream: OK` → `SAIN`, `stream: <signature> FOUND` → `MENACE` nommée, `INSTREAM size limit exceeded` ou
   toute autre erreur → `NON_ANALYSE`. Délais de connexion (2 s) et de réponse (30 s) configurables; taille maximale
   transmise (25 Mio par défaut, sous le `StreamMaxLength` de `clamd`, au-dessus du plafond de 8 Mo des pièces)
   vérifiée **avant** tout envoi.
3. **Choix par configuration, jamais par condition métier** (`ConfigurationAntivirus`) :
   `telesoin.antivirus.clamav.hote` vide → `AnalyseurDeFichiersNonBranche` (développement, essais), renseigné →
   `AnalyseurClamAv`.
4. **Règle des fichiers non analysés**, donnée de configuration de la plateforme
   (`telesoin.antivirus.si-non-analyse`, enum `RegleDesFichiersNonAnalyses`) : `ACCEPTER_EN_LE_SIGNALANT` (défaut —
   l'état est conservé, affiché et journalisé) ou `REFUSER` (l'expéditeur réessaie). **Une menace est toujours
   refusée**, quelle que soit la règle; un fichier sain toujours admis.
5. **Contrôle à la réception, avant tout autre contrôle du contenu** (`application/antivirus/ControleAntivirus`) :
   dans `JoindreAuDossier.deposer` et `PiecesDeposeesParLesPartenaires.deposer`, après l'autorisation et avant la
   reconnaissance du format. Ainsi un exécutable infecté déguisé en PDF est journalisé **comme une menace**, pas
   seulement comme un format refusé. Un refus est une `FichierRefuseParLAntivirus` (règle métier violée, 422 rédigé
   qui dit quoi faire) qui **précise son entrée de journal** du verdict — `Fichier refusé par l'antivirus : MENACE
   (Eicar-Test-Signature)` — jamais du nom ni du contenu du fichier : l'aspect de journalisation lit désormais une
   `PrecisionAuJournal` sur l'exception d'un acte refusé, comme il la lisait sur le résultat d'un acte réussi.
6. **Le verdict reste avec la pièce.** `PieceJointe.Depot` porte l'`Analyse`; `PieceJointe.deposer` refuse une
   menace (défense en profondeur). Colonnes `piece_jointe.verdict_analyse` (`NON_ANALYSE` par défaut pour les pièces
   antérieures, qui n'ont pas été analysées — rien n'est inventé) et `detail_analyse`; contrainte
   `verdict_analyse in ('NON_ANALYSE', 'SAIN')` : la base refuse aussi une menace (Liquibase 135; aucune table
   nouvelle, la RLS d'ADR-0090 couvre déjà `piece_jointe`). Une pièce déposée par un partenaire puis acceptée garde,
   au dossier, le verdict de sa réception.
7. **À l'écran** : chaque pièce jointe dit « Antivirus : aucune menace détectée — … » ou « Antivirus : non analysé —
   <raison> », avec un badge texte « Non analysée » (jamais la seule couleur); l'aide du dépôt annonce l'analyse; le
   refus d'un fichier infecté s'affiche en clair. Les pièces déposées par les partenaires affichaient déjà leur
   verdict; les deux écrans partagent désormais le même libellé (`partage/analyse-antivirus.ts`).
8. **Pile de développement** : service `clamav` (`clamav/clamav:1.4`) au `docker-compose.yml`, sur le réseau interne
   seulement, signatures en volume; l'API ne l'attend pas (démarrage d'une à deux minutes) — d'ici là, la règle
   s'applique.

### Essais

- **Tests de contrat** `ContratDeLAnalyseurDeFichiers` exécutés contre les trois implémentations : non branché
  (`AnalyseurDeFichiersNonBrancheTest`), double simulé (`AnalyseurDeFichiersSimuleTest`) et **ClamAV réel en
  conteneur** (`AnalyseurClamAvSurClamdTest`, image `clamav/clamav:1.4`, signatures embarquées, `freshclam` coupé
  pour la reproductibilité) — sain, fichier d'essai EICAR, fichier vide, service injoignable; et sur ClamAV réel :
  signature nommée, 8 Mo en plusieurs morceaux, taille limite, délai.
- **Protocole et erreurs** contre un `clamd` simulé sur la boucle locale (`AnalyseurClamAvTest`) : trame
  `zINSTREAM` et découpage vérifiés octet à octet, `FOUND`, limite `StreamMaxLength`, autres erreurs, service
  injoignable, silence au-delà du délai, raccroché, réponse démesurée.
- Le fichier d'essai **EICAR est construit à l'exécution** à partir de fragments inversés (`FichierDEssaiEicar`) : il
  n'apparaît en clair ni dans le dépôt ni dans les classes compilées, pour ne pas déclencher l'antivirus des postes et
  de l'intégration continue.
- **De bout en bout** : `PiecesJointesAvecClamAvSurPostgresTest` — API réelle, PostgreSQL, Azurite et `clamd` réel,
  sous la règle `REFUSER` : PDF sain admis avec `SAIN` en base et à l'écran; EICAR refusé en 422, rien déposé,
  entrée de journal précisée de la signature.
- Domaine (`AnalyseTest`, `RegleDesFichiersNonAnalysesTest`, `PieceJointeTest`), application (`ControleAntivirusTest`,
  `JoindreAuDossierTest`, `PartenairesApplicationTest`), journal (`AspectJournalisationTest` › refus précisé),
  configuration (`ConfigurationAntivirusTest`), BDD US-445 (CE-01 à CE-05), Karma (`analyse-antivirus.spec.ts`,
  `pieces-jointes.spec.ts`), e2e `analyse-antivirus.spec.ts` (axe-core, quatre largeurs, cibles de 24 px).

## Options écartées

- **Analyse à l'entrepôt par l'hébergeur** (ADR-0061, première intention) : elle viendrait **après** le dépôt, sur
  un contenu déjà chiffré par la clé de l'établissement (l'entrepôt ne voit jamais de clair, ADR-0060) — donc
  aveugle; et une menace aurait déjà atteint le dossier. L'analyse se fait sur le clair, à la réception, avant le
  chiffrement.
- **Bibliothèque cliente ClamAV** (clients Java tiers) : une dépendance de plus, peu maintenue, pour un protocole de
  quelques lignes; le protocole `INSTREAM` est écrit et éprouvé ici, octet à octet.
- **Socket Unix ou commande `clamscan`** : liés à la machine de l'API (même hôte, fichier temporaire en clair sur
  disque); le TCP vers un service séparé garde l'API sans état et le contenu en mémoire.
- **Bloquer tout dépôt tant qu'aucun antivirus n'est branché**, ou répondre « sain » sans analyse : le premier
  priverait le développement et la démonstration de pièces; le second inventerait un verdict. La règle configurable
  laisse l'organisme choisir, et `NON_ANALYSE` est toujours dit.
- **Garder la menace en quarantaine** pour les pièces des partenaires (ADR-0089 : l'acceptation était seulement
  interdite) : conserver, même chiffré, un contenu malveillant n'apporte rien; la menace est refusée dès la
  réception, journalisée, et le partenaire lit le refus. La garde du domaine sur l'acceptation demeure, pour les
  dépôts antérieurs.
- **Règle par établissement** (paramètre daté) : l'analyseur et sa disponibilité sont une propriété de la
  plateforme, non d'un établissement; la règle suit l'analyseur. Ajoutable si l'organisme le demande.
- **Analyser après la reconnaissance du format** : moins coûteux, mais un exécutable infecté renommé ne serait
  journalisé que comme « format non reconnu »; la trace de la tentative malveillante se perdrait.

## Conséquences

- Positives : les deux chemins d'entrée de fichiers passent un antivirus réel, éprouvé en conteneur; chaque pièce
  dit son verdict; une menace n'entre jamais (cas d'utilisation, domaine et base), et sa tentative est journalisée
  avec la signature; brancher le produit retenu par l'organisme revient à renseigner un hôte, ou à écrire un autre
  adaptateur soumis au même contrat.
- Négatives : une latence d'analyse à chaque dépôt (non mesurée sur l'infrastructure cible);
  sous `ACCEPTER_EN_LE_SIGNALANT`, une indisponibilité de l'antivirus laisse entrer des pièces non analysées —
  signalées, mais non analysées a posteriori (pas de reprise automatique); la fraîcheur des signatures dépend de
  `freshclam` et d'un accès sortant, à fixer avec l'hébergeur.
- **Reste (D-11)** : le produit antivirus retenu par l'organisme, sa politique de mise à jour des signatures et son
  hébergement. ClamAV est un produit tiers éprouvé ici **en conteneur**; tant que l'organisme ne l'a pas retenu ou n'a
  pas branché le sien derrière ce port, 3.7 et 8.4 restent 🟡 pour cette part.
- ADR-0061 (« analyse antivirus à l'entrepôt ») et ADR-0089 (antivirus « non analysé » par défaut, menace en
  quarantaine) sont précisés par la présente décision.
