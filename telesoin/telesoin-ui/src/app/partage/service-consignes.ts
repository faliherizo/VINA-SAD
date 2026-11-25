import { HttpClient, HttpParams } from '@angular/common/http';
import { Injectable, inject } from '@angular/core';
import { firstValueFrom } from 'rxjs';

import { urlApi } from '../noyau/configuration';
import { Traduction, livre } from '../noyau/libelles';
import { LIBELLES_SERVICE_CONSIGNES } from './libelles-service-consignes';

/** Référentiel des catégories de consigne (ConfigurationReferentiels, ADR-0026). */
export const CATEGORIE_DE_CONSIGNE = 'categorie-de-consigne-de-securite';

export interface CategorieDeConsigne {
  readonly id: string;
  readonly code: string;
  readonly libelle: string;
  readonly active: boolean;
}

/** Une consigne de sécurité (critère 3.5) : en vigueur, à venir, échue ou retirée avec son motif. */
export interface ConsigneDeSecurite {
  readonly identifiant: string;
  readonly usager: string;
  readonly categorie: CategorieDeConsigne;
  readonly texte: string;
  readonly debut: string;
  readonly fin?: string | null;
  readonly auteur: string;
  readonly consigneeA: string;
  readonly enVigueur: boolean;
  readonly retiree: boolean;
  readonly retireePar?: string | null;
  readonly retireeA?: string | null;
  readonly motifDeRetrait?: string | null;
}

export interface SaisieConsigne {
  categorie: string;
  texte: string;
  debut: string;
  fin: string;
}

/** Ce que dit l'état d'une consigne, en clair : jamais par la seule couleur. */
export function etatEnClair(consigne: ConsigneDeSecurite, traduire: Traduction<keyof typeof LIBELLES_SERVICE_CONSIGNES> = livre(LIBELLES_SERVICE_CONSIGNES)): string {
  if (consigne.retiree) {
    return traduire('ecran.service-consignes.retiree');
  }
  return traduire(consigne.enVigueur ? 'ecran.service-consignes.en-vigueur' : 'ecran.service-consignes.hors-periode');
}

/**
 * Consignes de sécurité (critère 3.5 du Devis, ADR-0026), partagées entre la fiche usager et les
 * dossiers qui les mettent en évidence.
 */
@Injectable({ providedIn: 'root' })
export class ServiceConsignes {
  private readonly http = inject(HttpClient);

  /** En vigueur aujourd'hui, au calendrier de l'établissement; toutes sur demande. */
  consignes(usager: string, toutes = false): Promise<ConsigneDeSecurite[]> {
    return firstValueFrom(
      this.http.get<ConsigneDeSecurite[]>(this.adresse(usager), {
        params: new HttpParams().set('toutes', toutes),
      }),
    );
  }

  consigner(usager: string, saisie: SaisieConsigne): Promise<ConsigneDeSecurite> {
    return firstValueFrom(
      this.http.post<ConsigneDeSecurite>(this.adresse(usager), {
        categorie: saisie.categorie || null,
        texte: saisie.texte,
        debut: saisie.debut || null,
        fin: saisie.fin || null,
      }),
    );
  }

  async retirer(usager: string, consigne: string, motif: string): Promise<void> {
    await firstValueFrom(
      this.http.post(`${this.adresse(usager)}/${encodeURIComponent(consigne)}/retrait`, { motif }),
    );
  }

  categories(): Promise<CategorieDeConsigne[]> {
    return firstValueFrom(this.http.get<CategorieDeConsigne[]>(urlApi(`/api/referentiels/${CATEGORIE_DE_CONSIGNE}`)));
  }

  private adresse(usager: string): string {
    return urlApi(`/api/registre-usagers/${encodeURIComponent(usager)}/consignes-de-securite`);
  }
}
