import { expect, test } from '@playwright/test';

import { bancDisponible, emettreParLeBanc, IMAGE_DU_BANC, numeroDeSerieDuBanc } from './banc-objets';
import { BASE, entetesDEcriture, ouvrirUneSessionApi, SessionApi } from './connexion-reelle';

/**
 * Chaque objet connecté, un par un : le bon format, et le bon dossier.
 *
 * <p>Deux propriétés distinctes, qu'il serait facile de confondre :
 *
 * <ul>
 *   <li><strong>le format</strong> — la trame réelle de l'appareil est comprise. Elle est produite
 *       par VINA Banc d'objets connectés, un produit séparé écrit en Python qui ne partage pas une ligne avec le
 *       serveur : un encodeur écrit à côté de son décodeur partagerait ses erreurs, et une trame
 *       malformée des deux côtés paraîtrait correcte ;</li>
 *   <li><strong>l'association</strong> — les mesures vont au dossier de la personne à qui
 *       l'appareil a été apparié, et à personne d'autre. C'est la propriété la plus coûteuse à
 *       manquer : une glycémie rangée au mauvais dossier ne se rattrape pas, et rien ne la signale.
 * </ul>
 *
 * <p>Le balayage porte sur <strong>tout le catalogue</strong>, et vérifie d'abord que le banc
 * et le serveur parlent des mêmes modèles : un modèle ajouté au catalogue sans être simulé
 * apparaîtrait ici, plutôt que d'être découvert en production.
 */

const USAGERE = '11111111-1111-4111-8111-111111111111';
const AUTRE_USAGER = '33333333-3333-4333-8333-333333333333';
const BANC_ABSENT = `VINA Banc d'objets connectés absent : image ${IMAGE_DU_BANC} à construire`;

/** Modèles du catalogue et appareil du banc qui les imite. */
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

test('le banc et le catalogue du serveur parlent des mêmes modèles', async () => {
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

/**
 * Ce que le banc a laissé au dossier, une fois pour tout le catalogue.
 *
 * <p>Une seule session par compte, et une seule exécution du banc : le serveur freine les ouvertures de session par
 * identifiant (dix par quart d'heure) et par adresse (trente par cinq minutes — tous les essais arrivent par le même
 * relais). Une session par appareil, et par compte, ferait échouer la suite sur ce frein, non sur ce qu'elle éprouve.
 */
interface Emission {
  readonly suffixe: string;
  readonly magasinier: SessionApi;
  readonly appairages: ReadonlyMap<string, number>;
  readonly intervenante: SessionApi;
  readonly avant: ReadonlySet<string>;
}

let emission: Promise<Emission> | undefined;

async function emettreToutLeCatalogue(): Promise<Emission> {
  const magasinier = await ouvrirUneSessionApi('magasinier');
  const intervenante = await ouvrirUneSessionApi('intervenante');
  const suffixe = Date.now().toString(36).slice(-5);
  // L'essai apparie chaque appareil sous le nom que le banc lui donnera : le banc, qui apparie à son tour, reçoit
  // « déjà apparié » et passe; une erreur d'appairage reste ainsi attribuée à l'essai, appareil par appareil.
  const appairages = new Map<string, number>();
  for (const modele of SIMULES) {
    const reponse = await fetch(`${BASE}/api/objets-connectes/appairages`, {
      method: 'POST',
      headers: entetesDEcriture(magasinier),
      body: JSON.stringify({
        numeroDeSerie: numeroDeSerieDuBanc(modele.appareil, suffixe),
        codeModele: modele.code,
        usager: USAGERE,
      }),
    });
    appairages.set(modele.appareil, reponse.status);
  }
  const avant = await parametresRecents(USAGERE, intervenante);
  // Une trame refusée, de n'importe quel appareil, fait sortir le banc en erreur, et la suite avec lui.
  emettreParLeBanc(['--tout', '--usager', USAGERE, '--suffixe', suffixe, '--cycles', '1'], 180_000);
  return { suffixe, magasinier, appairages, intervenante, avant };
}

for (const modele of SIMULES) {
  test(`« ${modele.appareil} » : sa trame est comprise, et va au bon dossier`, async () => {
    test.skip(!bancDisponible(), BANC_ABSENT);
    test.setTimeout(240_000);

    emission ??= emettreToutLeCatalogue();
    const { suffixe, magasinier, appairages, intervenante, avant } = await emission;
    // La plateforme met les numéros de série en majuscules : le même appareil écrit « vbo-oxy » et
    // « VBO-OXY » ne doit pas produire deux entrées de parc.
    const numeroDeSerie = numeroDeSerieDuBanc(modele.appareil, suffixe);

    // ------------------------------------------------------------------ Association
    expect(appairages.get(modele.appareil), `l’appairage de « ${modele.code} » doit être accepté`).toBeLessThan(300);

    const apparies = await appairagesDe(USAGERE, magasinier.cookie);
    expect(
      apparies.map((a) => a.numeroDeSerie),
      'l’appareil doit figurer au dossier auquel il a été apparié',
    ).toContain(numeroDeSerie);

    const chezLAutre = await appairagesDe(AUTRE_USAGER, magasinier.cookie);
    expect(
      chezLAutre.map((a) => a.numeroDeSerie),
      'et ne pas figurer au dossier de quelqu’un d’autre',
    ).not.toContain(numeroDeSerie);

    // ---------------------------------------------------------------------- Format
    // Les paramètres que le modèle déclare recueillir sont ceux qui arrivent au dossier. Un
    // décodeur qui rendrait autre chose passerait le contrôle du refus sans être détecté.
    // Relu jusqu'à ce qu'il paraisse : le dossier se lit après coup, il n'est pas la réponse au dépôt.
    for (const parametre of modele.parametres) {
      await expect
        .poll(async () => avant.has(parametre) || (await parametresRecents(USAGERE, intervenante)).has(parametre), {
          message: `« ${modele.appareil} » doit alimenter ${parametre} au dossier de l’usagère`,
          timeout: 30_000,
        })
        .toBe(true);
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
async function parametresRecents(usager: string, session: SessionApi): Promise<Set<string>> {
  const reponse = await fetch(`${BASE}/api/usagers/${usager}/dossier`, {
    headers: { Cookie: session.cookie },
  });
  expect(reponse.status, 'le dossier doit être lisible par l’intervenante').toBe(200);
  const dossier = (await reponse.json()) as { series: Array<{ parametre: string }> };
  return new Set((dossier.series ?? []).map((serie) => serie.parametre));
}
