import { ChangeDetectionStrategy, Component, computed, inject, signal } from '@angular/core';
import { FormsModule } from '@angular/forms';

import { ContexteUtilisateur } from '../../noyau/contexte-utilisateur';
import { Notifications } from '../../noyau/notifications';
import { Choix } from '../organisation/service-organisation';
import { FormulaireDAbsence } from './formulaire-d-absence';
import { SemaineDeLIntervenant } from './semaine-de-l-intervenant';
import {
  Absence,
  CommandeDAbsence,
  Horaire,
  ServiceHoraires,
  decalerLaSemaine,
  plageEnClair,
} from './service-horaires';
import { STYLES_DES_HORAIRES } from './styles-horaires';

/**
 * Mon horaire (critère 5.1 du Devis, ADR-0033) : ma semaine jour par jour, mes absences — que je déclare
 * et annule moi-même —, mon horaire type et les exceptions prévues. Tout est en heures de l'établissement.
 */
@Component({
  selector: 'ts-mon-horaire',
  changeDetection: ChangeDetectionStrategy.OnPush,
  imports: [FormsModule, FormulaireDAbsence, SemaineDeLIntervenant],
  styles: [STYLES_DES_HORAIRES],
  template: `
    <header class="ts-entete-page">
      <div class="ts-entete-page__titre">
        <h1>Mon horaire</h1>
        <p class="ts-entete-page__precision">
          Votre semaine, vos absences et votre horaire type. Les heures sont celles de votre établissement
          @if (horaire(); as h) { ({{ h.fuseau }}) }.
        </p>
      </div>
    </header>

    <p class="ts-lecteur-ecran" role="status">{{ annonce() }}</p>

    @if (horaire(); as h) {
      <section class="ts-carte" aria-labelledby="titre-semaine">
        <div class="ts-carte__entete">
          <h2 id="titre-semaine">Semaine du {{ h.semaine }}</h2>
        </div>
        <div class="ts-carte__corps">
          <div class="barre">
            <button type="button" class="ts-bouton" (click)="changerDeSemaine(-1)">Semaine précédente</button>
            <button type="button" class="ts-bouton" (click)="changerDeSemaine(0)">Cette semaine</button>
            <button type="button" class="ts-bouton" (click)="changerDeSemaine(1)">Semaine suivante</button>
          </div>
          <p class="totaux">Heures prévues : {{ h.heuresPrevues }} · heures disponibles : {{ h.heuresDisponibles }}</p>
          <ts-semaine-de-l-intervenant [jours]="h.jours" libelle="Mes jours de la semaine" />
        </div>
      </section>

      <section class="ts-carte" aria-labelledby="titre-absences">
        <div class="ts-carte__entete">
          <h2 id="titre-absences">Mes absences</h2>
        </div>
        <div class="ts-carte__corps">
          @if (peutDeclarer()) {
            <div class="actions">
              <button type="button" class="ts-bouton ts-bouton--principal" [attr.aria-expanded]="declaration()"
                      (click)="declaration.set(!declaration())">
                Déclarer une absence
              </button>
            </div>
            @if (declaration()) {
              <ts-formulaire-d-absence [types]="types()" prefixe="mon-absence" (declaration)="declarer($event)"
                                       (abandon)="declaration.set(false)" />
            }
          }
          <ul class="liste" aria-label="Mes absences">
            @for (absence of h.absences; track absence.identifiant) {
              <li class="ligne">
                <div class="ligne__principal">
                  <p class="ligne__titre">{{ absence.type.libelle }}{{ absence.annulee ? ' — Annulée' : '' }}</p>
                  <p class="ligne__meta">{{ absence.periode }}{{ absence.motif ? ' · ' + absence.motif : '' }}</p>
                  @if (absence.annulee) {
                    <p class="ligne__meta">Motif de l'annulation : {{ absence.motifAnnulation }}</p>
                  }
                </div>
                @if (!absence.annulee && peutDeclarer()) {
                  <div class="actions">
                    <button type="button" class="ts-bouton" [attr.aria-expanded]="annulation() === absence.identifiant"
                            [attr.aria-label]="'Annuler l’absence ' + absence.type.libelle + ' ' + absence.periode"
                            (click)="ouvrirLAnnulation(absence)">
                      Annuler
                    </button>
                  </div>
                  @if (annulation() === absence.identifiant) {
                    <form class="formulaire" (ngSubmit)="annuler(absence)">
                      <div class="champ">
                        <label [for]="'motif-annulation-' + absence.identifiant">Motif de l'annulation</label>
                        <input [id]="'motif-annulation-' + absence.identifiant" class="ts-champ__controle" name="motif"
                               maxlength="512" [(ngModel)]="motif" />
                      </div>
                      <div class="actions">
                        <button type="submit" class="ts-bouton ts-bouton--principal">Confirmer l'annulation</button>
                        <button type="button" class="ts-bouton ts-bouton--discret" (click)="annulation.set(null)">Garder l'absence</button>
                      </div>
                    </form>
                  }
                }
              </li>
            } @empty {
              <li class="vide">Aucune absence depuis un mois ni à venir.</li>
            }
          </ul>
        </div>
      </section>

      <section class="ts-carte" aria-labelledby="titre-horaire-type">
        <div class="ts-carte__entete">
          <h2 id="titre-horaire-type">Mon horaire type</h2>
        </div>
        <div class="ts-carte__corps">
          @if (h.portDAttache; as port) {
            <p class="aide">Port d'attache : {{ port.libelle }} (territoire {{ port.codeTerritoire }})</p>
          }
          <ul class="liste" aria-label="Versions de mon horaire">
            @for (version of h.versions; track version.identifiant) {
              <li class="ligne">
                <div class="ligne__principal">
                  <p class="ligne__titre">Version {{ version.version }} — {{ version.libelleStatut }}, à compter du {{ version.dateEffet }}</p>
                  @for (quart of version.quarts; track $index) {
                    <p class="detail">{{ quart.libelleJour }} : {{ plage(quart.plage) }}</p>
                  } @empty {
                    <p class="detail">Aucun quart régulier.</p>
                  }
                  @if (version.secteurs.length > 0) {
                    <p class="ligne__meta">Secteurs desservis : {{ secteurs(version.secteurs) }}</p>
                  }
                </div>
              </li>
            } @empty {
              <li class="vide">Aucun horaire type n'a encore été fixé pour vous.</li>
            }
          </ul>
          @if (h.exceptions.length > 0) {
            <h3>Exceptions prévues</h3>
            <ul class="liste" aria-label="Exceptions à mon horaire">
              @for (exception of h.exceptions; track exception.identifiant) {
                <li class="ligne">
                  <div class="ligne__principal">
                    <p class="ligne__titre">{{ exception.date }}{{ exception.annulee ? ' — Annulée' : '' }}</p>
                    <p class="ligne__meta">{{ plages(exception.plages) }} · {{ exception.motif }}</p>
                  </div>
                </li>
              }
            </ul>
          }
        </div>
      </section>
    } @else {
      <p class="vide">Chargement de votre horaire…</p>
    }
  `,
})
export class MonHoraire {
  private readonly service = inject(ServiceHoraires);
  private readonly contexte = inject(ContexteUtilisateur);
  private readonly notifications = inject(Notifications);

