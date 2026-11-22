import { DatePipe } from '@angular/common';
import {
  ChangeDetectionStrategy,
  Component,
  DestroyRef,
  computed,
  effect,
  inject,
  input,
  output,
  signal,
  untracked,
} from '@angular/core';

import { SaisieProtegee } from '../noyau/saisie-protegee';
import { SaisiesProtegees } from '../noyau/saisies-protegees';
import { Dialogue } from './dialogue';
import { VueTypePermis } from './service-dossier-clinique';
import {
  ContenuDeBrouillon,
  ServiceRedactionDeNote,
  VueBrouillonDeNote,
  VueGabaritDeNote,
} from './service-redaction-de-note';
import { ValeurDeReferentiel } from './selection-referentiel';

/** Délai d'inactivité avant la sauvegarde automatique, celui des formulaires (ADR-0032). */
export const DELAI_DE_SAUVEGARDE_DE_NOTE_MS = 1500;

const DUREE_PAR_DEFAUT = '10';

/**
 * Rédaction progressive d'une note d'intervention (critères 4.5 et 4.9 du Devis, ADR-0057).
 *
 * <p>La note s'écrit dans un <strong>brouillon</strong> enregistré au serveur : automatiquement après un
 * court silence de frappe, à la sortie d'un champ, et sur demande. Le brouillon se reprend plus tard
 * (« Mes brouillons »), n'est lu que par son auteur, et n'entre au dossier qu'au geste explicite
 * « Inscrire la note » — à partir de là, la note ne se modifie plus. Quitter l'écran avec une saisie non
 * enregistrée ouvre un dialogue : enregistrer et quitter, quitter sans enregistrer, ou rester.
 *
 * <p>Un gabarit proposé — selon la profession, le rôle, le service, le programme, le territoire et le
 * contexte d'intervention déclaré — amorce un brouillon de son texte et de son type. L'état de la sauvegarde
 * s'annonce dans une région polie : il ne déplace jamais le focus et n'interrompt pas la frappe.
 */
