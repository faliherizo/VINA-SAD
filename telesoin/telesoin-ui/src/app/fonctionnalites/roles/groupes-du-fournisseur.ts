import { DateRegionale } from '../../noyau/formats-regionaux';
import { HttpClient } from '@angular/common/http';
import { ChangeDetectionStrategy, Component, OnInit, inject, input, signal } from '@angular/core';
import { firstValueFrom } from 'rxjs';

import { urlApi } from '../../noyau/configuration';
import { Notifications } from '../../noyau/notifications';
import { libellesDeLEcran } from '../../noyau/libelles';
import { AnnonceDuRefus } from '../../noyau/annonce-du-refus';
import { Pagination } from '../../partage/pagination';
import { PaginationLocale } from '../../partage/pagination-locale';
import { LIBELLES_GROUPES_DU_FOURNISSEUR } from './libelles-groupes-du-fournisseur';

/** Un groupe du fournisseur d'identités qui propose un rôle personnalisé à la première connexion. */
interface VueCorrespondance {
  readonly id: string;
  readonly groupe: string;
  readonly libelleDuGroupe: string | null;
  readonly role: string;
  readonly libelleDuRole: string;
  readonly declareePar: string;
  readonly declareeLe: string;
}

/** Un rôle proposé par un groupe, en attente de la décision de l'administration. */
interface VuePropositionDeRole {
  readonly id: string;
  readonly compte: string;
  readonly role: string;
  readonly libelleDuRole: string;
  readonly groupe: string;
  readonly proposeeLe: string;
}

/** Un rôle personnalisé, actif, que l'écran des rôles a déjà lu. */
export interface RoleProposable {
  readonly id: string;
  readonly libelle: string;
}

const CORRESPONDANCES = '/api/administration/roles/groupes-du-fournisseur';
const PROPOSITIONS = '/api/administration/roles/propositions';

/**
 * Correspondance optionnelle entre groupes du fournisseur d'identités et rôles (critère 18.8, US-629, ADR-0249).
 *
 * <p>Les groupes proposent, l'administration dispose : une proposition naît à la première connexion
 * institutionnelle seulement, et n'accorde rien avant d'être confirmée ici — la confirmation passe par
 * l'attribution ordinaire, avec ses garde-fous (pas à soi-même, séparation des tâches).
 */
