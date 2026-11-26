import { NgTemplateOutlet } from '@angular/common';
import { ChangeDetectionStrategy, Component, inject, signal } from '@angular/core';
import { FormsModule } from '@angular/forms';

import { Notifications } from '../../noyau/notifications';
import { STYLES_DES_HORAIRES } from '../horaires/styles-horaires';
import { LIBELLES_REFUS_DE_PARTENAIRE } from './libelles-refus-de-partenaire';
import { refusDePartenaire } from './refus-de-partenaire';
import { Mandat, ServicePartenaires, dateEnClair } from './service-partenaires';
import { PiecesDeposees } from './pieces-deposees';
import { PiecesPartagees } from './pieces-partagees';
import { ServicesDeclares } from './services-declares';
import { libellesDeLEcran } from '../../noyau/libelles';
import { LIBELLES_MANDATS_DES_PARTENAIRES } from './libelles-mandats-des-partenaires';
import { AnnonceDuRefus } from '../../noyau/annonce-du-refus';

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
  imports: [AnnonceDuRefus, FormsModule, NgTemplateOutlet, PiecesDeposees, PiecesPartagees, ServicesDeclares],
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
        <h1>{{ t('ecran.mandats-des-partenaires.mandats-des-partenaires') }}</h1>
        <p class="ts-entete-page__precision">
          {{ t('ecran.mandats-des-partenaires.demandes-de-vos-equipes-confiees') }}
        </p>
      </div>
    </header>

    <p class="ts-lecteur-ecran" role="status">{{ annonce() }}</p>

    <section class="ts-carte" aria-labelledby="titre-mandats">
      <div class="ts-carte__entete"><h2 id="titre-mandats">{{ t('ecran.mandats-des-partenaires.mandats') }}</h2></div>
      <div class="ts-carte__corps">
        @if (erreurDeLecture()) {
          <p class="erreur" role="alert" [tsRefusDuServeur]="erreurDeLecture()">{{ erreurDeLecture() }}</p>
        }
        <ul class="liste" [attr.aria-label]="t('ecran.mandats-des-partenaires.mandats-des-partenaires')">
          @for (mandat of mandats(); track mandat.identifiant) {
            <li class="ligne">
              <div class="ligne__principal">
                <p class="ligne__titre">{{ mandat.partenaire.libelle }} · {{ mandat.service.libelle }}</p>
                <p class="detail">{{ mandat.nomUsager }}{{ mandat.objet ? ' — ' + mandat.objet : '' }}</p>
                <p class="detail">
                  {{ t('ecran.mandats-des-partenaires.equipe-confie', { equipe: mandat.equipe.libelle, date: date(mandat.confieLe), acceptePar: mandat.acceptePar }) }}
                  @if (mandat.echeance) {
                    {{ t('ecran.mandats-des-partenaires.echeance-de-la-demande', { date: date(mandat.echeance) }) }}
                  }
                </p>
                <p class="statut">
                  {{ mandat.enCours ? t('ecran.mandats-des-partenaires.en-cours') : t('ecran.mandats-des-partenaires.termine', { date: date(mandat.termineLe), motifDeFin: mandat.motifDeFin }) }}
                </p>
                <h3>{{ t('ecran.mandats-des-partenaires.messages') }}</h3>
                <ul class="sous-liste" [attr.aria-label]="t('ecran.mandats-des-partenaires.messages-du-mandat', { partenaire: mandat.partenaire.libelle })">
                  @for (message of mandat.messages; track $index) {
                    <li>{{ t(message.cote === 'PARTENAIRE' ? 'ecran.mandats-des-partenaires.partenaire' : 'ecran.mandats-des-partenaires.etablissement') }} — {{ message.auteur }},
                      {{ date(message.ecritLe) }} : {{ message.texte }}</li>
                  } @empty {
                    <li>{{ t(mandat.partageAdmis ? 'ecran.mandats-des-partenaires.aucun-message' : 'ecran.mandats-des-partenaires.echanges-retenus-l-usager-n-admet-pas') }}</li>
                  }
                </ul>
                <h3>{{ t('ecran.mandats-des-partenaires.signalements') }}</h3>
                <ul class="sous-liste" [attr.aria-label]="t('ecran.mandats-des-partenaires.signalements-du-mandat', { partenaire: mandat.partenaire.libelle })">
                  @for (signalement of mandat.signalements; track signalement.identifiant) {
                    <li>
                      {{ signalement.nature.libelle }} — {{ signalement.description }} ({{ signalement.signalePar }},
                      {{ date(signalement.signaleLe) }})
                      @if (signalement.prisEnChargePar) {
                        {{ t('ecran.mandats-des-partenaires.pris-en-charge', { prisEnChargePar: signalement.prisEnChargePar, suite: signalement.suite }) }}
                      } @else {
                        <button type="button" class="ts-bouton" [attr.aria-expanded]="estOuvert('prise', signalement.identifiant)"
                                [attr.aria-label]="t('ecran.mandats-des-partenaires.prendre-en-charge', { description: signalement.description })"
                                (click)="ouvrir('prise', signalement.identifiant)">{{ t('ecran.mandats-des-partenaires.prendre-en-charge-2') }}</button>
                      }
                      @if (estOuvert('prise', signalement.identifiant)) {
                        <form class="formulaire" (ngSubmit)="prendreEnCharge(signalement.identifiant)"
                              [attr.aria-label]="t('ecran.mandats-des-partenaires.prendre-le-signalement-en-charge')">
                          <div class="champ">
                            <label [for]="'suite-' + signalement.identifiant">{{ t('ecran.mandats-des-partenaires.suite-donnee') }}</label>
                            <textarea [id]="'suite-' + signalement.identifiant" class="ts-champ__controle" name="suite"
                                      maxlength="2000" [(ngModel)]="texte" required></textarea>
                          </div>
                          <ng-container *ngTemplateOutlet="erreurEtActions" />
                        </form>
                      }
                    </li>
                  } @empty {
                    <li>{{ t('ecran.mandats-des-partenaires.aucun-signalement') }}</li>
                  }
                </ul>
              </div>
              <ts-pieces-partagees [mandat]="mandat.identifiant" [enCours]="mandat.enCours" />
              <ts-services-declares [mandat]="mandat.identifiant" [enCours]="mandat.enCours" />
              <ts-pieces-deposees [mandat]="mandat.identifiant" [enCours]="mandat.enCours" />
              @if (mandat.enCours) {
                <div class="actions">
                  <button type="button" class="ts-bouton" [attr.aria-expanded]="estOuvert('message', mandat.identifiant)"
                          [attr.aria-label]="t('ecran.mandats-des-partenaires.ecrire', { partenaire: mandat.partenaire.libelle })"
                          (click)="ouvrir('message', mandat.identifiant)">{{ t('ecran.mandats-des-partenaires.ecrire-au-partenaire') }}</button>
                  <button type="button" class="ts-bouton" [attr.aria-expanded]="estOuvert('fin', mandat.identifiant)"
                          [attr.aria-label]="t('ecran.mandats-des-partenaires.mettre-fin-au-mandat', { partenaire: mandat.partenaire.libelle })"
                          (click)="ouvrir('fin', mandat.identifiant)">{{ t('ecran.mandats-des-partenaires.mettre-fin-au-mandat-2') }}</button>
                </div>
              }
              @if (estOuvert('message', mandat.identifiant)) {
                <form class="formulaire" (ngSubmit)="ecrire(mandat)" [attr.aria-label]="t('ecran.mandats-des-partenaires.ecrire-au-partenaire')">
                  <div class="champ">
                    <label [for]="'message-' + mandat.identifiant">{{ t('ecran.mandats-des-partenaires.message') }}</label>
                    <textarea [id]="'message-' + mandat.identifiant" class="ts-champ__controle" name="message"
                              maxlength="2000" [(ngModel)]="texte" required></textarea>
                  </div>
                  <ng-container *ngTemplateOutlet="erreurEtActions" />
                </form>
              }
              @if (estOuvert('fin', mandat.identifiant)) {
                <form class="formulaire" (ngSubmit)="terminer(mandat)" [attr.aria-label]="t('ecran.mandats-des-partenaires.mettre-fin-au-mandat-2')">
                  <div class="champ">
                    <label [for]="'fin-' + mandat.identifiant">{{ t('ecran.mandats-des-partenaires.motif-de-la-fin') }}</label>
                    <input [id]="'fin-' + mandat.identifiant" class="ts-champ__controle" name="motif" maxlength="500"
                           [(ngModel)]="texte" required />
                  </div>
                  <ng-container *ngTemplateOutlet="erreurEtActions" />
                </form>
              }
            </li>
          } @empty {
            <li class="vide">{{ t('ecran.mandats-des-partenaires.aucun-mandat-confie-a-un-partenaire') }}</li>
          }
        </ul>
      </div>
    </section>

    <ng-template #erreurEtActions>
      @if (erreur()) {
        <p class="erreur" role="alert" [tsRefusDuServeur]="erreur()">{{ erreur() }}</p>
      }
      <div class="actions">
        <button type="submit" class="ts-bouton ts-bouton--principal">{{ t('ecran.mandats-des-partenaires.enregistrer') }}</button>
        <button type="button" class="ts-bouton ts-bouton--discret" (click)="geste.set(null)">{{ t('ecran.mandats-des-partenaires.annuler') }}</button>
      </div>
    </ng-template>
  `,
})
export class MandatsDesPartenaires {
  protected readonly t = libellesDeLEcran({ ...LIBELLES_MANDATS_DES_PARTENAIRES, ...LIBELLES_REFUS_DE_PARTENAIRE });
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
      return this.t('ecran.mandats-des-partenaires.message-envoye', { partenaire: mandat.partenaire.libelle });
    });
  }

  protected async terminer(mandat: Mandat): Promise<void> {
    await this.agir(async () => {
      await this.service.terminer(mandat.identifiant, this.texte);
      return this.t('ecran.mandats-des-partenaires.mandat-termine');
    });
  }

  protected async prendreEnCharge(signalement: string): Promise<void> {
    await this.agir(async () => {
      await this.service.prendreEnCharge(signalement, this.texte);
      return this.t('ecran.mandats-des-partenaires.signalement-pris-en-charge');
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
      this.erreur.set(refusDePartenaire(erreur, this.t));
    }
  }

  private async charger(): Promise<void> {
    try {
      this.mandats.set(await this.service.mandats());
      this.erreurDeLecture.set('');
    } catch (erreur) {
      this.erreurDeLecture.set(refusDePartenaire(erreur, this.t));
    }
  }
}
