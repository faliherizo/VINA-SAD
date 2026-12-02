import {
  ChangeDetectionStrategy, Component, DestroyRef, ElementRef, computed, effect, inject, input, signal, untracked,
  viewChild,
} from '@angular/core';
import { FormsModule } from '@angular/forms';
import { Router } from '@angular/router';

import { DateRegionale } from '../../noyau/formats-regionaux';
import { libellesDeLEcran } from '../../noyau/libelles';
import { ReleveDesEchanges } from '../messages/releve-des-echanges';
import { AnnonceDuGeste } from './annonce-du-geste';
import { GestionDuGroupe } from './gestion-du-groupe';
import { LIBELLES_ECHANGES_SECURISES } from './libelles-echanges-securises';
import { SalleDEchange } from './salle-d-echange';
import {
  Annuaire, AppelDeFilVu, CodeDeReaction, Discussion, Discussions, FilVu, MessageVu, NatureDuFil, PieceVue, REACTIONS,
  ServiceEchangesSecurises, Trouvaille,
} from './service-echanges-securises';

type Cle = keyof typeof LIBELLES_ECHANGES_SECURISES;

const NATURES: readonly NatureDuFil[] = ['EQUIPE', 'TRANSVERSE', 'A_DEUX'];

/** La clé du libellé d'une valeur codée : « A_DEUX » se lit « a-deux » (CleDeLibelle, ADR-0108). */
function cle(prefixe: string, valeur: string): Cle {
  return `ecran.echanges-securises.${prefixe}.${valeur.toLowerCase().replaceAll('_', '-')}` as Cle;
}

/**
 * Échanges sécurisés entre intervenants et avec les partenaires (addenda 1, Q35; Devis 10.1, 8.4, 8.6; ADR-0182;
 * maquette E16) : la colonne des discussions — groupes d'équipe, groupes transverses, à deux —, le fil ouvert avec ses
 * messages, réponses, réactions et pièces, la rédaction, l'appel, et la gestion d'un groupe transverse.
 *
 * <p>Sous 1024 px, un volet à la fois : la liste, puis le fil, avec « Retour aux discussions »; rien ne se superpose.
 * Les nouveaux messages arrivent par un relevé régulier et s'annoncent poliment (`role="log"`). Rien n'est porté par
 * la seule couleur : un non-lu, un état d'appel, une réaction à soi s'écrivent.
 */
