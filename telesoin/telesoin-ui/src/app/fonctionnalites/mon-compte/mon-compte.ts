import { DatePipe } from '@angular/common';
import { FormsModule } from '@angular/forms';
import { HttpClient } from '@angular/common/http';
import { QuestionsDeRecuperation } from './questions-de-recuperation';
import { SecondFacteur } from './second-facteur';
import { ChangeDetectionStrategy, Component, OnInit, inject, signal } from '@angular/core';
import { Router } from '@angular/router';
import { firstValueFrom } from 'rxjs';

import { urlApi } from '../../noyau/configuration';
import { ContexteUtilisateur } from '../../noyau/contexte-utilisateur';
import { Notifications } from '../../noyau/notifications';
import { PhotoDeProfil } from '../../partage/photo-de-profil';
import { SelectionReferentiel } from '../../partage/selection-referentiel';
import { ServiceProfil } from '../../partage/service-profil';
import { Session } from '../../noyau/session';

interface VueRole {
  readonly code: string;
  readonly libelle: string;
  readonly portee: string;
}

interface VueEquipe {
  readonly identifiant: string;
  readonly libelle: string;
  readonly pointDeService: string;
}

interface AccesAccorde {
  readonly identifiant: string;
  readonly beneficiaire: string;
  /** Identifiant de la valeur du référentiel « type-de-beneficiaire »; seul le libellé s'affiche. */
  readonly typeBeneficiaire: string;
  readonly libelleType: string;
  readonly consultation: boolean;
  readonly saisie: boolean;
  readonly notifications: boolean;
  readonly accordeA: string;
  readonly revoqueA: string | null;
  readonly actif: boolean;
}

interface MonCompte {
  readonly identifiant: string;
  readonly etablissement: string;
  readonly roles: readonly VueRole[];
  readonly equipes: readonly VueEquipe[];
  readonly accesAccordes: readonly AccesAccorde[];
  readonly estUnUsager: boolean;
  readonly estUnProfessionnel: boolean;
}

/**
 * Mon compte : qui je suis pour cette application, et ce que j'y peux.
 *
 * <p>Trois questions que personne ne pouvait poser jusqu'ici. La troisième est la plus importante,
 * et elle relève du droit : <strong>qui a accès à mon dossier ?</strong> La section 10.5 de l'avis
 * exige que le consentement soit révocable — mais un consentement qu'on ne peut pas voir ne peut
 * pas être révoqué en pratique, puisque l'usager ignore ce qu'il a accordé, et à qui.
 *
 * <p>Les rôles sont présentés par ce qu'ils <strong>permettent</strong>, non par leur code. Une
 * habilitation excessive se repère alors par son titulaire lui-même — souvent la seule personne à
 * savoir qu'elle est excessive.
 */
