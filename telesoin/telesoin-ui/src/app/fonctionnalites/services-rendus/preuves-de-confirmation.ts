import {
  ChangeDetectionStrategy,
  Component,
  ElementRef,
  computed,
  inject,
  input,
  signal,
  viewChild,
} from '@angular/core';
import { DOCUMENT } from '@angular/common';
import { FormsModule } from '@angular/forms';

import { Localisateur, Releve } from './localisateur';
import {
  CommandePreuve,
  LIBELLES_DES_CONSTATS_DE_POSITION,
  Mecanisme,
  OffreDeSignatureSurPlace,
  Preuve,
} from './service-services-rendus';
import { LIBELLES_SIGNATURE_SUR_PLACE } from './libelles-signature-sur-place';
import { libellesDeLEcran, Traduction, livre } from '../../noyau/libelles';
import { instantEnClair } from '../../partage/dates';
import { LIBELLES_DE_LA_VERIFICATION, fournisseurEnClair } from '../../partage/libelles-de-la-verification';
import { LIBELLES_PREUVES_DE_CONFIRMATION } from './libelles-preuves-de-confirmation';
import { LIBELLES_SERVICE_SERVICES_RENDUS } from './libelles-service-services-rendus';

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

/**
 * Vrai sur un appareil dont le pointeur principal est le doigt ou le stylet (`pointer: coarse`) — téléphone,
 * tablette —, comme le pavé de VinaSign (VS-051) : le pavé s'y ouvre en grand, prêt à tracer (US-626, ADR-0262).
 */
export function pointeurTactile(fenetre: Pick<Window, 'matchMedia'> | null | undefined): boolean {
  return fenetre?.matchMedia?.('(pointer: coarse)').matches === true;
}

/** L'épaisseur du trait, plus forte au doigt qu'à la souris : le tracé reste lisible sur un grand pavé. */
export const EPAISSEUR_DU_TRAIT = { souris: 4, doigt: 6 } as const;

/** Ce que la personne a saisi de la preuve, tel que l'écran le tient. */
export interface SaisieDeLaPreuve {
  signataire: string;
  qualite: 'USAGER' | 'REPRESENTANT';
  moyen: 'TRACE' | 'NOM_TAPE' | 'SUR_PLACE';
  trace: string;
  /** L'enveloppe du fournisseur, une fois la personne signée sur place dans sa session (ADR-0209). */
  enveloppe: string;
  releve: Releve | null;
  appeleLe: string;
  joint: 'OUI' | 'NON' | '';
  interlocuteur: string;
  issue: string;
}

export function saisieDeLaPreuveVide(): SaisieDeLaPreuve {
  return { signataire: '', qualite: 'USAGER', moyen: 'TRACE', trace: '', enveloppe: '', releve: null, appeleLe: '',
    joint: '', interlocuteur: '', issue: '' };
}

