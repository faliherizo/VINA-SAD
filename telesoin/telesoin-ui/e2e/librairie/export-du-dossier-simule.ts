import { Page } from '@playwright/test';

/**
 * Doublure de l'export complet du dossier d'un usager (lot B4, critère 3.8, ADR-0054).
 *
 * <p>Le serveur rend une archive ZIP, son nom dans `Content-Disposition` et son empreinte SHA-256 dans
 * `X-Telesoin-Empreinte-Sha256`. La doublure rend des octets fixes — l'écran ne lit pas l'archive, il la
 * remet au navigateur — et l'empreinte de ces octets. L'usager « refusé » reçoit un 403 `problem+json`,
 * comme le serveur le fait à qui n'a pas la permission d'exporter ou n'a pas l'usager dans ses équipes.
 *
 * <p>Sur `?format=FHIR_R4` (ADR-0088), elle rend un Bundle FHIR minimal en `application/fhir+json`, nommé
 * `.fhir.json`, avec l'empreinte de ses octets.
 */

/** Usager dont l'export est refusé, pour éprouver le message d'erreur. */
export const USAGER_A_L_EXPORT_REFUSE = '22222222-2222-4222-8222-222222222222';

/** Empreinte SHA-256 des octets « PK » que rend la doublure. */
export const EMPREINTE_DE_L_ARCHIVE_SIMULEE = 'fcab7fcc2b4cffd9bb45003bfc2e468a04ef6f77ca8200a7341f027631584d25';

/** Le Bundle FHIR que rend la doublure, et l'empreinte SHA-256 de ses octets. */
const BUNDLE_SIMULE = '{"resourceType":"Bundle","type":"document"}';
export const EMPREINTE_DU_BUNDLE_SIMULE = 'c54ecd2eaf05c5576c30138cf66aa6e8d850c8b29be688a21111c207f9879403';

export async function simulerLExportDuDossier(page: Page): Promise<void> {
  // Une expression, non un motif : l'écran ajoute toujours `?format=…`, que le motif `**/export` refuserait.
  await page.route(/\/api\/registre-usagers\/[^/]+\/dossier\/export(\?.*)?$/, async (route) => {
    const adresse = new URL(route.request().url());
    const usager = adresse.pathname.split('/')[3];
    if (usager === USAGER_A_L_EXPORT_REFUSE) {
      await route.fulfill({
        status: 403,
        contentType: 'application/problem+json',
        json: { title: 'Accès refusé', detail: 'Permission requise absente : usager.dossier.exporter' },
      });
      return;
    }
    if (adresse.searchParams.get('format') === 'FHIR_R4') {
      await route.fulfill({
        status: 200,
        contentType: 'application/fhir+json',
        headers: {
          'Content-Disposition': `attachment; filename="dossier-${usager}-2026-11-20.fhir.json"`,
          'Cache-Control': 'no-store',
          'X-Telesoin-Empreinte-Sha256': EMPREINTE_DU_BUNDLE_SIMULE,
        },
        body: BUNDLE_SIMULE,
      });
      return;
    }
    await route.fulfill({
      status: 200,
      contentType: 'application/zip',
      headers: {
        'Content-Disposition': `attachment; filename="dossier-${usager}-2026-11-20.zip"`,
        'Cache-Control': 'no-store',
        'X-Telesoin-Empreinte-Sha256': EMPREINTE_DE_L_ARCHIVE_SIMULEE,
      },
      body: Buffer.from('PK'),
    });
  });
}
