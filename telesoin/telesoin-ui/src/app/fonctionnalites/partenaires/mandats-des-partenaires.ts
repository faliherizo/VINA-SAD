import { NgTemplateOutlet } from '@angular/common';
import { ChangeDetectionStrategy, Component, inject, signal } from '@angular/core';
import { FormsModule } from '@angular/forms';

import { Notifications } from '../../noyau/notifications';
import { STYLES_DES_HORAIRES } from '../horaires/styles-horaires';
import { refusEnClair } from '../services-rendus/service-services-rendus';
import { Mandat, ServicePartenaires, dateEnClair } from './service-partenaires';
import { PiecesDeposees } from './pieces-deposees';
import { PiecesPartagees } from './pieces-partagees';
import { ServicesDeclares } from './services-declares';

/** Le geste ouvert : écrire, mettre fin, ou prendre un signalement en charge. */
interface Geste {
  readonly nature: 'message' | 'fin' | 'prise';
  readonly cle: string;
}

/**
 * Les mandats que les partenaires ont acceptés sur les demandes de vos équipes (critères 8.4 et 8.5 du Devis,
 * ADR-0047) : messages échangés, signalements à prendre en charge, fin du mandat. Quand l'usager n'admet plus le
 * partage avec les partenaires, seul le fait du mandat reste lisible.
 */
