# ADR-0232 — Transfert (A02), congé temporaire (A21, A22) et leurs annulations comme changements de situation

- **Statut** : Accepté
- **Date** : 2026-12-11
- **Story** : US-621 (critère 19.9 réécrit par l'addenda no 3)
- **S'appuie sur** : ADR-0063 (moteur d'interface HL7 v2 et changements de situation, complété par US-465 pour les
  annulations A11 et A13), ADR-0065 (index patient maître), ADR-0044 (suspension des services, critère 5.11)
- **Migrations** : Liquibase 330 (PostgreSQL) et 331 (SQL Server) — contrainte de nature élargie
- **Attente externe** : aucune pour la conformité (démonstration simulée recevable, addenda no 3, Q11, Q12, Q25); les
  codes réels de l'organisme (PV1-2, PV1-18, PV1-19) restent des paramètres fixés à l'implantation

## Contexte et problème

L'addenda no 3 réécrit le critère 19.9 : la solution s'interface avec l'index patient maître **ou** les index locaux,
et la liste des messages devient A01, A02, A03, A04, A08, A21, A22, A24, A28, A31, A37, A40, A47. Avant cette décision,
Télésoin lisait A01 et A03 (changements de situation, flux « situations », ADR-0063), A04, A08, A28, A31, A24, A37,
A40, A47 (identité, flux « index-patient », ADR-0065) et les annulations A11 et A13. **A02 (transfert), A21 (départ en
congé temporaire) et A22 (retour de congé) manquaient** : le moteur les refusait en AR (200, type non pris en charge).

Il faut décider ce que chacun de ces trois événements veut dire dans ce que la solution modélise. Télésoin ne tient pas
le lieu de séjour hospitalier d'un usager : elle tient ses services à domicile. Ce qu'un système source lui apprend
d'un séjour n'a de sens que par son incidence sur ces services (critère 5.4) : une alerte à l'équipe, qui suspend les
services ou écarte l'alerte, jamais une décision d'office.

## Options considérées

1. **Accuser AA sans rien faire** (« reçu, sans incidence »). Conforme en apparence, mais un transfert vers un
   hébergement et un congé temporaire ont une incidence sur les services : les ignorer serait une perte silencieuse.
2. **Tenir le lieu de séjour de l'usager** (unité, lit, établissement) mis à jour par A02, et un état « en congé »
   porté par la fiche. C'est un modèle d'hôpital que la solution n'a pas et dont aucun critère SAD ne se sert; il
   faudrait l'afficher, le protéger, le corriger; et une mise à jour d'office de la fiche contredit la règle de 5.4
   (l'équipe décide).
3. **Les lire comme des changements de situation (retenue)**, avec la plus petite extension du modèle de l'ADR-0063 :
   - **A02** se lit **comme une admission**, sur le lieu d'arrivée : type de patient d'hébergement (PV1-18) →
     « Admission en hébergement »; patient hospitalisé (PV1-2 = I) → « Hospitalisation »; autre classe → sans
     incidence. Un transfert qui ne fait que changer d'unité un séjour dont la même situation est **déjà signalée** par
     la même source (A01 ou A02 non annulés, **même séjour PV1-19 nommé**) ne lève pas de seconde alerte : l'accusé est
     AA, le journal dit « Transfert sans nouvelle incidence ». Un séjour non nommé ne couvre rien : mieux vaut une alerte
     de trop qu'un changement manqué.
   - **A21** ouvre la situation **« Départ en congé temporaire »** (nouvelle nature `CONGE_TEMPORAIRE`), qui propose
     de suspendre les services comme une hospitalisation; **A22** la ferme par **« Retour de congé temporaire »**
     (`RETOUR_DE_CONGE`), qui propose la reprise comme un retour à domicile (aucune suspension offerte; l'équipe
     reprend à l'écran Continuité, puis écarte l'alerte avec un motif). Ni PV1 ni séjour ne sont exigés.
   - **Annulations** : le profil HL7 v2.5 porte A12 (annule A02), A52 (annule A21) et A53 (annule A22). Elles suivent
     la règle de US-465 : l'alerte est dite annulée, rien n'est levé ni repris d'office, l'équipe en prend acte avec un
     motif; une annulation arrivée avant ce qu'elle annule est en erreur (AE 204, PV1) et se reprend; un A12 d'un
     transfert qui n'avait rien signalé (situation déjà dite pour ce séjour) est AA « sans incidence ».
   - Un décès au PID-30 l'emporte, comme pour tout événement lu.
   - La survenue d'un transfert ou d'un congé est EVN-6, sinon EVN-2, sinon MSH-7 — jamais PV1-44, qui daterait
     l'admission et non le geste.

## Décision

Option 3. `ReglesDesSituations` lit A02, A21, A22, A12, A52, A53 (une seule table d'événement à situation, partagée
par la lecture et l'annulation); `NatureDeSituation` gagne `CONGE_TEMPORAIRE` et `RETOUR_DE_CONGE` (libellés i18n
`valeur.nature-de-situation.*` fr/en); `ChangementDeSituation.ditDeja(nature, sejour)` porte la règle du transfert sans
nouvelle incidence; `SignalerLesChangementsDeSituation` l'applique avec le port existant
`DepotChangementsDeSituation.annulables` — **aucun nouveau port, aucun nouveau code de persistance** (le dépôt JDBC lit
déjà l'événement au journal). Le schéma ne change que par la contrainte `ck_changement_de_situation_nature`.

Ces événements restent sur le flux de traitement « situations », comme A01 et A03 : ce sont des événements de séjour,
non d'identité. Le flux « index-patient » continue de refuser A01, A02, A03, A21, A22 (AR 200) — ce que le paramétrage
des flux règle à l'implantation (un même émetteur peut alimenter les deux flux).

## Conséquences

- Le critère 19.9 lit tous les messages de sa liste; la démonstration simulée en est recevable (addenda no 3).
- L'écran « Changements de situation » n'a pas changé : il affiche le libellé de la nature et n'offre « Suspendre les
  services » qu'aux natures qui le proposent. L'aide (fr, en) nomme le transfert et le congé.
- Un congé temporaire suspendu se reprend comme toute suspension (5.11); rien ne relie automatiquement le retour au
  départ : la paire A21/A22 se lit dans la liste des alertes de l'usager. Tenir un état « en congé » sur la fiche
  reste écarté (option 2) tant qu'aucun critère ne s'en sert.
- Écarté : la création ou la mise à jour de l'identité par A01, A02, A03, A21, A22 sur le flux « index-patient »
  (l'addenda n'exige plus que la recherche côté index; les enregistrements A04, A08, A28, A31 la couvrent).

## Preuves

`TransfertEtCongeTemporaireTest` (domaine), `SituationsEtSuiviTest` › transfert, annulationDuTransfert,
congeTemporaire (application), BDD `transfert-et-conge-temporaire.feature` CE-01 à CE-09 (cas d'essai
`US-621-transfert-et-conge-temporaire.md`), `DepotsDInterfaceSurPostgresTest` › congé et transfert (PostgreSQL réel,
contrainte 330), `InterfacesHl7SurPostgresTest` › transfert et congé de bout en bout (émetteur MLLP réel).
