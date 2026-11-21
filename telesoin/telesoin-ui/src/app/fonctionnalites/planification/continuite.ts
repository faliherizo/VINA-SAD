import { ChangeDetectionStrategy, Component, computed, inject, signal } from '@angular/core';
import { FormsModule } from '@angular/forms';

import { Notifications } from '../../noyau/notifications';
import { Choix } from '../organisation/service-organisation';
import { STYLES_DES_HORAIRES } from '../horaires/styles-horaires';
import {
  ApercuDeTransfert,
  MOTIF_DE_SUSPENSION,
  MOTIF_DE_TRANSFERT,
  OccurrenceARemplacer,
  Remplacant,
  ServiceContinuite,
  Suspension,
  Transfert,
  avertissementsDeLApercu,
  periodeEnClair,
  refusDeContinuite,
} from './service-continuite';
import { Conflit, SERVICE_OFFERT, ServicePlanification, UsagerTrouve, participantsEnClair, refusDAssignation, texteOuRien } from './service-planification';

/**
 * Continuité des suivis (critères 2.7, 5.5, 5.11 et 5.12 du Devis, ADR-0044). Le pilotage y remplace un
 * intervenant absent sur ses interventions à venir, suspend puis reprend les services d'un usager, et transfère
 * la charge d'un intervenant à un autre après en avoir vu l'aperçu — pour un usager ou en bloc. Chaque geste
 * porte un motif choisi au référentiel; les conflits de l'assignation (critère 5.3) s'affichent dans le flux,
 * et un avertissement s'accepte en écrivant pourquoi.
 */
