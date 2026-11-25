import {
  ChangeDetectionStrategy,
  Component,
  ElementRef,
  Injectable,
  computed,
  inject,
  input,
  signal,
  viewChild,
} from '@angular/core';
import { FormsModule } from '@angular/forms';

import {
  CommandePreuve,
  LIBELLES_DES_CONSTATS_DE_POSITION,
  Mecanisme,
  Preuve,
  heureEnClair,
} from './service-services-rendus';

/** Un point du tracé, en pixels de la zone de signature. */
export interface Point {
  readonly x: number;
  readonly y: number;
}

/** Le cadre du tracé conservé : celui de l'application mobile et du serveur (ADR-0103). */
export const LARGEUR_DU_TRACE = 300;
export const HAUTEUR_DU_TRACE = 150;
/** Le nombre de segments en deçà duquel le serveur refuse le tracé. */
export const SEGMENTS_MINIMAUX = 5;

/**
 * Les traits de la zone de signature en chemin vectoriel « M x y L x y … », ramenés au cadre de 300 × 150, en
 * entiers : la forme que le serveur accepte et que la preuve affiche. Un trait d'un seul point est un « M » seul.
 */
export function cheminDuTrace(traits: readonly (readonly Point[])[], largeur: number, hauteur: number): string {
  const echelleX = LARGEUR_DU_TRACE / Math.max(largeur, 1);
  const echelleY = HAUTEUR_DU_TRACE / Math.max(hauteur, 1);
  const borne = (valeur: number, maximum: number) => Math.min(maximum, Math.max(0, Math.round(valeur)));
  return traits.filter((trait) => trait.length > 0).map((trait) => trait.map((point, rang) =>
    `${rang === 0 ? 'M' : 'L'} ${borne(point.x * echelleX, LARGEUR_DU_TRACE)} ${borne(point.y * echelleY, HAUTEUR_DU_TRACE)}`)
    .join(' ')).join(' ');
}

/** Le nombre de segments d'un chemin : il en faut au moins {@link SEGMENTS_MINIMAUX} pour une signature. */
export function segmentsDuChemin(chemin: string): number {
  return chemin ? chemin.split(' L ').length - 1 : 0;
}

/** Le code d'erreur de l'API de géolocalisation en raison consignée : 1 est le refus de la permission. */
export function raisonSansPosition(code: number): 'PERMISSION_REFUSEE' | 'POSITION_INDISPONIBLE' {
  return code === 1 ? 'PERMISSION_REFUSEE' : 'POSITION_INDISPONIBLE';
}

/** Une position relevée, ou pourquoi il n'y en a pas. */
export type Releve =
  | { readonly latitude: number; readonly longitude: number; readonly precisionMetres: number }
  | { readonly indisponible: 'PERMISSION_REFUSEE' | 'POSITION_INDISPONIBLE' };

/**
 * La position de l'appareil, relevée une seule fois à la demande de la personne (ADR-0103) : jamais suivie, jamais
 * gardée par l'écran au-delà de la confirmation.
 */
@Injectable({ providedIn: 'root' })
export class Localisateur {
  relever(): Promise<Releve> {
    const geolocalisation = globalThis.navigator?.geolocation;
    if (!geolocalisation) {
      return Promise.resolve({ indisponible: 'POSITION_INDISPONIBLE' });
    }
    return new Promise((resoudre) => geolocalisation.getCurrentPosition(
      (position) => resoudre({ latitude: position.coords.latitude, longitude: position.coords.longitude,
        precisionMetres: Math.round(position.coords.accuracy) }),
      (erreur) => resoudre({ indisponible: raisonSansPosition(erreur.code) }),
      { enableHighAccuracy: true, timeout: 15_000, maximumAge: 0 },
    ));
  }
}

/** Ce que la personne a saisi de la preuve, tel que l'écran le tient. */
export interface SaisieDeLaPreuve {
  signataire: string;
  qualite: 'USAGER' | 'REPRESENTANT';
  moyen: 'TRACE' | 'NOM_TAPE';
  trace: string;
  releve: Releve | null;
  appeleLe: string;
  joint: 'OUI' | 'NON' | '';
  interlocuteur: string;
  issue: string;
}

export function saisieDeLaPreuveVide(): SaisieDeLaPreuve {
  return { signataire: '', qualite: 'USAGER', moyen: 'TRACE', trace: '', releve: null, appeleLe: '', joint: '',
    interlocuteur: '', issue: '' };
}

