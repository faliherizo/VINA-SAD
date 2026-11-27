import { Noeud, analyser } from './analyseur';
import {
  FAUX, NUL, VRAI, Valeur, booleen, civil, estBlanc, lireJour, lireNombre, nombre, rogner,
} from './valeurs';

/**
 * Le langage d'expressions des formulaires, évalué sur l'appareil pendant une visite hors ligne (critère 6.8,
 * ADR-0140) : traduction de `Expression`, `Evaluateur` et `Fonctions` du serveur. Logique à trois valeurs, sans
 * court-circuit; fonctions totales, sans horloge (la date du jour est fournie) ni effet. Le serveur fait foi : il
 * recalcule tout au rejeu, et les vecteurs de conformité communs prouvent que les deux rendent le même verdict.
 */

/** Version du langage que cet appareil évalue; le paquet de tournée porte celle qu'exige chaque formulaire. */
export const VERSION_DU_LANGAGE = 1;

/** Ce qu'une évaluation lit : la valeur d'un code de question, et la date du jour (jours depuis le 1970-01-01). */
export interface Environnement {
  valeurDe(code: string): Valeur;
  readonly aujourdhui: number;
}

/** Une expression analysée : son texte et son arbre. Une expression invalide ne se construit pas. */
export class Expression {
  private constructor(readonly source: string, private readonly racine: Noeud) {}

  /** @throws ExpressionInvalide si le texte n'appartient pas au langage ou dépasse ses bornes */
  static analyser(source: string): Expression {
    const nettoyee = rogner(source);
    return new Expression(nettoyee, analyser(nettoyee, estBlanc));
  }

  evaluer(environnement: Environnement): Valeur {
    return evaluer(this.racine, environnement);
  }
}

function evaluer(noeud: Noeud, environnement: Environnement): Valeur {
  switch (noeud.sorte) {
    case 'litteral':
      return noeud.valeur;
    case 'reference':
      return environnement.valeurDe(noeud.nom);
    case 'unaire':
      return unaire(noeud.operateur, evaluer(noeud.operande, environnement));
    case 'binaire':
      return binaire(noeud.operateur, evaluer(noeud.gauche, environnement), evaluer(noeud.droite, environnement));
    default:
      return appliquer(noeud.fonction, noeud.arguments.map((argument) => evaluer(argument, environnement)),
        environnement.aujourdhui);
  }
}

const estVrai = (valeur: Valeur): boolean => valeur.nature === 'booleen' && valeur.valeur;
const estFaux = (valeur: Valeur): boolean => valeur.nature === 'booleen' && !valeur.valeur;

function unaire(operateur: string, operande: Valeur): Valeur {
  if (operateur === 'non') {
    return operande.nature === 'booleen' ? booleen(!operande.valeur) : NUL;
  }
  return operande.nature === 'nombre' ? nombre(-operande.valeur) : NUL;
}

const BINAIRES: ReadonlyMap<string, (gauche: Valeur, droite: Valeur) => Valeur> = new Map([
  ['et', (g: Valeur, d: Valeur) => (estFaux(g) || estFaux(d) ? FAUX : estVrai(g) && estVrai(d) ? VRAI : NUL)],
  ['ou', (g: Valeur, d: Valeur) => (estVrai(g) || estVrai(d) ? VRAI : estFaux(g) && estFaux(d) ? FAUX : NUL)],
  ['+', (g: Valeur, d: Valeur) => arithmetique(g, d, (a, b) => nombre(a + b))],
  ['-', (g: Valeur, d: Valeur) => arithmetique(g, d, (a, b) => nombre(a - b))],
  ['*', (g: Valeur, d: Valeur) => arithmetique(g, d, (a, b) => nombre(a * b))],
  /* La division par zéro est « inconnue », jamais une erreur. */
  ['/', (g: Valeur, d: Valeur) => arithmetique(g, d, (a, b) => (b === 0 ? NUL : nombre(a / b)))],
  ['=', (g: Valeur, d: Valeur) => egalite(g, d, true)],
  ['!=', (g: Valeur, d: Valeur) => egalite(g, d, false)],
  ['<', (g: Valeur, d: Valeur) => ordre(g, d, (a, b) => a < b)],
  ['<=', (g: Valeur, d: Valeur) => ordre(g, d, (a, b) => a <= b)],
  ['>', (g: Valeur, d: Valeur) => ordre(g, d, (a, b) => a > b)],
  ['>=', (g: Valeur, d: Valeur) => ordre(g, d, (a, b) => a >= b)],
]);

function binaire(operateur: string, gauche: Valeur, droite: Valeur): Valeur {
  return (BINAIRES.get(operateur) as (g: Valeur, d: Valeur) => Valeur)(gauche, droite);
}

function arithmetique(gauche: Valeur, droite: Valeur, operation: (a: number, b: number) => Valeur): Valeur {
  return gauche.nature === 'nombre' && droite.nature === 'nombre' ? operation(gauche.valeur, droite.valeur) : NUL;
}

function egalite(gauche: Valeur, droite: Valeur, attendue: boolean): Valeur {
  if (gauche.nature === 'nul' || gauche.nature === 'liste' || gauche.nature !== droite.nature) {
    return NUL;
  }
  return booleen(egales(gauche, droite) === attendue);
}

/** Ordre entre deux nombres ou deux jours; un texte ne s'ordonne pas. */
function ordre(gauche: Valeur, droite: Valeur, compare: (a: number, b: number) => boolean): Valeur {
  if ((gauche.nature !== 'nombre' && gauche.nature !== 'jour') || gauche.nature !== droite.nature) {
    return NUL;
  }
  return booleen(compare(gauche.valeur, (droite as { readonly valeur: number }).valeur));
}

