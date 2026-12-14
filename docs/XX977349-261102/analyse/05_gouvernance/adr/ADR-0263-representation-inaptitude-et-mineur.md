# ADR-0263 — Représentation, inaptitude et mineur : qui agit pour l'usager au portail

- **Statut** : Accepté (défauts paramétrables en attendant les réponses de l'organisme, Q-638b et Q-638c)
- **Date** : 2026-12-14
- **Exigences** : Devis **18.6** (chacun son identifiant : le représentant n'agit jamais sous le compte de l'usager),
  **16.18** (consentements, leur révocation et leur preuve); Code civil du Québec, art. 14 (mineur de 14 ans et plus),
  art. 256 et suivants (tutelle, mandat de protection homologué); Loi 25 / LPRPSP (minimisation : la pièce
  justificative est **décrite** — nature, référence —, jamais versée ici)
- **S'appuie sur** : ADR-0028 (consentements par finalité et consentement nominatif d'un tiers), ADR-0244 (compte de
  l'usager par invitation à usage unique, et ses avenants US-642, US-645, US-650), DYN-05 (paramètres d'établissement)
- **Migrations** : Liquibase **394** (PostgreSQL et socle générique), **395** (SQL Server), **405** (Oracle)
- **Story** : US-646

## Contexte et problème

L'étude `compte-de-l-usager.md` (§ 3.2) laisse trois cas ouverts. **L'usager inapte** n'a pas de compte : son
représentant (tuteur, mandataire homologué) reçoit le sien, mais rien ne disait sa **qualité**, ni la **pièce** qui
la fonde, ni quand la revoir. **Le mineur** sous le seuil d'âge ne s'invite pas lui-même; au seuil (14 ans par défaut),
qu'advient-il de l'accès du parent? **L'inaptitude** n'était consignée nulle part : rien n'empêchait d'inviter un
usager inapte au portail. Le consentement nominatif d'un tiers (ADR-0028) ne distinguait pas un proche aidant d'un
représentant légal.

Deux réponses de l'organisme sont attendues : **Q-638b** (le titulaire de l'autorité parentale garde-t-il l'accès au
portail d'un mineur de 14 ans et plus, sous la LRSSS?) et **Q-638c** (preuves exigées d'un représentant, fréquence de
revue). Le mandat interdit d'inventer ces réponses comme de laisser une fonction impossible.

## Options envisagées

1. **Un rôle « représentant » distinct de `ROLE_TS_PROCHE`**, avec ses propres règles d'accès : double la voie du
   proche (US-642), et chaque écran du portail aurait dû apprendre un rôle de plus. Rejetée.
2. **Représenter l'usager par son propre compte** (le tuteur se connecte comme l'usager) : contraire à 18.6 et à
   l'imputabilité. Rejetée.
3. **Basculement automatique au seuil d'âge** (le parent perd l'accès à l'anniversaire, le mineur reçoit une
   invitation) : tranche Q-638b à la place de l'organisme, et retire un accès sans que personne ne l'ait vu. Rejetée.
4. **Une représentation est un consentement de portée « représentation » tenu par un compte de proche, qualifié et
   daté; les règles vivent dans `AccesAuDossier`; les réponses attendues sont des paramètres DYN-05** (retenue).

## Décision

**Domaine.** La `PorteeConsentement` gagne un quatrième champ, `representation` (`deRepresentation()`), plus large
que celle d'un proche aidant. Une `Representation` (module usager) lie une fiche, une **qualité** (référentiel
administrable `qualite-du-representant` : tuteur, mandataire, titulaire de l'autorité parentale, proche aidant
désigné; attributs `exigeUnePieceJustificative` et `lieeALaMinorite`), une `PieceJustificative` décrite (nature,
référence), une **échéance de revue** postérieure à la désignation, et le lien vers le compte du représentant (ou son
invitation en attente) et son consentement. Elle se révise (qualité confirmée, pièce revue, nouvelle échéance) et se
termine (`MotifDeFinDeRepresentation` : `FIN_PAR_LE_PERSONNEL`, `ECHEANCE_DE_REVUE_DEPASSEE`, `SEUIL_D_AGE_ATTEINT`),
ce qui révoque le consentement avec effet immédiat. `InaptitudeDeLUsager` consigne un constat daté (jamais futur) et
sa précision; elle se lève, jamais ne s'efface.

**Règles dans `AccesAuDossier`** (domaine consentement), sur une `SituationDeLUsager` (inapte?, âge, `SeuilDAge`) :

- `exigerQueLUsagerAgisseLuiMeme` : refus typé `UsagerInapte` si une inaptitude est en vigueur, `UsagerSousLeSeuilDAge`
  sous le seuil; appliquée à l'invitation de l'usager au portail (`InviterAuPortail`) et à l'acceptation d'une demande
  d'accès (`AccorderLAccesDeLaDemande`, US-650);
- `exigerQueLaQualiteRepresente` : une qualité liée à la minorité ne représente plus un usager qui a atteint le seuil,
  sauf si l'établissement maintient l'accès du parent (`RepresentationParentaleApresLeSeuil`).

