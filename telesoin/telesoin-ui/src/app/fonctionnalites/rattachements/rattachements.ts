import { DateRegionale } from '../../noyau/formats-regionaux';
import { ChangeDetectionStrategy, Component, computed, inject, signal } from '@angular/core';
import { FormsModule } from '@angular/forms';
import { RouterLink } from '@angular/router';

import { Notifications } from '../../noyau/notifications';
import { ChampAutocompletion } from '../../partage/champ-autocompletion';
import { IntervenantsConnus } from '../../partage/intervenants-connus';
import { Page, pageVide } from '../../partage/modeles-pagination';
import { Pagination } from '../../partage/pagination';
import { PaginationServeur } from '../../partage/pagination-serveur';
import { Choix, choixProposes } from '../organisation/service-organisation';
import {
  ChargeDesTerritoires,
  RattachementIntervenant,
  RattachementUsager,
  ServiceRattachements,
  UniteDeCharge,
  cibleEnClair,
} from './service-rattachements';
import { libellesDeLEcran } from '../../noyau/libelles';
import { LIBELLES_RATTACHEMENTS } from './libelles-rattachements';
import { LIBELLES_SERVICE_RATTACHEMENTS } from './libelles-service-rattachements';

/**
 * Rattachements (critères 1.3, 5.10 et 12.1 du Devis) : le territoire de résidence et les
 * programmes de chaque usager, le port d'attache de chaque intervenant, et la charge de cas des
 * territoires qui en découle.
 *
 * <p>Rien n'est inventé : un usager ou un intervenant non rattaché le reste, et il est compté à part.
 * Un territoire, une unité ou un programme désactivé ne se choisit plus; ce qui le porte déjà le
 * garde, et l'écran le montre. Le rattachement n'ouvre ni ne ferme l'accès au dossier (QR-06).
 *
 * <p>Les formulaires s'ouvrent sous leur ligne, dans le flux de la page : aucun panneau ne recouvre
 * la liste.
 */
