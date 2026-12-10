import { HttpClient, HttpParams } from '@angular/common/http';
import { Injectable, inject } from '@angular/core';
import { firstValueFrom } from 'rxjs';

import { urlApi } from '../../noyau/configuration';
import { Suggestion } from '../../partage/champ-autocompletion';
import { Page } from '../../partage/modeles-pagination';
import { LIGNES_PAR_PAGE } from '../../partage/pagination-locale';
import { Choix } from '../organisation/service-organisation';

/** Référentiels de la fiche (ConfigurationReferentiels, ADR-0026). */
export const LANGUE = 'langue';
export const TYPE_D_ADRESSE = 'type-d-adresse';
export const LIEN_AVEC_L_USAGER = 'lien-avec-l-usager';
export const ROLE_DE_PERSONNE_RESSOURCE = 'role-de-personne-ressource';
export const SYSTEME_SOURCE = 'systeme-source';

/** Le NAM rendu par le geste « Afficher le NAM » (AfficherLeNam.VueNam). */
export interface NamAffiche {
  readonly nam: string;
  readonly namFormate: string;
}

export interface IdentiteDeLaFiche {
  readonly nam: string;
  readonly namFormate: string;
  readonly nom: string;
  readonly prenom: string;
  readonly nomAffichage: string;
  readonly dateDeNaissance: string;
  readonly telephone?: string | null;
  readonly courriel?: string | null;
  /** Code stable de l'origine de la fiche; {@link libelleSource} la dit dans la langue de l'interface. */
  readonly source: string;
  readonly libelleSource: string;
  readonly creeA: string;
  readonly creePar: string;
  readonly modifieA?: string | null;
}

export interface AdresseDeLaFiche {
  readonly type: Choix;
  readonly adresseCivique: string;
  readonly complement?: string | null;
  readonly municipalite: string;
  readonly province?: string | null;
  readonly codePostal?: string | null;
  readonly lieuDePrestation: boolean;
  readonly indications?: string | null;
}

/** Un compte de proche aidant de l'établissement, proposé à l'inscription d'une personne-ressource (ADR-0206). */
export interface ProchePropose {
  readonly identifiant: string;
  readonly nom: string;
}

export interface PersonneRessource {
  readonly nom: string;
  readonly lien: Choix;
  readonly role: Choix;
  readonly telephone?: string | null;
  readonly courriel?: string | null;
}

export interface IdentifiantSource {
  readonly systeme: Choix;
  readonly valeur: string;
}

/** La fiche synthèse : l'identité du registre et ce que la fiche SAD y ajoute (critère 3.2). */
export interface FicheUsager {
  readonly usager: string;
  readonly identite: IdentiteDeLaFiche;
  readonly version: number;
  readonly numeroDeDossier?: string | null;
  readonly langue?: Choix | null;
  readonly preferences?: string | null;
  readonly adresses: readonly AdresseDeLaFiche[];
  readonly personnesRessources: readonly PersonneRessource[];
  readonly identifiantsSources: readonly IdentifiantSource[];
}

export interface ChangementDeChamp {
  readonly champ: string;
  readonly libelle: string;
  readonly avant?: string | null;
  readonly apres?: string | null;
}

/** Une version de la fiche (critère 3.4) : qui, quand, quels champs avant et après. */
export interface VersionDeLaFiche {
  readonly numero: number;
  readonly auteur: string;
  readonly survenueA: string;
  readonly changements: readonly ChangementDeChamp[];
}

/** Le formulaire de la fiche, champ par champ; un texte vide vaut « aucun ». */
export interface SaisieAdresse {
  type: string;
  adresseCivique: string;
  complement: string;
  municipalite: string;
  province: string;
  codePostal: string;
  lieuDePrestation: boolean;
  indications: string;
}

export interface SaisiePersonne {
  nom: string;
  lien: string;
  role: string;
  telephone: string;
  courriel: string;
}

export interface SaisieIdentifiant {
  systeme: string;
  valeur: string;
}

