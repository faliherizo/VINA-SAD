# Dossier de santé — feuille de route

**VINA TÉLÉSOIN** · complément à la [feuille de route d'implantation](../roadmap-implantation.md)

Le découpage suit une règle : **chaque lot est livrable seul et démontrable seul**. Un lot qui ne
peut pas être montré à une infirmière n'est pas un lot, c'est une étape technique déguisée.

---

## État au 20 août 2026

| Lot | État | Vérifié par |
|---|---|---|
| L1 Problèmes et allergies | **livré** | domaine 100 % lignes et branches · 26 essais HTTP · axe-core |
| L2 Médication et répertoire | **livré** | idem · autocomplétion éprouvée au clavier |
| L3 Consultations | **livré** | idem · contexte figé vérifié après modification du dossier |
| L4 Chronologie | **livré** | ordre de survenue vérifié, saisies différées signalées |
| L5 Contexte pour l'aide à l'interprétation | **livré** | le résumé reste sans identifiant direct |
| L6 Espace usager et mobile | **livré** | web et React Native, lecture seule |
| L7 Cloisonnement, accessibilité, démonstration | **livré** | balayages inter-locataires et d'habilitations · accessibilité dans chaque état · huitième segment du film, commenté et sous-titré |
| L8 Messagerie à part et avis d'arrivée | **livré** | filtrage par titre éprouvé dans le cas d'utilisation · troncature de l'aperçu 100 % branches · axe-core liste et fil ouvert · avis démontré dans le film |

> Le film compte désormais **huit segments**. Le huitième démontre le dossier de santé et l'aide à
> l'interprétation sur la pile complète, et il est **commenté à voix haute et sous-titré** — voir
> [`07-film-de-demonstration.md`](07-film-de-demonstration.md).

---

## Vue d'ensemble

```mermaid
gantt
    dateFormat YYYY-MM-DD
    axisFormat %d %b
    title Dossier de santé — séquence de livraison

    section Socle
    L1 Problèmes et allergies        :l1, 2026-08-20, 5d
    L2 Médication et répertoire      :l2, after l1, 5d
    section Clinique
    L3 Consultations                 :l3, after l2, 6d
    L4 Chronologie du dossier        :l4, after l3, 3d
    section Intégration
    L5 Contexte pour l'aide à l'interprétation :l5, after l4, 2d
    L6 Espace usager et mobile       :l6, after l4, 3d
    section Vérification
    L7 Cloisonnement, accessibilité, démonstration :l7, after l6, 3d
```

---

## L1 — Problèmes de santé et allergies

**Ce qu'on peut montrer à la fin** : une infirmière ouvre le dossier d'une usagère, consigne
« insuffisance cardiaque, constatée le 3 mars », consigne une allergie sévère à la pénicilline avec
la réaction observée, puis résout un problème ancien. Le pilotage clinique voit tout, ne peut rien
consigner. Un intervenant de l'autre établissement ne voit rien.

| Livrable | Détail |
|---|---|
| Domaine | `ProblemeDeSante`, `AllergieOuIntolerance`, `StatutAllergique`, invariants P1–P5 et A1–A3 |
| Application | `TenirLaListeDesProblemes`, `TenirLesAllergies` — habilitations, arbitrage du doublon (P6), A4 |
| Persistance | `sante_probleme`, `sante_allergie`, `sante_statut_allergique` (changeset 025) |
| REST | `/api/usagers/{id}/sante/problemes`, `/api/usagers/{id}/sante/allergies` |
| Écran | Volets « Problèmes » et « Allergies » de `/usagers/{id}/sante` |
| Essais | Domaine 100 %, application 95 %, cloisonnement, axe-core, mise en page 4 largeurs |

**Risque** : la criticité d'une allergie signalée par la seule couleur. **Parade** : le libellé
accompagne toujours la pastille (WCAG 1.4.1), vérifié par l'essai d'accessibilité.

---

## L2 — Médication et répertoire des produits

**Ce qu'on peut montrer** : la saisie d'un médicament par autocomplétion sur le répertoire importé ;
l'arrêt d'un traitement avec son motif ; le refus d'une seconde ligne active pour le même produit ; le
refus — avec possibilité de dérogation motivée — d'un produit auquel la personne est allergique.

| Livrable | Détail |
|---|---|
| Domaine | `LigneDeMedication`, `ProduitDuRepertoire`, `SourceDeLaMedication`, `VoieDAdministration`, invariants M1–M4 |
| Application | `TenirLeProfilMedicamenteux` — arbitrages M5 et M6 |
| Persistance | `sante_medication`, `sante_produit` (changeset 026) + import du fichier |
| REST | `/api/usagers/{id}/sante/medication`, `/api/sante/produits?terme=` |
| Écran | Volet « Médication » avec autocomplétion accessible (combobox ARIA, navigation clavier complète) |

**Risque** : l'autocomplétion est le composant le plus souvent inaccessible d'une interface.
**Parade** : `role="combobox"` + `aria-activedescendant`, résultats annoncés par région *live*,
sélection au clavier — vérifié en l'état « liste ouverte », pas seulement au repos.

---

## L3 — Consultations

**Ce qu'on peut montrer** : une téléconsultation consignée avec son motif, ses signes vitaux (dont une
température par voie axillaire), le référentiel appliqué et sa version ; sa clôture, qui fige les
problèmes actifs et la médication ; une rectification qui désigne la consultation corrigée sans
l'effacer.

