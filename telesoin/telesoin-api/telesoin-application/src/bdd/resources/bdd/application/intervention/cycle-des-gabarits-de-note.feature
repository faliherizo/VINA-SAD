# language: fr
# Cas d'essai : src/bdd/cas-d-essai/US-615-cycle-des-gabarits-de-note.md
Fonctionnalité: Gabarits de note au cycle des formulaires (Devis 4.10; ADR-0219)
  Le pilotage essaie une version de gabarit sans la publier, la publie, puis la retire par un retrait daté et
  motivé. Les intervenantes ne se voient plus proposer une version retirée; les brouillons déjà ouverts depuis
  elle gardent leur texte et la version dont ils sont partis.

  Contexte:
    Étant donné le pilotage qui administre les gabarits de notes et une infirmière au dossier de Rita

  Scénario: CE-01 — l'essai rend la version qui serait publiée, sans rien écrire
    Quand le pilotage essaie le gabarit "INFIRMIERES" ciblé sur "INFIRMIERE" pour une profession "INFIRMIERE"
    Alors l'essai rend la version 1, proposée, amorcée du texte du gabarit
    Et aucun gabarit n'est publié

  Scénario: CE-02 — l'essai dit pourquoi le ciblage écarte
    Quand le pilotage essaie le gabarit "INFIRMIERES" ciblé sur "INFIRMIERE" pour une profession "TRAVAILLEUR_SOCIAL"
    Alors l'essai rend une version non proposée, motif "profession"

  Scénario: CE-03 — une version retirée n'est plus proposée
    Étant donné le gabarit "VISITE" publié en version 1
    Quand le pilotage retire la version 1 de "VISITE" aussitôt, motif "Remplacé par le protocole 2026"
    Alors l'infirmière ne se voit proposer aucun gabarit
    Et l'ouverture d'un brouillon depuis "VISITE" est refusée : "gabarit retiré"
    Et la liste dit "VISITE" dans l'état "RETIREE", motif "Remplacé par le protocole 2026"

  Scénario: CE-04 — un retrait daté n'agit qu'à sa date
    Étant donné le gabarit "VISITE" publié en version 1
    Quand le pilotage retire la version 1 de "VISITE" à compter du lendemain, motif "Fin du programme"
    Alors l'infirmière se voit proposer "VISITE" en version 1
    Et la liste dit "VISITE" dans l'état "RETRAIT_PREVU", motif "Fin du programme"

  Scénario: CE-05 — republier rend le gabarit
    Étant donné le gabarit "VISITE" publié en version 1
    Et le pilotage retire la version 1 de "VISITE" aussitôt, motif "Texte à revoir"
    Quand le pilotage publie de nouveau "VISITE"
    Alors l'infirmière se voit proposer "VISITE" en version 2
    Et les versions de "VISITE" sont "PROPOSEE, RETIREE"

  Scénario: CE-06 — un brouillon commencé n'est pas altéré par le retrait
    Étant donné le gabarit "VISITE" publié en version 1
    Et l'infirmière ouvre un brouillon depuis "VISITE"
    Quand le pilotage retire la version 1 de "VISITE" aussitôt, motif "Texte à revoir"
    Et l'infirmière complète et inscrit son brouillon
    Alors le brouillon cite "VISITE" en version 1 et garde le texte du gabarit
    Et le dossier de Rita compte une note de plus

  Scénario: CE-07 — un retrait ne se répète pas
    Étant donné le gabarit "VISITE" publié en version 1
    Et le pilotage retire la version 1 de "VISITE" aussitôt, motif "Texte à revoir"
    Quand le pilotage retire la version 1 de "VISITE" aussitôt, motif "Encore"
    Alors le retrait est refusé : "déjà retirée"

  Scénario: CE-08 — seule une personne autorisée retire
    Étant donné le gabarit "VISITE" publié en version 1
    Quand l'infirmière tente de retirer la version 1 de "VISITE"
    Alors le retrait est refusé faute de permission

  Scénario: CE-09 — seule une version publiée se retire
    Étant donné le gabarit "VISITE" publié en version 1
    Quand le pilotage retire la version 7 de "VISITE" aussitôt, motif "Erreur"
    Alors le retrait est refusé : version introuvable
