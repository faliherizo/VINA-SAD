# 6. Questions à adresser à Santé Québec — priorisées

> **2026-11-17 — ne plus transmettre.** L'organisme a refusé de répondre à cet inventaire. Les seules
> questions à envoyer, et l'essentiel à savoir, sont dans
> [../questions/questions_essentielles_reformulees.md](../questions/questions_essentielles_reformulees.md).

> Révision 2026-11-16. Les questions dont la réponse figure déjà aux documents ont été retirées ou reformulées (errata E-05, E-06).

## Envoi
Par courriel à la gestionnaire du dossier, avec numéro et titre de l'AO (Régie 1.04.01), **au plus tard
le 8 décembre 2026** : une question reçue 5 jours ouvrables ou moins avant le dépôt (9 déc. ou après)
peut être ignorée. Les réponses n'ont de valeur que publiées en **addenda** sur SEAO.

## P0 — Bloquantes avant analyse de conformité
- **Q-P0-01** Pouvez-vous publier le **Devis** (annexe 0.01.07 du Contrat) en format natif?
- **Q-P0-02** Pouvez-vous publier le **Bordereau de prix** officiel (Excel) avec ses feuilles et formules, par lot?
- **Q-P0-03** La **Grille des exigences de conformité** (Formulaire, annexe 7.00, p. 19) est vide dans le PDF : pouvez-vous la publier?
- **Q-P0-04** Quelles exigences du Devis entraînent un rejet automatique (Régie 1.12.01 g, j) et quels **essais de conformité** (1.13.03 b) seront menés?
- **Q-P0-05** Peut-on soumissionner pour **un seul lot**? Une même soumission peut-elle couvrir les deux lots avec un bordereau par lot?
- **Q-P0-06** Volumes estimatifs par lot (utilisateurs, intervenants, usagers actifs, visites/jour) servant au calcul du plus bas prix (Régie 10.02)?
- **Q-P0-07** (reformulée — errata E-05) La Régie 1.06.21 admet une solution **non certifiée TGV** au dépôt, sans déploiement avant certification. Existe-t-il une **date butoir** d'obtention au-delà de laquelle le contrat est résilié? La certification doit-elle couvrir web, mobile et API?
- **Q-P0-08** Le montant total avec options pourrait-il atteindre **1 M$** (autorisation AMP exigée au dépôt, Régie 1.08.08)?
- **Q-P0-09** (incohérence I-01) La clause **10.26.01** « Utilisation de l'IA — autorisation préalable requise » reproduit le texte de la certification TGV (10.27). Quel est le texte voulu? Confirmez-vous que tout usage d'IA intégré à la solution (assistant, synthèse, aide à l'interprétation) requiert l'autorisation écrite décrite en 10.26.02?
- **Q-P0-10** (incohérence I-02) La liste des annexes du Contrat cite 10.14.02, 10.24.03 et 10.24.06 A-C; le texte cite 10.13.02, 10.23.03 et 10.23.06 A-C. Quelle numérotation fait foi?
- **Q-P0-11** (incohérence I-05) L'engagement de confidentialité (annexe 10.23.03) ne nomme que Santé Québec Bas-Saint-Laurent : faut-il une version au nom de Santé Québec Gaspésie pour le lot 1?
- **Q-P0-12** Quelles sont les **heures de soutien** (10.18) et le **taux de disponibilité** exigé (10.08) avec sa méthode de calcul et ses exclusions?

## P1 — Périmètre clinique et processus métier
9. Quels profils utilisent la solution (infirmiers, travailleurs sociaux, ergothérapeutes, médecins, auxiliaires, coordonnateurs, gestionnaires, personnel administratif)?
10. Quels processus sont dans le périmètre : référence, admission, évaluation, plan de soins, planification, visite, documentation clinique, coordination, congé?
11. Quels formulaires cliniques et administratifs doivent être fournis? Sont-ils standardisés ou configurables?
12. Quels actes, évaluations, échelles, nomenclatures et terminologies doivent être supportés?
13. Quelles signatures, cosignatures, validations et règles de correction sont requises?
14. Quel système est maître pour l'identité du patient, les coordonnées, les professionnels, les épisodes et les plans de soins?
15. Quels sont les volumes : patients actifs, visites/jour, utilisateurs simultanés, documents, croissance annuelle?
16. La planification doit-elle gérer les compétences, territoires, temps de déplacement, horaires, urgences et récurrences?
17. Une application mobile native est-elle requise? Quels appareils et systèmes d'exploitation?
18. Le mode hors ligne est-il requis au domicile? Quelles données peuvent être mises en cache et pendant combien de temps?
19. Les notifications, rappels, communications sécurisées et échanges interprofessionnels sont-ils dans le périmètre?
20. Quels tableaux de bord et indicateurs sont attendus?

## P1 — Intégration et interopérabilité
21. Quelles interfaces sont obligatoires (Dossier santé Québec, systèmes cliniques locaux, ADT, identité, laboratoire, pharmacie, imagerie, RH, gestion des horaires)?
22. Quels standards et profils d'interopérabilité sont exigés (HL7 v2, FHIR, IHE, terminologies)?
23. L'organisme fournit-il un moteur d'intégration/API Gateway ou le fournisseur doit-il le fournir?
24. Quels environnements d'intégration, jeux de tests et responsables techniques seront disponibles?
25. Les échanges sont-ils synchrones, asynchrones, temps réel ou batch? Quelles garanties de livraison et reprise?

## P1 — Sécurité, vie privée et hébergement
26. Quelles politiques, directives et normes internes du réseau doivent être appliquées (référencées dans le Devis)?
27. Quel niveau de cloisonnement est requis entre les établissements et entre les lots?
28. Le Contrat 10.23.04 exige le Canada pour toutes les infrastructures, relève et sauvegardes comprises : une préférence pour le Québec existe-t-elle?
29. Quel RTO/RPO est attendu? Quelle fréquence de sauvegarde et quelle rétention?
30. Quelles exigences de chiffrement, gestion de clés, MFA, fédération d'identité et accès privilégié sont imposées?
31. Quels événements doivent être journalisés, quelle durée de rétention et quel accès aux journaux?
32. Quel délai opérationnel est attendu pour l'avis initial d'incident, au-delà du terme « immédiatement » du contrat?
33. Des évaluations de facteurs relatifs à la vie privée (EFVP) ou analyses de menace doivent-elles être remises avec la soumission?
34. Quels sous-traitants/cloud providers sont autorisés ou interdits?

## P1 — SLA et exploitation
35. Quelles sont les heures exactes du soutien technique? 24/7 pour les urgences P1/P2?
36. Les délais de 10.19.03 se calculent-ils en heures écoulées ou en heures de soutien pour P3/P4?
38. Quels canaux de soutien sont exigés (téléphone, portail, courriel, API)?
39. Quels rapports SLA et indicateurs doivent être remis et à quelle fréquence?
40. Quelles fenêtres de maintenance et modalités de préavis sont acceptées?
41. Quels tests de continuité, restauration et reprise après sinistre doivent être réalisés?

## P2 — Migration, adoption et formation
42. Y a-t-il une migration de données? Depuis quels systèmes et quelles périodes historiques?
43. Qui réalise le nettoyage, la cartographie, la validation et la réconciliation des données?
44. Quelle stratégie de déploiement est attendue (pilote, vagues, bascule)?
45. Quels profils et volumes de formation sont à prévoir? Formation en présentiel, à distance, en français?
46. Quelle documentation et quels supports doivent être remis?

## P2 — Gouvernance, licence et commercial
47. Quels droits de licence sont attendus : utilisateurs nommés, simultanés, sites, établissements, modules?
48. Les environnements de développement, test, préproduction et formation sont-ils compris dans le prix?
49. Quelles quantités estimatives par lot servent au calcul du prix?
50. Les services d'implantation, paramétrage, migration, intégration, support et mise à jour doivent-ils être chiffrés séparément?
51. Quelle granularité de prix est attendue pour les options de renouvellement?
52. Quel format d'export et quel délai de restitution sont attendus à la sortie?
53. Les données doivent-elles être conservées par l'organisme dans une zone de dépôt avant destruction chez le fournisseur?
54. Quels critères mesurent le rendement du fournisseur et à quelle fréquence?
55. Quels établissements membres supplémentaires pourraient adhérer au contrat?

## P2 — IA
56. Confirmez-vous que toute fonction IA, y compris transcription, résumé, aide à la décision ou chatbot, nécessite une autorisation préalable?
57. L'utilisation d'IA est-elle souhaitée ou doit-elle être exclue du périmètre?
58. Quel processus, comité et délai d'approbation s'appliquent à une demande d'usage IA?

## P1 — Paramétrage et modules (mandat « tout dynamique »)
59. Les deux établissements acceptent-ils une **instance partagée** avec cloisonnement logique et clé de chiffrement distincte, ou exigent-ils une instance dédiée?
60. Qui, chez l'établissement, administrera les listes de valeurs, rôles, formulaires et workflows? Une formation d'administrateur fonctionnel est-elle à prévoir au Bordereau?
61. Existe-t-il des listes de valeurs provinciales imposées (codes I-CLSC, programmes-services, motifs) dont la mise à jour devrait être centralisée?
