import { DateRegionale } from '../../noyau/formats-regionaux';
import { HttpClient } from '@angular/common/http';
import { ChangeDetectionStrategy, Component, OnInit, computed, inject, signal } from '@angular/core';
import { firstValueFrom } from 'rxjs';

import { urlApi } from '../../noyau/configuration';
import { Notifications } from '../../noyau/notifications';
import { PhraseAvecRefus } from '../../noyau/annonce-du-refus';
import { libellesDeLEcran, Traduction } from '../../noyau/libelles';
import { LIBELLES_CYCLES_DE_VIE } from './libelles-cycles-de-vie';

export interface EtatDuCycle {
  readonly code: string;
  readonly libelle: string;
  readonly nature: string;
}

export interface TransitionDuCycle {
  readonly code: string;
  readonly libelle: string;
  readonly de: string;
  readonly vers: string;
  readonly permission: string;
  readonly motifExige: boolean;
}

export interface Contenu {
  readonly etatInitial: string;
  readonly etats: readonly EtatDuCycle[];
  readonly transitions: readonly TransitionDuCycle[];
}

export interface VersionDuCycle {
  readonly objet: string;
  readonly version: number;
  readonly contenu: Contenu;
  readonly publiePar: string;
  readonly publieA: string;
}

export interface VueObjet {
  readonly cle: string;
  readonly natures: readonly string[];
  readonly naturesTerminales: readonly string[];
  readonly natureInitiale: string;
  readonly versions: readonly VersionDuCycle[];
}

const ADRESSE = '/api/administration/cycles-de-vie';

/** Libellés des natures que le code lit (ADR-0004) : l'écran n'en invente pas d'autres. */
const LIBELLES_DES_NATURES = (traduire: Traduction<keyof typeof LIBELLES_CYCLES_DE_VIE>): Readonly<Record<string, string>> => ({
  get A_FAIRE() { return traduire('ecran.cycles-de-vie.a-faire'); },
  get EN_COURS() { return traduire('ecran.cycles-de-vie.en-cours'); },
  get FAITE() { return traduire('ecran.cycles-de-vie.faite-clot-la-tache'); },
  get ANNULEE() { return traduire('ecran.cycles-de-vie.annulee-clot-la-tache'); },
  get NOUVELLE() { return traduire('ecran.cycles-de-vie.nouvelle'); },
  get EN_ATTENTE() { return traduire('ecran.cycles-de-vie.en-attente'); },
  get FERMEE() { return traduire('ecran.cycles-de-vie.fermee'); },
  get REFUSEE() { return traduire('ecran.cycles-de-vie.refusee'); },
});

/**
 * Cycles de vie (DYN-08, ADR-0011) — l'administration compose la version suivante à partir de celle
 * en vigueur, et la publie. Le serveur la valide en entier (état initial, état terminal, états
 * atteignables, permissions déclarées) et dit pourquoi il refuse; une tâche déjà ouverte garde la
 * version sous laquelle elle a été créée.
 */
