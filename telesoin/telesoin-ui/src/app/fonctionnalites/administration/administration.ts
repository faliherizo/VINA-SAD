import {
  ChangeDetectionStrategy,
  Component,
  OnInit,
  computed,
  inject,
  signal,
} from '@angular/core';

import { ContexteUtilisateur } from '../../noyau/contexte-utilisateur';
import { Dialogue } from '../../partage/dialogue';
import { ServiceComptes } from './service-comptes';
import { libellesDeLEcran, Traduction } from '../../noyau/libelles';
import { LIBELLES_ADMINISTRATION } from './libelles-administration';
import { Pagination } from '../../partage/pagination';
import { PaginationLocale } from '../../partage/pagination-locale';
import { ChampAutocompletion, Suggestion } from '../../partage/champ-autocompletion';
import { LiaisonEntra } from './liaison-entra';
import { LIBELLES_LIAISON_ENTRA } from './libelles-liaison-entra';
import { ServiceLiaisonsEntra } from './service-liaisons-entra';

/**
 * Rôles qu'une administration ouvre. Deux n'en font pas partie, et le serveur les refuserait de toute façon :
 * l'exploitation de la plateforme, qui traverse les établissements, et l'usager, dont le compte s'ouvre par une
 * invitation à usage unique depuis son dossier (US-641, ADR-0244) — cet écran ne connaît pas la fiche.
 */
const ROLES_ACCORDABLES = (traduire: Traduction<keyof typeof LIBELLES_ADMINISTRATION>) => ([
  { code: 'ROLE_TS_INTERVENANT', get libelle() { return traduire('ecran.administration.intervenant-clinique'); } },
  { code: 'ROLE_TS_INSCRIPTION', get libelle() { return traduire('ecran.administration.inscription-au-suivi'); } },
  { code: 'ROLE_TS_PILOTAGE', get libelle() { return traduire('ecran.administration.pilotage-clinique'); } },
  { code: 'ROLE_TS_PARC', get libelle() { return traduire('ecran.administration.gestion-du-parc'); } },
  { code: 'ROLE_TS_EXTRACTION', get libelle() { return traduire('ecran.administration.extraction-des-donnees'); } },
  { code: 'ROLE_TS_MILIEU_VIE', get libelle() { return traduire('ecran.administration.personnel-de-milieu-de-vie'); } },
  { code: 'ROLE_TS_PARTENAIRE', get libelle() { return traduire('ecran.administration.partenaire-du-reseau'); } },
  { code: 'ROLE_TS_ADMINISTRATION', get libelle() { return traduire('ecran.administration.administration-des-comptes'); } },
] as const);

/**
 * Comptes de l'établissement.
 *
 * <p>Le rôle d'exploitant de la plateforme ne figure pas dans la liste des rôles accordables, et le
 * serveur le refuserait de toute façon : il traverse les établissements, une administration non.
 * L'omettre ici évite d'offrir un choix qui serait rejeté — mais ce n'est pas là que tient la
 * garantie.
 */