@Component({
  selector: 'ts-echanges-securises',
  changeDetection: ChangeDetectionStrategy.OnPush,
  imports: [DateRegionale, FormsModule, GestionDuGroupe],
  styles: `
    :host { display: block; }
    .introduction, .aide, .meta { margin: 0; color: var(--ts-texte-attenue); font-size: var(--ts-taille-s); overflow-wrap: anywhere; }
    .disposition { display: grid; grid-template-columns: minmax(0, 22rem) minmax(0, 1fr); gap: var(--ts-espace-5); align-items: start; margin-top: var(--ts-espace-5); }
    .retour { display: none; }
    @media (max-width: 63.99rem) {
      .disposition { grid-template-columns: minmax(0, 1fr); }
      .disposition--fil-ouvert .colonne--discussions { display: none; }
      .disposition:not(.disposition--fil-ouvert) .colonne--fil { display: none; }
      .retour { display: inline-flex; }
    }
    .colonne { min-width: 0; }
    .ts-carte__corps { display: grid; gap: var(--ts-espace-3); min-width: 0; }
    .actions { display: flex; flex-wrap: wrap; gap: var(--ts-espace-2); align-items: center; }
    .ts-bouton { min-height: 44px; }
    .ts-champ__controle { min-height: 44px; max-width: 100%; box-sizing: border-box; }
    textarea.ts-champ__controle { width: 100%; min-height: 6rem; }
    /* Une seule colonne qui peut se rétrécir : le choix de fichiers, large par nature, élargissait le formulaire à 320 px. */
    form { display: grid; grid-template-columns: minmax(0, 1fr); gap: var(--ts-espace-2); min-width: 0; }
    .ts-champ { min-width: 0; }
    input[type='file'].ts-champ__controle { width: 100%; }
    h3 { margin: var(--ts-espace-3) 0 var(--ts-espace-2); font-size: var(--ts-taille-m); }
    .liste { list-style: none; margin: 0; padding: 0; display: grid; gap: var(--ts-espace-2); }
    .discussion { display: grid; gap: 2px; width: 100%; min-height: 44px; padding: var(--ts-espace-2) var(--ts-espace-3); border: 1px solid var(--ts-bordure-forte); border-radius: var(--ts-rayon-m); background: var(--ts-surface); color: var(--ts-texte); font: inherit; text-align: left; cursor: pointer; min-width: 0; }
    .discussion[aria-current='true'] { border-color: var(--ts-accent); background: var(--ts-accent-doux); }
    .discussion__tete { display: flex; flex-wrap: wrap; justify-content: space-between; gap: var(--ts-espace-1); }
    .discussion__nom { font-weight: var(--ts-graisse-forte); overflow-wrap: anywhere; }
    .etiquette { font-size: var(--ts-taille-xs); font-weight: var(--ts-graisse-forte); }
    .cases { display: grid; gap: var(--ts-espace-1); border: 0; padding: 0; margin: 0; }
    .case { display: flex; align-items: center; gap: var(--ts-espace-2); min-height: 44px; }
    .case input { width: 24px; height: 24px; }
    .entete-du-fil { display: flex; flex-wrap: wrap; justify-content: space-between; gap: var(--ts-espace-2); align-items: center; }
    .entete-du-fil h2 { margin: 0; overflow-wrap: anywhere; }
    .appel { border: 1px solid var(--ts-bordure-forte); border-radius: var(--ts-rayon-m); padding: var(--ts-espace-3); display: grid; gap: var(--ts-espace-2); }
    .scene { display: grid; grid-template-columns: repeat(auto-fill, minmax(min(12rem, 100%), 1fr)); gap: var(--ts-espace-2); }
    .scene :is(video) { width: 100%; border-radius: var(--ts-rayon-m); background: var(--ts-surface-survol); }
    .messages { list-style: none; margin: 0; padding: 0; display: grid; gap: var(--ts-espace-3); }
    .message { border: 1px solid var(--ts-bordure); border-radius: var(--ts-rayon-m); padding: var(--ts-espace-3); display: grid; gap: var(--ts-espace-2); min-width: 0; background: var(--ts-surface); }
    .message--prive { border-style: dashed; border-color: var(--ts-bordure-forte); }
    .message__tete { display: flex; flex-wrap: wrap; gap: var(--ts-espace-2); align-items: baseline; }
    .message__texte { margin: 0; white-space: pre-wrap; overflow-wrap: anywhere; }
    .message__supprime { margin: 0; font-style: italic; color: var(--ts-texte-attenue); }
    /* Huit pixels entre deux réactions : en deçà, deux cibles voisines se lisent comme une seule (ADR-0146). */
    .reactions { display: flex; flex-wrap: wrap; gap: var(--ts-espace-2); }
    .reaction[aria-pressed='true'] { border-color: var(--ts-accent); background: var(--ts-accent-doux); font-weight: var(--ts-graisse-forte); }
    .pieces { list-style: none; margin: 0; padding: 0; display: flex; flex-wrap: wrap; gap: var(--ts-espace-2); }
    .contexte { display: flex; flex-wrap: wrap; gap: var(--ts-espace-2); align-items: center; padding: var(--ts-espace-2); border-left: 3px solid var(--ts-accent); background: var(--ts-surface-survol); }
    .contexte p { margin: 0; overflow-wrap: anywhere; }
    .entrants { margin-top: var(--ts-espace-4); }
    .entrants h2 { margin: 0; font-size: var(--ts-taille-m); }
  `,
  template: `
    <h1>{{ t('ecran.echanges-securises.titre') }}</h1>
    <p class="introduction">{{ t('ecran.echanges-securises.introduction') }}</p>
    <p class="ts-lecteur-ecran" role="status">{{ annonce() }}</p>

    @if (appelsAilleurs().length > 0) {
      <section class="ts-carte entrants" aria-labelledby="titre-appels-entrants" aria-live="polite">
        <div class="ts-carte__corps">
          <h2 id="titre-appels-entrants">{{ t('ecran.echanges-securises.appels-entrants') }}</h2>
          <div class="actions">
            @for (appel of appelsAilleurs(); track appel.identifiant) {
              <button type="button" class="ts-bouton ts-bouton--principal" (click)="aller(appel.fil)">
                {{ t('ecran.echanges-securises.ouvrir-l-appel', { nom: appel.nomLancePar }) }}
              </button>
            }
          </div>
        </div>
      </section>
    }

    <div class="disposition" [class.disposition--fil-ouvert]="!!fil()">
      <section class="ts-carte colonne colonne--discussions" aria-labelledby="titre-discussions">
        <div class="ts-carte__entete">
          <h2 id="titre-discussions">{{ t('ecran.echanges-securises.discussions') }}</h2>
          @if (nonLus() > 0) {
            <span class="ts-etiquette">{{ t('ecran.echanges-securises.non-lus', { nombre: nonLus() }) }}</span>
          }
        </div>
        <div class="ts-carte__corps">
          <div class="actions">
            @if (etat()?.peutCreerUnGroupe) {
              <button type="button" class="ts-bouton" [attr.aria-expanded]="creation()" (click)="ouvrirLaCreation()">
                {{ t('ecran.echanges-securises.nouveau-groupe') }}
              </button>
            }
            @if (etat()?.peutEcrireADeux) {
              <button type="button" class="ts-bouton" [attr.aria-expanded]="aDeux()" (click)="ouvrirADeux()">
                {{ t('ecran.echanges-securises.ecrire-a-un-collegue') }}
              </button>
            }
          </div>

          @if (creation() && annuaire(); as a) {
            <form novalidate (submit)="$event.preventDefault(); creer()">
              <div class="ts-champ">
                <label class="ts-champ__intitule" for="echanges-nom-du-groupe">{{ t('ecran.echanges-securises.nom-du-groupe') }}</label>
                <input id="echanges-nom-du-groupe" class="ts-champ__controle" name="nom" maxlength="80" required
                       [ngModel]="nomDuGroupe()" (ngModelChange)="nomDuGroupe.set($event)" />
              </div>
              <fieldset class="cases">
                <legend class="ts-champ__intitule">{{ t('ecran.echanges-securises.membres-du-groupe') }}</legend>
                @for (personne of a.collegues; track personne.compte) {
                  <label class="case">
                    <input type="checkbox" [checked]="membres().has(personne.compte)" (change)="basculerMembre(personne.compte)" />
                    {{ personne.nom }}
                  </label>
                }
              </fieldset>
              <div class="actions">
                <button type="submit" class="ts-bouton ts-bouton--principal" [disabled]="!nomDuGroupe().trim()">
                  {{ t('ecran.echanges-securises.creer') }}
                </button>
                <button type="button" class="ts-bouton" (click)="creation.set(false)">{{ t('ecran.echanges-securises.annuler') }}</button>
              </div>
            </form>
          }

          @if (aDeux() && annuaire(); as a) {
            <form novalidate (submit)="$event.preventDefault(); ecrireA()">
              <div class="ts-champ">
                <label class="ts-champ__intitule" for="echanges-collegue">{{ t('ecran.echanges-securises.collegue') }}</label>
                <select id="echanges-collegue" class="ts-champ__controle" name="collegue" [ngModel]="collegue()"
                        (ngModelChange)="collegue.set($event)">
                  <option value="">{{ t('ecran.echanges-securises.choisir-un-collegue') }}</option>
                  @for (personne of a.collegues; track personne.compte) {
                    <option [value]="personne.compte">{{ personne.nom }}</option>
                  }
                </select>
              </div>
              <div class="actions">
                <button type="submit" class="ts-bouton ts-bouton--principal" [disabled]="!collegue()">
                  {{ t('ecran.echanges-securises.ouvrir-le-fil') }}
                </button>
                <button type="button" class="ts-bouton" (click)="aDeux.set(false)">{{ t('ecran.echanges-securises.annuler') }}</button>
              </div>
            </form>
          }

          <form role="search" novalidate (submit)="$event.preventDefault(); rechercher()">
            <div class="ts-champ">
              <label class="ts-champ__intitule" for="echanges-recherche">{{ t('ecran.echanges-securises.rechercher-dans-vos-echanges') }}</label>
              <input id="echanges-recherche" type="search" class="ts-champ__controle" name="recherche"
                     aria-describedby="echanges-recherche-aide" [ngModel]="recherche()" (ngModelChange)="recherche.set($event)" />
              <p id="echanges-recherche-aide" class="aide">{{ t('ecran.echanges-securises.recherche-aide') }}</p>
            </div>
            <div class="actions">
              <button type="submit" class="ts-bouton" [disabled]="recherche().trim().length < 2">
                {{ t('ecran.echanges-securises.rechercher') }}
              </button>
            </div>
          </form>

          @if (trouvailles(); as liste) {
            <h3>{{ t('ecran.echanges-securises.resultats', { nombre: liste.length }) }}</h3>
            @if (liste.length === 0) {
              <p class="aide">{{ t('ecran.echanges-securises.aucun-resultat') }}</p>
            }
            <ul class="liste">
              @for (trouvaille of liste; track trouvaille.message) {
                <li>
                  <button type="button" class="discussion" (click)="aller(trouvaille.fil)">
                    {{ t('ecran.echanges-securises.resultat', { nomDuFil: trouvaille.nomDuFil, auteur: trouvaille.auteur, apercu: trouvaille.apercu }) }}
                  </button>
                </li>
              }
            </ul>
          }

          @if (etat() && etat()!.discussions.length === 0) {
            <p class="aide">{{ t('ecran.echanges-securises.aucune-discussion') }}</p>
          }
          @for (nature of natures; track nature) {
            @if (parNature(nature).length > 0) {
              <h3>{{ t(cleDeNature(nature)) }}</h3>
              <ul class="liste">
                @for (discussion of parNature(nature); track discussion.identifiant) {
                  <li>
                    <button type="button" class="discussion" [attr.aria-current]="discussion.identifiant === fil()?.identifiant"
                            [attr.aria-label]="nomAccessible(discussion)" (click)="aller(discussion.identifiant)">
                      <span class="discussion__tete">
                        <span class="discussion__nom">{{ discussion.nom }}</span>
                        @if (discussion.nonLus > 0) {
                          <span class="etiquette">{{ t('ecran.echanges-securises.non-lus', { nombre: discussion.nonLus }) }}</span>
                        }
                      </span>
                      @if (discussion.appelEnCours) {
                        <span class="etiquette">{{ t('ecran.echanges-securises.appel-en-cours') }}</span>
                      }
                      @if (discussion.archive) {
                        <span class="etiquette">{{ t('ecran.echanges-securises.archive') }}</span>
                      }
                      @if (discussion.apercu) {
                        <span class="meta">{{ discussion.apercu }}</span>
                      }
                      @if (discussion.dernierMessageLe) {
                        <span class="meta">{{ discussion.dernierMessageLe | date: 'short' }} · {{ discussion.dernierAuteur }}</span>
                      }
                    </button>
                  </li>
                }
              </ul>
            }
          }
        </div>
      </section>

      <section class="ts-carte colonne colonne--fil" aria-labelledby="titre-fil">
        @if (fil(); as f) {
          <div class="ts-carte__corps">
            <div class="actions retour">
              <button type="button" class="ts-bouton" (click)="aller(null)">{{ t('ecran.echanges-securises.retour-aux-discussions') }}</button>
            </div>
            <div class="entete-du-fil">
              <div>
                <h2 id="titre-fil">{{ f.nom }}</h2>
                <p class="meta">
                  {{ t(cleDeNature(f.nature)) }} · {{ t('ecran.echanges-securises.personnes', { nombre: actifs(f) }) }}
                  @if (f.archive) {
                    · {{ t('ecran.echanges-securises.archive') }}
                  }
                </p>
              </div>
              <div class="actions">
                @if (f.droits.appeler && !f.appel) {
                  <button type="button" class="ts-bouton" (click)="appeler(false)">{{ t('ecran.echanges-securises.appeler-voix') }}</button>
                  <button type="button" class="ts-bouton" (click)="appeler(true)">{{ t('ecran.echanges-securises.appeler-video') }}</button>
                }
                @if (f.nature === 'TRANSVERSE' && f.droits.gerer) {
                  <button type="button" class="ts-bouton" [attr.aria-expanded]="gestion()" (click)="ouvrirLaGestion()">
                    {{ t('ecran.echanges-securises.gerer-le-groupe') }}
                  </button>
                }
                @if (f.nature === 'TRANSVERSE' && f.droits.ecrire) {
                  <button type="button" class="ts-bouton" (click)="quitterLeGroupe(f)">{{ t('ecran.echanges-securises.quitter-le-groupe') }}</button>
                }
                @if (f.nature === 'A_DEUX' && f.droits.ecrire) {
                  <button type="button" class="ts-bouton" (click)="archiverLeFil(f)">{{ t('ecran.echanges-securises.archiver-le-fil') }}</button>
                }
              </div>
            </div>

            @if (f.appel; as appel) {
              <section class="appel" aria-labelledby="titre-appel">
                <h3 id="titre-appel">{{ t('ecran.echanges-securises.appel', { etat: t(cleDAppel(appel)), presents: appel.presents }) }}</h3>
                @if (appel.entrant) {
                  <p>{{ t('ecran.echanges-securises.appel-entrant', { nom: appel.nomLancePar }) }}</p>
                }
                <div class="actions">
                  @if (appel.monEtat !== 'PRESENT') {
                    <button type="button" class="ts-bouton ts-bouton--principal" (click)="rejoindre(appel)">{{ t('ecran.echanges-securises.rejoindre') }}</button>
                  } @else {
                    <button type="button" class="ts-bouton ts-bouton--principal" (click)="quitterLAppel(appel)">{{ t('ecran.echanges-securises.quitter-l-appel') }}</button>
                  }
                  @if (appel.entrant) {
                    <button type="button" class="ts-bouton" (click)="laisserSonner(appel)">{{ t('ecran.echanges-securises.laisser-sonner') }}</button>
                  }
                  @if (salle.estConnectee()) {
                    <button type="button" class="ts-bouton" [attr.aria-pressed]="!salle.microphone()" (click)="salle.basculerLeMicro()">
                      {{ salle.microphone() ? t('ecran.echanges-securises.couper-le-micro') : t('ecran.echanges-securises.retablir-le-micro') }}
                    </button>
                    <button type="button" class="ts-bouton" [attr.aria-pressed]="salle.camera()" (click)="salle.basculerLaCamera()">
                      {{ salle.camera() ? t('ecran.echanges-securises.couper-la-camera') : t('ecran.echanges-securises.activer-la-camera') }}
                    </button>
                  }
                </div>
                <div #scene class="scene" role="group" [attr.aria-label]="t('ecran.echanges-securises.scene')"></div>
              </section>
            }

            @if (gestion() && annuaire(); as a) {
              <ts-gestion-du-groupe [fil]="f" [annuaire]="a" (change)="apresLaGestion($event)" (fermer)="gestion.set(false)" />
            }

            @if (f.messages.length === 0) {
              <p class="aide">{{ t('ecran.echanges-securises.aucun-message') }}</p>
            }
            <!-- Le journal enveloppe la liste : posé sur la liste même, le rôle « log » orphelinait ses éléments (WCAG 1.3.1). -->
            <div role="log" [attr.aria-label]="t('ecran.echanges-securises.messages-de', { nom: f.nom })">
            <ol class="messages">
              @for (message of f.messages; track message.identifiant) {
                <li>
                  <article class="message" [class.message--prive]="!!message.destination.priveA"
                           [attr.aria-labelledby]="'auteur-' + message.identifiant">
                    <div class="message__tete">
                      <strong [id]="'auteur-' + message.identifiant">{{ message.nomAuteur }}</strong>
                      <span class="meta">{{ t('ecran.echanges-securises.envoye-le', { date: (message.envoyeLe | date: 'short') ?? '' }) }}</span>
                      @if (message.modification.modifie) {
                        <span class="etiquette">{{ t('ecran.echanges-securises.modifie') }}</span>
                      }
                      @if (message.destination.priveA) {
                        <span class="etiquette">{{ t('ecran.echanges-securises.prive-a', { nom: message.destination.nomPriveA ?? '' }) }}</span>
                      }
                    </div>
                    @if (message.destination.repondA; as origine) {
                      <p class="meta">{{ enReponseA(f, origine) }}</p>
                    }
                    @if (message.modification.supprime) {
                      <p class="message__supprime">{{ t('ecran.echanges-securises.supprime-par', { nom: message.modification.nomSupprimePar ?? '' }) }}</p>
                    } @else if (edition() === message.identifiant) {
                      <form novalidate (submit)="$event.preventDefault(); enregistrerLaModification(f, message)">
                        <label class="ts-champ__intitule" [for]="'edition-' + message.identifiant">{{ t('ecran.echanges-securises.texte-du-message') }}</label>
                        <textarea class="ts-champ__controle" [id]="'edition-' + message.identifiant" name="edition" maxlength="4000"
                                  [ngModel]="texteEdite()" (ngModelChange)="texteEdite.set($event)"></textarea>
                        <div class="actions">
                          <button type="submit" class="ts-bouton ts-bouton--principal">{{ t('ecran.echanges-securises.enregistrer') }}</button>
                          <button type="button" class="ts-bouton" (click)="edition.set(null)">{{ t('ecran.echanges-securises.annuler') }}</button>
                        </div>
                      </form>
                    } @else {
                      @if (message.texte) {
                        <p class="message__texte">{{ message.texte }}</p>
                      }
                      @if (message.pieces.length > 0) {
                        <ul class="pieces" [attr.aria-label]="t('ecran.echanges-securises.pieces-jointes')">
                          @for (piece of message.pieces; track piece.identifiant) {
                            <li>
                              <button type="button" class="ts-bouton ts-bouton--compact" (click)="telecharger(f, piece)">
                                {{ t('ecran.echanges-securises.piece', { nom: piece.nom, taille: kio(piece.taille) }) }}
                              </button>
                              @if (piece.analyse === 'NON_ANALYSE') {
                                <span class="meta">{{ t('ecran.echanges-securises.non-analyse') }}</span>
                              }
                            </li>
                          }
                        </ul>
                      }
                      @if (message.acheminement; as a) {
                        <p class="meta">{{ t('ecran.echanges-securises.acheminement', { destinataires: a.destinataires, recus: a.recus, lus: a.lus }) }}</p>
                      }
                      @if (f.droits.ecrire) {
                        <div class="reactions" role="group" [attr.aria-label]="t('ecran.echanges-securises.reactions')">
                          @for (code of reactions; track code) {
                            <button type="button" class="ts-bouton ts-bouton--compact reaction" [attr.aria-pressed]="parMoi(message, code)"
                                    (click)="reagir(f, message, code)">
                              {{ libelleDeReaction(message, code) }}
                            </button>
                          }
                        </div>
                        <div class="actions">
                          <button type="button" class="ts-bouton ts-bouton--compact" (click)="repondre(message, false)">{{ t('ecran.echanges-securises.repondre') }}</button>
                          @if (message.auteur !== f.moi) {
                            <button type="button" class="ts-bouton ts-bouton--compact" (click)="repondre(message, true)">{{ t('ecran.echanges-securises.repondre-en-prive') }}</button>
                          } @else {
                            <button type="button" class="ts-bouton ts-bouton--compact" (click)="editer(message)">{{ t('ecran.echanges-securises.modifier') }}</button>
                          }
                          @if (message.auteur === f.moi || f.droits.gerer) {
                            <button type="button" class="ts-bouton ts-bouton--compact" (click)="supprimer(f, message)">{{ t('ecran.echanges-securises.supprimer') }}</button>
                          }
                        </div>
                      }
                    }
                  </article>
                </li>
              }
            </ol>
            </div>

            @if (f.archive) {
              <p class="aide">{{ t('ecran.echanges-securises.fil-archive') }}</p>
            } @else if (f.droits.ecrire) {
              <form novalidate (submit)="$event.preventDefault(); envoyer(f)">
                @if (reponse(); as origine) {
                  <div class="contexte">
                    <p>{{ privee() ? t('ecran.echanges-securises.reponse-privee-a', { auteur: origine.nomAuteur })
                                   : t('ecran.echanges-securises.reponse-a', { auteur: origine.nomAuteur }) }}</p>
                    <button type="button" class="ts-bouton ts-bouton--compact" (click)="reponse.set(null)">{{ t('ecran.echanges-securises.annuler-la-reponse') }}</button>
                  </div>
                }
                <div class="ts-champ">
                  <label class="ts-champ__intitule" for="echanges-message">{{ t('ecran.echanges-securises.message') }}</label>
                  <textarea #redaction id="echanges-message" class="ts-champ__controle" name="message" maxlength="4000"
                            [ngModel]="texte()" (ngModelChange)="texte.set($event)"></textarea>
                </div>
                <div class="ts-champ">
                  <label class="ts-champ__intitule" for="echanges-pieces">{{ t('ecran.echanges-securises.pieces-jointes') }}</label>
                  <input #choixDePieces id="echanges-pieces" type="file" multiple class="ts-champ__controle"
                         accept=".pdf,.png,.jpg,.jpeg,.txt,application/pdf,image/png,image/jpeg,text/plain"
                         aria-describedby="echanges-pieces-aide" (change)="choisirDesPieces($any($event.target).files)" />
                  <p id="echanges-pieces-aide" class="aide">{{ t('ecran.echanges-securises.pieces-aide') }}</p>
                </div>
                <div class="actions">
                  <button type="submit" class="ts-bouton ts-bouton--principal" [disabled]="!texte().trim() && fichiers().length === 0">
                    {{ t('ecran.echanges-securises.envoyer') }}
                  </button>
                </div>
              </form>
            }
          </div>
        } @else {
          <!-- Dans le corps de la carte, comme le fil : l'état vide garde la marge intérieure de la carte. -->
          <div class="ts-carte__corps">
            <div class="ts-etat-vide">
              <strong id="titre-fil">{{ t('ecran.echanges-securises.choisissez-une-discussion') }}</strong>
              <span>{{ t('ecran.echanges-securises.le-fil-s-ouvre') }}</span>
            </div>
          </div>
        }
      </section>
    </div>
  `,
})
export class EchangesSecurises {
  protected readonly t = libellesDeLEcran(LIBELLES_ECHANGES_SECURISES);
  /** Le relevé : assez fréquent pour qu'une réponse se voie, assez rare pour ne rien coûter. */
  static readonly PERIODE_MS = 15_000;

