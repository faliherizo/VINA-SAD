import { HttpClient, HttpErrorResponse, HttpParams } from '@angular/common/http';
import { ChangeDetectionStrategy, Component, OnInit, inject, signal } from '@angular/core';
import { ActivatedRoute, Router, RouterLink } from '@angular/router';
import { firstValueFrom } from 'rxjs';

import { urlApi } from '../../noyau/configuration';
import { libellesDeLEcran } from '../../noyau/libelles';
import { LIBELLES_LANCEMENT_CONTEXTUEL } from './libelles-lancement-contextuel';

/**
 * Appel contextuel depuis le DCI (critère 19.10, ADR-0066) : le DCI ouvre la plateforme sur l'usager qu'il affiche,
 * désigné par son NAM ({@code /lancement-contextuel?nam=…}); la session vient de la fédération d'identité partagée,
 * sans nouvelle authentification. L'écran retrouve le dossier sous les droits de la personne et l'y conduit; sinon il
 * dit pourquoi, et offre le registre.
 */
@Component({
  selector: 'ts-lancement-contextuel',
  changeDetection: ChangeDetectionStrategy.OnPush,
  imports: [RouterLink],
  template: `
    <h1>{{ t('ecran.lancement-contextuel.ouverture-du-dossier-depuis-le-dci') }}</h1>
    @if (erreur(); as message) {
      <p role="alert" class="erreur">{{ message }}</p>
      <p><a routerLink="/registre-usagers">{{ t('ecran.lancement-contextuel.chercher-l-usager-au-registre') }}</a></p>
    } @else {
      <p role="status">{{ t('ecran.lancement-contextuel.ouverture-du-dossier-de-l-usager') }}</p>
    }
  `,
  styles: `
    .erreur { font-weight: 600; }
  `,
})
export class LancementContextuel implements OnInit {
  protected readonly t = libellesDeLEcran(LIBELLES_LANCEMENT_CONTEXTUEL);
  private readonly http = inject(HttpClient);
  private readonly route = inject(ActivatedRoute);
  private readonly router = inject(Router);

  protected readonly erreur = signal<string | null>(null);

  ngOnInit(): void {
    void this.ouvrir();
  }

  private async ouvrir(): Promise<void> {
    const nam = (this.route.snapshot.queryParamMap.get('nam') ?? '').trim();
    if (!nam) {
      this.erreur.set(this.t('ecran.lancement-contextuel.le-dci-n-a-transmis-aucun-nam-le-dossier'));
      return;
    }
    try {
      const trouve = await firstValueFrom(this.http.get<{ identifiant: string }>(
        urlApi('/api/registre-usagers/contexte'), { params: new HttpParams().set('nam', nam) }));
      await this.router.navigate(['/usagers', trouve.identifiant]);
    } catch (refus) {
      const statut = refus instanceof HttpErrorResponse ? refus.status : 0;
      this.erreur.set(statut === 404 ? this.t('ecran.lancement-contextuel.aucun-dossier-de-l-etablissement-ne-porte')
        : this.t(statut === 403 ? 'ecran.lancement-contextuel.vos-droits-ne-permettent-pas-d-ouvrir' : 'ecran.lancement-contextuel.le-dossier-n-a-pas-pu-etre-ouvert-reessayez'));
    }
  }
}
