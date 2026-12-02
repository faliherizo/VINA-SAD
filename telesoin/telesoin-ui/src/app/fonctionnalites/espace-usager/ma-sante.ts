import { DateRegionale } from '../../noyau/formats-regionaux';
import {
  ChangeDetectionStrategy,
  Component,
  effect,
  inject,
  input,
  signal,
} from '@angular/core';
import { HttpClient } from '@angular/common/http';
import { firstValueFrom } from 'rxjs';

import { urlApi } from '../../noyau/configuration';
import { ContexteUtilisateur } from '../../noyau/contexte-utilisateur';
import { Notifications } from '../../noyau/notifications';
import {
  DecisionDeConsentement,
  DossierDeSante,
  ExtraitDeSynthese,
  delaiLisible,
  tonDeGravite,
  tonDePreoccupation,
} from '../../partage/modeles-sante';
import { ServiceInterpretation } from '../interpretation/service-interpretation';
import { libellesDeLEcran } from '../../noyau/libelles';
import { LIBELLES_MA_SANTE } from './libelles-ma-sante';
import { LIBELLES_MODELES_SANTE } from '../../partage/libelles-modeles-sante';

/**
 * « Ma santé » — ce que la personne suivie voit de son propre dossier.
 *
 * <p>Trois différences avec l'écran soignant, et chacune est une décision :
 *
 * <ul>
 *   <li><strong>lecture seule</strong>. Aucun bouton de saisie, aucune adresse d'écriture : le
 *       téléphone d'une personne suivie n'est pas le lieu où l'on consigne un diagnostic ;</li>
 *   <li><strong>les allergies d'abord</strong>, en toutes lettres. C'est l'écran qu'on montre à
 *       l'urgence, et c'est la seule information dont l'omission peut coûter une vie ;</li>
 *   <li>le <strong>rapport de santé n'apparaît qu'après relecture</strong> par l'équipe de soins,
 *       et sans les pistes cliniques. Présenter une lecture automatique évoquant une décompensation
 *       avant qu'aucun soignant ne l'ait vue, c'est laisser une nuit d'inquiétude devant une phrase
 *       que personne ne peut expliquer.</li>
 * </ul>
 */
