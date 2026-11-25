import { HttpClient } from '@angular/common/http';
import { Injectable, inject, signal } from '@angular/core';
import { firstValueFrom } from 'rxjs';

import { urlApi } from '../../noyau/configuration';
import {
  Consultation,
  DossierDeSante,
  EntreeChronologie,
  ListesDuDossier,
  Medicament,
  Probleme,
  Produit,
  AUCUN_VOLET_PERMIS,
  ValeurAttribuee,
  VoletAllergique,
  VoletsPermis,
} from '../../partage/modeles-sante';

/**
 * Accès au dossier de santé d'un usager.
 *
 * <p>Le dossier entier se charge d'une seule requête : cinq volets s'affichent ensemble, et cinq
 * requêtes produiraient cinq états de chargement décalés — l'écran clignoterait au premier
 * affichage, et à chaque écriture.
 *
 * <p>Chaque écriture rend l'état à jour du volet concerné, que le service réinjecte dans le
 * dossier courant. Recharger tout après chaque saisie ferait perdre la position de défilement et
 * l'ouverture des sections dépliées, ce qui est exactement ce qu'on remarque quand on saisit dix
 * lignes à la suite.
 */
@Injectable({ providedIn: 'root' })
export class ServiceSante {
  private readonly http = inject(HttpClient);

  private readonly dossierCourant = signal<DossierDeSante | null>(null);
  private readonly chronologieCourante = signal<readonly EntreeChronologie[]>([]);
  private readonly chargementEnCours = signal(false);
  private readonly introuvable = signal(false);
  private readonly usagerCourant = signal<string | null>(null);

  readonly dossier = this.dossierCourant.asReadonly();
  readonly chronologie = this.chronologieCourante.asReadonly();
  readonly enChargement = this.chargementEnCours.asReadonly();
  readonly estIntrouvable = this.introuvable.asReadonly();
  readonly usager = this.usagerCourant.asReadonly();

  /**
   * L'adresse complète est écrite à chaque appel, jamais assemblée par morceaux.
   *
   * <p>Un `base()` qui rendrait « /api/usagers/…/sante » économiserait quelques caractères et
   * coûterait deux choses : une adresse qu'on ne peut plus lire d'un coup d'œil dans le code, et
   * une adresse que la vérification des adresses orphelines ne sait plus reconnaître. Les deux
   * comptent plus que la répétition.
   */
  private usagerOuVide(): string {
    return this.usagerCourant() ?? '';
  }

  async charger(identifiantUsager: string): Promise<void> {
    this.usagerCourant.set(identifiantUsager);
    this.chargementEnCours.set(true);
    this.introuvable.set(false);
    try {
      this.dossierCourant.set(
        await firstValueFrom(
          this.http.get<DossierDeSante>(urlApi(`/api/usagers/${identifiantUsager}/sante`)),
        ),
      );
    } catch {
      // L'intercepteur d'erreurs a déjà informé la personne ; on bascule sur un état vide explicite
      // plutôt que de laisser un écran à moitié rempli qui donnerait à croire à un dossier vide.
      this.dossierCourant.set(null);
      this.introuvable.set(true);
    } finally {
      this.chargementEnCours.set(false);
    }
  }

  /**
   * La chronologie n'est chargée qu'à l'ouverture de son onglet.
   *
   * <p>Elle rassemble sept sources et n'est utile qu'à qui la regarde ; la charger d'office
   * ralentirait l'affichage du dossier pour tout le monde.
   */
  async chargerLaChronologie(): Promise<void> {
    this.chronologieCourante.set(
      await firstValueFrom(
        this.http.get<EntreeChronologie[]>(urlApi(`/api/usagers/${this.usagerOuVide()}/sante/chronologie`)),
      ),
    );
  }

  // ------------------------------------------------------------------ Problèmes

  async consignerUnProbleme(demande: {
    libelle: string;
    systemeDeCodage?: string | null;
    code?: string | null;
    constateA: string;
    precision?: string | null;
  }): Promise<void> {
    const probleme = await firstValueFrom(
      this.http.post<Probleme>(urlApi(`/api/usagers/${this.usagerOuVide()}/sante/problemes`), demande),
    );
    this.majDossier((dossier) => ({ ...dossier, problemes: [probleme, ...dossier.problemes] }));
  }