@Component({
  selector: 'ts-rattachements',
  changeDetection: ChangeDetectionStrategy.OnPush,
  imports: [ChampAutocompletion, DateRegionale, FormsModule, Pagination, RouterLink],
  styles: `
    .ts-carte + .ts-carte {
      margin-top: var(--ts-espace-5);
    }

    .liste {
      list-style: none;
      margin: 0;
      padding: 0;
      display: flex;
      flex-direction: column;
      gap: var(--ts-espace-2);
    }

    .ligne {
      display: flex;
      flex-wrap: wrap;
      gap: var(--ts-espace-2) var(--ts-espace-4);
      align-items: flex-start;
      justify-content: space-between;
      padding: var(--ts-espace-4);
      border: 1px solid var(--ts-bordure);
      border-radius: var(--ts-rayon-m);
      background: var(--ts-surface);
      min-width: 0;
    }

    .ligne--inactive {
      background: var(--ts-surface-attenuee);
    }

    .ligne__principal {
      flex: 1 1 16rem;
      min-width: 0;
    }

    .ligne__titre {
      margin: 0 0 var(--ts-espace-1);
      font-weight: var(--ts-graisse-forte);
      overflow-wrap: anywhere;
    }

    .ligne__meta,
    .vide,
    .aide {
      margin: 0;
      color: var(--ts-texte-attenue);
      font-size: var(--ts-taille-s);
      overflow-wrap: anywhere;
    }

    .unites {
      margin: var(--ts-espace-2) 0 0;
      padding-left: var(--ts-espace-4);
      font-size: var(--ts-taille-s);
    }

    .formulaire {
      display: grid;
      gap: var(--ts-espace-2);
      flex: 1 1 100%;
      padding: var(--ts-espace-4);
      border: 1px dashed var(--ts-bordure-forte);
      border-radius: var(--ts-rayon-m);
      background: var(--ts-surface-attenuee);
      min-width: 0;
    }

    .recherche {
      display: flex;
      flex-wrap: wrap;
      gap: var(--ts-espace-2);
      align-items: flex-end;
      margin-bottom: var(--ts-espace-4);
    }

    .formulaire-de-rattachement {
      margin-bottom: var(--ts-espace-4);
    }

    .champ {
      display: flex;
      flex-direction: column;
      gap: var(--ts-espace-1);
      flex: 1 1 14rem;
      min-width: 0;
    }

    .champ > label {
      font-size: var(--ts-taille-s);
      font-weight: var(--ts-graisse-moyenne);
    }

    .cases {
      display: flex;
      flex-wrap: wrap;
      gap: var(--ts-espace-1) var(--ts-espace-3);
      margin: 0;
      padding: 0;
      border: 0;
      min-width: 0;
    }

    .cases legend {
      padding: 0;
      margin-bottom: var(--ts-espace-1);
      font-size: var(--ts-taille-s);
      font-weight: var(--ts-graisse-moyenne);
    }

    .case {
      display: inline-flex;
      align-items: center;
      gap: var(--ts-espace-1);
      min-height: 44px;
      font-size: var(--ts-taille-s);
    }

    .case input {
      width: 24px;
      height: 24px;
      margin: 0;
    }

    .actions {
      display: flex;
      flex-wrap: wrap;
      gap: var(--ts-espace-1);
    }

    .alerte {
      color: var(--ts-critique);
      font-weight: var(--ts-graisse-moyenne);
    }
  `,
  template: `
    <header class="ts-entete-page">
      <div class="ts-entete-page__titre">
        <h1>{{ t('ecran.rattachements.rattachements') }}</h1>
        <p class="ts-entete-page__precision">
          {{ t('ecran.rattachements.le-territoire-et-les-programmes-de-chaque') }}
        </p>
      </div>
    </header>

    <p class="ts-lecteur-ecran" role="status">{{ annonce() }}</p>

    <section class="ts-carte" aria-labelledby="titre-charge">
      <div class="ts-carte__entete">
        <h2 id="titre-charge">{{ t('ecran.rattachements.charge-des-territoires') }}</h2>
      </div>
      <div class="ts-carte__corps">
        @if (charge(); as vue) {
          <p class="aide">{{ t('ecran.rattachements.au', { le: (vue.le | date: 'longDate') }) }}</p>
          <ul class="liste">
            @for (territoire of vue.territoires; track territoire.code) {
              <li class="ligne" [class.ligne--inactive]="!territoire.actif">
                <div class="ligne__principal">
                  <p class="ligne__titre">
                    {{ territoire.libelle }}
                    @if (!territoire.actif) {
                      <span class="ts-etiquette">{{ t('ecran.rattachements.desactive') }}</span>
                    }
                  </p>
                  <p class="ligne__meta">
                    {{ t(territoire.capacitePartielle ? 'ecran.rattachements.usager-s-intervenant-s-attache-s-capacite' : 'ecran.rattachements.usager-s-intervenant-s-attache-s-capacite-2', { usagers: territoire.usagers, intervenants: territoire.intervenants, capacite: territoire.capacite }) }}
                  </p>
                  @if (territoire.depassement > 0) {
                    <p class="ligne__meta alerte">{{ t('ecran.rattachements.usager-s-au-dela-de-la-capacite', { depassement: territoire.depassement }) }}</p>
                  }
                  @if (territoire.programmes.length > 0) {
                    <p class="ligne__meta">
                      @for (programme of territoire.programmes; track programme.programme.id; let dernier = $last) {
                        {{ programme.programme.libelle }} : {{ programme.usagers }}{{ dernier ? '' : ' · ' }}
                      }
                    </p>
                  }
                  @if (territoire.unites.length > 0) {
                    <ul class="unites">
                      @for (unite of territoire.unites; track unite.code) {
                        <li>{{ t('ecran.rattachements.intervenant', { unite: unite.libelle, intervenants: unite.intervenants, cible: cible(unite) }) }}</li>
                      }
                    </ul>
                  }
                </div>
              </li>
            } @empty {
              <li class="vide">
                {{ t('ecran.rattachements.aucun-territoire-declarez-les-a-l-ecran') }} <a routerLink="/organisation">{{ t('ecran.rattachements.organisation') }}</a>.
              </li>
            }
          </ul>
        } @else {
          <p class="vide">{{ t('ecran.rattachements.chargement') }}</p>
        }
      </div>
    </section>

    <section class="ts-carte" aria-labelledby="titre-usagers">
      <div class="ts-carte__entete">
        <h2 id="titre-usagers">{{ t('ecran.rattachements.usagers') }}</h2>
      </div>
      <div class="ts-carte__corps">
        <form class="recherche" role="search" (ngSubmit)="rechercher()">
          <div class="champ">
            <label for="rattachements-terme">{{ t('ecran.rattachements.nom-prenom-ou-numero-d-assurance-maladie') }}</label>
            <input id="rattachements-terme" class="ts-champ__controle" name="terme" [(ngModel)]="terme" />
          </div>
          <button type="submit" class="ts-bouton">{{ t('ecran.rattachements.rechercher') }}</button>
        </form>
        <ul class="liste">
          @for (usager of usagers(); track usager.usager) {
            <li class="ligne">
              <div class="ligne__principal">
                <p class="ligne__titre">{{ usager.nomAffichage }}</p>
                <p class="ligne__meta">
                  {{ usager.territoire ? usager.territoire.libelle : t('ecran.rattachements.aucun-territoire') }}{{ (usager.territoire && !usager.territoire.actif ? ' ' + t('ecran.rattachements.desactive-2') : '') }}
                  ·
                  @for (programme of usager.programmes; track programme.id; let dernier = $last) {
                    {{ programme.libelle }}{{ (programme.active ? '' : ' ' + t('ecran.rattachements.retire-de-la-liste')) }}{{ dernier ? '' : ', ' }}
                  } @empty {
                    {{ t('ecran.rattachements.aucun-programme') }}
                  }
                </p>
              </div>
              <button
                type="button"
                class="ts-bouton ts-bouton--compact"
                [attr.aria-expanded]="edition() === 'usager/' + usager.usager"
                [attr.aria-label]="t('ecran.rattachements.modifier-le-rattachement', { nomAffichage: usager.nomAffichage })"
                (click)="modifierLUsager(usager)"
              >
                {{ t('ecran.rattachements.modifier') }}
              </button>
              @if (edition() === 'usager/' + usager.usager) {
                <form class="formulaire" (ngSubmit)="enregistrerLUsager(usager)">
                  <div class="champ">
                    <label [for]="'usager-territoire-' + usager.usager">{{ t('ecran.rattachements.territoire-de-residence') }}</label>
                    <select
                      [id]="'usager-territoire-' + usager.usager"
                      class="ts-champ__controle"
                      name="territoire"
                      [(ngModel)]="formUsager.territoire"
                    >
                      <option value="">{{ t('ecran.rattachements.aucun-territoire') }}</option>
                      @for (territoire of territoiresProposes(usager); track territoire.code) {
                        <option [value]="territoire.code">{{ territoire.libelle }}</option>
                      }
                    </select>
                  </div>
                  <fieldset class="cases">
                    <legend>{{ t('ecran.rattachements.programmes') }}</legend>
                    @for (programme of programmesProposes(); track programme.id) {
                      <label class="case">
                        <input
                          type="checkbox"
                          [name]="'programme-' + programme.id"
                          [checked]="formUsager.programmes.has(programme.id)"
                          (change)="basculerLeProgramme(programme.id)"
                        />
                        {{ programme.libelle }}
                      </label>
                    } @empty {
                      <span class="aide">{{ t('ecran.rattachements.aucun-programme-a-la-liste-completez') }}</span>
                    }
                  </fieldset>
                  <div class="actions">
                    <button type="submit" class="ts-bouton">{{ t('ecran.rattachements.enregistrer-le-rattachement') }}</button>
                    <button type="button" class="ts-bouton ts-bouton--discret" (click)="edition.set(null)">{{ t('ecran.rattachements.annuler') }}</button>
                  </div>
                </form>
              }
            </li>
          } @empty {
            <li class="vide">{{ t('ecran.rattachements.aucun-usager-ne-correspond') }}</li>
          }
        </ul>
        <ts-pagination [pagination]="pages" [objet]="t('ecran.rattachements.usagers')" />
      </div>
    </section>

    <section class="ts-carte" aria-labelledby="titre-intervenants">
      <div class="ts-carte__entete">
        <h2 id="titre-intervenants">{{ t('ecran.rattachements.intervenants') }}</h2>
      </div>
      <div class="ts-carte__corps">
        <p class="aide">
          {{ t('ecran.rattachements.les-equipes-se-reglent-a-l-ecran') }} <a routerLink="/organisation">{{ t('ecran.rattachements.organisation') }}</a>{{ t('ecran.rattachements.le-port-d-attache-situe-l-intervenant') }}
        </p>
        <form class="ts-formulaire formulaire-de-rattachement" (ngSubmit)="attacherUnAutre()">
          <!-- US-635 : le compte se choisit dès trois caractères, plutôt que par son identifiant exact. -->
          <ts-champ-autocompletion
            class="ts-champ"
            identifiant="intervenant-identifiant"
            nom="identifiant"
            [intitule]="t('ecran.rattachements.identifiant-de-connexion')"
            [requis]="true"
            [rechercher]="intervenantsConnus.chercher"
            [(valeur)]="formAutre.identifiant"
          />
          <div class="ts-champ">
            <label class="ts-champ__intitule" for="intervenant-unite">{{ t('ecran.rattachements.port-d-attache') }}</label>
            <select id="intervenant-unite" class="ts-champ__controle" name="unite" [(ngModel)]="formAutre.unite" required>
              <option value="">—</option>
              @for (unite of unitesActives(); track unite.code) {
                <option [value]="unite.code">{{ unite.libelle }}</option>
              }
            </select>
          </div>
          <div class="ts-formulaire__actions">
            <button type="submit" class="ts-bouton">{{ t('ecran.rattachements.rattacher-l-intervenant') }}</button>
          </div>
        </form>
        <ul class="liste">
          @for (intervenant of intervenants(); track intervenant.identifiant) {
            <li class="ligne">
              <div class="ligne__principal">
                <p class="ligne__titre">{{ intervenant.identifiant }}</p>
                <p class="ligne__meta">
                  {{ t(intervenant.portDAttache && !intervenant.portDAttache.active ? 'ecran.rattachements.port-d-attache-desactivee-equipes' : 'ecran.rattachements.port-d-attache-equipes', { portDAttache: intervenant.portDAttache ? intervenant.portDAttache.libelle : t('ecran.rattachements.aucun'), equipes: intervenant.equipes.length > 0 ? intervenant.equipes.join(', ') : t('ecran.rattachements.aucune') }) }}
                </p>
              </div>
              <button
                type="button"
                class="ts-bouton ts-bouton--compact"
                [attr.aria-expanded]="edition() === 'intervenant/' + intervenant.identifiant"
                [attr.aria-label]="t('ecran.rattachements.modifier-le-port-d-attache', { identifiant: intervenant.identifiant })"
                (click)="modifierLIntervenant(intervenant)"
              >
                {{ t('ecran.rattachements.modifier') }}
              </button>
              @if (edition() === 'intervenant/' + intervenant.identifiant) {
                <form class="formulaire" (ngSubmit)="enregistrerLIntervenant(intervenant)">
                  <div class="champ">
                    <label [for]="'port-' + intervenant.identifiant">{{ t('ecran.rattachements.port-d-attache') }}</label>
                    <select
                      [id]="'port-' + intervenant.identifiant"
                      class="ts-champ__controle"
                      name="unite"
                      [(ngModel)]="formPort"
                    >
                      <option value="">{{ t('ecran.rattachements.aucun-2') }}</option>
                      @for (unite of unitesProposees(intervenant); track unite.code) {
                        <option [value]="unite.code">{{ unite.libelle }}</option>
                      }
                    </select>
                  </div>
                  <div class="actions">
                    <button type="submit" class="ts-bouton">{{ t('ecran.rattachements.enregistrer-le-port-d-attache') }}</button>
                    <button type="button" class="ts-bouton ts-bouton--discret" (click)="edition.set(null)">{{ t('ecran.rattachements.annuler') }}</button>
                  </div>
                </form>
              }
            </li>
          } @empty {
            <li class="vide">{{ t('ecran.rattachements.aucun-intervenant-n-appartient-a-une-equipe-ni') }}</li>
          }
        </ul>
      </div>
    </section>
  `,
})
export class Rattachements {
  protected readonly t = libellesDeLEcran({ ...LIBELLES_RATTACHEMENTS, ...LIBELLES_SERVICE_RATTACHEMENTS });
  private readonly service = inject(ServiceRattachements);
  private readonly notifications = inject(Notifications);