@Component({
  selector: 'ts-administration',
  changeDetection: ChangeDetectionStrategy.OnPush,
  imports: [Pagination, Dialogue, ChampAutocompletion, LiaisonEntra],
  template: `
    <header class="ts-entete-page">
      <div class="ts-entete-page__titre">
        <h1>{{ t('ecran.administration.comptes-de-l-etablissement') }}</h1>
        <p class="ts-entete-page__precision">
          {{ t('ecran.administration.vous-ouvrez-et-fermez-les-acces-de-votre', { nomEtablissement: nomEtablissement() }) }}
        </p>
      </div>
    </header>

    <section class="ts-carte bloc" aria-labelledby="titre-ouverture">
      <div class="ts-carte__entete">
        <h2 id="titre-ouverture">{{ t('ecran.administration.ouvrir-un-compte') }}</h2>
      </div>
      <div class="ts-carte__corps">
        <div class="rangee">
          <div class="ts-champ">
            <label class="ts-champ__intitule" for="identifiant">{{ t('ecran.administration.identifiant-de-connexion') }}</label>
            <input
              id="identifiant"
              class="ts-champ__controle"
              [value]="identifiant()"
              (input)="identifiant.set($any($event.target).value)"
              [attr.placeholder]="t('ecran.administration.prenom-nom')"
              spellcheck="false"
            />
          </div>
          <ts-champ-autocompletion
            identifiant="nom-affiche"
            [intitule]="t('ecran.administration.nom-affiche')"
            [indication]="t('ecran.administration.tremblay-julie')"
            [rechercher]="chercherDesComptesSemblables"
            [valeur]="nomAffichage()"
            (valeurChange)="nomAffichage.set($event)"
          />
          <div class="ts-champ">
            <label class="ts-champ__intitule" for="mot-de-passe">{{ t('ecran.administration.mot-de-passe-initial') }}</label>
            <input
              id="mot-de-passe"
              class="ts-champ__controle"
              type="password"
              [value]="motDePasse()"
              (input)="motDePasse.set($any($event.target).value)"
              autocomplete="new-password"
            />
          </div>
        </div>

        <!-- La zone d'état existe avant l'avertissement : un lecteur d'écran n'annonce que ce qui change en elle. -->
        <div role="status" class="homonyme">
          @if (homonyme(); as existant) {
            <p class="ts-avis ts-avis--avertissement">
              {{ t('ecran.administration.un-compte-porte-deja-ce-nom', { identifiant: existant.identifiant }) }}
            </p>
          }
        </div>

        <fieldset class="roles" aria-describedby="usager-par-invitation">
          <legend>{{ t('ecran.administration.habilitations') }}</legend>
          @for (role of rolesAccordables; track role.code) {
            <label class="role">
              <input
                type="checkbox"
                [checked]="roles().includes(role.code)"
                (change)="basculer(role.code)"
              />
              <span>{{ role.libelle }}</span>
            </label>
          }
        </fieldset>
        <p id="usager-par-invitation" class="precision">
          {{ t('ecran.administration.le-compte-d-un-usager-s-ouvre-par-invitation') }}
        </p>

        <p class="precision">
          {{ t('ecran.administration.le-mot-de-passe-initial-est-connu-de-deux') }}
        </p>

        <button
          type="button"
          class="ts-bouton ts-bouton--principal"
          [disabled]="!estComplet()"
          (click)="ouvrir()"
        >
          {{ t('ecran.administration.ouvrir-le-compte') }}
        </button>
      </div>
    </section>

    <section class="ts-carte bloc" aria-labelledby="titre-liste">
      <div class="ts-carte__entete">
        <h2 id="titre-liste">{{ t('ecran.administration.comptes-existants') }}</h2>
        <span class="ts-etiquette">{{ t('ecran.administration.actif', { actifs: service.actifs() }) }}</span>
      </div>
      <div class="ts-carte__corps">
        @if (service.enChargement()) {
          <div class="ts-squelette" style="height: 10rem"></div>
        } @else if (service.comptes().length === 0) {
          <p class="vide">{{ t('ecran.administration.aucun-compte-pour-l-instant') }}</p>
        } @else {
          <div class="tableau-defilant">
            <table>
              <caption class="ts-lecteur-ecran">
                {{ t('ecran.administration.comptes-de-l-etablissement-lignes', { comptes: service.comptes().length }) }}
              </caption>
              <thead>
                <tr>
                  <th scope="col">{{ t('ecran.administration.identifiant') }}</th>
                  <th scope="col">{{ t('ecran.administration.nom-affiche') }}</th>
                  <th scope="col">{{ t('ecran.administration.habilitations') }}</th>
                  <th scope="col">{{ t('ecran.administration.etat') }}</th>
                  <th scope="col">
                    <span class="ts-lecteur-ecran">{{ t('ecran.administration.actions') }}</span>
                  </th>
                </tr>
              </thead>
              <tbody>
                @for (compte of pagesDesComptes.elements(); track compte.identifiant) {
                  <tr>
                    <td class="ts-chiffres">{{ compte.identifiant }}</td>
                    <td>{{ compte.nomAffichage }}</td>
                    <td class="habilitations">{{ libelles(compte.roles) }}</td>
                    <td>
                      <span class="ts-badge" [class.ts-badge--urgente]="!compte.actif">
                        {{ t(compte.actif ? 'ecran.administration.actif-2' : 'ecran.administration.ferme') }}
                      </span>
                      @if (compte.verrouille) {
                        <span class="ts-badge ts-badge--urgente">{{ t('ecran.administration.verrouille') }}</span>
                      }
                      @if (liaisons.estEnAttente(compte.identifiant)) {
                        <span class="ts-badge">{{ tl('ecran.liaison-entra.badge-en-attente') }}</span>
                      }
                    </td>
                    <td class="actions">
                      @if (compte.actif) {
                        <button
                          type="button"
                          class="ts-bouton ts-bouton--compact"
                          (click)="service.desactiver(compte.identifiant)"
                        >
                          {{ t('ecran.administration.fermer') }}<span class="ts-lecteur-ecran"> — {{ compte.identifiant }}</span>
                        </button>
                      } @else {
                        <button
                          type="button"
                          class="ts-bouton ts-bouton--compact"
                          (click)="service.reactiver(compte.identifiant)"
                        >
                          {{ t('ecran.administration.rouvrir') }}<span class="ts-lecteur-ecran"> — {{ compte.identifiant }}</span>
                        </button>
                      }
                      <!--
                        La réinitialisation manquait, et c'était le geste le plus demandé d'un
                        écran d'administration : un compte verrouillé après cinq échecs se
                        débloque en attendant quinze minutes, mais un mot de passe oublié ne se
                        débloque pas tout seul. Sans ce bouton, la seule issue était de fermer le
                        compte et d'en ouvrir un autre — ce qui change l'identifiant de la
                        personne et rompt le fil de ses actions au journal.
                      -->
                      <button
                        type="button"
                        class="ts-bouton ts-bouton--compact"
                        (click)="basculerLaReinitialisation(compte.identifiant)"
                      >
                        {{ t('ecran.administration.reinitialiser') }}<span class="ts-lecteur-ecran">
                          — {{ compte.identifiant }}</span
                        >
                      </button>

                      <!--
                        Désarmer le second facteur : le téléphone perdu, cassé, ou la personne
                        partie sans le retirer. Sans ce geste, elle resterait enfermée hors de son
                        compte pour toujours.

                        C'est aussi le point faible assumé du dispositif — il ramène le compte au
                        mot de passe seul —, d'où sa journalisation, et d'où l'absence de geste
                        symétrique : personne ne peut *inscrire* un facteur à la place d'autrui,
                        car il pourrait alors s'y substituer.
                      -->
                      <!--
                        Vérifier l'identité avant de rétablir un accès.

                        Le verdict n'ouvre rien : il est journalisé, et c'est là tout son objet —
                        la trace dira si l'identité avait été vérifiée avant qu'un mot de passe soit
                        réinitialisé. C'est ce qui distingue une récupération assistée d'une remise
                        à zéro sur simple appel téléphonique.
                      -->
                      <button
                        type="button"
                        class="ts-bouton ts-bouton--compact"
                        (click)="ouvrirLaVerification(compte.identifiant)"
                      >
                        {{ t('ecran.administration.verifier-l-identite') }}<span class="ts-lecteur-ecran">
                          — {{ compte.identifiant }}</span
                        >
                      </button>

                      <!--
                        ADR-0261 : la personne qui travaille aussi dans un autre établissement du même locataire
                        Entra ID; son UPN y désigne déjà son autre compte. L'administration prépare ici l'identité
                        qui ouvrira celui-ci.
                      -->
                      <button
                        type="button"
                        class="ts-bouton ts-bouton--compact"
                        (click)="liaisonOuverte.set(compte.identifiant)"
                      >
                        {{ tl('ecran.liaison-entra.ouvrir') }}<span class="ts-lecteur-ecran">
                          — {{ compte.identifiant }}</span
                        >
                      </button>

                      <button
                        type="button"
                        class="ts-bouton ts-bouton--compact ts-bouton--danger"
                        (click)="retirerLeSecondFacteur(compte.identifiant)"
                      >
                        {{ t('ecran.administration.desarmer-le-second-facteur') }}<span class="ts-lecteur-ecran">
                          — {{ compte.identifiant }}</span
                        >
                      </button>
                    </td>
                  </tr>
                }
              </tbody>
            </table>
            <ts-pagination [pagination]="pagesDesComptes" [objet]="t('ecran.administration.comptes-de-l-etablissement-lignes', { comptes: service.comptes().length })" />

            <!--
      La réinitialisation quitte le tableau des comptes, pour la même raison qu'ailleurs : un
      formulaire inséré entre deux lignes décale la liste, et l'on tape un mot de passe provisoire
      sans plus voir à quel compte il se rapporte.
    -->
            <ts-dialogue
              [titre]="t('ecran.administration.verifier-l-identite-2')"
              [ouvert]="verificationOuverte() !== null"
              (ferme)="fermerLaVerification()"
            >
              @if (verificationOuverte(); as identifiant) {
                <p class="dialogue__contexte">{{ identifiant }}</p>
                <p class="precision">
                  {{ t('ecran.administration.posez-ces-questions-a-la-personne-au-telephone') }}
                </p>

                @if (enoncesDeVerification().length === 0) {
                  <p class="ts-avis ts-avis--avertissement" role="status">
                    {{ t('ecran.administration.cette-personne-n-a-pas-redige-de-questions') }}
                  </p>
                } @else {
                  <form class="verification" (submit)="verifier($event, identifiant)">
                    @for (enonce of enoncesDeVerification(); track $index) {
                      <label class="ts-champ">
                        <span class="ts-champ__intitule" [attr.for]="'reponse-' + $index">
                          {{ enonce }}
                        </span>
                        <input
                          [id]="'reponse-' + $index"
                          class="ts-champ__controle"
                          autocomplete="off"
                          [value]="reponsesDeVerification()[$index]"
                          (input)="changerLaReponse($index, $event)"
                        />
                      </label>
                    }
                    <button type="submit" class="ts-bouton ts-bouton--principal">
                      {{ t('ecran.administration.verifier-les-reponses') }}
                    </button>
                  </form>
                }

                @if (verdict(); as resultat) {
                  <p
                    class="ts-avis"
                    [class.ts-avis--information]="resultat === 'concordent'"
                    [class.ts-avis--avertissement]="resultat !== 'concordent'"
                    role="status"
                  >
                    {{ t(resultat === 'concordent' ? 'ecran.administration.les-reponses-concordent-la-verification' : 'ecran.administration.les-reponses-ne-concordent-pas-n-ouvrez-pas') }}
                  </p>
                }
              }
            </ts-dialogue>

            <ts-dialogue
              [titre]="tl('ecran.liaison-entra.titre')"
              [ouvert]="liaisonOuverte() !== null"
              (ferme)="liaisonOuverte.set(null)"
            >
              @if (liaisonOuverte(); as identifiant) {
                <p class="dialogue__contexte">{{ identifiant }}</p>
                <ts-liaison-entra [compte]="identifiant" />
              }
            </ts-dialogue>

            <ts-dialogue
              [titre]="t('ecran.administration.reinitialiser-le-mot-de-passe')"
              [ouvert]="reinitialisationOuverte() !== null"
              (ferme)="fermerLaReinitialisation()"
            >
              @if (compteAReinitialiser(); as compte) {
                <p class="dialogue__contexte">
                  {{ compte.identifiant }} — {{ compte.nomAffichage }}
                </p>
                <form
                  class="reinitialisation__forme"
                  (submit)="reinitialiser($event, compte.identifiant)"
                >
                  <label class="ts-champ">
                    <span class="ts-champ__intitule" for="mdp-reinitialisation">
                      {{ t('ecran.administration.mot-de-passe-provisoire-12-caracteres-au-moins') }}
                    </span>
                    <input
                      id="mdp-reinitialisation"
                      type="password"
                      class="ts-champ__controle"
                      name="motDePasseInitial"
                      required
                      minlength="12"
                      autocomplete="new-password"
                      [value]="motDePasseProvisoire()"
                      (input)="changerLeMotDePasseProvisoire($event)"
                    />
                  </label>
                  <!-- Provisoire au sens propre : le compte devra le changer à sa
               prochaine ouverture de session. Une administratrice qui connaît le
               mot de passe durable d'un intervenant pourrait agir en son nom. -->
                  <p class="reinitialisation__note">
                    {{ t('ecran.administration.la-personne-devra-le-changer-des-sa-prochaine') }}
                  </p>
                  <button
                    type="submit"
                    class="ts-bouton ts-bouton--principal"
                    [disabled]="motDePasseProvisoire().length < 12"
                  >
                    {{ t('ecran.administration.reinitialiser-2') }}
                  </button>
                </form>
              }
            </ts-dialogue>
          </div>
        }
      </div>
    </section>
  `,
  styles: `
    .bloc {
      margin-bottom: var(--ts-espace-5);
    }

    .rangee {
      display: flex;
      flex-wrap: wrap;
      gap: var(--ts-espace-3);
    }

    .rangee .ts-champ {
      flex: 1 1 15rem;
      min-width: 0;
    }

    .roles {
      display: flex;
      flex-wrap: wrap;
      gap: var(--ts-espace-2) var(--ts-espace-4);
      margin: var(--ts-espace-4) 0 0;
      padding: var(--ts-espace-3);
      border: 1px solid var(--ts-bordure);
      border-radius: var(--ts-rayon-m);
    }

    .roles legend {
      padding: 0 var(--ts-espace-2);
      font-size: var(--ts-taille-s);
      color: var(--ts-texte-attenue);
    }

    /* Cible confortable : ces cases s'atteignent au doigt sur la tablette d'un poste de soins. */
    .role {
      display: inline-flex;
      align-items: center;
      gap: var(--ts-espace-2);
      min-height: var(--ts-cible-min);
      cursor: pointer;
    }

    .role input {
      width: 24px;
      height: 24px;
    }

    .habilitations {
      overflow-wrap: anywhere;
    }

    .reinitialisation__forme {
      display: flex;
      flex-wrap: wrap;
      align-items: flex-end;
      gap: var(--ts-espace-3);
      padding: var(--ts-espace-3) 0;
    }

    .reinitialisation__forme .ts-champ {
      flex: 1 1 20rem;
      min-width: 0;
    }

    .reinitialisation__note {
      margin: 0;
      font-size: var(--ts-taille-s);
      color: var(--ts-texte-attenue);
    }

    .actions {
      display: flex;
      flex-wrap: wrap;
      gap: var(--ts-espace-2);
    }

    .homonyme:empty {
      display: none;
    }

    .homonyme {
      margin-top: var(--ts-espace-3);
    }

    .precision,
    .vide {
      margin: var(--ts-espace-3) 0;
      color: var(--ts-texte-attenue);
      font-size: var(--ts-taille-s);
    }

    .tableau-defilant {
      overflow-x: auto;
      contain: paint;
      min-width: 0;
      max-width: 100%;
    }
  `,
})
export class Administration implements OnInit {
  protected readonly t = libellesDeLEcran(LIBELLES_ADMINISTRATION);
  protected readonly tl = libellesDeLEcran(LIBELLES_LIAISON_ENTRA);
  protected readonly liaisons = inject(ServiceLiaisonsEntra);
  /** Le compte dont la liaison Entra ID se prépare, ou rien (ADR-0261). */
  protected readonly liaisonOuverte = signal<string | null>(null);
  protected readonly pagesDesComptes = new PaginationLocale(() => this.service.comptes());
  protected readonly service = inject(ServiceComptes);
  private readonly contexte = inject(ContexteUtilisateur);

