import { HttpErrorResponse } from '@angular/common/http';
import { ChangeDetectionStrategy, Component, OnInit, computed, inject, signal } from '@angular/core';
import { ActivatedRoute, Router } from '@angular/router';

import { LibellesDeLInterface, libellesDeLEcran } from '../../noyau/libelles';
import { OffreDeFederation, Session } from '../../noyau/session';
import { SortieVersLeFournisseur } from '../../noyau/sortie-vers-le-fournisseur';
import { codeQrDe } from '../mon-compte/code-qr';
import { LIBELLES_ACTIVATION } from './libelles-activation';
import {
  AmorceDuSecondFacteur,
  CompteActive,
  IssueParLIdentiteNumerique,
  LONGUEUR_MINIMALE,
  LienDActivation,
  ServiceActivation,
  issueParLIdentiteNumerique,
  motifDEchec,
} from './service-activation';

type Etape = 'saisie' | 'second-facteur' | 'termine';

/** US-649 : activer en choisissant un mot de passe, ou en liant le compte à l'identité numérique. */
type Voie = 'mot-de-passe' | 'identite-numerique';

/**
 * Activation du compte du portail par l'usager, ou par son proche invité (US-643, ADR-0244).
 *
 * <p>Écran public, comme la connexion : la personne n'a pas encore de compte. Le jeton vient du fragment du lien
 * ({@code #jeton=…}), que le navigateur n'envoie jamais au serveur; il est lu une fois puis effacé de l'adresse.
 *
 * <p>Un seul message pour tout refus : dire lequel du code ou de la date ne concorde pas aiderait qui essaie au
 * hasard. Seule la politique des mots de passe se dit en détail, puisqu'elle ne renseigne sur personne.
 *
 * <p>Le second facteur suit, imposé ou proposé selon l'établissement; l'identifiant attribué vient en dernier,
 * juste avant la connexion où il sert.
 *
 * <p>US-649 (ADR-0264) : là où un établissement offre l'identité numérique, la personne peut l'y lier au lieu de
 * choisir un mot de passe. Elle prouve l'invitation de la même façon, puis s'authentifie chez le fournisseur; le
 * serveur la renvoie ici avec l'issue ({@code ?identite-numerique=…}), un mot et jamais un motif.
 */
