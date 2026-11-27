/**
 * Messages de la validation d'une fiche (`evaluation-formulaire.ts`, ADR-0032)
 * (critère 1.2, ADR-0122), par clé du fichier de référence `i18n/interface_fr.properties`. La valeur ici est la
 * valeur livrée, en français.
 */
export const LIBELLES_EVALUATION_FORMULAIRE = {
  'ecran.evaluation-formulaire.question-inconnue': "Question inconnue dans ce questionnaire : {{cle}}.",
  'ecran.evaluation-formulaire.ne-se-repete-pas': "« {{question}} » ne se répète pas.",
  'ecran.evaluation-formulaire.se-repete': "« {{question}} » se répète : sa réponse porte le rang de sa ligne.",
  'ecran.evaluation-formulaire.lignes-au-plus': "« {{groupe}} » compte au plus {{maximum}} ligne(s).",
  'ecran.evaluation-formulaire.rang-sans-zero': "Le rang d'une ligne s'écrit sans zéro de tête : {{cle}}.",
  'ecran.evaluation-formulaire.hors-parcours': "« {{question}} » n'était pas posée dans ce parcours.",
  'ecran.evaluation-formulaire.obligatoire': "« {{question}} » est obligatoire.",
  'ecran.evaluation-formulaire.non-recevable': "Réponse non recevable pour « {{question}} ».",
} as const;