  protected readonly rolesAccordables = ROLES_ACCORDABLES(this.t);

  protected readonly identifiant = signal('');
  protected readonly nomAffichage = signal('');
  protected readonly motDePasse = signal('');
  protected readonly roles = signal<readonly string[]>([]);

  /** Le compte qui porte déjà le nom saisi : l'ouverture reste permise (deux homonymes existent), mais avertie. */
  protected readonly homonyme = computed(() => this.service.homonyme(this.nomAffichage()));

  /** Les comptes déjà chargés suffisent : la liste de l'établissement est à l'écran (ADR-0206). */
  protected readonly chercherDesComptesSemblables = (saisie: string): Promise<readonly Suggestion[]> =>
    Promise.resolve(
      this.service.semblables(saisie).map((compte) => ({
        valeur: compte.nomAffichage,
        libelle: compte.nomAffichage,
        details: this.t(compte.actif ? 'ecran.administration.compte-deja-ouvert' : 'ecran.administration.compte-deja-ferme', {
          identifiant: compte.identifiant,
        }),
      })),
    );

  ngOnInit(): void {
    void this.service.charger();
    void this.liaisons.charger();
  }

  protected nomEtablissement(): string {
    return this.contexte.utilisateur()?.nomEtablissement ?? '';
  }

  protected basculer(code: string): void {
    this.roles.update((actuels) =>
      actuels.includes(code) ? actuels.filter((role) => role !== code) : [...actuels, code],
    );
  }