@Component({
  selector: 'ts-groupes-du-fournisseur',
  changeDetection: ChangeDetectionStrategy.OnPush,
  imports: [AnnonceDuRefus, DateRegionale, Pagination],
  template: `
    <section class="ts-carte" aria-labelledby="titre-groupes-du-fournisseur">
      <div class="ts-carte__entete"><h2 id="titre-groupes-du-fournisseur">{{ t('ecran.groupes-du-fournisseur.groupes-du-fournisseur') }}</h2></div>
      <div class="ts-carte__corps">
        <p class="attenue">{{ t('ecran.groupes-du-fournisseur.explication') }}</p>

        <h3 class="sous-titre">{{ t('ecran.groupes-du-fournisseur.propositions-en-attente') }}</h3>
        @if (propositions().length === 0) {
          <p class="attenue">{{ t(chargement() ? 'ecran.groupes-du-fournisseur.chargement' : 'ecran.groupes-du-fournisseur.aucune-proposition') }}</p>
        } @else {
          <div class="ts-tableau-cadre">
            <table class="ts-tableau">
              <caption class="ts-lecteur-ecran">{{ t('ecran.groupes-du-fournisseur.propositions-en-attente') }}</caption>
              <thead>
                <tr>
                  <th scope="col">{{ t('ecran.groupes-du-fournisseur.compte') }}</th>
                  <th scope="col">{{ t('ecran.groupes-du-fournisseur.role-propose') }}</th>
                  <th scope="col">{{ t('ecran.groupes-du-fournisseur.groupe') }}</th>
                  <th scope="col">{{ t('ecran.groupes-du-fournisseur.proposee-le') }}</th>
                  <th scope="col"><span class="ts-lecteur-ecran">{{ t('ecran.groupes-du-fournisseur.actions') }}</span></th>
                </tr>
              </thead>
              <tbody>
                @for (proposition of pagesDesPropositions.elements(); track proposition.id) {
                  <tr>
                    <td>{{ proposition.compte }}</td>
                    <td>{{ proposition.libelleDuRole }}</td>
                    <td class="ts-chiffres identifiant">{{ proposition.groupe }}</td>
                    <td>{{ proposition.proposeeLe | date: 'medium' }}</td>
                    <td>
                      <div class="actions">
                        <button type="button" class="ts-bouton ts-bouton--compact ts-bouton--principal" (click)="confirmer(proposition)">
                          {{ t('ecran.groupes-du-fournisseur.confirmer') }}<span class="ts-lecteur-ecran"> {{ t('ecran.groupes-du-fournisseur.le-role-pour', { role: proposition.libelleDuRole, compte: proposition.compte }) }}</span>
                        </button>
                        <button type="button" class="ts-bouton ts-bouton--compact" (click)="refuser(proposition)">
                          {{ t('ecran.groupes-du-fournisseur.refuser') }}<span class="ts-lecteur-ecran"> {{ t('ecran.groupes-du-fournisseur.le-role-pour', { role: proposition.libelleDuRole, compte: proposition.compte }) }}</span>
                        </button>
                      </div>
                    </td>
                  </tr>
                }
              </tbody>
            </table>
          </div>
          <ts-pagination [pagination]="pagesDesPropositions" [objet]="t('ecran.groupes-du-fournisseur.propositions-en-attente')" />
        }

        <h3 class="sous-titre">{{ t('ecran.groupes-du-fournisseur.correspondances') }}</h3>
        @if (correspondances().length === 0) {
          <p class="attenue">{{ t(chargement() ? 'ecran.groupes-du-fournisseur.chargement' : 'ecran.groupes-du-fournisseur.aucune-correspondance') }}</p>
        } @else {
          <div class="ts-tableau-cadre">
            <table class="ts-tableau">
              <caption class="ts-lecteur-ecran">{{ t('ecran.groupes-du-fournisseur.correspondances') }}</caption>
              <thead>
                <tr>
                  <th scope="col">{{ t('ecran.groupes-du-fournisseur.groupe') }}</th>
                  <th scope="col">{{ t('ecran.groupes-du-fournisseur.nom-du-groupe') }}</th>
                  <th scope="col">{{ t('ecran.groupes-du-fournisseur.role-propose') }}</th>
                  <th scope="col">{{ t('ecran.groupes-du-fournisseur.declaree') }}</th>
                  <th scope="col"><span class="ts-lecteur-ecran">{{ t('ecran.groupes-du-fournisseur.actions') }}</span></th>
                </tr>
              </thead>
              <tbody>
                @for (correspondance of pagesDesCorrespondances.elements(); track correspondance.id) {
                  <tr>
                    <td class="ts-chiffres identifiant">{{ correspondance.groupe }}</td>
                    <td>{{ correspondance.libelleDuGroupe }}</td>
                    <td>{{ correspondance.libelleDuRole }}</td>
                    <td>{{ t('ecran.groupes-du-fournisseur.par-le', { par: correspondance.declareePar, le: (correspondance.declareeLe | date: 'medium') }) }}</td>
                    <td>
                      <button type="button" class="ts-bouton ts-bouton--compact" (click)="retirer(correspondance)">
                        {{ t('ecran.groupes-du-fournisseur.retirer') }}<span class="ts-lecteur-ecran"> {{ t('ecran.groupes-du-fournisseur.la-correspondance', { groupe: nomDuGroupe(correspondance), role: correspondance.libelleDuRole }) }}</span>
                      </button>
                    </td>
                  </tr>
                }
              </tbody>
            </table>
          </div>
          <ts-pagination [pagination]="pagesDesCorrespondances" [objet]="t('ecran.groupes-du-fournisseur.correspondances')" />
        }

        <form class="formulaire" novalidate (submit)="$event.preventDefault(); declarer()">
          <h3 class="formulaire__titre">{{ t('ecran.groupes-du-fournisseur.declarer-une-correspondance') }}</h3>
          <div class="ts-champ">
            <label class="ts-champ__intitule" for="correspondance-groupe">{{ t('ecran.groupes-du-fournisseur.groupe') }}</label>
            <input id="correspondance-groupe" class="ts-champ__controle" required maxlength="128" spellcheck="false"
                   autocomplete="off" aria-describedby="correspondance-groupe-aide" [value]="groupe()"
                   (input)="groupe.set($any($event.target).value)" />
            <p id="correspondance-groupe-aide" class="attenue">{{ t('ecran.groupes-du-fournisseur.groupe-aide') }}</p>
          </div>
          <div class="ts-champ">
            <label class="ts-champ__intitule" for="correspondance-libelle">{{ t('ecran.groupes-du-fournisseur.nom-du-groupe') }}</label>
            <input id="correspondance-libelle" class="ts-champ__controle" maxlength="120" [value]="libelleDuGroupe()"
                   (input)="libelleDuGroupe.set($any($event.target).value)" />
          </div>
          <div class="ts-champ">
            <label class="ts-champ__intitule" for="correspondance-role">{{ t('ecran.groupes-du-fournisseur.role-propose') }}</label>
            <select id="correspondance-role" class="ts-champ__controle" required
                    [attr.aria-describedby]="roles().length === 0 ? 'correspondance-role-aide' : null"
                    (change)="role.set($any($event.target).value)">
              <option value="" [selected]="role() === ''">{{ t('ecran.groupes-du-fournisseur.choisir-un-role') }}</option>
              @for (candidat of roles(); track candidat.id) {
                <option [value]="candidat.id" [selected]="candidat.id === role()">{{ candidat.libelle }}</option>
              }
            </select>
            @if (roles().length === 0) {
              <p id="correspondance-role-aide" class="attenue">{{ t('ecran.groupes-du-fournisseur.aucun-role-personnalise') }}</p>
            }
          </div>
          @if (erreur()) {
            <p class="erreur formulaire__large" role="alert" [tsRefusDuServeur]="erreur()">{{ erreur() }}</p>
          }
          <div class="formulaire__large pied">
            <button type="submit" class="ts-bouton ts-bouton--principal">{{ t('ecran.groupes-du-fournisseur.declarer') }}</button>
          </div>
        </form>
      </div>
    </section>
  `,
  styles: `
    /* Le tableau défile dans son cadre : l'hôte ne doit pas s'élargir à sa largeur minimale. */
    :host {
      display: block;
      min-width: 0;
    }

    /* Le texte réservé aux lecteurs d'écran (position absolue) reste dans le cadre qui défile, au lieu d'élargir la page. */
    .ts-tableau-cadre {
      position: relative;
    }

    .attenue {
      color: var(--ts-texte-attenue);
      font-size: var(--ts-taille-s);
    }

    .sous-titre {
      margin: var(--ts-espace-4) 0 var(--ts-espace-2);
      font-size: var(--ts-taille-m, 1rem);
    }

    .identifiant {
      overflow-wrap: anywhere;
    }

    .actions {
      display: flex;
      flex-wrap: wrap;
      gap: var(--ts-espace-2);
    }

    .formulaire {
      display: grid;
      grid-template-columns: repeat(auto-fit, minmax(min(100%, 18rem), 1fr));
      gap: var(--ts-espace-3);
      align-items: start;
      margin-top: var(--ts-espace-4);
    }

    .formulaire__titre {
      grid-column: 1 / -1;
      margin: 0;
      font-size: var(--ts-taille-m, 1rem);
    }

    .formulaire__large {
      grid-column: 1 / -1;
    }

    .formulaire select,
    .formulaire input {
      width: 100%;
      max-width: 100%;
      min-height: 44px;
    }

    .pied {
      display: flex;
      justify-content: flex-end;
    }

    .erreur {
      margin: 0;
      color: var(--ts-critique);
      font-weight: var(--ts-graisse-moyenne);
      overflow-wrap: anywhere;
    }
  `,
})
export class GroupesDuFournisseur implements OnInit {
  protected readonly t = libellesDeLEcran(LIBELLES_GROUPES_DU_FOURNISSEUR);
  private readonly http = inject(HttpClient);
  private readonly notifications = inject(Notifications);