  private readonly service = inject(ServiceEchangesSecurises);
  private readonly router = inject(Router);
  protected readonly salle = inject(SalleDEchange);
  private readonly releve = inject(ReleveDesEchanges);
  private readonly annonceDuGeste = inject(AnnonceDuGeste);

  /** Le fil ouvert, de l'adresse `/echanges/:fil`. */
  readonly filVise = input<string | undefined>(undefined, { alias: 'fil' });

  protected readonly natures = NATURES;
  protected readonly reactions = REACTIONS;
  protected readonly etat = signal<Discussions | null>(null);
  protected readonly fil = signal<FilVu | null>(null);
  protected readonly annonce = signal('');
  protected readonly annuaire = signal<Annuaire | null>(null);
  protected readonly creation = signal(false);
  protected readonly nomDuGroupe = signal('');
  protected readonly membres = signal<ReadonlySet<string>>(new Set());
  protected readonly aDeux = signal(false);
  protected readonly collegue = signal('');
  protected readonly recherche = signal('');
  protected readonly trouvailles = signal<readonly Trouvaille[] | null>(null);
  protected readonly gestion = signal(false);
  protected readonly texte = signal('');
  protected readonly fichiers = signal<readonly File[]>([]);
  protected readonly reponse = signal<MessageVu | null>(null);
  protected readonly privee = signal(false);
  protected readonly edition = signal<string | null>(null);
  protected readonly texteEdite = signal('');
  protected readonly entrants = signal<readonly AppelDeFilVu[]>([]);

