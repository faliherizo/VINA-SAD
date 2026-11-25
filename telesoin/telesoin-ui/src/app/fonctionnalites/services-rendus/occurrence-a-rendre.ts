import { ChangeDetectionStrategy, Component, computed, effect, inject, input, signal, untracked } from '@angular/core';
import { FormsModule } from '@angular/forms';
import { RouterLink } from '@angular/router';

import { Notifications } from '../../noyau/notifications';
import { AppelsDeLOccurrenceEncart, HeuresDeLAppel } from './appels-de-l-occurrence';
import { ConsultationsDeLOccurrenceEncart } from './consultations-de-l-occurrence';
import {
  PreuveDeLaVersion,
  SaisieDeLaPreuve,
  SaisieDeLaPreuveEncart,
  preuveDepuis,
  saisieDeLaPreuveVide,
} from './preuves-de-confirmation';
import { STYLES_DES_HORAIRES } from '../horaires/styles-horaires';
import {
  LIBELLES_DES_MECANISMES,
  LIBELLES_DES_SITUATIONS,
  MECANISMES_A_PREUVE,
  Mecanisme,
  MotifPropose,
  Nature,
  OccurrenceARendre,
  SaisieDuConstat,
  ServiceServicesRendus,
  Version,
  aEteRendu,
  commandeDepuis,
  heureEnClair,
  mecanismesDeCorrection,
  refusEnClair,
  saisieInitiale,
  texteOuRien,
} from './service-services-rendus';

type Geste = 'confirmer' | 'corriger';

/**
 * Le service rendu d'une occurrence planifiée (critères 7.1 à 7.6 du Devis, ADR-0043) : ce qui était
 * prévu, ce qui a été confirmé et chacune de ses versions, les écarts du rapprochement; confirmer le
 * service, en proposer la correction, ou trancher celle d'un autre. Les formulaires s'ouvrent dans le
 * flux, jamais par-dessus la page; un refus du serveur s'affiche en toutes lettres sous le formulaire.
 */
