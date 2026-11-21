import { DatePipe } from '@angular/common';
import { ChangeDetectionStrategy, Component, computed, effect, inject, input, signal } from '@angular/core';
import { FormsModule } from '@angular/forms';
import { RouterLink } from '@angular/router';

import { ContexteUtilisateur } from '../../noyau/contexte-utilisateur';
import { Notifications } from '../../noyau/notifications';
import { Choix, Equipe } from '../organisation/service-organisation';
import {
  DetailDeDemande,
  Orientation,
  PREFIXE_PARTENAIRE,
  PRIORITE,
  PartenaireDestinataire,
  ServiceDemandes,
  TransitionOfferte,
  delaiEnClair,
  destinataireEnClair,
  natureEnClair,
} from './service-demandes';
import { STYLES_DES_DEMANDES } from './styles-demandes';

/** Le geste dont le formulaire est ouvert; un seul à la fois, dans le flux de la page. */
type Geste =
  | { readonly nature: 'transition'; readonly transition: TransitionOfferte }
  | { readonly nature: 'assignation' | 'priorite' | 'echeance' | 'completude' | 'intervention' | 'orientation' }
  | { readonly nature: 'reponse'; readonly orientation: Orientation; readonly statut: 'ACCEPTEE' | 'REFUSEE' | 'RETIREE' };

/**
 * Une demande de services et son traitement (critères 2.2 à 2.5 du Devis, ADR-0029) : les gestes du
 * cycle de vie de l'établissement, l'assignation, la priorité, l'échéance, la complétude, la première
 * intervention, l'orientation vers une autre équipe et l'inscription en liste d'attente; les jalons et
 * délais, et l'historique complet, en ajout seul.
 *
 * <p>L'écran ne propose que ce que le serveur offre — les transitions sont calculées pour la personne —
 * et laisse au serveur la décision : un motif manquant, une personne hors de l'équipe sont refusés là,
 * et le refus est affiché par l'intercepteur.
 */
