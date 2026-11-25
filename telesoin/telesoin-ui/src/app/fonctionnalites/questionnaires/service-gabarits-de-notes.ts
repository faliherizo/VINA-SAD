import { HttpClient } from '@angular/common/http';
import { Injectable, inject, signal } from '@angular/core';
import { firstValueFrom } from 'rxjs';

import { urlApi } from '../../noyau/configuration';
import { Notifications } from '../../noyau/notifications';
import { ValeurDeReferentiel } from '../../partage/selection-referentiel';
import { CiblageDeGabarit, VueGabaritDeNote } from '../../partage/service-redaction-de-note';
import { libellesDeLEcran } from '../../noyau/libelles';
import { LIBELLES_SERVICE_GABARITS_DE_NOTES } from './libelles-service-gabarits-de-notes';

/** Une définition de gabarit; {@code actif} à faux le retire (une version de plus, l'ancienne reste). */
export interface DefinitionDeGabarit {
  readonly libelle: string;
  readonly type: string | null;
  readonly texte: string;
  readonly applicabilite: CiblageDeGabarit;
  readonly actif: boolean;
}

/**
 * Administration des gabarits de notes (critère 4.9, ADR-0057) : la liste en vigueur, les types de note
 * qu'un gabarit peut amorcer, et la définition d'une version. Le serveur vérifie les codes du ciblage et le
 * type; l'écran affiche son refus tel quel.
 */
@Injectable()
export class ServiceGabaritsDeNotes {
  private readonly t = libellesDeLEcran(LIBELLES_SERVICE_GABARITS_DE_NOTES);
  private readonly http = inject(HttpClient);
  private readonly notifications = inject(Notifications);

  private readonly enVigueur = signal<readonly VueGabaritDeNote[]>([]);
  private readonly typesActifs = signal<readonly ValeurDeReferentiel[]>([]);

  readonly gabarits = this.enVigueur.asReadonly();
  readonly types = this.typesActifs.asReadonly();

  async charger(): Promise<void> {
    await Promise.all([this.chargerLesGabarits(), this.chargerLesTypes()]);
  }

  async definir(code: string, definition: DefinitionDeGabarit): Promise<boolean> {
    try {
      await firstValueFrom(
        this.http.put(urlApi(`/api/interventions/gabarits/${encodeURIComponent(code)}`), definition),
      );
    } catch {
      return false;
    }
    this.notifications.succes(this.t(definition.actif ? 'ecran.service-gabarits-de-notes.gabarit-enregistre' : 'ecran.service-gabarits-de-notes.gabarit-retire'));
    await this.chargerLesGabarits();
    return true;
  }

  private async chargerLesGabarits(): Promise<void> {
    try {
      this.enVigueur.set(await firstValueFrom(this.http.get<VueGabaritDeNote[]>(urlApi('/api/interventions/gabarits'))));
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