  /** Les appels qui sonnent ailleurs que dans le fil ouvert, où l'appel se montre déjà. */
  protected readonly appelsAilleurs = computed(() =>
    this.entrants().filter((appel) => appel.fil !== this.fil()?.identifiant));

  private readonly scene = viewChild<ElementRef<HTMLElement>>('scene');
  private readonly choixDePieces = viewChild<ElementRef<HTMLInputElement>>('choixDePieces');

  protected readonly nonLus = computed(() => this.etat()?.nonLus ?? 0);

  /** Les discussions dont le nom contient la recherche, sans accents ni casse. */
  private readonly filtrees = computed(() => {
    const terme = normaliser(this.recherche());
    return (this.etat()?.discussions ?? []).filter((une) => normaliser(une.nom).includes(terme));
  });

  constructor() {
    void this.relever();
    const minuterie = setInterval(() => void this.relever(true), EchangesSecurises.PERIODE_MS);
    inject(DestroyRef).onDestroy(() => {
      clearInterval(minuterie);
      void this.salle.sortir();
    });
    effect(() => {
      const vise = this.filVise();
      untracked(() => void this.ouvrir(vise));
    });
    effect(() => {
      const conteneur = this.scene()?.nativeElement;
      this.salle.pistes().forEach((piste) => {
        if (conteneur && !conteneur.contains(piste.element)) {
          piste.element.setAttribute('playsinline', 'true');
          if (!piste.estVideo) piste.element.style.display = 'none';
          conteneur.appendChild(piste.element);
        }
      });
    });
  }

