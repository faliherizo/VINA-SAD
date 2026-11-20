import { ChangeDetectionStrategy, Component, inject, signal } from '@angular/core';
import { FormsModule } from '@angular/forms';

import { Notifications } from '../../noyau/notifications';
import { STYLES_DES_HORAIRES } from '../horaires/styles-horaires';
import { STYLES_DES_CHARGES } from './charge-de-travail';
import {
  Attribution,
  AttributionsDeLUsager,
  ChargeDeCas,
  ChargeDIntervenant,
  LIBELLES_DES_PROVENANCES,
  ServiceCharges,
  UsagerTrouve,
  etatDeLaCharge,
  refusEnClair,
} from './service-charges';

/**
 * La charge de cas (critère 5.10 du Devis, ADR-0045) : par intervenant, ses usagers attribués comparés à la
 * charge de cas cible de son port d'attache; par territoire de résidence et par programme, les usagers
 * rattachés, ceux qui ont un intervenant et la capacité des intervenants attachés. On y attribue un usager à un
 * intervenant dans un rôle (pivot, professionnel), et l'on termine une attribution : l'historique se garde.
 */
@Component({
  selector: 'ts-charges-de-cas',
  changeDetection: ChangeDetectionStrategy.OnPush,
  imports: [FormsModule],
  styles: [
    STYLES_DES_HORAIRES,
    STYLES_DES_CHARGES,
    `
      .sous-liste {
        list-style: none;
        margin: var(--ts-espace-2) 0 0;
        padding: 0;
        display: flex;
        flex-direction: column;
        gap: var(--ts-espace-1);
      }

      .sous-liste li {
        overflow-wrap: anywhere;
      }

      textarea.ts-champ__controle {
        min-height: 4rem;
      }
    `,
  ],
  template: `
    <header class="ts-entete-page">
      <div class="ts-entete-page__titre">
        <h1>Charges de cas</h1>
        <p class="ts-entete-page__precision">
          Usagers attribués à chaque intervenant, comparés à la charge de cas cible; répartition par territoire et
          par programme.
        </p>
      </div>
    </header>

    <p class="ts-lecteur-ecran" role="status">{{ annonce() }}</p>

    <section class="ts-carte" aria-labelledby="titre-repartition">
      <div class="ts-carte__entete">
        <h2 id="titre-repartition">Charge par intervenant</h2>
      </div>
      <div class="ts-carte__corps">
        <form class="barre" (ngSubmit)="charger()" aria-label="Filtrer la charge de cas">
          <div class="champ">
            <label for="cas-territoire">Territoire de l'usager</label>
            <select id="cas-territoire" class="ts-champ__controle" name="territoire" [(ngModel)]="territoire">
              <option value="">Tous les territoires</option>
              @for (choix of charge()?.territoires ?? []; track choix.id) {
                <option [value]="choix.id">{{ choix.libelle }}</option>
              }
            </select>
          </div>
          <div class="champ">
            <label for="cas-programme">Programme</label>
            <select id="cas-programme" class="ts-champ__controle" name="programme" [(ngModel)]="programme">
              <option value="">Tous les programmes</option>
              @for (choix of charge()?.programmes ?? []; track choix.id) {
                <option [value]="choix.id">{{ choix.libelle }}</option>
              }
            </select>
          </div>
          <button type="submit" class="ts-bouton ts-bouton--principal">Afficher</button>
        </form>
        @if (erreur()) {
          <p class="erreur" role="alert">{{ erreur() }}</p>
        }
        @if (charge(); as c) {
          <p class="totaux">Au {{ c.le }}.</p>
          <div class="ts-tableau-cadre" tabindex="0" role="region" aria-labelledby="titre-repartition">
            <table class="ts-tableau">
              <caption class="ts-lecteur-ecran">Usagers attribués à chaque intervenant et cible</caption>
              <thead>
                <tr>
                  <th scope="col">Intervenant</th>
                  <th scope="col">Port d'attache</th>
                  <th scope="col" class="nombre">Usagers</th>
                  <th scope="col" class="nombre">Cible</th>
                  <th scope="col">État</th>
                </tr>
              </thead>
              <tbody>
                @for (ligne of c.intervenants; track ligne.intervenant) {
                  <tr>
                    <th scope="row">{{ ligne.intervenant }}</th>
                    <td>{{ ligne.unite ?? 'Aucun' }}</td>
                    <td class="nombre">{{ usagers(ligne, c) }}</td>
                    <td class="nombre">{{ ligne.cible > 0 ? ligne.cible : '—' }} ({{ provenance(ligne) }})</td>
                    <td>{{ etat(ligne) }}</td>
                  </tr>
                } @empty {
                  <tr><td colspan="5">Aucun intervenant ne répond à ce filtre.</td></tr>
                }
              </tbody>
            </table>
          </div>
          <p class="note">
            La cible est le paramètre « charge de cas cible par intervenant » qui vaut au port d'attache de
            l'intervenant (unité, puis territoire, puis établissement). Zéro signifie qu'aucune cible n'est fixée.
          </p>
        }
      </div>
    </section>

    @if (charge(); as c) {
      <section class="ts-carte" aria-labelledby="titre-lieux">
        <div class="ts-carte__entete">
          <h2 id="titre-lieux">Par territoire et par programme</h2>
        </div>
        <div class="ts-carte__corps">
          <ul class="liste" aria-label="Charge de cas par territoire">
            @for (lieu of c.parTerritoire; track lieu.code) {
              <li class="ligne">
                <div class="ligne__principal">
                  <p class="ligne__titre">{{ lieu.libelle }}</p>
                  <p class="detail">
                    {{ lieu.rattaches }} usager(s) rattaché(s), {{ lieu.attribues }} avec un intervenant,
                    {{ lieu.sansIntervenant }} sans intervenant.
                  </p>
                  <p class="detail">
                    Capacité : {{ lieu.capacite }}{{ lieu.capacitePartielle ? ' au moins (un intervenant attaché n’a pas de cible)' : '' }}
                    {{ lieu.depassement > 0 ? '— dépassée de ' + lieu.depassement : '' }}
                  </p>
                  <ul class="sous-liste" [attr.aria-label]="'Programmes de ' + lieu.libelle">
                    @for (ligne of lieu.programmes; track ligne.programme.id) {
                      <li>
                        {{ ligne.programme.libelle }} : {{ ligne.rattaches }} rattaché(s), {{ ligne.attribues }}
                        avec un intervenant
                      </li>
                    }
                  </ul>
                </div>
              </li>
            } @empty {
              <li class="vide">Aucun territoire.</li>
            }
          </ul>
        </div>
      </section>
    }

    <section class="ts-carte" aria-labelledby="titre-attribuer">
      <div class="ts-carte__entete">
        <h2 id="titre-attribuer">Attribuer un usager</h2>
      </div>
      <div class="ts-carte__corps">
        <form class="barre" (ngSubmit)="rechercher()" aria-label="Rechercher un usager au registre">
          <div class="champ">
            <label for="cas-terme">Nom ou NAM de l'usager</label>
            <input id="cas-terme" class="ts-champ__controle" name="terme" [(ngModel)]="terme" autocomplete="off" />
          </div>
          <button type="submit" class="ts-bouton">Rechercher</button>
        </form>
        @if (trouves().length) {
          <ul class="liste" aria-label="Usagers trouvés">
            @for (usager of trouves(); track usager.identifiant) {
              <li class="ligne">
                <div class="ligne__principal">
                  <p class="ligne__titre">{{ usager.nomAffichage }}</p>
                  <p class="ligne__meta">Né(e) le {{ usager.dateDeNaissance }}</p>
                </div>
                <button type="button" class="ts-bouton" (click)="ouvrir(usager)">
                  Voir les attributions de {{ usager.nomAffichage }}
                </button>
              </li>
            }
          </ul>
        } @else if (rechercheFaite()) {
          <p class="vide">Aucun usager ne répond à ce terme.</p>
        }

        @if (historique(); as h) {
          <h3 id="titre-historique">Attributions de {{ h.nom }}</h3>
          <form class="formulaire" (ngSubmit)="attribuer(h)" aria-labelledby="titre-nouvelle">
            <p id="titre-nouvelle" class="ligne__titre">Nouvelle attribution</p>
            <div class="grille">
              <div class="champ">
                <label for="cas-intervenant">Intervenant</label>
                <select id="cas-intervenant" class="ts-champ__controle" name="intervenant" [(ngModel)]="intervenant"
                        required>
                  <option value="">Choisir…</option>
                  @for (ligne of charge()?.intervenants ?? []; track ligne.intervenant) {
                    <option [value]="ligne.intervenant">{{ ligne.intervenant }}</option>
                  }
                </select>
              </div>
              <div class="champ">
                <label for="cas-role">Rôle auprès de l'usager</label>
                <select id="cas-role" class="ts-champ__controle" name="role" [(ngModel)]="role" required>
                  <option value="">Choisir…</option>
                  @for (choix of h.roles; track choix.id) {
                    <option [value]="choix.id">{{ choix.libelle }}</option>
                  }
                </select>
              </div>
              <div class="champ">
                <label for="cas-debut">À compter du</label>
                <input id="cas-debut" class="ts-champ__controle" type="date" name="debut" [(ngModel)]="debut"
                       [max]="h.le" />
              </div>
            </div>
            @if (erreurDAttribution()) {
              <p class="erreur" role="alert">{{ erreurDAttribution() }}</p>
            }
            <div class="actions">
              <button type="submit" class="ts-bouton ts-bouton--principal">Attribuer</button>
            </div>
          </form>

          <ul class="liste" [attr.aria-label]="'Historique des attributions de ' + h.nom">
            @for (attribution of h.attributions; track attribution.identifiant) {
              <li class="ligne">
                <div class="ligne__principal">
                  <p class="ligne__titre">
                    {{ attribution.intervenant }} — {{ attribution.role.libelle }}
                    {{ attribution.active ? '(en cours)' : '(terminée)' }}
                  </p>
                  <p class="detail">
                    Depuis le {{ attribution.debut }}, attribuée par {{ attribution.attribueePar }}.
                    @if (attribution.fin) {
                      Fin le {{ attribution.fin }} par {{ attribution.termineePar }} : {{ attribution.motifDeFin }}.
                    }
                  </p>
                </div>
                @if (!attribution.fin) {
                  <form class="formulaire" (ngSubmit)="terminer(attribution)"
                        [attr.aria-label]="'Terminer l’attribution de ' + attribution.intervenant">
                    <div class="grille">
                      <div class="champ">
                        <label [for]="'fin-' + attribution.identifiant">Fin à compter du</label>
                        <input [id]="'fin-' + attribution.identifiant" class="ts-champ__controle" type="date"
                               name="fin" [(ngModel)]="fins[attribution.identifiant]" [min]="attribution.debut"
                               [max]="h.le" />
                      </div>
                      <div class="champ">
                        <label [for]="'motif-' + attribution.identifiant">Motif de la fin</label>
                        <textarea [id]="'motif-' + attribution.identifiant" class="ts-champ__controle" name="motif"
                                  maxlength="500" [(ngModel)]="motifs[attribution.identifiant]"></textarea>
                      </div>
                    </div>
                    @if (erreursDeFin()[attribution.identifiant]; as erreurDeFin) {
                      <p class="erreur" role="alert">{{ erreurDeFin }}</p>
                    }
                    <div class="actions">
                      <button type="submit" class="ts-bouton">Terminer l'attribution de {{ attribution.intervenant }}</button>
                    </div>
                  </form>
                }
              </li>
            } @empty {
              <li class="vide">Aucune attribution pour cet usager.</li>
            }
          </ul>
        }
      </div>
    </section>
  `,
})
export class ChargesDeCasEcran {
  private readonly service = inject(ServiceCharges);
  private readonly notifications = inject(Notifications);

