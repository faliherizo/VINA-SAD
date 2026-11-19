# ADR-0037 — Accès de soutien encadré : demandé par la plateforme, autorisé par l'établissement, borné dans le temps et à une portée, vérifié à chaque requête, signalé et journalisé

- **Statut** : Proposé
- **Date** : 2026-11-19
- **Exigences** : Devis **16.7**, lot TI 12 — « Toute prise en charge à distance d'une session ou tout
  accès de soutien aux données est autorisé, signalé à l'utilisateur lorsque pertinent, limité dans le
  temps et journalisé. »
- **Dépend de** : ADR-0013 (journal chaîné), ADR-0025 (identité, réauthentification des actions
  sensibles), ADR-0031 (journalisation complète), ADR-0035 (scénarios BDD); DYN-SA-09
  (`@EtablissementVise`, acte de l'exploitation versé au journal de l'établissement visé).

## Contexte et problème

Le rôle d'exploitation de la plateforme (`ROLE_TS_SUPER_ADMIN`) ne lit aucune donnée de santé et ne
traverse les établissements que pour quelques gestes d'administration (registre, modules, destruction),
chacun versé au journal de l'établissement visé (`EtablissementVise`). Rien ne lui permettait, pour
traiter un billet de soutien, de **voir ce que voit l'établissement** — ses paramètres en vigueur, son
journal d'utilisation — et rien n'encadrait un tel accès : aucune autorisation de l'établissement,
aucune borne dans le temps, aucun signalement. Le Devis exige en plus une preuve : « Processus · Exemple
de logs ». Aucune prise en main à distance d'une session n'existe dans la plateforme.

## Facteurs de décision

- **Refus par défaut** : demander n'ouvre rien; seule l'approbation de l'établissement visé ouvre.
- **Autorisation vérifiée à chaque requête**, non à l'ouverture : un accès échu ou révoqué entre deux
  lectures doit refuser la seconde, sans tâche planifiée qui « ferme » quoi que ce soit.
- **Moindre privilège** : portée en liste fermée et courte, accès personnel au demandeur, aucune
  donnée de santé, et le journal lu sans l'usager concerné (16.15, minimisation).
