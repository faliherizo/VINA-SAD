import { HttpClient, HttpErrorResponse, HttpParams } from '@angular/common/http';
import { ChangeDetectionStrategy, Component, OnInit, inject, signal } from '@angular/core';
import { ActivatedRoute, Router, RouterLink } from '@angular/router';
import { firstValueFrom } from 'rxjs';

import { urlApi } from '../../noyau/configuration';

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
    <h1>Ouverture du dossier depuis le DCI</h1>
    @if (erreur(); as message) {
      <p role="alert" class="erreur">{{ message }}</p>
      <p><a routerLink="/registre-usagers">Chercher l’usager au registre</a></p>
    } @else {
      <p role="status">Ouverture du dossier de l'usager…</p>
    }
  `,
  styles: `
    .erreur { font-weight: 600; }
  `,
})
export class LancementContextuel implements OnInit {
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
      this.erreur.set('Le DCI n’a transmis aucun NAM : le dossier ne peut être ouvert.');
      return;
    }
    try {
      const trouve = await firstValueFrom(this.http.get<{ identifiant: string }>(
        urlApi('/api/registre-usagers/contexte'), { params: new HttpParams().set('nam', nam) }));
      await this.router.navigate(['/usagers', trouve.identifiant]);
    } catch (refus) {
      const statut = refus instanceof HttpErrorResponse ? refus.status : 0;
      this.erreur.set(statut === 404 ? 'Aucun dossier de l’établissement ne porte ce NAM.'
        : statut === 403 ? 'Vos droits ne permettent pas d’ouvrir ce dossier.'
          : 'Le dossier n’a pas pu être ouvert : réessayez, ou cherchez l’usager au registre.');
    }
  }
}
