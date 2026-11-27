import { Valeur, booleen, nombre, texte } from './valeurs';

/**
 * Découpage et analyse d'une expression sur l'appareil (critère 6.8, ADR-0140) — traduction pas à pas de `Lexeur` et
 * `Analyseur` du serveur : même grammaire, mêmes bornes, mêmes positions d'erreur. Rien n'est jamais passé à `eval` ni à
 * `Function` : le texte devient un arbre, et seul l'arbre est évalué.
 *
 * <pre>
 * ou := et ("ou" et)*            et := non ("et" non)*          non := "non" non | comparaison
 * comparaison := addition (("=" | "!=" | "<" | "<=" | ">" | ">=") addition)?
 * addition := produit (("+" | "-") produit)*                    produit := unaire (("*" | "/") unaire)*
 * unaire := "-" unaire | primaire
 * primaire := NOMBRE | TEXTE | "vrai" | "faux" | FONCTION "(" arguments? ")" | NOM | "(" ou ")"
 * </pre>
 */

const LONGUEUR_MAXIMALE = 500;
const ELEMENTS_MAXIMUM = 200;
const CHIFFRES_MAXIMUM = 15;
const TEXTE_MAXIMUM = 200;
const NOM_MAXIMUM = 64;
const PROFONDEUR_MAXIMALE = 20;
export const ARGUMENTS_MAXIMUM = 50;

/** Expression refusée à l'analyse, avec la position du caractère fautif (à partir de 0), comme au serveur. */
export class ExpressionInvalide extends Error {
  constructor(readonly motif: string, readonly position: number) {
    super(`Expression invalide (position ${position}) : ${motif}`);
    this.name = 'ExpressionInvalide';
  }
}

export type Noeud =
  | { readonly sorte: 'litteral'; readonly valeur: Valeur }
  | { readonly sorte: 'reference'; readonly nom: string }
  | { readonly sorte: 'unaire'; readonly operateur: string; readonly operande: Noeud }
  | { readonly sorte: 'binaire'; readonly operateur: string; readonly gauche: Noeud; readonly droite: Noeud }
  | { readonly sorte: 'appel'; readonly fonction: string; readonly arguments: readonly Noeud[] };

type NatureDeLexeme = 'NOMBRE' | 'TEXTE' | 'NOM' | 'OPERATEUR' | 'FIN';

interface Lexeme {
  readonly nature: NatureDeLexeme;
  readonly texte: string;
  readonly position: number;
}

const estChiffre = (c: string): boolean => c >= '0' && c <= '9';
const estDebutDeNom = (c: string): boolean => (c >= 'a' && c <= 'z') || (c >= 'A' && c <= 'Z') || c === '_';
const estEspace = (c: string): boolean => c === ' ' || c === '\t' || c === '\n' || c === '\r';

/** Le découpage, borné avant même l'analyse. */
class Lexeur {
  private readonly lexemes: Lexeme[] = [];
  private curseur = 0;

  constructor(private readonly source: string) {}

  decouper(): readonly Lexeme[] {
    while (this.curseur < this.source.length) {
      const courant = this.source.charAt(this.curseur);
      if (estEspace(courant)) {
        this.curseur++;
      } else if (estChiffre(courant)) {
        this.lireNombre();
      } else if (courant === "'") {
        this.lireTexte();
      } else if (estDebutDeNom(courant)) {
        this.lireNom();
      } else {
        this.lireOperateur(courant);
      }
    }
    this.lexemes.push({ nature: 'FIN', texte: '', position: this.source.length });
    return this.lexemes;
  }

  private lireNombre(): void {
    const debut = this.curseur;
    this.avancerTantQue(estChiffre);
    if (this.source.charAt(this.curseur) === '.') {
      this.curseur++;
      if (!estChiffre(this.source.charAt(this.curseur))) {
        throw new ExpressionInvalide('un chiffre est attendu après le point décimal.', this.curseur);
      }
      this.avancerTantQue(estChiffre);
    }
    const lu = this.source.substring(debut, this.curseur);
    if (lu.replace('.', '').length > CHIFFRES_MAXIMUM) {
      throw new ExpressionInvalide(`un nombre compte au plus ${CHIFFRES_MAXIMUM} chiffres.`, debut);
    }
    this.ajouter('NOMBRE', lu, debut);
  }

  private lireTexte(): void {
    const debut = this.curseur;
    const fin = this.source.indexOf("'", debut + 1);
    if (fin < 0) {
      throw new ExpressionInvalide("le texte ouvert par une apostrophe n'est pas refermé.", debut);
    }
    const lu = this.source.substring(debut + 1, fin);
    if (lu.length > TEXTE_MAXIMUM) {
      throw new ExpressionInvalide(`un texte compte au plus ${TEXTE_MAXIMUM} caractères.`, debut);
    }
    this.curseur = fin + 1;
    this.ajouter('TEXTE', lu, debut);
  }

