/**
 * Langage d'expressions des formulaires (critère 4.3 du Devis, ADR-0032) — l'évaluateur du navigateur.
 *
 * <p>C'est la traduction, pas à pas, de l'évaluateur du serveur
 * ({@code domain/questionnaire/expression}) : même grammaire, mêmes bornes, mêmes positions d'erreur,
 * même arithmétique en double IEEE 754, même logique à trois valeurs, même écriture des nombres. Les
 * deux sont rejoués contre le même fichier de vecteurs
 * ({@code telesoin/langage-d-expressions/vecteurs-de-conformite.json}, ADR-0140), comme l'évaluateur de
 * l'application mobile. Le serveur fait foi et recalcule toujours; l'écran calcule pour guider la saisie.
 *
 * <p>Aucune expression n'est jamais passée à {@code eval} ni à {@code Function} : le texte est découpé
 * puis analysé en un arbre, et seul cet arbre est évalué. Les noms lus sont cherchés dans une
 * {@code Map}, jamais comme propriétés d'objet — « constructor » ou « __proto__ » ne désignent rien.
 */

import { Parametres, Traduction, livre } from '../noyau/textes-livres';
import { LIBELLES_EXPRESSIONS } from './libelles-expressions';

/** Les messages du langage d'expressions, par clé (critère 1.2, ADR-0122). */
export type CleDExpression = Extract<keyof typeof LIBELLES_EXPRESSIONS, string>;

export type Valeur =
  | { readonly nature: 'nombre'; readonly valeur: number }
  | { readonly nature: 'texte'; readonly valeur: string }
  | { readonly nature: 'booleen'; readonly valeur: boolean }
  | { readonly nature: 'jour'; readonly valeur: number }
  | { readonly nature: 'liste'; readonly elements: readonly Valeur[] }
  | { readonly nature: 'nul' };

export const NUL: Valeur = { nature: 'nul' };
export const VRAI: Valeur = { nature: 'booleen', valeur: true };
export const FAUX: Valeur = { nature: 'booleen', valeur: false };

const BORNE = 1e15;
const LONGUEUR_MAXIMALE = 500;
const ELEMENTS_MAXIMUM = 200;
const CHIFFRES_MAXIMUM = 15;
const TEXTE_MAXIMUM = 200;
const NOM_MAXIMUM = 64;
const PROFONDEUR_MAXIMALE = 20;
const ARGUMENTS_MAXIMUM = 50;
const PUISSANCES_DE_DIX = [1, 10, 100, 1e3, 1e4, 1e5, 1e6];

/**
 * Expression refusée à l'analyse, avec la position du caractère fautif (à partir de 0).
 *
 * <p>Le motif est une clé de libellé et ses paramètres (critère 1.2, ADR-0122) : {@link message} le dit en
 * français, {@link traduire} dans la langue de l'écran qui l'affiche.
 */
export class ExpressionInvalide extends Error {
  constructor(
    readonly cle: CleDExpression,
    readonly position: number,
    readonly parametres: Parametres = {},
  ) {
    super('');
    this.message = this.traduire(livre(LIBELLES_EXPRESSIONS));
  }

  /** Le refus rédigé avec ces libellés : « Expression invalide (position n) : motif ». */
  traduire(t: Traduction<CleDExpression>): string {
    return t('ecran.expressions.expression-invalide', {
      position: this.position,
      detail: t(this.cle, this.parametres),
    });
  }
}

export function nombre(valeur: number): Valeur {
  if (Number.isNaN(valeur) || Math.abs(valeur) > BORNE) {
    return NUL;
  }
  return { nature: 'nombre', valeur: valeur === 0 ? 0 : valeur };
}

export function booleen(valeur: boolean): Valeur {
  return valeur ? VRAI : FAUX;
}

export function texte(valeur: string): Valeur {
  return { nature: 'texte', valeur };
}

/* ------------------------------------------------------------------ Dates civiles */

function estBissextile(annee: number): boolean {
  return annee % 4 === 0 && (annee % 100 !== 0 || annee % 400 === 0);
}

