# Cas d'essai — US-408 (lot A4) : signature, cosignature et approbation des documents cliniques (domaine)

- **Exigence** : Devis 4.8 — « La SOLUTION permet la signature électronique, l'approbation et la
  cosignature selon le rôle, le type de document et les règles configurées. »
- **Objet essayé** : `DossierDeSignature.signer`, `cosigner`, `approuver`, `refuser`, `etat`,
  `etapeOuverteA`; `ReglesDeSignature.enVigueurLe`, `publier`; `EmpreinteDuContenu.de` (ADR-0041).
- **Fonctionnalité** : `src/bdd/resources/bdd/domaine/signature/signature-des-documents.feature`.

| Cas | Situation de départ | Geste | Résultat attendu | Règle vérifiée |
|---|---|---|---|---|
| CE-01 | Version de plan rédigée par « inf.tremblay », aucune règle | L'autrice signe | Document « SIGNE », empreinte SHA-256 du contenu conservée, signataire, rôles, profession et instant consignés | La signature fige le contenu par son empreinte |
| CE-02 | Même document | « sup.roy » signe | Refus (accès) | Seul l'auteur signe son document |
| CE-03 | Règle : cosignature par « SUPERVISION » | L'autrice signe | « EN_ATTENTE_DE_COSIGNATURE », étape ouverte à « sup.roy » seulement | La règle du jour est figée à la signature |
| CE-04 | Signé, cosignature « SUPERVISION » attendue | « sup.roy » (rôle SUPERVISION) cosigne | « SIGNE »; cosignataire consigné au titre de SUPERVISION | Cosignature par une autre personne du rôle exigé |
| CE-05 | Signé, cosignature « SUPERVISION » attendue | « chef.cote » (PILOTAGE) cosigne | Refus (accès) | Le rôle exigé décide, non la permission seule |
| CE-06 | Signé, cosignature attendue | L'autrice cosigne | Refus (accès) | L'auteur ne cosigne ni n'approuve son propre document |
| CE-07 | Règle : cosignature SUPERVISION puis approbation PILOTAGE; signé | « chef.cote » approuve | Refus (règle) | L'approbation attend la cosignature |
| CE-08 | Même règle; signé et cosigné | « chef.cote » approuve | « SIGNE » | Circuit complet dans l'ordre |
| CE-09 | Signé, cosignature attendue | « sup.roy » refuse sans motif | Refus (règle) | Un refus se motive |
| CE-10 | Signé, cosignature attendue | « sup.roy » refuse au motif « Objectif imprécis » | « REFUSE »; plus aucune décision admise (conflit) | Un refus clôt le circuit : correction par ajout |
| CE-11 | Signé et cosigné | Une autre personne du rôle cosigne | Conflit | Une étape décidée ne se redécide pas |
| CE-12 | Signé, cosignature attendue | « sup.roy » cosigne un contenu dont l'empreinte a changé | Conflit | Une décision porte sur le contenu signé, non sur un autre |
| CE-13 | Règle v1 au 19 nov., v2 au 25 nov. | Lire la règle du 20 puis du 25 nov. | v1, puis v2 | Configuration versionnée et datée |
| CE-14 | Aujourd'hui 19 nov. | Publier une version en vigueur le 18 nov. | Refus (règle) | Une règle ne s'applique pas rétroactivement |
| CE-15 | — | Exiger une cosignature sans exiger la signature | Refus (règle) | Cosignature et approbation suivent la signature de l'auteur |
