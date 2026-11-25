import { HttpClient, HttpParams } from '@angular/common/http';
import { Injectable, inject, signal } from '@angular/core';
import { firstValueFrom } from 'rxjs';

import { urlApi } from '../../noyau/configuration';
import { Notifications } from '../../noyau/notifications';
import { libellesDeLEcran, Traduction, livre } from '../../noyau/libelles';
import { LIBELLES_SERVICE_EXTRACTION } from './libelles-service-extraction';

export interface ColonneDecrite {
  readonly nom: string;
  readonly description: string;
  readonly type: string;
}

export interface JeuDecrit {
  readonly nom: string;
  readonly description: string;
  readonly colonnes: readonly ColonneDecrite[];
}

/**
 * Extraction des jeux de données d'évaluation (lot B).
 *
 * <p>L'export passe par le client HTTP plutôt que par un lien : l'identité voyage aujourd'hui dans
 * des en-têtes, qu'un lien ne porterait pas — et demain dans un témoin, où la contrainte disparaîtra
 * sans que cet écran change.
 */
/** Formats offerts. Chacun sert un usage que les autres servent mal. */
export type FormatExtraction = 'csv' | 'json' | 'xlsx' | 'pdf';

export const FORMATS = (traduire: Traduction<keyof typeof LIBELLES_SERVICE_EXTRACTION> = livre(LIBELLES_SERVICE_EXTRACTION)): readonly {
  readonly code: FormatExtraction;
  readonly libelle: string;
  /** Suffixe de l'adresse, écrit en toutes lettres — c'est lui qui distingue les points d'entrée. */
  readonly suffixe: string;
}[] => ([
  { code: 'csv', get libelle() { return traduire('ecran.service-extraction.csv-se-recharge-dans-n-importe-quel-outil'); }, suffixe: '.csv' },
  {
    code: 'xlsx',
    get libelle() { return traduire('ecran.service-extraction.classeur-porte-ses-types-sans-surprise'); },
    suffixe: '.xlsx',
  },
  { code: 'json', get libelle() { return traduire('ecran.service-extraction.json-se-consomme-par-programme'); }, suffixe: '.json' },
  { code: 'pdf', get libelle() { return traduire('ecran.service-extraction.pdf-piece-a-deposer-non-a-analyser'); }, suffixe: '.pdf' },
]);

@Injectable({ providedIn: 'root' })
export class ServiceExtraction {
  private readonly t = libellesDeLEcran(LIBELLES_SERVICE_EXTRACTION);
  private readonly http = inject(HttpClient);
  private readonly notifications = inject(Notifications);

  private readonly jeux = signal<readonly JeuDecrit[]>([]);
  private readonly chargementEnCours = signal(false);
  private readonly extractionEnCours = signal<string | null>(null);

  readonly dictionnaire = this.jeux.asReadonly();
  readonly enChargement = this.chargementEnCours.asReadonly();
  readonly jeuEnCours = this.extractionEnCours.asReadonly();

  async rafraichir(): Promise<void> {
    this.chargementEnCours.set(true);
    try {
      this.jeux.set(
        await firstValueFrom(
          this.http.get<readonly JeuDecrit[]>(urlApi('/api/extraction/dictionnaire')),
        ),
      );
    } catch {
      this.jeux.set([]);
    } finally {
      this.chargementEnCours.set(false);
    }
  }

  /**
   * Récupère le jeu puis le remet à l'utilisateur. Le serveur diffuse la réponse en continu ; le
   * navigateur, lui, doit disposer du fichier complet avant de l'enregistrer.
   *
   * <p>Quatre formats, et chacun pour un usage distinct — les confondre conduit à en offrir un
   * seul, donc le mauvais une fois sur deux : le <strong>CSV</strong> se recharge dans n'importe
   * quel outil ; le <strong>JSON</strong> se consomme par programme sans deviner un séparateur ;
   * le <strong>classeur</strong> porte ses types, ce qui évite qu'un tableur transforme un numéro
   * de série en notation scientifique ; le <strong>PDF</strong> ne s'analyse pas mais se dépose à
   * un dossier, et sa mise en page ne dépend pas du logiciel qui l'ouvre.
   */
  async extraire(
    nomDuJeu: string,
    debut: string,
    fin: string,
    format: FormatExtraction = 'csv',
  ): Promise<void> {
    this.extractionEnCours.set(nomDuJeu);
    try {
      const suffixe = FORMATS(this.t).find((choix) => choix.code === format)?.suffixe ?? '.csv';

      const parametres = new HttpParams()
        .set('debut', new Date(debut).toISOString())
        .set('fin', new Date(fin).toISOString());

      const contenu = await firstValueFrom(
        this.http.get(urlApi(`/api/extraction/${encodeURIComponent(nomDuJeu)}${suffixe}`), {
          params: parametres,
          responseType: 'blob',
        }),
      );

      this.enregistrer(contenu, `${nomDuJeu}-${debut}-${fin}${suffixe}`);
      this.notifications.succes(
        this.t('ecran.service-extraction.jeu-extrait', { nomDuJeu }),
        this.t('ecran.service-extraction.les-identifiants-d-usagers-y'),
      );
    } catch {
      // L'intercepteur d'erreurs a déjà informé l'utilisateur.
    } finally {
      this.extractionEnCours.set(null);
    }
  }

  private enregistrer(contenu: Blob, nomDuFichier: string): void {
    const url = URL.createObjectURL(contenu);
    try {
      const lien = document.createElement('a');
      lien.href = url;
      lien.download = nomDuFichier;
      lien.click();
    } finally {
      URL.revokeObjectURL(url);
    }
  }
}
