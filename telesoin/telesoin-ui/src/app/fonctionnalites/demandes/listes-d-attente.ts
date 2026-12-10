import { DateRegionale } from '../../noyau/formats-regionaux';
import { ChangeDetectionStrategy, Component, computed, inject, input, signal } from '@angular/core';
import { FormsModule } from '@angular/forms';
import { RouterLink } from '@angular/router';

import { ContexteUtilisateur } from '../../noyau/contexte-utilisateur';
import { Notifications } from '../../noyau/notifications';
import { Page, pageVide } from '../../partage/modeles-pagination';
import { Pagination } from '../../partage/pagination';
import { PaginationServeur } from '../../partage/pagination-serveur';
import { Choix, SERVICE_OFFERT } from '../organisation/service-organisation';
import { ChangementDePriorite, Inscription, PRIORITE, ServiceDemandes } from './service-demandes';
import { STYLES_DES_DEMANDES } from './styles-demandes';
import { libellesDeLEcran } from '../../noyau/libelles';
import { LIBELLES_LISTES_D_ATTENTE } from './libelles-listes-d-attente';

/** Le formulaire ouvert sous une inscription : changer sa priorité, ou la sortir de la liste. */
interface Edition {
  readonly inscription: string;
  readonly nature: 'priorite' | 'sortie';
}

/**
 * Listes d'attente par service (critère 2.5 du Devis, ADR-0029) : les demandes inscrites, rangées par
 * priorité puis par date d'inscription, avec le nombre de jours d'attente; la priorité change avec un
 * motif, chaque changement conservé, et l'inscription sort de la liste avec le sien.
 *
 * <p>Le rang vient du serveur, en base : l'écran ne retrie pas la page reçue. Les formulaires et
 * l'historique s'ouvrent sous leur ligne.
 *
 * <p>Depuis US-574 (maquette E02), la liste est une vue de la page Demandes (`/demandes/listes-d-attente`) : elle y
 * est intégrée, sous le titre de la page, et ne porte pas le sien.
 */
