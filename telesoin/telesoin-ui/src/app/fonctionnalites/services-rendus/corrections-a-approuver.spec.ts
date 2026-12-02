import { provideHttpClient } from '@angular/common/http';
import { HttpTestingController, provideHttpClientTesting } from '@angular/common/http/testing';
import { ComponentFixture, TestBed } from '@angular/core/testing';
import { provideRouter } from '@angular/router';

import { urlApi } from '../../noyau/configuration';
import { CorrectionsAApprouver } from './corrections-a-approuver';
import { CorrectionAApprouver, Version } from './service-services-rendus';

/**
 * Vue « Corrections à approuver » (critère 7.5, US-577) : en vigueur et proposée côte à côte, auteur et motif;
 * approuver, refuser avec motif exigé (champ nommé, focus porté), sa propre correction en lecture seule.
 */
describe('Corrections à approuver', () => {
  let fixture: ComponentFixture<CorrectionsAApprouver>;
  let http: HttpTestingController;
  let decisions: string[];
  const racine = (): HTMLElement => fixture.nativeElement as HTMLElement;

  function version(autres: Partial<Version> = {}): Version {
    return {
      numero: 1, situation: 'EN_VIGUEUR', statut: { id: 'r', libelle: 'Réalisé' }, nature: 'REALISE',
      service: { id: 's1', libelle: 'Aide à domicile' }, debut: '2027-03-02T09:00:00', fin: '2027-03-02T10:00:00',
      dureeMinutes: 60, lieu: 'Domicile', taches: [], motif: null, precision: null, auteur: 'inf.tremblay',
      le: '2027-03-02T10:05:00', mecanisme: 'PAR_L_INTERVENANT', provenance: null, motifDeCorrection: null,
      decision: null, ...autres,
    };
  }

  function correction(serviceRendu: string, peutDecider: boolean): CorrectionAApprouver {
    return {
      serviceRendu, occurrence: 'o-' + serviceRendu, jour: '2027-03-02', usager: peutDecider ? 'Boucher, Sophie' : null,
      equipe: 'SAD Est', enVigueur: version(),
      proposee: version({
        numero: 2, situation: 'EN_ATTENTE', debut: null, fin: null, dureeMinutes: null, statut: { id: 'n', libelle: 'Non réalisé' },
        nature: 'NON_REALISE', motif: { id: 'm', libelle: 'Usager absent' }, auteur: 'pil.roy', motifDeCorrection: 'Erreur de saisie',
      }),
      peutDecider,
    };
  }

  async function stabiliser(): Promise<void> {
    await new Promise((resolution) => setTimeout(resolution, 0));
    fixture.detectChanges();
  }

  function bouton(texte: string): HTMLButtonElement {
    return Array.from(racine().querySelectorAll<HTMLButtonElement>('button')).find((b) => b.textContent?.trim() === texte)!;
  }

  beforeEach(() => {
    TestBed.configureTestingModule({
      imports: [CorrectionsAApprouver],
      providers: [provideHttpClient(), provideHttpClientTesting(), provideRouter([])],
    });
    http = TestBed.inject(HttpTestingController);
    fixture = TestBed.createComponent(CorrectionsAApprouver);
    decisions = [];
    fixture.componentInstance.decidee.subscribe((message) => decisions.push(message));
    fixture.componentRef.setInput('corrections', [correction('sr1', true), correction('sr2', false)]);
    fixture.detectChanges();
  });

  afterEach(() => http.verify());

  it('montre en vigueur et proposée, auteur et motif, et mène à l’occurrence dans la file', () => {
    const lignes = racine().querySelectorAll('.liste > li');
    expect(lignes[0].textContent).toContain('En vigueur : Réalisé · Aide à domicile · 2027-03-02 09:00–10:00 · 60 min');
    expect(lignes[0].textContent).toContain('Proposée : Non réalisé · Aide à domicile · Usager absent');
    expect(lignes[0].textContent).toContain('Par pil.roy — motif : Erreur de saisie');
    expect(lignes[0].querySelector('a')!.getAttribute('href')).toBe('/services-rendus?occurrence=o-sr1');
    expect(lignes[1].textContent).toContain('Sans usager');
    expect(lignes[1].textContent).toContain('Votre propre correction : une autre personne en décide.');
    expect(lignes[1].querySelector('form')).toBeNull();
  });

  it('approuve, sans motif exigé, et signale la décision à la page', async () => {
    bouton('Approuver').click();
    const requete = http.expectOne(urlApi('/api/services-rendus/sr1/corrections/2/decision'));
    expect(requete.request.body).toEqual({ approuver: true, motif: null });
    requete.flush({});
    await stabiliser();
    expect(decisions).toEqual(['Correction approuvée.']);
  });

  it('refuser sans motif nomme le champ et y porte le focus, sans appel; avec motif, refuse', async () => {
    bouton('Refuser').click();
    await stabiliser();
    const champ = racine().querySelector<HTMLTextAreaElement>('#motif-sr1')!;
    expect(racine().querySelector('[role="alert"]')!.textContent).toContain('Écrivez le motif du refus');
    expect(champ.getAttribute('aria-invalid')).toBe('true');
    expect(champ.getAttribute('aria-describedby')).toBe('erreur-sr1');
    expect(document.activeElement).toBe(champ);
    http.expectNone(() => true);

    champ.value = 'Heures non justifiées';
    champ.dispatchEvent(new Event('input'));
    fixture.detectChanges();
    bouton('Refuser').click();
    const requete = http.expectOne(urlApi('/api/services-rendus/sr1/corrections/2/decision'));
    expect(requete.request.body).toEqual({ approuver: false, motif: 'Heures non justifiées' });
    requete.flush({});
    await stabiliser();
    expect(decisions).toEqual(['Correction refusée.']);
    expect(racine().querySelector('[role="alert"]')).toBeNull();
  });

  it('dit le refus du serveur sous le formulaire', async () => {
    bouton('Approuver').click();
    http.expectOne(urlApi('/api/services-rendus/sr1/corrections/2/decision'))
      .flush({ detail: 'Vous ne tranchez pas votre propre correction.' }, { status: 409, statusText: 'Conflit' });
    await stabiliser();
    expect(racine().querySelector('[role="alert"]')!.textContent).toContain('Vous ne tranchez pas votre propre correction.');
    expect(decisions).toEqual([]);
  });

  it('sans correction, le dit', () => {
    fixture.componentRef.setInput('corrections', []);
    fixture.detectChanges();
    expect(racine().textContent).toContain("Aucune correction n'attend d'approbation.");
  });
});
