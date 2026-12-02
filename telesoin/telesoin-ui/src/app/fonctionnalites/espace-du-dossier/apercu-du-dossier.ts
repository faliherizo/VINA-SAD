import { ChangeDetectionStrategy, Component, WritableSignal, computed, effect, inject, input, signal } from '@angular/core';

import { ContexteUtilisateur, Role } from '../../noyau/contexte-utilisateur';
import { DateRegionale } from '../../noyau/formats-regionaux';
import { Horloge } from '../../noyau/horloge';
import { libellesDeLEcran } from '../../noyau/libelles';
import { ElementDeChronologie } from '../fiche-usager/service-chronologie-du-dossier';
import { Occurrence } from '../planification/service-planification';
import { ResumeDuPlan } from '../plans-d-intervention/service-plans-d-intervention';
import { VueTache } from '../taches/service-taches';
import { CarteDeLApercu, Lecture } from './carte-de-l-apercu';
import { LIBELLES_APERCU_DU_DOSSIER } from './libelles-apercu-du-dossier';
import { ELEMENTS_PAR_CARTE, ServiceEspaceDuDossier } from './service-espace-du-dossier';

/** Une lecture que la personne n'a pas le droit de faire n'est pas tentée : la carte n'est pas rendue. */
type Carte<T> = Lecture<T> | null;

/**
 * Onglet « Aperçu » de l'espace de l'usager (US-569, maquette E05 ⑤) : ce qui s'en vient et ce qui est ouvert.
 *
 * <p>Quatre cartes — prochaines interventions, plans en vigueur, tâches ouvertes, dernières notes —, chacune lue
 * à une adresse existante et sous la permission que le serveur exige pour elle : une carte refusée d'avance n'est
 * pas rendue, plutôt que d'afficher un refus à la place d'un résumé. Chaque carte mène à l'écran qui détaille.
 */
@Component({
  selector: 'ts-apercu-du-dossier',
  changeDetection: ChangeDetectionStrategy.OnPush,
  imports: [CarteDeLApercu, DateRegionale],
  template: `
    <h2 class="ts-lecteur-ecran">{{ t('ecran.apercu-du-dossier.apercu') }}</h2>

    @if (aucuneCarte()) {
      <p class="ts-carte ts-etat-vide">{{ t('ecran.apercu-du-dossier.aucune-carte') }}</p>
    }

    <div class="cartes">
      @if (interventions(); as carte) {
        <ts-carte-de-l-apercu
          cle="apercu-interventions"
          [titre]="t('ecran.apercu-du-dossier.prochaines-interventions')"
          [etat]="carte.etat"
          [illisible]="t('ecran.apercu-du-dossier.prochaines-interventions-illisibles')"
          lien="/agenda"
          [libelleDuLien]="t('ecran.apercu-du-dossier.ouvrir-l-agenda')"
        >
          @if (carte.etat === 'lue') {
            <ul class="liste">
              @for (occurrence of premieres(carte.valeur); track occurrence.identifiant) {
                <li>
                  <strong>{{ occurrence.debut | date: 'EEE d MMM, HH:mm' }}</strong>
                  <span>{{ occurrence.service.libelle }} · {{ occurrence.mode.libelle }}</span>
                </li>
              } @empty {
                <li class="vide">{{ t('ecran.apercu-du-dossier.aucune-intervention') }}</li>
              }
            </ul>
          }
        </ts-carte-de-l-apercu>
      }

      @if (plans(); as carte) {
        <ts-carte-de-l-apercu
          cle="apercu-plans"
          [titre]="t('ecran.apercu-du-dossier.plans-en-vigueur')"
          [etat]="carte.etat"
          [illisible]="t('ecran.apercu-du-dossier.plans-illisibles')"
          [lien]="['/usagers', identifiant(), 'plans']"
          [libelleDuLien]="t('ecran.apercu-du-dossier.ouvrir-les-plans')"
        >
          @if (carte.etat === 'lue') {
            <ul class="liste">
              @for (plan of premieres(carte.valeur); track plan.identifiant) {
                <li>
                  {{ t('ecran.apercu-du-dossier.plan-en-vigueur', { type: plan.type, titre: plan.titre, version: plan.versionEnVigueur ?? '' }) }}
                </li>
              } @empty {
                <li class="vide">{{ t('ecran.apercu-du-dossier.aucun-plan') }}</li>
              }
            </ul>
          }
        </ts-carte-de-l-apercu>
      }

      @if (taches(); as carte) {
        <ts-carte-de-l-apercu
          cle="apercu-taches"
          [titre]="titreDesTaches(carte)"
          [etat]="carte.etat"
          [illisible]="t('ecran.apercu-du-dossier.taches-illisibles')"
          lien="/taches"
          [libelleDuLien]="t('ecran.apercu-du-dossier.ouvrir-les-taches')"
        >
          @if (carte.etat === 'lue') {
            <ul class="liste">
              @for (tache of premieres(carte.valeur); track tache.identifiant) {
                <li>
                  <span>{{ tache.libelle }}</span>
                  <span class="meta">
                    {{ t('ecran.apercu-du-dossier.echeance', { echeance: (tache.echeance | date: 'longDate') }) }}
                    @if (tache.enRetard) {
                      <span class="ts-badge ts-badge--urgente">{{ t('ecran.apercu-du-dossier.en-retard') }}</span>
                    }
                  </span>
                </li>
              } @empty {
                <li class="vide">{{ t('ecran.apercu-du-dossier.aucune-tache') }}</li>
              }
            </ul>
          }
        </ts-carte-de-l-apercu>
      }

      @if (notes(); as carte) {
        <ts-carte-de-l-apercu
          cle="apercu-notes"
          [titre]="t('ecran.apercu-du-dossier.dernieres-notes')"
          [etat]="carte.etat"
          [illisible]="t('ecran.apercu-du-dossier.notes-illisibles')"
          [lien]="['/usagers', identifiant(), 'chronologie']"
          [libelleDuLien]="t('ecran.apercu-du-dossier.ouvrir-la-chronologie')"
        >
          @if (carte.etat === 'lue') {
            <ul class="liste">
              @for (element of carte.valeur; track element.identifiant) {
                <li>
                  <strong>{{ element.effetA | date: 'longDate' }} · {{ element.rubriqueLibelle }} · {{ element.titre }}</strong>
                  @if (element.auteur) {
                    <span class="meta">{{ t('ecran.apercu-du-dossier.par', { auteur: element.auteur }) }}</span>
                  }
                  @if (element.detail) {
                    <span class="extrait">{{ element.detail }}</span>
                  }
                </li>
              } @empty {
                <li class="vide">{{ t('ecran.apercu-du-dossier.aucune-note') }}</li>
              }
            </ul>
          }
        </ts-carte-de-l-apercu>
      }
    </div>
  `,
  styles: `
    :host {
      display: block;
    }

    .cartes {
      display: grid;
      grid-template-columns: repeat(auto-fit, minmax(min(22rem, 100%), 1fr));
      gap: var(--ts-espace-4);
    }

    .liste {
      display: flex;
      flex-direction: column;
      gap: var(--ts-espace-3);
      margin: 0;
      padding: 0;
      list-style: none;
    }

    .liste li {
      display: flex;
      flex-direction: column;
      gap: var(--ts-espace-1);
      overflow-wrap: anywhere;
    }

    .meta {
      display: flex;
      flex-wrap: wrap;
      align-items: center;
      gap: var(--ts-espace-2);
      font-size: var(--ts-taille-s);
      color: var(--ts-texte-attenue);
    }

    /* Un extrait, non la note : trois lignes au plus, la chronologie donne le reste. */
    .extrait {
      display: -webkit-box;
      -webkit-line-clamp: 3;
      -webkit-box-orient: vertical;
      overflow: hidden;
    }

    .vide {
      color: var(--ts-texte-attenue);
    }
  `,
})
export class ApercuDuDossier {
  protected readonly t = libellesDeLEcran(LIBELLES_APERCU_DU_DOSSIER);
  private readonly service = inject(ServiceEspaceDuDossier);
  private readonly contexte = inject(ContexteUtilisateur);
  private readonly horloge = inject(Horloge);

