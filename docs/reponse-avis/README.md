# Dossier de réponse — Appel d'intérêt 20260459AI

**Solution de soins virtuels et de télésurveillance en soutien à domicile**
Santé Québec Nord-de-l'Île-de-Montréal — Universitaire

| | |
|---|---|
| Échéance | **31 août 2026, 16 h 00** |
| Destinataire | Karima Saile — `karima.saile.cnmtl@ssss.gouv.qc.ca` |
| Objet du courriel | `20260459AI — Solution de soins virtuels et de télésurveillance en soutien à domicile — VINA IT Solutions inc.` |
| Format exigé | **PDF**, en français, suivant l'ordre des sections de l'avis |
| Contrainte | **Aucun prix ne doit figurer dans la réponse** |

---

## 1. Pièces à transmettre

| N° | Pièce | Sections de l'avis |
|---|---|---|
| — | [00-lettre-accompagnement.pdf](00-lettre-accompagnement.pdf) | Courriel de manifestation d'intérêt |
| 1 | [01-presentation-fournisseur.pdf](01-presentation-fournisseur.pdf) | 18.1 |
| 2 | [02-presentation-solution.pdf](02-presentation-solution.pdf) | 8, 10, 18.2 |
| 3 | [03-objets-connectes.pdf](03-objets-connectes.pdf) | 9, 18.3 |
| 4 | [04-modele-prestation-volumetrie.pdf](04-modele-prestation-volumetrie.pdf) | 11, 12 |
| 5 | [05-implantation-formation-soutien.pdf](05-implantation-formation-soutien.pdf) | 13, 14, 18.4 |
| 6 | [06-securite-renseignements.pdf](06-securite-renseignements.pdf) | 15, 18.5 |
| 7 | [07-interoperabilite-donnees-tracabilite.pdf](07-interoperabilite-donnees-tracabilite.pdf) | 16, 17, 18.6 |
| 8 | [08-conditions-reussite-limites.pdf](08-conditions-reussite-limites.pdf) | 18.7 |
| 9 | [09-reponses-questions-particulieres.pdf](09-reponses-questions-particulieres.pdf) | 19 |

Chaque pièce existe en trois formats : `.md` (source), `.docx` (travail et révision) et `.pdf`
(transmission). **Seuls les PDF sont transmis.**

## 2. Conformité aux exigences de forme (§20)

| Exigence | Statut |
|---|---|
| Rédigée en français | ● |
| Transmise en format PDF | ● |
| Suit l'ordre des sections de l'avis | ● |
| Utilise les titres et numéros de questions | ● Document 9 reprend les 20 questions dans leur libellé |
| Inclut brochures et fiches techniques | ○ **À compléter** — dépend de la confirmation du partenaire matériel |
| Distingue fonctionnalités disponibles / futures | ● Légende ● ◆ ○ ◐ △ au document 2, avec le reliquat complet énuméré au 2.9 |
| Distingue services directs / sous-traités | ● Documents 1 (§1.7), 3 (§3.4) et 4 (§4.1) |
| Identifie des références de projets comparables | ● Document 1 (§1.6), avec mention explicite de l'absence de référence en télésurveillance |
| Identifie les renseignements confidentiels | ● Mention en fin de lettre d'accompagnement |
| Aucun prix divulgué | ● Vérifié — document 4 décrit la structure et les inducteurs de coûts sans montant |

## 2 bis. Mise à jour du 25 août 2026 — la plateforme est construite

Ce dossier a été rédigé alors que VINA TÉLÉSOIN était une solution **à construire**. Elle est
aujourd'hui **construite, vérifiée et démontrable**, sans avoir jamais servi un usager réel. Les neuf
pièces ont été reprises en conséquence.

### Ce qui a changé

| Pièce | Changement |
|---|---|
| 2 | Statuts ○ « à développer » remplacés par ● « livré et vérifié » ; nouvelle légende ; chiffres de vérification mesurés au 2.8 ; encadré sur le périmètre de l'aide automatisée au 2.7 ; **reliquat complet énuméré au 2.9** |
| 5 | Délai avant les premiers usagers : **7 à 9 mois → 4 à 6 mois** ; la phase de construction devient une phase d'intégration et de durcissement |
| 8 | Limite principale reformulée : non plus « à construire » mais « jamais éprouvée en clientèle » ; deux risques ajoutés ; adaptations barrées lorsqu'elles sont faites |
| 1, 3, 4, 9 | Mêmes corrections, aux endroits correspondants |

