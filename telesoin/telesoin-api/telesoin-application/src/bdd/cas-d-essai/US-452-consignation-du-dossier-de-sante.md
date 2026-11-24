# Cas d'essai — US-452 : volets du dossier de santé sous les règles de consignation (application)

- **Exigence** : Devis 4.1 (documenter selon son rôle et son champ d'exercice — chaque catégorie d'information
  clinique, y compris les problèmes de santé, les allergies, la médication et les consultations).
- **Objet essayé** : `TenirLaListeDesProblemes`, `TenirLesAllergies`, `TenirLeProfilMedicamenteux`,
  `TenirLesConsultations`, `ConsulterLesVoletsPermis`, `AdministrerLaConsignation` avec le catalogue
  `VoletDuDossierConsignable`, sur doubles en mémoire (banc `ConsignationDEssai`).
- **Fonctionnalité** : `src/bdd/resources/bdd/application/exercice/consignation-du-dossier-de-sante.feature`.

Usagère « Rita » suivie; champs d'exercice « INFIRMIERE » et « TRAVAILLEUR_SOCIAL » reconnus à l'infirmière et à
la travailleuse sociale; horloge fixée au 2026-11-19 12:00 UTC. Aucune règle n'est semée : le partage des volets
entre champs d'exercice est une décision de l'établissement.

| Cas | Situation de départ | Geste | Résultat attendu | Règle vérifiée |
|---|---|---|---|---|
| CS-01 | Aucune règle | La travailleuse sociale consigne un problème, une allergie, un médicament et une consultation | Tout est consigné; ses volets permis : les quatre | Défaut inchangé : la permission seule décide |
| CS-02 | Problèmes réservés au champ « INFIRMIERE »; un problème actif | La travailleuse sociale consigne, résout, puis retire un problème | Trois refus « tenir la liste des problèmes de santé » | 4.1 à la création, à la rectification (résolution) et au retrait |
| CS-03 | Même règle | L'infirmière résout le problème | Le problème est résolu | Le champ autorisé écrit |
| CS-04 | Volet allergique réservé à « INFIRMIERE » | La travailleuse sociale déclare « aucune allergie connue » | Refus « tenir le volet allergique » | 4.1 pour les allergies |
| CS-05 | Médication réservée à « INFIRMIERE »; une ligne active | La travailleuse sociale arrête la ligne | Refus « tenir le profil médicamenteux »; la ligne reste active | 4.1 au retrait d'un traitement |
| CS-06 | Consultations réservées à « INFIRMIERE »; une consultation en cours | La travailleuse sociale la conclut | Refus « consigner les consultations » | 4.1 à la conclusion |
| CS-07 | Problèmes réservés à « INFIRMIERE », consultations à « TRAVAILLEUR_SOCIAL » | Chacune demande ses volets permis | Travailleuse sociale : allergies, médication, consultations; infirmière : problèmes, allergies, médication | L'écran ne propose que ce qui est permis |
| CS-08 | — | L'administration règle le volet allergique avec la référence « PENICILLINE » | Refus en clair : « le volet entier » | Référence vérifiée contre le catalogue du volet |
