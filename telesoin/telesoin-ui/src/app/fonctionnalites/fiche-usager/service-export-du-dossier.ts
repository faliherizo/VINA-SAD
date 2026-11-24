import { HttpClient, HttpErrorResponse, HttpResponse } from '@angular/common/http';
import { Injectable, inject } from '@angular/core';
import { firstValueFrom } from 'rxjs';

import { urlApi } from '../../noyau/configuration';

/** L'en-tête qui porte l'empreinte SHA-256 de l'archive (ExportDuDossierController). */
export const ENTETE_EMPREINTE = 'X-Telesoin-Empreinte-Sha256';

/**
 * Les formats d'export du dossier (ADR-0088), un par producteur du serveur : l'archive ZIP (document lisible,
 * JSON par rubrique, manifeste) ou le Bundle FHIR R4 en JSON.
 */
export type FormatDExport = 'ARCHIVE' | 'FHIR_R4';

/** Les formats proposés à l'écran, dans l'ordre où ils s'affichent; le premier est celui par défaut. */
export const FORMATS_D_EXPORT: readonly { readonly code: FormatDExport; readonly libelle: string }[] = [
  { code: 'ARCHIVE', libelle: 'Archive ZIP (PDF lisible, JSON, manifeste)' },
  { code: 'FHIR_R4', libelle: 'FHIR R4 (JSON)' },
];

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
  private readonly http = inject(HttpClient);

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
      throw new ExportImpossible(await messageDeLErreur(erreur));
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
export async function messageDeLErreur(erreur: unknown): Promise<string> {
  if (!(erreur instanceof HttpErrorResponse)) {
    return "L'export du dossier a échoué. Réessayez; si l'échec persiste, signalez-le au soutien.";
  }
  switch (erreur.status) {
    case 0:
      return "Le service est injoignable. Vérifiez votre connexion, puis réessayez.";
    case 403:
      return "Vous n'avez pas la permission d'exporter ce dossier, ou cet usager n'est pas suivi par vos équipes. "
        + "Adressez-vous à l'administration de votre établissement.";
    case 404:
      return "Cet usager est introuvable dans votre établissement.";
    default:
      return (await detailDu(erreur.error))
        ?? "L'export du dossier a échoué. Réessayez; si l'échec persiste, signalez-le au soutien.";
  }
}

async function detailDu(corps: unknown): Promise<string | null> {
  if (!(corps instanceof Blob)) {
    return null;
  }
  try {
    const probleme = JSON.parse(await corps.text()) as { detail?: unknown };
    return typeof probleme.detail === 'string' && probleme.detail.trim() !== '' ? probleme.detail : null;
  } catch {
    return null;
  }
}
