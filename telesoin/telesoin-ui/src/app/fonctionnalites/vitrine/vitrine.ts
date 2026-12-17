import {
  ChangeDetectionStrategy,
  Component,
  Injector,
  afterNextRender,
  computed,
  inject,
  signal,
} from '@angular/core';
import { NgTemplateOutlet, ViewportScroller } from '@angular/common';
import { Router, RouterLink } from '@angular/router';

import { ContexteUtilisateur } from '../../noyau/contexte-utilisateur';
import { libellesDeLEcran } from '../../noyau/libelles';
import { LIBELLES_VITRINE } from './libelles-vitrine';
import {
  CasFilme,
  ActeDuFilm,
  CritereFilme,
  Manifeste,
  VideosDesExigences,
  adresseDuFichier,
} from './videos-des-exigences';

type EtatDeLaDemonstration = 'chargement' | 'absente' | 'disponible';

/** Les critères d'une section du Devis, dans l'ordre du manifeste. */
interface SectionFilmee {
  readonly numero: number;
  readonly titre: string;
  readonly criteres: readonly CritereFilme[];
}

/**
 * Page de présentation du produit.
 *
 * <p>Publique : c'est la première chose qu'on voit, avant toute connexion. Elle présente
 * <strong>le produit</strong> — ce qu'il fait, pour qui, et ce qui se passe quand on l'utilise —
 * et non la démarche commerciale qui l'a fait naître. Un visiteur qui arrive ici cherche à
 * comprendre l'outil, pas à lire une réponse à un appel d'offres.
 *
 * <p>Intégrée à l'application plutôt que déployée à côté : les jetons de conception, les
 * composants et les contrôles d'accessibilité sont les mêmes, et une vitrine qui dériverait du
 * produit finirait par annoncer autre chose que ce qu'on ouvre ensuite.
 *
 * <p>La démonstration est l'enregistrement des cas d'essai des exigences fonctionnelles (sections 1 à 12), joués
 * contre l'interface sur leurs données d'essai : un film complet, puis une vidéo par critère, chacune décrite à côté
 * d'elle et jamais dans l'image (ADR-0147). Une démonstration montée à la main vieillit en silence — celle-ci est
 * refaite par la campagne d'essais, et un cas qui échoue n'y paraît pas.
 */
