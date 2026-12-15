# ADR-0270 — Contrats des adaptateurs de modèle de langage joués sur un vrai modèle servi par Ollama

- **Statut** : Accepté
- **Date** : 2026-12-15
- **Exigences** : US-651 (toute dépendance externe simulée); tests de contrat par port contre toutes les implantations
- **S'appuie sur** : ADR-0020 et ADR-0027 (moteurs d'IA), ADR-0183 (catégories d'essais), ADR-0266 (registre, lacune L1)
- **Migration** : aucune

## Contexte et problème

Quatre adaptateurs de modèle de langage ne jouaient leur contrat que contre la doublure locale : un serveur à réponse
préparée ne dit rien de ce qu'un modèle répond. Il faut un vrai modèle, sans clé ni fournisseur, dans l'étape
d'intégration.

## Faits mesurés (2026-12-15, machine de développement, processeur seul)

| Point | Constat |
|---|---|
| Protocole ouvert (`/v1/chat/completions`) | Servi; `response_format: json_schema` respecté |
| API Messages (`/v1/messages`) | Servie, mais `output_config.format` est **ignoré** : le modèle rend du texte libre. Le source de la version 0.40.22 le confirme (`OutputConfig` ne porte que `effort`) |
| `qwen2.5:0.5b` | Ne tient pas le contrat du guide : range toute question en « hors sujet clinique » |
| `qwen2.5:1.5b` | Tient les règles des deux contrats, mais reste très prudent : il n'a rendu ni explication sourcée ni réponse appuyée |
| `qwen2.5:3b` | Non évalué : le moteur répond en erreur 500 dans Docker sur cette machine |
| Fils de calcul | Un par cœur de l'hôte, malgré la limite du conteneur : plus de 100 s pour 30 jetons, contre 2 à 5 s à quatre fils |

## Options considérées

1. **Ollama et `qwen2.5:1.5b`, en conteneur**, contrats complets. — **retenue**
2. **`qwen2.5:0.5b`, règles de jugement sautées** pour les modèles.
3. **Relais d'essai** traduisant la sortie structurée de l'API Messages vers le format propre d'Ollama.
4. **Fournisseur réel** avec une clé d'essai.

## Décision

1. `MoteurOllamaDEssai` lance `ollama/ollama:0.40.22` et `qwen2.5:1.5b` (empreinte du manifeste vérifiée à chaque
   démarrage). Le modèle (≈ 1 Go) est tiré une fois dans le volume nommé `telesoin-essais-ollama`.
2. Un modèle dérivé, mêmes poids, borne les fils de calcul (quatre au plus) et pose une pénalité de répétition de 1,1.
   Ces réglages du moteur n'ont pas d'équivalent dans le protocole ouvert; ni la consigne ni le schéma ne changent.
3. `ContratDAssistantTest` et `ContratDuGuideTest` deviennent des suites abstraites, un exécuteur par implantation. Les
   assertions restent celles d'avant, avec trois ajouts (réponse complète, sources du guide reçues, moteur
   injoignable) et **un seul assouplissement** : sur une saisie absurde, une implantation fondée sur un modèle peut
   lever l'indisponibilité déclarée par son port. Ollama interrompt en effet une génération répétitive par une
   erreur 500.
4. `AssistantOuvert` et `GuideOuvert` sortent de `LACUNES_ADMISES`. **`AssistantClaude` et `InterpreteCliniqueClaude` y
   restent** : aucune réponse conforme ne peut revenir d'Ollama. `AdaptateursAnthropicSurOllamaTest` éprouve leur
   protocole et leur indisponibilité, et échouera si Ollama se met à servir la sortie structurée.

## Conséquences

- **Positives** : deux contrats joués contre un vrai modèle, sans clé. L'essai a révélé un défaut des deux adaptateurs
  de l'API Messages : une réponse hors schéma sortait en erreur de la trousse, dont le message recopie le texte du
  modèle. Elle devient l'indisponibilité du port, sans ce texte.
- **Négatives** : plusieurs minutes d'essais d'intégration, une image d'environ 3,5 Go et un premier tirage qui exige le
  réseau.
- **Ce que cela ne prouve pas** : la qualité clinique d'un modèle. Le contrat porte sur quelques questions et le petit
  modèle oriente presque toujours vers l'équipe. Le moteur que l'organisme retiendra devra être évalué pour lui-même.
- **À surveiller** : le résultat dépend de l'image et du modèle épinglés; une autre architecture de processeur peut
  donner d'autres réponses. Changer l'un ou l'autre se décide ici.

## Options écartées

- **0.5b et règles sautées** : les règles sautées sont celles qui motivaient la lacune.
- **Relais d'essai** : on éprouverait notre traduction, non un serveur de l'API Messages.
- **Fournisseur réel** : réseau, clé et entente; aucun fournisseur n'est retenu.

## Exécution en CI et indisponibilité à l'écran (complément du 2026-12-15)

- Ces essais portent la marque JUnit `ollama` (`CategoriesDesEssaisTest` le vérifie) : les tranches PostgreSQL les
  écartent, et une étape à part les joue, **non bloquante** (`api-integration-ollama`). L'image et le modèle pèsent
  plusieurs gigaoctets; un registre lent ne doit pas retenir une livraison. Contrepartie : une rupture de contrat avec
  un vrai modèle se voit dans cette étape, sans arrêter la chaîne. Les contrats contre les doublures restent bloquants.
- `AssistanceIndisponible` et `GuideIndisponible` rendent maintenant un 503 rédigé dans la langue de la personne, avec
  la voie qui reste ouverte; la cause va au journal. Sans gestionnaire, elles sortaient en 500.
