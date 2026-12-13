import { HttpHeaders, provideHttpClient } from '@angular/common/http';
import { HttpTestingController, TestRequest, provideHttpClientTesting } from '@angular/common/http/testing';
import { ComponentFixture, TestBed } from '@angular/core/testing';

import { urlApi } from '../../noyau/configuration';
import { Notifications } from '../../noyau/notifications';
import { MOIS_CLOS, RELEVE_CLOS } from './donnees-de-test';
import { FacturationDesUsagers } from './facturation-des-usagers';
import { LigneDuReleve, moisPrecedent } from './service-facturation-des-usagers';

const RELEVES = urlApi('/api/facturation-des-usagers/releves');

function ligne(rang: number): LigneDuReleve {
  return { pseudonyme: String(rang).padStart(16, '0'), type: rang === 1 ? 'COURT_TERME' : 'LONG_TERME', basculeEnLongTerme: rang === 2 };
}

/** Facturation des usagers, côté établissement (US-630, ADR-0250). */
describe('Facturation des usagers de l’établissement', () => {
  let fixture: ComponentFixture<FacturationDesUsagers>;
  let http: HttpTestingController;
  let page: HTMLElement;
  const mois = moisPrecedent(new Date());

  async function stabiliser(): Promise<void> {
    await new Promise((resolution) => setTimeout(resolution, 0));
    fixture.detectChanges();
    await fixture.whenStable();
    fixture.detectChanges();
  }

  function texte(): string {
    return page.textContent?.replace(/\s+/g, ' ') ?? '';
  }

  function lignes(): TestRequest {
    return http.expectOne((requete) => requete.url === `${RELEVES}/${mois}/lignes`);
  }

  beforeEach(() => {
    TestBed.configureTestingModule({
      imports: [FacturationDesUsagers],
      providers: [provideHttpClient(), provideHttpClientTesting()],
    });
    http = TestBed.inject(HttpTestingController);
    fixture = TestBed.createComponent(FacturationDesUsagers);
    page = fixture.nativeElement as HTMLElement;
    fixture.detectChanges();
  });

  afterEach(() => http.verify());

  it('ouvre sur le mois précédent : relevé, détail paginé par le serveur, historique', async () => {
    expect(texte()).toContain('Chargement du relevé…');
    http.expectOne(`${RELEVES}/${mois}`).flush({ ...RELEVE_CLOS, totaux: { ...RELEVE_CLOS.totaux, mois } });
    http.expectOne(RELEVES).flush([MOIS_CLOS]);
    await stabiliser();
    const premiere = lignes();
    expect(premiere.request.params.get('page')).toBe('0');
    expect(premiere.request.params.get('taille')).toBe('10');
    premiere.flush({ elements: Array.from({ length: 10 }, (_, rang) => ligne(rang + 1)), numeroPage: 0, taillePage: 10, total: 12 });
    await stabiliser();

    expect(texte()).toContain('Détail sous pseudonyme');
    expect(texte()).toContain('0000000000000001');
    expect(texte()).toContain('Court terme');
    expect(texte()).toContain('Oui');
    expect(texte()).toContain('2027-02');

    const suivante = Array.from(page.querySelectorAll('ts-pagination button')).find((bouton) =>
      bouton.textContent?.trim() === '2') as HTMLButtonElement;
    suivante.click();
    await stabiliser();
    const seconde = lignes();
    expect(seconde.request.params.get('page')).toBe('1');
    seconde.flush({ elements: [ligne(11), ligne(12)], numeroPage: 1, taillePage: 10, total: 12 });
    await stabiliser();
    expect(texte()).toContain('0000000000000012');
  });

  it('dit le relevé indisponible, un mois sans usager et l’absence de mois clos', async () => {
    http.expectOne(`${RELEVES}/${mois}`).flush({ title: 'Hors contrat' }, { status: 422, statusText: 'Unprocessable Entity' });
    http.expectOne(RELEVES).flush({ title: 'Refus' }, { status: 403, statusText: 'Forbidden' });
    await stabiliser();
    expect(texte()).toContain('Relevé indisponible pour ce mois');
    expect(texte()).toContain('Aucun mois clos pour l’instant.');

    const champ = page.querySelector('#facturation-mois') as HTMLInputElement;
    champ.value = '2027-03';
    champ.dispatchEvent(new Event('input'));
    await stabiliser();
    page.querySelector('form')!.dispatchEvent(new Event('submit', { cancelable: true }));
    await stabiliser();
    http.expectOne(`${RELEVES}/2027-03`).flush(RELEVE_CLOS);
    await stabiliser();
    http.expectOne((requete) => requete.url === `${RELEVES}/2027-03/lignes`)
      .flush({ elements: [], numeroPage: 0, taillePage: 10, total: 0 });
    await stabiliser();
    expect(texte()).toContain('Aucun usager facturable ce mois.');
  });

  it('ouvre un mois clos de l’historique, et exporte le relevé', async () => {
    http.expectOne(`${RELEVES}/${mois}`).flush(RELEVE_CLOS);
    http.expectOne(RELEVES).flush([MOIS_CLOS]);
    await stabiliser();
    lignes().flush({ elements: [], numeroPage: 0, taillePage: 10, total: 0 });
    await stabiliser();

    (page.querySelector('button[aria-label="Ouvrir le relevé de 2027-02"]') as HTMLButtonElement).click();
    await stabiliser();
    http.expectOne(`${RELEVES}/2027-02`).flush(RELEVE_CLOS);
    await stabiliser();
    http.expectOne((requete) => requete.url === `${RELEVES}/2027-02/lignes`)
      .flush({ elements: [ligne(2)], numeroPage: 0, taillePage: 10, total: 1 });
    await stabiliser();

    const succes = spyOn(TestBed.inject(Notifications), 'succes');
    spyOn(HTMLAnchorElement.prototype, 'click');
    const boutons = Array.from(page.querySelectorAll('.exports button')) as HTMLButtonElement[];
    expect(boutons.map((bouton) => bouton.textContent?.trim())).toEqual(['Exporter en CSV', 'Exporter en PDF', 'Exporter en JSON']);
    boutons[2].click();
    await stabiliser();
    http.expectOne(`${RELEVES}/2027-02/export?format=JSON`).flush(new Blob(['{}']), {
      headers: new HttpHeaders({ 'Content-Disposition': 'attachment; filename="releve-2027-02.json"' }),
    });
    await stabiliser();
    expect(succes).toHaveBeenCalledWith('Relevé exporté', 'Le fichier releve-2027-02.json est enregistré.');
    expect(page.querySelector('[role="status"]')?.textContent).toContain('releve-2027-02.json');

    boutons[0].click();
    await stabiliser();
    http.expectOne(`${RELEVES}/2027-02/export?format=CSV`).flush(new Blob(['refus']), { status: 403, statusText: 'Forbidden' });
    await stabiliser();
    expect(succes).toHaveBeenCalledTimes(1);
  });
});
