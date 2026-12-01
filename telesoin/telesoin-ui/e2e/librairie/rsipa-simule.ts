import { Page } from '@playwright/test';

import { USAGER_DE_LA_FICHE } from './fiche-usager-simulee';

/**
 * Doublure de l'import des évaluations du RSIPA (addenda 1, Q13; ADR-0177) : format en vigueur et ses versions, essai à
 * blanc et versement d'un fichier, évaluations versées à la fiche. Reprend les règles du serveur qui se voient à
 * l'écran : un fichier sans évaluation est refusé en clair; une ligne ambiguë n'est versée que tranchée, pour l'un de
 * ses candidats; un second versement ne verse rien de plus; un format sans identifiant fiable est refusé. Données
 * fictives.
 */
const SOPHIE = { identifiant: USAGER_DE_LA_FICHE, nom: 'Boucher', prenom: 'Sophie', naissance: '1973-06-20' };
const MARC = { identifiant: 'b5570000-0000-4000-8000-000000000002', nom: 'Gagnon', prenom: 'Marc', naissance: '1952-06-15' };
const CHAMPS = ['NAM', 'IDENTIFIANT_SOURCE', 'NOM', 'DATE_EVALUATION', 'PROFIL_ISO_SMAF', 'SCORE_SMAF', 'TYPE_EVALUATION',
  'NUMERO_EVALUATION', 'SOMMAIRE_OEMC'] as const;
const GABARIT = {
  version: 0, gabarit: true, encodage: 'UTF_8', separateur: 'POINT_VIRGULE', dates: 'AAAA_MM_JJ', systemeSource: 'RSIPA',
  colonnes: { NAM: 'NAM', IDENTIFIANT_SOURCE: 'NO_USAGER_RSIPA', NOM: 'NOM', DATE_EVALUATION: 'DATE_EVALUATION',
    PROFIL_ISO_SMAF: 'PROFIL_ISO_SMAF', SCORE_SMAF: 'SCORE_SMAF', TYPE_EVALUATION: 'TYPE_EVALUATION',
    NUMERO_EVALUATION: 'NO_EVALUATION', SOMMAIRE_OEMC: 'SOMMAIRE_OEMC' },
  motif: null, declarePar: null, declareLe: null,
};

interface Ligne {
  numero: number;
  issue: 'A_VERSER' | 'DEJA_VERSEE' | 'AMBIGUE' | 'REJETEE';
  motif: string | null;
  usager: typeof SOPHIE | null;
  candidats: (typeof SOPHIE)[];
  evaluation: { evalueeLe: string; profil: number; score: number | null; type: string | null } | null;
  versee: boolean;
}

/** Les lignes que le fichier d'essai porte, telles que le serveur les apparierait. */
function lignesDuFichier(dejaVersees: ReadonlySet<number>): Ligne[] {
  const lignes: Ligne[] = [
    { numero: 2, issue: 'A_VERSER', motif: null, usager: SOPHIE, candidats: [],
      evaluation: { evalueeLe: '2026-11-03', profil: 7, score: -38.5, type: 'Réévaluation' }, versee: false },
    { numero: 3, issue: 'AMBIGUE', motif: 'IDENTIFIANTS_DISCORDANTS', usager: null, candidats: [SOPHIE, MARC],
      evaluation: { evalueeLe: '2026-10-01', profil: 9, score: null, type: null }, versee: false },
    { numero: 4, issue: 'REJETEE', motif: 'PROFIL_INVALIDE', usager: null, candidats: [], evaluation: null, versee: false },
  ];
  return lignes.map((ligne) => dejaVersees.has(ligne.numero)
    ? { ...ligne, issue: 'DEJA_VERSEE', motif: null, usager: null, candidats: [] } : ligne);
}

function rapport(nom: string, version: number, lignes: Ligne[]) {
  const compte = (issue: Ligne['issue']) => lignes.filter((ligne) => ligne.issue === issue).length;
  return {
    nomDuFichier: nom, empreinteDuFichier: 'e'.repeat(64), versionDuFormat: version,
    comptes: { lignes: lignes.length, aVerser: compte('A_VERSER'), dejaVersees: compte('DEJA_VERSEE'),
      ambigues: compte('AMBIGUE'), rejetees: compte('REJETEE'), versees: lignes.filter((ligne) => ligne.versee).length },
    lignes,
  };
}