@Component({
  selector: 'ts-listes-d-attente',
  changeDetection: ChangeDetectionStrategy.OnPush,
  imports: [DateRegionale, FormsModule, Pagination, RouterLink],
  styles: [STYLES_DES_DEMANDES],
  template: `
    @if (integree()) {
      <p class="aide">{{ t('ecran.listes-d-attente.la-liste-d-attente-de-chaque-service') }}</p>
    } @else {
      <header class="ts-entete-page">
        <div class="ts-entete-page__titre">
          <h1>{{ t('ecran.listes-d-attente.listes-d-attente') }}</h1>
          <p class="ts-entete-page__precision">
            {{ t('ecran.listes-d-attente.la-liste-d-attente-de-chaque-service') }}
          </p>
        </div>
      </header>
    }

    <p class="ts-lecteur-ecran" role="status">{{ annonce() }}</p>

    <section class="ts-carte" aria-labelledby="titre-liste">
      <div class="ts-carte__entete">
        <h2 id="titre-liste">{{ t('ecran.listes-d-attente.liste-du-service') }}</h2>
      </div>
      <div class="ts-carte__corps">
        <div class="barre">
          <div class="champ">
            <label for="liste-service">{{ t('ecran.listes-d-attente.service') }}</label>
            <select id="liste-service" class="ts-champ__controle" name="service" [ngModel]="service()" (ngModelChange)="choisirLeService($event)">
              <option value="">{{ t('ecran.listes-d-attente.choisissez-un-service') }}</option>
              @for (valeur of services(); track valeur.id) {
                <option [value]="valeur.id">{{ valeur.libelle }}</option>
              }
            </select>
          </div>
        </div>
        @if (service()) {
          <p class="aide">{{ t('ecran.listes-d-attente.demande-s-en-attente', { total: total() }) }}</p>
          <ul class="liste" [attr.aria-label]="t('ecran.listes-d-attente.inscriptions-en-attente')">
            @for (inscription of inscriptions(); track inscription.identifiant; let rang = $index) {
              <li class="ligne">
                <div class="ligne__principal">
                  <p class="ligne__titre">
                    {{ rang + 1 }}.
                    <a [routerLink]="['/demandes', inscription.demande]">{{ inscription.nomUsager }}</a>
                  </p>
                  <p class="ligne__meta">
                    @if (inscription.urgente) {
                      <span class="signal">{{ t('ecran.listes-d-attente.urgente') }} </span>
                    }
                    {{ t('ecran.listes-d-attente.priorite-inscrite', { priorite: inscription.priorite.libelle, inscriteA: (inscription.inscriteA | date: 'shortDate'), inscritePar: inscription.inscritePar }) }} <span class="signal">{{ t('ecran.listes-d-attente.jour-s-d-attente', { joursDAttente: inscription.joursDAttente }) }}</span>
                    · {{ inscription.equipe.libelle }}
                  </p>
                  @if (historiqueDe(inscription.identifiant); as changements) {
                    <ul class="commentaires" [attr.aria-label]="t('ecran.listes-d-attente.historique-des-priorites', { nomUsager: inscription.nomUsager })">
                      @for (changement of changements; track $index) {
                        <li>
                          {{ t('ecran.listes-d-attente.par', { survenuA: (changement.survenuA | date: 'short'), avant: changement.avant ? changement.avant.libelle + ' → ' : (t('ecran.listes-d-attente.inscription') + ' '), apres: changement.apres.libelle, auteur: changement.auteur, motif: changement.motif ? ' : ' + changement.motif : '' }) }}
                        </li>
                      }
                    </ul>
                  }
                </div>
                <div class="actions">
                  <button type="button" class="ts-bouton" [attr.aria-expanded]="historiqueDe(inscription.identifiant) !== null"
                          [attr.aria-label]="t('ecran.listes-d-attente.historique-des-priorites', { nomUsager: inscription.nomUsager })" (click)="basculerLHistorique(inscription)">
                    {{ t('ecran.listes-d-attente.historique') }}
                  </button>
                  @if (peutGerer()) {
                    <button type="button" class="ts-bouton" [attr.aria-expanded]="estOuverte(inscription, 'priorite')"
                            [attr.aria-label]="t('ecran.listes-d-attente.changer-la-priorite', { nomUsager: inscription.nomUsager })" (click)="ouvrir(inscription, 'priorite')">
                      {{ t('ecran.listes-d-attente.changer-la-priorite-2') }}
                    </button>
                    <button type="button" class="ts-bouton" [attr.aria-expanded]="estOuverte(inscription, 'sortie')"
                            [attr.aria-label]="t('ecran.listes-d-attente.sortir-de-la-liste', { nomUsager: inscription.nomUsager })" (click)="ouvrir(inscription, 'sortie')">
                      {{ t('ecran.listes-d-attente.sortir-de-la-liste-2') }}
                    </button>
                  }
                </div>
                @if (estOuverte(inscription, 'priorite')) {
                  <form class="formulaire" (ngSubmit)="changerDePriorite(inscription)">
                    <div class="champ">
                      <label [for]="'priorite-' + inscription.identifiant">{{ t('ecran.listes-d-attente.nouvelle-priorite') }}</label>
                      <select [id]="'priorite-' + inscription.identifiant" class="ts-champ__controle" name="priorite" [(ngModel)]="priorite" required>
                        <option value="">—</option>
                        @for (valeur of priorites(); track valeur.id) {
                          <option [value]="valeur.id">{{ valeur.libelle }}</option>
                        }
                      </select>
                    </div>
                    <div class="champ">
                      <label [for]="'motif-priorite-' + inscription.identifiant">{{ t('ecran.listes-d-attente.motif') }}</label>
                      <input [id]="'motif-priorite-' + inscription.identifiant" class="ts-champ__controle" name="motif" maxlength="512" [(ngModel)]="motif" />
                    </div>
                    <div class="actions">
                      <button type="submit" class="ts-bouton ts-bouton--principal">{{ t('ecran.listes-d-attente.enregistrer-la-priorite') }}</button>
                      <button type="button" class="ts-bouton ts-bouton--discret" (click)="edition.set(null)">{{ t('ecran.listes-d-attente.annuler') }}</button>
                    </div>
                  </form>
                }
                @if (estOuverte(inscription, 'sortie')) {
                  <form class="formulaire" (ngSubmit)="sortir(inscription)">
                    <div class="champ">
                      <label [for]="'motif-sortie-' + inscription.identifiant">{{ t('ecran.listes-d-attente.motif-de-la-sortie') }}</label>
                      <input [id]="'motif-sortie-' + inscription.identifiant" class="ts-champ__controle" name="motif" maxlength="512" [(ngModel)]="motif" />
                    </div>
                    <div class="actions">
                      <button type="submit" class="ts-bouton ts-bouton--principal">{{ t('ecran.listes-d-attente.confirmer-la-sortie') }}</button>
                      <button type="button" class="ts-bouton ts-bouton--discret" (click)="edition.set(null)">{{ t('ecran.listes-d-attente.annuler') }}</button>
                    </div>
                  </form>
                }
              </li>
            } @empty {
              <li class="vide">{{ t('ecran.listes-d-attente.aucune-demande-n-attend-pour-ce-service') }}</li>
            }
          </ul>
          <ts-pagination [pagination]="pages" [objet]="t('ecran.listes-d-attente.inscriptions-en-attente')" />
        } @else {
          <p class="vide">{{ t('ecran.listes-d-attente.choisissez-un-service-pour-voir-sa-liste') }}</p>
        }
      </div>
    </section>
  `,
})
export class ListesDAttente {
  protected readonly t = libellesDeLEcran(LIBELLES_LISTES_D_ATTENTE);
  private readonly demandes = inject(ServiceDemandes);
  private readonly contexte = inject(ContexteUtilisateur);
  private readonly notifications = inject(Notifications);