@Component({
  selector: 'ts-mon-compte',
  changeDetection: ChangeDetectionStrategy.OnPush,
  imports: [DatePipe, FormsModule, PhotoDeProfil, SecondFacteur, QuestionsDeRecuperation, SelectionReferentiel],
  template: `
    <section class="entete">
      <div>
        <h1>Mon compte</h1>
        <p class="sous-titre">Ce que la plateforme sait de vous, et ce que vous pouvez y faire.</p>
      </div>
      <button type="button" class="ts-bouton" (click)="seDeconnecter()">Se déconnecter</button>
    </section>

    @if (contexte.utilisateur(); as utilisateur) {
      <section class="ts-carte bloc" aria-label="Identité">
        <h2>Identité</h2>
        <dl class="identite">
          <div><dt>Nom</dt><dd>{{ utilisateur.nomAffichage }}</dd></div>
          <div>
            <dt>Identifiant</dt>
            <dd class="ts-chiffres">{{ utilisateur.identifiant }}</dd>
          </div>
          <div><dt>Établissement</dt><dd>{{ utilisateur.nomEtablissement }}</dd></div>
        </dl>
      </section>
    }

    <section class="ts-carte bloc" aria-label="Mot de passe">
      <h2>Mon mot de passe</h2>
      <p class="precision">
        Douze caractères au minimum. Le changer met fin aux sessions ouvertes ailleurs&nbsp;: c'est
        le geste utile après avoir laissé un poste ouvert.
      </p>

      <p class="ts-lecteur-ecran" role="status">{{ annonceMotDePasse() }}</p>

      <form class="mot-de-passe" (ngSubmit)="changerLeMotDePasse()">
        <div class="champ">
          <label for="ancien-mot-de-passe">Mot de passe actuel</label>
          <input
            id="ancien-mot-de-passe"
            class="ts-champ__controle"
            type="password"
            name="ancien"
            autocomplete="current-password"
            [value]="ancienMotDePasse()"
            (input)="ancienMotDePasse.set($any($event.target).value)"
            required
          />
        </div>

        <div class="champ">
          <label for="nouveau-mot-de-passe">Nouveau mot de passe</label>
          <input
            id="nouveau-mot-de-passe"
            class="ts-champ__controle"
            type="password"
            name="nouveau"
            autocomplete="new-password"
            minlength="12"
            [value]="nouveauMotDePasse()"
            (input)="nouveauMotDePasse.set($any($event.target).value)"
            required
            aria-describedby="nouveau-mot-de-passe-aide"
          />
          <span class="precision" id="nouveau-mot-de-passe-aide">
            Douze caractères au minimum. Une phrase dont vous vous souvenez vaut mieux qu'un mot
            compliqué que vous noterez.
          </span>
        </div>

        <button type="submit" class="ts-bouton" [disabled]="!motDePasseSaisissable()">
          Changer mon mot de passe
        </button>
      </form>
    </section>

    <!-- Ce que les autres voient de moi. Un usager âgé qui reçoit un appel de « inf.tremblay »
         ne sait pas qui l'appelle ; un visage et « Infirmière Tremblay, infirmière » le lui
         disent. C'est la différence entre décrocher et laisser sonner. -->
    @if (profils.profil(); as profil) {
      <section class="ts-carte bloc" aria-label="Ce que les autres voient de moi">
        <h2>Ce que les autres voient de moi</h2>
        <p class="precision">
          Votre nom, votre métier et votre photo sont visibles des personnes de votre établissement
          avec qui vous êtes en lien. Ils ne donnent aucun droit supplémentaire.
        </p>

        <div class="portrait">
          <ts-photo-de-profil
            [identifiant]="profil.identifiant"
            [avecPhoto]="profil.avecPhoto"
            [nomAffichage]="profil.nomAffichage"
            classeImage="portrait__image"
            classeSubstitut="portrait__vide"
          />

          <div class="portrait__actions">
            <label class="ts-bouton fichier">
              {{ profil.avecPhoto ? 'Changer la photo' : 'Ajouter une photo' }}
              <input
                type="file"
                accept="image/png,image/jpeg,image/gif,image/bmp"
                (change)="choisirLaPhoto($event)"
              />
            </label>
            @if (profil.avecPhoto) {
              <button type="button" class="ts-bouton" (click)="retirerLaPhoto()">
                Retirer la photo
              </button>
            }
            <p class="portrait__note">
              La photo est recadrée et ré-encodée : l'heure et le lieu de la prise de vue ne sont
              pas conservés.
            </p>
          </div>
        </div>

        <form class="profil" (ngSubmit)="enregistrerLeProfil()">
          <label class="ts-champ__controle">
            <span class="ts-champ__intitule">Nom affiché</span>
            <input
              type="text"
              class="ts-champ__controle"
              maxlength="120"
              [value]="nomSaisi()"
              (input)="nomSaisi.set($any($event.target).value)"
            />
          </label>

          <!-- Les métiers viennent du référentiel de l'établissement (FONC-T03) : ses valeurs, dans son ordre. -->
          <ts-selection-referentiel type="profession" libelle="Métier" [(valeur)]="professionSaisie" />

          <label class="ts-champ__controle">
            <span class="ts-champ__intitule">Précision <span class="meta">(facultatif)</span></span>
            <input
              type="text"
              class="ts-champ__controle"
              maxlength="120"
              [value]="precisionSaisie()"
              (input)="precisionSaisie.set($any($event.target).value)"
            />
          </label>

          <button
            type="submit"
            class="ts-bouton ts-bouton--principal"
            [disabled]="profils.enEnregistrement()"
          >
            Enregistrer mon profil
          </button>
        </form>
      </section>
    }

    @if (enChargement()) {
      <div class="ts-squelette squelette"></div>
    } @else if (compte(); as detail) {
      <section class="ts-carte bloc" aria-label="Ce que vous pouvez faire">
        <h2>Ce que vous pouvez faire</h2>
        @if (detail.roles.length === 0) {
          <p class="vide">
            Aucune habilitation ne vous a encore été accordée. Adressez-vous à la personne qui vous
            a inscrit.
          </p>
        } @else {
          <ul class="roles">
            @for (role of detail.roles; track role.code) {
              <li class="role">
                <strong>{{ role.libelle }}</strong>
                <span>{{ role.portee }}</span>
              </li>
            }
          </ul>
        }
      </section>

      @if (detail.equipes.length > 0) {
        <section class="ts-carte bloc" aria-label="Mes équipes">
          <h2>Mes équipes</h2>
          <ul class="equipes">
            @for (equipe of detail.equipes; track equipe.identifiant) {
              <li>
                <strong>{{ equipe.libelle }}</strong>
                <span class="meta">{{ equipe.pointDeService }}</span>
              </li>
            }
          </ul>
        </section>
      }

      @if (detail.estUnUsager) {
        <section class="ts-carte bloc" aria-label="Qui a accès à mon suivi">
          <h2>Qui a accès à mon suivi</h2>
          <p class="precision">
            Votre équipe de soins y a toujours accès. Les personnes ci-dessous y ont accès parce que
            vous l'avez accepté — et vous pouvez le retirer à tout moment, sans avoir à vous
            justifier.
          </p>

          @if (detail.accesAccordes.length === 0) {
            <p class="vide">Vous n'avez autorisé personne d'autre que votre équipe de soins.</p>
          } @else {
            <ul class="acces">
              @for (acces of detail.accesAccordes; track acces.identifiant) {
                <li class="acces__ligne" [class.acces__ligne--retire]="!acces.actif">
                  <div>
                    <strong>{{ acces.beneficiaire }}</strong>
                    <span class="meta">
                      {{ acces.libelleType }} · autorisé le
                      {{ acces.accordeA | date: 'longDate' }}
                    </span>
                    <span class="meta">{{ resume(acces) }}</span>
                  </div>

                  @if (acces.actif) {
                    <button
                      type="button"
                      class="ts-bouton ts-bouton--danger"
                      [attr.aria-expanded]="enCoursDeRetrait() === acces.identifiant"
                      (click)="demanderLeRetrait(acces)"
                    >
                      Retirer<span class="ts-lecteur-ecran"> l'accès de {{ acces.beneficiaire }}</span>
                    </button>
                  } @else {
                    <span class="ts-badge ts-badge--neutre">
                      Retiré le {{ acces.revoqueA | date: 'longDate' }}
                    </span>
                  }

                  <!-- Confirmation dans la page plutôt qu'en boîte de dialogue du navigateur : le
                       texte qui rappelle ce que le retrait fait doit rester lisible pendant qu'on
                       écrit le motif, et une boîte native ne montre que sa propre phrase. -->
                  @if (enCoursDeRetrait() === acces.identifiant) {
                    <form class="retrait" (ngSubmit)="confirmerLeRetrait(acces)">
                      <p class="retrait__consequence">
                        {{ acces.beneficiaire }} ne verra plus votre suivi, dès la confirmation.
                        Vous pourrez l'autoriser de nouveau plus tard.
                      </p>
                      <label [attr.for]="'motif-' + acces.identifiant">
                        Motif <span class="meta">(facultatif — vous n'avez pas à vous justifier)</span>
                      </label>
                      <input
                        [id]="'motif-' + acces.identifiant"
                        name="motif"
                        type="text"
                        class="ts-champ__controle"
                        [value]="motif()"
                        (input)="motif.set($any($event.target).value)"
                        maxlength="500"
                      />
                      <div class="retrait__actions">
                        <button type="button" class="ts-bouton" (click)="annulerLeRetrait()">
                          Annuler
                        </button>
                        <button type="submit" class="ts-bouton ts-bouton--danger">
                          Confirmer le retrait
                        </button>
                      </div>
                    </form>
                  }
                </li>
              }
            </ul>
          }
        </section>
      }
    }

    <ts-second-facteur />
    <ts-questions-de-recuperation />
  `,
  styles: `
    :host {
      display: flex;
      flex-direction: column;
      gap: var(--ts-espace-5);
    }

    .entete {
      display: flex;
      flex-wrap: wrap;
      align-items: flex-start;
      justify-content: space-between;
      gap: var(--ts-espace-4);
    }

    .sous-titre {
      margin: var(--ts-espace-1) 0 0;
      color: var(--ts-texte-attenue);
    }

    .entete .ts-bouton {
      min-height: 44px;
    }

    .bloc {
      display: flex;
      flex-direction: column;
      gap: var(--ts-espace-3);
      padding: var(--ts-espace-4) var(--ts-espace-5);
    }

    .portrait {
      display: flex;
      flex-wrap: wrap;
      align-items: center;
      gap: var(--ts-espace-4);
    }

    .portrait__image,
    .portrait__vide {
      flex: none;
      width: 96px;
      height: 96px;
      border-radius: 50%;
      object-fit: cover;
      background: var(--ts-surface-attenuee);
      border: 1px solid var(--ts-bordure);
    }

    .portrait__vide {
      display: grid;
      place-items: center;
      font-size: var(--ts-taille-l);
      font-weight: var(--ts-graisse-moyenne);
      color: var(--ts-texte-attenue);
    }

    .portrait__actions {
      display: flex;
      flex-wrap: wrap;
      align-items: center;
      gap: var(--ts-espace-3);
      min-width: 0;
    }

    .portrait__note {
      flex-basis: 100%;
      margin: 0;
      color: var(--ts-texte-attenue);
      font-size: var(--ts-taille-s);
    }

    /* Le champ de fichier natif ne se met pas en forme : il est masqué derrière son étiquette,
       qui reste un élément focalisable et annonçable — masquer le champ lui-même le rendrait
       inatteignable au clavier. */
    .fichier {
      position: relative;
      overflow: hidden;
      min-height: 44px;
    }

    .fichier input[type='file'] {
      position: absolute;
      inset: 0;
      opacity: 0;
      cursor: pointer;
    }

    .profil {
      display: flex;
      flex-direction: column;
      gap: var(--ts-espace-3);
      max-width: 32rem;
    }

    .profil .ts-bouton {
      align-self: flex-start;
      min-height: 44px;
    }

    .retrait {
      display: flex;
      flex-direction: column;
      gap: var(--ts-espace-2);
      flex-basis: 100%;
      margin-top: var(--ts-espace-3);
      padding: var(--ts-espace-3) var(--ts-espace-4);
      background: var(--ts-surface-attenuee);
      border-radius: var(--ts-rayon-s);
    }

    .retrait__consequence {
      margin: 0;
    }

    .retrait__actions {
      display: flex;
      flex-wrap: wrap;
      gap: var(--ts-espace-3);
    }

    .retrait__actions .ts-bouton {
      min-height: 44px;
    }

    .bloc h2 {
      margin: 0;
      font-size: var(--ts-taille-m);
    }

    .mot-de-passe {
      display: grid;
      gap: var(--ts-espace-4);
      max-width: 28rem;
    }

    .champ {
      display: flex;
      flex-direction: column;
      gap: var(--ts-espace-1);
      min-width: 0;
    }

    .champ > label {
      font-size: var(--ts-taille-s);
      font-weight: var(--ts-graisse-moyenne);
    }

    .identite {
      display: grid;
      grid-template-columns: repeat(auto-fit, minmax(min(14rem, 100%), 1fr));
      gap: var(--ts-espace-3);
      margin: 0;
    }

    .identite dt,
    .meta {
      color: var(--ts-texte-attenue);
      font-size: var(--ts-taille-xs);
      text-transform: uppercase;
      letter-spacing: 0.04em;
    }

    .identite dd {
      margin: 2px 0 0;
      overflow-wrap: anywhere;
    }

    .meta {
      display: block;
      text-transform: none;
      letter-spacing: normal;
      font-size: var(--ts-taille-s);
    }

    .roles,
    .equipes,
    .acces {
      list-style: none;
      margin: 0;
      padding: 0;
      display: flex;
      flex-direction: column;
      gap: var(--ts-espace-3);
    }

    .role {
      display: flex;
      flex-direction: column;
      gap: 2px;
      padding: var(--ts-espace-3);
      border-left: 3px solid var(--ts-accent);
      background: var(--ts-surface-attenuee);
      border-radius: var(--ts-rayon-s);
    }

    .role span {
      color: var(--ts-texte-attenue);
      font-size: var(--ts-taille-s);
      max-width: 72ch;
    }

    .acces__ligne {
      display: flex;
      flex-wrap: wrap;
      align-items: center;
      justify-content: space-between;
      gap: var(--ts-espace-3);
      padding: var(--ts-espace-3);
      border: 1px solid var(--ts-bordure);
      border-radius: var(--ts-rayon-m);
    }

    /* Un accès retiré reste visible : le masquer donnerait à croire qu'il n'a jamais existé, alors
       que la trace de ce qui a été accordé puis retiré fait partie du dossier. */
    /* Pas d'opacité : elle rapproche le texte de son fond et fait tomber le contraste sous
       4,5:1 — un accès retiré doit rester lisible, c'est même ce que l'usager vient relire. La
       mise en retrait passe donc par le fond et une barre latérale, qui ne touchent pas au texte. */
    .acces__ligne--retire {
      background: var(--ts-surface-attenuee);
      border-left: 3px solid var(--ts-bordure-forte);
      padding-left: var(--ts-espace-3);
      border-radius: var(--ts-rayon-s);
    }

    .acces__ligne .ts-bouton {
      min-height: 44px;
    }

    .precision,
    .vide {
      margin: 0;
      color: var(--ts-texte-attenue);
      font-size: var(--ts-taille-s);
      max-width: 72ch;
    }

    .squelette {
      height: 10rem;
    }
  `,
})
export class MonCompteEcran implements OnInit {
  protected readonly contexte = inject(ContexteUtilisateur);

