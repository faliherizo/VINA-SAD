import { provideHttpClient } from '@angular/common/http';
import { HttpTestingController, provideHttpClientTesting } from '@angular/common/http/testing';
import { ComponentFixture, TestBed } from '@angular/core/testing';

import { urlApi } from '../../noyau/configuration';
import { Notifications } from '../../noyau/notifications';
import { GroupesDuFournisseur } from './groupes-du-fournisseur';

/** Correspondance groupes → rôles et propositions à confirmer (critère 18.8, US-629, ADR-0249). */
describe('Groupes du fournisseur d’identités', () => {
  let fixture: ComponentFixture<GroupesDuFournisseur>;
  let http: HttpTestingController;
  let succes: jasmine.Spy;
  let ecran: {
    groupe: { set(valeur: string): void };
    libelleDuGroupe: { set(valeur: string): void };
    role: { set(valeur: string): void };
    erreur(): string;
    declarer(): Promise<void>;
    retirer(correspondance: object): Promise<void>;
    confirmer(proposition: object): Promise<void>;
    refuser(proposition: object): Promise<void>;
  };

  const correspondances = urlApi('/api/administration/roles/groupes-du-fournisseur');
  const propositions = urlApi('/api/administration/roles/propositions');
  const correspondance = {
    id: 'c1', groupe: '1f2e3d4c-0000-4000-8000-000000000001', libelleDuGroupe: 'Infirmières SAD', role: 'r2',
    libelleDuRole: 'Liaison', declareePar: 'adm.capitale', declareeLe: '2026-12-13T10:00:00Z',
  };
  const sansLibelle = { ...correspondance, id: 'c2', libelleDuGroupe: null };
  const proposition = {
    id: 'p1', compte: 'inf.tremblay', role: 'r2', libelleDuRole: 'Liaison', groupe: correspondance.groupe,
    proposeeLe: '2026-12-13T11:00:00Z',
  };

  async function stabiliser(): Promise<void> {
    await new Promise((resolution) => setTimeout(resolution, 0));
    fixture.detectChanges();
  }

  async function relire(liste: object[] = [correspondance], attente: object[] = [proposition]): Promise<void> {
    http.expectOne(correspondances).flush(liste);
    http.expectOne(propositions).flush(attente);
    await stabiliser();
  }

  function texte(): string {
    return (fixture.nativeElement as HTMLElement).textContent ?? '';
  }

  beforeEach(() => {
    TestBed.configureTestingModule({
      imports: [GroupesDuFournisseur],
      providers: [provideHttpClient(), provideHttpClientTesting()],
    });
    http = TestBed.inject(HttpTestingController);
    succes = spyOn(TestBed.inject(Notifications), 'succes');
    fixture = TestBed.createComponent(GroupesDuFournisseur);
    fixture.componentRef.setInput('roles', [{ id: 'r2', libelle: 'Liaison' }]);
    ecran = fixture.componentInstance as never;
    fixture.detectChanges();
  });

  afterEach(() => http.verify());

  it('montre les propositions en attente et les correspondances, avec des noms accessibles complets', async () => {
    await relire([correspondance, sansLibelle]);
    expect(texte()).toContain('Infirmières SAD');
    const noms = [...(fixture.nativeElement as HTMLElement).querySelectorAll('button')].map((b) => b.textContent ?? '');
    expect(noms.some((nom) => nom.includes('Confirmer') && nom.includes('le rôle Liaison pour inf.tremblay'))).toBeTrue();
    expect(noms.some((nom) => nom.includes('Refuser') && nom.includes('inf.tremblay'))).toBeTrue();
    expect(noms.some((nom) => nom.includes(`du groupe ${correspondance.groupe} vers Liaison`))).toBeTrue();
  });

  it('dit qu’il n’y a rien, ou que la lecture a échoué, sans planter', async () => {
    http.expectOne(correspondances).flush('panne', { status: 500, statusText: 'Panne' });
    http.expectOne(propositions).flush([]);
    await stabiliser();
    expect(texte()).toContain('Aucune correspondance déclarée.');
    expect(texte()).toContain('Aucune proposition en attente.');
  });

  it('sans rôle personnalisé, l’explique sous la liste des rôles', async () => {
    fixture.componentRef.setInput('roles', []);
    await relire([], []);
    expect(texte()).toContain('Créez d’abord un rôle personnalisé');
    const liste = (fixture.nativeElement as HTMLElement).querySelector('#correspondance-role')!;
    expect(liste.getAttribute('aria-describedby')).toBe('correspondance-role-aide');
  });

  it('déclare une correspondance : saisie incomplète refusée près du formulaire, puis envoi et relecture', async () => {
    await relire();
    await ecran.declarer();
    fixture.detectChanges();
    expect(ecran.erreur()).toContain('Saisissez l’identifiant du groupe');

    ecran.groupe.set('  g-1  ');
    ecran.role.set('r2');
    let envoi = ecran.declarer();
    let requete = http.expectOne((demande) => demande.method === 'POST' && demande.url === correspondances);
    expect(requete.request.body).toEqual({ groupe: 'g-1', libelleDuGroupe: null, role: 'r2' });
    requete.flush(correspondance);
    await stabiliser();
    await relire();
    await envoi;
    expect(ecran.erreur()).toBe('');
    expect(succes).toHaveBeenCalledWith('Correspondance déclarée', 'Le groupe g-1 proposera le rôle Liaison.');

    ecran.groupe.set('g-2');
    ecran.libelleDuGroupe.set(' Soins ');
    ecran.role.set('r2');
    envoi = ecran.declarer();
    requete = http.expectOne((demande) => demande.method === 'POST' && demande.url === correspondances);
    expect(requete.request.body.libelleDuGroupe).toBe('Soins');
    requete.flush({}, { status: 409, statusText: 'Conflit' });
    await envoi;
    expect(succes).toHaveBeenCalledTimes(1);
  });

  it('retire une correspondance, confirme et refuse une proposition', async () => {
    await relire();
    let action = ecran.retirer(sansLibelle);
    http.expectOne(`${correspondances}/c2/retrait`).flush(null);
    await stabiliser();
    await relire();
    await action;
    expect(succes).toHaveBeenCalledWith('Correspondance retirée',
      `Le groupe ${correspondance.groupe} ne proposera plus le rôle Liaison.`);

    action = ecran.confirmer(proposition);
    http.expectOne(`${propositions}/p1/confirmation`).flush(null);
    await stabiliser();
    await relire([correspondance], []);
    await action;
    expect(succes).toHaveBeenCalledWith('Rôle attribué', 'inf.tremblay a maintenant le rôle Liaison.');

    action = ecran.refuser(proposition);
    http.expectOne(`${propositions}/p1/refus`).flush(null);
    await stabiliser();
    await relire([correspondance], []);
    await action;
    expect(succes).toHaveBeenCalledWith('Proposition refusée', 'inf.tremblay n’aura pas le rôle Liaison.');

    action = ecran.confirmer(proposition);
    http.expectOne(`${propositions}/p1/confirmation`).flush({}, { status: 403, statusText: 'Refus' });
    await action;
    expect(succes).toHaveBeenCalledTimes(3);
  });
});
