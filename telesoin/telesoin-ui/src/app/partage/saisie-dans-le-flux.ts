import {
  AfterViewInit,
  ChangeDetectionStrategy,
  Component,
  DOCUMENT,
  ElementRef,
  OnDestroy,
  OnInit,
  inject,
  input,
  output,
  signal,
  viewChild,
} from '@angular/core';
import { libellesDeLEcran } from '../noyau/libelles';
import { LIBELLES_SAISIE_DANS_LE_FLUX } from './libelles-saisie-dans-le-flux';

/** Ce que la personne a saisi, par nom de champ, espaces de tête et de fin retirés. */
export type ValeursSaisies = Readonly<Record<string, string>>;

export interface OptionDeSaisie {
  readonly valeur: string;
  readonly libelle: string;
}

export type NatureDeSaisie = 'texte' | 'zone' | 'date' | 'choix';

export interface ChampDeSaisie {
  readonly nom: string;
  readonly libelle: string;
  readonly nature?: NatureDeSaisie;
  /** Une fonction quand l'obligation dépend d'un autre champ (la suite d'une consultation selon son niveau). */
  readonly obligatoire?: boolean | ((valeurs: ValeursSaisies) => boolean);
  readonly valeurInitiale?: string;
  readonly options?: readonly OptionDeSaisie[];
  readonly longueurMax?: number;
  /** Vrai quand le libellé de l'écran dit déjà « obligatoire » ou « facultatif » : la mention n'est pas répétée. */
  readonly mentionIncluse?: boolean;
}

const MESSAGE_SI_VIDE = {
  texte: 'ecran.saisie-dans-le-flux.texte-manquant',
  zone: 'ecran.saisie-dans-le-flux.texte-manquant',
  date: 'ecran.saisie-dans-le-flux.date-manquante',
  choix: 'ecran.saisie-dans-le-flux.choix-manquant',
} as const;

/**
 * Saisie ouverte dans le flux, juste sous le geste qui la demande (ADR-0146).
 *
 * <p>Elle remplace les fenêtres natives du navigateur ({@code prompt}, {@code confirm}), qui
 * cumulaient les défauts : boutons « OK / Annuler » dans la langue du navigateur et non dans celle
 * de l'écran, aucune validation (un motif vide passait pour une annulation), aucune liste de choix
 * (on tapait un code), une couche qui recouvre la page, et le focus perdu à la fermeture.
 *
 * <p>Le composant ne décide pas de sa propre fermeture : l'écran l'ouvre, l'écran le referme une fois
 * le geste accepté par le serveur. Ainsi, un refus laisse la saisie en place pour être corrigée.
 * Le focus entre dans la saisie à l'ouverture et revient, à sa disparition, au bouton qui l'a ouverte
 * — ou, si ce bouton n'existe plus (un membre retiré emporte son bouton), au repli que l'écran désigne.
 *
 * <p>Une confirmation sans champ porte le focus sur sa question plutôt que sur le bouton de
 * confirmation : un {@code Entrée} réflexe ne doit pas désactiver une équipe.
 */