@Component({
  selector: 'ts-demande',
  changeDetection: ChangeDetectionStrategy.OnPush,
  imports: [DatePipe, FormsModule, RouterLink],
  styles: [STYLES_DES_DEMANDES],
  template: `
    <nav aria-label="Fil d'Ariane" class="aide">
      <a routerLink="/demandes">Demandes de services</a>
    </nav>
    <p class="ts-lecteur-ecran" role="status">{{ annonce() }}</p>

    @if (detail(); as vue) {
      <header class="ts-entete-page">
        <div class="ts-entete-page__titre">
          <h1>Demande — {{ vue.demande.nomUsager }}</h1>
          <p class="ts-entete-page__precision">{{ vue.demande.objet }}</p>
        </div>
      </header>

      <section class="ts-carte" aria-labelledby="titre-demande">
        <div class="ts-carte__entete">
          <h2 id="titre-demande">La demande</h2>
        </div>
        <div class="ts-carte__corps">
          <dl class="proprietes">
            <div><dt>État</dt><dd>{{ vue.demande.libelleEtat }}</dd></div>
            <div><dt>Service</dt><dd>{{ vue.demande.service.libelle }}</dd></div>
            <div><dt>Priorité</dt><dd>{{ vue.demande.priorite.libelle }}{{ vue.demande.urgente ? ' (urgente)' : '' }}</dd></div>
            <div><dt>Provenance</dt><dd>{{ vue.demande.provenance.libelle }}</dd></div>
            <div><dt>Programme</dt><dd>{{ vue.demande.programme?.libelle ?? 'Non précisé' }}</dd></div>
            <div><dt>Territoire</dt><dd>{{ vue.demande.territoire ?? 'Non rattachée' }}</dd></div>
            <div><dt>Équipe</dt><dd>{{ vue.demande.equipe.libelle }}</dd></div>
            <div><dt>Intervenant</dt><dd>{{ vue.demande.intervenant ?? 'Non assignée' }}</dd></div>
            <div>
              <dt>Échéance</dt>
              <dd>
                {{ vue.demande.echeance ? (vue.demande.echeance | date: 'short') : 'Aucune' }}
                @if (vue.demande.echue) {
                  <span class="signal">(échue)</span>
                }
              </dd>
            </div>
            <div><dt>Éléments manquants</dt><dd>{{ vue.demande.elementsManquants ?? 'Aucun : la demande est complète' }}</dd></div>
          </dl>
        </div>
      </section>

      <section class="ts-carte" aria-labelledby="titre-delais">
        <div class="ts-carte__entete">
          <h2 id="titre-delais">Jalons et délais</h2>
        </div>
        <div class="ts-carte__corps">
          <dl class="proprietes">
            <div><dt>Réception</dt><dd>{{ vue.jalons.reception | date: 'short' }}</dd></div>
            <div>
              <dt>Première assignation</dt>
              <dd>{{ vue.jalons.assignation ? (vue.jalons.assignation | date: 'short') : '—' }} · {{ delai(vue.jalons.minutesAvantAssignation) }}</dd>
            </div>
            <div>
              <dt>Première intervention</dt>
              <dd>{{ vue.jalons.premiereIntervention ? (vue.jalons.premiereIntervention | date: 'short') : '—' }} · {{ delai(vue.jalons.minutesAvantPremiereIntervention) }}</dd>
            </div>
            <div>
              <dt>Prise en charge</dt>
              <dd>{{ vue.jalons.priseEnCharge ? (vue.jalons.priseEnCharge | date: 'short') : '—' }} · {{ delai(vue.jalons.minutesAvantPriseEnCharge) }}</dd>
            </div>
          </dl>
        </div>
      </section>

      @if (peutTraiter()) {
        <section class="ts-carte" aria-labelledby="titre-gestes">
          <div class="ts-carte__entete">
            <h2 id="titre-gestes">Traiter la demande</h2>
          </div>
          <div class="ts-carte__corps">
            <div class="actions">
              @for (transition of vue.demande.transitions; track transition.code) {
                <button type="button" class="ts-bouton" [attr.aria-expanded]="estOuvert('transition', transition.code)"
                        (click)="ouvrir({ nature: 'transition', transition })">{{ transition.libelle }}</button>
              }
              <button type="button" class="ts-bouton" [attr.aria-expanded]="estOuvert('assignation')" (click)="ouvrir({ nature: 'assignation' })">Assigner</button>
              <button type="button" class="ts-bouton" [attr.aria-expanded]="estOuvert('priorite')" (click)="ouvrir({ nature: 'priorite' })">Changer la priorité</button>
              <button type="button" class="ts-bouton" [attr.aria-expanded]="estOuvert('echeance')" (click)="ouvrir({ nature: 'echeance' })">Échéance</button>
              <button type="button" class="ts-bouton" [attr.aria-expanded]="estOuvert('completude')" (click)="ouvrir({ nature: 'completude' })">Éléments manquants</button>
              @if (!vue.demande.premiereInterventionA) {
                <button type="button" class="ts-bouton" [attr.aria-expanded]="estOuvert('intervention')" (click)="ouvrir({ nature: 'intervention' })">Première intervention</button>
              }
              @if (peutOrienter()) {
                <button type="button" class="ts-bouton" [attr.aria-expanded]="estOuvert('orientation')" (click)="ouvrir({ nature: 'orientation' })">Orienter</button>
              }
              @if (peutInscrire()) {
                <button type="button" class="ts-bouton" (click)="inscrire()">Inscrire en liste d'attente</button>
              }
            </div>

            @if (gesteSurLaDemande(); as ouvert) {
              <form class="formulaire" (ngSubmit)="confirmer(ouvert)">
                @switch (ouvert.nature) {
                  @case ('transition') {
                    <p class="aide">« {{ libelleTransition(ouvert) }} » : {{ motifExige(ouvert) ? 'le motif est exigé.' : 'le motif est facultatif.' }}</p>
                  }
                  @case ('assignation') {
                    <div class="champ">
                      <label for="geste-intervenant">Intervenant de l'équipe</label>
                      <select id="geste-intervenant" class="ts-champ__controle" name="intervenant" [(ngModel)]="valeur">
                        <option value="">Rendre à l'équipe</option>
                        @for (membre of membres(); track membre) {
                          <option [value]="membre">{{ membre }}</option>
                        }
                      </select>
                    </div>
                  }
                  @case ('priorite') {
                    <div class="champ">
                      <label for="geste-priorite">Nouvelle priorité</label>
                      <select id="geste-priorite" class="ts-champ__controle" name="priorite" [(ngModel)]="valeur" required>
                        <option value="">—</option>
                        @for (priorite of priorites(); track priorite.id) {
                          <option [value]="priorite.id">{{ priorite.libelle }}</option>
                        }
                      </select>
                    </div>
                  }
                  @case ('echeance') {
                    <div class="champ">
                      <label for="geste-echeance">Nouvelle échéance (vide : aucune)</label>
                      <input id="geste-echeance" type="datetime-local" class="ts-champ__controle" name="echeance" [(ngModel)]="valeur" />
                    </div>
                  }
                  @case ('completude') {
                    <div class="champ">
                      <label for="geste-manquants">Éléments manquants (vide : la demande est complète)</label>
                      <textarea id="geste-manquants" class="ts-champ__controle" name="manquants" maxlength="1000" [(ngModel)]="valeur"></textarea>
                    </div>
                  }
                  @case ('intervention') {
                    <div class="champ">
                      <label for="geste-intervention">Date et heure de la première intervention</label>
                      <input id="geste-intervention" type="datetime-local" class="ts-champ__controle" name="intervention" [(ngModel)]="valeur" required />
                    </div>
                  }
                  @case ('orientation') {
                    <div class="champ">
                      <label for="geste-equipe">Équipe destinataire, ou partenaire du réseau</label>
                      <select id="geste-equipe" class="ts-champ__controle" name="equipe" [(ngModel)]="valeur" required>
                        <option value="">—</option>
                        <optgroup label="Équipes">
                          @for (equipe of autresEquipes(); track equipe.identifiant) {
                            <option [value]="equipe.identifiant">{{ equipe.libelle }}</option>
                          }
                        </optgroup>
                        @if (partenaires().length > 0) {
                          <optgroup label="Partenaires du réseau">
                            @for (partenaire of partenaires(); track partenaire.identifiant) {
                              <option [value]="prefixePartenaire + partenaire.identifiant">{{ partenaire.nom }}</option>
                            }
                          </optgroup>
                        }
                      </select>
                    </div>
                  }
                }
                @if (demandeUnMotif(ouvert)) {
                  <div class="champ">
                    <label for="geste-motif">Motif</label>
                    <input id="geste-motif" class="ts-champ__controle" name="motif" maxlength="512" [(ngModel)]="motif" />
                  </div>
                }
                <div class="actions">
                  <button type="submit" class="ts-bouton ts-bouton--principal">Confirmer</button>
                  <button type="button" class="ts-bouton ts-bouton--discret" (click)="geste.set(null)">Annuler</button>
                </div>
              </form>
            }
          </div>
        </section>
      }

      <section class="ts-carte" aria-labelledby="titre-orientations-demande">
        <div class="ts-carte__entete">
          <h2 id="titre-orientations-demande">Orientations</h2>
        </div>
        <div class="ts-carte__corps">
          <ul class="liste">
            @for (orientation of orientations(); track orientation.identifiant) {
              <li class="ligne">
                <div class="ligne__principal">
                  <p class="ligne__titre">{{ orientation.libelleStatut }} — vers {{ versQui(orientation) }}</p>
                  <p class="ligne__meta">
                    Par {{ orientation.proposeePar }}, le {{ orientation.proposeeA | date: 'short' }} : {{ orientation.motif }}
                  </p>
                  @if (orientation.reponduePar) {
                    <p class="ligne__meta">
                      Réponse de {{ orientation.reponduePar }}, le {{ orientation.reponduA | date: 'short' }}{{ orientation.motifDeReponse ? ' : ' + orientation.motifDeReponse : '' }}
                    </p>
                  }
                  @if (orientation.commentaires.length > 0) {
                    <ul class="commentaires" [attr.aria-label]="'Commentaires sur l’orientation vers ' + versQui(orientation)">
                      @for (commentaire of orientation.commentaires; track $index) {
                        <li>{{ commentaire.auteur }} ({{ commentaire.ecritA | date: 'short' }}) : {{ commentaire.texte }}</li>
                      }
                    </ul>
                  }
                  @if (peutOrienter()) {
                    <form class="barre" (ngSubmit)="commenter(orientation)">
                      <div class="champ">
                        <label [for]="'commentaire-' + orientation.identifiant">Commentaire</label>
                        <input [id]="'commentaire-' + orientation.identifiant" class="ts-champ__controle" name="commentaire"
                               maxlength="1000" [(ngModel)]="commentaires[orientation.identifiant]" />
                      </div>
                      <button type="submit" class="ts-bouton">Commenter</button>
                    </form>
                  }
                </div>
                <div class="actions">
                  @if (orientation.peutRepondre) {
                    <button type="button" class="ts-bouton" [attr.aria-label]="'Accepter l’orientation vers ' + versQui(orientation)"
                            (click)="ouvrir({ nature: 'reponse', orientation, statut: 'ACCEPTEE' })">Accepter</button>
                    <button type="button" class="ts-bouton" [attr.aria-label]="'Refuser l’orientation vers ' + versQui(orientation)"
                            (click)="ouvrir({ nature: 'reponse', orientation, statut: 'REFUSEE' })">Refuser</button>
                  }
                  @if (orientation.peutRetirer) {
                    <button type="button" class="ts-bouton" [attr.aria-label]="'Retirer l’orientation vers ' + versQui(orientation)"
                            (click)="ouvrir({ nature: 'reponse', orientation, statut: 'RETIREE' })">Retirer</button>
                  }
                </div>
                @if (reponseA(orientation); as ouvert) {
                  <form class="formulaire" (ngSubmit)="confirmer(ouvert)">
                    <p class="aide">{{ libelleReponse(ouvert) }} l'orientation vers {{ versQui(orientation) }}.</p>
                    <div class="champ">
                      <label [for]="'reponse-motif-' + orientation.identifiant">Motif</label>
                      <input [id]="'reponse-motif-' + orientation.identifiant" class="ts-champ__controle" name="motif"
                             maxlength="512" [(ngModel)]="motif" />
                    </div>
                    <div class="actions">
                      <button type="submit" class="ts-bouton ts-bouton--principal">Confirmer la réponse</button>
                      <button type="button" class="ts-bouton ts-bouton--discret" (click)="geste.set(null)">Annuler</button>
                    </div>
                  </form>
                }
              </li>
            } @empty {
              <li class="vide">Cette demande n'a pas été orientée.</li>
            }
          </ul>
        </div>
      </section>

      <section class="ts-carte" aria-labelledby="titre-historique">
        <div class="ts-carte__entete">
          <h2 id="titre-historique">Historique</h2>
        </div>
        <div class="ts-carte__corps">
          <p class="aide">Chaque geste, dans l'ordre; l'historique ne se modifie ni ne s'efface.</p>
          <div class="ts-tableau-cadre">
            <table class="ts-tableau">
              <caption class="ts-lecteur-ecran">Historique de la demande</caption>
              <thead>
                <tr>
                  <th scope="col">Date</th>
                  <th scope="col">Geste</th>
                  <th scope="col">État</th>
                  <th scope="col">Avant</th>
                  <th scope="col">Après</th>
                  <th scope="col">Motif</th>
                  <th scope="col">Par</th>
                </tr>
              </thead>
              <tbody>
                @for (evenement of vue.historique; track $index) {
                  <tr>
                    <td>{{ evenement.survenueA | date: 'short' }}</td>
                    <td>{{ nature(evenement) }}</td>
                    <td>{{ evenement.libelleEtat }}</td>
                    <td>{{ evenement.avant ?? '—' }}</td>
                    <td>{{ evenement.apres ?? '—' }}</td>
                    <td>{{ evenement.motif ?? '—' }}</td>
                    <td>{{ evenement.auteur }}</td>
                  </tr>
                }
              </tbody>
            </table>
          </div>
        </div>
      </section>
    } @else if (refus()) {
      <p class="vide">{{ refus() }}</p>
    } @else {
      <div class="ts-squelette" aria-hidden="true"></div>
    }
  `,
})
export class DemandeDeServices {
  private readonly service = inject(ServiceDemandes);
  private readonly contexte = inject(ContexteUtilisateur);
  private readonly notifications = inject(Notifications);

