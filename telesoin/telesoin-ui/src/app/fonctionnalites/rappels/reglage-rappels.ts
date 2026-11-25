import { ChangeDetectionStrategy, Component, OnInit, computed, inject, signal } from '@angular/core';

import { ServiceReglageRappels } from './service-reglage-rappels';
import { libellesDeLEcran, Traduction, livre } from '../../noyau/libelles';
import { LIBELLES_REGLAGE_RAPPELS } from './libelles-reglage-rappels';

/**
 * Fuseaux offerts. Le premier, sans code, suit le fuseau de l'établissement (DYN-05) : c'est le
 * défaut, et le seul qui suive un changement de ce fuseau. Les autres s'imposent aux rappels; le
 * Québec en couvre deux — l'Est, et l'extrême est de la Côte-Nord.
 */
const FUSEAUX = (traduire: Traduction<keyof typeof LIBELLES_REGLAGE_RAPPELS> = livre(LIBELLES_REGLAGE_RAPPELS)): readonly { readonly code: string; readonly libelle: string }[] => ([
  { code: '', get libelle() { return traduire('ecran.reglage-rappels.celui-de-l-etablissement'); } },
  { code: 'America/Toronto', get libelle() { return traduire('ecran.reglage-rappels.heure-de-l-est-montreal-quebec'); } },
  { code: 'America/Blanc-Sablon', get libelle() { return traduire('ecran.reglage-rappels.heure-de-l-atlantique-blanc-sablon'); } },
]);

/**
 * Horaire des rappels de l’établissement — section 10.3 de l'avis.
 *
 * <p>Le réglage vivait jusqu'ici dans le code : douze heures de part et d'autre de l'échéance,
 * quelle que soit l'heure. Un usager dont la mesure était attendue au petit matin recevait donc son
 * rappel en pleine nuit. Pour une personne âgée, c'est la manière la plus sûre de lui faire
 * désinstaller l'application — et le service perdait l'adhésion qu'il cherchait à soutenir.
 *
 * <p>Ce n'est pas une décision clinique mais une décision d'organisation : les heures où quelqu'un
 * peut répondre. Elle appartient donc à l’établissement, et non au protocole.
 */
