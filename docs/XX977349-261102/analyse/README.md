# Dossier d'analyse — Appel d'offres XX977349-261102

**Objet :** Informatisation des soins à domicile — licence d'utilisation d'une solution
**Organisme :** Santé Québec — Établissement du Bas-Saint-Laurent (mandataire) · Lot 1 Gaspésie · Lot 2 Bas-Saint-Laurent
**Émission :** 16 novembre 2026 · **Dépôt :** 21 décembre 2026 à 14 h 00 (SEAO; reporté par l'[addenda no 4](questions/reponses_addenda_4.md)) · **Adjudication :** prix le plus bas, par lot
**Révision du dossier :** 2026-11-16 — relecture intégrale des trois PDF, corrections tracées dans [01_analyse/07_errata_analyse.md](01_analyse/07_errata_analyse.md)

## ⚠ Pièces manquantes

Le **Devis** (annexe 0.01.07 du Contrat), le **Bordereau de prix** (Excel) et la **Grille des
exigences de conformité** (page vide) ne sont pas fournis. Les fonctions SAD sont donc des
**propositions**; le socle de la plateforme (tenants, modules, référentiels dynamiques) et les
obligations contractuelles sont, eux, engageables.

## Plan du dossier

| Dossier | Contenu |
|---|---|
| [01_analyse/](01_analyse/) | [01 Synthèse](01_analyse/01_synthese_appel_offres.md) · [02 Exigences du soumissionnaire](01_analyse/02_exigences_soumissionnaire.md) · [03 Exigences fonctionnelles](01_analyse/03_exigences_fonctionnelles.md) · [04 Non fonctionnelles](01_analyse/04_exigences_non_fonctionnelles.md) · [05 Contractuelles et affaires](01_analyse/05_exigences_contractuelles_et_affaires.md) · [06 Questions au client](01_analyse/06_questions_a_adresser_au_client.md) · [07 Errata](01_analyse/07_errata_analyse.md) · [08 Plateforme dynamique](01_analyse/08_exigences_plateforme_dynamique.md) · **[09 Traçabilité des exigences fonctionnelles](01_analyse/09_tracabilite_exigences_fonctionnelles.md)** (état réel, preuve, test e2e) · **[10 Exigences du Devis](01_analyse/10_exigences_du_devis.md)** (181 critères obligatoires, état de la solution, lots, livrables) · **[11 Analyse de l'addenda no 1](01_analyse/11_analyse_addenda_1.md)** (2026-11-30 : amendements, réponses, stories US-554 à US-566) |
| [02_architecture/](02_architecture/) | **[00 Document d'architecture de solution](02_architecture/00_document_architecture_solution.md)** (RACI, principes, besoins, ENF) · [01 Architecture](02_architecture/01_architecture_solution.md) · [02 MCD](02_architecture/02_mcd.md) · [03 Séquences](02_architecture/03_sequences.md) · [04 BPMN 2.0 en tableaux](02_architecture/04_bpmn_2_tableaux.md) · [05 Sécurité et interopérabilité](02_architecture/05_securite_donnees_interoperabilite.md) · [06 Modèle dynamique](02_architecture/06_modele_dynamique_parametrage.md) · [07 C4 (C1 à C4)](02_architecture/07_c4_modele.md) · [08 RPO/RTO, SLA/SLO/SLI](02_architecture/08_disponibilite_continuite_slo.md) · [09 Déploiement](02_architecture/09_deploiement.md) · [10 SLA, SLI, SLO et essais de charge](02_architecture/10_sla_sli_slo_essais_de_charge.md) (JMeter, CSV) · [18 SLI, SLO et SLA par classe d'opération](02_architecture/18_sli_slo_sla_par_classe_d_operation.md) (inventaire JMeter de chaque opération) |
| [03_roadmap_stories/](03_roadmap_stories/) | [Roadmap](03_roadmap_stories/01_roadmap.md) · [Backlog](03_roadmap_stories/02_backlog_stories.md) · [fiches d'analyse par story](03_roadmap_stories/stories/) · [Journal de réalisation](03_roadmap_stories/03_journal_realisation.md) |
| [04_maquettes/](04_maquettes/) | [Maquettes des pages (Markdown)](04_maquettes/maquettes_pages.md) · 6 écrans SVG/PNG conceptuels |
| [05_gouvernance/](05_gouvernance/) | [Hypothèses, décisions, risques, traçabilité](05_gouvernance/01_hypotheses_decisions_risques.md) · [ADR (MADR)](05_gouvernance/adr/README.md) |
| [06_ecarts/](06_ecarts/) | [Écarts entre la solution actuelle `telesoin` et la cible](06_ecarts/01_analyse_ecarts_solution_actuelle.md) |
| [questions/](questions/) | **Réponses de l'organisme — addendas [no 1](questions/reponses_addenda_1.md), [no 2](questions/reponses_addenda_2.md), [no 3](questions/reponses_addenda_3.md) et [no 4](questions/reponses_addenda_4.md)** · Inventaire exhaustif des questions d'atelier, avec réponses déjà présentes aux documents · **[Questions issues de la réalisation](questions/questions_issues_de_la_realisation.md)** (décisions à valider, reliées aux exigences) |

## Lecture rapide

1. **Décider** : [synthèse §1.7-1.8](01_analyse/01_synthese_appel_offres.md) — risques bloquants (Devis, Bordereau, TGV).
2. **Soumettre** : [liste de contrôle](01_analyse/02_exigences_soumissionnaire.md#25-liste-de-contrôle-du-dépôt) et questions avant le **8 décembre 2026**.
3. **Construire** : [écarts](06_ecarts/01_analyse_ecarts_solution_actuelle.md) → [roadmap](03_roadmap_stories/01_roadmap.md) → [backlog](03_roadmap_stories/02_backlog_stories.md).
4. **Mettre en service** : [ce qui reste à faire](reste-a-faire.md) — configuration, déploiement OVH et Azure, APK et magasins, décisions attendues.

## Outillage

Le code `telesoin/` est indexé par **gitnexus** (`gitnexus analyze --skip-git --skip-agents-md .`,
23 721 nœuds). Chaque fiche de story indique les commandes `gitnexus impact` à exécuter avant
modification; réindexer après chaque changement structurel.

## Légende

**SOURCE** = stipulé dans les documents reçus · **MANDAT** = exigence interne « tout dynamique » ·
**PROPOSITION** = conception suggérée · **À CONFIRMER** = Devis, addenda ou réponse écrite requis.
