import { ChangeDetectionStrategy, Component, ElementRef, HostListener, computed, inject, signal, viewChild } from '@angular/core';
import { Router } from '@angular/router';

import { libellesDeLEcran } from '../noyau/libelles';
import { ServiceFicheUsager, UsagerTrouve } from '../fonctionnalites/fiche-usager/service-fiche-usager';
import { EtatDeLaCoquille } from './etat-de-la-coquille';
import { LIBELLES_RECHERCHE_D_USAGER } from './libelles-recherche-d-usager';
import { NatureDuTerme, interpreterLeTerme } from './terme-de-recherche';

/** Au-delà, la liste se lit mal au clavier : on précise plutôt la recherche. */
const RESULTATS_MONTRES = 8;
/** Le temps d'une frappe : chercher à chaque lettre enverrait une requête par caractère. */
const DELAI_DE_FRAPPE_MS = 250;
const IDENTIFIANT_OPTION = 'recherche-usager-option-';

type Etat = 'repos' | 'trop-court' | 'en-cours' | 'trouve' | 'echec';

/**
 * Recherche d'usager globale de la barre supérieure (US-568, critère 3.3, maquette § 3).
 *
 * <p>Une boîte combinée au sens de l'ARIA (`combobox` et `listbox`, option active désignée par
 * `aria-activedescendant`) : le focus reste dans le champ pendant qu'on parcourt les résultats aux flèches,
 * Entrée ouvre l'usager choisi, Échap referme. `Ctrl+K` (`⌘K` sur Mac) y mène de n'importe quel écran.
 *
 * <p>La liste s'insère dans le flux de l'en-tête, sous le champ : elle repousse le contenu au lieu de le
 * recouvrir. Sur téléphone, le champ n'est d'abord qu'un bouton « Rechercher »; déplié, il remplace le contenu
 * le temps de la recherche.
 */
