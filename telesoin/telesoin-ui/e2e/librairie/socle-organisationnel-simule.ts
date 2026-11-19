import { Page, Route } from '@playwright/test';

/**
 * Doublure du socle organisationnel (lot A1, critère 1.3, ADR-0024) : structure, rattachements,
 * paramètres par lieu et charge des territoires, avec un état propre à la page que les écritures
 * modifient et que les lectures relisent — comme le serveur.
 *
 * <p>La résolution des paramètres reprend la règle du serveur (unité → territoire → établissement →
 * défaut) pour que l'écran montre une provenance cohérente avec ce qu'on vient d'enregistrer.
 */

interface Choix {
  id: string;
  code: string;
  libelle: string;
  active: boolean;
}

interface Territoire {
  code: string;
  libelle: string;
  pointsDeService: number;
  actif: boolean;
}

interface Unite {
  code: string;
  codeTerritoire: string;
  libelle: string;
  adresse?: string;
  equipes: number;
  actif: boolean;
  type?: Choix;
  services: Choix[];
}

interface Surcharge {
  niveau: 'TERRITOIRE' | 'UNITE';
  code: string;
  cle: string;
  valeur?: string;
  effectifDu: string;
  auteur: string;
  saisieA: string;
}

export interface StructureSimulee {
  readonly territoires: readonly Omit<Territoire, 'actif'>[];
  readonly pointsDeService: readonly Omit<Unite, 'actif' | 'services'>[];
}

const CIBLE = 'chargeDeCasCibleParIntervenant';
const AUJOURDHUI = '2026-11-18';

/** Valeurs des référentiels de l'organisation, mêmes identifiants que referentiels.json. */
export const PROGRAMMES: readonly Choix[] = [
  { id: '0000000b-0000-4000-8000-000000000001', code: 'SAPA', libelle: 'Soutien à l’autonomie des personnes âgées (SAPA)', active: true },
  { id: '0000000b-0000-4000-8000-000000000002', code: 'DP_DI_TSA', libelle: 'Déficience physique, déficience intellectuelle et trouble du spectre de l’autisme', active: true },
  { id: '0000000b-0000-4000-8000-000000000003', code: 'SANTE_PHYSIQUE', libelle: 'Santé physique', active: true },
];
const SOINS: Choix = { id: '0000000c-0000-4000-8000-000000000001', code: 'SOINS_INFIRMIERS', libelle: 'Soins infirmiers', active: true };
const CLSC: Choix = { id: '0000000d-0000-4000-8000-000000000001', code: 'CLSC', libelle: 'CLSC', active: true };