@Component({
  selector: 'ts-vitrine',
  changeDetection: ChangeDetectionStrategy.OnPush,
  imports: [NgTemplateOutlet, RouterLink],
  template: `
    <div class="vitrine">
      <header class="entete">
        <div class="entete__interieur">
          <span class="marque">
            <span class="marque__sigle" aria-hidden="true">{{ t('ecran.vitrine.vt') }}</span>
            <span class="marque__nom">
              <strong>{{ t('ecran.vitrine.vina-telesoin') }}</strong>
              <span>{{ t('ecran.vitrine.soins-virtuels-a-domicile') }}</span>
            </span>
          </span>

          <!-- Sous 600 px, les rubriques se replient derrière ce bouton (ADR-0195) : l'en-tête tient en une rangée. -->
          <button
            type="button"
            class="ts-bouton ts-bouton--discret entete__bascule"
            aria-controls="rubriques-vitrine"
            [attr.aria-expanded]="rubriquesOuvertes()"
            (click)="basculerLesRubriques()"
          >
            <svg class="entete__icone" viewBox="0 0 24 24" aria-hidden="true" focusable="false"><path d="M4 7h16M4 12h16M4 17h16" stroke="currentColor" stroke-width="2" stroke-linecap="round" fill="none"/></svg>
            <span class="ts-lecteur-ecran">{{ t('ecran.vitrine.menu') }}</span>
          </button>

          <nav
            id="rubriques-vitrine"
            class="entete__nav"
            [class.entete__nav--ouverte]="rubriquesOuvertes()"
            [attr.aria-label]="t('ecran.vitrine.sections-de-la-page')"
          >
            <a [routerLink]="[]" fragment="produit" (click)="fermerLesRubriques()">{{ t('ecran.vitrine.le-produit') }}</a>
            <a [routerLink]="[]" fragment="demonstration" (click)="fermerLesRubriques()">{{ t('ecran.vitrine.demonstration') }}</a>
            <a [routerLink]="[]" fragment="pour-qui" (click)="fermerLesRubriques()">{{ t('ecran.vitrine.pour') }}</a>
            <a [routerLink]="[]" fragment="confiance" (click)="fermerLesRubriques()">{{ t('ecran.vitrine.confiance') }}</a>
          </nav>

          @if (estConnecte()) {
            <a class="ts-bouton ts-bouton--principal" routerLink="/accueil">{{ t('ecran.vitrine.ouvrir-l-application') }}</a>
          } @else {
            <a class="ts-bouton ts-bouton--principal" routerLink="/connexion">{{ t('ecran.vitrine.se-connecter') }}</a>
          }
        </div>
      </header>

      <!--
        Ni « main », ni « id="contenu" » : la coquille de l'application en fournit déjà un, et
        celui-ci s'imbriquait dedans. Deux « main » dans un document sont invalides, et deux
        éléments portant le même identifiant rendaient le lien d'évitement ambigu — « aller au
        contenu principal » ne savait plus auquel des deux aller.
      -->
      <div class="corps">
        <section class="heros">
          <div class="heros__texte">
            <p class="surtitre">{{ t('ecran.vitrine.telesurveillance-et-soins-virtuels') }}</p>
            <h1>{{ t('ecran.vitrine.suivre-quelqu-un-chez-lui-sans-lui-demander') }}</h1>
            <p class="chapeau">
              {{ t('ecran.vitrine.les-mesures-arrivent-seules-depuis-ses') }}
            </p>
            <div class="heros__actions">
              <a class="ts-bouton ts-bouton--principal ts-bouton--grand" [routerLink]="[]" fragment="demonstration">
                {{ t('ecran.vitrine.voir-la-demonstration') }}
              </a>
              <a class="ts-bouton ts-bouton--grand" routerLink="/connexion">{{ t('ecran.vitrine.essayer') }}</a>
            </div>
          </div>

          <!-- Aperçu dessiné, non capturé : une capture d'écran vieillit à chaque changement de
               l'interface, et personne ne s'en aperçoit. Celui-ci ne prétend rien montrer d'exact,
               il donne le ton. -->
          <div class="apercu" aria-hidden="true">
            <div class="apercu__fenetre">
              <span class="apercu__barre"></span>
              <div class="apercu__alerte">
                <span class="apercu__pastille"></span>
                <span class="apercu__ligne apercu__ligne--large"></span>
                <span class="apercu__ligne"></span>
              </div>
              <div class="apercu__grille">
                <span class="apercu__tuile"></span>
                <span class="apercu__tuile"></span>
                <span class="apercu__tuile"></span>
              </div>
              <div class="apercu__courbe">
                <svg viewBox="0 0 240 64" preserveAspectRatio="none">
                  <polyline
                    points="0,44 30,40 60,46 90,30 120,34 150,18 180,26 210,12 240,20"
                    fill="none"
                    stroke="currentColor"
                    stroke-width="3"
                    stroke-linecap="round"
                    stroke-linejoin="round"
                  />
                </svg>
              </div>
            </div>
          </div>
        </section>

        <section id="produit" class="section">
          <h2>{{ t('ecran.vitrine.ce-que-fait-le-produit') }}</h2>
          <p class="section__chapeau">
            {{ t('ecran.vitrine.un-suivi-a-domicile-tient-a-trois-choses') }}
          </p>

          <div class="grille">
            @for (fonction of fonctions; track fonction.titre) {
              <article class="carte">
                <span class="carte__icone" aria-hidden="true">{{ fonction.icone }}</span>
                <h3>{{ fonction.titre }}</h3>
                <p>{{ fonction.texte }}</p>
              </article>
            }
          </div>
        </section>

        <section id="demonstration" class="section section--sombre">
          <h2>{{ t('ecran.vitrine.la-demonstration') }}</h2>
          <p class="surtitre">{{ t('ecran.vitrine.demonstration-sur-donnees-d-essai') }}</p>
          <p class="section__chapeau">{{ t('ecran.vitrine.chaque-video-est-l-enregistrement-d-un-cas') }}</p>

          @switch (etat()) {
            @case ('chargement') {
              <p class="demonstration__etat" role="status">{{ t('ecran.vitrine.chargement-de-la-demonstration') }}</p>
            }
            @case ('absente') {
              <div class="demonstration__etat demonstration__etat--absente" role="status">
                <p><strong>{{ t('ecran.vitrine.aucune-video-n-est-disponible') }}</strong></p>
                <p>{{ t('ecran.vitrine.elles-sont-produites-par-la-campagne') }}</p>
              </div>
            }
            @case ('disponible') {
              @if (manifeste(); as m) {
                <p class="demonstration__bilan">{{ t('ecran.vitrine.bilan-des-videos', {
                  reussis: m.totaux.reussis, applicables: m.totaux.applicables,
                  criteres: m.totaux.criteres, nonApplicables: m.totaux.nonApplicables }) }}</p>
                @if (m.totaux.echoues > 0) {
                  <p class="demonstration__bilan">{{ t('ecran.vitrine.cas-en-echec-exclus', { echoues: m.totaux.echoues }) }}</p>
                }

                @if (m.film; as film) {
                  <h3 class="demonstration__titre">{{ t('ecran.vitrine.le-film-complet') }}</h3>
                  <div class="lecteur">
                    <ng-container *ngTemplateOutlet="lecteur; context: { $implicit: film, decrit: 'description-du-film' }" />
                    <div class="lecteur__description" id="description-du-film">
                      <p class="lecteur__duree">{{ t('ecran.vitrine.duree', { duree: formater(film.duree) }) }}</p>
                      @if (film.actes?.length) {
                        <p>{{ t('ecran.vitrine.ce-que-montre-le-film-par-profil', {
                          actes: film.actes!.length, chapitres: nombreDeChapitres(film.actes!) }) }}</p>
                      } @else {
                        <p>{{ t('ecran.vitrine.ce-que-montre-le-film', { criteres: criteresFilmes() }) }}</p>
                      }
                    </div>
                  </div>
                  @if (film.actes?.length) {
                    <ol class="actes-du-film">
                      @for (acte of film.actes!; track acte.debut) {
                        <li>
                          <details>
                            <summary>{{ t('ecran.vitrine.acte-du-film', {
                              debut: formater(acte.debut), titre: acte.titre, chapitres: acte.chapitres.length }) }}</summary>
                            <ol class="actes-du-film__chapitres">
                              @for (chapitre of acte.chapitres; track chapitre.id) {
                                <li>
                                  <p class="actes-du-film__titre">{{ t('ecran.vitrine.chapitre-du-film', {
                                    debut: formater(chapitre.debut), criteres: chapitre.criteres.join(', '), titre: chapitre.titre }) }}</p>
                                  <p>{{ chapitre.description }}</p>
                                </li>
                              }
                            </ol>
                          </details>
                        </li>
                      }
                    </ol>
                  }
                }

                <h3 class="demonstration__titre">{{ t('ecran.vitrine.les-criteres-section-par-section') }}</h3>
                @for (section of sections(); track section.numero) {
                  <h4 class="demonstration__section">
                    <span>{{ t('ecran.vitrine.section-numero', { numero: section.numero }) }}</span>
                    <span lang="fr">{{ section.titre }}</span>
                  </h4>
                  <ul class="criteres">
                    @for (critere of section.criteres; track critere.id) {
                      <li class="critere">
                        <h5 class="critere__entete">
                          <button
                            type="button"
                            class="critere__bouton"
                            [attr.aria-expanded]="estOuvert(critere.id)"
                            [attr.aria-controls]="idDuPanneau(critere.id)"
                            (click)="basculer(critere.id)"
                          >
                            <span class="critere__signe" aria-hidden="true"></span>
                            <span class="critere__id">{{ critere.id }}</span>
                            <span class="critere__nom" lang="fr">{{ critere.titre }}</span>
                            <span class="critere__meta">
                              <span class="pastille">{{ critere.statut === 'implementee' ? t('ecran.vitrine.conforme') : t('ecran.vitrine.partiel') }}</span>
                              <span>{{ critere.video ? formater(critere.video.duree) : t('ecran.vitrine.sans-video') }}</span>
                            </span>
                          </button>
                        </h5>
                        @if (estOuvert(critere.id)) {
                          <div class="critere__panneau" [id]="idDuPanneau(critere.id)">
                            @if (critere.video; as video) {
                              <div class="lecteur">
                                <ng-container *ngTemplateOutlet="lecteur; context: { $implicit: video, decrit: idDuPanneau(critere.id) + '-description' }" />
                                <div class="lecteur__description" [id]="idDuPanneau(critere.id) + '-description'">
                                  <p>{{ t('ecran.vitrine.ce-que-montre-la-video') }}</p>
                                  <ol class="cas">
                                    @for (cas of casFilmes(critere); track cas.id) {
                                      <li>
                                        <span class="cas__id">{{ cas.id }}</span>
                                        <span lang="fr">{{ cas.titre }}</span>
                                        @if (cas.description) {
                                          <p class="cas__description" lang="fr">{{ cas.description }}</p>
                                        }
                                        @if (cas.video; as sienne) {
                                          <a class="cas__lien" [href]="adresse(sienne.mp4)">
                                            {{ t('ecran.vitrine.video-du-cas', { id: cas.id, duree: formater(sienne.duree) }) }}
                                          </a>
                                        }
                                      </li>
                                    }
                                  </ol>
                                </div>
                              </div>
                            } @else {
                              <p>{{ t('ecran.vitrine.aucune-video-pour-ce-critere') }}</p>
                            }
                            @if (casSansVideo(critere).length > 0) {
                              <p class="cas__intitule">{{ t('ecran.vitrine.cas-sans-video') }}</p>
                              <ul class="cas">
                                @for (cas of casSansVideo(critere); track cas.id) {
                                  <li>
                                    <span class="cas__id">{{ cas.id }}</span>
                                    <span lang="fr">{{ cas.titre }}</span>
                                    <span class="cas__resultat">
                                      {{ resultat(cas) }}
                                      @if (cas.motif) {
                                        <span lang="fr">{{ cas.motif }}</span>
                                      }
                                    </span>
                                  </li>
                                }
                              </ul>
                            }
                          </div>
                        }
                      </li>
                    }
                  </ul>
                }
              }
            }
          }

          <!--
            Muette, à vitesse réelle, sans sous-titre ni texte incrusté (ADR-0147) : ce que la vidéo montre est écrit
            à côté d'elle, dans l'élément que « aria-describedby » désigne (WCAG 1.2.1, média seulement vidéo).
            « preload="none" » : soixante-dix vidéos sur une page ne se téléchargent pas avant qu'on les demande.
          -->
          <ng-template #lecteur let-video let-decrit="decrit">
            <video
              class="lecteur__video"
              controls
              preload="none"
              playsinline
              [attr.poster]="adresse(video.poster)"
              [attr.aria-describedby]="decrit"
            >
              <source [src]="adresse(video.mp4)" type="video/mp4" />
              @if (video.webm) {
                <source [src]="adresse(video.webm)" type="video/webm" />
              }
              {{ t('ecran.vitrine.votre-navigateur-ne-peut-pas-lire-cette-video') }}
              <a [href]="adresse(video.mp4)">{{ t('ecran.vitrine.la-telecharger') }}</a>
            </video>
          </ng-template>
        </section>

        <section id="pour-qui" class="section">
          <h2>{{ t('ecran.vitrine.pour') }}</h2>
          <p class="section__chapeau">
            {{ t('ecran.vitrine.cinq-metiers-cinq-ecrans-differents-personne') }}
          </p>

          <div class="grille grille--personnes">
            @for (personne of personnes; track personne.role) {
              <article class="personne">
                <h3>{{ personne.role }}</h3>
                <p class="personne__phrase">« {{ personne.phrase }} »</p>
                <p>{{ personne.texte }}</p>
              </article>
            }
          </div>
        </section>

        <section id="confiance" class="section section--sombre">
          <h2>{{ t('ecran.vitrine.ce-qui-fonde-la-confiance') }}</h2>
          <div class="grille grille--deux">
            @for (garantie of garanties; track garantie.titre) {
              <article class="carte">
                <h3>{{ garantie.titre }}</h3>
                <p>{{ garantie.texte }}</p>
              </article>
            }
          </div>
        </section>

        <section class="appel">
          <h2>{{ t('ecran.vitrine.ouvrir-l-application') }}</h2>
          <p>
            {{ t('ecran.vitrine.l-environnement-de-demonstration-porte') }}
          </p>
          <a class="ts-bouton ts-bouton--principal ts-bouton--grand" routerLink="/connexion">
            {{ t('ecran.vitrine.se-connecter') }}
          </a>
        </section>
      </div>

      <footer class="pied">
        <p>{{ t('ecran.vitrine.vina-it-solution-soins-virtuels') }}</p>
      </footer>
    </div>
  `,
  styleUrl: './vitrine.css',
})
export class Vitrine {
  protected readonly t = libellesDeLEcran(LIBELLES_VITRINE);
  private readonly contexte = inject(ContexteUtilisateur);
  private readonly routeur = inject(Router);
  private readonly defilement = inject(ViewportScroller);
  private readonly injecteur = inject(Injector);

