import { HttpErrorResponse } from '@angular/common/http';
import { ChangeDetectionStrategy, Component, OnDestroy, OnInit, inject, signal } from '@angular/core';
import { ActivatedRoute, Router, RouterLink } from '@angular/router';

import { FormsModule } from '@angular/forms';

import { Notifications } from '../../noyau/notifications';
import { CLE_RETOUR_APRES_REAUTHENTIFICATION } from '../../noyau/reauthentification';
import { OffreDeFederation, Session } from '../../noyau/session';
import { SortieVersLeFournisseur } from '../../noyau/sortie-vers-le-fournisseur';
import { CompteDeDemonstration, COMPTES_DE_DEMONSTRATION, METIERS } from './comptes-de-demonstration';
import { LibellesDeLInterface, Traduction, libellesDeLEcran } from '../../noyau/libelles';
import { AnnonceDuRefus } from '../../noyau/annonce-du-refus';
import { LIBELLES_CONNEXION } from './libelles-connexion';

/**
 * Connexion à l'application.
 *
 * <p>Un identifiant, un mot de passe, et une session que le serveur tient. Elle remplace un choix
 * de profil sans mot de passe — mécanisme d'essai qui, au-delà de l'absence d'authentification,
 * laissait l'appelant <strong>déclarer son établissement</strong> : le cloisonnement était
 * rigoureux en base et ouvert à la porte.
 *
 * <p>Rien de ce qui identifie l'utilisateur ne reste dans le navigateur : le témoin de session est
 * {@code HttpOnly}, et l'établissement comme les rôles viennent du compte, jamais de la page.
 *
 * <p>Les comptes de démonstration sont affichés, mot de passe compris. Ce n'est pas un oubli : ils
 * n'existent que dans le jeu de démonstration, et un environnement d'évaluation dont personne ne
 * connaît les identifiants ne s'évalue pas. Ils disparaissent avec le jeu.
 */
