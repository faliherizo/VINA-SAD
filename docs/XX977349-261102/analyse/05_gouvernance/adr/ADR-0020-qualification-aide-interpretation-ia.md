# ADR-0020 — Qualification de l'aide à l'interprétation au regard de l'IA (Contrat 10.26)

- **Statut** : Proposé (qualification et garde réalisées le 2026-11-18; à faire valider par l'organisme)
- **Date** : 2026-11-18
- **Exigences** : FONC-S13 (gouvernance de l'IA), FONC-P14 (assistance IA désactivée par défaut)
- **Stories** : US-310
- **Complète** : [ADR-0016](ADR-0016-ia-desactivee-par-defaut.md) (section « Non réalisé »)

## Contexte et problème

ADR-0016 a soumis le module `ia-assistance` (assistant du domicile, guide) à l'autorisation écrite de
l'organisme. L'**aide à l'interprétation** (synthèses, pistes, recommandations — `domain/interpretation`,
`application/interpretation`) relève, elle, du module `dossier-sante` : elle était décrite au registre des
usages, mais « pas encore soumise » à l'autorisation (écart de la ligne FONC-S13 de la matrice). Est-elle un
« système d'intelligence artificielle » au sens du contrat?

**Ce que dit le contrat.** La section 10.26 ne **définit pas** « intelligence artificielle » ni « système
d'intelligence artificielle ». Elle encadre « l'utilisation de l'intelligence artificielle » (10.26.02 a :
« la nature et les finalités de l'utilisation envisagée de l'intelligence artificielle »), le droit de
« refuser, retirer son autorisation, restreindre ou émettre des conditions » (10.26.03), l'obligation de
« documenter et tenir à jour la description des systèmes d'intelligence artificielle utilisés, incluant leur
finalité et leurs sources de données » (10.26.04 c) et la validation de « toute sortie ou recommandation
générée par un outil d'intelligence artificielle […] par une personne compétente » (10.26.04 e). 10.26.05
rend le fournisseur responsable des « résultats produits par les systèmes d'intelligence artificielle ».
(10.26.01 contient le texte TGV : incohérence I-01, Q-P0-09.)

**Ce que fait le code.** Le port `InterpreteClinique` a deux adaptateurs, choisis par
`telesoin.interpretation.redacteur` (`ConfigurationAideALInterpretation`, décision AD-30) :

| Rédacteur | Classe | Nature | Défaut |
|---|---|---|---|
| `local` | `InterpreteCliniqueLocal` | Comptes, écarts aux seuils publiés du protocole, table déclarée `AssociationConnue` (« il ne raisonne pas : il applique cette table, et rien d'autre »). Aucune dépendance externe; deux exécutions sur les mêmes données donnent le même texte. | **Oui** |
| `anthropic` | `InterpreteCliniqueClaude` | Modèle de langage distant (`com.anthropic.client`, `client.messages().create(...)`, modèle `claude-opus-5` par défaut) qui rédige un contenu libre. | Non (exige une clef) |

## Facteurs de décision

- Le contrat ne définit pas l'IA : la qualification doit être explicable, vérifiable et stable.
- Aucun usage d'IA sans autorisation en vigueur (10.26.02-03), retrait et expiration effectifs.
- Ne pas retirer à un établissement qui n'a autorisé aucune IA une aide qui n'en est pas (le rédacteur
  par règles, par défaut, sert précisément ce cas).
- Les synthèses déjà produites restent au dossier et à la revue (10.26.03 n'est pas rétroactif;
  FONC-T06 : données conservées).
- L'établissement doit **savoir** ce qui est de l'IA et ce qui ne l'est pas (10.26.04 c).

## Options envisagées

1. **Qualifier par la nature du moteur en service** : un modèle appris (ou toute inférence non écrite
   par une personne) est un système d'IA et soumet la rédaction à l'autorisation, quel que soit son
   module; un jeu de règles déclarées et déterministes ne l'est pas, et le registre des usages le dit
   (retenue).
2. Déplacer l'aide à l'interprétation dans `ia-assistance` : soumise à l'autorisation même rédigée par
   des règles — un établissement sans IA perdrait une aide qui n'en est pas.
3. Ne rien soumettre (statu quo) : un déploiement configuré sur `anthropic` ferait rédiger un modèle,
   hors registre, pour des établissements qui n'ont rien autorisé.
4. Tout ce qui est « automatisé » est de l'IA : définition sans limite (un calcul de seuil le serait),
   inexploitable par l'organisme.

## Décision

Option 1, dans le code et non dans la configuration :

- Le port déclare `InterpreteClinique.estFondeSurUnModele()`, comme il déclare déjà sa sortie du parc :
  `InterpreteCliniqueClaude` → `true`, `InterpreteCliniqueLocal` → `false`. Un nouvel adaptateur doit se
  déclarer; il ne peut pas s'y soustraire par la configuration.
- **Production gardée.** `RedacteurSousAutorisation` (application) est le seul accès des cas
  d'utilisation au rédacteur. Si le rédacteur est un modèle, `InterpreterLeDossier` exige, **avant tout
  assemblage de données** et avant de resservir une lecture récente, une autorisation en vigueur au jour
  de l'établissement (`RegistreDesAutorisationsIa.exigerPourLUsageLe`, même registre et même règle
  de retrait/expiration que `ia-assistance`). Refus `AutorisationIaRequise` (422) avec la raison : aucune
  autorisation inscrite, « l'autorisation « X » a été retirée », « a expiré le … », « n'entre en vigueur
  que le … ».
