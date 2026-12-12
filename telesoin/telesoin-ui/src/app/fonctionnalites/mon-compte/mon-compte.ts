import { DateRegionale } from '../../noyau/formats-regionaux';
import { FormsModule } from '@angular/forms';
import { HttpClient } from '@angular/common/http';
import { QuestionsDeRecuperation } from './questions-de-recuperation';
import { SecondFacteur } from './second-facteur';
import { LangueDuProfil } from './langue-du-profil';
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
import { libellesDeLEcran } from '../../noyau/libelles';
import { LIBELLES_MON_COMPTE } from './libelles-mon-compte';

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
  imports: [DateRegionale, FormsModule, PhotoDeProfil, SecondFacteur, LangueDuProfil, QuestionsDeRecuperation, SelectionReferentiel],
  template: `
    <section class="entete">
      <div>
        <h1>{{ t('ecran.mon-compte.mon-compte') }}</h1>
        <p class="sous-titre">{{ t('ecran.mon-compte.ce-que-la-plateforme-sait-de-vous') }}</p>
      </div>
      <button type="button" class="ts-bouton" (click)="seDeconnecter()">{{ t('ecran.mon-compte.se-deconnecter') }}</button>
    </section>

    @if (contexte.utilisateur(); as utilisateur) {
      <section class="ts-carte bloc" [attr.aria-label]="t('ecran.mon-compte.identite')">
        <h2>{{ t('ecran.mon-compte.identite') }}</h2>
        <dl class="identite">
          <div><dt>{{ t('ecran.mon-compte.nom') }}</dt><dd>{{ utilisateur.nomAffichage }}</dd></div>
          <div>
            <dt>{{ t('ecran.mon-compte.identifiant') }}</dt>
            <dd class="ts-chiffres">{{ utilisateur.identifiant }}</dd>
          </div>
          <div><dt>{{ t('ecran.mon-compte.etablissement') }}</dt><dd>{{ utilisateur.nomEtablissement }}</dd></div>
        </dl>
        <!-- Critère 1.2 (ADR-0120) : la langue de l'interface, retenue au profil. -->
        <ts-langue-du-profil />
      </section>
    }

    <section class="ts-carte bloc" [attr.aria-label]="t('ecran.mon-compte.mot-de-passe')">
      <h2>{{ t('ecran.mon-compte.mon-mot-de-passe') }}</h2>
      <p class="precision">
        {{ t('ecran.mon-compte.douze-caracteres-au-minimum-le-changer-met-fin') }}
      </p>

      <p class="ts-lecteur-ecran" role="status">{{ annonceMotDePasse() }}</p>

      <form class="mot-de-passe" (ngSubmit)="changerLeMotDePasse()">
        <div class="champ">
          <label for="ancien-mot-de-passe">{{ t('ecran.mon-compte.mot-de-passe-actuel') }}</label>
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
          <label for="nouveau-mot-de-passe">{{ t('ecran.mon-compte.nouveau-mot-de-passe') }}</label>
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
            {{ t('ecran.mon-compte.douze-caracteres-au-minimum-une-phrase-dont') }}
          </span>
        </div>

        <button type="submit" class="ts-bouton" [disabled]="!motDePasseSaisissable()">
          {{ t('ecran.mon-compte.changer-mon-mot-de-passe') }}
        </button>
      </form>
    </section>

    <!-- Ce que les autres voient de moi. Un usager âgé qui reçoit un appel de « inf.tremblay »
         ne sait pas qui l'appelle ; un visage et « Infirmière Tremblay, infirmière » le lui
         disent. C'est la différence entre décrocher et laisser sonner. -->
    @if (profils.profil(); as profil) {
      <section class="ts-carte bloc" [attr.aria-label]="t('ecran.mon-compte.ce-que-les-autres-voient-de-moi')">
        <h2>{{ t('ecran.mon-compte.ce-que-les-autres-voient-de-moi') }}</h2>
        <p class="precision">
          {{ t('ecran.mon-compte.votre-nom-votre-metier-et-votre-photo') }}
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
              {{ t(profil.avecPhoto ? 'ecran.mon-compte.changer-la-photo' : 'ecran.mon-compte.ajouter-une-photo') }}
              <input
                type="file"
                accept="image/png,image/jpeg,image/gif,image/bmp"
                (change)="choisirLaPhoto($event)"
              />
            </label>
            @if (profil.avecPhoto) {
              <button type="button" class="ts-bouton" (click)="retirerLaPhoto()">
                {{ t('ecran.mon-compte.retirer-la-photo') }}
              </button>
            }
            <p class="portrait__note">
              {{ t('ecran.mon-compte.la-photo-est-recadree-et-re-encodee-l-heure') }}
            </p>
          </div>
        </div>

        <form class="profil" (ngSubmit)="enregistrerLeProfil()">
          <label class="ts-champ__controle">
            <span class="ts-champ__intitule">{{ t('ecran.mon-compte.nom-affiche') }}</span>
            <input
              type="text"
              class="ts-champ__controle"
              maxlength="120"
              [value]="nomSaisi()"
              (input)="nomSaisi.set($any($event.target).value)"
            />
          </label>

          <!-- Les métiers viennent du référentiel de l'établissement (FONC-T03) : ses valeurs, dans son ordre. -->
          <ts-selection-referentiel type="profession" [libelle]="t('ecran.mon-compte.metier')" [(valeur)]="professionSaisie" />

          <label class="ts-champ__controle">
            <span class="ts-champ__intitule">{{ t('ecran.mon-compte.precision') }} <span class="meta">{{ t('ecran.mon-compte.facultatif') }}</span></span>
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
            {{ t('ecran.mon-compte.enregistrer-mon-profil') }}
          </button>
        </form>
      </section>
    }

    @if (enChargement()) {
      <div class="ts-squelette squelette"></div>
    } @else if (compte(); as detail) {
      <section class="ts-carte bloc" [attr.aria-label]="t('ecran.mon-compte.ce-que-vous-pouvez-faire')">
        <h2>{{ t('ecran.mon-compte.ce-que-vous-pouvez-faire') }}</h2>
        @if (detail.roles.length === 0) {
          <p class="vide">
            {{ t('ecran.mon-compte.aucune-habilitation-ne-vous-a-encore-ete') }}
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
        <section class="ts-carte bloc" [attr.aria-label]="t('ecran.mon-compte.mes-equipes')">
          <h2>{{ t('ecran.mon-compte.mes-equipes') }}</h2>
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
        <section class="ts-carte bloc" [attr.aria-label]="t('ecran.mon-compte.qui-a-acces-a-mon-suivi')">
          <h2>{{ t('ecran.mon-compte.qui-a-acces-a-mon-suivi') }}</h2>
          <p class="precision">
            {{ t('ecran.mon-compte.votre-equipe-de-soins-y-a-toujours-acces') }}
          </p>

          @if (detail.accesAccordes.length === 0) {
            <p class="vide">{{ t('ecran.mon-compte.vous-n-avez-autorise-personne-d-autre') }}</p>
          } @else {
            <ul class="acces">
              @for (acces of detail.accesAccordes; track acces.identifiant) {
                <li class="acces__ligne" [class.acces__ligne--retire]="!acces.actif">
                  <div>
                    <strong>{{ acces.beneficiaire }}</strong>
                    <span class="meta">
                      {{ t('ecran.mon-compte.autorise', { libelleType: acces.libelleType, accordeA: (acces.accordeA | date: 'longDate') }) }}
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
                      {{ t('ecran.mon-compte.retirer') }}<span class="ts-lecteur-ecran"> {{ t('ecran.mon-compte.l-acces', { beneficiaire: acces.beneficiaire }) }}</span>
                    </button>
                  } @else {
                    <span class="ts-badge ts-badge--neutre">
                      {{ t('ecran.mon-compte.retire', { revoqueA: (acces.revoqueA | date: 'longDate') }) }}
                    </span>
                  }

                  <!-- Confirmation dans la page plutôt qu'en boîte de dialogue du navigateur : le
                       texte qui rappelle ce que le retrait fait doit rester lisible pendant qu'on
                       écrit le motif, et une boîte native ne montre que sa propre phrase. -->
                  @if (enCoursDeRetrait() === acces.identifiant) {
                    <form class="retrait" (ngSubmit)="confirmerLeRetrait(acces)">
                      <p class="retrait__consequence">
                        {{ t('ecran.mon-compte.ne-verra-plus-votre-suivi-des-la-confirmation', { beneficiaire: acces.beneficiaire }) }}
                      </p>
                      <label [attr.for]="'motif-' + acces.identifiant">
                        {{ t('ecran.mon-compte.motif') }} <span class="meta">{{ t('ecran.mon-compte.facultatif-vous-n-avez-pas-a-vous-justifier') }}</span>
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
                          {{ t('ecran.mon-compte.annuler') }}
                        </button>
                        <button type="submit" class="ts-bouton ts-bouton--danger">
                          {{ t('ecran.mon-compte.confirmer-le-retrait') }}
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

    <ts-second-facteur
      [impose]="contexte.possedeUnDes('ROLE_TS_PARTENAIRE', 'ROLE_TS_ADMINISTRATION', 'ROLE_TS_SUPER_ADMIN')"
    />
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
  protected readonly t = libellesDeLEcran(LIBELLES_MON_COMPTE);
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
      this.notifications.succes(this.t('ecran.mon-compte.mot-de-passe-change'));
      this.annonceMotDePasse.set(this.t('ecran.mon-compte.votre-mot-de-passe-a-ete-change'));
    } catch {
      this.annonceMotDePasse.set(this.t('ecran.mon-compte.le-mot-de-passe-n-a-pas-ete-change'));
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
      permis.push(this.t('ecran.mon-compte.voir-votre-suivi'));
    }
    if (acces.saisie) {
      permis.push(this.t('ecran.mon-compte.transmettre-une-mesure-pour-vous'));
    }
    if (acces.notifications) {
      permis.push(this.t('ecran.mon-compte.etre-prevenu'));
    }
    return permis.length === 0 ? this.t('ecran.mon-compte.aucun-acces-en-cours') : this.t('ecran.mon-compte.peut', { permis: permis.join(', ') });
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
          { motif: this.motif().trim() || this.t('ecran.mon-compte.retire-par-l-usager') },
        ),
      );
      this.retraitDemande.set(null);
      this.notifications.succes(
        this.t('ecran.mon-compte.acces-retire'),
        this.t('ecran.mon-compte.ne-voit-plus-votre-suivi-le-changement', { beneficiaire: acces.beneficiaire }),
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
