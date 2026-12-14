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
import { libellesDeLEcran } from '../../noyau/libelles';
import { LIBELLES_CHARGES_DE_CAS } from './libelles-charges-de-cas';
import { LIBELLES_SERVICE_CHARGES } from './libelles-service-charges';
import { AnnonceDuRefus } from '../../noyau/annonce-du-refus';
import { ChampAutocompletion, Suggestion, suggererParmi } from '../../partage/champ-autocompletion';
import { Pagination } from '../../partage/pagination';
import { PaginationLocale } from '../../partage/pagination-locale';

/**
 * La charge de cas (critère 5.10 du Devis, ADR-0045) : par intervenant, ses usagers attribués comparés à la
 * charge de cas cible de son port d'attache; par territoire de résidence et par programme, les usagers
 * rattachés, ceux qui ont un intervenant et la capacité des intervenants attachés. On y attribue un usager à un
 * intervenant dans un rôle (pivot, professionnel), et l'on termine une attribution : l'historique se garde.
 */
@Component({
  selector: 'ts-charges-de-cas',
  changeDetection: ChangeDetectionStrategy.OnPush,
  imports: [Pagination, AnnonceDuRefus, FormsModule, ChampAutocompletion],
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
        <h1>{{ t('ecran.charges-de-cas.charges-de-cas') }}</h1>
        <p class="ts-entete-page__precision">
          {{ t('ecran.charges-de-cas.usagers-attribues-a-chaque-intervenant') }}
        </p>
      </div>
    </header>

    <p class="ts-lecteur-ecran" role="status">{{ annonce() }}</p>

    <section class="ts-carte" aria-labelledby="titre-repartition">
      <div class="ts-carte__entete">
        <h2 id="titre-repartition">{{ t('ecran.charges-de-cas.charge-par-intervenant') }}</h2>
      </div>
      <div class="ts-carte__corps">
        <form class="barre" (ngSubmit)="charger()" [attr.aria-label]="t('ecran.charges-de-cas.filtrer-la-charge-de-cas')">
          <div class="champ">
            <label for="cas-territoire">{{ t('ecran.charges-de-cas.territoire-de-l-usager') }}</label>
            <select id="cas-territoire" class="ts-champ__controle" name="territoire" [(ngModel)]="territoire">
              <option value="">{{ t('ecran.charges-de-cas.tous-les-territoires') }}</option>
              @for (choix of charge()?.territoires ?? []; track choix.id) {
                <option [value]="choix.id">{{ choix.libelle }}</option>
              }
            </select>
          </div>
          <div class="champ">
            <label for="cas-programme">{{ t('ecran.charges-de-cas.programme') }}</label>
            <select id="cas-programme" class="ts-champ__controle" name="programme" [(ngModel)]="programme">
              <option value="">{{ t('ecran.charges-de-cas.tous-les-programmes') }}</option>
              @for (choix of charge()?.programmes ?? []; track choix.id) {
                <option [value]="choix.id">{{ choix.libelle }}</option>
              }
            </select>
          </div>
          <button type="submit" class="ts-bouton ts-bouton--principal">{{ t('ecran.charges-de-cas.afficher') }}</button>
        </form>
        @if (erreur()) {
          <p class="erreur" role="alert" [tsRefusDuServeur]="erreur()">{{ erreur() }}</p>
        }
        @if (charge(); as c) {
          <p class="totaux">{{ t('ecran.charges-de-cas.au', { le: c.le }) }}</p>
          <div class="ts-tableau-cadre" tabindex="0" role="region" aria-labelledby="titre-repartition">
            <table class="ts-tableau">
              <caption class="ts-lecteur-ecran">{{ t('ecran.charges-de-cas.usagers-attribues-a-chaque-intervenant-2') }}</caption>
              <thead>
                <tr>
                  <th scope="col">{{ t('ecran.charges-de-cas.intervenant') }}</th>
                  <th scope="col">{{ t('ecran.charges-de-cas.port-d-attache') }}</th>
                  <th scope="col" class="nombre">{{ t('ecran.charges-de-cas.usagers') }}</th>
                  <th scope="col" class="nombre">{{ t('ecran.charges-de-cas.cible') }}</th>
                  <th scope="col">{{ t('ecran.charges-de-cas.etat') }}</th>
                </tr>
              </thead>
              <tbody>
                @for (ligne of pagesDesIntervenants.elements(); track ligne.intervenant) {
                  <tr>
                    <th scope="row">{{ ligne.intervenant }}</th>
                    <td>{{ ligne.unite ?? t('ecran.charges-de-cas.aucun') }}</td>
                    <td class="nombre">{{ usagers(ligne, c) }}</td>
                    <td class="nombre">{{ ligne.cible > 0 ? ligne.cible : '—' }} ({{ provenance(ligne) }})</td>
                    <td>{{ etat(ligne) }}</td>
                  </tr>
                } @empty {
                  <tr><td colspan="5">{{ t('ecran.charges-de-cas.aucun-intervenant-ne-repond-a-ce-filtre') }}</td></tr>
                }
              </tbody>
            </table>
          </div>
          <ts-pagination [pagination]="pagesDesIntervenants" [objet]="t('ecran.charges-de-cas.usagers-attribues-a-chaque-intervenant-2')" />
          <p class="note">
            {{ t('ecran.charges-de-cas.la-cible-est-le-parametre-charge-de-cas-cible') }}
          </p>
        }
      </div>
    </section>

    @if (charge(); as c) {
      <section class="ts-carte" aria-labelledby="titre-lieux">
        <div class="ts-carte__entete">
          <h2 id="titre-lieux">{{ t('ecran.charges-de-cas.par-territoire-et-par-programme') }}</h2>
        </div>
        <div class="ts-carte__corps">
          <ul class="liste" [attr.aria-label]="t('ecran.charges-de-cas.charge-de-cas-par-territoire')">
            @for (lieu of c.parTerritoire; track lieu.code) {
              <li class="ligne">
                <div class="ligne__principal">
                  <p class="ligne__titre">{{ lieu.libelle }}</p>
                  <p class="detail">
                    {{ t('ecran.charges-de-cas.usager-s-rattache-s-avec-un-intervenant', { rattaches: lieu.rattaches, attribues: lieu.attribues, sansIntervenant: lieu.sansIntervenant }) }}
                  </p>
                  <p class="detail">
                    {{ t(lieu.capacitePartielle ? 'ecran.charges-de-cas.capacite-au-moins-un-intervenant-attache' : 'ecran.charges-de-cas.capacite', { capacite: lieu.capacite, depassement: lieu.depassement > 0 ? t('ecran.charges-de-cas.depassee', { depassement: lieu.depassement }) : '' }) }}
                  </p>
                  <ul class="sous-liste" [attr.aria-label]="t('ecran.charges-de-cas.programmes', { lieu: lieu.libelle })">
                    @for (ligne of lieu.programmes; track ligne.programme.id) {
                      <li>
                        {{ t('ecran.charges-de-cas.rattache-s-avec-un-intervenant', { programme: ligne.programme.libelle, rattaches: ligne.rattaches, attribues: ligne.attribues }) }}
                      </li>
                    }
                  </ul>
                </div>
              </li>
            } @empty {
              <li class="vide">{{ t('ecran.charges-de-cas.aucun-territoire') }}</li>
            }
          </ul>
        </div>
      </section>
    }

    <section class="ts-carte" aria-labelledby="titre-attribuer">
      <div class="ts-carte__entete">
        <h2 id="titre-attribuer">{{ t('ecran.charges-de-cas.attribuer-un-usager') }}</h2>
      </div>
      <div class="ts-carte__corps">
        <form class="barre" (ngSubmit)="rechercher()" [attr.aria-label]="t('ecran.charges-de-cas.rechercher-un-usager-au-registre')">
          <div class="champ">
            <label for="cas-terme">{{ t('ecran.charges-de-cas.nom-ou-nam-de-l-usager') }}</label>
            <input id="cas-terme" class="ts-champ__controle" name="terme" [(ngModel)]="terme" autocomplete="off" />
          </div>
          <button type="submit" class="ts-bouton">{{ t('ecran.charges-de-cas.rechercher') }}</button>
        </form>
        @if (trouves().length) {
          <ul class="liste" [attr.aria-label]="t('ecran.charges-de-cas.usagers-trouves')">
            @for (usager of pagesDesTrouves.elements(); track usager.identifiant) {
              <li class="ligne">
                <div class="ligne__principal">
                  <p class="ligne__titre">{{ usager.nomAffichage }}</p>
                  <p class="ligne__meta">{{ t('ecran.charges-de-cas.ne-e', { dateDeNaissance: usager.dateDeNaissance }) }}</p>
                </div>
                <button type="button" class="ts-bouton" (click)="ouvrir(usager)">
                  {{ t('ecran.charges-de-cas.voir-les-attributions', { nomAffichage: usager.nomAffichage }) }}
                </button>
              </li>
            }
          </ul>
          <ts-pagination [pagination]="pagesDesTrouves" [objet]="t('ecran.charges-de-cas.usagers-trouves')" />
        } @else if (rechercheFaite()) {
          <p class="vide">{{ t('ecran.charges-de-cas.aucun-usager-ne-repond-a-ce-terme') }}</p>
        }

        @if (historique(); as h) {
          <h3 id="titre-historique">{{ t('ecran.charges-de-cas.attributions', { h: h.nom }) }}</h3>
          <form class="formulaire" (ngSubmit)="attribuer(h)" aria-labelledby="titre-nouvelle">
            <p id="titre-nouvelle" class="ligne__titre">{{ t('ecran.charges-de-cas.nouvelle-attribution') }}</p>
            <div class="ts-formulaire">
              <!-- US-635 : l'intervenant se choisit dès trois caractères, parmi ceux de la charge déjà lue. -->
              <ts-champ-autocompletion
                class="champ"
                identifiant="cas-intervenant"
                nom="intervenant"
                [intitule]="t('ecran.charges-de-cas.intervenant')"
                [requis]="true"
                [rechercher]="chercherUnIntervenant"
                [(valeur)]="intervenant"
              />
              <div class="ts-champ">
                <label class="ts-champ__intitule" for="cas-role">{{ t('ecran.charges-de-cas.role-aupres-de-l-usager') }}</label>
                <select id="cas-role" class="ts-champ__controle" name="role" [(ngModel)]="role" required>
                  <option value="">{{ t('ecran.charges-de-cas.choisir') }}</option>
                  @for (choix of h.roles; track choix.id) {
                    <option [value]="choix.id">{{ choix.libelle }}</option>
                  }
                </select>
              </div>
              <div class="ts-champ">
                <label class="ts-champ__intitule" for="cas-debut">{{ t('ecran.charges-de-cas.a-compter') }}</label>
                <input id="cas-debut" class="ts-champ__controle" type="date" name="debut" [(ngModel)]="debut"
                       [max]="h.le" />
              </div>
            </div>
            @if (erreurDAttribution()) {
              <p class="erreur" role="alert" [tsRefusDuServeur]="erreurDAttribution()">{{ erreurDAttribution() }}</p>
            }
            <div class="actions">
              <button type="submit" class="ts-bouton ts-bouton--principal">{{ t('ecran.charges-de-cas.attribuer') }}</button>
            </div>
          </form>

          <ul class="liste" [attr.aria-label]="t('ecran.charges-de-cas.historique-des-attributions', { h: h.nom })">
            @for (attribution of h.attributions; track attribution.identifiant) {
              <li class="ligne">
                <div class="ligne__principal">
                  <p class="ligne__titre">
                    {{ attribution.intervenant }} — {{ attribution.role.libelle }}
                    {{ t(attribution.active ? 'ecran.charges-de-cas.en-cours' : 'ecran.charges-de-cas.terminee') }}
                  </p>
                  <p class="detail">
                    {{ t('ecran.charges-de-cas.depuis-le-attribuee', { debut: attribution.debut, attribueePar: attribution.attribueePar }) }}
                    @if (attribution.fin) {
                      {{ t('ecran.charges-de-cas.fin', { fin: attribution.fin, termineePar: attribution.termineePar, motifDeFin: attribution.motifDeFin }) }}
                    }
                  </p>
                </div>
                @if (!attribution.fin) {
                  <form class="formulaire" (ngSubmit)="terminer(attribution)"
                        [attr.aria-label]="t('ecran.charges-de-cas.terminer-l-attribution', { intervenant: attribution.intervenant })">
                    <div class="ts-formulaire">
                      <div class="ts-champ">
                        <label class="ts-champ__intitule" [for]="'fin-' + attribution.identifiant">{{ t('ecran.charges-de-cas.fin-a-compter') }}</label>
                        <input [id]="'fin-' + attribution.identifiant" class="ts-champ__controle" type="date"
                               name="fin" [(ngModel)]="fins[attribution.identifiant]" [min]="attribution.debut"
                               [max]="h.le" />
                      </div>
                      <div class="ts-champ">
                        <label class="ts-champ__intitule" [for]="'motif-' + attribution.identifiant">{{ t('ecran.charges-de-cas.motif-de-la-fin') }}</label>
                        <textarea [id]="'motif-' + attribution.identifiant" class="ts-champ__controle" name="motif"
                                  maxlength="500" [(ngModel)]="motifs[attribution.identifiant]"></textarea>
                      </div>
                    </div>
                    @if (erreursDeFin()[attribution.identifiant]; as erreurDeFin) {
                      <p class="erreur" role="alert" [tsRefusDuServeur]="erreurDeFin">{{ erreurDeFin }}</p>
                    }
                    <div class="actions">
                      <button type="submit" class="ts-bouton">{{ t('ecran.charges-de-cas.terminer-l-attribution-2', { intervenant: attribution.intervenant }) }}</button>
                    </div>
                  </form>
                }
              </li>
            } @empty {
              <li class="vide">{{ t('ecran.charges-de-cas.aucune-attribution-pour-cet-usager') }}</li>
            }
          </ul>
        }
      </div>
    </section>
  `,
})
export class ChargesDeCasEcran {
  protected readonly t = libellesDeLEcran({ ...LIBELLES_CHARGES_DE_CAS, ...LIBELLES_SERVICE_CHARGES });
  protected readonly pagesDesTrouves = new PaginationLocale(() => this.trouves());
  protected readonly pagesDesIntervenants = new PaginationLocale(() => this.charge()?.intervenants);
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

  /** Les intervenants de la charge déjà lue, donc déjà bornée à la portée de la personne (ADR-0239). */
  protected readonly chercherUnIntervenant = (saisie: string): Promise<readonly Suggestion[]> =>
    Promise.resolve(suggererParmi(
      (this.charge()?.intervenants ?? []).map((ligne) => ({ valeur: ligne.intervenant, libelle: ligne.intervenant })),
      saisie,
    ));
  protected fins: Record<string, string> = {};
  protected motifs: Record<string, string> = {};

  constructor() {
    void this.charger();
  }

  protected etat(ligne: ChargeDIntervenant): string {
    return etatDeLaCharge(ligne, this.t);
  }

  protected provenance(ligne: ChargeDIntervenant): string {
    return LIBELLES_DES_PROVENANCES(this.t)[ligne.provenance] ?? ligne.provenance;
  }

  /** Avec un filtre, les usagers retenus sur l'ensemble de ses usagers. */
  protected usagers(ligne: ChargeDIntervenant, charge: ChargeDeCas): string {
    const filtre = charge.territoire || charge.programme;
    return filtre ? this.t('ecran.charges-de-cas.sur', { usagersRetenus: ligne.usagersRetenus, usagers: ligne.usagers }) : `${ligne.usagers}`;
  }

  protected async charger(): Promise<void> {
    if (await this.relireLaCharge()) {
      this.annonce.set(this.t('ecran.charges-de-cas.charge-de-cas-affichee'));
    }
  }

  /** Relit la charge sans l'annoncer : après un geste, c'est le résultat du geste qu'entend le lecteur d'écran. */
  private async relireLaCharge(): Promise<boolean> {
    this.erreur.set('');
    try {
      this.charge.set(await this.service.cas(this.territoire || undefined, this.programme || undefined));
      return true;
    } catch (erreur) {
      this.erreur.set(refusEnClair(erreur, this.t));
      return false;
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
      this.annonce.set(this.t('ecran.charges-de-cas.attributions-de-affichees', { nomAffichage: usager.nomAffichage }));
    } catch (erreur) {
      this.erreurDAttribution.set(refusEnClair(erreur, this.t));
    }
  }

  protected async attribuer(historique: AttributionsDeLUsager): Promise<void> {
    this.erreurDAttribution.set('');
    try {
      this.historique.set(await this.service.attribuer({
        usager: historique.usager, intervenant: this.intervenant, role: this.role, debut: this.debut || null,
      }));
      this.notifications.succes(this.t('ecran.charges-de-cas.usager-attribue'));
      await this.relireLaCharge();
      this.annonce.set(this.t('ecran.charges-de-cas.est-attribue-e', { historique: historique.nom, intervenant: this.intervenant }));
    } catch (erreur) {
      this.erreurDAttribution.set(refusEnClair(erreur, this.t));
    }
  }

  protected async terminer(attribution: Attribution): Promise<void> {
    const cle = attribution.identifiant;
    this.erreursDeFin.set({ ...this.erreursDeFin(), [cle]: '' });
    try {
      this.historique.set(await this.service.terminer(cle, this.fins[cle] || null, this.motifs[cle] ?? ''));
      this.notifications.succes(this.t('ecran.charges-de-cas.attribution-terminee'));
      await this.relireLaCharge();
      this.annonce.set(this.t('ecran.charges-de-cas.l-attribution-de-est-terminee', { intervenant: attribution.intervenant }));
    } catch (erreur) {
      this.erreursDeFin.set({ ...this.erreursDeFin(), [cle]: refusEnClair(erreur, this.t) });
    }
  }
}
