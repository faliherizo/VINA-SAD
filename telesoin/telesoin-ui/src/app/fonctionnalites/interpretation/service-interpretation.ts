import { HttpClient } from '@angular/common/http';
import { Injectable, inject, signal } from '@angular/core';
import { firstValueFrom } from 'rxjs';

import { urlApi } from '../../noyau/configuration';
import {
  DecisionDeConsentement,
  ExtraitDeSynthese,
  Synthese,
  TacheRetenue,
} from '../../partage/modeles-sante';
import { libellesDeLEcran } from '../../noyau/libelles';
import { LIBELLES_SERVICE_INTERPRETATION } from './libelles-service-interpretation';

/**
 * Aide à l'interprétation clinique.
 *
 * <p>Une particularité gouverne ce service : <strong>l'indisponibilité du rédacteur n'est pas une
 * erreur ordinaire</strong>. Le serveur répond 503, et l'écran doit dire « le service manque,
 * réessayez » plutôt que « une erreur est survenue » — la personne renoncerait, alors que la
 * lecture aboutira sans doute à la tentative suivante. C'est la même conduite que le socle SIGCT
 * tient devant une panne du filtre d'orientation.
 */
@Injectable({ providedIn: 'root' })
export class ServiceInterpretation {
  private readonly t = libellesDeLEcran(LIBELLES_SERVICE_INTERPRETATION);
  private readonly http = inject(HttpClient);

  private readonly synthesesCourantes = signal<readonly Synthese[]>([]);
  private readonly fileCourante = signal<readonly Synthese[]>([]);
  private readonly decisionCourante = signal<DecisionDeConsentement | null>(null);
  private readonly redactionEnCours = signal(false);
  private readonly indisponible = signal<string | null>(null);

  readonly syntheses = this.synthesesCourantes.asReadonly();
  readonly file = this.fileCourante.asReadonly();
  readonly decision = this.decisionCourante.asReadonly();
  readonly enRedaction = this.redactionEnCours.asReadonly();
  readonly messageDIndisponibilite = this.indisponible.asReadonly();

  async chargerLesSyntheses(usager: string): Promise<void> {
    this.synthesesCourantes.set(
      await firstValueFrom(
        this.http.get<Synthese[]>(urlApi(`/api/usagers/${usager}/interpretations`)),
      ),
    );
  }

  async chargerLaFile(limite = 20): Promise<void> {
    this.fileCourante.set(
      await firstValueFrom(
        this.http.get<Synthese[]>(urlApi('/api/interpretations/en-attente'), {
          params: { limite },
        }),
      ),
    );
  }

  async chargerUneSynthese(identifiant: string): Promise<Synthese> {
    return firstValueFrom(
      this.http.get<Synthese>(urlApi(`/api/interpretations/${identifiant}`)),
    );
  }

  async chargerLaDecision(usager: string): Promise<void> {
    this.decisionCourante.set(
      await firstValueFrom(
        this.http.get<DecisionDeConsentement>(urlApi(`/api/usagers/${usager}/consentement-aide`)),
      ),
    );
  }

  async consigner(
    usager: string,
    demande: { accorde: boolean; autoriseLeRedacteurDistant: boolean; note?: string | null },
  ): Promise<void> {
    this.decisionCourante.set(
      await firstValueFrom(
        this.http.post<DecisionDeConsentement>(
          urlApi(`/api/usagers/${usager}/consentement-aide`),
          demande,
        ),
      ),
    );
  }

  /**
   * Demande une lecture.
   *
   * <p>Le message d'indisponibilité est conservé à part : c'est un état de l'écran, pas une
   * notification passagère. Une bannière qui disparaît au bout de cinq secondes laisse la personne
   * devant un écran inchangé sans savoir pourquoi rien ne s'est passé.
   */
  async demanderUneLecture(usager: string, jours: number, motif: string | null): Promise<void> {
    this.redactionEnCours.set(true);
    this.indisponible.set(null);
    try {
      const synthese = await firstValueFrom(
        this.http.post<Synthese>(urlApi(`/api/usagers/${usager}/interpretation`), {
          joursDeFenetre: jours,
          motif,
        }),
      );
      this.synthesesCourantes.set([synthese, ...this.synthesesCourantes()]);
    } catch (erreur: unknown) {
      const reponse = erreur as { status?: number; error?: { detail?: string } };
      if (reponse.status === 503) {
        this.indisponible.set(
          reponse.error?.detail ??
            this.t('ecran.service-interpretation.l-aide-a-l-interpretation-est-momentanement'),
        );
      }
      throw erreur;
    } finally {
      this.redactionEnCours.set(false);
    }
  }

  async statuer(
    identifiant: string,
    statut: 'VALIDEE' | 'CORRIGEE' | 'ECARTEE',
    commentaire: string | null,
  ): Promise<Synthese> {
    const statuee = await firstValueFrom(
      this.http.post<Synthese>(urlApi(`/api/interpretations/${identifiant}/revue`), {
        statut,
        commentaire,
      }),
    );
    this.synthesesCourantes.set(
      this.synthesesCourantes().map((synthese) =>
        synthese.identifiant === identifiant ? statuee : synthese,
      ),
    );
    this.fileCourante.set(
      this.fileCourante().filter((synthese) => synthese.identifiant !== identifiant),
    );
    return statuee;
  }

  async retenirUneSuite(identifiant: string, rang: number): Promise<TacheRetenue> {
    return firstValueFrom(
      this.http.post<TacheRetenue>(
        urlApi(`/api/interpretations/${identifiant}/recommandations/${rang}/retenir`),
        {},
      ),
    );
  }

  // ------------------------------------------------------------------ Espace de l'usager

  async mesRapports(usager: string): Promise<readonly ExtraitDeSynthese[]> {
    return firstValueFrom(
      this.http.get<ExtraitDeSynthese[]>(
        urlApi(`/api/espace-usager/${usager}/rapport-de-sante`),
      ),
    );
  }

  async demanderMonRapport(usager: string): Promise<{ message: string }> {
    return firstValueFrom(
      this.http.post<{ message: string }>(
        urlApi(`/api/espace-usager/${usager}/rapport-de-sante`),
        {},
      ),
    );
  }

  async monConsentement(usager: string): Promise<DecisionDeConsentement> {
    return firstValueFrom(
      this.http.get<DecisionDeConsentement>(
        urlApi(`/api/espace-usager/${usager}/consentement-aide`),
      ),
    );
  }

  async deciderPourMoi(
    usager: string,
    demande: { accorde: boolean; autoriseLeRedacteurDistant: boolean; note?: string | null },
  ): Promise<DecisionDeConsentement> {
    return firstValueFrom(
      this.http.post<DecisionDeConsentement>(
        urlApi(`/api/espace-usager/${usager}/consentement-aide`),
        demande,
      ),
    );
  }
}
