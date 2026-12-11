# ADR-0216 — Conciliation par prestataire : seul le réalisé du prestataire, sous son mandat, compte

- **Statut** : Accepté
- **Date** : 2026-12-11
- **Exigence** : Devis **9.1** (les services facturés concordent avec les services autorisés et réalisés)
- **S'appuie sur** : ADR-0067 (rapprochement des factures de prestataires), ADR-0047 (mandats, confirmation par le
  partenaire), ADR-0119 et ADR-0135 (services déclarés reconnus, puis rattachés)
- **Story** : US-616 (revue finale du 2026-12-10, écart 9.1)
- **Migration** : aucune

## Contexte et problème

Le rapprochement d'une ligne de facture (ADR-0067) cherchait un service réalisé du même usager, du même service et du
même jour, **quel qu'en soit l'auteur** (`FaitsDeFacturationJdbc`). Une visite de l'infirmière du CLSC faisait donc
concorder la ligne que l'EÉSAD facturait pour ce jour-là : le facturé « concordait » avec un réalisé qui n'était pas le
sien. La revue finale l'a relevé (critère 9.1).

## Options considérées

1. **Rattacher le réalisé à la demande mandatée** : compter les services des occurrences issues de la demande confiée.
2. **Rattacher le réalisé à qui l'a rendu** : un compte du prestataire, et un mandat qui couvre l'usager, le service et
   le jour.
3. **Ajouter une colonne « prestataire » au service rendu**, remplie à la confirmation.

## Décision

Option 2. Le fait lu porte désormais **qui a rendu** le service (`FaitsDuPrestataire.RenduPar` : `LE_PRESTATAIRE` ou
`UN_AUTRE`), et la règle vit dans le domaine (`RapprochementDeFacture`, fonction pure) :

- une ligne ne concorde qu'avec le réalisé **rendu par le prestataire qui facture** et **couvert par un de ses mandats**
  (usager, service, jour dans la période du mandat);
- si un service a été réalisé ce jour-là mais aucun par le prestataire sous son mandat, l'écart est
  **`REALISE_HORS_MANDAT`** — « réalisé hors mandat du prestataire » —, distinct de `NON_REALISE` (rien de réalisé);
- la quantité réalisée (heures ou visites) ne compte que ce réalisé-là.

L'adaptateur se borne à dire qui a rendu le service. Est « rendu par le prestataire » un service rendu dont :

- la **déclaration du prestataire** y a été rattachée (ADR-0135);
- ou la **première version** a pour auteur un compte rattaché au prestataire à la signature, par un mécanisme où
  l'auteur est la personne qui rend le service (`PAR_L_INTERVENANT`, `PAR_LE_PARTENAIRE`, `SIGNATURE_DE_L_USAGER`,
  `GEOLOCALISATION`);
- ou l'occurrence avait pour **participant assigné** un tel compte.

La première version dit qui a rendu le service : une correction approuvée en change le contenu (durée, statut), pas
l'auteur de la prestation. Les services déclarés reconnus que la facturation ajoute (ADR-0119) sont, par nature, ceux
du prestataire.

L'écran « Factures des prestataires » traduit désormais chaque écart par une clé
(`ecran.factures-des-prestataires.ecart-*`, fr/en); un écart inconnu de l'interface garde le libellé du serveur. Le
contrat OpenAPI ne change pas : les écarts y sont des chaînes.

## Conséquences

- **Positives** : la visite du CLSC ne fait plus concorder la facture du partenaire; le réalisé d'un prestataire ne
  sert pas à un autre; la règle est pure et essayée (domaine à 100 %), l'adaptateur ne fournit que des faits.
- **Négatives** : un service saisi par l'administration (`SAISIE_ADMINISTRATIVE`) sans participant du prestataire
  n'est pas attribué au prestataire — il faut l'assigner à l'occurrence ou le faire confirmer au portail; une ligne non
  autorisée dont le prestataire a bien rendu le service porte deux écarts (`NON_AUTORISE`, `REALISE_HORS_MANDAT`).
- **Options écartées** : (1) la demande mandatée ne dit pas qui est venu — le CLSC peut intervenir sur la même demande;
  (3) une colonne de plus, à remplir par chaque mécanisme et à reprendre sur l'historique, alors que les faits
  existants suffisent.
- **Reste externe** ⛔ : le format réel des factures et les grilles tarifaires de l'organisme (critère 9.1, inchangé).