@Component({
  selector: 'ts-occurrence-a-rendre',
  changeDetection: ChangeDetectionStrategy.OnPush,
  imports: [AppelsDeLOccurrenceEncart, ConsultationsDeLOccurrenceEncart, FormsModule, PreuveDeLaVersion, RouterLink,
    SaisieDeLaPreuveEncart],
  styles: [
    STYLES_DES_HORAIRES,
    `
      .prevu {
        display: grid;
        grid-template-columns: repeat(auto-fill, minmax(12rem, 1fr));
        gap: var(--ts-espace-2) var(--ts-espace-4);
        margin: 0;
      }

      .prevu div {
        min-width: 0;
      }

      .prevu dt {
        font-size: var(--ts-taille-s);
        color: var(--ts-texte-attenue);
      }

      .prevu dd {
        margin: 0;
        overflow-wrap: anywhere;
      }

      .version[data-situation='EN_VIGUEUR'] {
        border-left-color: var(--ts-succes);
      }

      .version[data-situation='EN_ATTENTE'] {
        border-left-color: var(--ts-vigilance);
        border-left-style: dashed;
      }

      .version[data-situation='REFUSEE'] {
        border-left-color: var(--ts-critique);
        border-left-style: double;
      }

      .erreur {
        margin: 0;
        padding: var(--ts-espace-3);
        border: 1px solid var(--ts-critique);
        border-radius: var(--ts-rayon-m);
        background: var(--ts-surface);
        color: var(--ts-texte);
        overflow-wrap: anywhere;
      }

      textarea.ts-champ__controle {
        min-height: 4rem;
      }

      .retour {
        display: inline-flex;
        align-items: center;
        min-height: 44px;
      }
    `,
  ],
  template: `
    <header class="ts-entete-page">
      <div class="ts-entete-page__titre">
        <h1>Service rendu</h1>
        <p class="ts-entete-page__precision">
          Ce qui était prévu, ce qui a été rendu, et les écarts entre les deux. Heures de l'établissement.
        </p>
      </div>
    </header>

    <p class="ts-lecteur-ecran" role="status">{{ annonce() }}</p>
    <p><a class="retour" routerLink="/agenda">Retour à l'agenda</a></p>

    @if (vue(); as occ) {
      <section class="ts-carte" aria-labelledby="titre-prevu">
        <div class="ts-carte__entete">
          <h2 id="titre-prevu">Ce qui était prévu</h2>
        </div>
        <div class="ts-carte__corps">
          <dl class="prevu">
            <div><dt>Début</dt><dd>{{ heure(occ.debut) }}</dd></div>
            <div><dt>Fin</dt><dd>{{ heure(occ.fin) }}</dd></div>
            <div><dt>Durée prévue</dt><dd>{{ occ.dureeMinutes }} min</dd></div>
            <div><dt>Usager</dt><dd>{{ occ.usager ?? 'Sans usager' }}</dd></div>
            <div><dt>Équipe</dt><dd>{{ occ.equipe }}</dd></div>
            <div><dt>Service planifié</dt><dd>{{ occ.service.libelle }}</dd></div>
            <div><dt>Lieu</dt><dd>{{ occ.lieu }}</dd></div>
            <div><dt>Intervenants</dt><dd>{{ occ.intervenants.length ? occ.intervenants.join(', ') : 'À assigner' }}</dd></div>
          </dl>
          @if (occ.annulee) {
            <p class="statut">Occurrence annulée à la planification : il n'y a pas de service à confirmer.</p>
          }
        </div>
      </section>

      <ts-appels-de-l-occurrence [occurrence]="occurrence()" (heures)="reprendre($event)" />
      <ts-consultations-de-l-occurrence [occurrence]="occurrence()" />

      <section class="ts-carte" aria-labelledby="titre-ecarts">
        <div class="ts-carte__entete">
          <h2 id="titre-ecarts">Écarts</h2>
        </div>
        <div class="ts-carte__corps">
          <ul class="liste" aria-label="Écarts de l'occurrence">
            @for (ecart of occ.ecarts; track ecart.nature) {
              <li class="ligne"><p class="statut">{{ ecart.libelle }}</p></li>
            } @empty {
              <li class="vide">Aucun écart : autorisé, planifié et rendu concordent.</li>
            }
          </ul>
        </div>
      </section>

      @if (occ.serviceRendu; as rendu) {
        <section class="ts-carte" aria-labelledby="titre-versions">
          <div class="ts-carte__entete">
            <h2 id="titre-versions">Service rendu et ses versions</h2>
          </div>
          <div class="ts-carte__corps">
            <ol class="liste" aria-label="Versions du service rendu">
              @for (version of rendu.versions; track version.numero) {
                <li class="ligne version" [attr.data-situation]="version.situation">
                  <div class="ligne__principal">
                    <p class="ligne__titre">Version {{ version.numero }} — {{ version.statut.libelle }}</p>
                    <p class="statut">{{ situation(version) }}</p>
                    <p class="detail">Service : {{ version.service.libelle }}</p>
                    @if (version.debut) {
                      <p class="detail">
                        De {{ heure(version.debut) }} à {{ heure(version.fin) }} · {{ version.dureeMinutes }} min ·
                        {{ version.lieu }}
                      </p>
                      <p class="detail">Tâches : {{ version.taches.length ? taches(version) : 'aucune cochée' }}</p>
                    }
                    @if (version.motif) {
                      <p class="detail">Motif : {{ version.motif.libelle }}{{ version.precision ? ' — ' + version.precision : '' }}</p>
                    }
                    @if (version.motifDeCorrection) {
                      <p class="detail">Motif de la correction : {{ version.motifDeCorrection }}</p>
                    }
                    <p class="ligne__meta">
                      {{ mecanisme(version) }} par {{ version.auteur }}, le {{ heure(version.le) }}
                      {{ version.provenance ? '· provenance : ' + version.provenance : '' }}
                    </p>
                    <ts-preuve-de-la-version [preuve]="version.preuve" />
                    @if (version.decision; as decision) {
                      <p class="ligne__meta">
                        {{ decision.approuvee ? 'Approuvée' : 'Refusée' }} par {{ decision.par }}
                        {{ decision.motif ? '— ' + decision.motif : '' }}
                      </p>
                    }
                  </div>
                  @if (occ.peutApprouver && version.situation === 'EN_ATTENTE') {
                    <form class="formulaire" (ngSubmit)="decider(version, true)" aria-label="Trancher la correction">
                      <div class="champ">
                        <label for="motif-decision">Motif (obligatoire pour refuser)</label>
                        <textarea id="motif-decision" class="ts-champ__controle" name="motifDecision"
                                  maxlength="500" [(ngModel)]="motifDecision"></textarea>
                      </div>
                      <div class="actions">
                        <button type="submit" class="ts-bouton ts-bouton--principal">Approuver la correction</button>
                        <button type="button" class="ts-bouton" (click)="decider(version, false)">Refuser la correction</button>
                      </div>
                    </form>
                  }
                </li>
              }
            </ol>
            @if (rendu.correctionEnAttente) {
              <p class="aide">La version {{ rendu.correctionEnAttente }} attend son approbation par une autre personne.</p>
            } @else if (occ.peutProposer) {
              <div class="actions">
                <button type="button" class="ts-bouton" [attr.aria-expanded]="geste() === 'corriger'"
                        (click)="ouvrir('corriger')">Proposer une correction</button>
              </div>
            }
          </div>
        </section>
      }

      @if (geste(); as g) {
        <section class="ts-carte" aria-labelledby="titre-saisie">
          <div class="ts-carte__entete">
            <h2 id="titre-saisie">{{ g === 'confirmer' ? 'Confirmer le service' : 'Proposer une correction' }}</h2>
          </div>
          <div class="ts-carte__corps">
            <form class="formulaire" (ngSubmit)="enregistrer(g)"
                  [attr.aria-label]="g === 'confirmer' ? 'Confirmer le service' : 'Proposer une correction'">
              <div class="grille">
                <div class="champ">
                  <label for="saisie-mecanisme">Mécanisme de confirmation</label>
                  <select id="saisie-mecanisme" class="ts-champ__controle" name="mode" [(ngModel)]="saisie.mode" required>
                    @for (mode of (g === 'confirmer' ? occ.mecanismes : correctionsPossibles(occ)); track mode) {
                      <option [value]="mode">{{ libellesDesMecanismes[mode] }}</option>
                    }
                  </select>
                </div>
                @if (saisie.mode === 'SAISIE_ADMINISTRATIVE') {
                  <div class="champ">
                    <label for="saisie-provenance">Provenance (feuille de route, appel…)</label>
                    <input id="saisie-provenance" class="ts-champ__controle" type="text" name="provenance"
                           maxlength="500" [(ngModel)]="saisie.provenance" required />
                  </div>
                }
                <div class="champ">
                  <label for="saisie-statut">Statut de réalisation</label>
                  <select id="saisie-statut" class="ts-champ__controle" name="statut" [ngModel]="saisie.statut"
                          (ngModelChange)="choisirLeStatut($event)" required>
                    <option value="">— Choisissez —</option>
                    @for (statut of occ.choix.statuts; track statut.id) {
                      <option [value]="statut.id">{{ statut.libelle }}</option>
                    }
                  </select>
                </div>
                <div class="champ">
                  <label for="saisie-service">Service rendu</label>
                  <select id="saisie-service" class="ts-champ__controle" name="service" [(ngModel)]="saisie.service">
                    @for (service of occ.choix.services; track service.id) {
                      <option [value]="service.id">{{ service.libelle }}</option>
                    }
                  </select>
                </div>
              </div>

              @if (rendu()) {
                <div class="grille">
                  <div class="champ">
                    <label for="saisie-debut">Début</label>
                    <input id="saisie-debut" class="ts-champ__controle" type="datetime-local" name="debut"
                           [(ngModel)]="saisie.debut" required />
                  </div>
                  <div class="champ">
                    <label for="saisie-fin">Fin</label>
                    <input id="saisie-fin" class="ts-champ__controle" type="datetime-local" name="fin"
                           [(ngModel)]="saisie.fin" required />
                  </div>
                  <div class="champ">
                    <label for="saisie-duree">Durée effective (minutes, facultative)</label>
                    <input id="saisie-duree" class="ts-champ__controle" type="number" min="1" name="duree"
                           [(ngModel)]="saisie.dureeMinutes" />
                  </div>
                  <div class="champ">
                    <label for="saisie-lieu">Lieu</label>
                    <input id="saisie-lieu" class="ts-champ__controle" type="text" name="lieu" maxlength="300"
                           [(ngModel)]="saisie.lieu" required />
                  </div>
                </div>
                <fieldset>
                  <legend>Tâches réalisées</legend>
                  @for (tache of occ.choix.taches; track tache.id) {
                    <label class="case">
                      <input type="checkbox" [name]="'tache-' + tache.id" [checked]="saisie.taches.includes(tache.id)"
                             (change)="basculer(tache.id)" />
                      {{ tache.libelle }}
                    </label>
                  } @empty {
                    <p class="aide">Aucune tâche n'est définie à l'écran Référentiels.</p>
                  }
                </fieldset>
              }

              @if (nature() && nature() !== 'REALISE') {
                <div class="grille">
                  <div class="champ">
                    <label for="saisie-motif">{{ justificationExigee() ? 'Motif (exigé)' : 'Motif (facultatif)' }}</label>
                    <select id="saisie-motif" class="ts-champ__controle" name="motif" [ngModel]="saisie.motif"
                            (ngModelChange)="choisirLeMotif($event)" [required]="justificationExigee()">
                      <option value="">— Aucun —</option>
                      @for (motif of occ.choix.motifs; track motif.id) {
                        <option [value]="motif.id">{{ motif.libelle }}</option>
                      }
                    </select>
                  </div>
                  @if (motifChoisi()?.precisionExigee) {
                    <div class="champ">
                      <label for="saisie-precision">Précision du motif</label>
                      <input id="saisie-precision" class="ts-champ__controle" type="text" name="precision"
                             maxlength="500" [(ngModel)]="saisie.precision" required />
                    </div>
                  }
                </div>
              }

              @if (g === 'confirmer' && aUnePreuve(saisie.mode)) {
                <ts-saisie-de-la-preuve [mode]="saisie.mode" [recapitulatif]="recapitulatif(occ)" [saisie]="preuve" />
              }

              @if (g === 'corriger') {
                <div class="champ">
                  <label for="saisie-motif-correction">Motif de la correction</label>
                  <textarea id="saisie-motif-correction" class="ts-champ__controle" name="motifCorrection"
                            maxlength="500" [(ngModel)]="motifCorrection" required></textarea>
                </div>
              }

              @if (erreur()) {
                <p class="erreur" role="alert">{{ erreur() }}</p>
              }
              <div class="actions">
                <button type="submit" class="ts-bouton ts-bouton--principal">
                  {{ g === 'confirmer' ? 'Confirmer le service' : 'Soumettre la correction' }}
                </button>
                @if (g === 'corriger') {
                  <button type="button" class="ts-bouton ts-bouton--discret" (click)="fermer()">Fermer</button>
                }
              </div>
            </form>
          </div>
        </section>
      } @else if (!occ.serviceRendu && !occ.annulee && !occ.mecanismes.length) {
        <p class="aide">Aucun mécanisme de confirmation ne vous est offert pour cette occurrence.</p>
      }
      @if (!geste() && erreur()) {
        <p class="erreur" role="alert">{{ erreur() }}</p>
      }
    } @else {
      <p class="vide" [attr.role]="erreur() ? 'alert' : null">{{ erreur() || 'Chargement de l’occurrence…' }}</p>
    }
  `,
})
export class OccurrenceARendreEcran {
  private readonly service = inject(ServiceServicesRendus);
  private readonly notifications = inject(Notifications);

