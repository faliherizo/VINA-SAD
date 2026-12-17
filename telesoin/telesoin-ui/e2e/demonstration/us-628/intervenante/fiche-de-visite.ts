import { Coulisses, enCoulisses } from '../moteur/coulisses';
import { USAGER, dansJours } from './communs';
import { typeDePlan } from './preparation';

/**
 * Hors champ : ce que la fiche de visite du téléphone doit montrer de l'usagère — son adresse, une consigne de
 * sécurité, un plan en vigueur. Ce qui existe déjà est repris tel quel.
 */

const REGISTRE = `/api/registre-usagers/${USAGER.identifiant}`;
const PLANS = `/api/plans-d-intervention/usagers/${USAGER.identifiant}`;

export interface FicheDeVisite {
  readonly adresse: Readonly<Record<string, string>>;
  readonly consigne: string;
  readonly plan: Readonly<Record<'type' | 'titre' | 'problematique' | 'objectif' | 'moyens', string>>;
}

interface Choix { readonly id: string }
interface Fiche {
  readonly version: number;
  readonly numeroDeDossier?: string;
  readonly langue?: Choix;
  readonly preferences?: string;
  readonly adresses: readonly { readonly type: Choix }[];
  readonly personnesRessources: readonly { readonly lien: Choix; readonly role: Choix }[];
  readonly identifiantsSources: readonly { readonly systeme: Choix }[];
}

async function assurerLAdresse({ lire, ecrire, valeur }: Coulisses, adresse: FicheDeVisite['adresse']): Promise<void> {
  const fiche = await lire<Fiche>(`${REGISTRE}/fiche`);
  if (fiche.adresses.length > 0) return;
  await ecrire(`${REGISTRE}/fiche`, {
    version: fiche.version, numeroDeDossier: fiche.numeroDeDossier ?? null, langue: fiche.langue?.id ?? null,
    preferences: fiche.preferences ?? null,
    adresses: [{ ...adresse, type: await valeur('type-d-adresse', 'DOMICILE'), lieuDePrestation: true }],
    personnesRessources: fiche.personnesRessources.map((une) => ({ ...une, lien: une.lien.id, role: une.role.id })),
    identifiantsSources: fiche.identifiantsSources.map((une) => ({ ...une, systeme: une.systeme.id })),
  }, 'put');
}

async function assurerLaConsigne({ lire, ecrire, valeur }: Coulisses, texte: string): Promise<void> {
  const enVigueur = await lire<readonly { texte: string }[]>(`${REGISTRE}/consignes-de-securite?toutes=false`);
  if (enVigueur.some((une) => une.texte === texte)) return;
  await ecrire(`${REGISTRE}/consignes-de-securite`, {
    categorie: await valeur('categorie-de-consigne-de-securite', 'RISQUE_AU_DOMICILE'), texte, debut: dansJours(0), fin: null,
  });
}

async function assurerLePlan(coulisses: Coulisses, { type, titre, problematique, objectif, moyens }: FicheDeVisite['plan']): Promise<void> {
  if ((await coulisses.lire<readonly { titre: string }[]>(PLANS)).some((un) => un.titre === titre)) return;
  await coulisses.ecrire(PLANS, {
    type: await typeDePlan(coulisses, type), titre,
    contenu: { enVigueurLe: dansJours(0), elements: [{ problematique, objectif, moyens, etat: 'ACTIF', responsables: [] }] },
  });
}

export const assurerLaFicheDeVisite = ({ adresse, consigne, plan }: FicheDeVisite): Promise<void> =>
  enCoulisses('intervenante', async (coulisses) => {
    await assurerLAdresse(coulisses, adresse);
    await assurerLaConsigne(coulisses, consigne);
    await assurerLePlan(coulisses, plan);
  });
