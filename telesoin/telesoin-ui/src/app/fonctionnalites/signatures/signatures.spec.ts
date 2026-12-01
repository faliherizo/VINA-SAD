import { provideHttpClient } from '@angular/common/http';
import { HttpTestingController, provideHttpClientTesting } from '@angular/common/http/testing';
import { ComponentFixture, TestBed } from '@angular/core/testing';

import { urlApi } from '../../noyau/configuration';
import { VueATraiter } from '../../partage/service-signatures';
import { Signatures } from './signatures';

/** La file « à cosigner / à approuver » (critère 4.8, ADR-0041). */
describe('Signatures (file à décider)', () => {
  let fixture: ComponentFixture<Signatures>;
  let serveur: HttpTestingController;
  const file = urlApi('/api/signatures/a-traiter');
  const item: VueATraiter = {
    usager: 'u1', nomDeLUsager: 'Boucher, Sophie', type: 'fiche-de-formulaire', libelleDuType: 'Fiche',
    document: 'f1', titre: 'Évaluation de plaie', auteur: 'Julie Tremblay', signeLe: '2026-11-19T15:00:00Z',
    signeLeLocal: '2026-11-19 10:00', etape: 'COSIGNATURE', role: { code: 'P', libelle: 'Pilotage clinique' },
  };

  async function stabiliser(): Promise<void> {
    await new Promise((resolution) => setTimeout(resolution, 0));
    fixture.detectChanges();
  }

  function texte(): string {
    return (fixture.nativeElement as HTMLElement).textContent ?? '';
  }

  function bouton(libelle: string): HTMLButtonElement {
    return [...(fixture.nativeElement as HTMLElement).querySelectorAll('button')]
      .find((candidat) => candidat.textContent?.trim() === libelle)!;
  }

  beforeEach(() => {
    TestBed.configureTestingModule({ imports: [Signatures], providers: [provideHttpClient(), provideHttpClientTesting()] });
    serveur = TestBed.inject(HttpTestingController);
    fixture = TestBed.createComponent(Signatures);
    fixture.detectChanges();
  });

  afterEach(() => serveur.verify());

  it('montre ce qui attend la personne, et ouvre puis ferme le panneau du document', async () => {
    serveur.expectOne(file).flush([item, { ...item, document: 'f2', etape: 'APPROBATION', rang: 2 }]);
    await stabiliser();
    expect(texte()).toContain('Approbation attendue (étape 2 du circuit) — Évaluation de plaie');
    expect(texte()).toContain('Cosignature attendue — Évaluation de plaie');
    expect(texte()).toContain('Signé par Julie Tremblay le 2026-11-19 10:00 · rôle ou équipe exigé : Pilotage clinique');
    bouton('Ouvrir').click();
    fixture.detectChanges();
    serveur.expectOne(urlApi('/api/signatures/usagers/u1/documents/fiche-de-formulaire/f1')).flush({
      type: 'fiche-de-formulaire', libelleDuType: 'Fiche', document: 'f1', titre: 'Évaluation', auteur: 'inf',
      etat: 'EN_ATTENTE_DE_COSIGNATURE', empreinte: null, integre: true, regle: null, actes: [], actions: [],
      fuseau: 'America/Toronto',
    });
    await stabiliser();
    expect(texte()).toContain('Signé — cosignature attendue');
    bouton('Fermer').click();
    fixture.detectChanges();
    expect(texte()).not.toContain('Signé — cosignature attendue');
  });

  it('vide ou en panne : rien à décider; « Actualiser » relit', async () => {
    serveur.expectOne(file).error(new ProgressEvent('panne'));
    await stabiliser();
    expect(texte()).toContain('Rien à cosigner ni à approuver.');
    bouton('Actualiser').click();
    serveur.expectOne(file).flush([]);
    await stabiliser();
    expect(texte()).toContain('Rien à cosigner ni à approuver.');
  });
});