  protected readonly estConnecte = computed(() => this.contexte.utilisateur() !== null);

  /** Les rubriques repliées derrière « Menu », en fenêtre compacte seulement : ailleurs, elles restent affichées. */
  protected readonly rubriquesOuvertes = signal(false);

  protected basculerLesRubriques(): void {
    this.rubriquesOuvertes.update((ouvertes) => !ouvertes);
  }

  protected fermerLesRubriques(): void {
    this.rubriquesOuvertes.set(false);
  }

  private readonly videos = inject(VideosDesExigences);

  protected readonly manifeste = signal<Manifeste | null>(null);
  private readonly chargee = signal(false);
  private readonly ouverts = signal<ReadonlySet<string>>(new Set());

  protected readonly etat = computed<EtatDeLaDemonstration>(() => {
    if (!this.chargee()) {
      return 'chargement';
    }
    return this.manifeste()?.film ? 'disponible' : 'absente';
  });

  protected readonly sections = computed<readonly SectionFilmee[]>(() => {
    const sections = new Map<number, SectionFilmee>();
    for (const critere of this.manifeste()?.criteres ?? []) {
      const section = sections.get(critere.section) ?? { numero: critere.section, titre: critere.titreDeLaSection, criteres: [] };
      sections.set(critere.section, { ...section, criteres: [...section.criteres, critere] });
    }
    return [...sections.values()];
  });