  readonly occurrence = input.required<string>();

  protected readonly libellesDesMecanismes = LIBELLES_DES_MECANISMES;
  protected readonly heure = heureEnClair;
  protected readonly vue = signal<OccurrenceARendre | null>(null);
  protected readonly geste = signal<Geste | null>(null);
  protected readonly erreur = signal('');
  protected readonly annonce = signal('');
  /** Le statut et le motif choisis, en signaux pour que nature et justification se recalculent. */
  protected readonly statutChoisi = signal('');
  protected readonly motifChoisiId = signal('');

  protected readonly nature = computed<Nature | null>(() =>
    this.vue()?.choix.statuts.find((statut) => statut.id === this.statutChoisi())?.nature ?? null);
  protected readonly rendu = computed(() => aEteRendu(this.nature()));
  protected readonly justificationExigee = computed(() => {
    const nature = this.nature();
    return nature !== null && (this.vue()?.choix.naturesAJustifier ?? []).includes(nature);
  });
  protected readonly motifChoisi = computed<MotifPropose | undefined>(() =>
    this.vue()?.choix.motifs.find((motif) => motif.id === this.motifChoisiId()));

  protected saisie: SaisieDuConstat = {
    mode: '', provenance: '', statut: '', service: '', debut: '', fin: '', dureeMinutes: null, lieu: '', taches: [],
    motif: '', precision: '',
  };
  protected motifCorrection = '';
  /** La preuve du mécanisme à preuve choisi (ADR-0103). */
  protected preuve: SaisieDeLaPreuve = saisieDeLaPreuveVide();