@Component({
  selector: 'ts-saisie-dans-le-flux',
  changeDetection: ChangeDetectionStrategy.OnPush,
  template: `
    <form
      class="saisie"
      novalidate
      [attr.aria-labelledby]="identifiant() + '-titre'"
      (submit)="soumettre($event)"
      (keydown.escape)="abandonner()"
    >
      <p class="saisie__titre" [id]="identifiant() + '-titre'" tabindex="-1" #question>{{ titre() }}</p>
      @if (explication()) {
        <p class="saisie__explication">{{ explication() }}</p>
      }
      @for (champ of champs(); track champ.nom) {
        <div class="ts-champ">
          <label class="saisie__libelle" [for]="idDe(champ)">{{ champ.libelle }}{{ mention(champ) }}</label>
          @switch (champ.nature ?? 'texte') {
            @case ('zone') {
              <textarea
                class="ts-champ__controle"
                rows="3"
                [id]="idDe(champ)"
                [attr.name]="champ.nom"
                [attr.maxlength]="champ.longueurMax ?? null"
                [attr.aria-required]="estObligatoire(champ) ? 'true' : null"
                [attr.aria-invalid]="enErreur(champ) ? 'true' : null"
                [attr.aria-describedby]="enErreur(champ) ? idDErreur(champ) : null"
                [value]="valeur(champ)"
                (input)="saisir(champ, $event)"
              ></textarea>
            }
            @case ('choix') {
              <select
                class="ts-champ__controle"
                [id]="idDe(champ)"
                [attr.name]="champ.nom"
                [attr.aria-required]="estObligatoire(champ) ? 'true' : null"
                [attr.aria-invalid]="enErreur(champ) ? 'true' : null"
                [attr.aria-describedby]="enErreur(champ) ? idDErreur(champ) : null"
                (change)="saisir(champ, $event)"
              >
                <option value="" [selected]="valeur(champ) === ''"></option>
                @for (option of champ.options ?? []; track option.valeur) {
                  <option [value]="option.valeur" [selected]="valeur(champ) === option.valeur">{{ option.libelle }}</option>
                }
              </select>
            }
            @default {
              <input
                class="ts-champ__controle"
                [type]="champ.nature === 'date' ? 'date' : 'text'"
                [id]="idDe(champ)"
                [attr.name]="champ.nom"
                [attr.maxlength]="champ.longueurMax ?? null"
                [attr.aria-required]="estObligatoire(champ) ? 'true' : null"
                [attr.aria-invalid]="enErreur(champ) ? 'true' : null"
                [attr.aria-describedby]="enErreur(champ) ? idDErreur(champ) : null"
                [value]="valeur(champ)"
                (input)="saisir(champ, $event)"
              />
            }
          }
          @if (enErreur(champ)) {
            <p class="ts-champ__aide ts-champ__aide--erreur" [id]="idDErreur(champ)">
              {{ t(messageSiVide(champ)) }}
            </p>
          }
        </div>
      }
      <div class="saisie__actions">
        <button
          type="submit"
          class="ts-bouton"
          [class.ts-bouton--principal]="!destructif()"
          [class.ts-bouton--danger]="destructif()"
          [disabled]="enCours()"
        >
          {{ confirmer() || t('ecran.saisie-dans-le-flux.confirmer') }}
        </button>
        <button type="button" class="ts-bouton ts-bouton--discret" (click)="abandonner()">
          {{ annuler() || t('ecran.saisie-dans-le-flux.annuler') }}
        </button>
      </div>
    </form>
  `,
  styles: `
    :host {
      display: block;
    }

    .saisie {
      display: flex;
      flex-direction: column;
      gap: var(--ts-espace-3);
      margin-block: var(--ts-espace-2);
      padding: var(--ts-espace-3);
      border: 1px solid var(--ts-bordure-forte);
      border-radius: var(--ts-rayon-m);
      background: var(--ts-surface);
      color: var(--ts-texte);
    }

    .saisie__titre {
      margin: 0;
      font-weight: var(--ts-graisse-forte);
    }

    .saisie__explication {
      margin: 0;
    }

    .saisie__libelle {
      font-weight: var(--ts-graisse-moyenne);
    }

    .saisie__actions {
      display: flex;
      flex-wrap: wrap;
      gap: var(--ts-espace-2);
    }
  `,
})
export class SaisieDansLeFlux implements OnInit, AfterViewInit, OnDestroy {
  protected readonly t = libellesDeLEcran(LIBELLES_SAISIE_DANS_LE_FLUX, { annonce: false });
  private readonly document = inject(DOCUMENT);
  private readonly hote = inject<ElementRef<HTMLElement>>(ElementRef);

