# language: fr
# US-554 — cas d'essai : src/bdd/cas-d-essai/US-554-perimetre-des-statistiques-iclsc.md (CE-01 à CE-08)
Fonctionnalité: Périmètre des statistiques transmises à I-CLSC (Devis 2.6; addenda 1 Q22 Q23; US-554)
  Seules les interventions directes ou indirectes SAD des intervenants assignés produisent une statistique; la
  création d'une demande n'en produit pas.

  Contexte:
    Étant donné un établissement neuf où Louise porte l'identifiant I-CLSC "ICLSC-77"

  Scénario: CE-01 — une demande créée ne produit pas de statistique
    Étant donné une demande reçue pour Louise
    Alors aucune statistique n'attend d'être transmise

  Scénario: CE-02 — une intervention directe réalisée par l'intervenant assigné en produit une
    Étant donné une intervention directe réalisée pour Louise par l'intervenant assigné "inf.roy"
    Alors une seule statistique "INTERVENTION" "DIRECTE" par "inf.roy" attend sous "ICLSC-77"

  Scénario: CE-03 — une intervention indirecte en produit une aussi
    Étant donné une intervention indirecte réalisée pour Louise par l'intervenant assigné "inf.roy"
    Alors une seule statistique "INTERVENTION" "INDIRECTE" par "inf.roy" attend sous "ICLSC-77"

  Scénario: CE-04 — sans intervenant assigné, pas de statistique
    Étant donné une intervention directe réalisée pour Louise sans intervenant assigné
    Alors aucune statistique n'attend d'être transmise

  Scénario: CE-05 — un service hors du SAD ne produit pas de statistique
    Étant donné une intervention directe réalisée pour Louise d'un service hors du SAD
    Alors aucune statistique n'attend d'être transmise

  Scénario: CE-06 — une intervention non réalisée ne produit pas de statistique
    Étant donné une intervention non réalisée pour Louise
    Alors aucune statistique n'attend d'être transmise

  Scénario: CE-07 — seule une correction approuvée produit une statistique
    Étant donné une intervention directe réalisée pour Louise par l'intervenant assigné "inf.roy"
    Et ses corrections : une approuvée, une refusée, une à décider
    Alors les statistiques en attente sont "INTERVENTION" puis "CORRECTION"

  Scénario: CE-08 — un usager sans identifiant I-CLSC n'est pas transmis
    Étant donné une intervention directe réalisée pour un usager sans identifiant I-CLSC
    Alors aucune statistique n'attend d'être transmise
