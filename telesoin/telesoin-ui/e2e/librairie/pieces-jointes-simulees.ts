import { Page } from '@playwright/test';

/**
 * Pièces jointes au dossier (critère 3.7, ADR-0061), simulées : les catégories de l'établissement, le dépôt — analysé
 * par l'antivirus puis format reconnu aux premiers octets, comme au serveur (ADR-0094) —, la liste, le téléchargement
 * et le retrait motivé.
 */
export const CATEGORIES_DE_PIECES = [
  { id: 'c7000000-0000-4000-8000-000000000001', code: 'DOCUMENT_CLINIQUE', libelle: 'Document clinique', active: true,
    parent: null, attributs: { formats: 'DOCUMENTS', tailleMaximaleMo: '8' } },
  { id: 'c7000000-0000-4000-8000-000000000002', code: 'PHOTO_CLINIQUE', libelle: 'Photo clinique (plaie, lésion)',
    active: true, parent: null, attributs: { formats: 'PHOTOS', tailleMaximaleMo: '8' } },
];

const FORMATS: { type: string; famille: string; signature: number[] }[] = [
  { type: 'application/pdf', famille: 'DOCUMENTS', signature: [0x25, 0x50, 0x44, 0x46, 0x2d] },
  { type: 'image/jpeg', famille: 'PHOTOS', signature: [0xff, 0xd8, 0xff] },
  { type: 'image/png', famille: 'PHOTOS', signature: [0x89, 0x50, 0x4e, 0x47] },
];

/**
 * L'antivirus simulé (ADR-0094) : un contenu qui porte {@link MARQUE_DE_MENACE} est une menace — le fichier d'essai
 * EICAR n'est jamais écrit dans le dépôt —; un fichier dont le nom commence par {@link PREFIXE_NON_ANALYSE} trouve le
 * service indisponible et entre « non analysé », comme sous la règle ACCEPTER_EN_LE_SIGNALANT; le reste est sain.
 */
export const MARQUE_DE_MENACE = 'ESSAI-MENACE-SIMULEE';
export const PREFIXE_NON_ANALYSE = 'non-analyse';

function analyser(nom: string, contenu: Buffer): { analyse: string; detailDeLAnalyse: string } | null {
  if (contenu.includes(MARQUE_DE_MENACE)) {
    return null;
  }
  return nom.startsWith(PREFIXE_NON_ANALYSE)
    ? { analyse: 'NON_ANALYSE', detailDeLAnalyse: 'Service antivirus indisponible : Connection refused' }
    : { analyse: 'SAIN', detailDeLAnalyse: 'ClamAV : aucune menace détectée.' };
}

function refus(detail: string) {
  return { status: 422, contentType: 'application/problem+json', json: { title: 'Règle métier non respectée', status: 422, detail } };
}

export async function simulerLesPiecesJointes(page: Page): Promise<void> {
  const pieces: Record<string, unknown>[] = [];
  const contenus = new Map<string, Buffer>();
  let compteur = 0;

  await page.route('**/api/referentiels/categorie-de-piece-jointe', (route) => route.fulfill({ json: CATEGORIES_DE_PIECES }));

  await page.route('**/api/dossier-sante/usagers/*/pieces-jointes', async (route) => {
    if (route.request().method() !== 'POST') {
      await route.fulfill({ json: [...pieces].reverse() });
      return;
    }
    const corps = route.request().postDataBuffer() ?? Buffer.alloc(0);
    const texte = corps.toString('latin1');
    const champ = (nom: string) => texte.match(new RegExp(`name="${nom}"\\r\\n\\r\\n([^\\r]*)`))?.[1] ?? '';
    const nom = texte.match(/name="fichier"; filename="([^"]*)"/)?.[1] ?? 'fichier';
    const debut = texte.indexOf('\r\n\r\n', texte.indexOf('name="fichier"')) + 4;
    const fin = texte.indexOf('\r\n--', debut);
    const contenu = corps.subarray(debut, fin);
    const analyse = analyser(nom, contenu);
    if (!analyse) {
      await route.fulfill(refus('L\'antivirus a détecté une menace dans ce fichier (Eicar-Test-Signature) : il est refusé. '
        + 'Ne le transmettez pas; signalez-le à la sécurité de l\'information.'));
      return;
    }
    const format = FORMATS.find((f) => f.signature.every((octet, i) => contenu[i] === octet));
    if (!format) {
      await route.fulfill(refus('Format de fichier non reconnu : seuls PDF, JPEG, PNG, MP3 et MP4 se joignent au dossier.'));
      return;
    }
    const categorie = CATEGORIES_DE_PIECES.find((c) => c.id === champ('categorie'));
    if (!categorie || categorie.attributs.formats !== format.famille) {
      await route.fulfill(refus(`« ${categorie?.libelle ?? 'Catégorie'} » n'accepte pas ce format de fichier (${format.type}).`));
      return;
    }
    const identifiant = `p7000000-0000-4000-8000-${String(++compteur).padStart(12, '0')}`;
    const piece = { identifiant, categorie: categorie.id, libelleCategorie: categorie.libelle, titre: Buffer.from(champ('titre'), 'latin1').toString('utf8'), nomDuFichier: nom, typeDuContenu: format.type, taille: contenu.length,
      deposeePar: 'inf.tremblay', deposeeLe: '2026-11-22T15:00:00Z', ...analyse, retiree: false, retireePar: null, retireeLe: null,
      motifRetrait: null };
    pieces.push(piece);
    contenus.set(identifiant, Buffer.from(contenu));
    await route.fulfill({ status: 201, json: piece });
  });

  await page.route('**/api/dossier-sante/usagers/*/pieces-jointes/*/contenu', async (route) => {
    const identifiant = new URL(route.request().url()).pathname.split('/').at(-2) ?? '';
    const piece = pieces.find((p) => p['identifiant'] === identifiant);
    await route.fulfill({ status: 200, contentType: String(piece?.['typeDuContenu'] ?? 'application/octet-stream'),
      headers: { 'Content-Disposition': `attachment; filename="${String(piece?.['nomDuFichier'])}"` },
      body: contenus.get(identifiant) ?? Buffer.alloc(0) });
  });

  await page.route('**/api/dossier-sante/usagers/*/pieces-jointes/*/retrait', async (route) => {
    const identifiant = new URL(route.request().url()).pathname.split('/').at(-2) ?? '';
    const piece = pieces.find((p) => p['identifiant'] === identifiant)!;
    Object.assign(piece, { retiree: true, retireePar: 'inf.tremblay', retireeLe: '2026-11-22T16:00:00Z',
      motifRetrait: (route.request().postDataJSON() as { motif: string }).motif });
    await route.fulfill({ json: piece });
  });
}