@Component({
  selector: 'ts-connexion',
  changeDetection: ChangeDetectionStrategy.OnPush,
  imports: [FormsModule, AnnonceDuRefus, RouterLink],
  template: `
    <main class="page" id="contenu">
      <section class="carte">
        <header class="entete">
          <div class="marque" aria-hidden="true">{{ t('ecran.connexion.vt') }}</div>
          <div class="entete__titre">
            <h1>{{ t('ecran.connexion.vina-telesoin') }}</h1>
            <p class="sous-titre">{{ t('ecran.connexion.soins-virtuels-et-telesurveillance-en-soutien') }}</p>
          </div>
        </header>

        @if (attendLeSecondFacteur()) {
          <!--
            La seconde étape *remplace* la première, elle ne s'y ajoute pas.
            Laisser le mot de passe à l'écran inviterait à le ressaisir devant un formulaire qui ne
            l'attend plus, et à conclure à une panne quand rien ne se passe.
          -->
          <form class="formulaire" (ngSubmit)="acheverLaConnexion()">
            <p class="explication">
              {{ t('ecran.connexion.votre-compte-est-protege-par-un-second-facteur') }}
            </p>

            <div class="ts-champ">
              <label class="ts-champ__intitule" for="code">
                {{ t(parCodeDeSecours() ? 'ecran.connexion.code-de-secours' : 'ecran.connexion.code-a-six-chiffres') }}
              </label>
              <input
                id="code"
                name="code"
                class="ts-champ__controle"
                autocomplete="one-time-code"
                [attr.inputmode]="parCodeDeSecours() ? 'text' : 'numeric'"
                autocapitalize="characters"
                spellcheck="false"
                [(ngModel)]="code"
              />
            </div>

            @if (echec()) {
              <p class="echec" role="alert" [tsRefusDuServeur]="echec()">{{ echec() }}</p>
            }

            <button
              type="submit"
              class="ts-bouton ts-bouton--principal"
              [disabled]="enCours() || code.trim().length === 0"
            >
              {{ t(enCours() ? 'ecran.connexion.verification' : 'ecran.connexion.continuer') }}
            </button>

            <!--
              L'autre voie est offerte ici, non cachée dans une aide : c'est au moment où le
              téléphone manque qu'on en a besoin, et c'est précisément le moment où l'on n'a pas
              la patience de chercher.
            -->
            <button
              type="button"
              class="ts-bouton ts-bouton--efface"
              (click)="basculerVersLeCodeDeSecours()"
            >
              {{ t(parCodeDeSecours() ? 'ecran.connexion.j-ai-mon-application-d-authentification' : 'ecran.connexion.je-n-ai-pas-mon-telephone-utiliser-un-code') }}
            </button>
          </form>
        } @else {
        @if (information()) {
          <p class="information" role="status">{{ information() }}</p>
        }

        @if (federation().length > 0 || identiteNumerique().length > 0) {
          @if (federation().length > 0) {
          <!--
            Devis 18.1 (ADR-0025) : la connexion institutionnelle est la voie normale, elle vient donc
            en premier. Un bouton par établissement qui a activé son fournisseur : le serveur tranche,
            et le libellé nomme le fournisseur — une personne doit savoir chez qui elle va saisir son
            mot de passe avant d'y être envoyée.
          -->
          <section class="federation" aria-labelledby="titre-institutionnelle">
            <h2 id="titre-institutionnelle">{{ t('ecran.connexion.connexion-institutionnelle') }}</h2>
            <p class="federation__aide">{{ t('ecran.connexion.avec-le-compte-que-vous-utilisez-dans-votre') }}</p>
            @for (offre of federation(); track offre.etablissement) {
              <button
                type="button"
                class="ts-bouton ts-bouton--principal federation__bouton"
                [attr.aria-busy]="enCours() ? 'true' : null"
                (click)="passerParLeFournisseur(offre.etablissement)"
              >
                {{ t('ecran.connexion.se-connecter', { offre: offre.libelle }) }}
              </button>
            }
          </section>
          }

          @if (identiteNumerique().length > 0) {
          <!--
            US-649 (ADR-0264) : les usagers et les proches dont le compte a été lié à l'identité numérique à son
            activation. Un bouton par établissement qui l'offre; le compte n'est jamais rapproché à la volée.
          -->
          <section class="federation" aria-labelledby="titre-identite-numerique">
            <h2 id="titre-identite-numerique">{{ t('ecran.connexion.identite-numerique') }}</h2>
            <p class="federation__aide">{{ t('ecran.connexion.identite-numerique.aide') }}</p>
            @for (offre of identiteNumerique(); track offre.etablissement) {
              <button
                type="button"
                class="ts-bouton federation__bouton"
                [attr.aria-busy]="enCours() ? 'true' : null"
                (click)="passerParLIdentiteNumerique(offre.etablissement)"
              >
                {{ t('ecran.connexion.se-connecter', { offre: offre.libelle }) }}
              </button>
            }
          </section>
          }

          <!-- Un trait qui porte le mot « ou » : sans lui, les deux voies se lisent comme deux
               étapes d'une même suite, et l'on croit devoir faire les deux. -->
          <p class="federation__separateur"><span>{{ t('ecran.connexion.ou') }}</span></p>
          <h2 class="local__titre">{{ t('ecran.connexion.compte-local-autorise') }}</h2>
          <p class="federation__aide">
            {{ t('ecran.connexion.reserve-aux-comptes-que-l-etablissement') }}
          </p>
        }

        <form class="formulaire" (ngSubmit)="entrer()">
          <div class="ts-champ">
            <label class="ts-champ__intitule" for="identifiant">{{ t('ecran.connexion.identifiant') }}</label>
            <input
              id="identifiant"
              name="identifiant"
              class="ts-champ__controle"
              autocomplete="username"
              autocapitalize="none"
              spellcheck="false"
              [(ngModel)]="identifiant"
            />
          </div>

          <div class="ts-champ">
            <label class="ts-champ__intitule" for="motDePasse">{{ t('ecran.connexion.mot-de-passe') }}</label>
            <input
              id="motDePasse"
              name="motDePasse"
              type="password"
              class="ts-champ__controle"
              autocomplete="current-password"
              [(ngModel)]="motDePasse"
            />
          </div>

          @if (echec()) {
            <!-- Un seul message pour toutes les causes d'échec : distinguer « ce compte n'existe
                 pas » de « ce mot de passe est faux » offrirait la liste des comptes à qui essaie. -->
            <p class="echec" role="alert" [tsRefusDuServeur]="echec()">{{ echec() }}</p>
          }

          <button
            type="submit"
            class="ts-bouton ts-bouton--principal"
            [disabled]="enCours() || identifiant.trim().length === 0 || motDePasse.length === 0"
          >
            {{ t(enCours() ? 'ecran.connexion.connexion' : 'ecran.connexion.se-connecter-2') }}
          </button>
        </form>

        <!-- US-645 (ADR-0244) : le mot de passe oublié passe par une réémission, demandée comme l'accès au portail. -->
        <p class="mot-de-passe-oublie">
          <a routerLink="/mot-de-passe-oublie">{{ t('ecran.connexion.lien-mot-de-passe-oublie') }}</a>
        </p>

        <!-- US-650 (ADR-0244) : l'usager suivi qui n'a pas encore de compte le demande lui-même. -->
        <p class="demande-d-acces">
          {{ t('ecran.connexion.pas-encore-de-compte') }}
          <a routerLink="/demande-d-acces">{{ t('ecran.connexion.demander-l-acces-au-portail') }}</a>
        </p>
        }

        <details class="comptes">
          <summary>{{ t('ecran.connexion.comptes-de-demonstration') }}</summary>
          <p class="comptes__precision">
            {{ t('ecran.connexion.mot-de-passe-commun') }} <code>{{ MOT_DE_PASSE_DEMONSTRATION }}</code>{{ t('ecran.connexion.ces-comptes-n-existent-que-dans-le-jeu') }}
          </p>
          <ul class="profils">
            @for (compte of comptes; track compte.identifiant) {
              <li>
                <button type="button" class="profil" (click)="preremplir(compte)">
                  <strong>{{ compte.nomAffichage }}</strong>
                  <span class="profil__metier">{{ metierDe(compte) }}</span>
                  <span class="profil__identifiant">{{ compte.identifiant }}</span>
                </button>
              </li>
            }
          </ul>
        </details>

      </section>
    </main>
  `,
  styles: `
    .page {
      display: flex;
      align-items: flex-start;
      justify-content: center;
      min-height: 100vh;
      padding: var(--ts-espace-5);
      background: var(--ts-fond);
    }

    .carte {
      display: flex;
      flex-direction: column;
      gap: var(--ts-espace-5);
      width: 100%;
      max-width: 44rem;
      padding: var(--ts-espace-6);
      background: var(--ts-surface);
      border: 1px solid var(--ts-bordure);
      border-radius: var(--ts-rayon-m);
    }

    .entete {
      display: flex;
      align-items: center;
      gap: var(--ts-espace-4);
    }

    /*
     * Fenêtre compacte (ADR-0195) : le formulaire prend la largeur, sans carte ni double marge; le sigle, déjà dans
     * la barre au-dessus, n'est pas répété — une seule marque à l'écran.
     */
    @media (max-width: 37.4999rem) {
      /* La coquille borde déjà le contenu de 16 px : une seconde marge ici rétrécissait les champs à 296 px. */
      .page {
        padding: 0;
      }

      .carte {
        gap: var(--ts-espace-4);
        padding: 0;
        background: none;
        border: none;
      }

      .entete > .marque {
        display: none;
      }
    }

    .entete__titre {
      flex: 1;
      min-width: 0;
    }

    .marque {
      display: grid;
      place-items: center;
      width: 3rem;
      height: 3rem;
      border-radius: var(--ts-rayon-m);
      background: var(--ts-accent);
      color: #ffffff;
      font-weight: 700;
    }

    h1 {
      margin: 0;
      font-size: var(--ts-taille-l);
      letter-spacing: 0.04em;
    }

    h2 {
      margin: 0;
      font-size: var(--ts-taille-m);
    }

    .sous-titre {
      margin: 2px 0 0;
      color: var(--ts-texte-attenue);
      font-size: var(--ts-taille-s);
    }

    /* L'avertissement est affiché, non masqué dans un pied de page : c'est la seule information
       de cet écran qui change ce qu'on doit en conclure. */
    .avertissement {
      padding: var(--ts-espace-4);
      border-left: 3px solid var(--ts-vigilance);
      background: var(--ts-vigilance-fond);
      color: var(--ts-vigilance);
      border-radius: var(--ts-rayon-s);
    }

    .avertissement p {
      margin: var(--ts-espace-2) 0 0;
      font-size: var(--ts-taille-s);
      max-width: 62ch;
    }

    .profils {
      list-style: none;
      margin: 0;
      padding: 0;
      display: grid;
      grid-template-columns: repeat(auto-fit, minmax(min(16rem, 100%), 1fr));
      gap: var(--ts-espace-3);
    }

    .profil {
      display: flex;
      flex-direction: column;
      gap: var(--ts-espace-1);
      width: 100%;
      /* Cible confortable : cet écran est le premier que voit un usager âgé. */
      min-height: 44px;
      padding: var(--ts-espace-4);
      text-align: left;
      font: inherit;
      color: inherit;
      background: var(--ts-surface);
      border: 1px solid var(--ts-bordure);
      border-radius: var(--ts-rayon-m);
      cursor: pointer;
    }

    .profil:hover {
      border-color: var(--ts-accent);
    }

    .profil__metier,
    .profil__etablissement {
      color: var(--ts-texte-attenue);
      font-size: var(--ts-taille-s);
    }

    .profil__identifiant {
      font-size: var(--ts-taille-xs);
      font-family: var(--ts-police-chiffres);
      color: var(--ts-texte-discret);
    }

    .formulaire {
      display: flex;
      flex-direction: column;
      gap: var(--ts-espace-4);
    }

    .echec {
      margin: 0;
      padding: var(--ts-espace-3);
      color: var(--ts-critique);
      background: var(--ts-critique-fond);
      border-radius: var(--ts-rayon-m);
      font-size: var(--ts-taille-s);
    }

    .federation {
      display: flex;
      flex-direction: column;
      gap: var(--ts-espace-3);
    }

    .federation__aide {
      margin: 0;
      color: var(--ts-texte-attenue);
      font-size: var(--ts-taille-s);
    }

    .local__titre {
      margin: 0;
    }

    .information {
      margin: 0;
      padding: var(--ts-espace-3);
      color: var(--ts-texte);
      background: var(--ts-surface-attenuee);
      border-left: 3px solid var(--ts-accent);
      border-radius: var(--ts-rayon-s);
      font-size: var(--ts-taille-s);
    }

    /* Un trait qui porte le mot « ou » : sans lui, les deux boutons se lisent comme deux étapes
       d'une même suite, et l'on croit devoir faire les deux. */
    .federation__separateur {
      display: flex;
      align-items: center;
      gap: var(--ts-espace-3);
      margin: 0;
      color: var(--ts-texte-attenue);
      font-size: var(--ts-taille-s);
    }

    .federation__separateur::before,
    .federation__separateur::after {
      content: '';
      flex: 1;
      height: 1px;
      background: var(--ts-bordure);
    }

    .federation__bouton {
      /* Cible confortable : même exigence que sur le reste de cet écran. */
      min-height: 44px;
    }

    /* Un lien dans le texte, porté à 44 px de haut : l'écran est souvent le premier d'un usager âgé (WCAG 2.5.8). */
    .demande-d-acces,
    .mot-de-passe-oublie {
      margin: 0;
    }

    .demande-d-acces a,
    .mot-de-passe-oublie a {
      display: inline-flex;
      align-items: center;
      min-height: 44px;
      font-weight: var(--ts-graisse-moyenne);
    }

    .comptes {
      border-top: 1px solid var(--ts-bordure);
      padding-top: var(--ts-espace-4);
    }

    .comptes summary {
      /* Cible confortable : c'est le seul chemin vers les identifiants d'évaluation. */
      min-height: var(--ts-cible-min);
      display: flex;
      align-items: center;
      cursor: pointer;
      font-weight: var(--ts-graisse-moyenne);
      color: var(--ts-accent);
    }

    .comptes__precision {
      font-size: var(--ts-taille-s);
      color: var(--ts-texte-attenue);
    }

    .comptes__precision code {
      font-family: var(--ts-police-chiffres);
      padding: 2px var(--ts-espace-2);
      background: var(--ts-surface-attenuee);
      border-radius: var(--ts-rayon-s);
    }
  `,
})
export class Connexion implements OnInit, OnDestroy {
  protected readonly t = libellesDeLEcran(LIBELLES_CONNEXION);
  private readonly libelles = inject(LibellesDeLInterface);

