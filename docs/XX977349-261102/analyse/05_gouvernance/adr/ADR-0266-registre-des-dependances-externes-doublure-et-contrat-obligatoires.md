# ADR-0266 — Registre des dépendances externes : doublure déclarée et contrat joué contre l'adaptateur et la doublure

- **Statut** : Accepté
- **Date** : 2026-12-14
- **Exigences** : exigence US-651 du 2026-12-14 (« toutes les dépendances externes doivent être simulées »);
  standards d'ingénierie (tests de contrat par port exécutés contre **toutes** les implantations — LSP; règles
  d'architecture vérifiées par la construction, non par la revue)
- **S'appuie sur** : ADR-0094 (antivirus), ADR-0095 (notifications), ADR-0134 (coffre des témoins), ADR-0161
  (composition OVH), ADR-0183 (catégories d'essais), ADR-0229 (liste blanche à fichiers, modèle de l'essai),
  ADR-0249 (fédération Entra), ADR-0265 (textos simulés sur la démo OVH)
- **Migration** : aucune; aucun point d'entrée ajouté (OpenAPI, `fonctions-offertes.txt` inchangés)
- **Story** : US-651, étapes (1) et (3); l'étape (2) — doublure du SQIN — relève d'US-649 (ADR-0264)

## Contexte et problème

L'exigence du 2026-12-14 veut que chaque dépendance externe ait, derrière son port, une doublure (simulateur, bac à
sable ou produit VINA) qui serve aux essais **et** à la démonstration OVH, et que le ⛔ ne désigne plus que l'accès réel
(compte, entente, identifiants de l'organisme). L'inventaire du document 16 datait du 2026-11-27 et se tenait à la main;
rien n'empêchait un adaptateur nouveau — APNs, FCM, Entra multi-locataire, textos — d'arriver sans doublure, ni un
contrat de port de n'être joué que contre le double en mémoire.

Il faut donc (a) savoir, à partir du code, quels adaptateurs appellent hors du processus; (b) déclarer pour chacun sa
doublure et sa suite de contrat; (c) prouver, à chaque construction, que la suite est jouée contre l'adaptateur réel
**et** contre la doublure.

## Options considérées

1. **Annotation `@DependanceExterne(doublure = …, contrat = …)` sur l'adaptateur** (code de production).
2. **Registre unique dans les essais d'architecture** (`RegistreDesDependancesExternes`), confronté au code compilé
   par un essai ArchUnit (`DependancesExternesArchitectureTest`). — **retenue**
3. **Fichiers texte de liste blanche** (`src/test/resources/architecture/…`, comme ADR-0229).
4. **Convention de nommage** (`*Simule`, `*ContratTest`) vérifiée par motif.

## Décision

**Option 2.** Le registre est une classe d'essai du module d'amorçage, seul module dont le chemin de classes voit la
production et les essais des trois autres (archives « -tests », ADR-0134).

1. **Détection, sur le code compilé.** Une *voie sortante* est un type par lequel un appel quitte le processus :
   `java.net.http.HttpClient`, `java.net.Socket`, `HttpURLConnection`, `SocketFactory`, `SSLSocket(Factory)`,
   `org.springframework.web.client.*`, `…reactive.function.client.*`, `org.springframework.mail.*`, `jakarta.mail.*`,
   `org.apache.sshd.client.*` et `…sftp.client.*`, `com.azure.*`, `com.anthropic.client.*`, `reactor.netty.tcp.*` et
   `…http.client.*`, `software.amazon.awssdk.*`, `io.minio.*`. Un *port* est une interface du domaine ou de
   l'application. Un **adaptateur sortant** est une classe de `..infrastructure..` qui tient un port et emprunte une
   voie sortante, directement **ou par un auxiliaire réseau** (classe de l'infrastructure qui emprunte une voie sans
   tenir de port : `ClientOpenBao`, `MetadonneesOidc`, `CanalTls`…). Classes imbriquées et lambdas comptent pour leur
   classe de premier niveau. Un adaptateur qui délègue l'appel est donc vu (`ServiceDeClesOpenBao`,
   `EssaiDuFournisseurOidc`), quel que soit son nom.
2. **Registre.** Chaque adaptateur sortant a une entrée par port : système tiers, port, suite de contrat, doublures,
   accès réel. Une **doublure** est une classe (implantation du port, simulateur de protocole, banc qui lance un
   conteneur) ou une **image** de conteneur. L'accès réel s'écrit « ⛔ … » ou « aucun … » (logiciel auto-hébergé).
   Chaque auxiliaire réseau est nommé, avec son motif, rattaché à l'adaptateur qu'il sert, ou classé *entrant*
   (`EcouteurMllp`) ou *composant hébergé* (`RelaisVersUnCourtierExterne`, courtier Artemis, comme la base).
