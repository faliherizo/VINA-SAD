import { mkdirSync, writeFileSync } from 'node:fs';
import { join } from 'node:path';

import { Browser, BrowserContext, Page, expect, test } from '@playwright/test';

import { verifierLAccessibilite } from '../../../librairie/accessibilite';
import { Reseau, ADRESSE_MOBILE, relayerVersLaDemonstration, servirLApplicationMobile } from '../../../ovh/librairie/mobile-ovh';
import { dureeDeLaPhrase } from '../../../ovh/librairie/narration';
import { verifierAucuneValeurBrute } from '../../../ovh/librairie/ovh';
import { montrerLeCarton, poserLePointeur, retirerLeCarton, retirerLePointeur } from './calques';
import type { RoleDuFilm } from './comptes';
import { temoinsDeSession } from './coulisses';
import { FILM_BASE, REPETITION, Scene, TENUE_APRES_UN_GESTE_MS } from './scene';
import { Diapositive, Scenario, diapositivesATourner, estMobile, lireLeScenario } from './scenario';

/**
 * Tournage du film par profil (US-628, README de la démonstration). Un contexte de navigateur par profil, enregistré
 * d'un seul tenant; les diapositives s'y enchaînent par la navigation de l'application. Chaque diapositive s'ouvre
 * sur son carton-titre : c'est là que le montage coupe, si bien qu'une diapositive manquée se retourne seule.
 */

export type Geste = (scene: Scene) => Promise<void>;

export interface MiseEnScene {
  /** Un geste par clé du JSON, dans l'ordre du scénario; une clé oubliée ou en trop est une erreur. */
  readonly gestes: Readonly<Record<string, Geste>>;
  /** Hors champ, avant le carton : préalable par l'API. */
  readonly avant?: Geste;
  /** Hors champ, quand la diapositive se tourne sans la précédente : amène l'écran d'où elle part (défaut : sa route). */
  readonly depart?: Geste;
  /** Hors champ, après la dernière image : contrôles propres à la diapositive, remise en état. */
  readonly apres?: Geste;
  /** Réponses 5xx que la diapositive éprouve justement (« 503 POST /api/… »). */
  readonly reponsesAdmises?: readonly RegExp[];
}

export type MisesEnScene = Readonly<Record<string, MiseEnScene>>;

interface PhraseNotee { readonly cle: string; readonly texte: string; readonly debutMs: number; readonly dureeMs: number }

/** Une diapositive au journal : les instants se comptent depuis l'apparition de son carton. */
interface DiapositiveTournee {
  readonly id: string;
  readonly statut: 'reussie' | 'echouee';
  readonly erreur: string | null;
  /** Heure du poste où le carton est apparu; nul s'il ne l'a jamais été (préalable en échec). */
  readonly cartonA: number | null;
  readonly dureeMs: number;
  readonly phrases: readonly PhraseNotee[];
  readonly adresses: readonly string[];
}

const EXECUTION = (process.env['OVH_EXECUTION'] ?? Date.now().toString(36)).toUpperCase();
const PRISES = join(process.cwd(), 'e2e/resultats/demonstration/prises');
const DUREE_DU_CARTON_MS = 4000;
const TENUE_DU_TITRE_MS = 1500;
const AMORCE_DE_LA_VOIX_MS = 500;
const TENUE_FINALE_MS = 2000;
/** Une action sensible exige une preuve d'identité de moins de 15 minutes : renouvelée entre deux diapositives. */
const AGE_MAXIMUM_DE_LA_SESSION_MS = 11 * 60_000;

/** Sur une pile neuve (« FILM_SANS_SUFFIXE=1 »), rien ne se heurte : le film ne montre alors aucun code d'exécution. */
const suffixe = (texte: string): string => (process.env['FILM_SANS_SUFFIXE'] === '1' ? texte : `${texte} ${EXECUTION}`);

/** Première et dernière diapositive d'un acte, quand un profil revient à l'écran dans deux actes du film. */
export interface Acte { readonly de: string; readonly a: string }

