# language: fr
# Cas d'essai : src/bdd/cas-d-essai/US-563-version-du-plan-remise-a-l-usager.md
Fonctionnalité: La version du plan remise à l'usager (Devis 4.2, addenda 1 Q19; ADR-0179)
  Le plan se remet à l'usager en format électronique ou imprimable : par défaut la version en vigueur ce jour-là, ou
  la version qu'on désigne, et le document dit sa situation, pour qu'une version remplacée ne passe pas pour la bonne.

  Contexte:
    Étant donné un PTI dont les versions 1, 2 et 3 entrent en vigueur le 2027-03-01, le 2027-03-11 et le 2027-03-31

  Scénario: CE-01 — par défaut, la version en vigueur ce jour-là
    Quand on remet le plan le 2027-03-16, sans désigner de version
    Alors la version remise est la 2, "en vigueur"

  Scénario: CE-02 — une version désignée se remet, sa situation dite
    Quand on remet la version 1 du plan le 2027-03-16
    Alors la version remise est la 1, "remplacée"

  Scénario: CE-03 — une version future se remet comme telle
    Quand on remet la version 3 du plan le 2027-03-16
    Alors la version remise est la 3, "à venir"

  Scénario: CE-04 — sans version en vigueur, la plus récente
    Quand on remet le plan le 2027-02-28, sans désigner de version
    Alors la version remise est la 3, "à venir"

  Scénario: CE-05 — une version absente ne se remet pas
    Quand on remet la version 9 du plan le 2027-03-16
    Alors la remise est refusée : "Le plan n'a pas de version 9."