/** Jours depuis le 1970-01-01, au calendrier grégorien proleptique (celui de java.time). */
export function joursDepuisEpoque(annee: number, mois: number, jour: number): number {
  const a = mois <= 2 ? annee - 1 : annee;
  const ere = Math.floor(a / 400);
  const anneeDeLEre = a - ere * 400;
  const jourDeLAnnee = Math.floor((153 * (mois + (mois > 2 ? -3 : 9)) + 2) / 5) + jour - 1;
  const jourDeLEre =
    anneeDeLEre * 365 + Math.floor(anneeDeLEre / 4) - Math.floor(anneeDeLEre / 100) + jourDeLAnnee;
  return ere * 146097 + jourDeLEre - 719468;
}

/** Année, mois et jour d'un nombre de jours depuis le 1970-01-01. */
export function civil(jours: number): readonly [number, number, number] {
  const z = jours + 719468;
  const ere = Math.floor(z / 146097);
  const jourDeLEre = z - ere * 146097;
  const anneeDeLEre = Math.floor(
    (jourDeLEre -
      Math.floor(jourDeLEre / 1460) +
      Math.floor(jourDeLEre / 36524) -
      Math.floor(jourDeLEre / 146096)) /
      365,
  );
  const jourDeLAnnee =
    jourDeLEre - (365 * anneeDeLEre + Math.floor(anneeDeLEre / 4) - Math.floor(anneeDeLEre / 100));
  const moisDecale = Math.floor((5 * jourDeLAnnee + 2) / 153);
  const jour = jourDeLAnnee - Math.floor((153 * moisDecale + 2) / 5) + 1;
  const mois = moisDecale + (moisDecale < 10 ? 3 : -9);
  return [anneeDeLEre + ere * 400 + (mois <= 2 ? 1 : 0), mois, jour];
}

export function ecrireJour(jours: number): string {
  const [annee, mois, jour] = civil(jours);
  return `${String(annee).padStart(4, '0')}-${String(mois).padStart(2, '0')}-${String(jour).padStart(2, '0')}`;
}

/** Lit un jour civil « AAAA-MM-JJ »; tout le reste est inconnu. */
export function lireJour(texteSaisi: string | null | undefined): Valeur {
  const correspondance = /^([0-9]{4})-([0-9]{2})-([0-9]{2})$/.exec(texteSaisi ?? '');
  if (!correspondance) {
    return NUL;
  }
  const annee = Number(correspondance[1]);
  const mois = Number(correspondance[2]);
  const jour = Number(correspondance[3]);
  const longueurs = [31, estBissextile(annee) ? 29 : 28, 31, 30, 31, 30, 31, 31, 30, 31, 30, 31];
  if (mois < 1 || mois > 12 || jour < 1 || jour > longueurs[mois - 1]) {
    return NUL;
  }
  return { nature: 'jour', valeur: joursDepuisEpoque(annee, mois, jour) };
}

/** Lit un nombre saisi : chiffres, signe moins, virgule ou point décimal. */
export function lireNombre(texteSaisi: string | null | undefined): Valeur {
  if (texteSaisi == null || !/^-?[0-9]+([.,][0-9]+)?$/.test(texteSaisi)) {
    return NUL;
  }
  return nombre(Number(texteSaisi.replace(',', '.')));
}

/* ------------------------------------------------------------------ Écriture */

/** Nombre arrondi au millionième, sans zéro superflu ni notation scientifique (comme le serveur). */
export function ecrireNombre(valeur: number): string {
  const arrondi = Math.abs(valeur) < 1e9 ? Math.round(valeur * 1e6) / 1e6 : valeur;
  return String(arrondi === 0 ? 0 : arrondi);
}

/** Représentation canonique, identique à {@code Valeur.decrire()} côté serveur. */
export function decrire(valeur: Valeur): string {
  switch (valeur.nature) {
    case 'nombre':
      return `nombre:${ecrireNombre(valeur.valeur)}`;
    case 'texte':
      return `texte:${valeur.valeur}`;
    case 'booleen':
      return valeur.valeur ? 'booleen:vrai' : 'booleen:faux';
    case 'jour':
      return `jour:${ecrireJour(valeur.valeur)}`;
    case 'liste':
      return `liste:[${valeur.elements.map(decrire).join(',')}]`;
    default:
      return 'nul';
  }
}

