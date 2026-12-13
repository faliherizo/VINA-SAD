import { provideHttpClient } from '@angular/common/http';
import { HttpTestingController, provideHttpClientTesting } from '@angular/common/http/testing';
import { ComponentFixture, TestBed } from '@angular/core/testing';

import { urlApi } from '../../noyau/configuration';
import { AvisAuCompte, AvisDuCompte } from './avis-du-compte';

/** Critère 19.7, US-647 : les avis du compte de l'usager, montrés à la connexion jusqu'à en prendre connaissance. */
describe('Avis du compte de l’usager (US-647)', () => {
  let fixture: ComponentFixture<AvisDuCompte>;
  let http: HttpTestingController;
  const adresse = urlApi('/api/mes-avis-de-compte');
  const regroupe: AvisAuCompte = { identifiant: 'a-1', nature: 'DOSSIER_REGROUPE', emisLe: '2026-12-12T15:00:00Z' };
  const suspendu: AvisAuCompte = { identifiant: 'a-2', nature: 'AUTRE_COMPTE_SUSPENDU', emisLe: '2026-12-12T15:00:00Z' };
  const annule: AvisAuCompte = { identifiant: 'a-3', nature: 'FUSION_ANNULEE', emisLe: '2026-12-13T09:00:00Z' };

  const racine = (): HTMLElement => fixture.nativeElement as HTMLElement;

  async function stabiliser(): Promise<void> {
    await new Promise((resolution) => setTimeout(resolution, 0));
    fixture.detectChanges();
  }

  async function ouvrir(reponse: readonly AvisAuCompte[] | 'refus'): Promise<void> {
    TestBed.configureTestingModule({ imports: [AvisDuCompte], providers: [provideHttpClient(), provideHttpClientTesting()] });
    http = TestBed.inject(HttpTestingController);
    fixture = TestBed.createComponent(AvisDuCompte);
    fixture.detectChanges();
    const requete = http.expectOne(adresse);
    if (reponse === 'refus') {
      requete.flush({}, { status: 401, statusText: 'Non authentifié' });
    } else {
      requete.flush(reponse);
    }
    await stabiliser();
  }

  afterEach(() => http.verify());

  it('montre chaque avis dans les mots de la personne, sans rien de clinique, avec un bouton nommé', async () => {
    await ouvrir([regroupe, suspendu, annule]);

    const avis = racine().querySelectorAll('li');
    expect(racine().querySelector('h2')!.textContent).toContain('Avis sur votre compte');
    expect(avis.length).toBe(3);
    expect(avis[0].textContent).toContain('regroupé deux dossiers');
    expect(avis[1].textContent).toContain('autre compte au portail est suspendu');
    expect(avis[2].textContent).toContain('a été annulé');
    expect(avis[2].querySelector('button')!.getAttribute('aria-label')).toBe("J'ai compris cet avis du 2026-12-13");
  });

  it('prendre connaissance retire l’avis et l’annonce; le dernier retiré, l’encart disparaît', async () => {
    await ouvrir([regroupe]);

    racine().querySelector<HTMLButtonElement>('button')!.click();
    const lu = http.expectOne(urlApi('/api/mes-avis-de-compte/a-1/lu'));
    expect(lu.request.method).toBe('POST');
    lu.flush(null, { status: 204, statusText: 'No Content' });
    await stabiliser();

    expect(racine().querySelector('section')).toBeNull();
    expect(racine().querySelector('[aria-live="polite"]')!.textContent).toContain('Avis retiré');
  });

  it('un refus à la prise de connaissance garde l’avis; aucun avis, ou un refus à la lecture, n’affiche rien', async () => {
    await ouvrir([suspendu]);
    racine().querySelector<HTMLButtonElement>('button')!.click();
    http.expectOne(urlApi('/api/mes-avis-de-compte/a-2/lu')).flush({}, { status: 404, statusText: 'Introuvable' });
    await stabiliser();
    expect(racine().querySelectorAll('li').length).toBe(1);
    expect(racine().querySelector('[aria-live="polite"]')!.textContent!.trim()).toBe('');
  });

  it('sans avis ou sans session, l’encart est absent', async () => {
    await ouvrir('refus');
    expect(racine().querySelector('section')).toBeNull();
  });

  it('une nature inconnue se lit comme un regroupement plutôt que de laisser un texte vide', async () => {
    await ouvrir([{ ...regroupe, nature: 'AUTRE' as AvisAuCompte['nature'] }]);
    expect(racine().querySelector('li')!.textContent).toContain('regroupé deux dossiers');
  });
});
