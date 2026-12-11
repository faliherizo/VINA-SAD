# language: fr
# Cas d'essai : src/bdd/cas-d-essai/US-616-conciliation-par-prestataire.md
Fonctionnalité: Ne concilier que le réalisé sous le mandat du prestataire qui facture (Devis 9.1, US-616)
  Une ligne facturée par un prestataire ne concorde qu'avec les services qu'il a lui-même rendus, sous un mandat qui
  couvre l'usager, le service et le jour : une visite du CLSC ne fait pas concorder la ligne d'un partenaire.

  Scénario: CE-01 — le réalisé du prestataire, sous son mandat, fait concorder
    Étant donné un mandat du prestataire en cours pour l'aide à domicile de l'usager
    Et 60 minutes d'aide rendues ce jour-là par le prestataire
    Quand la ligne d'une heure du prestataire est rapprochée
    Alors la ligne concorde

  Scénario: CE-02 — une visite du CLSC ne fait pas concorder la ligne du prestataire
    Étant donné un mandat du prestataire en cours pour l'aide à domicile de l'usager
    Et 60 minutes d'aide rendues ce jour-là par le CLSC
    Quand la ligne d'une heure du prestataire est rapprochée
    Alors les écarts de la ligne sont "REALISE_HORS_MANDAT"

  Scénario: CE-03 — seule la quantité rendue par le prestataire compte
    Étant donné un mandat du prestataire en cours pour l'aide à domicile de l'usager
    Et 60 minutes d'aide rendues ce jour-là par le prestataire
    Et 60 minutes d'aide rendues ce jour-là par le CLSC
    Quand la ligne de deux heures du prestataire est rapprochée
    Alors les écarts de la ligne sont "QUANTITE_EXCEDENTAIRE"

  Scénario: CE-04 — hors de la période du mandat, le réalisé du prestataire ne compte pas
    Étant donné 60 minutes d'aide rendues ce jour-là par le prestataire
    Quand la ligne d'une heure du prestataire est rapprochée
    Alors les écarts de la ligne sont "NON_AUTORISE, REALISE_HORS_MANDAT"

  Scénario: CE-05 — sans aucun service rendu ce jour-là, la ligne reste « non réalisé »
    Étant donné un mandat du prestataire en cours pour l'aide à domicile de l'usager
    Quand la ligne d'une heure du prestataire est rapprochée
    Alors les écarts de la ligne sont "NON_REALISE"
