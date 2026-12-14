import { ChangeDetectionStrategy, Component, computed, effect, inject, input, output, signal, untracked } from '@angular/core';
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
  CommandeConstat,
  Mecanisme,
  MotifPropose,
  Nature,
  OccurrenceARendre,
  SaisieDuConstat,
  ServiceServicesRendus,
  SessionSurPlace,
  Version,
  aEteRendu,
  commandeDepuis,
  heureEnClair,
  mecanismesDeCorrection,
  refusEnClair,
  saisieInitiale,
  texteOuRien,
} from './service-services-rendus';
import { libellesDeLEcran } from '../../noyau/libelles';
import { instantEnClair } from '../../partage/dates';
import { LIBELLES_OCCURRENCE_A_RENDRE } from './libelles-occurrence-a-rendre';
import { LIBELLES_SERVICE_SERVICES_RENDUS } from './libelles-service-services-rendus';
import { LIBELLES_PREUVES_DE_CONFIRMATION } from './libelles-preuves-de-confirmation';
import { AnnonceDuRefus } from '../../noyau/annonce-du-refus';
import { FenetreDeSignatureSurPlace } from './fenetre-de-signature-sur-place';
import { LIBELLES_SIGNATURE_SUR_PLACE } from './libelles-signature-sur-place';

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
  imports: [AnnonceDuRefus, AppelsDeLOccurrenceEncart, ConsultationsDeLOccurrenceEncart, FenetreDeSignatureSurPlace, FormsModule,
    PreuveDeLaVersion, RouterLink, SaisieDeLaPreuveEncart],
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
    @if (!integree()) {
      <header class="ts-entete-page">
        <div class="ts-entete-page__titre">
          <h1>{{ t('ecran.occurrence-a-rendre.service-rendu') }}</h1>
          <p class="ts-entete-page__precision">
            {{ t('ecran.occurrence-a-rendre.ce-qui-etait-prevu-ce-qui-a-ete-rendu') }}
          </p>
        </div>
      </header>
    }

    <p class="ts-lecteur-ecran" role="status">{{ annonce() }}</p>
    @if (!integree()) {
      <p><a class="retour" routerLink="/agenda">{{ t('ecran.occurrence-a-rendre.retour-a-l-agenda') }}</a></p>
    }

    @if (vue(); as occ) {
      <section class="ts-carte" aria-labelledby="titre-prevu">
        <div class="ts-carte__entete">
          <h2 id="titre-prevu">{{ t('ecran.occurrence-a-rendre.ce-qui-etait-prevu') }}</h2>
        </div>
        <div class="ts-carte__corps">
          <dl class="prevu">
            <div><dt>{{ t('ecran.occurrence-a-rendre.debut') }}</dt><dd>{{ heure(occ.debut) }}</dd></div>
            <div><dt>{{ t('ecran.occurrence-a-rendre.fin') }}</dt><dd>{{ heure(occ.fin) }}</dd></div>
            <div><dt>{{ t('ecran.occurrence-a-rendre.duree-prevue') }}</dt><dd>{{ t('ecran.occurrence-a-rendre.min', { dureeMinutes: occ.dureeMinutes }) }}</dd></div>
            <div><dt>{{ t('ecran.occurrence-a-rendre.usager') }}</dt><dd>{{ occ.usager ?? t('ecran.occurrence-a-rendre.sans-usager') }}</dd></div>
            <div><dt>{{ t('ecran.occurrence-a-rendre.equipe') }}</dt><dd>{{ occ.equipe }}</dd></div>
            <div><dt>{{ t('ecran.occurrence-a-rendre.service-planifie') }}</dt><dd>{{ occ.service.libelle }}</dd></div>
            <div><dt>{{ t('ecran.occurrence-a-rendre.lieu') }}</dt><dd>{{ occ.lieu }}</dd></div>
            <div><dt>{{ t('ecran.occurrence-a-rendre.intervenants') }}</dt><dd>{{ occ.intervenants.length ? occ.intervenants.join(', ') : t('ecran.occurrence-a-rendre.a-assigner') }}</dd></div>
          </dl>
          @if (occ.annulee) {
            <p class="statut">{{ t('ecran.occurrence-a-rendre.occurrence-annulee-a-la-planification-il-n-y') }}</p>
          }
        </div>
      </section>

      <ts-appels-de-l-occurrence [occurrence]="occurrence()" (heures)="reprendre($event)" />
      <ts-consultations-de-l-occurrence [occurrence]="occurrence()" />

      <section class="ts-carte" aria-labelledby="titre-ecarts">
        <div class="ts-carte__entete">
          <h2 id="titre-ecarts">{{ t('ecran.occurrence-a-rendre.ecarts') }}</h2>
        </div>
        <div class="ts-carte__corps">
          <ul class="liste" [attr.aria-label]="t('ecran.occurrence-a-rendre.ecarts-de-l-occurrence')">
            @for (ecart of occ.ecarts; track ecart.nature) {
              <li class="ligne"><p class="statut">{{ ecart.libelle }}</p></li>
            } @empty {
              <li class="vide">{{ t('ecran.occurrence-a-rendre.aucun-ecart-autorise-planifie-et-rendu') }}</li>
            }
          </ul>
        </div>
      </section>

      @if (occ.serviceRendu; as rendu) {
        <section class="ts-carte" aria-labelledby="titre-versions">
          <div class="ts-carte__entete">
            <h2 id="titre-versions">{{ t('ecran.occurrence-a-rendre.service-rendu-et-ses-versions') }}</h2>
          </div>
          <div class="ts-carte__corps">
            <ol class="liste" [attr.aria-label]="t('ecran.occurrence-a-rendre.versions-du-service-rendu')">
              @for (version of rendu.versions; track version.numero) {
                <li class="ligne version" [attr.data-situation]="version.situation">
                  <div class="ligne__principal">
                    <p class="ligne__titre">{{ t('ecran.occurrence-a-rendre.version', { numero: version.numero, statut: version.statut.libelle }) }}</p>
                    <p class="statut">{{ situation(version) }}</p>
                    <p class="detail">{{ t('ecran.occurrence-a-rendre.service', { service: version.service.libelle }) }}</p>
                    @if (version.debut) {
                      <p class="detail">
                        {{ t('ecran.occurrence-a-rendre.de-a-min', { heure: heure(version.debut), heure2: heure(version.fin), dureeMinutes: version.dureeMinutes, lieu: version.lieu }) }}
                      </p>
                      <p class="detail">{{ t('ecran.occurrence-a-rendre.taches', { version: version.taches.length ? taches(version) : t('ecran.occurrence-a-rendre.aucune-cochee') }) }}</p>
                      <p class="detail">{{ t('ecran.occurrence-a-rendre.mode-de-realisation-2', { mode: version.modeDeRealisation?.libelle ?? t('ecran.occurrence-a-rendre.mode-non-precise') }) }}</p>
                    }
                    @if (version.motif) {
                      <p class="detail">{{ t('ecran.occurrence-a-rendre.motif', { motif: version.motif.libelle, precision: version.precision ? ' — ' + version.precision : '' }) }}</p>
                    }
                    @if (version.motifDeCorrection) {
                      <p class="detail">{{ t('ecran.occurrence-a-rendre.motif-de-la-correction', { motifDeCorrection: version.motifDeCorrection }) }}</p>
                    }
                    <p class="ligne__meta">
                      {{ t('ecran.occurrence-a-rendre.par', { mecanisme: mecanisme(version), auteur: version.auteur, heure: instant(version.le), provenance: version.provenance ? t('ecran.occurrence-a-rendre.provenance', { provenance: version.provenance }) : '' }) }}
                    </p>
                    <ts-preuve-de-la-version [preuve]="version.preuve" />
                    @if (version.decision; as decision) {
                      <p class="ligne__meta">
                        {{ t(decision.approuvee ? 'ecran.occurrence-a-rendre.approuvee' : 'ecran.occurrence-a-rendre.refusee', { par: decision.par, motif: decision.motif ? '— ' + decision.motif : '' }) }}
                      </p>
                    }
                  </div>
                  @if (occ.peutApprouver && version.situation === 'EN_ATTENTE') {
                    <form class="formulaire" (ngSubmit)="decider(version, true)" [attr.aria-label]="t('ecran.occurrence-a-rendre.trancher-la-correction')">
                      <div class="champ">
                        <label for="motif-decision">{{ t('ecran.occurrence-a-rendre.motif-obligatoire-pour-refuser') }}</label>
                        <textarea id="motif-decision" class="ts-champ__controle" name="motifDecision"
                                  maxlength="500" [(ngModel)]="motifDecision"></textarea>
                      </div>
                      <div class="actions">
                        <button type="submit" class="ts-bouton ts-bouton--principal">{{ t('ecran.occurrence-a-rendre.approuver-la-correction') }}</button>
                        <button type="button" class="ts-bouton" (click)="decider(version, false)">{{ t('ecran.occurrence-a-rendre.refuser-la-correction') }}</button>
                      </div>
                    </form>
                  }
                </li>
              }
            </ol>
            @if (rendu.correctionEnAttente) {
              <p class="aide">{{ t('ecran.occurrence-a-rendre.la-version-attend-son-approbation', { correctionEnAttente: rendu.correctionEnAttente }) }}</p>
            } @else if (occ.peutProposer) {
              <div class="actions">
                <button type="button" class="ts-bouton" [attr.aria-expanded]="geste() === 'corriger'"
                        (click)="ouvrir('corriger')">{{ t('ecran.occurrence-a-rendre.proposer-une-correction') }}</button>
              </div>
            }
          </div>
        </section>
      }

      @if (geste(); as g) {
        <section class="ts-carte" aria-labelledby="titre-saisie">
          <div class="ts-carte__entete">
            <h2 id="titre-saisie">{{ t(g === 'confirmer' ? 'ecran.occurrence-a-rendre.confirmer-le-service' : 'ecran.occurrence-a-rendre.proposer-une-correction') }}</h2>
          </div>
          <div class="ts-carte__corps">
            <form class="formulaire" (ngSubmit)="enregistrer(g)"
                  [attr.aria-label]="t(g === 'confirmer' ? 'ecran.occurrence-a-rendre.confirmer-le-service' : 'ecran.occurrence-a-rendre.proposer-une-correction')">
              <div class="ts-formulaire">
                <div class="ts-champ">
                  <label class="ts-champ__intitule" for="saisie-mecanisme">{{ t('ecran.occurrence-a-rendre.mecanisme-de-confirmation') }}</label>
                  <select id="saisie-mecanisme" class="ts-champ__controle" name="mode" [(ngModel)]="saisie.mode" required>
                    @for (mode of (g === 'confirmer' ? occ.mecanismes : correctionsPossibles(occ)); track mode) {
                      <option [value]="mode">{{ libellesDesMecanismes[mode] }}</option>
                    }
                  </select>
                </div>
                @if (saisie.mode === 'SAISIE_ADMINISTRATIVE') {
                  <div class="ts-champ">
                    <label class="ts-champ__intitule" for="saisie-provenance">{{ t('ecran.occurrence-a-rendre.provenance-feuille-de-route-appel') }}</label>
                    <input id="saisie-provenance" class="ts-champ__controle" type="text" name="provenance"
                           maxlength="500" [(ngModel)]="saisie.provenance" required />
                  </div>
                }
                <div class="ts-champ">
                  <label class="ts-champ__intitule" for="saisie-statut">{{ t('ecran.occurrence-a-rendre.statut-de-realisation') }}</label>
                  <select id="saisie-statut" class="ts-champ__controle" name="statut" [ngModel]="saisie.statut"
                          (ngModelChange)="choisirLeStatut($event)" required>
                    <option value="">{{ t('ecran.occurrence-a-rendre.choisissez') }}</option>
                    @for (statut of occ.choix.statuts; track statut.id) {
                      <option [value]="statut.id">{{ statut.libelle }}</option>
                    }
                  </select>
                </div>
                <div class="ts-champ">
                  <label class="ts-champ__intitule" for="saisie-service">{{ t('ecran.occurrence-a-rendre.service-rendu') }}</label>
                  <select id="saisie-service" class="ts-champ__controle" name="service" [(ngModel)]="saisie.service">
                    @for (service of occ.choix.services; track service.id) {
                      <option [value]="service.id">{{ service.libelle }}</option>
                    }
                  </select>
                </div>
              </div>

              @if (rendu()) {
                <div class="ts-formulaire">
                  <div class="ts-champ">
                    <label class="ts-champ__intitule" for="saisie-debut">{{ t('ecran.occurrence-a-rendre.debut') }}</label>
                    <input id="saisie-debut" class="ts-champ__controle" type="datetime-local" name="debut"
                           [(ngModel)]="saisie.debut" required />
                  </div>
                  <div class="ts-champ">
                    <label class="ts-champ__intitule" for="saisie-fin">{{ t('ecran.occurrence-a-rendre.fin') }}</label>
                    <input id="saisie-fin" class="ts-champ__controle" type="datetime-local" name="fin"
                           [(ngModel)]="saisie.fin" required />
                  </div>
                  <div class="ts-champ">
                    <label class="ts-champ__intitule" for="saisie-duree">{{ t('ecran.occurrence-a-rendre.duree-effective-minutes-facultative') }}</label>
                    <input id="saisie-duree" class="ts-champ__controle" type="number" min="1" name="duree"
                           [(ngModel)]="saisie.dureeMinutes" />
                  </div>
                  <div class="ts-champ">
                    <label class="ts-champ__intitule" for="saisie-lieu">{{ t('ecran.occurrence-a-rendre.lieu') }}</label>
                    <input id="saisie-lieu" class="ts-champ__controle" type="text" name="lieu" maxlength="300"
                           [(ngModel)]="saisie.lieu" required />
                  </div>
                  <div class="ts-champ">
                    <label class="ts-champ__intitule" for="saisie-mode-de-realisation">{{ t('ecran.occurrence-a-rendre.mode-de-realisation') }}</label>
                    <select id="saisie-mode-de-realisation" class="ts-champ__controle" name="modeDeRealisation"
                            aria-describedby="aide-mode-de-realisation" [(ngModel)]="saisie.modeDeRealisation">
                      <option value="">{{ t('ecran.occurrence-a-rendre.mode-non-precise') }}</option>
                      @for (mode of occ.choix.modesDeRealisation ?? []; track mode.id) {
                        <option [value]="mode.id">{{ mode.libelle }}</option>
                      }
                    </select>
                    <p id="aide-mode-de-realisation" class="aide">{{ t('ecran.occurrence-a-rendre.mode-de-realisation-aide') }}</p>
                  </div>
                </div>
                <fieldset>
                  <legend>{{ t('ecran.occurrence-a-rendre.taches-realisees') }}</legend>
                  @for (tache of occ.choix.taches; track tache.id) {
                    <label class="case">
                      <input type="checkbox" [name]="'tache-' + tache.id" [checked]="saisie.taches.includes(tache.id)"
                             (change)="basculer(tache.id)" />
                      {{ tache.libelle }}
                    </label>
                  } @empty {
                    <p class="aide">{{ t('ecran.occurrence-a-rendre.aucune-tache-n-est-definie-a-l-ecran') }}</p>
                  }
                </fieldset>
              }

              @if (nature() && nature() !== 'REALISE') {
                <div class="ts-formulaire">
                  <div class="ts-champ">
                    <label class="ts-champ__intitule" for="saisie-motif">{{ t(justificationExigee() ? 'ecran.occurrence-a-rendre.motif-exige' : 'ecran.occurrence-a-rendre.motif-facultatif') }}</label>
                    <select id="saisie-motif" class="ts-champ__controle" name="motif" [ngModel]="saisie.motif"
                            (ngModelChange)="choisirLeMotif($event)" [required]="justificationExigee()">
                      <option value="">{{ t('ecran.occurrence-a-rendre.aucun') }}</option>
                      @for (motif of occ.choix.motifs; track motif.id) {
                        <option [value]="motif.id">{{ motif.libelle }}</option>
                      }
                    </select>
                  </div>
                  @if (motifChoisi()?.precisionExigee) {
                    <div class="ts-champ">
                      <label class="ts-champ__intitule" for="saisie-precision">{{ t('ecran.occurrence-a-rendre.precision-du-motif') }}</label>
                      <input id="saisie-precision" class="ts-champ__controle" type="text" name="precision"
                             maxlength="500" [(ngModel)]="saisie.precision" required />
                    </div>
                  }
                </div>
              }

              @if (g === 'confirmer' && aUnePreuve(saisie.mode)) {
                <ts-saisie-de-la-preuve [mode]="saisie.mode" [recapitulatif]="recapitulatif(occ)" [saisie]="preuve"
                                        [offreSurPlace]="occ.signatureSurPlace" [usager]="occ.usager ?? ''" />
              }

              @if (g === 'corriger') {
                <div class="champ">
                  <label for="saisie-motif-correction">{{ t('ecran.occurrence-a-rendre.motif-de-la-correction-2') }}</label>
                  <textarea id="saisie-motif-correction" class="ts-champ__controle" name="motifCorrection"
                            maxlength="500" [(ngModel)]="motifCorrection" required></textarea>
                </div>
              }

              @if (erreur()) {
                <p class="erreur" role="alert" [tsRefusDuServeur]="erreur()">{{ erreur() }}</p>
              }
              <div class="actions">
                <button type="submit" class="ts-bouton ts-bouton--principal">
                  {{ t(g === 'confirmer' ? 'ecran.occurrence-a-rendre.confirmer-le-service' : 'ecran.occurrence-a-rendre.soumettre-la-correction') }}
                </button>
                @if (g === 'corriger') {
                  <button type="button" class="ts-bouton ts-bouton--discret" (click)="fermer()">{{ t('ecran.occurrence-a-rendre.fermer') }}</button>
                }
              </div>
            </form>
          </div>
        </section>
      } @else if (!occ.serviceRendu && !occ.annulee && !occ.mecanismes.length) {
        <p class="aide">{{ t('ecran.occurrence-a-rendre.aucun-mecanisme-de-confirmation-ne-vous') }}</p>
      }
      @if (sessionSurPlace(); as session) {
        <ts-fenetre-de-signature-sur-place [session]="session" [signataire]="preuve.signataire"
                                           (signee)="signeeSurPlace($event)" (abandonnee)="abandonneeSurPlace($event)" />
      }
      @if (!geste() && erreur()) {
        <p class="erreur" role="alert" [tsRefusDuServeur]="erreur()">{{ erreur() }}</p>
      }
    } @else {
      <p class="vide" [attr.role]="erreur() ? 'alert' : null">{{ erreur() || t('ecran.occurrence-a-rendre.chargement-de-l-occurrence') }}</p>
    }
  `,
})
export class OccurrenceARendreEcran {
  protected readonly t = libellesDeLEcran({ ...LIBELLES_OCCURRENCE_A_RENDRE, ...LIBELLES_SERVICE_SERVICES_RENDUS, ...LIBELLES_PREUVES_DE_CONFIRMATION });
  private readonly service = inject(ServiceServicesRendus);
  private readonly notifications = inject(Notifications);

  readonly occurrence = input.required<string>();
  /**
   * Panneau de l'occurrence choisie de la page Services rendus (US-577, maquette E12 ⑥) : la page porte le titre et
   * les gestes de navigation; ni en-tête de page, ni retour à l'agenda ici.
   */
  readonly integree = input(false);
  /** Un service confirmé, une correction soumise ou tranchée : la page qui héberge le panneau relit sa file. */
  readonly modifiee = output<string>();

  protected readonly libellesDesMecanismes = LIBELLES_DES_MECANISMES(this.t);
  protected readonly heure = heureEnClair;
  protected readonly instant = instantEnClair;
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
    motif: '', precision: '', modeDeRealisation: '',
  };
  protected motifCorrection = '';
  /** La preuve du mécanisme à preuve choisi (ADR-0103). */
  protected preuve: SaisieDeLaPreuve = saisieDeLaPreuveVide();
  /** La session VinaSign ouverte pour la signature sur place (ADR-0209), le temps que la personne signe. */
  protected readonly sessionSurPlace = signal<SessionSurPlace | null>(null);
  /** La confirmation présentée à la signature : son annulation doit nommer la même (ADR-0209). */
  private commandeSurPlace: CommandeConstat | null = null;
  private readonly sp = libellesDeLEcran(LIBELLES_SIGNATURE_SUR_PLACE);

  /** Les heures d'un appel relié (critère 5.8, ADR-0074) reprises dans le constat : début, fin et durée. */
  protected reprendre(heures: HeuresDeLAppel): void {
    this.saisie = { ...this.saisie, debut: heures.debut.slice(0, 16), fin: heures.fin.slice(0, 16),
      dureeMinutes: heures.minutes };
    this.annonce.set(this.t('ecran.occurrence-a-rendre.heures-de-l-appel-reprises', { slice: heures.debut.slice(11, 16), slice2: heures.fin.slice(11, 16) }));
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
    return LIBELLES_DES_SITUATIONS(this.t)[version.situation];
  }

  protected mecanisme(version: Version): string {
    return LIBELLES_DES_MECANISMES(this.t)[version.mecanisme];
  }

  protected aUnePreuve(mode: Mecanisme | ''): boolean {
    return mode !== '' && MECANISMES_A_PREUVE.has(mode);
  }

  protected correctionsPossibles(occ: OccurrenceARendre): Mecanisme[] {
    return mecanismesDeCorrection(occ.mecanismes);
  }

  /** Ce que l'usager relit avant de signer : le service tel qu'il est saisi, en clair. */
  protected recapitulatif(occ: OccurrenceARendre): string {
    const statut = occ.choix.statuts.find((choix) => choix.id === this.saisie.statut)?.libelle ?? this.t('ecran.occurrence-a-rendre.a-choisir');
    const service = occ.choix.services.find((choix) => choix.id === this.saisie.service)?.libelle ?? occ.service.libelle;
    const lignes = [this.t('ecran.occurrence-a-rendre.usager-2', { usager: occ.usager ?? '—' }), this.t('ecran.occurrence-a-rendre.service', { service }), this.t('ecran.occurrence-a-rendre.statut', { statut })];
    if (this.rendu()) {
      const mode = (occ.choix.modesDeRealisation ?? []).find((choix) => choix.id === this.saisie.modeDeRealisation)?.libelle
        ?? this.t('ecran.occurrence-a-rendre.mode-non-precise');
      lignes.push(this.t('ecran.occurrence-a-rendre.periode', { heureEnClair: heureEnClair(this.saisie.debut), heureEnClair2: heureEnClair(this.saisie.fin) }),
        this.t('ecran.occurrence-a-rendre.lieu-2', { lieu: this.saisie.lieu || occ.lieu }),
        this.t('ecran.occurrence-a-rendre.mode-de-realisation-2', { mode }));
    }
    const motif = occ.choix.motifs.find((choix) => choix.id === this.saisie.motif);
    if (motif) {
      lignes.push(this.t('ecran.occurrence-a-rendre.motif', { motif: motif.libelle, precision: this.saisie.precision ? ' — ' + this.saisie.precision : '' }));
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
    const preuve = geste === 'confirmer' ? preuveDepuis(this.saisie.mode, this.preuve, this.t) : null;
    if (typeof preuve === 'string') {
      this.erreur.set(preuve);
      this.annonce.set(preuve);
      return;
    }
    const commande = { ...commandeDepuis(this.saisie, this.nature()), ...(preuve ? { preuve } : {}) };
    if (geste === 'confirmer' && this.preuve.moyen === 'SUR_PLACE' && !this.preuve.enveloppe) {
      await this.ouvrirSurPlace(vue.occurrence, commande);
      return;
    }
    await this.agir(() => geste === 'confirmer'
      ? this.service.confirmer(vue.occurrence, commande)
      : this.service.proposer(vue.serviceRendu!.identifiant, commande, this.motifCorrection),
    this.t(geste === 'confirmer' ? 'ecran.occurrence-a-rendre.service-confirme' : 'ecran.occurrence-a-rendre.correction-soumise-elle-attend-son-approbation'));
  }

  /** La confirmation telle qu'elle sera signée part chez VinaSign; la fenêtre de signature s'ouvre. */
  private async ouvrirSurPlace(occurrence: string, commande: CommandeConstat): Promise<void> {
    this.erreur.set('');
    try {
      this.sessionSurPlace.set(await this.service.ouvrirSignatureSurPlace(occurrence, commande));
      this.commandeSurPlace = commande;
    } catch (erreur) {
      this.erreur.set(refusEnClair(erreur, this.t));
      this.annonce.set(this.erreur());
    }
  }

  /** La personne a signé : la confirmation nomme l'enveloppe, dont le serveur relit l'état chez VinaSign. */
  protected async signeeSurPlace(enveloppe: string): Promise<void> {
    this.sessionSurPlace.set(null);
    this.commandeSurPlace = null;
    this.preuve = { ...this.preuve, enveloppe };
    await this.enregistrer('confirmer');
    this.preuve = { ...this.preuve, enveloppe: '' };
  }

  /** La fenêtre est refermée sans signature : l'enveloppe est annulée chez VinaSign, rien n'est confirmé. */
  protected async abandonneeSurPlace(enveloppe: string): Promise<void> {
    const occurrence = this.vue()?.occurrence;
    const commande = this.commandeSurPlace;
    this.sessionSurPlace.set(null);
    this.commandeSurPlace = null;
    this.annonce.set(this.sp('ecran.signature-sur-place.abandonnee'));
    if (occurrence && commande) {
      // Une enveloppe qu'on n'a pu annuler expire d'elle-même chez VinaSign : l'échec ne bloque pas l'intervenant.
      await this.service.annulerSignatureSurPlace(occurrence, enveloppe, commande).catch(() => undefined);
    }
  }

  protected async decider(version: Version, approuver: boolean): Promise<void> {
    const rendu = this.vue()?.serviceRendu;
    if (!rendu) {
      return;
    }
    await this.agir(() => this.service.decider(rendu.identifiant, version.numero, approuver,
      texteOuRien(this.motifDecision)), this.t(approuver ? 'ecran.occurrence-a-rendre.correction-approuvee' : 'ecran.occurrence-a-rendre.correction-refusee'));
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
      this.modifiee.emit(message);
    } catch (erreur) {
      this.erreur.set(refusEnClair(erreur, this.t));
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
      this.erreur.set(refusEnClair(erreur, this.t));
    }
  }
}
