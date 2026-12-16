# Réponses de l'organisme — Addenda no 4 (14 décembre 2026)

> Sources : [`addenda/ADD 4.md`](../../addenda/ADD%204.md), converti de `ADD 4.pdf`, et
> [`addenda/Devis, conformité et bordereau de prix ADD4.md`](../../addenda/Devis,%20conformit%C3%A9%20et%20bordereau%20de%20prix%20ADD4.md),
> converti du classeur ADD4. **Le PDF et le classeur font foi.** L'addenda prévaut sur les documents d'appel d'offres.
>
> **Le dépôt est reporté au lundi 21 décembre 2026 à 14 h**, avec ouverture publique au même moment au 287, rue
> Pierre-Saindon, 3e étage, Rimouski. Une plainte sur l'addenda se dépose au plus tard le **19 décembre 2026**.

## 1. Ce qui change

| # | Sujet | Réponse | Effet pour nous |
|---|---|---|---|
| Q1 | SBOM des critères **13.5, 13.11 et 16.3** | **Non exigées au dépôt.** Le plus bas soumissionnaire conforme les fournit **avant l'adjudication**; l'organisme peut nommer les personnes autorisées à les lire. | Répondre « Oui » et s'engager à la remise; **ne pas joindre** les SBOM au dépôt. Les tenir prêtes : sans elles, le contrat ne peut pas être adjugé. Procédure : [nomenclature logicielle § 4](../05_gouvernance/02_nomenclature_logicielle_sbom.md#4-remise-à-lorganisme-avant-ladjudication-addenda-no-4). |
| Q2 | Bordereau du **lot 1**, case I37 | Formule corrigée; date reportée. | **Remplir le classeur ADD4**, jamais l'ADD3 ni l'ADD1. |

Aucun critère n'est ajouté, retiré ni reformulé : les grilles fonctionnelle et TI du classeur ADD4 sont identiques,
cellule par cellule, à celles du classeur ADD3. Aucune story logicielle n'en découle.

## 2. La formule corrigée, vérifiée

| | ADD3 | ADD4 |
|---|---|---|
| I37 (sous-total des licences usagers, lot 1) | `=SUM(I32:I34)` | `=SUM(I32:I35)` |
| Item 11, long terme (I33, fusionnée avec I34) | compté | compté |
| Item 12, court terme (I35, fusionnée avec I36) | **oublié** | compté |

La question proposait `I33:I36`; l'organisme a écrit `I32:I35`. Les deux donnent le même résultat : I35 et I36 sont une
seule cellule fusionnée, dont la valeur est en I35, et I32 est vide. Le grand total (I38) reprend I37. Le lot 2 était
déjà juste (`=SUM(I35:I38)`).

**Conséquence sur notre prix** : si nous soumissionnons le lot 1 **par licences usagers** (items 11 et 12), un montant
calculé avec l'ADD1 ou l'ADD3 omettait toutes les licences de court terme; il est à refaire dans l'ADD4. Par licences
utilisateurs (items 5 à 10), rien ne change.

## 3. Dates recalculées

| Date | Jalon | Source |
|---|---|---|
| 19 décembre 2026 | Dernier jour pour une plainte sur l'addenda no 4 | ADD4 |
| **21 décembre 2026, 14 h** | **Dépôt et ouverture publique** | ADD4 |
| 4 février 2027 | Fin de validité des soumissions : 45 jours après la date limite (30 janvier auparavant) | Régie 1.06.15 |
| 6 mars 2027 | Fin de validité si l'organisme la prolonge de 30 jours (1er mars auparavant) | Régie 1.06.15 |

- **Questions** : l'organisme peut ignorer une question reçue cinq jours ouvrables ou moins avant le dépôt
  (Régie 1.04.01). Avec la nouvelle date, ce délai est déjà entamé : rien d'essentiel ne doit dépendre d'une réponse.
- **Attestation de Revenu Québec** : valide jusqu'à la fin des trois mois qui suivent le mois de sa délivrance. Le
  report reste en décembre : une attestation valide le 16 l'est aussi le 21. Elle ne doit pas être délivrée après
  l'heure limite (Régie 1.06.23).
- **Addenda** : déposer vaut reconnaissance des quatre addendas (Régie 7.03).

## 4. À faire avant le dépôt

| Geste | Responsable | État |
|---|---|---|
| Reporter la grille de conformité et les prix dans le **classeur ADD4** | Soumission, finances | À faire |
| Lot 1 : vérifier que I37 additionne les items 11 et 12, puis signer le bordereau | Finances | À faire |
| 13.5, 13.11 et 16.3 : « Oui », preuve « SBOM remise avant l'adjudication (addenda no 4, Q1) », avec la description de l'outillage, sans la liste des composants | Soumission | Texte prêt, § 5 |
| Retirer toute SBOM des pièces jointes | Soumission | À vérifier à l'assemblage |
| Tenir prêt l'ensemble des SBOM de la version déposée | Réalisation | ✅ Produit par la CI à chaque version |
| Garder la démonstration OVH stable jusqu'à l'adjudication | Exploitation | Continu |

## 5. Texte proposé pour la grille TI

- **13.5** — « Oui. Aucune composante locale n'est nécessaire au fonctionnement de la solution. Le client de relevé des
  horaires (critère 17.6) est une composante **facultative**, offerte si l'organisme préfère recevoir les horaires sur
  son propre serveur; sa fiche est jointe. Sa SBOM sera remise avant l'adjudication, selon l'addenda no 4. »
- **13.11** — « Oui. Une nomenclature logicielle au format CycloneDX 1.6 est produite automatiquement pour chaque version
  (API, application web, application mobile, images de conteneurs), avec ses empreintes SHA-256. Elle sera remise avant
  l'adjudication aux personnes désignées par l'organisme, selon l'addenda no 4. »
- **16.3** — « Oui. L'inventaire des composantes et dépendances est régénéré à chaque version et chaque semaine, et
  analysé pour les vulnérabilités connues. Il sera remis avec la SBOM, selon l'addenda no 4. »
