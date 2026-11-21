import { HttpClient } from '@angular/common/http';
import { ChangeDetectionStrategy, Component, OnInit, computed, inject, signal } from '@angular/core';
import { firstValueFrom } from 'rxjs';

import { urlApi } from '../../noyau/configuration';
import { Notifications } from '../../noyau/notifications';
import { Dialogue } from '../../partage/dialogue';
import { SelectionReferentiel } from '../../partage/selection-referentiel';
import { VueChamp } from '../exploitation/reglages-module';

interface VueType {
  readonly cle: string;
  readonly libelle: string;
  readonly module: string;
  readonly parent: string | null;
  readonly attributs: readonly VueChamp[];
  readonly valeurs: number;
  readonly actives: number;
}

interface VueValeur {
  readonly id: string;
  readonly code: string;
  readonly libelleFrancais: string;
  readonly libelleAnglais: string | null;
  readonly ordre: number;
  readonly active: boolean;
  readonly parent: string | null;
  readonly attributs: Readonly<Record<string, string>>;
  readonly codeExterne: string | null;
}

interface Saisie {
  code: string;
  libelleFrancais: string;
  libelleAnglais: string;
  codeExterne: string;
  parent: string | null;
  attributs: Partial<Record<string, string>>;
}

const SAISIE_VIDE: Saisie = {
  code: '',
  libelleFrancais: '',
  libelleAnglais: '',
  codeExterne: '',
  parent: null,
  attributs: {},
};

type Issue = 'CREEE' | 'MODIFIEE' | 'INCHANGEE' | 'REFUSEE';

/** Rapport d'un import CSV (DYN-03) : tout ou rien, ligne par ligne. */
export interface RapportDImport {
  readonly applique: boolean;
  readonly lignes: readonly { numero: number; code: string | null; issue: Issue; raison: string | null }[];
}

/**
 * Référentiels de l'établissement (DYN-03, US-202) — l'administration y gère les listes de valeurs
 * des modules qui lui sont offerts.
 *
 * <p>Il n'y a pas de bouton « Supprimer », et l'écran dit pourquoi : une valeur peut être portée par
 * des données anciennes, qui doivent se relire telles qu'elles ont été écrites (FONC-T04). On la
 * désactive : elle quitte les listes de saisie, elle reste lisible partout ailleurs.
 */
