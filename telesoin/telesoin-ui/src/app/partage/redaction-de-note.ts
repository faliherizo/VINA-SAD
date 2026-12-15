import { DateRegionale, regionDuDocument } from '../noyau/formats-regionaux';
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
import { libellesDeLEcran } from '../noyau/libelles';
import { LIBELLES_REDACTION_DE_NOTE } from './libelles-redaction-de-note';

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
  imports: [DateRegionale, Dialogue],
  template: `
    @if (brouillons().length > 0) {
      <section class="brouillons" aria-labelledby="titre-mes-brouillons">
        <h3 id="titre-mes-brouillons">{{ t('ecran.redaction-de-note.mes-brouillons') }}</h3>
        <p class="precision">{{ t('ecran.redaction-de-note.visibles-de-vous-seul-ils-n-entrent-au-dossier') }}</p>
        <ul>
          @for (brouillon of brouillons(); track brouillon.identifiant) {
            <li [class.brouillons__courant]="brouillon.identifiant === courant()?.identifiant">
              <span class="brouillons__resume">
                {{ t('ecran.redaction-de-note.enregistre', { apercu: apercu(brouillon), modifieA: (brouillon.modifieA | date: 'd MMM y, HH:mm') }) }}
              </span>
              <button
                type="button"
                class="ts-bouton"
                [attr.aria-label]="t('ecran.redaction-de-note.reprendre-le-brouillon', { apercu: apercu(brouillon) })"
                (click)="reprendre(brouillon.identifiant)"
              >
                {{ t('ecran.redaction-de-note.reprendre') }}
              </button>
            </li>
          }
        </ul>
      </section>
    }

    <div class="ts-formulaire" style="--ts-formulaire-colonne: 12rem">
      <label class="ts-champ">
        <span class="ts-champ__intitule">{{ t('ecran.redaction-de-note.contexte-d-intervention') }}</span>
        <select id="contexte-de-note" class="ts-champ__controle" (change)="choisirLeContexte($event)">
          <option value="" [selected]="contexteChoisi() === ''">{{ t('ecran.redaction-de-note.non-precise') }}</option>
          @for (contexte of contextes(); track contexte.code) {
            <option [value]="contexte.code" [selected]="contexte.code === contexteChoisi()">
              {{ contexte.libelle }}
            </option>
          }
        </select>
      </label>
      <label class="ts-champ">
        <span class="ts-champ__intitule">{{ t('ecran.redaction-de-note.gabarit') }}</span>
        <select
          id="gabarit-de-note"
          class="ts-champ__controle"
          aria-describedby="aide-gabarits"
          (change)="choisirLeGabarit($event)"
        >
          <option value="" [selected]="gabaritChoisi() === ''">{{ t('ecran.redaction-de-note.aucun-note-libre') }}</option>
          @for (gabarit of gabarits(); track gabarit.code) {
            <option [value]="gabarit.code" [selected]="gabarit.code === gabaritChoisi()">
              {{ gabarit.libelle }}
            </option>
          }
        </select>
      </label>
      <div class="ts-formulaire__actions">
        <button
          id="partir-du-gabarit"
          type="button"
          class="ts-bouton"
          [disabled]="gabaritChoisi() === ''"
          (click)="partirDuGabarit()"
        >
          {{ t('ecran.redaction-de-note.partir-du-gabarit') }}
        </button>
      </div>
    </div>
    <p id="aide-gabarits" class="precision">
      @if (gabarits().length === 0) {
        {{ t('ecran.redaction-de-note.aucun-gabarit-n-est-propose') }}
      } @else {
        {{ t('ecran.redaction-de-note.gabarits-proposes-selon-votre-profession-votre') }}
      }
    </p>

    <div class="ts-formulaire" style="--ts-formulaire-colonne: 12rem">
      <!-- Devis 4.1 : seuls les types que les champs d'exercice de la personne permettent; le serveur le
           revérifie à l'inscription. -->
      <label class="ts-champ">
        <span class="ts-champ__intitule">{{ t('ecran.redaction-de-note.nature') }}</span>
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
        <span class="ts-champ__intitule">{{ t('ecran.redaction-de-note.service') }}</span>
        <select
          id="service-de-note"
          class="ts-champ__controle"
          (change)="choisirLeService($event)"
          (blur)="sauvegarderSiModifie()"
        >
          <option value="" [selected]="serviceChoisi() === ''">{{ t('ecran.redaction-de-note.non-precise') }}</option>
          @for (service of services(); track service.id) {
            <option [value]="service.id" [selected]="service.id === serviceChoisi()">{{ service.libelle }}</option>
          }
        </select>
      </label>

      <label class="ts-champ court">
        <span class="ts-champ__intitule">{{ t('ecran.redaction-de-note.duree-min') }}</span>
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

      <label class="ts-champ ts-champ--large">
        <span class="ts-champ__intitule">{{ t('ecran.redaction-de-note.ce-qui-a-ete-fait') }}</span>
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
        {{ t('ecran.redaction-de-note.aucun-type-de-note-ne-vous-est-permis') }}
      } @else {
        {{ t('ecran.redaction-de-note.seuls-les-types-de-note-que-votre-champ') }}
      }
    </p>

    <p class="etat" role="status" aria-live="polite">{{ etat() }}</p>

    <div class="actions">
      <button id="inscrire-la-note" type="button" class="ts-bouton ts-bouton--principal" [disabled]="!inscriptible()"
              (click)="inscrire()">
        {{ t('ecran.redaction-de-note.inscrire-la-note') }}
      </button>
      <button id="enregistrer-le-brouillon" type="button" class="ts-bouton" [disabled]="!aQuelqueChose()"
              (click)="sauvegarder()">
        {{ t('ecran.redaction-de-note.enregistrer-le-brouillon') }}
      </button>
      @if (courant()) {
        <button id="supprimer-le-brouillon" type="button" class="ts-bouton" (click)="supprimer()">
          {{ t('ecran.redaction-de-note.supprimer-le-brouillon') }}
        </button>
        <button id="nouvelle-note" type="button" class="ts-bouton" (click)="nouvelleNote()">
          {{ t('ecran.redaction-de-note.nouvelle-note') }}
        </button>
      }
    </div>
    <p class="precision">
      {{ t('ecran.redaction-de-note.inscrite-la-note-entre-au-dossier') }}
    </p>

    <ts-dialogue [titre]="t('ecran.redaction-de-note.quitter-sans-perdre-votre-note')" [ouvert]="sortieEnAttente()" (ferme)="rester()">
      <p class="dialogue__texte">
        {{ t('ecran.redaction-de-note.votre-note-comporte-des-modifications') }}
      </p>
      <div class="actions">
        <button id="enregistrer-et-quitter" type="button" class="ts-bouton ts-bouton--principal"
                (click)="enregistrerEtQuitter()">
          {{ t('ecran.redaction-de-note.enregistrer-le-brouillon-et-quitter') }}
        </button>
        <button id="quitter-sans-enregistrer" type="button" class="ts-bouton" (click)="quitterSansEnregistrer()">
          {{ t('ecran.redaction-de-note.quitter-sans-enregistrer') }}
        </button>
        <button id="rester-sur-la-page" type="button" class="ts-bouton" (click)="rester()">
          {{ t('ecran.redaction-de-note.rester-sur-la-page') }}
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

    .court {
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
  protected readonly t = libellesDeLEcran(LIBELLES_REDACTION_DE_NOTE);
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
  /** Compte les changements : dit si la saisie a bougé pendant qu'un enregistrement était en route. */
  private frappes = 0;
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
    return texte.length === 0 ? this.t('ecran.redaction-de-note.brouillon-sans-texte') : texte.length > 60 ? `${texte.slice(0, 60)}…` : texte;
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

  /**
   * Enregistre jusqu'à ce que plus rien ne reste à enregistrer : ce qui est tapé pendant l'aller-retour du réseau part à
   * son tour, avant tout geste qui fige ou quitte la note. Rend faux dès qu'un enregistrement échoue.
   */
  private async toutEnregistrer(): Promise<boolean> {
    do {
      if (!(await this.sauvegarder())) {
        return false;
      }
    } while (this.modifie());
    return true;
  }

  protected async partirDuGabarit(): Promise<void> {
    if (this.modifie() && !(await this.toutEnregistrer())) {
      return;
    }
    const ouvert = await this.service.ouvrir(this.usager(), this.gabaritChoisi(), this.contexteChoisi());
    if (ouvert) {
      this.afficher(ouvert, this.t('ecran.redaction-de-note.brouillon-ouvert-depuis-le-gabarit-il'));
      await this.chargerLesBrouillons(this.usager());
    }
  }

  protected async reprendre(identifiant: string): Promise<void> {
    if (this.modifie() && !(await this.toutEnregistrer())) {
      return;
    }
    const repris = await this.service.reprendre(this.usager(), identifiant);
    if (repris) {
      this.afficher(repris, this.t('ecran.redaction-de-note.brouillon-repris-il-s-enregistre-au-fil'));
    }
  }

  /** Geste explicite : le brouillon, enregistré d'abord, devient une note du dossier. */
  protected async inscrire(): Promise<void> {
    if (!(await this.toutEnregistrer())) {
      return;
    }
    const brouillon = this.courant();
    if (brouillon && (await this.service.inscrire(this.usager(), brouillon.identifiant))) {
      this.vider(this.t('ecran.redaction-de-note.note-inscrite-au-dossier'));
      await this.chargerLesBrouillons(this.usager());
      this.inscrite.emit();
    }
  }

  protected async supprimer(): Promise<void> {
    const brouillon = this.courant();
    this.annulerLaMinuterie();
    if (brouillon && (await this.service.supprimer(this.usager(), brouillon.identifiant))) {
      this.vider(this.t('ecran.redaction-de-note.brouillon-supprime'));
      await this.chargerLesBrouillons(this.usager());
    }
  }

  /** Range le brouillon courant dans « Mes brouillons » et repart d'une page blanche. */
  protected async nouvelleNote(): Promise<void> {
    if (this.modifie() && !(await this.toutEnregistrer())) {
      return;
    }
    this.vider('');
  }

  protected async enregistrerEtQuitter(): Promise<void> {
    this.decider(await this.toutEnregistrer());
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
    this.frappes++;
    this.modifie.set(true);
    this.etat.set(this.t('ecran.redaction-de-note.modifications-non-enregistrees'));
    this.annulerLaMinuterie();
    this.minuterie = setTimeout(() => void this.sauvegarder(), DELAI_DE_SAUVEGARDE_DE_NOTE_MS);
  }

  private async ecrire(): Promise<boolean> {
    if (!this.modifie() && this.courant() !== null) {
      return true;
    }
    const brouillon = this.courant() ?? (await this.service.ouvrir(this.usager(), null, this.contexteChoisi()));
    const envoyees = this.frappes;
    const enregistre = brouillon
      ? await this.service.enregistrer(this.usager(), brouillon.identifiant, this.contenu())
      : null;
    if (!enregistre) {
      this.etat.set(this.t('ecran.redaction-de-note.le-brouillon-n-a-pas-pu-etre-enregistre-votre'));
      return false;
    }
    this.courant.set(enregistre);
    if (this.frappes !== envoyees) {
      // Du texte est arrivé entre-temps : il reste à enregistrer, et sa minuterie court déjà.
      return true;
    }
    this.modifie.set(false);
    this.etat.set(this.t('ecran.redaction-de-note.brouillon-enregistre', { minute: new Date(enregistre.modifieA).toLocaleTimeString(regionDuDocument(), {
      hour: '2-digit', minute: '2-digit' }) }));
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