  protected parNature(nature: NatureDuFil): readonly Discussion[] {
    return this.filtrees().filter((une) => une.nature === nature);
  }

  protected cleDeNature(nature: NatureDuFil): Cle {
    return cle('nature', nature);
  }

  protected cleDAppel(appel: AppelDeFilVu): Cle {
    return cle('appel', appel.etat);
  }

  protected nomAccessible(discussion: Discussion): string | null {
    return discussion.nonLus > 0
      ? this.t('ecran.echanges-securises.discussion-non-lus', { nom: discussion.nom, nombre: discussion.nonLus })
      : null;
  }

  protected actifs(fil: FilVu): number {
    return fil.participants.filter((un) => un.actif).length;
  }

  protected kio(taille: number): string {
    return String(Math.max(1, Math.round(taille / 1024)));
  }

  protected parMoi(message: MessageVu, code: CodeDeReaction): boolean {
    return message.reactions.some((une) => une.reaction === code && une.parMoi);
  }

  protected libelleDeReaction(message: MessageVu, code: CodeDeReaction): string {
    const reaction = this.t(cle('reaction', code));
    const nombre = message.reactions.find((une) => une.reaction === code)?.nombre ?? 0;
    return nombre > 0 ? this.t('ecran.echanges-securises.reaction-compte', { reaction, nombre }) : reaction;
  }

