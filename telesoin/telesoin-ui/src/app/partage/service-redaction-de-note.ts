import { HttpClient, HttpParams } from '@angular/common/http';
import { Injectable, inject } from '@angular/core';
import { Observable, firstValueFrom, map } from 'rxjs';

import { urlApi } from '../noyau/configuration';
import { Notifications } from '../noyau/notifications';
import { ValeurDeReferentiel } from './selection-referentiel';
import { libellesDeLEcran } from '../noyau/libelles';
import { LIBELLES_SERVICE_REDACTION_DE_NOTE } from './libelles-service-redaction-de-note';

/** Un brouillon de note (critère 4.5, ADR-0057) : lu par son seul auteur, jamais par d'autres. */
export interface VueBrouillonDeNote {
  readonly identifiant: string;
  readonly gabarit: string | null;
  readonly type: string | null;
  readonly texte: string;
  readonly dureeMinutes: number | null;
  readonly realiseeA: string | null;
  readonly statut: string;
  readonly ouvertA: string;
  readonly modifieA: string;
  readonly note: string | null;
  /** Service offert au titre duquel l'intervention est faite, s'il est précisé (critère 3.6). */
  readonly service: string | null;
}

/** Ce que la rédaction a produit jusqu'ici; tout peut manquer, le serveur ne l'exige qu'à l'inscription. */
export interface ContenuDeBrouillon {
  readonly type: string | null;
  readonly texte: string;
  readonly dureeMinutes: number | null;
  readonly service: string | null;
}

/** Règle d'applicabilité d'un gabarit, dimension par dimension (critère 4.9). */
export interface CiblageDeGabarit {
  readonly professions: readonly string[];
  readonly roles: readonly string[];
  readonly services: readonly string[];
  readonly programmes: readonly string[];
  readonly territoires: readonly string[];
  readonly contextes: readonly string[];
}

/** Un gabarit de note : son texte de départ, le type qu'il amorce et son ciblage (critère 4.9). */
export interface VueGabaritDeNote {
  readonly code: string;
  readonly version: number;
  readonly libelle: string;
  readonly type: string | null;
  readonly texte: string;
  readonly applicabilite: CiblageDeGabarit;
  readonly actif: boolean;
  readonly definiPar: string;
  readonly definiA: string;
}

/**
 * Rédaction progressive d'une note d'intervention et gabarits proposés (critères 4.5 et 4.9, ADR-0057).
 *
 * <p>Le serveur fait foi : il dit quels gabarits s'appliquent, garde le brouillon, et vérifie la note à
 * l'inscription. L'écran n'anticipe aucune règle; un refus est expliqué par l'intercepteur, et le brouillon
 * reste tel quel.
 */
@Injectable()
export class ServiceRedactionDeNote {
  private readonly t = libellesDeLEcran(LIBELLES_SERVICE_REDACTION_DE_NOTE);
  private readonly http = inject(HttpClient);
  private readonly notifications = inject(Notifications);

  async brouillons(usager: string): Promise<readonly VueBrouillonDeNote[]> {
    return this.lire(this.http.get<VueBrouillonDeNote[]>(this.adresse(usager)), []);
  }

  async gabaritsProposes(usager: string, contexte: string): Promise<readonly VueGabaritDeNote[]> {
    return this.lire(
      this.http.get<VueGabaritDeNote[]>(urlApi(`/api/interventions/usagers/${encodeURIComponent(usager)}/gabarits`), {
        params: contexte ? new HttpParams().set('contexte', contexte) : undefined,
      }),
      [],
    );
  }

  /** Les contextes d'intervention actifs que la personne peut déclarer — une dimension du ciblage. */
  async contextes(): Promise<readonly ValeurDeReferentiel[]> {
    const valeurs = await this.lire(
      this.http.get<ValeurDeReferentiel[]>(urlApi('/api/referentiels/contexte-d-intervention')),
      [],
    );
    return valeurs.filter((valeur) => valeur.active);
  }

  /** Les services offerts actifs de l'établissement, au titre desquels une intervention se consigne (critère 3.6). */
  async services(): Promise<readonly ValeurDeReferentiel[]> {
    const valeurs = await this.lire(this.http.get<ValeurDeReferentiel[]>(urlApi('/api/referentiels/service-offert')), []);
    return valeurs.filter((valeur) => valeur.active);
  }

  async ouvrir(usager: string, gabarit: string | null, contexte: string): Promise<VueBrouillonDeNote | null> {
    return this.lire(
      this.http.post<VueBrouillonDeNote>(this.adresse(usager), { gabarit, contexte: contexte || null }),
      null,
    );
  }

  async reprendre(usager: string, identifiant: string): Promise<VueBrouillonDeNote | null> {
    return this.lire(this.http.get<VueBrouillonDeNote>(this.adresse(usager, identifiant)), null);
  }

  async enregistrer(
    usager: string,
    identifiant: string,
    contenu: ContenuDeBrouillon,
  ): Promise<VueBrouillonDeNote | null> {
    return this.lire(this.http.put<VueBrouillonDeNote>(this.adresse(usager, identifiant), contenu), null);
  }

  async supprimer(usager: string, identifiant: string): Promise<boolean> {
    return this.reussir(this.http.delete(this.adresse(usager, identifiant)));
  }

  /** Inscrit le brouillon en note, par un geste explicite : la note entre au dossier, en ajout seul. */
  async inscrire(usager: string, identifiant: string): Promise<boolean> {
    const inscrite = await this.reussir(this.http.post(`${this.adresse(usager, identifiant)}/inscription`, {}));
    if (inscrite) {
      this.notifications.succes(this.t('ecran.service-redaction-de-note.note-inscrite-au-dossier'));
    }
    return inscrite;
  }

  private adresse(usager: string, identifiant?: string): string {
    const base = `/api/interventions/usagers/${encodeURIComponent(usager)}/brouillons`;
    return urlApi(identifiant ? `${base}/${encodeURIComponent(identifiant)}` : base);
  }

  private async lire<T>(appel: Observable<T>, repli: T): Promise<T> {
    try {
      return await firstValueFrom(appel);
    } catch {
      // Le refus est expliqué par l'intercepteur; rien de ce qui est à l'écran n'est perdu.
      return repli;
    }
  }

  private async reussir(appel: Observable<unknown>): Promise<boolean> {
    return (await this.lire(appel.pipe(map(() => true)), false)) === true;
  }
}