@Component({
  selector: 'ts-continuite',
  changeDetection: ChangeDetectionStrategy.OnPush,
  imports: [FormsModule],
  styles: [
    STYLES_DES_HORAIRES,
    `
      .conflits {
        margin: 0;
        padding-left: var(--ts-espace-4);
        overflow-wrap: anywhere;
      }

      .conflits li + li {
        margin-top: var(--ts-espace-1);
      }

      textarea.ts-champ__controle {
        min-height: 4rem;
      }

      .services {
        border: 0;
        margin: 0;
        padding: 0;
        min-inline-size: 0;
      }

      .services legend {
        padding: 0;
        margin-bottom: var(--ts-espace-1);
        font-weight: 600;
      }

      .sous-liste {
        list-style: none;
        margin: var(--ts-espace-2) 0 0;
        padding: 0;
        display: flex;
        flex-direction: column;
        gap: var(--ts-espace-1);
        overflow-wrap: anywhere;
      }
    `,
  ],
  template: `
    <header class="ts-entete-page">
      <div class="ts-entete-page__titre">
        <h1>Continuité des suivis</h1>
        <p class="ts-entete-page__precision">
          Remplacer un intervenant, suspendre et reprendre les services d'un usager, transférer une charge : chaque
          geste est motivé et reste à l'historique.
        </p>
      </div>
    </header>

    <p class="ts-lecteur-ecran" role="status">{{ annonce() }}</p>

    <section class="ts-carte" aria-labelledby="titre-remplacer">
      <div class="ts-carte__entete">
        <h2 id="titre-remplacer">Remplacer un intervenant</h2>
      </div>
      <div class="ts-carte__corps">
        <form class="barre" (ngSubmit)="chercherARemplacer()" aria-label="Interventions à venir d'un intervenant">
          <div class="champ">
            <label for="remplacer-sortant">Intervenant à remplacer</label>
            <select id="remplacer-sortant" class="ts-champ__controle" name="sortant" [(ngModel)]="sortant" required>
              <option value="">Choisir…</option>
              @for (membre of membres(); track membre) {
                <option [value]="membre">{{ membre }}</option>
              }
            </select>
          </div>
          <div class="champ">
            <label for="remplacer-du">Du</label>
            <input id="remplacer-du" class="ts-champ__controle" type="date" name="du" [(ngModel)]="du" />
          </div>
          <div class="champ">
            <label for="remplacer-au">Au</label>
            <input id="remplacer-au" class="ts-champ__controle" type="date" name="au" [(ngModel)]="au" />
          </div>
          <button type="submit" class="ts-bouton ts-bouton--principal">Afficher ses interventions</button>
        </form>
        @if (erreurARemplacer()) {
          <p class="erreur" role="alert">{{ erreurARemplacer() }}</p>
        }
        @if (aRemplacer(); as liste) {
          <ul class="liste" [attr.aria-label]="'Interventions à venir de ' + sortantAffiche()">
            @for (ligne of liste; track ligne.occurrence.identifiant) {
              <li class="ligne">
                <div class="ligne__principal">
                  <p class="ligne__titre">
                    {{ ligne.occurrence.jour }} à {{ ligne.occurrence.debut }} — {{ ligne.occurrence.mode.libelle }}
                    {{ ligne.occurrence.usager ? 'chez ' + ligne.occurrence.usager.nom : '' }}
                  </p>
                  <p class="detail">
                    {{ ligne.indisponible ? 'Indisponible à ce moment (absence, horaire ou pause).' : 'Disponible à ce moment.' }}
                    Participants : {{ participants(ligne) }}.
                  </p>
                </div>
                <button type="button" class="ts-bouton" (click)="proposer(ligne)">
                  Remplaçants pour le {{ ligne.occurrence.jour }} à {{ ligne.occurrence.debut }}
                </button>
              </li>
            } @empty {
              <li class="vide">Aucune intervention à venir sur cette période.</li>
            }
          </ul>
        }

        @if (choisie(); as ligne) {
          <form class="formulaire" (ngSubmit)="remplacer(ligne)" aria-labelledby="titre-remplacement">
            <h3 id="titre-remplacement">
              Remplacer {{ sortantAffiche() }} le {{ ligne.occurrence.jour }} à {{ ligne.occurrence.debut }}
            </h3>
            <ul class="liste" aria-label="Remplaçants possibles">
              @for (remplacant of remplacants(); track remplacant.intervenant) {
                <li class="ligne">
                  <div class="ligne__principal">
                    <p class="ligne__titre">
                      {{ remplacant.intervenant }} — {{ remplacant.proposable ? 'proposable' : 'bloqué' }}
                    </p>
                    @if (remplacant.conflits.length) {
                      <ul class="conflits">
                        @for (conflit of remplacant.conflits; track $index) {
                          <li>{{ conflit.libelle }} : {{ conflit.detail }}</li>
                        }
                      </ul>
                    } @else {
                      <p class="detail">Aucun conflit.</p>
                    }
                  </div>
                </li>
              } @empty {
                <li class="vide">Aucun remplaçant dans vos équipes.</li>
              }
            </ul>
            <div class="grille">
              <div class="champ">
                <label for="remplacement-entrant">Remplaçant</label>
                <select id="remplacement-entrant" class="ts-champ__controle" name="entrant" [(ngModel)]="entrant"
                        required>
                  <option value="">Choisir…</option>
                  @for (remplacant of remplacants(); track remplacant.intervenant) {
                    @if (remplacant.proposable) {
                      <option [value]="remplacant.intervenant">{{ remplacant.intervenant }}</option>
                    }
                  }
                </select>
              </div>
              <div class="champ">
                <label for="remplacement-motif">Motif</label>
                <select id="remplacement-motif" class="ts-champ__controle" name="motif" [(ngModel)]="motifDeRemplacement"
                        required>
                  <option value="">Choisir…</option>
                  @for (choix of motifsDeTransfert(); track choix.id) {
                    <option [value]="choix.id">{{ choix.libelle }}</option>
                  }
                </select>
              </div>
              <div class="champ">
                <label for="remplacement-precision">Précision (facultative)</label>
                <input id="remplacement-precision" class="ts-champ__controle" name="precision" maxlength="500"
                       [(ngModel)]="precisionDeRemplacement" />
              </div>
            </div>
            <label class="case" for="remplacement-suivantes">
              <input id="remplacement-suivantes" type="checkbox" name="suivantes" [(ngModel)]="suivantes" />
              Cette occurrence et les suivantes de la série
            </label>
            @if (conflitsDeRemplacement().length) {
              <ul class="conflits" aria-label="Conflits du remplacement">
                @for (conflit of conflitsDeRemplacement(); track $index) {
                  <li>{{ conflit.libelle }} : {{ conflit.detail }}</li>
                }
              </ul>
              <div class="champ">
                <label for="remplacement-acceptation">Motif d'acceptation des avertissements</label>
                <textarea id="remplacement-acceptation" class="ts-champ__controle" name="acceptation" maxlength="500"
                          [(ngModel)]="acceptationDeRemplacement"></textarea>
              </div>
            }
            @if (erreurDeRemplacement()) {
              <p class="erreur" role="alert">{{ erreurDeRemplacement() }}</p>
            }
            <div class="actions">
              <button type="submit" class="ts-bouton ts-bouton--principal">Remplacer</button>
            </div>
          </form>
        }
      </div>
    </section>

    <section class="ts-carte" aria-labelledby="titre-suspendre">
      <div class="ts-carte__entete">
        <h2 id="titre-suspendre">Suspendre les services d'un usager</h2>
      </div>
      <div class="ts-carte__corps">
        <form class="barre" (ngSubmit)="rechercher()" aria-label="Rechercher un usager au registre">
          <div class="champ">
            <label for="continuite-terme">Nom de l'usager</label>
            <input id="continuite-terme" class="ts-champ__controle" name="terme" [(ngModel)]="terme"
                   autocomplete="off" />
          </div>
          <button type="submit" class="ts-bouton">Rechercher</button>
        </form>
        @if (trouves().length) {
          <ul class="liste" aria-label="Usagers trouvés">
            @for (usager of trouves(); track usager.identifiant) {
              <li class="ligne">
                <div class="ligne__principal">
                  <p class="ligne__titre">{{ usager.nomAffichage }}</p>
                </div>
                <button type="button" class="ts-bouton" (click)="ouvrir(usager)">
                  Choisir {{ usager.nomAffichage }}
                </button>
              </li>
            }
          </ul>
        } @else if (rechercheFaite()) {
          <p class="vide">Aucun usager ne répond à ce nom.</p>
        }

        @if (usager(); as u) {
          <form class="formulaire" (ngSubmit)="suspendre(u)" aria-labelledby="titre-suspension">
            <h3 id="titre-suspension">Suspendre les services de {{ u.nomAffichage }}</h3>
            <div class="grille">
              <div class="champ">
                <label for="suspension-motif">Motif</label>
                <select id="suspension-motif" class="ts-champ__controle" name="motif" [(ngModel)]="motifDeSuspension"
                        required>
                  <option value="">Choisir…</option>
                  @for (choix of motifsDeSuspension(); track choix.id) {
                    <option [value]="choix.id">{{ choix.libelle }}</option>
                  }
                </select>
              </div>
              <div class="champ">
                <label for="suspension-du">À compter du</label>
                <input id="suspension-du" class="ts-champ__controle" type="date" name="du" [(ngModel)]="suspenduDu"
                       required />
              </div>
              <div class="champ">
                <label for="suspension-au">Jusqu'au (facultatif)</label>
                <input id="suspension-au" class="ts-champ__controle" type="date" name="au" [(ngModel)]="suspenduAu" />
              </div>
              <div class="champ">
                <label for="suspension-precision">Précision (facultative)</label>
                <input id="suspension-precision" class="ts-champ__controle" name="precision" maxlength="500"
                       [(ngModel)]="precisionDeSuspension" />
              </div>
            </div>
            <fieldset class="services">
              <legend>Services visés — aucun coché : tous les services de l'usager</legend>
              @for (service of servicesOfferts(); track service.id) {
                <label class="case" [for]="'suspension-service-' + service.id">
                  <input [id]="'suspension-service-' + service.id" type="checkbox" [name]="'service-' + service.id"
                         [checked]="servicesVises().includes(service.id)" (change)="basculer(service.id)" />
                  {{ service.libelle }}
                </label>
              }
            </fieldset>
            <p class="note">Les interventions de la période pour ces services sont tenues en attente.</p>
            @if (erreurDeSuspension()) {
              <p class="erreur" role="alert">{{ erreurDeSuspension() }}</p>
            }
            <div class="actions">
              <button type="submit" class="ts-bouton ts-bouton--principal">Suspendre les services</button>
            </div>
          </form>

          <ul class="liste" [attr.aria-label]="'Suspensions des services de ' + u.nomAffichage">
            @for (suspension of suspensions(); track suspension.identifiant) {
              <li class="ligne">
                <div class="ligne__principal">
                  <p class="ligne__titre">
                    {{ suspension.motif.libelle }} — {{ periode(suspension) }}
                    — {{ suspension.services.length ? servicesEnClair(suspension) : 'tous les services' }}
                    {{ suspension.enCours ? '(en cours)' : '(reprise)' }}
                  </p>
                  <p class="detail">
                    Suspendue par {{ suspension.par }}; {{ suspension.nombreSuspendues }} intervention(s) tenue(s) en
                    attente.
                    @if (suspension.reprise; as reprise) {
                      Reprise le {{ reprise.le }} par {{ reprise.par }}{{ reprise.note ? ' : ' + reprise.note : '' }};
                      {{ suspension.nombreReprises }} intervention(s) rendue(s).
                    }
                  </p>
                </div>
                @if (suspension.enCours) {
                  <form class="formulaire" (ngSubmit)="reprendre(suspension)"
                        [attr.aria-label]="'Reprendre les services suspendus le ' + suspension.du">
                    <div class="grille">
                      <div class="champ">
                        <label [for]="'reprise-le-' + suspension.identifiant">Reprise le</label>
                        <input [id]="'reprise-le-' + suspension.identifiant" class="ts-champ__controle" type="date"
                               name="le" [(ngModel)]="reprises[suspension.identifiant]" [min]="suspension.du" />
                      </div>
                      <div class="champ">
                        <label [for]="'reprise-note-' + suspension.identifiant">Note (facultative)</label>
                        <input [id]="'reprise-note-' + suspension.identifiant" class="ts-champ__controle" name="note"
                               maxlength="500" [(ngModel)]="notes[suspension.identifiant]" />
                      </div>
                    </div>
                    @if (erreursDeReprise()[suspension.identifiant]; as erreurDeReprise) {
                      <p class="erreur" role="alert">{{ erreurDeReprise }}</p>
                    }
                    <div class="actions">
                      <button type="submit" class="ts-bouton">Reprendre les services</button>
                    </div>
                  </form>
                }
              </li>
            } @empty {
              <li class="vide">Aucune suspension pour cet usager.</li>
            }
          </ul>
        }
      </div>
    </section>

    <section class="ts-carte" aria-labelledby="titre-transferer">
      <div class="ts-carte__entete">
        <h2 id="titre-transferer">Transférer une charge</h2>
      </div>
      <div class="ts-carte__corps">
        <form class="formulaire" (ngSubmit)="apercevoir()" aria-label="Préparer un transfert de charge">
          <div class="grille">
            <div class="champ">
              <label for="transfert-sortant">Intervenant qui part</label>
              <select id="transfert-sortant" class="ts-champ__controle" name="sortant" [(ngModel)]="cedant" required>
                <option value="">Choisir…</option>
                @for (membre of membres(); track membre) {
                  <option [value]="membre">{{ membre }}</option>
                }
              </select>
            </div>
            <div class="champ">
              <label for="transfert-entrant">Intervenant qui reçoit</label>
              <select id="transfert-entrant" class="ts-champ__controle" name="entrant" [(ngModel)]="recevant" required>
                <option value="">Choisir…</option>
                @for (membre of membres(); track membre) {
                  <option [value]="membre">{{ membre }}</option>
                }
              </select>
            </div>
            <div class="champ">
              <label for="transfert-date">À compter du</label>
              <input id="transfert-date" class="ts-champ__controle" type="date" name="date" [(ngModel)]="dateDEffet"
                     required />
            </div>
            <div class="champ">
              <label for="transfert-motif">Motif</label>
              <select id="transfert-motif" class="ts-champ__controle" name="motif" [(ngModel)]="motifDeTransfert"
                      required>
                <option value="">Choisir…</option>
                @for (choix of motifsDeTransfert(); track choix.id) {
                  <option [value]="choix.id">{{ choix.libelle }}</option>
                }
              </select>
            </div>
            <div class="champ">
              <label for="transfert-precision">Précision (facultative)</label>
              <input id="transfert-precision" class="ts-champ__controle" name="precision" maxlength="500"
                     [(ngModel)]="precisionDeTransfert" />
            </div>
          </div>
          @if (usager(); as u) {
            <label class="case" for="transfert-usager">
              <input id="transfert-usager" type="checkbox" name="seulementLUsager" [(ngModel)]="seulementLUsager" />
              Seulement le suivi de {{ u.nomAffichage }}
            </label>
          } @else {
            <p class="note">Sans usager choisi plus haut, le transfert déplace en bloc toute la charge de l'intervenant.</p>
          }
          @if (erreurDeTransfert()) {
            <p class="erreur" role="alert">{{ erreurDeTransfert() }}</p>
          }
          <div class="actions">
            <button type="submit" class="ts-bouton">Voir l'aperçu</button>
          </div>
        </form>

        @if (apercu(); as a) {
          <form class="formulaire" (ngSubmit)="transferer()" aria-labelledby="titre-apercu">
            <h3 id="titre-apercu">
              Aperçu : {{ a.enBloc ? 'transfert en bloc' : 'suivi d’un usager' }} de {{ a.sortant }} à {{ a.entrant }},
              à compter du {{ a.dateDEffet }}
            </h3>
            <p class="detail">
              {{ a.transferables }} élément(s) passent, {{ a.laissesEnPlace }} reste(nt) en place,
              {{ a.avertissements }} avertissement(s).
            </p>
            <ul class="liste" aria-label="Éléments de la charge">
              @for (element of a.elements; track element.identifiant) {
                <li class="ligne">
                  <div class="ligne__principal">
                    <p class="ligne__titre">{{ element.libelleNature }} — {{ element.libelle }}</p>
                    <p class="detail">
                      {{ element.transferable ? 'Passe à ' + a.entrant + '.' : 'Reste en place : ' + element.empechement }}
                    </p>
                    @if (element.avertissements.length) {
                      <ul class="conflits">
                        @for (conflit of element.avertissements; track $index) {
                          <li>{{ conflit.libelle }} : {{ conflit.detail }}</li>
                        }
                      </ul>
                    }
                  </div>
                </li>
              } @empty {
                <li class="vide">Aucune charge à transférer.</li>
              }
            </ul>
            @if (a.naturesNonOffertes.length) {
              <p class="note">Ne peut pas être déplacé ici : {{ a.naturesNonOffertes.join(', ') }}.</p>
            }
            @if (avertissements().length) {
              <div class="champ">
                <label for="transfert-acceptation">Motif d'acceptation des avertissements</label>
                <textarea id="transfert-acceptation" class="ts-champ__controle" name="acceptation" maxlength="500"
                          [(ngModel)]="acceptationDeTransfert" required></textarea>
              </div>
            }
            <div class="actions">
              <button type="submit" class="ts-bouton ts-bouton--principal" [disabled]="a.transferables === 0">
                Transférer
              </button>
            </div>
          </form>
        }

        <h3 id="titre-transferts">Transferts récents</h3>
        <ul class="liste" aria-labelledby="titre-transferts">
          @for (fait of transferts(); track fait.identifiant) {
            <li class="ligne">
              <div class="ligne__principal">
                <p class="ligne__titre">
                  {{ fait.sortant }} → {{ fait.entrant }}, à compter du {{ fait.dateDEffet }}
                  ({{ fait.enBloc ? 'en bloc' : 'suivi d’un usager' }})
                </p>
                <p class="detail">
                  {{ fait.motif.libelle }}{{ fait.precision ? ' — ' + fait.precision : '' }}; par {{ fait.par }}.
                  {{ fait.transferes }} élément(s) transféré(s), {{ fait.laissesEnPlace }} laissé(s) en place.
                </p>
              </div>
            </li>
          } @empty {
            <li class="vide">Aucun transfert.</li>
          }
        </ul>
      </div>
    </section>
  `,
})
export class Continuite {
  private readonly service = inject(ServiceContinuite);
  private readonly planification = inject(ServicePlanification);
  private readonly notifications = inject(Notifications);

