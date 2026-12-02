import { NgTemplateOutlet } from '@angular/common';
import { ChangeDetectionStrategy, Component, inject, signal } from '@angular/core';
import { FormsModule } from '@angular/forms';
import { RouterLink } from '@angular/router';

import { libellesDeLEcran } from '../../noyau/libelles';
import { Notifications } from '../../noyau/notifications';
import { DisponibilitesDuPartenaire } from './disponibilites-du-partenaire';
import { PiecesDeposees } from './pieces-deposees';
import { PiecesPartagees } from './pieces-partagees';
import { PlansPartages } from './plans-partages';
import { ServicesDeclares } from './services-declares';
import { STYLES_DES_HORAIRES } from '../horaires/styles-horaires';
import { LIBELLES_REFUS_DE_PARTENAIRE } from './libelles-refus-de-partenaire';
import { refusDePartenaire } from './refus-de-partenaire';
import { LIBELLES_DU_PORTAIL_PARTENAIRE } from './libelles-du-portail-partenaire';
import { Mandat, OrientationRecue, Portail, ServicePartenaires, VisiteDuMandat, dateEnClair } from './service-partenaires';
import { AnnonceDuRefus } from '../../noyau/annonce-du-refus';

/** Le geste ouvert : refuser, commenter, écrire ou signaler. */
interface Geste {
  readonly nature: 'refus' | 'commentaire' | 'message' | 'signalement';
  readonly cle: string;
}

/**
 * Le portail du partenaire (critères 2.4, 8.2, 8.4, 8.5 et 8.6 du Devis, ADR-0047) : ses avis, les demandes qui
 * lui sont orientées, ses mandats et les visites à confirmer. Il ne voit que ce qui lui est confié; le dossier de
 * l'usager ne lui est pas ouvert.
 */
