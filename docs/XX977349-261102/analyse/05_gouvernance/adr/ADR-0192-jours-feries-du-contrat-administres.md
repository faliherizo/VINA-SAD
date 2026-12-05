# ADR-0192 — Jours fériés du contrat tenus par l'exploitation, en base, relus par les calendriers

- **Statut** : Accepté (2026-12-05); **réalisé** (Liquibase 244, US-588).
- **Date** : 2026-12-05
- **Exigences** : Devis **14.1** (prise en charge en 2 heures ouvrables, 8 h-17 h les jours ouvrables), **14.8**
  (préavis de 20 et 30 jours ouvrables des travaux planifiés)
- **S'appuie sur** : ADR-0105 (heures de soutien et jours fériés du soutien), ADR-0187 (préavis des travaux
  planifiés), ADR-0049 (plusieurs instances de l'API)
- **Remplace** : les réglages `telesoin.soutien.jours-feries` (`TELESOIN_SOUTIEN_JOURS_FERIES`) et
  `telesoin.travaux.jours-feries`
- **Migration** : 244 `jour_ferie`

## Contexte et problème

Deux délais du Devis se comptent en jours ouvrables :

- la prise en charge d'une demande de soutien (14.1, ADR-0105) ;
- le préavis des travaux planifiés (14.8, ADR-0187).

Les jours fériés que ces délais sautent venaient chacun d'une **propriété de déploiement** : une liste de dates dans
la configuration. Deux conséquences :

- la prolonger d'une année demandait un redéploiement ;
- les deux listes pouvaient diverger.

La liste exacte des jours fériés est celle du **contrat**. L'organisme peut ajouter un congé décrété, et le
fournisseur ne la connaît pas d'avance. La matrice relevait ce manque à la configuration (`reste-a-faire` § 2.2).

Les deux délais ne s'apprécient qu'à partir d'aujourd'hui. Changer un jour passé réécrirait des échéances déjà
jugées, comme un délai de prise en charge déjà dit « respecté ».

## Facteurs de décision

- Une seule liste pour le soutien et les travaux, tenue **sans redéploiement** par l'exploitation de la plateforme.
- Plusieurs instances de l'API lisent la même liste et voient un changement en un temps borné.
- Le passé n'est pas réécrit : les échéances déjà jugées restent celles qu'on a dites.
- Les calendriers du domaine restent purs : aucune entrée-sortie dans `CalendrierOuvrable` ni dans
  `CalendrierDeSoutien`.
- La liste de départ suffit à une mise en service sans saisie.

## Options considérées

1. **Table de la plateforme, écran d'exploitation, lecture en cache borné** : une ligne par jour, avec ses libellés
   français et anglais, l'auteur et la date d'inscription. Les calendriers reçoivent un port `JoursFeries` qui relit
   la liste.
2. **Garder la propriété, en une seule** pour les deux délais : la divergence disparaît, mais il faut toujours un
   redéploiement pour chaque année et chaque congé décrété.
3. **Paramètre d'établissement** (écran « Paramètres ») : les délais sont ceux du **fournisseur**, communs à toute la
   plateforme. Une liste par établissement permettrait des engagements différents d'un établissement à l'autre, ce
   que le contrat ne prévoit pas.
4. **Calcul des fériés du Québec par règle** (Pâques, lundi précédant le 25 mai…) : rien à saisir pour les fériés
   fixes, mais un congé décrété reste hors de portée et la liste n'est plus celle du contrat.

## Décision

Option 1.

**Domaine**

- Port `JoursFeries` (dans `partage`) : ensemble de dates et `contient(jour)`. `CalendrierOuvrable` et
  `CalendrierDeSoutien` le reçoivent et l'interrogent à chaque jugement.
- `JourFerie` porte son jour, ses libellés et son inscription (auteur et moment). Les refus sont typés : sans date,
  libellé vide ou de plus de 120 caractères.
- Règle du passé : on n'inscrit et on ne retire **qu'un jour à venir**, strictement après aujourd'hui dans le fuseau de
  la plateforme (`JourFeriePasse`, 422).

**Application et accès**

- `GererLesJoursFeries` sert la liste, inscrit (un doublon est refusé : `JourFerieDejaInscrit`) et retire (un jour
  absent donne 404).
- Ces actes sont réservés à `ROLE_TS_SUPER_ADMIN` et journalisés : `INSCRIRE_UN_JOUR_FERIE`,
  `RETIRER_UN_JOUR_FERIE`.
- La vue dit **jusqu'à quand la liste porte**. L'écran presse de la prolonger quand elle porte moins de 180 jours.

**Infrastructure**

- `JoursFeriesJdbc` implémente à la fois le dépôt et le port de lecture.
- Il garde la liste en mémoire pendant une **validité** de 1 minute par défaut (`telesoin.jours-feries.validite`),
  puis la relit.
- Une inscription ou un retrait vide aussitôt ce cache sur l'instance qui l'a reçu. Les autres instances relisent à
  l'échéance.
- `GET`, `POST` et `DELETE /api/exploitation/jours-feries` ; écran « Jours fériés du contrat »
  (`/exploitation/jours-feries`).

**Départ**

La migration 244 inscrit les **16 jours fériés du Québec de 2026 et 2027**, en français et en anglais, signés
`liquibase`. Les deux propriétés de déploiement sont retirées.

## Conséquences

**Positives**

- Une seule liste pour 14.1 et 14.8, prolongée ou corrigée en quelques secondes, sans redéploiement.
- L'auteur de chaque jour est conservé, et chaque inscription ou retrait est journalisé.
- La règle du passé protège les échéances déjà jugées.
- Le mémoire, PostgreSQL et l'adaptateur passent un même contrat de port (`ContratDuDepotDesJoursFeries`).

**Négatives**

- Une instance autre que celle qui a reçu le changement le voit au plus une validité plus tard (1 minute).
  C'est négligeable devant des délais comptés en heures et en jours ouvrables.
- Le retrait est une **suppression physique**. Il est admis par `AucuneSuppressionPhysiqueArchitectureTest`, car le
  journal garde l'acte et le passé est intouchable.
- La liste doit être prolongée chaque année. L'écran l'annonce six mois d'avance, mais la saisie reste à faire.
- Les variables `TELESOIN_SOUTIEN_JOURS_FERIES` et `telesoin.travaux.jours-feries` sont désormais ignorées. Un
  déploiement qui les renseignait doit reporter ses jours ajoutés dans l'écran.

## Ce qui reste hors de cette décision

La **liste officielle du contrat** reste à obtenir de l'organisme (Q-14.1). La liste de départ ne contient que les
jours fériés du Québec.
