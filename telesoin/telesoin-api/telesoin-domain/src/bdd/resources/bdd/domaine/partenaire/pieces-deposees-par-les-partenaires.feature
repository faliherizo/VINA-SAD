# language: fr
# Cas d'essai : src/bdd/cas-d-essai/US-440-pieces-deposees-par-les-partenaires.md
Fonctionnalité: Les pièces déposées par les partenaires, en quarantaine (Devis 8.4, US-440)
  Le partenaire dépose un fichier sur son mandat en cours; contrôlé à la réception, il attend en quarantaine que
  l'équipe qui suit le mandat l'accepte — il est alors versé au dossier — ou le refuse avec un motif, une fois.

  Contexte:
    Étant donné un mandat confié au partenaire, en cours

  Scénario: CE-01 — un PDF déposé attend en quarantaine
    Quand le partenaire dépose un PDF nommé "rapport.pdf" déclaré "application/pdf"
    Alors la pièce déposée est en quarantaine

  Scénario: CE-02 — un exécutable renommé est refusé
    Quand le partenaire dépose un exécutable nommé "rapport.pdf" déclaré "application/pdf"
    Alors le dépôt est refusé parce que "PDF, JPEG et PNG"

  Scénario: CE-03 — le type déclaré doit correspondre au contenu
    Quand le partenaire dépose un PDF nommé "photo.png" déclaré "image/png"
    Alors le dépôt est refusé parce que "ne correspond pas au type déclaré"

  Scénario: CE-04 — le nom est assaini
    Quand le partenaire dépose un PDF nommé "../../rapport.pdf" déclaré "application/pdf"
    Alors la pièce déposée porte le nom "rapport.pdf"

  Scénario: CE-05 — une pièce non analysée s'accepte
    Quand le partenaire dépose un PDF nommé "rapport.pdf" déclaré "application/pdf"
    Et l'équipe accepte la pièce déposée
    Alors la pièce déposée est acceptée

  Scénario: CE-06 — un refus est motivé
    Quand le partenaire dépose un PDF nommé "rapport.pdf" déclaré "application/pdf"
    Et l'équipe refuse la pièce déposée sans motif
    Alors la décision sur la pièce est refusée parce que "exige un motif"

  Scénario: CE-07 — une seule décision
    Quand le partenaire dépose un PDF nommé "rapport.pdf" déclaré "application/pdf"
    Et l'équipe accepte la pièce déposée
    Et l'équipe refuse la pièce déposée pour le motif "Doublon"
    Alors la décision sur la pièce est refusée parce que "déjà été acceptée ou refusée"

  Scénario: CE-08 — une menace détectée n'entre pas au dossier
    Quand le partenaire dépose un PDF où l'analyseur détecte une menace
    Et l'équipe accepte la pièce déposée
    Alors la décision sur la pièce est refusée parce que "menace"

  Scénario: CE-09 — rien ne se dépose sur un mandat terminé
    Étant donné que le mandat du partenaire a pris fin
    Quand le partenaire dépose un PDF nommé "rapport.pdf" déclaré "application/pdf"
    Alors le dépôt est refusé parce que "pris fin"