  private readonly http = inject(HttpClient);
  private readonly session = inject(Session);
  private readonly routeur = inject(Router);
  private readonly notifications = inject(Notifications);

  private readonly detail = signal<MonCompte | null>(null);
  private readonly retraitDemande = signal<string | null>(null);

  protected readonly profils = inject(ServiceProfil);
  protected readonly nomSaisi = signal('');
  /** Identifiant de la valeur du référentiel « profession » ; la liste choisit la première à défaut. */
  protected readonly professionSaisie = signal<string | null>(null);
  protected readonly precisionSaisie = signal('');

  protected readonly enCoursDeRetrait = this.retraitDemande.asReadonly();
  protected readonly motif = signal('');
  protected readonly ancienMotDePasse = signal('');
  protected readonly nouveauMotDePasse = signal('');
  protected readonly annonceMotDePasse = signal('');
  private readonly chargement = signal(true);

  protected readonly compte = this.detail.asReadonly();
  protected readonly enChargement = this.chargement.asReadonly();

  async ngOnInit(): Promise<void> {
    await Promise.all([this.charger(), this.profils.charger()]);
    this.recopierLeProfil();
  }

  /** Le bouton n'est actif que si les deux champs sont remplis et le nouveau assez long. */
  protected motDePasseSaisissable(): boolean {
    return this.ancienMotDePasse().length > 0 && this.nouveauMotDePasse().length >= 12;
  }