/** La preuve à envoyer pour ce mécanisme, ou ce qu'il manque pour la composer. */
export function preuveDepuis(mode: Mecanisme | '', saisie: SaisieDeLaPreuve): CommandePreuve | null | string {
  switch (mode) {
    case 'SIGNATURE_DE_L_USAGER': {
      if (!saisie.signataire.trim()) {
        return 'Écrivez le nom de qui signe.';
      }
      if (saisie.moyen === 'TRACE' && segmentsDuChemin(saisie.trace) < SEGMENTS_MINIMAUX) {
        return 'Faites tracer la signature dans la zone, ou choisissez « Taper son nom ».';
      }
      return { signature: { signataire: saisie.signataire.trim(), qualite: saisie.qualite,
        trace: saisie.moyen === 'TRACE' ? saisie.trace : null } };
    }
    case 'GEOLOCALISATION': {
      const releve = saisie.releve;
      if (!releve) {
        return 'Relevez votre position, ou confirmez sans la partager.';
      }
      return 'indisponible' in releve
        ? { position: { latitude: null, longitude: null, precisionMetres: null, indisponible: releve.indisponible } }
        : { position: { ...releve, indisponible: null } };
    }
    case 'APPEL_DE_CONFIRMATION': {
      if (!saisie.appeleLe || !saisie.joint || !saisie.issue.trim()) {
        return 'Dites quand vous avez appelé, si l’appel a joint quelqu’un, et ce qu’il en ressort.';
      }
      const joint = saisie.joint === 'OUI';
      return { appel: { appeleLe: saisie.appeleLe, joint,
        interlocuteur: joint ? saisie.interlocuteur.trim() || null : null, issue: saisie.issue.trim() } };
    }
    default:
      return null;
  }
}

/**
 * La preuve du mécanisme choisi, saisie dans le formulaire de confirmation (critère 7.6, ADR-0103). La signature se
 * fait sous les yeux de l'usager : récapitulatif lisible, zone de tracé et grandes cibles (44 px), ou nom tapé pour
 * qui ne peut tracer — l'alternative au geste de pointage. La position n'est relevée qu'à la demande, après l'avis.
 */