@Component({
  selector: 'ts-referentiels',
  changeDetection: ChangeDetectionStrategy.OnPush,
  imports: [Dialogue, SelectionReferentiel],
  template: `
    <header class="ts-entete-page">
      <div class="ts-entete-page__titre">
        <h1>Référentiels</h1>
        <p class="ts-entete-page__precision">
          Les listes de valeurs proposées dans les écrans de votre établissement. Une valeur ne se
          supprime pas : désactivée, elle n'est plus proposée, et les données qui la portent restent
          lisibles.
        </p>
      </div>
    </header>

    <div class="disposition">
      <nav class="ts-carte types" aria-label="Types de référentiels">
        <ul>
          @for (type of types(); track type.cle) {
            <li>
              <button
                type="button"
                class="type"
                [attr.aria-current]="type.cle === typeCourant()?.cle ? 'true' : null"
                (click)="choisir(type)"
              >
                <span class="type__libelle">{{ type.libelle }}</span>
                <span class="type__compte">{{ type.actives }} actives sur {{ type.valeurs }}</span>
              </button>
            </li>
          } @empty {
            <li class="attenue">{{ chargement() ? 'Chargement…' : 'Aucun référentiel pour vos modules.' }}</li>
          }
        </ul>
      </nav>

      @if (typeCourant(); as type) {
        <section class="ts-carte valeurs" aria-labelledby="titre-valeurs">
          <div class="ts-carte__entete">
            <h2 id="titre-valeurs">{{ type.libelle }}</h2>
            <div class="echange">
              <button type="button" class="ts-bouton" (click)="exporter()">
                Exporter (CSV)
              </button>
              <label class="ts-bouton fichier">
                Importer un fichier CSV…
                <input type="file" accept=".csv,text/csv" (change)="choisirLeFichier($event)" />
              </label>
              <button type="button" class="ts-bouton ts-bouton--principal" (click)="ouvrirLAjout()">
                Ajouter une valeur
              </button>
            </div>
          </div>
          <p class="ts-lecteur-ecran" role="status">{{ annonceImport() }}</p>
          @if (rapport(); as r) {
            <div class="ts-carte__corps rapport" aria-labelledby="titre-rapport">
              <h3 id="titre-rapport">Import de « {{ nomDuFichier() }} »{{ r.applique ? ' — appliqué' : ' — aperçu' }}</h3>
              <p>
                {{ compte(r, 'CREEE') }} créée(s), {{ compte(r, 'MODIFIEE') }} modifiée(s),
                {{ compte(r, 'INCHANGEE') }} inchangée(s), {{ compte(r, 'REFUSEE') }} refusée(s).
              </p>
              @if (compte(r, 'REFUSEE') > 0) {
                <p class="refus" role="alert">
                  Rien n'a été enregistré : corrigez les lignes refusées dans le fichier, puis importez-le de nouveau.
                </p>
              }
              <div class="tableau-defilant">
                <table>
                  <caption class="ts-lecteur-ecran">Rapport d'import, ligne par ligne</caption>
                  <thead>
                    <tr><th scope="col">Ligne</th><th scope="col">Code</th><th scope="col">Résultat</th><th scope="col">Raison</th></tr>
                  </thead>
                  <tbody>
                    @for (ligne of r.lignes; track ligne.numero) {
                      <tr>
                        <td>{{ ligne.numero }}</td>
                        <td>{{ ligne.code ?? '—' }}</td>
                        <td>{{ LIBELLES_ISSUE[ligne.issue] }}</td>
                        <td>{{ ligne.raison ?? '' }}</td>
                      </tr>
                    }
                  </tbody>
                </table>
              </div>
              <div class="pied">
                <button type="button" class="ts-bouton" (click)="abandonnerLImport()">Fermer le rapport</button>
                @if (!r.applique && compte(r, 'REFUSEE') === 0) {
                  <button type="button" class="ts-bouton ts-bouton--principal" (click)="appliquerLImport()">Appliquer l'import</button>
                }
              </div>
            </div>
          }
          <div class="ts-carte__corps tableau-defilant">
            <table>
              <caption class="ts-lecteur-ecran">Valeurs de {{ type.libelle }}, dans l'ordre proposé</caption>
              <thead>
                <tr>
                  <th scope="col">Libellé</th>
                  <th scope="col">Code</th>
                  <th scope="col">État</th>
                  <th scope="col"><span class="ts-lecteur-ecran">Actions</span></th>
                </tr>
              </thead>
              <tbody>
                @for (valeur of valeurs(); track valeur.id; let premiere = $first; let derniere = $last) {
                  <tr [class.inactive]="!valeur.active">
                    <th scope="row">
                      {{ valeur.libelleFrancais }}
                      @if (valeur.libelleAnglais) {
                        <span class="secondaire" lang="en">{{ valeur.libelleAnglais }}</span>
                      }
                    </th>
                    <td class="ts-chiffres">{{ valeur.code }}</td>
                    <td>
                      <span class="ts-badge" [class.ts-badge--urgente]="!valeur.active">
                        {{ valeur.active ? 'Active' : 'Désactivée' }}
                      </span>
                    </td>
                    <td class="actions">
                      <button
                        type="button"
                        class="ts-bouton ts-bouton--compact"
                        [disabled]="premiere"
                        (click)="deplacer(valeur, valeur.ordre - 1)"
                      >
                        Monter<span class="ts-lecteur-ecran"> — {{ valeur.libelleFrancais }}</span>
                      </button>
                      <button
                        type="button"
                        class="ts-bouton ts-bouton--compact"
                        [disabled]="derniere"
                        (click)="deplacer(valeur, valeur.ordre + 1)"
                      >
                        Descendre<span class="ts-lecteur-ecran"> — {{ valeur.libelleFrancais }}</span>
                      </button>
                      <button type="button" class="ts-bouton ts-bouton--compact" (click)="ouvrirLaModification(valeur)">
                        Modifier<span class="ts-lecteur-ecran"> — {{ valeur.libelleFrancais }}</span>
                      </button>
                      <button type="button" class="ts-bouton ts-bouton--compact" (click)="basculer(valeur)">
                        {{ valeur.active ? 'Désactiver' : 'Réactiver'
                        }}<span class="ts-lecteur-ecran"> — {{ valeur.libelleFrancais }}</span>
                      </button>
                    </td>
                  </tr>
                }
              </tbody>
            </table>
          </div>
        </section>
      }
    </div>

    <ts-dialogue [titre]="enModification() ? 'Modifier une valeur' : 'Ajouter une valeur'" [ouvert]="dialogueOuvert()" (ferme)="fermer()">
      @if (dialogueOuvert() && typeCourant(); as type) {
        <form (submit)="$event.preventDefault(); enregistrer()">
          <div class="ts-champ">
            <label class="ts-champ__intitule" for="valeur-francais">Libellé français (obligatoire)</label>
            <input
              id="valeur-francais"
              class="ts-champ__controle"
              required
              maxlength="120"
              [value]="saisie().libelleFrancais"
              (input)="modifier('libelleFrancais', $any($event.target).value)"
            />
          </div>
          <div class="ts-champ">
            <label class="ts-champ__intitule" for="valeur-anglais">Libellé anglais (facultatif)</label>
            <input
              id="valeur-anglais"
              class="ts-champ__controle"
              lang="en"
              maxlength="120"
              [value]="saisie().libelleAnglais"
              (input)="modifier('libelleAnglais', $any($event.target).value)"
            />
          </div>
          @if (!enModification()) {
            <div class="ts-champ">
              <label class="ts-champ__intitule" for="valeur-code">Code</label>
              <input
                id="valeur-code"
                class="ts-champ__controle ts-chiffres"
                required
                pattern="[A-Z0-9][A-Z0-9_\\-]{0,39}"
                aria-describedby="valeur-code-aide"
                [value]="saisie().code"
                (input)="modifier('code', $any($event.target).value.toUpperCase())"
              />
              <p id="valeur-code-aide" class="precision">
                Majuscules, chiffres, tiret ou soulignement. Il ne changera plus : il sert aux
                imports, exports et correspondances.
              </p>
            </div>
          }
          @if (type.parent) {
            <ts-selection-referentiel
              class="ts-champ"
              [type]="type.parent"
              libelle="Relève de"
              [valeur]="saisie().parent"
              (valeurChange)="modifierParent($event)"
            />
          }
          @for (champ of type.attributs; track champ.cle) {
            <div class="ts-champ">
              @if (champ.type === 'boolean') {
                <label class="case">
                  <input
                    type="checkbox"
                    [checked]="saisie().attributs[champ.cle] === 'true'"
                    (change)="modifierAttribut(champ.cle, $any($event.target).checked ? 'true' : 'false')"
                  />
                  {{ champ.libelle ?? champ.cle }}
                </label>
              } @else {
                <label class="ts-champ__intitule" [for]="'attribut-' + champ.cle">{{ champ.libelle ?? champ.cle }}</label>
                <input
                  class="ts-champ__controle"
                  [id]="'attribut-' + champ.cle"
                  [type]="champ.type === 'integer' ? 'number' : 'text'"
                  [value]="saisie().attributs[champ.cle] ?? ''"
                  (input)="modifierAttribut(champ.cle, $any($event.target).value)"
                />
              }
            </div>
          }
          <div class="ts-champ">
            <label class="ts-champ__intitule" for="valeur-externe">Code externe (I-CLSC, SNOMED…)</label>
            <input
              id="valeur-externe"
              class="ts-champ__controle ts-chiffres"
              maxlength="60"
              [value]="saisie().codeExterne"
              (input)="modifier('codeExterne', $any($event.target).value)"
            />
          </div>
          <div class="pied">
            <button type="button" class="ts-bouton" (click)="fermer()">Annuler</button>
            <button type="submit" class="ts-bouton ts-bouton--principal">Enregistrer</button>
          </div>
        </form>
      }
    </ts-dialogue>
  `,
  styles: `
    .disposition {
      display: grid;
      grid-template-columns: minmax(0, 16rem) minmax(0, 1fr);
      gap: var(--ts-espace-3);
      align-items: start;
    }

    @media (max-width: 48rem) {
      .disposition {
        grid-template-columns: minmax(0, 1fr);
      }
    }

    .types ul {
      list-style: none;
      margin: 0;
      padding: var(--ts-espace-2);
    }

    .type {
      display: flex;
      flex-direction: column;
      align-items: flex-start;
      width: 100%;
      min-height: 44px;
      padding: var(--ts-espace-2);
      border: 1px solid transparent;
      border-radius: var(--ts-rayon, 6px);
      background: none;
      color: inherit;
      font: inherit;
      text-align: left;
      cursor: pointer;
    }

    .type[aria-current='true'] {
      border-color: var(--ts-accent);
      font-weight: 600;
    }

    .type__compte,
    .secondaire,
    .precision,
    .attenue {
      color: var(--ts-texte-attenue);
      font-size: var(--ts-taille-s);
      font-weight: normal;
    }

    .secondaire {
      display: block;
    }

    .precision {
      margin: var(--ts-espace-1) 0 0;
    }

    .tableau-defilant {
      overflow-x: auto;
      contain: paint;
      min-width: 0;
      max-width: 100%;
    }

    th[scope='row'] {
      text-align: left;
    }

    .actions {
      display: flex;
      flex-wrap: wrap;
      gap: var(--ts-espace-1);
    }

    .ts-champ + .ts-champ,
    .ts-champ + ts-selection-referentiel,
    ts-selection-referentiel + .ts-champ {
      margin-top: var(--ts-espace-3);
    }

    .case {
      display: flex;
      align-items: center;
      gap: var(--ts-espace-2);
      min-height: 44px;
    }

    /* La case occupe 44 px de haut, comme toute cible de l'écran; elle se dessine centrée. */
    .case input {
      width: 24px;
      height: 44px;
      margin: 0;
      flex: none;
    }

    /* Écran d'administration au tableau dense : ses boutons compacts gardent tout de même 44 px. */
    .ts-bouton--compact {
      min-height: 44px;
    }

    /* Le champ de fichier, invisible, couvre son bouton : la cible est le bouton entier, au clavier comme
       au pointeur, et non un point d'un pixel. */
    .fichier {
      position: relative;
      min-height: 44px;
    }

    .fichier input[type='file'] {
      position: absolute;
      /* -1px : le bloc de référence s'arrête à la bordure; le champ couvre le bouton bordure comprise. */
      inset: -1px;
      opacity: 0;
      cursor: pointer;
    }

    /* Le champ est transparent : c'est son bouton qui montre le focus, comme partout ailleurs. */
    .fichier:has(input:focus-visible) {
      outline: 2px solid var(--ts-accent);
      outline-offset: 2px;
    }


    .echange {
      display: flex;
      flex-wrap: wrap;
      gap: var(--ts-espace-2);
    }

    .fichier {
      cursor: pointer;
    }

    /* Le champ est transparent : c'est son bouton qui montre le focus, comme partout ailleurs. */
    .fichier:has(input:focus-visible) {
      outline: 2px solid var(--ts-accent);
      outline-offset: 2px;
    }

    .rapport h3 {
      margin: 0 0 var(--ts-espace-2);
    }

    .refus {
      border: 2px solid var(--ts-danger, #b3261e);
      border-radius: 0.5rem;
      padding: var(--ts-espace-3);
    }

    .pied {
      display: flex;
      flex-wrap: wrap;
      justify-content: flex-end;
      gap: var(--ts-espace-2);
      margin-top: var(--ts-espace-3);
    }
  `,
})
export class Referentiels implements OnInit {
  protected readonly LIBELLES_ISSUE: Readonly<Record<Issue, string>> = {
    CREEE: 'Créée',
    MODIFIEE: 'Modifiée',
    INCHANGEE: 'Inchangée',
    REFUSEE: 'Refusée',
  };
  protected readonly rapport = signal<RapportDImport | null>(null);
  protected readonly nomDuFichier = signal('');
  protected readonly annonceImport = signal('');
  private contenuDuFichier = '';