  protected readonly charge = signal<ChargeDesTerritoires | null>(null);
  protected readonly usagers = signal<readonly RattachementUsager[]>([]);
  protected readonly intervenants = signal<readonly RattachementIntervenant[]>([]);
  protected readonly programmesProposes = signal<readonly Choix[]>([]);
  protected readonly edition = signal<string | null>(null);
  protected readonly annonce = signal('');
  private readonly dernierePage = signal<Page<RattachementUsager>>(pageVide());
  /** Dix usagers par page, chacune demandée au serveur (ADR-0205). */
  protected readonly pages = new PaginationServeur(this.dernierePage.asReadonly(), (rang: number) => this.chargerLesUsagers(rang));

  protected terme = '';
  protected formUsager = { territoire: '', programmes: new Set<string>() };
  protected formPort = '';
  protected formAutre = { identifiant: '', unite: '' };
  protected readonly intervenantsConnus = inject(IntervenantsConnus);

  /** Les unités actives, tirées de la charge : elle porte toute la structure. */
  protected readonly unitesActives = computed(() =>
    (this.charge()?.territoires ?? []).flatMap((territoire) =>
      territoire.unites.filter((unite) => unite.active),
    ),
  );

  constructor() {
    void this.chargerTout();
  }

  protected cible(unite: UniteDeCharge): string {
    return cibleEnClair(unite, this.t);
  }

