import { ComponentFixture, TestBed } from '@angular/core/testing';
import { provideRouter } from '@angular/router';

import { HistoriqueDeLaFiche } from './historique-de-la-fiche';
import { ServiceFicheUsager, VersionDeLaFiche } from './service-fiche-usager';

/** Critère 3.4 : l'historique de la fiche, version par version; dix versions par page (ADR-0198). */
describe('Historique de la fiche', () => {
  let historique: jasmine.Spy;

  const version = (numero: number): VersionDeLaFiche => ({
    numero, auteur: 'agent.inscription', survenueA: '2026-12-01T10:00:00Z',
    changements: [{ champ: 'telephone', libelle: 'Téléphone', avant: null, apres: `418-555-${String(numero).padStart(4, '0')}` }],
  });

  async function monter(): Promise<ComponentFixture<HistoriqueDeLaFiche>> {
    TestBed.configureTestingModule({
      providers: [provideRouter([]), { provide: ServiceFicheUsager, useValue: { historique } }],
    });
    const fixture = TestBed.createComponent(HistoriqueDeLaFiche);
    fixture.componentRef.setInput('identifiant', 'u-1');
    fixture.detectChanges();
    await fixture.whenStable();
    fixture.detectChanges();
    return fixture;
  }

  const titres = (fixture: ComponentFixture<HistoriqueDeLaFiche>) =>
    [...(fixture.nativeElement as HTMLElement).querySelectorAll('section h2')].map((titre) => titre.id);

  it('au-delà de dix versions, l’historique se pagine; « Suivante » montre les plus anciennes', async () => {
    historique = jasmine.createSpy('historique').and.resolveTo(Array.from({ length: 12 }, (_, rang) => version(12 - rang)));
    const fixture = await monter();
    const page = fixture.nativeElement as HTMLElement;

    expect(historique).toHaveBeenCalledWith('u-1');
    expect(titres(fixture).length).toBe(10);
    expect(titres(fixture)[0]).toBe('version-12');
    expect(page.querySelector('nav.pagination')?.getAttribute('aria-label')).toBe('Pages : Versions de la fiche');

    page.querySelector<HTMLButtonElement>('nav.pagination [data-cible="suivante"]')!.click();
    fixture.detectChanges();
    expect(titres(fixture)).toEqual(['version-2', 'version-1']);
  });

  it('dix versions ou moins : aucune pagination; aucune version : l’écran le dit', async () => {
    historique = jasmine.createSpy('historique').and.resolveTo([version(1)]);
    let fixture = await monter();
    expect((fixture.nativeElement as HTMLElement).querySelector('nav.pagination')).toBeNull();
    // Le fil d'Ariane est celui de la coquille; la page garde seulement le retour à la fiche.
    expect((fixture.nativeElement as HTMLElement).querySelector('nav.fil')).toBeNull();
    expect((fixture.nativeElement as HTMLElement).querySelector('.retour a')?.getAttribute('href')).toBe('/usagers/u-1/fiche');

    TestBed.resetTestingModule();
    historique = jasmine.createSpy('historique').and.resolveTo([]);
    fixture = await monter();
    expect((fixture.nativeElement as HTMLElement).querySelector('.vide')).not.toBeNull();
  });

  it('un refus du serveur est dit, sans tableau', async () => {
    historique = jasmine.createSpy('historique').and.rejectWith(new Error('403'));
    const fixture = await monter();
    const page = fixture.nativeElement as HTMLElement;
    expect(page.querySelector('[role="status"]')?.textContent).toContain('ne peut pas');
    expect(page.querySelector('table')).toBeNull();
  });
});
