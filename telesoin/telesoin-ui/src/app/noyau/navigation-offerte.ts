import { Injectable, computed, inject, signal } from '@angular/core';
import { takeUntilDestroyed } from '@angular/core/rxjs-interop';
import { ActivatedRouteSnapshot, NavigationEnd, Router } from '@angular/router';
import { filter } from 'rxjs';

import { ContexteUtilisateur } from './contexte-utilisateur';
import { EcransOuverts } from './ecrans-ouverts';
import { LibellesDeLInterface, libellesDeLEcran } from './libelles';
import { LIBELLES_DE_LA_COQUILLE } from './libelles-de-la-coquille';
import { LIBELLES_DES_RUBRIQUES } from './libelles-des-rubriques';
import { LIBELLES_DES_TITRES } from './libelles-des-titres';
import { EntreeDeNavigation, GroupeDeNavigation, PLAN_DE_NAVIGATION, cleDeLEntree, cleDuGroupe } from './plan-de-navigation';
import {
  DestinationOfferte,
  Maillon,
  RubriqueOfferte,
  composerLesRubriques,
  filDAriane,
  rubriqueDeLAdresse,
} from './rubriques';
import { cleDuTitre } from './titres-des-pages';

/** Une entrée du plan, avec les libellés qu'elle affiche (critère 1.2, ADR-0087). */
export interface EntreeAffichee extends EntreeDeNavigation {
  readonly affiche: string;
  readonly precisionAffichee: string;
}

/** Un groupe du plan, avec le libellé qu'il affiche; son identité reste celle du plan. */
export interface GroupeAffiche extends GroupeDeNavigation {
  readonly affiche: string;
  readonly entrees: readonly EntreeAffichee[];
}

const SUFFIXE_DU_PRODUIT = ' — VINA TÉLÉSOIN';

/**
 * Ce que la navigation offre à la personne connectée, et où elle se trouve (US-568, ADR-0181).
 *
 * <p>Une seule lecture pour le rail, le fil d'Ariane, les pages d'atterrissage, la recherche et les accès de
 * la barre : chacun demande ici si une destination est offerte, plutôt que de refaire le filtre — deux filtres
 * finissent toujours par diverger, et la barre propose alors ce que le rail refuse.
 */
@Injectable({ providedIn: 'root' })
export class NavigationOfferte {
  private readonly contexte = inject(ContexteUtilisateur);
  private readonly ecransOuverts = inject(EcransOuverts);
  private readonly libelles = inject(LibellesDeLInterface);
  private readonly routeur = inject(Router);
  private readonly t = libellesDeLEcran(LIBELLES_DES_RUBRIQUES, { annonce: false });
  private readonly titres = libellesDeLEcran(LIBELLES_DES_TITRES, { annonce: false });

  private readonly adresseCourante = signal(this.routeur.url);
  private readonly titreDeclare = signal('');

  /** L'adresse affichée, paramètres compris. */
  readonly adresse = this.adresseCourante.asReadonly();

  /** Groupes du plan dont au moins une entrée est offerte, avec leurs libellés affichés. */
  readonly groupes = computed<readonly GroupeAffiche[]>(() => {
    // Lecture du signal d'identité : la navigation se recompose si les habilitations changent.
    this.contexte.utilisateur();
    return PLAN_DE_NAVIGATION.map((groupe) => ({
      ...groupe,
      affiche: this.libelles.libelle(cleDuGroupe(groupe), groupe.libelle),
      entrees: groupe.entrees
        .filter((entree) => this.ecransOuverts.estVisible(entree, (roles) => this.contexte.possedeUnDes(...roles)))
        .map((entree) => ({
          ...entree,
          affiche: this.libelles.libelle(cleDeLEntree(groupe, entree, 'libelle'), entree.libelle),
          precisionAffichee: this.libelles.libelle(cleDeLEntree(groupe, entree, 'precision'), entree.precision),
        })),
    })).filter((groupe) => groupe.entrees.length > 0);
  });

  /** Chaque destination offerte une fois : la messagerie figure dans deux groupes, pour deux publics. */
  private readonly destinations = computed<readonly DestinationOfferte[]>(() => {
    const vues = new Map<string, DestinationOfferte>();
    for (const groupe of this.groupes()) {
      for (const entree of groupe.entrees) {
        if (!vues.has(entree.chemin)) {
          vues.set(entree.chemin, {
            chemin: entree.chemin,
            libelle: entree.affiche,
            precision: entree.precisionAffichee,
            groupe: groupe.affiche,
          });
        }
      }
    }
    return [...vues.values()];
  });

