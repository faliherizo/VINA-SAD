import { ChangeDetectionStrategy, Component, inject, input, signal } from '@angular/core';
import { FormsModule } from '@angular/forms';

import { ConsignesSignalees } from '../../partage/consignes-signalees';
import { STYLES_DES_CHARGES } from '../charges/charge-de-travail';
import { STYLES_DES_HORAIRES } from '../horaires/styles-horaires';
import {
  ServiceSuiviDesInterventions,
  SuiviDesInterventions,
  horaireEnClair,
  participantsEnClair,
  refusDuSuivi,
} from './service-suivi-des-interventions';
import { libellesDeLEcran } from '../../noyau/libelles';
import { LIBELLES_SUIVI_DES_INTERVENTIONS } from './libelles-suivi-des-interventions';
import { LIBELLES_SERVICE_SUIVI_DES_INTERVENTIONS } from './libelles-service-suivi-des-interventions';
import { AnnonceDuRefus } from '../../noyau/annonce-du-refus';

/**
 * Le suivi des interventions d'une équipe (critère 5.6 du Devis, ADR-0051) : sur une période d'au plus 92 jours,
 * chaque intervention avec son état dérivé en toutes lettres — planifiée, non assignée, réalisée, partiellement
 * réalisée, non réalisée, refusée, reportée, annulée, suspendue, remplacée —, son usager, son mode, son heure,
 * ses participants et les consignes de sécurité en vigueur de l'usager (critère 3.5), et le décompte par état.
 * Une liste, jamais un tableau large : rien ne défile à 390 px, rien ne se superpose.
 */
@Component({
  selector: 'ts-suivi-des-interventions',
  changeDetection: ChangeDetectionStrategy.OnPush,
  imports: [AnnonceDuRefus, FormsModule, ConsignesSignalees],
  styles: [
    STYLES_DES_HORAIRES,
    STYLES_DES_CHARGES,
    `
      .decompte {
        list-style: none;
        margin: 0;
        padding: 0;
        display: grid;
        grid-template-columns: repeat(auto-fill, minmax(12rem, 1fr));
        gap: var(--ts-espace-2);
      }

      .decompte li {
        display: flex;
        justify-content: space-between;
        gap: var(--ts-espace-2);
        padding: var(--ts-espace-2) var(--ts-espace-3);
        border: 1px solid var(--ts-bordure);
        border-radius: var(--ts-rayon-m);
        background: var(--ts-surface);
        overflow-wrap: anywhere;
      }

      .decompte .nombre {
        font-weight: var(--ts-graisse-forte);
      }
    `,
  ],
  template: `
    @if (integree()) {
      <p class="note">{{ t('ecran.suivi-des-interventions.l-etat-de-chaque-intervention-d-une-equipe') }}</p>
    } @else {
      <header class="ts-entete-page">
        <div class="ts-entete-page__titre">
          <h1>{{ t('ecran.suivi-des-interventions.suivi-des-interventions') }}</h1>
          <p class="ts-entete-page__precision">
            {{ t('ecran.suivi-des-interventions.l-etat-de-chaque-intervention-d-une-equipe') }}
          </p>
        </div>
      </header>
    }

    <p class="ts-lecteur-ecran" role="status">{{ annonce() }}</p>

    <section class="ts-carte" aria-labelledby="titre-filtres-suivi">
      <div class="ts-carte__entete">
        <h2 id="titre-filtres-suivi">{{ t('ecran.suivi-des-interventions.periode-et-filtres') }}</h2>
      </div>
      <div class="ts-carte__corps">
        <form class="barre" (ngSubmit)="charger()" [attr.aria-label]="t('ecran.suivi-des-interventions.choisir-la-periode-et-les-filtres-du-suivi')">
          <div class="champ">
            <label for="suivi-equipe">{{ t('ecran.suivi-des-interventions.equipe') }}</label>
            <select id="suivi-equipe" class="ts-champ__controle" name="equipe" [(ngModel)]="equipe">
              @for (choix of suivi()?.equipes ?? []; track choix.id) {
                <option [value]="choix.id">{{ choix.libelle }}</option>
              }
            </select>
          </div>
          <div class="champ">
            <label for="suivi-du">{{ t('ecran.suivi-des-interventions.du') }}</label>
            <input id="suivi-du" class="ts-champ__controle" type="date" name="du" [(ngModel)]="du" />
          </div>
          <div class="champ">
            <label for="suivi-au">{{ t('ecran.suivi-des-interventions.au') }}</label>
            <input id="suivi-au" class="ts-champ__controle" type="date" name="au" [(ngModel)]="au" />
          </div>
          <div class="champ">
            <label for="suivi-etat">{{ t('ecran.suivi-des-interventions.etat') }}</label>
            <select id="suivi-etat" class="ts-champ__controle" name="etat" [(ngModel)]="etat">
              <option value="">{{ t('ecran.suivi-des-interventions.tous-les-etats') }}</option>
              @for (choix of suivi()?.etats ?? []; track choix.id) {
                <option [value]="choix.id">{{ choix.libelle }}</option>
              }
            </select>
          </div>
          <div class="champ">
            <label for="suivi-intervenant">{{ t('ecran.suivi-des-interventions.intervenant') }}</label>
            <select id="suivi-intervenant" class="ts-champ__controle" name="intervenant" [(ngModel)]="intervenant">
              <option value="">{{ t('ecran.suivi-des-interventions.tous-les-intervenants') }}</option>
              @for (nom of suivi()?.intervenants ?? []; track nom) {
                <option [value]="nom">{{ nom }}</option>
              }
            </select>
          </div>
          <button type="submit" class="ts-bouton ts-bouton--principal">{{ t('ecran.suivi-des-interventions.afficher') }}</button>
        </form>
        @if (erreur()) {
          <p class="erreur" role="alert" [tsRefusDuServeur]="erreur()">{{ erreur() }}</p>
        }
        @if (suivi(); as s) {
          <p class="totaux">{{ totaux(s) }}</p>
          <p class="note">
            {{ t('ecran.suivi-des-interventions.l-etat-se-deduit-le-dernier-constat-en-vigueur') }}
          </p>
        }
      </div>
    </section>

    @if (suivi(); as s) {
      <section class="ts-carte" aria-labelledby="titre-decompte">
        <div class="ts-carte__entete">
          <h2 id="titre-decompte">{{ t('ecran.suivi-des-interventions.decompte-par-etat') }}</h2>
        </div>
        <div class="ts-carte__corps">
          <ul class="decompte" [attr.aria-label]="t('ecran.suivi-des-interventions.nombre-d-interventions-par-etat')">
            @for (ligne of s.decompte; track ligne.etat) {
              <li><span>{{ ligne.libelle }}</span> <span class="nombre">{{ ligne.nombre }}</span></li>
            }
          </ul>
        </div>
      </section>

      <section class="ts-carte" aria-labelledby="titre-interventions-suivies">
        <div class="ts-carte__entete">
          <h2 id="titre-interventions-suivies">{{ t('ecran.suivi-des-interventions.interventions') }}</h2>
        </div>
        <div class="ts-carte__corps">
          <ul class="liste" [attr.aria-label]="t('ecran.suivi-des-interventions.interventions-suivies')">
            @for (une of s.interventions; track une.occurrence) {
              <li class="ligne" [attr.data-etat]="une.etat">
                <div class="ligne__principal">
                  <p class="ligne__titre">{{ une.jour }} · {{ horaire(une) }} · {{ une.mode.libelle }}</p>
                  <p class="statut">{{ t('ecran.suivi-des-interventions.etat-2', { libelleEtat: une.libelleEtat, statut: une.statut ? (' ' + t('ecran.suivi-des-interventions.constat', { statut: une.statut })) : '' }) }}</p>
                  <p class="detail">
                    {{ une.usager ? une.usager.nom : t('ecran.suivi-des-interventions.sans-usager') }} · {{ une.service.libelle }}
                  </p>
                  <p class="detail">{{ t('ecran.suivi-des-interventions.participants', { participants: participants(une) }) }}</p>
                  <ts-consignes-signalees [consignes]="une.consignes" />
                </div>
              </li>
            } @empty {
              <li class="vide">{{ t('ecran.suivi-des-interventions.aucune-intervention-sur-cette-periode-pour-ces') }}</li>
            }
          </ul>
        </div>
      </section>
    }
  `,
})
export class SuiviDesInterventionsEcran {
  protected readonly t = libellesDeLEcran({ ...LIBELLES_SUIVI_DES_INTERVENTIONS, ...LIBELLES_SERVICE_SUIVI_DES_INTERVENTIONS });
  private readonly service = inject(ServiceSuiviDesInterventions);

