import { ChangeDetectionStrategy, Component, inject, signal } from '@angular/core';
import { FormsModule } from '@angular/forms';

import { Notifications } from '../../noyau/notifications';
import { Choix, Territoire } from '../organisation/service-organisation';
import { FormulaireDAbsence } from './formulaire-d-absence';
import { SemaineDeLIntervenant } from './semaine-de-l-intervenant';
import {
  Absence,
  CommandeDAbsence,
  ExceptionDHoraire,
  Horaire,
  IntervenantGere,
  JOURS,
  SaisieDeQuart,
  ServiceHoraires,
  commandeDHoraire,
  decalerLaSemaine,
  plageEnClair,
} from './service-horaires';
import { STYLES_DES_HORAIRES } from './styles-horaires';
import { libellesDeLEcran } from '../../noyau/libelles';
import { LIBELLES_HORAIRES } from './libelles-horaires';
import { LIBELLES_SERVICE_HORAIRES } from './libelles-service-horaires';

/** Le formulaire ouvert : une seule à la fois, dans le flux de la page. */
type Edition = 'version' | 'exception' | 'absence' | null;

/** Ce que l'on annule, et de quel élément il s'agit. */
interface Annulation {
  readonly nature: 'exception' | 'absence';
  readonly identifiant: string;
}

/**
 * Gestion des horaires (critère 5.1 du Devis, ADR-0033) : pour un intervenant de ses équipes, fixer une
 * version datée de l'horaire type — quarts par jour, une pause, secteurs desservis —, prévoir une
 * exception ponctuelle, déclarer ou annuler une absence, et voir sa semaine. Aucune date d'effet passée :
 * le serveur refuse la rétroactivité et le dit.
 */
