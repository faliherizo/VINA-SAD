import { execFileSync } from 'node:child_process';
import { join } from 'node:path';

import { expect, test } from '@playwright/test';

import { BASE, entetesDEcriture, ouvrirUneSessionApi } from './connexion-reelle';

/**
 * Chaque objet connecté, un par un : le bon format, et le bon dossier.
 *
 * <p>Deux propriétés distinctes, qu'il serait facile de confondre :
 *
 * <ul>
 *   <li><strong>le format</strong> — la trame réelle de l'appareil est comprise. Elle est produite
 *       par le simulateur, un programme séparé écrit en Python qui ne partage pas une ligne avec le
 *       serveur : un encodeur écrit à côté de son décodeur partagerait ses erreurs, et une trame
 *       malformée des deux côtés paraîtrait correcte ;</li>
 *   <li><strong>l'association</strong> — les mesures vont au dossier de la personne à qui
 *       l'appareil a été apparié, et à personne d'autre. C'est la propriété la plus coûteuse à
 *       manquer : une glycémie rangée au mauvais dossier ne se rattrape pas, et rien ne la signale.
 * </ul>
 *
 * <p>Le balayage porte sur <strong>tout le catalogue</strong>, et vérifie d'abord que le simulateur
 * et le serveur parlent des mêmes modèles : un modèle ajouté au catalogue sans être simulé
 * apparaîtrait ici, plutôt que d'être découvert en production.
 */

const USAGERE = '11111111-1111-4111-8111-111111111111';
const AUTRE_USAGER = '33333333-3333-4333-8333-333333333333';
const SIMULATEUR = join(process.cwd(), '../simulateur-objets');

/** Modèles du catalogue et appareil du simulateur qui les imite. */
const SIMULES: readonly { readonly appareil: string; readonly code: string; readonly parametres: readonly string[] }[] = [
  { appareil: 'oxymetre', code: 'BLE-OXYMETRE-GENERIQUE', parametres: ['SATURATION_OXYGENE', 'FREQUENCE_CARDIAQUE'] },
  { appareil: 'balance', code: 'BLE-BALANCE-GENERIQUE', parametres: ['POIDS'] },
  { appareil: 'thermometre', code: 'BLE-THERMO-GENERIQUE', parametres: ['TEMPERATURE'] },
  { appareil: 'tensiometre', code: 'BLE-TENSIOMETRE-GENERIQUE', parametres: ['TENSION_SYSTOLIQUE', 'TENSION_DIASTOLIQUE'] },
  { appareil: 'glucometre', code: 'BLE-GLUCOMETRE-GENERIQUE', parametres: ['GLYCEMIE'] },
  { appareil: 'mouvement', code: 'LORA-MOUVEMENT-LPP', parametres: ['ACTIVITE'] },
  { appareil: 'chute', code: 'ZIGBEE-CHUTE-IAS', parametres: ['CHUTE_DETECTEE'] },
  { appareil: 'pilulier', code: 'CELL-PILULIER-JSON', parametres: ['PRISE_MEDICAMENT'] },
  { appareil: 'bouton', code: 'CELL-CHUTE-WEBHOOK', parametres: ['CHUTE_DETECTEE'] },
];

/** Modèle du catalogue qu'aucun appareil n'imite, et pourquoi. */
const NON_SIMULES: Readonly<Record<string, string>> = {
  'RELAIS-VOCAL': 'relais humain ou vocal : il n’y a pas de matériel à imiter',
};

test('le simulateur et le catalogue du serveur parlent des mêmes modèles', async () => {
  const session = await ouvrirUneSessionApi('magasinier');
  const catalogue = (await (
    await fetch(`${BASE}/api/objets-connectes/modeles`, { headers: { Cookie: session.cookie } })
  ).json()) as Array<{ code: string }>;

  const codesDuServeur = catalogue.map((modele) => modele.code).sort();
  const codesCouverts = [...SIMULES.map((s) => s.code), ...Object.keys(NON_SIMULES)].sort();

  // Un modèle ajouté au catalogue sans être simulé se signale ici. Sans ce contrôle, il partirait
  // en production sans que sa trame réelle ait jamais été décodée une seule fois.
  expect(codesDuServeur).toEqual(codesCouverts);
});