/** Déclare le tournage d'un profil : une prise web, et une prise mobile si le scénario en a. */
export function filmerLeProfil(profil: string, nomDuProfil: string, mises: MisesEnScene, acte?: Acte): void {
  const entier = lireLeScenario(profil);
  const scenario = acte ? limiterALActe(entier, acte) : entier;
  const choisies = diapositivesATourner(scenario);
  for (const [surface, retenues] of [
    ['web', choisies.filter((d) => !estMobile(d))], ['mobile', choisies.filter(estMobile)],
  ] as const) {
    if (retenues.length === 0) continue;
    test(`${profil} — ${surface}`, async ({ browser }) => {
      test.setTimeout(retenues.length * 240_000);
      const prise = new Prise(scenario, nomDuProfil, surface, mises);
      const echecs = await prise.tourner(browser, retenues);
      expect(echecs, 'diapositives manquées').toEqual([]);
    });
  }
}

function limiterALActe(scenario: Scenario, { de, a }: Acte): Scenario {
  const rangs = [de, a].map((id) => scenario.diapositives.findIndex((une) => une.id === id));
  const [premier, dernier] = rangs as [number, number];
  if (premier < 0 || dernier < premier) throw new Error(`${scenario.profil} : acte « ${de} » à « ${a} » introuvable.`);
  return { ...scenario, diapositives: scenario.diapositives.slice(premier, dernier + 1) };
}

class Prise {
  private readonly journal: DiapositiveTournee[] = [];
  private readonly reseau: Reseau = { horsLigne: false };
  private erreursDuServeur: string[] = [];
  private adresses: string[] = [];
  private connecteA = 0;
  private compteConnecte: RoleDuFilm | null = null;

  constructor(
    private readonly scenario: Scenario,
    private readonly nomDuProfil: string,
    private readonly surface: 'web' | 'mobile',
    private readonly mises: MisesEnScene,
  ) {}

  async tourner(browser: Browser, diapositives: readonly Diapositive[]): Promise<readonly string[]> {
    const arreter = this.surface === 'mobile' ? await servirLApplicationMobile() : () => undefined;
    const contexte = await this.ouvrirLeContexte(browser);
    const page = await contexte.newPage();
    try {
      await poserLePointeur(page);
      if (this.surface === 'mobile') await relayerVersLaDemonstration(page, this.reseau);
      this.surveiller(page);
      let enchainee = false;
      for (const diapositive of diapositives) {
        enchainee = await this.tournerUneDiapositive(page, diapositive, enchainee);
      }
    } finally {
      await contexte.close();
      await this.ranger(page);
      arreter();
    }
    return this.journal.filter((une) => une.statut === 'echouee').map((une) => `${une.id} : ${une.erreur}`);
  }

  private ouvrirLeContexte(browser: Browser): Promise<BrowserContext> {
    const taille = this.surface === 'web' ? { width: 1280, height: 800 } : { width: 360, height: 800 };
    return browser.newContext({
      baseURL: this.surface === 'web' ? FILM_BASE : ADRESSE_MOBILE,
      viewport: taille, locale: 'fr-CA', timezoneId: 'America/Toronto',
      permissions: ['camera', 'microphone'],
      ...(REPETITION ? {} : { recordVideo: { dir: join(PRISES, '.brut'), size: taille } }),
    });
  }

  private surveiller(page: Page): void {
    page.setDefaultTimeout(20_000);
    page.on('framenavigated', (cadre) => {
      if (cadre === page.mainFrame()) this.adresses.push(new URL(cadre.url()).pathname);
    });
    page.on('response', (reponse) => {
      if (reponse.url().includes('/api/') && reponse.status() >= 500) {
        this.erreursDuServeur.push(`${reponse.status()} ${reponse.request().method()} ${new URL(reponse.url()).pathname}`);
      }
    });
  }

