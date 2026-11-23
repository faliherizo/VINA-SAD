import { DatePipe } from '@angular/common';
import { HttpClient, HttpParams } from '@angular/common/http';
import { ChangeDetectionStrategy, Component, OnInit, inject, signal } from '@angular/core';
import { firstValueFrom } from 'rxjs';

import { urlApi } from '../../noyau/configuration';
import { Notifications } from '../../noyau/notifications';

export interface VueDossier {
  readonly identifiant: string;
  readonly nom: string;
  readonly nam: string;
  readonly dateDeNaissance: string;
}

export interface VueDecision {
  readonly etat: string;
  readonly libelle: string;
  readonly motif: string;
  readonly par: string;
  readonly le: string;
}

export interface VueDoublon {
  readonly identifiant: string;
  readonly conserve: VueDossier;
  readonly verse: VueDossier;
  readonly origine: string;
  readonly libelleOrigine: string;
  readonly etat: 'PROPOSE' | 'FUSIONNE' | 'ECARTE' | 'ANNULE';
  readonly libelleEtat: string;
  readonly signaleLe: string;
  readonly decisions: readonly VueDecision[];
}

type Geste = 'fusion' | 'ecart' | 'annulation';

/**
 * Doublons d'usagers (critère 19.7, ADR-0065) : deux dossiers que l'index patient (fusion A40, lien A24) ou un
 * rapprochement contradictoire disent être la même personne. Une personne décide — fusionner, ou écarter parce que ce
 * sont deux personnes — et une fusion s'annule; chaque geste est motivé. Aucun dossier n'est effacé.
 */
