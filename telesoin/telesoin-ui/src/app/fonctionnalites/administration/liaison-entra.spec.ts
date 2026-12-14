import { provideHttpClient } from '@angular/common/http';
import { HttpTestingController, provideHttpClientTesting } from '@angular/common/http/testing';
import { ComponentFixture, TestBed } from '@angular/core/testing';

import { urlApi } from '../../noyau/configuration';
import { Notifications } from '../../noyau/notifications';
import { LiaisonEntra } from './liaison-entra';
import { ServiceLiaisonsEntra } from './service-liaisons-entra';

/** Liaison Entra ID préparée par l'administration pour un compte de l'établissement (ADR-0261). */
describe('Liaison Entra ID préparée', () => {
  const OID = '11111111-1111-4111-8111-111111111111';
  const etat = urlApi('/api/administration/comptes/inf.tremblay.at/liaison-institutionnelle');
  const preparation = urlApi('/api/administration/comptes/inf.tremblay.at/liaison-preparee');
  const enAttente = urlApi('/api/administration/comptes/liaisons-preparees');
  const preparee = {
    compte: 'inf.tremblay.at', objet: OID, sujet: null, prepareePar: 'adm.abitibi',
    prepareeLe: '2026-12-13T14:00:00Z', expireLe: '2027-01-12T14:00:00Z',
  };
  const libre = { compte: 'inf.tremblay.at', emetteur: 'https://idp', liee: false, lieeLe: null, preparee: null };

  let fixture: ComponentFixture<LiaisonEntra>;
  let http: HttpTestingController;
  let succes: jasmine.Spy;

  async function stabiliser(): Promise<void> {
    await new Promise((resolution) => setTimeout(resolution, 0));
    fixture.detectChanges();
  }

  async function lire(corps: object | null): Promise<void> {
    const requete = http.expectOne(etat);
    if (corps === null) {
      requete.flush({ title: 'Introuvable' }, { status: 404, statusText: 'Not Found' });
    } else {
      requete.flush(corps);
    }
    await stabiliser();
  }

  function page(): HTMLElement {
    return fixture.nativeElement as HTMLElement;
  }

  function champ(): HTMLInputElement {
    return page().querySelector<HTMLInputElement>('#liaison-objet')!;
  }

  function saisir(valeur: string): void {
    champ().value = valeur;
    champ().dispatchEvent(new Event('input'));
    fixture.detectChanges();
  }

  async function soumettre(): Promise<void> {
    page().querySelector('form')!.dispatchEvent(new Event('submit'));
    await stabiliser();
  }

  beforeEach(async () => {
    TestBed.configureTestingModule({
      imports: [LiaisonEntra],
      providers: [provideHttpClient(), provideHttpClientTesting()],
    });
    http = TestBed.inject(HttpTestingController);
    succes = spyOn(TestBed.inject(Notifications), 'succes');
    fixture = TestBed.createComponent(LiaisonEntra);
    fixture.componentRef.setInput('compte', 'inf.tremblay.at');
    fixture.detectChanges();
    await stabiliser();
  });

  afterEach(() => http.verify());

  it('montre le chargement, puis un état illisible qui dit quoi faire', async () => {
    expect(page().textContent).toContain('Chargement');
    await lire(null);
    expect(page().textContent).toContain('Fermez puis rouvrez');
  });

  it('ne propose rien sans fournisseur déclaré, ni pour un compte déjà lié', async () => {
    await lire({ ...libre, emetteur: null });
    expect(page().textContent).toContain('Aucun fournisseur d’identités');
    expect(page().querySelector('form')).toBeNull();

    fixture.componentRef.setInput('compte', 'inf.cote.at');
    fixture.detectChanges();
    await stabiliser();
    http.expectOne(urlApi('/api/administration/comptes/inf.cote.at/liaison-institutionnelle'))
      .flush({ ...libre, compte: 'inf.cote.at', liee: true, lieeLe: '2026-12-13T14:00:00Z' });
    await stabiliser();
    expect(page().textContent).toContain('rien à préparer');
    expect(page().querySelector('form')).toBeNull();
  });

  it('refuse un identifiant d’objet mal formé près du champ, qui garde le focus', async () => {
    await lire(libre);
    expect(champ().getAttribute('aria-describedby')).toBe('liaison-objet-aide');
    expect(page().textContent).toContain('ID d’objet');
    saisir('julie.tremblay@sante.quebec');
    await soumettre();
    const erreur = page().querySelector('#liaison-objet-erreur');
    expect(erreur?.textContent).toContain('GUID');
    expect(erreur?.closest('[role="alert"]')).not.toBeNull();
    expect(champ().getAttribute('aria-invalid')).toBe('true');
    expect(champ().getAttribute('aria-describedby')).toBe('liaison-objet-erreur liaison-objet-aide');
    expect(document.activeElement).toBe(champ());
  });

  it('montre le refus du serveur près du champ, sans annonce générale', async () => {
    await lire(libre);
    saisir(OID);
    await soumettre();
    const requete = http.expectOne(preparation);
    expect(requete.request.body).toEqual({ objet: OID, sujet: null });
    requete.flush({ detail: 'Cette identité Entra ID ouvre déjà un autre compte de l’établissement.' },
      { status: 422, statusText: 'Unprocessable Entity' });
    await stabiliser();
    expect(page().querySelector('#liaison-objet-erreur')?.textContent).toContain('ouvre déjà un autre compte');
    expect(succes).not.toHaveBeenCalled();
  });

  it('prépare la liaison, puis la montre en attente avec son échéance; la révoque', async () => {
    await lire(libre);
    saisir(`  ${OID.toUpperCase()} `);
    await soumettre();
    http.expectOne(preparation).flush(preparee, { status: 201, statusText: 'Created' });
    await stabiliser();
    http.expectOne(enAttente).flush([preparee]);
    await stabiliser();
    expect(succes).toHaveBeenCalledWith('Liaison préparée', jasmine.stringContaining('inf.tremblay.at'));
    expect(TestBed.inject(ServiceLiaisonsEntra).estEnAttente('inf.tremblay.at')).toBeTrue();
    await lire({ ...libre, preparee });
    expect(page().textContent).toContain(OID);
    expect(page().textContent).toContain('Expire le');
    expect(page().textContent).toContain('adm.abitibi');

    [...page().querySelectorAll('button')].find((b) => b.textContent?.includes('Révoquer'))!.click();
    await stabiliser();
    http.expectOne(`${preparation}/revocation`).flush(null, { status: 204, statusText: 'No Content' });
    await stabiliser();
    http.expectOne(enAttente).flush([]);
    await stabiliser();
    expect(succes).toHaveBeenCalledWith('Liaison révoquée', jasmine.stringContaining('inf.tremblay.at'));
    await lire(libre);
    expect(page().querySelector('form')).not.toBeNull();
  });

  it('montre un sujet attendu, et garde l’état si la révocation est refusée', async () => {
    await lire({ ...libre, preparee: { ...preparee, objet: null, sujet: 'sub-tremblay' } });
    expect(page().textContent).toContain('Sujet attendu');
    expect(page().textContent).not.toContain('Identifiant d’objet attendu');
    [...page().querySelectorAll('button')].find((b) => b.textContent?.includes('Révoquer'))!.click();
    await stabiliser();
    http.expectOne(`${preparation}/revocation`).flush({ detail: 'Aucune' }, { status: 404, statusText: 'Not Found' });
    await stabiliser();
    expect(page().textContent).toContain('sub-tremblay');
  });

  it('charge la liste des liaisons en attente, vide si elle ne peut être lue', async () => {
    await lire(libre);
    const service = TestBed.inject(ServiceLiaisonsEntra);
    const chargement = service.charger();
    http.expectOne(enAttente).flush({}, { status: 403, statusText: 'Forbidden' });
    await chargement;
    expect(service.enAttente()).toEqual([]);
  });
});