  private readonly session = inject(Session);
  private readonly sortie = inject(SortieVersLeFournisseur);
  private readonly routeur = inject(Router);
  private readonly route = inject(ActivatedRoute);
  private readonly notifications = inject(Notifications);

  /** Publié à l'écran : ces comptes n'existent que dans le jeu de démonstration. */
  protected readonly MOT_DE_PASSE_DEMONSTRATION = 'Telesoin2026!';

  protected readonly comptes = COMPTES_DE_DEMONSTRATION;

  protected identifiant = '';
  protected motDePasse = '';

  private readonly connexionEnCours = signal(false);
  private readonly messageDEchec = signal<string | null>(null);

  protected readonly enCours = this.connexionEnCours.asReadonly();
  protected readonly echec = this.messageDEchec.asReadonly();

  protected metierDe(compte: CompteDeDemonstration): string {
    const cle = METIERS[compte.identifiant] as keyof typeof LIBELLES_CONNEXION | undefined;
    return cle === undefined ? '' : this.t(cle);
  }


  /** Remplit le formulaire sans le soumettre : la connexion reste un geste explicite. */
  protected preremplir(compte: CompteDeDemonstration): void {
    this.identifiant = compte.identifiant;
    this.motDePasse = this.MOT_DE_PASSE_DEMONSTRATION;
    this.messageDEchec.set(null);
  }

