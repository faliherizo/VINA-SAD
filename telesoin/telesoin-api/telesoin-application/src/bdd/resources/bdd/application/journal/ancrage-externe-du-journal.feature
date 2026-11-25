# language: fr
# Cas d'essai : src/bdd/cas-d-essai/US-471-ancrage-externe-du-journal-et-gel.md (CE-01 à CE-09)
Fonctionnalité: Témoins externes du journal d'utilisation (Devis 16.14; ADR-0115; US-471)

  Contexte:
    Étant donné un journal de 3 entrées et un coffre externe des témoins

  Scénario: CE-01 — un témoin de tête par état du journal
    Quand l'ordonnanceur ancre le journal
    Et l'ordonnanceur ancre le journal
    Alors le coffre tient les témoins de rang "3"

  Scénario: CE-02, CE-03 — chaque tête est témoignée, et la chaîne concorde
    Quand l'ordonnanceur ancre le journal
    Et 2 entrées s'ajoutent au journal
    Et l'ordonnanceur ancre le journal
    Alors le coffre tient les témoins de rang "3,5"
    Quand l'administration confronte le journal à ses témoins
    Alors la confrontation est "CONCORDANT"

  Scénario: CE-04 — une chaîne réécrite est décelée
    Étant donné un journal déjà ancré
    Quand toute la chaîne est réécrite, empreintes recalculées
    Et l'administration confronte le journal à ses témoins
    Alors la confrontation est "DISCORDANT" pour "EMPREINTE_DIFFERENTE" au rang 3

  Scénario: CE-05 — une fin de journal retirée est décelée
    Étant donné un journal déjà ancré
    Quand la dernière entrée et la tête du journal sont effacées
    Et l'administration confronte le journal à ses témoins
    Alors la confrontation est "DISCORDANT" pour "ENTREES_DISPARUES" au rang 3

  Scénario: CE-06 — l'ancre d'une épuration est témoignée
    Étant donné un journal déjà ancré
    Quand une épuration retire les 2 premières entrées
    Et l'ordonnanceur ancre le journal
    Et l'administration confronte le journal à ses témoins
    Alors la confrontation est "CONCORDANT"
    Et un témoin d'épuration atteste le rang 2

  Scénario: CE-07 — sans coffre, l'absence est dite
    Étant donné qu'aucun coffre n'est configuré
    Quand l'ordonnanceur ancre le journal
    Et l'administration confronte le journal à ses témoins
    Alors la confrontation est "NON_CONFIGURE"

  Scénario: CE-08 — un coffre injoignable ne prouve rien
    Étant donné un journal déjà ancré
    Et que le coffre ne répond plus
    Quand l'ordonnanceur ancre le journal
    Et l'administration confronte le journal à ses témoins
    Alors la confrontation est "INJOIGNABLE"
    Et le passage compte 1 échec

  Scénario: CE-09 — la confrontation est réservée
    Quand une intervenante confronte le journal à ses témoins
    Alors la confrontation est refusée