@Component({
  selector: 'ts-mandats-des-partenaires',
  changeDetection: ChangeDetectionStrategy.OnPush,
  imports: [FormsModule, NgTemplateOutlet, PiecesDeposees, PiecesPartagees, ServicesDeclares],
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
        <h1>Mandats des partenaires</h1>
        <p class="ts-entete-page__precision">
          Demandes de vos équipes confiées à un partenaire : échanges, signalements à prendre en charge, fin du mandat.
        </p>
      </div>
    </header>

    <p class="ts-lecteur-ecran" role="status">{{ annonce() }}</p>

    <section class="ts-carte" aria-labelledby="titre-mandats">
      <div class="ts-carte__entete"><h2 id="titre-mandats">Mandats</h2></div>
      <div class="ts-carte__corps">
        @if (erreurDeLecture()) {
          <p class="erreur" role="alert">{{ erreurDeLecture() }}</p>
        }
        <ul class="liste" aria-label="Mandats des partenaires">
          @for (mandat of mandats(); track mandat.identifiant) {
            <li class="ligne">
              <div class="ligne__principal">
                <p class="ligne__titre">{{ mandat.partenaire.libelle }} · {{ mandat.service.libelle }}</p>
                <p class="detail">{{ mandat.nomUsager }}{{ mandat.objet ? ' — ' + mandat.objet : '' }}</p>
                <p class="detail">
                  Équipe : {{ mandat.equipe.libelle }} · confié le {{ date(mandat.confieLe) }} par {{ mandat.acceptePar }}
                  @if (mandat.echeance) {
                    · échéance de la demande : {{ date(mandat.echeance) }}
                  }
                </p>
                <p class="statut">
                  {{ mandat.enCours ? 'En cours' : 'Terminé le ' + date(mandat.termineLe) + ' : ' + mandat.motifDeFin }}
                </p>
                <h3>Messages</h3>
                <ul class="sous-liste" [attr.aria-label]="'Messages du mandat de ' + mandat.partenaire.libelle">
                  @for (message of mandat.messages; track $index) {
                    <li>{{ message.cote === 'PARTENAIRE' ? 'Partenaire' : 'Établissement' }} — {{ message.auteur }},
                      {{ date(message.ecritLe) }} : {{ message.texte }}</li>
                  } @empty {
                    <li>{{ mandat.partageAdmis ? 'Aucun message.' : 'Échanges retenus : l’usager n’admet pas le partage.' }}</li>
                  }
                </ul>
                <h3>Signalements</h3>
                <ul class="sous-liste" [attr.aria-label]="'Signalements du mandat de ' + mandat.partenaire.libelle">
                  @for (signalement of mandat.signalements; track signalement.identifiant) {
                    <li>
                      {{ signalement.nature.libelle }} — {{ signalement.description }} ({{ signalement.signalePar }},
                      {{ date(signalement.signaleLe) }})
                      @if (signalement.prisEnChargePar) {
                        — pris en charge par {{ signalement.prisEnChargePar }} : {{ signalement.suite }}
                      } @else {
                        <button type="button" class="ts-bouton" [attr.aria-expanded]="estOuvert('prise', signalement.identifiant)"
                                [attr.aria-label]="'Prendre en charge : ' + signalement.description"
                                (click)="ouvrir('prise', signalement.identifiant)">Prendre en charge</button>
                      }
                      @if (estOuvert('prise', signalement.identifiant)) {
                        <form class="formulaire" (ngSubmit)="prendreEnCharge(signalement.identifiant)"
                              aria-label="Prendre le signalement en charge">
                          <div class="champ">
                            <label [for]="'suite-' + signalement.identifiant">Suite donnée</label>
                            <textarea [id]="'suite-' + signalement.identifiant" class="ts-champ__controle" name="suite"
                                      maxlength="2000" [(ngModel)]="texte" required></textarea>
                          </div>
                          <ng-container *ngTemplateOutlet="erreurEtActions" />
                        </form>
                      }
                    </li>
                  } @empty {
                    <li>Aucun signalement.</li>
                  }
                </ul>
              </div>
              <ts-pieces-partagees [mandat]="mandat.identifiant" [enCours]="mandat.enCours" />
              <ts-services-declares [mandat]="mandat.identifiant" [enCours]="mandat.enCours" />
              <ts-pieces-deposees [mandat]="mandat.identifiant" [enCours]="mandat.enCours" />
              @if (mandat.enCours) {
                <div class="actions">
                  <button type="button" class="ts-bouton" [attr.aria-expanded]="estOuvert('message', mandat.identifiant)"
                          [attr.aria-label]="'Écrire à ' + mandat.partenaire.libelle"
                          (click)="ouvrir('message', mandat.identifiant)">Écrire au partenaire</button>
                  <button type="button" class="ts-bouton" [attr.aria-expanded]="estOuvert('fin', mandat.identifiant)"
                          [attr.aria-label]="'Mettre fin au mandat de ' + mandat.partenaire.libelle"
                          (click)="ouvrir('fin', mandat.identifiant)">Mettre fin au mandat</button>
                </div>
              }
              @if (estOuvert('message', mandat.identifiant)) {
                <form class="formulaire" (ngSubmit)="ecrire(mandat)" aria-label="Écrire au partenaire">
                  <div class="champ">
                    <label [for]="'message-' + mandat.identifiant">Message</label>
                    <textarea [id]="'message-' + mandat.identifiant" class="ts-champ__controle" name="message"
                              maxlength="2000" [(ngModel)]="texte" required></textarea>
                  </div>
                  <ng-container *ngTemplateOutlet="erreurEtActions" />
                </form>
              }
              @if (estOuvert('fin', mandat.identifiant)) {
                <form class="formulaire" (ngSubmit)="terminer(mandat)" aria-label="Mettre fin au mandat">
                  <div class="champ">
                    <label [for]="'fin-' + mandat.identifiant">Motif de la fin</label>
                    <input [id]="'fin-' + mandat.identifiant" class="ts-champ__controle" name="motif" maxlength="500"
                           [(ngModel)]="texte" required />
                  </div>
                  <ng-container *ngTemplateOutlet="erreurEtActions" />
                </form>
              }
            </li>
          } @empty {
            <li class="vide">Aucun mandat confié à un partenaire sur les demandes de vos équipes.</li>
          }
        </ul>
      </div>
    </section>

    <ng-template #erreurEtActions>
      @if (erreur()) {
        <p class="erreur" role="alert">{{ erreur() }}</p>
      }
      <div class="actions">
        <button type="submit" class="ts-bouton ts-bouton--principal">Enregistrer</button>
        <button type="button" class="ts-bouton ts-bouton--discret" (click)="geste.set(null)">Annuler</button>
      </div>
    </ng-template>
  `,
})
export class MandatsDesPartenaires {
  private readonly service = inject(ServicePartenaires);
  private readonly notifications = inject(Notifications);

  protected readonly mandats = signal<readonly Mandat[]>([]);
  protected readonly geste = signal<Geste | null>(null);
  protected readonly erreur = signal('');
  protected readonly erreurDeLecture = signal('');
  protected readonly annonce = signal('');
  protected readonly date = dateEnClair;
  protected texte = '';

  constructor() {
    void this.charger();
  }

  protected estOuvert(nature: Geste['nature'], cle: string): boolean {
    const geste = this.geste();
    return geste?.nature === nature && geste.cle === cle;
  }

  protected ouvrir(nature: Geste['nature'], cle: string): void {
    this.texte = '';
    this.erreur.set('');
    this.geste.set({ nature, cle });
  }

  protected async ecrire(mandat: Mandat): Promise<void> {
    await this.agir(async () => {
      await this.service.ecrireAuPartenaire(mandat.identifiant, this.texte);
      return `Message envoyé à ${mandat.partenaire.libelle}.`;
    });
  }

  protected async terminer(mandat: Mandat): Promise<void> {
    await this.agir(async () => {
      await this.service.terminer(mandat.identifiant, this.texte);
      return 'Mandat terminé.';
    });
  }

  protected async prendreEnCharge(signalement: string): Promise<void> {
    await this.agir(async () => {
      await this.service.prendreEnCharge(signalement, this.texte);
      return 'Signalement pris en charge.';
    });
  }

  private async agir(action: () => Promise<string>): Promise<void> {
    this.erreur.set('');
    try {
      const message = await action();
      this.geste.set(null);
      this.notifications.succes(message);
      this.annonce.set(message);
      await this.charger();
    } catch (erreur) {
      this.erreur.set(refusEnClair(erreur));
    }
  }

  private async charger(): Promise<void> {
    try {
      this.mandats.set(await this.service.mandats());
      this.erreurDeLecture.set('');
    } catch (erreur) {
      this.erreurDeLecture.set(refusEnClair(erreur));
    }
  }
}