/** La preuve à envoyer pour ce mécanisme, ou ce qu'il manque pour la composer. */
export function preuveDepuis(mode: Mecanisme | '', saisie: SaisieDeLaPreuve, traduire: Traduction<keyof typeof LIBELLES_PREUVES_DE_CONFIRMATION> = livre(LIBELLES_PREUVES_DE_CONFIRMATION)): CommandePreuve | null | string {
  switch (mode) {
    case 'SIGNATURE_DE_L_USAGER': {
      if (!saisie.signataire.trim()) {
        return traduire('ecran.preuves-de-confirmation.ecrivez-le-nom-de-qui-signe');
      }
      if (saisie.moyen === 'TRACE' && segmentsDuChemin(saisie.trace) < SEGMENTS_MINIMAUX) {
        return traduire('ecran.preuves-de-confirmation.faites-tracer-la-signature-dans-la-zone');
      }
      if (saisie.moyen === 'SUR_PLACE') {
        return { signature: { signataire: saisie.signataire.trim(), qualite: saisie.qualite, trace: null,
          enveloppe: saisie.enveloppe || null } };
      }
      return { signature: { signataire: saisie.signataire.trim(), qualite: saisie.qualite,
        trace: saisie.moyen === 'TRACE' ? saisie.trace : null } };
    }
    case 'GEOLOCALISATION': {
      const releve = saisie.releve;
      if (!releve) {
        return traduire('ecran.preuves-de-confirmation.relevez-votre-position-ou-confirmez');
      }
      return 'indisponible' in releve
        ? { position: { latitude: null, longitude: null, precisionMetres: null, indisponible: releve.indisponible } }
        : { position: { ...releve, indisponible: null } };
    }
    case 'APPEL_DE_CONFIRMATION': {
      if (!saisie.appeleLe || !saisie.joint || !saisie.issue.trim()) {
        return traduire('ecran.preuves-de-confirmation.dites-quand-vous-avez-appele-si-l-appel');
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

    /* Au doigt : toute la largeur, pour signer comme sur papier (US-626). */
    .zone--tactile {
      max-width: none;
      min-height: 10rem;
    }

    .paysage {
      display: none;
    }

    @media (orientation: portrait) and (max-width: 40rem) {
      .paysage {
        display: block;
      }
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
        <h3>{{ t('ecran.preuves-de-confirmation.signature-de-l-usager') }}</h3>
        <p class="avis">{{ t('ecran.preuves-de-confirmation.l-usager-ou-son-representant-relit-ce-qu-il') }}</p>
        <pre class="recapitulatif" [attr.aria-label]="t('ecran.preuves-de-confirmation.recapitulatif-a-signer')">{{ recapitulatif() }}</pre>
        <fieldset class="choix">
          <legend>{{ t('ecran.preuves-de-confirmation.qui-signe') }}</legend>
          <label><input type="radio" name="qualite" value="USAGER" [(ngModel)]="saisie().qualite" /> {{ t('ecran.preuves-de-confirmation.l-usager') }}</label>
          <label><input type="radio" name="qualite" value="REPRESENTANT" [(ngModel)]="saisie().qualite" /> {{ t('ecran.preuves-de-confirmation.son-representant') }}</label>
        </fieldset>
        <div class="champ">
          <label for="preuve-signataire">{{ t('ecran.preuves-de-confirmation.nom-de-qui-signe') }}</label>
          <input id="preuve-signataire" class="ts-champ__controle" type="text" name="signataire" maxlength="200"
                 autocomplete="off" [(ngModel)]="saisie().signataire" required />
        </div>
        <fieldset class="choix">
          <legend>{{ t('ecran.preuves-de-confirmation.facon-de-signer') }}</legend>
          <label><input type="radio" name="moyen" value="TRACE" [(ngModel)]="saisie().moyen" /> {{ t('ecran.preuves-de-confirmation.tracer-sa-signature') }}</label>
          <label><input type="radio" name="moyen" value="NOM_TAPE" [(ngModel)]="saisie().moyen" /> {{ t('ecran.preuves-de-confirmation.taper-son-nom-sans-tracer') }}</label>
          @if (offreSurPlace()) {
            <label><input type="radio" name="moyen" value="SUR_PLACE" [(ngModel)]="saisie().moyen" /> {{ s('ecran.signature-sur-place.moyen') }}</label>
          }
        </fieldset>
        @if (saisie().moyen === 'SUR_PLACE') {
          <p class="avis">{{ s('ecran.signature-sur-place.avis') }}</p>
          @if (saisie().qualite === 'REPRESENTANT') {
            <p class="avis">{{ s('ecran.signature-sur-place.au-nom-de', { usager: usager() }) }}</p>
          }
        } @else if (saisie().moyen === 'TRACE') {
          @if (tactile) {
            <p class="avis paysage">{{ t('ecran.preuves-de-confirmation.tournez-l-appareil-a-l-horizontale') }}</p>
          }
          <canvas #zone class="zone" [class.zone--tactile]="tactile" width="600" height="300" role="img"
                  [attr.aria-label]="t('ecran.preuves-de-confirmation.zone-de-signature-tracez-avec-le-doigt')"
                  (pointerdown)="commencer($event)" (pointermove)="prolonger($event)" (pointerup)="terminer()"
                  (pointerleave)="terminer()" (pointercancel)="terminer()"></canvas>
          <p class="avis" role="status">{{ etatDuTrace() }}</p>
          <div class="actions">
            <button type="button" class="ts-bouton" (click)="effacer()">{{ t('ecran.preuves-de-confirmation.effacer-le-trace') }}</button>
          </div>
        } @else {
          <p class="avis">{{ t('ecran.preuves-de-confirmation.en-confirmant-la-personne-atteste-par-son-nom') }}</p>
        }
      }
      @case ('GEOLOCALISATION') {
        <p class="avis" id="avis-position">
          {{ t('ecran.preuves-de-confirmation.avis-votre-position-sera-relevee-une-seule') }}
        </p>
        <div class="actions">
          <button type="button" class="ts-bouton" aria-describedby="avis-position" (click)="relever()">{{ t('ecran.preuves-de-confirmation.relever-ma-position') }}</button>
          <button type="button" class="ts-bouton ts-bouton--discret" (click)="refuser()">{{ t('ecran.preuves-de-confirmation.confirmer-sans-partager-ma-position') }}</button>
        </div>
        <p class="avis" role="status">{{ etatDeLaPosition() }}</p>
      }
      @case ('APPEL_DE_CONFIRMATION') {
        <div class="champ">
          <label for="preuve-appele-le">{{ t('ecran.preuves-de-confirmation.appel-passe') }}</label>
          <input id="preuve-appele-le" class="ts-champ__controle" type="datetime-local" name="appeleLe"
                 [(ngModel)]="saisie().appeleLe" required />
        </div>
        <fieldset class="choix">
          <legend>{{ t('ecran.preuves-de-confirmation.l-appel-a-t-il-joint-quelqu') }}</legend>
          <label><input type="radio" name="joint" value="OUI" [(ngModel)]="saisie().joint" /> {{ t('ecran.preuves-de-confirmation.oui') }}</label>
          <label><input type="radio" name="joint" value="NON" [(ngModel)]="saisie().joint" /> {{ t('ecran.preuves-de-confirmation.non') }}</label>
        </fieldset>
        @if (saisie().joint === 'OUI') {
          <div class="champ">
            <label for="preuve-interlocuteur">{{ t('ecran.preuves-de-confirmation.qui-a-repondu') }}</label>
            <input id="preuve-interlocuteur" class="ts-champ__controle" type="text" name="interlocuteur" maxlength="100"
                   [(ngModel)]="saisie().interlocuteur" required />
          </div>
        }
        <div class="champ">
          <label for="preuve-issue">{{ t('ecran.preuves-de-confirmation.ce-qu-il-ressort-de-l-appel') }}</label>
          <textarea id="preuve-issue" class="ts-champ__controle" name="issue" maxlength="500"
                    [(ngModel)]="saisie().issue" required></textarea>
        </div>
      }
    }
  `,
})
export class SaisieDeLaPreuveEncart {
  protected readonly t = libellesDeLEcran({ ...LIBELLES_PREUVES_DE_CONFIRMATION, ...LIBELLES_SERVICE_SERVICES_RENDUS });
  protected readonly s = libellesDeLEcran(LIBELLES_SIGNATURE_SUR_PLACE);
  readonly mode = input.required<Mecanisme | ''>();
  /** La signature sur place que l'établissement offre (ADR-0209) : une façon de signer de plus. */
  readonly offreSurPlace = input<OffreDeSignatureSurPlace | null | undefined>(null);
  /** L'usager de l'occurrence, au nom de qui signe son représentant légal. */
  readonly usager = input('');
  readonly recapitulatif = input('');
  /** La saisie du formulaire parent, complétée en place comme le reste du constat. */
  readonly saisie = input.required<SaisieDeLaPreuve>();
  private readonly localisateur = inject(Localisateur);
  /** Le pavé au doigt ou au stylet (`pointer: coarse`) : en grand, trait épais; à la souris, les deux façons restent offertes. */
  protected readonly tactile = pointeurTactile(inject(DOCUMENT).defaultView);

  private readonly zone = viewChild<ElementRef<HTMLCanvasElement>>('zone');
  private readonly traits: Point[][] = [];
  private enCours = false;
  protected readonly segments = signal(0);
  protected readonly releve = signal<Releve | null>(null);

  protected readonly etatDuTrace = computed(() => this.t(this.segments() >= SEGMENTS_MINIMAUX ? 'ecran.preuves-de-confirmation.signature-tracee' : 'ecran.preuves-de-confirmation.zone-de-signature-vide-ou-trace-trop-court'));
  protected readonly etatDeLaPosition = computed(() => {
    const releve = this.releve();
    if (!releve) {
      return this.t('ecran.preuves-de-confirmation.position-non-relevee');
    }
    return 'indisponible' in releve ? LIBELLES_DES_CONSTATS_DE_POSITION(this.t)[releve.indisponible]
      : this.t('ecran.preuves-de-confirmation.position-relevee-incertitude-m-elle-sera', { precisionMetres: releve.precisionMetres });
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
      contexte.lineWidth = this.tactile ? EPAISSEUR_DU_TRAIT.doigt : EPAISSEUR_DU_TRAIT.souris;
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
        <p class="detail">{{ t(s.qualite === 'USAGER' ? 'ecran.preuves-de-confirmation.signee-par-l-usager' : 'ecran.preuves-de-confirmation.signee-par-son-representant', { signataire: s.signataire, trace: s.trace ? t('ecran.preuves-de-confirmation.trace-manuscrit') : s.enveloppe ? l('ecran.signature-sur-place.moyen-de-la-preuve') : t('ecran.preuves-de-confirmation.nom-tape') }) }}</p>
        @if (s.trace) {
          <svg class="trace" viewBox="0 0 300 150" role="img" [attr.aria-label]="t('ecran.preuves-de-confirmation.trace-de-la-signature', { signataire: s.signataire })">
            <path [attr.d]="s.trace" fill="none" stroke="#1a1a1a" stroke-width="3" stroke-linecap="round"
                  stroke-linejoin="round" />
          </svg>
        }
        <p class="detail">
          {{ t(s.horodate ? 'ecran.preuves-de-confirmation.sceau-horodate-par-une-autorite-tierce' : 'ecran.preuves-de-confirmation.sceau', { fournisseur: fournisseur(s.fournisseur), heure: instant(s.scelleLe), integre: s.integre ? t('ecran.preuves-de-confirmation.recapitulatif-intact') : t('ecran.preuves-de-confirmation.recapitulatif-altere-depuis-la-signature') }) }}
        </p>
        @if (s.enveloppe) {
          <p class="detail">{{ l('ecran.signature-sur-place.preuve', { enveloppe: s.enveloppe }) }}</p>
        }
        <details>
          <summary>{{ t('ecran.preuves-de-confirmation.recapitulatif-signe') }}</summary>
          <pre class="recapitulatif">{{ s.recapitulatif }}</pre>
        </details>
      }
      @if (p.position; as pos) {
        <p class="detail">
          {{ t('ecran.preuves-de-confirmation.tolerance-m', { constat: constats[pos.constat], distanceMetres: (pos.distanceMetres ?? null) !== null ? (' ' + t('ecran.preuves-de-confirmation.environ-m', { distanceMetres: pos.distanceMetres })) : '', toleranceMetres: pos.toleranceMetres }) }}
        </p>
      }
      @if (p.appel; as a) {
        <p class="detail">
          {{ t('ecran.preuves-de-confirmation.appel', { heure: instant(a.appeleLe), interlocuteur: a.joint ? t('ecran.preuves-de-confirmation.joint', { interlocuteur: a.interlocuteur }) : t('ecran.preuves-de-confirmation.personne-n-a-repondu'), issue: a.issue }) }}
        </p>
      }
    }
  `,
})
export class PreuveDeLaVersion {
  protected readonly t = libellesDeLEcran({ ...LIBELLES_PREUVES_DE_CONFIRMATION, ...LIBELLES_SERVICE_SERVICES_RENDUS });
  protected readonly l = libellesDeLEcran(LIBELLES_SIGNATURE_SUR_PLACE);
  readonly preuve = input<Preuve | null | undefined>(null);
  protected readonly constats = LIBELLES_DES_CONSTATS_DE_POSITION(this.t);
  protected readonly instant = instantEnClair;
  private readonly verification = libellesDeLEcran(LIBELLES_DE_LA_VERIFICATION);
  protected readonly fournisseur = (code: string): string => fournisseurEnClair(code, (cle) => this.verification(cle));
}