  /** Vue de la page Demandes : le titre de page est celui de la page qui l'héberge. */
  readonly integree = input(false);

  protected readonly services = signal<readonly Choix[]>([]);
  protected readonly priorites = signal<readonly Choix[]>([]);
  protected readonly service = signal('');
  protected readonly inscriptions = signal<readonly Inscription[]>([]);
  protected readonly total = signal(0);
  protected readonly edition = signal<Edition | null>(null);
  protected readonly historiques = signal<Readonly<Record<string, readonly ChangementDePriorite[]>>>({});
  protected readonly annonce = signal('');
  private readonly dernierePage = signal<Page<Inscription>>(pageVide());
  /** Dix inscriptions par page, chacune demandée au serveur (ADR-0205). */
  protected readonly pages = new PaginationServeur(this.dernierePage.asReadonly(), (rang: number) => this.chargerLaListe(rang));

  protected priorite = '';
  protected motif = '';

  protected readonly peutGerer = computed(() =>
    this.contexte.possedeLaPermission('demandes.listes-d-attente.gerer', 'ROLE_TS_INTERVENANT', 'ROLE_TS_PILOTAGE'),
  );

  constructor() {
    void this.chargerLesListes();
  }

  protected estOuverte(inscription: Inscription, nature: Edition['nature']): boolean {
    const ouverte = this.edition();
    return ouverte !== null && ouverte.inscription === inscription.identifiant && ouverte.nature === nature;
  }

  protected historiqueDe(inscription: string): readonly ChangementDePriorite[] | null {
    return this.historiques()[inscription] ?? null;
  }

  protected ouvrir(inscription: Inscription, nature: Edition['nature']): void {
    this.priorite = '';
    this.motif = '';
    this.edition.set(this.estOuverte(inscription, nature) ? null : { inscription: inscription.identifiant, nature });
  }

  protected async choisirLeService(service: string): Promise<void> {
    this.service.set(service);
    this.historiques.set({});
    await this.chargerLaListe(0);
  }

  protected async basculerLHistorique(inscription: Inscription): Promise<void> {
    const { [inscription.identifiant]: ouvert, ...autres } = this.historiques();
    if (ouvert) {
      this.historiques.set(autres);
      return;
    }
    try {
      const changements = await this.demandes.historique(inscription.identifiant);
      this.historiques.set({ ...this.historiques(), [inscription.identifiant]: changements });
    } catch {
      // L'intercepteur a présenté la panne.
    }
  }

  protected async changerDePriorite(inscription: Inscription): Promise<void> {
    await this.agir(() => this.demandes.changerDePriorite(inscription.identifiant, this.priorite, this.motif),
      this.t('ecran.listes-d-attente.priorite-de-changee', { nomUsager: inscription.nomUsager }));
  }

  protected async sortir(inscription: Inscription): Promise<void> {
    await this.agir(() => this.demandes.sortir(inscription.identifiant, this.motif),
      this.t('ecran.listes-d-attente.inscription-de-sortie-de-la-liste-d-attente', { nomUsager: inscription.nomUsager }));
  }

  private async agir(action: () => Promise<unknown>, message: string): Promise<void> {
    try {
      await action();
      this.edition.set(null);
      this.historiques.set({});
      this.notifications.succes(message);
      this.annonce.set(message);
      await this.pages.relire();
    } catch {
      // Le refus du serveur — motif exigé, priorité désactivée — est affiché par l'intercepteur.
    }
  }

  private async chargerLesListes(): Promise<void> {
    try {
      const [services, priorites] = await Promise.all([
        this.demandes.options(SERVICE_OFFERT),
        this.demandes.options(PRIORITE),
      ]);
      this.services.set(services);
      this.priorites.set(priorites);
    } catch {
      this.services.set([]);
    }
  }

  private async chargerLaListe(rang: number): Promise<void> {
    if (!this.service()) {
      this.dernierePage.set(pageVide());
      this.inscriptions.set([]);
      return;
    }
    try {
      const page = await this.demandes.liste(this.service(), rang);
      this.dernierePage.set(page);
      this.inscriptions.set(page.elements);
      this.total.set(page.total);
    } catch {
      // L'intercepteur a présenté la panne; la page montrée reste.
    }
  }
}