export interface SaisieFiche {
  numeroDeDossier: string;
  langue: string;
  preferences: string;
  adresses: SaisieAdresse[];
  personnesRessources: SaisiePersonne[];
  identifiantsSources: SaisieIdentifiant[];
}

/** Critères distincts de la recherche (critère 3.3); un critère vide n'est pas envoyé. */
export interface CriteresDeRecherche {
  nom: string;
  prenom: string;
  dateDeNaissance: string;
  nam: string;
  numeroDeDossier: string;
  adresse: string;
  identifiantSource: string;
}

export interface UsagerTrouve {
  readonly identifiant: string;
  readonly nomAffichage: string;
  readonly namFormate: string;
  readonly dateDeNaissance: string;
  readonly numeroDeDossier?: string | null;
  readonly adresse?: string | null;
}

/** Les listes que propose le formulaire de la fiche. */
export interface ListesDeLaFiche {
  readonly langues: readonly Choix[];
  readonly typesDAdresse: readonly Choix[];
  readonly liens: readonly Choix[];
  readonly roles: readonly Choix[];
  readonly systemes: readonly Choix[];
}

/** Un texte vide n'est pas une valeur : le serveur reçoit « aucun », non une chaîne vide. */
export function texteOuNul(valeur: string | null | undefined): string | null {
  const propre = (valeur ?? '').trim();
  return propre === '' ? null : propre;
}

/** Les critères réellement donnés, prêts à partir en paramètres. */
export function criteresDonnes(criteres: CriteresDeRecherche): Record<string, string> {
  const donnes: Record<string, string> = {};
  for (const [cle, valeur] of Object.entries(criteres)) {
    const propre = texteOuNul(valeur);
    if (propre !== null) {
      donnes[cle] = propre;
    }
  }
  return donnes;
}

/** La saisie de départ : ce que la fiche porte, champ par champ, pour être modifié. */
export function saisieDe(fiche: FicheUsager): SaisieFiche {
  return {
    numeroDeDossier: fiche.numeroDeDossier ?? '',
    langue: fiche.langue?.id ?? '',
    preferences: fiche.preferences ?? '',
    adresses: fiche.adresses.map((adresse) => ({
      type: adresse.type.id,
      adresseCivique: adresse.adresseCivique,
      complement: adresse.complement ?? '',
      municipalite: adresse.municipalite,
      province: adresse.province ?? '',
      codePostal: adresse.codePostal ?? '',
      lieuDePrestation: adresse.lieuDePrestation,
      indications: adresse.indications ?? '',
    })),
    personnesRessources: fiche.personnesRessources.map((personne) => ({
      nom: personne.nom,
      lien: personne.lien.id,
      role: personne.role.id,
      telephone: personne.telephone ?? '',
      courriel: personne.courriel ?? '',
    })),
    identifiantsSources: fiche.identifiantsSources.map((identifiant) => ({
      systeme: identifiant.systeme.id,
      valeur: identifiant.valeur,
    })),
  };
}

/** L'adresse en une ligne, telle que la synthèse la montre. */
export function adresseEnClair(adresse: AdresseDeLaFiche): string {
  const municipalite = adresse.province ? `${adresse.municipalite} (${adresse.province})` : adresse.municipalite;
  return [adresse.adresseCivique, adresse.complement, municipalite, adresse.codePostal]
    .filter((partie): partie is string => !!partie)
    .join(', ');
}

/**
 * Fiche usager SAD (critères 3.2 à 3.4 du Devis, ADR-0026) : la synthèse, sa modification, son
 * historique, et la recherche multicritère du registre.
 *
 * <p>Le formulaire envoie la fiche entière, avec la version qu'il avait sous les yeux : le serveur
 * refuse d'écraser une saisie faite entre-temps.
 */
@Injectable({ providedIn: 'root' })
export class ServiceFicheUsager {
  private readonly http = inject(HttpClient);

  fiche(usager: string): Promise<FicheUsager> {
    return firstValueFrom(this.http.get<FicheUsager>(urlApi(`/api/registre-usagers/${encodeURIComponent(usager)}/fiche`)));
  }