@Component({
  selector: 'ts-saisie-de-la-preuve',
  changeDetection: ChangeDetectionStrategy.OnPush,
  imports: [FormsModule],
  styles: `
    :host {
      display: grid;
      gap: var(--ts-espace-3);
    }

    .recapitulatif {
      margin: 0;
      padding: var(--ts-espace-3);
      border: 1px solid var(--ts-bordure);
      border-radius: var(--ts-rayon-m);
      background: var(--ts-surface);
      color: var(--ts-texte);
      white-space: pre-wrap;
      overflow-wrap: anywhere;
    }

    .zone {
      display: block;
      width: 100%;
      max-width: 36rem;
      aspect-ratio: 2 / 1;
      border: 2px solid var(--ts-texte-attenue);
      border-radius: var(--ts-rayon-m);
      background: #fff;
      touch-action: none;
      cursor: crosshair;
    }

    .choix {
      display: flex;
      flex-wrap: wrap;
      gap: var(--ts-espace-3);
      margin: 0;
      padding: 0;
      border: 0;
    }

    .choix label {
      display: inline-flex;
      align-items: center;
      gap: var(--ts-espace-2);
      min-height: 44px;
    }

    .choix input {
      width: 24px;
      height: 44px;
      margin: 0;
      flex: none;
    }

    .avis {
      margin: 0;
      color: var(--ts-texte);
    }

    .actions {
      display: flex;
      flex-wrap: wrap;
      gap: var(--ts-espace-2);
    }

    .ts-bouton {
      min-height: 44px;
    }
  `,
  template: `
    @switch (mode()) {
      @case ('SIGNATURE_DE_L_USAGER') {
        <h3>Signature de l’usager</h3>
        <p class="avis">L’usager, ou son représentant, relit ce qu’il confirme puis signe.</p>
        <pre class="recapitulatif" aria-label="Récapitulatif à signer">{{ recapitulatif() }}</pre>
        <fieldset class="choix">
          <legend>Qui signe</legend>
          <label><input type="radio" name="qualite" value="USAGER" [(ngModel)]="saisie().qualite" /> L’usager</label>
          <label><input type="radio" name="qualite" value="REPRESENTANT" [(ngModel)]="saisie().qualite" /> Son représentant</label>
        </fieldset>
        <div class="champ">
          <label for="preuve-signataire">Nom de qui signe</label>
          <input id="preuve-signataire" class="ts-champ__controle" type="text" name="signataire" maxlength="200"
                 autocomplete="off" [(ngModel)]="saisie().signataire" required />
        </div>
        <fieldset class="choix">
          <legend>Façon de signer</legend>
          <label><input type="radio" name="moyen" value="TRACE" [(ngModel)]="saisie().moyen" /> Tracer sa signature</label>
          <label><input type="radio" name="moyen" value="NOM_TAPE" [(ngModel)]="saisie().moyen" /> Taper son nom (sans tracer)</label>
        </fieldset>
        @if (saisie().moyen === 'TRACE') {
          <canvas #zone class="zone" width="600" height="300" role="img"
                  aria-label="Zone de signature : tracez avec le doigt, le stylet ou la souris. Sans pointage, choisissez « Taper son nom »."
                  (pointerdown)="commencer($event)" (pointermove)="prolonger($event)" (pointerup)="terminer()"
                  (pointerleave)="terminer()" (pointercancel)="terminer()"></canvas>
          <p class="avis" role="status">{{ etatDuTrace() }}</p>
          <div class="actions">
            <button type="button" class="ts-bouton" (click)="effacer()">Effacer le tracé</button>
          </div>
        } @else {
          <p class="avis">En confirmant, la personne atteste par son nom tapé ci-dessus, faute de pouvoir tracer.</p>
        }
      }
      @case ('GEOLOCALISATION') {
        <p class="avis" id="avis-position">
          Avis : votre position sera relevée une seule fois, maintenant, et comparée au lieu de la prestation. Seuls le
          constat (dans la zone, hors zone ou indisponible) et la distance arrondie à 50 m ou plus sont conservés; vos
          coordonnées ne le sont jamais. Vous pouvez refuser : le refus est consigné tel quel.
        </p>
        <div class="actions">
          <button type="button" class="ts-bouton" aria-describedby="avis-position" (click)="relever()">Relever ma position</button>
          <button type="button" class="ts-bouton ts-bouton--discret" (click)="refuser()">Confirmer sans partager ma position</button>
        </div>
        <p class="avis" role="status">{{ etatDeLaPosition() }}</p>
      }
      @case ('APPEL_DE_CONFIRMATION') {
        <div class="champ">
          <label for="preuve-appele-le">Appel passé le</label>
          <input id="preuve-appele-le" class="ts-champ__controle" type="datetime-local" name="appeleLe"
                 [(ngModel)]="saisie().appeleLe" required />
        </div>
        <fieldset class="choix">
          <legend>L’appel a-t-il joint quelqu’un?</legend>
          <label><input type="radio" name="joint" value="OUI" [(ngModel)]="saisie().joint" /> Oui</label>
          <label><input type="radio" name="joint" value="NON" [(ngModel)]="saisie().joint" /> Non</label>
        </fieldset>
        @if (saisie().joint === 'OUI') {
          <div class="champ">
            <label for="preuve-interlocuteur">Qui a répondu</label>
            <input id="preuve-interlocuteur" class="ts-champ__controle" type="text" name="interlocuteur" maxlength="100"
                   [(ngModel)]="saisie().interlocuteur" required />
          </div>
        }
        <div class="champ">
          <label for="preuve-issue">Ce qu’il ressort de l’appel</label>
          <textarea id="preuve-issue" class="ts-champ__controle" name="issue" maxlength="500"
                    [(ngModel)]="saisie().issue" required></textarea>
        </div>
      }
    }
  `,
})
export class SaisieDeLaPreuveEncart {
  readonly mode = input.required<Mecanisme | ''>();
  readonly recapitulatif = input('');
  /** La saisie du formulaire parent, complétée en place comme le reste du constat. */
  readonly saisie = input.required<SaisieDeLaPreuve>();
  private readonly localisateur = inject(Localisateur);

  private readonly zone = viewChild<ElementRef<HTMLCanvasElement>>('zone');
  private readonly traits: Point[][] = [];
  private enCours = false;
  protected readonly segments = signal(0);
  protected readonly releve = signal<Releve | null>(null);

  protected readonly etatDuTrace = computed(() => this.segments() >= SEGMENTS_MINIMAUX
    ? 'Signature tracée.' : 'Zone de signature vide ou tracé trop court.');
  protected readonly etatDeLaPosition = computed(() => {
    const releve = this.releve();
    if (!releve) {
      return 'Position non relevée.';
    }
    return 'indisponible' in releve ? LIBELLES_DES_CONSTATS_DE_POSITION[releve.indisponible]
      : `Position relevée (incertitude ${releve.precisionMetres} m); elle sera comparée au lieu à la confirmation.`;
  });

  protected commencer(evenement: PointerEvent): void {
    this.enCours = true;
    (evenement.target as Element).setPointerCapture?.(evenement.pointerId);
    this.traits.push([this.point(evenement)]);
  }

