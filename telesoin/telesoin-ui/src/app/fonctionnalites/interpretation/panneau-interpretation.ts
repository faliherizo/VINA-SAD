import { DateRegionale } from '../../noyau/formats-regionaux';
import {
  ChangeDetectionStrategy,
  Component,
  computed,
  effect,
  inject,
  input,
  signal,
} from '@angular/core';
import { FormsModule } from '@angular/forms';

import {
  Synthese,
  delaiLisible,
  tonDePreoccupation,
} from '../../partage/modeles-sante';
import { Notifications } from '../../noyau/notifications';
import { ServiceInterpretation } from './service-interpretation';
import { libellesDeLEcran } from '../../noyau/libelles';
import { LIBELLES_PANNEAU_INTERPRETATION } from './libelles-panneau-interpretation';
import { LIBELLES_MODELES_SANTE } from '../../partage/libelles-modeles-sante';
import { ChampDeSaisie, SaisieDansLeFlux } from '../../partage/saisie-dans-le-flux';

/**
 * Aide à l'interprétation, dans le dossier d'un usager.
 *
 * <p>Trois choses sont visibles avant le contenu de la lecture, et cet ordre est délibéré :
 *
 * <ol>
 *   <li>le <strong>consentement</strong> de la personne — sans lui, aucune lecture n'est produite,
 *       et l'écran doit dire lequel des deux cas s'applique : jamais sollicité, ou refusé ;</li>
 *   <li>l'<strong>état de la revue</strong> — une lecture non relue ne fonde aucune décision, et le
 *       lire après le contenu serait le lire trop tard ;</li>
 *   <li>la <strong>signature du rédacteur</strong> — modèle et version, ou jeu de règles local.
 *       « La plateforme » ne serait pas une signature, et empêcherait de pondérer.</li>
 * </ol>
 *
 * <p>Les suites proposées se retiennent <strong>une à une</strong>, jamais en bloc : c'est le geste
 * que le domaine autorise, et une file de travail alimentée d'office par un rédacteur cesse d'être
 * lue au bout de trois semaines.
 */
