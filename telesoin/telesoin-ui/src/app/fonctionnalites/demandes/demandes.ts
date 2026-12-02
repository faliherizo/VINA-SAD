import {
  ChangeDetectionStrategy,
  Component,
  ElementRef,
  Injector,
  afterNextRender,
  computed,
  inject,
  input,
  signal,
  viewChild,
} from '@angular/core';
import { Router, RouterLink, RouterLinkActive } from '@angular/router';

import { ContexteUtilisateur } from '../../noyau/contexte-utilisateur';
import { DateRegionale } from '../../noyau/formats-regionaux';
import { libellesDeLEcran } from '../../noyau/libelles';
import { Notifications } from '../../noyau/notifications';
import { FileDesDemandes } from './file-des-demandes';
import { ListesDAttente } from './listes-d-attente';
import { ReceptionDeDemande } from './reception-de-demande';
import { Orientation, ServiceDemandes, destinataireEnClair } from './service-demandes';
import { LIBELLES_DES_DEMANDES } from './libelles-des-demandes';
import { LIBELLES_SERVICE_DEMANDES } from './libelles-service-demandes';
import { STYLES_DES_DEMANDES } from './styles-demandes';

/** Les vues de la page, chacune à son adresse (maquette E02 ③). */
export type VueDesDemandes = 'file' | 'listes-d-attente' | 'orientations';

/**
 * Page « Demandes de services » (critères 2.1, 2.4 et 2.5 du Devis; US-574, maquette E02) : l'en-tête et la
 * réception d'une demande, puis trois vues à leur adresse — la file de travail (`/demandes`), les listes d'attente
 * par service (`/demandes/listes-d-attente`) et les orientations adressées aux équipes de la personne
 * (`/demandes/orientations`).
 *
 * <p>Les vues sont des liens de navigation, non un `tablist` : chacune est une page, que l'adresse, le retour arrière
 * et le lecteur d'écran traitent comme toute page (même choix que les onglets de l'espace usager, ADR-0181). Une vue
 * dont la permission manque n'est pas offerte. Le formulaire de réception s'insère dans le flux, sous l'en-tête, et
 * repousse les vues : rien ne se superpose.
 */
@Component({
  selector: 'ts-demandes',
  changeDetection: ChangeDetectionStrategy.OnPush,
  imports: [DateRegionale, FileDesDemandes, ListesDAttente, ReceptionDeDemande, RouterLink, RouterLinkActive],
  styles: [
    STYLES_DES_DEMANDES,
    `
      :host {
        display: flex;
        flex-direction: column;
        gap: var(--ts-espace-4);
        min-width: 0;
      }

      .vues ul {
        display: flex;
        flex-wrap: wrap;
        gap: var(--ts-espace-1);
        margin: 0;
        padding: 0;
        list-style: none;
        border-bottom: 1px solid var(--ts-bordure);
      }

      .vues a {
        display: inline-flex;
        align-items: center;
        min-height: var(--ts-cible-min);
        padding: 0 var(--ts-espace-3);
        color: var(--ts-texte-attenue);
        text-decoration: none;
        border-bottom: 3px solid transparent;
      }

      .vues a:hover {
        color: var(--ts-texte);
        background: var(--ts-surface-survol);
      }

      /* La vue active se reconnaît à sa graisse et à son trait, non à sa seule couleur (WCAG 1.4.1). */
      .vues a.vue--active {
        color: var(--ts-accent-fort);
        font-weight: var(--ts-graisse-forte);
        border-bottom-color: var(--ts-accent);
      }

      @media (max-width: 37.5rem) {
        .ts-entete-page__actions,
        .ts-entete-page__actions .ts-bouton {
          width: 100%;
        }
      }
    `,
  ],
  template: `
    <header class="ts-entete-page">
      <div class="ts-entete-page__titre">
        <h1>{{ t('ecran.demandes.titre') }}</h1>
        <p class="ts-entete-page__precision">{{ t('ecran.demandes.precision') }}</p>
      </div>
      @if (peutRecevoir()) {
        <div class="ts-entete-page__actions">
          <button
            #boutonRecevoir
            type="button"
            class="ts-bouton ts-bouton--principal"
            [attr.aria-expanded]="receptionOuverte()"
            aria-controls="reception-demande"
            (click)="basculerLaReception()"
          >
            {{ t('ecran.demandes.recevoir') }}
          </button>
        </div>
      }
    </header>

    <p class="ts-lecteur-ecran" role="status">{{ annonce() }}</p>

    <div id="reception-demande">
      @if (receptionOuverte()) {
        <ts-reception-de-demande (recue)="demandeRecue($event)" (fermee)="fermerLaReception()" />
      }
    </div>

    <nav class="vues" [attr.aria-label]="t('ecran.demandes.vues')">
      <ul>
        <li>
          <a routerLink="/demandes" routerLinkActive="vue--active" [routerLinkActiveOptions]="{ exact: true }" ariaCurrentWhenActive="page">{{ t('ecran.demandes.file') }}</a>
        </li>
        @if (peutLireLesListes()) {
          <li>
            <a routerLink="/demandes/listes-d-attente" routerLinkActive="vue--active" ariaCurrentWhenActive="page">{{ t('ecran.demandes.vue.listes-d-attente') }}</a>
          </li>
        }
        @if (peutOrienter()) {
          <li>
            <a routerLink="/demandes/orientations" routerLinkActive="vue--active" ariaCurrentWhenActive="page">{{ t('ecran.demandes.vue.orientations', { nombre: aRepondre().length }) }}</a>
          </li>
        }
      </ul>
    </nav>

    @switch (vue()) {
      @case ('listes-d-attente') {
        <ts-listes-d-attente [integree]="true" />
      }
      @case ('orientations') {
        <section class="ts-carte" aria-labelledby="titre-orientations">
          <div class="ts-carte__entete">
            <h2 id="titre-orientations">{{ t('ecran.demandes.orientations') }}</h2>
          </div>
          <div class="ts-carte__corps">
            <ul class="liste">
              @for (orientation of aRepondre(); track orientation.identifiant) {
                <li class="ligne">
                  <div class="ligne__principal">
                    <p class="ligne__titre">
                      <a [routerLink]="['/demandes', orientation.demande]">{{ orientation.nomUsager }}</a>
                    </p>
                    <p class="ligne__meta">
                      {{
                        t('ecran.demandes.orientation', {
                          emettrice: orientation.emettrice.libelle,
                          destinataire: versQui(orientation),
                          le: (orientation.proposeeA | date: 'short') ?? '',
                          motif: orientation.motif,
                        })
                      }}
                    </p>
                  </div>
                </li>
              } @empty {
                <li class="vide">{{ t('ecran.demandes.aucune-orientation') }}</li>
              }
            </ul>
          </div>
        </section>
      }
      @default {
        <ts-file-des-demandes [version]="version()" />
      }
    }
  `,
})
export class Demandes {
  protected readonly t = libellesDeLEcran(LIBELLES_DES_DEMANDES);
  private readonly tService = libellesDeLEcran(LIBELLES_SERVICE_DEMANDES, { annonce: false });
  private readonly service = inject(ServiceDemandes);
  private readonly contexte = inject(ContexteUtilisateur);
  private readonly notifications = inject(Notifications);
  private readonly routeur = inject(Router);
  private readonly injecteur = inject(Injector);