  private readonly http = inject(HttpClient);
  private readonly notifications = inject(Notifications);

  protected readonly types = signal<readonly VueType[]>([]);
  protected readonly chargement = signal(true);
  protected readonly typeCourant = signal<VueType | null>(null);
  protected readonly valeurs = signal<readonly VueValeur[]>([]);
  protected readonly saisie = signal<Saisie>(SAISIE_VIDE);
  protected readonly dialogueOuvert = signal(false);
  private readonly valeurModifiee = signal<string | null>(null);
  protected readonly enModification = computed(() => this.valeurModifiee() !== null);

  ngOnInit(): void {
    void this.chargerLesTypes();
  }

  protected async choisir(type: VueType): Promise<void> {
    this.typeCourant.set(type);
    await this.chargerLesValeurs();
  }

  protected ouvrirLAjout(): void {
    this.valeurModifiee.set(null);
    this.saisie.set({ ...SAISIE_VIDE, attributs: {} });
    this.dialogueOuvert.set(true);
  }

  protected ouvrirLaModification(valeur: VueValeur): void {
    this.valeurModifiee.set(valeur.id);
    this.saisie.set({
      code: valeur.code,
      libelleFrancais: valeur.libelleFrancais,
      libelleAnglais: valeur.libelleAnglais ?? '',
      codeExterne: valeur.codeExterne ?? '',
      parent: valeur.parent,
      attributs: { ...valeur.attributs },
    });
    this.dialogueOuvert.set(true);
  }