export async function simulerLeSocleOrganisationnel(page: Page, structure: StructureSimulee): Promise<void> {
  const territoires: Territoire[] = structure.territoires.map((territoire) => ({ ...territoire, actif: true }));
  const unites: Unite[] = structure.pointsDeService.map((unite, rang) => ({
    ...unite,
    actif: true,
    type: rang === 0 ? CLSC : undefined,
    services: rang === 0 ? [SOINS] : [],
  }));
  const surcharges: Surcharge[] = [
    { niveau: 'TERRITOIRE', code: territoires[0].code, cle: CIBLE, valeur: '30', effectifDu: '2026-11-01', auteur: 'admin.cn', saisieA: '2026-11-01T14:00:00Z' },
  ];
  const ports = new Map<string, string>([['inf.tremblay', unites[0].code]]);
  const usagers = [
    { usager: '11111111-1111-4111-8111-111111111111', nomAffichage: 'Tremblay, Lucie', territoire: territoires[0].code, programmes: [PROGRAMMES[0].id] },
    { usager: '22222222-2222-4222-8222-222222222222', nomAffichage: 'Gagnon, Paul', territoire: null as string | null, programmes: [] as string[] },
  ];

  /** Unité, puis territoire, puis établissement (40), puis défaut : la règle du serveur. */
  const resoudre = (codeTerritoire: string, codeUnite?: string) => {
    const derniere = (niveau: Surcharge['niveau'], code: string) =>
      surcharges.filter((s) => s.niveau === niveau && s.code === code && s.effectifDu <= AUJOURDHUI).at(-1);
    const unite = codeUnite ? derniere('UNITE', codeUnite) : undefined;
    if (unite?.valeur) return { cle: CIBLE, valeur: unite.valeur, niveau: 'UNITE', codeSource: codeUnite };
    const territoire = derniere('TERRITOIRE', codeTerritoire);
    if (territoire?.valeur) return { cle: CIBLE, valeur: territoire.valeur, niveau: 'TERRITOIRE', codeSource: codeTerritoire };
    return { cle: CIBLE, valeur: '40', niveau: 'ETABLISSEMENT', codeSource: '' };
  };
  const historique = (niveau: Surcharge['niveau'], code: string) =>
    surcharges.filter((s) => s.niveau === niveau && s.code === code).reverse();
  const corps = (route: Route) => (route.request().postDataJSON() ?? {}) as Record<string, unknown>;

  await page.route('**/api/organisation/territoires**', async (route) => {
    const code = decodeURIComponent(new URL(route.request().url()).pathname.split('/territoires/')[1] ?? '');
    const territoire = territoires.find((t) => t.code === code);
    if (route.request().method() === 'PUT' && territoire) {
      Object.assign(territoire, { libelle: corps(route)['libelle'], actif: corps(route)['actif'] });
      await route.fulfill({ status: 204 });
      return;
    }
    if (route.request().method() === 'POST') {
      territoires.push({ code: String(corps(route)['code']).toUpperCase(), libelle: String(corps(route)['libelle']), pointsDeService: 0, actif: true });
      await route.fulfill({ status: 201, json: { identifiant: 'simule', message: 'Territoire créé.' } });
      return;
    }
    await route.fulfill({ json: territoires });
  });

  await page.route('**/api/organisation/points-de-service**', async (route) => {
    const code = decodeURIComponent(new URL(route.request().url()).pathname.split('/points-de-service/')[1] ?? '');
    const unite = unites.find((u) => u.code === code);
    if (route.request().method() === 'PUT' && unite) {
      const saisie = corps(route);
      const type = [CLSC].find((choix) => choix.id === saisie['type']);
      Object.assign(unite, {
        libelle: saisie['libelle'], adresse: saisie['adresse'] ?? undefined, actif: saisie['actif'], type,
        services: [SOINS].filter((choix) => (saisie['services'] as string[]).includes(choix.id)),
      });
      await route.fulfill({ status: 204 });
      return;
    }
    await route.fulfill({ json: unites });
  });

  await page.route('**/api/organisation/rattachements/intervenants**', async (route) => {
    const morceaux = new URL(route.request().url()).pathname.split('/');
    if (route.request().method() === 'PUT') {
      const intervenant = decodeURIComponent(morceaux[morceaux.length - 2]);
      const unite = corps(route)['codePointDeService'] as string | null;
      if (unite) ports.set(intervenant, unite); else ports.delete(intervenant);
      await route.fulfill({ status: 204 });
      return;
    }
    const identifiants = [...new Set(['inf.tremblay', 'dr.gagnon', ...ports.keys()])].sort();
    await route.fulfill({
      json: identifiants.map((identifiant) => {
        const port = unites.find((u) => u.code === ports.get(identifiant));
        return {
          identifiant,
          equipes: identifiant === 'inf.tremblay' || identifiant === 'dr.gagnon' ? ['Équipe de télésuivi A'] : [],
          portDAttache: port ? { code: port.code, libelle: port.libelle, codeTerritoire: port.codeTerritoire, active: port.actif } : undefined,
        };
      }),
    });
  });

  await page.route('**/api/organisation/parametres-locaux**', async (route) => {
    if (route.request().method() === 'PUT') {
      const saisie = corps(route);
      const surcharge: Surcharge = {
        niveau: saisie['niveau'] as Surcharge['niveau'], code: String(saisie['code']), cle: CIBLE,
        valeur: (saisie['valeur'] as string | null) ?? undefined, effectifDu: (saisie['effectifDu'] as string | null) ?? AUJOURDHUI,
        auteur: 'admin.cn', saisieA: new Date().toISOString(),
      };
      surcharges.push(surcharge);
      await route.fulfill({ json: surcharge });
      return;
    }
    await route.fulfill({
      json: [{
        module: 'usager',
        champs: [{ cle: CIBLE, type: 'integer', obligatoire: true, defaut: '0', minimum: 0, maximum: 500, choix: [] }],
        etablissement: [{ cle: CIBLE, valeur: '40', niveau: 'ETABLISSEMENT', codeSource: '' }],
        territoires: territoires.map((territoire) => ({
          niveau: 'TERRITOIRE', code: territoire.code, libelle: territoire.libelle, actif: territoire.actif,
          valeurs: [resoudre(territoire.code)], historique: historique('TERRITOIRE', territoire.code),
          unites: unites.filter((u) => u.codeTerritoire === territoire.code).map((unite) => ({
            niveau: 'UNITE', code: unite.code, libelle: unite.libelle, actif: unite.actif,
            valeurs: [resoudre(territoire.code, unite.code)], historique: historique('UNITE', unite.code), unites: [],
          })),
        })),
      }],
    });
  });

  await page.route('**/api/registre-usagers/rattachements**', async (route) => {
    const elements = usagers.map((usager) => {
      const territoire = territoires.find((t) => t.code === usager.territoire);
      return {
        usager: usager.usager,
        nomAffichage: usager.nomAffichage,
        territoire: territoire ? { code: territoire.code, libelle: territoire.libelle, actif: territoire.actif } : undefined,
        programmes: PROGRAMMES.filter((programme) => usager.programmes.includes(programme.id)),
      };
    });
    await route.fulfill({ json: { elements, numeroPage: 0, taillePage: 25, total: elements.length } });
  });

  await page.route('**/api/registre-usagers/*/rattachement', async (route) => {
    const identifiant = new URL(route.request().url()).pathname.split('/').at(-2);
    const usager = usagers.find((u) => u.usager === identifiant);
    if (usager) {
      usager.territoire = (corps(route)['territoire'] as string | null) ?? null;
      usager.programmes = (corps(route)['programmes'] as string[]) ?? [];
    }
    await route.fulfill({ status: 204 });
  });

  await page.route('**/api/registre-usagers/charge-des-territoires', async (route) => {
    await route.fulfill({
      json: {
        le: AUJOURDHUI,
        territoires: territoires.map((territoire) => {
          const sesUnites = unites.filter((u) => u.codeTerritoire === territoire.code).map((unite) => {
            const cible = resoudre(territoire.code, unite.code);
            return {
              code: unite.code, libelle: unite.libelle, active: unite.actif,
              intervenants: [...ports.values()].filter((code) => code === unite.code).length,
              cible: Number(cible.valeur), provenance: cible.niveau, codeSource: cible.codeSource,
            };
          });
          const rattaches = usagers.filter((u) => u.territoire === territoire.code);
          const capacite = sesUnites.reduce((somme, u) => somme + u.intervenants * u.cible, 0);
          return {
            code: territoire.code, libelle: territoire.libelle, actif: territoire.actif,
            usagers: rattaches.length, intervenants: sesUnites.reduce((somme, u) => somme + u.intervenants, 0),
            capacite, capacitePartielle: false, depassement: capacite > 0 ? Math.max(0, rattaches.length - capacite) : 0,
            programmes: PROGRAMMES.map((programme) => ({
              programme, usagers: rattaches.filter((u) => u.programmes.includes(programme.id)).length,
            })).filter((ligne) => ligne.usagers > 0),
            unites: sesUnites,
          };
        }),
      },
    });
  });
}
