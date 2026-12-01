# Cas d'essai — US-564 : programmes-services du cadre normatif et prestataires de l'aide (domaine)

- **Exigence** : Devis 1.2, 8.3 et 12.1, précisés par l'addenda 1 — Q12 : « clientèles et programmes-services du
  cadre normatif I-CLSC du SAD : SAPA, DP, DI-TSA, santé physique, soins palliatifs, santé mentale, services
  généraux », plus les services d'aide dispensés à l'interne (ASSS) ou par des prestataires externes (AAD,
  anciennement CES; EÉSAD; RPA; autres fournisseurs autorisés); Q37 : les services des partenaires incluent le CES
  et les EÉSAD.
- **Objet essayé** : `Referentiel` — `semer`, `manqueDeSemence`, `completerLaSemence` (ADR-0169).
- **Fonctionnalité** : `src/bdd/resources/bdd/domaine/referentiel/programmes-services-du-cadre-normatif.feature`.

| Cas | Situation de départ | Geste | Résultat attendu | Règle vérifiée |
|---|---|---|---|---|
| CE-01 | Établissement nouveau | Semer les programmes | Les sept programmes-services, DP et DI-TSA séparés, dans l'ordre du cadre normatif | Valeurs de départ du cadre normatif |
| CE-02 | Établissement semé avant : SAPA, DP-DI-TSA, santé physique | Compléter la semence | DP-DI-TSA gardée et active; DP, DI-TSA, soins palliatifs, santé mentale, services généraux ajoutés à la suite | Rien n'est retiré à l'établissement; le manquant le rejoint sans migration |
| CE-03 | Établissement complété | Compléter de nouveau | Aucune valeur ajoutée | Une seule fois |
| CE-04 | Établissement nouveau dont la santé mentale est désactivée | Compléter la semence | La santé mentale reste désactivée, rien n'est ajouté | Une valeur désactivée n'est pas recréée |
| CE-05 | Établissement nouveau | Semer les types de prestataires | EÉSAD, RPA, RI, RTF, ASSS, AAD, autre fournisseur autorisé | Aide interne et allocation directe nommées |