@Component({
  selector: 'ts-doublons-d-usagers',
  changeDetection: ChangeDetectionStrategy.OnPush,
  imports: [DatePipe],
  template: `
    <h1>Doublons d'usagers</h1>
    <p class="introduction">
      Une fusion désigne le dossier conservé et celui qui y est versé; elle n'efface ni ne déplace rien, et s'annule.
    </p>
    <div class="case">
      <input id="doublons-tous" type="checkbox" [checked]="tous()" (change)="basculer()" />
      <label for="doublons-tous">Afficher aussi les doublons déjà décidés</label>
    </div>

    @if (doublons(); as liste) {
      @if (liste.length === 0) {
        <p role="status" class="etat">Aucun doublon à décider.</p>
      }
      @for (doublon of liste; track doublon.identifiant) {
        <section class="ts-carte" [attr.aria-labelledby]="'doublon-' + doublon.identifiant">
          <div class="ts-carte__entete">
            <h2 [id]="'doublon-' + doublon.identifiant">{{ doublon.conserve.nom }} et {{ doublon.verse.nom }}</h2>
            <p class="precision">
              {{ doublon.libelleOrigine }}, le {{ doublon.signaleLe | date: 'medium' }} — {{ doublon.libelleEtat }}.
            </p>
          </div>
          <div class="ts-carte__corps">
            <dl class="dossiers">
              <div>
                <dt>Dossier conservé</dt>
                <dd>{{ doublon.conserve.nom }}, NAM {{ doublon.conserve.nam }}, né(e) le {{ doublon.conserve.dateDeNaissance }}</dd>
              </div>
              <div>
                <dt>Dossier versé</dt>
                <dd>{{ doublon.verse.nom }}, NAM {{ doublon.verse.nam }}, né(e) le {{ doublon.verse.dateDeNaissance }}</dd>
              </div>
            </dl>
            @if (doublon.decisions.length) {
              <ol class="decisions" [attr.aria-label]="'Décisions sur ce doublon'">
                @for (decision of doublon.decisions; track $index) {
                  <li>{{ decision.libelle }} par {{ decision.par }} le {{ decision.le | date: 'medium' }} — {{ decision.motif }}</li>
                }
              </ol>
            }
            @if (doublon.etat === 'PROPOSE' || doublon.etat === 'FUSIONNE') {
              <form class="geste" (submit)="$event.preventDefault()">
                <div class="ts-champ">
                  <label class="ts-champ__intitule" [for]="'motif-' + doublon.identifiant">Motif de la décision</label>
                  <input [id]="'motif-' + doublon.identifiant" class="ts-champ__controle" required maxlength="500"
                         [value]="motif()" (input)="motif.set($any($event.target).value)" />
                </div>
                <div class="actions">
                  @if (doublon.etat === 'PROPOSE') {
                    <button type="button" class="ts-bouton ts-bouton--principal" [disabled]="!motif().trim()"
                            (click)="decider(doublon, 'fusion')">Fusionner</button>
                    <button type="button" class="ts-bouton" [disabled]="!motif().trim()"
                            (click)="decider(doublon, 'ecart')">Écarter : deux personnes</button>
                  } @else {
                    <button type="button" class="ts-bouton" [disabled]="!motif().trim()"
                            (click)="decider(doublon, 'annulation')">Annuler la fusion</button>
                  }
                </div>
              </form>
            }
          </div>
        </section>
      }
    } @else {
      <p role="status">Chargement des doublons…</p>
    }
  `,
  styles: `
    .introduction, .precision { color: var(--ts-texte-attenue); font-size: var(--ts-taille-s); margin: 0; }
    .case { display: flex; gap: var(--ts-espace-2); align-items: center; margin: var(--ts-espace-3) 0; }
    .case input { inline-size: 1.5rem; block-size: 1.5rem; }
    .dossiers { display: grid; grid-template-columns: repeat(auto-fit, minmax(16rem, 1fr)); gap: var(--ts-espace-3); margin: 0; }
    .dossiers dt { font-weight: 600; }
    .dossiers dd { margin: 0; overflow-wrap: anywhere; }
    .decisions { margin: var(--ts-espace-3) 0; padding-left: var(--ts-espace-4); }
    .geste { display: grid; grid-template-columns: repeat(auto-fit, minmax(14rem, 1fr)); gap: var(--ts-espace-3);
      align-items: end; margin-top: var(--ts-espace-3); }
    .actions { display: flex; flex-wrap: wrap; gap: var(--ts-espace-2); }
    .etat { margin: var(--ts-espace-3) 0; }
    section { margin: var(--ts-espace-3) 0; }
  `,
})
export class DoublonsDUsagers implements OnInit {
  private readonly http = inject(HttpClient);
  private readonly notifications = inject(Notifications);

  protected readonly doublons = signal<readonly VueDoublon[] | null>(null);
  protected readonly tous = signal(false);
  protected readonly motif = signal('');

  ngOnInit(): void {
    void this.charger();
  }

  protected basculer(): void {
    this.tous.update((valeur) => !valeur);
    void this.charger();
  }

  protected async decider(doublon: VueDoublon, geste: Geste): Promise<void> {
    const adresse = geste === 'fusion'
      ? urlApi(`/api/registre-usagers/doublons/${encodeURIComponent(doublon.identifiant)}/fusion`)
      : geste === 'ecart'
        ? urlApi(`/api/registre-usagers/doublons/${encodeURIComponent(doublon.identifiant)}/ecart`)
        : urlApi(`/api/registre-usagers/doublons/${encodeURIComponent(doublon.identifiant)}/annulation`);
    try {
      const decide = await firstValueFrom(this.http.post<VueDoublon>(adresse, { motif: this.motif().trim() }));
      this.notifications.succes('Doublon décidé', `${decide.libelleEtat}.`);
      this.motif.set('');
      await this.charger();
    } catch {
      // Le refus du serveur (état, permission) est affiché par l'intercepteur.
    }
  }

  private async charger(): Promise<void> {
    try {
      this.doublons.set(await firstValueFrom(this.http.get<VueDoublon[]>(urlApi('/api/registre-usagers/doublons'),
        { params: new HttpParams().set('aDecider', !this.tous()) })));
    } catch {
      this.doublons.set([]);
    }
  }
}