**Cas d'utilisation** (permissions de liaison d'US-642, chacun journalisé) : `DesignerUnRepresentant` (lier un compte
de proche déjà ouvert — le consentement de représentation remplace tout consentement plus étroit — ou inviter un
nouveau représentant, consentement créé à l'activation par `OuvrirLeCompteInvite`), `TenirLaRepresentation` (réviser,
mettre fin), `ConsignerLInaptitude` (consigner : suspend le compte de l'usager au motif `INAPTITUDE`, révoque **ses**
invitations et garde celles des proches, puisque c'est par l'une d'elles que le représentant reçoit son compte;
lever : lève cette suspension, et seulement elle), `ConsulterLaRepresentation`. Actes : `DESIGNER_UN_REPRESENTANT`,
`INVITER_UN_REPRESENTANT`, `REVISER_LA_REPRESENTATION`, `METTRE_FIN_A_LA_REPRESENTATION`, `CONSIGNER_L_INAPTITUDE`,
`LEVER_L_INAPTITUDE`, `CONSULTER_LA_REPRESENTATION`.

**Traitement quotidien** (`TraiterLesRepresentations`, `OrdonnanceurDesRepresentations`, ShedLock, toutes les heures
par défaut) : une revue qui entre dans le préavis fait aviser l'équipe une fois; une échéance dépassée termine la
représentation si l'établissement retire alors l'accès; l'usager qui atteint le seuil fait aviser l'équipe, une fois,
de chaque représentation liée à la minorité, qui ne prend fin que si l'accès du parent n'est pas maintenu. L'avis est
une **tâche** (`TachesDesAvisDeRepresentation`, origine `REPRESENTATION`) à l'équipe de l'épisode ouvert, sinon au
porteur de secours; le module usager ne connaît que le port `AvisALEquipe`.

**Paramètres DYN-05** (module « usager »), défauts documentés, modifiables par l'établissement :

| Paramètre | Défaut | Bornes | Réponse attendue |
|---|---|---|---|
| `seuilDAgeDuCompteDeLUsager` | 14 ans (CCQ art. 14) | 10 à 18 | — |
| `delaiDeRevueDeLaRepresentationEnMois` | 12 | 1 à 60 | ⛔ Q-638c |
| `preavisDeRevueDeLaRepresentationEnJours` | 30 | 1 à 180 | ⛔ Q-638c |
| `accesDuParentApresLeSeuil` | vrai (maintenu, avis à l'équipe qui décide) | — | ⛔ Q-638b |
| `retraitDeLaRepresentationALEcheance` | vrai | — | ⛔ Q-638c |

Les pièces exigées par qualité se règlent par l'attribut `exigeUnePieceJustificative` du référentiel (semé : vrai pour
tuteur, mandataire et autorité parentale) — ⛔ Q-638c.

**API** (`RepresentationDeLUsagerController`, sous `/api/registre-usagers/{identifiant}/representation`) : `GET`
(âge, seuil, inaptitudes, représentations), `POST /inaptitude`, `POST /inaptitude/levee`, `POST /representants`,
`POST /representants/invitations` (code remis comme pour le proche, US-644), `POST /representants/{r}/revue`,
`POST /representants/{r}/fin`. Refus typés traduits fr/en (422; introuvable 404).

**Interface** : carte « Représentation et inaptitude » de la fiche de l'usager (`ts-representation-de-l-usager`),
sous « Accès au portail » : âge et seuil, avertissement sous le seuil, inaptitude à consigner ou lever, représentants
paginés avec leur qualité, pièce, échéance et état (badge), formulaires de désignation, d'invitation, de revue.

## Conséquences

- Tables `representation_de_l_usager` et `inaptitude_de_l_usager`, cloisonnées par établissement (sécurité au niveau
  des lignes sur PostgreSQL), contraintes de cohérence (pièce, lien compte ou invitation, échéance, fin); colonne
  `consentement.representation` (faux par défaut) et `invitation_au_portail_usager.representation`; motif
  `INAPTITUDE` admis par `suspension_de_compte`. Mêmes objets sur SQL Server et Oracle.
- Le représentant garde son propre compte `ROLE_TS_PROCHE` (18.6); le portail le traite comme un proche, avec une
  portée plus large; la révocation de son consentement coupe l'accès sur-le-champ (16.18).
- Aucun basculement automatique au seuil : la décision reste humaine tant que Q-638b n'est pas répondue.
- Essais : domaine (100 %), application (`RepresentationDeLUsagerTest`, `TachesDesAvisDeRepresentationTest`), BDD
  CE-01 à CE-09, contrats `ContratDesRepresentations` en mémoire, sur PostgreSQL et SQL Server, parité des schémas
  (PostgreSQL, SQL Server, Oracle), Karma, e2e.
- **Reste** : la réémission et la réinitialisation du second facteur d'un compte de représentant (avenant US-645)
  suivent la voie du proche; l'avis au représentant lui-même (et non à l'équipe) attend la réponse Q-638c.
