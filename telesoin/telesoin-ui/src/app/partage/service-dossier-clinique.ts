import { HttpClient, HttpParams } from '@angular/common/http';
import { Injectable, computed, inject, signal } from '@angular/core';
import { firstValueFrom } from 'rxjs';

import { urlApi } from '../noyau/configuration';
import { Notifications } from '../noyau/notifications';
import {
  Page,
  TAILLE_PAGE_PAR_DEFAUT,
  accumuler,
  aUnePageSuivante,
  pageVide,
} from './modeles-pagination';
import { libellesDeLEcran } from '../noyau/libelles';
import { LIBELLES_SERVICE_DOSSIER_CLINIQUE } from './libelles-service-dossier-clinique';

export interface VueNote {
  readonly identifiant: string;
  readonly type: string;
  readonly libelleType: string;
  readonly resume: string;
  readonly dureeMinutes: number;
  readonly alerteLiee: string | null;
  readonly noteRectifiee: string | null;
  /**
   * Pourquoi cette note en rectifie une autre (Devis 4.7). Absent d'une note originale, et d'une
   * rectification consignée avant que le motif ne soit exigé : l'écran le dit, sans rien inventer.
   */
  readonly motifRectification: string | null;
  readonly auteur: string;
  readonly realiseeA: string;
  readonly consigneeA: string;
  /** Consignée au-delà du seuil de l'établissement après l'intervention (Devis 4.6). */
  readonly tardive: boolean;
  readonly delaiDeConsignationMinutes: number;
  /** La règle de son type exige-t-elle un motif de correction (Devis 4.7)? */
  readonly motifDeCorrectionExige: boolean;
  /** Compléments rattachés, qui ne la rectifient pas (Devis 4.6). */
  readonly addenda: readonly VueAddenda[];
  /** Service au titre duquel l'intervention a été faite, s'il a été précisé (critère 3.6). */
  readonly service?: { readonly identifiant: string; readonly libelle: string } | null;
}

export interface VueAddenda {
  readonly identifiant: string;
  readonly texte: string;
  readonly auteur: string;
  readonly consigneA: string;
}

/** Un type de note que la personne peut consigner, selon ses champs d'exercice (Devis 4.1). */
export interface VueTypePermis {
  readonly identifiant: string;
  readonly code: string;
  readonly libelle: string;
  readonly motifDeCorrectionExige: boolean;
}

export interface VueRemise {
  readonly identifiant: string;
  readonly codeFiche: string;
  readonly numeroVersion: number;
  readonly titre: string;
  readonly resume: string | null;
  /** Le texte de la fiche, dans la version remise — non dans la version courante. */
  readonly contenu: string;
  readonly remiseA: string;
  readonly lueA: string | null;
}

export interface VueFiche {
  readonly code: string;
  readonly numeroVersion: number;
  readonly titre: string;
  readonly resume: string | null;
  readonly contenu: string;
  readonly langue: string;
  readonly publieeA: string;
  readonly publieePar: string;
}

/**
 * Notes d'intervention et contenu éducatif d'un usager (lot G).
 *
 * <p>Aucune méthode de modification ni de suppression n'est offerte : une note se rectifie en
 * ajoutant une note qui désigne la précédente. C'est la règle du domaine, et l'interface ne propose
 * donc pas un geste que le serveur refuserait.
 *
 * <p>Fourni par composant plutôt qu'en racine : deux dossiers ouverts côte à côte ne doivent pas
 * partager le même état.
 */
@Injectable()
export class ServiceDossierClinique {
  private readonly t = libellesDeLEcran(LIBELLES_SERVICE_DOSSIER_CLINIQUE);
  private readonly http = inject(HttpClient);
  private readonly notifications = inject(Notifications);

  private readonly usagerCourant = signal<string | null>(null);
  private readonly lignes = signal<readonly VueNote[]>([]);
  private readonly dernierePage = signal<Page<VueNote>>(pageVide<VueNote>());
  private readonly chargementEnCours = signal(false);
  private readonly remisesCourantes = signal<readonly VueRemise[]>([]);
  private readonly bibliothequeCourante = signal<readonly VueFiche[]>([]);

  readonly notes = this.lignes.asReadonly();
  readonly enChargement = this.chargementEnCours.asReadonly();
  readonly remises = this.remisesCourantes.asReadonly();
  readonly bibliotheque = this.bibliothequeCourante.asReadonly();

  readonly total = computed(() => this.dernierePage().total);
  readonly nombreCharges = computed(() => this.lignes().length);
  readonly resteACharger = computed(() => aUnePageSuivante(this.dernierePage()));

  /** Durée cumulée des interventions chargées — la charge réelle, souvent sous-estimée. */
  readonly minutesCumulees = computed(() =>
    this.lignes().reduce((total, note) => total + note.dureeMinutes, 0),
  );

  readonly fichesNonLues = computed(
    () => this.remisesCourantes().filter((remise) => remise.lueA === null).length,
  );

  /**
   * Charge ce que la vue montrera, et rien d'autre.
   *
   * <p>Les notes d'intervention et leurs types sont réservés au personnel clinique : les demander
   * depuis l'espace de l'usager produisait deux refus à chaque ouverture. Les fiches remises, elles,
   * sont les siennes et se chargent dans les deux vues.
   *
   * <p>Sans le module du contenu éducatif (FONC-T06), ni les fiches remises ni la bibliothèque ne
   * sont demandées : l'API les refuserait, et l'écran n'en montre rien. Celles déjà remises restent
   * conservées au serveur, et reparaissent à la réactivation du module.
   */
  async charger(usager: string, vueProfessionnelle: boolean, avecEducation: boolean): Promise<void> {
    this.usagerCourant.set(usager);
    this.lignes.set([]);
    this.remisesCourantes.set([]);
    this.bibliothequeCourante.set([]);
    await Promise.all([
      vueProfessionnelle ? this.chargerLesNotes(0) : Promise.resolve(),
      avecEducation ? this.chargerLesRemises() : Promise.resolve(),
      vueProfessionnelle && avecEducation ? this.chargerLaBibliotheque() : Promise.resolve(),
    ]);
  }

