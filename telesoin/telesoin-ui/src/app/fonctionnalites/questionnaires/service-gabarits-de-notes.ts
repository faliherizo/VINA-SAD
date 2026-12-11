import { HttpClient } from '@angular/common/http';
import { Injectable, inject, signal } from '@angular/core';
import { firstValueFrom } from 'rxjs';

import { urlApi } from '../../noyau/configuration';
import { Notifications } from '../../noyau/notifications';
import { ValeurDeReferentiel } from '../../partage/selection-referentiel';
import { CiblageDeGabarit, VueGabaritDeNote } from '../../partage/service-redaction-de-note';
import { libellesDeLEcran } from '../../noyau/libelles';
import { LIBELLES_SERVICE_GABARITS_DE_NOTES } from './libelles-service-gabarits-de-notes';

/** Une définition de gabarit; {@code actif} à faux publie une version inactive (forme d'avant US-615). */
export interface DefinitionDeGabarit {
  readonly libelle: string;
  readonly type: string | null;
  readonly texte: string;
  readonly applicabilite: CiblageDeGabarit;
  readonly actif: boolean;
}

/** Le retrait daté et motivé d'une version (critère 4.10, US-615). */
export interface RetraitDeGabarit {
  readonly code: string;
  readonly version: number;
  readonly effectifA: string;
  readonly consigneA: string;
  readonly auteur: string;
  readonly motif: string;
}

/** Où en est une version publiée : proposée, retrait prévu (daté à l'avenir) ou retirée. */
export type EtatDeGabarit = 'PROPOSEE' | 'RETRAIT_PREVU' | 'RETIREE';

/** Une version publiée, telle que l'administration la lit : son état et son retrait s'il en a un. */
export interface VueGabaritAdministre extends VueGabaritDeNote {
  readonly etat: EtatDeGabarit;
  readonly retrait: RetraitDeGabarit | null;
}

/** La situation d'exemple de l'essai; une dimension vide n'y est pas déclarée. */
export interface SituationDExemple {
  readonly profession: string | null;
  readonly roles: readonly string[];
  readonly services: readonly string[];
  readonly programmes: readonly string[];
  readonly territoire: string | null;
  readonly contexte: string | null;
}

/** Ce que le serveur a évalué de l'essai : la version qui serait publiée et son verdict. */
export interface VueEssaiDeGabarit {
  readonly version: number;
  readonly propose: boolean;
  readonly motifs: readonly string[];
  readonly type: string | null;
  readonly texte: string;
}

/**
 * Administration des gabarits de notes (critères 4.9 et 4.10, ADR-0057, ADR-0219) : la liste en vigueur, les
 * types de note qu'un gabarit peut amorcer, l'essai sans publication, la publication d'une version, les versions
 * publiées et le retrait daté et motivé. Le serveur vérifie tout; l'écran affiche son refus tel quel.
 */
@Injectable()
export class ServiceGabaritsDeNotes {
  private readonly t = libellesDeLEcran(LIBELLES_SERVICE_GABARITS_DE_NOTES);
  private readonly http = inject(HttpClient);
  private readonly notifications = inject(Notifications);

  private readonly enVigueur = signal<readonly VueGabaritAdministre[]>([]);
  private readonly typesActifs = signal<readonly ValeurDeReferentiel[]>([]);

  readonly gabarits = this.enVigueur.asReadonly();
  readonly types = this.typesActifs.asReadonly();

  async charger(): Promise<void> {
    await Promise.all([this.chargerLesGabarits(), this.chargerLesTypes()]);
  }

  /** Publie une version : la première, ou la suivante; la précédente reste. */
  async definir(code: string, definition: DefinitionDeGabarit): Promise<boolean> {
    try {
      await firstValueFrom(
        this.http.put(urlApi(`/api/interventions/gabarits/${encodeURIComponent(code)}`), definition),
      );
    } catch {
      return false;
    }
    this.notifications.succes(this.t('ecran.service-gabarits-de-notes.gabarit-enregistre'));
    await this.chargerLesGabarits();
    return true;
  }

  /** Essaie la version que la publication produirait, sur une situation d'exemple; rien n'est écrit. */
  async essayer(code: string, gabarit: DefinitionDeGabarit, situation: SituationDExemple):
    Promise<VueEssaiDeGabarit | null> {
    try {
      return await firstValueFrom(this.http.post<VueEssaiDeGabarit>(
        urlApi(`/api/interventions/gabarits/${encodeURIComponent(code)}/essai`), { gabarit, situation }));
    } catch {
      return null;
    }
  }

  /** Les versions publiées d'un gabarit, la plus récente d'abord, chacune avec son retrait. */
  async versions(code: string): Promise<readonly VueGabaritAdministre[]> {
    try {
      return await firstValueFrom(this.http.get<VueGabaritAdministre[]>(
        urlApi(`/api/interventions/gabarits/${encodeURIComponent(code)}/versions`)));
    } catch {
      return [];
    }
  }

  /** Retire une version, maintenant ou à la date choisie, pour un motif dit; ne se reprend pas. */
  async retirer(code: string, version: number, motif: string, effectifA: string | null): Promise<boolean> {
    try {
      await firstValueFrom(this.http.post(
        urlApi(`/api/interventions/gabarits/${encodeURIComponent(code)}/versions/${version}/retrait`),
        { motif, effectifA }));
    } catch {
      return false;
    }
    this.notifications.succes(this.t('ecran.service-gabarits-de-notes.gabarit-retire'));
    await this.chargerLesGabarits();
    return true;
  }

  private async chargerLesGabarits(): Promise<void> {
    try {
      this.enVigueur.set(
        await firstValueFrom(this.http.get<VueGabaritAdministre[]>(urlApi('/api/interventions/gabarits'))),
      );
    } catch {
      this.enVigueur.set([]);
    }
  }

  private async chargerLesTypes(): Promise<void> {
    try {
      const valeurs = await firstValueFrom(
        this.http.get<ValeurDeReferentiel[]>(urlApi('/api/referentiels/type-d-intervention')),
      );
      this.typesActifs.set(valeurs.filter((valeur) => valeur.active));
    } catch {
      this.typesActifs.set([]);
    }
  }
}