@Component({
  selector: 'ts-panneau-interpretation',
  changeDetection: ChangeDetectionStrategy.OnPush,
  imports: [FormsModule, DateRegionale, SaisieDansLeFlux],
  styleUrl: './interpretation.css',
  template: `
    <!--
      Le titre nomme la région : sans « aria-labelledby », la section n'est pour un lecteur d'écran
      qu'un bloc anonyme parmi d'autres, et rien ne permet d'y naviguer directement.
    -->
    <section class="ts-carte" aria-labelledby="titre-interpretation">
      <div class="ts-carte__entete">
        <h2 id="titre-interpretation">{{ t('ecran.panneau-interpretation.aide-a-l-interpretation') }}</h2>
        <span class="ts-etiquette">{{ t('ecran.panneau-interpretation.aide-a-la-decision-ne-remplace-pas-le-jugement') }}</span>
      </div>

      <div class="ts-carte__corps">
        @if (service.decision(); as decision) {
          <div class="consentement">
            <div class="consentement__ligne">
              <div>
                <p class="ts-lecteur-ecran" id="etat-consentement">{{ t('ecran.panneau-interpretation.etat-du-consentement') }}</p>
                <strong aria-describedby="etat-consentement">
                  @if (!decision.sollicite) {
                    {{ t('ecran.panneau-interpretation.consentement-non-recueilli') }}
                  } @else if (decision.accorde) {
                    {{ t('ecran.panneau-interpretation.consentement-accorde') }}
                  } @else {
                    {{ t('ecran.panneau-interpretation.aide-automatisee-refusee-par-la-personne') }}
                  }
                </strong>
                <p class="vide">
                  @if (!decision.sollicite) {
                    {{ t('ecran.panneau-interpretation.la-question-n-a-jamais-ete-posee') }}
                  } @else if (decision.empechementDeLAutorisationIa && decision.accorde) {
                    <!-- Le consentement n'est pas en cause : le dire, sinon on la solliciterait de nouveau. -->
                    {{ t('ecran.panneau-interpretation.cette-personne-accepte-une-relecture') }}
                  } @else if (!decision.lectureActuellementPossible && decision.accorde) {
                    {{ t('ecran.panneau-interpretation.cette-personne-accepte-une-relecture-mais') }}
                  } @else if (decision.note) {
                    {{ decision.note }}
                  }
                </p>
                <p class="synthese__signature">
                  {{ t('ecran.panneau-interpretation.redacteur-configure', { redacteurConfigure: decision.redacteurConfigure }) }}
                  @if (decision.redacteurTransmetHorsDuParc) {
                    {{ t('ecran.panneau-interpretation.transmet-des-donnees-hors-de-l-etablissement') }}
                  } @else {
                    {{ t('ecran.panneau-interpretation.aucune-donnee-ne-sort-du-parc') }}
                  }
                  @if (decision.redacteurFondeSurUnModele) {
                    {{ t('ecran.panneau-interpretation.modele-d-intelligence-artificielle-soumis') }}
                  } @else {
                    {{ t('ecran.panneau-interpretation.regles-deterministes-qui-ne-sont-pas') }}
                  }
                </p>
                @if (decision.empechementDeLAutorisationIa; as empechement) {
                  <p class="ts-avis ts-avis--avertissement" role="status">
                    {{ t('ecran.panneau-interpretation.aucune-nouvelle-lecture-ne-peut-etre-demandee', { empechement }) }}
                  </p>
                }
              </div>

              @if (peutRecueillir()) {
                <button type="button" class="ts-bouton" (click)="basculerLeConsentement()">
                  {{ t(consentementOuvert() ? 'ecran.panneau-interpretation.annuler' : 'ecran.panneau-interpretation.recueillir-la-decision') }}
                </button>
              }
            </div>

            @if (consentementOuvert()) {
              <form class="consentement__choix" (ngSubmit)="enregistrerLeConsentement()">
                <label for="consentement-accorde">
                  <input
                    id="consentement-accorde"
                    type="checkbox"
                    name="accorde"
                    [(ngModel)]="formConsentement.accorde"
                  />
                  <span>
                    {{ t('ecran.panneau-interpretation.la-personne-accepte-qu-une-aide-automatisee') }}
                  </span>
                </label>

                <label for="consentement-distant">
                  <input
                    id="consentement-distant"
                    type="checkbox"
                    name="autoriseLeRedacteurDistant"
                    [disabled]="!formConsentement.accorde"
                    [(ngModel)]="formConsentement.autoriseLeRedacteurDistant"
                  />
                  <span>
                    {{ t('ecran.panneau-interpretation.elle-accepte-en-outre-que-ses-donnees') }}
                  </span>
                </label>

                <div class="champ">
                  <label for="consentement-note">{{ t('ecran.panneau-interpretation.note-facultatif') }}</label>
                  <textarea
                    id="consentement-note"
                    class="ts-champ__controle"
                    name="note"
                    rows="2"
                    maxlength="512"
                    [(ngModel)]="formConsentement.note"
                  ></textarea>
                </div>

                <div class="actions">
                  <button type="submit" class="ts-bouton">{{ t('ecran.panneau-interpretation.consigner-la-decision') }}</button>
                </div>
              </form>
            }
          </div>
        }

        @if (service.messageDIndisponibilite(); as message) {
          <p class="indisponible" role="alert">
            <span>{{ message }}</span>
            <button type="button" class="ts-bouton" (click)="demander()">
              {{ t('ecran.panneau-interpretation.reessayer') }}
            </button>
          </p>
        }

        @if (peutDemander() && service.decision()?.lectureActuellementPossible) {
          <form class="ts-formulaire demande" (ngSubmit)="demander()">
            <div class="ts-champ">
              <label class="ts-champ__intitule" for="lecture-motif">{{ t('ecran.panneau-interpretation.motif-de-la-demande-facultatif') }}</label>
              <input
                id="lecture-motif"
                class="ts-champ__controle"
                name="motif"
                maxlength="300"
                [(ngModel)]="motif"
                aria-describedby="lecture-motif-aide"
              />
              <span class="vide" id="lecture-motif-aide">
                {{ t('ecran.panneau-interpretation.tousse-depuis-trois-jours-ne-se-lit-pas-comme') }}
              </span>
            </div>

            <div class="ts-champ">
              <label class="ts-champ__intitule" for="lecture-fenetre">{{ t('ecran.panneau-interpretation.fenetre-lue') }}</label>
              <select id="lecture-fenetre" class="ts-champ__controle" name="jours" [(ngModel)]="jours">
                <option [value]="7">{{ t('ecran.panneau-interpretation.7-derniers-jours') }}</option>
                <option [value]="14">{{ t('ecran.panneau-interpretation.14-derniers-jours') }}</option>
                <option [value]="30">{{ t('ecran.panneau-interpretation.30-derniers-jours') }}</option>
                <option [value]="90">{{ t('ecran.panneau-interpretation.90-derniers-jours') }}</option>
              </select>
            </div>

            <div class="ts-formulaire__actions">
              <button type="submit" class="ts-bouton" [disabled]="service.enRedaction()">
                {{ t(service.enRedaction() ? 'ecran.panneau-interpretation.lecture-en-cours' : 'ecran.panneau-interpretation.demander-une-lecture') }}
              </button>
            </div>
          </form>
        }

        <p class="ts-lecteur-ecran" role="status">{{ annonce() }}</p>

        @if (service.syntheses().length === 0) {
          <p class="vide">{{ t('ecran.panneau-interpretation.aucune-lecture-n-a-encore-ete-produite') }}</p>
        } @else {
          @for (synthese of service.syntheses(); track synthese.identifiant) {
            <article class="synthese" [class.synthese--perimee]="synthese.perimee">
              <div class="synthese__entete">
                <span
                  class="synthese__niveau"
                  [class]="'synthese__niveau synthese__niveau--' + ton(synthese.niveau)"
                >{{ synthese.niveauLibelle }}</span>
                <span class="vide">
                  {{ synthese.declencheur }} · {{ synthese.redigeeA | date: 'medium' }}
                  @if (synthese.perimee) {
                    {{ t('ecran.panneau-interpretation.lecture-ancienne-d-autres-donnees-ont-pu') }}
                  }
                </span>
              </div>

              <p class="revue" [class.revue--attente]="!synthese.statuee">
                <strong>{{ synthese.etat }}</strong>
                @if (synthese.revue?.commentaire) {
                  <span>— {{ synthese.revue?.commentaire }}</span>
                }
                @if (!synthese.statuee) {
                  <span>
                    {{ t('ecran.panneau-interpretation.cette-lecture-ne-fonde-aucune-decision-tant-qu') }}
                  </span>
                }
              </p>

              <p class="synthese__resume">{{ synthese.resume }}</p>

              @if (synthese.observations.length > 0) {
                <div class="bloc">
                  <h4>{{ t('ecran.panneau-interpretation.ce-qui-a-ete-observe') }}</h4>
                  <ul>
                    @for (observation of synthese.observations; track observation.sujet + observation.constat) {
                      <li class="observation">
                        <strong>{{ observation.sujet }}</strong> — {{ observation.constat }}
                        <span class="observation__appui">{{ t('ecran.panneau-interpretation.appui', { appui: observation.appui }) }}</span>
                      </li>
                    }
                  </ul>
                </div>
              }

              @if (synthese.pistes.length > 0) {
                <div class="bloc">
                  <h4>{{ t('ecran.panneau-interpretation.pistes-proposees-a-confirmer-par-examen') }}</h4>
                  <ul>
                    @for (piste of synthese.pistes; track piste.intitule) {
                      <li class="piste">
                        <strong>{{ piste.intitule }}</strong>
                        <span class="ts-etiquette">{{ piste.certitude }}</span>
                        <p class="observation__appui">{{ piste.raisonnement }}</p>
                        <span class="observation__appui">{{ t('ecran.panneau-interpretation.a-verifier') }}</span>
                        <ul class="piste__verifier">
                          @for (element of piste.elementsAVerifier; track element) {
                            <li>{{ element }}</li>
                          }
                        </ul>
                      </li>
                    }
                  </ul>
                </div>
              }

              @if (synthese.recommandations.length > 0) {
                <div class="bloc">
                  <h4>{{ t('ecran.panneau-interpretation.suites-proposees') }}</h4>
                  <ol>
                    @for (suite of synthese.recommandations; track suite.libelle; let rang = $index) {
                      <li class="suite">
                        <div class="suite__texte">
                          <strong>{{ suite.libelle }}</strong>
                          <span class="suite__delai"> — {{ delai(suite.delaiEnHeures) }}</span>
                          <p class="observation__appui">{{ suite.justification }}</p>
                        </div>
                        @if (peutDemander() && synthese.opposable) {
                          <button
                            type="button"
                            class="ts-bouton"
                            (click)="retenir(synthese, rang, suite.libelle)"
                          >
                            {{ t('ecran.panneau-interpretation.retenir-et-ouvrir-une-tache') }}
                          </button>
                        }
                      </li>
                    }
                  </ol>
                </div>
              }

              @if (peutStatuer() && !synthese.statuee) {
                <div class="actions">
                  <button type="button" class="ts-bouton" (click)="statuer(synthese, 'VALIDEE')">
                    {{ t('ecran.panneau-interpretation.valider') }}
                  </button>
                  <button
                    #declencheurCorrection
                    type="button"
                    class="ts-bouton ts-bouton--discret"
                    [attr.aria-expanded]="revueOuverte(synthese) === 'CORRIGEE'"
                    (click)="ouvrirLaRevue(synthese, 'CORRIGEE', declencheurCorrection)"
                  >
                    {{ t('ecran.panneau-interpretation.corriger') }}
                  </button>
                  <button
                    #declencheurEcart
                    type="button"
                    class="ts-bouton ts-bouton--discret"
                    [attr.aria-expanded]="revueOuverte(synthese) === 'ECARTEE'"
                    (click)="ouvrirLaRevue(synthese, 'ECARTEE', declencheurEcart)"
                  >
                    {{ t('ecran.panneau-interpretation.ecarter') }}
                  </button>
                </div>
                <!--
                  Corriger ou écarter sans motif est refusé par le domaine : sans lui, la personne suivante
                  verrait une lecture barrée sans savoir ce qui clochait. Le motif se saisit sous les gestes.
                -->
                @if (revueOuverte(synthese); as statut) {
                  <ts-saisie-dans-le-flux
                    [identifiant]="'revue-' + synthese.identifiant"
                    [titre]="t(statut === 'CORRIGEE' ? 'ecran.panneau-interpretation.que-corrigez-vous-dans-cette-lecture' : 'ecran.panneau-interpretation.pourquoi-ecartez-vous-cette-lecture')"
                    [champs]="champsDeLaRevue()"
                    [origine]="origineDeLaRevue"
                    (confirme)="statuer(synthese, statut, $event['motif'])"
                    (annule)="revue.set(null)"
                  />
                }
              }

              <span class="synthese__signature">
                {{ t('ecran.panneau-interpretation.redigee-par-donnee-s-lue', { signature: synthese.signature, sourcesLues: synthese.sourcesLues, fenetreDebut: (synthese.fenetreDebut | date: 'shortDate'), fenetreFin: (synthese.fenetreFin | date: 'shortDate') }) }}
              </span>
            </article>
          }
        }
      </div>
    </section>
  `,
})
export class PanneauInterpretation {
  protected readonly t = libellesDeLEcran({ ...LIBELLES_PANNEAU_INTERPRETATION, ...LIBELLES_MODELES_SANTE });
  readonly identifiant = input.required<string>();
  /** Le pilotage clinique lit et ne provoque rien : c'est la règle du domaine, redite à l'écran. */
  readonly peutDemander = input(true);
  readonly peutStatuer = input(true);
  readonly peutRecueillir = input(true);

