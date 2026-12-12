import { HttpClient, HttpParams } from '@angular/common/http';
import { Injectable, inject } from '@angular/core';
import { firstValueFrom } from 'rxjs';

import { urlApi } from '../noyau/configuration';
import { Suggestion } from './champ-autocompletion';

/** Un intervenant proposé par le serveur : l'identifiant de connexion que l'écran retient, le nom qu'il affiche. */
interface IntervenantPropose {
  readonly identifiant: string;
  readonly nom: string;
}

/**
 * Le personnel de l'établissement proposé dès trois caractères aux écrans d'administration qui nomment un compte
 * (US-635, ADR-0239). Le serveur tient le seuil, borne la liste à dix et ne rend ni l'usager, ni son proche, ni un
 * partenaire : l'écran n'a qu'à afficher.
 */
@Injectable({ providedIn: 'root' })
export class IntervenantsConnus {
  private readonly http = inject(HttpClient);

  /** Liée à l'instance, pour être passée telle quelle à `ts-champ-autocompletion`. */
  readonly chercher = async (saisie: string): Promise<readonly Suggestion[]> => {
    const proposes = await firstValueFrom(
      this.http.get<readonly IntervenantPropose[]>(urlApi('/api/organisation/intervenants-connus'), {
        params: new HttpParams().set('saisie', saisie),
      }),
    );
    return proposes.map((propose) => ({ valeur: propose.identifiant, libelle: propose.nom, details: propose.identifiant }));
  };
}
