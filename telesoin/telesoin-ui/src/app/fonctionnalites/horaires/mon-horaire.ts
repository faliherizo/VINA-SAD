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
import { libellesDeLEcran } from '../../noyau/libelles';
import { LIBELLES_MON_HORAIRE } from './libelles-mon-horaire';

/**
 * Mon horaire (critère 5.1 du Devis, ADR-0033) : ma semaine jour par jour, mes absences — que je déclare
 * et annule moi-même —, mon horaire type et les exceptions prévues. Tout est en heures de l'établissement.
 */
@Component({
  selector: 'ts-mon-horaire',
  changeDetection: ChangeDetectionStrategy.OnPush,
  imports: [FormsModule, FormulaireDAbsence, SemaineDeLIntervenant],
  styles: [
    STYLES_DES_HORAIRES,
    /* La commande « Déclarer une absence » touchait la liste qui la suit : la barre d'actions, placée seule en
       tête du corps de carte, n'avait aucun écart avec le bloc suivant. */
    '.ts-carte__corps > .actions { margin-bottom: var(--ts-espace-4); }',
  ],
  template: `
    <header class="ts-entete-page">
      <div class="ts-entete-page__titre">
        <h1>{{ t('ecran.mon-horaire.mon-horaire') }}</h1>
        <p class="ts-entete-page__precision">
          {{ t('ecran.mon-horaire.votre-semaine-vos-absences-et-votre-horaire') }}
          @if (horaire(); as h) { ({{ h.fuseau }}) }.
        </p>
      </div>
    </header>

    <p class="ts-lecteur-ecran" role="status">{{ annonce() }}</p>

    @if (horaire(); as h) {
      <section class="ts-carte" aria-labelledby="titre-semaine">
        <div class="ts-carte__entete">
          <h2 id="titre-semaine">{{ t('ecran.mon-horaire.semaine', { semaine: h.semaine }) }}</h2>
        </div>
        <div class="ts-carte__corps">
          <div class="barre">
            <button type="button" class="ts-bouton" (click)="changerDeSemaine(-1)">{{ t('ecran.mon-horaire.semaine-precedente') }}</button>
            <button type="button" class="ts-bouton" (click)="changerDeSemaine(0)">{{ t('ecran.mon-horaire.cette-semaine') }}</button>
            <button type="button" class="ts-bouton" (click)="changerDeSemaine(1)">{{ t('ecran.mon-horaire.semaine-suivante') }}</button>
          </div>
          <p class="totaux">{{ t('ecran.mon-horaire.heures-prevues-heures-disponibles', { heuresPrevues: h.heuresPrevues, heuresDisponibles: h.heuresDisponibles }) }}</p>
          <ts-semaine-de-l-intervenant [jours]="h.jours" [libelle]="t('ecran.mon-horaire.mes-jours-de-la-semaine')" />
        </div>
      </section>

      <section class="ts-carte" aria-labelledby="titre-absences">
        <div class="ts-carte__entete">
          <h2 id="titre-absences">{{ t('ecran.mon-horaire.mes-absences') }}</h2>
        </div>
        <div class="ts-carte__corps">
          @if (peutDeclarer()) {
            <div class="actions">
              <button type="button" class="ts-bouton ts-bouton--principal" [attr.aria-expanded]="declaration()"
                      (click)="declaration.set(!declaration())">
                {{ t('ecran.mon-horaire.declarer-une-absence') }}
              </button>
            </div>
            @if (declaration()) {
              <ts-formulaire-d-absence [types]="types()" prefixe="mon-absence" (declaration)="declarer($event)"
                                       (abandon)="declaration.set(false)" />
            }
          }
          <ul class="liste" [attr.aria-label]="t('ecran.mon-horaire.mes-absences')">
            @for (absence of h.absences; track absence.identifiant) {
              <li class="ligne">
                <div class="ligne__principal">
                  <p class="ligne__titre">{{ absence.type.libelle }}{{ (absence.annulee ? ' ' + t('ecran.mon-horaire.annulee') : '') }}</p>
                  <p class="ligne__meta">{{ absence.periode }}{{ absence.motif ? ' · ' + absence.motif : '' }}</p>
                  @if (absence.annulee) {
                    <p class="ligne__meta">{{ t('ecran.mon-horaire.motif-de-l-annulation', { motifAnnulation: absence.motifAnnulation }) }}</p>
                  }
                </div>
                @if (!absence.annulee && peutDeclarer()) {
                  <div class="actions">
                    <button type="button" class="ts-bouton" [attr.aria-expanded]="annulation() === absence.identifiant"
                            [attr.aria-label]="t('ecran.mon-horaire.annuler-l-absence', { type: absence.type.libelle, periode: absence.periode })"
                            (click)="ouvrirLAnnulation(absence)">
                      {{ t('ecran.mon-horaire.annuler') }}
                    </button>
                  </div>
                  @if (annulation() === absence.identifiant) {
                    <form class="formulaire" (ngSubmit)="annuler(absence)">
                      <div class="champ">
                        <label [for]="'motif-annulation-' + absence.identifiant">{{ t('ecran.mon-horaire.motif-de-l-annulation-2') }}</label>
                        <input [id]="'motif-annulation-' + absence.identifiant" class="ts-champ__controle" name="motif"
                               maxlength="512" [(ngModel)]="motif" />
                      </div>
                      <div class="actions">
                        <button type="submit" class="ts-bouton ts-bouton--principal">{{ t('ecran.mon-horaire.confirmer-l-annulation') }}</button>
                        <button type="button" class="ts-bouton ts-bouton--discret" (click)="annulation.set(null)">{{ t('ecran.mon-horaire.garder-l-absence') }}</button>
                      </div>
                    </form>
                  }
                }
              </li>
            } @empty {
              <li class="vide">{{ t('ecran.mon-horaire.aucune-absence-depuis-un-mois-ni-a-venir') }}</li>
            }
          </ul>
        </div>
      </section>

      <section class="ts-carte" aria-labelledby="titre-horaire-type">
        <div class="ts-carte__entete">
          <h2 id="titre-horaire-type">{{ t('ecran.mon-horaire.mon-horaire-type') }}</h2>
        </div>
        <div class="ts-carte__corps">
          @if (h.portDAttache; as port) {
            <p class="aide">{{ t('ecran.mon-horaire.port-d-attache-territoire', { port: port.libelle, codeTerritoire: port.codeTerritoire }) }}</p>
          }
          <ul class="liste" [attr.aria-label]="t('ecran.mon-horaire.versions-de-mon-horaire')">
            @for (version of h.versions; track version.identifiant) {
              <li class="ligne">
                <div class="ligne__principal">
                  <p class="ligne__titre">{{ t('ecran.mon-horaire.version-a-compter', { version: version.version, libelleStatut: version.libelleStatut, dateEffet: version.dateEffet }) }}</p>
                  @for (quart of version.quarts; track $index) {
                    <p class="detail">{{ quart.libelleJour }} : {{ plage(quart.plage) }}</p>
                  } @empty {
                    <p class="detail">{{ t('ecran.mon-horaire.aucun-quart-regulier') }}</p>
                  }
                  @if (version.secteurs.length > 0) {
                    <p class="ligne__meta">{{ t('ecran.mon-horaire.secteurs-desservis', { secteurs: secteurs(version.secteurs) }) }}</p>
                  }
                </div>
              </li>
            } @empty {
              <li class="vide">{{ t('ecran.mon-horaire.aucun-horaire-type-n-a-encore-ete-fixe') }}</li>
            }
          </ul>
          @if (h.exceptions.length > 0) {
            <h3>{{ t('ecran.mon-horaire.exceptions-prevues') }}</h3>
            <ul class="liste" [attr.aria-label]="t('ecran.mon-horaire.exceptions-a-mon-horaire')">
              @for (exception of h.exceptions; track exception.identifiant) {
                <li class="ligne">
                  <div class="ligne__principal">
                    <p class="ligne__titre">{{ exception.date }}{{ (exception.annulee ? ' ' + t('ecran.mon-horaire.annulee') : '') }}</p>
                    <p class="ligne__meta">{{ plages(exception.plages) }} · {{ exception.motif }}</p>
                  </div>
                </li>
              }
            </ul>
          }
        </div>
      </section>
    } @else {
      <p class="vide">{{ t('ecran.mon-horaire.chargement-de-votre-horaire') }}</p>
    }
  `,
})
export class MonHoraire {
  protected readonly t = libellesDeLEcran(LIBELLES_MON_HORAIRE);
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
    return plages.length === 0 ? this.t('ecran.mon-horaire.jour-non-travaille') : plages.map(plageEnClair).join(' ; ');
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
      this.annoncer(this.t('ecran.mon-horaire.absence-declaree'));
      await this.charger(this.horaire()?.semaine);
    } catch {
      // Le refus du serveur — période invalide, absence qui en chevauche une autre — est affiché par l'intercepteur.
    }
  }

  protected async annuler(absence: Absence): Promise<void> {
    try {
      await this.service.annulerUneAbsence(absence.identifiant, this.motif);
      this.annulation.set(null);
      this.annoncer(this.t('ecran.mon-horaire.absence-annulee', { type: absence.type.libelle }));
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