  protected readonly service = inject(ServiceInterpretation);
  private readonly notifications = inject(Notifications);

  protected readonly consentementOuvert = signal(false);
  protected readonly annonce = signal('');
  protected motif = '';
  protected jours = 14;

  protected formConsentement = {
    accorde: true,
    autoriseLeRedacteurDistant: false,
    note: '',
  };

  constructor() {
    effect(() => {
      const usager = this.identifiant();
      void this.service.chargerLesSyntheses(usager);
      /*
       * La décision de consentement n'est demandée qu'à qui a le titre de la lire.
       *
       * Le domaine la réserve au soin et à l'inscription : c'est une décision de la personne sur
       * le traitement de ses renseignements, pas une donnée de pilotage. L'appeler quand même
       * ferait répondre 403 au serveur — et un écran semé de refus finit par faire croire que
       * l'application est cassée, alors qu'elle applique sa règle.
       */
      if (this.peutRecueillir()) {
        void this.service.chargerLaDecision(usager);
      }
    });
  }

  protected ton(niveau: string): string {
    return tonDePreoccupation(niveau);
  }

  protected delai(heures: number): string {
    return delaiLisible(heures, this.t);
  }

  protected basculerLeConsentement(): void {
    const decision = this.service.decision();
    if (decision) {
      this.formConsentement = {
        accorde: decision.accorde,
        autoriseLeRedacteurDistant: decision.autoriseLeRedacteurDistant,
        note: decision.note ?? '',
      };
    }
    this.consentementOuvert.set(!this.consentementOuvert());
  }

