import { execFile, execFileSync, spawn } from 'node:child_process';
import { homedir } from 'node:os';
import { join } from 'node:path';
import { promisify } from 'node:util';

import { LecteurDEcran } from './lecteur-d-ecran';
import { Relais, ouvrirLeRelais } from './relais-du-telephone';

/**
 * Le téléphone Android filmé (US-654) : l'application installée, pilotée au doigt par `adb`, comme une personne la
 * touche. L'écran se lit dans l'arbre d'accessibilité, celui que lit aussi TalkBack : un élément sans libellé ne se
 * trouve pas. Aucun geste n'est accéléré.
 */

const ADB = process.env['ADB'] ?? join(process.env['ANDROID_HOME'] ?? join(homedir(), 'Library/Android/sdk'), 'platform-tools/adb');
const PAQUET = 'ca.vinaitsolution.telesoin';
const PILE = process.env['OVH_BASE'] ?? 'http://localhost:14400';
/** Port que l'application installée appelle (`EXPO_PUBLIC_RACINE_API`). */
const PORT_DE_LA_PILE = new URL(PILE).port || '80';
const DELAI_MS = 30_000;
const FICHIER_VIDEO = '/sdcard/film-telesoin.mp4';
/** Part de la hauteur où un élément se lit sans être sous l'en-tête ni sous la barre d'onglets. */
const ZONE_LISIBLE = { haut: 0.1, bas: 0.84 } as const;
const DUREE_DU_DEFILEMENT_MS = 700;

const executer = promisify(execFile);

export interface Element {
  readonly libelle: string;
  /** Le texte affiché, quand un intitulé dit autre chose : le contenu d'un champ. */
  readonly texte: string;
  readonly classe: string;
  readonly coche: boolean;
  readonly gauche: number; readonly haut: number; readonly droite: number; readonly bas: number;
}