- **Aucune durée légale inventée** : la durée maximale est un paramètre de l'établissement.
- Le domaine décide (objet riche, horloge injectée, échéance lue au fuseau de l'établissement).
- **Aucun changement au journal chaîné** (ADR-0013) : sa forme et son empreinte restent celles qui
  sont vérifiées depuis le lot 10.

## Options envisagées

### A. Où rattacher l'acte du soutien à son accès

1. **Registre propre des actes faits sous un accès (`acte_sous_acces_de_soutien`), en plus de l'entrée
   du journal versée à l'établissement avec un acte dédié** (retenue).
2. Ajouter une colonne « accès de soutien » à `journal_utilisation`, comprise dans l'empreinte.
3. Ne rien rattacher : l'entrée du journal, avec sa provenance, suffit.

### B. Ce que le soutien peut lire

1. **Deux portées codées : paramètres en vigueur, journal d'utilisation sans usager** (retenue).
2. Ajouter « lecture d'un dossier précis ».
3. Usurpation d'identité (« se connecter comme ») d'un compte de l'établissement.

### C. Expiration

1. **Situation calculée à l'instant de la question** (retenue).
2. Tâche planifiée qui marque les accès expirés.

## Décision

### Modèle (domaine `soutien`)

- `AccesDeSoutien` — immuable; chaque décision en produit un nouveau. Construit par
  `demander(identifiant, établissement, demandeur, DemandeDeSoutien, plafondEnHeures, maintenant)` :
  une `DemandeDeSoutien` porte un **motif** (≤ 1000), la **référence du billet** (≤ 64), au moins une
  **portée** et une durée en **heures** (≥ 1, ≤ plafond de l'établissement visé).
- Décisions (`DecisionSurLAcces`, `NatureDeLaDecision`) en ajout seul et dans un ordre imposé :
  **approbation** ou **refus** d'abord (jamais par le demandeur : `AccesRefuse`), **révocation** ensuite,
  d'un accès en cours seulement. L'approbation accorde de 1 h à la durée demandée; l'accès court de
  l'approbation. Refus et révocation se motivent.
- `situationLe(instant)` : `EN_ATTENTE`, `EN_COURS`, `REFUSE`, `REVOQUE`, `EXPIRE` — calculée, jamais
  saisie. `fin()` est la révocation si elle a eu lieu, sinon l'échéance accordée;
  `echeanceAuCalendrier(fuseau)` la donne à l'heure de l'établissement.
- `utiliser(identifiantDeLActe, utilisateur, portée, maintenant)` : vérifie que l'accès est en cours,
  que l'utilisateur est le demandeur et que la portée est accordée; rend l'`ActeDuSoutien` à consigner.
- Portées (`PorteeDuSoutien`) : `CONFIGURATION` (paramètres en vigueur des modules actifs) et `JOURNAL`
  (journal d'utilisation de l'établissement, sans l'usager concerné).

### Cas d'utilisation (application `soutien`, module socle « plateforme »)

- `DemanderUnAccesDeSoutien` — exploitation (`ROLE_TS_SUPER_ADMIN`) : `demander` (journalisé
  `DEMANDER_UN_ACCES_DE_SOUTIEN`, **versé au journal de l'établissement visé** par `@EtablissementVise`),
  `lister` (`CONSULTER_LES_ACCES_DE_SOUTIEN`).
- `DeciderDesAccesDeSoutien` — établissement, par permission : `lister`, `actes`
  (`plateforme.soutien.consulter`, `CONSULTER_LES_ACCES_DE_SOUTIEN`), `approuver`, `refuser`,
  `revoquer` (`plateforme.soutien.decider`, actes `APPROUVER_`/`REFUSER_`/`REVOQUER_UN_ACCES_DE_SOUTIEN`);
  `enCours` (bandeau, non journalisé : lu à chaque page, il ne rend que le fait et l'échéance). Un accès
  d'un autre établissement est introuvable (404).
- `AgirSousAccesDeSoutien` — exploitation : `configuration`, `journal`. **À chaque requête** : rôle,
  établissement inscrit, accès de cet établissement, puis `AccesDeSoutien.utiliser`; la lecture faite,
  l'acte est consigné au registre et l'aspect verse l'entrée (`LIRE_LA_CONFIGURATION_SOUS_SOUTIEN`,
  `LIRE_LE_JOURNAL_SOUS_SOUTIEN`) au journal de l'établissement, avec sa provenance. Une lecture refusée
  reste au journal de son auteur seulement (DYN-SA-09). La période du journal suit les bornes de
  `PeriodeDuJournal` (défaut de l'établissement, au plus 400 jours).

### Signalement (« lorsque pertinent »)

L'administration de l'établissement — à qui l'écran `/soutien` est ouvert — voit, **en haut de chaque
page**, un bandeau « Accès de soutien en cours » nommant le demandeur et l'échéance à l'heure de
l'établissement, avec un lien vers l'écran. Les autres utilisateurs ne sont pas avertis : aucune portée
ne touche leurs données nominatives ni leur session (voir Conséquences).

### Persistance (Liquibase 083, PostgreSQL et H2)

Quatre tables en ajout seul, établissement sur chaque ligne, `COMMENT ON` partout : `acces_de_soutien`,
`acces_de_soutien_portee` (liste fermée par contrainte), `decision_sur_acces_de_soutien` (clé
`(acces, rang)` : rang 1 approbation ou refus, rang 2 révocation — une décision concurrente est
refusée), `acte_sous_acces_de_soutien`. Déclencheur `soutien_en_ajout_seul()` sur PostgreSQL : toute
modification, suppression ou troncature refusée, sauf la destruction de fin de contrat de
l'établissement. L'export complet de l'établissement les emporte.

### Adresses, permissions, écrans

| Adresse | Qui |
|---|---|
| `POST /api/exploitation/etablissements/{code}/soutien` | exploitation |
| `GET /api/exploitation/soutien` | exploitation |
| `GET /api/exploitation/etablissements/{code}/soutien/{acces}/configuration` | exploitation, accès en cours |
| `GET /api/exploitation/etablissements/{code}/soutien/{acces}/journal` | exploitation, accès en cours |
| `GET /api/administration/soutien/acces`, `…/en-cours`, `…/{acces}/actes` | `plateforme.soutien.consulter` |
| `POST /api/administration/soutien/acces/{acces}/approbation`, `…/refus`, `…/revocation` | `plateforme.soutien.decider` |

Les décisions passent par la réauthentification récente qu'exige toute modification sous
`/api/administration/**` et `/api/exploitation/**` (ADR-0025). Permissions déclarées au module
« plateforme » et ajoutées au modèle « Administration de l'établissement ». Paramètre
`soutienDureeMaximaleHeures` (module « plateforme », 1 à 72, défaut 8) : **valeur de produit à valider
avec l'organisme**, non une durée prescrite. Écrans `/soutien` (établissement) et `/exploitation/soutien`
(exploitation), avec leur mode d'emploi.

## Conséquences

- **Positives** : chaque accès de soutien est demandé avec motif et billet, autorisé par l'établissement,
  borné, révocable, vérifié à chaque requête, signalé et doublement tracé (registre de l'accès et journal
  chaîné de l'établissement). L'« exemple de logs » demandé par le Devis se tire de
  `GET /api/administration/soutien/acces/{acces}/actes` et du journal de l'établissement (acte, auteur,
  provenance).
- **Rattachement** : l'entrée du journal chaîné ne porte pas l'identifiant de l'accès; le lien se fait par
  le registre des actes (accès, auteur, instant), que la base protège comme le journal. Ajouter la
  colonne au journal (option A2) reste possible si l'organisme l'exige, au prix d'une évolution de la
  forme hachée (ADR-0013).
- **Limites** :
  - aucune **prise en main à distance d'une session** n'existe dans la plateforme; si elle était offerte,
    elle devrait passer par le même accès (portée nouvelle, signalement à l'utilisateur dont la session
    est prise) — à décider avec l'organisme;
  - aucune portée ne touche un **dossier d'usager** : un soutien qui l'exigerait passe par l'établissement
    lui-même (voir B2 écartée); à valider;
  - l'accès d'**infrastructure** (bastion, base de données, `09 §9.2`) relève du processus d'exploitation
    et de l'hébergeur, non de ce mécanisme applicatif : le processus d'accès de soutien reste un
    livrable documentaire (Devis § 3 « Processus d'accès de soutien et exemple de journaux »);
  - le bandeau se lit à l'ouverture de la page et à la connexion; un accès approuvé pendant qu'une page
    est ouverte paraît au chargement suivant.
- **À valider avec l'organisme** : défaut et borne haute du plafond (8 h, 72 h); destinataires du
  signalement au-delà de l'administration; liste des portées.

## Options écartées

- **A2 — colonne dans le journal chaîné** : changerait la forme hachée de toutes les entrées et la
  vérification d'intégrité livrée (ADR-0013, lot 9 qui l'ancre), pour une information que le registre
  des actes donne déjà sous la même protection.
- **A3 — rien de plus que le journal** : l'établissement ne pourrait pas dire quelles lectures relèvent
  de quel accès, ni le démontrer accès par accès.
- **B2 — lecture d'un dossier précis** : ferait du soutien de la plateforme un lecteur de renseignements
  de santé, à l'encontre de la règle constante du rôle d'exploitation (`Role.ROLE_TS_SUPER_ADMIN`) et du
  périmètre de 16.7 tel que nous le lisons; à rouvrir seulement sur demande écrite de l'organisme, avec
  consentement et signalement à l'usager.
- **B3 — « se connecter comme »** : l'auteur réel disparaîtrait des traces (16.15) et l'accès ne serait
  plus borné par portée.
- **C2 — tâche planifiée** : entre deux passages, un accès échu resterait utilisable; et une écriture de
  plus pour un fait que l'horloge suffit à établir.