  protected readonly charge = signal<ChargeDeCas | null>(null);
  protected readonly erreur = signal('');
  protected readonly annonce = signal('');
  protected readonly trouves = signal<readonly UsagerTrouve[]>([]);
  protected readonly rechercheFaite = signal(false);
  protected readonly historique = signal<AttributionsDeLUsager | null>(null);
  protected readonly erreurDAttribution = signal('');
  protected readonly erreursDeFin = signal<Readonly<Record<string, string>>>({});

  protected territoire = '';
  protected programme = '';
  protected terme = '';
  protected intervenant = '';
  protected role = '';
  protected debut = '';
  protected fins: Record<string, string> = {};
  protected motifs: Record<string, string> = {};

  constructor() {
    void this.charger();
  }

  protected etat(ligne: ChargeDIntervenant): string {
    return etatDeLaCharge(ligne);
  }

  protected provenance(ligne: ChargeDIntervenant): string {
    return LIBELLES_DES_PROVENANCES[ligne.provenance] ?? ligne.provenance;
  }

  /** Avec un filtre, les usagers retenus sur l'ensemble de ses usagers. */
  protected usagers(ligne: ChargeDIntervenant, charge: ChargeDeCas): string {
    const filtre = charge.territoire || charge.programme;
    return filtre ? `${ligne.usagersRetenus} sur ${ligne.usagers}` : `${ligne.usagers}`;
  }