@Component({
  selector: 'ts-horaires',
  changeDetection: ChangeDetectionStrategy.OnPush,
  imports: [FormsModule, FormulaireDAbsence, SemaineDeLIntervenant],
  styles: [STYLES_DES_HORAIRES],
  template: `
    <header class="ts-entete-page">
      <div class="ts-entete-page__titre">
        <h1>{{ t('ecran.horaires.gestion-des-horaires') }}</h1>
        <p class="ts-entete-page__precision">
          {{ t('ecran.horaires.horaire-type-exceptions-et-absences') }}
        </p>
      </div>
    </header>

    <p class="ts-lecteur-ecran" role="status">{{ annonce() }}</p>

    <section class="ts-carte" aria-labelledby="titre-intervenant">
      <div class="ts-carte__entete">
        <h2 id="titre-intervenant">{{ t('ecran.horaires.intervenant') }}</h2>
      </div>
      <div class="ts-carte__corps">
        <div class="barre">
          <div class="champ">
            <label for="intervenant-gere">{{ t('ecran.horaires.intervenant') }}</label>
            <select id="intervenant-gere" class="ts-champ__controle" name="intervenant" [ngModel]="intervenant()"
                    (ngModelChange)="choisir($event)">
              <option value="">{{ t('ecran.horaires.choisissez-un-intervenant') }}</option>
              @for (candidat of intervenants(); track candidat.identifiant) {
                <option [value]="candidat.identifiant">{{ candidat.identifiant }}</option>
              }
            </select>
          </div>
        </div>
        @if (choisi(); as c) {
          <p class="aide">
            {{ t('ecran.horaires.equipes-port-d-attache', { equipes: c.equipes.length ? c.equipes.join(', ') : t('ecran.horaires.aucune'), codeTerritoire: c.portDAttache ? t('ecran.horaires.territoire', { portDAttache: c.portDAttache.libelle, codeTerritoire: c.portDAttache.codeTerritoire }) : t('ecran.horaires.aucun') }) }}
          </p>
        } @else {
          <p class="vide">{{ t('ecran.horaires.choisissez-un-intervenant-pour-gerer') }}</p>
        }
      </div>
    </section>

    @if (horaire(); as h) {
      <section class="ts-carte" aria-labelledby="titre-semaine-geree">
        <div class="ts-carte__entete">
          <h2 id="titre-semaine-geree">{{ t('ecran.horaires.semaine', { semaine: h.semaine }) }}</h2>
        </div>
        <div class="ts-carte__corps">
          <div class="barre">
            <button type="button" class="ts-bouton" (click)="changerDeSemaine(-1)">{{ t('ecran.horaires.semaine-precedente') }}</button>
            <button type="button" class="ts-bouton" (click)="changerDeSemaine(0)">{{ t('ecran.horaires.cette-semaine') }}</button>
            <button type="button" class="ts-bouton" (click)="changerDeSemaine(1)">{{ t('ecran.horaires.semaine-suivante') }}</button>
          </div>
          <p class="totaux">{{ t('ecran.horaires.heures-prevues-heures-disponibles', { heuresPrevues: h.heuresPrevues, heuresDisponibles: h.heuresDisponibles }) }}</p>
          <ts-semaine-de-l-intervenant [jours]="h.jours" [libelle]="t('ecran.horaires.semaine-2', { intervenant: h.intervenant })" />
        </div>
      </section>

      <section class="ts-carte" aria-labelledby="titre-gestes">
        <div class="ts-carte__entete">
          <h2 id="titre-gestes">{{ t('ecran.horaires.modifier') }}</h2>
        </div>
        <div class="ts-carte__corps">
          <div class="actions">
            <button type="button" class="ts-bouton ts-bouton--principal" [attr.aria-expanded]="edition() === 'version'"
                    (click)="ouvrir('version')">{{ t('ecran.horaires.nouvelle-version-de-l-horaire') }}</button>
            <button type="button" class="ts-bouton" [attr.aria-expanded]="edition() === 'exception'"
                    (click)="ouvrir('exception')">{{ t('ecran.horaires.prevoir-une-exception') }}</button>
            <button type="button" class="ts-bouton" [attr.aria-expanded]="edition() === 'absence'"
                    (click)="ouvrir('absence')">{{ t('ecran.horaires.declarer-une-absence') }}</button>
          </div>

          @if (edition() === 'version') {
            <form class="formulaire" (ngSubmit)="fixerLHoraire()" [attr.aria-label]="t('ecran.horaires.nouvelle-version-de-l-horaire')">
              <div class="champ">
                <label for="date-effet">{{ t('ecran.horaires.a-compter') }}</label>
                <input id="date-effet" class="ts-champ__controle" type="date" name="dateEffet" [(ngModel)]="dateEffet" required />
              </div>
              @for (quart of quarts(); track $index; let rang = $index) {
                <fieldset>
                  <legend>{{ t('ecran.horaires.quart', { rang: rang + 1 }) }}</legend>
                  <div class="ts-formulaire">
                    <div class="ts-champ">
                      <label class="ts-champ__intitule" [for]="'quart-jour-' + rang">{{ t('ecran.horaires.jour') }}</label>
                      <select [id]="'quart-jour-' + rang" class="ts-champ__controle" [name]="'jour' + rang" [(ngModel)]="quart.jour">
                        @for (jour of jours; track jour.code) {
                          <option [value]="jour.code">{{ jour.libelle }}</option>
                        }
                      </select>
                    </div>
                    <div class="ts-champ">
                      <label class="ts-champ__intitule" [for]="'quart-debut-' + rang">{{ t('ecran.horaires.debut') }}</label>
                      <input [id]="'quart-debut-' + rang" class="ts-champ__controle" type="time" [name]="'debut' + rang" [(ngModel)]="quart.debut" />
                    </div>
                    <div class="ts-champ">
                      <label class="ts-champ__intitule" [for]="'quart-fin-' + rang">{{ t('ecran.horaires.fin-plus-tot-que-le-debut-le-lendemain') }}</label>
                      <input [id]="'quart-fin-' + rang" class="ts-champ__controle" type="time" [name]="'fin' + rang" [(ngModel)]="quart.fin" />
                    </div>
                    <div class="ts-champ">
                      <label class="ts-champ__intitule" [for]="'quart-pause-debut-' + rang">{{ t('ecran.horaires.debut-de-la-pause') }}</label>
                      <input [id]="'quart-pause-debut-' + rang" class="ts-champ__controle" type="time" [name]="'debutPause' + rang" [(ngModel)]="quart.debutPause" />
                    </div>
                    <div class="ts-champ">
                      <label class="ts-champ__intitule" [for]="'quart-pause-fin-' + rang">{{ t('ecran.horaires.fin-de-la-pause') }}</label>
                      <input [id]="'quart-pause-fin-' + rang" class="ts-champ__controle" type="time" [name]="'finPause' + rang" [(ngModel)]="quart.finPause" />
                    </div>
                  </div>
                  <div class="actions">
                    <button type="button" class="ts-bouton ts-bouton--discret" (click)="retirerLeQuart(rang)">
                      {{ t('ecran.horaires.retirer-le-quart', { rang: rang + 1 }) }}
                    </button>
                  </div>
                </fieldset>
              }
              <div class="actions">
                <button type="button" class="ts-bouton" (click)="ajouterUnQuart()">{{ t('ecran.horaires.ajouter-un-quart') }}</button>
              </div>
              <fieldset>
                <legend>{{ t('ecran.horaires.secteurs-desservis') }}</legend>
                @for (secteur of secteurs(); track secteur.code) {
                  <label class="case">
                    <input type="checkbox" [name]="'secteur-' + secteur.code" [checked]="secteursChoisis().includes(secteur.code)"
                           (change)="basculerLeSecteur(secteur.code)" />
                    {{ secteur.libelle }}
                  </label>
                } @empty {
                  <p class="aide">{{ t('ecran.horaires.aucun-territoire-actif') }}</p>
                }
              </fieldset>
              <div class="actions">
                <button type="submit" class="ts-bouton ts-bouton--principal">{{ t('ecran.horaires.enregistrer-la-version') }}</button>
                <button type="button" class="ts-bouton ts-bouton--discret" (click)="edition.set(null)">{{ t('ecran.horaires.annuler') }}</button>
              </div>
            </form>
          }

          @if (edition() === 'exception') {
            <form class="formulaire" (ngSubmit)="prevoirUneException()" [attr.aria-label]="t('ecran.horaires.prevoir-une-exception')">
              <div class="ts-formulaire">
                <div class="ts-champ">
                  <label class="ts-champ__intitule" for="exception-date">{{ t('ecran.horaires.jour') }}</label>
                  <input id="exception-date" class="ts-champ__controle" type="date" name="date" [(ngModel)]="dateException" required />
                </div>
              </div>
              <label class="case">
                <input type="checkbox" name="nonTravaille" [(ngModel)]="nonTravaille" />
                {{ t('ecran.horaires.jour-non-travaille') }}
              </label>
              @if (!nonTravaille) {
                <div class="ts-formulaire">
                  <div class="ts-champ">
                    <label class="ts-champ__intitule" for="exception-debut">{{ t('ecran.horaires.debut') }}</label>
                    <input id="exception-debut" class="ts-champ__controle" type="time" name="debut" [(ngModel)]="debutException" />
                  </div>
                  <div class="ts-champ">
                    <label class="ts-champ__intitule" for="exception-fin">{{ t('ecran.horaires.fin') }}</label>
                    <input id="exception-fin" class="ts-champ__controle" type="time" name="fin" [(ngModel)]="finException" />
                  </div>
                </div>
              }
              <div class="champ">
                <label for="exception-motif">{{ t('ecran.horaires.motif') }}</label>
                <input id="exception-motif" class="ts-champ__controle" name="motif" maxlength="512" [(ngModel)]="motifException" />
              </div>
              <div class="actions">
                <button type="submit" class="ts-bouton ts-bouton--principal">{{ t('ecran.horaires.enregistrer-l-exception') }}</button>
                <button type="button" class="ts-bouton ts-bouton--discret" (click)="edition.set(null)">{{ t('ecran.horaires.annuler') }}</button>
              </div>
            </form>
          }

          @if (edition() === 'absence') {
            <ts-formulaire-d-absence [types]="types()" prefixe="absence-geree" (declaration)="declarer($event)"
                                     (abandon)="edition.set(null)" />
          }
        </div>
      </section>

      <section class="ts-carte" aria-labelledby="titre-versions">
        <div class="ts-carte__entete">
          <h2 id="titre-versions">{{ t('ecran.horaires.horaire-type') }}</h2>
        </div>
        <div class="ts-carte__corps">
          <ul class="liste" [attr.aria-label]="t('ecran.horaires.versions-de-l-horaire')">
            @for (version of h.versions; track version.identifiant) {
              <li class="ligne">
                <div class="ligne__principal">
                  <p class="ligne__titre">{{ t('ecran.horaires.version-a-compter', { version: version.version, libelleStatut: version.libelleStatut, dateEffet: version.dateEffet }) }}</p>
                  @for (quart of version.quarts; track $index) {
                    <p class="detail">{{ quart.libelleJour }} : {{ plage(quart.plage) }}</p>
                  } @empty {
                    <p class="detail">{{ t('ecran.horaires.aucun-quart-regulier') }}</p>
                  }
                  <p class="ligne__meta">
                    {{ t('ecran.horaires.secteurs-inscrite', { secteurs: version.secteurs.length ? nomsDesSecteurs(version.secteurs) : t('ecran.horaires.aucun'), auteur: version.auteur }) }}
                  </p>
                </div>
              </li>
            } @empty {
              <li class="vide">{{ t('ecran.horaires.aucun-horaire-type-n-est-fixe') }}</li>
            }
          </ul>
        </div>
      </section>

      <section class="ts-carte" aria-labelledby="titre-exceptions-absences">
        <div class="ts-carte__entete">
          <h2 id="titre-exceptions-absences">{{ t('ecran.horaires.exceptions-et-absences') }}</h2>
        </div>
        <div class="ts-carte__corps">
          <ul class="liste" [attr.aria-label]="t('ecran.horaires.exceptions')">
            @for (exception of h.exceptions; track exception.identifiant) {
              <li class="ligne">
                <div class="ligne__principal">
                  <p class="ligne__titre">{{ t(exception.annulee ? 'ecran.horaires.exception-du-annulee' : 'ecran.horaires.exception', { exception: exception.date }) }}</p>
                  <p class="ligne__meta">{{ plagesDeLException(exception) }} · {{ exception.motif }}</p>
                  @if (exception.annulee) {
                    <p class="ligne__meta">{{ t('ecran.horaires.motif-de-l-annulation', { motifAnnulation: exception.motifAnnulation }) }}</p>
                  }
                </div>
                @if (!exception.annulee) {
                  <div class="actions">
                    <button type="button" class="ts-bouton" [attr.aria-expanded]="estAnnulee('exception', exception.identifiant)"
                            [attr.aria-label]="t('ecran.horaires.annuler-l-exception', { exception: exception.date })"
                            (click)="ouvrirLAnnulation('exception', exception.identifiant)">{{ t('ecran.horaires.annuler') }}</button>
                  </div>
                  @if (estAnnulee('exception', exception.identifiant)) {
                    <form class="formulaire" (ngSubmit)="annulerLException(exception.identifiant)">
                      <div class="champ">
                        <label [for]="'motif-exception-' + exception.identifiant">{{ t('ecran.horaires.motif-de-l-annulation-2') }}</label>
                        <input [id]="'motif-exception-' + exception.identifiant" class="ts-champ__controle" name="motif" maxlength="512" [(ngModel)]="motif" />
                      </div>
                      <div class="actions">
                        <button type="submit" class="ts-bouton ts-bouton--principal">{{ t('ecran.horaires.confirmer-l-annulation') }}</button>
                        <button type="button" class="ts-bouton ts-bouton--discret" (click)="annulation.set(null)">{{ t('ecran.horaires.garder-l-exception') }}</button>
                      </div>
                    </form>
                  }
                }
              </li>
            } @empty {
              <li class="vide">{{ t('ecran.horaires.aucune-exception-depuis-un-mois-ni-a-venir') }}</li>
            }
          </ul>
          <ul class="liste" [attr.aria-label]="t('ecran.horaires.absences')">
            @for (absence of h.absences; track absence.identifiant) {
              <li class="ligne">
                <div class="ligne__principal">
                  <p class="ligne__titre">{{ absence.type.libelle }}{{ (absence.annulee ? ' ' + t('ecran.horaires.annulee') : '') }}</p>
                  <p class="ligne__meta">{{ t('ecran.horaires.declaree', { periode: absence.periode, declareePar: absence.declareePar, motif: absence.motif ? ' · ' + absence.motif : '' }) }}</p>
                  @if (absence.annulee) {
                    <p class="ligne__meta">{{ t('ecran.horaires.motif-de-l-annulation', { motifAnnulation: absence.motifAnnulation }) }}</p>
                  }
                </div>
                @if (!absence.annulee) {
                  <div class="actions">
                    <button type="button" class="ts-bouton" [attr.aria-expanded]="estAnnulee('absence', absence.identifiant)"
                            [attr.aria-label]="t('ecran.horaires.annuler-l-absence', { type: absence.type.libelle, periode: absence.periode })"
                            (click)="ouvrirLAnnulation('absence', absence.identifiant)">{{ t('ecran.horaires.annuler') }}</button>
                  </div>
                  @if (estAnnulee('absence', absence.identifiant)) {
                    <form class="formulaire" (ngSubmit)="annulerLAbsence(absence)">
                      <div class="champ">
                        <label [for]="'motif-absence-' + absence.identifiant">{{ t('ecran.horaires.motif-de-l-annulation-2') }}</label>
                        <input [id]="'motif-absence-' + absence.identifiant" class="ts-champ__controle" name="motif" maxlength="512" [(ngModel)]="motif" />
                      </div>
                      <div class="actions">
                        <button type="submit" class="ts-bouton ts-bouton--principal">{{ t('ecran.horaires.confirmer-l-annulation') }}</button>
                        <button type="button" class="ts-bouton ts-bouton--discret" (click)="annulation.set(null)">{{ t('ecran.horaires.garder-l-absence') }}</button>
                      </div>
                    </form>
                  }
                }
              </li>
            } @empty {
              <li class="vide">{{ t('ecran.horaires.aucune-absence-depuis-un-mois-ni-a-venir') }}</li>
            }
          </ul>
        </div>
      </section>
    }
  `,
})
export class Horaires {
  protected readonly t = libellesDeLEcran({ ...LIBELLES_HORAIRES, ...LIBELLES_SERVICE_HORAIRES });
  private readonly service = inject(ServiceHoraires);
  private readonly notifications = inject(Notifications);