  protected enReponseA(fil: FilVu, origine: string): string {
    const message = fil.messages.find((un) => un.identifiant === origine);
    const apercu = !message || message.modification.supprime
      ? this.t('ecran.echanges-securises.message-supprime') : (message.texte ?? '').slice(0, 80);
    return this.t('ecran.echanges-securises.en-reponse-a', { auteur: message?.nomAuteur ?? '', apercu });
  }

  /** La colonne relue, et son nombre de non-lus versé au compte de la barre (US-580). */
  private constater(discussions: Discussions): void {
    this.etat.set(discussions);
    this.releve.constater(discussions.nonLus);
  }

  /** La colonne et le fil ouvert, relus; en fond, un nouveau message d'autrui s'annonce et se marque lu. */
  private async relever(enFond = false): Promise<void> {
    try {
      this.constater(await this.service.discussions(enFond));
      this.entrants.set(await this.service.entrants());
    } catch {
      // Un relevé de fond reste muet; la première lecture, l'intercepteur la présente.
    }
    const ouvert = this.fil();
    if (enFond && ouvert) {
      await this.relire(ouvert.identifiant, true);
    }
  }

  private async relire(identifiant: string, enFond: boolean): Promise<void> {
    const avant = this.fil();
    try {
      const fil = await this.service.lireLeFil(identifiant, enFond);
      const nouveaux = fil.messages.filter((un) => un.auteur !== fil.moi
        && !avant?.messages.some((connu) => connu.identifiant === un.identifiant)).length;
      this.fil.set(fil);
      if (enFond && nouveaux > 0) {
        this.annonce.set(this.t('ecran.echanges-securises.annonce-nouveaux', { nombre: nouveaux, nom: fil.nom }));
        await this.service.marquerLu(fil.identifiant);
      }
    } catch {
      // Présenté par l'intercepteur : un fil hors de portée est introuvable.
    }
  }