  protected readonly criteresFilmes = computed(
    () => (this.manifeste()?.criteres ?? []).filter((critere) => critere.video !== null).length,
  );

  protected readonly fonctions = ((t) => ([
    {
      icone: '📈',
      get titre() { return t('ecran.vitrine.les-mesures-arrivent-seules'); },
      get texte() { return t('ecran.vitrine.balance-oxymetre-tensiometre-glucometre'); },
    },
    {
      icone: '🔔',
      get titre() { return t('ecran.vitrine.seul-l-ecart-remonte'); },
      get texte() { return t('ecran.vitrine.les-seuils-sont-propres-a-chacun-une-alerte'); },
    },
    {
      icone: '🤫',
      get titre() { return t('ecran.vitrine.le-silence-est-un-signal'); },
      get texte() { return t('ecran.vitrine.la-personne-dont-on-n-entend-plus-parler'); },
    },
    {
      icone: '📝',
      get titre() { return t('ecran.vitrine.des-questions-qui-s-adaptent'); },
      get texte() { return t('ecran.vitrine.la-relance-n-apparait-que-si-la-reponse'); },
    },
    {
      icone: '📹',
      get titre() { return t('ecran.vitrine.un-appel-quand-il-faut'); },
      get texte() { return t('ecran.vitrine.audio-ou-video-entre-l-equipe-la-personne'); },
    },
    {
      icone: '📵',
      get titre() { return t('ecran.vitrine.le-reseau-peut-manquer'); },
      get texte() { return t('ecran.vitrine.une-mesure-prise-sans-couverture-est-gardee'); },
    },
    {
      icone: '🔐',
      get titre() { return t('ecran.vitrine.un-mot-de-passe-ne-suffit-pas'); },
      get texte() { return t('ecran.vitrine.un-code-a-six-chiffres-s-ajoute-au-mot'); },
    },
    {
      icone: '💬',
      get titre() { return t('ecran.vitrine.un-guide-qui-refuse-de-deviner'); },
      get texte() { return t('ecran.vitrine.une-question-sur-l-application-recoit'); },
    },
    {
      icone: '🏠',
      get titre() { return t('ecran.vitrine.le-modele-reste-dans-le-parc'); },
      get texte() { return t('ecran.vitrine.l-aide-a-l-interpretation-tourne-par-defaut'); },
    },
  ] as const))(this.t);