  /** La vue affichée, alimentée par les données de la route (`withComponentInputBinding()`). */
  readonly vue = input<VueDesDemandes>('file');

  protected readonly receptionOuverte = signal(false);
  protected readonly aRepondre = signal<readonly Orientation[]>([]);
  protected readonly annonce = signal('');
  protected readonly version = signal(0);
  private readonly boutonRecevoir = viewChild<ElementRef<HTMLButtonElement>>('boutonRecevoir');

  protected readonly peutRecevoir = computed(() =>
    this.contexte.possedeLaPermission(
      'demandes.demandes.recevoir',
      'ROLE_TS_INTERVENANT',
      'ROLE_TS_PILOTAGE',
      'ROLE_TS_INSCRIPTION',
    ),
  );
  protected readonly peutLireLesListes = computed(() =>
    this.contexte.possedeLaPermission(
      'demandes.listes-d-attente.consulter',
      'ROLE_TS_INTERVENANT',
      'ROLE_TS_PILOTAGE',
      'ROLE_TS_INSCRIPTION',
    ),
  );
  protected readonly peutOrienter = computed(() =>
    this.contexte.possedeLaPermission('demandes.orientations.gerer', 'ROLE_TS_INTERVENANT', 'ROLE_TS_PILOTAGE'),
  );

  constructor() {
    void this.chargerLesOrientations();
  }

  /** Le destinataire d'une orientation : l'équipe, sinon le partenaire, sinon son retrait. */
  protected versQui(orientation: Orientation): string {
    return destinataireEnClair(orientation, this.tService);
  }

  protected basculerLaReception(): void {
    if (this.receptionOuverte()) {
      this.fermerLaReception();
      return;
    }
    this.receptionOuverte.set(true);
  }

  /** Fermée sans rien enregistrer : le focus revient au bouton qui l'avait ouverte. */
  protected fermerLaReception(): void {
    this.receptionOuverte.set(false);
    afterNextRender(() => this.boutonRecevoir()?.nativeElement.focus(), { injector: this.injecteur });
  }

  /** Reçue : annoncée, puis la file se relit depuis sa première page, affichée si une autre vue l'était. */
  protected async demandeRecue(nom: string): Promise<void> {
    const message = this.t('ecran.demandes.recue', { nom });
    this.notifications.succes(message);
    this.annonce.set(message);
    this.fermerLaReception();
    this.version.update((version) => version + 1);
    if (this.vue() !== 'file') {
      await this.routeur.navigateByUrl('/demandes');
    }
  }

  private async chargerLesOrientations(): Promise<void> {
    if (!this.peutOrienter()) {
      return;
    }
    try {
      this.aRepondre.set(await this.service.aRepondre());
    } catch {
      this.aRepondre.set([]);
    }
  }
}