  /** Fourni par la route de l'onglet, qui le tient de l'espace (app.routes.ts). */
  readonly identifiant = input.required<string>();

  protected readonly interventions = signal<Carte<readonly Occurrence[]>>(null);
  protected readonly plans = signal<Carte<readonly ResumeDuPlan[]>>(null);
  protected readonly taches = signal<Carte<readonly VueTache[]>>(null);
  protected readonly notes = signal<Carte<readonly ElementDeChronologie[]>>(null);

  protected readonly aucuneCarte = computed(
    () => !this.interventions() && !this.plans() && !this.taches() && !this.notes(),
  );

  constructor() {
    effect(() => {
      const usager = this.identifiant();
      void this.remplir(this.interventions, this.permet('planification.agenda.consulter', 'ROLE_TS_INTERVENANT',
        'ROLE_TS_PILOTAGE'), () => this.service.prochainesInterventions(usager, this.horloge.maintenant()));
      void this.remplir(this.plans, this.permet('dossier-sante.plans.consulter', 'ROLE_TS_INTERVENANT',
        'ROLE_TS_PILOTAGE'), () => this.service.plansEnVigueur(usager));
      void this.remplir(this.taches, this.permet('prise-en-charge.taches.consulter', 'ROLE_TS_INTERVENANT',
        'ROLE_TS_PILOTAGE', 'ROLE_TS_INSCRIPTION', 'ROLE_TS_PARC'), () => this.service.tachesOuvertes(usager));
      void this.remplir(this.notes, this.permet('usager.chronologie.consulter', 'ROLE_TS_INTERVENANT',
        'ROLE_TS_PILOTAGE'), () => this.service.dernieresNotes(usager));
    });
  }

  protected premieres<T>(elements: readonly T[]): readonly T[] {
    return elements.slice(0, ELEMENTS_PAR_CARTE);
  }

  protected titreDesTaches(carte: Lecture<readonly VueTache[]>): string {
    return carte.etat === 'lue'
      ? this.t('ecran.apercu-du-dossier.taches-ouvertes', { nombre: carte.valeur.length })
      : this.t('ecran.apercu-du-dossier.taches-ouvertes-sans-nombre');
  }

  private permet(permission: string, ...roles: readonly Role[]): boolean {
    return this.contexte.possedeLaPermission(permission, ...roles);
  }

  private async remplir<T>(
    carte: WritableSignal<Carte<T>>,
    permise: boolean,
    lire: () => Promise<T>,
  ): Promise<void> {
    if (!permise) {
      carte.set(null);
      return;
    }
    carte.set({ etat: 'chargement' });
    try {
      carte.set({ etat: 'lue', valeur: await lire() });
    } catch {
      carte.set({ etat: 'illisible' });
    }
  }
}
