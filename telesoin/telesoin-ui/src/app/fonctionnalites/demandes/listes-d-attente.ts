import { DatePipe } from '@angular/common';
import { ChangeDetectionStrategy, Component, computed, inject, signal } from '@angular/core';
import { FormsModule } from '@angular/forms';
import { RouterLink } from '@angular/router';

import { ContexteUtilisateur } from '../../noyau/contexte-utilisateur';
import { Notifications } from '../../noyau/notifications';
import { aUnePageSuivante, accumuler } from '../../partage/modeles-pagination';
import { Choix, SERVICE_OFFERT } from '../organisation/service-organisation';
import { ChangementDePriorite, Inscription, PRIORITE, ServiceDemandes } from './service-demandes';
import { STYLES_DES_DEMANDES } from './styles-demandes';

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
 */
@Component({
  selector: 'ts-listes-d-attente',
  changeDetection: ChangeDetectionStrategy.OnPush,
  imports: [DatePipe, FormsModule, RouterLink],
  styles: [STYLES_DES_DEMANDES],
  template: `
    <header class="ts-entete-page">
      <div class="ts-entete-page__titre">
        <h1>Listes d'attente</h1>
        <p class="ts-entete-page__precision">
          La liste d'attente de chaque service : les demandes inscrites, la plus prioritaire d'abord,
          puis la plus ancienne. Une demande s'inscrit depuis sa fiche, à l'écran Demandes.
        </p>
      </div>
    </header>

    <p class="ts-lecteur-ecran" role="status">{{ annonce() }}</p>

    <section class="ts-carte" aria-labelledby="titre-liste">
      <div class="ts-carte__entete">
        <h2 id="titre-liste">Liste du service</h2>
      </div>
      <div class="ts-carte__corps">
        <div class="barre">
          <div class="champ">
            <label for="liste-service">Service</label>
            <select id="liste-service" class="ts-champ__controle" name="service" [ngModel]="service()" (ngModelChange)="choisirLeService($event)">
              <option value="">— Choisissez un service —</option>
              @for (valeur of services(); track valeur.id) {
                <option [value]="valeur.id">{{ valeur.libelle }}</option>
              }
            </select>
          </div>
        </div>
        @if (service()) {
          <p class="aide">{{ total() }} demande(s) en attente.</p>
          <ul class="liste" aria-label="Inscriptions en attente">
            @for (inscription of inscriptions(); track inscription.identifiant; let rang = $index) {
              <li class="ligne">
                <div class="ligne__principal">
                  <p class="ligne__titre">
                    {{ rang + 1 }}.
                    <a [routerLink]="['/demandes', inscription.demande]">{{ inscription.nomUsager }}</a>
                  </p>
                  <p class="ligne__meta">
                    @if (inscription.urgente) {
                      <span class="signal">Urgente · </span>
                    }
                    Priorité {{ inscription.priorite.libelle }} · inscrite le {{ inscription.inscriteA | date: 'shortDate' }}
                    par {{ inscription.inscritePar }} · <span class="signal">{{ inscription.joursDAttente }} jour(s) d'attente</span>
                    · {{ inscription.equipe.libelle }}
                  </p>
                  @if (historiqueDe(inscription.identifiant); as changements) {
                    <ul class="commentaires" [attr.aria-label]="'Historique des priorités de ' + inscription.nomUsager">
                      @for (changement of changements; track $index) {
                        <li>
                          {{ changement.survenuA | date: 'short' }} — {{ changement.avant ? changement.avant.libelle + ' → ' : 'Inscription à ' }}{{ changement.apres.libelle }},
                          par {{ changement.auteur }}{{ changement.motif ? ' : ' + changement.motif : '' }}
                        </li>
                      }
                    </ul>
                  }
                </div>
                <div class="actions">
                  <button type="button" class="ts-bouton" [attr.aria-expanded]="historiqueDe(inscription.identifiant) !== null"
                          [attr.aria-label]="'Historique des priorités de ' + inscription.nomUsager" (click)="basculerLHistorique(inscription)">
                    Historique
                  </button>
                  @if (peutGerer()) {
                    <button type="button" class="ts-bouton" [attr.aria-expanded]="estOuverte(inscription, 'priorite')"
                            [attr.aria-label]="'Changer la priorité de ' + inscription.nomUsager" (click)="ouvrir(inscription, 'priorite')">
                      Changer la priorité
                    </button>
                    <button type="button" class="ts-bouton" [attr.aria-expanded]="estOuverte(inscription, 'sortie')"
                            [attr.aria-label]="'Sortir ' + inscription.nomUsager + ' de la liste'" (click)="ouvrir(inscription, 'sortie')">
                      Sortir de la liste
                    </button>
                  }
                </div>
                @if (estOuverte(inscription, 'priorite')) {
                  <form class="formulaire" (ngSubmit)="changerDePriorite(inscription)">
                    <div class="champ">
                      <label [for]="'priorite-' + inscription.identifiant">Nouvelle priorité</label>
                      <select [id]="'priorite-' + inscription.identifiant" class="ts-champ__controle" name="priorite" [(ngModel)]="priorite" required>
                        <option value="">—</option>
                        @for (valeur of priorites(); track valeur.id) {
                          <option [value]="valeur.id">{{ valeur.libelle }}</option>
                        }
                      </select>
                    </div>
                    <div class="champ">
                      <label [for]="'motif-priorite-' + inscription.identifiant">Motif</label>
                      <input [id]="'motif-priorite-' + inscription.identifiant" class="ts-champ__controle" name="motif" maxlength="512" [(ngModel)]="motif" />
                    </div>
                    <div class="actions">
                      <button type="submit" class="ts-bouton ts-bouton--principal">Enregistrer la priorité</button>
                      <button type="button" class="ts-bouton ts-bouton--discret" (click)="edition.set(null)">Annuler</button>
                    </div>
                  </form>
                }
                @if (estOuverte(inscription, 'sortie')) {
                  <form class="formulaire" (ngSubmit)="sortir(inscription)">
                    <div class="champ">
                      <label [for]="'motif-sortie-' + inscription.identifiant">Motif de la sortie</label>
                      <input [id]="'motif-sortie-' + inscription.identifiant" class="ts-champ__controle" name="motif" maxlength="512" [(ngModel)]="motif" />
                    </div>
                    <div class="actions">
                      <button type="submit" class="ts-bouton ts-bouton--principal">Confirmer la sortie</button>
                      <button type="button" class="ts-bouton ts-bouton--discret" (click)="edition.set(null)">Annuler</button>
                    </div>
                  </form>
                }
              </li>
            } @empty {
              <li class="vide">Aucune demande n'attend pour ce service.</li>
            }
          </ul>
          @if (reste()) {
            <button type="button" class="ts-bouton ts-bouton--discret" (click)="pageSuivante()">Afficher plus d'inscriptions</button>
          }
        } @else {
          <p class="vide">Choisissez un service pour voir sa liste d'attente.</p>
        }
      </div>
    </section>
  `,
})
export class ListesDAttente {
  private readonly demandes = inject(ServiceDemandes);
  private readonly contexte = inject(ContexteUtilisateur);
  private readonly notifications = inject(Notifications);

