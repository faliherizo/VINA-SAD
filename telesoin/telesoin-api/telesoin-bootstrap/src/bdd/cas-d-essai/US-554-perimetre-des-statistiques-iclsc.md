# Cas d'essai — US-554, US-596 : périmètre des statistiques transmises à I-CLSC (PostgreSQL réel)

- **Exigences** : Devis 2.6, précisé par l'addenda 1 — Q22 : « le périmètre statistique vise les activités SAD; les
  autres programmes CLSC sont hors périmètre, sauf s'ils sont associés à une prestation SAD »; Q23 : « la création
  d'une demande ne génère pas de statistique. Seules les interventions directes ou indirectes des intervenants
  assignés au dossier en produisent ». Addenda 2 — Q25 : « lorsqu'un RDV multi-intervenant comprend des tâches
  communes associées à plusieurs intervenants, les données transmises par la SOLUTION doivent refléter les actes
  réalisés et les durées par chacun des intervenants » (US-596).
- **Objet essayé** : `SourcesICLSCJdbc` (ADR-0170), adaptateur du port `SourcesICLSC`, sur la vraie base PostgreSQL
  du conteneur partagé, migrations comprises.
- **Fonctionnalité** : `src/bdd/resources/bdd/points-d-entree/interfacage/perimetre-des-statistiques-iclsc.feature`.
- **Données** : un établissement neuf par scénario; Louise porte l'identifiant I-CLSC « ICLSC-77 »; l'intervenant
  assigné est « inf.roy »; le service « VACCINATION » est marqué hors du SAD (attribut `prestationSad` à faux); le
  mode « COORDINATION » n'est pas direct. Les lignes sont écrites directement (`StatistiquesICLSCDEssai`).
- **Interprétation retenue de Q22** : dans Télésoin, une intervention est une prestation; c'est donc la prestation —
  le service offert — qui porte l'appartenance au SAD, réglable par l'établissement. Toutes les valeurs sont du SAD
  par défaut.

| Cas | Situation de départ | Geste | Résultat attendu | Règle vérifiée |
|---|---|---|---|---|
| CE-01 | Une demande reçue pour Louise, sans intervention | Lecture des statistiques en attente | Aucune | Q23 : une demande créée n'en produit pas |
| CE-02 | Une intervention directe réalisée par l'intervenant assigné | Lecture | Une statistique « INTERVENTION », « DIRECTE », par « inf.roy », sous « ICLSC-77 » | Q23 : intervention directe d'un assigné |
| CE-03 | Une intervention de coordination réalisée par l'intervenant assigné | Lecture | Une statistique « INTERVENTION », « INDIRECTE » | Q23 : l'indirecte compte aussi |
| CE-04 | Une intervention réalisée dont l'occurrence n'a aucun intervenant assigné | Lecture | Aucune | Q23 : intervenants assignés seulement |
| CE-05 | Une intervention réalisée d'un service hors SAD | Lecture | Aucune | Q22 : périmètre SAD |
| CE-06 | Une intervention non réalisée | Lecture | Aucune | Seule une intervention rendue est une activité |
| CE-07 | Une intervention réalisée; une correction approuvée, une refusée, une à décider | Lecture | Deux statistiques : l'intervention, puis la correction approuvée (« CORRECTION ») | Une correction ne vaut qu'approuvée |
| CE-08 | Une intervention réalisée d'un usager sans identifiant I-CLSC | Lecture | Aucune | 19.8 : I-CLSC ne reçoit que ce qu'il sait rattacher |
| CE-09 | Une visite réalisée par « inf.roy », « asss.gagnon » assigné aussi | Lecture | Deux statistiques, une par intervenant, chacune avec la durée du service; celle d'« inf.roy » garde la clé `SRV-VER`, l'autre reçoit `SRV-PAR` (80 caractères au plus) | Q25 : une statistique par intervenant d'une visite à plusieurs |
| CE-10 | Même visite; « asss.gagnon » retiré et remplacé par « asss.cote » | Lecture | Deux statistiques : « inf.roy » et « asss.cote »; aucune pour le retiré | Q25 : seuls les intervenants qui ont pris part à la visite |

**Limite de la base livrée (US-596).** Chaque intervenant d'une visite à plusieurs reçoit la durée et les actes du
service rendu, qui est unique par visite : la visite est commune, sa durée l'est aussi. Une durée propre à chacun
(un intervenant parti avant la fin) ne se saisit pas encore : c'est l'évolution prévue, une durée par participant
sur le même service rendu.