  /** Rend vrai si la diapositive suivante peut s'enchaîner à l'écran laissé par celle-ci. */
  private async tournerUneDiapositive(page: Page, diapositive: Diapositive, enchainee: boolean): Promise<boolean> {
    const mise = this.mises[diapositive.id];
    if (!mise) throw new Error(`${diapositive.id} : aucune mise en scène.`);
    this.verifierLesCles(diapositive, mise);
    const scene = new Scene(page, diapositive.compte ?? this.scenario.compte, diapositive, suffixe);
    const phrases: PhraseNotee[] = [];
    let cartonA: number | null = null;
    let finA = 0;
    let erreur: string | null = null;
    try {
      await this.preparer(scene, mise, enchainee);
      this.erreursDuServeur = [];
      this.adresses = [];
      cartonA = await this.passerLeCarton(scene);
      await this.jouerLesGestes(scene, mise, phrases, cartonA);
      await scene.descendreJusquEnBas();
      finA = Date.now();
      await this.controler(scene, mise);
    } catch (cause) {
      finA = Math.max(finA, Date.now());
      erreur = (cause instanceof Error ? cause.message : String(cause)).replace(/\u001b\[[0-9;]*m/g, '').slice(0, 1500);
      await page.screenshot({ path: join(PRISES, '.echecs', `${diapositive.id}.png`) }).catch(() => undefined);
      // Une connexion à l'écran qui n'a pas abouti : la suivante se reconnecte, au lieu d'échouer à son tour.
      if (diapositive.gestes[0]?.cle === 'connexion') this.compteConnecte = null;
      console.error(`✘ ${diapositive.id} : ${erreur}`);
    }
    this.journal.push({
      id: diapositive.id, statut: erreur ? 'echouee' : 'reussie', erreur, cartonA, dureeMs: cartonA === null ? 0 : finA - cartonA, phrases,
      adresses: [...this.adresses],
    });
    if (!erreur) console.log(`✓ ${diapositive.id} (${Math.round((finA - (cartonA ?? finA)) / 1000)} s)`);
    return erreur === null;
  }

  private verifierLesCles(diapositive: Diapositive, mise: MiseEnScene): void {
    const ecrites = diapositive.gestes.map((geste) => geste.cle);
    expect(Object.keys(mise.gestes), `${diapositive.id} : un geste par clé du scénario, dans l'ordre`).toEqual(ecrites);
  }

  /** Hors champ : session, préalables, et l'écran de départ quand la diapositive ne s'enchaîne pas à la précédente. */
  private async preparer(scene: Scene, mise: MiseEnScene, enchainee: boolean): Promise<void> {
    const { page, diapositive } = scene;
    await retirerLeCarton(page).catch(() => undefined);
    const seConnecteALEcran = diapositive.gestes[0]?.cle === 'connexion';
    let ecranQuitte = false;
    if (seConnecteALEcran) {
      await page.context().clearCookies();
      await page.goto(this.surface === 'web' ? '/connexion' : '/', { waitUntil: 'networkidle' });
      this.ouverte(scene.compte);
    } else if (scene.compte !== this.compteConnecte || Date.now() - this.connecteA > AGE_MAXIMUM_DE_LA_SESSION_MS) {
      const autreCompte = scene.compte !== this.compteConnecte;
      await this.renouvelerLaSession(page, scene.compte);
      // L'application garde l'identité par onglet : un premier écran, hors champ, la lui fait reprendre du serveur.
      if ((autreCompte || !enchainee) && this.surface === 'web') {
        await page.goto('/connexion', { waitUntil: 'networkidle' });
        ecranQuitte = true;
      }
    }
    if (mise.avant) await mise.avant(scene);
    // Un changement de compte a quitté l'écran de la précédente : la diapositive ne s'y enchaîne plus.
    if ((enchainee && !ecranQuitte) || seConnecteALEcran) return;
    if (mise.depart) return mise.depart(scene);
    await page.goto(this.surface === 'web' ? diapositive.ecran.route : '/', { waitUntil: 'networkidle' });
  }

  /** Hors champ, par l'API : le compte filmé reprend une session récente, ou en ouvre une. */
  private async renouvelerLaSession(page: Page, compte: RoleDuFilm): Promise<void> {
    await page.context().addCookies(await temoinsDeSession(compte));
    this.ouverte(compte);
  }

  private ouverte(compte: RoleDuFilm): void {
    this.compteConnecte = compte;
    this.connecteA = Date.now();
  }

  private async passerLeCarton(scene: Scene): Promise<number> {
    const { page, diapositive } = scene;
    const debut = await montrerLeCarton(page, {
      titre: `${diapositive.criteres.join(', ')} — ${diapositive.titre}`, profil: this.nomDuProfil, id: diapositive.id,
    });
    await scene.tenir(DUREE_DU_CARTON_MS);
    await retirerLeCarton(page);
    await scene.tenir(TENUE_DU_TITRE_MS);
    return debut;
  }

  /** La voix commence, le geste la suit d'une demi-seconde, et son résultat reste à l'écran après les deux. */
  private async jouerLesGestes(scene: Scene, mise: MiseEnScene, phrases: PhraseNotee[], cartonA: number): Promise<void> {
    const attendu = this.surface === 'web' ? scene.diapositive.ecran.titre : undefined;
    let titreVu = attendu === undefined;
    const regarderLeTitre = async (): Promise<void> => {
      titreVu ||= attendu !== undefined && await scene.titre(attendu).first().isVisible();
    };
    await regarderLeTitre();
    for (const { cle, narration } of scene.diapositive.gestes) {
      const geste = mise.gestes[cle]!;
      const dureeMs = REPETITION ? 0 : dureeDeLaPhrase(narration);
      const debut = Date.now();
      phrases.push({ cle, texte: narration, debutMs: debut - cartonA, dureeMs });
      await scene.tenir(AMORCE_DE_LA_VOIX_MS);
      await test.step(`${scene.diapositive.id} ${cle}`, () => geste(scene));
      await scene.tenir(Math.max(TENUE_APRES_UN_GESTE_MS, debut + dureeMs + 400 - Date.now()));
      await regarderLeTitre();
    }
    await scene.tenir(TENUE_FINALE_MS - TENUE_APRES_UN_GESTE_MS);
    expect(titreVu, `l'écran « ${attendu} » a été montré`).toBe(true);
  }

  /** Hors champ, après la dernière image : ce que le film affirme doit aussi être vrai. */
  private async controler(scene: Scene, mise: MiseEnScene): Promise<void> {
    const { page, diapositive } = scene;
    await retirerLePointeur(page);
    await verifierAucuneValeurBrute(page, diapositive.id);
    await verifierLAccessibilite(page, diapositive.id, { sansPageAnnexe: true });
    const debordement = await page.evaluate(() => document.documentElement.scrollWidth - document.documentElement.clientWidth);
    expect(debordement, 'aucun débordement horizontal').toBeLessThanOrEqual(1);
    const admises = mise.reponsesAdmises ?? [];
    expect(this.erreursDuServeur.filter((une) => !admises.some((admise) => admise.test(une))), 'aucune erreur du serveur').toEqual([]);
    expect(this.surface === 'web' ? this.adresses.filter((adresse) => adresse === '/') : [], 'jamais la vitrine').toEqual([]);
    if (mise.apres) await mise.apres(scene);
  }

  private async ranger(page: Page): Promise<void> {
    const dossier = join(PRISES, `${EXECUTION}-${this.scenario.profil.replace(/\s+/g, '-')}-${this.surface}`);
    if (REPETITION) return;
    mkdirSync(dossier, { recursive: true });
    await page.video()?.saveAs(join(dossier, 'video.webm'));
    await page.video()?.delete();
    writeFileSync(join(dossier, 'journal.json'), `${JSON.stringify({
      execution: EXECUTION, profil: this.scenario.profil, surface: this.surface, diapositives: this.journal,
    }, null, 2)}\n`, 'utf8');
  }
}
