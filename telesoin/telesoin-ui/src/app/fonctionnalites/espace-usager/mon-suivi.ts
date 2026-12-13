import { ChangeDetectionStrategy, Component, computed, inject } from '@angular/core';

import { ContexteUtilisateur } from '../../noyau/contexte-utilisateur';
import { AvisDuCompte } from './avis-du-compte';
import { EspaceUsager } from './espace-usager';
import { libellesDeLEcran } from '../../noyau/libelles';
import { LIBELLES_MON_SUIVI } from './libelles-mon-suivi';

/**
 * Le suivi de l'usagère, à une adresse qu'elle peut retenir.
 *
 * <p>L'écran existait déjà, mais seulement sous « /mon-espace/{identifiant} » — un UUID de
 * trente-six caractères que personne ne connaît de soi-même. Il n'était donc atteignable qu'en
 * suivant un lien, jamais en tapant une adresse, jamais depuis un signet, et il ne pouvait pas
 * figurer au menu : une entrée de menu porte un chemin fixe.
 *
 * <p>Ce composant ne fait rien d'autre que retrouver l'identifiant dans la session et le passer à
 * l'écran existant. La session le porte déjà : c'est l'identité métier que le serveur rend à
 * l'ouverture, et pour une usagère c'est précisément l'identifiant de son dossier.
 */
@Component({
  selector: 'ts-mon-suivi',
  changeDetection: ChangeDetectionStrategy.OnPush,
  imports: [AvisDuCompte, EspaceUsager],
  template: `
    @if (identifiant(); as usager) {
      <ts-avis-du-compte />
      <ts-espace-usager [identifiant]="usager" />
    } @else {
      <!-- Ne devrait pas survenir : la garde de rôle exige déjà « usager ». Le dire vaut mieux
           qu'un écran blanc, qui se lit comme une panne. -->
      <section class="ts-carte ts-etat-vide">
        <strong>{{ t('ecran.mon-suivi.aucun-suivi-rattache-a-votre-compte') }}</strong>
        <span>{{ t('ecran.mon-suivi.votre-equipe-de-soins-peut-verifier-votre') }}</span>
      </section>
    }
  `,
})
export class MonSuivi {
  protected readonly t = libellesDeLEcran(LIBELLES_MON_SUIVI);
  private readonly contexte = inject(ContexteUtilisateur);

  protected readonly identifiant = computed(() => this.contexte.utilisateur()?.identifiant ?? null);
}