  protected prolonger(evenement: PointerEvent): void {
    if (!this.enCours) {
      return;
    }
    const trait = this.traits[this.traits.length - 1];
    const precedent = trait[trait.length - 1];
    const point = this.point(evenement);
    trait.push(point);
    const contexte = this.zone()?.nativeElement.getContext('2d');
    if (contexte) {
      contexte.lineWidth = 4;
      contexte.lineCap = 'round';
      contexte.strokeStyle = '#1a1a1a';
      contexte.beginPath();
      contexte.moveTo(precedent.x, precedent.y);
      contexte.lineTo(point.x, point.y);
      contexte.stroke();
    }
  }

  protected terminer(): void {
    if (!this.enCours) {
      return;
    }
    this.enCours = false;
    this.publierLeTrace();
  }

  protected effacer(): void {
    this.traits.length = 0;
    const zone = this.zone()?.nativeElement;
    zone?.getContext('2d')?.clearRect(0, 0, zone.width, zone.height);
    this.publierLeTrace();
  }

  protected async relever(): Promise<void> {
    this.enregistrer(await this.localisateur.relever());
  }

  protected refuser(): void {
    this.enregistrer({ indisponible: 'PERMISSION_REFUSEE' });
  }

  private enregistrer(releve: Releve): void {
    this.releve.set(releve);
    this.saisie().releve = releve;
  }

  private publierLeTrace(): void {
    const zone = this.zone()?.nativeElement;
    const trace = cheminDuTrace(this.traits, zone?.width ?? LARGEUR_DU_TRACE, zone?.height ?? HAUTEUR_DU_TRACE);
    this.segments.set(segmentsDuChemin(trace));
    this.saisie().trace = trace;
  }

  /** Le point dans les pixels de la zone, quelle que soit sa taille affichée. */
  private point(evenement: PointerEvent): Point {
    const zone = evenement.target as HTMLCanvasElement;
    const cadre = zone.getBoundingClientRect();
    return {
      x: (evenement.clientX - cadre.left) * (zone.width / Math.max(cadre.width, 1)),
      y: (evenement.clientY - cadre.top) * (zone.height / Math.max(cadre.height, 1)),
    };
  }
}

/** La preuve d'une version, là où les confirmations se consultent (ADR-0103). */
@Component({
  selector: 'ts-preuve-de-la-version',
  changeDetection: ChangeDetectionStrategy.OnPush,
  styles: `
    :host {
      display: block;
    }

    .trace {
      display: block;
      width: 100%;
      max-width: 18rem;
      aspect-ratio: 2 / 1;
      border: 1px solid var(--ts-bordure);
      border-radius: var(--ts-rayon-m);
      background: #fff;
    }

    .recapitulatif {
      margin: 0;
      white-space: pre-wrap;
      overflow-wrap: anywhere;
    }

    summary {
      display: inline-flex;
      align-items: center;
      min-height: 44px;
      cursor: pointer;
    }
  `,
  template: `
    @if (preuve(); as p) {
      @if (p.signature; as s) {
        <p class="detail">Signée par {{ s.signataire }} ({{ s.qualite === 'USAGER' ? 'l’usager' : 'son représentant' }}),
          {{ s.trace ? 'tracé manuscrit' : 'nom tapé' }}.</p>
        @if (s.trace) {
          <svg class="trace" viewBox="0 0 300 150" role="img" [attr.aria-label]="'Tracé de la signature de ' + s.signataire">
            <path [attr.d]="s.trace" fill="none" stroke="#1a1a1a" stroke-width="3" stroke-linecap="round"
                  stroke-linejoin="round" />
          </svg>
        }
        <p class="detail">
          Sceau {{ s.fournisseur }}{{ s.horodate ? ', horodaté par une autorité tierce' : '' }}, le {{ heure(s.scelleLe) }} —
          {{ s.integre ? 'récapitulatif intact' : 'récapitulatif altéré depuis la signature' }}.
        </p>
        <details>
          <summary>Récapitulatif signé</summary>
          <pre class="recapitulatif">{{ s.recapitulatif }}</pre>
        </details>
      }
      @if (p.position; as pos) {
        <p class="detail">
          {{ constats[pos.constat] }}{{ pos.distanceMetres !== null ? ' — environ ' + pos.distanceMetres + ' m' : '' }}
          (tolérance {{ pos.toleranceMetres }} m).
        </p>
      }
      @if (p.appel; as a) {
        <p class="detail">
          Appel du {{ heure(a.appeleLe) }} — {{ a.joint ? 'joint : ' + a.interlocuteur : 'personne n’a répondu' }}.
          {{ a.issue }}
        </p>
      }
    }
  `,
})
export class PreuveDeLaVersion {
  readonly preuve = input<Preuve | null | undefined>(null);
  protected readonly constats = LIBELLES_DES_CONSTATS_DE_POSITION;
  protected readonly heure = heureEnClair;
}
