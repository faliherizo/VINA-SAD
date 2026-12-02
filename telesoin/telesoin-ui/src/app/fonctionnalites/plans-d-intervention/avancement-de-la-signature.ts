import { ChangeDetectionStrategy, Component, effect, inject, input, signal } from '@angular/core';

import { Traduction, libellesDeLEcran } from '../../noyau/libelles';
import { LIBELLES_SERVICE_SIGNATURES } from '../../partage/libelles-service-signatures';
import { ETATS_EN_CLAIR, ServiceSignatures, VueDuDocument } from '../../partage/service-signatures';
import { LIBELLES_AVANCEMENT_DE_LA_SIGNATURE } from './libelles-avancement-de-la-signature';

const LIBELLES = { ...LIBELLES_AVANCEMENT_DE_LA_SIGNATURE, ...LIBELLES_SERVICE_SIGNATURES };
type Cle = keyof typeof LIBELLES;

/**
 * Où en est la signature d'un document, en une phrase (addenda 1 Q25, ADR-0173) : « Étape 2 sur 3 : approbation,
 * attendue de « Coordination clinique » (0 sur 1) ». La signature de l'auteur est l'étape 1; les étapes du circuit
 * suivent dans leur ordre. Sans circuit (aucune règle, ou serveur antérieur à la matrice), l'état de signature seul.
 *
 * <p>Fonction pure, à part du composant : la liste des plans et ses essais la lisent sans rien charger.
 */
export function avancementEnClair(vue: VueDuDocument, t: Traduction<Cle>): string {
  if (vue.circuit?.remplace) {
    return t('ecran.avancement-de-la-signature.circuit-interrompu');
  }
  const etapes = vue.circuit?.etapes ?? [];
  if (etapes.length === 0) {
    return ETATS_EN_CLAIR(t)[vue.etat];
  }
  const total = etapes.length + 1;
  if (vue.etat === 'NON_SIGNE' || vue.etat === 'A_SIGNER') {
    return t('ecran.avancement-de-la-signature.signature-attendue', { total });
  }
  const ouverte = etapes.findIndex((etape) => etape.etat === 'OUVERTE');
  if (vue.etat !== 'REFUSE' && ouverte >= 0) {
    const etape = etapes[ouverte];
    return t('ecran.avancement-de-la-signature.etape-attendue', {
      rang: ouverte + 2, total, groupe: etape.groupe.libelle, obtenues: etape.obtenues,
      requises: etape.signaturesRequises,
      nature: t(etape.nature === 'COSIGNATURE' ? 'ecran.avancement-de-la-signature.cosignature'
        : 'ecran.avancement-de-la-signature.approbation'),
    });
  }
  if (vue.etat === 'SIGNE' && etapes.every((etape) => etape.etat === 'FAITE')) {
    return t('ecran.avancement-de-la-signature.circuit-complet', { total });
  }
  return ETATS_EN_CLAIR(t)[vue.etat];
}

/**
 * L'avancement de la signature d'une version de plan, dans la liste des plans de l'usager (US-572, maquette E08 ⑤) :
 * l'étape en mots — jamais une pastille de couleur seule —, lue au point d'entrée du panneau « Signature »
 * (`GET /api/signatures/usagers/{id}/documents/version-de-plan/{plan}-v{n}`), sans rien y ajouter.
 */
@Component({
  selector: 'ts-avancement-de-la-signature',
  changeDetection: ChangeDetectionStrategy.OnPush,
  template: `<p class="avancement">{{ t('ecran.avancement-de-la-signature.version', { numero: version(), avancement: texte() }) }}</p>`,
  styles: `
    .avancement {
      margin: 0;
      font-size: var(--ts-taille-s);
      font-weight: var(--ts-graisse-moyenne);
      overflow-wrap: anywhere;
    }
  `,
})
export class AvancementDeLaSignature {
  readonly usager = input.required<string>();
  readonly plan = input.required<string>();
  readonly version = input.required<number>();

  protected readonly t = libellesDeLEcran(LIBELLES);
  private readonly service = inject(ServiceSignatures);
  protected readonly texte = signal(this.t('ecran.avancement-de-la-signature.en-lecture'));

  constructor() {
    effect(() => {
      const [usager, plan, version] = [this.usager(), this.plan(), this.version()];
      void this.charger(usager, `${plan}-v${version}`);
    });
  }

  private async charger(usager: string, document: string): Promise<void> {
    try {
      this.texte.set(avancementEnClair(await this.service.document(usager, 'version-de-plan', document), this.t));
    } catch {
      // Aucune règle lisible, ou panne : la phrase le dit, la liste reste lisible.
      this.texte.set(this.t('ecran.avancement-de-la-signature.non-lu'));
    }
  }
}
