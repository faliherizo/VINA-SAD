import { HttpClient, HttpParams } from '@angular/common/http';
import { Injectable, inject } from '@angular/core';
import { firstValueFrom } from 'rxjs';

import { urlApi } from '../../noyau/configuration';
import { Page } from '../../partage/modeles-pagination';
import { LIGNES_PAR_PAGE } from '../../partage/pagination-locale';
import { Traduction, livre } from '../../noyau/libelles';
import { LIBELLES_SERVICE_CONSENTEMENTS } from './libelles-service-consentements';

/** Référentiel des moyens de recueil d'un consentement (critère 16.18). */
export const MOYEN_DE_RECUEIL = 'moyen-de-recueil-du-consentement';

export type NatureDeDeclaration = 'ACCORD' | 'REFUS' | 'REVOCATION';
export type EtatDuConsentement = 'NON_DECLARE' | 'ACCORDE' | 'REFUSE' | 'REVOQUE';

/** Une ligne de l'historique : la déclaration et sa preuve. */
export interface DeclarationConsignee {
  readonly identifiant: string;
  readonly rang: number;
  readonly nature: NatureDeDeclaration;
  readonly survenueA: string;
  readonly recueilliPar: string;
  readonly moyen: string;
  readonly versionDuTexte?: string | null;
  readonly motif?: string | null;
}

/** Une finalité et la position de l'usager; l'historique va du plus récent au plus ancien. */
export interface FinaliteDeLUsager {
  readonly identifiant: string;
  readonly libelle: string;
  readonly active: boolean;
  readonly traitement?: string | null;
  readonly traitementEnClair?: string | null;
  readonly consentementExige: boolean;
  readonly etat: EtatDuConsentement;
  readonly admis: boolean;
  readonly historique: readonly DeclarationConsignee[];
}

/** Ce qu'il faut de la fiche pour choisir un usager. */
export interface UsagerTrouve {
  readonly identifiant: string;
  readonly nomAffichage: string;
  readonly namFormate?: string;
  readonly dateDeNaissance?: string;
}

export interface MoyenDeRecueil {
  readonly id: string;
  readonly libelle: string;
}

export interface NouvelleDeclaration {
  readonly finalite: string;
  readonly nature: NatureDeDeclaration;
  readonly moyen: string;
  readonly versionDuTexte?: string;
  readonly motif?: string;
}

/**
 * Consentements de l'usager par finalité (critère 16.18 du Devis, ADR-0028) : lire l'état et
 * l'historique de chaque finalité, consigner un accord, un refus ou une révocation.
 */
@Injectable({ providedIn: 'root' })
export class ServiceConsentements {
  private readonly http = inject(HttpClient);

  usagers(terme: string, page = 0): Promise<Page<UsagerTrouve>> {
    let parametres = new HttpParams().set('page', page).set('taille', LIGNES_PAR_PAGE);
    if (terme.trim()) {
      parametres = parametres.set('terme', terme.trim());
    }
    return firstValueFrom(
      this.http.get<Page<UsagerTrouve>>(urlApi('/api/registre-usagers'), { params: parametres }),
    );
  }

  finalites(usager: string): Promise<FinaliteDeLUsager[]> {
    return firstValueFrom(
      this.http.get<FinaliteDeLUsager[]>(
        urlApi(`/api/registre-usagers/${encodeURIComponent(usager)}/consentements-par-finalite`),
      ),
    );
  }

  async declarer(usager: string, declaration: NouvelleDeclaration): Promise<void> {
    await firstValueFrom(
      this.http.post(
        urlApi(`/api/registre-usagers/${encodeURIComponent(usager)}/consentements-par-finalite`),
        declaration,
      ),
    );
  }

  moyens(): Promise<MoyenDeRecueil[]> {
    return firstValueFrom(this.http.get<MoyenDeRecueil[]>(urlApi(`/api/referentiels/${MOYEN_DE_RECUEIL}`)));
  }
}

/** L'état en clair : la couleur seule ne le dit jamais. */
export function etatEnClair(etat: EtatDuConsentement, traduire: Traduction<keyof typeof LIBELLES_SERVICE_CONSENTEMENTS> = livre(LIBELLES_SERVICE_CONSENTEMENTS)): string {
  switch (etat) {
    case 'ACCORDE':
      return traduire('ecran.service-consentements.accorde');
    case 'REFUSE':
      return traduire('ecran.service-consentements.refuse');
    case 'REVOQUE':
      return traduire('ecran.service-consentements.revoque');
    default:
      return traduire('ecran.service-consentements.rien-de-consigne');
  }
}

export function natureEnClair(nature: NatureDeDeclaration, traduire: Traduction<keyof typeof LIBELLES_SERVICE_CONSENTEMENTS> = livre(LIBELLES_SERVICE_CONSENTEMENTS)): string {
  switch (nature) {
    case 'ACCORD':
      return traduire('ecran.service-consentements.accord');
    case 'REFUS':
      return traduire('ecran.service-consentements.refus');
    default:
      return traduire('ecran.service-consentements.revocation');
  }
}

/**
 * Les déclarations que l'état admet, dans l'ordre où on les propose : un accord en vigueur se
 * révoque (ou se renouvelle sur un autre texte), un refus ne se répète pas.
 */
export function naturesAdmises(etat: EtatDuConsentement): NatureDeDeclaration[] {
  switch (etat) {
    case 'ACCORDE':
      return ['REVOCATION', 'ACCORD'];
    case 'REFUSE':
      return ['ACCORD'];
    default:
      return ['ACCORD', 'REFUS'];
  }
}

/** Ce que la finalité fait du traitement qu'elle encadre, aujourd'hui, pour cet usager. */
export function effetEnClair(finalite: FinaliteDeLUsager, traduire: Traduction<keyof typeof LIBELLES_SERVICE_CONSENTEMENTS> = livre(LIBELLES_SERVICE_CONSENTEMENTS)): string {
  if (!finalite.traitement) {
    return traduire('ecran.service-consentements.ne-gouverne-aucun-traitement-de-la-plateforme');
  }
  const regle = traduire(finalite.consentementExige ? 'ecran.service-consentements.consentement-exige-rien-n-agit-sans-accord' : 'ecran.service-consentements.agit-tant-que-l-usager-ne-s-y-oppose-pas');
  const aujourdhui = traduire(finalite.admis ? 'ecran.service-consentements.permis-aujourd-hui' : 'ecran.service-consentements.refuse-aujourd-hui');
  return `${regle} ${aujourdhui}`;
}