  protected readonly jours = JOURS(this.t);
  protected readonly plage = plageEnClair;
  protected readonly intervenants = signal<readonly IntervenantGere[]>([]);
  protected readonly intervenant = signal('');
  protected readonly choisi = signal<IntervenantGere | null>(null);
  protected readonly horaire = signal<Horaire | null>(null);
  protected readonly types = signal<readonly Choix[]>([]);
  protected readonly secteurs = signal<readonly Territoire[]>([]);
  protected readonly edition = signal<Edition>(null);
  protected readonly annulation = signal<Annulation | null>(null);
  protected readonly quarts = signal<SaisieDeQuart[]>([]);
  protected readonly secteursChoisis = signal<readonly string[]>([]);
  protected readonly annonce = signal('');

  protected dateEffet = '';
  protected dateException = '';
  protected nonTravaille = true;
  protected debutException = '';
  protected finException = '';
  protected motifException = '';
  protected motif = '';

  constructor() {
    void this.chargerLesListes();
  }

  protected async choisir(intervenant: string): Promise<void> {
    this.intervenant.set(intervenant);
    this.choisi.set(this.intervenants().find((candidat) => candidat.identifiant === intervenant) ?? null);
    this.edition.set(null);
    await this.charger();
  }

  protected async changerDeSemaine(decalage: number): Promise<void> {
    const courant = this.horaire();
    await this.charger(decalage === 0 || !courant ? undefined : decalerLaSemaine(courant.semaine, decalage));
  }

