import COMPTES from '../../../ovh/donnees/comptes-ovh.json' with { type: 'json' };
import { Coulisses, enCoulisses } from '../moteur/coulisses';
import { Scene } from '../moteur/scene';
import { dansJours } from './communs';

/**
 * Ce que d'autres profils ont préparé avant l'acte 5 — partenaire, outils cliniques, visites, plan des routes —, refait
 * par l'API quand la diapositive se tourne sans eux. Ce qui existe déjà est repris tel quel.
 */

// ————— Le partenaire du réseau —————

const NOM_DU_PARTENAIRE = 'VINA Aide à domicile';
const COMPTE_DU_PARTENAIRE = 'partenaire.demonstration';
const PARTENAIRES = '/api/partenaires';
const REGLES_DES_TYPES = '/api/administration/regles-des-types-de-partenaires';

interface Partenaire {
  readonly identifiant: string;
  readonly fiche: { readonly nom: string };
  readonly recoitDesOrientations: boolean;
  readonly servicesCouverts: readonly { readonly identifiant: string }[];
}
interface DetailDuPartenaire {
  readonly partenaire: Partenaire;
  readonly comptes: readonly { readonly identifiant: string; readonly compte: string; readonly actif: boolean }[];
}

/** Le partenaire à qui l'intervenante oriente sa demande : celui du pilote, à défaut un semblable. Rend son nom. */
export async function assurerLePartenaire(scene: Scene): Promise<string> {
  const retenu = await enCoulisses('pilote', async (pilote) => {
    const service = await pilote.valeur('service-offert', 'Soins infirmiers');
    const prets = (await pilote.lire<readonly Partenaire[]>(PARTENAIRES)).filter(({ fiche, recoitDesOrientations, servicesCouverts }) =>
      fiche.nom.startsWith(NOM_DU_PARTENAIRE) && recoitDesOrientations && servicesCouverts.some(({ identifiant }) => identifiant === service));
    return prets.find(({ fiche }) => fiche.nom === scene.suffixe(NOM_DU_PARTENAIRE)) ?? prets.at(-1) ?? inscrireUnPartenaire(scene, pilote, service);
  });
  await rattacherLeCompte(retenu.identifiant);
  return retenu.fiche.nom;
}

async function inscrireUnPartenaire(scene: Scene, pilote: Coulisses, service: string): Promise<Partenaire> {
  const type = await pilote.valeur('type-de-partenaire', 'EESAD');
  await ouvrirLeTypeAuxOrientations(type);
  const { partenaire } = await pilote.ecrire<DetailDuPartenaire>(PARTENAIRES, {
    nom: scene.suffixe(NOM_DU_PARTENAIRE), type, adresse: null, telephone: '418-555-0190', courriel: null, territoires: ['NORD'],
    services: [service], capacite: 12, responsables: [], statut: 'ACTIF', motif: null,
  });
  await pilote.ecrire(`${PARTENAIRES}/${partenaire.identifiant}/ententes`, {
    reference: scene.suffixe('VINA-ENT'), services: [service], debut: dansJours(0), fin: null,
  });
  return partenaire;
}

async function ouvrirLeTypeAuxOrientations(type: string): Promise<void> {
  await enCoulisses('administration', async ({ lire, ecrire }) => {
    const { types } = await lire<{ types: readonly { type: { identifiant: string }; regle: boolean }[] }>(REGLES_DES_TYPES);
    if (types.find((un) => un.type.identifiant === type)?.regle) return;
    await ecrire(`${REGLES_DES_TYPES}/${type}/versions`, {
      fonctions: ['ORIENTATIONS', 'MESSAGES', 'SIGNALEMENTS', 'SERVICES_DECLARES'],
      renseignements: ['NOM_DE_L_USAGER', 'OBJET_DE_LA_DEMANDE', 'MOTIF_DE_L_ORIENTATION', 'ECHEANCE'],
      piecesVisibles: [], piecesDeposables: [], dureeMaximaleDuMandat: null, secondFacteur: 'APPLICATION_D_AUTHENTIFICATION',
      plages: [{ jours: ['MONDAY', 'TUESDAY', 'WEDNESDAY', 'THURSDAY', 'FRIDAY', 'SATURDAY', 'SUNDAY'], debut: '00:00', fin: '23:59' }],
      comptesMaximum: null, approbationDesServicesDeclares: true, motif: 'Préparation du film de démonstration',
    });
  });
}

/** Le compte du portail ne sert qu'un partenaire à la fois : on le retire de ceux d'un tournage antérieur. */
async function rattacherLeCompte(partenaire: string): Promise<void> {
  await enCoulisses('administration', async ({ lire, ecrire }) => {
    let rattache = false;
    for (const { identifiant } of await lire<readonly Partenaire[]>(PARTENAIRES)) {
      const { comptes } = await lire<DetailDuPartenaire>(`${PARTENAIRES}/${identifiant}`);
      for (const compte of comptes.filter((un) => un.actif && un.compte === COMPTE_DU_PARTENAIRE)) {
        if (identifiant === partenaire) rattache = true;
        else await ecrire(`${PARTENAIRES}/${identifiant}/comptes/${compte.identifiant}/retrait`, { motif: 'Nouveau tournage de la démonstration' });
      }
    }
    if (!rattache) await ecrire(`${PARTENAIRES}/${partenaire}/comptes`, { compte: COMPTE_DU_PARTENAIRE });
  });
}

// ————— Les outils cliniques du pilotage et de l'administration —————

