import { provideHttpClient } from '@angular/common/http';
import { HttpTestingController, TestRequest, provideHttpClientTesting } from '@angular/common/http/testing';
import { Component, input, output } from '@angular/core';
import { ComponentFixture, TestBed } from '@angular/core/testing';
import { By } from '@angular/platform-browser';
import { Router, provideRouter } from '@angular/router';

import { urlApi } from '../../noyau/configuration';
import { ContexteUtilisateur } from '../../noyau/contexte-utilisateur';
import { Notifications } from '../../noyau/notifications';
import { FacturesDesPrestataires } from '../facturation/factures-des-prestataires';
import { CorrectionsAApprouver } from './corrections-a-approuver';
import { OccurrenceARendreEcran } from './occurrence-a-rendre';
import { ServicesRendus, VueDesServicesRendus } from './services-rendus';
import { CorrectionAApprouver, FileDesEcarts } from './service-services-rendus';
import { SuiviDesInterventionsEcran } from './suivi-des-interventions';

@Component({ template: '' })
class Vide {}

/** Le panneau de l'occurrence, dont l'essai propre couvre le contenu (`occurrence-a-rendre.spec.ts`). */
@Component({ selector: 'ts-occurrence-a-rendre', template: '<p class="doublure-occurrence">{{ occurrence() }}</p>' })
class OccurrenceDoublure {
  readonly occurrence = input.required<string>();
  readonly integree = input(false);
  readonly modifiee = output<string>();
}

@Component({ selector: 'ts-suivi-des-interventions', template: '<p class="doublure-suivi"></p>' })
class SuiviDoublure {
  readonly integree = input(false);
}

@Component({ selector: 'ts-factures-des-prestataires', template: '<p class="doublure-factures"></p>' })
class FacturesDoublure {
  readonly integree = input(false);
}

/**
 * Page « Services rendus » (US-577, maquette E12) : quatre vues à leur adresse, offertes selon les permissions, la
 * file des écarts et le panneau de l'occurrence choisie dans le flux, l'occurrence dans l'adresse, le focus porté au
 * panneau puis rendu au bouton de la rangée.
 */