  protected readonly annonce = signal('');
  protected readonly membres = signal<readonly string[]>([]);
  protected readonly motifsDeTransfert = signal<readonly Choix[]>([]);
  protected readonly motifsDeSuspension = signal<readonly Choix[]>([]);
  protected readonly servicesOfferts = signal<readonly Choix[]>([]);
  protected readonly servicesVises = signal<readonly string[]>([]);

  protected readonly aRemplacer = signal<readonly OccurrenceARemplacer[] | null>(null);
  protected readonly sortantAffiche = signal('');
  protected readonly erreurARemplacer = signal('');
  protected readonly choisie = signal<OccurrenceARemplacer | null>(null);
  protected readonly remplacants = signal<readonly Remplacant[]>([]);
  protected readonly conflitsDeRemplacement = signal<readonly Conflit[]>([]);
  protected readonly erreurDeRemplacement = signal('');

  protected readonly trouves = signal<readonly UsagerTrouve[]>([]);
  protected readonly rechercheFaite = signal(false);
  protected readonly usager = signal<UsagerTrouve | null>(null);
  protected readonly suspensions = signal<readonly Suspension[]>([]);
  protected readonly erreurDeSuspension = signal('');
  protected readonly erreursDeReprise = signal<Readonly<Record<string, string>>>({});

