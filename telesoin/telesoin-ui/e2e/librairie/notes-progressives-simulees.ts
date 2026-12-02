import { Page, Route } from '@playwright/test';

/**
 * Doublure de la rédaction progressive des notes et des gabarits ciblés (lot D4, critères 4.5 et 4.9,
 * ADR-0057). Reprend les règles du serveur qui se voient à l'écran : le brouillon s'enregistre sans rien
 * exiger, ne se lit que par son auteur, s'inscrit seulement complet (sinon 422 nommant ce qui manque), se
 * supprime; un gabarit est proposé selon le contexte d'intervention déclaré, et chaque définition en est une
 * version nouvelle.
 *
 * <p>« Mes brouillons » (US-573, Q-E01-1) : les brouillons en cours, tous usagers confondus, nommés sans leur contenu,
 * comme `GET /api/interventions/brouillons/miens`.
 */

const APPEL = '0000000a-0000-4000-8000-000000000001';

interface Brouillon {
  identifiant: string;
  /** L'usager du dossier où il a été ouvert : « mes brouillons » le nomme. */
  usager: string;
  gabarit: string | null;
  type: string | null;
  texte: string;
  dureeMinutes: number | null;
  realiseeA: string | null;
  statut: string;
  ouvertA: string;
  modifieA: string;
  note: string | null;
  service: string | null;
}

interface Gabarit {
  code: string;
  version: number;
  libelle: string;
  type: string | null;
  texte: string;
  applicabilite: Record<string, string[]>;
  actif: boolean;
  definiPar: string;
  definiA: string;
}

const AUCUN = { professions: [], roles: [], services: [], programmes: [], territoires: [], contextes: [] };

export async function simulerLesNotesProgressives(page: Page): Promise<void> {
  const brouillons = new Map<string, Brouillon>();
  const gabarits = new Map<string, Gabarit>([
    ['VISITE-SAD', { code: 'VISITE-SAD', version: 1, libelle: 'Visite à domicile — constat et suite', type: APPEL,
      texte: 'Constat :\nInterventions :\nSuite à donner :', applicabilite: { ...AUCUN, contextes: ['DOMICILE'] },
      actif: true, definiPar: 'pilote.clinique', definiA: '2026-11-20T08:00:00Z' }],
    ['APPEL-SUIVI', { code: 'APPEL-SUIVI', version: 1, libelle: 'Appel de suivi', type: null,
      texte: 'Motif de l’appel :\nÉtat rapporté :', applicabilite: { ...AUCUN }, actif: true,
      definiPar: 'pilote.clinique', definiA: '2026-11-20T08:00:00Z' }],
  ]);
  let rang = 0;

  const maintenant = (): string => new Date().toISOString();
  const refus = (route: Route, status: number, detail: string): Promise<void> => route.fulfill({
    status, contentType: 'application/problem+json', json: { title: 'Refus', status, detail } });

  await page.route('**/api/interventions/usagers/*/gabarits**', async (route) => {
    const contexte = new URL(route.request().url()).searchParams.get('contexte');
    await route.fulfill({ json: [...gabarits.values()].filter((gabarit) => gabarit.actif
      && (gabarit.applicabilite['contextes'].length === 0
        || (contexte !== null && gabarit.applicabilite['contextes'].includes(contexte)))) });
  });

  await page.route('**/api/interventions/usagers/*/brouillons**', async (route) => {
    const requete = route.request();
    const [, identifiant, geste] = new URL(requete.url()).pathname.split('/brouillons')[1]?.split('/') ?? [];
    if (!identifiant) {
      if (requete.method() === 'GET') {
        await route.fulfill({ json: [...brouillons.values()].filter((brouillon) => brouillon.statut === 'EN_COURS')
          .reverse() });
        return;
      }
      const demande = requete.postDataJSON() as { gabarit: string | null };
      const gabarit = demande.gabarit ? gabarits.get(demande.gabarit) : undefined;
      const usager = new URL(requete.url()).pathname.split('/usagers/')[1]?.split('/')[0] ?? '';
      const ouvert: Brouillon = { identifiant: `b0000000-0000-4000-8000-${String(++rang).padStart(12, '0')}`, usager,
        gabarit: gabarit?.code ?? null, type: gabarit?.type ?? null, texte: gabarit?.texte ?? '', dureeMinutes: null,
        realiseeA: null, statut: 'EN_COURS', ouvertA: maintenant(), modifieA: maintenant(), note: null,
        service: null };
      brouillons.set(ouvert.identifiant, ouvert);
      await route.fulfill({ status: 201, json: ouvert });
      return;
    }
    const brouillon = brouillons.get(identifiant);
    if (!brouillon) {
      await refus(route, 404, 'Brouillon de note introuvable.');
      return;
    }
    if (geste === 'inscription') {
      const manques = [brouillon.type ? null : 'le type de note', brouillon.texte.trim() ? null : 'le texte',
        brouillon.dureeMinutes ? null : 'la durée'].filter(Boolean);
      if (manques.length > 0) {
        await refus(route, 422, `Pour inscrire la note, il manque : ${manques.join(', ')}.`);
        return;
      }
      Object.assign(brouillon, { statut: 'INSCRIT', texte: '', note: `n-${identifiant}`, modifieA: maintenant() });
      await route.fulfill({ status: 201, json: { identifiant: brouillon.note, message: 'Note inscrite au dossier.' } });
      return;
    }
    if (requete.method() === 'DELETE') {
      Object.assign(brouillon, { statut: 'SUPPRIME', texte: '' });
      await route.fulfill({ status: 204, body: '' });
      return;
    }
    if (requete.method() === 'PUT') {
      Object.assign(brouillon, requete.postDataJSON() as Partial<Brouillon>, { modifieA: maintenant() });
    }
    await route.fulfill({ json: brouillon });
  });

  // Déclarée avant les gabarits, sans motif commun : seule à répondre à cette adresse.
  await page.route('**/api/interventions/brouillons/miens', async (route) => {
    await route.fulfill({ json: [...brouillons.values()].filter((brouillon) => brouillon.statut === 'EN_COURS')
      .reverse().map((brouillon) => ({ identifiant: brouillon.identifiant, nature: 'NOTE', usager: brouillon.usager,
        nomDeLUsager: 'Usager fictif', libelle: brouillon.gabarit ? gabarits.get(brouillon.gabarit)?.libelle : undefined,
        modifieA: brouillon.modifieA })) });
  });

  await page.route('**/api/interventions/gabarits**', async (route) => {
    const requete = route.request();
    const code = decodeURIComponent(new URL(requete.url()).pathname.split('/gabarits/')[1] ?? '');
    if (requete.method() !== 'PUT') {
      await route.fulfill({ json: [...gabarits.values()] });
      return;
    }
    const definition = requete.postDataJSON() as Omit<Gabarit, 'code' | 'version' | 'definiPar' | 'definiA'>;
    const defini: Gabarit = { ...definition, applicabilite: { ...AUCUN, ...definition.applicabilite }, code,
      version: (gabarits.get(code)?.version ?? 0) + 1, definiPar: 'pilote.clinique', definiA: maintenant() };
    gabarits.set(code, defini);
    await route.fulfill({ json: defini });
  });
}