@Component({
  selector: 'ts-redaction-de-note',
  changeDetection: ChangeDetectionStrategy.OnPush,
  providers: [ServiceRedactionDeNote],
  imports: [DatePipe, Dialogue],
  template: `
    @if (brouillons().length > 0) {
      <section class="brouillons" aria-labelledby="titre-mes-brouillons">
        <h3 id="titre-mes-brouillons">Mes brouillons</h3>
        <p class="precision">Visibles de vous seul; ils n'entrent au dossier qu'une fois inscrits.</p>
        <ul>
          @for (brouillon of brouillons(); track brouillon.identifiant) {
            <li [class.brouillons__courant]="brouillon.identifiant === courant()?.identifiant">
              <span class="brouillons__resume">
                {{ apercu(brouillon) }} — enregistré le {{ brouillon.modifieA | date: 'd MMM y, HH:mm' }}
              </span>
              <button
                type="button"
                class="ts-bouton"
                [attr.aria-label]="'Reprendre le brouillon « ' + apercu(brouillon) + ' »'"
                (click)="reprendre(brouillon.identifiant)"
              >
                Reprendre
              </button>
            </li>
          }
        </ul>
      </section>
    }

    <div class="gabarits">
      <label class="ts-champ">
        <span class="ts-champ__intitule">Contexte d'intervention</span>
        <select id="contexte-de-note" class="ts-champ__controle" (change)="choisirLeContexte($event)">
          <option value="" [selected]="contexteChoisi() === ''">Non précisé</option>
          @for (contexte of contextes(); track contexte.code) {
            <option [value]="contexte.code" [selected]="contexte.code === contexteChoisi()">
              {{ contexte.libelle }}
            </option>
          }
        </select>
      </label>
      <label class="ts-champ">
        <span class="ts-champ__intitule">Gabarit</span>
        <select
          id="gabarit-de-note"
          class="ts-champ__controle"
          aria-describedby="aide-gabarits"
          (change)="choisirLeGabarit($event)"
        >
          <option value="" [selected]="gabaritChoisi() === ''">Aucun : note libre</option>
          @for (gabarit of gabarits(); track gabarit.code) {
            <option [value]="gabarit.code" [selected]="gabarit.code === gabaritChoisi()">
              {{ gabarit.libelle }}
            </option>
          }
        </select>
      </label>
      <button
        id="partir-du-gabarit"
        type="button"
        class="ts-bouton"
        [disabled]="gabaritChoisi() === ''"
        (click)="partirDuGabarit()"
      >
        Partir du gabarit
      </button>
    </div>
    <p id="aide-gabarits" class="precision">
      @if (gabarits().length === 0) {
        Aucun gabarit n'est proposé dans cette situation.
      } @else {
        Gabarits proposés selon votre profession, votre rôle, votre service, le programme et le territoire de
        l'usager, et le contexte déclaré.
      }
    </p>

    <div class="saisie">
      <!-- Devis 4.1 : seuls les types que les champs d'exercice de la personne permettent; le serveur le
           revérifie à l'inscription. -->
      <label class="ts-champ">
        <span class="ts-champ__intitule">Nature</span>
        <select
          id="type-de-note"
          class="ts-champ__controle"
          aria-describedby="aide-types-permis"
          (change)="choisirLeType($event)"
          (blur)="sauvegarderSiModifie()"
        >
          @for (type of typesPermis(); track type.identifiant) {
            <option [value]="type.identifiant" [selected]="type.identifiant === typeChoisi()">
              {{ type.libelle }}
            </option>
          }
        </select>
      </label>

      <!-- Critère 3.6 : le service rattache la note au filtre « service » de la chronologie; facultatif. -->
      <label class="ts-champ">
        <span class="ts-champ__intitule">Service</span>
        <select
          id="service-de-note"
          class="ts-champ__controle"
          (change)="choisirLeService($event)"
          (blur)="sauvegarderSiModifie()"
        >
          <option value="" [selected]="serviceChoisi() === ''">Non précisé</option>
          @for (service of services(); track service.id) {
            <option [value]="service.id" [selected]="service.id === serviceChoisi()">{{ service.libelle }}</option>
          }
        </select>
      </label>

      <label class="ts-champ court">
        <span class="ts-champ__intitule">Durée (min)</span>
        <input
          id="duree-de-note"
          type="number"
          min="1"
          max="480"
          class="ts-champ__controle"
          [value]="duree()"
          (input)="changerLaDuree($event)"
          (blur)="sauvegarderSiModifie()"
        />
      </label>

      <label class="ts-champ large">
        <span class="ts-champ__intitule">Ce qui a été fait</span>
        <textarea
          id="texte-de-note"
          class="ts-champ__controle"
          rows="4"
          maxlength="4000"
          [value]="texte()"
          (input)="changerLeTexte($event)"
          (blur)="sauvegarderSiModifie()"
        ></textarea>
      </label>
    </div>
    <p id="aide-types-permis" class="precision">
      @if (typesPermis().length === 0) {
        Aucun type de note ne vous est permis : l’administration réserve chaque type à des champs d’exercice.
      } @else {
        Seuls les types de note que votre champ d’exercice permet de consigner sont proposés.
      }
    </p>

    <p class="etat" role="status" aria-live="polite">{{ etat() }}</p>

    <div class="actions">
      <button id="inscrire-la-note" type="button" class="ts-bouton ts-bouton--principal" [disabled]="!inscriptible()"
              (click)="inscrire()">
        Inscrire la note
      </button>
      <button id="enregistrer-le-brouillon" type="button" class="ts-bouton" [disabled]="!aQuelqueChose()"
              (click)="sauvegarder()">
        Enregistrer le brouillon
      </button>
      @if (courant()) {
        <button id="supprimer-le-brouillon" type="button" class="ts-bouton" (click)="supprimer()">
          Supprimer le brouillon
        </button>
        <button id="nouvelle-note" type="button" class="ts-bouton" (click)="nouvelleNote()">
          Nouvelle note
        </button>
      }
    </div>
    <p class="precision">
      Inscrite, la note entre au dossier et ne se modifie plus : une erreur se corrige ensuite par une
      rectification ou un addenda.
    </p>

    <ts-dialogue titre="Quitter sans perdre votre note ?" [ouvert]="sortieEnAttente()" (ferme)="rester()">
      <p class="dialogue__texte">
        Votre note comporte des modifications qui ne sont pas encore enregistrées.
      </p>
      <div class="actions">
        <button id="enregistrer-et-quitter" type="button" class="ts-bouton ts-bouton--principal"
                (click)="enregistrerEtQuitter()">
          Enregistrer le brouillon et quitter
        </button>
        <button id="quitter-sans-enregistrer" type="button" class="ts-bouton" (click)="quitterSansEnregistrer()">
          Quitter sans enregistrer
        </button>
        <button id="rester-sur-la-page" type="button" class="ts-bouton" (click)="rester()">
          Rester sur la page
        </button>
      </div>
    </ts-dialogue>
  `,
  styles: `
    :host {
      display: flex;
      flex-direction: column;
      gap: var(--ts-espace-3);
    }

    h3 {
      margin: 0;
      font-size: var(--ts-taille-s);
    }

    .precision,
    .etat,
    .dialogue__texte {
      margin: 0;
      color: var(--ts-texte-attenue);
      font-size: var(--ts-taille-s);
      max-width: 68ch;
    }

    .etat {
      min-height: 1.5em;
    }

    .brouillons {
      display: flex;
      flex-direction: column;
      gap: var(--ts-espace-2);
    }

    .brouillons ul {
      list-style: none;
      margin: 0;
      padding: 0;
      display: flex;
      flex-direction: column;
      gap: var(--ts-espace-2);
    }

    .brouillons li {
      display: flex;
      flex-wrap: wrap;
      align-items: center;
      justify-content: space-between;
      gap: var(--ts-espace-2);
      padding: var(--ts-espace-2) var(--ts-espace-3);
      border: 1px solid var(--ts-bordure);
      border-radius: var(--ts-rayon-m);
    }

    .brouillons__courant {
      border-left: 3px solid var(--ts-information);
    }

    .brouillons__resume {
      overflow-wrap: anywhere;
      min-width: 0;
      flex: 1 1 16rem;
    }

    .gabarits,
    .saisie {
      display: grid;
      grid-template-columns: repeat(auto-fit, minmax(min(12rem, 100%), 1fr));
      align-items: end;
      gap: var(--ts-espace-3);
    }

    .saisie .large {
      grid-column: 1 / -1;
    }

    .saisie .court {
      max-width: 10rem;
    }

    .actions {
      display: flex;
      flex-wrap: wrap;
      gap: var(--ts-espace-2);
    }
  `,
})
export class RedactionDeNote implements SaisieProtegee {
  /** Usager dont on documente le suivi. */
  readonly usager = input.required<string>();

