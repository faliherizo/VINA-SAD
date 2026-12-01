# language: fr
# Cas d'essai : src/bdd/cas-d-essai/US-561-medication-en-sad.md
@US-561
Fonctionnalité: Médication en SAD — administration consignée, adhésion, effets observés et suite (US-561, addenda 1 Q40)
  Le dossier documente l'administration des médicaments du profil — acte délégué — et le suivi infirmier de la
  médication, en ajout seul, corrigés par addendum. Le circuit pharmaceutique est hors périmètre.

  Scénario: CE-01 — une prise prévue est réalisée par l'administration qui la documente
    Étant donné une prise de Metoprolol prévue à "08:00"
    Quand la prise de "08:00" est consignée donnée
    Alors la prise prévue de Metoprolol est "REALISEE"
    Et la prise donnée de Metoprolol est "CONSIGNEE"

  Scénario: CE-02 — une prise non donnée dit pourquoi
    Quand on consigne une prise de Metoprolol non donnée sans motif
    Alors l'administration est refusée : "Une prise non donnée dit pourquoi; elle n'a pas d'heure d'administration."

  Scénario: CE-03 — une prise donnée dit la dose
    Quand on consigne une prise de Metoprolol donnée sans dose
    Alors l'administration est refusée : "Une prise donnée dit à quelle heure et quelle dose ont été administrées."

  Scénario: CE-04 — une administration erronée se corrige par addendum, une seule fois
    Étant donné une prise de Metoprolol consignée donnée par erreur
    Quand un addendum "Refus de la personne" la corrige en prise non donnée
    Alors la prise donnée de Metoprolol est "CORRIGEE"
    Et la prise non donnée de Metoprolol est "CONSIGNEE"
    Quand un second addendum vise la même prise donnée
    Alors l'administration est refusée : "Cette administration est déjà corrigée : corrigez l'addendum le plus récent."

  Scénario: CE-05 — une prise prévue ne se documente qu'une fois
    Étant donné une prise de Metoprolol prévue à "08:00"
    Et la prise de "08:00" est consignée donnée
    Quand la prise de "08:00" est documentée de nouveau
    Alors l'administration est refusée : "Cette prise n'est plus à faire : elle est déjà documentée, ou corrigée."

  Scénario: CE-06 — un écart d'adhésion appelle une intervention
    Quand on consigne le suivi avec l'adhésion "REFUS" sans intervention
    Alors le suivi de la médication est refusé : "Un écart d'adhésion, un effet ou une réaction observés appellent une intervention : dites ce qui a été fait."
    Quand on consigne le suivi avec l'adhésion "REFUS" et l'intervention "Appel au médecin traitant"
    Alors le suivi de la médication est accepté

  Scénario: CE-07 — un effet secondaire observé appelle une intervention
    Quand on consigne le suivi avec l'adhésion "PRISE_CONFORME" et l'effet "Somnolence" sans intervention
    Alors le suivi de la médication est refusé : "Un écart d'adhésion, un effet ou une réaction observés appellent une intervention : dites ce qui a été fait."

  Scénario: CE-08 — une réaction observée reprend l'allergie déjà connue, sans la doubler
    Étant donné une allergie à "Pénicilline" confirmée au volet allergique
    Alors une réaction observée à "  penicilline " désigne cette allergie
    Et une réaction observée à "Amoxicilline" n'y correspond pas

  Scénario: CE-09 — le circuit pharmaceutique est hors périmètre
    Alors aucun champ d'une administration ne porte de validation, de préparation ni de distribution