  /** Préfixe des identifiants du formulaire : l'écran le rend unique (une saisie par ligne, par geste). */
  readonly identifiant = input.required<string>();
  readonly titre = input.required<string>();
  readonly explication = input('');
  readonly champs = input<readonly ChampDeSaisie[]>([]);
  readonly confirmer = input('');
  readonly annuler = input('');
  readonly destructif = input(false);
  readonly enCours = input(false);
  /** Le bouton qui a ouvert la saisie; à défaut, l'élément qui avait le focus à l'ouverture. */
  readonly origine = input<HTMLElement | null>(null);
  /** Sélecteur de l'élément qui reçoit le focus si le bouton d'origine a disparu avec le geste. */
  readonly repli = input('');

  readonly confirme = output<ValeursSaisies>();
  readonly annule = output<void>();

  private readonly question = viewChild.required<ElementRef<HTMLElement>>('question');
  private readonly valeurs = signal<ValeursSaisies>({});
  private readonly tentee = signal(false);
  private readonly actifALOuverture = this.document.activeElement as HTMLElement | null;

  ngOnInit(): void {
    this.valeurs.set(Object.fromEntries(this.champs().map((champ) => [champ.nom, champ.valeurInitiale ?? ''])));
  }

  ngAfterViewInit(): void {
    const premier = this.champs()[0];
    const cible = premier ? this.document.getElementById(this.idDe(premier)) : this.question().nativeElement;
    cible?.focus();
  }

  /**
   * Rend le focus seulement s'il a été perdu avec la saisie : si la personne est déjà ailleurs
   * (un autre geste ouvert entre-temps), on ne le lui reprend pas.
   */
  ngOnDestroy(): void {
    const actif = this.document.activeElement;
    const perdu = actif === null || actif === this.document.body || this.hote.nativeElement.contains(actif);
    if (!perdu) {
      return;
    }
    const origine = this.origine() ?? this.actifALOuverture;
    if (origine?.isConnected) {
      origine.focus();
      return;
    }
    if (this.repli()) {
      this.document.querySelector<HTMLElement>(this.repli())?.focus();
    }
  }

  protected idDe(champ: ChampDeSaisie): string {
    return `${this.identifiant()}-${champ.nom}`;
  }

  protected idDErreur(champ: ChampDeSaisie): string {
    return `${this.idDe(champ)}-erreur`;
  }

  protected valeur(champ: ChampDeSaisie): string {
    return this.valeurs()[champ.nom] ?? '';
  }

  protected saisir(champ: ChampDeSaisie, evenement: Event): void {
    const valeur = (evenement.target as HTMLInputElement | HTMLTextAreaElement | HTMLSelectElement).value;
    this.valeurs.update((valeurs) => ({ ...valeurs, [champ.nom]: valeur }));
  }

  protected estObligatoire(champ: ChampDeSaisie): boolean {
    const obligatoire = champ.obligatoire ?? false;
    return typeof obligatoire === 'function' ? obligatoire(this.valeurs()) : obligatoire;
  }

  protected mention(champ: ChampDeSaisie): string {
    if (champ.mentionIncluse) {
      return '';
    }
    return ` ${this.t(this.estObligatoire(champ) ? 'ecran.saisie-dans-le-flux.obligatoire' : 'ecran.saisie-dans-le-flux.facultatif')}`;
  }

  protected enErreur(champ: ChampDeSaisie): boolean {
    return this.tentee() && this.manque(champ);
  }

  protected messageSiVide(champ: ChampDeSaisie): (typeof MESSAGE_SI_VIDE)[NatureDeSaisie] {
    return MESSAGE_SI_VIDE[champ.nature ?? 'texte'];
  }

  protected soumettre(evenement: Event): void {
    evenement.preventDefault();
    this.tentee.set(true);
    const manquant = this.champs().find((champ) => this.manque(champ));
    if (manquant) {
      this.document.getElementById(this.idDe(manquant))?.focus();
      return;
    }
    const valeurs = this.valeurs();
    this.confirme.emit(Object.fromEntries(this.champs().map((champ) => [champ.nom, (valeurs[champ.nom] ?? '').trim()])));
  }

  protected abandonner(): void {
    this.annule.emit();
  }

  private manque(champ: ChampDeSaisie): boolean {
    return this.estObligatoire(champ) && this.valeur(champ).trim() === '';
  }
}
