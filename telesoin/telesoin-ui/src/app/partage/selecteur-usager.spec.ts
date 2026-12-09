import { provideHttpClient } from '@angular/common/http';
import { HttpTestingController, provideHttpClientTesting } from '@angular/common/http/testing';
import { ComponentFixture, TestBed } from '@angular/core/testing';

import { urlApi } from '../noyau/configuration';
import { SelecteurUsager, UsagerTrouve } from './selecteur-usager';

const USAGERS: UsagerTrouve[] = [
  { usager: '11111111-2222-3333-4444-555555555555', nomAffichage: null, codeProtocole: 'IC', libelleEtat: 'Actif', joursDeSuivi: 12 },
  { usager: 'court', nomAffichage: 'Usager Fictif', codeProtocole: 'MPOC', libelleEtat: 'Suspendu', joursDeSuivi: 3 },
  { usager: 'u-0000000013', nomAffichage: null, codeProtocole: 'IC', libelleEtat: 'Actif', joursDeSuivi: 1 },
];

/** Laisse s'écouler les suites de promesses sans dépendre des minuteries (l'horloge de Jasmine est installée). */
async function vider(): Promise<void> {
  for (let tour = 0; tour < 5; tour++) {
    await Promise.resolve();
  }
}

/** Le choix d'un usager par recherche dans sa cohorte : la valeur reste vide tant que personne n'est retenu. */
describe('Sélecteur d’usager', () => {
  let http: HttpTestingController;

  beforeEach(() => {
    TestBed.configureTestingModule({ providers: [provideHttpClient(), provideHttpClientTesting()] });
    http = TestBed.inject(HttpTestingController);
    jasmine.clock().install();
  });

  afterEach(() => {
    jasmine.clock().uninstall();
    http.verify();
  });

  function monter(intitule?: string): ComponentFixture<SelecteurUsager> {
    const fixture = TestBed.createComponent(SelecteurUsager);
    if (intitule) fixture.componentRef.setInput('intitule', intitule);
    fixture.detectChanges();
    return fixture;
  }

  function page(fixture: ComponentFixture<SelecteurUsager>): HTMLElement {
    return fixture.nativeElement as HTMLElement;
  }

  function champ(fixture: ComponentFixture<SelecteurUsager>): HTMLInputElement {
    return page(fixture).querySelector<HTMLInputElement>('input[type="search"]')!;
  }

  function taper(fixture: ComponentFixture<SelecteurUsager>, terme: string): void {
    champ(fixture).value = terme;
    champ(fixture).dispatchEvent(new Event('input'));
    fixture.detectChanges();
  }

  async function repondre(fixture: ComponentFixture<SelecteurUsager>, elements: UsagerTrouve[], terme?: string): Promise<void> {
    const requete = http.expectOne((r) => r.url === urlApi('/api/tableau-bord/cohorte'));
    expect(requete.request.params.getAll('etats')).toEqual(['ACTIF', 'SUSPENDU']);
    expect(requete.request.params.get('page')).toBe('0');
    expect(requete.request.params.get('taille')).toBe('10');
    expect(requete.request.params.get('terme')).toBe(terme ?? null);
    requete.flush({ elements, numeroPage: 0, taillePage: 10, total: elements.length });
    await vider();
    fixture.detectChanges();
  }

  it('au focus d’un champ vide, montre le début de la cohorte (sans terme); l’intitulé par défaut est « Usager »', async () => {
    const fixture = monter();
    expect(page(fixture).querySelector('.ts-champ__intitule')?.textContent?.trim()).toBe('Usager');
    champ(fixture).dispatchEvent(new Event('focus'));
    jasmine.clock().tick(250);
    fixture.detectChanges();
    expect(page(fixture).querySelector('[role="status"]')?.textContent).toBe('Recherche…');
    await repondre(fixture, USAGERS);
    const lignes = [...page(fixture).querySelectorAll('ul[aria-label="Usagers trouvés"] button')];
    // Sans nom au registre, l'identifiant abrégé; un identifiant court reste entier.
    expect(lignes.map((b) => b.querySelector('strong')?.textContent)).toEqual(['11111111…5555', 'Usager Fictif', 'u-0000000013']);
    expect(lignes[0].querySelector('.resultat__details')?.textContent?.trim()).toBe('IC · Actif · 12 jour(s)');
  });

  it('attend que la frappe s’arrête : une seule requête, au terme nettoyé', async () => {
    const fixture = monter('Usager concerné');
    expect(page(fixture).querySelector('.ts-champ__intitule')?.textContent?.trim()).toBe('Usager concerné');
    taper(fixture, 'Fi');
    jasmine.clock().tick(100);
    taper(fixture, ' Fict ');
    jasmine.clock().tick(249);
    http.expectNone(() => true);
    jasmine.clock().tick(1);
    await repondre(fixture, [], 'Fict');
    expect(page(fixture).querySelector('[role="status"]')?.textContent).toBe('Aucun usager suivi ne correspond à «  Fict  ».');
  });

  it('retenir un usager fixe la valeur et montre la ligne choisie; « Changer » la vide', async () => {
    const fixture = monter();
    taper(fixture, 'usa');
    jasmine.clock().tick(250);
    await repondre(fixture, USAGERS, 'usa');
    page(fixture).querySelectorAll<HTMLButtonElement>('ul button')[1].click();
    fixture.detectChanges();
    expect(fixture.componentInstance.usager()).toBe('court');
    expect(page(fixture).querySelector('.choisi strong')?.textContent).toBe('Usager Fictif');
    expect(page(fixture).querySelector('.choisi__details')?.textContent?.trim()).toBe('MPOC · Suspendu · 3 jour(s) de suivi');
    expect(page(fixture).querySelector('input')).toBeNull();

    page(fixture).querySelector<HTMLButtonElement>('.choisi button')!.click();
    fixture.detectChanges();
    expect(fixture.componentInstance.usager()).toBe('');
    expect(champ(fixture).value).toBe('');
    expect(page(fixture).querySelector('ul')).toBeNull();
  });

  it('une recherche refusée vide la liste plutôt que de garder une liste périmée', async () => {
    const fixture = monter();
    taper(fixture, 'abc');
    jasmine.clock().tick(250);
    await repondre(fixture, USAGERS, 'abc');
    taper(fixture, 'abcd');
    jasmine.clock().tick(250);
    http.expectOne(() => true).flush('refus', { status: 500, statusText: 'Erreur' });
    await vider();
    fixture.detectChanges();
    expect(page(fixture).querySelector('ul')).toBeNull();
    expect(page(fixture).querySelector('[role="status"]')?.textContent).toContain('« abcd »');
  });

  it('une ou deux lettres ne cherchent rien : le champ demande trois caractères', async () => {
    const fixture = monter();
    taper(fixture, ' ab ');
    jasmine.clock().tick(250);
    http.expectNone(() => true);
    expect(page(fixture).querySelector('[role="status"]')?.textContent).toBe('Saisissez au moins 3 caractères du nom ou du numéro.');
    expect(page(fixture).querySelector('ul')).toBeNull();
  });
});
