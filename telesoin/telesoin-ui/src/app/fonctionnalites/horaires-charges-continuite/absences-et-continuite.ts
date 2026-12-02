import { ChangeDetectionStrategy, Component, computed, inject, signal } from '@angular/core';
import { RouterLink } from '@angular/router';

import { NavigationOfferte } from '../../noyau/navigation-offerte';
import { libellesDeLEcran } from '../../noyau/libelles';
import { EquipeVisible, SemaineDEquipe, ServiceHoraires } from '../horaires/service-horaires';
import { ServiceInterfaces } from '../interfaces/service-interfaces';
import { LIBELLES_ABSENCES_ET_CONTINUITE } from './libelles-absences-et-continuite';

/** Une absence d'un jour, telle que le panneau la dit. */
export interface JourDAbsence {
  readonly jour: string;
  readonly type: string;
  readonly debut: string;
  readonly fin: string;
}

/** Les absences d'un intervenant pendant la semaine, dans l'ordre des jours. */
export interface AbsencesDUnIntervenant {
  readonly intervenant: string;
  readonly jours: readonly JourDAbsence[];
}

type EtatDeLaLecture = 'chargement' | 'pret' | 'illisible';

/** Les absences d'une semaine d'équipe, regroupées par intervenant (ordre de première absence). */
export function absencesParIntervenant(semaine: SemaineDEquipe): readonly AbsencesDUnIntervenant[] {
  const parIntervenant = new Map<string, JourDAbsence[]>();
  for (const jour of semaine.jours) {
    for (const membre of jour.membres) {
      for (const absence of membre.absences) {
        const jours = parIntervenant.get(membre.intervenant) ?? [];
        jours.push({ jour: jour.libelle, type: absence.type, debut: absence.debut, fin: absence.fin });
        parIntervenant.set(membre.intervenant, jours);
      }
    }
  }
  return [...parIntervenant].map(([intervenant, jours]) => ({ intervenant, jours }));
}

/**
 * Panneau « Absences et continuité » (US-576, maquette E10 ⑦) : les absences de la semaine d'une équipe, chacune avec
 * son geste « Remplacer … » — qui ouvre la continuité sur l'intervenant, avec la voie que propose le seuil du type
 * d'absence (US-584) —, puis les gestes de continuité — transférer une charge, suspendre des services — et le
 * nombre de changements de situation à décider.
 *
 * <p>Chaque partie suit l'offre de son écran : les absences se lisent si la semaine de l'équipe est offerte, les gestes
 * mènent à l'écran de continuité s'il l'est, le nombre de changements se lit si leur écran l'est. Une lecture en échec
 * le dit dans le panneau, avec « Réessayer », sans toucher au contenu de la page.
 */