  protected readonly apercu = signal<ApercuDeTransfert | null>(null);
  protected readonly avertissements = computed(() => {
    const apercu = this.apercu();
    return apercu ? avertissementsDeLApercu(apercu) : [];
  });
  protected readonly erreurDeTransfert = signal('');
  protected readonly transferts = signal<readonly Transfert[]>([]);

  protected sortant = '';
  protected du = '';
  protected au = '';
  protected entrant = '';
  protected motifDeRemplacement = '';
  protected precisionDeRemplacement = '';
  protected suivantes = false;
  protected acceptationDeRemplacement = '';

  protected terme = '';
  protected motifDeSuspension = '';
  protected suspenduDu = '';
  protected suspenduAu = '';
  protected precisionDeSuspension = '';
  protected reprises: Record<string, string> = {};
  protected notes: Record<string, string> = {};

  protected cedant = '';
  protected recevant = '';
  protected dateDEffet = '';
  protected motifDeTransfert = '';
  protected precisionDeTransfert = '';
  protected seulementLUsager = false;
  protected acceptationDeTransfert = '';

  constructor() {
    void this.preparer();
  }

  protected participants(ligne: OccurrenceARemplacer): string {
    return participantsEnClair(ligne.occurrence);
  }

  protected servicesEnClair(suspension: Suspension): string {
    return suspension.services.map((service) => service.libelle).join(', ');
  }

