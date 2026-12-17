import { execFileSync } from 'node:child_process';

import { Browser, Page, chromium, expect } from '@playwright/test';

import { temoinsDeSession } from '../moteur/coulisses';
import { FILM_BASE } from '../moteur/scene';

/**
 * L'infirmière à son poste, hors champ, pendant que le film montre le téléphone de la personne (US-633, US-654) : un
 * vrai navigateur, une caméra et un micro simulés par Chrome, la vraie page du dossier et son bouton « Appel vidéo ».
 * Le téléphone reçoit donc un appel réel, passé par le serveur média de la pile, et y voit l'image de l'infirmière.
 */

const MEDIA_SIMULE = ['--use-fake-device-for-media-stream', '--use-fake-ui-for-media-stream', '--autoplay-policy=no-user-gesture-required'];
const EN_DIRECT = { timeout: 30_000 } as const;

export class InfirmiereAuPoste {
  private constructor(private readonly navigateur: Browser, private readonly page: Page) {}

  static async ouvrir(): Promise<InfirmiereAuPoste> {
    const navigateur = await chromium.launch({ channel: 'chrome', args: MEDIA_SIMULE });
    const contexte = await navigateur.newContext({ baseURL: FILM_BASE, permissions: ['camera', 'microphone'] });
    await contexte.addCookies(await temoinsDeSession('intervenante'));
    const page = await contexte.newPage();
    // L'application garde l'identité par onglet : un premier écran la lui fait reprendre du serveur (comme tournage.ts).
    await page.goto('/connexion', { waitUntil: 'networkidle' });
    return new InfirmiereAuPoste(navigateur, page);
  }

  /** Depuis le dossier, nature choisie : rend l'identifiant de l'appel que le serveur a ouvert. */
  async appelerEnVideo(usager: string, nature: string): Promise<string> {
    await this.page.goto(`/usagers/${usager}/notes-et-formulaires`, { waitUntil: 'domcontentloaded' });
    const choix = this.page.getByLabel("Nature de l'appel");
    await expect(choix).toBeVisible(EN_DIRECT);
    await choix.selectOption({ label: nature });
    const ouverture = this.page.waitForResponse((r) => r.request().method() === 'POST' && /\/api\/appels$/.test(new URL(r.url()).pathname));
    await this.page.getByRole('button', { name: 'Appel vidéo' }).click();
    const reponse = await ouverture;
    expect(reponse.status(), 'ouverture de l’appel').toBeLessThan(300);
    await expect(this.page.getByRole('region', { name: 'Appel en cours' })).toBeVisible(EN_DIRECT);
    return ((await reponse.json()) as { appel: { identifiant: string } }).appel.identifiant;
  }

  /** L'image de la personne est arrivée au poste : le média circule dans les deux sens. */
  async attendreLaPersonne(): Promise<void> {
    await expect.poll(() => this.page.locator('.appel__scene video').count(), { timeout: 45_000 }).toBeGreaterThan(0);
  }

  async attendreLaFin(): Promise<void> {
    await expect(this.page.getByRole('region', { name: 'Appel en cours' })).toHaveCount(0, EN_DIRECT);
  }

  async fermer(): Promise<void> {
    await this.navigateur.close();
  }
}

/**
 * Les ponts du téléphone vers le serveur média de la pile de tournage, lus dans ses ports publiés : la signalisation
 * (7880 dans le conteneur), au même port que l'adresse donnée par l'API, et le repli TCP (7981), annoncé sur 127.0.0.1.
 */
export function pontsDuServeurMedia(conteneur = 'telesoin-tournage-media-1'): Record<string, string> {
  const publie = (interne: string): string => {
    const ligne = execFileSync('docker', ['port', conteneur, interne]).toString().trim().split('\n')[0] ?? '';
    const port = /:(\d+)$/.exec(ligne)?.[1];
    if (!port) throw new Error(`${conteneur} : port ${interne} non publié.`);
    return port;
  };
  const signalisation = publie('7880/tcp');
  return { [signalisation]: signalisation, '7981': publie('7981/tcp') };
}
