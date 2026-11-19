import { Page, Route } from '@playwright/test';

import donneesNouveautes from '../exigences/donnees/nouveautes.json' with { type: 'json' };

/**
 * Doublure des notes de version (lot TI 16, Devis 15.3, ADR-0038) : une note publiée, à venir, qui
 * paraît dans « Nouveautés », et un brouillon que l'exploitation peut modifier ou publier — un état
 * propre à la page, que les gestes modifient.
 *
 * <p>Les règles sont celles du domaine : la parution précède la date d'effet; une version n'a qu'une
 * note; une note publiée ne se modifie ni ne se republie; la publication exige une nouveauté ou une
 * modification, et n'est plus admise le jour de la date d'effet.
 */

interface Element {
  rubrique: string;
  publicVise: string;
  texte: string;
}

interface Note {
  identifiant: string;
  numeroDeVersion: string;
  titre: string;
  publicationPrevueLe: string;
  dateDEffet: string;
  etat: 'BROUILLON' | 'PUBLIEE';
  redigeePar: string;
  redigeeA: string;
  publieePar: string | null;
  publieeA: string | null;
  elements: Element[];
}

type Redaction = Pick<Note, 'numeroDeVersion' | 'titre' | 'publicationPrevueLe' | 'dateDEffet'> & {
  elements: Element[] | null;
};

const AUJOURDHUI = '2026-11-19';
const PERSONNE = 'exploitation.vina';

/** Les notes de départ : celles que montrent l'écran d'exploitation et « Nouveautés ». */
export const NOTES_DE_VERSION_DE_DEPART: readonly Note[] = [
  {
    identifiant: '00000084-0000-4000-8000-000000000001',
    numeroDeVersion: '0.2.0',
    titre: 'Réversibilité : export JSON Lines',
    publicationPrevueLe: '2026-11-19',
    dateDEffet: '2026-11-26',
    etat: 'PUBLIEE',
    redigeePar: PERSONNE,
    redigeeA: '2026-11-18T14:00:00Z',
    publieePar: PERSONNE,
    publieeA: '2026-11-19T13:00:00Z',
    elements: [
      { rubrique: 'NOUVEAUTE', publicVise: 'ADMINISTRATEURS', texte: 'L’export complet donne chaque table aussi en JSON Lines, types préservés.' },
      { rubrique: 'MODIFICATION', publicVise: 'ADMINISTRATEURS', texte: 'Le dictionnaire des données nomme le fichier JSON Lines de chaque table.' },
      { rubrique: 'IMPACT_CONNU', publicVise: 'ADMINISTRATEURS', texte: 'L’archive exportée est environ deux fois plus volumineuse.' },
      { rubrique: 'ACTION_ATTENDUE', publicVise: 'ADMINISTRATEURS', texte: 'Adapter les traitements qui lisent le paquet au format telesoin-paquet-de-donnees/2.' },
      { rubrique: 'ACTION_ATTENDUE', publicVise: 'UTILISATEURS', texte: 'Aucune action n’est attendue des utilisateurs.' },
    ],
  },
  {
    identifiant: '00000084-0000-4000-8000-000000000002',
    numeroDeVersion: '0.3.0',
    titre: 'Prochaine mise à jour',
    publicationPrevueLe: '2026-12-01',
    dateDEffet: '2026-12-08',
    etat: 'BROUILLON',
    redigeePar: PERSONNE,
    redigeeA: '2026-11-19T15:00:00Z',
    publieePar: null,
    publieeA: null,
    elements: [{ rubrique: 'NOUVEAUTE', publicVise: 'UTILISATEURS', texte: 'Texte à compléter avant publication.' }],
  },
];

function probleme(route: Route, status: number, detail: string): Promise<void> {
  return route.fulfill({ status, contentType: 'application/problem+json', json: { title: 'Refus', status, detail } });
}

/** Les refus de validation (400) puis de règle (422), comme le serveur; rien si la saisie est recevable. */
function refus(corps: Redaction, notes: readonly Note[], soi: string | null): [number, string] | null {
  if (!corps.numeroDeVersion?.trim() || !corps.titre?.trim() || !corps.publicationPrevueLe || !corps.dateDEffet
    || corps.elements === null) {
    return [400, 'Le numéro, le titre, les deux dates et la liste des éléments sont obligatoires.'];
  }
  if (corps.publicationPrevueLe >= corps.dateDEffet) {
    return [422, 'La note paraît avant la date d’effet de la mise à jour.'];
  }
  const prise = notes.some((note) => note.identifiant !== soi
    && note.numeroDeVersion.toLowerCase() === corps.numeroDeVersion.trim().toLowerCase());
  return prise ? [422, `Une note annonce déjà la version ${corps.numeroDeVersion.trim()}.`] : null;
}