  async resoudreUnProbleme(identifiant: string, resoluA: string): Promise<void> {
    const probleme = await firstValueFrom(
      this.http.post<Probleme>(urlApi(`/api/usagers/${this.usagerOuVide()}/sante/problemes/${identifiant}/resolution`), {
        resoluA,
      }),
    );
    this.remplacerLeProbleme(probleme);
  }

  async signalerUneErreur(identifiant: string, motif: string): Promise<void> {
    const probleme = await firstValueFrom(
      this.http.post<Probleme>(urlApi(`/api/usagers/${this.usagerOuVide()}/sante/problemes/${identifiant}/erreur`), { motif }),
    );
    this.remplacerLeProbleme(probleme);
  }

  // ------------------------------------------------------------------ Allergies

  /** Catégorie et criticité : identifiants de valeurs des référentiels; le serveur refuse une absence. */
  async consignerUneAllergie(demande: {
    substance: string;
    categorie: string | null;
    criticite: string | null;
    reaction?: string | null;
  }): Promise<void> {
    this.majVoletAllergique(
      await firstValueFrom(
        this.http.post<VoletAllergique>(urlApi(`/api/usagers/${this.usagerOuVide()}/sante/allergies`), demande),
      ),
    );
  }

  async reviserUneAllergie(
    identifiant: string,
    demande: { statut: string; criticite?: string | null; reaction?: string | null; motif: string },
  ): Promise<void> {
    this.majVoletAllergique(
      await firstValueFrom(
        this.http.post<VoletAllergique>(
          urlApi(
            `/api/usagers/${this.usagerOuVide()}/sante/allergies/${identifiant}/revision`,
          ),
          demande,
        ),
      ),
    );
  }

  async declarerAucuneAllergie(): Promise<void> {
    this.majVoletAllergique(
      await firstValueFrom(
        this.http.post<VoletAllergique>(urlApi(`/api/usagers/${this.usagerOuVide()}/sante/allergies/aucune-connue`), {}),
      ),
    );
  }

  // ------------------------------------------------------------------ Médication

  async chercherUnProduit(terme: string): Promise<readonly Produit[]> {
    if (terme.trim().length < 3) {
      return [];
    }
    return firstValueFrom(
      this.http.get<Produit[]>(urlApi(`/api/usagers/${this.usagerOuVide()}/sante/produits`), {
        params: { terme: terme.trim() },
      }),
    );
  }

  async consignerUnMedicament(demande: {
    codeProduit?: string | null;
    denomination: string;
    posologie: string;
    /** Identifiant de la valeur du référentiel des voies; le serveur refuse une absence. */
    voie: string | null;
    /** Identifiant de la valeur du référentiel des sources; le serveur refuse une absence. */
    source: string | null;
    prescripteur?: string | null;
    debutA: string;
    derogationAllergie?: string | null;
  }): Promise<void> {
    this.majMedication(
      await firstValueFrom(
        this.http.post<Medicament[]>(urlApi(`/api/usagers/${this.usagerOuVide()}/sante/medication`), demande),
      ),
    );
  }

  async arreterUnTraitement(identifiant: string, finA: string, motif: string): Promise<void> {
    this.majMedication(
      await firstValueFrom(
        this.http.post<Medicament[]>(urlApi(`/api/usagers/${this.usagerOuVide()}/sante/medication/${identifiant}/arret`), {
          finA,
          motif,
        }),
      ),
    );
  }

  // ------------------------------------------------------------------ Volets permis

  /**
   * Les volets que la personne peut écrire (Devis 4.1, US-452). Sans réponse, aucun : l'écran n'offre pas un
   * geste que le serveur refuserait, et la lecture du dossier reste entière.
   */
  async voletsPermis(): Promise<VoletsPermis> {
    try {
      return await firstValueFrom(this.http.get<VoletsPermis>(urlApi('/api/sante/volets-permis')));
    } catch {
      return AUCUN_VOLET_PERMIS;
    }
  }