  /** Les types de note que la personne peut consigner (Devis 4.1). */
  readonly typesPermis = input<readonly VueTypePermis[]>([]);

  /** Une note vient d'être inscrite : le parent relit le dossier. */
  readonly inscrite = output<void>();

  private readonly service = inject(ServiceRedactionDeNote);

  protected readonly brouillons = signal<readonly VueBrouillonDeNote[]>([]);
  protected readonly contextes = signal<readonly ValeurDeReferentiel[]>([]);
  protected readonly services = signal<readonly ValeurDeReferentiel[]>([]);
  protected readonly serviceChoisi = signal('');
  protected readonly gabarits = signal<readonly VueGabaritDeNote[]>([]);
  protected readonly contexteChoisi = signal('');
  protected readonly gabaritChoisi = signal('');
  protected readonly courant = signal<VueBrouillonDeNote | null>(null);
  protected readonly typeChoisi = signal<string | null>(null);
  protected readonly texte = signal('');
  protected readonly duree = signal(DUREE_PAR_DEFAUT);
  protected readonly etat = signal('');
  private readonly modifie = signal(false);
  protected readonly sortieEnAttente = computed(() => this.decision() !== null);
  private readonly decision = signal<((quitter: boolean) => void) | null>(null);

  private minuterie: ReturnType<typeof setTimeout> | null = null;
  private enregistrement: Promise<boolean> = Promise.resolve(true);

