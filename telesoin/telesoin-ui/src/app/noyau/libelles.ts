import { HttpClient, HttpContext, HttpHeaders } from '@angular/common/http';
import { EffectRef, ElementRef, Injectable, Injector, effect, inject, signal } from '@angular/core';
import { firstValueFrom } from 'rxjs';

import { urlApi } from './configuration';
import { SANS_ANNONCE } from './sans-annonce';
import { CodeDeLangue, FRANCAIS, LANGUES_OFFERTES, languePreferee, memoriserLaLangue } from './langues';

/** Paramètre d'interpolation d'un libellé : {@code {{nom}}}, espaces tolérés. */
const PARAMETRE = /\{\{\s*([A-Za-z]\w*)\s*\}\}/g;

/** Où la langue de la personne connectée est retenue, à son profil (ADR-0120). */
const LANGUE_DU_PROFIL = '/api/mon-compte/langue';

/** Les libellés de l'écran de connexion, lisibles sans session (ADR-0120). */
const LIBELLES_AVANT_CONNEXION = '/api/interface/libelles/connexion';

/** La langue retenue au profil, absente si la personne n'en a choisi aucune. */
interface LangueDuProfil {
  readonly langue: string | null;
}

/** Les valeurs d'un libellé, par paramètre; une valeur absente (nulle) s'affiche vide, comme dans un gabarit. */
export type Parametres = Readonly<Record<string, unknown>>;

/** Substitue à chaque {@code {{nom}}} sa valeur; un paramètre qui n'est pas fourni reste tel quel. */
export function interpoler(texte: string, parametres: Parametres): string {
  return texte.replace(PARAMETRE, (trouve, nom: string) =>
    nom in parametres ? String(parametres[nom] ?? '') : trouve,
  );
}

/** Tient la place d'une valeur citée dans une phrase traduite, le temps de la scinder. */
export const CITATION = '\u0000';

/**
 * Une phrase traduite qui cite un texte d'une autre langue (titre d'une page d'aide non traduite, source du guide),
 * coupée autour de la citation : l'écran pose la citation dans son propre élément, qui annonce sa langue
 * (WCAG 3.1.2, ADR-0122). La phrase est interpolée avec {@link CITATION} à la place de la valeur citée.
 */
export function scinder(phrase: string): readonly [string, string] {
  const rang = phrase.indexOf(CITATION);
  return rang < 0 ? [phrase, ''] : [phrase.slice(0, rang), phrase.slice(rang + CITATION.length)];
}

/**
 * Libellés de l'interface que l'établissement a pu renommer (critère 1.2, ADR-0087).
 *
 * <p>Le serveur rend, pour l'établissement de la personne connectée et dans la langue de la page,
 * chaque libellé tel qu'il s'affiche : la surcharge de l'établissement, sinon la valeur livrée. Ils
 * sont lus à chaque connexion, et relus après une modification : une surcharge s'applique sans
 * redémarrage.
 *
 * <p>Tant qu'ils ne sont pas connus — avant la connexion, ou si le serveur ne répond pas —, l'écran
 * montre le libellé livré qu'il porte lui-même : une panne de cette lecture ne vide aucun menu.
 */
@Injectable({ providedIn: 'root' })
export class LibellesDeLInterface {
  // À la lecture seulement : un composant qui affiche ses libellés livrés n'exige aucun client HTTP.
  private readonly injecteur = inject(Injector);
  private readonly effectifs = signal<Readonly<Record<string, string>>>({});
  /** Avant la connexion : les seuls libellés livrés de l'écran de connexion, dans la langue choisie (ADR-0120). */
  private readonly avantConnexion = signal<Readonly<Record<string, string>>>({});
  private readonly choisie = signal<CodeDeLangue>(languePreferee());
  private readonly servie = signal<CodeDeLangue>(FRANCAIS);
  private connectee = false;

  /** La langue que la personne a choisie (ADR-0108) : demandée au serveur à chaque lecture. */
  readonly langueChoisie = this.choisie.asReadonly();

