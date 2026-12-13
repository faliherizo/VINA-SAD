import { DateRegionale } from '../../noyau/formats-regionaux';
import { HttpClient } from '@angular/common/http';
import { ChangeDetectionStrategy, Component, OnInit, computed, inject, signal } from '@angular/core';
import { firstValueFrom } from 'rxjs';

import { urlApi } from '../../noyau/configuration';
import { LibellesDeLInterface, libellesDeLEcran, Traduction } from '../../noyau/libelles';
import { Notifications } from '../../noyau/notifications';
import { Dialogue } from '../../partage/dialogue';
import { LIBELLES_DES_ROLES } from './libelles-des-roles';
import { SeparationDesTaches } from './separation-des-taches';
import { GroupesDuFournisseur, RoleProposable } from './groupes-du-fournisseur';
import { LIBELLES_ROLES } from './libelles-roles';

interface VueRole {
  readonly id: string;
  readonly code: string;
  readonly libelle: string;
  readonly permissions: readonly string[];
  readonly actif: boolean;
  readonly deDepart: boolean;
  readonly comptes: readonly string[];
  /** FONC-T01 : « ETABLISSEMENT » ou « EQUIPE ». */
  readonly portee: Portee;
}

type Portee = 'ETABLISSEMENT' | 'EQUIPE';

/** FONC-T05 : une version publiée d'un rôle, immuable et signée. */
interface VueVersion {
  readonly numero: number;
  readonly libelle: string;
  readonly permissions: readonly string[];
  readonly actif: boolean;
  readonly portee: Portee;
  readonly signePar: string;
  readonly signeLe: string;
}

/** FONC-T05 : une attribution du rôle à un compte, ou son retrait. */
interface VueMouvement {
  readonly compte: string;
  readonly attribution: boolean;
  readonly signePar: string;
  readonly signeLe: string;
}

interface VueHistorique {
  readonly role: string;
  readonly code: string;
  readonly versions: readonly VueVersion[];
  readonly mouvements: readonly VueMouvement[];
}

/** Libellés des portées offertes; l'ordre est celui de la liste déroulante. */
const PORTEES = (traduire: Traduction<keyof typeof LIBELLES_ROLES>): readonly { readonly valeur: Portee; readonly libelle: string }[] => ([
  { valeur: 'ETABLISSEMENT', get libelle() { return traduire('ecran.roles.tout-l-etablissement'); } },
  { valeur: 'EQUIPE', get libelle() { return traduire('ecran.roles.les-usagers-de-ses-equipes-seulement'); } },
]);

/** Permissions regroupées par module : le préfixe d'une permission est la clé de son module. */
interface GroupeDePermissions {
  readonly module: string;
  readonly permissions: readonly string[];
}

/**
 * Rôles de l'établissement (DYN-04, US-204) — l'administration compose des rôles de permissions et
 * les attribue aux comptes.
 *
 * <p>Les rôles de départ sont affichés, non modifiables, et l'écran dit pourquoi : ce sont les
 * équivalents des rôles d'origine. Personne ne peut s'attribuer un rôle à soi-même : le serveur le
 * refuse, et le message le dit.
 *
 * <p>Portée (FONC-T01) : un rôle personnalisé peut se limiter aux usagers des équipes dont la
 * personne est membre. Seule l'équipe est offerte — c'est la seule portée que les données fondent.
 *
 * <p>Historique (FONC-T05) : chaque changement d'un rôle en publie une version signée, et chaque
 * attribution ou retrait est inscrit. L'écran les relit, jamais ne les modifie.
 *
 * <p>Critère 18.8 (ADR-0082) : la matrice des rôles et des permissions s'exporte en CSV, et la séparation
 * des tâches se déclare sous la liste des rôles.
 */
