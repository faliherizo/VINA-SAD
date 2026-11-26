import { ChangeDetectionStrategy, Component, OnInit, inject, signal } from '@angular/core';

import { libellesDeLEcran } from '../../noyau/libelles';
import { Notifications } from '../../noyau/notifications';
import { LIBELLES_FAITS_ICLSC } from './libelles-faits-iclsc';
import { ServiceInterfaces, VueFaitICLSC } from './service-interfaces';
import { DateRegionale } from '../../noyau/formats-regionaux';

/**
 * Faits reçus d'I-CLSC (critères 19.8 et 3.1, ADR-0112) : demandes, épisodes, assignations, statuts et identifiants nés
 * dans I-CLSC, rapprochés de l'usager. I-CLSC reste le système source : l'équipe accepte un fait — un identifiant est
 * alors porté à la fiche — ou l'écarte en disant pourquoi.
 */
@Component({
  selector: 'ts-faits-iclsc',
  changeDetection: ChangeDetectionStrategy.OnPush,
  imports: [DateRegionale],
  template: `
    <h1>{{ t('ecran.faits-iclsc.titre') }}</h1>
    <p class="introduction">{{ t('ecran.faits-iclsc.introduction') }}</p>
    <div class="ts-champ ts-champ--case">
      <input id="faits-decides" type="checkbox" [checked]="aussiDecides()" (change)="basculer()" />
      <label for="faits-decides">{{ t('ecran.faits-iclsc.afficher-aussi-les-decides') }}</label>
    </div>

    @if (faits(); as liste) {
      @if (liste.length === 0) {
        <p role="status" class="etat">{{ t('ecran.faits-iclsc.aucun-fait') }}</p>
      }
      @for (fait of liste; track fait.identifiant) {
        <section class="ts-carte" [attr.aria-labelledby]="'fait-' + fait.identifiant">
          <div class="ts-carte__entete">
            <h2 [id]="'fait-' + fait.identifiant">{{ fait.libelleNature }} — {{ fait.nomUsager }}</h2>
            <p class="precision">
              {{ t('ecran.faits-iclsc.survenu', { survenu: (fait.survenu | date: 'medium'), identifiant: fait.identifiantICLSC, recuLe: (fait.recuLe | date: 'medium') }) }}
            </p>
          </div>
          <div class="ts-carte__corps">
            @if (fait.objet || fait.codeDeService || fait.detail) {
              <p>{{ t('ecran.faits-iclsc.contenu', { objet: fait.objet || '—', service: fait.codeDeService || '—', detail: fait.detail || '—' }) }}</p>
            }
            @if (!fait.aDecider) {
              <p role="status">
                {{ t(fait.issue === 'ACCEPTE' ? 'ecran.faits-iclsc.accepte' : 'ecran.faits-iclsc.ecarte', { par: fait.decidePar, le: (fait.decideLe | date: 'medium'), motif: fait.motif ? ' — ' + fait.motif : '' }) }}
              </p>
            } @else {
              <form class="grille" (submit)="$event.preventDefault()">
                <div class="ts-champ">
                  <label class="ts-champ__intitule" [for]="'motif-' + fait.identifiant">{{ t('ecran.faits-iclsc.motif') }}</label>
                  <input [id]="'motif-' + fait.identifiant" class="ts-champ__controle" maxlength="500"
                         [attr.aria-describedby]="'aide-' + fait.identifiant"
                         [value]="motif()" (input)="motif.set($any($event.target).value)" />
                  <span [id]="'aide-' + fait.identifiant" class="ts-champ__aide">{{ t('ecran.faits-iclsc.aide-motif') }}</span>
                </div>
                <div class="actions">
                  <button type="button" class="ts-bouton ts-bouton--principal" (click)="accepter(fait)">
                    {{ t(fait.nature === 'IDENTIFIANT' ? 'ecran.faits-iclsc.porter-a-la-fiche' : 'ecran.faits-iclsc.accepter') }}
                  </button>
                  <button type="button" class="ts-bouton" [disabled]="!motif().trim()" (click)="ecarter(fait)">
                    {{ t('ecran.faits-iclsc.ecarter') }}
                  </button>
                </div>
              </form>
            }
          </div>
        </section>
      }
    } @else {
      <p role="status">{{ t('ecran.faits-iclsc.chargement') }}</p>
    }
  `,
  styles: `
    .introduction, .precision { color: var(--ts-texte-attenue); font-size: var(--ts-taille-s); margin: 0; }
    .grille { display: grid; grid-template-columns: repeat(auto-fit, minmax(14rem, 1fr)); gap: var(--ts-espace-3);
      align-items: end; }
    .actions { display: flex; flex-wrap: wrap; gap: var(--ts-espace-2); }
    .ts-champ--case { display: flex; gap: var(--ts-espace-2); align-items: center; margin: var(--ts-espace-3) 0; }
    .ts-champ--case input { inline-size: 1.5rem; block-size: 1.5rem; }
    .etat { margin: var(--ts-espace-3) 0; }
    section { margin: var(--ts-espace-3) 0; overflow-wrap: anywhere; }
  `,
})
export class FaitsICLSC implements OnInit {
  protected readonly t = libellesDeLEcran(LIBELLES_FAITS_ICLSC);
  private readonly interfaces = inject(ServiceInterfaces);
  private readonly notifications = inject(Notifications);

  protected readonly faits = signal<readonly VueFaitICLSC[] | null>(null);
  protected readonly aussiDecides = signal(false);
  protected readonly motif = signal('');

  ngOnInit(): void {
    void this.charger();
  }

  protected basculer(): void {
    this.aussiDecides.update((valeur) => !valeur);
    void this.charger();
  }

  protected async accepter(fait: VueFaitICLSC): Promise<void> {
    await this.decider(fait, () => this.interfaces.accepterFaitICLSC(fait.identifiant, this.motif().trim() || null),
      'ecran.faits-iclsc.fait-accepte');
  }

  protected async ecarter(fait: VueFaitICLSC): Promise<void> {
    await this.decider(fait, () => this.interfaces.ecarterFaitICLSC(fait.identifiant, this.motif().trim()),
      'ecran.faits-iclsc.fait-ecarte');
  }

  private async decider(fait: VueFaitICLSC, geste: () => Promise<VueFaitICLSC>,
                        titre: 'ecran.faits-iclsc.fait-accepte' | 'ecran.faits-iclsc.fait-ecarte'): Promise<void> {
    try {
      await geste();
      this.notifications.succes(this.t(titre), `${fait.nomUsager} : ${fait.libelleNature}.`);
      this.motif.set('');
      await this.charger();
    } catch {
      // Le refus du serveur (motif, doublon d'identifiant, permission) est affiché par l'intercepteur.
    }
  }

  private async charger(): Promise<void> {
    try {
      this.faits.set(await this.interfaces.faitsICLSC(!this.aussiDecides()));
    } catch {
      this.faits.set([]);
    }
  }
}