@Component({
  selector: 'ts-recherche-d-usager',
  changeDetection: ChangeDetectionStrategy.OnPush,
  host: { class: 'recherche', '[class.recherche--depliee]': 'etat.recherche()' },
  template: `
    <button
      #ouvrirLaRecherche
      type="button"
      class="ts-bouton ts-bouton--discret recherche__ouvrir"
      aria-controls="recherche-usager-zone"
      [attr.aria-expanded]="etat.recherche()"
      (click)="deplier()"
    >
      <svg class="ts-icone-compacte" viewBox="0 0 24 24" aria-hidden="true" focusable="false"><circle cx="11" cy="11" r="6.5" stroke="currentColor" stroke-width="2" fill="none"/><path d="M16 16l4.5 4.5" stroke="currentColor" stroke-width="2" stroke-linecap="round"/></svg>
      <span class="ts-libelle-large">{{ t('coquille.recherche.ouvrir') }}</span>
    </button>

    <div id="recherche-usager-zone" class="recherche__zone">
      <label class="ts-lecteur-ecran" for="recherche-usager">{{ t('coquille.recherche.libelle') }}</label>
      <div class="recherche__ligne">
        <input
          #champ
          id="recherche-usager"
          class="ts-champ__controle recherche__champ"
          type="search"
          role="combobox"
          autocomplete="off"
          aria-autocomplete="list"
          aria-controls="recherche-usager-resultats"
          aria-describedby="recherche-usager-indication"
          aria-keyshortcuts="Control+K Meta+K"
          [attr.aria-expanded]="listeVisible()"
          [attr.aria-activedescendant]="actif() === null ? null : identifiantOption(actif()!)"
          [attr.placeholder]="t('coquille.recherche.exemple')"
          [value]="terme()"
          (input)="saisir($event)"
          (keydown)="auClavier($event)"
          (blur)="ouverte.set(false)"
        />
        <button type="button" class="ts-bouton ts-bouton--discret recherche__fermer" (click)="replier()">
          {{ t('coquille.recherche.fermer') }}
        </button>
      </div>
      <p id="recherche-usager-indication" class="ts-lecteur-ecran">{{ t('coquille.recherche.indication') }}</p>
      <p class="recherche__etat" [class.ts-lecteur-ecran]="!ouverte()" role="status">{{ annonce() }}</p>
      <ul
        id="recherche-usager-resultats"
        class="recherche__resultats"
        role="listbox"
        [attr.aria-label]="t('coquille.recherche.resultats')"
        [hidden]="!listeVisible()"
      >
        @for (usager of montres(); track usager.identifiant; let rang = $index) {
          <li
            role="option"
            class="recherche__option"
            [id]="identifiantOption(rang)"
            [class.recherche__option--active]="actif() === rang"
            [attr.aria-selected]="actif() === rang"
            (mousedown)="$event.preventDefault()"
            (click)="ouvrir(usager)"
          >
            <strong>{{ usager.nomAffichage }}</strong>
            <span class="recherche__precision">{{ precision(usager) }}</span>
          </li>
        }
      </ul>
      @if (listeVisible() && autres() > 0) {
        <p class="recherche__autres">{{ t('coquille.recherche.autres', { nombre: autres() }) }}</p>
      }
    </div>
  `,
  styles: `
    :host {
      display: flex;
      flex-direction: column;
      min-width: 0;
    }

    .recherche__ouvrir {
      display: none;
    }

    .recherche__zone {
      display: flex;
      flex-direction: column;
      gap: var(--ts-espace-1);
    }

    .recherche__ligne {
      display: flex;
      gap: var(--ts-espace-2);
    }

    .recherche__champ {
      flex: 1;
      min-width: 0;
      width: 100%;
      font: inherit;
    }

    .recherche__fermer {
      display: none;
    }

    .recherche__etat,
    .recherche__autres {
      margin: 0;
      font-size: var(--ts-taille-s);
      color: var(--ts-texte-attenue);
    }

    /* Dans le flux, sous le champ : la liste repousse le contenu, elle ne le recouvre pas. Bornée en hauteur
       pour que l'en-tête collé ne dépasse jamais la fenêtre. */
    .recherche__resultats {
      display: flex;
      flex-direction: column;
      gap: var(--ts-espace-1);
      max-height: 50dvh;
      overflow-y: auto;
      margin: 0;
      padding: var(--ts-espace-1);
      list-style: none;
      background: var(--ts-surface);
      border: 1px solid var(--ts-bordure-forte);
      border-radius: var(--ts-rayon-m);
    }

    .recherche__resultats[hidden] {
      display: none;
    }

    .recherche__option {
      display: flex;
      flex-direction: column;
      justify-content: center;
      min-height: var(--ts-cible-min);
      padding: var(--ts-espace-1) var(--ts-espace-3);
      border: 2px solid transparent;
      border-radius: var(--ts-rayon-s);
      cursor: pointer;
    }

    .recherche__option:hover {
      background: var(--ts-surface-survol);
    }

    /* L'option active porte un contour, non une seule teinte : la couleur ne dit jamais rien seule. */
    .recherche__option--active {
      background: var(--ts-accent-doux);
      border-color: var(--ts-accent);
    }

    .recherche__precision {
      font-size: var(--ts-taille-s);
      color: var(--ts-texte-attenue);
      font-family: var(--ts-police-chiffres);
      overflow-wrap: anywhere;
    }

    /* Téléphone : un bouton d'abord; déplié, le champ prend toute la largeur et le contenu s'efface. */
    @media (max-width: 599.98px) {
      .recherche__ouvrir {
        display: inline-flex;
        min-width: var(--ts-cible-min);
        padding: 0;
        justify-content: center;
      }

      .recherche__zone {
        display: none;
      }

      :host(.recherche--depliee) .recherche__ouvrir {
        display: none;
      }

      :host(.recherche--depliee) .recherche__zone {
        display: flex;
      }

      :host(.recherche--depliee) .recherche__fermer {
        display: inline-flex;
      }
    }
  `,
})
export class RechercheDUsager {
  protected readonly t = libellesDeLEcran(LIBELLES_RECHERCHE_D_USAGER);
  protected readonly etat = inject(EtatDeLaCoquille);
  private readonly fiches = inject(ServiceFicheUsager);
  private readonly routeur = inject(Router);
  private readonly champ = viewChild.required<ElementRef<HTMLInputElement>>('champ');
  private readonly boutonOuvrir = viewChild.required<ElementRef<HTMLButtonElement>>('ouvrirLaRecherche');

  protected readonly terme = signal('');
  protected readonly ouverte = signal(false);
  protected readonly actif = signal<number | null>(null);
  private readonly etatDeLaRecherche = signal<Etat>('repos');
  private readonly nature = signal<NatureDuTerme>('nom');
  private readonly trouves = signal<readonly UsagerTrouve[]>([]);
  private readonly totalAuServeur = signal(0);
  private minuterie: ReturnType<typeof setTimeout> | undefined;
  private requete = 0;

  protected readonly montres = computed(() => this.trouves().slice(0, RESULTATS_MONTRES));
  protected readonly autres = computed(() => Math.max(0, this.totalAuServeur() - this.montres().length));
  protected readonly listeVisible = computed(() => this.ouverte() && this.montres().length > 0);

  protected readonly annonce = computed(() => {
    const critere = this.t(`coquille.recherche.critere.${this.nature()}`);
    switch (this.etatDeLaRecherche()) {
      case 'repos':
        return '';
      case 'trop-court':
        return this.t('coquille.recherche.trop-court');
      case 'en-cours':
        return this.t('coquille.recherche.en-cours');
      case 'echec':
        return this.t('coquille.recherche.echec');
      case 'trouve':
        return this.annonceDesResultats(critere);
    }
  });

  /** `Ctrl+K` ou `⌘K`, de n'importe où : le navigateur n'y attache rien d'essentiel dans un champ de page. */
  @HostListener('document:keydown', ['$event'])
  protected raccourci(evenement: KeyboardEvent): void {
    if ((evenement.ctrlKey || evenement.metaKey) && evenement.key.toLowerCase() === 'k') {
      evenement.preventDefault();
      this.deplier();
    }
  }