@Component({
  selector: 'ts-roles',
  changeDetection: ChangeDetectionStrategy.OnPush,
  imports: [Dialogue, DateRegionale, SeparationDesTaches, GroupesDuFournisseur],
  template: `
    <header class="ts-entete-page">
      <div class="ts-entete-page__titre">
        <h1>{{ t('ecran.roles.roles') }}</h1>
        <p class="ts-entete-page__precision">
          {{ t('ecran.roles.un-role-est-un-ensemble-de-permissions') }}
        </p>
      </div>
      <div class="ts-entete-page__actions">
        <button type="button" class="ts-bouton" [disabled]="exportEnCours()" (click)="exporterLaMatrice()">
          {{ t('ecran.roles.exporter-la-matrice-des-roles-csv') }}
        </button>
        <button type="button" class="ts-bouton ts-bouton--principal" (click)="ouvrirLaCreation()">
          {{ t('ecran.roles.creer-un-role') }}
        </button>
      </div>
    </header>

    <section class="ts-carte" aria-labelledby="titre-roles">
      <div class="ts-carte__entete"><h2 id="titre-roles">{{ t('ecran.roles.roles-de-l-etablissement') }}</h2></div>
      <div class="ts-carte__corps">
        @if (roles().length === 0) {
          <p class="attenue">{{ t(chargement() ? 'ecran.roles.chargement' : 'ecran.roles.roles-indisponibles') }}</p>
        }
        <ul class="roles">
          @for (role of roles(); track role.id) {
            <li class="role" [class.inactif]="!role.actif">
              <div class="role__entete">
                <h3 class="role__titre">{{ role.libelle }} <span class="code ts-chiffres">{{ role.code }}</span></h3>
                <span class="ts-badge" [class.ts-badge--urgente]="!role.actif">
                  {{ role.deDepart ? t('ecran.roles.role-de-depart') : t(role.actif ? 'ecran.roles.personnalise' : 'ecran.roles.desactive') }}
                </span>
              </div>
              <details>
                <summary>
                  {{ role.permissions.length }} {{ t(role.permissions.length > 1 ? 'ecran.roles.permissions' : 'ecran.roles.permission') }}<span
                    class="ts-lecteur-ecran"
                  >
                    — {{ role.libelle }}</span
                  >
                </summary>
                <ul class="permissions">
                  @for (permission of role.permissions; track permission) {
                    <li class="ts-chiffres">{{ permission }}</li>
                  } @empty {
                    <li class="attenue">{{ t('ecran.roles.aucune-permission') }}</li>
                  }
                </ul>
              </details>
              <button type="button" class="ts-bouton ts-bouton--compact historique-bouton" (click)="ouvrirLHistorique(role)">
                {{ t('ecran.roles.historique') }}<span class="ts-lecteur-ecran"> — {{ role.libelle }}</span>
              </button>
              @if (role.deDepart) {
                <p class="attenue portee">{{ t('ecran.roles.portee-tout-l-etablissement') }}</p>
                <!-- Critère 1.2 (ADR-0108) : un rôle de départ se renomme; ses permissions restent celles du modèle. -->
                <div class="actions">
                  <!-- Un libellé à clé dans un écran encore français : il annonce sa propre langue (WCAG 3.1.2). -->
                  <button type="button" class="ts-bouton ts-bouton--compact" [attr.lang]="langue()"
                          (click)="ouvrirLeRenommage(role)">
                    {{ t('ecran.roles.renommer') }}<span class="ts-lecteur-ecran"> — {{ role.libelle }}</span>
                  </button>
                </div>
              } @else {
                <div class="ts-champ portee">
                  <label class="ts-champ__intitule" [attr.for]="'portee-' + role.id">
                    {{ t('ecran.roles.portee') }}<span class="ts-lecteur-ecran"> — {{ role.libelle }}</span>
                  </label>
                  <select
                    class="ts-champ__controle"
                    [id]="'portee-' + role.id"
                    (change)="porter(role, $any($event.target).value)"
                  >
                    @for (portee of portees; track portee.valeur) {
                      <option [value]="portee.valeur" [selected]="portee.valeur === role.portee">{{ portee.libelle }}</option>
                    }
                  </select>
                </div>
              }
              @if (!role.deDepart) {
                <p class="titulaires">
                  {{ t('ecran.roles.attribue') }}
                  @for (compte of role.comptes; track compte) {
                    <span class="titulaire">
                      {{ compte }}
                      <button type="button" class="ts-bouton ts-bouton--compact" (click)="retirer(role, compte)">
                        {{ t('ecran.roles.retirer') }}<span class="ts-lecteur-ecran"> {{ t('ecran.roles.a', { role: role.libelle, compte }) }}</span>
                      </button>
                    </span>
                  } @empty {
                    <span class="attenue">{{ t('ecran.roles.personne') }}</span>
                  }
                </p>
                <div class="actions">
                  <button type="button" class="ts-bouton ts-bouton--compact" (click)="ouvrirLaModification(role)">
                    {{ t('ecran.roles.modifier') }}<span class="ts-lecteur-ecran"> — {{ role.libelle }}</span>
                  </button>
                  <button type="button" class="ts-bouton ts-bouton--compact" (click)="ouvrirLAttribution(role)">
                    {{ t('ecran.roles.attribuer') }}<span class="ts-lecteur-ecran"> — {{ role.libelle }}</span>
                  </button>
                  <button type="button" class="ts-bouton ts-bouton--compact" (click)="basculer(role)">
                    {{ t(role.actif ? 'ecran.roles.desactiver' : 'ecran.roles.reactiver') }}<span class="ts-lecteur-ecran"> — {{ role.libelle }}</span>
                  </button>
                </div>
              }
            </li>
          }
        </ul>
      </div>
    </section>

    <ts-separation-des-taches [permissions]="composables()" />

    <ts-groupes-du-fournisseur [roles]="rolesProposables()" />

    <ts-dialogue
      [titre]="renommage() ? t('ecran.roles.renommer-un-role-de-depart') : t(enModification() ? 'ecran.roles.modifier-un-role' : 'ecran.roles.creer-un-role')"
      [ouvert]="compositionOuverte()"
      (ferme)="fermer()"
    >
      @if (compositionOuverte()) {
        <form (submit)="$event.preventDefault(); enregistrer()">
          <div class="ts-champ">
            <label class="ts-champ__intitule" for="role-libelle">{{ t('ecran.roles.libelle') }}</label>
            <input
              id="role-libelle"
              class="ts-champ__controle"
              required
              maxlength="120"
              [value]="libelle()"
              (input)="libelle.set($any($event.target).value)"
            />
          </div>
          @if (!enModification()) {
            <div class="ts-champ">
              <label class="ts-champ__intitule" for="role-code">{{ t('ecran.roles.code') }}</label>
              <input
                id="role-code"
                class="ts-champ__controle ts-chiffres"
                required
                pattern="[A-Z][A-Z0-9_]{1,39}"
                aria-describedby="role-code-aide"
                [value]="code()"
                (input)="saisirLeCode($any($event.target))"
              />
              <p id="role-code-aide" class="precision">{{ t('ecran.roles.majuscules-chiffres-ou-soulignement') }}</p>
            </div>
          }
          @if (renommage()) {
            <p class="precision" [attr.lang]="langue()">{{ t('ecran.roles.renommer.precision') }}</p>
          }
          @for (groupe of renommage() ? [] : groupes(); track groupe.module) {
            <fieldset class="groupe">
              <legend>{{ groupe.module }}</legend>
              @for (permission of groupe.permissions; track permission) {
                <label class="case">
                  <input
                    type="checkbox"
                    [checked]="choisies().has(permission)"
                    (change)="cocher(permission, $any($event.target).checked)"
                  />
                  <span class="ts-chiffres">{{ permission }}</span>
                </label>
              }
            </fieldset>
          }
          <div class="pied">
            <button type="button" class="ts-bouton" (click)="fermer()">{{ t('ecran.roles.annuler') }}</button>
            <button type="submit" class="ts-bouton ts-bouton--principal">{{ t('ecran.roles.enregistrer') }}</button>
          </div>
        </form>
      }
    </ts-dialogue>

    <ts-dialogue [titre]="t('ecran.roles.historique-du-role')" [ouvert]="historique() !== null" (ferme)="historique.set(null)">
      @if (historique(); as vue) {
        <p class="attenue">
          {{ t('ecran.roles.versions-publiees') }} <span class="ts-chiffres">{{ vue.code }}</span>{{ t('ecran.roles.de-la-plus-recente-a-la-plus-ancienne') }}
        </p>
        <h3 class="sous-titre">{{ t('ecran.roles.versions') }}</h3>
        <ul class="versions">
          @for (version of vue.versions; track version.numero) {
            <li>
              <strong>{{ t('ecran.roles.version', { numero: version.numero }) }}</strong> — {{ version.libelle }},
              {{ t(version.actif ? 'ecran.roles.actif' : 'ecran.roles.desactive-2') }}, {{ libelleDePortee(version.portee) }};
              {{ version.permissions.length }} {{ t(version.permissions.length > 1 ? 'ecran.roles.permissions' : 'ecran.roles.permission') }}
              <span class="signature">{{ t('ecran.roles.signee', { signePar: version.signePar, signeLe: (version.signeLe | date: 'medium') }) }}</span>
              @if (version.permissions.length > 0) {
                <ul class="permissions">
                  @for (permission of version.permissions; track permission) {
                    <li class="ts-chiffres">{{ permission }}</li>
                  }
                </ul>
              }
            </li>
          } @empty {
            <li class="attenue">{{ t('ecran.roles.aucune-version-publiee') }}</li>
          }
        </ul>
        <h3 class="sous-titre">{{ t('ecran.roles.attributions') }}</h3>
        <ul class="mouvements">
          @for (mouvement of vue.mouvements; track $index) {
            <li>
              {{ t(mouvement.attribution ? 'ecran.roles.attribue-2' : 'ecran.roles.retire') }} {{ mouvement.compte }}
              <span class="signature">{{ t('ecran.roles.par', { signePar: mouvement.signePar, signeLe: (mouvement.signeLe | date: 'medium') }) }}</span>
            </li>
          } @empty {
            <li class="attenue">{{ t('ecran.roles.aucune-attribution-inscrite') }}</li>
          }
        </ul>
      }
    </ts-dialogue>

    <ts-dialogue [titre]="t('ecran.roles.attribuer-un-role')" [ouvert]="aAttribuer() !== null" (ferme)="aAttribuer.set(null)">
      @if (aAttribuer(); as role) {
        <form (submit)="$event.preventDefault(); attribuer(role)">
          <p>{{ t('ecran.roles.sera-ajoute-aux-acces-du-compte', { role: role.libelle }) }}</p>
          <div class="ts-champ">
            <label class="ts-champ__intitule" for="role-compte">{{ t('ecran.roles.identifiant-du-compte') }}</label>
            <input
              id="role-compte"
              class="ts-champ__controle"
              required
              autocomplete="off"
              [value]="compte()"
              (input)="compte.set($any($event.target).value.trim())"
            />
          </div>
          <div class="pied">
            <button type="button" class="ts-bouton" (click)="aAttribuer.set(null)">{{ t('ecran.roles.annuler') }}</button>
            <button type="submit" class="ts-bouton ts-bouton--principal">{{ t('ecran.roles.attribuer') }}</button>
          </div>
        </form>
      }
    </ts-dialogue>
  `,
  styles: `
    .roles {
      list-style: none;
      margin: 0;
      padding: 0;
    }

    .role {
      padding: var(--ts-espace-3) 0;
      border-bottom: 1px solid var(--ts-bordure);
    }

    .role__entete {
      display: flex;
      flex-wrap: wrap;
      align-items: center;
      justify-content: space-between;
      gap: var(--ts-espace-2);
    }

    .role__titre {
      margin: 0;
      font-size: var(--ts-taille-m, 1rem);
    }

    .code,
    .attenue,
    .precision {
      color: var(--ts-texte-attenue);
      font-size: var(--ts-taille-s);
      font-weight: normal;
    }

    details summary {
      cursor: pointer;
      min-height: 24px;
      margin-top: var(--ts-espace-1);
    }

    .permissions {
      margin: var(--ts-espace-1) 0 0;
      padding-left: var(--ts-espace-3);
      font-size: var(--ts-taille-s);
    }

    .titulaires {
      display: flex;
      flex-wrap: wrap;
      align-items: center;
      gap: var(--ts-espace-2);
      margin: var(--ts-espace-2) 0;
    }

    .titulaire {
      display: inline-flex;
      align-items: center;
      gap: var(--ts-espace-1);
    }

    .actions,
    .pied {
      display: flex;
      flex-wrap: wrap;
      gap: var(--ts-espace-2);
    }

    .pied {
      justify-content: flex-end;
      margin-top: var(--ts-espace-3);
    }

    .groupe {
      margin: var(--ts-espace-3) 0 0;
      border: 1px solid var(--ts-bordure);
      border-radius: var(--ts-rayon-m);
      padding: var(--ts-espace-2);
    }

    .case {
      display: flex;
      align-items: center;
      gap: var(--ts-espace-2);
      min-height: 32px;
    }

    .case input {
      width: 24px;
      height: 24px;
    }

    .portee {
      margin-top: var(--ts-espace-2);
      max-width: 28rem;
    }

    .ts-champ + .ts-champ {
      margin-top: var(--ts-espace-3);
    }

    .historique-bouton {
      margin-top: var(--ts-espace-2);
    }

    .sous-titre {
      margin: var(--ts-espace-3) 0 var(--ts-espace-1);
      font-size: var(--ts-taille-m, 1rem);
    }

    .versions,
    .mouvements {
      margin: 0;
      padding-left: var(--ts-espace-3);
    }

    .versions > li + li,
    .mouvements > li + li {
      margin-top: var(--ts-espace-2);
    }

    .signature {
      display: block;
      color: var(--ts-texte-attenue);
      font-size: var(--ts-taille-s);
    }
  `,
})
export class Roles implements OnInit {
  protected readonly t = libellesDeLEcran({ ...LIBELLES_DES_ROLES, ...LIBELLES_ROLES });
  private readonly http = inject(HttpClient);
  private readonly notifications = inject(Notifications);