- **Lecture non gardée.** Consulter, statuer (validation humaine, 10.26.04 e), retenir une suite ne
  sollicitent aucun rédacteur : les synthèses déjà produites restent lisibles et à relire.
- **Interface.** La décision d'aide (`GET …/consentement-aide`) porte `redacteurFondeSurUnModele` et
  `empechementDeLAutorisationIa`; `lectureActuellementPossible` en tient compte. Le panneau du dossier
  de santé et l'espace de l'usager (web et mobile) retirent la demande et disent la raison, sans laisser
  croire à un refus de la personne. La file de revue reste affichée.
- **Registre des usages.** `SystemeDIa` porte son `AssujettissementALAutorisationIa` : `PAR_SON_MODULE`
  (assistant, guide), `PAR_SON_MOTEUR` (aide à l'interprétation rédigée par un modèle),
  `AUCUN_REGLES_DETERMINISTES` (rédigée par règles : « pas un système d'IA au sens du contrat (10.26),
  non soumis à l'autorisation; décrit ici par transparence »). L'écran de gouvernance l'affiche à
  l'exploitation et à l'établissement.

**Sans règle de continuité** pour la rédaction par un modèle : la continuité d'ADR-0016 (registre vide →
usage maintenu et signalé) vaut pour un module d'IA **activé** avant le registre (migration 035). La
rédaction par un modèle n'a jamais été activée par établissement; la laisser servir sur un registre vide
reviendrait à présumer une autorisation. Rien ne change pour le déploiement par défaut (`local`).

## Conséquences

**Positives** : la qualification est démontrable (une méthode déclarée par chaque adaptateur, des essais
qui l'éprouvent); un établissement sans IA garde l'aide par règles; un déploiement sur un modèle ne
rédige que pour les établissements autorisés; l'organisme lit, au registre des usages, ce qui est de l'IA
et ce qui ne l'est pas.

**Négatives** : une autorisation en vigueur vaut pour tous les usages soumis (pas encore de vérification
que sa finalité couvre l'interprétation — limite déjà notée à ADR-0016); un déploiement qui passerait à
`anthropic` coupe la rédaction pour les établissements au registre vide, y compris ceux en continuité
pour `ia-assistance` — à annoncer avant toute bascule.

**À faire valider par l'organisme** : la qualification « règles déterministes = pas de l'IA » (le contrat
ne définissant pas l'IA, l'organisme peut retenir une définition plus large, auquel cas l'option 2
s'applique); l'absence de continuité pour la rédaction par un modèle.

## Conformité

- Domaine : `RegistreDesAutorisationsIaTest` (raisons du refus, absence de continuité),
  `AutorisationIaTest#assujettissement`.
- Application : `AideALInterpretationTest` › « Autorisation écrite de l'organisme quand un modèle rédige »
  (règles → produit; modèle autorisé → produit; absente, expirée, retirée, autre établissement → refusé
  avec la raison, rédacteur jamais appelé; lectures existantes lisibles et statuables).
- PostgreSQL : `InterpretationSousAutorisationSurPostgresTest` (registre réel tenu par HTTP; registre des
  usages qualifiant le rédacteur déployé).
- Adaptateurs : `InterpreteCliniqueLocalTest`, `InterpreteCliniqueClaudeTest` (déclaration).
- E2E : `gouvernance-ia.spec.ts` (panneau, file de revue, espace de l'usager, quatre largeurs).

## Liens

ADR-0016 · US-310 · Contrat 10.26.02-10.26.05 · AD-30 (`ConfigurationAideALInterpretation`).
