import { HttpClient, HttpContext } from '@angular/common/http';
import { Injectable, inject, signal } from '@angular/core';
import { firstValueFrom } from 'rxjs';

import { urlApi } from '../../noyau/configuration';
import { libellesDeLEcran } from '../../noyau/libelles';
import { Notifications } from '../../noyau/notifications';
import { SANS_ANNONCE } from '../../noyau/sans-annonce';
import { refusEnClair } from '../../partage/refus-en-clair';
import { LIBELLES_LIAISON_ENTRA } from './libelles-liaison-entra';

/** Une liaison Entra ID préparée, en attente de la première connexion de la personne (ADR-0261). */
export interface VueLiaisonPreparee {
  readonly compte: string;
  readonly objet: string | null;
  readonly sujet: string | null;
  readonly prepareePar: string;
  readonly prepareeLe: string;
  readonly expireLe: string;
}

/** L'état fédéré d'un compte : le fournisseur de l'établissement, la liaison réelle, la liaison préparée. */
export interface VueLiaisonDuCompte {
  readonly compte: string;
  readonly emetteur: string | null;
  readonly liee: boolean;
  readonly lieeLe: string | null;
  readonly preparee: VueLiaisonPreparee | null;
}

/** Issue d'un geste : réussi, ou refusé avec le motif du serveur à montrer près du formulaire. */
export type Issue = { readonly reussi: true } | { readonly reussi: false; readonly refus: string };

const COMPTES = '/api/administration/comptes';

/**
 * Liaisons Entra ID préparées par l'administration (critères 18.1, 18.12; ADR-0261).
 *
 * <p>L'établissement vient de la session, jamais de la demande : le serveur refuse le compte d'un autre établissement
 * comme un compte inexistant. Les refus de la préparation ne passent pas par l'annonce générale : ils disent quoi
 * corriger, et s'affichent donc à côté du champ.
 */
@Injectable({ providedIn: 'root' })
export class ServiceLiaisonsEntra {
  private readonly t = libellesDeLEcran(LIBELLES_LIAISON_ENTRA);
  private readonly http = inject(HttpClient);
  private readonly notifications = inject(Notifications);
  private readonly contenu = signal<readonly VueLiaisonPreparee[]>([]);

  /** Les liaisons en attente de l'établissement, pour signaler les comptes concernés. */
  readonly enAttente = this.contenu.asReadonly();

  estEnAttente(compte: string): boolean {
    return this.contenu().some((liaison) => liaison.compte === compte);
  }

  async charger(): Promise<void> {
    const lues = await firstValueFrom(
      this.http.get<VueLiaisonPreparee[]>(urlApi(`${COMPTES}/liaisons-preparees`)),
    ).catch(() => null);
    this.contenu.set(lues ?? []);
  }

  async consulter(compte: string): Promise<VueLiaisonDuCompte | null> {
    return firstValueFrom(
      this.http.get<VueLiaisonDuCompte>(urlApi(`${COMPTES}/${encodeURIComponent(compte)}/liaison-institutionnelle`)),
    ).catch(() => null);
  }

  async preparer(compte: string, objet: string): Promise<Issue> {
    try {
      await firstValueFrom(
        this.http.post(urlApi(`${COMPTES}/${encodeURIComponent(compte)}/liaison-preparee`), { objet, sujet: null }, {
          context: new HttpContext().set(SANS_ANNONCE, true),
        }),
      );
    } catch (erreur) {
      return { reussi: false, refus: refusEnClair(erreur) };
    }
    this.notifications.succes(
      this.t('ecran.liaison-entra.liaison-preparee'),
      this.t('ecran.liaison-entra.ouvrira-le-compte', { compte }),
    );
    await this.charger();
    return { reussi: true };
  }

  async revoquer(compte: string): Promise<boolean> {
    try {
      await firstValueFrom(
        this.http.post(urlApi(`${COMPTES}/${encodeURIComponent(compte)}/liaison-preparee/revocation`), {}),
      );
    } catch {
      // L'intercepteur a informé : ne pas doubler l'avis.
      return false;
    }
    this.notifications.succes(
      this.t('ecran.liaison-entra.liaison-revoquee'),
      this.t('ecran.liaison-entra.n-ouvrira-plus', { compte }),
    );
    await this.charger();
    return true;
  }
}