  protected readonly roles = signal<readonly VueRole[]>([]);
  protected readonly portees = PORTEES(this.t);
  protected readonly chargement = signal(true);
  protected readonly composables = signal<readonly string[]>([]);
  /** US-629 : les rôles qu'un groupe du fournisseur d'identités peut proposer — personnalisés et actifs. */
  protected readonly rolesProposables = computed<readonly RoleProposable[]>(() =>
    this.roles().filter((role) => !role.deDepart && role.actif).map((role) => ({ id: role.id, libelle: role.libelle })),
  );
  protected readonly exportEnCours = signal(false);
  protected readonly groupes = computed<readonly GroupeDePermissions[]>(() => {
    const parModule = new Map<string, string[]>();
    for (const permission of this.composables()) {
      const module = permission.split('.')[0] ?? permission;
      parModule.set(module, [...(parModule.get(module) ?? []), permission]);
    }
    return [...parModule.entries()].map(([module, permissions]) => ({ module, permissions }));
  });

  protected readonly compositionOuverte = signal(false);
  private readonly roleModifie = signal<string | null>(null);
  protected readonly enModification = computed(() => this.roleModifie() !== null);
  /** Renommage d'un rôle de départ (ADR-0108) : le libellé seul, ses permissions renvoyées telles quelles. */
  protected readonly renommage = signal(false);
  protected readonly langue = inject(LibellesDeLInterface).langueServie;
  protected readonly libelle = signal('');
  protected readonly code = signal('');
  protected readonly choisies = signal<ReadonlySet<string>>(new Set());
  protected readonly aAttribuer = signal<VueRole | null>(null);
  protected readonly historique = signal<VueHistorique | null>(null);
  protected readonly compte = signal('');

