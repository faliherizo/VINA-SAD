import { aujourdhui } from './dates';
import { ecrireParLApi } from './ecriture';
import { INTERVENANTE, lire } from './planification';
import { Scene } from '../moteur/scene';
import { SOPHIE } from './usagere';

interface Valeur { readonly id: string; readonly libelle: string }
interface ChargeDeCas {
  readonly programmes: readonly Valeur[];
  readonly parTerritoire: readonly { readonly code: string; readonly programmes: readonly { readonly programme: Valeur }[] }[];
}
interface Attributions { readonly roles: readonly Valeur[]; readonly attributions: readonly { readonly intervenant: string; readonly active: boolean }[] }

const TERRITOIRE = 'NORD';

/**
 * L'usagère rattachée au territoire Nord et au programme, et attribuée à l'intervenante : sans cela, la charge filtrée
 * ne montrerait que des zéros. Ce rattachement reste en place d'un tournage à l'autre.
 */
export async function exigerLaChargeDeLUsagere(scene: Scene): Promise<void> {
  const { page } = scene;
  const charge = await lire<ChargeDeCas>(page, '/api/charges/cas');
  const programme = charge.programmes.find(({ libelle }) => libelle === scene.donnee('programme'));
  if (!programme) throw new Error(`Programme « ${scene.donnee('programme')} » absent.`);
  const auNord = charge.parTerritoire.find(({ code }) => code === TERRITOIRE)?.programmes ?? [];
  if (!auNord.some((ligne) => ligne.programme.id === programme.id)) {
    await ecrireParLApi(page, `/api/registre-usagers/${SOPHIE}/rattachement`, { territoire: TERRITOIRE, programmes: [programme.id] }, 'put');
  }
  const { roles, attributions } = await lire<Attributions>(page, `/api/charges/cas/usagers/${SOPHIE}`);
  if (attributions.some(({ intervenant, active }) => active && intervenant === INTERVENANTE)) return;
  await ecrireParLApi(page, '/api/charges/cas/attributions', {
    usager: SOPHIE, intervenant: INTERVENANTE, role: roles[0]!.id, debut: aujourdhui(),
  });
}