  /** Les heures d'un appel relié (critère 5.8, ADR-0074) reprises dans le constat : début, fin et durée. */
  protected reprendre(heures: HeuresDeLAppel): void {
    this.saisie = { ...this.saisie, debut: heures.debut.slice(0, 16), fin: heures.fin.slice(0, 16),
      dureeMinutes: heures.minutes };
    this.annonce.set(`Heures de l’appel reprises : de ${heures.debut.slice(11, 16)} à ${heures.fin.slice(11, 16)}.`);
  }
  protected motifDecision = '';

  constructor() {
    effect(() => {
      const occurrence = this.occurrence();
      untracked(() => void this.charger(occurrence));
    });
  }

  protected choisirLeStatut(statut: string): void {
    this.saisie.statut = statut;
    this.statutChoisi.set(statut);
  }

  protected choisirLeMotif(motif: string): void {
    this.saisie.motif = motif;
    this.motifChoisiId.set(motif);
  }

  protected situation(version: Version): string {
    return LIBELLES_DES_SITUATIONS[version.situation];
  }

  protected mecanisme(version: Version): string {
    return LIBELLES_DES_MECANISMES[version.mecanisme];
  }

  protected aUnePreuve(mode: Mecanisme | ''): boolean {
    return mode !== '' && MECANISMES_A_PREUVE.has(mode);
  }