  protected readonly aQuelqueChose = computed(() => this.texte().trim().length > 0 || this.courant() !== null);
  protected readonly inscriptible = computed(
    () => this.texte().trim().length > 0 && this.typeChoisi() !== null && this.minutes() !== null,
  );

  constructor() {
    const lever = inject(SaisiesProtegees).proteger(this);
    inject(DestroyRef).onDestroy(() => {
      lever();
      this.annulerLaMinuterie();
    });
    effect(() => {
      const usager = this.usager();
      untracked(() => {
        void this.chargerLesBrouillons(usager);
        void this.chargerLesGabarits(usager);
      });
    });
    effect(() => {
      // Comme la liste qu'elle remplaçait : le premier type permis est choisi d'emblée.
      const types = this.typesPermis();
      const choisi = untracked(this.typeChoisi);
      if (choisi === null || !types.some((type) => type.identifiant === choisi)) {
        this.typeChoisi.set(types[0]?.identifiant ?? null);
      }
    });
    void this.service.contextes().then((contextes) => this.contextes.set(contextes));
    void this.service.services().then((services) => this.services.set(services));
  }

  aDesModificationsNonEnregistrees(): boolean {
    return this.modifie();
  }

  confirmerLaSortie(): Promise<boolean> {
    return new Promise((decider) => this.decision.set(decider));
  }

  protected apercu(brouillon: VueBrouillonDeNote): string {
    const texte = brouillon.texte.trim();
    return texte.length === 0 ? 'Brouillon sans texte' : texte.length > 60 ? `${texte.slice(0, 60)}…` : texte;
  }

  protected async choisirLeContexte(evenement: Event): Promise<void> {
    this.contexteChoisi.set((evenement.target as HTMLSelectElement).value);
    this.gabaritChoisi.set('');
    await this.chargerLesGabarits(this.usager());
  }

  protected choisirLeGabarit(evenement: Event): void {
    this.gabaritChoisi.set((evenement.target as HTMLSelectElement).value);
  }

  protected choisirLeType(evenement: Event): void {
    this.typeChoisi.set((evenement.target as HTMLSelectElement).value);
    this.marquerModifie();
  }

  protected choisirLeService(evenement: Event): void {
    this.serviceChoisi.set((evenement.target as HTMLSelectElement).value);
    this.marquerModifie();
  }

  protected changerLeTexte(evenement: Event): void {
    this.texte.set((evenement.target as HTMLTextAreaElement).value);
    this.marquerModifie();
  }

  protected changerLaDuree(evenement: Event): void {
    this.duree.set((evenement.target as HTMLInputElement).value);
    this.marquerModifie();
  }

  /** À la sortie d'un champ : ce qui a changé s'enregistre aussitôt, sans attendre la minuterie. */
  protected async sauvegarderSiModifie(): Promise<void> {
    if (this.modifie()) {
      await this.sauvegarder();
    }
  }

  /** Enregistre le brouillon — l'ouvre d'abord s'il n'existe pas encore. Rend vrai si tout est enregistré. */
  protected sauvegarder(): Promise<boolean> {
    this.annulerLaMinuterie();
    this.enregistrement = this.enregistrement.then(() => this.ecrire());
    return this.enregistrement;
  }

  protected async partirDuGabarit(): Promise<void> {
    if (this.modifie() && !(await this.sauvegarder())) {
      return;
    }
    const ouvert = await this.service.ouvrir(this.usager(), this.gabaritChoisi(), this.contexteChoisi());
    if (ouvert) {
      this.afficher(ouvert, 'Brouillon ouvert depuis le gabarit. Il s’enregistre au fil de la saisie.');
      await this.chargerLesBrouillons(this.usager());
    }
  }

  protected async reprendre(identifiant: string): Promise<void> {
    if (this.modifie() && !(await this.sauvegarder())) {
      return;
    }
    const repris = await this.service.reprendre(this.usager(), identifiant);
    if (repris) {
      this.afficher(repris, 'Brouillon repris. Il s’enregistre au fil de la saisie.');
    }
  }