@Component({
  selector: 'ts-portail-partenaire',
  changeDetection: ChangeDetectionStrategy.OnPush,
  imports: [AnnonceDuRefus, DisponibilitesDuPartenaire, FormsModule, PiecesDeposees, PiecesPartagees, PlansPartages, ServicesDeclares, NgTemplateOutlet,
    RouterLink],
  styles: [
    STYLES_DES_HORAIRES,
    `
      .erreur {
        margin: 0;
        padding: var(--ts-espace-3);
        border: 1px solid var(--ts-critique);
        border-radius: var(--ts-rayon-m);
        overflow-wrap: anywhere;
      }

      .sous-liste {
        margin: var(--ts-espace-1) 0 0;
        padding-left: var(--ts-espace-4);
        overflow-wrap: anywhere;
      }

      .lien {
        display: inline-flex;
        align-items: center;
        min-height: 44px;
      }

      h3 {
        margin: var(--ts-espace-3) 0 var(--ts-espace-1);
        font-size: var(--ts-taille-m);
      }

      textarea.ts-champ__controle {
        min-height: 4rem;
      }
    `,
  ],
  template: `
    <header class="ts-entete-page">
      <div class="ts-entete-page__titre">
        <h1>
          {{
            portail()
              ? t('ecran.portail-partenaire.titre-du-partenaire', { partenaire: portail()!.partenaire.libelle })
              : t('ecran.portail-partenaire.titre')
          }}
        </h1>
        <p class="ts-entete-page__precision">{{ t('ecran.portail-partenaire.precision') }}</p>
        <!-- Addenda 1, Q35 (ADR-0182) : les groupes d'échanges où l'établissement l'invite, et ceux-là seulement. -->
        <p><a class="lien" routerLink="/echanges">{{ t('ecran.portail-partenaire.echanges-avec-l-etablissement') }}</a></p>
      </div>
    </header>

    <p class="ts-lecteur-ecran" role="status">{{ annonce() }}</p>

    @if (refus()) {
      <p class="erreur" role="alert" [tsRefusDuServeur]="refus()">{{ refus() }}</p>
    }

    @if (portail(); as p) {
      <!-- Panneaux encore rédigés en français : ils l'annoncent dans une page anglaise (WCAG 3.1.2, ADR-0108). -->
      @if (ouvre('DISPONIBILITES')) {
        <ts-disponibilites-du-partenaire mode="portail" />
      }
      @if (ouvre('PIECES_PARTAGEES')) {
        <ts-pieces-partagees mode="portail" />
      }
      @if (ouvre('PLANS_PARTAGES')) {
        <ts-plans-partages />
      }

      <section class="ts-carte" aria-labelledby="titre-avis">
        <div class="ts-carte__entete"><h2 id="titre-avis">{{ t('ecran.portail-partenaire.avis') }}</h2></div>
        <div class="ts-carte__corps">
          <ul class="liste" [attr.aria-label]="t('ecran.portail-partenaire.avis.liste')">
            @for (avis of p.avis; track $index) {
              <li class="ligne">
                <div class="ligne__principal">
                  <p class="ligne__titre">{{ avis.libelle }}</p>
                  <p class="ligne__meta">
                    {{ avis.actionRequise ? t('ecran.portail-partenaire.avis.action-requise', { le: date(avis.le) }) : date(avis.le) }}
                  </p>
                </div>
              </li>
            } @empty {
              <li class="vide">{{ t('ecran.portail-partenaire.avis.aucun') }}</li>
            }
          </ul>
        </div>
      </section>

      @if (ouvre('ORIENTATIONS')) {
      <section class="ts-carte" aria-labelledby="titre-orientations">
        <div class="ts-carte__entete">
          <h2 id="titre-orientations">{{ t('ecran.portail-partenaire.orientations') }}</h2>
        </div>
        <div class="ts-carte__corps">
          <ul class="liste" [attr.aria-label]="t('ecran.portail-partenaire.orientations.liste')">
            @for (orientation of p.orientations; track orientation.identifiant) {
              <li class="ligne">
                <div class="ligne__principal">
                  <p class="ligne__titre">
                    {{
                      t('ecran.portail-partenaire.orientation.titre', {
                        statut: orientation.libelleStatut,
                        usager: orientation.nomUsager,
                      })
                    }}
                  </p>
                  @if (orientation.partageAdmis) {
                    <p class="detail">
                      {{
                        t('ecran.portail-partenaire.orientation.objet', {
                          service: orientation.service?.libelle ?? '',
                          objet: orientation.objet ?? '',
                        })
                      }}
                    </p>
                    <p class="detail">{{ t('ecran.portail-partenaire.orientation.motif', { motif: orientation.motif ?? '' }) }}</p>
                  }
                  <p class="ligne__meta">
                    {{ t('ecran.portail-partenaire.orientation.orientee-le', { le: date(orientation.proposeeLe) }) }}
                    {{
                      orientation.echeance ? t('ecran.portail-partenaire.echeance', { le: date(orientation.echeance) }) : ''
                    }}
                    {{ orientation.motifDeReponse ? ' · ' + orientation.motifDeReponse : '' }}
                  </p>
                  @if (orientation.commentaires.length > 0) {
                    <ul class="sous-liste" [attr.aria-label]="t('ecran.portail-partenaire.orientation.commentaires')">
                      @for (commentaire of orientation.commentaires; track $index) {
                        <li>
                          {{
                            t('ecran.portail-partenaire.orientation.commentaire', {
                              auteur: commentaire.auteur,
                              le: date(commentaire.ecritLe),
                              texte: commentaire.texte,
                            })
                          }}
                        </li>
                      }
                    </ul>
                  }
                </div>
                <div class="actions">
                  @if (orientation.statut === 'PROPOSEE') {
                    <button type="button" class="ts-bouton ts-bouton--principal"
                            [attr.aria-label]="t('ecran.portail-partenaire.accepter.precis', { usager: orientation.nomUsager })"
                            (click)="accepter(orientation)">{{ t('ecran.portail-partenaire.accepter') }}</button>
                    <button type="button" class="ts-bouton" [attr.aria-expanded]="estOuvert('refus', orientation.identifiant)"
                            [attr.aria-label]="t('ecran.portail-partenaire.refuser.precis', { usager: orientation.nomUsager })"
                            (click)="ouvrir('refus', orientation.identifiant)">{{ t('ecran.portail-partenaire.refuser') }}</button>
                  }
                  @if (orientation.partageAdmis) {
                    <button type="button" class="ts-bouton" [attr.aria-expanded]="estOuvert('commentaire', orientation.identifiant)"
                            [attr.aria-label]="t('ecran.portail-partenaire.commenter.precis', { usager: orientation.nomUsager })"
                            (click)="ouvrir('commentaire', orientation.identifiant)">{{ t('ecran.portail-partenaire.commenter') }}</button>
                  }
                </div>
                @if (estOuvert('refus', orientation.identifiant)) {
                  <form class="formulaire" (ngSubmit)="refuser(orientation)"
                        [attr.aria-label]="t('ecran.portail-partenaire.refuser.formulaire')">
                    <div class="champ">
                      <label [for]="'refus-' + orientation.identifiant">{{ t('ecran.portail-partenaire.motif-du-refus') }}</label>
                      <input [id]="'refus-' + orientation.identifiant" class="ts-champ__controle" name="motif" maxlength="512"
                             [(ngModel)]="texte" required />
                    </div>
                    <ng-container *ngTemplateOutlet="erreurEtActions" />
                  </form>
                }
                @if (estOuvert('commentaire', orientation.identifiant)) {
                  <form class="formulaire" (ngSubmit)="commenter(orientation)"
                        [attr.aria-label]="t('ecran.portail-partenaire.commenter.formulaire')">
                    <div class="champ">
                      <label [for]="'commentaire-' + orientation.identifiant">{{ t('ecran.portail-partenaire.commentaire') }}</label>
                      <textarea [id]="'commentaire-' + orientation.identifiant" class="ts-champ__controle" name="commentaire"
                                maxlength="1000" [(ngModel)]="texte" required></textarea>
                    </div>
                    <ng-container *ngTemplateOutlet="erreurEtActions" />
                  </form>
                }
              </li>
            } @empty {
              <li class="vide">{{ t('ecran.portail-partenaire.aucune-orientation') }}</li>
            }
          </ul>
        </div>
      </section>
      }

      <section class="ts-carte" aria-labelledby="titre-mandats">
        <div class="ts-carte__entete"><h2 id="titre-mandats">{{ t('ecran.portail-partenaire.mandats') }}</h2></div>
        <div class="ts-carte__corps">
          <ul class="liste" [attr.aria-label]="t('ecran.portail-partenaire.mandats')">
            @for (mandat of p.mandats; track mandat.identifiant) {
              <li class="ligne">
                <div class="ligne__principal">
                  <p class="ligne__titre">{{ mandat.nomUsager }} · {{ mandat.service.libelle }}</p>
                  @if (mandat.objet) {
                    <p class="detail">{{ mandat.objet }}</p>
                  }
                  <p class="detail">
                    {{ t('ecran.portail-partenaire.mandat.suivi', { equipe: mandat.equipe.libelle, le: date(mandat.confieLe) }) }}
                    {{
                      mandat.echeance ? t('ecran.portail-partenaire.echeance', { le: date(mandat.echeance) }) : ''
                    }}
                  </p>
                  <p class="statut">
                    {{
                      mandat.enCours
                        ? t('ecran.portail-partenaire.mandat.en-cours')
                        : t('ecran.portail-partenaire.mandat.termine', { motif: mandat.motifDeFin ?? '' })
                    }}
                  </p>
                  <h3>{{ t('ecran.portail-partenaire.echanges') }}</h3>
                  <ul class="sous-liste" [attr.aria-label]="t('ecran.portail-partenaire.echanges.liste', { usager: mandat.nomUsager })">
                    @for (message of mandat.messages; track $index) {
                      <li>
                        {{
                          t('ecran.portail-partenaire.echange', {
                            cote:
                              message.cote === 'PARTENAIRE'
                                ? t('ecran.portail-partenaire.echange.vous')
                                : t('ecran.portail-partenaire.echange.etablissement'),
                            auteur: message.auteur,
                            le: date(message.ecritLe),
                            texte: message.texte,
                          })
                        }}
                      </li>
                    } @empty {
                      <li>{{ t('ecran.portail-partenaire.aucun-message') }}</li>
                    }
                    @for (signalement of mandat.signalements; track signalement.identifiant) {
                      <li>
                        {{
                          t('ecran.portail-partenaire.signalement', {
                            nature: signalement.nature.libelle,
                            description: signalement.description,
                            suite: signalement.suite
                              ? t('ecran.portail-partenaire.signalement.suite', { suite: signalement.suite })
                              : t('ecran.portail-partenaire.signalement.en-attente'),
                          })
                        }}
                      </li>
                    }
                  </ul>
                  @if (ouvre('SERVICES_DECLARES')) {
                    <ts-services-declares mode="portail" [mandat]="mandat.identifiant" [enCours]="mandat.enCours" />
                  }
                  @if (ouvre('DEPOT_DE_PIECES')) {
                    <ts-pieces-deposees mode="portail" [mandat]="mandat.identifiant"
                                        [enCours]="mandat.enCours && mandat.partageAdmis" />
                  }
                </div>
                @if (mandat.enCours && mandat.partageAdmis && (ouvre('MESSAGES') || ouvre('SIGNALEMENTS'))) {
                  <div class="actions">
                    @if (ouvre('MESSAGES')) {
                      <button type="button" class="ts-bouton" [attr.aria-expanded]="estOuvert('message', mandat.identifiant)"
                              [attr.aria-label]="t('ecran.portail-partenaire.ecrire.precis', { usager: mandat.nomUsager })"
                              (click)="ouvrir('message', mandat.identifiant)">{{ t('ecran.portail-partenaire.ecrire') }}</button>
                    }
                    @if (ouvre('SIGNALEMENTS')) {
                      <button type="button" class="ts-bouton" [attr.aria-expanded]="estOuvert('signalement', mandat.identifiant)"
                              [attr.aria-label]="t('ecran.portail-partenaire.signaler.precis', { usager: mandat.nomUsager })"
                              (click)="ouvrir('signalement', mandat.identifiant)">{{ t('ecran.portail-partenaire.signaler') }}</button>
                    }
                  </div>
                }
                @if (estOuvert('message', mandat.identifiant)) {
                  <form class="formulaire" (ngSubmit)="ecrire(mandat)" [attr.aria-label]="t('ecran.portail-partenaire.ecrire')">
                    <div class="champ">
                      <label [for]="'message-' + mandat.identifiant">{{ t('ecran.portail-partenaire.message') }}</label>
                      <textarea [id]="'message-' + mandat.identifiant" class="ts-champ__controle" name="message"
                                maxlength="2000" [(ngModel)]="texte" required></textarea>
                    </div>
                    <ng-container *ngTemplateOutlet="erreurEtActions" />
                  </form>
                }
                @if (estOuvert('signalement', mandat.identifiant)) {
                  <form class="formulaire" (ngSubmit)="signaler(mandat)"
                        [attr.aria-label]="t('ecran.portail-partenaire.signaler.formulaire')">
                    <div class="champ">
                      <label [for]="'nature-' + mandat.identifiant">{{ t('ecran.portail-partenaire.nature') }}</label>
                      <select [id]="'nature-' + mandat.identifiant" class="ts-champ__controle" name="nature" [(ngModel)]="nature" required>
                        <option value="">—</option>
                        @for (choix of p.naturesDeSignalement; track choix.identifiant) {
                          <option [value]="choix.identifiant">{{ choix.libelle }}</option>
                        }
                      </select>
                    </div>
                    <div class="champ">
                      <label [for]="'description-' + mandat.identifiant">{{ t('ecran.portail-partenaire.description') }}</label>
                      <textarea [id]="'description-' + mandat.identifiant" class="ts-champ__controle" name="description"
                                maxlength="2000" [(ngModel)]="texte" required></textarea>
                    </div>
                    <ng-container *ngTemplateOutlet="erreurEtActions" />
                  </form>
                }
              </li>
            } @empty {
              <li class="vide">{{ t('ecran.portail-partenaire.aucun-mandat') }}</li>
            }
          </ul>
        </div>
      </section>

      @if (ouvre('CONFIRMATION_DES_SERVICES')) {
        <section class="ts-carte" aria-labelledby="titre-visites">
          <div class="ts-carte__entete"><h2 id="titre-visites">{{ t('ecran.portail-partenaire.visites') }}</h2></div>
          <div class="ts-carte__corps">
            <ul class="liste" [attr.aria-label]="t('ecran.portail-partenaire.visites.liste')">
              @for (visite of visites(); track visite.occurrence) {
                <li class="ligne">
                  <div class="ligne__principal">
                    <p class="ligne__titre">{{ heure(visite.debut) }} · {{ visite.service.libelle }}</p>
                    <p class="detail">
                      {{ visite.usager ?? t('ecran.portail-partenaire.visite.sans-usager') }} ·
                      {{
                        visite.confirmee
                          ? t('ecran.portail-partenaire.visite.confirmee')
                          : t('ecran.portail-partenaire.visite.a-confirmer')
                      }}
                    </p>
                    <a class="lien" [routerLink]="['/agenda/occurrences', visite.occurrence, 'service-rendu']">
                      {{
                        t(visite.confirmee ? 'ecran.portail-partenaire.visite.voir' : 'ecran.portail-partenaire.visite.confirmer', {
                          heure: heure(visite.debut),
                        })
                      }}
                    </a>
                  </div>
                </li>
              } @empty {
                <li class="vide">{{ t('ecran.portail-partenaire.aucune-visite') }}</li>
              }
            </ul>
          </div>
        </section>
      }
    }

    <ng-template #erreurEtActions>
      @if (erreur()) {
        <p class="erreur" role="alert" [tsRefusDuServeur]="erreur()">{{ erreur() }}</p>
      }
      <div class="actions">
        <button type="submit" class="ts-bouton ts-bouton--principal">{{ t('ecran.portail-partenaire.envoyer') }}</button>
        <button type="button" class="ts-bouton ts-bouton--discret" (click)="geste.set(null)">
          {{ t('ecran.portail-partenaire.annuler') }}
        </button>
      </div>
    </ng-template>
  `,
})
export class PortailPartenaire {
  private readonly service = inject(ServicePartenaires);
  private readonly notifications = inject(Notifications);
  protected readonly t = libellesDeLEcran({ ...LIBELLES_DU_PORTAIL_PARTENAIRE, ...LIBELLES_REFUS_DE_PARTENAIRE });