@Component({
  selector: 'ts-ma-sante',
  changeDetection: ChangeDetectionStrategy.OnPush,
  imports: [DateRegionale],
  styles: `
    .bloc {
      margin-bottom: var(--ts-espace-5);
    }

    .liste {
      list-style: none;
      margin: 0;
      padding: 0;
      display: flex;
      flex-direction: column;
      gap: var(--ts-espace-2);
    }

    .ligne {
      padding: var(--ts-espace-4);
      border: 1px solid var(--ts-bordure);
      border-radius: var(--ts-rayon-m);
      background: var(--ts-surface);
      min-width: 0;
      overflow-wrap: anywhere;
    }

    .ligne strong {
      display: block;
      font-size: var(--ts-taille-m);
    }

    .ligne__detail {
      margin: var(--ts-espace-1) 0 0;
      color: var(--ts-texte-attenue);
    }

    .criticite {
      display: inline-flex;
      align-items: center;
      gap: 0.4em;
      margin-left: 0.4em;
      padding: 0.15em 0.65em;
      border: 1px solid;
      border-radius: var(--ts-rayon-rond);
      font-size: var(--ts-taille-s);
      font-weight: var(--ts-graisse-moyenne);
    }

    .criticite--critique { border-color: var(--ts-critique); background: var(--ts-critique-fond); color: var(--ts-critique); }
    .criticite--grave { border-color: var(--ts-urgente); background: var(--ts-urgente-fond); color: var(--ts-urgente); }
    .criticite--attention { border-color: var(--ts-vigilance); background: var(--ts-vigilance-fond); color: var(--ts-vigilance); }
    .criticite--neutre { border-color: var(--ts-bordure-forte); background: var(--ts-surface-attenuee); color: var(--ts-texte-attenue); }

    .rapport {
      padding: var(--ts-espace-4);
      border-left: 3px solid var(--ts-accent-contour);
      border-radius: 0 var(--ts-rayon-m) var(--ts-rayon-m) 0;
      background: var(--ts-surface-attenuee);
      margin-bottom: var(--ts-espace-4);
    }

    .rapport__resume {
      margin: var(--ts-espace-2) 0;
      line-height: 1.6;
    }

    .rapport__relu {
      margin-top: var(--ts-espace-3);
      color: var(--ts-texte-attenue);
      font-size: var(--ts-taille-s);
    }

    /* Le bouton de la carte, entre l'explication et le rapport rendu : écarté des deux (ADR-0146). */
    .ts-carte__corps > .ts-bouton {
      margin-block: var(--ts-espace-3);
    }

    /* Cibles à 44 px : cet écran est lu par des personnes âgées, souvent debout. */
    .ts-bouton {
      min-height: 44px;
    }

    .choix {
      display: flex;
      gap: var(--ts-espace-2);
      align-items: flex-start;
      min-height: 44px;
      margin-bottom: var(--ts-espace-2);
      cursor: pointer;
    }

    /*
     * Une case à cocher de 44 px, et non 19.
     *
     * La WCAG 2.2 accepte 24 px lorsque l'espacement autour compense ; cet écran s'adresse à des
     * personnes âgées qui cochent debout, souvent d'une seule main. La case elle-même porte donc
     * la cible, au lieu de compter sur la surface de son libellé.
     */
    .choix input {
      width: 2.75rem;
      height: 2.75rem;
      flex: none;
      accent-color: var(--ts-accent);
    }

    .vide {
      margin: 0;
      color: var(--ts-texte-attenue);
    }
  `,
  template: `
    <section class="ts-carte bloc" aria-labelledby="titre-ma-sante">
      <div class="ts-carte__entete">
        <h2 id="titre-ma-sante">{{ t('ecran.ma-sante.ma-sante') }}</h2>
      </div>

      <div class="ts-carte__corps">
        @if (dossier(); as maSante) {
          <h3>{{ t('ecran.ma-sante.mes-allergies') }}</h3>
          @if (maSante.allergies.allergies.length === 0) {
            <p class="vide">{{ maSante.allergies.statut.libelle }}</p>
          } @else {
            <ul class="liste">
              @for (allergie of maSante.allergies.allergies; track allergie.identifiant) {
                <li class="ligne">
                  <strong>
                    {{ allergie.substance }}
                    <span class="criticite" [class]="'criticite criticite--' + ton(allergie.gravite)">
                      {{ allergie.criticiteLibelle }}
                    </span>
                  </strong>
                  @if (allergie.reaction) {
                    <p class="ligne__detail">{{ allergie.reaction }}</p>
                  }
                </li>
              }
            </ul>
          }

          <h3>{{ t('ecran.ma-sante.mes-problemes-de-sante-suivis') }}</h3>
          @if (problemesActifs(maSante).length === 0) {
            <p class="vide">{{ t('ecran.ma-sante.aucun-probleme-de-sante-consigne-par-votre') }}</p>
          } @else {
            <ul class="liste">
              @for (probleme of problemesActifs(maSante); track probleme.identifiant) {
                <li class="ligne">
                  <strong>{{ probleme.libelle }}</strong>
                  <p class="ligne__detail">
                    {{ t('ecran.ma-sante.constate', { constateA: (probleme.constateA | date: 'longDate') }) }}
                  </p>
                </li>
              }
            </ul>
          }

          <h3>{{ t('ecran.ma-sante.mes-medicaments') }}</h3>
          @if (medicationActive(maSante).length === 0) {
            <p class="vide">{{ t('ecran.ma-sante.aucun-medicament-consigne-par-votre-equipe') }}</p>
          } @else {
            <ul class="liste">
              @for (ligne of medicationActive(maSante); track ligne.identifiant) {
                <li class="ligne">
                  <strong>{{ ligne.denomination }}</strong>
                  <p class="ligne__detail">{{ ligne.posologie }} — {{ ligne.voieLibelle }}</p>
                </li>
              }
            </ul>
          }

          <h3>{{ t('ecran.ma-sante.mes-dernieres-consultations') }}</h3>
          @if (maSante.consultations.length === 0) {
            <p class="vide">{{ t('ecran.ma-sante.aucune-consultation-consignee') }}</p>
          } @else {
            <ul class="liste">
              @for (consultation of maSante.consultations.slice(0, 5); track consultation.identifiant) {
                <li class="ligne">
                  <strong>{{ consultation.typeLibelle }}</strong>
                  <p class="ligne__detail">
                    {{ consultation.motif }} — {{ consultation.realiseeA | date: 'longDate' }}
                  </p>
                  @if (consultation.suite) {
                    <p class="ligne__detail">{{ t('ecran.ma-sante.ce-qui-a-ete-decide', { suite: consultation.suite }) }}</p>
                  }
                </li>
              }
            </ul>
          }
        } @else {
          <p class="vide">{{ t('ecran.ma-sante.vos-informations-de-sante-se-chargent') }}</p>
        }
      </div>
    </section>

    <section class="ts-carte bloc" aria-labelledby="titre-mon-rapport">
      <div class="ts-carte__entete">
        <h2 id="titre-mon-rapport">{{ t('ecran.ma-sante.mon-rapport-de-sante') }}</h2>
      </div>

      <div class="ts-carte__corps">
        <p class="vide">
          {{ t('ecran.ma-sante.apres-avoir-repondu-a-un-questionnaire-vous') }}
        </p>

        <p class="ts-lecteur-ecran" role="status">{{ annonce() }}</p>

        @if (consentement(); as decision) {
          @if (decision.lectureActuellementPossible) {
            <button type="button" class="ts-bouton" [disabled]="demandeEnCours()" (click)="demanderMonRapport()">
              {{ t(demandeEnCours() ? 'ecran.ma-sante.demande-en-cours' : 'ecran.ma-sante.demander-un-rapport-de-sante') }}
            </button>
          } @else {
            <p class="vide">
              @if (decision.empechementDeLAutorisationIa) {
                <!-- Ni refus de sa part ni question oubliée : la personne ne doit pas croire l'un ou l'autre. -->
                {{ t('ecran.ma-sante.votre-etablissement-n-offre-pas-en-ce-moment') }}
              } @else if (!decision.sollicite) {
                {{ t('ecran.ma-sante.votre-equipe-de-soins-ne-vous-a-pas-encore') }}
              } @else {
                {{ t('ecran.ma-sante.vous-avez-refuse-qu-une-aide-automatisee') }}
              }
            </p>
          }
        }

        @if (rapports().length === 0) {
          <p class="vide">{{ t('ecran.ma-sante.aucun-rapport-relu-pour-l-instant') }}</p>
        } @else {
          @for (rapport of rapports(); track rapport.identifiant) {
            <article class="rapport">
              <strong [class]="'criticite criticite--' + tonNiveau(rapport.niveau)">
                {{ rapport.niveauLibelle }}
              </strong>
              <p class="rapport__resume">{{ rapport.resume }}</p>

              @if (rapport.recommandations.length > 0) {
                <h3>{{ t('ecran.ma-sante.ce-qui-est-propose') }}</h3>
                <ul class="liste">
                  @for (suite of rapport.recommandations; track suite.libelle) {
                    <li class="ligne">
                      <strong>{{ suite.libelle }}</strong>
                      <p class="ligne__detail">{{ delai(suite.delaiEnHeures) }}</p>
                    </li>
                  }
                </ul>
              }

              <p class="rapport__relu">
                {{ t('ecran.ma-sante.relu-par-redige', { reluPar: rapport.reluPar, redigeeA: (rapport.redigeeA | date: 'longDate') }) }}
                @if (rapport.commentaireDuRelecteur) {
                  · « {{ rapport.commentaireDuRelecteur }} »
                }
              </p>
            </article>
          }
        }
      </div>
    </section>

    <section class="ts-carte bloc" aria-labelledby="titre-mon-choix">
      <div class="ts-carte__entete">
        <h2 id="titre-mon-choix">{{ t('ecran.ma-sante.mon-choix-sur-l-aide-automatisee') }}</h2>
      </div>

      <div class="ts-carte__corps">
        <p class="vide">
          {{ t('ecran.ma-sante.une-aide-automatisee-peut-relire-vos-mesures') }}
        </p>

        @if (consentement(); as decision) {
          <form (ngSubmit)="enregistrerMonChoix()">
            <label class="choix" for="choix-accorde">
              <input
                id="choix-accorde"
                type="checkbox"
                [checked]="choix.accorde"
                (change)="basculerAccord($event)"
              />
              <span>{{ t('ecran.ma-sante.j-accepte-qu-une-aide-automatisee-relise-mon') }}</span>
            </label>

            <label class="choix" for="choix-distant">
              <input
                id="choix-distant"
                type="checkbox"
                [disabled]="!choix.accorde"
                [checked]="choix.autoriseLeRedacteurDistant"
                (change)="basculerLeDistant($event)"
                aria-describedby="choix-distant-aide"
              />
              <span>
                {{ t('ecran.ma-sante.j-accepte-aussi-que-mes-donnees-sans-mon-nom') }}
                <span class="vide" id="choix-distant-aide">
                  {{ t('ecran.ma-sante.vous-pouvez-accepter-la-premiere-sans-accepter') }}
                </span>
              </span>
            </label>

            <button type="submit" class="ts-bouton">{{ t('ecran.ma-sante.enregistrer-mon-choix') }}</button>
          </form>

          <p class="rapport__relu">
            @if (decision.sollicite) {
              {{ t('ecran.ma-sante.derniere-decision-consignee', { decideA: (decision.decideA | date: 'longDate'), recueilliPar: decision.recueilliPar }) }}
            } @else {
              {{ t('ecran.ma-sante.aucune-decision-n-a-encore-ete-consignee') }}
            }
          </p>
        }
      </div>
    </section>
  `,
})
export class MaSante {
  protected readonly t = libellesDeLEcran({ ...LIBELLES_MA_SANTE, ...LIBELLES_MODELES_SANTE });
  readonly identifiant = input.required<string>();

