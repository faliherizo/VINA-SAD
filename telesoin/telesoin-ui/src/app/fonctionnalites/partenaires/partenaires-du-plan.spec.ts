import { provideHttpClient } from '@angular/common/http';
import { HttpTestingController, provideHttpClientTesting } from '@angular/common/http/testing';
import { ComponentFixture, TestBed } from '@angular/core/testing';

import { urlApi } from '../../noyau/configuration';
import { Notifications } from '../../noyau/notifications';
import { AccesAuPlan, Nomination, PartenairesDuPlan, PartenairesDuPlanLus } from './partenaires-du-plan';

/** Addenda 1, Q18 (ADR-0178) : nommer des partenaires au PSI, leur ouvrir le plan en lecture seule, voir leurs lectures. */
describe('Partenaires externes du plan', () => {
  let fixture: ComponentFixture<PartenairesDuPlan>;
  let http: HttpTestingController;
  const adresse = urlApi('/api/partenaires-des-plans/usagers/u-1/plans/p-1');
  const regles = { ouvreLesPlans: true, montreLePlanComplet: true };
  const ouvert: AccesAuPlan = { identifiant: 'a-1', portee: 'ELEMENTS_QUI_LE_CONCERNENT', jusquAu: '2027-04-10',
    accordePar: 'inf.gagnon', accordeLe: '2027-03-10T15:00:00Z', etat: 'EN_VIGUEUR', retrait: null };
  const nommee: Nomination = { identifiant: 'n-1', partenaire: { identifiant: 'e-1', libelle: 'EÉSAD de la Côte' },
    type: { identifiant: 't-1', libelle: 'EÉSAD' }, role: 'Aide à l’hygiène', personneRessource: null,
    nommePar: 'inf.gagnon', nommeLe: '2027-03-10T15:00:00Z', retrait: null, regles, acces: [] };
  const vue = (changements: Partial<PartenairesDuPlanLus> = {}): PartenairesDuPlanLus => ({
    plan: { plan: 'p-1', type: 'PSI', titre: 'PSI de Louise', admetDesPartenaires: true, usagerAdmetLePartage: true },
    nominations: [], consultations: [],
    possibles: [{ identifiant: 'e-1', nom: 'EÉSAD de la Côte', type: { identifiant: 't-1', libelle: 'EÉSAD' },
      comptes: ['eesad.julie'], regles }],
    dureeMaximaleEnJours: 365, ...changements,
  });

  const racine = (): HTMLElement => fixture.nativeElement as HTMLElement;

  async function stabiliser(): Promise<void> {
    await new Promise((resolution) => setTimeout(resolution, 0));
    fixture.detectChanges();
  }

  function creer(peutRediger = true): void {
    TestBed.configureTestingModule({ imports: [PartenairesDuPlan],
      providers: [provideHttpClient(), provideHttpClientTesting()] });
    http = TestBed.inject(HttpTestingController);
    fixture = TestBed.createComponent(PartenairesDuPlan);
    fixture.componentRef.setInput('usager', 'u-1');
    fixture.componentRef.setInput('plan', 'p-1');
    fixture.componentRef.setInput('peutRediger', peutRediger);
    fixture.detectChanges();
  }

  function saisir(selecteur: string, valeur: string, evenement = 'input'): void {
    const champ = racine().querySelector<HTMLInputElement | HTMLSelectElement>(selecteur)!;
    champ.value = valeur;
    champ.dispatchEvent(new Event(evenement));
    fixture.detectChanges();
  }

  afterEach(() => http.verify());

  it('nomme un partenaire du répertoire, avec son rôle et sa personne-ressource', async () => {
    creer();
    const succes = spyOn(TestBed.inject(Notifications), 'succes');
    http.expectOne(adresse).flush(vue());
    await stabiliser();
    expect(racine().textContent).toContain('Aucun partenaire externe n’est nommé à ce plan.');
    expect(racine().textContent).toContain('Aucune lecture du plan par un partenaire.');
    const nommer = racine().querySelector<HTMLButtonElement>('form[aria-labelledby="titre-nommer"] button')!;
    expect(nommer.disabled).toBeTrue();

    saisir('#nommer-partenaire', 'e-1', 'change');
    saisir('#nommer-role', 'Aide à l’hygiène');
    expect(racine().querySelectorAll('#nommer-personne option').length).toBe(2);
    saisir('#nommer-personne', 'eesad.julie', 'change');
    nommer.click();
    const envoi = http.expectOne(adresse);
    expect(envoi.request.method).toBe('POST');
    expect(envoi.request.body).toEqual({ partenaire: 'e-1', role: 'Aide à l’hygiène', personneRessource: 'eesad.julie' });
    envoi.flush(vue({ nominations: [{ ...nommee, personneRessource: 'eesad.julie' }], possibles: [] }));
    await stabiliser();
    expect(succes).toHaveBeenCalledWith('Partenaire nommé', 'EÉSAD de la Côte est documenté au plan; rien ne lui est encore ouvert.');
    expect(racine().textContent).toContain('Rôle au plan : Aide à l’hygiène');
    expect(racine().textContent).toContain('Personne-ressource : eesad.julie');
    expect(racine().textContent).toContain('Aucun accès ouvert');
    expect(racine().querySelector('#nommer-partenaire')).toBeNull();
  });

  it('nomme sans personne-ressource; un refus laisse la saisie', async () => {
    creer();
    http.expectOne(adresse).flush(vue());
    await stabiliser();
    saisir('#nommer-partenaire', 'e-1', 'change');
    saisir('#nommer-role', 'Repas');
    racine().querySelector<HTMLButtonElement>('form[aria-labelledby="titre-nommer"] button')!.click();
    const envoi = http.expectOne(adresse);
    expect(envoi.request.body).toEqual({ partenaire: 'e-1', role: 'Repas' });
    envoi.flush({}, { status: 422, statusText: 'Refus' });
    await stabiliser();
    expect(racine().querySelector<HTMLInputElement>('#nommer-role')!.value).toBe('Repas');
  });

  it('ouvre le plan en lecture seule, borné par une date de fin, puis retire l’accès motivé', async () => {
    creer();
    const succes = spyOn(TestBed.inject(Notifications), 'succes');
    http.expectOne(adresse).flush(vue({ nominations: [nommee], possibles: [] }));
    await stabiliser();
    const ouvrir = racine().querySelector<HTMLButtonElement>('form[aria-label^="Ouvrir le plan"] button')!;
    expect(ouvrir.disabled).toBeTrue();
    saisir('#portee-n-1', 'PLAN_COMPLET', 'change');
    saisir('#fin-n-1', '2027-04-10');
    ouvrir.click();
    const envoi = http.expectOne(`${adresse}/nominations/n-1/acces`);
    expect(envoi.request.body).toEqual({ portee: 'PLAN_COMPLET', jusquAu: '2027-04-10' });
    envoi.flush(vue({ nominations: [{ ...nommee, acces: [ouvert] }], possibles: [] }));
    await stabiliser();
    expect(succes).toHaveBeenCalledWith('Accès ouvert', jasmine.any(String));
    expect(racine().textContent).toContain('En vigueur');
    expect(racine().textContent).toContain('Les éléments qui le concernent, jusqu’au');
    expect(racine().querySelector('form[aria-label^="Ouvrir le plan"]')).toBeNull();

    const retirer = racine().querySelector<HTMLButtonElement>('[aria-label="Retirer l’accès de EÉSAD de la Côte"]')!;
    expect(retirer.disabled).toBeTrue();
    saisir('#motif-a-1', 'Service terminé');
    retirer.click();
    const retrait = http.expectOne(`${adresse}/acces/a-1/retrait`);
    expect(retrait.request.body).toEqual({ motif: 'Service terminé' });
    const retire: AccesAuPlan = { ...ouvert, etat: 'RETIRE', portee: 'PLAN_COMPLET',
      retrait: { par: 'inf.gagnon', le: '2027-03-11T15:00:00Z', motif: 'Service terminé' } };
    retrait.flush(vue({ nominations: [{ ...nommee, acces: [retire] }], possibles: [] }));
    await stabiliser();
    expect(succes).toHaveBeenCalledWith('Retrait inscrit', 'Le partenaire ne lit plus ce plan.');
    expect(racine().textContent).toContain('Le plan complet, jusqu’au');
    expect(racine().textContent).toContain('Service terminé');
  });

  it('retire le partenaire du plan; un accès échu reste dit en mots', async () => {
    creer();
    const echu: AccesAuPlan = { ...ouvert, etat: 'ECHU' };
    http.expectOne(adresse).flush(vue({ nominations: [{ ...nommee, acces: [echu] }], possibles: [] }));
    await stabiliser();
    expect(racine().textContent).toContain('Échu');
    saisir('#motif-n-1', 'Fin du service');
    racine().querySelector<HTMLButtonElement>('[aria-label="Retirer EÉSAD de la Côte du plan"]')!.click();
    const retrait = http.expectOne(`${adresse}/nominations/n-1/retrait`);
    expect(retrait.request.body).toEqual({ motif: 'Fin du service' });
    retrait.flush(vue({ nominations: [{ ...nommee, acces: [echu],
      retrait: { par: 'inf.gagnon', le: '2027-03-11T15:00:00Z', motif: 'Fin du service' } }] }));
    await stabiliser();
    expect(racine().textContent).toContain('Retiré');
    expect(racine().querySelector('[aria-label="Retirer EÉSAD de la Côte du plan"]')).toBeNull();
  });

  it('un retrait refusé garde le motif', async () => {
    creer();
    http.expectOne(adresse).flush(vue({ nominations: [nommee] }));
    await stabiliser();
    saisir('#motif-n-1', 'Fin');
    racine().querySelector<HTMLButtonElement>('[aria-label="Retirer EÉSAD de la Côte du plan"]')!.click();
    http.expectOne(`${adresse}/nominations/n-1/retrait`).flush({}, { status: 422, statusText: 'Refus' });
    await stabiliser();
    expect(racine().querySelector<HTMLInputElement>('#motif-n-1')!.value).toBe('Fin');
  });

  it('dit pourquoi rien ne s’ouvre : consentement refusé, type sans lecture des plans, plan complet non permis', async () => {
    creer();
    const sansLecture: Nomination = { ...nommee, identifiant: 'n-2', type: null,
      regles: { ouvreLesPlans: false, montreLePlanComplet: false } };
    const restreint: Nomination = { ...nommee, regles: { ouvreLesPlans: true, montreLePlanComplet: false } };
    http.expectOne(adresse).flush(vue({ nominations: [restreint, sansLecture], possibles: [] }));
    await stabiliser();
    expect(racine().textContent).toContain('n’ouvre pas la lecture des plans au portail');
    const complet = racine().querySelector<HTMLOptionElement>('#portee-n-1 option[value="PLAN_COMPLET"]')!;
    expect(complet.disabled).toBeTrue();
    expect(complet.textContent).toContain('non permis à son type');
    expect(racine().querySelector('#portee-n-2')).toBeNull();

    fixture.componentRef.setInput('plan', 'p-2');
    fixture.detectChanges();
    http.expectOne(urlApi('/api/partenaires-des-plans/usagers/u-1/plans/p-2')).flush(vue({
      plan: { plan: 'p-2', type: 'PSI', titre: 'PSI', admetDesPartenaires: true, usagerAdmetLePartage: false },
      nominations: [nommee], consultations: [{ le: '2027-03-10T16:00:00Z', partenaire: 'EÉSAD de la Côte',
        compte: 'eesad.julie', version: 2 }] }));
    await stabiliser();
    expect(racine().textContent).toContain('L’usager n’admet pas le partage avec les partenaires');
    expect(racine().querySelector('#portee-n-1')).toBeNull();
    expect(racine().textContent).toContain('EÉSAD de la Côte (eesad.julie), version 2');
  });

  it('en lecture : aucun geste; sans droit ou module inactif : rien', async () => {
    creer(false);
    http.expectOne(adresse).flush(vue({ nominations: [{ ...nommee, acces: [ouvert] }] }));
    await stabiliser();
    expect(racine().querySelector('form')).toBeNull();
    expect(racine().querySelector('button')).toBeNull();

    fixture.componentRef.setInput('usager', 'u-2');
    fixture.detectChanges();
    http.expectOne(urlApi('/api/partenaires-des-plans/usagers/u-2/plans/p-1')).flush({}, { status: 403, statusText: 'Refus' });
    await stabiliser();
    expect(racine().querySelector('section')).toBeNull();
  });
});
