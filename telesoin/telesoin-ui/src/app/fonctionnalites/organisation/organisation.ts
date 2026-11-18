import { ChangeDetectionStrategy, Component, computed, inject, signal } from '@angular/core';
import { FormsModule } from '@angular/forms';

import { ContexteUtilisateur } from '../../noyau/contexte-utilisateur';
import { Notifications } from '../../noyau/notifications';
import { Equipe, ServiceOrganisation } from './service-organisation';

/**
 * Organisation du réseau : territoires, points de service et équipes.
 *
 * <p>Cet écran manquait, et son absence se voyait ailleurs : une équipe responsable ne pouvait être
 * constituée que par une insertion en base. Faute d'équipe, les tâches d'un épisode retombent sur
 * la personne qui a inscrit l'usager — ce qui tient un mois, puis devient une file qu'une seule
 * personne porte pour tout un service.
 *
 * <p>Une équipe se <strong>désactive</strong>, elle ne se supprime pas : les épisodes qu'elle a
 * suivis la référencent, et l'effacer rendrait illisible l'historique de leur prise en charge.
 */
@Component({
  selector: 'ts-organisation',
  changeDetection: ChangeDetectionStrategy.OnPush,
  imports: [FormsModule],
  styles: `
    .grille {
      display: grid;
      grid-template-columns: repeat(auto-fit, minmax(min(22rem, 100%), 1fr));
      gap: var(--ts-espace-5);
      align-items: start;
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

    .ligne__meta {
      margin: 0;
      color: var(--ts-texte-attenue);
      font-size: var(--ts-taille-s);
      overflow-wrap: anywhere;
    }

    .membres {
      display: flex;
      flex-wrap: wrap;
      gap: var(--ts-espace-1);
      margin: var(--ts-espace-1) 0 0;
      padding: 0;
      list-style: none;
    }

    .membre {
      display: inline-flex;
      align-items: center;
      gap: var(--ts-espace-1);
      min-height: 44px;
      padding: 0 var(--ts-espace-2);
      border: 1px solid var(--ts-bordure-forte);
      border-radius: var(--ts-rayon-rond);
      font-size: var(--ts-taille-s);
    }

    .formulaire {
      display: grid;
      gap: var(--ts-espace-2);
      padding: var(--ts-espace-4);
      border: 1px dashed var(--ts-bordure-forte);
      border-radius: var(--ts-rayon-m);
      background: var(--ts-surface-attenuee);
      margin-bottom: var(--ts-espace-4);
    }

    .champ {
      display: flex;
      flex-direction: column;
      gap: var(--ts-espace-1);
      min-width: 0;
    }

    .champ > label {
      font-size: var(--ts-taille-s);
      font-weight: var(--ts-graisse-moyenne);
    }

    .aide {
      color: var(--ts-texte-discret);
      font-size: var(--ts-taille-xs);
    }

    .vide {
      margin: 0;
      color: var(--ts-texte-attenue);
    }
  `,
  template: `
    <section class="entete" style="margin-bottom: var(--ts-espace-5)">
      <div>
        <h1>Organisation du réseau</h1>
        <p class="vide">
          Territoires, points de service et équipes. C'est l'équipe responsable d'un épisode qui
          reçoit ses tâches&nbsp;; sans elle, elles retombent sur la personne qui a inscrit l'usager.
        </p>
      </div>
    </section>

    <p class="ts-lecteur-ecran" role="status">{{ annonce() }}</p>

    @if (service.enChargement()) {
      <div class="ts-squelette" style="height: 16rem"></div>
    } @else {
      <section class="ts-carte" style="margin-bottom: var(--ts-espace-5)" aria-labelledby="titre-mes-equipes">
        <div class="ts-carte__entete">
          <h2 id="titre-mes-equipes">Mes équipes</h2>
        </div>
        <div class="ts-carte__corps">
          @if (service.mesEquipes().length === 0) {
            <p class="vide">Vous n'appartenez à aucune équipe.</p>
          } @else {
            <ul class="liste">
              @for (equipe of service.mesEquipes(); track equipe.identifiant) {
                <li class="ligne">
                  <div class="ligne__principal">
                    <p class="ligne__titre">{{ equipe.libelle }}</p>
                    <p class="ligne__meta">
                      Point de service {{ equipe.codePointDeService }} ·
                      {{ equipe.membres.length }} membre(s)
                    </p>
                  </div>
                </li>
              }
            </ul>
          }
        </div>
      </section>

      <div class="grille">
        <section class="ts-carte">
          <div class="ts-carte__entete">
            <h2>Territoires</h2>
            @if (peutAdministrer()) {
              <button type="button" class="ts-bouton ts-bouton--compact" (click)="basculer('territoire')">
                {{ formulaireOuvert() === 'territoire' ? 'Annuler' : 'Ajouter' }}
              </button>
            }
          </div>

          <div class="ts-carte__corps">
            @if (formulaireOuvert() === 'territoire') {
              <form class="formulaire" (ngSubmit)="creerUnTerritoire()">
                <div class="champ">
                  <label for="territoire-code">Code</label>
                  <input
                    id="territoire-code"
                    class="ts-champ__controle"
                    name="code"
                    [(ngModel)]="formTerritoire.code"
                    required
                    aria-describedby="territoire-code-aide"
                  />
                  <span class="aide" id="territoire-code-aide">
                    Court et stable&nbsp;: il figure dans les extractions.
                  </span>
                </div>
                <div class="champ">
                  <label for="territoire-libelle">Nom</label>
                  <input
                    id="territoire-libelle"
                    class="ts-champ__controle"
                    name="libelle"
                    [(ngModel)]="formTerritoire.libelle"
                    required
                  />
                </div>
                <button type="submit" class="ts-bouton">Créer le territoire</button>
              </form>
            }

            @if (service.territoires().length === 0) {
              <p class="vide">Aucun territoire déclaré.</p>
            } @else {
              <ul class="liste">
                @for (territoire of service.territoires(); track territoire.code) {
                  <li class="ligne">
                    <div class="ligne__principal">
                      <p class="ligne__titre">{{ territoire.libelle }}</p>
                      <p class="ligne__meta">
                        {{ territoire.code }} · {{ territoire.pointsDeService }} point(s) de service
                      </p>
                    </div>
                  </li>
                }
              </ul>
            }
          </div>
        </section>

        <section class="ts-carte">
          <div class="ts-carte__entete">
            <h2>Points de service</h2>
            @if (peutAdministrer()) {
              <button type="button" class="ts-bouton ts-bouton--compact" (click)="basculer('point')">
                {{ formulaireOuvert() === 'point' ? 'Annuler' : 'Ajouter' }}
              </button>
            }
          </div>

          <div class="ts-carte__corps">
            @if (formulaireOuvert() === 'point') {
              <form class="formulaire" (ngSubmit)="creerUnPointDeService()">
                <div class="champ">
                  <label for="point-code">Code</label>
                  <input id="point-code" class="ts-champ__controle" name="code" [(ngModel)]="formPoint.code" required />
                </div>
                <div class="champ">
                  <label for="point-territoire">Territoire</label>
                  <select
                    id="point-territoire"
                    class="ts-champ__controle"
                    name="codeTerritoire"
                    [(ngModel)]="formPoint.codeTerritoire"
                    required
                  >
                    <option value="">—</option>
                    @for (territoire of service.territoires(); track territoire.code) {
                      <option [value]="territoire.code">{{ territoire.libelle }}</option>
                    }
                  </select>
                </div>
                <div class="champ">
                  <label for="point-libelle">Nom</label>
                  <input id="point-libelle" class="ts-champ__controle" name="libelle" [(ngModel)]="formPoint.libelle" required />
                </div>
                <div class="champ">
                  <label for="point-adresse">Adresse (facultatif)</label>
                  <input id="point-adresse" class="ts-champ__controle" name="adresse" [(ngModel)]="formPoint.adresse" />
                </div>
                <button type="submit" class="ts-bouton">Créer le point de service</button>
              </form>
            }

            @if (service.pointsDeService().length === 0) {
              <p class="vide">Aucun point de service déclaré.</p>
            } @else {
              <ul class="liste">
                @for (point of service.pointsDeService(); track point.code) {
                  <li class="ligne">
                    <div class="ligne__principal">
                      <p class="ligne__titre">{{ point.libelle }}</p>
                      <p class="ligne__meta">
                        {{ point.code }} · territoire {{ point.codeTerritoire }} ·
                        {{ point.equipes }} équipe(s)
                        @if (point.adresse) {
                          · {{ point.adresse }}
                        }
                      </p>
                    </div>
                  </li>
                }
              </ul>
            }
          </div>
        </section>
      </div>

      <section class="ts-carte" style="margin-top: var(--ts-espace-5)" aria-labelledby="titre-equipes">
        <div class="ts-carte__entete">
          <h2 id="titre-equipes">Équipes</h2>
          @if (peutAdministrer()) {
            <button type="button" class="ts-bouton ts-bouton--compact" (click)="basculer('equipe')">
              {{ formulaireOuvert() === 'equipe' ? 'Annuler' : 'Constituer une équipe' }}
            </button>
          }
        </div>

        <div class="ts-carte__corps">
          @if (formulaireOuvert() === 'equipe') {
            <form class="formulaire" (ngSubmit)="constituerUneEquipe()">
              <div class="champ">
                <label for="equipe-point">Point de service</label>
                <select
                  id="equipe-point"
                  class="ts-champ__controle"
                  name="codePointDeService"
                  [(ngModel)]="formEquipe.codePointDeService"
                  required
                >
                  <option value="">—</option>
                  @for (point of service.pointsDeService(); track point.code) {
                    <option [value]="point.code">{{ point.libelle }}</option>
                  }
                </select>
              </div>
              <div class="champ">
                <label for="equipe-libelle">Nom de l'équipe</label>
                <input id="equipe-libelle" class="ts-champ__controle" name="libelle" [(ngModel)]="formEquipe.libelle" required />
              </div>
              <div class="champ">
                <label for="equipe-membres">Membres</label>
                <input
                  id="equipe-membres"
                  class="ts-champ__controle"
                  name="membres"
                  [(ngModel)]="formEquipe.membres"
                  required
                  aria-describedby="equipe-membres-aide"
                />
                <span class="aide" id="equipe-membres-aide">
                  Identifiants de connexion, séparés par des virgules. Une équipe sans membre ne
                  reçoit rien.
                </span>
              </div>
              <button type="submit" class="ts-bouton">Constituer l'équipe</button>
            </form>
          }

          @if (service.equipes().length === 0) {
            <p class="vide">Aucune équipe constituée.</p>
          } @else {
            <ul class="liste">
              @for (equipe of service.equipes(); track equipe.identifiant) {
                <li class="ligne" [class.ligne--inactive]="!equipe.active">
                  <div class="ligne__principal">
                    <p class="ligne__titre">
                      {{ equipe.libelle }}
                      @if (!equipe.active) {
                        <span class="ts-etiquette">Désactivée</span>
                      }
                    </p>
                    <p class="ligne__meta">Point de service {{ equipe.codePointDeService }}</p>
                    <ul class="membres">
                      @for (membre of equipe.membres; track membre) {
                        <li class="membre">
                          {{ membre }}
                          @if (peutAdministrer() && equipe.active) {
                            <button
                              type="button"
                              class="ts-bouton ts-bouton--discret ts-bouton--compact"
                              [attr.aria-label]="'Retirer ' + membre + ' de ' + equipe.libelle"
                              (click)="retirer(equipe, membre)"
                            >
                              Retirer
                            </button>
                          }
                        </li>
                      }
                    </ul>
                  </div>

                  @if (peutAdministrer() && equipe.active) {
                    <div style="display: flex; flex-wrap: wrap; gap: var(--ts-espace-1)">
                      <button type="button" class="ts-bouton ts-bouton--compact" (click)="ajouter(equipe)">
                        Ajouter un membre
                      </button>
                      <button
                        type="button"
                        class="ts-bouton ts-bouton--discret ts-bouton--compact"
                        (click)="desactiver(equipe)"
                      >
                        Désactiver
                      </button>
                    </div>
                  }
                </li>
              }
            </ul>
          }
        </div>
      </section>
    }
  `,
})
export class Organisation {
  protected readonly service = inject(ServiceOrganisation);
  private readonly contexte = inject(ContexteUtilisateur);
  private readonly notifications = inject(Notifications);

