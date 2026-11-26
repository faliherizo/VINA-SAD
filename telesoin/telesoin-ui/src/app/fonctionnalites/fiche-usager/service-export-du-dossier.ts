import { HttpClient, HttpErrorResponse, HttpResponse } from '@angular/common/http';
import { Injectable, inject } from '@angular/core';
import { firstValueFrom } from 'rxjs';

import { urlApi } from '../../noyau/configuration';
import { Traduction, livre, libellesDeLEcran } from '../../noyau/libelles';
import { LIBELLES_SERVICE_EXPORT_DU_DOSSIER } from './libelles-service-export-du-dossier';
import { RefusDuServeur } from '../../noyau/refus-du-serveur';

/** L'en-tête qui porte l'empreinte SHA-256 de l'archive (ExportDuDossierController). */
export const ENTETE_EMPREINTE = 'X-Telesoin-Empreinte-Sha256';

/**
 * Les formats d'export du dossier (ADR-0088), un par producteur du serveur : l'archive ZIP (document lisible,
 * JSON par rubrique, manifeste) ou le Bundle FHIR R4 en JSON.
 */
export type FormatDExport = 'ARCHIVE' | 'FHIR_R4';

/** Les formats proposés à l'écran, dans l'ordre où ils s'affichent; le premier est celui par défaut. */
export const FORMATS_D_EXPORT = (traduire: Traduction<keyof typeof LIBELLES_SERVICE_EXPORT_DU_DOSSIER> = livre(LIBELLES_SERVICE_EXPORT_DU_DOSSIER)): readonly { readonly code: FormatDExport; readonly libelle: string }[] => ([
  { code: 'ARCHIVE', get libelle() { return traduire('ecran.service-export-du-dossier.archive-zip-pdf-lisible-json-manifeste'); } },
  { code: 'FHIR_R4', get libelle() { return traduire('ecran.service-export-du-dossier.fhir-r4-json'); } },
]);

/** Le nom proposé quand le serveur n'en donne pas, selon le format. */
const NOMS_PAR_DEFAUT: Readonly<Record<FormatDExport, string>> = {
  ARCHIVE: 'dossier-de-l-usager.zip',
  FHIR_R4: 'dossier-de-l-usager.fhir.json',
};

/** Un fichier reçu : son nom, son empreinte et son contenu. */
export interface ArchiveDuDossier {
  readonly nom: string;
  readonly empreinte: string | null;
  readonly contenu: Blob;
}

/** Un export refusé ou en panne, dit en clair à la personne. */
export class ExportImpossible extends Error {}

/**
 * Export complet du dossier d'un usager (critère 3.8, ADR-0054) : une archive ZIP — document lisible,
 * contenu structuré par rubrique, manifeste — ou un Bundle FHIR R4 (critère 22.2, ADR-0088), enregistré sous le
 * nom que le serveur lui donne.
 */
@Injectable({ providedIn: 'root' })
export class ServiceExportDuDossier {
  private readonly t = libellesDeLEcran(LIBELLES_SERVICE_EXPORT_DU_DOSSIER);
  private readonly http = inject(HttpClient);
  private readonly refus = inject(RefusDuServeur);

  async exporter(usager: string, format: FormatDExport = 'ARCHIVE'): Promise<ArchiveDuDossier> {
    let reponse: HttpResponse<Blob>;
    try {
      reponse = await firstValueFrom(
        this.http.get(urlApi(`/api/registre-usagers/${encodeURIComponent(usager)}/dossier/export`), {
          params: { format },
          responseType: 'blob',
          observe: 'response',
        }),
      );
    } catch (erreur) {
      throw new ExportImpossible(await messageDeLErreur(erreur, this.t, this.refus));
    }
    return {
      nom: nomDuFichier(reponse, format),
      empreinte: reponse.headers.get(ENTETE_EMPREINTE),
      contenu: reponse.body!,
    };
  }

  /** Remet l'archive au navigateur, qui l'enregistre sous son nom. */
  enregistrer(archive: ArchiveDuDossier): void {
    const url = URL.createObjectURL(archive.contenu);
    try {
      const lien = document.createElement('a');
      lien.href = url;
      lien.download = archive.nom;
      lien.click();
    } finally {
      URL.revokeObjectURL(url);
    }
  }
}

export function nomDuFichier(reponse: HttpResponse<Blob>, format: FormatDExport = 'ARCHIVE'): string {
  const disposition = reponse.headers.get('Content-Disposition') ?? '';
  return /filename="([^"]+)"/.exec(disposition)?.[1] ?? NOMS_PAR_DEFAUT[format];
}

/**
 * Ce que la personne doit savoir d'un échec : pourquoi, et quoi faire. Les refus connus ont leur phrase;
 * sinon, le détail rédigé par le serveur (réponse `problem+json`, reçue ici en Blob), ou une phrase générale.
 */
export async function messageDeLErreur(erreur: unknown, traduire: Traduction<keyof typeof LIBELLES_SERVICE_EXPORT_DU_DOSSIER> = livre(LIBELLES_SERVICE_EXPORT_DU_DOSSIER), refus?: RefusDuServeur): Promise<string> {
  if (!(erreur instanceof HttpErrorResponse)) {
    return traduire('ecran.service-export-du-dossier.l-export-du-dossier-a-echoue-reessayez-si');
  }
  switch (erreur.status) {
    case 0:
      return traduire('ecran.service-export-du-dossier.le-service-est-injoignable-verifiez-votre');
    case 403:
      return traduire('ecran.service-export-du-dossier.vous-n-avez-pas-la-permission-d-exporter');
    case 404:
      return traduire('ecran.service-export-du-dossier.cet-usager-est-introuvable-dans-votre');
    default: {
      const probleme = await detailDu(erreur.error);
      // Reçu en Blob, le refus échappe à l'intercepteur : on le déclare, avec sa langue (ADR-0121).
      if (probleme !== null) refus?.recevoir(probleme.detail, probleme.langue);
      return probleme?.detail ?? traduire('ecran.service-export-du-dossier.l-export-du-dossier-a-echoue-reessayez-si');
    }
  }
}

async function detailDu(corps: unknown): Promise<{ detail: string; langue: unknown } | null> {
  if (!(corps instanceof Blob)) {
    return null;
  }
  try {
    const probleme = JSON.parse(await corps.text()) as { detail?: unknown; langue?: unknown };
    return typeof probleme.detail === 'string' && probleme.detail.trim() !== ''
      ? { detail: probleme.detail, langue: probleme.langue }
      : null;
  } catch {
    return null;
  }
}
