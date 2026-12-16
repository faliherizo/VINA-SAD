import { Locator, Page, expect } from '@playwright/test';

import COMPTES from '../../../ovh/donnees/comptes-ovh.json' with { type: 'json' };
import type { Role } from '../../../ovh/librairie/ovh';
import type { Diapositive } from './scenario';

/**
 * Ce qu'un geste filmé peut faire : déplacer le pointeur jusqu'à sa cible, cliquer, taper lettre à lettre, montrer,
 * défiler. Rien n'est ralenti globalement (« slowMo ») : le rythme vient de tenues explicites.
 *
 * « FILM_REPETITION=1 » : les mêmes gestes sans vidéo, sans voix ni tenues, pour mettre un scénario au point.
 */
export const REPETITION = process.env['FILM_REPETITION'] === '1';

export const TENUE_APRES_UN_GESTE_MS = 1200;
const TENUE_AVANT_UN_CLIC_MS = 350;
const FRAPPE_MS = 45;
const PAS_DE_DEFILEMENT = 240;
const INTERVALLE_DE_DEFILEMENT_MS = 150;
const ATTRIBUT_DE_DEFILEMENT = 'data-film-defile';
const CE_QUI_DEFILE = `[${ATTRIBUT_DE_DEFILEMENT}]`;

/** Le scénario écrit « ' », l'interface « ’ » : même nom, entier, quelle que soit l'apostrophe ou l'espace. */
export function nomExact(nom: string): RegExp {
  return new RegExp(`^\\s*${motif(nom)}\\s*$`);
}