  ngOnInit(): void {
    void this.charger();
  }

  protected ouvrirLaCreation(): void {
    this.renommage.set(false);
    this.roleModifie.set(null);
    this.libelle.set('');
    this.code.set('');
    this.choisies.set(new Set());
    this.compositionOuverte.set(true);
  }

  protected ouvrirLeRenommage(role: VueRole): void {
    this.ouvrirLaModification(role);
    this.renommage.set(true);
  }

  protected ouvrirLaModification(role: VueRole): void {
    this.renommage.set(false);
    this.roleModifie.set(role.id);
    this.libelle.set(role.libelle);
    this.code.set(role.code);
    this.choisies.set(new Set(role.permissions));
    this.compositionOuverte.set(true);
  }

  protected ouvrirLAttribution(role: VueRole): void {
    this.compte.set('');
    this.aAttribuer.set(role);
  }

  /** FONC-T05 : versions et attributions du rôle; un échec de lecture est affiché par l'intercepteur. */
  protected async ouvrirLHistorique(role: VueRole): Promise<void> {
    try {
      this.historique.set(
        await firstValueFrom(
          this.http.get<VueHistorique>(urlApi(`/api/administration/roles/${encodeURIComponent(role.id)}/historique`)),
        ),
      );
    } catch {
      this.historique.set(null);
    }
  }

