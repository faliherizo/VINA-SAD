import { HttpClient } from '@angular/common/http';
import { Injectable, inject } from '@angular/core';
import { firstValueFrom } from 'rxjs';

import { urlApi } from '../../noyau/configuration';
import { texteOuNul } from '../fiche-usager/service-fiche-usager';
import { Choix } from '../organisation/service-organisation';

/** Ce que dit une administration (IssueDAdministration, ADR-0176). */
export type IssueDAdministration = 'PREVUE' | 'DONNEE' | 'NON_DONNEE';

/** Où en est une administration consignée (HistoriqueDesAdministrations.Etat). */
export type EtatDAdministration = 'A_FAIRE' | 'REALISEE' | 'CONSIGNEE' | 'CORRIGEE';

/** Un médicament du profil, tel qu'on le choisit pour l'administrer. */
export interface MedicamentAdministrable {
  readonly identifiant: string;
  readonly denomination: string;
  readonly posologie: string;
  readonly voie: Choix;
  readonly actif: boolean;
}

/** Une adhésion de la liste de l'établissement, et si elle appelle une intervention. */
export interface Adhesion {
  readonly id: string;
  readonly code: string;
  readonly libelle: string;
  readonly estUnEcart: boolean;
}

/** Une administration consignée. */
export interface Administration {
  readonly identifiant: string;
  readonly medicament: string;
  readonly denomination?: string | null;
  readonly issue: IssueDAdministration;
  readonly etat: EtatDAdministration;
  readonly prevueA?: string | null;
  readonly administreeA?: string | null;
  readonly dose?: string | null;
  readonly voie: Choix;
  readonly motif?: string | null;
  readonly realise?: string | null;
  readonly realiseePar?: string | null;
  readonly corrige?: string | null;
  readonly motifDeCorrection?: string | null;
  readonly corrigeePar?: string | null;
  readonly consigneePar: string;
  readonly consigneeA: string;
}

/** Une observation du suivi infirmier de la médication. */
export interface Observation {
  readonly identifiant: string;
  readonly medicament?: string | null;
  readonly denomination?: string | null;
  readonly observeeA: string;
  readonly adhesion: Choix;
  readonly ecart: boolean;
  readonly effetsSecondaires?: string | null;
  readonly reaction?: string | null;
  readonly intervention?: string | null;
  readonly allergie?: string | null;
  readonly tache?: string | null;
  readonly corrige?: string | null;
  readonly motifDeCorrection?: string | null;
  readonly corrigeePar?: string | null;
  readonly consigneePar: string;
  readonly consigneeA: string;
}

/** La médication en SAD de l'usager (VueDuSuiviDeLaMedication). */
export interface MedicationEnSad {
  readonly usager: string;
  readonly medicaments: readonly MedicamentAdministrable[];
  readonly voies: readonly Choix[];
  readonly adhesions: readonly Adhesion[];
  readonly administrations: readonly Administration[];
  readonly observations: readonly Observation[];
}

/** Le formulaire d'une administration; un texte vide vaut « aucun ». Les heures sont locales (champ date et heure). */
export interface SaisieDAdministration {
  medicament: string;
  issue: IssueDAdministration;
  prevueA: string;
  administreeA: string;
  dose: string;
  voie: string;
  motif: string;
  realise: string;
  corrige: string;
  motifDeCorrection: string;
}

/** Le formulaire d'un suivi; les suites ne partent que si leur case est cochée. */
export interface SaisieDeSuivi {
  medicament: string;
  observeeA: string;
  adhesion: string;
  effetsSecondaires: string;
  reaction: string;
  intervention: string;
  verserLAllergie: boolean;
  substance: string;
  categorie: string;
  criticite: string;
  ouvrirUneSuite: boolean;
  libelleDeLaSuite: string;
  echeance: string;
  corrige: string;
  motifDeCorrection: string;
}

/** Une heure locale saisie (« 2026-12-01T08:00 »), en instant; nulle si vide. */
export function instantOuNul(saisie: string | null | undefined): string | null {
  return saisie ? new Date(saisie).toISOString() : null;
}

/** La correction, si la saisie en est une. */
function correction(corrige: string, motif: string): object | null {
  return corrige ? { corrige, motif: texteOuNul(motif) } : null;
}

/**
 * La médication en SAD (addenda 1, Q40; ADR-0176) : lire les administrations et le suivi infirmier, consigner une
 * administration ou un suivi. Rien ne valide, ne prépare ni ne distribue un médicament : le circuit pharmaceutique est
 * hors périmètre.
 */
@Injectable({ providedIn: 'root' })
export class ServiceMedicationEnSad {
  private readonly http = inject(HttpClient);

  lire(usager: string): Promise<MedicationEnSad> {
    return firstValueFrom(this.http.get<MedicationEnSad>(urlApi(
      `/api/usagers/${encodeURIComponent(usager)}/sante/suivi-de-la-medication`)));
  }

  administrer(usager: string, saisie: SaisieDAdministration): Promise<MedicationEnSad> {
    return firstValueFrom(this.http.post<MedicationEnSad>(urlApi(
      `/api/usagers/${encodeURIComponent(usager)}/sante/suivi-de-la-medication/administrations`), {
      medicament: texteOuNul(saisie.medicament),
      issue: saisie.issue,
      prevueA: instantOuNul(saisie.prevueA),
      administreeA: saisie.issue === 'DONNEE' ? instantOuNul(saisie.administreeA) : null,
      dose: texteOuNul(saisie.dose),
      voie: texteOuNul(saisie.voie),
      motif: saisie.issue === 'NON_DONNEE' ? texteOuNul(saisie.motif) : null,
      realise: texteOuNul(saisie.realise),
      correction: correction(saisie.corrige, saisie.motifDeCorrection),
    }));
  }

  suivre(usager: string, saisie: SaisieDeSuivi): Promise<MedicationEnSad> {
    return firstValueFrom(this.http.post<MedicationEnSad>(urlApi(
      `/api/usagers/${encodeURIComponent(usager)}/sante/suivi-de-la-medication/observations`), {
      medicament: texteOuNul(saisie.medicament),
      observeeA: instantOuNul(saisie.observeeA),
      adhesion: texteOuNul(saisie.adhesion),
      effetsSecondaires: texteOuNul(saisie.effetsSecondaires),
      reaction: texteOuNul(saisie.reaction),
      intervention: texteOuNul(saisie.intervention),
      allergie: saisie.verserLAllergie
        ? { substance: texteOuNul(saisie.substance), categorie: texteOuNul(saisie.categorie),
          criticite: texteOuNul(saisie.criticite) }
        : null,
      suite: saisie.ouvrirUneSuite
        ? { libelle: texteOuNul(saisie.libelleDeLaSuite), echeance: instantOuNul(saisie.echeance) }
        : null,
      correction: correction(saisie.corrige, saisie.motifDeCorrection),
    }));
  }

  /** Les valeurs actives d'un référentiel : catégories et criticités d'allergie, pour verser une réaction. */
  referentiel(type: 'categorie-d-allergie' | 'criticite-d-allergie'): Promise<Choix[]> {
    return firstValueFrom(this.http.get<Choix[]>(urlApi(`/api/referentiels/${type}`)));
  }
}