  protected identifiantOption(rang: number): string {
    return IDENTIFIANT_OPTION + rang;
  }

  protected precision(usager: UsagerTrouve): string {
    const parties = [
      this.t('coquille.recherche.ne-le', { date: usager.dateDeNaissance }),
      this.t('coquille.recherche.nam', { nam: usager.namFormate }),
    ];
    if (usager.numeroDeDossier) {
      parties.push(this.t('coquille.recherche.dossier', { numero: usager.numeroDeDossier }));
    }
    return parties.join(' · ');
  }

  protected deplier(): void {
    this.etat.deplierLaRecherche();
    // Après le rendu : sur téléphone, le champ n'est affiché qu'une fois la recherche dépliée.
    setTimeout(() => this.champ().nativeElement.focus());
  }

  protected replier(): void {
    this.etat.replierLaRecherche();
    this.ouverte.set(false);
    setTimeout(() => this.boutonOuvrir().nativeElement.focus());
  }

  protected saisir(evenement: Event): void {
    this.terme.set((evenement.target as HTMLInputElement).value);
    this.actif.set(null);
    this.ouverte.set(true);
    clearTimeout(this.minuterie);
    this.minuterie = setTimeout(() => void this.chercher(), DELAI_DE_FRAPPE_MS);
  }

  protected auClavier(evenement: KeyboardEvent): void {
    switch (evenement.key) {
      case 'ArrowDown':
        evenement.preventDefault();
        this.deplacer(1);
        return;
      case 'ArrowUp':
        evenement.preventDefault();
        this.deplacer(-1);
        return;
      case 'Enter':
        this.valider(evenement);
        return;
      case 'Escape':
        this.echapper(evenement);
        return;
    }
  }

  protected ouvrir(usager: UsagerTrouve): void {
    clearTimeout(this.minuterie);
    this.requete += 1;
    this.terme.set('');
    this.trouves.set([]);
    this.totalAuServeur.set(0);
    this.etatDeLaRecherche.set('repos');
    this.ouverte.set(false);
    this.actif.set(null);
    this.etat.replierLaRecherche();
    void this.routeur.navigate(['/usagers', usager.identifiant, 'fiche']);
  }

  private async chercher(): Promise<void> {
    const interprete = interpreterLeTerme(this.terme());
    const numero = ++this.requete;
    this.trouves.set([]);
    this.totalAuServeur.set(0);
    if (interprete === null) {
      this.etatDeLaRecherche.set(this.terme().trim() === '' ? 'repos' : 'trop-court');
      return;
    }
    this.nature.set(interprete.nature);
    this.etatDeLaRecherche.set('en-cours');
    try {
      const pages = await Promise.all(interprete.criteres.map((criteres) => this.fiches.rechercher(criteres)));
      if (numero !== this.requete) {
        return;
      }
      const uniques = new Map(pages.flatMap((page) => page.elements).map((usager) => [usager.identifiant, usager]));
      const auDela = pages.reduce((somme, page) => somme + Math.max(0, page.total - page.elements.length), 0);
      this.trouves.set([...uniques.values()]);
      this.totalAuServeur.set(uniques.size + auDela);
      this.etatDeLaRecherche.set('trouve');
    } catch {
      if (numero === this.requete) {
        this.etatDeLaRecherche.set('echec');
      }
    }
  }

  private annonceDesResultats(critere: string): string {
    const nombre = this.trouves().length;
    if (nombre === 0) {
      return this.t('coquille.recherche.aucun', { critere });
    }
    return nombre === 1
      ? this.t('coquille.recherche.un', { critere })
      : this.t('coquille.recherche.plusieurs', { nombre, critere });
  }

  private deplacer(pas: number): void {
    const nombre = this.montres().length;
    if (nombre === 0) {
      return;
    }
    this.ouverte.set(true);
    const courant = this.actif();
    const suivant = courant === null ? (pas > 0 ? 0 : nombre - 1) : (courant + pas + nombre) % nombre;
    this.actif.set(suivant);
    setTimeout(() => document.getElementById(this.identifiantOption(suivant))?.scrollIntoView({ block: 'nearest' }));
  }

  private valider(evenement: KeyboardEvent): void {
    const montres = this.montres();
    const rang = this.actif() ?? (montres.length === 1 ? 0 : null);
    if (rang === null || !this.listeVisible()) {
      return;
    }
    evenement.preventDefault();
    this.ouvrir(montres[rang]);
  }

  /** Échap referme la liste; un second Échap efface la saisie et, sur téléphone, replie la recherche. */
  private echapper(evenement: KeyboardEvent): void {
    evenement.stopPropagation();
    if (this.listeVisible()) {
      this.ouverte.set(false);
      this.actif.set(null);
      return;
    }
    this.terme.set('');
    this.etatDeLaRecherche.set('repos');
    if (this.etat.recherche()) {
      this.replier();
    }
  }
}
