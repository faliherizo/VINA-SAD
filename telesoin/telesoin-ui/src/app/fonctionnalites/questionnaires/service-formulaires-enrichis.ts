import { HttpClient } from '@angular/common/http';
import { Injectable, inject, signal } from '@angular/core';
import { firstValueFrom } from 'rxjs';

import { urlApi } from '../../noyau/configuration';
import { Notifications } from '../../noyau/notifications';
import { FormulairePublie } from '../../partage/formulaire-dynamique';
import { ApplicabiliteSaisie, SectionSaisie, TypeQuestion, ValidationSaisie } from './service-questionnaires';
import { libellesDeLEcran } from '../../noyau/libelles';
import { LIBELLES_SERVICE_FORMULAIRES_ENRICHIS } from './libelles-service-formulaires-enrichis';

/** Source du dossier qu'un champ peut nommer pour se préremplir (critère 4.4). */
export interface SourceDeclaree {
  readonly code: string;
  readonly libelle: string;
  readonly typeConseille: TypeQuestion;
}

/** Une valeur qu'une dimension d'applicabilité peut nommer (critère 4.9). */
export interface OptionDeDimension {
  readonly code: string;
  readonly libelle: string;
  readonly active: boolean;
}

export type Dimension = keyof ApplicabiliteSaisie;

export type DimensionsOffertes = Readonly<Record<Dimension, readonly OptionDeDimension[]>>;

export interface AnomalieServeur {
  readonly cle: string;
  readonly nature: string;
  readonly code: string;
  readonly message: string;
}

/** Ce que le serveur a évalué de la saisie d'essai — c'est son verdict qui fait foi. */
export interface VueEssai {
  readonly formulaire: FormulairePublie;
  readonly aujourdhui: string;
  readonly posees: readonly string[];
  readonly retenues: Readonly<Record<string, string>>;
  readonly occurrences: Readonly<Record<string, number>>;
  readonly anomalies: readonly AnomalieServeur[];
}

export interface VueRetrait {
  readonly code: string;
  readonly numeroVersion: number;
  readonly effectifA: string;
  readonly consigneA: string;
  readonly auteur: string;
  readonly motif: string;
}

/**
 * Conception enrichie d'un formulaire (lot A3, ADR-0032) : sections, validations croisées, sources de
 * préremplissage, applicabilité, essai en bac à sable et retrait daté d'une version.
 *
 * <p>Comme l'éditeur d'origine, l'écran n'anticipe aucune règle : il envoie, et affiche le refus du
 * serveur tel quel.
 */
@Injectable({ providedIn: 'root' })
export class ServiceFormulairesEnrichis {
  private readonly t = libellesDeLEcran(LIBELLES_SERVICE_FORMULAIRES_ENRICHIS);
  private readonly http = inject(HttpClient);
  private readonly notifications = inject(Notifications);

  private readonly sourcesDeclarees = signal<readonly SourceDeclaree[]>([]);
  private readonly dimensionsOffertes = signal<DimensionsOffertes | null>(null);
  private readonly retraitsConsignes = signal<readonly VueRetrait[]>([]);

  readonly sources = this.sourcesDeclarees.asReadonly();
  readonly dimensions = this.dimensionsOffertes.asReadonly();
  readonly retraits = this.retraitsConsignes.asReadonly();

  async chargerLesSources(): Promise<void> {
    try {
      this.sourcesDeclarees.set(
        await firstValueFrom(
          this.http.get<SourceDeclaree[]>(urlApi('/api/questionnaires/sources-de-preremplissage')),
        ),
      );
    } catch {
      this.sourcesDeclarees.set([]);
    }
  }

  async chargerLesDimensions(): Promise<void> {
    try {
      this.dimensionsOffertes.set(
        await firstValueFrom(
          this.http.get<DimensionsOffertes>(urlApi('/api/questionnaires/applicabilite/dimensions')),
        ),
      );
    } catch {
      this.dimensionsOffertes.set(null);
    }
  }

  async chargerLesRetraits(code: string): Promise<void> {
    try {
      this.retraitsConsignes.set(
        await firstValueFrom(
          this.http.get<VueRetrait[]>(urlApi(`/api/questionnaires/${encodeURIComponent(code)}/retraits`)),
        ),
      );
    } catch {
      this.retraitsConsignes.set([]);
    }
  }

  async structurer(
    code: string,
    sections: readonly SectionSaisie[],
    validations: readonly ValidationSaisie[],
  ): Promise<boolean> {
    return this.agir(
      () =>
        firstValueFrom(
          this.http.put(urlApi(`/api/questionnaires/${encodeURIComponent(code)}/structure`), {
            sections,
            validations,
          }),
        ),
      this.t('ecran.service-formulaires-enrichis.sections-et-validations-enregistrees'),
    );
  }

  async rendreApplicable(code: string, applicabilite: ApplicabiliteSaisie): Promise<boolean> {
    return this.agir(
      () =>
        firstValueFrom(
          this.http.put(
            urlApi(`/api/questionnaires/${encodeURIComponent(code)}/applicabilite`),
            applicabilite,
          ),
        ),
      this.t('ecran.service-formulaires-enrichis.regle-d-applicabilite-enregistree'),
    );
  }

  /** Essai en bac à sable : rien n'est enregistré, ni version ni fiche. */
  async essayer(code: string, reponses: Readonly<Record<string, string>>): Promise<VueEssai | null> {
    try {
      return await firstValueFrom(
        this.http.post<VueEssai>(urlApi(`/api/questionnaires/${encodeURIComponent(code)}/essai`), {
          reponses,
        }),
      );
    } catch {
      // L'intercepteur affiche le refus du serveur (structure fautive, source inconnue).
      return null;
    }
  }

  async retirer(
    code: string,
    numeroVersion: number,
    motif: string,
    effectifA: string | null,
  ): Promise<boolean> {
    const retire = await this.agir(
      () =>
        firstValueFrom(
          this.http.post(
            urlApi(`/api/questionnaires/${encodeURIComponent(code)}/versions/${numeroVersion}/retrait`),
            { motif, effectifA },
          ),
        ),
      this.t('ecran.service-formulaires-enrichis.version-retiree-les-fiches-deja-remplies', { numeroVersion }),
    );
    if (retire) {
      await this.chargerLesRetraits(code);
    }
    return retire;
  }

  private async agir(appel: () => Promise<unknown>, confirmation: string): Promise<boolean> {
    try {
      await appel();
    } catch {
      return false;
    }
    this.notifications.succes(confirmation);
    return true;
  }
}