  /** Vue de la page Services rendus (US-577) : le titre de page est celui de la page qui l'héberge. */
  readonly integree = input(false);

  protected readonly horaire = (valeur: Parameters<typeof horaireEnClair>[0]) => horaireEnClair(valeur, this.t);
  protected readonly participants = (valeur: Parameters<typeof participantsEnClair>[0]) => participantsEnClair(valeur, this.t);
  protected readonly suivi = signal<SuiviDesInterventions | null>(null);
  protected readonly erreur = signal('');
  protected readonly annonce = signal('');

  protected equipe = '';
  protected du = '';
  protected au = '';
  protected etat = '';
  protected intervenant = '';

  constructor() {
    void this.charger();
  }

  /**
   * Le total compte tous les états, comme le décompte; filtré par état, la liste en montre moins. Le dire évite
   * de lire « 12 interventions » au-dessus d'une liste qui en montre trois.
   */
  protected totaux(suivi: SuiviDesInterventions): string {
    const enClair = { du: suivi.du, au: suivi.au, total: suivi.total };
    if (suivi.etat == null) {
      return this.t('ecran.suivi-des-interventions.du-au-intervention', enClair);
    }
    const etat = suivi.etats.find((choix) => choix.id === suivi.etat)?.libelle ?? suivi.etat;
    return this.t('ecran.suivi-des-interventions.du-au-intervention-dont-a-l-etat',
      { ...enClair, affichees: suivi.interventions.length, etat });
  }

  protected async charger(): Promise<void> {
    this.erreur.set('');
    try {
      const suivi = await this.service.suivre({
        equipe: this.equipe || undefined, du: this.du || undefined, au: this.au || undefined,
        etat: this.etat || undefined, intervenant: this.intervenant || undefined,
      });
      this.suivi.set(suivi);
      this.equipe = suivi.equipe ?? '';
      this.du = suivi.du;
      this.au = suivi.au;
      this.annonce.set(this.t('ecran.suivi-des-interventions.suivi-du-au-affiche-intervention', { du: suivi.du, au: suivi.au, interventions: suivi.interventions.length }));
    } catch (erreur) {
      this.erreur.set(refusDuSuivi(erreur, this.t));
    }
  }
}
