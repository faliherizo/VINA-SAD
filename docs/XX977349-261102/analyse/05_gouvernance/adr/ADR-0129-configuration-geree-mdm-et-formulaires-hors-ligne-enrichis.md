# ADR-0129 — Configuration gérée par MDM, effacement sélectif, et dates et choix multiples remplis hors ligne

- **Statut** : Proposé — option 3 (calculs et sections hors ligne) **reprise et complétée par ADR-0140**
- **Date** : 2026-11-26
- **Exigences** : Devis **23.8** (US-505 configuration gérée, US-506 effacement sélectif), **6.8** (US-504), 16.11, 23.9
- **S'appuie sur** : ADR-0050 (tournée hors ligne), ADR-0078 (coffre chiffré), ADR-0118 (formulaires de la tournée,
  effacement sur révocation), ADR-0032 (moteur de formulaires enrichi)
- **Migration** : aucune (Liquibase 172 et 173 réservés, non utilisés)

## Contexte et problème

**23.8.** L'application mobile devait pouvoir être distribuée, configurée et mise à jour par les mécanismes de gestion
des appareils retenus par l'organisme, et le soumissionnaire doit dire ses capacités (déploiement administré,
configuration, mise à jour, retrait, effacement sélectif, séparation des données). L'application n'en lisait aucune :
l'adresse de l'API venait de la construction ou d'une saisie de la personne, et l'effacement local (déconnexion,
échéance, révocation — ADR-0050, ADR-0118) n'était commandable par aucune console. Le MDM de l'organisme n'est pas
connu (question 23.8 ouverte).

**6.8.** La tournée n'emportait un formulaire que si l'application de l'**usager** savait le rendre
(`Question.estRendueParLeMobile`) : une date ou un choix multiple renvoyait tout le formulaire « en ligne seulement ».

## Options considérées — configuration gérée

1. **Standards AppConfig (iOS) et Managed Configurations (Android), lus derrière un port TypeScript; iOS par le module
   `Settings` du cœur de React Native, Android par un petit module Expo local; restrictions déclarées par un plugin de
   configuration Expo** (retenue).
2. `@mattermost/react-native-emm` (MIT, maintenu) : écartée — il couvre la même lecture, mais apporte aussi écran de
   verrouillage et authentification que l'application ne veut pas, une dépendance native de plus à suivre (SBOM,
   correctifs), et sa compatibilité avec Expo 57 / React Native 0.86 n'est pas garantie par l'éditeur.
3. `react-native-mdm` : écartée — non maintenu depuis plusieurs années.
4. Intune App SDK (MAM) : **non intégrable** sans le locataire Intune de l'organisme (inscription de l'application,
   identifiants MSAL, politiques) — externe, ⛔. Les standards retenus sont ceux qu'Intune, Workspace ONE, Jamf, MaaS360
   ou Google Endpoint Management poussent tous; un SDK propriétaire ne serait pris qu'une fois le MDM choisi.
5. Configuration par profil de serveur téléchargé (QR, lien) : écartée — ce n'est pas un mécanisme administré.

## Décision — configuration gérée (US-505, US-506)

- **Port** `SourceDeConfigurationGeree` (`src/geree/configuration-geree.ts`, sans React Native) : `lire()` rend les
  paires brutes, `ecouter()` annonce un changement possible. **Adaptateur natif** `source-de-l-appareil.ts` : iOS lit
  `NSUserDefaults["com.apple.configuration.managed"]` (`Settings.get`, veille `Settings.watchKeys`); Android appelle le
  module Expo local `modules/configuration-geree` (Kotlin, `RestrictionsManager.getApplicationRestrictions()`, une
  trentaine de lignes, code du projet sous sa licence, aucune dépendance tierce ajoutée); web : rien. Relecture à chaque retour au premier plan.
  **Adaptateur d'essai** `SourceDeConfigurationDEssai`.