  protected readonly portail = signal<Portail | null>(null);
  protected readonly visites = signal<readonly VisiteDuMandat[]>([]);
  protected readonly geste = signal<Geste | null>(null);
  protected readonly erreur = signal('');
  protected readonly refus = signal('');
  protected readonly annonce = signal('');
  protected readonly date = dateEnClair;
  protected texte = '';
  protected nature = '';

  constructor() {
    void this.charger();
  }

  protected heure(local: string): string {
    return local.slice(0, 16).replace('T', ' ');
  }

  protected estOuvert(nature: Geste['nature'], cle: string): boolean {
    const geste = this.geste();
    return geste?.nature === nature && geste.cle === cle;
  }

  protected ouvrir(nature: Geste['nature'], cle: string): void {
    this.texte = '';
    this.nature = '';
    this.erreur.set('');
    this.geste.set({ nature, cle });
  }

  protected async accepter(orientation: OrientationRecue): Promise<void> {
    await this.agir(() => this.service.repondre(orientation.identifiant, 'ACCEPTEE', null), this.t('ecran.portail-partenaire.acceptee'));
  }

  protected async refuser(orientation: OrientationRecue): Promise<void> {
    await this.agir(() => this.service.repondre(orientation.identifiant, 'REFUSEE', this.texte), this.t('ecran.portail-partenaire.refusee'));
  }