  private lireNom(): void {
    const debut = this.curseur;
    this.avancerTantQue((c) => estDebutDeNom(c) || estChiffre(c));
    if (this.curseur - debut > NOM_MAXIMUM) {
      throw new ExpressionInvalide(`un nom compte au plus ${NOM_MAXIMUM} caractères.`, debut);
    }
    this.ajouter('NOM', this.source.substring(debut, this.curseur), debut);
  }

  private lireOperateur(courant: string): void {
    const debut = this.curseur;
    const deuxCaracteres = this.source.substring(this.curseur, this.curseur + 2);
    if (deuxCaracteres === '!=' || deuxCaracteres === '<=' || deuxCaracteres === '>=') {
      this.curseur += 2;
      this.ajouter('OPERATEUR', deuxCaracteres, debut);
      return;
    }
    if (!'+-*/(),=<>'.includes(courant)) {
      throw new ExpressionInvalide(`caractère inattendu « ${courant} ».`, debut);
    }
    this.curseur++;
    this.ajouter('OPERATEUR', courant, debut);
  }

  private ajouter(nature: NatureDeLexeme, lu: string, position: number): void {
    if (this.lexemes.length >= ELEMENTS_MAXIMUM) {
      throw new ExpressionInvalide(`une expression compte au plus ${ELEMENTS_MAXIMUM} éléments.`, position);
    }
    this.lexemes.push({ nature, texte: lu, position });
  }

  private avancerTantQue(admis: (c: string) => boolean): void {
    while (this.curseur < this.source.length && admis(this.source.charAt(this.curseur))) {
      this.curseur++;
    }
  }
}

/** Arité admise de chaque fonction : minimum et maximum. La liste est fermée. */
export const ARITES: ReadonlyMap<string, readonly [number, number]> = new Map([
  ['vide', [1, 1]], ['contient', [2, 2]], ['somme', [1, ARGUMENTS_MAXIMUM]], ['min', [1, ARGUMENTS_MAXIMUM]],
  ['max', [1, ARGUMENTS_MAXIMUM]], ['nombre', [1, ARGUMENTS_MAXIMUM]], ['arrondi', [2, 2]], ['abs', [1, 1]],
  ['si', [3, 3]], ['jours', [2, 2]], ['annees', [2, 2]], ['aujourdhui', [0, 0]], ['date', [1, 1]],
  ['numerique', [1, 1]],
]);

const COMPARAISONS = new Set(['=', '!=', '<', '<=', '>', '>=']);
const MOTS_RESERVES = new Set(['et', 'ou', 'non', 'vrai', 'faux']);

/** Analyse descendante; la profondeur d'imbrication est bornée. */
class Analyseur {
  private rang = 0;
  private profondeur = 0;

  constructor(private readonly lexemes: readonly Lexeme[]) {}

  analyser(): Noeud {
    const racine = this.ou();
    const reste = this.courant();
    if (reste.nature !== 'FIN') {
      throw new ExpressionInvalide(`élément inattendu « ${reste.texte} ».`, reste.position);
    }
    return racine;
  }

  private ou(): Noeud {
    return this.chaine('ou', () => this.et());
  }

  private et(): Noeud {
    return this.chaine('et', () => this.non());
  }

  private chaine(mot: string, suivant: () => Noeud): Noeud {
    let gauche = suivant();
    while (this.est('NOM', mot)) {
      this.avancer();
      gauche = { sorte: 'binaire', operateur: mot, gauche, droite: suivant() };
    }
    return gauche;
  }

  private non(): Noeud {
    if (!this.est('NOM', 'non')) {
      return this.comparaison();
    }
    return this.prefixe('non', () => this.non());
  }

  private comparaison(): Noeud {
    const gauche = this.addition();
    if (!this.estComparaison()) {
      return gauche;
    }
    const operateur = this.avancer().texte;
    const comparee: Noeud = { sorte: 'binaire', operateur, gauche, droite: this.addition() };
    if (this.estComparaison()) {
      throw new ExpressionInvalide("deux comparaisons s'enchaînent : reliez-les par « et ».", this.courant().position);
    }
    return comparee;
  }

  private addition(): Noeud {
    return this.operations(['+', '-'], () => this.produit());
  }

  private produit(): Noeud {
    return this.operations(['*', '/'], () => this.unaire());
  }

  private operations(operateurs: readonly string[], suivant: () => Noeud): Noeud {
    let gauche = suivant();
    while (operateurs.some((operateur) => this.est('OPERATEUR', operateur))) {
      const operateur = this.avancer().texte;
      gauche = { sorte: 'binaire', operateur, gauche, droite: suivant() };
    }
    return gauche;
  }

  private unaire(): Noeud {
    if (!this.est('OPERATEUR', '-')) {
      return this.primaire();
    }
    return this.prefixe('-', () => this.unaire());
  }