export async function simulerLImportRsipa(page: Page): Promise<void> {
  const versions: Record<string, unknown>[] = [];
  const dejaVersees = new Set<number>();
  const evaluations: Record<string, unknown>[] = [{
    identifiant: 'b5570000-0000-4000-8000-000000000101', evalueeLe: '2025-05-01', profil: 4, score: -20,
    type: 'Évaluation initiale', numero: 'E-12', sommaire: 'Aide à la mobilité',
    provenance: { source: 'RSIPA', nomDuFichier: 'export-rsipa-2025-05.csv', empreinteDuFichier: 'f'.repeat(64), ligne: 7,
      versionDuFormat: 0, importePar: 'agent.inscription', importeLe: '2025-05-02T14:00:00Z' },
  }];
  const enVigueur = () => (versions.at(-1) ?? GABARIT) as { version: number };
  const format = () => ({ enVigueur: enVigueur(), versions: [...versions].reverse(),
    champs: CHAMPS.map((champ) => ({ champ, obligatoire: champ === 'DATE_EVALUATION' || champ === 'PROFIL_ISO_SMAF' })) });

  await page.route('**/api/registre-usagers/rsipa/format', async (route) => {
    if (route.request().method() !== 'POST') {
      await route.fulfill({ json: format() });
      return;
    }
    const saisie = route.request().postDataJSON() as { colonnes: Record<string, string>; motif: string };
    if (!saisie.colonnes['NAM'] && !saisie.colonnes['IDENTIFIANT_SOURCE']) {
      await route.fulfill({ status: 422, json: { detail: 'Le format nomme la colonne du NAM ou celle de l\'identifiant source : un usager ne s\'apparie jamais par son nom.' } });
      return;
    }
    versions.push({ ...GABARIT, ...saisie, version: enVigueur().version + 1, gabarit: false,
      declarePar: 'agent.inscription', declareLe: new Date().toISOString() });
    await route.fulfill({ status: 201, json: format() });
  });

  await page.route('**/api/registre-usagers/rsipa/essais', async (route) => {
    const fichier = route.request().postDataJSON() as { nom: string; contenu: string };
    if (Buffer.from(fichier.contenu, 'base64').toString('utf8').trim().split(/\r?\n/).length < 2) {
      await route.fulfill({ status: 422, json: { detail: 'Le fichier ne porte aucune évaluation après son en-tête.' } });
      return;
    }
    await route.fulfill({ json: rapport(fichier.nom, enVigueur().version, lignesDuFichier(dejaVersees)) });
  });

  await page.route('**/api/registre-usagers/rsipa/versements', async (route) => {
    const corps = route.request().postDataJSON() as { nom: string; decisions: { ligne: number; usager: string }[] };
    const lignes = lignesDuFichier(dejaVersees).map((ligne) => {
      const decision = corps.decisions.find((une) => une.ligne === ligne.numero);
      const usager = ligne.issue === 'A_VERSER' ? ligne.usager
        : ligne.candidats.find((candidat) => candidat.identifiant === decision?.usager) ?? null;
      return usager && ligne.evaluation ? { ...ligne, versee: true, verseeA: usager } : ligne;
    });
    for (const ligne of lignes.filter((une) => une.versee)) {
      dejaVersees.add(ligne.numero);
      if ((ligne as { verseeA?: typeof SOPHIE }).verseeA?.identifiant === USAGER_DE_LA_FICHE) {
        evaluations.unshift({ identifiant: `b5570000-0000-4000-8000-00000000020${ligne.numero}`, ...ligne.evaluation,
          numero: null, sommaire: null, provenance: { source: 'RSIPA', nomDuFichier: corps.nom,
            empreinteDuFichier: 'e'.repeat(64), ligne: ligne.numero, versionDuFormat: enVigueur().version,
            importePar: 'agent.inscription', importeLe: new Date().toISOString() } });
      }
    }
    await route.fulfill({ status: 201, json: rapport(corps.nom, enVigueur().version,
      lignes.map(({ verseeA: _, ...ligne }: Ligne & { verseeA?: unknown }) => ligne)) });
  });

  await page.route('**/api/registre-usagers/*/evaluations-rsipa', async (route) => {
    const usager = decodeURIComponent(new URL(route.request().url()).pathname.split('/')[3] ?? '');
    await route.fulfill({ json: { usager, evaluations: usager === USAGER_DE_LA_FICHE ? evaluations : [] } });
  });
}
