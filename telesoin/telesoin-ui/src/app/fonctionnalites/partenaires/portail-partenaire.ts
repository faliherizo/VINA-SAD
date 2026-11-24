import { NgTemplateOutlet } from '@angular/common';
import { ChangeDetectionStrategy, Component, inject, signal } from '@angular/core';
import { FormsModule } from '@angular/forms';
import { RouterLink } from '@angular/router';

import { Notifications } from '../../noyau/notifications';
import { DisponibilitesDuPartenaire } from './disponibilites-du-partenaire';
import { PiecesDeposees } from './pieces-deposees';
import { PiecesPartagees } from './pieces-partagees';
import { ServicesDeclares } from './services-declares';
import { STYLES_DES_HORAIRES } from '../horaires/styles-horaires';
import { refusEnClair } from '../services-rendus/service-services-rendus';
import { Mandat, OrientationRecue, Portail, ServicePartenaires, VisiteDuMandat, dateEnClair } from './service-partenaires';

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
  imports: [DisponibilitesDuPartenaire, FormsModule, PiecesDeposees, PiecesPartagees, ServicesDeclares, NgTemplateOutlet,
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
        <h1>Portail partenaire{{ portail() ? ' — ' + portail()!.partenaire.libelle : '' }}</h1>
        <p class="ts-entete-page__precision">
          Les demandes que l'établissement vous oriente, les mandats qu'il vous confie, et ce qui attend votre geste.
        </p>
      </div>
    </header>

    <p class="ts-lecteur-ecran" role="status">{{ annonce() }}</p>

    @if (refus()) {
      <p class="erreur" role="alert">{{ refus() }}</p>
    }

    @if (portail(); as p) {
      <ts-disponibilites-du-partenaire mode="portail" />
      <ts-pieces-partagees mode="portail" />

      <section class="ts-carte" aria-labelledby="titre-avis">
        <div class="ts-carte__entete"><h2 id="titre-avis">Avis</h2></div>
        <div class="ts-carte__corps">
          <ul class="liste" aria-label="Avis du portail">
            @for (avis of p.avis; track $index) {
              <li class="ligne">
                <div class="ligne__principal">
                  <p class="ligne__titre">{{ avis.libelle }}</p>
                  <p class="ligne__meta">{{ date(avis.le) }}{{ avis.actionRequise ? ' — action requise' : '' }}</p>
                </div>
              </li>
            } @empty {
              <li class="vide">Aucun avis.</li>
            }
          </ul>
        </div>
      </section>

      <section class="ts-carte" aria-labelledby="titre-orientations">
        <div class="ts-carte__entete"><h2 id="titre-orientations">Demandes orientées vers vous</h2></div>
        <div class="ts-carte__corps">
          <ul class="liste" aria-label="Demandes orientées">
            @for (orientation of p.orientations; track orientation.identifiant) {
              <li class="ligne">
                <div class="ligne__principal">
                  <p class="ligne__titre">{{ orientation.libelleStatut }} — {{ orientation.nomUsager }}</p>
                  @if (orientation.partageAdmis) {
                    <p class="detail">{{ orientation.service?.libelle }} : {{ orientation.objet }}</p>
                    <p class="detail">Motif de l'orientation : {{ orientation.motif }}</p>
                  }
                  <p class="ligne__meta">
                    Orientée le {{ date(orientation.proposeeLe) }}{{ orientation.echeance ? ' · échéance ' + date(orientation.echeance) : '' }}
                    {{ orientation.motifDeReponse ? ' · ' + orientation.motifDeReponse : '' }}
                  </p>
                  @if (orientation.commentaires.length > 0) {
                    <ul class="sous-liste" aria-label="Commentaires sur la demande">
                      @for (commentaire of orientation.commentaires; track $index) {
                        <li>{{ commentaire.auteur }} ({{ date(commentaire.ecritLe) }}) : {{ commentaire.texte }}</li>
                      }
                    </ul>
                  }
                </div>
                <div class="actions">
                  @if (orientation.statut === 'PROPOSEE') {
                    <button type="button" class="ts-bouton ts-bouton--principal"
                            [attr.aria-label]="'Accepter la demande de ' + orientation.nomUsager"
                            (click)="accepter(orientation)">Accepter</button>
                    <button type="button" class="ts-bouton" [attr.aria-expanded]="estOuvert('refus', orientation.identifiant)"
                            [attr.aria-label]="'Refuser la demande de ' + orientation.nomUsager"
                            (click)="ouvrir('refus', orientation.identifiant)">Refuser</button>
                  }
                  @if (orientation.partageAdmis) {
                    <button type="button" class="ts-bouton" [attr.aria-expanded]="estOuvert('commentaire', orientation.identifiant)"
                            [attr.aria-label]="'Commenter la demande de ' + orientation.nomUsager"
                            (click)="ouvrir('commentaire', orientation.identifiant)">Commenter</button>
                  }
                </div>
                @if (estOuvert('refus', orientation.identifiant)) {
                  <form class="formulaire" (ngSubmit)="refuser(orientation)" aria-label="Refuser la demande">
                    <div class="champ">
                      <label [for]="'refus-' + orientation.identifiant">Motif du refus</label>
                      <input [id]="'refus-' + orientation.identifiant" class="ts-champ__controle" name="motif" maxlength="512"
                             [(ngModel)]="texte" required />
                    </div>
                    <ng-container *ngTemplateOutlet="erreurEtActions" />
                  </form>
                }
                @if (estOuvert('commentaire', orientation.identifiant)) {
                  <form class="formulaire" (ngSubmit)="commenter(orientation)" aria-label="Commenter la demande">
                    <div class="champ">
                      <label [for]="'commentaire-' + orientation.identifiant">Commentaire</label>
                      <textarea [id]="'commentaire-' + orientation.identifiant" class="ts-champ__controle" name="commentaire"
                                maxlength="1000" [(ngModel)]="texte" required></textarea>
                    </div>
                    <ng-container *ngTemplateOutlet="erreurEtActions" />
                  </form>
                }
              </li>
            } @empty {
              <li class="vide">Aucune demande ne vous est orientée.</li>
            }
          </ul>
        </div>
      </section>

      <section class="ts-carte" aria-labelledby="titre-mandats">
        <div class="ts-carte__entete"><h2 id="titre-mandats">Mes mandats</h2></div>
        <div class="ts-carte__corps">
          <ul class="liste" aria-label="Mes mandats">
            @for (mandat of p.mandats; track mandat.identifiant) {
              <li class="ligne">
                <div class="ligne__principal">
                  <p class="ligne__titre">{{ mandat.nomUsager }} · {{ mandat.service.libelle }}</p>
                  @if (mandat.objet) {
                    <p class="detail">{{ mandat.objet }}</p>
                  }
                  <p class="detail">
                    Suivi par {{ mandat.equipe.libelle }} · confié le {{ date(mandat.confieLe) }}
                    {{ mandat.echeance ? ' · échéance ' + date(mandat.echeance) : '' }}
                  </p>
                  <p class="statut">{{ mandat.enCours ? 'En cours' : 'Terminé : ' + mandat.motifDeFin }}</p>
                  <h3>Échanges</h3>
                  <ul class="sous-liste" [attr.aria-label]="'Échanges sur le mandat de ' + mandat.nomUsager">
                    @for (message of mandat.messages; track $index) {
                      <li>{{ message.cote === 'PARTENAIRE' ? 'Vous' : 'Établissement' }} — {{ message.auteur }},
                        {{ date(message.ecritLe) }} : {{ message.texte }}</li>
                    } @empty {
                      <li>Aucun message.</li>
                    }
                    @for (signalement of mandat.signalements; track signalement.identifiant) {
                      <li>Signalement « {{ signalement.nature.libelle }} » : {{ signalement.description }}
                        {{ signalement.suite ? '— suite : ' + signalement.suite : '— en attente de prise en charge' }}</li>
                    }
                  </ul>
                  <ts-services-declares mode="portail" [mandat]="mandat.identifiant" [enCours]="mandat.enCours" />
                  <ts-pieces-deposees mode="portail" [mandat]="mandat.identifiant"
                                      [enCours]="mandat.enCours && mandat.partageAdmis" />
                </div>
                @if (mandat.enCours && mandat.partageAdmis) {
                  <div class="actions">
                    <button type="button" class="ts-bouton" [attr.aria-expanded]="estOuvert('message', mandat.identifiant)"
                            [attr.aria-label]="'Écrire à l’établissement au sujet de ' + mandat.nomUsager"
                            (click)="ouvrir('message', mandat.identifiant)">Écrire à l'établissement</button>
                    <button type="button" class="ts-bouton" [attr.aria-expanded]="estOuvert('signalement', mandat.identifiant)"
                            [attr.aria-label]="'Signaler un écart ou un événement au sujet de ' + mandat.nomUsager"
                            (click)="ouvrir('signalement', mandat.identifiant)">Signaler un écart</button>
                  </div>
                }
                @if (estOuvert('message', mandat.identifiant)) {
                  <form class="formulaire" (ngSubmit)="ecrire(mandat)" aria-label="Écrire à l'établissement">
                    <div class="champ">
                      <label [for]="'message-' + mandat.identifiant">Message</label>
                      <textarea [id]="'message-' + mandat.identifiant" class="ts-champ__controle" name="message"
                                maxlength="2000" [(ngModel)]="texte" required></textarea>
                    </div>
                    <ng-container *ngTemplateOutlet="erreurEtActions" />
                  </form>
                }
                @if (estOuvert('signalement', mandat.identifiant)) {
                  <form class="formulaire" (ngSubmit)="signaler(mandat)" aria-label="Signaler un écart ou un événement">
                    <div class="champ">
                      <label [for]="'nature-' + mandat.identifiant">Nature</label>
                      <select [id]="'nature-' + mandat.identifiant" class="ts-champ__controle" name="nature" [(ngModel)]="nature" required>
                        <option value="">—</option>
                        @for (choix of p.naturesDeSignalement; track choix.identifiant) {
                          <option [value]="choix.identifiant">{{ choix.libelle }}</option>
                        }
                      </select>
                    </div>
                    <div class="champ">
                      <label [for]="'description-' + mandat.identifiant">Description</label>
                      <textarea [id]="'description-' + mandat.identifiant" class="ts-champ__controle" name="description"
                                maxlength="2000" [(ngModel)]="texte" required></textarea>
                    </div>
                    <ng-container *ngTemplateOutlet="erreurEtActions" />
                  </form>
                }
              </li>
            } @empty {
              <li class="vide">Aucun mandat ne vous est confié.</li>
            }
          </ul>
        </div>
      </section>

      @if (p.confirmeLesServices) {
        <section class="ts-carte" aria-labelledby="titre-visites">
          <div class="ts-carte__entete"><h2 id="titre-visites">Visites à confirmer</h2></div>
          <div class="ts-carte__corps">
            <ul class="liste" aria-label="Visites de vos mandats">
              @for (visite of visites(); track visite.occurrence) {
                <li class="ligne">
                  <div class="ligne__principal">
                    <p class="ligne__titre">{{ heure(visite.debut) }} · {{ visite.service.libelle }}</p>
                    <p class="detail">{{ visite.usager ?? 'Sans usager' }} · {{ visite.confirmee ? 'confirmée' : 'à confirmer' }}</p>
                    <a class="lien" [routerLink]="['/agenda/occurrences', visite.occurrence, 'service-rendu']">
                      {{ visite.confirmee ? 'Voir' : 'Confirmer' }} la visite du {{ heure(visite.debut) }}
                    </a>
                  </div>
                </li>
              } @empty {
                <li class="vide">Aucune visite de vos mandats ces 31 derniers jours.</li>
              }
            </ul>
          </div>
        </section>
      }
    }

    <ng-template #erreurEtActions>
      @if (erreur()) {
        <p class="erreur" role="alert">{{ erreur() }}</p>
      }
      <div class="actions">
        <button type="submit" class="ts-bouton ts-bouton--principal">Envoyer</button>
        <button type="button" class="ts-bouton ts-bouton--discret" (click)="geste.set(null)">Annuler</button>
      </div>
    </ng-template>
  `,
})
export class PortailPartenaire {
  private readonly service = inject(ServicePartenaires);
  private readonly notifications = inject(Notifications);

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
    await this.agir(() => this.service.repondre(orientation.identifiant, 'ACCEPTEE', null), 'Demande acceptée : un mandat vous est confié.');
  }

  protected async refuser(orientation: OrientationRecue): Promise<void> {
    await this.agir(() => this.service.repondre(orientation.identifiant, 'REFUSEE', this.texte), 'Demande refusée.');
  }

  protected async commenter(orientation: OrientationRecue): Promise<void> {
    await this.agir(() => this.service.commenter(orientation.identifiant, this.texte), 'Commentaire envoyé.');
  }

  protected async ecrire(mandat: Mandat): Promise<void> {
    await this.agir(() => this.service.ecrireALEtablissement(mandat.identifiant, this.texte), 'Message envoyé.');
  }

  protected async signaler(mandat: Mandat): Promise<void> {
    await this.agir(() => this.service.signaler(mandat.identifiant, this.nature, this.texte), 'Signalement envoyé.');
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
      this.erreur.set(refusEnClair(erreur));
      this.refus.set(this.geste() ? '' : refusEnClair(erreur));
    }
  }

  private async charger(): Promise<void> {
    try {
      this.portail.set(await this.service.portail());
      this.refus.set('');
      await this.chargerLesVisites();
    } catch (erreur) {
      this.refus.set(refusEnClair(erreur));
    }
  }

  private async chargerLesVisites(): Promise<void> {
    if (!this.portail()?.confirmeLesServices) {
      return;
    }
    try {
      this.visites.set(await this.service.visitesAConfirmer());
    } catch {
      this.visites.set([]);
    }
  }
}
