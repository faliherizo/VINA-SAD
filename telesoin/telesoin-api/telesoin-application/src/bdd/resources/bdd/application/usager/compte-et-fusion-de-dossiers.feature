# language: fr
# Cas d'essai : src/bdd/cas-d-essai/US-647-compte-et-fusion-de-dossiers.md
Fonctionnalité: Compte de l'usager et fusion de dossiers (US-647, ADR-0244)
  La fusion de deux dossiers de Rita emporte ses accès : son compte suit le dossier conservé, ou est suspendu si le
  conservé a déjà le sien; ses consentements aux proches passent au dossier conservé; l'annulation rend tout tel
  qu'avant, une seule fois.

  Contexte:
    Étant donné deux dossiers de Rita : "conservé" et "versé"

  Scénario: CE-01 — seul le dossier versé a un compte : il ouvre le dossier conservé
    Étant donné le compte "rita-versé" du dossier "versé"
    Quand la commise fusionne "versé" dans "conservé"
    Alors l'effet sur les comptes est "REDIRIGE"
    Et la session du compte "rita-versé" s'ouvre au dossier "conservé"
    Et le compte "rita-versé" a l'avis "DOSSIER_REGROUPE"

  Scénario: CE-02 — les deux ont un compte : celui du versé est suspendu, avisé par courriel
    Étant donné le compte "rita-conservé" du dossier "conservé"
    Et le compte "rita-versé" du dossier "versé"
    Et la fiche "versé" qui porte le courriel "rita@exemple.invalid"
    Quand la commise fusionne "versé" dans "conservé"
    Alors l'effet sur les comptes est "SUSPENDU"
    Et le compte "rita-versé" est suspendu pour "FUSION_DE_DOSSIERS"
    Et un courriel part à "rita@exemple.invalid" avec le seul lien de connexion
    Et le compte "rita-conservé" a l'avis "AUTRE_COMPTE_SUSPENDU"

  Scénario: CE-03 — l'annulation rétablit le compte, une seule fois
    Étant donné le compte "rita-conservé" du dossier "conservé"
    Et le compte "rita-versé" du dossier "versé"
    Et la commise fusionne "versé" dans "conservé"
    Quand la commise annule la fusion, deux fois
    Alors le compte "rita-versé" est actif
    Et le compte "rita-versé" a l'avis "FUSION_ANNULEE" une seule fois
    Et le compte "rita-conservé" a l'avis "FUSION_ANNULEE" une seule fois

  Scénario: CE-04 — les consentements aux proches passent au dossier conservé
    Étant donné le dossier "versé" qui consent à "proche.paul"
    Et le dossier "versé" qui consent à "proche.lea"
    Et le dossier "conservé" qui consent à "proche.lea"
    Quand la commise fusionne "versé" dans "conservé"
    Alors 2 consentements sont reportés
    Et les proches actifs du dossier "conservé" sont "proche.lea, proche.paul"
    Et le dossier "versé" n'a plus de proche actif

  Scénario: CE-05 — l'annulation respecte la révocation faite par l'usager entre-temps
    Étant donné le dossier "versé" qui consent à "proche.paul"
    Et le dossier "versé" qui consent à "proche.lea"
    Et la commise fusionne "versé" dans "conservé"
    Et l'usager révoque "proche.lea" au dossier "conservé"
    Quand la commise annule la fusion, deux fois
    Alors les proches actifs du dossier "versé" sont "proche.paul"
    Et le dossier "conservé" n'a plus de proche actif

  Scénario: CE-06 — une chaîne de fusions mène au dernier conservé
    Étant donné un troisième dossier de Rita : "dernier"
    Et le compte "rita-versé" du dossier "versé"
    Et la commise fusionne "versé" dans "conservé"
    Quand la commise fusionne "conservé" dans "dernier"
    Alors la session du compte "rita-versé" s'ouvre au dossier "dernier"

  Scénario: CE-07 — l'usager prend connaissance de son avis, et de lui seul
    Étant donné le compte "rita-versé" du dossier "versé"
    Et la commise fusionne "versé" dans "conservé"
    Quand le compte "rita-versé" prend connaissance de ses avis
    Alors le compte "rita-versé" n'a plus d'avis non lu
    Et l'avis du compte "rita-versé" est introuvable pour le compte "autre-compte"