  protected code = '';

  private readonly secondFacteurAttendu = signal(false);
  protected readonly attendLeSecondFacteur = this.secondFacteurAttendu.asReadonly();

  private readonly codeDeSecoursChoisi = signal(false);
  protected readonly parCodeDeSecours = this.codeDeSecoursChoisi.asReadonly();

  protected async entrer(): Promise<void> {
    this.connexionEnCours.set(true);
    this.messageDEchec.set(null);
    try {
      const session = await this.session.ouvrirParMotDePasse(
        this.identifiant.trim(),
        this.motDePasse,
      );
      // Le mot de passe est effacé dans les deux cas : il n'a plus rien à faire en mémoire, et
      // surtout pas pendant qu'on attend un code.
      this.motDePasse = '';

      if (session.secondFacteurExige) {
        this.secondFacteurAttendu.set(true);
        return;
      }
      await this.routeur.navigate([session.secondFacteurAEnroler ? '/second-facteur-requis' : '/accueil']);
    } catch (erreur) {
      this.messageDEchec.set(messageDeRefus(erreur, this.t));
    } finally {
      this.connexionEnCours.set(false);
    }
  }

  protected async acheverLaConnexion(): Promise<void> {
    this.connexionEnCours.set(true);
    this.messageDEchec.set(null);
    try {
      await this.session.acheverAvecLeSecondFacteur(this.code.trim(), this.codeDeSecoursChoisi());
      this.code = '';
      await this.routeur.navigate(['/accueil']);
    } catch (erreur) {
      /*
       * Le verrouillage se dit, le reste non.
       *
       * « Trop de codes erronés » est la seule information qui évite de s'acharner, et elle ne
       * renseigne pas sur le compte. Un code faux, lui, reçoit le même message indifférencié que
       * partout ailleurs.
       */
      const verrou = erreur instanceof HttpErrorResponse
        && typeof erreur.error?.detail === 'string'
        && (erreur.error.detail.includes('quelques minutes') || estUnRefusDuModuleVhp(erreur));
      this.messageDEchec.set(
        verrou
          ? erreur.error.detail
          : this.t('ecran.connexion.ce-code-ne-correspond-pas-verifiez-l-heure'),
      );
    } finally {
      this.connexionEnCours.set(false);
    }
  }