@Component({
  selector: 'ts-absences-et-continuite',
  changeDetection: ChangeDetectionStrategy.OnPush,
  imports: [RouterLink],
  styles: `
    :host {
      display: block;
      min-width: 0;
    }

    .liste {
      list-style: none;
      margin: 0;
      padding: 0;
      display: flex;
      flex-direction: column;
      gap: var(--ts-espace-3);
    }

    .liste ul {
      margin: var(--ts-espace-1) 0;
      padding-left: var(--ts-espace-4);
    }

    .liste p,
    .etat {
      margin: 0;
    }

    h3 {
      margin: var(--ts-espace-3) 0 var(--ts-espace-2);
      font-size: var(--ts-taille-s);
    }

    a {
      display: inline-flex;
      align-items: center;
      min-height: var(--ts-cible-min);
    }

    /* Des liens empilés de 44 px se touchaient : huit pixels les séparent (ADR-0146). */
    .gestes {
      display: flex;
      flex-direction: column;
      gap: var(--ts-espace-2);
      list-style: none;
      margin: var(--ts-espace-3) 0 0;
      padding: var(--ts-espace-3) 0 0;
      border-top: 1px solid var(--ts-bordure);
    }
  `,
  template: `
    <section class="ts-carte" aria-labelledby="titre-absences-et-continuite">
      <div class="ts-carte__entete">
        <h2 id="titre-absences-et-continuite">{{ t('ecran.absences-et-continuite.titre') }}</h2>
      </div>
      <div class="ts-carte__corps" [attr.aria-busy]="etat() === 'chargement'">
        @if (lireLesAbsences()) {
          @if (equipes().length > 1) {
            <div class="ts-champ">
              <label class="ts-champ__intitule" for="absences-equipe">{{ t('ecran.absences-et-continuite.equipe') }}</label>
              <select id="absences-equipe" class="ts-champ__controle" (change)="choisir($any($event.target).value)">
                @for (candidate of equipes(); track candidate.identifiant) {
                  <option [value]="candidate.identifiant" [selected]="candidate.identifiant === equipe()">{{ candidate.libelle }}</option>
                }
              </select>
            </div>
          }
          @switch (etat()) {
            @case ('chargement') {
              <p class="etat">{{ t('ecran.absences-et-continuite.chargement') }}</p>
            }
            @case ('illisible') {
              <p class="etat" role="alert">{{ t('ecran.absences-et-continuite.illisible') }}</p>
              <button type="button" class="ts-bouton" (click)="relire()">{{ t('ecran.absences-et-continuite.reessayer') }}</button>
            }
            @default {
              @if (semaine(); as s) {
                <h3>{{ t('ecran.absences-et-continuite.semaine', { du: s.du, au: s.au }) }}</h3>
                <ul class="liste">
                  @for (absent of absences(); track absent.intervenant) {
                    <li>
                      <p><strong>{{ absent.intervenant }}</strong></p>
                      <ul>
                        @for (jour of absent.jours; track $index) {
                          <li>{{ t('ecran.absences-et-continuite.absence', { jour: jour.jour, type: jour.type, debut: jour.debut, fin: jour.fin }) }}</li>
                        }
                      </ul>
                      @if (versLaContinuite()) {
                        <a routerLink="/continuite" [queryParams]="{ intervenant: absent.intervenant }">{{ t('ecran.absences-et-continuite.remplacer', { intervenant: absent.intervenant }) }}</a>
                      }
                    </li>
                  } @empty {
                    <li>{{ t('ecran.absences-et-continuite.aucune-absence') }}</li>
                  }
                </ul>
              } @else {
                <p class="etat">{{ t('ecran.absences-et-continuite.aucune-equipe') }}</p>
              }
            }
          }
        }
        @if (versLaContinuite() || versLesChangements()) {
          <ul class="gestes" [attr.aria-label]="t('ecran.absences-et-continuite.gestes')">
            @if (versLaContinuite()) {
              <li><a routerLink="/continuite">{{ t('ecran.absences-et-continuite.transferer') }}</a></li>
              <li><a routerLink="/continuite">{{ t('ecran.absences-et-continuite.suspendre') }}</a></li>
            }
            @if (versLesChangements()) {
              <li>
                <a routerLink="/changements-de-situation">{{ aDecider() === null
                  ? t('ecran.absences-et-continuite.changements-sans-nombre')
                  : t('ecran.absences-et-continuite.changements', { nombre: aDecider() }) }}</a>
              </li>
            }
          </ul>
        }
      </div>
    </section>
  `,
})
export class AbsencesEtContinuite {
  protected readonly t = libellesDeLEcran(LIBELLES_ABSENCES_ET_CONTINUITE);
  private readonly horaires = inject(ServiceHoraires);
  private readonly interfaces = inject(ServiceInterfaces);
  private readonly navigation = inject(NavigationOfferte);

  protected readonly lireLesAbsences = computed(() => this.navigation.estOffert('/disponibilites-de-l-equipe'));
  protected readonly versLaContinuite = computed(() => this.navigation.estOffert('/continuite'));
  protected readonly versLesChangements = computed(() => this.navigation.estOffert('/changements-de-situation'));

  protected readonly equipes = signal<readonly EquipeVisible[]>([]);
  protected readonly equipe = signal('');
  protected readonly semaine = signal<SemaineDEquipe | null>(null);
  protected readonly etat = signal<EtatDeLaLecture>('pret');
  /** Le nombre de changements à décider; inconnu (lecture en échec), le lien reste, sans nombre. */
  protected readonly aDecider = signal<number | null>(null);
  protected readonly absences = computed(() => {
    const semaine = this.semaine();
    return semaine === null ? [] : absencesParIntervenant(semaine);
  });

  constructor() {
    void this.lireLesEquipes();
    void this.compterLesChangements();
  }

  protected async choisir(equipe: string): Promise<void> {
    this.equipe.set(equipe);
    await this.lireLaSemaine();
  }

  protected async relire(): Promise<void> {
    await (this.equipes().length === 0 ? this.lireLesEquipes() : this.lireLaSemaine());
  }

  private async lireLesEquipes(): Promise<void> {
    if (!this.lireLesAbsences()) {
      return;
    }
    this.etat.set('chargement');
    try {
      const equipes = await this.horaires.equipes();
      this.equipes.set(equipes);
      this.equipe.set(equipes[0]?.identifiant ?? '');
    } catch {
      this.etat.set('illisible');
      return;
    }
    await this.lireLaSemaine();
  }

  private async lireLaSemaine(): Promise<void> {
    if (this.equipe() === '') {
      this.semaine.set(null);
      this.etat.set('pret');
      return;
    }
    this.etat.set('chargement');
    try {
      this.semaine.set(await this.horaires.semaineDEquipe(this.equipe()));
      this.etat.set('pret');
    } catch {
      this.etat.set('illisible');
    }
  }

  private async compterLesChangements(): Promise<void> {
    if (!this.versLesChangements()) {
      return;
    }
    try {
      this.aDecider.set((await this.interfaces.changements(true)).length);
    } catch {
      this.aDecider.set(null);
    }
  }
}