  enregistrer(usager: string, version: number, saisie: SaisieFiche): Promise<FicheUsager> {
    return firstValueFrom(
      this.http.put<FicheUsager>(urlApi(`/api/registre-usagers/${encodeURIComponent(usager)}/fiche`), {
        version,
        numeroDeDossier: texteOuNul(saisie.numeroDeDossier),
        langue: texteOuNul(saisie.langue),
        preferences: texteOuNul(saisie.preferences),
        adresses: saisie.adresses.map((adresse) => ({
          type: texteOuNul(adresse.type),
          adresseCivique: adresse.adresseCivique,
          complement: texteOuNul(adresse.complement),
          municipalite: adresse.municipalite,
          province: texteOuNul(adresse.province),
          codePostal: texteOuNul(adresse.codePostal),
          lieuDePrestation: adresse.lieuDePrestation,
          indications: texteOuNul(adresse.indications),
        })),
        personnesRessources: saisie.personnesRessources.map((personne) => ({
          nom: personne.nom,
          lien: texteOuNul(personne.lien),
          role: texteOuNul(personne.role),
          telephone: texteOuNul(personne.telephone),
          courriel: texteOuNul(personne.courriel),
        })),
        identifiantsSources: saisie.identifiantsSources.map((identifiant) => ({
          systeme: texteOuNul(identifiant.systeme),
          valeur: identifiant.valeur,
        })),
      }),
    );
  }

  historique(usager: string): Promise<VersionDeLaFiche[]> {
    return firstValueFrom(
      this.http.get<VersionDeLaFiche[]>(urlApi(`/api/registre-usagers/${encodeURIComponent(usager)}/fiche/historique`)),
    );
  }

  rechercher(criteres: CriteresDeRecherche, page = 0): Promise<Page<UsagerTrouve>> {
    const parametres = new HttpParams({ fromObject: criteresDonnes(criteres) })
      .set('page', page)
      .set('taille', LIGNES_PAR_PAGE);
    return firstValueFrom(
      this.http.get<Page<UsagerTrouve>>(urlApi('/api/registre-usagers/recherche'), { params: parametres }),
    );
  }

  /** Les valeurs actives de chaque liste de la fiche, en une fois. */
  async listes(): Promise<ListesDeLaFiche> {
    const [langues, typesDAdresse, liens, roles, systemes] = await Promise.all(
      [LANGUE, TYPE_D_ADRESSE, LIEN_AVEC_L_USAGER, ROLE_DE_PERSONNE_RESSOURCE, SYSTEME_SOURCE].map((type) =>
        firstValueFrom(this.http.get<Choix[]>(urlApi(`/api/referentiels/${type}`))),
      ),
    );
    return { langues, typesDAdresse, liens, roles, systemes };
  }

  /**
   * Le NAM entier, sur demande expresse (maquette E05, Q-E05-2; ADR-0181, note 3) : le serveur consigne le geste au
   * journal des accès. Le NAM que la fiche a déjà reçu n'est jamais montré sans ce geste.
   */
  afficherLeNam(usager: string): Promise<NamAffiche> {
    return firstValueFrom(
      this.http.post<NamAffiche>(
        urlApi(`/api/registre-usagers/${encodeURIComponent(usager)}/fiche/affichage-du-nam`),
        null,
      ),
    );
  }

  /**
   * Les proches aidants qui ont déjà un compte, dès trois caractères (ADR-0206). La fiche retient le nom; l'identifiant
   * distingue deux homonymes et, quand c'est une adresse, remplit le courriel.
   */
  async chercherDesProches(saisie: string): Promise<readonly Suggestion[]> {
    const proches = await firstValueFrom(
      this.http.get<readonly ProchePropose[]>(urlApi('/api/registre-usagers/proches-connus'), {
        params: new HttpParams().set('saisie', saisie),
      }),
    );
    return proches.map((proche) => ({ valeur: proche.nom, libelle: proche.nom, details: proche.identifiant }));
  }
}