  protected estComplet(): boolean {
    return (
      this.identifiant().trim().length > 0 &&
      this.nomAffichage().trim().length > 0 &&
      this.motDePasse().length >= 12 &&
      this.roles().length > 0
    );
  }
  private readonly reinitialisationEnCours = signal<string | null>(null);
  protected readonly reinitialisationOuverte = this.reinitialisationEnCours.asReadonly();

  /**
   * Le compte que vise le dialogue, relu dans la liste plutôt que recopié à l'ouverture.
   *
   * <p>La liste se rafraîchit ; un instantané pris à l'ouverture montrerait un état périmé. Si le
   * compte en disparaît — il vient d'être fermé — le dialogue se vide plutôt que de proposer une
   * action devenue sans objet.
   */
  protected readonly compteAReinitialiser = computed(
    () =>
      this.service
        .comptes()
        .find((element) => element.identifiant === this.reinitialisationEnCours()) ?? null,
  );

  protected fermerLaReinitialisation(): void {
    this.reinitialisationEnCours.set(null);
  }
  private readonly motDePasseProvisoireSaisi = signal('');
  protected readonly motDePasseProvisoire = this.motDePasseProvisoireSaisi.asReadonly();

  private readonly verificationEnCours = signal<string | null>(null);
  protected readonly verificationOuverte = this.verificationEnCours.asReadonly();