  private readonly http = inject(HttpClient);
  private readonly interpretation = inject(ServiceInterpretation);
  private readonly notifications = inject(Notifications);
  private readonly contexte = inject(ContexteUtilisateur);

  protected readonly dossier = signal<DossierDeSante | null>(null);
  protected readonly rapports = signal<readonly ExtraitDeSynthese[]>([]);
  protected readonly consentement = signal<DecisionDeConsentement | null>(null);
  protected readonly demandeEnCours = signal(false);
  protected readonly annonce = signal('');

  protected choix = { accorde: false, autoriseLeRedacteurDistant: false };

  constructor() {
    effect(() => {
      const usager = this.identifiant();
      void this.charger(usager);
    });
  }

  /** Le porteur du dossier, non quelqu'un qui le consulte à son titre. */
  private estLUsagerLuiMeme(usager: string): boolean {
    return (
      this.contexte.possedeUnDes('ROLE_TS_USAGER') &&
      this.contexte.utilisateur()?.identifiant === usager
    );
  }

  private async charger(usager: string): Promise<void> {
    try {
      this.dossier.set(
        await firstValueFrom(
          this.http.get<DossierDeSante>(urlApi(`/api/espace-usager/${usager}/sante`)),
        ),
      );
      this.rapports.set(await this.interpretation.mesRapports(usager));

      /*
       * Le consentement ne se demande que pour soi-même.
       *
       * Consentir à ce qu'une machine relise son dossier est une décision personnelle : le domaine
       * la réserve à l'intéressé et à l'équipe qui la recueille, jamais au proche aidant. L'écran
       * la réclamait pourtant pour tout le monde, et le proche recevait « Accès refusé » en ouvrant
       * simplement l'espace de la personne qu'il accompagne. La règle est bonne ; c'était la
       * demande qui ne l'était pas.
       */
      if (this.estLUsagerLuiMeme(usager)) {
        const decision = await this.interpretation.monConsentement(usager);
        this.consentement.set(decision);
        this.choix = {
          accorde: decision.accorde,
          autoriseLeRedacteurDistant: decision.autoriseLeRedacteurDistant,
        };
      }
    } catch {
      // L'intercepteur a informé la personne ; l'écran reste en état vide explicite.
    }
  }