  protected libelleDePortee(portee: Portee): string {
    return (PORTEES(this.t).find((offerte) => offerte.valeur === portee)?.libelle ?? portee).toLowerCase();
  }

  protected fermer(): void {
    this.compositionOuverte.set(false);
  }

  /** Le code s'écrit en majuscules : le champ affiche ce qui sera envoyé, non ce qui a été tapé. */
  protected saisirLeCode(champ: HTMLInputElement): void {
    champ.value = champ.value.toUpperCase();
    this.code.set(champ.value);
  }

  protected cocher(permission: string, coche: boolean): void {
    const suivantes = new Set(this.choisies());
    if (coche) {
      suivantes.add(permission);
    } else {
      suivantes.delete(permission);
    }
    this.choisies.set(suivantes);
  }

  protected async enregistrer(): Promise<void> {
    const corps = { code: this.code(), libelle: this.libelle(), permissions: [...this.choisies()] };
    const id = this.roleModifie();
    if (
      await this.agir(() =>
        firstValueFrom(
          id ? this.http.put(urlApi(`/api/administration/roles/${encodeURIComponent(id)}`), corps)
            : this.http.post(urlApi('/api/administration/roles'), corps),
        ),
      )
    ) {
      this.compositionOuverte.set(false);
      this.notifications.succes(this.t('ecran.roles.role-enregistre'), this.t('ecran.roles.compte-permission', { libelle: this.libelle(), permissions: corps.permissions.length }));
    }
  }