  /** Identifiant de la demande, tiré de l'adresse. */
  readonly identifiant = input.required<string>();

  protected readonly detail = signal<DetailDeDemande | null>(null);
  protected readonly refus = signal<string | null>(null);
  protected readonly orientations = signal<readonly Orientation[]>([]);
  protected readonly equipes = signal<readonly Equipe[]>([]);
  protected readonly priorites = signal<readonly Choix[]>([]);
  /** Les partenaires qui reçoivent une orientation pour le service de la demande (ADR-0047). */
  protected readonly partenaires = signal<readonly PartenaireDestinataire[]>([]);
  protected readonly prefixePartenaire = PREFIXE_PARTENAIRE;
  protected readonly versQui = destinataireEnClair;
  protected readonly geste = signal<Geste | null>(null);
  protected readonly annonce = signal('');
  protected valeur = '';
  protected motif = '';
  protected commentaires: Record<string, string> = {};

  protected readonly peutTraiter = computed(() =>
    this.contexte.possedeLaPermission('demandes.demandes.traiter', 'ROLE_TS_INTERVENANT', 'ROLE_TS_PILOTAGE'),
  );
  protected readonly peutOrienter = computed(() =>
    this.contexte.possedeLaPermission('demandes.orientations.gerer', 'ROLE_TS_INTERVENANT', 'ROLE_TS_PILOTAGE'),
  );
  protected readonly peutInscrire = computed(() =>
    this.contexte.possedeLaPermission('demandes.listes-d-attente.gerer', 'ROLE_TS_INTERVENANT', 'ROLE_TS_PILOTAGE'),
  );