@Component({
  selector: 'ts-activation',
  changeDetection: ChangeDetectionStrategy.OnPush,
  template: `
    <main class="page" id="contenu">
      <section class="carte" aria-labelledby="titre-activation">
        <h1 id="titre-activation">{{ titre() }}</h1>

        @if (issue(); as resultat) {
          @if (resultat === 'activee') {
            <p class="explication" role="status">{{ t('ecran.connexion.activation.identite-numerique.activee') }}</p>
          } @else {
            <p class="echec" role="alert">{{ refusDeLIssue() }}</p>
            <p class="explication">{{ t('ecran.connexion.activation.identite-numerique.reprendre') }}</p>
          }
          <button type="button" class="ts-bouton ts-bouton--principal" (click)="allerALaConnexion()">
            {{ t('ecran.connexion.activation.termine.connexion') }}
          </button>
        } @else if (jeton === null) {
          <p class="echec" role="alert">{{ t('ecran.connexion.activation.lien-absent') }}</p>
        } @else if (etape() === 'saisie') {
          <p class="explication">
            {{ t(sansCode ? 'ecran.connexion.activation.introduction-sans-code' : 'ecran.connexion.activation.introduction') }}
          </p>
          <form class="formulaire" (submit)="$event.preventDefault(); envoyer()">
            @if (offres().length > 0) {
              <fieldset class="voies">
                <legend class="criteres__titre">{{ t('ecran.connexion.activation.voie') }}</legend>
                <label class="voie">
                  <input type="radio" name="voie" value="mot-de-passe" [checked]="voie() === 'mot-de-passe'"
                         (change)="voie.set('mot-de-passe')" />
                  {{ t('ecran.connexion.activation.voie.mot-de-passe') }}
                </label>
                <label class="voie">
                  <input type="radio" name="voie" value="identite-numerique" [checked]="voie() === 'identite-numerique'"
                         aria-describedby="activation-voie-aide" (change)="voie.set('identite-numerique')" />
                  {{ t('ecran.connexion.activation.voie.identite-numerique') }}
                </label>
                <p class="ts-champ__aide" id="activation-voie-aide">{{ t('ecran.connexion.activation.voie.identite-numerique.aide') }}</p>
              </fieldset>
            }

            @if (!sansCode) {
            <div class="ts-champ">
              <label class="ts-champ__intitule" for="activation-code">{{ t('ecran.connexion.activation.code-de-remise') }}</label>
              <input id="activation-code" name="code" class="ts-champ__controle" maxlength="32" autocomplete="off"
                     autocapitalize="characters" spellcheck="false" aria-describedby="activation-code-aide"
                     [value]="code()" (input)="code.set(valeur($event))" />
              <p class="ts-champ__aide" id="activation-code-aide">{{ t('ecran.connexion.activation.code-de-remise.aide') }}</p>
            </div>
            }

            <div class="ts-champ">
              <label class="ts-champ__intitule" for="activation-naissance">{{ t('ecran.connexion.activation.date-de-naissance') }}</label>
              <input id="activation-naissance" name="dateDeNaissance" type="date" class="ts-champ__controle"
                     autocomplete="off" aria-describedby="activation-naissance-aide"
                     [value]="dateDeNaissance()" (input)="dateDeNaissance.set(valeur($event))" />
              <p class="ts-champ__aide" id="activation-naissance-aide">{{ t('ecran.connexion.activation.date-de-naissance.aide') }}</p>
            </div>

            @if (voie() === 'mot-de-passe') {
            <div class="ts-champ">
              <label class="ts-champ__intitule" for="activation-mot-de-passe">{{ t('ecran.connexion.activation.mot-de-passe') }}</label>
              <input id="activation-mot-de-passe" name="motDePasse" type="password" class="ts-champ__controle"
                     autocomplete="new-password" aria-describedby="activation-criteres"
                     [value]="motDePasse()" (input)="motDePasse.set(valeur($event))" />
            </div>

            <div class="ts-champ">
              <label class="ts-champ__intitule" for="activation-confirmation">{{ t('ecran.connexion.activation.confirmation') }}</label>
              <input id="activation-confirmation" name="confirmation" type="password" class="ts-champ__controle"
                     autocomplete="new-password" aria-describedby="activation-criteres"
                     [value]="confirmation()" (input)="confirmation.set(valeur($event))" />
            </div>

            <!-- Chaque critère se dit en toutes lettres, « Fait » ou « À faire » : jamais par la seule couleur. -->
            <div class="criteres" id="activation-criteres">
              <h2 class="criteres__titre">{{ t('ecran.connexion.activation.criteres') }}</h2>
              <ul>
                <li [class.critere--fait]="assezLong()">
                  <strong>{{ t(assezLong() ? 'ecran.connexion.activation.critere.fait' : 'ecran.connexion.activation.critere.a-faire') }}</strong>
                  {{ t('ecran.connexion.activation.critere.longueur', { minimum: minimum, saisis: motDePasse().length }) }}
                </li>
                <li [class.critere--fait]="concordant()">
                  <strong>{{ t(concordant() ? 'ecran.connexion.activation.critere.fait' : 'ecran.connexion.activation.critere.a-faire') }}</strong>
                  {{ t('ecran.connexion.activation.critere.concordance') }}
                </li>
              </ul>
              <p class="ts-champ__aide">{{ t('ecran.connexion.activation.criteres.etablissement') }}</p>
            </div>
            }

            @if (echec()) {
              <p class="echec" role="alert">{{ echec() }}</p>
            }

            @if (voie() === 'mot-de-passe') {
              <button type="submit" class="ts-bouton ts-bouton--principal" [disabled]="enCours() || !complet()">
                {{ t(enCours() ? 'ecran.connexion.activation.activation-en-cours' : 'ecran.connexion.activation.activer') }}
              </button>
            } @else {
              <button type="submit" class="ts-bouton ts-bouton--principal" [disabled]="enCours() || !preuveComplete()">
                {{ t(enCours() ? 'ecran.connexion.activation.activation-en-cours' : 'ecran.connexion.activation.activer-avec-l-identite-numerique') }}
              </button>
            }
          </form>
        } @else if (etape() === 'second-facteur') {
          <p class="explication">
            {{ t(impose() ? 'ecran.connexion.activation.second-facteur.impose' : 'ecran.connexion.activation.second-facteur.propose') }}
          </p>

          @if (codesDeSecours(); as codes) {
            <h2>{{ t('ecran.connexion.activation.codes-de-secours') }}</h2>
            <p class="explication">{{ t('ecran.connexion.activation.codes-de-secours.aide') }}</p>
            <ul class="codes">
              @for (secours of codes; track secours) {
                <li><code>{{ secours }}</code></li>
              }
            </ul>
            <button type="button" class="ts-bouton ts-bouton--principal" (click)="etape.set('termine')">
              {{ t('ecran.connexion.activation.codes-de-secours.notes') }}
            </button>
          } @else if (amorce(); as secret) {
            <p>{{ t('ecran.connexion.activation.second-facteur.scanner') }}</p>
            @if (imageQr()) {
              <img class="qr" [src]="imageQr()" width="220" height="220"
                   [attr.alt]="t('ecran.connexion.activation.second-facteur.image')" />
            }
            <p class="cle">{{ t('ecran.connexion.activation.second-facteur.cle') }} <code>{{ secret.secret }}</code></p>
            <form class="formulaire" (submit)="$event.preventDefault(); confirmer()">
              <div class="ts-champ">
                <label class="ts-champ__intitule" for="activation-totp">{{ t('ecran.connexion.activation.second-facteur.code') }}</label>
                <input id="activation-totp" name="totp" class="ts-champ__controle" inputmode="numeric"
                       autocomplete="one-time-code" maxlength="6" [value]="codeTotp()" (input)="codeTotp.set(valeur($event))" />
              </div>
              @if (echec()) {
                <p class="echec" role="alert">{{ echec() }}</p>
              }
              <button type="submit" class="ts-bouton ts-bouton--principal" [disabled]="enCours() || codeTotp().trim().length === 0">
                {{ t('ecran.connexion.activation.second-facteur.confirmer') }}
              </button>
            </form>
          } @else {
            @if (echec()) {
              <p class="echec" role="alert">{{ echec() }}</p>
            }
            <div class="actions">
              <button type="button" class="ts-bouton ts-bouton--principal" [disabled]="enCours()" (click)="amorcer()">
                {{ t('ecran.connexion.activation.second-facteur.commencer') }}
              </button>
              @if (!impose()) {
                <button type="button" class="ts-bouton" (click)="etape.set('termine')">
                  {{ t('ecran.connexion.activation.second-facteur.plus-tard') }}
                </button>
              }
            </div>
          }
        } @else {
          <p class="identifiant">
            {{ t('ecran.connexion.activation.termine.identifiant') }} <strong><code>{{ compte()?.identifiant }}</code></strong>
          </p>
          <p class="explication">{{ t('ecran.connexion.activation.termine.aide') }}</p>
          <button type="button" class="ts-bouton ts-bouton--principal" (click)="allerALaConnexion()">
            {{ t('ecran.connexion.activation.termine.connexion') }}
          </button>
        }
      </section>
    </main>
  `,
  styles: `
    .page {
      display: flex;
      justify-content: center;
      padding: var(--ts-espace-5);
      background: var(--ts-fond);
    }

    .carte {
      display: flex;
      flex-direction: column;
      gap: var(--ts-espace-4);
      width: 100%;
      max-width: 40rem;
      padding: var(--ts-espace-6);
      background: var(--ts-surface);
      border: 1px solid var(--ts-bordure);
      border-radius: var(--ts-rayon-m);
    }

    /* Fenêtre compacte (ADR-0195) : la coquille borde déjà le contenu, sans carte ni double marge. */
    @media (max-width: 37.4999rem) {
      .page {
        padding: 0;
      }

      .carte {
        padding: 0;
        background: none;
        border: none;
      }
    }

    h1,
    h2,
    p {
      margin: 0;
    }

    h1 {
      font-size: var(--ts-taille-l);
    }

    h2 {
      font-size: var(--ts-taille-m);
    }

    .explication {
      color: var(--ts-texte-attenue);
      max-width: 65ch;
    }

    .formulaire {
      display: flex;
      flex-direction: column;
      gap: var(--ts-espace-4);
    }

    /* Cibles confortables : cet écran est le premier que voit un usager âgé (WCAG 2.5.8, portée à 44 px). */
    .ts-champ__controle,
    .ts-bouton {
      min-height: 44px;
    }

    .voies {
      display: flex;
      flex-direction: column;
      gap: var(--ts-espace-2);
      margin: 0;
      padding: var(--ts-espace-3);
      border: 1px solid var(--ts-bordure);
      border-radius: var(--ts-rayon-m);
    }

    /* Toute la ligne est cliquable, portée à 44 px : l'écran est souvent le premier d'un usager âgé (WCAG 2.5.8). */
    .voie {
      display: flex;
      align-items: center;
      gap: var(--ts-espace-2);
      min-height: 44px;
      cursor: pointer;
    }

    .voie input {
      width: 2.75rem;
      height: 2.75rem;
      flex: none;
      margin: 0;
    }

    .criteres ul {
      margin: var(--ts-espace-2) 0;
      padding-left: var(--ts-espace-5);
      display: grid;
      gap: var(--ts-espace-1);
    }

    .criteres__titre {
      font-size: var(--ts-taille-s);
    }

    .critere--fait {
      color: var(--ts-succes);
    }

    .echec {
      padding: var(--ts-espace-3);
      color: var(--ts-critique);
      background: var(--ts-critique-fond);
      border-radius: var(--ts-rayon-m);
    }

    .actions {
      display: flex;
      flex-wrap: wrap;
      gap: var(--ts-espace-3);
    }

    .qr {
      align-self: flex-start;
      max-width: 100%;
      height: auto;
      background: #ffffff;
    }

    code {
      font-family: var(--ts-police-chiffres);
      overflow-wrap: anywhere;
    }

    .codes {
      display: grid;
      grid-template-columns: repeat(auto-fill, minmax(8rem, 1fr));
      gap: var(--ts-espace-2);
      margin: 0;
      padding: 0;
      list-style: none;
    }

    .identifiant code {
      font-size: var(--ts-taille-l);
    }
  `,
})
export class Activation implements OnInit {
  protected readonly t = libellesDeLEcran(LIBELLES_ACTIVATION);
  private readonly libelles = inject(LibellesDeLInterface);
  private readonly service = inject(ServiceActivation);
  private readonly routeur = inject(Router);
  private readonly lien = inject(LienDActivation);
  private readonly session = inject(Session);
  private readonly sortie = inject(SortieVersLeFournisseur);
  /** L'issue d'un retour du fournisseur d'identité numérique, lue avant le jeton : ce retour n'en a pas. */
  protected readonly issue = signal<IssueParLIdentiteNumerique | null>(
    issueParLIdentiteNumerique(inject(ActivatedRoute).snapshot.queryParamMap.get('identite-numerique')),
  );
  protected readonly jeton = this.lien.prendreLeJeton();
  /** US-650 : un lien venu d'une demande de l'usager n'a pas de code de remise; le second facteur le remplace. */
  protected readonly sansCode = this.lien.sansCode === true;
  protected readonly minimum = LONGUEUR_MINIMALE;