- **Clés** : `racineApi` (https seulement), `etablissement` (code), `ordreDEffacement` (texte d'une ligne ou nombre).
  Clés inconnues ignorées (les consoles en ajoutent). Valeur vide = absente. Valeur invalide **écartée, jamais
  appliquée, et dite** à l'écran de connexion (« Réglage de votre organisation écarté — clé : motif »). Source en panne :
  rien d'imposé, et c'est dit.
- **Priorité** : l'adresse gérée prime sur la saisie locale; le champ « Adresse du serveur » n'est plus offert.
  `etablissement` géré : un compte d'un autre établissement voit sa session fermée au serveur et refusée
  (séparation des données organisationnelles); une session gardée qui ne correspond plus à l'adresse ou à
  l'établissement imposés est effacée à l'ouverture.
- **Effacement sélectif** (`EffacementSelectif`) : une valeur d'`ordreDEffacement` jamais appliquée efface, par le
  mécanisme existant (`effacerLAppareil`, ADR-0118), les coffres de la tournée et des mesures, leurs clés au trousseau,
  la session au serveur et sur l'appareil — l'application reste installée. L'ordre appliqué est retenu (non sensible);
  un effacement incomplet ne l'est pas et sera repris. Lectures sérialisées : un ordre n'efface qu'une fois.
- **Plugin Expo** `plugins/configuration-geree.js` : écrit `res/xml/app_restrictions.xml` et la méta-donnée
  `android.content.APP_RESTRICTIONS`; un essai contractuel exige les mêmes clés que le lecteur TypeScript.

## Options considérées — dates et choix multiples hors ligne (US-504)

1. **Une règle de domaine propre à la tournée, `VersionQuestionnaire.seRemplitHorsLigne()`, qui admet date et choix
   multiple; l'appareil les saisit et les contrôle sommairement; le serveur revalide tout au rejeu** (retenue).
2. Élargir `estRendueParLeMobile` : écartée — elle protège l'application de l'**usager**, qui ne rend toujours pas ces
   types; la publication pour l'usager resterait permise à tort.
3. Calculs et sections répétées hors ligne : **écartés** — il faudrait recopier sur l'appareil le langage
   d'expressions (`Fonctions`, `Valeur`, `EvaluateurDeFormulaire`), les sections répétables et les validations
   croisées : un second moteur, en TypeScript, à tenir identique au premier. Un écart entre les deux ferait accepter
   hors ligne ce que le serveur refuse, des heures plus tard, en conflit. Ces formulaires restent nommés « à remplir en
   ligne ».

## Décision — dates et choix multiples

- Domaine : `TypeQuestion.seSaisitHorsLigne()` (tout sauf `CALCUL`), `Question.seRemplitHorsLigne()` (sans propriétés
  enrichies), `VersionQuestionnaire.seRemplitHorsLigne()` (sans section, validation croisée ni règle
  d'applicabilité). L'adaptateur `AdaptateursDesFormulairesDeTerrain` en décide `remplissable`.
- Mobile : date saisie « AAAA-MM-JJ » (jour existant, comme `LocalDate.parse`), choix multiple en cases à cocher, valeur
  « A,B » dans l'ordre des choix offerts (`Question.accepte`). Le serveur revalide au rejeu; une valeur refusée entre en
  conflit, conservée, avec sa réconciliation (ADR-0084).

## Conséquences

- 23.8 passe de ❌ à 🟡 : configuration gérée, effacement sélectif et séparation des données sont logiciels et
  éprouvés par essais; restent **externes** (⛔) le choix du MDM, l'Intune App SDK et les App Protection Policies, la
  démonstration sur appareil inscrit.
- Une console qui pousse une adresse invalide ne casse rien : la personne garde l'adresse locale, et l'écart est dit.
- L'adaptateur natif n'est éprouvé ni sur iOS ni sur Android réels. `expo prebuild` produit la ressource, la
  méta-donnée et lie le module local; le module Kotlin, lui, n'a pas été compilé sur le poste (dépendances Gradle
  absentes hors ligne) : il le sera à la première construction EAS, qui est la preuve à fournir.
- 6.8 : il ne reste « en ligne seulement » que les formulaires à calcul, section, validation croisée ou applicabilité.
  **Complété par ADR-0140** : l'objection de l'option 3 — la divergence de deux moteurs — est levée par un fichier de
  vecteurs de conformité commun au serveur, au navigateur et à l'appareil; ces formulaires se remplissent désormais hors
  ligne, sauf ceux qu'une donnée du dossier préremplit.
- Documentation : `17_architecture_client.md` § 4.1 (capacités MDM, exemples AppConfig et Intune), README mobile.