/** Valeur écrite dans une fiche : « OUI »/« NON » pour un booléen, chaîne vide pour l'inconnu. */
export function pourLaFiche(valeur: Valeur): string {
  switch (valeur.nature) {
    case 'nombre':
      return ecrireNombre(valeur.valeur);
    case 'texte':
      return valeur.valeur;
    case 'booleen':
      return valeur.valeur ? 'OUI' : 'NON';
    case 'jour':
      return ecrireJour(valeur.valeur);
    case 'liste':
      return valeur.elements
        .map(pourLaFiche)
        .filter((element) => element.length > 0)
        .join(',');
    default:
      return '';
  }
}

/* ------------------------------------------------------------------ Découpage */

type NatureDeLexeme = 'NOMBRE' | 'TEXTE' | 'NOM' | 'OPERATEUR' | 'FIN';

interface Lexeme {
  readonly nature: NatureDeLexeme;
  readonly texte: string;
  readonly position: number;
}

const estChiffre = (c: string): boolean => c >= '0' && c <= '9';
const estDebutDeNom = (c: string): boolean =>
  (c >= 'a' && c <= 'z') || (c >= 'A' && c <= 'Z') || c === '_';
const estEspace = (c: string): boolean => c === ' ' || c === '\t' || c === '\n' || c === '\r';

function decouper(source: string): readonly Lexeme[] {
  if (/^\s*$/.test(source)) {
    throw new ExpressionInvalide('ecran.expressions.vide', 0);
  }
  if (source.length > LONGUEUR_MAXIMALE) {
    throw new ExpressionInvalide('ecran.expressions.trop-longue', LONGUEUR_MAXIMALE, {
      maximum: LONGUEUR_MAXIMALE,
    });
  }
  const lexemes: Lexeme[] = [];
  const ajouter = (nature: NatureDeLexeme, texteLu: string, position: number): void => {
    if (lexemes.length >= ELEMENTS_MAXIMUM) {
      throw new ExpressionInvalide('ecran.expressions.trop-d-elements', position, { maximum: ELEMENTS_MAXIMUM });
    }
    lexemes.push({ nature, texte: texteLu, position });
  };
  let curseur = 0;
  while (curseur < source.length) {
    const courant = source.charAt(curseur);
    const debut = curseur;
    if (estEspace(courant)) {
      curseur++;
    } else if (estChiffre(courant)) {
      while (curseur < source.length && estChiffre(source.charAt(curseur))) curseur++;
      if (curseur < source.length && source.charAt(curseur) === '.') {
        curseur++;
        if (curseur >= source.length || !estChiffre(source.charAt(curseur))) {
          throw new ExpressionInvalide('ecran.expressions.chiffre-apres-le-point', curseur);
        }
        while (curseur < source.length && estChiffre(source.charAt(curseur))) curseur++;
      }
      const lu = source.substring(debut, curseur);
      if (lu.replace('.', '').length > CHIFFRES_MAXIMUM) {
        throw new ExpressionInvalide('ecran.expressions.trop-de-chiffres', debut, { maximum: CHIFFRES_MAXIMUM });
      }
      ajouter('NOMBRE', lu, debut);
    } else if (courant === "'") {
      const fin = source.indexOf("'", debut + 1);
      if (fin < 0) {
        throw new ExpressionInvalide('ecran.expressions.texte-non-referme', debut);
      }
      const lu = source.substring(debut + 1, fin);
      if (lu.length > TEXTE_MAXIMUM) {
        throw new ExpressionInvalide('ecran.expressions.texte-trop-long', debut, { maximum: TEXTE_MAXIMUM });
      }
      curseur = fin + 1;
      ajouter('TEXTE', lu, debut);
    } else if (estDebutDeNom(courant)) {
      while (
        curseur < source.length &&
        (estDebutDeNom(source.charAt(curseur)) || estChiffre(source.charAt(curseur)))
      ) {
        curseur++;
      }
      if (curseur - debut > NOM_MAXIMUM) {
        throw new ExpressionInvalide('ecran.expressions.nom-trop-long', debut, { maximum: NOM_MAXIMUM });
      }
      ajouter('NOM', source.substring(debut, curseur), debut);
    } else {
      const deux = source.substring(curseur, curseur + 2);
      if (deux === '!=' || deux === '<=' || deux === '>=') {
        curseur += 2;
        ajouter('OPERATEUR', deux, debut);
      } else if ('+-*/(),=<>'.includes(courant)) {
        curseur++;
        ajouter('OPERATEUR', courant, debut);
      } else {
        throw new ExpressionInvalide('ecran.expressions.caractere-inattendu', debut, { caractere: courant });
      }
    }
  }
  lexemes.push({ nature: 'FIN', texte: '', position: source.length });
  return lexemes;
}