  protected readonly etape = signal<Etape>('saisie');
  protected readonly voie = signal<Voie>('mot-de-passe');
  protected readonly offres = signal<readonly OffreDeFederation[]>([]);
  protected readonly code = signal('');
  protected readonly dateDeNaissance = signal('');
  protected readonly motDePasse = signal('');
  protected readonly confirmation = signal('');
  protected readonly codeTotp = signal('');
  protected readonly enCours = signal(false);
  protected readonly echec = signal<string | null>(null);
  protected readonly compte = signal<CompteActive | null>(null);
  protected readonly amorce = signal<AmorceDuSecondFacteur | null>(null);
  protected readonly imageQr = signal<string | null>(null);
  protected readonly codesDeSecours = signal<readonly string[] | null>(null);

  protected readonly assezLong = computed(() => this.motDePasse().length >= LONGUEUR_MINIMALE);
  protected readonly concordant = computed(() => this.motDePasse().length > 0 && this.motDePasse() === this.confirmation());
  protected readonly complet = computed(
    () => (this.sansCode || this.code().trim().length > 0) && this.dateDeNaissance().length > 0 && this.assezLong() && this.concordant(),
  );
  protected readonly refusDeLIssue = computed(() => {
    switch (this.issue()) {
      case 'garantie-insuffisante':
        return this.t('ecran.connexion.activation.identite-numerique.garantie-insuffisante');
      case 'deja-liee':
        return this.t('ecran.connexion.activation.identite-numerique.deja-liee');
      case 'non-offerte':
        return this.t('ecran.connexion.activation.identite-numerique.non-offerte');
      default:
        return this.t('ecran.connexion.activation.identite-numerique.refus');
    }
  });
  protected readonly preuveComplete = computed(
    () => (this.sansCode || this.code().trim().length > 0) && this.dateDeNaissance().length > 0,
  );
  protected readonly impose = computed(() => this.compte()?.secondFacteur === 'IMPOSE');
  protected readonly titre = computed(() => {
    const etape = this.issue() === 'activee' ? 'termine' : this.etape();
    if (etape === 'second-facteur') return this.t('ecran.connexion.activation.second-facteur.titre');
    return this.t(etape === 'termine' ? 'ecran.connexion.activation.termine.titre' : 'ecran.connexion.activation.titre');
  });