  protected ouvrir(edition: Exclude<Edition, null>): void {
    if (this.edition() === edition) {
      this.edition.set(null);
      return;
    }
    if (edition === 'version') {
      const enVigueur = this.horaire()?.versions.find((version) => version.statut === 'EN_VIGUEUR');
      this.quarts.set(
        (enVigueur?.quarts ?? []).map((quart) => ({
          jour: quart.jour,
          debut: quart.plage.debut,
          fin: quart.plage.fin,
          debutPause: quart.plage.pauses[0]?.debut ?? '',
          finPause: quart.plage.pauses[0]?.fin ?? '',
        })),
      );
      this.secteursChoisis.set((enVigueur?.secteurs ?? []).map((secteur) => secteur.code));
      this.dateEffet = '';
    }
    this.edition.set(edition);
  }

  protected ajouterUnQuart(): void {
    this.quarts.set([...this.quarts(), { jour: 'MONDAY', debut: '08:00', fin: '16:00', debutPause: '', finPause: '' }]);
  }

  protected retirerLeQuart(rang: number): void {
    this.quarts.set(this.quarts().filter((_, indice) => indice !== rang));
  }

  protected basculerLeSecteur(code: string): void {
    const choisis = this.secteursChoisis();
    this.secteursChoisis.set(choisis.includes(code) ? choisis.filter((choisi) => choisi !== code) : [...choisis, code]);
  }