  protected readonly personnes = ((t) => ([
    {
      get role() { return t('ecran.vitrine.la-personne-suivie'); },
      get phrase() { return t('ecran.vitrine.qu-est-ce-que-j-ai-a-faire-aujourd-hui'); },
      get texte() { return t('ecran.vitrine.une-action-a-la-fois-en-gros-caracteres-ni'); },
    },
    {
      get role() { return t('ecran.vitrine.le-proche-aidant'); },
      get phrase() { return t('ecran.vitrine.est-ce-que-tout-va-bien-chez-elle'); },
      get texte() { return t('ecran.vitrine.il-voit-ce-qu-elle-a-autorise-et-rien-de-plus'); },
    },
    {
      role: "L'intervenante",
      get phrase() { return t('ecran.vitrine.qui-dois-je-rappeler-d-abord'); },
      get texte() { return t('ecran.vitrine.sa-file-du-jour-ordonnee-par-ce-qui-presse'); },
    },
    {
      get role() { return t('ecran.vitrine.le-pilote-clinique'); },
      get phrase() { return t('ecran.vitrine.est-ce-que-ce-protocole-fonctionne'); },
      get texte() { return t('ecran.vitrine.il-regle-les-parametres-suivis-les-seuils'); },
    },
    {
      get role() { return t('ecran.vitrine.le-magasinier'); },
      get phrase() { return t('ecran.vitrine.ou-est-cet-appareil-et-depuis-quand'); },
      get texte() { return t('ecran.vitrine.l-inventaire-les-attributions-la-desinfection'); },
    },
  ] as const))(this.t);

