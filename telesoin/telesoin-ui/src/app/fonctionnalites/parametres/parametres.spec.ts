import { provideHttpClient } from '@angular/common/http';
import { HttpTestingController, provideHttpClientTesting } from '@angular/common/http/testing';
import { ComponentFixture, TestBed } from '@angular/core/testing';

import { urlApi } from '../../noyau/configuration';
import { Notifications } from '../../noyau/notifications';
import { Parametres } from './parametres';

/** Écran des paramètres (US-205) : valeur en vigueur, bornes, date d'effet, historique. */
describe('Écran des paramètres', () => {
  let fixture: ComponentFixture<Parametres>;
  let http: HttpTestingController;
  let ecran: Record<string, (...args: never[]) => unknown>;

  const racine = urlApi('/api/administration/parametres');
  const champ = { cle: 'motDePasseLongueurMinimale', type: 'integer', obligatoire: true, defaut: '12', minimum: 12, maximum: 64, choix: [] };
  const module = {
    module: 'identite',
    champs: [champ],
    enVigueur: { motDePasseLongueurMinimale: '14' },
    aVenir: [{ cle: champ.cle, valeur: '16', effectifDu: '2027-01-01', auteur: 'admin', saisieA: '2026-11-17T12:00:00Z' }],
    historique: [{ cle: champ.cle, valeur: '14', effectifDu: '2026-11-01', auteur: 'admin', saisieA: '2026-11-01T12:00:00Z' }],
  };

  async function charger(reponse: object[] = [module]): Promise<void> {
    await fixture.whenStable();
    http.match(racine).forEach((r) => r.flush(reponse));
    await new Promise((resolution) => setTimeout(resolution, 0));
    fixture.detectChanges();
  }

  function texte(): string {
    return (fixture.nativeElement as HTMLElement).textContent ?? '';
  }

  beforeEach(async () => {
    TestBed.configureTestingModule({ imports: [Parametres], providers: [provideHttpClient(), provideHttpClientTesting()] });
    http = TestBed.inject(HttpTestingController);
    fixture = TestBed.createComponent(Parametres);
    ecran = fixture.componentInstance as never;
    fixture.detectChanges();
    await charger();
  });

  afterEach(() => http.verify());

  it('montre la valeur en vigueur, les bornes, ce qui est à venir et l’historique', () => {
    expect(texte()).toContain('en vigueur : 14');
    expect(texte()).toContain('De 12 à 64. Par défaut : 12.');
    expect(texte()).toContain('À venir');
    expect(texte()).toContain('Historique (1)');
    const saisie = (fixture.nativeElement as HTMLElement).querySelector<HTMLInputElement>('input[type="number"]')!;
    expect(saisie.min).toBe('12');
    expect(saisie.max).toBe('64');
  });

  it('fixe maintenant, ou à une date, et le dit', async () => {
    const succes = spyOn(TestBed.inject(Notifications), 'succes');
    ecran['saisir']('identite' as never, champ as never, '16' as never);
    const immediat = ecran['fixer']('identite' as never, champ as never) as Promise<void>;
    const premier = http.expectOne((r) => r.method === 'PUT');
    expect(premier.request.url).toBe(`${racine}/identite/motDePasseLongueurMinimale`);
    expect(premier.request.body).toEqual({ valeur: '16', effectifDu: null });
    premier.flush({});
    await charger();
    await immediat;
    expect(succes).toHaveBeenCalledWith('Paramètre fixé', 'motDePasseLongueurMinimale vaut 16.');

    ecran['dater']('identite' as never, champ as never, '2027-02-01' as never);
    const differe = ecran['fixer']('identite' as never, champ as never) as Promise<void>;
    http.expectOne((r) => r.method === 'PUT').flush({});
    await charger();
    await differe;
    expect(succes).toHaveBeenCalledWith('Paramètre fixé', 'motDePasseLongueurMinimale vaudra 16 à partir du 2027-02-01.');
  });

  it('un refus ne recharge rien; une panne de lecture le dit', async () => {
    const refus = ecran['fixer']('identite' as never, champ as never) as Promise<void>;
    http.expectOne((r) => r.method === 'PUT').flush({}, { status: 422, statusText: 'Refus' });
    await refus;
    http.expectNone(racine);

    const vide = TestBed.createComponent(Parametres);
    vide.detectChanges();
    await vide.whenStable();
    http.expectOne(racine).flush('panne', { status: 503, statusText: 'Indisponible' });
    await new Promise((resolution) => setTimeout(resolution, 0));
    vide.detectChanges();
    expect((vide.nativeElement as HTMLElement).textContent).toContain('Aucun paramètre pour vos modules.');
    expect(ecran['aide']({ ...champ, minimum: null, maximum: null, defaut: null } as never)).toBe('Par défaut : aucun.');
  });
});