/* ------------------------------------------------------------------ Analyse */

type Noeud =
  | { readonly sorte: 'litteral'; readonly valeur: Valeur }
  | { readonly sorte: 'reference'; readonly nom: string }
  | { readonly sorte: 'unaire'; readonly operateur: string; readonly operande: Noeud }
  | {
      readonly sorte: 'binaire';
      readonly operateur: string;
      readonly gauche: Noeud;
      readonly droite: Noeud;
    }
  | { readonly sorte: 'appel'; readonly fonction: string; readonly arguments: readonly Noeud[] };

const ARITES: ReadonlyMap<string, readonly [number, number]> = new Map([
  ['vide', [1, 1]],
  ['contient', [2, 2]],
  ['somme', [1, ARGUMENTS_MAXIMUM]],
  ['min', [1, ARGUMENTS_MAXIMUM]],
  ['max', [1, ARGUMENTS_MAXIMUM]],
  ['nombre', [1, ARGUMENTS_MAXIMUM]],
  ['arrondi', [2, 2]],
  ['abs', [1, 1]],
  ['si', [3, 3]],
  ['jours', [2, 2]],
  ['annees', [2, 2]],
  ['aujourdhui', [0, 0]],
  ['date', [1, 1]],
  ['numerique', [1, 1]],
]);

const COMPARAISONS = new Set(['=', '!=', '<', '<=', '>', '>=']);
const MOTS_RESERVES = new Set(['et', 'ou', 'non', 'vrai', 'faux']);

class Analyseur {
  private rang = 0;
  private profondeur = 0;

  constructor(private readonly lexemes: readonly Lexeme[]) {}

  analyser(): Noeud {
    const racine = this.ou();
    const reste = this.courant();
    if (reste.nature !== 'FIN') {
      throw new ExpressionInvalide('ecran.expressions.element-inattendu', reste.position, { element: reste.texte });
    }
    return racine;
  }

  private ou(): Noeud {
    let gauche = this.et();
    while (this.est('NOM', 'ou')) {
      this.avancer();
      gauche = { sorte: 'binaire', operateur: 'ou', gauche, droite: this.et() };
    }
    return gauche;
  }

  private et(): Noeud {
    let gauche = this.non();
    while (this.est('NOM', 'et')) {
      this.avancer();
      gauche = { sorte: 'binaire', operateur: 'et', gauche, droite: this.non() };
    }
    return gauche;
  }

  private non(): Noeud {
    if (!this.est('NOM', 'non')) {
      return this.comparaison();
    }
    this.entrer(this.avancer().position);
    const operande = this.non();
    this.profondeur--;
    return { sorte: 'unaire', operateur: 'non', operande };
  }

  private comparaison(): Noeud {
    const gauche = this.addition();
    if (!this.estComparaison()) {
      return gauche;
    }
    const operateur = this.avancer();
    const comparee: Noeud = {
      sorte: 'binaire',
      operateur: operateur.texte,
      gauche,
      droite: this.addition(),
    };
    if (this.estComparaison()) {
      throw new ExpressionInvalide('ecran.expressions.comparaisons-enchainees', this.courant().position);
    }
    return comparee;
  }

  private addition(): Noeud {
    let gauche = this.produit();
    while (this.est('OPERATEUR', '+') || this.est('OPERATEUR', '-')) {
      const operateur = this.avancer().texte;
      gauche = { sorte: 'binaire', operateur, gauche, droite: this.produit() };
    }
    return gauche;
  }

  private produit(): Noeud {
    let gauche = this.unaire();
    while (this.est('OPERATEUR', '*') || this.est('OPERATEUR', '/')) {
      const operateur = this.avancer().texte;
      gauche = { sorte: 'binaire', operateur, gauche, droite: this.unaire() };
    }
    return gauche;
  }

