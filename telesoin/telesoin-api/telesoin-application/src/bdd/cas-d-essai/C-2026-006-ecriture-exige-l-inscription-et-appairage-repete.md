# Cas d'essai — C-2026-006 : toute écriture au dossier exige l'inscription de l'usager; appairage répété

- **Exigences** : Devis 16.2 (correctifs des tests d'intrusion), 18.8 et 18.9 (cloisonnement), FONC-T01 — ADR-0155
  (après ADR-0007, ADR-0145); section 9 de l'avis (objets connectés), constats 1 et 3 du banc `vina-banc-objets`.
- **Objets essayés** : `PorteeDuDossier.exigerLEcriture` et `.exigerLAcces` (actes de soin), `UsagerInscrit.exiger`,
  les cas d'utilisation qui écrivent au dossier (`TenirLaListeDesProblemes`, `TenirLesAllergies`,
  `TenirLeProfilMedicamenteux`, `TenirLesConsultations`, `DocumenterUneIntervention`, `RedigerUneNote.ouvrir`,
  `GererLeContenuEducatif.remettre`); `ConnecterUnAppareil.appairer`; `DecodeurDeTrames` (zone IAS déclarée).
- **Doubles** : inscriptions par lambda ou lues au registre en mémoire (`DepotsEnMemoire.Usagers`, même lecture
  cloisonnée que l'adaptateur JPA); dépôts des objets connectés et des épisodes en mémoire.
- **Preuves** (essais unitaires, sans scénario Cucumber dans ce lot) : `UsagerInscritTest`, `InscriptionAuRegistreTest`
  (domaine); `PorteeDuDossierTest` › Écriture, `DossierDeSanteTest`, `RedigerUneNoteTest`, `GererLeContenuEducatifTest`,
  `AppairageEtReceptionTest` › Appairage (application); `DecodageDesTramesTest` › `typeDeZoneDeclareLEmporte`. Bout en
  bout : `BalayageDesPointsDEntreeSurPostgresTest` (matrice, `ECARTS_CONNUS` vide) — **à rejouer avec conteneurs**.

| Cas | Situation de départ | Geste | Résultat attendu | Règle vérifiée |
|---|---|---|---|---|
| CE-01 | L'usager est inscrit dans la Capitale-Nationale | Une intervenante de l'Abitibi consigne un problème de santé à son dossier | « Usager introuvable » (404); aucune ligne écrite | C-2026-006 : l'écriture exige l'inscription |
| CE-02 | CE-01 | Elle ouvre un brouillon de note, ou consigne une note d'un trait | Même refus; aucun brouillon, aucune note | Idem, pour les deux points d'entrée relevés par la matrice |
| CE-03 | CE-01 | Elle consigne une allergie, « aucune allergie connue », une médication, une consultation, remet une fiche | Même refus, rien d'écrit | Toute écriture rattachée à un usager reçu de la requête |
| CE-04 | Un identifiant d'usager inconnu partout | Une intervenante de la Capitale y consigne un problème | Le même refus que CE-01 | Le refus ne révèle pas l'existence ailleurs |
| CE-05 | CE-01 | Elle écrit un message, participe à un appel, saisit une mesure, demande une synthèse | Même refus | Les actes de soin sont des écritures |
| CE-06 | CE-01 | Elle consulte le dossier ou une synthèse | Aucune vérification d'inscription (la sécurité des lignes ne rend rien) | Les lectures déclarées ne paient aucune lecture de plus |
| CE-07 | Rôle d'équipe, usager d'une autre équipe | Écriture au dossier | Refus « hors de vos équipes » (la portée se juge d'abord) | FONC-T01 inchangé |
| CE-08 | L'oxymètre OX-1 est apparié à l'usager | Le même appairage est redemandé | Succès, aucun second appairage | Constat 3 : même usager = idempotent |
| CE-09 | CE-08 | OX-1 est demandé pour un autre usager | Refus « déjà apparié à un autre usager », inchangé | La réattribution exige la clôture |
| CE-10 | CE-08 | OX-1 est redemandé pour le même usager sous un autre modèle | Refus « déjà apparié à cet usager sous le modèle … » | Ni idempotent ni « autre usager » |
| CE-11 | Capteur de chute IAS | La trame déclare `typeDeZone` = MOUVEMENT | Lue comme activité, que ce modèle ne recueille pas : refus nommant ACTIVITE | Constat 1 : la zone déclarée l'emporte sur la déduction |
| CE-12 | Capteur de chute IAS | La trame porte `typeZone` = MOUVEMENT (nom approchant) | Lue comme chute (déduction du modèle) | Un champ inconnu n'est pas une déclaration |