@Component({
  selector: 'ts-cycles-de-vie',
  changeDetection: ChangeDetectionStrategy.OnPush,
  imports: [DateRegionale, PhraseAvecRefus],
  template: `
    <header class="ts-entete-page">
      <div class="ts-entete-page__titre">
        <h1>{{ t('ecran.cycles-de-vie.cycles-de-vie') }}</h1>
        <p class="ts-entete-page__precision">
          {{ t('ecran.cycles-de-vie.les-etats-d-une-tache-et-les-actions') }}
        </p>
      </div>
    </header>

    <p class="ts-lecteur-ecran" role="status">{{ annonce() }}</p>

    @if (objet(); as vue) {
      @if (enVigueur(); as courante) {
        <section class="ts-carte" aria-labelledby="titre-en-vigueur">
          <div class="ts-carte__entete">
            <h2 id="titre-en-vigueur">{{ t('ecran.cycles-de-vie.version-en-vigueur', { version: courante.version }) }}</h2>
            <span class="meta">{{ t('ecran.cycles-de-vie.publiee', { publiePar: courante.publiePar, publieA: (courante.publieA | date: 'd MMM y, HH:mm') }) }}</span>
          </div>
          <div class="ts-carte__corps">
            <ul class="resume">
              @for (transition of courante.contenu.transitions; track $index) {
                <li>
                  <strong>{{ transition.libelle }}</strong> : {{ libelleEtat(courante, transition.de) }} →
                  {{ libelleEtat(courante, transition.vers) }}
                  <span class="meta">({{ transition.permission }}{{ (transition.motifExige ? t('ecran.cycles-de-vie.motif-exige') : '') }})</span>
                </li>
              }
            </ul>
            @if (vue.versions.length > 1) {
              <p class="meta">{{ t('ecran.cycles-de-vie.versions-anterieures', { anterieures: anterieures() }) }}</p>
            }
          </div>
        </section>
      }

      <form class="ts-carte" aria-labelledby="titre-suivante" (submit)="$event.preventDefault(); publier()">
        <div class="ts-carte__entete"><h2 id="titre-suivante">{{ t('ecran.cycles-de-vie.composer-la-version-suivante') }}</h2></div>
        <div class="ts-carte__corps">
          <fieldset>
            <legend>{{ t('ecran.cycles-de-vie.etats') }}</legend>
            <div class="table-defilante">
              <table>
                <caption class="ts-lecteur-ecran">{{ t('ecran.cycles-de-vie.etats-de-la-version-suivante') }}</caption>
                <thead>
                  <tr><th scope="col">{{ t('ecran.cycles-de-vie.code') }}</th><th scope="col">{{ t('ecran.cycles-de-vie.libelle') }}</th><th scope="col">{{ t('ecran.cycles-de-vie.nature') }}</th><th scope="col">{{ t('ecran.cycles-de-vie.initial') }}</th><th scope="col"><span class="ts-lecteur-ecran">{{ t('ecran.cycles-de-vie.retirer') }}</span></th></tr>
                </thead>
                <tbody>
                  @for (etat of etats(); track $index; let rang = $index) {
                    <tr>
                      <td><input class="ts-champ__controle" [attr.aria-label]="t('ecran.cycles-de-vie.code-de-l-etat', { rang: rang + 1 })" [value]="etat.code" (input)="majEtat(rang, 'code', $event)" /></td>
                      <td><input class="ts-champ__controle" [attr.aria-label]="t('ecran.cycles-de-vie.libelle-de-l-etat', { rang: rang + 1 })" [value]="etat.libelle" (input)="majEtat(rang, 'libelle', $event)" /></td>
                      <td>
                        <select class="ts-champ__controle" [attr.aria-label]="t('ecran.cycles-de-vie.nature-de-l-etat', { rang: rang + 1 })" (change)="majEtat(rang, 'nature', $event)">
                          @for (nature of vue.natures; track nature) {
                            <option [value]="nature" [selected]="nature === etat.nature">{{ libelleNature(nature) }}</option>
                          }
                        </select>
                      </td>
                      <td>
                        <input type="radio" name="etat-initial" class="choix" [attr.aria-label]="t('ecran.cycles-de-vie.etat-initial', { etat: (etat.libelle || etat.code || t('ecran.cycles-de-vie.etat', { rang: rang + 1 })) })"
                               [checked]="etatInitial() === etat.code" (change)="etatInitial.set(etat.code)" />
                      </td>
                      <td>
                        <button type="button" class="ts-bouton ts-bouton--compact" (click)="retirerEtat(rang)">
                          {{ t('ecran.cycles-de-vie.retirer') }}<span class="ts-lecteur-ecran"> {{ t('ecran.cycles-de-vie.l-etat', { etat: etat.libelle || rang + 1 }) }}</span>
                        </button>
                      </td>
                    </tr>
                  }
                </tbody>
              </table>
            </div>
            <button type="button" class="ts-bouton ts-bouton--compact" (click)="ajouterEtat(vue)">{{ t('ecran.cycles-de-vie.ajouter-un-etat') }}</button>
          </fieldset>

          <fieldset>
            <legend>{{ t('ecran.cycles-de-vie.transitions') }}</legend>
            <datalist id="permissions-connues">
              @for (permission of permissions(); track permission) {
                <option [value]="permission"></option>
              }
            </datalist>
            <div class="table-defilante">
              <table>
                <caption class="ts-lecteur-ecran">{{ t('ecran.cycles-de-vie.transitions-de-la-version-suivante') }}</caption>
                <thead>
                  <tr><th scope="col">{{ t('ecran.cycles-de-vie.code') }}</th><th scope="col">{{ t('ecran.cycles-de-vie.action') }}</th><th scope="col">{{ t('ecran.cycles-de-vie.de') }}</th><th scope="col">{{ t('ecran.cycles-de-vie.vers') }}</th><th scope="col">{{ t('ecran.cycles-de-vie.permission') }}</th><th scope="col">{{ t('ecran.cycles-de-vie.motif') }}</th><th scope="col"><span class="ts-lecteur-ecran">{{ t('ecran.cycles-de-vie.retirer') }}</span></th></tr>
                </thead>
                <tbody>
                  @for (transition of transitions(); track $index; let rang = $index) {
                    <tr>
                      <td><input class="ts-champ__controle" [attr.aria-label]="t('ecran.cycles-de-vie.code-de-la-transition', { rang: rang + 1 })" [value]="transition.code" (input)="majTransition(rang, 'code', $event)" /></td>
                      <td><input class="ts-champ__controle" [attr.aria-label]="t('ecran.cycles-de-vie.action-de-la-transition', { rang: rang + 1 })" [value]="transition.libelle" (input)="majTransition(rang, 'libelle', $event)" /></td>
                      <td>
                        <select class="ts-champ__controle" [attr.aria-label]="t('ecran.cycles-de-vie.etat-de-depart-de-la-transition', { rang: rang + 1 })" (change)="majTransition(rang, 'de', $event)">
                          @for (etat of etats(); track $index) {
                            <option [value]="etat.code" [selected]="etat.code === transition.de">{{ etat.libelle || etat.code }}</option>
                          }
                        </select>
                      </td>
                      <td>
                        <select class="ts-champ__controle" [attr.aria-label]="t('ecran.cycles-de-vie.etat-d-arrivee-de-la-transition', { rang: rang + 1 })" (change)="majTransition(rang, 'vers', $event)">
                          @for (etat of etats(); track $index) {
                            <option [value]="etat.code" [selected]="etat.code === transition.vers">{{ etat.libelle || etat.code }}</option>
                          }
                        </select>
                      </td>
                      <td><input class="ts-champ__controle" list="permissions-connues" [attr.aria-label]="t('ecran.cycles-de-vie.permission-de-la-transition', { rang: rang + 1 })" [value]="transition.permission" (input)="majTransition(rang, 'permission', $event)" /></td>
                      <td>
                        <input type="checkbox" class="choix" [attr.aria-label]="t('ecran.cycles-de-vie.motif-exige-pour-la-transition', { rang: rang + 1 })"
                               [checked]="transition.motifExige" (change)="majMotif(rang, $event)" />
                      </td>
                      <td>
                        <button type="button" class="ts-bouton ts-bouton--compact" (click)="retirerTransition(rang)">
                          {{ t('ecran.cycles-de-vie.retirer') }}<span class="ts-lecteur-ecran"> {{ t('ecran.cycles-de-vie.la-transition', { transition: transition.libelle || rang + 1 }) }}</span>
                        </button>
                      </td>
                    </tr>
                  }
                </tbody>
              </table>
            </div>
            <button type="button" class="ts-bouton ts-bouton--compact" (click)="ajouterTransition()">{{ t('ecran.cycles-de-vie.ajouter-une-transition') }}</button>
          </fieldset>

          @if (refus(); as raison) {
            <p class="refus" role="alert"><ts-phrase-avec-refus [phrase]="t('ecran.cycles-de-vie.publication-refusee', { raison })" /></p>
          }
          <div class="actions">
            <button type="submit" class="ts-bouton ts-bouton--principal">{{ t('ecran.cycles-de-vie.publier-la-version', { version: (enVigueur()?.version ?? 0) + 1 }) }}</button>
            <button type="button" class="ts-bouton" (click)="repartirDeLaVersionEnVigueur()">{{ t('ecran.cycles-de-vie.repartir-de-la-version-en-vigueur') }}</button>
          </div>
        </div>
      </form>
    }
  `,
  styles: `
    :host { display: flex; flex-direction: column; gap: var(--ts-espace-4); }
    .meta { color: var(--ts-texte-attenue); }
    .resume { margin: 0; padding-left: var(--ts-espace-4); display: grid; gap: var(--ts-espace-1); }
    fieldset { border: 1px solid var(--ts-bordure); border-radius: 0.5rem; padding: var(--ts-espace-3); margin: 0 0 var(--ts-espace-3); display: grid; gap: var(--ts-espace-2); min-width: 0; }
    legend { font-weight: 600; padding: 0 var(--ts-espace-1); }
    /* Positionnée : les textes de lecteur d'écran (absolus) des boutons « Retirer » s'y rattachent et défilent avec la
       table; sans cela ils sortaient du cadre et faisaient défiler la page entière au téléphone. */
    .table-defilante { overflow-x: auto; position: relative; }
    table { border-collapse: collapse; min-width: 100%; }
    th, td { text-align: left; padding: var(--ts-espace-1); vertical-align: middle; }
    td .ts-champ__controle { min-width: 8rem; }
    .choix { inline-size: 1.5rem; block-size: 1.5rem; }
    fieldset > button { justify-self: start; }
    .actions { display: flex; flex-wrap: wrap; gap: var(--ts-espace-2); }
    .refus { border: 2px solid var(--ts-critique); border-radius: 0.5rem; padding: var(--ts-espace-3); margin: 0 0 var(--ts-espace-3); }
  `,
})
export class CyclesDeVie implements OnInit {
  protected readonly t = libellesDeLEcran(LIBELLES_CYCLES_DE_VIE);
  private readonly http = inject(HttpClient);
  private readonly notifications = inject(Notifications);

