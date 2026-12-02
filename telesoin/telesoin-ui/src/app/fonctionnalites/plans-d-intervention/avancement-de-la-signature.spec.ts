import { provideHttpClient } from '@angular/common/http';
import { HttpTestingController, provideHttpClientTesting } from '@angular/common/http/testing';
import { TestBed } from '@angular/core/testing';

import { urlApi } from '../../noyau/configuration';
import { livre } from '../../noyau/libelles';
import { LIBELLES_SERVICE_SIGNATURES } from '../../partage/libelles-service-signatures';
import { EtatDeLEtape, VueDuDocument, VueEtapeDuCircuit } from '../../partage/service-signatures';
import { AvancementDeLaSignature, avancementEnClair } from './avancement-de-la-signature';
import { LIBELLES_AVANCEMENT_DE_LA_SIGNATURE } from './libelles-avancement-de-la-signature';

const t = livre({ ...LIBELLES_AVANCEMENT_DE_LA_SIGNATURE, ...LIBELLES_SERVICE_SIGNATURES });

function etape(rang: number, nature: 'COSIGNATURE' | 'APPROBATION', etat: EtatDeLEtape): VueEtapeDuCircuit {
  return { rang, nature, groupe: { nature: 'ROLE', code: 'r', libelle: `Groupe ${rang}` }, signaturesRequises: 1,
    obtenues: etat === 'FAITE' ? 1 : 0, etat };
}

function vue(etat: VueDuDocument['etat'], etapes?: readonly VueEtapeDuCircuit[], remplace = false): VueDuDocument {
  return {
    type: 'version-de-plan', libelleDuType: 'Version de plan', document: 'p1-v2', titre: 'PTI', auteur: 'inf',
    etat, empreinte: null, integre: null, regle: null, actes: [], actions: [], fuseau: 'America/Toronto',
    circuit: etapes ? { etapes, remplace } : undefined,
  };
}

/** US-572 (maquette E08 ⑤; addenda 1 Q25) : l'étape du circuit de signatures, en mots. */
describe('Avancement de la signature d’une version de plan', () => {
  const circuit = (premiere: EtatDeLEtape, seconde: EtatDeLEtape) =>
    [etape(1, 'COSIGNATURE', premiere), etape(2, 'APPROBATION', seconde)];

  it('dit l’étape attendue, son rang sur le total, sa nature et qui doit la faire', () => {
    expect(avancementEnClair(vue('EN_ATTENTE_D_APPROBATION', circuit('FAITE', 'OUVERTE')), t))
      .toBe('Étape 3 sur 3 : approbation, attendue de « Groupe 2 » (0 sur 1)');
    expect(avancementEnClair(vue('EN_ATTENTE_DE_COSIGNATURE', circuit('OUVERTE', 'A_VENIR')), t))
      .toBe('Étape 2 sur 3 : cosignature, attendue de « Groupe 1 » (0 sur 1)');
  });

  it('la signature de l’auteur est l’étape 1; un circuit fait est complet', () => {
    expect(avancementEnClair(vue('A_SIGNER', circuit('A_VENIR', 'A_VENIR')), t))
      .toBe('Étape 1 sur 3 : signature de l\'auteur, attendue');
    expect(avancementEnClair(vue('NON_SIGNE', circuit('A_VENIR', 'A_VENIR')), t))
      .toBe('Étape 1 sur 3 : signature de l\'auteur, attendue');
    expect(avancementEnClair(vue('SIGNE', circuit('FAITE', 'FAITE')), t)).toBe('Signé, circuit complet (3 étapes sur 3)');
  });

  it('un refus, un circuit interrompu ou l’absence de circuit se disent par l’état seul', () => {
    expect(avancementEnClair(vue('REFUSE', circuit('OUVERTE', 'A_VENIR')), t)).toBe('Refusé — à corriger par ajout');
    expect(avancementEnClair(vue('SIGNE', circuit('FAITE', 'OUVERTE'), true), t))
      .toBe('Circuit interrompu : une version plus récente le remplace');
    expect(avancementEnClair(vue('SIGNE'), t)).toBe('Signé');
    expect(avancementEnClair(vue('SIGNE', []), t)).toBe('Signé');
    expect(avancementEnClair(vue('SIGNE', [etape(1, 'COSIGNATURE', 'INTERROMPUE')]), t)).toBe('Signé');
  });

  describe('composant', () => {
    let serveur: HttpTestingController;

    beforeEach(() => {
      TestBed.configureTestingModule({ providers: [provideHttpClient(), provideHttpClientTesting()] });
      serveur = TestBed.inject(HttpTestingController);
    });

    afterEach(() => serveur.verify());

    function monter(): () => string {
      const fixture = TestBed.createComponent(AvancementDeLaSignature);
      fixture.componentRef.setInput('usager', 'u1');
      fixture.componentRef.setInput('plan', 'p1');
      fixture.componentRef.setInput('version', 2);
      fixture.detectChanges();
      return () => {
        fixture.detectChanges();
        return (fixture.nativeElement as HTMLElement).textContent?.trim() ?? '';
      };
    }

    const adresse = urlApi('/api/signatures/usagers/u1/documents/version-de-plan/p1-v2');

    it('lit l’état de la version au point d’entrée du panneau « Signature », puis le dit', async () => {
      const texte = monter();
      expect(texte()).toBe('Signature de la version 2 : lecture en cours…');
      serveur.expectOne(adresse).flush(vue('EN_ATTENTE_DE_COSIGNATURE', circuit('OUVERTE', 'A_VENIR')));
      await new Promise((resolution) => setTimeout(resolution, 0));
      expect(texte()).toBe('Signature de la version 2 : Étape 2 sur 3 : cosignature, attendue de « Groupe 1 » (0 sur 1)');
    });

    it('une lecture en échec le dit, sans rien masquer de la liste', async () => {
      const texte = monter();
      serveur.expectOne(adresse).flush({}, { status: 503, statusText: 'Indisponible' });
      await new Promise((resolution) => setTimeout(resolution, 0));
      expect(texte()).toBe('Signature de la version 2 : l\'état de signature n\'a pas pu être lu');
    });
  });
});
