# US-309 — Intégrer documentation d'utilisateur et aide contextuelle en français

| Métadonnée | Valeur |
|---|---|
| Épopée | EP-3 Conformité contractuelle |
| Module | `aide` (socle) |
| Force | SOURCE — Contrat 0.01.08, 9.03, 10.15, 10.20, 10.03 a) b) c) |
| Priorité | P1 |
| Release | R4 |
| Dépend de | — (consomme US-104 pour filtrer par modules actifs) |
| ADR | — |
| Maquette | — (panneau d'aide dans chaque écran) |
| Écarts couverts | FONC-S10, FONC-S11 |

## 1. Récit

**En tant qu'**utilisateur sans compétence technique,
**je veux** trouver dans chaque écran une aide en français qui explique ce que je peux faire et comment résoudre les problèmes fréquents,
**afin d'**utiliser la solution correctement — et **en tant que** formateur de l'établissement, disposer d'un guide complet pour former mes collègues.

## 2. Analyse

**Clauses.** 0.01.08 : la Documentation d'Utilisateur doit permettre a) à un technicien de **former** les
utilisateurs et b) à un utilisateur non technique de comprendre, utiliser et **identifier les modes de
dépannage** des problèmes fréquents. 10.15 : remise **simultanément au déploiement**. 9.03 : l'organisme
suit ses instructions — elle conditionne la garantie (10.21). 10.20 : former les utilisateurs; formation
initiale = item du Bordereau. 10.03 a)-c) : interfaces, consignes, documentation, formation en français.

**État actuel** (`gitnexus context AideController`, Grep) : `fonctionnalites/aide/aide.ts`,
`guide-d-usage.ts`, `service-aide.ts`; serveur `AideController`, `domain/assistance/GuideDeLApplication`,
`SectionDAide`, `infrastructure/assistance/GuideLocal` / `GuideOuvert` (guide d'usage avec moteur local ou
ouvert). Acquis réel : une aide d'usage existe.

**Écarts.** L'aide n'est pas filtrée par **modules actifs** du tenant ni par permissions; pas de guide du
formateur ni de section dépannage structurée; pas de version de documentation liée à la version
logicielle (US-308); l'établissement ne peut pas ajouter ses consignes locales.

## 3. Règles métier

| ID | Règle | Source |
|---|---|---|
| RG-309-1 | Chaque module livre sa documentation (guide utilisateur, guide formateur, dépannage) versionnée avec lui; le module n'est pas publiable sans elle. | 10.15 |
| RG-309-2 | Un utilisateur ne voit que l'aide des modules actifs de son tenant et des actions que ses permissions ouvrent. | Mandat, minimisation |
| RG-309-3 | Chaque écran expose un lien d'aide contextuelle vers la section correspondante (clé d'écran → section). | 0.01.08 b) |
| RG-309-4 | Section « Dépannage » obligatoire par module : symptôme, cause probable, geste à faire, quand demander du soutien (lien US-307). | 0.01.08 b) |
| RG-309-5 | L'admin du tenant peut ajouter des **consignes locales** (texte riche assaini) à une section, sans modifier le texte du fournisseur. | Mandat DYN |
| RG-309-6 | Toute la documentation est en français; l'anglais est facultatif via la langue de l'utilisateur. | 10.03 |
| RG-309-7 | Le suivi de formation (qui a suivi quoi) est enregistré si l'établissement active l'option (paramètre). | 10.20 |
| RG-309-8 | Si le guide utilise un moteur d'IA (`GuideOuvert`), il relève d'US-310 (autorisation préalable). | 10.26 |

## 4. Données

`section_aide` (module_cle, version_module, cle_ecran, langue, type : guide/formateur/dépannage, contenu),
`consigne_locale` (tenant_id, section_cle, contenu, auteur, version), `suivi_formation` (tenant_id,
compte_id, module_cle, session, date).

## 5. API

| Méthode | Chemin | Permission | Module | Erreurs typées |
|---|---|---|---|---|
| GET | `/api/aide/sections?ecran=` | authentifié | `aide` | `ModuleInactif` |
| GET | `/api/aide/documentation/{module}.pdf` | authentifié | `aide` | `ModuleInactif` |
| PUT | `/api/admin/aide/consignes/{section}` | `aide.administrer` | `aide` | `ContenuNonAutorise` (HTML non assaini) |
| POST | `/api/admin/formation/suivis` | `formation.consigner` | `aide` | — |

## 6. Parcours BPMN 2.0

| # | Couloir | Élément BPMN | Action utilisateur / système | Écran | Données | Permission | Suite |
|---|---|---|---|---|---|---|---|
| 1 | Utilisateur | Événement début | Activer « Aide » dans un écran | Tout écran | Clé d'écran | authentifié | 2 |
| 2 | Système | Tâche service | Filtrer sections par module actif et permissions | — | Sections | — | 3 |
| 3 | Utilisateur | Tâche utilisateur | Lire, ouvrir « Dépannage » | Panneau d'aide | — | — | 4 |
| 4 | Utilisateur | Passerelle XOR | Problème résolu ? | — | — | — | 6 / 5 |
| 5 | Utilisateur | Tâche utilisateur | « Demander du soutien » (pré-rempli : écran, module) | CO-04 | — | `soutien.demander` | 6 |
| 6 | Utilisateur | Événement fin | Fin | — | — | — | — |

## 7. Critères d'acceptation

```gherkin
Scénario: Aide limitée aux modules actifs
  Étant donné le module "telesurveillance" inactif chez GASPESIE
  Quand une intervenante de GASPESIE cherche "alerte"
  Alors aucune section de télésurveillance n'apparaît

Scénario: Consigne locale
  Quand l'administrateur de BSL ajoute une consigne à "Planifier une visite"
  Alors elle s'affiche sous le texte du fournisseur, identifiée comme consigne de l'établissement

Scénario: Accessibilité du panneau d'aide
  Alors le panneau s'ouvre et se ferme au clavier, le focus revient au bouton d'aide, il ne recouvre aucun champ actif aux 4 largeurs
```

## 8. Tests

- Test de publication : un module sans documentation (3 types) ne passe pas la CI.
- Domaine : filtrage, assainissement des consignes.
- E2E : panneau d'aide dans chaque nouvel écran (ajout à la liste des écrans couverts), axe-core, non-chevauchement.

## 9. Impact gitnexus

| Commande | Résultat |
|---|---|
| `gitnexus query "assistant conversationnel question usage"` | `PoserUneQuestion`, `AssistantConversationnel`, `AssistantController` |
| À exécuter | `gitnexus context AideController`, `gitnexus impact GuideDeLApplication`, `gitnexus impact SectionDAide` |

## 10. Risques et questions ouvertes

- Profils et volumes de formation, présentiel ou à distance (Q 45) : Bordereau.
- Format de documentation exigé (PDF imprimable, en ligne) : Devis.