  protected async attribuer(role: VueRole): Promise<void> {
    const compte = this.compte();
    if (
      compte &&
      (await this.agir(() =>
        firstValueFrom(this.http.put(this.adresseDuCompte(role, compte), {})),
      ))
    ) {
      this.aAttribuer.set(null);
      this.notifications.succes(this.t('ecran.roles.role-attribue'), this.t('ecran.roles.est-attribue', { role: role.libelle, compte }));
    }
  }

  protected async retirer(role: VueRole, compte: string): Promise<void> {
    if (await this.agir(() => firstValueFrom(this.http.delete(this.adresseDuCompte(role, compte))))) {
      this.notifications.succes(this.t('ecran.roles.role-retire'), this.t('ecran.roles.est-retire', { role: role.libelle, compte }));
    }
  }

  protected async porter(role: VueRole, portee: Portee): Promise<void> {
    const adresse = urlApi(`/api/administration/roles/${encodeURIComponent(role.id)}/portee`);
    if (await this.agir(() => firstValueFrom(this.http.put(adresse, { portee })))) {
      const libelle = PORTEES(this.t).find((offerte) => offerte.valeur === portee)?.libelle ?? portee;
      this.notifications.succes(this.t('ecran.roles.portee-modifiee'), this.t('ecran.roles.s-exerce-desormais', { role: role.libelle, toLowerCase: libelle.toLowerCase() }));
    }
  }

  protected async basculer(role: VueRole): Promise<void> {
    const action = role.actif ? 'desactivation' : 'reactivation';
    await this.agir(() =>
      firstValueFrom(this.http.post(urlApi(`/api/administration/roles/${encodeURIComponent(role.id)}/${action}`), {})),
    );
  }

  /** Critère 18.8 : une ligne par permission, une colonne par rôle; l'export est journalisé. */
  protected async exporterLaMatrice(): Promise<void> {
    this.exportEnCours.set(true);
    try {
      const contenu = await firstValueFrom(
        this.http.get(urlApi('/api/administration/roles/matrice'), { responseType: 'blob' }),
      );
      this.enregistrerLeFichier(contenu, 'matrice-des-roles.csv');
      this.notifications.succes(this.t('ecran.roles.matrice-exportee'), this.t('ecran.roles.matrice-des-roles-csv-une-ligne-par-permission'));
    } catch {
      // L'intercepteur d'erreurs a déjà informé l'utilisateur.
    } finally {
      this.exportEnCours.set(false);
    }
  }

  private enregistrerLeFichier(contenu: Blob, nomDuFichier: string): void {
    const url = URL.createObjectURL(contenu);
    try {
      const lien = document.createElement('a');
      lien.href = url;
      lien.download = nomDuFichier;
      lien.click();
    } finally {
      URL.revokeObjectURL(url);
    }
  }

  private adresseDuCompte(role: VueRole, compte: string): string {
    return urlApi(`/api/administration/roles/${encodeURIComponent(role.id)}/comptes/${encodeURIComponent(compte)}`);
  }

  /** Le refus du serveur (auto-attribution, rôle de départ, code pris) est affiché par l'intercepteur. */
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
    try {
      const [roles, composables] = await Promise.all([
        firstValueFrom(this.http.get<VueRole[]>(urlApi('/api/administration/roles'))),
        firstValueFrom(this.http.get<string[]>(urlApi('/api/administration/roles/permissions'))),
      ]);
      this.roles.set(roles);
      this.composables.set(composables);
    } catch {
      this.roles.set([]);
    } finally {
      this.chargement.set(false);
    }
  }
}
