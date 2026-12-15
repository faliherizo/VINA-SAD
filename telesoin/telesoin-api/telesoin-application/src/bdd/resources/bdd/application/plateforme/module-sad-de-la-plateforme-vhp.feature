# language: fr
# Cas d'essai : src/bdd/cas-d-essai/US-639-module-sad-de-la-plateforme-vhp.md
Fonctionnalité: Télésoin, module SAD de la plateforme VHP (US-639, ADR-0271)
  La plateforme VHP ouvre ou ferme Télésoin aux seuls établissements rattachés à l'un de ses tenants; une panne
  refuse, sans jamais enfermer l'exploitation dehors.

  Contexte:
    Étant donné l'établissement "SQ-CN" rattaché à un tenant de la plateforme VHP

  Plan du scénario: <cas> — <situation>, l'accès d'un établissement rattaché est <decision>
    Étant donné le module SAD "<module>" pour ce tenant
    Et la plateforme VHP "<plateforme>"
    Quand une intervenante de "SQ-CN" se sert de Télésoin
    Alors l'accès est "<decision>"

    Exemples:
      | cas   | situation                     | module  | plateforme | decision                       |
      | CE-01 | module actif                  | actif   | joignable  | admis                          |
      | CE-02 | module inactif                | inactif | joignable  | refusé, voir l'administration  |
      | CE-03 | module actif, VHP en panne    | actif   | en panne   | refusé, réessayer              |

  Scénario: CE-04 — un établissement non rattaché n'est pas touché par une panne de VHP
    Étant donné la plateforme VHP "en panne"
    Quand une intervenante de "SQ-AT" se sert de Télésoin
    Alors l'accès est "admis"
    Et la plateforme VHP n'a pas été interrogée

  Scénario: CE-05 — une panne de VHP n'enferme pas l'exploitation dehors
    Étant donné la plateforme VHP "en panne"
    Quand le compte d'exploitation, hébergé à "SQ-CN", se sert de Télésoin
    Alors l'accès est "admis"

  Scénario: CE-06 — sans plateforme VHP, rien ne change
    Étant donné la plateforme VHP non branchée
    Quand une intervenante de "SQ-CN" se sert de Télésoin
    Alors l'accès est "admis"

  Scénario: CE-07 — le manifeste se publie après une panne
    Étant donné la plateforme VHP "en panne"
    Quand Télésoin "1.0.0" publie son manifeste
    Alors la publication échoue
    Étant donné la plateforme VHP "joignable"
    Quand Télésoin "1.0.0" publie son manifeste
    Alors le catalogue VHP porte le manifeste "1.0.0"

  Scénario: CE-08 — une version antérieure n'écrase pas le manifeste du catalogue
    Quand Télésoin "2.0.0" publie son manifeste
    Et Télésoin "1.0.0" publie son manifeste
    Alors le catalogue VHP porte le manifeste "2.0.0"