  // ------------------------------------------------------------------ Référentiels

  /**
   * Catégories, criticités, sources et niveaux d'urgence de l'établissement, avec leurs attributs
   * (FONC-T03). L'écran en lit les attributs pour annoncer une règle avant l'envoi — réaction
   * exigée, prescripteur demandé, suite obligatoire —; le serveur reste seul juge.
   */
  async listesDuDossier(): Promise<ListesDuDossier> {
    const [categories, criticites, sources, niveaux] = await Promise.all([
      this.referentiel('categorie-d-allergie'),
      this.referentiel('criticite-d-allergie'),
      this.referentiel('source-de-la-medication'),
      this.referentiel('niveau-d-urgence'),
    ]);
    return { categories, criticites, sources, niveaux };
  }

  private async referentiel(type: string): Promise<ValeurAttribuee[]> {
    try {
      return await firstValueFrom(this.http.get<ValeurAttribuee[]>(urlApi(`/api/referentiels/${type}`)));
    } catch {
      // Sans la liste, l'écran n'annonce pas la règle; le serveur la fait respecter quand même.
      return [];
    }
  }

  // ------------------------------------------------------------------ Consultations

  /** Voies de mesure de la température, tirées du référentiel de l'établissement (FONC-T03). */
  async voiesDeTemperature(): Promise<{ id: string; libelle: string }[]> {
    try {
      return await firstValueFrom(
        this.http.get<{ id: string; libelle: string }[]>(urlApi('/api/referentiels/voie-de-temperature')),
      );
    } catch {
      // Sans la liste, la température ne se consigne pas : le serveur refuse une voie manquante.
      return [];
    }
  }

  async consignerUneConsultation(demande: Record<string, unknown>): Promise<Consultation> {
    const consultation = await firstValueFrom(
      this.http.post<Consultation>(urlApi(`/api/usagers/${this.usagerOuVide()}/sante/consultations`), demande),
    );
    this.majDossier((dossier) => ({
      ...dossier,
      consultations: [consultation, ...dossier.consultations],
    }));
    return consultation;
  }

  async cloreUneConsultation(
    identifiant: string,
    demande: { constat: string; niveauDUrgence: string; suite?: string | null },
  ): Promise<void> {
    const consultation = await firstValueFrom(
      this.http.post<Consultation>(
        urlApi(`/api/usagers/${this.usagerOuVide()}/sante/consultations/${identifiant}/cloture`),
        demande,
      ),
    );
    this.majDossier((dossier) => ({
      ...dossier,
      consultations: dossier.consultations.map((existante) =>
        existante.identifiant === consultation.identifiant ? consultation : existante,
      ),
    }));
  }

  /**
   * Après une rectification, la consultation d'origine change d'état côté serveur.
   *
   * <p>La recharger entièrement est ici le bon choix : l'écriture a modifié deux lignes, et
   * reconstituer localement l'état de la seconde reviendrait à réimplanter dans le navigateur une
   * règle que le domaine porte déjà.
   */
  async rechargerApresRectification(): Promise<void> {
    const usager = this.usagerCourant();
    if (usager) {
      await this.charger(usager);
    }
  }

  private remplacerLeProbleme(probleme: Probleme): void {
    this.majDossier((dossier) => ({
      ...dossier,
      problemes: dossier.problemes.map((existant) =>
        existant.identifiant === probleme.identifiant ? probleme : existant,
      ),
    }));
  }

  private majVoletAllergique(allergies: VoletAllergique): void {
    this.majDossier((dossier) => ({ ...dossier, allergies }));
  }

  private majMedication(medication: readonly Medicament[]): void {
    this.majDossier((dossier) => ({ ...dossier, medication }));
  }

  private majDossier(transformation: (dossier: DossierDeSante) => DossierDeSante): void {
    const dossier = this.dossierCourant();
    if (dossier) {
      this.dossierCourant.set(transformation(dossier));
    }
  }
}
