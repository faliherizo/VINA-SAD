# language: fr
# Cas d'essai : src/bdd/cas-d-essai/US-603-proches-connus-a-l-inscription.md
Fonctionnalité: Les proches déjà connus proposés à l'inscription d'une personne-ressource (US-603)
  Dès trois caractères, la fiche propose les proches qui ont un compte actif dans l'établissement, et eux seuls.

  Contexte:
    Étant donné les comptes de l'établissement
      | identifiant     | nom            | rôle               | actif |
      | proche.gagnon   | Lise Gagnon    | ROLE_TS_PROCHE      | oui   |
      | proche.parti    | Paul Gagnon    | ROLE_TS_PROCHE      | non   |
      | proche.belanger | Émile Bélanger | ROLE_TS_PROCHE      | oui   |
      | inf.gagnon      | Émilie Gagnon  | ROLE_TS_INTERVENANT | oui   |
      | usager.gagne    | Jean Gagné     | ROLE_TS_USAGER      | oui   |

  Scénario: CE-01 — seuls les comptes de proche sont proposés
    Quand l'inscription cherche un proche par "gag"
    Alors les proches proposés sont "Lise Gagnon"

  Scénario: CE-02 — un compte désactivé ne se propose pas
    Quand l'inscription cherche un proche par "paul"
    Alors aucun proche n'est proposé

  Scénario: CE-03 — accents et casse ignorés
    Quand l'inscription cherche un proche par "BELAN"
    Alors les proches proposés sont "Émile Bélanger"

  Scénario: CE-04 — trois caractères au moins
    Quand l'inscription cherche un proche par "ga"
    Alors aucun proche n'est proposé

  Scénario: CE-05 — seul qui modifie les fiches parcourt les proches
    Quand le proche "proche.gagnon" cherche un proche par "gag"
    Alors la recherche est refusée