  /** Les membres de l'équipe qui porte la demande : on ne confie une demande qu'à l'un d'eux. */
  protected readonly membres = computed(() => {
    const equipe = this.detail()?.demande.equipe.identifiant;
    return this.equipes().find((e) => e.identifiant === equipe)?.membres ?? [];
  });

  /** Les équipes actives autres que celle qui porte la demande. */
  protected readonly autresEquipes = computed(() => {
    const equipe = this.detail()?.demande.equipe.identifiant;
    return this.equipes().filter((e) => e.active && e.identifiant !== equipe);
  });

  constructor() {
    effect(() => {
      void this.charger(this.identifiant());
    });
  }

  protected delai = delaiEnClair;
  protected nature = natureEnClair;

  protected estOuvert(nature: string, transition?: string): boolean {
    const ouvert = this.geste();
    if (!ouvert || ouvert.nature !== nature) {
      return false;
    }
    return transition === undefined || (ouvert.nature === 'transition' && ouvert.transition.code === transition);
  }

  protected ouvrir(geste: Geste): void {
    this.valeur = geste.nature === 'assignation' ? (this.detail()?.demande.intervenant ?? '') : '';
    this.motif = '';
    this.geste.set(geste);
  }

  protected libelleTransition(geste: Geste): string {
    return geste.nature === 'transition' ? geste.transition.libelle : '';
  }