  protected correctionsPossibles(occ: OccurrenceARendre): Mecanisme[] {
    return mecanismesDeCorrection(occ.mecanismes);
  }

  /** Ce que l'usager relit avant de signer : le service tel qu'il est saisi, en clair. */
  protected recapitulatif(occ: OccurrenceARendre): string {
    const statut = occ.choix.statuts.find((choix) => choix.id === this.saisie.statut)?.libelle ?? '— à choisir —';
    const service = occ.choix.services.find((choix) => choix.id === this.saisie.service)?.libelle ?? occ.service.libelle;
    const lignes = [`Usager : ${occ.usager ?? '—'}`, `Service : ${service}`, `Statut : ${statut}`];
    if (this.rendu()) {
      lignes.push(`Période : de ${heureEnClair(this.saisie.debut)} à ${heureEnClair(this.saisie.fin)}`,
        `Lieu : ${this.saisie.lieu || occ.lieu}`);
    }
    const motif = occ.choix.motifs.find((choix) => choix.id === this.saisie.motif);
    if (motif) {
      lignes.push(`Motif : ${motif.libelle}${this.saisie.precision ? ' — ' + this.saisie.precision : ''}`);
    }
    return lignes.join('\n');
  }

  protected taches(version: Version): string {
    return version.taches.map((tache) => tache.libelle).join(', ');
  }