  protected async commenter(orientation: OrientationRecue): Promise<void> {
    await this.agir(() => this.service.commenter(orientation.identifiant, this.texte), this.t('ecran.portail-partenaire.commentaire-envoye'));
  }

  protected async ecrire(mandat: Mandat): Promise<void> {
    await this.agir(() => this.service.ecrireALEtablissement(mandat.identifiant, this.texte), this.t('ecran.portail-partenaire.message-envoye'));
  }

  protected async signaler(mandat: Mandat): Promise<void> {
    await this.agir(() => this.service.signaler(mandat.identifiant, this.nature, this.texte), this.t('ecran.portail-partenaire.signalement-envoye'));
  }

  private async agir(action: () => Promise<Portail>, message: string): Promise<void> {
    this.erreur.set('');
    try {
      this.portail.set(await action());
      this.geste.set(null);
      this.notifications.succes(message);
      this.annonce.set(message);
      await this.chargerLesVisites();
    } catch (erreur) {
      this.erreur.set(refusDePartenaire(erreur, this.t));
      this.refus.set(this.geste() ? '' : refusDePartenaire(erreur, this.t));
    }
  }

  private async charger(): Promise<void> {
    try {
      this.portail.set(await this.service.portail());
      this.refus.set('');
      await this.chargerLesVisites();
    } catch (erreur) {
      this.refus.set(refusDePartenaire(erreur, this.t));
    }
  }

  /** Vrai si les règles du type du partenaire ouvrent cette fonction du portail (critère 8.3, ADR-0141). */
  protected ouvre(fonction: string): boolean {
    return this.portail()?.fonctions.includes(fonction) ?? false;
  }

  private async chargerLesVisites(): Promise<void> {
    if (!this.ouvre('CONFIRMATION_DES_SERVICES')) {
      return;
    }
    try {
      this.visites.set(await this.service.visitesAConfirmer());
    } catch {
      this.visites.set([]);
    }
  }
}