export async function simulerLesNotesDeVersion(page: Page): Promise<void> {
  const notes: Note[] = NOTES_DE_VERSION_DE_DEPART.map((note) => ({ ...note, elements: [...note.elements] }));
  let compteur = 10;

  await page.route('**/api/nouveautes', async (route) => {
    const parues = notes
      .filter((note) => note.etat === 'PUBLIEE' && note.publicationPrevueLe <= AUJOURDHUI)
      .sort((a, b) => b.dateDEffet.localeCompare(a.dateDEffet))
      .map((note) => ({
        numeroDeVersion: note.numeroDeVersion, titre: note.titre, publieeLe: note.publicationPrevueLe,
        dateDEffet: note.dateDEffet, enVigueur: note.dateDEffet <= AUJOURDHUI, elements: note.elements,
      }));
    await route.fulfill({ json: { ...donneesNouveautes.nouveautes, notesDeVersion: parues } });
  });

  await page.route('**/api/exploitation/notes-de-version', async (route) => {
    if (route.request().method() !== 'POST') {
      await route.fulfill({ json: [...notes].sort((a, b) => b.dateDEffet.localeCompare(a.dateDEffet)) });
      return;
    }
    const corps = route.request().postDataJSON() as Redaction;
    const refusee = refus(corps, notes, null);
    if (refusee) {
      await probleme(route, ...refusee);
      return;
    }
    compteur++;
    const note: Note = {
      identifiant: `00000084-0000-4000-8000-${String(compteur).padStart(12, '0')}`,
      numeroDeVersion: corps.numeroDeVersion.trim(), titre: corps.titre.trim(),
      publicationPrevueLe: corps.publicationPrevueLe, dateDEffet: corps.dateDEffet, etat: 'BROUILLON',
      redigeePar: PERSONNE, redigeeA: '2026-11-19T16:00:00Z', publieePar: null, publieeA: null,
      elements: corps.elements ?? [],
    };
    notes.push(note);
    await route.fulfill({ status: 201, json: note });
  });

  await page.route('**/api/exploitation/notes-de-version/*', async (route) => {
    const identifiant = new URL(route.request().url()).pathname.split('/').at(-1);
    const note = notes.find((candidate) => candidate.identifiant === identifiant);
    const corps = route.request().postDataJSON() as Redaction;
    if (!note) {
      await probleme(route, 404, 'Aucune note de version sous cet identifiant.');
      return;
    }
    const refusee = refus(corps, notes, note.identifiant)
      ?? (note.etat === 'PUBLIEE' ? [422, `La note de la version ${note.numeroDeVersion} est publiée : elle ne peut plus se modifier.`] as [number, string] : null);
    if (refusee) {
      await probleme(route, ...refusee);
      return;
    }
    Object.assign(note, {
      numeroDeVersion: corps.numeroDeVersion.trim(), titre: corps.titre.trim(),
      publicationPrevueLe: corps.publicationPrevueLe, dateDEffet: corps.dateDEffet, elements: corps.elements ?? [],
    });
    await route.fulfill({ json: note });
  });

  await page.route('**/api/exploitation/notes-de-version/*/publication', async (route) => {
    const identifiant = new URL(route.request().url()).pathname.split('/').at(-2);
    const note = notes.find((candidate) => candidate.identifiant === identifiant);
    if (!note) {
      await probleme(route, 404, 'Aucune note de version sous cet identifiant.');
      return;
    }
    if (note.etat === 'PUBLIEE') {
      await probleme(route, 422, `La note de la version ${note.numeroDeVersion} est publiée : elle ne peut plus se publier de nouveau.`);
      return;
    }
    if (AUJOURDHUI >= note.dateDEffet) {
      await probleme(route, 422, `La note se publie avant la date d’effet du ${note.dateDEffet}.`);
      return;
    }
    if (!note.elements.some((element) => element.rubrique === 'NOUVEAUTE' || element.rubrique === 'MODIFICATION')) {
      await probleme(route, 422, 'Une note publiée annonce au moins une nouveauté ou une modification.');
      return;
    }
    Object.assign(note, { etat: 'PUBLIEE', publieePar: PERSONNE, publieeA: '2026-11-19T16:30:00Z' });
    await route.fulfill({ json: note });
  });
}