  /** Geste explicite : le brouillon, enregistré d'abord, devient une note du dossier. */
  protected async inscrire(): Promise<void> {
    if (!(await this.sauvegarder())) {
      return;
    }
    const brouillon = this.courant();
    if (brouillon && (await this.service.inscrire(this.usager(), brouillon.identifiant))) {
      this.vider('Note inscrite au dossier.');
      await this.chargerLesBrouillons(this.usager());
      this.inscrite.emit();
    }
  }

  protected async supprimer(): Promise<void> {
    const brouillon = this.courant();
    this.annulerLaMinuterie();
    if (brouillon && (await this.service.supprimer(this.usager(), brouillon.identifiant))) {
      this.vider('Brouillon supprimé.');
      await this.chargerLesBrouillons(this.usager());
    }
  }

  /** Range le brouillon courant dans « Mes brouillons » et repart d'une page blanche. */
  protected async nouvelleNote(): Promise<void> {
    if (this.modifie() && !(await this.sauvegarder())) {
      return;
    }
    this.vider('');
  }

  protected async enregistrerEtQuitter(): Promise<void> {
    this.decider(await this.sauvegarder());
  }

  protected quitterSansEnregistrer(): void {
    this.decider(true);
  }

  protected rester(): void {
    this.decider(false);
  }

  private decider(quitter: boolean): void {
    const decider = this.decision();
    this.decision.set(null);
    decider?.(quitter);
  }

  private marquerModifie(): void {
    this.modifie.set(true);
    this.etat.set('Modifications non enregistrées…');
    this.annulerLaMinuterie();
    this.minuterie = setTimeout(() => void this.sauvegarder(), DELAI_DE_SAUVEGARDE_DE_NOTE_MS);
  }

  private async ecrire(): Promise<boolean> {
    if (!this.modifie() && this.courant() !== null) {
      return true;
    }
    const brouillon = this.courant() ?? (await this.service.ouvrir(this.usager(), null, this.contexteChoisi()));
    const enregistre = brouillon
      ? await this.service.enregistrer(this.usager(), brouillon.identifiant, this.contenu())
      : null;
    if (!enregistre) {
      this.etat.set('Le brouillon n’a pas pu être enregistré; votre texte reste à l’écran.');
      return false;
    }
    this.courant.set(enregistre);
    this.modifie.set(false);
    this.etat.set(`Brouillon enregistré à ${new Date(enregistre.modifieA).toLocaleTimeString('fr-CA', {
      hour: '2-digit', minute: '2-digit' })}.`);
    await this.chargerLesBrouillons(this.usager());
    return true;
  }

  private contenu(): ContenuDeBrouillon {
    return {
      type: this.typeChoisi(),
      texte: this.texte(),
      dureeMinutes: this.minutes(),
      service: this.serviceChoisi() || null,
    };
  }

  private minutes(): number | null {
    const minutes = Number.parseInt(this.duree(), 10);
    return Number.isFinite(minutes) && minutes >= 1 && minutes <= 480 ? minutes : null;
  }

  private afficher(brouillon: VueBrouillonDeNote, annonce: string): void {
    this.courant.set(brouillon);
    this.texte.set(brouillon.texte);
    this.duree.set(brouillon.dureeMinutes === null ? DUREE_PAR_DEFAUT : String(brouillon.dureeMinutes));
    this.serviceChoisi.set(brouillon.service ?? '');
    if (brouillon.type !== null && this.typesPermis().some((type) => type.identifiant === brouillon.type)) {
      this.typeChoisi.set(brouillon.type);
    }
    this.modifie.set(false);
    this.etat.set(annonce);
  }

  private vider(annonce: string): void {
    this.courant.set(null);
    this.texte.set('');
    this.duree.set(DUREE_PAR_DEFAUT);
    this.serviceChoisi.set('');
    this.modifie.set(false);
    this.etat.set(annonce);
  }

  private annulerLaMinuterie(): void {
    if (this.minuterie !== null) {
      clearTimeout(this.minuterie);
      this.minuterie = null;
    }
  }

  private async chargerLesBrouillons(usager: string): Promise<void> {
    this.brouillons.set(await this.service.brouillons(usager));
  }

  private async chargerLesGabarits(usager: string): Promise<void> {
    this.gabarits.set(await this.service.gabaritsProposes(usager, this.contexteChoisi()));
  }
}