  /**
   * Change le mot de passe.
   *
   * <p>Les deux champs sont vidés dans tous les cas, succès comme échec : un mot de passe qui
   * demeure dans un champ après un refus finit copié dans le suivant, et le navigateur le propose
   * ensuite ailleurs.
   */
  protected async changerLeMotDePasse(): Promise<void> {
    try {
      await firstValueFrom(
        this.http.post<void>(urlApi('/api/session/mot-de-passe'), {
          ancien: this.ancienMotDePasse(),
          nouveau: this.nouveauMotDePasse(),
        }),
      );
      this.notifications.succes('Mot de passe changé.');
      this.annonceMotDePasse.set('Votre mot de passe a été changé.');
    } catch {
      this.annonceMotDePasse.set("Le mot de passe n'a pas été changé.");
    } finally {
      this.ancienMotDePasse.set('');
      this.nouveauMotDePasse.set('');
    }
  }

  protected seDeconnecter(): void {
    this.session.terminer();
    void this.routeur.navigate(['/connexion']);
  }

  /** Résumé lisible de ce qu'un accès permet, plutôt que trois cases à cocher à interpréter. */
  protected resume(acces: AccesAccorde): string {
    const permis: string[] = [];
    if (acces.consultation) {
      permis.push('voir votre suivi');
    }
    if (acces.saisie) {
      permis.push('transmettre une mesure pour vous');
    }
    if (acces.notifications) {
      permis.push('être prévenu');
    }
    return permis.length === 0 ? 'Aucun accès en cours' : `Peut ${permis.join(', ')}.`;
  }