  protected readonly garanties = ((t) => ([
    {
      get titre() { return t('ecran.vitrine.chaque-etablissement-est-chez-lui'); },
      get texte() { return t('ecran.vitrine.les-donnees-d-un-etablissement-ne-sortent-pas'); },
    },
    {
      get titre() { return t('ecran.vitrine.c-est-la-personne-qui-decide'); },
      get texte() { return t('ecran.vitrine.elle-voit-qui-accede-a-son-dossier'); },
    },
    {
      get titre() { return t('ecran.vitrine.rien-ne-disparait-en-silence'); },
      get texte() { return t('ecran.vitrine.une-note-d-intervention-ne-s-efface-pas'); },
    },
    {
      get titre() { return t('ecran.vitrine.le-produit-est-eprouve-pas-seulement-ecrit'); },
      get texte() { return t('ecran.vitrine.mille-soixante-seize-essais-automatises-dont'); },
    },
  ] as const))(this.t);

  constructor() {
    void this.chargerLaDemonstration();
  }

  protected estOuvert(critere: string): boolean {
    return this.ouverts().has(critere);
  }

  protected basculer(critere: string): void {
    const ouverts = new Set(this.ouverts());
    if (!ouverts.delete(critere)) {
      ouverts.add(critere);
    }
    this.ouverts.set(ouverts);
  }