  private readonly enonces = signal<readonly string[]>([]);
  protected readonly enoncesDeVerification = this.enonces.asReadonly();

  private readonly reponses = signal<readonly string[]>([]);
  protected readonly reponsesDeVerification = this.reponses.asReadonly();

  private readonly verdictCourant = signal<'concordent' | 'discordent' | null>(null);
  protected readonly verdict = this.verdictCourant.asReadonly();

  protected async ouvrirLaVerification(identifiant: string): Promise<void> {
    this.verdictCourant.set(null);
    this.verificationEnCours.set(identifiant);
    const lus = await this.service.enoncesDeRecuperation(identifiant);
    this.enonces.set(lus);
    this.reponses.set(lus.map(() => ''));
  }

  protected fermerLaVerification(): void {
    this.verificationEnCours.set(null);
    // Les réponses ne restent pas en mémoire : ce sont celles d'une autre personne, dites de vive
    // voix, et rien ne justifie de les garder après le verdict.
    this.reponses.set([]);
    this.verdictCourant.set(null);
  }

  protected changerLaReponse(rang: number, evenement: Event): void {
    const valeur = (evenement.target as HTMLInputElement).value;
    this.reponses.update((courantes) =>
      courantes.map((reponse, index) => (index === rang ? valeur : reponse)),
    );
  }