interface FormulaireOffert { readonly code: string; readonly numeroVersion: number; readonly titre: string }

/** Le questionnaire que le pilote a publié, tel que la liste de l'intervenante le propose : « Titre (version 2) ». */
export async function assurerLeQuestionnaire(scene: Scene): Promise<FormulaireOffert> {
  const titre = scene.suffixe(scene.donnee('questionnaire'));
  const offerts = (): Promise<readonly FormulaireOffert[]> =>
    enCoulisses('intervenante', async ({ lire }) => (await lire<readonly FormulaireOffert[]>('/api/formulaires'))
      .filter((un) => un.titre.startsWith(scene.donnee('questionnaire')) && un.numeroVersion >= 2));
  const deja = await offerts();
  const retenu = deja.find((un) => un.titre === titre) ?? deja.at(-1);
  if (retenu) return retenu;
  await publierLeQuestionnaire(titre, scene.suffixe('demo-tension').replace(/\s+/g, '-').toUpperCase());
  return (await offerts())[0]!;
}

/** Deux versions, comme à l'acte 4 : la seconde corrige le libellé de la systolique. */
async function publierLeQuestionnaire(titre: string, code: string): Promise<void> {
  const adresse = `/api/questionnaires/${encodeURIComponent(code)}`;
  const question = (codeDeLaQuestion: string, libelle: string, type: string, source: string | null = null): object =>
    ({ code: codeDeLaQuestion, libelle, aide: null, type, choix: [], obligatoire: true, source });
  await enCoulisses('pilote', async ({ ecrire }) => {
    await ecrire('/api/questionnaires', { code, titre });
    await ecrire(`${adresse}/destination`, { destination: 'INTERVENANT' }, 'put');
    for (const systolique of ['Pression systolique (mm Hg)', 'Pression systolique au repos (mm Hg)']) {
      await ecrire(adresse, { titre, questions: [
        question('NOM', "Nom de l'usager", 'TEXTE', 'USAGER.NOM'), question('SYSTOLIQUE', systolique, 'NUMERIQUE'),
        question('DIASTOLIQUE', 'Pression diastolique (mm Hg)', 'NUMERIQUE'),
      ] }, 'put');
      await ecrire(`${adresse}/structure`, { sections: [], validations: [{
        code: 'TENSION-COHERENTE', expression: 'SYSTOLIQUE > DIASTOLIQUE',
        message: 'La pression systolique doit dépasser la diastolique.', codeQuestion: 'SYSTOLIQUE',
      }] }, 'put');
      await ecrire(`${adresse}/publication`, {});
    }
  });
}

interface TypeDePlan { readonly identifiant: string; readonly libelle: string }

export async function typeDePlan(coulisses: Coulisses, libelle: string): Promise<string> {
  const types = await coulisses.lire<readonly TypeDePlan[]>('/api/plans-d-intervention/types');
  const trouve = types.find((un) => un.libelle === libelle);
  if (!trouve) throw new Error(`Aucun type de plan « ${libelle} ».`);
  return trouve.identifiant;
}

/** Le plan de soins réservé aux visites à domicile, comme le pilote l'a ciblé à l'acte 4. */
export async function assurerLeCiblage(scene: Scene): Promise<void> {
  await enCoulisses('pilote', async (pilote) => {
    const type = await typeDePlan(pilote, scene.donnee('type'));
    const { types } = await pilote.lire<{ types: readonly { type: string; dimensions: { contextes: readonly string[] } }[] }>(
      '/api/plans-d-intervention/ciblages');
    if (types.find((un) => un.type === type)?.dimensions.contextes.includes('DOMICILE')) return;
    await pilote.ecrire(`/api/plans-d-intervention/ciblages/${type}`,
      { professions: [], roles: [], services: [], programmes: [], territoires: [], contextes: ['DOMICILE'] }, 'put');
  });
}

interface RegleDeSignature {
  readonly code: string;
  readonly enVigueur?: { readonly cosignataire?: { readonly code: string } | null } | null;
}

/** La cosignature du pilotage sur les PTI, comme l'administration l'a réglée à l'acte 2. */
export async function assurerLaCosignature(scene: Scene): Promise<void> {
  await enCoulisses('administration', async (administration) => {
    const type = await typeDePlanDesRegles(administration, scene.donnee('type'));
    if (type.enVigueur?.cosignataire?.code === 'PILOTAGE') return;
    // Une preuve d'identité fraîche est exigée pour changer une règle de signature (ADR-0041).
    await administration.ecrire('/api/session/reauthentification', { motDePasse: COMPTES.motDePasse });
    await administration.ecrire('/api/signatures/regles', {
      type: 'version-de-plan', declinaison: type.code, enVigueurLe: dansJours(0), signatureRequise: true,
      etapes: [{ nature: 'COSIGNATURE', groupe: 'ROLE', code: 'PILOTAGE', signaturesRequises: 1 }],
      motif: 'Démonstration : cosignature des PTI par le pilotage',
    });
  });
}

async function typeDePlanDesRegles(administration: Coulisses, libelle: string): Promise<RegleDeSignature> {
  const { types } = await administration.lire<{ types: readonly { code: string; declinaisons: readonly (RegleDeSignature & { libelle: string })[] }[] }>(
    '/api/signatures/regles');
  const trouve = types.find((un) => un.code === 'version-de-plan')?.declinaisons.find((une) => une.libelle === libelle);
  if (!trouve) throw new Error(`Aucune règle de signature pour « ${libelle} ».`);
  return trouve;
}
