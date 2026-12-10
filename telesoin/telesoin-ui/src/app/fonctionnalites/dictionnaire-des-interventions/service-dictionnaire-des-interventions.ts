import { HttpClient } from '@angular/common/http';
import { Injectable, inject } from '@angular/core';
import { firstValueFrom } from 'rxjs';

import { urlApi } from '../../noyau/configuration';
import { Traduction, livre } from '../../noyau/libelles';
import { LIBELLES_SERVICE_DICTIONNAIRE_DES_INTERVENTIONS } from './libelles-service-dictionnaire-des-interventions';

export const UNITE_DE_MESURE = 'unite-de-mesure';
export const NOMENCLATURE_EXTERNE = 'nomenclature-externe';

/** Les deux référentiels que le dictionnaire documente, nommés en clair. */
export const LISTES_DOCUMENTEES = (traduire: Traduction<keyof typeof LIBELLES_SERVICE_DICTIONNAIRE_DES_INTERVENTIONS> = livre(LIBELLES_SERVICE_DICTIONNAIRE_DES_INTERVENTIONS)): Readonly<Record<string, string>> => ({
  get 'type-d-intervention'() { return traduire('ecran.service-dictionnaire-des-interventions.types-d-intervention'); },
  get 'service-offert'() { return traduire('ecran.service-dictionnaire-des-interventions.services-offerts'); },
});

export interface ChoixDuDictionnaire {
  readonly identifiant: string;
  readonly code: string;
  readonly libelle: string;
}

export interface CorrespondanceLue {
  readonly identifiant: string;
  readonly nomenclature: ChoixDuDictionnaire;
  readonly code: string;
  readonly libelle: string | null;
  readonly valideDu: string;
  readonly valideAu: string | null;
  readonly enVigueur: boolean;
  /** Retirée, saisie par erreur : elle n'a valu aucun jour, et reste lisible (US-608). */
  readonly retiree: boolean;
}

/** Une valeur documentable : ce que tient son référentiel, puis ce que le dictionnaire y ajoute. */
export interface FicheDuDictionnaire {
  readonly type: string;
  readonly valeur: string;
  readonly code: string;
  readonly libelle: string;
  readonly active: boolean;
  readonly codeExterne: string | null;
  readonly definition: string | null;
  readonly unite: ChoixDuDictionnaire | null;
  readonly dureeNormeeMinutes: number | null;
  readonly valideDu: string | null;
  readonly valideAu: string | null;
  readonly correspondances: readonly CorrespondanceLue[];
}

export interface SaisieDeDefinition {
  readonly definition: string;
  readonly unite: string | null;
  readonly dureeNormeeMinutes: number | null;
  readonly valideDu: string | null;
  readonly valideAu: string | null;
}

export interface SaisieDeCorrespondance {
  readonly nomenclature: string;
  readonly code: string;
  readonly libelle: string | null;
  readonly valideDu: string | null;
  readonly valideAu: string | null;
}

export interface OptionDeReferentiel {
  readonly id: string;
  readonly code: string;
  readonly libelle: string;
}

/** Un texte vide part comme « aucun » : c'est le serveur qui dit s'il fallait une valeur. */
export function texteOuRien(texte: string | null | undefined): string | null {
  const nettoye = (texte ?? '').trim();
  return nettoye ? nettoye : null;
}

/** Une durée saisie : un entier positif, ou rien. */
export function dureeOuRien(saisie: string | number | null | undefined): number | null {
  if (saisie === null || saisie === undefined || `${saisie}`.trim() === '') {
    return null;
  }
  const nombre = Number(saisie);
  return Number.isInteger(nombre) ? nombre : null;
}

/** L'état d'une fiche, dit en clair dans la liste. */
export function etatDeLaFiche(fiche: FicheDuDictionnaire, traduire: Traduction<keyof typeof LIBELLES_SERVICE_DICTIONNAIRE_DES_INTERVENTIONS> = livre(LIBELLES_SERVICE_DICTIONNAIRE_DES_INTERVENTIONS)): string {
  if (!fiche.definition) {
    return traduire('ecran.service-dictionnaire-des-interventions.a-documenter');
  }
  const enVigueur = fiche.correspondances.filter((correspondance) => correspondance.enVigueur).length;
  return traduire('ecran.service-dictionnaire-des-interventions.documentee-correspondance-s-en-vigueur', { enVigueur });
}

/**
 * Dictionnaire des interventions et des services (critère 11.4 du Devis, ADR-0034). Chaque geste part à
 * son adresse; les listes d'unités et de nomenclatures se lisent dans les référentiels, comme partout.
 */
@Injectable({ providedIn: 'root' })
export class ServiceDictionnaireDesInterventions {
  private readonly http = inject(HttpClient);

  consulter(): Promise<FicheDuDictionnaire[]> {
    return firstValueFrom(this.http.get<FicheDuDictionnaire[]>(urlApi('/api/dictionnaire-des-interventions')));
  }

  options(type: string): Promise<OptionDeReferentiel[]> {
    return firstValueFrom(this.http.get<OptionDeReferentiel[]>(urlApi(`/api/referentiels/${type}`)));
  }

  definir(fiche: FicheDuDictionnaire, saisie: SaisieDeDefinition): Promise<unknown> {
    return firstValueFrom(this.http.put(urlApi(this.adresse(fiche)), saisie));
  }

  ajouterUneCorrespondance(fiche: FicheDuDictionnaire, saisie: SaisieDeCorrespondance): Promise<unknown> {
    return firstValueFrom(this.http.post(urlApi(`${this.adresse(fiche)}/correspondances`), saisie));
  }

  fermerUneCorrespondance(fiche: FicheDuDictionnaire, correspondance: string, le: string | null): Promise<unknown> {
    return firstValueFrom(
      this.http.post(
        urlApi(`${this.adresse(fiche)}/correspondances/${encodeURIComponent(correspondance)}/fermeture`),
        { le: texteOuRien(le) },
      ),
    );
  }

  retirerUneCorrespondance(fiche: FicheDuDictionnaire, correspondance: string): Promise<unknown> {
    return firstValueFrom(
      this.http.post(urlApi(`${this.adresse(fiche)}/correspondances/${encodeURIComponent(correspondance)}/retrait`), {}),
    );
  }

  adresseCsv(): string {
    return urlApi('/api/dictionnaire-des-interventions/csv');
  }

  private adresse(fiche: FicheDuDictionnaire): string {
    return `/api/dictionnaire-des-interventions/${encodeURIComponent(fiche.type)}/${encodeURIComponent(fiche.valeur)}`;
  }
}
