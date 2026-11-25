import { provideHttpClient } from '@angular/common/http';
import { HttpTestingController, provideHttpClientTesting } from '@angular/common/http/testing';
import { ComponentFixture, TestBed } from '@angular/core/testing';

import { urlApi } from '../../noyau/configuration';
import { ContexteUtilisateur } from '../../noyau/contexte-utilisateur';
import { Notifications } from '../../noyau/notifications';
import { FinaliteDeLUsager, MesConsentements } from './mes-consentements';

/** « Mes consentements » : l'usager se prononce lui-même (Devis 16.18, US-472). */
describe('Mes consentements, depuis l’espace de l’usager', () => {
  const USAGER = '44444444-4444-4444-8444-444444444444';
  const adresse = urlApi(`/api/registre-usagers/${USAGER}/mes-consentements`);
  let fixture: ComponentFixture<MesConsentements>;
  let http: HttpTestingController;
  let notifications: jasmine.SpyObj<Notifications>;

  const finalites: FinaliteDeLUsager[] = [
    { identifiant: 'f-recherche', libelle: 'Recherche', active: true, etat: 'NON_DECLARE', historique: [] },
    { identifiant: 'f-objets', libelle: 'Objets connectés', active: true, etat: 'ACCORDE',
      historique: [{ survenueA: '2026-11-20T15:00:00Z' }] },
    { identifiant: 'f-portail', libelle: 'Portail', active: true, etat: 'REVOQUE', historique: [{ survenueA: '2026-11-21T15:00:00Z' }] },
    { identifiant: 'f-ancienne', libelle: 'Ancienne finalité', active: false, etat: 'REFUSE', historique: [{ survenueA: '2026-01-01T15:00:00Z' }] },
    { identifiant: 'f-retiree', libelle: 'Retirée sans historique', active: false, etat: 'NON_DECLARE', historique: [] },
  ];

  async function stabiliser(): Promise<void> {
    await fixture.whenStable();
    await new Promise((resolution) => setTimeout(resolution, 0));
    fixture.detectChanges();
  }

  function element(): HTMLElement {
    return fixture.nativeElement as HTMLElement;
  }

  function bouton(nom: string): HTMLButtonElement {
    return Array.from(element().querySelectorAll('button')).find((b) => b.getAttribute('aria-label') === nom)!;
  }

  beforeEach(() => {
    notifications = jasmine.createSpyObj<Notifications>('Notifications', ['succes']);
    TestBed.configureTestingModule({
      imports: [MesConsentements],
      providers: [provideHttpClient(), provideHttpClientTesting(), { provide: Notifications, useValue: notifications }],
    });
    http = TestBed.inject(HttpTestingController);
    TestBed.inject(ContexteUtilisateur).definir({ identifiant: USAGER, nomAffichage: 'Lise', etablissement: 'CN',
      nomEtablissement: 'CIUSSS', roles: ['ROLE_TS_USAGER'] });
    fixture = TestBed.createComponent(MesConsentements);
    fixture.componentRef.setInput('identifiant', USAGER);
    fixture.detectChanges();
  });

  afterEach(() => http.verify());

  it('montre chaque finalité et la position de l’usager, avec les seuls gestes qui ont un sens', async () => {
    http.expectOne(adresse).flush(finalites);
    await stabiliser();

    const texte = element().textContent ?? '';
    expect(texte).toContain('Mes consentements');
    expect(texte).toContain('Vous ne vous êtes pas prononcé');
    expect(texte).toContain('Vous avez accepté');
    expect(texte).toContain('Vous avez retiré votre accord');
    expect(texte).toContain('Vous avez refusé');
    expect(texte).not.toContain('Retirée sans historique');
    expect(bouton("J'accepte : Recherche")).toBeTruthy();
    expect(bouton('Je refuse : Recherche')).toBeTruthy();
    expect(bouton('Je retire mon accord : Objets connectés')).toBeTruthy();
    expect(bouton("J'accepte : Objets connectés")).toBeUndefined();
    expect(bouton("J'accepte : Portail")).toBeTruthy();
    expect(bouton('Je refuse : Portail')).toBeUndefined();
    expect(bouton("J'accepte : Ancienne finalité")).toBeUndefined();
  });

  it('un retrait d’accord est transmis, confirmé, et la liste relue', async () => {
    http.expectOne(adresse).flush(finalites);
    await stabiliser();

    bouton('Je retire mon accord : Objets connectés').click();
    const envoi = http.expectOne((r) => r.method === 'POST' && r.url === adresse);
    expect(envoi.request.body).toEqual({ finalite: 'f-objets', nature: 'REVOCATION' });
    envoi.flush({ identifiant: 'd1', message: 'ok' });
    await stabiliser();
    http.expectOne((r) => r.method === 'GET' && r.url === adresse).flush(finalites);
    await stabiliser();

    expect(notifications.succes).toHaveBeenCalledWith('Votre choix est inscrit à votre dossier.');
    expect(element().querySelector('[role="status"]')?.textContent).toContain('Votre choix est inscrit');
  });

  it('un accord et un refus partent avec leur nature; un refus du serveur laisse la liste en place', async () => {
    http.expectOne(adresse).flush(finalites);
    await stabiliser();

    bouton('Je refuse : Recherche').click();
    http.expectOne((r) => r.method === 'POST').flush(null, { status: 422, statusText: 'Refus' });
    await stabiliser();
    bouton("J'accepte : Recherche").click();
    const accord = http.expectOne((r) => r.method === 'POST');
    expect(accord.request.body).toEqual({ finalite: 'f-recherche', nature: 'ACCORD' });
    accord.flush(null, { status: 422, statusText: 'Refus' });
    await stabiliser();

    expect(notifications.succes).not.toHaveBeenCalled();
    expect(element().textContent).toContain('Recherche');
  });

  it('sans finalité demandée, le dit', async () => {
    http.expectOne(adresse).flush([]);
    await stabiliser();
    expect(element().textContent).toContain('ne vous demande aucun consentement');
  });

  it('un refus du serveur masque le bloc', async () => {
    http.expectOne(adresse).flush(null, { status: 403, statusText: 'Interdit' });
    await stabiliser();
    expect(element().textContent?.trim()).toBe('');
  });

  it('pour un proche, rien n’est demandé au serveur et rien ne s’affiche', async () => {
    http.expectOne(adresse).flush([]);
    TestBed.inject(ContexteUtilisateur).definir({ identifiant: 'proche-1', nomAffichage: 'Paul', etablissement: 'CN',
      nomEtablissement: 'CIUSSS', roles: ['ROLE_TS_PROCHE'] });
    fixture.componentRef.setInput('identifiant', '55555555-5555-4555-8555-555555555555');
    await stabiliser();
    http.expectNone(urlApi('/api/registre-usagers/55555555-5555-4555-8555-555555555555/mes-consentements'));
    expect(element().textContent?.trim()).toBe('');
  });

  it('une panne se dit, sans gestes', async () => {
    http.expectOne(adresse).flush(null, { status: 500, statusText: 'Panne' });
    await stabiliser();
    expect(element().textContent).toContain('ne peuvent pas être affichés');
    expect(element().querySelectorAll('button').length).toBe(0);
  });
});
