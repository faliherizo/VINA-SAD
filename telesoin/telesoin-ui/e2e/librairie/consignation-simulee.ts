import { Page } from '@playwright/test';

/**
 * Doublure des règles de consignation et des champs d'exercice (lot D2, critères 4.1 et 4.7, ADR-0039) :
 * une règle déjà définie (la visite à domicile réservée aux infirmières, motif facultatif), un compte
 * « inf.tremblay » reconnu infirmière, et un registre que les gestes allongent.
 *
 * <p>Les règles sont celles du serveur : un compte inconnu est introuvable (404); un champ déjà reconnu
 * n'inscrit rien de plus; un retrait s'inscrit au registre.
 */

interface Champ {
  identifiant: string;
  code: string;
  libelle: string;
  actif: boolean;
}

const PROFESSIONS: Record<string, Champ> = {
  '0000002a-0000-4000-8000-000000000001': { identifiant: '0000002a-0000-4000-8000-000000000001', code: 'INFIRMIERE',
    libelle: 'Infirmière ou infirmier', actif: true },
  '0000002a-0000-4000-8000-000000000004': { identifiant: '0000002a-0000-4000-8000-000000000004',
    code: 'TRAVAILLEUR_SOCIAL', libelle: 'Travailleuse ou travailleur social', actif: true },
};
const INFIRMIERE = PROFESSIONS['0000002a-0000-4000-8000-000000000001'];
const VISITE = '0000000a-0000-4000-8000-000000000002';
const MAINTENANT = '2026-11-19T15:00:00Z';
const COMPTES = ['inf.tremblay', 'ts.gagnon'];
const GRILLE_RETIREE = 'GRILLE-RETIREE';
const REFERENCES = [
  { nature: 'TYPE_DE_NOTE', reference: '0000000a-0000-4000-8000-000000000001', libelle: 'Appel téléphonique', actif: true },
  { nature: 'TYPE_DE_NOTE', reference: VISITE, libelle: 'Visite à domicile', actif: true },
  { nature: 'FICHE_DE_FORMULAIRE', reference: 'GRILLE-CHUTE', libelle: 'Grille de risque de chute', actif: true },
  { nature: 'FICHE_DE_FORMULAIRE', reference: GRILLE_RETIREE, libelle: 'Grille retirée depuis la lecture', actif: true },
  { nature: 'TYPE_DE_PLAN', reference: '00000077-0000-4000-8000-000000000001',
    libelle: 'Plan thérapeutique infirmier (PTI)', actif: true },
  { nature: 'PARAMETRE_DE_MESURE', reference: 'GLYCEMIE', libelle: 'Glycémie capillaire', actif: true },
  // US-452 : chaque volet du dossier de santé se règle comme un tout.
  { nature: 'PROBLEME_DE_SANTE', reference: 'volet', libelle: 'Liste des problèmes de santé', actif: true },
  { nature: 'ALLERGIE', reference: 'volet', libelle: 'Volet allergique', actif: true },
  { nature: 'MEDICATION', reference: 'volet', libelle: 'Profil médicamenteux', actif: true },
  { nature: 'CONSULTATION', reference: 'volet', libelle: 'Consultations', actif: true },
];

export async function simulerLaConsignation(page: Page): Promise<void> {
  const regles: Record<string, unknown>[] = [
    { nature: 'TYPE_DE_NOTE', reference: VISITE, champs: [INFIRMIERE], motifDeCorrectionExige: false,
      definiePar: 'admin.cn', definieA: '2026-11-18T14:00:00Z' },
  ];
  const registres = new Map<string, { champ: Champ; attribution: boolean; par: string; le: string }[]>([
    ['inf.tremblay', [{ champ: INFIRMIERE, attribution: true, par: 'admin.cn', le: '2026-11-18T14:05:00Z' }]],
    ['ts.gagnon', []],
  ]);

  function vue(compte: string): Record<string, unknown> {
    const mouvements = registres.get(compte) ?? [];
    const detenus = new Map<string, Champ>();
    for (const mouvement of mouvements) {
      if (mouvement.attribution) {
        detenus.set(mouvement.champ.identifiant, mouvement.champ);
      } else {
        detenus.delete(mouvement.champ.identifiant);
      }
    }
    return { compte, champs: [...detenus.values()], mouvements };
  }

  await page.route('**/api/consignation/regles', async (route) => {
    await route.fulfill({ json: regles });
  });

  // Lot D3 (ADR-0056) : ce que chaque catégorie offre; une grille retirée entre la lecture et l'enregistrement
  // n'est plus au catalogue, et le serveur le dit.
  await page.route('**/api/consignation/references', async (route) => {
    await route.fulfill({ json: REFERENCES });
  });

  await page.route('**/api/consignation/regles/*/*', async (route) => {
    const [nature, reference] = new URL(route.request().url()).pathname.split('/').slice(-2).map(decodeURIComponent);
    if (reference === GRILLE_RETIREE) {
      await route.fulfill({ status: 422, contentType: 'application/problem+json', json: {
        title: 'Règle métier non respectée', status: 422,
        detail: `Le formulaire « ${GRILLE_RETIREE} » n'existe pas au catalogue des formulaires cliniques en vigueur `
          + 'de l\'établissement : publiez-le, ou vérifiez son code.' } });
      return;
    }
    const { champs, motifDeCorrectionExige } = route.request().postDataJSON() as {
      champs: string[]; motifDeCorrectionExige: boolean };
    const regle = { nature, reference, champs: champs.map((champ) => PROFESSIONS[champ]).filter(Boolean),
      motifDeCorrectionExige, definiePar: 'admin.cn', definieA: MAINTENANT };
    const index = regles.findIndex((existante) => existante['nature'] === nature && existante['reference'] === reference);
    if (index >= 0) {
      regles.splice(index, 1);
    }
    regles.push(regle);
    await route.fulfill({ json: regle });
  });

  await page.route('**/api/consignation/comptes/**', async (route) => {
    const morceaux = new URL(route.request().url()).pathname.split('/').map(decodeURIComponent);
    const compte = morceaux[morceaux.indexOf('comptes') + 1];
    if (!COMPTES.includes(compte)) {
      await route.fulfill({ status: 404, json: { title: 'Ressource introuvable',
        detail: 'Compte introuvable dans cet établissement.' } });
      return;
    }
    if (route.request().method() === 'POST') {
      const champ = PROFESSIONS[morceaux[morceaux.indexOf('champs') + 1]];
      const attribution = morceaux.at(-1) !== 'retrait';
      const detenu = (vue(compte)['champs'] as Champ[]).some((existant) => existant.identifiant === champ.identifiant);
      if (detenu !== attribution) {
        registres.get(compte)?.push({ champ, attribution, par: 'admin.cn', le: MAINTENANT });
      }
    }
    await route.fulfill({ json: vue(compte) });
  });
}