  private unaire(): Noeud {
    if (!this.est('OPERATEUR', '-')) {
      return this.primaire();
    }
    this.entrer(this.avancer().position);
    const operande = this.unaire();
    this.profondeur--;
    return { sorte: 'unaire', operateur: '-', operande };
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
        throw new ExpressionInvalide('ecran.expressions.incomplete', lexeme.position);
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
      throw new ExpressionInvalide('ecran.expressions.mot-mal-place', lexeme.position, { mot: nomLu });
    }
    this.avancer();
    if (!this.est('OPERATEUR', '(')) {
      return { sorte: 'reference', nom: nomLu };
    }
    const arite = ARITES.get(nomLu);
    if (!arite) {
      throw new ExpressionInvalide('ecran.expressions.fonction-inconnue', lexeme.position, { fonction: nomLu });
    }
    this.avancer();
    this.entrer(lexeme.position);
    const argumentsLus: Noeud[] = [];
    if (!this.est('OPERATEUR', ')')) {
      argumentsLus.push(this.ou());
      while (this.est('OPERATEUR', ',')) {
        this.avancer();
        argumentsLus.push(this.ou());
      }
    }
    this.exigerFermeture();
    this.profondeur--;
    if (argumentsLus.length > ARGUMENTS_MAXIMUM) {
      throw new ExpressionInvalide('ecran.expressions.trop-d-arguments', lexeme.position, { maximum: ARGUMENTS_MAXIMUM });
    }
    if (argumentsLus.length < arite[0] || argumentsLus.length > arite[1]) {
      throw new ExpressionInvalide('ecran.expressions.nombre-d-arguments', lexeme.position, { fonction: nomLu });
    }
    return { sorte: 'appel', fonction: nomLu, arguments: argumentsLus };
  }

  private parenthese(lexeme: Lexeme): Noeud {
    if (!(lexeme.nature === 'OPERATEUR' && lexeme.texte === '(')) {
      throw new ExpressionInvalide('ecran.expressions.element-inattendu', lexeme.position, { element: lexeme.texte });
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
      throw new ExpressionInvalide('ecran.expressions.parenthese-attendue', this.courant().position);
    }
    this.avancer();
  }

  private entrer(position: number): void {
    this.profondeur++;
    if (this.profondeur > PROFONDEUR_MAXIMALE) {
      throw new ExpressionInvalide('ecran.expressions.trop-imbriquee', position, { maximum: PROFONDEUR_MAXIMALE });
    }
  }

  private estComparaison(): boolean {
    const lexeme = this.courant();
    return lexeme.nature === 'OPERATEUR' && COMPARAISONS.has(lexeme.texte);
  }

  private est(nature: NatureDeLexeme, texteAttendu: string): boolean {
    const lexeme = this.courant();
    return lexeme.nature === nature && lexeme.texte === texteAttendu;
  }

  private courant(): Lexeme {
    return this.lexemes[this.rang];
  }

  private avancer(): Lexeme {
    return this.lexemes[this.rang++];
  }
}

/* ------------------------------------------------------------------ Évaluation */

/** Ce qu'une évaluation lit : la valeur d'un code de question, et la date du jour. */
export interface Environnement {
  valeurDe(code: string): Valeur;
  readonly aujourdhui: number;
}

/** Retire les caractères de contrôle et les espaces de bord, comme {@code String.trim()} en Java. */
export function rogner(source: string): string {
  let debut = 0;
  let fin = source.length;
  while (debut < fin && source.charCodeAt(debut) <= 32) debut++;
  while (fin > debut && source.charCodeAt(fin - 1) <= 32) fin--;
  return source.substring(debut, fin);
}

/**
 * Vide au sens de {@code String.isBlank()} en Java (ADR-0140) : les blancs de {@code Character.isWhitespace}, qui
 * excluent l'espace insécable. {@code trim()} de JavaScript l'ôte, lui : « 12 » suivi d'un espace insécable était un
 * nombre ici et une réponse illisible au serveur.
 */
export function estBlanc(source: string): boolean {
  for (let rang = 0; rang < source.length; rang++) {
    if (!BLANCS_JAVA.has(source.charCodeAt(rang))) return false;
  }
  return true;
}