  protected fermer(): void {
    this.dialogueOuvert.set(false);
  }

  protected modifier(champ: 'code' | 'libelleFrancais' | 'libelleAnglais' | 'codeExterne', valeur: string): void {
    this.saisie.update((courante) => ({ ...courante, [champ]: valeur }));
  }

  protected modifierParent(parent: string | null): void {
    this.saisie.update((courante) => ({ ...courante, parent }));
  }

  protected modifierAttribut(cle: string, valeur: string): void {
    this.saisie.update((courante) => ({ ...courante, attributs: { ...courante.attributs, [cle]: valeur } }));
  }

  protected async enregistrer(): Promise<void> {
    const saisie = this.saisie();
    const corps = {
      code: saisie.code || null,
      libelleFrancais: saisie.libelleFrancais,
      libelleAnglais: saisie.libelleAnglais || null,
      codeExterne: saisie.codeExterne || null,
      parent: saisie.parent,
      attributs: saisie.attributs,
    };
    const id = this.valeurModifiee();
    try {
      await firstValueFrom(
        id
          ? this.http.put(this.adresse(`/${encodeURIComponent(id)}`), corps)
          : this.http.post(this.adresse(''), corps),
      );
      this.notifications.succes('Référentiel mis à jour', `« ${saisie.libelleFrancais} » enregistrée.`);
      this.dialogueOuvert.set(false);
      await this.rafraichir();
    } catch {
      // Le refus du serveur (code déjà pris, libellé manquant) est affiché par l'intercepteur.
    }
  }