  protected readonly services = signal<readonly Choix[]>([]);
  protected readonly priorites = signal<readonly Choix[]>([]);
  protected readonly service = signal('');
  protected readonly inscriptions = signal<readonly Inscription[]>([]);
  protected readonly total = signal(0);
  protected readonly reste = signal(false);
  protected readonly edition = signal<Edition | null>(null);
  protected readonly historiques = signal<Readonly<Record<string, readonly ChangementDePriorite[]>>>({});
  protected readonly annonce = signal('');
  private page = 0;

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
    this.page = 0;
    this.historiques.set({});
    await this.chargerLaListe();
  }

  protected async pageSuivante(): Promise<void> {
    this.page += 1;
    await this.chargerLaListe();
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
      `Priorité de ${inscription.nomUsager} changée.`);
  }

  protected async sortir(inscription: Inscription): Promise<void> {
    await this.agir(() => this.demandes.sortir(inscription.identifiant, this.motif),
      `Inscription de ${inscription.nomUsager} sortie de la liste d'attente.`);
  }

  private async agir(action: () => Promise<unknown>, message: string): Promise<void> {
    try {
      await action();
      this.edition.set(null);
      this.historiques.set({});
      this.notifications.succes(message);
      this.annonce.set(message);
      this.page = 0;
      await this.chargerLaListe();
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

  private async chargerLaListe(): Promise<void> {
    if (!this.service()) {
      this.inscriptions.set([]);
      return;
    }
    try {
      const page = await this.demandes.liste(this.service(), this.page);
      this.inscriptions.set(accumuler(this.inscriptions(), page));
      this.total.set(page.total);
      this.reste.set(aUnePageSuivante(page));
    } catch {
      this.reste.set(false);
    }
  }
}