  protected motifExige(geste: Geste): boolean {
    return geste.nature === 'transition' && geste.transition.motifExige;
  }

  protected libelleReponse(geste: Geste): string {
    if (geste.nature !== 'reponse') {
      return '';
    }
    return { ACCEPTEE: 'Accepter', REFUSEE: 'Refuser', RETIREE: 'Retirer' }[geste.statut];
  }

  /** Le geste ouvert, s'il porte sur la demande elle-même et non sur l'une de ses orientations. */
  protected gesteSurLaDemande(): Geste | null {
    const ouvert = this.geste();
    return ouvert && ouvert.nature !== 'reponse' ? ouvert : null;
  }

  /** La réponse en cours de saisie pour cette orientation, s'il y en a une. */
  protected reponseA(orientation: Orientation): Geste | null {
    const ouvert = this.geste();
    return ouvert?.nature === 'reponse' && ouvert.orientation.identifiant === orientation.identifiant ? ouvert : null;
  }

  /** Les gestes qui portent un motif : le serveur dit s'il est exigé, l'écran l'offre toujours. */
  protected demandeUnMotif(geste: Geste): boolean {
    return !['completude', 'intervention'].includes(geste.nature);
  }

  protected async confirmer(geste: Geste): Promise<void> {
    const demande = this.identifiant();
    await this.agir(async () => {
      switch (geste.nature) {
        case 'transition':
          await this.service.transiter(demande, geste.transition.code, this.motif);
          return `« ${geste.transition.libelle} » enregistré.`;
        case 'assignation':
          await this.service.assigner(demande, this.valeur, this.motif);
          return 'Assignation enregistrée.';
        case 'priorite':
          await this.service.prioriser(demande, this.valeur, this.motif);
          return 'Priorité changée.';
        case 'echeance':
          await this.service.reporter(demande, this.valeur, this.motif);
          return 'Échéance enregistrée.';
        case 'completude':
          await this.service.completer(demande, this.valeur);
          return 'Éléments manquants enregistrés.';
        case 'intervention':
          await this.service.declarerPremiereIntervention(demande, this.valeur);
          return 'Première intervention déclarée.';
        case 'orientation':
          await this.service.orienter(demande, this.valeur, this.motif);
          return 'Demande orientée.';
        default:
          await this.service.repondre(geste.orientation.identifiant, geste.statut, this.motif);
          return 'Réponse à l’orientation enregistrée.';
      }
    });
  }