  protected async verifier(evenement: Event, identifiant: string): Promise<void> {
    evenement.preventDefault();
    const concordent = await this.service.verifierLIdentite(identifiant, this.reponses());
    this.verdictCourant.set(concordent ? 'concordent' : 'discordent');
  }

  protected async retirerLeSecondFacteur(identifiant: string): Promise<void> {
    await this.service.retirerLeSecondFacteur(identifiant);
  }

  protected basculerLaReinitialisation(identifiant: string): void {
    this.reinitialisationEnCours.update((courant) =>
      courant === identifiant ? null : identifiant,
    );
    this.motDePasseProvisoireSaisi.set('');
  }

  protected changerLeMotDePasseProvisoire(evenement: Event): void {
    this.motDePasseProvisoireSaisi.set((evenement.target as HTMLInputElement).value);
  }

  protected async reinitialiser(evenement: Event, identifiant: string): Promise<void> {
    evenement.preventDefault();
    await this.service.reinitialiser(identifiant, this.motDePasseProvisoireSaisi());
    this.reinitialisationEnCours.set(null);
    this.motDePasseProvisoireSaisi.set('');
  }

  protected async ouvrir(): Promise<void> {
    const ouvert = await this.service.creer(
      this.identifiant().trim(),
      this.nomAffichage().trim(),
      this.roles(),
      this.motDePasse(),
    );
    if (ouvert) {
      this.identifiant.set('');
      this.nomAffichage.set('');
      this.motDePasse.set('');
      this.roles.set([]);
    }
  }

  protected libelles(codes: readonly string[]): string {
    return codes
      .map((code) => ROLES_ACCORDABLES(this.t).find((role) => role.code === code)?.libelle ?? code)
      .join(', ');
  }
}