  protected async deplacer(valeur: VueValeur, rang: number): Promise<void> {
    await this.agir(() =>
      firstValueFrom(this.http.post(this.adresse(`/${encodeURIComponent(valeur.id)}/rang`), { rang })),
    );
  }

  protected async basculer(valeur: VueValeur): Promise<void> {
    const action = valeur.active ? 'desactivation' : 'reactivation';
    if (
      await this.agir(() =>
        firstValueFrom(this.http.post(this.adresse(`/${encodeURIComponent(valeur.id)}/${action}`), {})),
      )
    ) {
      this.notifications.succes(
        valeur.active ? 'Valeur désactivée' : 'Valeur réactivée',
        valeur.active
          ? `« ${valeur.libelleFrancais} » n'est plus proposée. Les données qui la portent restent lisibles.`
          : `« ${valeur.libelleFrancais} » est de nouveau proposée.`,
      );
    }
  }

  protected compte(rapport: RapportDImport, issue: Issue): number {
    return rapport.lignes.filter((ligne) => ligne.issue === issue).length;
  }

  /** Le fichier est d'abord simulé : rien ne s'écrit avant que l'administration ait lu le rapport. */
  protected async choisirLeFichier(evenement: Event): Promise<void> {
    const champ = evenement.target as HTMLInputElement;
    const fichier = champ.files?.[0];
    champ.value = '';
    if (!fichier) {
      return;
    }
    this.nomDuFichier.set(fichier.name);
    this.contenuDuFichier = await fichier.text();
    await this.importer(true);
  }

