# Roadmap — soumission et complétion de la solution

> Révision 2026-11-16. Itérations de 2 semaines. Dates indicatives : l'échéancier contractuel de
> déploiement est au **Devis** (Contrat 10.07). Deux principes d'ordonnancement :
> 1. le **socle dynamique** (tenants, modules, référentiels, rôles) passe avant toute fonction SAD,
>    sinon chaque fonction recrée des énumérations à migrer ensuite;
> 2. les obligations **contractuelles vérifiables dès le premier jour** (journal 12 mois, export libre,
>    incidents, soutien, IA désactivée) sont livrées avant le pilote.

## 1. Vue d'ensemble

```mermaid
gantt
  dateFormat YYYY-MM-DD
  axisFormat %b %Y
  section Appel d'offres
  R0 Soumission                      :r0, 2026-11-16, 2026-12-21
  Validité des soumissions           :milestone, 2027-02-04, 0d
  section Socle dynamique
  R1 Tenants, modules, référentiels, rôles  :r1, 2026-11-23, 2027-02-26
  R2 Paramétrage avancé + conformité 1      :r2, 2027-03-01, 2027-05-07
  section Soins à domicile
  R3 SAD cœur + conformité 2                :r3, 2027-05-10, 2027-07-16
  R4 Terrain hors ligne, plan, notes        :r4, 2027-07-19, 2027-10-08
  section Mise en service
  R5 Qualification TGV, I-CLSC, pilote      :r5, 2027-10-11, 2027-12-17
  R6 Déploiement lot 2 puis lot 1           :r6, 2028-01-10, 2028-03-31
  section Exploitation
  R7 Exploitation, SLA, réversibilité testée :r7, 2028-04-03, 2028-12-31
```

## 2. Releases

### R0 — Soumission (16 nov. → 21 déc. 2026, date de l'addenda no 4)

| Semaine | Travaux | Livrable | Responsable |
|---|---|---|---|
| 16-20 nov. | Analyse des PDF, errata, questions P0 | Ce dossier | Analyste / architecte |
| 23 nov.-2 déc. | Envoi des questions P0; Go/No-Go TGV, hébergement, AMP | Courriel; décision | Direction |
| 2-8 déc. | Dernières questions (**avant le 9 déc.**); suivi des addenda SEAO | — | Responsable soumission |
| Réception Devis + 3 j | Matrice exigences → preuves, grille de conformité | Grille OUI/NON avec preuves | Analyste |
| 7-11 déc. | Bordereau officiel, prix par lot | Bordereau signé | Finance |
| 7-14 déc. | Annexes 7.00 : hébergement (adresses), sécurité, certification (plan TGV), Charte, RQ | Annexes signées | Juridique / RSSI |
| 18-21 déc. | Assemblage en un PDF, dépôt SEAO, accusé | Soumission | Responsable soumission |

### R1 — Socle dynamique (7 itérations, 23 nov. 2026 → 26 févr. 2027)

Indépendant du Devis : commence pendant la soumission.

| Itération | Stories | Résultat démontrable |
|---|---|---|
| I1 | US-312 (porte qualité 96 %/classe, PIT), US-101 (agrégat Tenant unifié — ADR-0002) | Porte qualité verte; un seul agrégat tenant |
| I2 | US-101 (cycle de vie, contrat, RLS — ADR-0003), US-102 | Super-admin ouvre un tenant et son administrateur |
| I3 | US-103, US-104 | Catalogue auto-déclaré; interrupteurs de modules par tenant |
| I4 | US-201, US-202 | Admin du tenant gère ses listes |
| I5 | US-204, US-105 | Rôles dynamiques; menu calculé par le serveur |
| I6 | US-203 vague 1 (Profession, TypeIntervention, NiveauAlerte, Parametre/Unite, FamilleAppareil, listes du dossier de santé) | Plus aucun `<option value=` littéral dans l'UI |
| I7 | US-310 (IA → module désactivé par défaut + registre), US-203 vague 2 (états → workflows reportés en R2) | Tests « zéro statique » verts sur le périmètre migré |

**Jalon R1** : démonstration super-admin → tenant → modules → listes → rôles → menu, sur deux
tenants « Gaspésie » et « Bas-Saint-Laurent ». Réindexation `gitnexus analyze` (changement structurel).

### R2 — Paramétrage avancé et conformité 1 (5 itérations, mars → début mai 2027)