const BLANCS_JAVA: ReadonlySet<number> = new Set([
  9, 10, 11, 12, 13, 0x1c, 0x1d, 0x1e, 0x1f, 0x20, 0x1680, 0x2000, 0x2001, 0x2002, 0x2003, 0x2004, 0x2005, 0x2006,
  0x2008, 0x2009, 0x200a, 0x2028, 0x2029, 0x205f, 0x3000,
]);

/** Une expression analysée : son texte et son arbre. Une expression invalide ne se construit pas. */
export class Expression {
  private constructor(
    readonly source: string,
    private readonly racine: Noeud,
  ) {}

  static analyser(source: string | null | undefined): Expression {
    const nettoyee = rogner(source ?? '');
    return new Expression(nettoyee, new Analyseur(decouper(nettoyee)).analyser());
  }

  evaluer(environnement: Environnement): Valeur {
    return evaluerNoeud(this.racine, environnement);
  }

  /** Codes de question que l'expression lit. */
  references(): readonly string[] {
    const trouvees = new Set<string>();
    const collecter = (noeud: Noeud): void => {
      if (noeud.sorte === 'reference') trouvees.add(noeud.nom);
      else if (noeud.sorte === 'unaire') collecter(noeud.operande);
      else if (noeud.sorte === 'binaire') {
        collecter(noeud.gauche);
        collecter(noeud.droite);
      } else if (noeud.sorte === 'appel') noeud.arguments.forEach(collecter);
    };
    collecter(this.racine);
    return [...trouvees];
  }
}

