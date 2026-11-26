/**
 * Messages du langage d'expressions des formulaires (`expressions.ts`, ADR-0032)
 * (critère 1.2, ADR-0122), par clé du fichier de référence `i18n/interface_fr.properties`. La valeur ici est la
 * valeur livrée, en français.
 */
export const LIBELLES_EXPRESSIONS = {
  'ecran.expressions.expression-invalide': "Expression invalide (position {{position}}) : {{detail}}",
  'ecran.expressions.vide': "l'expression est vide.",
  'ecran.expressions.trop-longue': "une expression tient en {{maximum}} caractères.",
  'ecran.expressions.trop-d-elements': "une expression compte au plus {{maximum}} éléments.",
  'ecran.expressions.chiffre-apres-le-point': "un chiffre est attendu après le point décimal.",
  'ecran.expressions.trop-de-chiffres': "un nombre compte au plus {{maximum}} chiffres.",
  'ecran.expressions.texte-non-referme': "le texte ouvert par une apostrophe n'est pas refermé.",
  'ecran.expressions.texte-trop-long': "un texte compte au plus {{maximum}} caractères.",
  'ecran.expressions.nom-trop-long': "un nom compte au plus {{maximum}} caractères.",
  'ecran.expressions.caractere-inattendu': "caractère inattendu « {{caractere}} ».",
  'ecran.expressions.element-inattendu': "élément inattendu « {{element}} ».",
  'ecran.expressions.comparaisons-enchainees': "deux comparaisons s'enchaînent : reliez-les par « et ».",
  'ecran.expressions.incomplete': "l'expression est incomplète.",
  'ecran.expressions.mot-mal-place': "le mot « {{mot}} » est mal placé.",
  'ecran.expressions.fonction-inconnue': "la fonction « {{fonction}} » n'existe pas.",
  'ecran.expressions.trop-d-arguments': "un appel compte au plus {{maximum}} arguments.",
  'ecran.expressions.nombre-d-arguments': "« {{fonction}} » n'attend pas ce nombre d'arguments.",
  'ecran.expressions.parenthese-attendue': "une parenthèse fermante « ) » est attendue.",
  'ecran.expressions.trop-imbriquee': "une expression s'imbrique sur au plus {{maximum}} niveaux.",
} as const;