  /**
   * La langue des libellés affichés — le français tant que ceux de la langue choisie ne sont pas
   * arrivés. C'est elle, et non la langue choisie, que la page annonce (WCAG 3.1.1) : avant la
   * connexion, ou si la lecture échoue, l'écran montre ses libellés livrés, en français.
   */
  readonly langueServie = this.servie.asReadonly();

  /**
   * Le libellé qui s'affiche pour cette clé.
   *
   * @param repli la valeur livrée, que l'écran porte, montrée tant que le serveur n'a rien dit
   */
  libelle(cle: string, repli: string, parametres: Parametres = {}): string {
    return interpoler(this.effectifs()[cle] ?? this.avantConnexion()[cle] ?? repli, parametres);
  }

  /** Lit les libellés effectifs dans la langue choisie; en cas d'échec, garde ceux qu'elle avait. */
  async charger(): Promise<void> {
    const langue = this.choisie();
    try {
      this.effectifs.set(
        await firstValueFrom(
          this.injecteur.get(HttpClient).get<Record<string, string>>(urlApi('/api/interface/libelles'), {
            headers: new HttpHeaders({ 'Accept-Language': langue }),
            context: new HttpContext().set(SANS_ANNONCE, true),
          }),
        ),
      );
      this.servir(langue);
    } catch {
      // Les libellés livrés restent affichés : voir la documentation de la classe.
    }
  }

  /**
   * À la connexion : la langue retenue au profil de la personne prime sur celle du navigateur (ADR-0120),
   * puis les libellés de son établissement sont lus dans cette langue. Sans préférence au profil, ou si
   * elle ne peut être lue, la langue retenue par ce navigateur vaut — le français à défaut.
   */
  async chargerPourLaPersonne(): Promise<void> {
    this.connectee = true;
    const retenue = await this.langueDuProfil();
    if (retenue !== undefined) {
      this.choisie.set(retenue);
      memoriserLaLangue(retenue);
    }
    await this.charger();
  }

  /**
   * Change la langue de l'interface (ADR-0108) : retenue pour les prochaines connexions de ce
   * navigateur et, la personne étant connectée, à son profil (ADR-0120); puis appliquée par une
   * nouvelle lecture des libellés — sans recharger la page.
   */
  async choisirLaLangue(langue: CodeDeLangue): Promise<void> {
    this.choisie.set(langue);
    memoriserLaLangue(langue);
    if (this.connectee) await this.retenirAuProfil(langue);
    await this.charger();
  }

  /** À la déconnexion : les libellés d'un établissement ne servent pas au suivant. */
  oublier(): void {
    this.connectee = false;
    this.effectifs.set({});
    this.avantConnexion.set({});
    this.servir(FRANCAIS);
  }

  /**
   * L'écran de connexion dans la langue choisie, avant qu'on sache qui regarde (ADR-0120) : les libellés
   * livrés de ses seules clés, sans surcharge d'établissement. En français, ceux que l'écran porte suffisent.
   * Une lecture en échec laisse l'écran en français, et l'annonce ainsi.
   */
  async chargerAvantConnexion(): Promise<void> {
    const langue = this.choisie();
    if (this.connectee || langue === FRANCAIS) {
      this.oublierAvantConnexion();
      return;
    }
    try {
      const livres = await firstValueFrom(
        this.injecteur.get(HttpClient).get<Record<string, string>>(urlApi(LIBELLES_AVANT_CONNEXION), {
          headers: new HttpHeaders({ 'Accept-Language': langue }),
          context: new HttpContext().set(SANS_ANNONCE, true),
        }),
      );
      if (this.connectee) return;
      this.avantConnexion.set(livres);
      this.servir(langue);
    } catch {
      // L'écran garde ses libellés livrés, en français.
    }
  }

  /** Change de langue sur l'écran de connexion : retenue par ce navigateur, puis appliquée à l'écran. */
  async choisirAvantConnexion(langue: CodeDeLangue): Promise<void> {
    this.choisie.set(langue);
    memoriserLaLangue(langue);
    await this.chargerAvantConnexion();
  }