  protected basculer(service: string): void {
    const vises = this.servicesVises();
    this.servicesVises.set(vises.includes(service) ? vises.filter((id) => id !== service) : [...vises, service]);
  }

  protected periode(suspension: Suspension): string {
    return periodeEnClair(suspension);
  }

  private async preparer(): Promise<void> {
    const [equipes, transfert, suspension, services] = await Promise.all([
      this.planification.equipes().catch(() => []),
      this.planification.referentiel(MOTIF_DE_TRANSFERT).catch(() => []),
      this.planification.referentiel(MOTIF_DE_SUSPENSION).catch(() => []),
      this.planification.referentiel(SERVICE_OFFERT).catch(() => []),
    ]);
    this.servicesOfferts.set(services.filter((choix) => choix.active !== false));
    this.membres.set([...new Set(equipes.flatMap((equipe) => equipe.membres))].sort());
    this.motifsDeTransfert.set(transfert.filter((choix) => choix.active !== false));
    this.motifsDeSuspension.set(suspension.filter((choix) => choix.active !== false));
    await this.relireLesTransferts();
  }

  protected async chercherARemplacer(): Promise<void> {
    this.erreurARemplacer.set('');
    this.choisie.set(null);
    if (!this.sortant) {
      this.erreurARemplacer.set('Choisissez l’intervenant à remplacer.');
      return;
    }
    try {
      this.aRemplacer.set(await this.service.aRemplacer(this.sortant, this.du || null, this.au || null));
      this.sortantAffiche.set(this.sortant);
      this.annonce.set(`Interventions à venir de ${this.sortant} affichées.`);
    } catch (erreur) {
      this.aRemplacer.set(null);
      this.erreurARemplacer.set(refusDeContinuite(erreur));
    }
  }

