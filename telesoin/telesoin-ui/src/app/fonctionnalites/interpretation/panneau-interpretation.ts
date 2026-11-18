import { DatePipe } from '@angular/common';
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
  imports: [FormsModule, DatePipe],
  styleUrl: './interpretation.css',
  template: `
    <!--
      Le titre nomme la région : sans « aria-labelledby », la section n'est pour un lecteur d'écran
      qu'un bloc anonyme parmi d'autres, et rien ne permet d'y naviguer directement.
    -->
    <section class="ts-carte" aria-labelledby="titre-interpretation">
      <div class="ts-carte__entete">
        <h2 id="titre-interpretation">Aide à l'interprétation</h2>
        <span class="ts-etiquette">Aide à la décision — ne remplace pas le jugement clinique</span>
      </div>

      <div class="ts-carte__corps">
        @if (service.decision(); as decision) {
          <div class="consentement">
            <div class="consentement__ligne">
              <div>
                <p class="ts-lecteur-ecran" id="etat-consentement">État du consentement</p>
                <strong aria-describedby="etat-consentement">
                  @if (!decision.sollicite) {
                    Consentement non recueilli
                  } @else if (decision.accorde) {
                    Consentement accordé
                  } @else {
                    Aide automatisée refusée par la personne
                  }
                </strong>
                <p class="vide">
                  @if (!decision.sollicite) {
                    La question n'a jamais été posée à cette personne. Aucune lecture ne sera
                    produite tant qu'elle ne l'aura pas été.
                  } @else if (decision.empechementDeLAutorisationIa && decision.accorde) {
                    <!-- Le consentement n'est pas en cause : le dire, sinon on la solliciterait de nouveau. -->
                    Cette personne accepte une relecture automatisée; c'est l'établissement qui n'est
                    pas autorisé à la faire rédiger par un modèle d'IA.
                  } @else if (!decision.lectureActuellementPossible && decision.accorde) {
                    Cette personne accepte une relecture, mais refuse que ses données sortent de
                    l'établissement. Le rédacteur configuré transmet hors du parc.
                  } @else if (decision.note) {
                    {{ decision.note }}
                  }
                </p>
                <p class="synthese__signature">
                  Rédacteur configuré&nbsp;: {{ decision.redacteurConfigure }}
                  @if (decision.redacteurTransmetHorsDuParc) {
                    — transmet des données hors de l'établissement
                  } @else {
                    — aucune donnée ne sort du parc
                  }
                  @if (decision.redacteurFondeSurUnModele) {
                    · modèle d'intelligence artificielle, soumis à l'autorisation de l'organisme
                  } @else {
                    · règles déterministes, qui ne sont pas de l'intelligence artificielle
                  }
                </p>
                @if (decision.empechementDeLAutorisationIa; as empechement) {
                  <p class="ts-avis ts-avis--avertissement" role="status">
                    Aucune nouvelle lecture ne peut être demandée&nbsp;: {{ empechement }} (Contrat 10.26).
                    Les lectures déjà produites restent consultables et se relisent comme avant.
                  </p>
                }
              </div>

              @if (peutRecueillir()) {
                <button type="button" class="ts-bouton ts-bouton--compact" (click)="basculerLeConsentement()">
                  {{ consentementOuvert() ? 'Annuler' : 'Recueillir la décision' }}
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
                    La personne accepte qu'une aide automatisée relise son dossier.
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
                    Elle accepte en outre que ses données, dépouillées de son nom et de son numéro
                    d'assurance maladie, soient transmises à un rédacteur hébergé hors de
                    l'établissement.
                  </span>
                </label>

                <div class="champ">
                  <label for="consentement-note">Note (facultatif)</label>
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
                  <button type="submit" class="ts-bouton">Consigner la décision</button>
                </div>
              </form>
            }
          </div>
        }

        @if (service.messageDIndisponibilite(); as message) {
          <p class="indisponible" role="alert">
            <span>{{ message }}</span>
            <button type="button" class="ts-bouton ts-bouton--compact" (click)="demander()">
              Réessayer
            </button>
          </p>
        }

        @if (peutDemander() && service.decision()?.lectureActuellementPossible) {
          <form class="demande" (ngSubmit)="demander()">
            <div class="champ">
              <label for="lecture-motif">Motif de la demande (facultatif)</label>
              <input
                id="lecture-motif"
                class="ts-champ__controle"
                name="motif"
                maxlength="300"
                [(ngModel)]="motif"
                aria-describedby="lecture-motif-aide"
              />
              <span class="vide" id="lecture-motif-aide">
                « Tousse depuis trois jours » ne se lit pas comme un bilan de routine.
              </span>
            </div>

            <div class="champ">
              <label for="lecture-fenetre">Fenêtre lue</label>
              <select id="lecture-fenetre" class="ts-champ__controle" name="jours" [(ngModel)]="jours">
                <option [value]="7">7 derniers jours</option>
                <option [value]="14">14 derniers jours</option>
                <option [value]="30">30 derniers jours</option>
                <option [value]="90">90 derniers jours</option>
              </select>
            </div>

            <button type="submit" class="ts-bouton" [disabled]="service.enRedaction()">
              {{ service.enRedaction() ? 'Lecture en cours…' : 'Demander une lecture' }}
            </button>
          </form>
        }

        <p class="ts-lecteur-ecran" role="status">{{ annonce() }}</p>

        @if (service.syntheses().length === 0) {
          <p class="vide">Aucune lecture n'a encore été produite pour ce dossier.</p>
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
                    · lecture ancienne, d'autres données ont pu survenir depuis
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
                    — cette lecture ne fonde aucune décision tant qu'une personne soignante ne l'a
                    pas relue.
                  </span>
                }
              </p>

              <p class="synthese__resume">{{ synthese.resume }}</p>

              @if (synthese.observations.length > 0) {
                <div class="bloc">
                  <h4>Ce qui a été observé</h4>
                  <ul>
                    @for (observation of synthese.observations; track observation.sujet + observation.constat) {
                      <li class="observation">
                        <strong>{{ observation.sujet }}</strong> — {{ observation.constat }}
                        <span class="observation__appui">Appui&nbsp;: {{ observation.appui }}</span>
                      </li>
                    }
                  </ul>
                </div>
              }

              @if (synthese.pistes.length > 0) {
                <div class="bloc">
                  <h4>Pistes proposées — à confirmer par examen clinique</h4>
                  <ul>
                    @for (piste of synthese.pistes; track piste.intitule) {
                      <li class="piste">
                        <strong>{{ piste.intitule }}</strong>
                        <span class="ts-etiquette">{{ piste.certitude }}</span>
                        <p class="observation__appui">{{ piste.raisonnement }}</p>
                        <span class="observation__appui">À vérifier&nbsp;:</span>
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
                  <h4>Suites proposées</h4>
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
                            class="ts-bouton ts-bouton--compact"
                            (click)="retenir(synthese, rang, suite.libelle)"
                          >
                            Retenir et ouvrir une tâche
                          </button>
                        }
                      </li>
                    }
                  </ol>
                </div>
              }

              @if (peutStatuer() && !synthese.statuee) {
                <div class="actions">
                  <button type="button" class="ts-bouton ts-bouton--compact" (click)="statuer(synthese, 'VALIDEE')">
                    Valider
                  </button>
                  <button
                    type="button"
                    class="ts-bouton ts-bouton--discret ts-bouton--compact"
                    (click)="statuer(synthese, 'CORRIGEE')"
                  >
                    Corriger
                  </button>
                  <button
                    type="button"
                    class="ts-bouton ts-bouton--discret ts-bouton--compact"
                    (click)="statuer(synthese, 'ECARTEE')"
                  >
                    Écarter
                  </button>
                </div>
              }

              <span class="synthese__signature">
                Rédigée par {{ synthese.signature }} · {{ synthese.sourcesLues }} donnée(s) lue(s)
                du {{ synthese.fenetreDebut | date: 'shortDate' }} au
                {{ synthese.fenetreFin | date: 'shortDate' }}
              </span>
            </article>
          }
        }
      </div>
    </section>
  `,
})
export class PanneauInterpretation {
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
    return delaiLisible(heures);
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
      this.annonce.set('Décision de consentement consignée.');
    } catch {
      // Le refus du serveur a déjà été présenté par l'intercepteur.
    }
  }

  protected async demander(): Promise<void> {
    try {
      await this.service.demanderUneLecture(this.identifiant(), this.jours, this.motif || null);
      this.annonce.set('Lecture produite. Elle attend votre revue.');
      this.motif = '';
    } catch {
      this.annonce.set("La lecture n'a pas pu être produite.");
    }
  }

  protected async statuer(
    synthese: Synthese,
    statut: 'VALIDEE' | 'CORRIGEE' | 'ECARTEE',
  ): Promise<void> {
    let commentaire: string | null = null;
    if (statut !== 'VALIDEE') {
      commentaire = window.prompt(
        statut === 'CORRIGEE'
          ? 'Que corrigez-vous dans cette lecture ?'
          : 'Pourquoi écartez-vous cette lecture ?',
      );
      // Corriger ou écarter sans motif est refusé par le domaine : sans lui, la personne suivante
      // verrait une lecture barrée sans savoir ce qui clochait.
      if (!commentaire) {
        return;
      }
    }
    try {
      await this.service.statuer(synthese.identifiant, statut, commentaire);
      this.annonce.set('Revue enregistrée.');
    } catch {
      // Présenté par l'intercepteur.
    }
  }

  protected async retenir(synthese: Synthese, rang: number, libelle: string): Promise<void> {
    try {
      const tache = await this.service.retenirUneSuite(synthese.identifiant, rang);
      this.notifications.succes(
        tache.dejaOuverte
          ? `« ${libelle} » avait déjà été retenue : la tâche existe.`
          : `Tâche ouverte : « ${tache.libelle} ».`,
      );
      this.annonce.set(tache.dejaOuverte ? 'Tâche déjà ouverte.' : 'Tâche ouverte.');
    } catch {
      // Présenté par l'intercepteur.
    }
  }
}