  /** Les rôles personnalisés actifs : seuls ceux-ci se proposent par groupe. */
  readonly roles = input<readonly RoleProposable[]>([]);

  protected readonly correspondances = signal<readonly VueCorrespondance[]>([]);
  protected readonly propositions = signal<readonly VuePropositionDeRole[]>([]);
  protected readonly pagesDesCorrespondances = new PaginationLocale(() => this.correspondances());
  protected readonly pagesDesPropositions = new PaginationLocale(() => this.propositions());
  protected readonly chargement = signal(true);
  protected readonly groupe = signal('');
  protected readonly libelleDuGroupe = signal('');
  protected readonly role = signal('');
  protected readonly erreur = signal('');

  ngOnInit(): void {
    void this.charger();
  }

  protected nomDuGroupe(correspondance: VueCorrespondance): string {
    return correspondance.libelleDuGroupe || correspondance.groupe;
  }

  protected async declarer(): Promise<void> {
    const groupe = this.groupe().trim();
    const role = this.roles().find((candidat) => candidat.id === this.role());
    if (!groupe || !role) {
      this.erreur.set(this.t('ecran.groupes-du-fournisseur.saisissez-le-groupe-et-choisissez-un-role'));
      return;
    }
    this.erreur.set('');
    const corps = { groupe, libelleDuGroupe: this.libelleDuGroupe().trim() || null, role: role.id };
    if (await this.agir(() => firstValueFrom(this.http.post(urlApi(CORRESPONDANCES), corps)))) {
      this.groupe.set('');
      this.libelleDuGroupe.set('');
      this.role.set('');
      this.notifications.succes(
        this.t('ecran.groupes-du-fournisseur.correspondance-declaree'),
        this.t('ecran.groupes-du-fournisseur.le-groupe-proposera', { groupe: corps.libelleDuGroupe ?? groupe, role: role.libelle }),
      );
    }
  }