  protected async enregistrerLeConsentement(): Promise<void> {
    try {
      await this.service.consigner(this.identifiant(), {
        accorde: this.formConsentement.accorde,
        // Refuser l'aide et autoriser le rédacteur distant se contrediraient : le domaine le
        // refuse, et l'écran ne doit pas laisser composer la contradiction.
        autoriseLeRedacteurDistant:
          this.formConsentement.accorde && this.formConsentement.autoriseLeRedacteurDistant,
        note: this.formConsentement.note || null,
      });
      this.consentementOuvert.set(false);
      this.annonce.set(this.t('ecran.panneau-interpretation.decision-de-consentement-consignee'));
    } catch {
      // Le refus du serveur a déjà été présenté par l'intercepteur.
    }
  }

  protected async demander(): Promise<void> {
    try {
      await this.service.demanderUneLecture(this.identifiant(), this.jours, this.motif || null);
      this.annonce.set(this.t('ecran.panneau-interpretation.lecture-produite-elle-attend-votre-revue'));
      this.motif = '';
    } catch {
      this.annonce.set(this.t('ecran.panneau-interpretation.la-lecture-n-a-pas-pu-etre-produite'));
    }
  }

  /** Le motif d'une correction ou d'un écart, ouvert sous la lecture qu'il touche; une seule revue à la fois. */
  protected readonly revue = signal<{ synthese: string; statut: 'CORRIGEE' | 'ECARTEE' } | null>(null);
  protected origineDeLaRevue: HTMLElement | null = null;