3. **Exécuteur d'un contrat** : classe d'essai concrète assignable au contrat (sous-classe d'une classe abstraite,
   implantation d'une interface à méthodes par défaut) ou contrat concret (essai paramétré). Il **exerce** une
   implantation s'il en dépend — lui, ses classes imbriquées, sa classe englobante — autrement que par un littéral
   de classe (`AssistantClaude.class`), forme que prend justement une liste d'exclusion « hors contrat ». Une doublure en conteneur est
   exercée par un exécuteur qui dépend de l'adaptateur et dont la source épingle l'image en littéral.
4. **Ce que l'essai refuse** : un adaptateur sortant ou un auxiliaire réseau absent du registre; une entrée qui ne
   correspond plus au code (la liste colle au code et ne garde rien d'orphelin); un nom introuvable ou ambigu; une
   entrée sans doublure, sans motif ou sans accès réel; un adaptateur qui ne tient pas le port déclaré; un contrat
   jamais joué contre l'adaptateur; une doublure que le contrat n'exerce pas.
5. **Lacunes nommées.** Quatre adaptateurs de modèle de langage (`AssistantClaude`, `AssistantOuvert`, `GuideOuvert`,
   `InterpreteCliniqueClaude`) ont leur contrat joué contre la doublure locale seulement : leurs suites portent sur le
   comportement d'un modèle (orienter vers l'équipe, refuser une question de soin, ne rien inventer), qu'une réponse
   préparée d'avance ne prouverait pas. Ils sont listés dans `LACUNES_ADMISES`; la liste ne fait que se résorber (une
   lacune comblée fait échouer l'essai tant qu'elle n'est pas retirée). Suite : un moteur local ouvert (Ollama) en
   essai d'intégration. — *Mise à jour du 2026-12-15 (ADR-0270)* : `AssistantOuvert` et `GuideOuvert` sont sortis de la
   liste; `AssistantClaude` et `InterpreteCliniqueClaude` y restent, Ollama ignorant la sortie structurée de l'API
   Messages.
6. **Suites de contrat ajoutées** (US-651) : passerelle d'envoi, courrier des partenaires, courrier des travaux,
   géocodeur, optimiseur de routes, annuaire du dossier clinique, dépôt et source de fichiers, émetteur HL7, protocole
   de fédération, essai du fournisseur, interprète clinique; et l'exécution sur Mailpit des suites de courriel et de
   textos (démo OVH, ADR-0265).

## Conséquences

- **Positives** : un adaptateur sortant ne peut plus entrer sans doublure ni contrat; le registre est l'inventaire
  exécutable du document 16 (§ 8); la substitution de Liskov est prouvée pour chaque port qui sort du processus, y
  compris contre la doublure de la démonstration. La rédaction des suites a révélé une divergence : le dépôt I-CLSC en
  mémoire rendait `null` pour un lot absent, la source SFTP lève une erreur — le double suit désormais le réel.
- **Négatives** : les noms du registre sont des chaînes (contrats et doublures vivent dans les essais, souvent en
  visibilité de paquet); l'essai les résout et échoue sur un nom introuvable, ce qui rattrape un renommage, mais pas
  avant l'exécution. La lecture de la source pour une image suppose les dossiers de sources du dépôt (vrai en
  construction Maven). Les exécuteurs en conteneur ne tournent qu'à l'étape d'intégration : l'essai d'architecture
  prouve qu'ils existent et ce qu'ils exercent, non qu'ils passent.
- **À surveiller** : une voie sortante nouvelle (kit d'un fournisseur) s'ajoute à `VOIES_SORTANTES` dans le même
  changement que l'adaptateur qui l'emploie.

## Options écartées

- **Annotation sur l'adaptateur** : contrats et doublures sont des classes d'essai, hors de portée d'une référence de
  classe depuis la production; il faudrait des chaînes dans le code livré, et une préoccupation d'essai dans la
  production. L'annotation ne dirait pas non plus si le contrat est réellement joué.
- **Fichiers texte** (ADR-0229) : adaptés à une liste d'une colonne; ici chaque entrée a six attributs, dont une liste
  de doublures. Une classe garde la structure typée, et un lot qui la modifie le fait au même endroit que l'essai.
- **Convention de nommage** : la détection doit voir un adaptateur quel que soit son nom; et le nom d'un exécuteur ne
  prouve pas ce qu'il exerce.