  /**
   * En quittant l'écran de connexion sans s'être connecté : ses libellés ne valent pas pour les autres écrans
   * publics, qui s'affichent et s'annoncent alors en français.
   */
  oublierAvantConnexion(): void {
    if (this.connectee) return;
    this.avantConnexion.set({});
    this.servir(FRANCAIS);
  }

  private async langueDuProfil(): Promise<CodeDeLangue | undefined> {
    try {
      const profil = await firstValueFrom(
        this.injecteur.get(HttpClient).get<LangueDuProfil>(urlApi(LANGUE_DU_PROFIL), {
          context: new HttpContext().set(SANS_ANNONCE, true),
        }),
      );
      return LANGUES_OFFERTES.find((offerte) => offerte.code === profil?.langue)?.code;
    } catch {
      return undefined;
    }
  }

  private async retenirAuProfil(langue: CodeDeLangue): Promise<void> {
    try {
      await firstValueFrom(
        this.injecteur.get(HttpClient).put<LangueDuProfil>(urlApi(LANGUE_DU_PROFIL), { langue }, {
          context: new HttpContext().set(SANS_ANNONCE, true),
        }),
      );
    } catch {
      // Le choix vaut pour ce navigateur; le profil le retiendra au prochain choix réussi.
    }
  }

  private servir(langue: CodeDeLangue): void {
    this.servie.set(langue);
    document.documentElement.lang = langue;
  }
}

/** Ce qu'un écran affiche pour une de ses clés, paramètres interpolés. */
export type Traduction<C extends string> = (cle: C, parametres?: Parametres) => string;

/**
 * La traduction qui ne connaît que les valeurs livrées : ce que rend une fonction de présentation appelée sans
 * la langue de l'écran (essai, message composé hors d'un composant).
 */
export function livre<T extends Readonly<Record<string, string>>>(livres: T): Traduction<Extract<keyof T, string>> {
  return (cle, parametres = {}) => interpoler(livres[cle], parametres);
}

/** Comment un écran sert ses libellés. */
export interface ServiceDesLibelles {
  /**
   * Faux tant qu'il reste à l'écran des textes rédigés dans le code : il s'affiche alors tout entier en
   * français, et l'annonce, plutôt que de mêler deux langues (WCAG 3.1.2).
   */
  readonly traduit?: boolean;
  /** Faux pour une enveloppe qui montre le contenu d'un autre : elle n'annonce pas la langue à sa place. */
  readonly annonce?: boolean;
}

/**
 * Les libellés d'un écran, par clé du fichier de référence (ADR-0087, ADR-0108).
 *
 * <p>L'écran déclare ses clés et leur valeur livrée dans une constante `LIBELLES_…` — que
 * `LibellesDesEcransTest` confronte, mot pour mot, à `i18n/interface_fr.properties` — et son gabarit
 * écrit `t('cle')` : le libellé renommé par l'établissement, dans la langue servie, sinon le livré.
 * L'élément du composant annonce la langue qu'il affiche (`lang`, WCAG 3.1.2) : un panneau traduit posé
 * dans un écran encore français, ou l'inverse, dit vrai sur lui-même.
 * À appeler dans un contexte d'injection (initialiseur de champ d'un composant).
 */
export function libellesDeLEcran<T extends Readonly<Record<string, string>>>(
  livres: T,
  { traduit = true, annonce = true }: ServiceDesLibelles = {},
): Traduction<Extract<keyof T, string>> {
  const libelles = inject(LibellesDeLInterface);
  if (annonce) annoncerLaLangue(libelles, traduit);
  return (cle, parametres = {}) =>
    traduit || libelles.langueServie() === FRANCAIS
      ? libelles.libelle(cle, livres[cle], parametres)
      : interpoler(livres[cle], parametres);
}

/** Tient à jour l'attribut `lang` de l'élément du composant; un service n'a pas d'élément. */
function annoncerLaLangue(libelles: LibellesDeLInterface, traduit: boolean): EffectRef | undefined {
  const element = inject<ElementRef<HTMLElement>>(ElementRef, { optional: true })?.nativeElement;
  if (element === undefined) return undefined;
  const annoncer = () => element.setAttribute('lang', traduit ? libelles.langueServie() : FRANCAIS);
  return effect(annoncer);
}