describe('Page des services rendus', () => {
  let fixture: ComponentFixture<ServicesRendus>;
  let http: HttpTestingController;
  let permissions: Set<string>;
  let navigation: jasmine.Spy;
  const racine = (): HTMLElement => fixture.nativeElement as HTMLElement;
  const TOUTES = ['services-rendus.corrections.approuver', 'services-rendus.interventions.suivre', 'facturation.factures.rapprocher'];

  const FILE: FileDesEcarts = {
    du: '2027-03-01', au: '2027-03-31', equipe: null, equipes: [], occurrencesRapprochees: 3,
    lignes: [{
      occurrence: 'o1', jour: '2027-03-02', debut: '2027-03-02T09:00:00', usager: 'Boucher, Sophie', equipe: 'SAD Est',
      service: { id: 's1', libelle: 'Aide' }, intervenants: [], statut: null, ecarts: [{ nature: 'NON_CONFIRME', libelle: 'Non confirmé' }],
    }],
  };

  function correction(serviceRendu: string): CorrectionAApprouver {
    const version = {
      numero: 1, situation: 'EN_VIGUEUR' as const, statut: { id: 'r', libelle: 'Réalisé' }, nature: 'REALISE' as const,
      service: { id: 's1', libelle: 'Aide' }, debut: null, fin: null, dureeMinutes: null, lieu: null, taches: [], motif: null,
      precision: null, auteur: 'inf.roy', le: '2027-03-02T10:00:00', mecanisme: 'PAR_L_INTERVENANT' as const, provenance: null,
      motifDeCorrection: null, decision: null,
    };
    return { serviceRendu, occurrence: 'o1', jour: '2027-03-02', usager: null, equipe: 'SAD Est', enVigueur: version,
      proposee: { ...version, numero: 2 }, peutDecider: true };
  }

  /** Répond à ce qui attend : la file des écarts et les corrections. */
  function repondre(corrections: CorrectionAApprouver[] | 'panne' = []): TestRequest[] {
    const requetes = http.match(() => true);
    for (const requete of requetes) {
      if (requete.request.url === urlApi('/api/services-rendus/corrections')) {
        if (corrections === 'panne') requete.flush({}, { status: 500, statusText: 'Panne' });
        else requete.flush(corrections);
      } else {
        requete.flush(FILE);
      }
    }
    return requetes;
  }

  async function stabiliser(): Promise<void> {
    await new Promise((resolution) => setTimeout(resolution, 0));
    fixture.detectChanges();
  }

  function creer(vue: VueDesServicesRendus, permises: string[], occurrence?: string): void {
    permissions = new Set(permises);
    TestBed.configureTestingModule({
      imports: [ServicesRendus],
      providers: [
        provideHttpClient(),
        provideHttpClientTesting(),
        provideRouter([{ path: 'services-rendus', component: Vide }, { path: 'agenda', component: Vide }]),
        { provide: ContexteUtilisateur, useValue: { possedeLaPermission: (permission: string) => permissions.has(permission) } },
      ],
    });
    TestBed.overrideComponent(ServicesRendus, {
      remove: { imports: [OccurrenceARendreEcran, SuiviDesInterventionsEcran, FacturesDesPrestataires] },
      add: { imports: [OccurrenceDoublure, SuiviDoublure, FacturesDoublure] },
    });
    http = TestBed.inject(HttpTestingController);
    navigation = spyOn(TestBed.inject(Router), 'navigate').and.resolveTo(true);
    fixture = TestBed.createComponent(ServicesRendus);
    fixture.componentRef.setInput('vue', vue);
    if (occurrence) fixture.componentRef.setInput('occurrence', occurrence);
    fixture.detectChanges();
  }

  afterEach(() => http.verify());

  it('offre les quatre vues à leur adresse, les corrections comptées, la file affichée', async () => {
    creer('file', TOUTES);
    repondre([correction('sr1'), correction('sr2')]);
    await stabiliser();

    expect(racine().querySelector('h1')!.textContent).toContain('Services rendus');
    const vues = Array.from(racine().querySelectorAll<HTMLAnchorElement>('nav.vues a'));
    expect(vues.map((lien) => lien.textContent?.trim()))
      .toEqual(['File des écarts', 'Corrections à approuver (2)', 'Suivi des interventions', 'Factures des prestataires']);
    expect(vues.map((lien) => lien.getAttribute('href'))).toEqual([
      '/services-rendus', '/services-rendus/corrections', '/services-rendus/suivi-des-interventions',
      '/services-rendus/factures-des-prestataires',
    ]);
    expect(racine().querySelector('ts-file-des-ecarts')).not.toBeNull();
    expect(racine().querySelector('.panneau')).toBeNull();
  });

  it('sans permission, n’offre que la file et ne lit pas les corrections', async () => {
    creer('file', []);
    const lues = repondre();
    await stabiliser();
    expect(lues.map((r) => r.request.url)).not.toContain(urlApi('/api/services-rendus/corrections'));
    expect(racine().querySelectorAll('nav.vues a').length).toBe(1);
  });

  it('« Voir l’occurrence » ouvre le panneau dans le flux, l’inscrit dans l’adresse, focus au titre; « Fermer » le rend', async () => {
    creer('file', TOUTES);
    repondre();
    await stabiliser();
    const voir = racine().querySelector<HTMLButtonElement>('[data-occurrence="o1"]')!;

    voir.click();
    fixture.detectChanges();
    await stabiliser();
    const panneau = racine().querySelector('.file-et-panneau--ouvert .panneau')!;
    expect(panneau.querySelector('.doublure-occurrence')!.textContent).toBe('o1');
    expect(document.activeElement).toBe(panneau.querySelector('h2'));
    expect(panneau.querySelector('a')!.getAttribute('href')).toBe('/agenda?occurrence=o1');
    expect(navigation).toHaveBeenCalledWith(['/services-rendus'], { queryParams: { occurrence: 'o1' }, replaceUrl: true });
    expect(racine().querySelector('tbody tr')!.getAttribute('aria-current')).toBe('true');

    const fermer = panneau.querySelector<HTMLButtonElement>('button')!;
    expect(fermer.getAttribute('aria-label')).toBe("Fermer l'occurrence et revenir à la file des écarts");
    fermer.click();
    fixture.detectChanges();
    await stabiliser();
    expect(racine().querySelector('.panneau')).toBeNull();
    expect(navigation).toHaveBeenCalledWith(['/services-rendus'], { queryParams: {}, replaceUrl: true });
    expect(document.activeElement).toBe(racine().querySelector('[data-occurrence="o1"]'));
  });

  it('une occurrence nommée par l’adresse ouvre le panneau; hors de la file, « Fermer » rend le focus au titre', async () => {
    creer('file', TOUTES, 'o9');
    repondre();
    await stabiliser();
    const panneau = racine().querySelector('.panneau')!;
    expect(panneau.querySelector('.doublure-occurrence')!.textContent).toBe('o9');
    expect(document.activeElement).toBe(panneau.querySelector('h2'));

    panneau.querySelector<HTMLButtonElement>('button')!.click();
    fixture.detectChanges();
    await stabiliser();
    expect(document.activeElement).toBe(racine().querySelector('h1'));
  });

  it('un geste dans le panneau relit la file et les corrections', async () => {
    creer('file', TOUTES, 'o1');
    repondre();
    await stabiliser();
    const doublure = fixture.debugElement.query(By.directive(OccurrenceDoublure)).componentInstance as OccurrenceDoublure;
    doublure.modifiee.emit('Service confirmé.');
    const relues = repondre();
    expect(relues.map((r) => r.request.url).sort())
      .toEqual([urlApi('/api/services-rendus/corrections'), urlApi('/api/services-rendus/ecarts')]);
    await stabiliser();
  });

  it('vue « Corrections » : une décision est annoncée, et les corrections se relisent; une panne les vide', async () => {
    creer('corrections', TOUTES);
    repondre([correction('sr1')]);
    await stabiliser();
    expect(racine().querySelector('ts-file-des-ecarts')).toBeNull();
    const succes = spyOn(TestBed.inject(Notifications), 'succes');

    const vue = fixture.debugElement.query(By.directive(CorrectionsAApprouver)).componentInstance as CorrectionsAApprouver;
    vue.decidee.emit('Correction approuvée.');
    repondre('panne');
    await stabiliser();
    expect(succes).toHaveBeenCalledWith('Correction approuvée.');
    expect(racine().querySelector('p[role="status"]')!.textContent).toContain('Correction approuvée.');
    expect(racine().querySelector('nav.vues')!.textContent).toContain('Corrections à approuver (0)');
  });

  it('vues « Suivi » et « Factures » : l’écran existant, intégré, sans second titre de page', async () => {
    creer('suivi', TOUTES);
    repondre();
    await stabiliser();
    expect(fixture.debugElement.query(By.directive(SuiviDoublure)).componentInstance.integree()).toBeTrue();
    TestBed.resetTestingModule();

    creer('factures', TOUTES);
    repondre();
    await stabiliser();
    expect(fixture.debugElement.query(By.directive(FacturesDoublure)).componentInstance.integree()).toBeTrue();
  });
});