  async ngOnInit(): Promise<void> {
    void this.libelles.chargerAvantConnexion();
    if (this.issue() === null && this.jeton !== null) {
      this.offres.set(await this.session.offresDIdentiteNumerique());
    }
  }

  protected async envoyer(): Promise<void> {
    await (this.voie() === 'identite-numerique' ? this.activerParLIdentiteNumerique() : this.activer());
  }

  /** La preuve d'abord, au serveur; puis le fournisseur, en navigation de page entière (ADR-0025). */
  protected async activerParLIdentiteNumerique(): Promise<void> {
    await this.tenter(async () => {
      this.sortie.vers(await this.service.partirParLIdentiteNumerique({
        jeton: this.jeton ?? '',
        code: this.sansCode ? '' : this.code().trim(),
        dateDeNaissance: this.dateDeNaissance(),
      }));
    }, (erreur) => this.messageDActivationParLIdentiteNumerique(erreur));
  }

  protected valeur(evenement: Event): string {
    return (evenement.target as HTMLInputElement).value;
  }

  protected async activer(): Promise<void> {
    await this.tenter(async () => {
      const compte = await this.service.activer({
        jeton: this.jeton ?? '',
        code: this.sansCode ? '' : this.code().trim(),
        dateDeNaissance: this.dateDeNaissance(),
        motDePasse: this.motDePasse(),
      });
      // Les secrets saisis n'ont plus rien à faire en mémoire une fois le compte ouvert.
      this.motDePasse.set('');
      this.confirmation.set('');
      this.compte.set(compte);
      this.etape.set(compte.secondFacteur === 'INSCRIT' ? 'termine' : 'second-facteur');
    }, (erreur) => this.messageDActivation(erreur));
  }

