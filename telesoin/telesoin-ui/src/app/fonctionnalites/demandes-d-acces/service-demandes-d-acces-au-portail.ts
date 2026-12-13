import { HttpClient, HttpParams } from '@angular/common/http';
import { Injectable, inject } from '@angular/core';
import { firstValueFrom } from 'rxjs';

import { urlApi } from '../../noyau/configuration';
import { Page } from '../../partage/modeles-pagination';
import { LIGNES_PAR_PAGE } from '../../partage/pagination-locale';

/** Une demande d'accès en attente : ce que l'usager a saisi, rien de plus (aucune donnée clinique). */
export interface DemandeEnAttente {
  readonly identifiant: string;
  readonly prenom: string;
  readonly nom: string;
  readonly dateDeNaissance: string;
  readonly courriel: string;
  readonly recueA: string;
  readonly echeance: string;
  readonly etat: 'EN_ATTENTE';
}

/** Une fiche proposée au rapprochement : son nom affiché, sa date de naissance, son NAM formaté. */
export interface FicheProposee {
  readonly identifiant: string;
  readonly nomAffichage: string;
  readonly namFormate?: string;
  readonly dateDeNaissance?: string;
}

/** Les suggestions de fiches, comme le sélecteur d'usager : dix au plus. */
const FICHES_PROPOSEES = 10;

/**
 * La file des demandes d'accès au portail (US-650, ADR-0244), côté personnel : lire la file, rapprocher une demande
 * d'une fiche et l'accepter, ou la rejeter avec un motif. Les refus du serveur sont annoncés par l'intercepteur, avec
 * leur détail traduit.
 */
@Injectable({ providedIn: 'root' })
export class ServiceDemandesDAccesAuPortail {
  private readonly http = inject(HttpClient);

  file(page = 0): Promise<Page<DemandeEnAttente>> {
    const parametres = new HttpParams().set('page', page).set('taille', LIGNES_PAR_PAGE);
    return firstValueFrom(
      this.http.get<Page<DemandeEnAttente>>(urlApi('/api/demandes-d-acces/file'), { params: parametres }),
    );
  }

  async fiches(terme: string): Promise<readonly FicheProposee[]> {
    const parametres = new HttpParams().set('terme', terme.trim()).set('page', 0).set('taille', FICHES_PROPOSEES);
    const page = await firstValueFrom(
      this.http.get<Page<FicheProposee>>(urlApi('/api/registre-usagers'), { params: parametres }),
    );
    return page.elements;
  }

  async accepter(demande: string, usager: string): Promise<void> {
    await firstValueFrom(
      this.http.post(urlApi(`/api/demandes-d-acces/${encodeURIComponent(demande)}/acceptation`), { usager }),
    );
  }

  async rejeter(demande: string, motif: string): Promise<void> {
    await firstValueFrom(
      this.http.post(urlApi(`/api/demandes-d-acces/${encodeURIComponent(demande)}/rejet`), { motif }),
    );
  }
}