  protected ton(gravite: number): string {
    return tonDeGravite(gravite);
  }

  protected tonNiveau(niveau: string): string {
    return tonDePreoccupation(niveau);
  }

  protected delai(heures: number): string {
    return delaiLisible(heures, this.t);
  }

  protected problemesActifs(dossier: DossierDeSante) {
    return dossier.problemes.filter((probleme) => probleme.actif);
  }

  protected medicationActive(dossier: DossierDeSante) {
    return dossier.medication.filter((ligne) => ligne.active);
  }

  protected basculerAccord(evenement: Event): void {
    const accorde = (evenement.target as HTMLInputElement).checked;
    this.choix = {
      accorde,
      // Refuser l'aide tout en autorisant le rédacteur distant se contredirait : le domaine le
      // refuse, et la case doit suivre plutôt que de laisser composer l'impossible.
      autoriseLeRedacteurDistant: accorde && this.choix.autoriseLeRedacteurDistant,
    };
  }

  protected basculerLeDistant(evenement: Event): void {
    this.choix = {
      ...this.choix,
      autoriseLeRedacteurDistant: (evenement.target as HTMLInputElement).checked,
    };
  }

  protected async enregistrerMonChoix(): Promise<void> {
    try {
      this.consentement.set(
        await this.interpretation.deciderPourMoi(this.identifiant(), {
          accorde: this.choix.accorde,
          autoriseLeRedacteurDistant: this.choix.accorde && this.choix.autoriseLeRedacteurDistant,
        }),
      );
      this.notifications.succes(this.t('ecran.ma-sante.votre-choix-a-ete-enregistre'));
      this.annonce.set(this.t('ecran.ma-sante.votre-choix-a-ete-enregistre'));
    } catch {
      // Présenté par l'intercepteur.
    }
  }

  protected async demanderMonRapport(): Promise<void> {
    this.demandeEnCours.set(true);
    try {
      const accuse = await this.interpretation.demanderMonRapport(this.identifiant());
      this.notifications.succes(accuse.message);
      this.annonce.set(accuse.message);
      this.rapports.set(await this.interpretation.mesRapports(this.identifiant()));
    } catch {
      // Présenté par l'intercepteur — dont le 503, qui invite à réessayer.
    } finally {
      this.demandeEnCours.set(false);
    }
  }
}