  async chargerLaSuite(): Promise<void> {
    if (!this.resteACharger() || this.chargementEnCours()) {
      return;
    }
    await this.chargerLesNotes(this.dernierePage().numeroPage + 1);
  }

  /** Relit les notes depuis la première page : une note vient d'être inscrite (ADR-0057). */
  async rechargerLesNotes(): Promise<void> {
    this.lignes.set([]);
    await this.chargerLesNotes(0);
  }

  /**
   * Ajoute une note rectificative; le motif est exigé ou non selon la règle du type (Devis 4.7), et
   * le serveur refuse une rectification sans motif quand elle l'exige.
   */
  async rectifier(identifiant: string, resume: string, motif: string): Promise<boolean> {
    return this.agir(
      () =>
        firstValueFrom(
          this.http.post(
            urlApi(`/api/interventions/${encodeURIComponent(identifiant)}/rectification`),
            { resume, motif: motif || null },
          ),
        ) as Promise<unknown>,
      this.t('ecran.service-dossier-clinique.rectification-consignee-la-note-d-origine'),
    );
  }

  /** Ajoute un addenda : un complément qui ne rectifie pas la note (Devis 4.6). */
  async completer(identifiant: string, texte: string): Promise<boolean> {
    return this.agir(
      () =>
        firstValueFrom(
          this.http.post(urlApi(`/api/interventions/${encodeURIComponent(identifiant)}/addenda`), { texte }),
        ) as Promise<unknown>,
      this.t('ecran.service-dossier-clinique.addenda-consigne-la-note-d-origine-demeure'),
    );
  }

  /** Les types de note que la personne peut consigner (Devis 4.1) : l'écran ne propose que ceux-là. */
  async typesPermis(): Promise<readonly VueTypePermis[]> {
    try {
      return await firstValueFrom(this.http.get<VueTypePermis[]>(urlApi('/api/interventions/types-permis')));
    } catch {
      return [];
    }
  }

  async remettreUneFiche(codeFiche: string): Promise<boolean> {
    const usager = this.usagerCourant();
    if (!usager) {
      return false;
    }
    try {
      await firstValueFrom(
        this.http.post(urlApi(`/api/education/usagers/${encodeURIComponent(usager)}/remises`), {
          codeFiche,
        }),
      );
      this.notifications.succes(this.t('ecran.service-dossier-clinique.fiche-remise-a-l-usager'));
      await this.chargerLesRemises();
      return true;
    } catch {
      return false;
    }
  }

  async marquerLue(identifiantRemise: string): Promise<void> {
    try {
      await firstValueFrom(
        this.http.post(
          urlApi(`/api/education/remises/${encodeURIComponent(identifiantRemise)}/lecture`),
          {},
        ),
      );
      await this.chargerLesRemises();
    } catch {
      // Déjà signalé par l'intercepteur.
    }
  }

  private async agir(appel: () => Promise<unknown>, confirmation: string): Promise<boolean> {
    try {
      await appel();
      this.notifications.succes(confirmation);
      await this.relireLesPagesChargees();
      return true;
    } catch {
      return false;
    }
  }

  /**
   * Relit toutes les pages déjà chargées, dans l'ordre : la note qu'on vient de compléter ou de rectifier, venue d'un
   * lot suivant, reste à l'écran au lieu de disparaître derrière « Charger les suivants ».
   */
  private async relireLesPagesChargees(): Promise<void> {
    const derniere = this.dernierePage().numeroPage;
    this.lignes.set([]);
    for (let numeroPage = 0; numeroPage <= derniere; numeroPage++) {
      await this.chargerLesNotes(numeroPage);
    }
  }

  private async chargerLesNotes(numeroPage: number): Promise<void> {
    const usager = this.usagerCourant();
    if (!usager) {
      return;
    }
    this.chargementEnCours.set(true);
    try {
      const parametres = new HttpParams()
        .set('page', numeroPage)
        .set('taille', TAILLE_PAGE_PAR_DEFAUT);

      const page = await firstValueFrom(
        this.http.get<Page<VueNote>>(
          urlApi(`/api/interventions/usagers/${encodeURIComponent(usager)}`),
          { params: parametres },
        ),
      );

      this.dernierePage.set(page);
      this.lignes.update((dejaCharges) => accumuler(dejaCharges, page));
    } catch {
      // Déjà signalé.
    } finally {
      this.chargementEnCours.set(false);
    }
  }

  private async chargerLesRemises(): Promise<void> {
    const usager = this.usagerCourant();
    if (!usager) {
      return;
    }
    try {
      this.remisesCourantes.set(
        await firstValueFrom(
          this.http.get<VueRemise[]>(
            urlApi(`/api/education/usagers/${encodeURIComponent(usager)}/remises`),
          ),
        ),
      );
    } catch {
      this.remisesCourantes.set([]);
    }
  }

  private async chargerLaBibliotheque(): Promise<void> {
    try {
      const page = await firstValueFrom(
        this.http.get<Page<VueFiche>>(urlApi('/api/education/fiches'), {
          params: new HttpParams().set('page', 0).set('taille', 50),
        }),
      );
      this.bibliothequeCourante.set(page.elements);
    } catch {
      this.bibliothequeCourante.set([]);
    }
  }
}