  private async ouvrir(identifiant: string | undefined): Promise<void> {
    this.gestion.set(false);
    this.edition.set(null);
    this.reponse.set(null);
    const duGeste = this.annonceDuGeste.prendre();
    if (!identifiant) {
      this.fil.set(null);
      if (duGeste) this.annonce.set(duGeste);
      return;
    }
    try {
      const fil = await this.service.lireLeFil(identifiant);
      this.fil.set(fil);
      this.annonce.set(duGeste ?? this.t('ecran.echanges-securises.annonce-ouvert', { nom: fil.nom }));
      await this.service.marquerLu(identifiant);
      this.constater(await this.service.discussions());
    } catch {
      this.fil.set(null);
    }
  }

  protected aller(fil: string | null, annonce?: string): void {
    this.annonceDuGeste.deposer(annonce);
    void this.router.navigate(fil ? ['/echanges', fil] : ['/echanges']);
  }

  private async chargerLAnnuaire(): Promise<void> {
    if (!this.annuaire()) {
      try {
        this.annuaire.set(await this.service.annuaire());
      } catch {
        // Présenté par l'intercepteur.
      }
    }
  }

  protected async ouvrirLaCreation(): Promise<void> {
    this.aDeux.set(false);
    this.creation.set(!this.creation());
    await this.chargerLAnnuaire();
  }

  protected async ouvrirADeux(): Promise<void> {
    this.creation.set(false);
    this.aDeux.set(!this.aDeux());
    await this.chargerLAnnuaire();
  }

  protected async ouvrirLaGestion(): Promise<void> {
    this.gestion.set(!this.gestion());
    await this.chargerLAnnuaire();
  }

  protected basculerMembre(compte: string): void {
    const membres = new Set(this.membres());
    if (membres.has(compte)) {
      membres.delete(compte);
    } else {
      membres.add(compte);
    }
    this.membres.set(membres);
  }

  protected async creer(): Promise<void> {
    const nom = this.nomDuGroupe().trim();
    try {
      const ouvert = await this.service.creerUnGroupe(nom, [...this.membres()]);
      this.creation.set(false);
      this.nomDuGroupe.set('');
      this.membres.set(new Set());
      this.aller(ouvert.fil, this.t('ecran.echanges-securises.annonce-groupe-cree', { nom }));
    } catch {
      // Présenté par l'intercepteur : nom trop long, collègue inconnu.
    }
  }

  protected async ecrireA(): Promise<void> {
    try {
      const ouvert = await this.service.ouvrirADeux(this.collegue());
      this.aDeux.set(false);
      this.collegue.set('');
      this.aller(ouvert.fil);
    } catch {
      // Présenté par l'intercepteur.
    }
  }

