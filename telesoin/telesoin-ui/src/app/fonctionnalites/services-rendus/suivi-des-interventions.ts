import { ChangeDetectionStrategy, Component, inject, signal } from '@angular/core';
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
  imports: [FormsModule, ConsignesSignalees],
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
    <header class="ts-entete-page">
      <div class="ts-entete-page__titre">
        <h1>Suivi des interventions</h1>
        <p class="ts-entete-page__precision">
          L'état de chaque intervention d'une équipe : planifiée, non assignée, réalisée, refusée, reportée, annulée…
        </p>
      </div>
    </header>

    <p class="ts-lecteur-ecran" role="status">{{ annonce() }}</p>

    <section class="ts-carte" aria-labelledby="titre-filtres-suivi">
      <div class="ts-carte__entete">
        <h2 id="titre-filtres-suivi">Période et filtres</h2>
      </div>
      <div class="ts-carte__corps">
        <form class="barre" (ngSubmit)="charger()" aria-label="Choisir la période et les filtres du suivi">
          <div class="champ">
            <label for="suivi-equipe">Équipe</label>
            <select id="suivi-equipe" class="ts-champ__controle" name="equipe" [(ngModel)]="equipe">
              @for (choix of suivi()?.equipes ?? []; track choix.id) {
                <option [value]="choix.id">{{ choix.libelle }}</option>
              }
            </select>
          </div>
          <div class="champ">
            <label for="suivi-du">Du</label>
            <input id="suivi-du" class="ts-champ__controle" type="date" name="du" [(ngModel)]="du" />
          </div>
          <div class="champ">
            <label for="suivi-au">Au</label>
            <input id="suivi-au" class="ts-champ__controle" type="date" name="au" [(ngModel)]="au" />
          </div>
          <div class="champ">
            <label for="suivi-etat">État</label>
            <select id="suivi-etat" class="ts-champ__controle" name="etat" [(ngModel)]="etat">
              <option value="">Tous les états</option>
              @for (choix of suivi()?.etats ?? []; track choix.id) {
                <option [value]="choix.id">{{ choix.libelle }}</option>
              }
            </select>
          </div>
          <div class="champ">
            <label for="suivi-intervenant">Intervenant</label>
            <select id="suivi-intervenant" class="ts-champ__controle" name="intervenant" [(ngModel)]="intervenant">
              <option value="">Tous les intervenants</option>
              @for (nom of suivi()?.intervenants ?? []; track nom) {
                <option [value]="nom">{{ nom }}</option>
              }
            </select>
          </div>
          <button type="submit" class="ts-bouton ts-bouton--principal">Afficher</button>
        </form>
        @if (erreur()) {
          <p class="erreur" role="alert">{{ erreur() }}</p>
        }
        @if (suivi(); as s) {
          <p class="totaux">Du {{ s.du }} au {{ s.au }} — {{ s.total }} intervention(s).</p>
          <p class="note">
            L'état se déduit : le dernier constat en vigueur du service rendu, sinon l'annulation ou la suspension
            à la planification, sinon l'absence de tout intervenant assigné.
          </p>
        }
      </div>
    </section>

    @if (suivi(); as s) {
      <section class="ts-carte" aria-labelledby="titre-decompte">
        <div class="ts-carte__entete">
          <h2 id="titre-decompte">Décompte par état</h2>
        </div>
        <div class="ts-carte__corps">
          <ul class="decompte" aria-label="Nombre d'interventions par état">
            @for (ligne of s.decompte; track ligne.etat) {
              <li><span>{{ ligne.libelle }}</span> <span class="nombre">{{ ligne.nombre }}</span></li>
            }
          </ul>
        </div>
      </section>

      <section class="ts-carte" aria-labelledby="titre-interventions-suivies">
        <div class="ts-carte__entete">
          <h2 id="titre-interventions-suivies">Interventions</h2>
        </div>
        <div class="ts-carte__corps">
          <ul class="liste" aria-label="Interventions suivies">
            @for (une of s.interventions; track une.occurrence) {
              <li class="ligne" [attr.data-etat]="une.etat">
                <div class="ligne__principal">
                  <p class="ligne__titre">{{ une.jour }} · {{ horaire(une) }} · {{ une.mode.libelle }}</p>
                  <p class="statut">État : {{ une.libelleEtat }}{{ une.statut ? ' (constat : ' + une.statut + ')' : '' }}</p>
                  <p class="detail">
                    {{ une.usager ? une.usager.nom : 'Sans usager' }} · {{ une.service.libelle }}
                  </p>
                  <p class="detail">Participants : {{ participants(une) }}</p>
                  <ts-consignes-signalees [consignes]="une.consignes" />
                </div>
              </li>
            } @empty {
              <li class="vide">Aucune intervention sur cette période pour ces filtres.</li>
            }
          </ul>
        </div>
      </section>
    }
  `,
})
export class SuiviDesInterventionsEcran {
  private readonly service = inject(ServiceSuiviDesInterventions);

  protected readonly horaire = horaireEnClair;
  protected readonly participants = participantsEnClair;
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
      this.annonce.set(`Suivi du ${suivi.du} au ${suivi.au} affiché : ${suivi.interventions.length} intervention(s).`);
    } catch (erreur) {
      this.erreur.set(refusDuSuivi(erreur));
    }
  }
}