### Trois surdéclarations corrigées

Ces affirmations figuraient dans la version antérieure et **n'étaient pas exactes** au regard du
logiciel réel. Nous les corrigeons plutôt que de les laisser découvrir :

| Affirmation retirée | État réel |
|---|---|
| « Formats d'exportation : CSV, XLSX, JSON, **FHIR R4**, PDF » (doc 7, question 14) | FHIR R4 **n'est pas** un format d'exportation. Seule la *lecture* d'une identité depuis un dossier clinique FHIR est livrée |
| « Formats d'importation : CSV, XLSX, JSON, `Bundle` FHIR, HL7 v2 » (doc 7) | Texte délimité uniquement |
| « Authentification : OpenID Connect, multifacteur **obligatoire** » (doc 6) | Session serveur à témoin `HttpOnly` et mot de passe. OIDC et MFA sont **prévus et non livrés** ; ils sont désormais déclarés comme condition préalable à la mise en service clinique |

### Chiffres de vérification cités dans le dossier

Mesurés le 25 août 2026, chaîne complète passante. À **revérifier avant transmission** si le code
évolue d'ici là.

| Mesure | Valeur | Commande |
|---|---|---|
| Essais serveur | 1 930 | `cd telesoin/telesoin-api && mvn verify` |
| Couverture agrégée | 96,4 % lignes · 94,1 % branches | idem (porte automatisée) |
| Score de mutation | domaine 93,7 % · application 95,9 % | `mvn -P mutation ... mutationCoverage` |
| Scénarios de bout en bout | 553 | `cd telesoin/telesoin-ui && npm run e2e` |
| Scénarios sur pile en conteneurs | 45 | `npm run e2e:pile-reelle` |
| Mise en page mobile | 13 | `npm run e2e:mobile-natif` |
| Adresses d'API décrites | 173 | `npm run verifier-adresses` |

## 3. Documents internes — ne pas transmettre

- [../analyse-appel-interet-20260459AI.md](../analyse-appel-interet-20260459AI.md) — analyse de l'avis,
  décomposition des exigences, analyse d'écart et positionnement.
- [../architecture-solution.md](../architecture-solution.md) — architecture de solution et
  architecture logicielle. Disponible sur demande de l'Établissement, sous réserve de confidentialité.
- [../roadmap-implantation.md](../roadmap-implantation.md) — feuille de route de mise en œuvre sur le
  socle applicatif existant. Usage interne.
- [../appel-interet-20260459AI.md](../appel-interet-20260459AI.md) — conversion de l'avis original.

## 4. À faire avant l'envoi

1. **Revérifier les chiffres du 2 bis** si le code a évolué depuis le 25 août 2026. Un chiffre de
   couverture périmé dans une réponse à un organisme public est une inexactitude, pas un détail.
2. **Confirmer le partenaire matériel et logistique** — sans quoi les documents 3 et 9 (questions 1, 2,
   3, 6, 17) demeurent déclaratifs. C'est le point bloquant principal.
3. **Obtenir les fiches techniques** des appareils retenus (exigence §20).
4. **Nommer le fournisseur infonuagique** et citer ses certifications (document 6, §6.1 et §6.8).
5. **Renseigner les données d'entreprise** : NEQ, adresse, années d'activité, nombre d'employés
   (document 1, §1.1 et §1.2) — exactement, sans arrondi.
6. **Renseigner le signataire** et ses coordonnées (lettre d'accompagnement).
7. **Valider le marquage de confidentialité** en tenant compte du fait que la Loi sur l'accès prime.
8. **Envisager de transmettre des questions de clarification** à l'Établissement avant l'échéance
   (§22) : intégration au dossier clinique attendue ou non pour le pilote ; qui assume l'installation à
   domicile ; homologation de sécurité exigée avant le pilote.
9. **Relire pour vérifier qu'aucun montant ne subsiste** dans l'ensemble du dossier.
10. Transmettre **un seul courriel** avec les 10 PDF, avant le 31 août 2026, 16 h 00.

## 5. Régénérer les DOCX et les PDF

```bash
docs/reponse-avis/build.sh
```

Le script convertit chaque `.md` en `.docx` (pandoc) et en `.pdf` (pandoc → HTML → Chrome sans
interface).
