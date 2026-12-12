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

/**
 * Le choix d'un usager par la combobox partagée (US-635, ADR-0239) : dès trois caractères, parmi les suggestions
 * que le serveur borne à la cohorte de la personne; la valeur reste vide tant que personne n'est retenu.
 */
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

  const page = (fixture: ComponentFixture<SelecteurUsager>): HTMLElement => fixture.nativeElement as HTMLElement;
  const champ = (fixture: ComponentFixture<SelecteurUsager>): HTMLInputElement =>
    page(fixture).querySelector<HTMLInputElement>('input[role="combobox"]')!;
  const etat = (fixture: ComponentFixture<SelecteurUsager>): string =>
    page(fixture).querySelector('[role="status"]')!.textContent!.trim();
  const options = (fixture: ComponentFixture<SelecteurUsager>): HTMLElement[] =>
    [...page(fixture).querySelectorAll<HTMLElement>('[role="option"]')];

  function taper(fixture: ComponentFixture<SelecteurUsager>, saisie: string): void {
    champ(fixture).value = saisie;
    champ(fixture).dispatchEvent(new Event('input'));
    fixture.detectChanges();
  }

  async function repondre(fixture: ComponentFixture<SelecteurUsager>, saisie: string, usagers: UsagerTrouve[]): Promise<void> {
    jasmine.clock().tick(250);
    const requete = http.expectOne((r) => r.url === urlApi('/api/tableau-bord/cohorte/suggestions'));
    expect(requete.request.params.get('saisie')).toBe(saisie);
    requete.flush(usagers);
    await vider();
    fixture.detectChanges();
  }

  it('est une combobox nommée « Usager » par défaut, qui dit où elle cherche et ce qu’elle attend', () => {
    const fixture = monter();
    expect(page(fixture).querySelector('.ts-champ__intitule')?.textContent?.trim()).toBe('Usager');
    expect(champ(fixture).id).toBe('selecteur-usager');
    expect(champ(fixture).getAttribute('aria-describedby')).toBe('selecteur-usager-aide selecteur-usager-etat');
    expect(page(fixture).querySelector('#selecteur-usager-aide')?.textContent?.trim())
      .toBe('Cherchez parmi les usagers que vous suivez, puis choisissez-en un dans la liste.');
    expect(etat(fixture)).toBe('Saisissez au moins 3 caractères pour obtenir des suggestions.');
  });

  it('un intitulé et un identifiant propres à l’écran qui l’accueille', () => {
    const fixture = TestBed.createComponent(SelecteurUsager);
    fixture.componentRef.setInput('intitule', 'Usager concerné');
    fixture.componentRef.setInput('identifiant', 'parc-usager');
    fixture.detectChanges();
    expect(page(fixture).querySelector('.ts-champ__intitule')?.textContent?.trim()).toBe('Usager concerné');
    expect(champ(fixture).id).toBe('parc-usager');
  });

  it('une ou deux lettres ne cherchent rien', () => {
    const fixture = monter();
    taper(fixture, ' ab ');
    jasmine.clock().tick(250);
    http.expectNone(() => true);
    expect(etat(fixture)).toContain('au moins 3 caractères');
  });

  it('propose les usagers par leur nom, à défaut leur identifiant abrégé, avec protocole, état et jours', async () => {
    const fixture = monter();
    taper(fixture, ' usa ');
    await repondre(fixture, 'usa', USAGERS);

    expect(options(fixture).map((option) => option.querySelector('strong')?.textContent?.trim()))
      .toEqual(['11111111…5555', 'Usager Fictif', 'u-0000000013']);
    expect(options(fixture)[0].querySelector('.suggestion__details')?.textContent?.trim()).toBe('IC · Actif · 12 jour(s)');
    expect(etat(fixture)).toContain('3 suggestion(s)');
  });

  it('retenir un usager fixe la valeur et montre la ligne choisie; « Changer » la vide', async () => {
    const fixture = monter();
    taper(fixture, 'usa');
    await repondre(fixture, 'usa', USAGERS);
    options(fixture)[1].click();
    fixture.detectChanges();

    expect(fixture.componentInstance.usager()).toBe('court');
    expect(page(fixture).querySelector('.choisi strong')?.textContent).toBe('Usager Fictif');
    expect(page(fixture).querySelector('.choisi__details')?.textContent?.trim()).toBe('MPOC · Suspendu · 3 jour(s) de suivi');
    expect(champ(fixture)).toBeNull();

    page(fixture).querySelector<HTMLButtonElement>('.choisi button')!.click();
    fixture.detectChanges();
    expect(fixture.componentInstance.usager()).toBe('');
    expect(champ(fixture).value).toBe('');
  });

  it('une recherche refusée le dit, plutôt que de garder une liste périmée', async () => {
    const fixture = monter();
    taper(fixture, 'abc');
    jasmine.clock().tick(250);
    http.expectOne(() => true).flush('refus', { status: 500, statusText: 'Erreur' });
    await vider();
    fixture.detectChanges();

    expect(options(fixture)).toEqual([]);
    expect(etat(fixture)).toContain('La recherche n’a pas abouti');
  });
});
