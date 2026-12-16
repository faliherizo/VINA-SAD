import { execFile, spawn } from 'node:child_process';
import { promisify } from 'node:util';

/**
 * Le lecteur d'écran et le doigt du téléphone filmé : le serveur UiAutomator2 d'Appium, qui reste en marche sur
 * l'appareil. « uiautomator dump » redémarre à chaque lecture — neuf secondes sur un poste chargé, un film illisible.
 */

const SERVEUR = 'io.appium.uiautomator2.server';
const LANCEUR = `${SERVEUR}.test/androidx.test.runner.AndroidJUnitRunner`;
const PORT = 6790;
const ADRESSE = `http://127.0.0.1:${PORT}`;
const DELAI_DE_DEMARRAGE_MS = 90_000;
const PAS_DU_GESTE_MS = 40;
const ESSAIS_DE_LECTURE = 6;

export interface Point { readonly x: number; readonly y: number }

const patienter = (ms: number): Promise<void> => new Promise((fin) => setTimeout(fin, ms));

export class LecteurDEcran {
  private constructor(private readonly session: string) {}

  static async demarrer(adb: string): Promise<LecteurDEcran> {
    const executer = promisify(execFile);
    const { stdout } = await executer(adb, ['shell', 'pm', 'list', 'instrumentation']);
    if (!stdout.includes(LANCEUR)) throw new Error('Lecteur absent du téléphone : installer les APK de appium-uiautomator2-server (README § 4.3).');
    await executer(adb, ['forward', `tcp:${PORT}`, `tcp:${PORT}`]);
    if (!(await LecteurDEcran.repond())) {
      spawn(adb, ['shell', 'am', 'instrument', '-w', '-e', 'disableAnalytics', 'true', LANCEUR], { stdio: 'ignore', detached: true }).unref();
    }
    const limite = Date.now() + DELAI_DE_DEMARRAGE_MS;
    while (!(await LecteurDEcran.repond())) {
      if (Date.now() > limite) throw new Error("Le lecteur d'écran du téléphone ne démarre pas.");
      await patienter(500);
    }
    const { sessionId } = await appeler<{ sessionId: string }>('/session', { capabilities: { alwaysMatch: {} } });
    const lecteur = new LecteurDEcran(sessionId);
    // Un film ne s'arrête pas quand l'écran bouge : on lit ce qui s'affiche, sans attendre l'immobilité.
    await appeler(`/session/${sessionId}/appium/settings`, { settings: { waitForIdleTimeout: 0, waitForSelectorTimeout: 0 } });
    return lecteur;
  }

  private static async repond(): Promise<boolean> {
    return fetch(`${ADRESSE}/status`, { signal: AbortSignal.timeout(3000) }).then((reponse) => reponse.ok, () => false);
  }

  /** L'arbre d'accessibilité de ce qui est affiché; une application qui démarre n'en a pas encore, on le redemande. */
  async arbre(): Promise<string> {
    for (let essai = 1; ; essai += 1) {
      try {
        return await appeler<string>(`/session/${this.session}/source`);
      } catch (cause) {
        if (essai === ESSAIS_DE_LECTURE) throw cause;
        await patienter(300);
      }
    }
  }

  async toucher(point: Point): Promise<void> {
    await this.glisser([point], 120);
  }

  /** Le doigt se pose au premier point, passe par les autres et se lève; la durée est celle du geste entier. */
  async glisser([depart, ...suite]: readonly Point[], dureeMs: number, tenueMs = 0): Promise<void> {
    const parTrait = Math.max(1, Math.round(dureeMs / Math.max(1, suite.length) / PAS_DU_GESTE_MS));
    let ici = depart!;
    const deplacements = suite.flatMap((but) => {
      const de = ici;
      ici = but;
      return Array.from({ length: parTrait }, (_, rang) => ({
        type: 'pointerMove', duration: PAS_DU_GESTE_MS, origin: 'viewport',
        x: Math.round(de.x + ((but.x - de.x) * (rang + 1)) / parTrait), y: Math.round(de.y + ((but.y - de.y) * (rang + 1)) / parTrait),
      }));
    });
    await appeler(`/session/${this.session}/actions`, { actions: [{ type: 'pointer', id: 'doigt', parameters: { pointerType: 'touch' }, actions: [
      { type: 'pointerMove', duration: 0, origin: 'viewport', x: Math.round(depart!.x), y: Math.round(depart!.y) },
      { type: 'pointerDown', button: 0 },
      ...(suite.length === 0 ? [{ type: 'pause', duration: dureeMs }] : deplacements),
      ...(tenueMs > 0 ? [{ type: 'pause', duration: tenueMs }] : []),
      { type: 'pointerUp', button: 0 },
    ] }] });
  }
}

async function appeler<T = unknown>(chemin: string, corps?: unknown): Promise<T> {
  const reponse = await fetch(`${ADRESSE}${chemin}`, {
    method: corps === undefined ? 'GET' : 'POST', headers: { 'content-type': 'application/json' }, signal: AbortSignal.timeout(60_000),
    ...(corps === undefined ? {} : { body: JSON.stringify(corps) }),
  });
  const { value } = (await reponse.json()) as { value: T & { error?: string; message?: string } };
  if (!reponse.ok) throw new Error(`Lecteur d'écran, ${chemin.split('/').at(-1)} : ${value.error} ${value.message}`.slice(0, 400));
  return value;
}
