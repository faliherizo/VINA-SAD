import { HttpErrorResponse } from '@angular/common/http';
import { ChangeDetectionStrategy, Component, OnInit, inject, signal } from '@angular/core';
import { ActivatedRoute, Router } from '@angular/router';

import { FormsModule } from '@angular/forms';

import { Notifications } from '../../noyau/notifications';
import { CLE_RETOUR_APRES_REAUTHENTIFICATION } from '../../noyau/reauthentification';
import { OffreDeFederation, Session } from '../../noyau/session';
import { SortieVersLeFournisseur } from '../../noyau/sortie-vers-le-fournisseur';
import { CompteDeDemonstration, COMPTES_DE_DEMONSTRATION, METIERS } from './comptes-de-demonstration';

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
  imports: [FormsModule],
  template: `
    <main class="page" id="contenu">
      <section class="carte">
        <header class="entete">
          <div class="marque" aria-hidden="true">VT</div>
          <div>
            <h1>VINA TÉLÉSOIN</h1>
            <p class="sous-titre">Soins virtuels et télésurveillance en soutien à domicile</p>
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
              Votre compte est protégé par un second facteur. Ouvrez votre application
              d'authentification et recopiez le code affiché.
            </p>

            <div class="ts-champ">
              <label class="ts-champ__intitule" for="code">
                {{ parCodeDeSecours() ? 'Code de secours' : 'Code à six chiffres' }}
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
              <p class="echec" role="alert">{{ echec() }}</p>
            }

            <button
              type="submit"
              class="ts-bouton ts-bouton--principal"
              [disabled]="enCours() || code.trim().length === 0"
            >
              {{ enCours() ? 'Vérification…' : 'Continuer' }}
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
              {{
                parCodeDeSecours()
                  ? 'J’ai mon application d’authentification'
                  : 'Je n’ai pas mon téléphone : utiliser un code de secours'
              }}
            </button>
          </form>
        } @else {
        @if (information()) {
          <p class="information" role="status">{{ information() }}</p>
        }

        @if (federation().length > 0) {
          <!--
            Devis 18.1 (ADR-0025) : la connexion institutionnelle est la voie normale, elle vient donc
            en premier. Un bouton par établissement qui a activé son fournisseur : le serveur tranche,
            et le libellé nomme le fournisseur — une personne doit savoir chez qui elle va saisir son
            mot de passe avant d'y être envoyée.
          -->
          <section class="federation" aria-labelledby="titre-institutionnelle">
            <h2 id="titre-institutionnelle">Connexion institutionnelle</h2>
            <p class="federation__aide">Avec le compte que vous utilisez dans votre établissement.</p>
            @for (offre of federation(); track offre.etablissement) {
              <button
                type="button"
                class="ts-bouton ts-bouton--principal federation__bouton"
                [attr.aria-busy]="enCours() ? 'true' : null"
                (click)="passerParLeFournisseur(offre.etablissement)"
              >
                Se connecter avec {{ offre.libelle }}
              </button>
            }
          </section>

          <!-- Un trait qui porte le mot « ou » : sans lui, les deux voies se lisent comme deux
               étapes d'une même suite, et l'on croit devoir faire les deux. -->
          <p class="federation__separateur"><span>ou</span></p>
          <h2 class="local__titre">Compte local autorisé</h2>
          <p class="federation__aide">
            Réservé aux comptes que l'établissement autorise expressément (accès d'urgence,
            exploitation), aux usagers et à leurs proches.
          </p>
        }

        <form class="formulaire" (ngSubmit)="entrer()">
          <div class="ts-champ">
            <label class="ts-champ__intitule" for="identifiant">Identifiant</label>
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
            <label class="ts-champ__intitule" for="motDePasse">Mot de passe</label>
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
            <p class="echec" role="alert">{{ echec() }}</p>
          }

          <button
            type="submit"
            class="ts-bouton ts-bouton--principal"
            [disabled]="enCours() || identifiant.trim().length === 0 || motDePasse.length === 0"
          >
            {{ enCours() ? 'Connexion…' : 'Se connecter' }}
          </button>
        </form>
        }

        <details class="comptes">
          <summary>Comptes de démonstration</summary>
          <p class="comptes__precision">
            Mot de passe commun : <code>{{ MOT_DE_PASSE_DEMONSTRATION }}</code>. Ces comptes
            n'existent que dans le jeu de démonstration.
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
export class Connexion implements OnInit {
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
    return METIERS[compte.identifiant] ?? '';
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
      this.messageDEchec.set(messageDeRefus(erreur));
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
        && erreur.error.detail.includes('quelques minutes');
      this.messageDEchec.set(
        verrou
          ? erreur.error.detail
          : 'Ce code ne correspond pas. Vérifiez l’heure de votre appareil, puis reprenez le code affiché.',
      );
    } finally {
      this.connexionEnCours.set(false);
    }
  }

  private readonly offres = signal<readonly OffreDeFederation[]>([]);
  protected readonly federation = this.offres.asReadonly();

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
    this.offres.set(await this.session.offresDeFederation());
    await this.traiterLeMotif();
    await this.traiterLeRetourDeFederation();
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
    if (parametres.get('motif') === 'inactivite') {
      this.messageDInformation.set(
        'Votre session a été fermée après une période d’inactivité. Reconnectez-vous pour continuer.',
      );
    }
    const revalidation = parametres.get('revalidation');
    if (revalidation !== null) {
      this.messageDInformation.set(
        'Votre session doit être revalidée auprès du service d’identités de votre établissement.',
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
    /*
     * Message indifférencié, comme pour le mot de passe.
     *
     * Le serveur n'a d'ailleurs rien détaillé dans l'adresse de retour : ce qu'on y écrirait
     * figurerait dans l'historique du navigateur et dans les journaux de tout intermédiaire.
     */
    this.messageDEchec.set(
      'La connexion par le service d’identités de votre établissement n’a pas abouti. Réessayez, ou adressez-vous au soutien de votre établissement.',
    );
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
      this.notifications.succes('Identité confirmée', 'Vous pouvez refaire l’action protégée.');
    } else {
      this.notifications.erreur('Identité non confirmée', 'L’action protégée n’a pas été faite.');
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
        'Le service d’identités de votre établissement n’est pas joignable. Réessayez dans quelques minutes.',
      );
      this.connexionEnCours.set(false);
    }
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
function messageDeRefus(erreur: unknown): string {
  if (erreur instanceof HttpErrorResponse) {
    const detail = typeof erreur.error?.detail === 'string' ? erreur.error.detail : null;
    if (detail && (erreur.error?.code === 'connexion-institutionnelle-exigee' || erreur.status === 429)) {
      return detail;
    }
  }
  return 'Identifiant ou mot de passe incorrect.';
}