  protected async proposer(ligne: OccurrenceARemplacer): Promise<void> {
    this.erreurDeRemplacement.set('');
    this.conflitsDeRemplacement.set([]);
    this.entrant = '';
    try {
      this.remplacants.set(await this.service.remplacants(ligne.occurrence.identifiant, this.sortantAffiche()));
      this.choisie.set(ligne);
      this.annonce.set('Remplaçants possibles affichés.');
    } catch (erreur) {
      this.erreurARemplacer.set(refusDeContinuite(erreur));
    }
  }

  protected async remplacer(ligne: OccurrenceARemplacer): Promise<void> {
    this.erreurDeRemplacement.set('');
    try {
      await this.service.remplacer(ligne.occurrence.identifiant, {
        sortant: this.sortantAffiche(), entrant: this.entrant, motif: this.motifDeRemplacement,
        precision: texteOuRien(this.precisionDeRemplacement), toutesLesOccurrencesAVenir: this.suivantes,
        motifDAcceptation: texteOuRien(this.acceptationDeRemplacement),
      });
      this.notifications.succes('Intervenant remplacé.');
      this.annonce.set(`${this.entrant} remplace ${this.sortantAffiche()}.`);
      this.choisie.set(null);
      this.conflitsDeRemplacement.set([]);
      this.acceptationDeRemplacement = '';
      this.aRemplacer.set(await this.service.aRemplacer(this.sortantAffiche(), this.du || null, this.au || null));
    } catch (erreur) {
      const refus = refusDAssignation(erreur);
      this.conflitsDeRemplacement.set(refus?.conflits ?? []);
      this.erreurDeRemplacement.set(refusDeContinuite(erreur));
    }
  }