  /** « 7.12 » devient « critere-7-12 » : un point dans un identifiant gênerait les sélecteurs qui le visent. */
  protected idDuPanneau(critere: string): string {
    return `critere-${critere.replaceAll('.', '-')}`;
  }

  protected adresse(chemin: string): string {
    return adresseDuFichier(this.manifeste()!, chemin);
  }

  protected casFilmes(critere: CritereFilme): readonly CasFilme[] {
    return critere.cas.filter((cas) => cas.video !== undefined);
  }

  protected casSansVideo(critere: CritereFilme): readonly CasFilme[] {
    return critere.cas.filter((cas) => cas.video === undefined);
  }

  protected resultat(cas: CasFilme): string {
    switch (cas.resultat) {
      case 'non-applicable':
        return this.t('ecran.vitrine.resultat-non-applicable');
      case 'echoue':
        return this.t('ecran.vitrine.resultat-echoue');
      default:
        return this.t('ecran.vitrine.resultat-non-filme');
    }
  }

  /** « 1:05 », ou « 1:02:05 » passé l'heure : la durée réelle, à vitesse 1×. */
  protected nombreDeChapitres(actes: readonly ActeDuFilm[]): number {
    return actes.reduce((somme, acte) => somme + acte.chapitres.length, 0);
  }

  protected formater(secondes: number): string {
    const entieres = Math.round(secondes);
    const heures = Math.floor(entieres / 3600);
    const minutes = Math.floor((entieres % 3600) / 60);
    const reste = String(entieres % 60).padStart(2, '0');
    return heures > 0 ? `${heures}:${String(minutes).padStart(2, '0')}:${reste}` : `${minutes}:${reste}`;
  }

  /** Rien d'inventé si le manifeste manque : l'écran dit qu'aucune vidéo n'est disponible. */
  private async chargerLaDemonstration(): Promise<void> {
    this.manifeste.set(await this.videos.lire());
    this.chargee.set(true);
    this.retrouverLAncre();
  }

  /**
   * Rejoue la navigation par ancre une fois les critères filmés rendus.
   *
   * <p>Les critères filmés arrivent après le premier rendu, et ils s'insèrent
   * <strong>au-dessus</strong> de « Pour qui » et de « Confiance ». Le routeur avait déjà défilé
   * vers la bonne position ; ces quelques milliers de pixels l'ont ensuite rendue fausse, et l'on
   * atterrissait cinq mille pixels avant la section demandée.
   *
   * <p>Réserver la place aurait été plus élégant, mais on ne connaît pas le nombre de critères
   * avant de les avoir lus. Redéfiler quand la page a fini de grandir est la réponse honnête.
   */
  private retrouverLAncre(): void {
    const ancre = this.routeur.parseUrl(this.routeur.url).fragment;
    if (!ancre) {
      return;
    }
    // Au rendu suivant : le signal vient d'être posé, le gabarit n'a pas encore grandi.
    afterNextRender(() => this.defilement.scrollToAnchor(ancre), { injector: this.injecteur });
  }
}