  protected nomsDesSecteurs(secteurs: Horaire['versions'][number]['secteurs']): string {
    return secteurs.map((secteur) => secteur.libelle).join(', ');
  }

  protected plagesDeLException(exception: ExceptionDHoraire): string {
    return exception.plages.length === 0 ? this.t('ecran.horaires.jour-non-travaille') : exception.plages.map(plageEnClair).join(' ; ');
  }

  protected estAnnulee(nature: Annulation['nature'], identifiant: string): boolean {
    const ouverte = this.annulation();
    return ouverte !== null && ouverte.nature === nature && ouverte.identifiant === identifiant;
  }

  protected ouvrirLAnnulation(nature: Annulation['nature'], identifiant: string): void {
    this.motif = '';
    this.annulation.set(this.estAnnulee(nature, identifiant) ? null : { nature, identifiant });
  }

  protected async fixerLHoraire(): Promise<void> {
    await this.agir(
      () => this.service.fixerLHoraire(this.intervenant(),
        commandeDHoraire(this.dateEffet, this.quarts(), this.secteursChoisis())),
      this.t('ecran.horaires.nouvelle-version-de-l-horaire-de-enregistree', { intervenant: this.intervenant() }),
    );
  }

  protected async prevoirUneException(): Promise<void> {
    const plages = this.nonTravaille ? [] : [{ debut: this.debutException, fin: this.finException }];
    await this.agir(
      () => this.service.prevoirUneException(this.intervenant(), this.dateException, plages, this.motifException),
      this.t('ecran.horaires.exception-du-enregistree', { dateException: this.dateException }),
    );
  }