| Livrable | Détail |
|---|---|
| Domaine | `Consultation`, `SignesVitaux`, `TypeDeConsultation`, `NiveauDUrgence`, invariants C1–C3, C5–C7 |
| Application | `TenirLesConsultations` — C4 (figer le contexte à la clôture) |
| Persistance | `sante_consultation`, `sante_consultation_signes`, `sante_consultation_contexte` (changeset 027) |
| REST | `/api/usagers/{id}/sante/consultations` |
| Écran | Volet « Consultations », liste antéchronologique dépliable |

**Risque** : une consultation ouverte et jamais close encombre le dossier. **Parade** : l'écran
distingue visiblement *en cours* de *close*, et la chronologie l'affiche comme telle.

---

## L4 — Chronologie du dossier

**Ce qu'on peut montrer** : une seule liste datée qui mêle problèmes, allergies, consultations,
médication, mesures, alertes et synthèses d'aide à l'interprétation — ordonnée sur la **survenue
clinique** et non sur la saisie, chaque entrée nommant son auteur.

| Livrable | Détail |
|---|---|
| Application | `ConsulterLaChronologie` — vue dérivée, aucun magasin d'agrégats (H1) |
| REST | `/api/usagers/{id}/sante/chronologie` |
| Écran | Volet « Chronologie » avec filtres par type |

**Risque** : une chronologie qui contredit les volets. **Parade** : elle est **dérivée** des mêmes
lectures, jamais tenue en parallèle — même principe qu'AD-26 pour les rapports.

---

## L5 — Contexte clinique pour l'aide à l'interprétation

**Ce qu'on peut montrer** : la même désaturation, lue une fois sans le dossier et une fois avec —
« MPOC sévère, bronchodilatateur depuis mars, allergie à la pénicilline » change ce que la lecture
propose de vérifier.

| Livrable | Détail |
|---|---|
| Port | `LectureDuDossierDeSante` → `ResumeSante` (AD-36) |
| Domaine | `DonneesAInterpreter` reçoit problèmes actifs, allergies et médication active |
| Essais | La minimisation reste vérifiée : le résumé ne porte **aucun** identifiant direct |

**Risque** : élargir le résumé finirait par y faire entrer un nom. **Parade** : l'essai qui affirme
l'absence d'identifiant direct s'applique au résumé complet, dossier de santé compris.

---

## L6 — Espace de l'usager et application mobile

**Ce qu'on peut montrer** : l'usagère ouvre « Ma santé » sur son téléphone et voit ses problèmes
actifs, ses allergies, ses médicaments actifs et ses dernières consultations. Elle ne peut rien
modifier. Un proche aidant consenti voit la même chose depuis le web ; un proche sans consentement ne
voit rien.

| Livrable | Détail |
|---|---|
| REST | `/api/espace-usager/{id}/sante` (lecture seule) |
| Écran web | Volet « Ma santé » dans l'espace usager |
| Mobile | Écran « Ma santé » (React Native), cibles ≥ 44 px |

---

## L7 — Cloisonnement, accessibilité et démonstration

| Livrable | Détail |
|---|---|
| Cloisonnement | Chaque nouvelle adresse ajoutée à `CloisonnementMultiLocataireTest` — lecture croisée, écriture croisée, lecture par identifiant connu |
| Habilitations | Chaque nouvel écran ajouté au balayage des 5 profils : zéro 401/403 inattendu |
| Accessibilité | Chaque volet, **dans chaque état**, sans violation axe-core ; contrastes calculés ; tabulation vérifiée |
| Mise en page | 390 / 768 / 1280 / 1680 px : aucun débordement, aucun chevauchement, alignements |
| Démonstration | Un segment vidéo « Dossier de santé » ajouté au film des essais de bout en bout |
| Couverture | Rapport agrégé > 90 % lignes, cliquet maintenu ; MSI du domaine ≥ 90 % |

---

## Ce qui n'est pas planifié, et pourquoi

| Écarté | Raison |
|---|---|
| Prescription électronique | Le dossier consigne ce que la personne prend ; il ne prescrit pas. Suppose signature, DSQ-Rx, certification. |
| Détection d'interactions médicamenteuses | Suppose une base de connaissances certifiée et tenue à jour. La règle M6 couvre le seul cas décidable seul. |
| Fusion de dossiers en doublon | Le rapprochement se fait sur le NAM à l'import. |
| Reprise des données du socle SIGCT | Aucune passerelle n'existe ; le dossier se constitue au fil des consultations. |