  private readonly offres = signal<readonly OffreDeFederation[]>([]);
  protected readonly federation = this.offres.asReadonly();
  private readonly offresCitoyennes = signal<readonly OffreDeFederation[]>([]);
  protected readonly identiteNumerique = this.offresCitoyennes.asReadonly();

  private readonly messageDInformation = signal<string | null>(null);
  protected readonly information = this.messageDInformation.asReadonly();

  /**
   * Au démarrage : les fournisseurs offerts, le motif d'une fin de session, puis le retour d'une
   * fédération s'il y en a un.
   *
   * <p>Le retour arrive par une redirection du serveur ; rien n'a transité par la page, et
   * l'application ne saurait pas qu'elle vient d'être authentifiée si elle ne le demandait pas.
   */
  async ngOnInit(): Promise<void> {
    void this.libelles.chargerAvantConnexion();
    const [offres, citoyennes] = await Promise.all([
      this.session.offresDeFederation(),
      this.session.offresDIdentiteNumerique(),
    ]);
    this.offres.set(offres);
    this.offresCitoyennes.set(citoyennes);
    await this.traiterLeMotif();
    await this.traiterLeRetourDeFederation();
    await this.traiterLeRetourDeLIdentiteNumerique();
  }

  /**
   * Inactivité ou revalidation institutionnelle (devis 18.7, 18.14).
   *
   * <p>La revalidation repart d'elle-même chez le fournisseur de l'établissement : s'il tient encore
   * sa propre session, la personne revient sans rien saisir; s'il a désactivé l'identité, il refuse,
   * et c'est ainsi que la désactivation dans l'annuaire ferme l'accès ici.
   */
  private async traiterLeMotif(): Promise<void> {
    const parametres = this.route.snapshot.queryParamMap;
    const motifDeFin = this.session.prendreLeMotifDeFin();
    if (parametres.get('motif') === 'inactivite') {
      this.messageDInformation.set(
        this.t('ecran.connexion.votre-session-a-ete-fermee-apres-une-periode'),
      );
    }
    if ((parametres.get('motif') ?? motifDeFin) === 'session-terminee') {
      this.messageDInformation.set(this.t('ecran.connexion.votre-session-a-pris-fin'));
    }
    const revalidation = parametres.get('revalidation');
    if (revalidation !== null) {
      this.messageDInformation.set(
        this.t('ecran.connexion.votre-session-doit-etre-revalidee-aupres'),
      );
      if (this.offres().some((offre) => offre.etablissement === revalidation)) {
        await this.passerParLeFournisseur(revalidation);
      }
    }
  }