@Component({
  selector: 'ts-reglage-rappels',
  changeDetection: ChangeDetectionStrategy.OnPush,
  template: `
    <section class="entete">
      <div>
        <h1>{{ t('ecran.reglage-rappels.horaire-des-rappels') }}</h1>
        <p class="sous-titre">
          {{ t('ecran.reglage-rappels.quand-un-rappel-peut-etre-presente-a-l-usager') }}
        </p>
      </div>
    </section>

    @if (service.reglage(); as reglage) {
      @if (reglage.parDefaut) {
        <p class="ts-avis ts-avis--information" role="status">
          {{ t('ecran.reglage-rappels.aucun-horaire-n-a-encore-ete-fixe-pour-votre') }}
        </p>
      }

      <!--
        L'événement natif, et non ngSubmit : celui-ci n'existe que si FormsModule est importé, et
        sans lui le gabarit compile sans erreur pendant que le formulaire recharge silencieusement
        la page — le geste paraît sans effet, et rien ne dit pourquoi.
      -->
      <form class="ts-carte formulaire" (submit)="enregistrer($event)">
        <h2 id="titre-horaire">{{ t('ecran.reglage-rappels.heures-ou-l-on-peut-deranger') }}</h2>
        <p class="explication">
          {{ t('ecran.reglage-rappels.hors-de-cette-plage-aucun-rappel') }}
        </p>

        <div class="formulaire__champs" role="group" aria-labelledby="titre-horaire">
          <div class="ts-champ">
            <label class="ts-champ__intitule" for="debut">{{ t('ecran.reglage-rappels.debut-de-la-journee') }}</label>
            <input id="debut" type="time" class="ts-champ__controle" [value]="debut()"
                   (change)="debut.set(valeurDe($event))" required />
          </div>

          <div class="ts-champ">
            <label class="ts-champ__intitule" for="fin">{{ t('ecran.reglage-rappels.fin-de-la-journee') }}</label>
            <input id="fin" type="time" class="ts-champ__controle" [value]="fin()"
                   (change)="fin.set(valeurDe($event))" required />
          </div>

          <div class="ts-champ">
            <label class="ts-champ__intitule" for="fuseau">{{ t('ecran.reglage-rappels.fuseau') }}</label>
            <select id="fuseau" class="ts-champ__controle" [value]="fuseau()"
                    (change)="fuseau.set(valeurDe($event))">
              @for (choix of fuseaux(); track choix.code) {
                <option [value]="choix.code" [selected]="choix.code === fuseau()">
                  {{ choix.libelle }}
                </option>
              }
            </select>
          </div>
        </div>

        <h2 id="titre-delais">{{ t('ecran.reglage-rappels.avance-et-delai-de-grace') }}</h2>
        <p class="explication">
          {{ t('ecran.reglage-rappels.trop-tot-le-rappel-est-oublie-avant-l-echeance') }}
        </p>

        <div class="formulaire__champs" role="group" aria-labelledby="titre-delais">
          <div class="ts-champ">
            <label class="ts-champ__intitule" for="avance">{{ t('ecran.reglage-rappels.avance-minutes') }}</label>
            <input id="avance" type="number" class="ts-champ__controle" min="1" max="1440"
                   [value]="avance()" (change)="avance.set(nombreDe($event))" required />
          </div>

          <div class="ts-champ">
            <label class="ts-champ__intitule" for="grace">{{ t('ecran.reglage-rappels.delai-de-grace-minutes') }}</label>
            <input id="grace" type="number" class="ts-champ__controle" min="1" max="1440"
                   [value]="grace()" (change)="grace.set(nombreDe($event))" required />
          </div>
        </div>

        <div class="formulaire__actions">
          <button type="submit" class="ts-bouton ts-bouton--principal"
                  [disabled]="service.enEnregistrement()">
            {{ t(service.enEnregistrement() ? 'ecran.reglage-rappels.enregistrement' : 'ecran.reglage-rappels.enregistrer-l-horaire') }}
          </button>
        </div>
      </form>
    } @else {
      <p class="ts-avis" role="status">{{ t('ecran.reglage-rappels.chargement-de-l-horaire') }}</p>
    }
  `,
  styles: `
    .entete {
      margin-bottom: var(--ts-espace-5);
    }

    .sous-titre {
      margin: var(--ts-espace-2) 0 0;
      color: var(--ts-texte-attenue);
      max-width: 60ch;
    }

    .formulaire {
      display: flex;
      flex-direction: column;
      gap: var(--ts-espace-3);
      /*
       * La marge intérieure est portée ici parce que ce formulaire est une carte d'un seul tenant.
       *
       * « .ts-carte » n'est qu'une coquille — fond, cadre, ombre — et la marge vit normalement dans
       * « .ts-carte__corps ». Cet écran n'ayant ni en-tête ni corps distincts, il n'héritait
       * d'aucune marge : le titre et les champs étaient plaqués contre le trait de la carte, ce qui
       * se lit comme deux boîtes qui se croisent. Même valeur que « __corps », pour que la carte
       * ressemble aux autres.
       */
      padding: var(--ts-espace-5);
    }

    .explication {
      margin: 0;
      color: var(--ts-texte-attenue);
      max-width: 66ch;
    }

    .formulaire__champs {
      display: grid;
      grid-template-columns: repeat(auto-fit, minmax(min(16rem, 100%), 1fr));
      gap: var(--ts-espace-3);
    }

    .formulaire__actions {
      display: flex;
      justify-content: flex-end;
      padding-top: var(--ts-espace-2);
    }
  `,
})
export class ReglageRappels implements OnInit {
  protected readonly t = libellesDeLEcran(LIBELLES_REGLAGE_RAPPELS);
  protected readonly service = inject(ServiceReglageRappels);
  /**
   * Les fuseaux offerts, plus celui que l'établissement aurait imposé hors de cette liste : sans
   * lui, la liste afficherait un autre choix, et enregistrer l'horaire retirerait en silence un
   * fuseau que personne n'a voulu changer.
   */
  protected readonly fuseaux = computed(() => {
    const reglage = this.service.reglage();
    const impose = reglage?.fuseauImpose ? reglage.fuseau : '';
    return FUSEAUX(this.t).some((choix) => choix.code === impose)
      ? FUSEAUX(this.t)
      : [...FUSEAUX(this.t), { code: impose, libelle: impose }];
  });

  protected readonly debut = signal('08:00');
  protected readonly fin = signal('20:00');
  protected readonly avance = signal(240);
  protected readonly grace = signal(360);
  protected readonly fuseau = signal('');

  async ngOnInit(): Promise<void> {
    await this.service.charger();
    const reglage = this.service.reglage();
    if (reglage) {
      this.debut.set(reglage.debutDeLaJournee);
      this.fin.set(reglage.finDeLaJournee);
      this.avance.set(reglage.avanceEnMinutes);
      this.grace.set(reglage.graceEnMinutes);
      this.fuseau.set(reglage.fuseauImpose ? reglage.fuseau : '');
    }
  }

  protected valeurDe(evenement: Event): string {
    return (evenement.target as HTMLInputElement | HTMLSelectElement).value;
  }

  protected nombreDe(evenement: Event): number {
    return Number((evenement.target as HTMLInputElement).value);
  }

  protected async enregistrer(evenement: Event): Promise<void> {
    evenement.preventDefault();
    await this.service.enregistrer({
      debutDeLaJournee: this.debut(),
      finDeLaJournee: this.fin(),
      avanceEnMinutes: this.avance(),
      graceEnMinutes: this.grace(),
      fuseau: this.fuseau(),
    });
  }
}