  protected readonly formulaireOuvert = signal<string | null>(null);
  protected readonly annonce = signal('');

  /**
   * Régler l'organisation se décide par la permission que le serveur exige (DYN-09) : le pilotage
   * clinique la porte au départ, un rôle personnalisé peut la recevoir; les autres consultent.
   */
  protected readonly peutAdministrer = computed(() =>
    this.contexte.possedeLaPermission('organisation.organisation.gerer', 'ROLE_TS_PILOTAGE'),
  );

  protected formTerritoire = { code: '', libelle: '' };
  protected formPoint = { code: '', codeTerritoire: '', libelle: '', adresse: '' };
  protected formEquipe = { codePointDeService: '', libelle: '', membres: '' };

  constructor() {
    void this.service.charger();
  }

  protected basculer(formulaire: string): void {
    this.formulaireOuvert.set(this.formulaireOuvert() === formulaire ? null : formulaire);
  }

  protected async creerUnTerritoire(): Promise<void> {
    await this.agir(async () => {
      await this.service.creerUnTerritoire(this.formTerritoire.code, this.formTerritoire.libelle);
      this.formTerritoire = { code: '', libelle: '' };
      this.formulaireOuvert.set(null);
    }, 'Territoire créé.');
  }

  protected async creerUnPointDeService(): Promise<void> {
    await this.agir(async () => {
      await this.service.creerUnPointDeService({
        code: this.formPoint.code,
        codeTerritoire: this.formPoint.codeTerritoire,
        libelle: this.formPoint.libelle,
        adresse: this.formPoint.adresse || null,
      });
      this.formPoint = { code: '', codeTerritoire: '', libelle: '', adresse: '' };
      this.formulaireOuvert.set(null);
    }, 'Point de service créé.');
  }

