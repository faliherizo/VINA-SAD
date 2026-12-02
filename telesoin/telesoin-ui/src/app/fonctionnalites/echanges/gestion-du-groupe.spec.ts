import { provideHttpClient } from '@angular/common/http';
import { HttpTestingController, provideHttpClientTesting } from '@angular/common/http/testing';
import { ComponentFixture, TestBed } from '@angular/core/testing';

import { urlApi } from '../../noyau/configuration';
import { Notifications } from '../../noyau/notifications';
import { GestionDuGroupe } from './gestion-du-groupe';
import { Annuaire, FilVu } from './service-echanges-securises';

/** ADR-0182 : la gestion d'un groupe transverse — rôles, retraits, invitation d'un collègue ou d'un partenaire, archivage. */
describe('Gestion d’un groupe transverse', () => {
  let http: HttpTestingController;
  const FIL: FilVu = {
    identifiant: 'f-1', nature: 'TRANSVERSE', nom: 'Comité des plaies', archive: false, moi: 'pil.cote',
    participants: [
      { compte: 'pil.cote', nom: 'Paul Côté', role: 'MODERATEUR', partenaire: null, actif: true },
      { compte: 'inf.roy', nom: 'Luc Roy', role: 'MEMBRE', partenaire: null, actif: true },
      { compte: 'inf.gagnon', nom: 'Marie Gagnon', role: 'MODERATEUR', partenaire: null, actif: true },
      { compte: 'eesad.julie', nom: 'Julie Cyr', role: 'MEMBRE', partenaire: 'EÉSAD de la Côte', actif: true },
      { compte: 'inf.parti', nom: 'Ancien', role: 'MEMBRE', partenaire: null, actif: false },
    ],
    messages: [], appel: null, droits: { ecrire: true, gerer: true, appeler: true },
  };
  const ANNUAIRE: Annuaire = {
    collegues: [{ compte: 'inf.roy', nom: 'Luc Roy', partenaire: null }, { compte: 'inf.tiers', nom: 'Ana Tiers', partenaire: null }],
    partenaires: [{ compte: 'eesad.paul', nom: 'Paul Lévesque', partenaire: 'Autre EÉSAD' }],
  };

  async function monter(): Promise<ComponentFixture<GestionDuGroupe>> {
    const fixture = TestBed.createComponent(GestionDuGroupe);
    fixture.componentRef.setInput('fil', FIL);
    fixture.componentRef.setInput('annuaire', ANNUAIRE);
    fixture.detectChanges();
    await fixture.whenStable();
    fixture.detectChanges();
    return fixture;
  }

  function bouton(fixture: ComponentFixture<GestionDuGroupe>, texte: string): HTMLButtonElement {
    return [...(fixture.nativeElement as HTMLElement).querySelectorAll('button')]
      .find((un) => un.textContent?.trim() === texte)!;
  }

  async function choisir(fixture: ComponentFixture<GestionDuGroupe>, compte: string): Promise<void> {
    const liste = (fixture.nativeElement as HTMLElement).querySelector<HTMLSelectElement>('#gestion-personne')!;
    liste.value = compte;
    liste.dispatchEvent(new Event('change'));
    fixture.detectChanges();
    await fixture.whenStable();
    fixture.detectChanges();
  }

  beforeEach(() => {
    TestBed.configureTestingModule({ providers: [provideHttpClient(), provideHttpClientTesting()] });
    http = TestBed.inject(HttpTestingController);
  });

  afterEach(() => http.verify());

  it('montre chaque personne, son rôle et son partenaire; propose les seules personnes absentes', async () => {
    const fixture = await monter();
    const texte = (fixture.nativeElement as HTMLElement).textContent!;

    expect(texte).toContain('Partenaire : EÉSAD de la Côte');
    expect(texte).toContain('A quitté le groupe');
    expect(bouton(fixture, 'Nommer modérateur : Luc Roy')).toBeTruthy();
    expect(bouton(fixture, 'Rendre membre : Marie Gagnon')).toBeTruthy();
    expect(bouton(fixture, 'Nommer modérateur : Julie Cyr')).withContext('un partenaire ne modère pas').toBeUndefined();
    expect(bouton(fixture, 'Retirer du groupe : Paul Côté')).withContext('pas soi-même').toBeUndefined();
    const options = [...(fixture.nativeElement as HTMLElement).querySelectorAll('#gestion-personne option')].map((o) => o.textContent?.trim());
    expect(options).toEqual(['Choisissez une personne', 'Ana Tiers', 'Paul Lévesque — Autre EÉSAD']);
  });

  it('invite un collègue avec son rôle, puis un partenaire comme membre', async () => {
    const fixture = await monter();
    const change = jasmine.createSpy('change');
    fixture.componentInstance.change.subscribe(change);

    await choisir(fixture, 'inf.tiers');
    const role = (fixture.nativeElement as HTMLElement).querySelector<HTMLSelectElement>('#gestion-role')!;
    role.value = 'MODERATEUR';
    role.dispatchEvent(new Event('change'));
    fixture.detectChanges();
    bouton(fixture, 'Inviter').click();
    const requete = http.expectOne(urlApi('/api/echanges/fils/f-1/participants'));
    expect(requete.request.body).toEqual({ compte: 'inf.tiers', role: 'MODERATEUR' });
    requete.flush({ fil: 'f-1', cree: false });
    await fixture.whenStable();
    expect(change).toHaveBeenCalledWith('Ana Tiers est invité au groupe.');

    await choisir(fixture, 'eesad.paul');
    expect((fixture.nativeElement as HTMLElement).textContent).toContain('Un compte de partenaire entre comme membre.');
    bouton(fixture, 'Inviter').click();
    const partenaire = http.expectOne(urlApi('/api/echanges/fils/f-1/participants'));
    expect(partenaire.request.body).toEqual({ compte: 'eesad.paul', role: 'MEMBRE' });
    partenaire.flush({ error: 'refus' }, { status: 422, statusText: 'Refusé' });
    await fixture.whenStable();
    expect(change).toHaveBeenCalledTimes(1);
  });

  it('nomme, rend membre, retire, archive; un refus ne change rien', async () => {
    const fixture = await monter();
    const change = jasmine.createSpy('change');
    const fermer = jasmine.createSpy('fermer');
    fixture.componentInstance.change.subscribe(change);
    fixture.componentInstance.fermer.subscribe(fermer);
    const succes = spyOn(TestBed.inject(Notifications), 'succes');

    bouton(fixture, 'Nommer modérateur : Luc Roy').click();
    http.expectOne(urlApi('/api/echanges/fils/f-1/participants/inf.roy/role')).flush({});
    await fixture.whenStable();
    bouton(fixture, 'Rendre membre : Marie Gagnon').click();
    const rendre = http.expectOne(urlApi('/api/echanges/fils/f-1/participants/inf.gagnon/role'));
    expect(rendre.request.body).toEqual({ role: 'MEMBRE' });
    rendre.flush({}, { status: 422, statusText: 'Refusé' });
    await fixture.whenStable();
    bouton(fixture, 'Retirer du groupe : Luc Roy').click();
    http.expectOne(urlApi('/api/echanges/fils/f-1/participants/inf.roy/retrait')).flush({});
    await fixture.whenStable();
    bouton(fixture, 'Retirer du groupe : Julie Cyr').click();
    http.expectOne(urlApi('/api/echanges/fils/f-1/participants/eesad.julie/retrait')).flush({}, { status: 422, statusText: 'Refusé' });
    await fixture.whenStable();
    bouton(fixture, 'Archiver le groupe').click();
    http.expectOne(urlApi('/api/echanges/fils/f-1/archivage')).flush({});
    await fixture.whenStable();
    bouton(fixture, 'Archiver le groupe').click();
    http.expectOne(urlApi('/api/echanges/fils/f-1/archivage')).flush({}, { status: 422, statusText: 'Refusé' });
    await fixture.whenStable();
    bouton(fixture, 'Fermer la gestion du groupe').click();

    expect(change.calls.allArgs().map((args) => args[0])).toEqual(['Le rôle de Luc Roy est changé.',
      'Luc Roy est retiré du groupe.', 'Le groupe est archivé.']);
    expect(succes).toHaveBeenCalledTimes(1);
    expect(fermer).toHaveBeenCalled();
  });
});
