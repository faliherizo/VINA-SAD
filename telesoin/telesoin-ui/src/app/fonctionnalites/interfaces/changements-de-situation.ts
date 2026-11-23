import { DatePipe } from '@angular/common';
import { ChangeDetectionStrategy, Component, OnInit, inject, signal } from '@angular/core';

import { Notifications } from '../../noyau/notifications';
import { Choix } from '../organisation/service-organisation';
import { ServicePlanification } from '../planification/service-planification';
import { MOTIF_DE_SUSPENSION } from '../planification/service-continuite';
import { ServiceInterfaces, VueChangement } from './service-interfaces';

/**
 * Changements de situation reçus des systèmes sources (critère 5.4, ADR-0063) : une hospitalisation, un hébergement,
 * un décès ou un retour à domicile arrive comme une alerte; l'équipe suspend les services — avec le motif et la
 * période de la suspension (5.11) — ou écarte l'alerte avec un motif. Rien n'est suspendu d'office.
 */
@Component({
  selector: 'ts-changements-de-situation',
  changeDetection: ChangeDetectionStrategy.OnPush,
  imports: [DatePipe],
  template: `
    <h1>Changements de situation</h1>
    <p class="introduction">
      Signalés par les systèmes sources autorisés et rapprochés de l'usager par son identifiant. Une proposition, non
      une décision : suspendez les services ou écartez l'alerte en disant pourquoi.
    </p>
    <div class="ts-champ ts-champ--case">
      <input id="situations-decides" type="checkbox" [checked]="aussiDecides()" (change)="basculer()" />
      <label for="situations-decides">Afficher aussi les changements déjà décidés</label>
    </div>

    @if (changements(); as liste) {
      @if (liste.length === 0) {
        <p role="status" class="etat">Aucun changement de situation à décider.</p>
      }
      @for (changement of liste; track changement.identifiant) {
        <section class="ts-carte" [attr.aria-labelledby]="'situation-' + changement.identifiant">
          <div class="ts-carte__entete">
            <h2 [id]="'situation-' + changement.identifiant">{{ changement.libelleNature }} — {{ changement.nomUsager }}</h2>
            <p class="precision">
              Survenu le {{ changement.survenue | date: 'medium' }}; signalé par {{ changement.source }} le
              {{ changement.signaleLe | date: 'medium' }}.
            </p>
          </div>
          <div class="ts-carte__corps">
            @if (!changement.aDecider) {
              <p role="status">
                {{ changement.issue === 'SUSPENDU' ? 'Services suspendus' : 'Écarté' }} par {{ changement.decidePar }} le
                {{ changement.decideLe | date: 'medium' }}{{ changement.motif ? ' — ' + changement.motif : '' }}.
              </p>
            } @else {
              @if (changement.proposeUneSuspension) {
                <form class="grille" (submit)="$event.preventDefault(); suspendre(changement)">
                  <div class="ts-champ">
                    <label class="ts-champ__intitule" [for]="'motif-' + changement.identifiant">Motif de suspension</label>
                    <select [id]="'motif-' + changement.identifiant" class="ts-champ__controle" required
                            (change)="motif.set($any($event.target).value)">
                      <option value="">Choisir…</option>
                      @for (choix of motifs(); track choix.id) {
                        <option [value]="choix.id">{{ choix.libelle }}</option>
                      }
                    </select>
                  </div>
                  <div class="ts-champ">
                    <label class="ts-champ__intitule" [for]="'du-' + changement.identifiant">À compter du</label>
                    <input [id]="'du-' + changement.identifiant" type="date" class="ts-champ__controle" required
                           [value]="du()" (input)="du.set($any($event.target).value)" />
                  </div>
                  <div class="ts-champ">
                    <label class="ts-champ__intitule" [for]="'au-' + changement.identifiant">Jusqu'au (facultatif)</label>
                    <input [id]="'au-' + changement.identifiant" type="date" class="ts-champ__controle"
                           [value]="au()" (input)="au.set($any($event.target).value)" />
                  </div>
                  <div class="ts-champ">
                    <label class="ts-champ__intitule" [for]="'precision-' + changement.identifiant">Précision</label>
                    <input [id]="'precision-' + changement.identifiant" class="ts-champ__controle" maxlength="500"
                           [value]="precision()" (input)="precision.set($any($event.target).value)" />
                  </div>
                  <div class="actions">
                    <button type="submit" class="ts-bouton ts-bouton--principal" [disabled]="!motif() || !du()">
                      Suspendre les services
                    </button>
                  </div>
                </form>
              }
              <form class="grille" (submit)="$event.preventDefault(); ecarter(changement)">
                <div class="ts-champ">
                  <label class="ts-champ__intitule" [for]="'ecart-' + changement.identifiant">Motif pour écarter</label>
                  <input [id]="'ecart-' + changement.identifiant" class="ts-champ__controle" required maxlength="500"
                         [value]="motifEcart()" (input)="motifEcart.set($any($event.target).value)" />
                </div>
                <div class="actions">
                  <button type="submit" class="ts-bouton" [disabled]="!motifEcart().trim()">Écarter l'alerte</button>
                </div>
              </form>
            }
          </div>
        </section>
      }
    } @else {
      <p role="status">Chargement des changements de situation…</p>
    }
  `,
  styles: `
    .introduction, .precision { color: var(--ts-texte-attenue); font-size: var(--ts-taille-s); margin: 0; }
    .grille { display: grid; grid-template-columns: repeat(auto-fit, minmax(12rem, 1fr)); gap: var(--ts-espace-3);
      align-items: end; margin-bottom: var(--ts-espace-3); }
    .actions { display: flex; flex-wrap: wrap; gap: var(--ts-espace-2); }
    .ts-champ--case { display: flex; gap: var(--ts-espace-2); align-items: center; margin: var(--ts-espace-3) 0; }
    .ts-champ--case input { inline-size: 1.5rem; block-size: 1.5rem; }
    .etat { margin: var(--ts-espace-3) 0; }
    section { margin: var(--ts-espace-3) 0; }
  `,
})
export class ChangementsDeSituation implements OnInit {
  private readonly interfaces = inject(ServiceInterfaces);
  private readonly planification = inject(ServicePlanification);
  private readonly notifications = inject(Notifications);

