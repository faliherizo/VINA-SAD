import { HttpClient } from '@angular/common/http';
import { Injectable, computed, inject, signal } from '@angular/core';
import { firstValueFrom } from 'rxjs';

import { urlApi } from '../../noyau/configuration';
import { Notifications } from '../../noyau/notifications';
import { libellesDeLEcran } from '../../noyau/libelles';
import { LIBELLES_SERVICE_COMPTES } from './libelles-service-comptes';

/** En deçà, la moitié des comptes ressemblerait à la saisie (même seuil que les suggestions, ADR-0203). */
const LETTRES_AVANT_RAPPROCHEMENT = 3;
const COMPTES_SEMBLABLES_AU_PLUS = 10;

/** « Émilie » et « emilie » nomment la même personne : la comparaison ignore casse et accents. */
function cleDeComparaison(texte: string): string {
  return texte.normalize('NFD').replace(/\p{Diacritic}/gu, '').toLowerCase().trim();
}

export interface VueCompte {
  readonly identifiant: string;
  readonly nomAffichage: string;
  readonly etablissement: string;
  readonly roles: readonly string[];
  readonly actif: boolean;
  readonly verrouille: boolean;
  readonly motDePasseAChanger: boolean;
}

/**
 * Comptes de son établissement.
 *
 * <p>Le service n'a pas à filtrer par locataire, et ne le fait pas : le serveur prend
 * l'établissement dans le contexte de session, jamais dans la demande. Un filtre côté écran
 * donnerait l'illusion d'une garantie que seul le serveur peut tenir.
 */
@Injectable({ providedIn: 'root' })
export class ServiceComptes {
  private readonly t = libellesDeLEcran(LIBELLES_SERVICE_COMPTES);
  private readonly http = inject(HttpClient);
  private readonly notifications = inject(Notifications);

  private readonly contenu = signal<readonly VueCompte[]>([]);
  private readonly chargement = signal(false);

  readonly comptes = this.contenu.asReadonly();
  readonly enChargement = this.chargement.asReadonly();
  readonly actifs = computed(() => this.contenu().filter((compte) => compte.actif).length);

  /**
   * Les comptes déjà ouverts dont le nom ou l'identifiant contient la saisie, dès trois lettres (ADR-0206) : avant
   * d'ouvrir un compte, l'administrateur voit si la personne en a déjà un. Ouverts ou fermés, car rouvrir vaut
   * mieux que doubler.
   */
  semblables(saisie: string): readonly VueCompte[] {
    const cherche = cleDeComparaison(saisie);
    if (cherche.length < LETTRES_AVANT_RAPPROCHEMENT) {
      return [];
    }
    return this.contenu()
      .filter(
        (compte) =>
          cleDeComparaison(compte.nomAffichage).includes(cherche) ||
          cleDeComparaison(compte.identifiant).includes(cherche),
      )
      .slice(0, COMPTES_SEMBLABLES_AU_PLUS);
  }

  /** Le compte qui porte déjà exactement ce nom, casse et accents mis à part, s'il en est un. */
  homonyme(nom: string): VueCompte | undefined {
    const cherche = cleDeComparaison(nom);
    return cherche === ''
      ? undefined
      : this.contenu().find((compte) => cleDeComparaison(compte.nomAffichage) === cherche);
  }

  async charger(): Promise<void> {
    this.chargement.set(true);
    try {
      this.contenu.set(
        await firstValueFrom(this.http.get<VueCompte[]>(urlApi('/api/administration/comptes'))),
      );
    } finally {
      this.chargement.set(false);
    }
  }

  async creer(
    identifiant: string,
    nomAffichage: string,
    roles: readonly string[],
    motDePasseInitial: string,
  ): Promise<boolean> {
    try {
      await firstValueFrom(
        this.http.post(urlApi('/api/administration/comptes'), {
          identifiant,
          nomAffichage,
          roles,
          motDePasseInitial,
        }),
      );
      this.notifications.succes(
        this.t('ecran.service-comptes.compte-ouvert'),
        this.t('ecran.service-comptes.devra-choisir-son-mot-de-passe-a-sa-premiere', { identifiant }),
      );
      await this.charger();
      return true;
    } catch {
      // L'intercepteur a informé : ne pas doubler l'avis.
      return false;
    }
  }

  async desactiver(identifiant: string): Promise<void> {
    await firstValueFrom(
      this.http.post(urlApi(`/api/administration/comptes/${encodeURIComponent(identifiant)}/desactivation`), {}),
    ).catch(() => undefined);
    await this.charger();
  }

  async reactiver(identifiant: string): Promise<void> {
    await firstValueFrom(
      this.http.post(urlApi(`/api/administration/comptes/${encodeURIComponent(identifiant)}/reactivation`), {}),
    ).catch(() => undefined);
    await this.charger();
  }

  /**
   * Désarme le second facteur d'un compte.
   *
   * <p>Nécessaire — un appareil perdu enfermerait sinon quelqu'un hors de son compte —, et c'est
   * le geste par lequel on ramènerait volontairement un compte au mot de passe seul. Il est
   * journalisé côté serveur pour cette raison.
   */
  /** Les énoncés d'un compte : ce que l'administration lit à la personne, au téléphone. */
  async enoncesDeRecuperation(identifiant: string): Promise<readonly string[]> {
    const rendu = await firstValueFrom(
      this.http.get<{ enonces: string[] }>(
        urlApi(`/api/questions-de-recuperation/comptes/${encodeURIComponent(identifiant)}`),
      ),
    ).catch(() => null);
    return rendu?.enonces ?? [];
  }

  /**
   * Vérifie les réponses données par la personne.
   *
   * <p>Rend un verdict, et rien d'autre : aucun mot de passe n'est réinitialisé, aucun second
   * facteur désarmé. Ces gestes restent ceux de l'administration — une connaissance partagée ne
   * doit jamais suffire à ouvrir un compte. Le verdict est journalisé côté serveur, ce qui permet
   * de dire, plus tard, si l'identité avait été vérifiée avant le geste.
   */
  async verifierLIdentite(identifiant: string, reponses: readonly string[]): Promise<boolean> {
    const rendu = await firstValueFrom(
      this.http.post<{ concordent: boolean }>(
        urlApi(
          `/api/questions-de-recuperation/comptes/${encodeURIComponent(identifiant)}/verification`,
        ),
        { reponses },
      ),
    ).catch(() => null);
    return rendu?.concordent ?? false;
  }

  async retirerLeSecondFacteur(identifiant: string): Promise<void> {
    await firstValueFrom(
      this.http.delete(urlApi(`/api/second-facteur/comptes/${encodeURIComponent(identifiant)}`)),
    ).catch(() => undefined);
    await this.charger();
  }

  async reinitialiser(identifiant: string, motDePasseInitial: string): Promise<void> {
    try {
      await firstValueFrom(
        this.http.post(
          urlApi(`/api/administration/comptes/${encodeURIComponent(identifiant)}/reinitialisation`),
          { motDePasseInitial },
        ),
      );
      this.notifications.succes(
        this.t('ecran.service-comptes.mot-de-passe-reinitialise'),
        this.t('ecran.service-comptes.devra-en-choisir-un-autre-a-sa-prochaine', { identifiant }),
      );
      await this.charger();
    } catch {
      // Déjà signalé par l'intercepteur.
    }
  }
}