  protected basculer(tache: string): void {
    const indice = this.saisie.taches.indexOf(tache);
    if (indice >= 0) {
      this.saisie.taches.splice(indice, 1);
    } else {
      this.saisie.taches.push(tache);
    }
  }

  protected ouvrir(geste: Geste): void {
    const vue = this.vue();
    if (!vue) {
      return;
    }
    this.erreur.set('');
    this.motifCorrection = '';
    this.reinitialiser(vue);
    if (geste === 'corriger') {
      this.saisie.mode = mecanismesDeCorrection(vue.mecanismes)[0] ?? '';
    }
    this.geste.set(this.geste() === geste ? null : geste);
  }

  protected fermer(): void {
    this.geste.set(null);
    this.erreur.set('');
  }

  protected async enregistrer(geste: Geste): Promise<void> {
    const vue = this.vue();
    if (!vue) {
      return;
    }
    const preuve = geste === 'confirmer' ? preuveDepuis(this.saisie.mode, this.preuve) : null;
    if (typeof preuve === 'string') {
      this.erreur.set(preuve);
      this.annonce.set(preuve);
      return;
    }
    const commande = { ...commandeDepuis(this.saisie, this.nature()), ...(preuve ? { preuve } : {}) };
    await this.agir(() => geste === 'confirmer'
      ? this.service.confirmer(vue.occurrence, commande)
      : this.service.proposer(vue.serviceRendu!.identifiant, commande, this.motifCorrection),
    geste === 'confirmer' ? 'Service confirmé.' : 'Correction soumise : elle attend son approbation.');
  }

  protected async decider(version: Version, approuver: boolean): Promise<void> {
    const rendu = this.vue()?.serviceRendu;
    if (!rendu) {
      return;
    }
    await this.agir(() => this.service.decider(rendu.identifiant, version.numero, approuver,
      texteOuRien(this.motifDecision)), approuver ? 'Correction approuvée.' : 'Correction refusée.');
  }

  private reinitialiser(vue: OccurrenceARendre): void {
    this.saisie = saisieInitiale(vue);
    this.preuve = saisieDeLaPreuveVide();
    this.statutChoisi.set('');
    this.motifChoisiId.set('');
  }

  private async agir(action: () => Promise<OccurrenceARendre>, message: string): Promise<void> {
    this.erreur.set('');
    try {
      this.vue.set(await action());
      this.geste.set(null);
      this.motifDecision = '';
      this.notifications.succes(message);
      this.annonce.set(message);
    } catch (erreur) {
      this.erreur.set(refusEnClair(erreur));
      this.annonce.set(this.erreur());
    }
  }

  private async charger(occurrence: string): Promise<void> {
    try {
      const vue = await this.service.occurrence(occurrence);
      this.vue.set(vue);
      this.erreur.set('');
      const aConfirmer = !vue.serviceRendu && !vue.annulee && vue.mecanismes.length > 0;
      this.reinitialiser(vue);
      this.geste.set(aConfirmer ? 'confirmer' : null);
    } catch (erreur) {
      this.vue.set(null);
      this.erreur.set(refusEnClair(erreur));
    }
  }
}
