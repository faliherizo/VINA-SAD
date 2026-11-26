import { provideHttpClient } from '@angular/common/http';
import { HttpTestingController, provideHttpClientTesting } from '@angular/common/http/testing';
import { ComponentFixture, TestBed } from '@angular/core/testing';

import { urlApi } from '../noyau/configuration';
import { FRANCAIS, memoriserLaLangue } from '../noyau/langues';
import { LibellesDeLInterface } from '../noyau/libelles';
import { SelectionReferentiel } from './selection-referentiel';

/**
 * Liste de choix d'un référentiel (US-203) : les options viennent de l'API, la valeur retenue est
 * l'identifiant, une liste dépendante passe son parent, un échec se dit.
 */
describe('Sélection dans un référentiel', () => {
  let fixture: ComponentFixture<SelectionReferentiel>;
  let http: HttpTestingController;

  const adresse = urlApi('/api/referentiels/type-d-intervention');
  const valeurs = [
    { id: 'a', code: 'APPEL', libelle: 'Appel', active: true, parent: null },
    { id: 'b', code: 'VISITE', libelle: 'Visite', active: true, parent: null },
  ];

  function select(): HTMLSelectElement {
    return (fixture.nativeElement as HTMLElement).querySelector('select')!;
  }

  beforeEach(() => {
    TestBed.configureTestingModule({
      imports: [SelectionReferentiel],
      providers: [provideHttpClient(), provideHttpClientTesting()],
    });
    http = TestBed.inject(HttpTestingController);
    fixture = TestBed.createComponent(SelectionReferentiel);
    fixture.componentRef.setInput('type', 'type-d-intervention');
    fixture.componentRef.setInput('libelle', 'Nature');
  });

  afterEach(() => http.verify());

  async function repondre(reponse: object | null, statut = 200): Promise<void> {
    fixture.detectChanges();
    const requete = http.expectOne((r) => r.url === adresse);
    if (statut === 200) {
      requete.flush(reponse);
    } else {
      requete.flush('panne', { status: statut, statusText: 'Erreur' });
    }
    await fixture.whenStable();
    fixture.detectChanges();
  }

  it('associe le libellé au champ, annonce le chargement, puis retient la première valeur', async () => {
    fixture.detectChanges();
    expect(select().getAttribute('aria-busy')).toBe('true');
    const label = (fixture.nativeElement as HTMLElement).querySelector('label')!;
    expect(label.textContent).toContain('Nature');
    expect(label.htmlFor).toBe(select().id);

    http.expectOne(adresse).flush(valeurs);
    await fixture.whenStable();
    fixture.detectChanges();

    expect(Array.from(select().options).map((option) => option.textContent?.trim())).toEqual(['Appel', 'Visite']);
    expect(fixture.componentInstance.valeur()).toBe('a');
    expect(select().getAttribute('aria-busy')).toBe('false');
  });

  it('garde une valeur déjà choisie qui figure dans la liste; change sur sélection', async () => {
    fixture.componentRef.setInput('valeur', 'b');
    await repondre(valeurs);
    expect(fixture.componentInstance.valeur()).toBe('b');

    select().value = 'a';
    select().dispatchEvent(new Event('change'));
    expect(fixture.componentInstance.valeur()).toBe('a');
  });

  it('relit la liste au changement de langue, dans la nouvelle langue, en gardant la valeur choisie (ADR-0123)', async () => {
    fixture.componentRef.setInput('valeur', 'b');
    await repondre(valeurs);
    const libelles = TestBed.inject(LibellesDeLInterface);

    const choix = libelles.choisirLaLangue('en');
    http.expectOne(urlApi('/api/interface/libelles')).flush({});
    await choix;
    fixture.detectChanges();
    http
      .expectOne((r) => r.url === adresse)
      .flush([
        { id: 'a', code: 'APPEL', libelle: 'Call', active: true, parent: null },
        { id: 'b', code: 'VISITE', libelle: 'Visit', active: true, parent: null },
      ]);
    await fixture.whenStable();
    fixture.detectChanges();

    expect(Array.from(select().options).map((option) => option.textContent?.trim())).toEqual(['Call', 'Visit']);
    expect(fixture.componentInstance.valeur()).toBe('b');
    memoriserLaLangue(FRANCAIS);
  });

  it('transmet le parent d’une liste dépendante', async () => {
    fixture.componentRef.setInput('parent', 'p-1');
    fixture.detectChanges();
    const requete = http.expectOne((r) => r.url === adresse);
    expect(requete.request.params.get('parent')).toBe('p-1');
    requete.flush([]);
    await fixture.whenStable();
    fixture.detectChanges();
    expect(fixture.componentInstance.valeur()).toBeNull();
    expect(select().disabled).toBeTrue();
  });

  it('ne propose que les valeurs que le critère retient, lu sur les attributs', async () => {
    fixture.componentRef.setInput('valeur', 'a');
    fixture.componentRef.setInput(
      'retenir',
      (valeur: { attributs?: Readonly<Record<string, string>> }) => valeur.attributs?.['ouverte'] === 'true',
    );
    await repondre([
      { ...valeurs[0], attributs: { ouverte: 'false' } },
      { ...valeurs[1], attributs: { ouverte: 'true' } },
    ]);

    expect(Array.from(select().options).map((option) => option.textContent?.trim())).toEqual(['Visite']);
    expect(fixture.componentInstance.valeur())
      .withContext('une valeur écartée par le critère ne reste pas choisie')
      .toBe('b');
  });

  it('dit l’échec en clair, relié au champ, et ne retient rien', async () => {
    fixture.componentRef.setInput('valeur', 'a');
    await repondre(null, 503);

    const erreur = (fixture.nativeElement as HTMLElement).querySelector('[role="alert"]')!;
    expect(erreur.textContent).toContain('n’a pas pu être chargée');
    expect(select().getAttribute('aria-describedby')).toBe(erreur.id);
    expect(fixture.componentInstance.valeur()).toBeNull();
  });

  it('relie la consigne à la liste, puis la consigne et l’erreur ensemble (WCAG 3.3.2)', async () => {
    fixture.componentRef.setInput('aide', 'Une catégorie médicamenteuse alerte à la saisie d’un traitement.');
    fixture.detectChanges();
    const aide = (fixture.nativeElement as HTMLElement).querySelector('.aide')!;
    expect(aide.textContent).toContain('médicamenteuse');
    expect(select().getAttribute('aria-describedby')).toBe(aide.id);

    http.expectOne(adresse).flush('panne', { status: 503, statusText: 'Erreur' });
    await fixture.whenStable();
    fixture.detectChanges();
    const erreur = (fixture.nativeElement as HTMLElement).querySelector('[role="alert"]')!;
    expect(select().getAttribute('aria-describedby')).toBe(`${aide.id} ${erreur.id}`);
  });
});