  protected readonly horaire = signal<Horaire | null>(null);
  protected readonly types = signal<readonly Choix[]>([]);
  protected readonly declaration = signal(false);
  protected readonly annulation = signal<string | null>(null);
  protected readonly annonce = signal('');
  protected motif = '';
  protected readonly plage = plageEnClair;

  protected readonly peutDeclarer = computed(() =>
    this.contexte.possedeLaPermission('horaires.absences.declarer', 'ROLE_TS_INTERVENANT', 'ROLE_TS_PILOTAGE',
      'ROLE_TS_INSCRIPTION'),
  );

  constructor() {
    void this.charger();
    void this.chargerLesTypes();
  }

  protected plages(plages: Horaire['exceptions'][number]['plages']): string {
    return plages.length === 0 ? 'Jour non travaillé' : plages.map(plageEnClair).join(' ; ');
  }

  protected secteurs(secteurs: Horaire['versions'][number]['secteurs']): string {
    return secteurs.map((secteur) => secteur.libelle).join(', ');
  }

  protected async changerDeSemaine(decalage: number): Promise<void> {
    const courante = this.horaire();
    await this.charger(decalage === 0 || !courante ? undefined : decalerLaSemaine(courante.semaine, decalage));
  }

  protected ouvrirLAnnulation(absence: Absence): void {
    this.motif = '';
    this.annulation.set(this.annulation() === absence.identifiant ? null : absence.identifiant);
  }

  protected async declarer(commande: CommandeDAbsence): Promise<void> {
    try {
      await this.service.declarerMonAbsence(commande);
      this.declaration.set(false);
      this.annoncer('Absence déclarée.');
      await this.charger(this.horaire()?.semaine);
    } catch {
      // Le refus du serveur — période invalide, absence qui en chevauche une autre — est affiché par l'intercepteur.
    }
  }

  protected async annuler(absence: Absence): Promise<void> {
    try {
      await this.service.annulerUneAbsence(absence.identifiant, this.motif);
      this.annulation.set(null);
      this.annoncer(`Absence ${absence.type.libelle} annulée.`);
      await this.charger(this.horaire()?.semaine);
    } catch {
      // Motif manquant : affiché par l'intercepteur.
    }
  }

  private annoncer(message: string): void {
    this.notifications.succes(message);
    this.annonce.set(message);
  }

  private async charger(semaine?: string): Promise<void> {
    try {
      this.horaire.set(await this.service.monHoraire(semaine));
    } catch {
      // L'intercepteur a présenté la panne.
    }
  }

  private async chargerLesTypes(): Promise<void> {
    try {
      this.types.set(await this.service.typesDAbsence());
    } catch {
      this.types.set([]);
    }
  }
}