  /** Les rubriques offertes; aucune sans identité : la page de connexion n'a pas de rail. */
  readonly rubriques = computed<readonly RubriqueOfferte[]>(() => {
    if (this.contexte.utilisateur() === null) {
      return [];
    }
    return composerLesRubriques(this.destinations(), (cle) => this.libellesDeLaRubrique(cle));
  });

  readonly rail = computed(() => this.rubriques().filter((rubrique) => rubrique.place === 'rail'));
  readonly administration = computed(() => this.parPlace('administration'));
  readonly aPropos = computed(() => this.parPlace('compte'));

  readonly rubriqueCourante = computed(() => rubriqueDeLAdresse(this.adresseCourante(), this.rubriques()));

  readonly filDAriane = computed<readonly Maillon[]>(() =>
    filDAriane(this.adresseCourante(), this.rubriqueCourante(), this.titreAffiche()),
  );

  constructor() {
    this.routeur.events
      .pipe(
        filter((evenement): evenement is NavigationEnd => evenement instanceof NavigationEnd),
        takeUntilDestroyed(),
      )
      .subscribe((evenement) => {
        this.adresseCourante.set(evenement.urlAfterRedirects);
        this.titreDeclare.set(titreDeLaPage(this.routeur.routerState.snapshot.root));
      });
  }

  /** La destination est-elle offerte à la personne connectée ? */
  estOffert(chemin: string): boolean {
    return this.destinations().some((destination) => destination.chemin === chemin);
  }

  /** Une rubrique offerte, par sa clé; rien si elle n'existe pas ou n'a rien à offrir. */
  rubrique(cle: string): RubriqueOfferte | null {
    return this.rubriques().find((rubrique) => rubrique.cle === cle) ?? null;
  }

  /** Le titre de la page, sans le nom du produit, dans la langue servie quand il passe par une clé. */
  private readonly titreAffiche = computed(() => {
    const declare = this.titreDeclare();
    const cle = cleDuTitre(declare);
    const titre = cle === undefined ? declare : this.titres(cle);
    return titre.endsWith(SUFFIXE_DU_PRODUIT) ? titre.slice(0, -SUFFIXE_DU_PRODUIT.length) : titre;
  });

  private parPlace(place: 'administration' | 'compte'): RubriqueOfferte | null {
    return this.rubriques().find((rubrique) => rubrique.place === place) ?? null;
  }

  private libellesDeLaRubrique(cle: string): { libelle: string; precision: string } {
    if (cle === 'journee') {
      return { libelle: this.libelleDeLaJournee(), precision: '' };
    }
    const libelle = `coquille.rubrique.${cle}` as keyof typeof LIBELLES_DES_RUBRIQUES;
    const precision = `coquille.rubrique.${cle}.precision` as keyof typeof LIBELLES_DES_RUBRIQUES;
    return { libelle: this.t(libelle), precision: this.t(precision) };
  }

  /**
   * La première rubrique porte le nom de ce qu'on y trouve : la journée de l'intervenante, le tableau de la
   * coordination, l'accueil des autres — c'est la même page d'accueil, composée par rôle.
   */
  private libelleDeLaJournee(): string {
    if (this.contexte.possedeUnDes('ROLE_TS_INTERVENANT')) {
      return this.t('coquille.rubrique.journee');
    }
    if (this.contexte.possedeUnDes('ROLE_TS_PILOTAGE')) {
      return this.t('coquille.rubrique.coordination');
    }
    return this.libelles.libelle('coquille.navigation.accueil', LIBELLES_DE_LA_COQUILLE['coquille.navigation.accueil']);
  }
}

/** Le titre déclaré par la route la plus profonde qui en déclare un. */
function titreDeLaPage(racine: ActivatedRouteSnapshot): string {
  let titre = '';
  let route: ActivatedRouteSnapshot | null = racine;
  while (route !== null) {
    titre = route.title ?? titre;
    route = route.firstChild;
  }
  return titre;
}

/** Le titre de l'onglet : le nom de la rubrique, comme le `h1` de la page. */
export function titreDeLaRubrique(cle: string, navigation: NavigationOfferte): string {
  const libelle = navigation.rubrique(cle)?.libelle;
  return libelle === undefined ? 'VINA TÉLÉSOIN' : `${libelle} — VINA TÉLÉSOIN`;
}