  protected async declarer(commande: CommandeDAbsence): Promise<void> {
    await this.agir(() => this.service.declarer(this.intervenant(), commande), this.t('ecran.horaires.absence-declaree'));
  }

  protected async annulerLException(identifiant: string): Promise<void> {
    await this.agir(() => this.service.annulerUneException(identifiant, this.motif), this.t('ecran.horaires.exception-annulee'));
  }

  protected async annulerLAbsence(absence: Absence): Promise<void> {
    await this.agir(() => this.service.annulerUneAbsence(absence.identifiant, this.motif),
      this.t('ecran.horaires.absence-annulee', { type: absence.type.libelle }));
  }

  private async agir(action: () => Promise<unknown>, message: string): Promise<void> {
    try {
      await action();
      this.edition.set(null);
      this.annulation.set(null);
      this.notifications.succes(message);
      this.annonce.set(message);
      await this.charger(this.horaire()?.semaine);
    } catch {
      // Le refus du serveur — rétroactivité, chevauchement, motif manquant — est affiché par l'intercepteur.
    }
  }

  private async charger(semaine?: string): Promise<void> {
    if (!this.intervenant()) {
      this.horaire.set(null);
      return;
    }
    try {
      this.horaire.set(await this.service.horaire(this.intervenant(), semaine));
    } catch {
      this.horaire.set(null);
    }
  }

  private async chargerLesListes(): Promise<void> {
    try {
      const [intervenants, types, secteurs] = await Promise.all([
        this.service.intervenants(),
        this.service.typesDAbsence(),
        this.service.secteurs(),
      ]);
      this.intervenants.set(intervenants);
      this.types.set(types);
      this.secteurs.set(secteurs);
    } catch {
      this.intervenants.set([]);
    }
  }
}
