# language: fr
# Cas d'essai : src/bdd/cas-d-essai/US-600-acces-au-dossier-limite-au-territoire.md
Fonctionnalité: Accès au dossier limité au territoire, réglable (Devis 1.3, 18.8, QR-06, US-600)
  Un réglage de l'établissement, éteint par défaut : allumé, une personne qui ne lit le dossier qu'au titre de
  ses équipes ne le lit plus que si l'usager réside dans l'un de ses territoires.

  Contexte:
    Étant donné un établissement neuf où l'équipe de Gaspé suit un usager de chaque territoire et un sans territoire

  Scénario: CE-01 — le réglage est déclaré au module usager, éteint par défaut
    Quand l'administration lit les paramètres de l'établissement
    Alors le paramètre "accesAuDossierLimiteAuTerritoire" du module "usager" vaut "false"

  Scénario: CE-02 — éteint, le territoire ne ferme rien
    Quand Mme Gagnon lit le dossier de l'usager "de Côte-de-Gaspé"
    Alors le dossier répond 200
    Quand Mme Gagnon lit le dossier de l'usager "de Haute-Gaspésie"
    Alors le dossier répond 200
    Quand Mme Gagnon lit le dossier de l'usager "sans territoire"
    Alors le dossier répond 200

  Scénario: CE-03 — allumé, le territoire de son équipe s'ouvre
    Étant donné l'accès au dossier limité au territoire
    Quand Mme Gagnon lit le dossier de l'usager "de Côte-de-Gaspé"
    Alors le dossier répond 200

  Scénario: CE-04 — allumé, l'usager d'un autre territoire est refusé, motif dit
    Étant donné l'accès au dossier limité au territoire
    Quand Mme Gagnon lit le dossier de l'usager "de Haute-Gaspésie"
    Alors le dossier répond 403 en disant "hors de vos territoires"

  Scénario: CE-05 — allumé, l'usager sans territoire reste lisible par son équipe
    Étant donné l'accès au dossier limité au territoire
    Quand Mme Gagnon lit le dossier de l'usager "sans territoire"
    Alors le dossier répond 200

  Scénario: CE-06 — allumé, le port d'attache ajoute son territoire
    Étant donné l'accès au dossier limité au territoire
    Et le port d'attache de Mme Gagnon au CLSC de Haute-Gaspésie
    Quand Mme Gagnon lit le dossier de l'usager "de Haute-Gaspésie"
    Alors le dossier répond 200

  Scénario: CE-07 — allumé, un rôle d'établissement n'est pas borné
    Étant donné l'accès au dossier limité au territoire
    Quand une intervenante au rôle de départ lit le dossier de l'usager "de Haute-Gaspésie"
    Alors le dossier répond 200

  Scénario: CE-08 — éteint de nouveau, le dossier se rouvre aussitôt
    Étant donné l'accès au dossier limité au territoire
    Et le réglage éteint de nouveau
    Quand Mme Gagnon lit le dossier de l'usager "de Haute-Gaspésie"
    Alors le dossier répond 200