  private async traiterLeRetourDeFederation(): Promise<void> {
    const issue = this.route.snapshot.queryParamMap.get('federation');
    if (!issue) {
      return;
    }

    if (issue === 'second-facteur') {
      // Le fournisseur a authentifié, le facteur local reste dû : l'écran passe directement à la
      // saisie du code, sans repasser par un mot de passe qu'on ne demandera pas.
      this.secondFacteurAttendu.set(true);
      return;
    }

    if (issue === 'reauthentifiee' || issue === 'reauthentification-refusee') {
      await this.revenirApresReauthentification(issue === 'reauthentifiee');
      return;
    }

    if (issue === 'ok' && (await this.session.reprendreDepuisLeServeur())) {
      // Le témoin est déposé côté serveur : c'est lui qu'on interroge, jamais le stockage local.
      await this.routeur.navigate(['/accueil']);
      return;
    }
    if (this.annoncerLeModuleVhpFerme(issue)) {
      return;
    }
    /*
     * Message indifférencié, comme pour le mot de passe.
     *
     * Le serveur n'a d'ailleurs rien détaillé dans l'adresse de retour : ce qu'on y écrirait
     * figurerait dans l'historique du navigateur et dans les journaux de tout intermédiaire.
     */
    this.messageDEchec.set(
      this.t('ecran.connexion.la-connexion-par-le-service-d-identites'),
    );
  }

  /**
   * US-639 (ADR-0271) : l'identité est confirmée, mais la plateforme VHP n'ouvre pas le module à l'établissement.
   * Réessayer ou s'adresser à son administration sont deux gestes différents : les deux issues se disent.
   */
  private annoncerLeModuleVhpFerme(issue: string): boolean {
    if (issue !== 'module-vhp-inactif' && issue !== 'module-vhp-inverifiable') {
      return false;
    }
    this.messageDEchec.set(this.t(`ecran.connexion.${issue}`));
    return true;
  }

  /**
   * US-649 : retour de l'identité numérique citoyenne. L'issue est un mot, jamais un motif; deux refus se disent
   * parce qu'ils disent quoi faire sans rien révéler d'un compte : la garantie trop faible, et l'identité que
   * personne n'a encore liée à un compte (l'activation est alors la voie).
   */
  private async traiterLeRetourDeLIdentiteNumerique(): Promise<void> {
    const issue = this.route.snapshot.queryParamMap.get('identite-numerique');
    if (!issue) {
      return;
    }
    if (issue === 'second-facteur') {
      this.secondFacteurAttendu.set(true);
      return;
    }
    if (issue === 'ok' && (await this.session.reprendreDepuisLeServeur())) {
      await this.routeur.navigate(['/accueil']);
      return;
    }
    if (issue === 'garantie-insuffisante') {
      this.messageDEchec.set(this.t('ecran.connexion.identite-numerique.garantie-insuffisante'));
      return;
    }
    if (this.annoncerLeModuleVhpFerme(issue)) {
      return;
    }
    this.messageDEchec.set(this.t(issue === 'non-liee'
      ? 'ecran.connexion.identite-numerique.non-liee'
      : 'ecran.connexion.identite-numerique.refus'));
  }