  protected async appliquerLImport(): Promise<void> {
    await this.importer(false);
  }

  protected abandonnerLImport(): void {
    this.rapport.set(null);
    this.contenuDuFichier = '';
    this.annonceImport.set('');
  }

  protected async exporter(): Promise<void> {
    const type = this.typeCourant();
    if (!type) {
      return;
    }
    try {
      const reponse = await firstValueFrom(
        this.http.get(this.adresseEchange('/export'), { responseType: 'blob', observe: 'response' }),
      );
      const nom = /filename="([^"]+)"/.exec(reponse.headers.get('Content-Disposition') ?? '')?.[1] ?? `${type.cle}.csv`;
      const url = URL.createObjectURL(reponse.body!);
      try {
        const lien = document.createElement('a');
        lien.href = url;
        lien.download = nom;
        lien.click();
      } finally {
        URL.revokeObjectURL(url);
      }
      this.annonceImport.set(`Export téléchargé : ${nom}.`);
    } catch {
      // Le refus est expliqué par l'intercepteur.
    }
  }

  private async importer(simulation: boolean): Promise<void> {
    try {
      const rapport = await firstValueFrom(
        this.http.post<RapportDImport>(this.adresseEchange('/import'), this.contenuDuFichier, {
          params: { simulation },
          headers: { 'Content-Type': 'text/csv' },
        }),
      );
      this.rapport.set(rapport);
      if (rapport.applique) {
        this.notifications.succes('Import appliqué.');
        this.annonceImport.set('Import appliqué.');
        await this.rafraichir();
      } else {
        this.annonceImport.set(`Aperçu de l'import : ${this.compte(rapport, 'REFUSEE')} ligne(s) refusée(s).`);
      }
    } catch {
      // Fichier illisible ou colonne obligatoire absente : l'intercepteur en donne la raison.
      this.rapport.set(null);
    }
  }

  private adresseEchange(suite: string): string {
    const type = this.typeCourant()?.cle ?? '';
    return urlApi(`/api/administration/referentiels/${encodeURIComponent(type)}${suite}`);
  }

  private async agir(action: () => Promise<unknown>): Promise<boolean> {
    try {
      await action();
      await this.rafraichir();
      return true;
    } catch {
      return false;
    }
  }

  private async rafraichir(): Promise<void> {
    await Promise.all([this.chargerLesValeurs(), this.chargerLesTypes()]);
  }

  private adresse(suite: string): string {
    const type = this.typeCourant()?.cle ?? '';
    return urlApi(`/api/administration/referentiels/${encodeURIComponent(type)}/valeurs${suite}`);
  }

  private async chargerLesTypes(): Promise<void> {
    try {
      const types = await firstValueFrom(this.http.get<VueType[]>(urlApi('/api/administration/referentiels')));
      this.types.set(types);
      const courant = this.typeCourant();
      this.typeCourant.set(types.find((type) => type.cle === courant?.cle) ?? null);
      if (!courant && types.length > 0) {
        await this.choisir(types[0]!);
      }
    } catch {
      this.types.set([]);
    } finally {
      this.chargement.set(false);
    }
  }

  private async chargerLesValeurs(): Promise<void> {
    if (!this.typeCourant()) {
      return;
    }
    this.valeurs.set(await firstValueFrom(this.http.get<VueValeur[]>(this.adresse(''))).catch(() => []));
  }
}