  protected async commenter(orientation: Orientation): Promise<void> {
    const texte = this.commentaires[orientation.identifiant] ?? '';
    await this.agir(async () => {
      await this.service.commenter(orientation.identifiant, texte);
      this.commentaires[orientation.identifiant] = '';
      return 'Commentaire ajouté.';
    });
  }

  protected async inscrire(): Promise<void> {
    await this.agir(async () => {
      await this.service.inscrire(this.identifiant());
      return 'Demande inscrite en liste d’attente.';
    });
  }

  private async agir(action: () => Promise<string>): Promise<void> {
    try {
      const message = await action();
      this.geste.set(null);
      this.notifications.succes(message);
      this.annonce.set(message);
      await this.charger(this.identifiant());
    } catch {
      // Le refus du serveur — motif exigé, personne hors de l'équipe, réponse déjà donnée — est
      // affiché par l'intercepteur; le formulaire reste ouvert pour corriger.
    }
  }

  private async charger(identifiant: string): Promise<void> {
    try {
      const [detail, orientations] = await Promise.all([
        this.service.consulter(identifiant),
        this.service.orientations(identifiant),
      ]);
      this.detail.set(detail);
      this.orientations.set(orientations);
      this.refus.set(null);
    } catch {
      this.refus.set('Cette demande est introuvable, ou relève d’une équipe dont vous n’êtes pas membre.');
      return;
    }
    if (this.peutTraiter() && this.equipes().length === 0) {
      try {
        const [equipes, priorites, partenaires] = await Promise.all([this.service.equipes(),
          this.service.options(PRIORITE), this.service.partenairesPour(this.detail()?.demande.service.id ?? '')]);
        this.equipes.set(equipes);
        this.priorites.set(priorites);
        this.partenaires.set(partenaires);
      } catch {
        // Sans les équipes, l'assignation et l'orientation proposent des listes vides; le reste suit.
      }
    }
  }
}
