import { ChangeDetectionStrategy, Component, inject, signal } from '@angular/core';
import { FormsModule } from '@angular/forms';

import { EquipeVisible, SemaineDEquipe, ServiceHoraires, decalerLaSemaine, periodesEnClair } from './service-horaires';
import { STYLES_DES_HORAIRES } from './styles-horaires';
import { libellesDeLEcran } from '../../noyau/libelles';
import { LIBELLES_DISPONIBILITES_DE_L_EQUIPE } from './libelles-disponibilites-de-l-equipe';

/**
 * Disponibilités de l'équipe (critère 5.1 du Devis, ADR-0033) : la semaine d'une équipe, une liste par
 * jour, et dans chaque jour chaque membre avec son statut en toutes lettres, ses heures et ses absences.
 * Une liste plutôt qu'une grille : elle se lit et se parcourt au clavier sur un téléphone.
 */
@Component({
  selector: 'ts-disponibilites-de-l-equipe',
  changeDetection: ChangeDetectionStrategy.OnPush,
  imports: [FormsModule],
  styles: [STYLES_DES_HORAIRES],
  template: `
    <header class="ts-entete-page">
      <div class="ts-entete-page__titre">
        <h1>{{ t('ecran.disponibilites-de-l-equipe.disponibilites-de-l-equipe') }}</h1>
        <p class="ts-entete-page__precision">
          {{ t('ecran.disponibilites-de-l-equipe.qui-est-disponible-chaque-jour-de-la-semaine') }}
        </p>
      </div>
    </header>

    <section class="ts-carte" aria-labelledby="titre-equipe">
      <div class="ts-carte__entete">
        <h2 id="titre-equipe">{{ t('ecran.disponibilites-de-l-equipe.semaine-de-l-equipe') }}</h2>
      </div>
      <div class="ts-carte__corps">
        <div class="barre">
          <div class="champ">
            <label for="equipe-semaine">{{ t('ecran.disponibilites-de-l-equipe.equipe') }}</label>
            <select id="equipe-semaine" class="ts-champ__controle" name="equipe" [ngModel]="equipe()"
                    (ngModelChange)="choisirLEquipe($event)">
              <option value="">{{ t('ecran.disponibilites-de-l-equipe.choisissez-une-equipe') }}</option>
              @for (candidate of equipes(); track candidate.identifiant) {
                <option [value]="candidate.identifiant">{{ candidate.libelle }}</option>
              }
            </select>
          </div>
          @if (semaine()) {
            <button type="button" class="ts-bouton" (click)="changerDeSemaine(-1)">{{ t('ecran.disponibilites-de-l-equipe.semaine-precedente') }}</button>
            <button type="button" class="ts-bouton" (click)="changerDeSemaine(0)">{{ t('ecran.disponibilites-de-l-equipe.cette-semaine') }}</button>
            <button type="button" class="ts-bouton" (click)="changerDeSemaine(1)">{{ t('ecran.disponibilites-de-l-equipe.semaine-suivante') }}</button>
          }
        </div>
        @if (semaine(); as s) {
          <p class="totaux">{{ t('ecran.disponibilites-de-l-equipe.du-au-heures-du-fuseau', { du: s.du, au: s.au, fuseau: s.fuseau }) }}</p>
          <ol class="jours" [attr.aria-label]="t('ecran.disponibilites-de-l-equipe.jours-de-la-semaine', { equipe: s.equipe.libelle })">
            @for (jour of s.jours; track jour.date) {
              <li class="ligne">
                <div class="ligne__principal">
                  <h3 class="jour__titre">{{ t('ecran.disponibilites-de-l-equipe.disponible', { jour: jour.libelle, disponibles: jour.disponibles, membres: jour.membres.length }) }}</h3>
                  <ul class="membres" [attr.aria-label]="t('ecran.disponibilites-de-l-equipe.membres', { jour: jour.libelle })">
                    @for (membre of jour.membres; track membre.intervenant) {
                      <li class="jour" [attr.data-statut]="membre.statut">
                        <div class="ligne__principal">
                          <p class="ligne__titre">{{ membre.intervenant }}</p>
                          <p class="statut">{{ membre.libelleStatut }}</p>
                          <p class="detail">{{ t('ecran.disponibilites-de-l-equipe.heures-disponibles', { heures: heures(membre.disponibles) }) }}</p>
                          @for (absence of membre.absences; track $index) {
                            <p class="detail">{{ t('ecran.disponibilites-de-l-equipe.absence', { type: absence.type, debut: absence.debut, fin: absence.fin }) }}</p>
                          }
                        </div>
                      </li>
                    } @empty {
                      <li class="vide">{{ t('ecran.disponibilites-de-l-equipe.cette-equipe-n-a-aucun-membre') }}</li>
                    }
                  </ul>
                </div>
              </li>
            }
          </ol>
        } @else {
          <p class="vide">{{ t('ecran.disponibilites-de-l-equipe.choisissez-une-equipe-pour-voir-sa-semaine') }}</p>
        }
      </div>
    </section>
  `,
})
export class DisponibilitesDeLEquipe {
  protected readonly t = libellesDeLEcran(LIBELLES_DISPONIBILITES_DE_L_EQUIPE);
  private readonly service = inject(ServiceHoraires);

  protected readonly equipes = signal<readonly EquipeVisible[]>([]);
  protected readonly equipe = signal('');
  protected readonly semaine = signal<SemaineDEquipe | null>(null);
  protected readonly heures = periodesEnClair;

  constructor() {
    void this.chargerLesEquipes();
  }

  protected async choisirLEquipe(equipe: string): Promise<void> {
    this.equipe.set(equipe);
    await this.charger();
  }

  protected async changerDeSemaine(decalage: number): Promise<void> {
    const courante = this.semaine();
    await this.charger(decalage === 0 || !courante ? undefined : decalerLaSemaine(courante.du, decalage));
  }

  private async charger(semaine?: string): Promise<void> {
    if (!this.equipe()) {
      this.semaine.set(null);
      return;
    }
    try {
      this.semaine.set(await this.service.semaineDEquipe(this.equipe(), semaine));
    } catch {
      this.semaine.set(null);
    }
  }

  private async chargerLesEquipes(): Promise<void> {
    try {
      this.equipes.set(await this.service.equipes());
    } catch {
      this.equipes.set([]);
    }
  }
}