  protected demanderLeRetrait(acces: AccesAccorde): void {
    this.retraitDemande.set(acces.identifiant);
    this.motif.set('');
  }

  protected annulerLeRetrait(): void {
    this.retraitDemande.set(null);
  }

  protected async confirmerLeRetrait(acces: AccesAccorde): Promise<void> {
    try {
      await firstValueFrom(
        this.http.post(
          urlApi(`/api/suivis/consentements/${encodeURIComponent(acces.identifiant)}/revocation`),
          { motif: this.motif().trim() || "Retiré par l'usager" },
        ),
      );
      this.retraitDemande.set(null);
      this.notifications.succes(
        'Accès retiré',
        `${acces.beneficiaire} ne voit plus votre suivi. Le changement est immédiat.`,
      );
      await this.charger();
    } catch {
      // L'intercepteur d'erreurs a déjà informé de l'échec.
    }
  }

  /** Initiales, à défaut de photo : deux lettres valent mieux qu'un carré vide. */
  protected initiales(nom: string): string {
    return nom
      .split(/[\s.-]+/)
      .filter((morceau) => morceau.length > 0)
      .slice(0, 2)
      .map((morceau) => morceau[0]?.toUpperCase() ?? '')
      .join('');
  }

  protected async choisirLaPhoto(evenement: Event): Promise<void> {
    const champ = evenement.target as HTMLInputElement;
    const fichier = champ.files?.[0];
    if (!fichier) {
      return;
    }
    await this.profils.deposerLaPhoto(fichier);
    // Le champ est vidé : sans cela, choisir deux fois le même fichier n'émettrait pas de second
    // événement, et une nouvelle tentative après un refus resterait sans effet.
    champ.value = '';
  }

  protected async retirerLaPhoto(): Promise<void> {
    await this.profils.retirerLaPhoto();
  }

  protected async enregistrerLeProfil(): Promise<void> {
    await this.profils.decrire(
      this.nomSaisi().trim(),
      this.professionSaisie(),
      this.precisionSaisie(),
    );
    this.recopierLeProfil();
  }

  private recopierLeProfil(): void {
    const profil = this.profils.profil();
    if (!profil) {
      return;
    }
    this.nomSaisi.set(profil.nomAffichage);
    this.professionSaisie.set(profil.profession);
    this.precisionSaisie.set(profil.precisionProfession ?? '');
  }

  private async charger(): Promise<void> {
    this.chargement.set(true);
    try {
      this.detail.set(await firstValueFrom(this.http.get<MonCompte>(urlApi('/api/mon-compte'))));
    } catch {
      this.detail.set(null);
    } finally {
      this.chargement.set(false);
    }
  }
}