  protected async charger(): Promise<void> {
    this.erreur.set('');
    try {
      this.charge.set(await this.service.cas(this.territoire || undefined, this.programme || undefined));
      this.annonce.set('Charge de cas affichée.');
    } catch (erreur) {
      this.erreur.set(refusEnClair(erreur));
    }
  }

  protected async rechercher(): Promise<void> {
    const terme = this.terme.trim();
    if (!terme) {
      return;
    }
    try {
      this.trouves.set(await this.service.rechercherDesUsagers(terme));
    } catch {
      this.trouves.set([]);
    }
    this.rechercheFaite.set(true);
  }

  protected async ouvrir(usager: UsagerTrouve): Promise<void> {
    this.erreurDAttribution.set('');
    try {
      this.historique.set(await this.service.attributions(usager.identifiant));
      this.annonce.set(`Attributions de ${usager.nomAffichage} affichées.`);
    } catch (erreur) {
      this.erreurDAttribution.set(refusEnClair(erreur));
    }
  }

  protected async attribuer(historique: AttributionsDeLUsager): Promise<void> {
    this.erreurDAttribution.set('');
    try {
      this.historique.set(await this.service.attribuer({
        usager: historique.usager, intervenant: this.intervenant, role: this.role, debut: this.debut || null,
      }));
      this.notifications.succes('Usager attribué.');
      this.annonce.set(`${historique.nom} est attribué(e) à ${this.intervenant}.`);
      await this.charger();
    } catch (erreur) {
      this.erreurDAttribution.set(refusEnClair(erreur));
    }
  }

  protected async terminer(attribution: Attribution): Promise<void> {
    const cle = attribution.identifiant;
    this.erreursDeFin.set({ ...this.erreursDeFin(), [cle]: '' });
    try {
      this.historique.set(await this.service.terminer(cle, this.fins[cle] || null, this.motifs[cle] ?? ''));
      this.notifications.succes('Attribution terminée.');
      this.annonce.set(`L'attribution de ${attribution.intervenant} est terminée.`);
      await this.charger();
    } catch (erreur) {
      this.erreursDeFin.set({ ...this.erreursDeFin(), [cle]: refusEnClair(erreur) });
    }
  }
}