  protected async rechercher(): Promise<void> {
    try {
      this.trouvailles.set(await this.service.rechercher(this.recherche()));
    } catch {
      this.trouvailles.set(null);
    }
  }

  protected choisirDesPieces(liste: FileList | null): void {
    this.fichiers.set(liste ? [...liste] : []);
  }

  protected repondre(message: MessageVu, privee: boolean): void {
    this.reponse.set(message);
    this.privee.set(privee);
  }

  /** Envoie; refusé, le texte reste où il était, et le motif est dit par l'intercepteur. */
  protected async envoyer(fil: FilVu): Promise<void> {
    const origine = this.reponse();
    try {
      await this.service.envoyer(fil.identifiant, {
        texte: this.texte(),
        repondA: origine?.identifiant ?? null,
        priveA: origine && this.privee() ? origine.auteur : null,
      }, this.fichiers());
      this.texte.set('');
      this.fichiers.set([]);
      this.reponse.set(null);
      const choix = this.choixDePieces()?.nativeElement;
      if (choix) choix.value = '';
      this.annonce.set(this.t('ecran.echanges-securises.annonce-envoye'));
      await this.relire(fil.identifiant, false);
    } catch {
      // Le texte est conservé.
    }
  }

  protected editer(message: MessageVu): void {
    this.edition.set(message.identifiant);
    this.texteEdite.set(message.texte ?? '');
  }

  protected async enregistrerLaModification(fil: FilVu, message: MessageVu): Promise<void> {
    try {
      await this.service.modifier(fil.identifiant, message.identifiant, this.texteEdite());
      this.edition.set(null);
      this.annonce.set(this.t('ecran.echanges-securises.annonce-modifie'));
      await this.relire(fil.identifiant, false);
    } catch {
      // Présenté par l'intercepteur : aucun changement, message supprimé.
    }
  }

  protected async supprimer(fil: FilVu, message: MessageVu): Promise<void> {
    try {
      await this.service.supprimer(fil.identifiant, message.identifiant);
      this.annonce.set(this.t('ecran.echanges-securises.annonce-supprime'));
      await this.relire(fil.identifiant, false);
    } catch {
      // Présenté par l'intercepteur.
    }
  }

  protected async reagir(fil: FilVu, message: MessageVu, code: CodeDeReaction): Promise<void> {
    try {
      await this.service.reagir(fil.identifiant, message.identifiant, code);
      await this.relire(fil.identifiant, false);
    } catch {
      // Présenté par l'intercepteur.
    }
  }

  protected async telecharger(fil: FilVu, piece: PieceVue): Promise<void> {
    try {
      const contenu = await this.service.piece(fil.identifiant, piece.identifiant);
      const adresse = URL.createObjectURL(contenu);
      const lien = document.createElement('a');
      lien.href = adresse;
      lien.download = piece.nom;
      lien.click();
      URL.revokeObjectURL(adresse);
    } catch {
      // Présenté par l'intercepteur.
    }
  }

  protected async apresLaGestion(annonce: string): Promise<void> {
    this.annonce.set(annonce);
    const fil = this.fil();
    if (fil) {
      await this.relire(fil.identifiant, false);
    }
  }

  protected async quitterLeGroupe(fil: FilVu): Promise<void> {
    try {
      await this.service.retirer(fil.identifiant, fil.moi);
      this.aller(null, this.t('ecran.echanges-securises.annonce-quitte'));
    } catch {
      // Présenté par l'intercepteur : le dernier modérateur reste.
    }
  }

  protected async archiverLeFil(fil: FilVu): Promise<void> {
    try {
      await this.service.archiver(fil.identifiant);
      await this.relire(fil.identifiant, false);
    } catch {
      // Présenté par l'intercepteur.
    }
  }

  protected async appeler(avecVideo: boolean): Promise<void> {
    const fil = this.fil()!;
    try {
      const acces = await this.service.lancer(fil.identifiant, avecVideo);
      this.fil.set({ ...fil, appel: acces.appel });
      await this.salle.entrer(acces);
    } catch {
      // Présenté par l'intercepteur : un appel vit déjà, personne à appeler.
    }
  }

  protected async rejoindre(appel: AppelDeFilVu): Promise<void> {
    try {
      const acces = await this.service.rejoindre(appel.fil, appel.identifiant);
      this.fil.update((fil) => (fil ? { ...fil, appel: acces.appel } : fil));
      await this.salle.entrer(acces);
    } catch {
      // Présenté par l'intercepteur : l'appel est fini.
    }
  }

  protected async quitterLAppel(appel: AppelDeFilVu): Promise<void> {
    await this.salle.sortir();
    try {
      await this.service.quitter(appel.fil, appel.identifiant);
    } catch {
      // Présenté par l'intercepteur : l'appel s'est fini entre-temps; le fil relu le dit.
    }
    await this.relire(appel.fil, false);
  }

  protected async laisserSonner(appel: AppelDeFilVu): Promise<void> {
    try {
      await this.service.ignorer(appel.fil, appel.identifiant);
      await this.relire(appel.fil, false);
    } catch {
      // Présenté par l'intercepteur.
    }
  }
}

function normaliser(texte: string): string {
  return texte.normalize('NFD').replace(/\p{M}/gu, '').toLowerCase().trim();
}