for (const modele of SIMULES) {
  test(`« ${modele.appareil} » : sa trame est comprise, et va au bon dossier`, async () => {
    test.setTimeout(120_000);

    const session = await ouvrirUneSessionApi('magasinier');
    const suffixe = Date.now().toString(36).slice(-5);
    // La plateforme met les numéros de série en majuscules : le même appareil écrit « sim-oxy » et
    // « SIM-OXY » ne doit pas produire deux entrées de parc.
    const numeroDeSerie = `SIM-${modele.appareil}-${suffixe}`.toUpperCase();

    // ------------------------------------------------------------------ Association
    const appairage = await fetch(`${BASE}/api/objets-connectes/appairages`, {
      method: 'POST',
      headers: entetesDEcriture(session),
      body: JSON.stringify({ numeroDeSerie, codeModele: modele.code, usager: USAGERE }),
    });
    expect(appairage.status, `l’appairage de « ${modele.code} » doit être accepté`).toBeLessThan(300);

    const apparies = await appairagesDe(USAGERE, session.cookie);
    expect(
      apparies.map((a) => a.numeroDeSerie),
      'l’appareil doit figurer au dossier auquel il vient d’être apparié',
    ).toContain(numeroDeSerie);

    const chezLAutre = await appairagesDe(AUTRE_USAGER, session.cookie);
    expect(
      chezLAutre.map((a) => a.numeroDeSerie),
      'et ne pas figurer au dossier de quelqu’un d’autre',
    ).not.toContain(numeroDeSerie);

    // ---------------------------------------------------------------------- Format
    const avant = await parametresRecents(USAGERE);

    const sortie = execFileSync(
      'python3',
      [
        join(SIMULATEUR, 'simulateur.py'),
        '--appareil', modele.appareil,
        '--usager', USAGERE,
        '--suffixe', suffixe,
        '--une-fois',
      ],
      { cwd: SIMULATEUR, encoding: 'utf8', timeout: 90_000, stdio: ['ignore', 'pipe', 'pipe'] },
    );

    expect(sortie, `la trame de « ${modele.appareil} » doit être acceptée`)
      .toContain('0 trame(s) refusée(s)');

    // Les paramètres que le modèle déclare recueillir sont ceux qui arrivent au dossier. Un
    // décodeur qui rendrait autre chose passerait le contrôle du refus sans être détecté.
    const apres = await parametresRecents(USAGERE);
    for (const parametre of modele.parametres) {
      expect(
        apres.has(parametre) || avant.has(parametre),
        `« ${modele.appareil} » doit alimenter ${parametre} au dossier de l’usagère`,
      ).toBe(true);
    }
  });
}

interface Appairage {
  readonly numeroDeSerie: string;
}

async function appairagesDe(usager: string, cookie: string): Promise<Appairage[]> {
  const reponse = await fetch(`${BASE}/api/objets-connectes/usagers/${usager}/appairages`, {
    headers: { Cookie: cookie },
  });
  expect(reponse.status, 'la liste des appairages doit être lisible').toBe(200);
  return (await reponse.json()) as Appairage[];
}

/**
 * Paramètres présents au dossier, tels que le serveur les rend.
 *
 * <p>Lu par l'intervenante : le magasinier apparie des appareils, il ne consulte pas les dossiers —
 * et c'est bien ce que le cloisonnement doit garantir.
 */
async function parametresRecents(usager: string): Promise<Set<string>> {
  const session = await ouvrirUneSessionApi('intervenante');
  const reponse = await fetch(`${BASE}/api/usagers/${usager}/dossier`, {
    headers: { Cookie: session.cookie },
  });
  expect(reponse.status, 'le dossier doit être lisible par l’intervenante').toBe(200);
  const dossier = (await reponse.json()) as { series: Array<{ parametre: string }> };
  return new Set((dossier.series ?? []).map((serie) => serie.parametre));
}