  protected async amorcer(): Promise<void> {
    await this.tenter(async () => {
      const amorce = await this.service.amorcerLeSecondFacteur();
      this.amorce.set(amorce);
      this.imageQr.set(await codeQrDe(amorce.adresseOtpauth));
    }, (erreur) => this.messageDuSecondFacteur(erreur));
  }

  protected async confirmer(): Promise<void> {
    await this.tenter(async () => {
      this.codesDeSecours.set(await this.service.confirmerLeSecondFacteur(this.codeTotp().trim()));
      this.amorce.set(null);
      this.imageQr.set(null);
    }, (erreur) => this.messageDuSecondFacteur(erreur));
  }

  protected allerALaConnexion(): void {
    void this.routeur.navigate(['/connexion']);
  }

  private async tenter(geste: () => Promise<void>, message: (erreur: unknown) => string): Promise<void> {
    this.enCours.set(true);
    this.echec.set(null);
    try {
      await geste();
    } catch (erreur) {
      this.echec.set(message(erreur));
    } finally {
      this.enCours.set(false);
    }
  }

  private messageDActivation(erreur: unknown): string {
    switch (motifDEchec(erreur)) {
      case 'politique':
        return (erreur as HttpErrorResponse).error.detail;
      case 'trop-d-essais':
        return this.t('ecran.connexion.activation.trop-d-essais');
      case 'injoignable':
        return this.t('ecran.connexion.activation.injoignable');
      default:
        return this.t('ecran.connexion.activation.refus');
    }
  }

  /** L'établissement de l'invitation n'offre pas l'identité numérique (422) : le mot de passe reste la voie. */
  private messageDActivationParLIdentiteNumerique(erreur: unknown): string {
    if (erreur instanceof HttpErrorResponse && erreur.status === 422) {
      return this.t('ecran.connexion.activation.identite-numerique.non-offerte');
    }
    return this.messageDActivation(erreur);
  }

  /** Session d'activation échue (403) : le compte est ouvert, la connexion reste la voie. */
  private messageDuSecondFacteur(erreur: unknown): string {
    const motif = motifDEchec(erreur);
    if (motif === 'trop-d-essais' || motif === 'injoignable') {
      return this.messageDActivation(erreur);
    }
    if (erreur instanceof HttpErrorResponse && erreur.status === 403) {
      return this.t('ecran.connexion.activation.second-facteur.session-close');
    }
    return this.t('ecran.connexion.activation.second-facteur.code-refuse');
  }
}