  protected readonly objet = signal<VueObjet | null>(null);
  protected readonly permissions = signal<readonly string[]>([]);
  protected readonly etats = signal<readonly EtatDuCycle[]>([]);
  protected readonly transitions = signal<readonly TransitionDuCycle[]>([]);
  protected readonly etatInitial = signal('');
  protected readonly refus = signal<string | null>(null);
  protected readonly annonce = signal('');
  protected readonly enVigueur = computed(() => this.objet()?.versions[0] ?? null);
  protected readonly anterieures = computed(() =>
    (this.objet()?.versions.slice(1) ?? []).map((version) => this.t('ecran.cycles-de-vie.version', { version: version.version })).join(', '),
  );

  async ngOnInit(): Promise<void> {
    await Promise.all([this.charger(), this.chargerLesPermissions()]);
  }

  protected libelleNature(nature: string): string {
    return LIBELLES_DES_NATURES(this.t)[nature] ?? nature;
  }

  protected libelleEtat(version: VersionDuCycle, code: string): string {
    return version.contenu.etats.find((etat) => etat.code === code)?.libelle ?? code;
  }

  protected majEtat(rang: number, champ: 'code' | 'libelle' | 'nature', evenement: Event): void {
    const valeur = (evenement.target as HTMLInputElement).value;
    const ancien = this.etats()[rang];
    const nouveau = champ === 'code' ? valeur.toUpperCase() : valeur;
    this.etats.update((etats) => etats.map((etat, i) => (i === rang ? { ...etat, [champ]: nouveau } : etat)));
    if (champ === 'code') {
      // Renommer un état garde les transitions qui le reliaient : sinon elles pointeraient dans le vide.
      this.transitions.update((transitions) =>
        transitions.map((t) => ({
          ...t,
          de: t.de === ancien.code ? nouveau : t.de,
          vers: t.vers === ancien.code ? nouveau : t.vers,
        })),
      );
      if (this.etatInitial() === ancien.code) {
        this.etatInitial.set(nouveau);
      }
    }
  }