/** Égalité de deux valeurs scalaires de même nature (`Evaluateur.egales`). */
function egales(gauche: Valeur, droite: Valeur): boolean {
  if (gauche.nature === 'liste' || gauche.nature !== droite.nature) {
    return false;
  }
  return gauche.nature === 'nul' || gauche.valeur === (droite as { readonly valeur: unknown }).valeur;
}

/* --------------------------------------------------------------- Fonctions (liste fermée) */

const PUISSANCES_DE_DIX = [1, 10, 100, 1e3, 1e4, 1e5, 1e6];
const SANS_ARRONDI = 1e15;

type Fonction = (a: readonly Valeur[], aujourdhui: number) => Valeur;

const premier = (a: readonly Valeur[]): Valeur => a[0] as Valeur;
const second = (a: readonly Valeur[]): Valeur => a[1] as Valeur;

const FONCTIONS: ReadonlyMap<string, Fonction> = new Map<string, Fonction>([
  ['vide', (a) => vide(premier(a))],
  ['contient', (a) => contient(premier(a), second(a))],
  ['somme', (a) => agreger(a, (x, y) => x + y)],
  ['min', (a) => agreger(a, Math.min)],
  ['max', (a) => agreger(a, Math.max)],
  ['nombre', (a) => nombre(aplatir(a).filter((valeur) => valeur.nature !== 'nul').length)],
  ['arrondi', (a) => arrondi(premier(a), second(a))],
  ['abs', (a) => { const v = premier(a); return v.nature === 'nombre' ? nombre(Math.abs(v.valeur)) : NUL; }],
  ['si', (a) => { const c = premier(a); return c.nature === 'booleen' ? (c.valeur ? second(a) : a[2] as Valeur) : NUL; }],
  ['jours', (a) => jours(premier(a), second(a))],
  ['annees', (a) => annees(premier(a), second(a))],
  ['aujourdhui', (_a, aujourdhui) => ({ nature: 'jour', valeur: aujourdhui })],
  ['date', (a) => { const v = premier(a); return v.nature === 'texte' ? lireJour(v.valeur) : NUL; }],
  ['numerique', (a) => numerique(premier(a))],
]);

function appliquer(fonction: string, argumentsRecus: readonly Valeur[], aujourdhui: number): Valeur {
  return (FONCTIONS.get(fonction) as Fonction)(argumentsRecus, aujourdhui);
}

function vide(valeur: Valeur): Valeur {
  switch (valeur.nature) {
    case 'nul':
      return VRAI;
    case 'texte':
      return booleen(valeur.valeur.length === 0);
    case 'liste':
      return booleen(valeur.elements.every((element) => element.nature === 'nul'));
    default:
      return FAUX;
  }
}

function contient(ensemble: Valeur, cherche: Valeur): Valeur {
  if (cherche.nature === 'nul') {
    return NUL;
  }
  switch (ensemble.nature) {
    case 'nul':
      return FAUX;
    case 'liste':
      return booleen(ensemble.elements.some((element) => egales(element, cherche)));
    case 'texte':
      return booleen(egales(ensemble, cherche));
    default:
      return NUL;
  }
}

function aplatir(argumentsRecus: readonly Valeur[]): readonly Valeur[] {
  return argumentsRecus.flatMap((argument) => (argument.nature === 'liste' ? argument.elements : [argument]));
}

/** Les inconnus sont ignorés (un score partiel), mais un texte parmi des nombres rend l'agrégat inconnu. */
function agreger(argumentsRecus: readonly Valeur[], operation: (a: number, b: number) => number): Valeur {
  let resultat: number | null = null;
  for (const valeur of aplatir(argumentsRecus)) {
    if (valeur.nature === 'nul') continue;
    if (valeur.nature !== 'nombre') return NUL;
    resultat = resultat === null ? valeur.valeur : operation(resultat, valeur.valeur);
  }
  return resultat === null ? NUL : nombre(resultat);
}

function arrondi(valeur: Valeur, decimales: Valeur): Valeur {
  if (valeur.nature !== 'nombre' || decimales.nature !== 'nombre') {
    return NUL;
  }
  const n = decimales.valeur;
  if (!Number.isInteger(n) || n < 0 || n >= PUISSANCES_DE_DIX.length) {
    return NUL;
  }
  const facteur = PUISSANCES_DE_DIX[n] as number;
  const produit = valeur.valeur * facteur;
  return Math.abs(produit) >= SANS_ARRONDI ? valeur : nombre(Math.round(produit) / facteur);
}

function jours(debut: Valeur, fin: Valeur): Valeur {
  return debut.nature === 'jour' && fin.nature === 'jour' ? nombre(fin.valeur - debut.valeur) : NUL;
}

/** Années révolues entre deux jours : l'âge, quand le premier est une date de naissance. */
function annees(debut: Valeur, fin: Valeur): Valeur {
  if (debut.nature !== 'jour' || fin.nature !== 'jour') {
    return NUL;
  }
  const de = debut.valeur;
  const a = fin.valeur;
  return nombre(a < de ? -anneesRevolues(a, de) : anneesRevolues(de, a));
}

function anneesRevolues(de: number, a: number): number {
  const [anneeDepart, moisDepart, jourDepart] = civil(de);
  const [anneeArrivee, moisArrivee, jourArrivee] = civil(a);
  const avantLAnniversaire = moisArrivee < moisDepart || (moisArrivee === moisDepart && jourArrivee < jourDepart);
  return anneeArrivee - anneeDepart - (avantLAnniversaire ? 1 : 0);
}

function numerique(valeur: Valeur): Valeur {
  if (valeur.nature === 'nombre') {
    return valeur;
  }
  return valeur.nature === 'texte' ? lireNombre(rogner(valeur.valeur)) : NUL;
}