  protected async retirer(correspondance: VueCorrespondance): Promise<void> {
    const adresse = urlApi(`${CORRESPONDANCES}/${encodeURIComponent(correspondance.id)}/retrait`);
    if (await this.agir(() => firstValueFrom(this.http.post(adresse, {})))) {
      this.notifications.succes(
        this.t('ecran.groupes-du-fournisseur.correspondance-retiree'),
        this.t('ecran.groupes-du-fournisseur.le-groupe-ne-proposera-plus', { groupe: this.nomDuGroupe(correspondance), role: correspondance.libelleDuRole }),
      );
    }
  }

  protected async confirmer(proposition: VuePropositionDeRole): Promise<void> {
    const adresse = urlApi(`${PROPOSITIONS}/${encodeURIComponent(proposition.id)}/confirmation`);
    if (await this.agir(() => firstValueFrom(this.http.post(adresse, {})))) {
      this.notifications.succes(
        this.t('ecran.groupes-du-fournisseur.role-attribue'),
        this.t('ecran.groupes-du-fournisseur.a-maintenant-le-role', { compte: proposition.compte, role: proposition.libelleDuRole }),
      );
    }
  }

  protected async refuser(proposition: VuePropositionDeRole): Promise<void> {
    const adresse = urlApi(`${PROPOSITIONS}/${encodeURIComponent(proposition.id)}/refus`);
    if (await this.agir(() => firstValueFrom(this.http.post(adresse, {})))) {
      this.notifications.succes(
        this.t('ecran.groupes-du-fournisseur.proposition-refusee'),
        this.t('ecran.groupes-du-fournisseur.n-aura-pas-le-role', { compte: proposition.compte, role: proposition.libelleDuRole }),
      );
    }
  }

  /** Le refus du serveur (soi-même, séparation des tâches, groupe déjà déclaré) est affiché par l'intercepteur. */
  private async agir(action: () => Promise<unknown>): Promise<boolean> {
    try {
      await action();
      await this.charger();
      return true;
    } catch {
      return false;
    }
  }

  private async charger(): Promise<void> {
    const [correspondances, propositions] = await Promise.all([
      this.lire<VueCorrespondance>(CORRESPONDANCES),
      this.lire<VuePropositionDeRole>(PROPOSITIONS),
    ]);
    this.correspondances.set(correspondances);
    this.propositions.set(propositions);
    this.chargement.set(false);
  }

  private async lire<T>(adresse: string): Promise<readonly T[]> {
    try {
      return await firstValueFrom(this.http.get<T[]>(urlApi(adresse)));
    } catch {
      return [];
    }
  }
}