  protected majTransition(
    rang: number,
    champ: 'code' | 'libelle' | 'de' | 'vers' | 'permission',
    evenement: Event,
  ): void {
    const valeur = (evenement.target as HTMLInputElement).value;
    this.transitions.update((transitions) =>
      transitions.map((t, i) => (i === rang ? { ...t, [champ]: champ === 'code' ? valeur.toUpperCase() : valeur } : t)),
    );
  }

  protected majMotif(rang: number, evenement: Event): void {
    const motifExige = (evenement.target as HTMLInputElement).checked;
    this.transitions.update((transitions) => transitions.map((t, i) => (i === rang ? { ...t, motifExige } : t)));
  }

  protected ajouterEtat(vue: VueObjet): void {
    this.etats.update((etats) => [...etats, { code: '', libelle: '', nature: vue.natureInitiale }]);
  }

  protected retirerEtat(rang: number): void {
    this.etats.update((etats) => etats.filter((_, i) => i !== rang));
  }

  protected ajouterTransition(): void {
    const premier = this.etats()[0]?.code ?? '';
    this.transitions.update((transitions) => [
      ...transitions,
      { code: '', libelle: '', de: premier, vers: premier, permission: '', motifExige: false },
    ]);
  }

  protected retirerTransition(rang: number): void {
    this.transitions.update((transitions) => transitions.filter((_, i) => i !== rang));
  }

