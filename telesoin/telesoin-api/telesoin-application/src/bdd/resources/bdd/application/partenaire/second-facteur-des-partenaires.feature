# language: fr
# Cas d'essai : src/bdd/cas-d-essai/US-624-second-facteur-obligatoire-des-partenaires.md
Fonctionnalité: Second facteur obligatoire des comptes de partenaires (Devis 8.2, 8.3; addenda no 3 Q16; US-624)
  Les comptes des partenaires sont gérés dans la solution, hors du service d'identités de l'établissement :
  l'authentification multifacteur leur est obligatoire, et aucun réglage par type ne peut l'écarter.

  Scénario: CE-01 — à la connexion, le partenaire sans second facteur doit l'enrôler
    Étant donné un compte de partenaire sans second facteur
    Alors l'enrôlement du second facteur lui est imposé

  Scénario: CE-02 — une suspension de l'exploitation ne dispense pas le partenaire
    Étant donné un compte de partenaire sans second facteur
    Et l'exploitation suspend l'enrôlement imposé pour 7 jours
    Alors l'enrôlement du second facteur lui est imposé
    Et un compte d'administration en est dispensé pendant la suspension

  Scénario: CE-03 — sans second facteur actif, le portail reste fermé, quel que soit le type
    Étant donné Julie au portail de l'EÉSAD
    Et des règles de l'EÉSAD qui ouvrent toutes les fonctions
    Et Julie n'a pas de second facteur actif
    Quand Julie consulte son portail réglé
    Alors côté règles, l'accès est refusé en nommant "Tout compte de partenaire exige un second facteur"

  Scénario: CE-04 — son second facteur actif, le portail s'ouvre
    Étant donné Julie au portail de l'EÉSAD
    Et des règles de l'EÉSAD qui ouvrent toutes les fonctions
    Et Julie n'a pas de second facteur actif
    Et Julie active son second facteur
    Quand Julie consulte son portail réglé
    Alors le portail de Julie s'ouvre

  Scénario: CE-05 — « aucun second facteur » n'est pas une valeur que l'administration peut publier
    Quand l'administration publie pour le type non réglé des règles dont le second facteur est "AUCUN"
    Alors côté règles, le geste est refusé par "« AUCUN »"
    Et le type non réglé n'a aucune version de ses règles

  Scénario: CE-06 — le second facteur se nomme, il ne se tait pas
    Quand l'administration publie pour le type non réglé des règles sans nommer le second facteur
    Alors côté règles, le geste est refusé par "Nommez le second facteur exigé du type"

  Scénario: CE-07 — un type jamais réglé exige l'application d'authentification
    Quand l'administration consulte les règles du type non réglé
    Alors ce type exige le second facteur "APPLICATION_D_AUTHENTIFICATION"
