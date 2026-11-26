# Déclaration de l'intelligence artificielle

> Livrable documentaire du Devis, critères **21.1** (inventaire), **21.2** (fiche par
> fonctionnalité), **21.3** (aucun entraînement), **21.4** (tiers), **21.7** (dossier d'information
> pour l'EFVP). Révision 2026-11-20. **Source unique** : ce que la plateforme déclare elle-même
> (ADR-0016, ADR-0020, ADR-0027) — le registre exporté par `GET /api/gouvernance-ia/inventaire`
> (`application/plateforme/ExporterLInventaireDeLIa`) et les libellés `ia.systeme.<clé>.*`, exigés au
> démarrage. Le présent document en est la **mise en forme pour la soumission**; l'export de
> l'établissement fait foi pour son état du jour (moteur retenu, autorisation en vigueur).

| Critère | Section | Preuve dans le dépôt |
|---|---|---|
| 21.1 Inventaire des fonctions d'IA et de décision automatisée | § 1 | `ConfigurationGouvernanceIa` (systèmes déclarés), `PerimetreDeLIa`, `ExporterLInventaireDeLIa` (acte `EXPORTER_L_INVENTAIRE_IA`); écran « Gouvernance de l'IA » |
| 21.2 Fiche par fonctionnalité | § 2 | `PerimetreDeLIa.VueSystemeDIa`; libellés `ia.systeme.<clé>.{finalite,sources,resultats,limites,decisions,supervision,evaluation}`; `MoteursIaApplicationTest`, `MoteursIaSurPostgresTest` |
| 21.3 Aucun entraînement sans autorisation | § 3 | Aucun appel d'entraînement ni de réglage fin dans le code; règles locales par défaut; `RegistreDesAutorisationsIa`, `AutorisationIaRequise` (ADR-0016) |
| 21.4 Tiers participant au traitement | § 4 | `InventaireDeLIa.tiers`; `DeclarationDesMoteursIa`; adaptateurs `AssistantClaude`, `AssistantOuvert`, `GuideOuvert`, `InterpreteCliniqueClaude`; verrou `MoteurHorsDuCanada` (`VerrouDeSouveraineteTest`) |
| 21.7 Documentation pour l'EFVP | § 5 | Consentement à l'aide automatisée (`ConsentementALAideAutomatisee`), réglage `hors-du-parc`, lieu de traitement déclaré (`LieuDeTraitement`); fiches (« aucune EFVP n'est consignée dans la plateforme ») |

---

## 1. Inventaire (21.1)

| Clé | Système | Nature (21.1) | Moteurs offerts | Moteur par défaut |
|---|---|---|---|---|
| `assistant` | Assistant du domicile | IA générative si un modèle est retenu; sinon règles déclarées | Règles locales; Anthropic; protocole ouvert de conversation | Règles locales |
| `guide` | Guide de l'application | IA générative si un modèle est retenu; sinon recherche dans le mode d'emploi | Règles locales; protocole ouvert de conversation | Règles locales |
| `interpretation` | Aide à l'interprétation clinique | IA générative si un modèle est retenu; sinon règles déclarées et table d'associations | Règles locales; Anthropic | Règles locales |
| `alertes` | Alertes de télésurveillance | **Mécanisme de décision automatisée** à règles déterministes, sans apprentissage; déclaré par transparence, hors du champ de l'IA au sens du Contrat 10.26 (ADR-0020) | — (aucun choix de moteur) | — |

Règles communes (ADR-0016, ADR-0027) : module `ia-assistance` inactif par défaut; un modèle n'est
**retenu, puis sollicité,** que par l'établissement, sous **autorisation écrite en vigueur** inscrite
au registre; tout moteur dont le lieu de traitement n'est pas déclaré ou est hors du Canada fait
**échouer le démarrage**; revenir aux règles locales est immédiat et tracé (21.6). La qualification
des alertes reste à valider par l'organisme (**QR-17**).

---

## 2. Fiches par fonctionnalité (21.2)

Texte repris des libellés livrés avec l'application (fichier de messages en français).

### 2.1 Assistant du domicile (`assistant`)

| Rubrique | Contenu |
|---|---|
| Finalité | Répondre aux questions que l'usager pose depuis son domicile (prochaine mesure, messages de l'équipe, fiches remises) par une réponse sourcée ou une orientation vers l'équipe, jamais par un texte clinique libre. |
| Données traitées | Extrait du dossier de l'usager limité à ses prochaines mesures, aux messages de son équipe et aux fiches éducatives remises, sous réserve du titre d'accès au dossier et du consentement à l'aide automatisée. |
| Résultats produits | Une réponse courte qui cite ses sources dans le dossier, ou une orientation vers l'équipe accompagnée d'un message déjà rédigé; jamais un texte clinique libre. |
| Limites connues | Ne reçoit ni valeurs de mesures, ni alertes, ni problèmes de santé : il ne peut donc pas juger d'un état de santé, et oriente toute question de santé vers l'équipe. Un moteur fondé sur un modèle peut mal comprendre une question; une réponse non conforme au contrat est écartée et la personne est invitée à écrire à son équipe. |
| Décisions influencées | Aucune décision clinique. Il peut inciter la personne suivie à écrire à son équipe. |
| Supervision humaine | Aucune relecture de chaque réponse avant affichage : le contrat de l'assistant est restreint en conséquence. La signature du moteur est affichée sous chaque réponse; chaque question est journalisée (`POSER_UNE_QUESTION`). |
| Évaluation | Essais de contrat exécutés contre chaque moteur (`ContratDAssistantTest`). |
| Fournisseur ou modèle | Règles locales par défaut; si retenu : Anthropic (modèle configuré par `telesoin.assistant.modele`) ou fournisseur déclaré du protocole ouvert |

### 2.2 Guide de l'application (`guide`)

| Rubrique | Contenu |
|---|---|
| Finalité | Expliquer le fonctionnement de l'application à la personne qui s'en sert. |
| Données traitées | Mode d'emploi de l'application seulement; aucun dossier d'usager. |
| Résultats produits | Une explication de l'usage d'un écran, tirée du mode d'emploi et citant la section consultée, ou le constat que le mode d'emploi ne répond pas. |
| Limites connues | Ne connaît que le mode d'emploi des modules actifs et des écrans ouverts à la personne; refuse les questions de soin. La question est écrite librement : une personne pourrait y saisir un renseignement personnel, ce que l'écran déconseille avant la saisie. |
| Décisions influencées | Aucune décision clinique ni administrative. |
| Supervision humaine | Aucune relecture de chaque réponse; la signature du moteur est affichée sous la réponse et chaque question est journalisée (`POSER_UNE_QUESTION_DUSAGE`). |
| Évaluation | Essais de contrat exécutés contre chaque moteur (`ContratDuGuideTest`). |
| Fournisseur ou modèle | Règles locales par défaut; si retenu : fournisseur déclaré du protocole ouvert |

### 2.3 Aide à l'interprétation clinique (`interpretation`)

| Rubrique | Contenu |
|---|---|
| Finalité | Proposer à la personne soignante une lecture des mesures et observations d'un usager, relue et statuée par elle avant toute intégration au dossier (Contrat 10.26.04 e). |
| Données traitées | Mesures et observations d'une période bornée, dépouillées de tout identifiant direct, sous réserve du consentement de l'usager à l'aide automatisée. |
| Résultats produits | Une synthèse : observations, pistes et recommandations, signée par le moteur qui l'a rédigée et conservée au dossier en écriture seule. |
| Limites connues | Lit une période bornée seulement, sans identifiant direct. Rédigée par des règles, elle se limite aux écarts aux seuils publiés et à une table d'associations déclarée; rédigée par un modèle, elle peut contenir des erreurs de fait ou de raisonnement, d'où la revue professionnelle obligatoire. |
| Décisions influencées | Peut influencer les décisions cliniques de la personne soignante qui la relit : ajustement du suivi, communication avec l'usager, suites à donner. |
| Supervision humaine | Aucune synthèse n'est opposable sans revue professionnelle; toute recommandation est retenue explicitement par une personne. Production et revue sont journalisées (`PRODUIRE_SYNTHESE`, `STATUER_SYNTHESE`). |
| Évaluation | Essais automatisés de chaque rédacteur (`InterpreteCliniqueLocalTest`, `InterpreteCliniqueClaudeTest`) et de la garde d'autorisation. |
| Fournisseur ou modèle | Règles locales par défaut; si retenu : Anthropic (modèle configuré par `telesoin.interpretation.modele`) |

### 2.4 Alertes de télésurveillance (`alertes`)

| Rubrique | Contenu |
|---|---|
| Finalité | Signaler à l'équipe soignante une mesure ou une réponse qui franchit un seuil du protocole de suivi publié, par une alerte à prendre en charge. |
| Données traitées | Mesures et réponses aux questionnaires de l'usager suivi, comparées aux seuils de la version publiée de son protocole. |
| Résultats produits | Une alerte portant son niveau, le seuil effectivement appliqué, la version des seuils et une explication. |
| Limites connues | Applique les seuils tels que le protocole publié les fixe, sans apprentissage : un seuil mal calibré produit des alertes de trop ou en manque. Une nouvelle version de protocole peut être rejouée sur l'historique avant sa publication. |
| Décisions influencées | Oriente l'attention de l'équipe soignante : quelles personnes suivies revoir en priorité. |
| Supervision humaine | Aucune alerte n'agit seule : une personne la prend en charge, l'escalade ou la ferme avec un motif, chaque geste étant journalisé. |
| Évaluation | Fonction pure éprouvée par des essais automatisés et rejouable sur l'historique (simulation des règles). |
| Fournisseur ou modèle | Aucun (règles du protocole) |

---

## 3. Aucun entraînement; architecture des flux (21.3)

**Constat du dépôt** : aucun code n'entraîne, ne réentraîne ni n'ajuste un modèle, et aucun ne
constitue de jeu de données à cette fin; les résultats sont conservés au dossier et au journal de
l'établissement seulement. Par défaut, aucune donnée ne quitte la plateforme. Ce que fait un
fournisseur des requêtes qu'il reçoit relève de son contrat (Q-21.3).

```mermaid
flowchart LR
  U[Personne : usager, soignant, utilisateur] --> P[Plateforme<br/>hébergée au Canada]
  P --> R{Moteur retenu par<br/>l'établissement}
  R -- défaut --> L[Règles locales<br/>rien ne sort]
  R -- sous autorisation écrite<br/>et consentement --> D[Moteur distant<br/>lieu déclaré au Canada]
  D -. réponse .-> P
  P --> J[(Dossier et journal<br/>de l'établissement)]
```

**Engagement (à signer — [dossier](24_dossier_a_signer.md), S-16)** : les données, documents, requêtes et résultats de l'organisme ne sont pas
utilisés pour entraîner, réentraîner ou améliorer un modèle destiné à d'autres clients ou à un usage
général sans autorisation écrite préalable de l'organisme. Avant qu'un moteur distant soit offert,
le SOUMISSIONNAIRE verse au dossier la **clause contractuelle « sans entraînement »** du fournisseur
(Q-21.3) — aucune n'est au dépôt aujourd'hui.

---

## 4. Tiers participant au traitement (21.4)

| Tiers | Systèmes | Lieu de traitement | État |
|---|---|---|---|
| Aucun (règles locales) | Tous | Plateforme (hébergement 🏗️, 20.3) | **Configuration par défaut** |
| Anthropic | `assistant`, `interpretation` | Doit être déclaré et canadien (`telesoin.{assistant,interpretation}.hebergement.pays/region`), sinon refus de démarrer | Offert seulement si configuré; **rien dans le dépôt n'établit que l'API Anthropic traite au Canada** (ADR-0027) |
| Fournisseur au protocole ouvert (exemples cités par la configuration : Azure OpenAI en région canadienne, fournisseur souverain québécois, modèle installé chez l'établissement) | `assistant`, `guide` | Déclaré, canadien; nom du fournisseur exigé (`telesoin.{assistant,guide}.fournisseur`) | Aucun choisi |

La liste des tiers **réellement en usage** est celle de l'export de l'inventaire de chaque
établissement à la date de la demande (`InventaireDeLIa.tiers`) : elle ne retient que les moteurs dont
des données sortent du parc. Le choix d'un fournisseur pour la soumission, s'il y en a un, est à faire
(Q-21.4).

---

## 5. Dossier d'information pour l'EFVP (21.7)

L'EFVP relève de l'organisme; la plateforme ne la consigne pas. Le dossier ci-dessous rassemble ce
que le SOUMISSIONNAIRE fournit pour chaque fonction d'IA traitant des renseignements personnels
(`assistant`, `interpretation`; le `guide` ne reçoit aucun dossier, mais une question libre peut en
contenir).

| Élément de l'EFVP | Source |
|---|---|
| Finalité, données, résultats, limites, décisions | Fiches du § 2 (export de l'inventaire) |
| Minimisation | Assistant : extrait limité, sans mesures ni alertes; interprétation : période bornée, sans identifiant direct |
| Consentement | Consentement de la personne à l'aide automatisée; son refus s'oppose à un moteur déclaré « hors du parc » (`telesoin.assistant.hors-du-parc`, vrai par défaut) |
| Autorisation de l'organisme | Autorisation écrite inscrite au registre, en vigueur au jour de l'usage (`RegistreDesAutorisationsIa`) |
| Communication hors du parc et lieu | Moteur retenu, fournisseur, lieu déclaré canadien; historique des choix (`ChoixDesMoteursIa`) |
| Traçabilité | Actes journalisés par système (§ 2); signature du moteur sur chaque résultat |
| Supervision humaine | § 2 (revue professionnelle obligatoire pour l'interprétation) |
| Retour arrière | Retour aux règles locales immédiat (21.6) |
| Ce qui manque | Clauses contractuelles du fournisseur (conservation, entraînement, lieu); analyse de risque propre à l'organisme |

---

## 6. Points à fixer

| Réf. | Point | Qui |
|---|---|---|
| QR-17 | Les alertes à règles fixes exigent-elles l'autorisation écrite de l'IA? (question existante) | Organisme |
| Q-21.3 | Clauses « sans entraînement » et de conservation des fournisseurs de modèles avant toute offre d'un moteur distant | Soumissionnaire |
| Q-21.4 | Retenir ou non un fournisseur de modèle pour la soumission, avec preuve contractuelle du lieu de traitement au Canada | Soumissionnaire |
| Q-21.7 | Gabarit d'EFVP de l'organisme et relecture des fiches | Organisme |