export function motif(nom: string): string {
  return nom.replace(/[.*+?^${}()|[\]\\]/g, '\\$&').replace(/['’]/g, "['’]").replace(/\s+/g, '\\s+');
}

export const FILM_BASE = (process.env['OVH_BASE'] ?? '').replace(/\/+$/, '');

export class Scene {
  constructor(
    readonly page: Page,
    readonly compte: Role,
    readonly diapositive: Diapositive,
    /** Texte saisi, suffixé par l'exécution : deux tournages ne se heurtent jamais. */
    readonly suffixe: (texte: string) => string,
  ) {}

  /** Une donnée de la diapositive (`donnees` du JSON), exigée présente. */
  donnee(cle: string): string {
    const valeur = this.diapositive.donnees[cle];
    if (valeur === undefined) throw new Error(`${this.diapositive.id} : donnée « ${cle} » absente du scénario.`);
    return String(valeur);
  }

  async tenir(ms = TENUE_APRES_UN_GESTE_MS): Promise<void> {
    if (!REPETITION) await this.page.waitForTimeout(ms);
  }

  /** Amène la cible à l'écran et le pointeur sur elle. */
  async pointer(cible: Locator): Promise<void> {
    const element = cible.first();
    await expect(element).toBeVisible();
    // Un écran qui se charge encore pousse la cible hors de vue : on la ramène, jusqu'à ce qu'elle y reste.
    await expect(async () => {
      await element.evaluate((noeud, doux) => noeud.scrollIntoView({ block: 'center', behavior: doux ? 'smooth' : 'instant' }), !REPETITION);
      await this.attendreLImmobilite(element);
      await expect(element).toBeInViewport({ timeout: 500 });
    }).toPass({ timeout: 15_000 });
    const boite = await element.boundingBox();
    if (!boite) throw new Error('Cible sans surface à l’écran.');
    const x = boite.x + Math.min(boite.width / 2, 260);
    const y = boite.y + Math.min(boite.height / 2, 120);
    await this.page.mouse.move(x, y, { steps: REPETITION ? 1 : 15 });
  }

  /** Montre un résultat : pointeur posé dessus, puis le temps de lire. */
  async montrer(cible: Locator, ms = TENUE_APRES_UN_GESTE_MS): Promise<void> {
    await this.pointer(cible);
    await this.tenir(ms);
  }

  async cliquer(cible: Locator): Promise<void> {
    await this.pointer(cible);
    await this.tenir(TENUE_AVANT_UN_CLIC_MS);
    await cible.first().click();
  }

  /** Frappe visible, lettre à lettre; remplace ce que le champ contenait. */
  async taper(champ: Locator, texte: string): Promise<void> {
    await this.cliquer(champ);
    await champ.fill('');
    await champ.pressSequentially(texte, { delay: REPETITION ? 0 : FRAPPE_MS });
    await this.tenir(TENUE_AVANT_UN_CLIC_MS);
  }

  /** Une date ou une heure : ces champs natifs ne se tapent pas lettre à lettre de la même façon partout. */
  async fixer(champ: Locator, valeur: string): Promise<void> {
    await this.pointer(champ);
    await champ.fill(valeur);
    await this.tenir(600);
  }

  async choisir(liste: Locator, option: string | { readonly value: string } | { readonly index: number }): Promise<void> {
    await this.pointer(liste);
    await this.tenir(TENUE_AVANT_UN_CLIC_MS);
    await liste.selectOption(typeof option === 'string' ? { label: option } : option);
    await this.tenir(600);
  }

  /** Par la navigation de l'application : la rubrique du rail, puis sa destination, puis le titre de l'écran. */
  async aller(rubrique: string, destination?: string, titre?: string | RegExp): Promise<void> {
    const rail = this.page.getByRole('navigation', { name: 'Navigation principale' });
    const dansLeRail = destination ? rail.locator('.rail__destination').filter({ hasText: nomExact(destination) }) : null;
    if (!dansLeRail || !(await dansLeRail.first().isVisible())) {
      await this.cliquer(rail.locator('.rail__lien').filter({ hasText: nomExact(rubrique) }));
    }
    if (dansLeRail) await this.cliquer(dansLeRail);
    if (titre) await expect(this.titre(titre)).toBeVisible();
  }

  /** La page « Messages » de la barre du haut, puis le fil d'une personne dans la messagerie. */
  async ouvrirLeFilDeMessages(personne: string): Promise<void> {
    await this.cliquer(this.page.getByRole('banner').getByRole('link', { name: /^Messages/ }));
    await expect(this.titre()).toBeVisible();
    const vue = this.page.getByRole('link', { name: /^Messagerie/ });
    // Un profil qui n'a ni échanges ni avis arrive droit à sa messagerie; les autres la choisissent.
    await expect(vue.or(this.titre('Messagerie et appels')).first()).toBeVisible();
    if (await vue.isVisible()) await this.cliquer(vue);
    await this.cliquer(this.page.locator('main .fil').filter({ hasText: personne }));
    await this.montrer(this.champDuMessage);
  }

  get champDuMessage(): Locator {
    return this.page.getByRole('textbox', { name: /Nouveau message/ });
  }

  /** Écrit au fil ouvert, envoie, et montre le message arrivé. */
  async ecrireAuFil(message: string): Promise<void> {
    await this.taper(this.champDuMessage, message);
    await this.cliquer(this.page.getByRole('button', { name: nomExact('Envoyer le message') }));
    await this.montrer(this.page.getByText(message).last(), 2000);
  }

  /** Le menu du compte, au nom de la personne connectée, puis « Mon compte ». */
  async ouvrirMonCompte(): Promise<void> {
    await this.cliquer(this.page.getByRole('banner').locator('[aria-expanded]').last());
    await this.cliquer(this.page.getByRole('banner').getByRole('link', { name: nomExact('Mon compte') }));
    await expect(this.titre('Mon compte')).toBeVisible();
  }

  titre(nom?: string | RegExp): Locator {
    if (nom === undefined) return this.page.getByRole('heading', { level: 1 });
    return this.page.getByRole('heading', { level: 1, name: typeof nom === 'string' ? new RegExp(motif(nom)) : nom });
  }

  /** Connexion par l'écran réel, lettre à lettre (le mot de passe s'affiche masqué); `code` quand un second facteur est exigé. */
  async seConnecter(code?: () => Promise<string>): Promise<void> {
    await this.taper(this.page.getByLabel('Identifiant'), COMPTES.comptes[this.compte].identifiant);
    await this.taper(this.page.locator('input[type="password"]'), COMPTES.motDePasse);
    await this.cliquer(this.page.getByRole('button', { name: 'Se connecter', exact: true }));
    if (code) {
      await this.taper(this.page.getByLabel('Code à six chiffres'), await code());
      await this.cliquer(this.page.locator('form button[type="submit"]'));
    }
    await expect(this.page).not.toHaveURL(/\/connexion/);
    await expect(this.titre()).toBeVisible();
    await expect(this.page.locator('html')).toHaveAttribute('lang', /^fr/);
  }

  /** Connexion par l'écran réel de l'application mobile, jusqu'à sa barre d'onglets. */
  async seConnecterAuTelephone(): Promise<void> {
    await this.taper(this.page.getByLabel('Votre identifiant'), COMPTES.comptes[this.compte].identifiant);
    await this.taper(this.page.getByLabel('Votre mot de passe'), COMPTES.motDePasse);
    await this.cliquer(this.page.getByRole('button', { name: 'Me connecter' }));
    await expect(this.page.getByRole('tab').first()).toBeVisible({ timeout: 30_000 });
  }

  /** La navigation offerte au profil, une rubrique après l'autre, sans la quitter. */
  async parcourirLaNavigation(): Promise<void> {
    const liens = this.page.getByRole('navigation', { name: 'Navigation principale' }).getByRole('link');
    const nombre = Math.min(await liens.count(), 6);
    expect(nombre, 'la navigation offre au moins un écran').toBeGreaterThan(0);
    for (let rang = 0; rang < nombre; rang += 1) await this.montrer(liens.nth(rang), 500);
  }

  /** La seule adresse tapée du film : celle d'un écran fermé au profil. L'application le ramène à un écran permis. */
  async tenterUneAdresseFermee(adresse: string): Promise<void> {
    await this.page.goto(adresse, { waitUntil: 'domcontentloaded' });
    await expect(this.page).not.toHaveURL(new RegExp(`${adresse}$`));
    await expect(this.titre()).toBeVisible();
    await this.montrer(this.titre(), 2000);
  }

  /** Aucun lien de la navigation ne mène à l'adresse fermée. */
  async montrerQuAucunMenuNyMene(adresse: string): Promise<void> {
    const rail = this.page.getByRole('navigation', { name: 'Navigation principale' });
    await expect(rail.locator(`a[href$="${adresse}"]`)).toHaveCount(0);
    await this.parcourirLaNavigation();
  }

  /** Hors champ : le serveur refuse de lui-même, sans compter sur l'interface. */
  async verifierLeRefusDuServeur(...chemins: readonly string[]): Promise<void> {
    for (const chemin of chemins) {
      expect((await this.page.request.get(chemin)).status(), `GET ${chemin} est refusé`).toBe(403);
    }
  }

  /** Descend la page pas à pas jusqu'en bas, tient, puis remonte. */
  async descendreJusquEnBas(): Promise<void> {
    if (REPETITION) return;
    await this.marquerCeQuiDefile();
    const reste = (): Promise<number> => this.page.evaluate((marque) => {
      const racine = document.querySelector(marque) ?? document.documentElement;
      return racine.scrollHeight - racine.clientHeight - racine.scrollTop;
    }, CE_QUI_DEFILE);
    const defiler = (geste: { readonly de?: number; readonly a?: number }): Promise<void> => this.page.evaluate(({ marque, de, a }) => {
      const racine = document.querySelector(marque) ?? document.documentElement;
      if (a === undefined) racine.scrollBy({ top: de, behavior: 'smooth' });
      else racine.scrollTo({ top: a, behavior: 'smooth' });
    }, { marque: CE_QUI_DEFILE, ...geste });
    const total = await reste();
    if (total <= 2) return this.tenir(1500);
    // Une très longue liste se descend par pas plus grands : quarante pas au plus, toujours image par image.
    const pas = Math.max(PAS_DE_DEFILEMENT, Math.ceil(total / 40));
    for (let rang = 0; rang < 60 && (await reste()) > 2; rang += 1) {
      await defiler({ de: pas });
      await this.page.waitForTimeout(INTERVALLE_DE_DEFILEMENT_MS);
    }
    await expect.poll(reste, 'le bas de la page est atteint').toBeLessThanOrEqual(2);
    await this.tenir(1500);
    await defiler({ a: 0 });
    await this.tenir(900);
  }

  /** La page défile, sauf dans l'application mobile : c'est alors son plus grand cadre défilant, entre titre et onglets. */
  private async marquerCeQuiDefile(): Promise<void> {
    await this.page.evaluate((attribut) => {
      document.querySelectorAll(`[${attribut}]`).forEach((ancien) => ancien.removeAttribute(attribut));
      const page = document.scrollingElement ?? document.documentElement;
      const cadres = [...document.querySelectorAll('body *')].filter((un) =>
        un.scrollHeight - un.clientHeight > 2 && /auto|scroll/.test(getComputedStyle(un).overflowY) && un.getClientRects().length > 0);
      const surface = (un: Element): number => un.clientHeight * un.clientWidth;
      const retenu = page.scrollHeight - page.clientHeight > 2 ? page : cadres.sort((a, b) => surface(b) - surface(a))[0];
      const assezGrand = retenu && surface(retenu) > 0.4 * window.innerHeight * window.innerWidth;
      (assezGrand ? retenu : page).setAttribute(attribut, '');
    }, ATTRIBUT_DE_DEFILEMENT);
  }

  private async attendreLImmobilite(element: Locator): Promise<void> {
    let precedente = -1;
    for (let essai = 0; essai < 40; essai += 1) {
      const haut = (await element.boundingBox())?.y ?? 0;
      if (Math.abs(haut - precedente) < 0.5) return;
      precedente = haut;
      await this.page.waitForTimeout(REPETITION ? 10 : 50);
    }
  }
}