  protected readonly changements = signal<readonly VueChangement[] | null>(null);
  protected readonly motifs = signal<readonly Choix[]>([]);
  protected readonly aussiDecides = signal(false);
  protected readonly motif = signal('');
  protected readonly du = signal(new Date().toISOString().slice(0, 10));
  protected readonly au = signal('');
  protected readonly precision = signal('');
  protected readonly motifEcart = signal('');

  ngOnInit(): void {
    void this.charger();
    void this.planification.referentiel(MOTIF_DE_SUSPENSION).then((motifs) => this.motifs.set(motifs), () => undefined);
  }

  protected basculer(): void {
    this.aussiDecides.update((valeur) => !valeur);
    void this.charger();
  }

  protected async suspendre(changement: VueChangement): Promise<void> {
    try {
      await this.interfaces.suspendre(changement.identifiant, {
        motif: this.motif(), precision: this.precision().trim() || null, du: this.du(), au: this.au() || null,
        services: [],
      });
      this.notifications.succes('Services suspendus', `${changement.nomUsager} : ${changement.libelleNature}.`);
      this.precision.set('');
      await this.charger();
    } catch {
      // Le refus du serveur (période, permission) est affiché par l'intercepteur.
    }
  }

  protected async ecarter(changement: VueChangement): Promise<void> {
    try {
      await this.interfaces.ecarter(changement.identifiant, this.motifEcart().trim());
      this.notifications.succes('Alerte écartée', `${changement.nomUsager} : ${changement.libelleNature}.`);
      this.motifEcart.set('');
      await this.charger();
    } catch {
      // Le refus du serveur est affiché par l'intercepteur.
    }
  }

  private async charger(): Promise<void> {
    try {
      this.changements.set(await this.interfaces.changements(!this.aussiDecides()));
    } catch {
      this.changements.set([]);
    }
  }
}
