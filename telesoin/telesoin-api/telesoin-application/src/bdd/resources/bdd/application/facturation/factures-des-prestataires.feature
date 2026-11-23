# language: fr
# Cas d'essai : src/bdd/cas-d-essai/US-422-rapprocher-les-factures-des-prestataires.md
Fonctionnalité: Rapprochement des factures des prestataires (Devis 9.1, 7.4, US-422)
  Chaque ligne facturée est rapprochée de l'entente et de son tarif, du mandat et du service réalisé; la facture se
  décide avec un motif quand des écarts demeurent.

  Contexte:
    Étant donné l'EÉSAD avec un tarif de 35 dollars l'heure pour l'aide à domicile
    Et un mandat de l'EÉSAD pour Louise, et 1 h 30 d'aide réalisée chez elle le "2027-03-02"

  Scénario: CE-01 — une ligne qui s'accorde concorde
    Quand le pilote importe la ligne "2027-03-02", 1,5 h pour "52,50" dollars
    Alors la ligne concorde, au montant attendu de 5250 cents

  Scénario: CE-02 — un service facturé non réalisé est en écart
    Quand le pilote importe la ligne "2027-03-03", 2 h pour "70" dollars
    Alors la ligne est en écart "NON_REALISE"

  Scénario: CE-03 — un montant hors tarif est en écart
    Quand le pilote importe la ligne "2027-03-02", 1,5 h pour "60" dollars
    Alors la ligne est en écart "MONTANT_HORS_TARIF"

  Scénario: CE-04 — une facture en écart ne s'approuve pas sans motif
    Étant donné le pilote a importé la ligne "2027-03-03", 2 h pour "70" dollars
    Quand le pilote approuve la facture sans motif
    Alors côté facturation, le geste est refusé par la règle "exige un motif"

  Scénario: CE-05 — une facture se conteste avec un motif
    Étant donné le pilote a importé la ligne "2027-03-03", 2 h pour "70" dollars
    Quand le pilote conteste la facture pour "Visite non réalisée"
    Alors la facture est "CONTESTEE" avec le motif "Visite non réalisée"
