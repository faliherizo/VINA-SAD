# Cas d'essai — US-559 : heures autorisées CES/AAD au dossier, sans import des heures effectuées (domaine)

- **Exigence** : Devis 7.4 (« la SOLUTION compare le service **autorisé**, planifié, rendu… ») et 8.3 (types de
  prestataires du continuum, dont l'allocation directe), précisés par l'addenda 1 — Q27 : « CES/AAD : les **heures
  autorisées** sont représentées dans la solution; les heures réellement effectuées restent au Centre de traitement du
  CES/AAD, **ni importées ni versées à I-CLSC**. » Q37 : les services des partenaires incluent le CES et les EÉSAD.
- **Objet essayé** : `AutorisationDHeures`, `HistoriqueDesAutorisationsDHeures`, `Periodicite` (ADR-0174).
- **Fonctionnalité** : `src/bdd/resources/bdd/domaine/usager/heures-autorisees-ces-aad-au-dossier.feature`.

| Cas | Situation de départ | Geste | Résultat attendu | Règle vérifiée |
|---|---|---|---|---|
| CE-01 | 12 h/semaine d'aide autorisées du 2026-01-05 au 2026-06-30 | Lire l'état le 2026-01-04, le 2026-01-05, le 2026-06-30, le 2026-07-01 | À venir, en vigueur, en vigueur, échue | Période de validité, bornes comprises |
| CE-02 | 12 h/semaine depuis le 2026-01-05; une décision nouvelle de 15 h/semaine la remplace depuis le 2026-03-01 | Lire le 2026-03-02 | Seules les 15 h valent; les 12 h restent à l'historique, remplacées | Remplacée plutôt que réécrite |
| CE-03 | 12 h/semaine depuis le 2026-01-05, déjà remplacée | Remplacer de nouveau les 12 h | **Refus** : « Cette autorisation est déjà remplacée : remplacez la plus récente. » | Une autorisation ne se remplace qu'une fois |
| CE-04 | — | Autoriser 169 h par semaine | **Refus** : « On n'autorise pas plus d'heures que la période n'en compte. » | Plafond de la période |
| CE-05 | — | Autoriser 0 h par mois | **Refus** : « Le nombre d'heures autorisées est positif, au centième d'heure au plus. » | Nombre positif |
| CE-06 | — | Autoriser du 2026-06-30 au 2026-01-05 | **Refus** : « La fin de l'autorisation ne précède pas son début. » | Période cohérente |
| CE-07 | — | Lire les champs d'une autorisation | Aucun ne porte d'heures effectuées | Q27 : les heures effectuées ne sont pas au dossier |