  /** Quitte l'application pour le service d'identité numérique (navigation de page entière, ADR-0025). */
  protected async passerParLIdentiteNumerique(etablissement: string): Promise<void> {
    this.connexionEnCours.set(true);
    this.messageDEchec.set(null);
    try {
      this.sortie.vers(await this.session.adresseDIdentiteNumerique(etablissement));
    } catch {
      this.messageDEchec.set(this.t('ecran.connexion.identite-numerique.injoignable'));
      this.connexionEnCours.set(false);
    }
  }

  /** Retour d'une réauthentification chez le fournisseur : vers l'écran d'où elle a été demandée. */
  private async revenirApresReauthentification(aboutie: boolean): Promise<void> {
    let destination = '/accueil';
    try {
      destination = sessionStorage.getItem(CLE_RETOUR_APRES_REAUTHENTIFICATION) ?? '/accueil';
      sessionStorage.removeItem(CLE_RETOUR_APRES_REAUTHENTIFICATION);
    } catch {
      // Stockage indisponible : l'accueil reste une destination sûre.
    }
    if (!(await this.session.reprendreDepuisLeServeur())) {
      return;
    }
    if (aboutie) {
      this.notifications.succes(this.t('ecran.connexion.identite-confirmee'), this.t('ecran.connexion.vous-pouvez-refaire-l-action-protegee'));
    } else {
      this.notifications.erreur(this.t('ecran.connexion.identite-non-confirmee'), this.t('ecran.connexion.l-action-protegee-n-a-pas-ete-faite'));
    }
    await this.routeur.navigateByUrl(destination.startsWith('/') ? destination : '/accueil');
  }

  /**
   * Quitte l'application pour le fournisseur d'identité.
   *
   * <p>Une navigation de page entière, non un appel en arrière-plan : l'authentification se fait
   * sur le site du fournisseur, et une personne doit voir dans sa barre d'adresse chez qui elle
   * saisit son mot de passe. C'est aussi ce qui lui permet de vérifier qu'elle n'est pas sur une
   * imitation.
   */
  protected async passerParLeFournisseur(etablissement: string): Promise<void> {
    this.connexionEnCours.set(true);
    this.messageDEchec.set(null);
    try {
      this.sortie.vers(await this.session.adresseDeFederation(etablissement));
    } catch {
      this.messageDEchec.set(
        this.t('ecran.connexion.le-service-d-identites-de-votre-etablissement'),
      );
      this.connexionEnCours.set(false);
    }
  }

  ngOnDestroy(): void {
    this.libelles.oublierAvantConnexion();
  }

  protected basculerVersLeCodeDeSecours(): void {
    this.codeDeSecoursChoisi.update((courant) => !courant);
    this.code = '';
    this.messageDEchec.set(null);
  }
}

/**
 * Le message d'un refus de connexion par mot de passe.
 *
 * <p>Indifférencié, sauf deux cas qui ne renseignent pas sur l'existence d'un compte : la connexion
 * institutionnelle exigée — dite seulement après un mot de passe juste, elle indique la bonne
 * porte — et la limitation de débit, qui dit d'attendre plutôt que de s'acharner.
 */
/** Les créances étaient bonnes : le refus vient de la plateforme VHP, et son message dit quoi faire (ADR-0271). */
function estUnRefusDuModuleVhp(erreur: HttpErrorResponse): boolean {
  return typeof erreur.error?.code === 'string' && erreur.error.code.startsWith('erreur.module-vhp-');
}

function messageDeRefus(erreur: unknown, t: Traduction<keyof typeof LIBELLES_CONNEXION>): string {
  if (erreur instanceof HttpErrorResponse) {
    const detail = typeof erreur.error?.detail === 'string' ? erreur.error.detail : null;
    if (detail && (erreur.error?.code === 'connexion-institutionnelle-exigee' || erreur.status === 429
      || estUnRefusDuModuleVhp(erreur))) {
      return detail;
    }
  }
  return t('ecran.connexion.identifiant-ou-mot-de-passe-incorrect');
}