function evaluerNoeud(noeud: Noeud, environnement: Environnement): Valeur {
  switch (noeud.sorte) {
    case 'litteral':
      return noeud.valeur;
    case 'reference':
      return environnement.valeurDe(noeud.nom);
    case 'unaire':
      return unaire(noeud.operateur, evaluerNoeud(noeud.operande, environnement));
    case 'binaire':
      return binaire(
        noeud.operateur,
        evaluerNoeud(noeud.gauche, environnement),
        evaluerNoeud(noeud.droite, environnement),
      );
    default:
      return appliquer(
        noeud.fonction,
        noeud.arguments.map((argument) => evaluerNoeud(argument, environnement)),
        environnement.aujourdhui,
      );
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

function binaire(operateur: string, gauche: Valeur, droite: Valeur): Valeur {
  switch (operateur) {
    case 'et':
      if (estFaux(gauche) || estFaux(droite)) return FAUX;
      return estVrai(gauche) && estVrai(droite) ? VRAI : NUL;
    case 'ou':
      if (estVrai(gauche) || estVrai(droite)) return VRAI;
      return estFaux(gauche) && estFaux(droite) ? FAUX : NUL;
    case '+':
    case '-':
    case '*':
    case '/':
      return arithmetique(operateur, gauche, droite);
    case '=':
      return egalite(gauche, droite, true);
    case '!=':
      return egalite(gauche, droite, false);
    default:
      return ordre(operateur, gauche, droite);
  }
}

function arithmetique(operateur: string, gauche: Valeur, droite: Valeur): Valeur {
  if (gauche.nature !== 'nombre' || droite.nature !== 'nombre') {
    return NUL;
  }
  const a = gauche.valeur;
  const b = droite.valeur;
  switch (operateur) {
    case '+':
      return nombre(a + b);
    case '-':
      return nombre(a - b);
    case '*':
      return nombre(a * b);
    default:
      return b === 0 ? NUL : nombre(a / b);
  }
}

function egalite(gauche: Valeur, droite: Valeur, attendue: boolean): Valeur {
  if (
    gauche.nature === 'nul' ||
    droite.nature === 'nul' ||
    gauche.nature === 'liste' ||
    droite.nature === 'liste' ||
    gauche.nature !== droite.nature
  ) {
    return NUL;
  }
  return booleen(egales(gauche, droite) === attendue);
}

function ordre(operateur: string, gauche: Valeur, droite: Valeur): Valeur {
  const comparables =
    (gauche.nature === 'nombre' && droite.nature === 'nombre') ||
    (gauche.nature === 'jour' && droite.nature === 'jour');
  if (!comparables) {
    return NUL;
  }
  const a = (gauche as { valeur: number }).valeur;
  const b = (droite as { valeur: number }).valeur;
  switch (operateur) {
    case '<':
      return booleen(a < b);
    case '<=':
      return booleen(a <= b);
    case '>':
      return booleen(a > b);
    default:
      return booleen(a >= b);
  }
}

/** Égalité de deux valeurs scalaires de même nature. */
function egales(gauche: Valeur, droite: Valeur): boolean {
  if (gauche.nature === 'liste' || gauche.nature !== droite.nature) {
    return false;
  }
  return gauche.nature === 'nul' || gauche.valeur === (droite as { valeur: unknown }).valeur;
}

function aplatir(argumentsRecus: readonly Valeur[]): readonly Valeur[] {
  return argumentsRecus.flatMap((argument) =>
    argument.nature === 'liste' ? argument.elements : [argument],
  );
}

function agreger(argumentsRecus: readonly Valeur[], operation: (a: number, b: number) => number): Valeur {
  let resultat: number | null = null;
  for (const valeur of aplatir(argumentsRecus)) {
    if (valeur.nature === 'nul') continue;
    if (valeur.nature !== 'nombre') return NUL;
    resultat = resultat === null ? valeur.valeur : operation(resultat, valeur.valeur);
  }
  return resultat === null ? NUL : nombre(resultat);
}

function anneesRevolues(de: number, a: number): number {
  const [anneeDepart, moisDepart, jourDepart] = civil(de);
  const [anneeArrivee, moisArrivee, jourArrivee] = civil(a);
  const avantLAnniversaire =
    moisArrivee < moisDepart || (moisArrivee === moisDepart && jourArrivee < jourDepart);
  return anneeArrivee - anneeDepart - (avantLAnniversaire ? 1 : 0);
}

function appliquer(fonction: string, a: readonly Valeur[], aujourdhui: number): Valeur {
  switch (fonction) {
    case 'vide': {
      const v = a[0];
      if (v.nature === 'nul') return VRAI;
      if (v.nature === 'texte') return booleen(v.valeur.length === 0);
      if (v.nature === 'liste') return booleen(v.elements.every((e) => e.nature === 'nul'));
      return FAUX;
    }
    case 'contient': {
      const [ensemble, cherche] = a;
      if (cherche.nature === 'nul') return NUL;
      if (ensemble.nature === 'nul') return FAUX;
      if (ensemble.nature === 'liste') return booleen(ensemble.elements.some((e) => egales(e, cherche)));
      if (ensemble.nature === 'texte') return booleen(egales(ensemble, cherche));
      return NUL;
    }
    case 'somme':
      return agreger(a, (x, y) => x + y);
    case 'min':
      return agreger(a, Math.min);
    case 'max':
      return agreger(a, Math.max);
    case 'nombre':
      return nombre(aplatir(a).filter((v) => v.nature !== 'nul').length);
    case 'arrondi': {
      const [v, n] = a;
      if (
        v.nature !== 'nombre' ||
        n.nature !== 'nombre' ||
        !Number.isInteger(n.valeur) ||
        n.valeur < 0 ||
        n.valeur >= PUISSANCES_DE_DIX.length
      ) {
        return NUL;
      }
      const facteur = PUISSANCES_DE_DIX[n.valeur];
      const produit = v.valeur * facteur;
      return Math.abs(produit) >= 1e15 ? nombre(v.valeur) : nombre(Math.round(produit) / facteur);
    }
    case 'abs':
      return a[0].nature === 'nombre' ? nombre(Math.abs(a[0].valeur)) : NUL;
    case 'si':
      return a[0].nature === 'booleen' ? (a[0].valeur ? a[1] : a[2]) : NUL;
    case 'jours':
      return a[0].nature === 'jour' && a[1].nature === 'jour' ? nombre(a[1].valeur - a[0].valeur) : NUL;
    case 'annees': {
      if (a[0].nature !== 'jour' || a[1].nature !== 'jour') return NUL;
      const de = a[0].valeur;
      const vers = a[1].valeur;
      return nombre(vers < de ? -anneesRevolues(vers, de) : anneesRevolues(de, vers));
    }
    case 'aujourdhui':
      return { nature: 'jour', valeur: aujourdhui };
    case 'date':
      return a[0].nature === 'texte' ? lireJour(a[0].valeur) : NUL;
    default: {
      const v = a[0];
      if (v.nature === 'nombre') return v;
      return v.nature === 'texte' ? lireNombre(rogner(v.valeur)) : NUL;
    }
  }
}