| Itération | Stories |
|---|---|
| I8 | US-205 paramètres, US-206 organisation hiérarchique |
| I9 | US-207 formulaires (évolution des questionnaires) |
| I10 | US-208 workflows; migration des `Etat*` (suivi, tâche, alerte, appareil) |
| I11 | US-301 journal 12 mois chaîné, US-306 événements de sécurité |
| I12 | US-303 export libre, US-307 soutien SLA, US-311 registre hébergement, US-106 modèles, US-107 licences |

**Jalon R2** : obligations contractuelles 10.09, 10.12, 10.19, 10.23.04, 10.23.05 démontrables;
dossier TGV déposé (si non certifié).

### R3 — SAD cœur et conformité 2 (5 itérations, mai → mi-juillet 2027)

US-402 usager, US-401 demande et triage, US-403 évaluation, US-209 notifications, US-302
minimisation, US-304 paquet de réversibilité, US-305 destruction (répétée en préproduction), US-308
versions. *Contenu à réviser dès réception du Devis.*

### R4 — Terrain (6 itérations, juillet → début octobre 2027)

US-405 planification, US-406 tournée hors ligne, US-407 documentation hors ligne, US-408 signature
et cosignature, US-404 PI/PSI, US-411 fin d'épisode.

### R5 — Qualification et pilote (5 itérations, octobre → décembre 2027)

US-409 I-CLSC (si exigé), US-413 indicateurs, US-309 documentation et formation, essais de
conformité de l'organisme, tests de performance et d'intrusion, **obtention TGV** (bloquant pour R6),
pilote sur une équipe du lot 2.

### R6 — Déploiement (janvier → mars 2028)

Lot 2 (Bas-Saint-Laurent) puis lot 1 (Gaspésie) par vagues d'équipes; formation; documentation
d'utilisateur remise au déploiement (10.15). US-410, US-412 selon priorités confirmées.

### R7 — Exploitation

Rapports SLA mensuels, revue annuelle assurances/TGV, exercice annuel d'export complet et de
restauration, suivi des options (avis ≥ 30 j avant échéance — lot 2 : fin de la 3e année).

## 3. Jalons contractuels après adjudication

| Jalon | Échéance | Story / livrable |
|---|---|---|
| Responsable sécurité nommé | Adjudication + 10 j | US-306 |
| Assurances (3 certificats) | + 15 j | Administration |
| Liste des sous-traitants | + 15 j | US-311 |
| Engagements de confidentialité | Avant tout accès | Administration |
| Documentation d'utilisateur | Au déploiement | US-309 |
| Certification TGV | Avant tout déploiement | R5 |
| Extraction de fin | Expiration + 30 j | US-304 |
| Attestation de destruction | Fin + 60 j | US-305 |
| Évaluation du rendement | Fin + 60 j (par l'organisme) | — |

## 4. Dépendances et chemin critique

```mermaid
flowchart LR
  US312[US-312 qualité] --> US101[US-101 tenant]
  US101 --> US102[US-102] & US104[US-104 modules]
  US103[US-103 catalogue] --> US104 & US201[US-201 types]
  US201 --> US202[US-202 valeurs] --> US203[US-203 migration]
  US103 --> US204[US-204 rôles] --> US105[US-105 navigation]
  US104 --> US105 & US310[US-310 IA]
  US202 --> US207[US-207 formulaires] & US208[US-208 workflows] & US206[US-206 orga]
  US207 & US208 --> US401[US-401 demande] --> US403[US-403 évaluation] --> US404[US-404 plan]
  US206 --> US405[US-405 planification] --> US406[US-406 tournée] --> US407[US-407 visite]
  US203 --> US303[US-303 export] --> US304[US-304 sortie] --> US305[US-305 destruction]
  US407 --> TGV{{TGV}} --> R6[Déploiement]
```

Chemin critique : **US-103 → US-201 → US-202 → US-207/208 → US-401 → US-405 → US-406/407 → TGV → déploiement.**

## 5. Risques de planification

| Risque | Effet | Parade |
|---|---|---|
| Devis reçu tard ou exigences SAD très différentes | R3-R4 à refaire | Socle dynamique d'abord : l'essentiel des écarts SAD se règle par configuration |
| Délai de certification TGV | Déploiement bloqué | Dossier TGV déposé dès R2; tests de sécurité anticipés |
| Migration des 35 énumérations | Régressions | Une énumération par commit, `gitnexus impact` avant, tests de non-régression, modèle `demonstration` pour les données existantes |
| Porte qualité incomplète : pas de règle par classe, UI à 85 %, mobile sans tests | Porte bloquante | US-312 en I1, puis cliquet |
| Hors ligne (conflits) | Perte de données terrain | ADR-0012, tests de synchronisation idempotente |
