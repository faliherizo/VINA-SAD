import { HttpClient } from '@angular/common/http';
import { Injectable, inject, signal } from '@angular/core';
import { firstValueFrom } from 'rxjs';

import { urlApi } from '../../noyau/configuration';

export interface Protocole {
  readonly code: string;
  readonly libelle: string;
  readonly exigeUnePasserelle: boolean;
}

export interface Format {
  readonly code: string;
  readonly libelle: string;
}

export interface Famille {
  readonly code: string;
  readonly libelle: string;
  readonly parametres: readonly string[];
}

export interface ParametreMesurable {
  readonly code: string;
  readonly libelle: string;
  readonly unite: string;
  readonly codeLoinc: string;
}

export interface ModeDeCollecte {
  readonly code: string;
  readonly libelle: string;
}

export interface ContratDIntegration {
  readonly protocoles: readonly Protocole[];
  readonly formats: readonly Format[];
  readonly familles: readonly Famille[];
  readonly parametres: readonly ParametreMesurable[];
  readonly modesDeCollecte: readonly ModeDeCollecte[];
}

/**
 * Contrat d'intégration, lu depuis le serveur.
 *
 * <p>Ni recopié dans la page, ni figé dans une constante : les protocoles reconnus, les formats
 * décodés et les paramètres mesurables sont des énumérations du domaine. Les redire ici en
 * produirait une seconde version, qui deviendrait fausse à la première évolution — et une
 * documentation d'intégration fausse fait perdre des heures à qui la croit avant de soupçonner le
 * document plutôt que son propre appel.
 */
@Injectable({ providedIn: 'root' })
export class ServiceIntegration {
  private readonly http = inject(HttpClient);
  private readonly contenu = signal<ContratDIntegration | null>(null);
  private readonly chargement = signal(false);

  readonly contrat = this.contenu.asReadonly();
  readonly enChargement = this.chargement.asReadonly();

  async charger(): Promise<void> {
    if (this.contenu() !== null) {
      return;
    }
    this.chargement.set(true);
    try {
      this.contenu.set(
        await firstValueFrom(
          this.http.get<ContratDIntegration>(
            urlApi('/api/objets-connectes/contrat-d-integration'),
          ),
        ),
      );
    } finally {
      this.chargement.set(false);
    }
  }
}