  private prefixe(operateur: string, operande: () => Noeud): Noeud {
    this.entrer(this.avancer().position);
    const lu = operande();
    this.profondeur--;
    return { sorte: 'unaire', operateur, operande: lu };
  }

  private primaire(): Noeud {
    const lexeme = this.courant();
    switch (lexeme.nature) {
      case 'NOMBRE':
        this.avancer();
        return { sorte: 'litteral', valeur: nombre(Number(lexeme.texte)) };
      case 'TEXTE':
        this.avancer();
        return { sorte: 'litteral', valeur: texte(lexeme.texte) };
      case 'NOM':
        return this.nom(lexeme);
      case 'FIN':
        throw new ExpressionInvalide("l'expression est incomplète.", lexeme.position);
      default:
        return this.parenthese(lexeme);
    }
  }

  private nom(lexeme: Lexeme): Noeud {
    const nomLu = lexeme.texte;
    if (nomLu === 'vrai' || nomLu === 'faux') {
      this.avancer();
      return { sorte: 'litteral', valeur: booleen(nomLu === 'vrai') };
    }
    if (MOTS_RESERVES.has(nomLu)) {
      throw new ExpressionInvalide(`le mot « ${nomLu} » est mal placé.`, lexeme.position);
    }
    this.avancer();
    if (!this.est('OPERATEUR', '(')) {
      return { sorte: 'reference', nom: nomLu };
    }
    return this.appel(lexeme);
  }

  private appel(lexeme: Lexeme): Noeud {
    const arite = ARITES.get(lexeme.texte);
    if (!arite) {
      throw new ExpressionInvalide(`la fonction « ${lexeme.texte} » n'existe pas.`, lexeme.position);
    }
    this.avancer();
    this.entrer(lexeme.position);
    const argumentsLus = this.argumentsDeLAppel();
    this.profondeur--;
    if (argumentsLus.length > ARGUMENTS_MAXIMUM) {
      throw new ExpressionInvalide(`un appel compte au plus ${ARGUMENTS_MAXIMUM} arguments.`, lexeme.position);
    }
    if (argumentsLus.length < arite[0] || argumentsLus.length > arite[1]) {
      throw new ExpressionInvalide(`« ${lexeme.texte} » n'attend pas ${argumentsLus.length} argument(s).`,
        lexeme.position);
    }
    return { sorte: 'appel', fonction: lexeme.texte, arguments: argumentsLus };
  }

  private argumentsDeLAppel(): readonly Noeud[] {
    const lus: Noeud[] = [];
    if (!this.est('OPERATEUR', ')')) {
      lus.push(this.ou());
      while (this.est('OPERATEUR', ',')) {
        this.avancer();
        lus.push(this.ou());
      }
    }
    this.exigerFermeture();
    return lus;
  }

  private parenthese(lexeme: Lexeme): Noeud {
    if (lexeme.texte !== '(') {
      throw new ExpressionInvalide(`élément inattendu « ${lexeme.texte} ».`, lexeme.position);
    }
    this.avancer();
    this.entrer(lexeme.position);
    const interieur = this.ou();
    this.exigerFermeture();
    this.profondeur--;
    return interieur;
  }

  private exigerFermeture(): void {
    if (!this.est('OPERATEUR', ')')) {
      throw new ExpressionInvalide('une parenthèse fermante « ) » est attendue.', this.courant().position);
    }
    this.avancer();
  }

  private entrer(position: number): void {
    this.profondeur++;
    if (this.profondeur > PROFONDEUR_MAXIMALE) {
      throw new ExpressionInvalide(`une expression s'imbrique sur au plus ${PROFONDEUR_MAXIMALE} niveaux.`, position);
    }
  }

  private estComparaison(): boolean {
    const lexeme = this.courant();
    return lexeme.nature === 'OPERATEUR' && COMPARAISONS.has(lexeme.texte);
  }

  private est(nature: NatureDeLexeme, attendu: string): boolean {
    const lexeme = this.courant();
    return lexeme.nature === nature && lexeme.texte === attendu;
  }

  private courant(): Lexeme {
    return this.lexemes[this.rang] as Lexeme;
  }

  private avancer(): Lexeme {
    return this.lexemes[this.rang++] as Lexeme;
  }
}

/**
 * Analyse un texte déjà rogné. Le texte vide ou trop long est refusé avant découpage, comme au serveur.
 *
 * @throws ExpressionInvalide si le texte n'appartient pas au langage ou dépasse ses bornes
 */
export function analyser(source: string, estVide: (texte: string) => boolean): Noeud {
  if (estVide(source)) {
    throw new ExpressionInvalide("l'expression est vide.", 0);
  }
  if (source.length > LONGUEUR_MAXIMALE) {
    throw new ExpressionInvalide(`une expression tient en ${LONGUEUR_MAXIMALE} caractères.`, LONGUEUR_MAXIMALE);
  }
  return new Analyseur(new Lexeur(source).decouper()).analyser();
}