const ENTITES: Readonly<Record<string, string>> = { amp: '&', lt: '<', gt: '>', quot: '"', apos: "'" };
const enClair = (texte: string): string => texte
  .replace(/&#(\d+);/g, (_, code: string) => String.fromCodePoint(Number(code)))
  .replace(/&(amp|lt|gt|quot|apos);/g, (_, nom: string) => ENTITES[nom]!);

/** Les éléments libellés de l'arbre d'accessibilité, dans l'ordre de l'écran. */
export function lireLesElements(releve: string): readonly Element[] {
  return [...releve.matchAll(/<[\w.]+ [^>]*bounds=[^>]*>/g)].flatMap(([noeud]) => {
    const attribut = (nom: string): string => enClair(new RegExp(` ${nom}="([^"]*)"`).exec(noeud)?.[1] ?? '');
    const bornes = /\[(-?\d+),(-?\d+)\]\[(-?\d+),(-?\d+)\]/.exec(attribut('bounds'));
    const texte = attribut('text');
    const libelle = attribut('content-desc') || texte;
    if (!bornes || !libelle) return [];
    const [gauche, haut, droite, bas] = bornes.slice(1).map(Number) as [number, number, number, number];
    return [{ libelle, texte, classe: attribut('class'), coche: attribut('checked') === 'true', gauche, haut, droite, bas }];
  });
}

const repond = (motif: RegExp) => ({ libelle, texte }: Element): boolean => motif.test(libelle) || motif.test(texte);

export const patienter = (ms: number): Promise<void> => new Promise((fin) => setTimeout(fin, ms));

export class Appareil {
  private taille = { largeur: 0, hauteur: 0 };
  private lecteur: LecteurDEcran | null = null;
  private relais: Relais | null = null;

  private async adb(...args: string[]): Promise<string> {
    return (await executer(ADB, args, { maxBuffer: 32 * 1024 * 1024 })).stdout;
  }

  private coque(...args: string[]): Promise<string> {
    return this.adb('shell', ...args);
  }

  /** Hors champ : le téléphone joint la pile de tournage, et un cercle suit le doigt à l'écran. */
  async preparer(): Promise<void> {
    const [, largeur, hauteur] = /(\d+)x(\d+)/.exec((await this.coque('wm', 'size')).trim().split('\n').at(-1)!)!;
    this.taille = { largeur: Number(largeur), hauteur: Number(hauteur) };
    this.lecteur = await LecteurDEcran.demarrer(ADB);
    this.relais = await ouvrirLeRelais(PILE);
    await this.retablirLeReseau();
    await this.coque('settings', 'put', 'system', 'show_touches', '1');
    await this.coque('settings', 'put', 'system', 'time_12_24', '24');
    // Le correcteur anglais du téléphone simulé soulignerait le français en rouge.
    await this.coque('settings', 'put', 'secure', 'spell_checker_enabled', '0');
  }

  /** Après le tournage : le réseau rétabli, le relais fermé, les ponts du serveur média retirés. */
  async rendre(): Promise<void> {
    await this.retablirLeReseau();
    for (const port of this.portsDuMedia) {
      await this.adb('reverse', '--remove', `tcp:${port}`).catch(() => undefined);
    }
    this.relais?.fermer();
  }

  private readonly portsDuMedia = new Set<string>();

  /**
   * Ponts TCP du téléphone vers le serveur média du poste (port du téléphone → port du poste) : l'API donne au
   * téléphone l'adresse « localhost » de la signalisation, et le serveur annonce son repli TCP sur 127.0.0.1, deux
   * adresses que seul un pont fait aboutir au poste. L'UDP ne passe pas par un pont : le média prend le repli TCP.
   */
  async joindreLeServeurMedia(ponts: Readonly<Record<string, string>>): Promise<void> {
    for (const [surLeTelephone, surLePoste] of Object.entries(ponts)) {
      await this.adb('reverse', `tcp:${surLeTelephone}`, `tcp:${surLePoste}`);
      this.portsDuMedia.add(surLeTelephone);
    }
  }

  async relancer(): Promise<void> {
    await this.coque('am', 'force-stop', PAQUET);
    await this.coque('monkey', '-p', PAQUET, '-c', 'android.intent.category.LAUNCHER', '1');
  }

  /** Hors champ : l'application telle qu'au premier jour, permissions accordées. */
  async remettreANeuf(): Promise<void> {
    await this.coque('pm', 'clear', PAQUET);
    // Comme sur un téléphone québécois : l'application suit la langue de l'appareil pour la remise de l'invitation.
    await this.coque('cmd', 'locale', 'set-app-locales', PAQUET, '--locales', 'fr-CA');
    for (const permission of ['POST_NOTIFICATIONS', 'CAMERA', 'RECORD_AUDIO', 'ACCESS_FINE_LOCATION', 'ACCESS_COARSE_LOCATION']) {
      await this.coque('pm', 'grant', PAQUET, `android.permission.${permission}`).catch(() => undefined);
    }
    await this.relancer();
  }

  /** Le mode avion, et le pont vers la pile retiré : plus rien ne passe. */
  async couperLeReseau(): Promise<void> {
    await this.coque('cmd', 'connectivity', 'airplane-mode', 'enable');
    await this.adb('reverse', '--remove', `tcp:${PORT_DE_LA_PILE}`).catch(() => undefined);
    this.relais?.rompre();
  }

  async retablirLeReseau(): Promise<void> {
    await this.adb('reverse', `tcp:${PORT_DE_LA_PILE}`, `tcp:${this.relais!.port}`);
    await this.coque('cmd', 'connectivity', 'airplane-mode', 'disable');
  }

  async elements(): Promise<readonly Element[]> {
    return lireLesElements(await this.lecteur!.arbre());
  }

  async chercher(libelle: RegExp, rang = 0): Promise<Element | undefined> {
    return (await this.elements()).filter(repond(libelle)).at(rang);
  }

  async attendre(libelle: RegExp, delaiMs = DELAI_MS): Promise<Element> {
    const limite = Date.now() + delaiMs;
    let vus: readonly Element[] = [];
    do {
      vus = await this.elements();
      const trouve = vus.find(repond(libelle));
      if (trouve) return trouve;
      await patienter(400);
    } while (Date.now() < limite);
    throw new Error(`Téléphone : « ${libelle.source} » absent. À l'écran : ${vus.map((un) => un.libelle).join(' | ').slice(0, 900)}`);
  }

  /** Fait défiler du doigt jusqu'à ce que l'élément se lise en entier, hors de la barre d'onglets. */
  async amener(libelle: RegExp, { sens = 'bas', rang = 0, pas = 25 }: { sens?: 'bas' | 'haut'; rang?: number; pas?: number } = {}): Promise<Element> {
    for (let essai = 0; essai < pas; essai += 1) {
      const trouve = await this.chercher(libelle, rang);
      if (trouve && this.estLisible(trouve)) return trouve;
      await this.defiler(trouve ? this.versLeCentre(trouve) : sens === 'bas' ? 0.45 : -0.45);
    }
    throw new Error(`Téléphone : « ${libelle.source} » introuvable en faisant défiler l'écran.`);
  }

  private estLisible({ haut, bas }: Element): boolean {
    const { hauteur } = this.taille;
    const milieu = (haut + bas) / 2;
    return milieu > hauteur * ZONE_LISIBLE.haut && milieu < hauteur * ZONE_LISIBLE.bas;
  }

  private versLeCentre({ haut, bas }: Element): number {
    const ecart = (haut + bas) / 2 / this.taille.hauteur - 0.5;
    return Math.max(-0.45, Math.min(0.45, ecart));
  }

  /** Une part de la hauteur de l'écran, vers le bas si elle est positive; le doigt s'arrête avant de se lever : pas d'élan. */
  async defiler(part: number): Promise<void> {
    const { largeur, hauteur } = this.taille;
    const x = largeur * 0.97;
    await this.lecteur!.glisser([{ x, y: hauteur * (0.5 + part / 2) }, { x, y: hauteur * (0.5 - part / 2) }], DUREE_DU_DEFILEMENT_MS, 120);
    await patienter(250);
  }

  async toucher({ gauche, droite, haut, bas }: Element): Promise<void> {
    await this.lecteur!.toucher({ x: (gauche + droite) / 2, y: (haut + bas) / 2 });
    await patienter(500);
  }

  /** Une signature au doigt, en va-et-vient dans l'élément. */
  async tracer({ gauche, droite, haut, bas }: Element): Promise<void> {
    const trait = [[0.15, 0.6], [0.28, 0.25], [0.4, 0.7], [0.52, 0.3], [0.64, 0.7], [0.76, 0.35], [0.86, 0.55]] as const;
    await this.lecteur!.glisser(trait.map(([x, y]) => ({ x: gauche + (droite - gauche) * x, y: haut + (bas - haut) * y })), 2400);
  }

  /** Le clavier du téléphone n'écrit par `adb` que l'alphabet sans accent : le scénario choisit ses mots ainsi. */
  async ecrire(texte: string): Promise<void> {
    if (!/^[\x20-\x7e]+$/.test(texte)) throw new Error(`« ${texte} » : texte sans accent attendu.`);
    for (const mot of texte.split(/(?<= )/)) await this.coque('input', 'text', `'${mot.replaceAll(' ', '%s').replaceAll("'", "'\\''")}'`);
  }

  async fermerLeClavier(): Promise<void> {
    if (/mInputShown=true/.test(await this.coque('dumpsys', 'input_method'))) await this.coque('input', 'keyevent', 'KEYCODE_BACK');
    await patienter(500);
  }

  /** Commence l'enregistrement; rend l'heure du poste à la première image et de quoi l'arrêter. */
  async filmer(cible: string): Promise<{ readonly debut: number; readonly arreter: () => Promise<void> }> {
    await this.coque('rm', '-f', FICHIER_VIDEO);
    const enregistreur = spawn(ADB, ['shell', 'screenrecord', '--bit-rate', '8000000', '--time-limit', '180', FICHIER_VIDEO], { stdio: 'ignore' });
    const fini = new Promise<void>((fin) => enregistreur.once('exit', () => fin()));
    const limite = Date.now() + 15_000;
    while (!/^[1-9]/.test((await this.coque('stat', '-c', '%s', FICHIER_VIDEO).catch(() => '')).trim())) {
      if (Date.now() > limite) throw new Error("L'enregistrement de l'écran ne démarre pas.");
      await patienter(50);
    }
    return {
      debut: Date.now(),
      arreter: async () => {
        await this.coque('pkill', '-INT', 'screenrecord').catch(() => undefined);
        await fini;
        await this.adb('pull', FICHIER_VIDEO, cible);
      },
    };
  }

  photographier(cible: string): void {
    execFileSync('sh', ['-c', '"$1" exec-out screencap -p > "$2"', 'sh', ADB, cible]);
  }
}