  protected async constituerUneEquipe(): Promise<void> {
    const membres = this.formEquipe.membres
      .split(',')
      .map((membre) => membre.trim())
      .filter((membre) => membre.length > 0);
    await this.agir(async () => {
      await this.service.constituerUneEquipe({
        codePointDeService: this.formEquipe.codePointDeService,
        libelle: this.formEquipe.libelle,
        membres,
      });
      this.formEquipe = { codePointDeService: '', libelle: '', membres: '' };
      this.formulaireOuvert.set(null);
    }, 'Équipe constituée.');
  }

  protected async ajouter(equipe: Equipe): Promise<void> {
    const membre = window.prompt(`Identifiant à ajouter à « ${equipe.libelle} »`);
    if (membre) {
      await this.agir(
        () => this.service.ajouterUnMembre(equipe.identifiant, membre),
        'Membre ajouté.',
      );
    }
  }

  protected async retirer(equipe: Equipe, membre: string): Promise<void> {
    if (window.confirm(`Retirer ${membre} de « ${equipe.libelle} » ?`)) {
      await this.agir(
        () => this.service.retirerUnMembre(equipe.identifiant, membre),
        'Membre retiré.',
      );
    }
  }

  protected async desactiver(equipe: Equipe): Promise<void> {
    if (
      window.confirm(
        `Désactiver « ${equipe.libelle} » ? Elle cessera de recevoir des tâches ; les épisodes ` +
          `qu'elle a suivis la mentionnent toujours.`,
      )
    ) {
      await this.agir(() => this.service.desactiver(equipe.identifiant), 'Équipe désactivée.');
    }
  }

  private async agir(action: () => Promise<void>, message: string): Promise<void> {
    try {
      await action();
      this.notifications.succes(message);
      this.annonce.set(message);
    } catch {
      // Le refus du serveur a déjà été présenté par l'intercepteur.
    }
  }
}