  protected repartirDeLaVersionEnVigueur(): void {
    const courante = this.enVigueur();
    if (courante) {
      this.etats.set(courante.contenu.etats);
      this.transitions.set(courante.contenu.transitions);
      this.etatInitial.set(courante.contenu.etatInitial);
    }
    this.refus.set(null);
  }

  protected async publier(): Promise<void> {
    const objet = this.objet();
    if (!objet) {
      return;
    }
    try {
      const publiee = await firstValueFrom(
        this.http.post<VersionDuCycle>(urlApi(`${ADRESSE}/${encodeURIComponent(objet.cle)}/versions`), {
          etatInitial: this.etatInitial(),
          etats: this.etats(),
          transitions: this.transitions(),
        }),
      );
      this.refus.set(null);
      this.notifications.succes(this.t('ecran.cycles-de-vie.version-publiee', { version: publiee.version }));
      this.annonce.set(this.t('ecran.cycles-de-vie.version-publiee', { version: publiee.version }));
      await this.charger();
    } catch (erreur) {
      // La raison du refus est celle du serveur, qui valide le cycle en entier : on la garde à
      // l'écran, à côté de ce qu'il faut corriger, plutôt que dans un message qui disparaît.
      const detail = (erreur as { error?: { detail?: string } }).error?.detail;
      this.refus.set(detail ?? this.t('ecran.cycles-de-vie.le-serveur-n-a-pas-accepte-cette-version'));
    }
  }

  private async charger(): Promise<void> {
    try {
      const [cle] = await firstValueFrom(this.http.get<string[]>(urlApi(ADRESSE)));
      this.objet.set(await firstValueFrom(this.http.get<VueObjet>(urlApi(`${ADRESSE}/${encodeURIComponent(cle)}`))));
      this.repartirDeLaVersionEnVigueur();
    } catch {
      this.objet.set(null);
    }
  }

  private async chargerLesPermissions(): Promise<void> {
    try {
      this.permissions.set(
        await firstValueFrom(this.http.get<string[]>(urlApi('/api/administration/cycles-de-vie/permissions-exigibles'))),
      );
    } catch {
      // Sans la liste, la permission se saisit librement; le serveur refuse celle qu'aucun module ne déclare.
      this.permissions.set([]);
    }
  }
}