  /** Territoires actifs, plus celui de l'usager s'il a été désactivé depuis. */
  protected territoiresProposes(usager: RattachementUsager): { code: string; libelle: string }[] {
    const actifs = (this.charge()?.territoires ?? []).filter((territoire) => territoire.actif);
    const retenu = usager.territoire;
    return retenu && !actifs.some((territoire) => territoire.code === retenu.code)
      ? [...actifs, retenu]
      : actifs;
  }

  /** Unités actives, plus le port d'attache actuel s'il a été désactivé depuis. */
  protected unitesProposees(intervenant: RattachementIntervenant): { code: string; libelle: string }[] {
    const actives = this.unitesActives();
    const port = intervenant.portDAttache;
    return port && !actives.some((unite) => unite.code === port.code) ? [...actives, port] : actives;
  }

  protected async rechercher(): Promise<void> {
    await this.chargerLesUsagers(0);
  }


  protected async modifierLUsager(usager: RattachementUsager): Promise<void> {
    if (this.edition() === `usager/${usager.usager}`) {
      this.edition.set(null);
      return;
    }
    this.formUsager = {
      territoire: usager.territoire?.code ?? '',
      programmes: new Set(usager.programmes.map((programme) => programme.id)),
    };
    this.edition.set(`usager/${usager.usager}`);
    try {
      this.programmesProposes.set(choixProposes(await this.service.programmes(), usager.programmes));
    } catch {
      this.programmesProposes.set(usager.programmes);
    }
  }