  protected async rechercher(): Promise<void> {
    const terme = this.terme.trim();
    if (!terme) {
      return;
    }
    try {
      this.trouves.set(await this.planification.rechercherDesUsagers(terme));
    } catch {
      this.trouves.set([]);
    }
    this.rechercheFaite.set(true);
  }

  protected async ouvrir(usager: UsagerTrouve): Promise<void> {
    this.erreurDeSuspension.set('');
    try {
      this.suspensions.set(await this.service.suspensions(usager.identifiant));
      this.usager.set(usager);
      this.trouves.set([]);
      this.rechercheFaite.set(false);
      this.annonce.set(`Suspensions de ${usager.nomAffichage} affichées.`);
    } catch (erreur) {
      this.erreurDeSuspension.set(refusDeContinuite(erreur));
    }
  }

  protected async suspendre(usager: UsagerTrouve): Promise<void> {
    this.erreurDeSuspension.set('');
    try {
      await this.service.suspendre(usager.identifiant, {
        motif: this.motifDeSuspension, precision: texteOuRien(this.precisionDeSuspension), du: this.suspenduDu,
        au: this.suspenduAu || null, services: this.servicesVises(),
      });
      this.notifications.succes('Services suspendus.');
      this.annonce.set(`Les services de ${usager.nomAffichage} sont suspendus.`);
      this.suspensions.set(await this.service.suspensions(usager.identifiant));
    } catch (erreur) {
      this.erreurDeSuspension.set(refusDeContinuite(erreur));
    }
  }

  protected async reprendre(suspension: Suspension): Promise<void> {
    const cle = suspension.identifiant;
    this.erreursDeReprise.set({ ...this.erreursDeReprise(), [cle]: '' });
    try {
      await this.service.reprendre(cle, this.reprises[cle] ?? '', texteOuRien(this.notes[cle]));
      this.notifications.succes('Services repris.');
      this.annonce.set('Les services sont repris.');
      this.suspensions.set(await this.service.suspensions(suspension.usager));
    } catch (erreur) {
      this.erreursDeReprise.set({ ...this.erreursDeReprise(), [cle]: refusDeContinuite(erreur) });
    }
  }

  protected async apercevoir(): Promise<void> {
    this.erreurDeTransfert.set('');
    this.apercu.set(null);
    try {
      this.apercu.set(await this.service.apercu(this.commandeDeTransfert()));
      this.annonce.set('Aperçu du transfert affiché; rien n’est encore transféré.');
    } catch (erreur) {
      this.erreurDeTransfert.set(refusDeContinuite(erreur));
    }
  }

  protected async transferer(): Promise<void> {
    this.erreurDeTransfert.set('');
    try {
      const fait = await this.service.transferer(this.commandeDeTransfert());
      this.notifications.succes('Charge transférée.');
      this.annonce.set(`${fait.transferes} élément(s) transféré(s) à ${fait.entrant}.`);
      this.apercu.set(null);
      this.acceptationDeTransfert = '';
      await this.relireLesTransferts();
    } catch (erreur) {
      this.erreurDeTransfert.set(refusDeContinuite(erreur));
    }
  }

  private commandeDeTransfert() {
    const usager = this.usager();
    return {
      sortant: this.cedant, entrant: this.recevant,
      usager: usager && this.seulementLUsager ? usager.identifiant : null, dateDEffet: this.dateDEffet,
      motif: this.motifDeTransfert, precision: texteOuRien(this.precisionDeTransfert),
      motifDAcceptation: texteOuRien(this.acceptationDeTransfert),
    };
  }

  private async relireLesTransferts(): Promise<void> {
    try {
      this.transferts.set(await this.service.transferts());
    } catch {
      this.transferts.set([]);
    }
  }
}