  protected readonly champsDeLaRevue = computed<readonly ChampDeSaisie[]>(() => [
    { nom: 'motif', libelle: this.t('ecran.panneau-interpretation.motif-de-la-revue'), nature: 'zone', obligatoire: true, longueurMax: 1000 },
  ]);

  protected revueOuverte(synthese: Synthese): 'CORRIGEE' | 'ECARTEE' | null {
    const revue = this.revue();
    return revue?.synthese === synthese.identifiant ? revue.statut : null;
  }

  protected ouvrirLaRevue(synthese: Synthese, statut: 'CORRIGEE' | 'ECARTEE', declencheur: HTMLElement): void {
    this.origineDeLaRevue = declencheur;
    this.revue.set(this.revueOuverte(synthese) === statut ? null : { synthese: synthese.identifiant, statut });
  }

  protected async statuer(
    synthese: Synthese,
    statut: 'VALIDEE' | 'CORRIGEE' | 'ECARTEE',
    commentaire: string | null = null,
  ): Promise<void> {
    try {
      await this.service.statuer(synthese.identifiant, statut, commentaire);
      this.revue.set(null);
      this.annonce.set(this.t('ecran.panneau-interpretation.revue-enregistree'));
    } catch {
      // Présenté par l'intercepteur; le motif saisi reste ouvert pour être corrigé.
    }
  }

  protected async retenir(synthese: Synthese, rang: number, libelle: string): Promise<void> {
    try {
      const tache = await this.service.retenirUneSuite(synthese.identifiant, rang);
      this.notifications.succes(
        tache.dejaOuverte
          ? this.t('ecran.panneau-interpretation.avait-deja-ete-retenue-la-tache-existe', { libelle })
          : this.t('ecran.panneau-interpretation.tache-ouverte', { tache: tache.libelle }),
      );
      this.annonce.set(this.t(tache.dejaOuverte ? 'ecran.panneau-interpretation.tache-deja-ouverte' : 'ecran.panneau-interpretation.tache-ouverte-2'));
    } catch {
      // Présenté par l'intercepteur.
    }
  }
}
