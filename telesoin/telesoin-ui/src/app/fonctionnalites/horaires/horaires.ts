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
        <h1>Gestion des horaires</h1>
        <p class="ts-entete-page__precision">
          Horaire type, exceptions et absences des intervenants de vos équipes, en heures de l'établissement.
        </p>
      </div>
    </header>

    <p class="ts-lecteur-ecran" role="status">{{ annonce() }}</p>

    <section class="ts-carte" aria-labelledby="titre-intervenant">
      <div class="ts-carte__entete">
        <h2 id="titre-intervenant">Intervenant</h2>
      </div>
      <div class="ts-carte__corps">
        <div class="barre">
          <div class="champ">
            <label for="intervenant-gere">Intervenant</label>
            <select id="intervenant-gere" class="ts-champ__controle" name="intervenant" [ngModel]="intervenant()"
                    (ngModelChange)="choisir($event)">
              <option value="">— Choisissez un intervenant —</option>
              @for (candidat of intervenants(); track candidat.identifiant) {
                <option [value]="candidat.identifiant">{{ candidat.identifiant }}</option>
              }
            </select>
          </div>
        </div>
        @if (choisi(); as c) {
          <p class="aide">
            Équipes : {{ c.equipes.length ? c.equipes.join(', ') : 'aucune' }} · port d'attache :
            {{ c.portDAttache ? c.portDAttache.libelle + ' (territoire ' + c.portDAttache.codeTerritoire + ')' : 'aucun' }}
          </p>
        } @else {
          <p class="vide">Choisissez un intervenant pour gérer son horaire.</p>
        }
      </div>
    </section>

    @if (horaire(); as h) {
      <section class="ts-carte" aria-labelledby="titre-semaine-geree">
        <div class="ts-carte__entete">
          <h2 id="titre-semaine-geree">Semaine du {{ h.semaine }}</h2>
        </div>
        <div class="ts-carte__corps">
          <div class="barre">
            <button type="button" class="ts-bouton" (click)="changerDeSemaine(-1)">Semaine précédente</button>
            <button type="button" class="ts-bouton" (click)="changerDeSemaine(0)">Cette semaine</button>
            <button type="button" class="ts-bouton" (click)="changerDeSemaine(1)">Semaine suivante</button>
          </div>
          <p class="totaux">Heures prévues : {{ h.heuresPrevues }} · heures disponibles : {{ h.heuresDisponibles }}</p>
          <ts-semaine-de-l-intervenant [jours]="h.jours" [libelle]="'Semaine de ' + h.intervenant" />
        </div>
      </section>

      <section class="ts-carte" aria-labelledby="titre-gestes">
        <div class="ts-carte__entete">
          <h2 id="titre-gestes">Modifier</h2>
        </div>
        <div class="ts-carte__corps">
          <div class="actions">
            <button type="button" class="ts-bouton ts-bouton--principal" [attr.aria-expanded]="edition() === 'version'"
                    (click)="ouvrir('version')">Nouvelle version de l'horaire</button>
            <button type="button" class="ts-bouton" [attr.aria-expanded]="edition() === 'exception'"
                    (click)="ouvrir('exception')">Prévoir une exception</button>
            <button type="button" class="ts-bouton" [attr.aria-expanded]="edition() === 'absence'"
                    (click)="ouvrir('absence')">Déclarer une absence</button>
          </div>

          @if (edition() === 'version') {
            <form class="formulaire" (ngSubmit)="fixerLHoraire()" aria-label="Nouvelle version de l'horaire">
              <div class="champ">
                <label for="date-effet">À compter du</label>
                <input id="date-effet" class="ts-champ__controle" type="date" name="dateEffet" [(ngModel)]="dateEffet" required />
              </div>
              @for (quart of quarts(); track $index; let rang = $index) {
                <fieldset>
                  <legend>Quart {{ rang + 1 }}</legend>
                  <div class="grille">
                    <div class="champ">
                      <label [for]="'quart-jour-' + rang">Jour</label>
                      <select [id]="'quart-jour-' + rang" class="ts-champ__controle" [name]="'jour' + rang" [(ngModel)]="quart.jour">
                        @for (jour of jours; track jour.code) {
                          <option [value]="jour.code">{{ jour.libelle }}</option>
                        }
                      </select>
                    </div>
                    <div class="champ">
                      <label [for]="'quart-debut-' + rang">Début</label>
                      <input [id]="'quart-debut-' + rang" class="ts-champ__controle" type="time" [name]="'debut' + rang" [(ngModel)]="quart.debut" />
                    </div>
                    <div class="champ">
                      <label [for]="'quart-fin-' + rang">Fin (plus tôt que le début : le lendemain)</label>
                      <input [id]="'quart-fin-' + rang" class="ts-champ__controle" type="time" [name]="'fin' + rang" [(ngModel)]="quart.fin" />
                    </div>
                    <div class="champ">
                      <label [for]="'quart-pause-debut-' + rang">Début de la pause</label>
                      <input [id]="'quart-pause-debut-' + rang" class="ts-champ__controle" type="time" [name]="'debutPause' + rang" [(ngModel)]="quart.debutPause" />
                    </div>
                    <div class="champ">
                      <label [for]="'quart-pause-fin-' + rang">Fin de la pause</label>
                      <input [id]="'quart-pause-fin-' + rang" class="ts-champ__controle" type="time" [name]="'finPause' + rang" [(ngModel)]="quart.finPause" />
                    </div>
                  </div>
                  <div class="actions">
                    <button type="button" class="ts-bouton ts-bouton--discret" (click)="retirerLeQuart(rang)">
                      Retirer le quart {{ rang + 1 }}
                    </button>
                  </div>
                </fieldset>
              }
              <div class="actions">
                <button type="button" class="ts-bouton" (click)="ajouterUnQuart()">Ajouter un quart</button>
              </div>
              <fieldset>
                <legend>Secteurs desservis</legend>
                @for (secteur of secteurs(); track secteur.code) {
                  <label class="case">
                    <input type="checkbox" [name]="'secteur-' + secteur.code" [checked]="secteursChoisis().includes(secteur.code)"
                           (change)="basculerLeSecteur(secteur.code)" />
                    {{ secteur.libelle }}
                  </label>
                } @empty {
                  <p class="aide">Aucun territoire actif.</p>
                }
              </fieldset>
              <div class="actions">
                <button type="submit" class="ts-bouton ts-bouton--principal">Enregistrer la version</button>
                <button type="button" class="ts-bouton ts-bouton--discret" (click)="edition.set(null)">Annuler</button>
              </div>
            </form>
          }

          @if (edition() === 'exception') {
            <form class="formulaire" (ngSubmit)="prevoirUneException()" aria-label="Prévoir une exception">
              <div class="grille">
                <div class="champ">
                  <label for="exception-date">Jour</label>
                  <input id="exception-date" class="ts-champ__controle" type="date" name="date" [(ngModel)]="dateException" required />
                </div>
              </div>
              <label class="case">
                <input type="checkbox" name="nonTravaille" [(ngModel)]="nonTravaille" />
                Jour non travaillé
              </label>
              @if (!nonTravaille) {
                <div class="grille">
                  <div class="champ">
                    <label for="exception-debut">Début</label>
                    <input id="exception-debut" class="ts-champ__controle" type="time" name="debut" [(ngModel)]="debutException" />
                  </div>
                  <div class="champ">
                    <label for="exception-fin">Fin</label>
                    <input id="exception-fin" class="ts-champ__controle" type="time" name="fin" [(ngModel)]="finException" />
                  </div>
                </div>
              }
              <div class="champ">
                <label for="exception-motif">Motif</label>
                <input id="exception-motif" class="ts-champ__controle" name="motif" maxlength="512" [(ngModel)]="motifException" />
              </div>
              <div class="actions">
                <button type="submit" class="ts-bouton ts-bouton--principal">Enregistrer l'exception</button>
                <button type="button" class="ts-bouton ts-bouton--discret" (click)="edition.set(null)">Annuler</button>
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
          <h2 id="titre-versions">Horaire type</h2>
        </div>
        <div class="ts-carte__corps">
          <ul class="liste" aria-label="Versions de l'horaire">
            @for (version of h.versions; track version.identifiant) {
              <li class="ligne">
                <div class="ligne__principal">
                  <p class="ligne__titre">Version {{ version.version }} — {{ version.libelleStatut }}, à compter du {{ version.dateEffet }}</p>
                  @for (quart of version.quarts; track $index) {
                    <p class="detail">{{ quart.libelleJour }} : {{ plage(quart.plage) }}</p>
                  } @empty {
                    <p class="detail">Aucun quart régulier.</p>
                  }
                  <p class="ligne__meta">
                    Secteurs : {{ version.secteurs.length ? nomsDesSecteurs(version.secteurs) : 'aucun' }} · inscrite par {{ version.auteur }}
                  </p>
                </div>
              </li>
            } @empty {
              <li class="vide">Aucun horaire type n'est fixé.</li>
            }
          </ul>
        </div>
      </section>

      <section class="ts-carte" aria-labelledby="titre-exceptions-absences">
        <div class="ts-carte__entete">
          <h2 id="titre-exceptions-absences">Exceptions et absences</h2>
        </div>
        <div class="ts-carte__corps">
          <ul class="liste" aria-label="Exceptions">
            @for (exception of h.exceptions; track exception.identifiant) {
              <li class="ligne">
                <div class="ligne__principal">
                  <p class="ligne__titre">Exception du {{ exception.date }}{{ exception.annulee ? ' — Annulée' : '' }}</p>
                  <p class="ligne__meta">{{ plagesDeLException(exception) }} · {{ exception.motif }}</p>
                  @if (exception.annulee) {
                    <p class="ligne__meta">Motif de l'annulation : {{ exception.motifAnnulation }}</p>
                  }
                </div>
                @if (!exception.annulee) {
                  <div class="actions">
                    <button type="button" class="ts-bouton" [attr.aria-expanded]="estAnnulee('exception', exception.identifiant)"
                            [attr.aria-label]="'Annuler l’exception du ' + exception.date"
                            (click)="ouvrirLAnnulation('exception', exception.identifiant)">Annuler</button>
                  </div>
                  @if (estAnnulee('exception', exception.identifiant)) {
                    <form class="formulaire" (ngSubmit)="annulerLException(exception.identifiant)">
                      <div class="champ">
                        <label [for]="'motif-exception-' + exception.identifiant">Motif de l'annulation</label>
                        <input [id]="'motif-exception-' + exception.identifiant" class="ts-champ__controle" name="motif" maxlength="512" [(ngModel)]="motif" />
                      </div>
                      <div class="actions">
                        <button type="submit" class="ts-bouton ts-bouton--principal">Confirmer l'annulation</button>
                        <button type="button" class="ts-bouton ts-bouton--discret" (click)="annulation.set(null)">Garder l'exception</button>
                      </div>
                    </form>
                  }
                }
              </li>
            } @empty {
              <li class="vide">Aucune exception depuis un mois ni à venir.</li>
            }
          </ul>
          <ul class="liste" aria-label="Absences">
            @for (absence of h.absences; track absence.identifiant) {
              <li class="ligne">
                <div class="ligne__principal">
                  <p class="ligne__titre">{{ absence.type.libelle }}{{ absence.annulee ? ' — Annulée' : '' }}</p>
                  <p class="ligne__meta">{{ absence.periode }} · déclarée par {{ absence.declareePar }}{{ absence.motif ? ' · ' + absence.motif : '' }}</p>
                  @if (absence.annulee) {
                    <p class="ligne__meta">Motif de l'annulation : {{ absence.motifAnnulation }}</p>
                  }
                </div>
                @if (!absence.annulee) {
                  <div class="actions">
                    <button type="button" class="ts-bouton" [attr.aria-expanded]="estAnnulee('absence', absence.identifiant)"
                            [attr.aria-label]="'Annuler l’absence ' + absence.type.libelle + ' ' + absence.periode"
                            (click)="ouvrirLAnnulation('absence', absence.identifiant)">Annuler</button>
                  </div>
                  @if (estAnnulee('absence', absence.identifiant)) {
                    <form class="formulaire" (ngSubmit)="annulerLAbsence(absence)">
                      <div class="champ">
                        <label [for]="'motif-absence-' + absence.identifiant">Motif de l'annulation</label>
                        <input [id]="'motif-absence-' + absence.identifiant" class="ts-champ__controle" name="motif" maxlength="512" [(ngModel)]="motif" />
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
    }
  `,
})
export class Horaires {
  private readonly service = inject(ServiceHoraires);
  private readonly notifications = inject(Notifications);

  protected readonly jours = JOURS;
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
    return exception.plages.length === 0 ? 'Jour non travaillé' : exception.plages.map(plageEnClair).join(' ; ');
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
      `Nouvelle version de l’horaire de ${this.intervenant()} enregistrée.`,
    );
  }

  protected async prevoirUneException(): Promise<void> {
    const plages = this.nonTravaille ? [] : [{ debut: this.debutException, fin: this.finException }];
    await this.agir(
      () => this.service.prevoirUneException(this.intervenant(), this.dateException, plages, this.motifException),
      `Exception du ${this.dateException} enregistrée.`,
    );
  }

  protected async declarer(commande: CommandeDAbsence): Promise<void> {
    await this.agir(() => this.service.declarer(this.intervenant(), commande), 'Absence déclarée.');
  }

  protected async annulerLException(identifiant: string): Promise<void> {
    await this.agir(() => this.service.annulerUneException(identifiant, this.motif), 'Exception annulée.');
  }

  protected async annulerLAbsence(absence: Absence): Promise<void> {
    await this.agir(() => this.service.annulerUneAbsence(absence.identifiant, this.motif),
      `Absence ${absence.type.libelle} annulée.`);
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