  protected basculerLeProgramme(id: string): void {
    const programmes = this.formUsager.programmes;
    if (programmes.has(id)) {
      programmes.delete(id);
    } else {
      programmes.add(id);
    }
  }

  protected async enregistrerLUsager(usager: RattachementUsager): Promise<void> {
    await this.agir(async () => {
      await this.service.rattacherUnUsager(usager.usager, this.formUsager.territoire, [
        ...this.formUsager.programmes,
      ]);
      this.edition.set(null);
      await Promise.all([this.pages.relire(), this.chargerLaCharge()]);
    }, this.t('ecran.rattachements.rattachement-de-enregistre', { nomAffichage: usager.nomAffichage }));
  }

  protected modifierLIntervenant(intervenant: RattachementIntervenant): void {
    const cle = `intervenant/${intervenant.identifiant}`;
    this.formPort = intervenant.portDAttache?.code ?? '';
    this.edition.set(this.edition() === cle ? null : cle);
  }

  protected async enregistrerLIntervenant(intervenant: RattachementIntervenant): Promise<void> {
    await this.fixer(intervenant.identifiant, this.formPort);
  }

  protected async attacherUnAutre(): Promise<void> {
    await this.fixer(this.formAutre.identifiant.trim(), this.formAutre.unite);
    this.formAutre = { identifiant: '', unite: '' };
  }

  private async fixer(intervenant: string, unite: string): Promise<void> {
    await this.agir(async () => {
      await this.service.fixerLePortDAttache(intervenant, unite);
      this.edition.set(null);
      await Promise.all([this.chargerLesIntervenants(), this.chargerLaCharge()]);
    }, this.t('ecran.rattachements.port-d-attache-de-enregistre', { intervenant }));
  }

  private async chargerTout(): Promise<void> {
    await Promise.all([this.chargerLaCharge(), this.chargerLesUsagers(0), this.chargerLesIntervenants()]);
  }

  private async chargerLaCharge(): Promise<void> {
    try {
      this.charge.set(await this.service.charge());
    } catch {
      // L'intercepteur a présenté la panne; la section reste en attente plutôt que vide à tort.
    }
  }

  private async chargerLesUsagers(rang: number): Promise<void> {
    try {
      const page = await this.service.usagers(this.terme, rang);
      this.dernierePage.set(page);
      this.usagers.set(page.elements);
    } catch {
      // L'intercepteur a présenté la panne; la page montrée reste.
    }
  }

  private async chargerLesIntervenants(): Promise<void> {
    try {
      this.intervenants.set(await this.service.intervenants());
    } catch {
      this.intervenants.set([]);
    }
  }

  private async agir(action: () => Promise<void>, message: string): Promise<void> {
    try {
      await action();
      this.notifications.succes(message);
      this.annonce.set(message);
    } catch {
      // Le refus du serveur — territoire ou unité désactivés, programme retiré — est affiché par
      // l'intercepteur.
    }
  }
}
