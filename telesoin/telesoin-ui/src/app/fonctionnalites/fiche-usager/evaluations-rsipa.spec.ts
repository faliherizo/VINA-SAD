import { provideHttpClient } from '@angular/common/http';
import { HttpTestingController, provideHttpClientTesting } from '@angular/common/http/testing';
import { ComponentFixture, TestBed } from '@angular/core/testing';

import { urlApi } from '../../noyau/configuration';
import { EvaluationsRsipa } from './evaluations-rsipa';
import { EvaluationRsipa, EvaluationsRsipa as VueDesEvaluations } from './service-evaluations-rsipa';

/**
 * Addenda 1, Q13 (ADR-0177) : la carte des évaluations du RSIPA à la fiche — la plus récente d'abord, chacune avec
 * sa provenance; rien ne s'y saisit.
 */
describe('Évaluations du RSIPA à la fiche', () => {
  let http: HttpTestingController;
  const ADRESSE = urlApi('/api/registre-usagers/u-1/evaluations-rsipa');

  function evaluation(identifiant: string, valeurs: Partial<EvaluationRsipa>): EvaluationRsipa {
    return {
      identifiant, evalueeLe: '2026-11-03', profil: 7,
      provenance: { source: 'RSIPA', nomDuFichier: 'export-rsipa.csv', empreinteDuFichier: 'e'.repeat(64), ligne: 2,
        versionDuFormat: 0, importePar: 'agent.accueil', importeLe: '2026-12-01T15:00:00Z' },
      ...valeurs,
    };
  }

  function monter(): ComponentFixture<EvaluationsRsipa> {
    const fixture = TestBed.createComponent(EvaluationsRsipa);
    fixture.componentRef.setInput('usager', 'u-1');
    fixture.detectChanges();
    return fixture;
  }

  async function lu(fixture: ComponentFixture<EvaluationsRsipa>, reponse: VueDesEvaluations | null): Promise<string> {
    const requete = http.expectOne(ADRESSE);
    if (reponse) {
      requete.flush(reponse);
    } else {
      requete.flush('refus', { status: 404, statusText: 'Not Found' });
    }
    await fixture.whenStable();
    fixture.detectChanges();
    return (fixture.nativeElement as HTMLElement).textContent ?? '';
  }

  beforeEach(() => {
    TestBed.configureTestingModule({ providers: [provideHttpClient(), provideHttpClientTesting()] });
    http = TestBed.inject(HttpTestingController);
  });

  afterEach(() => http.verify());

  it('montre chaque évaluation telle que le RSIPA l’a calculée, avec sa provenance', async () => {
    const fixture = monter();
    await lu(fixture, { usager: 'u-1', evaluations: [
      evaluation('e-2', { score: -38.5, type: 'Réévaluation', numero: 'E-77', sommaire: 'Aide au bain' }),
      evaluation('e-1', { evalueeLe: '2025-05-01', profil: 4, score: null,
        provenance: { source: 'RSIPA', nomDuFichier: 'ancien.csv', empreinteDuFichier: 'f', ligne: 9,
          versionDuFormat: 2, importePar: 'agent', importeLe: '2025-06-01T15:00:00Z' } }),
    ] });

    const lignes = [...(fixture.nativeElement as HTMLElement).querySelectorAll('li')].map((li) => li.textContent ?? '');
    expect(lignes.length).toBe(2);
    expect(lignes[0]).toContain('Profil ISO-SMAF 7');
    expect(lignes[0]).toContain('Plus récente');
    expect(lignes[0]).toContain('Réévaluation');
    expect(lignes[0]).toContain('Évaluation no E-77');
    expect(lignes[0]).toContain('Score SMAF : -38,5');
    expect(lignes[0]).toContain('Aide au bain');
    expect(lignes[0]).toContain('Provenance : RSIPA — fichier « export-rsipa.csv », ligne 2, gabarit d’hypothèse du format');
    expect(lignes[0]).toContain('importée par agent.accueil');
    expect(lignes[1]).toContain('Profil ISO-SMAF 4');
    expect(lignes[1]).not.toContain('Plus récente');
    expect(lignes[1]).not.toContain('Score SMAF');
    expect(lignes[1]).toContain('ligne 9, format version 2');
  });

  it('sans évaluation : le dit; rien à saisir', async () => {
    const fixture = monter();
    const texte = await lu(fixture, { usager: 'u-1', evaluations: [] });

    expect(texte).toContain('Aucune évaluation du RSIPA n’est versée au dossier.');
    expect((fixture.nativeElement as HTMLElement).querySelector('button, input, select')).toBeNull();
  });

  it('une lecture refusée se dit, sans rien montrer d’autre', async () => {
    const fixture = monter();
    const texte = await lu(fixture, null);

    expect(texte).toContain('Les évaluations du RSIPA ne peuvent pas être lues pour le moment.');
    expect((fixture.nativeElement as HTMLElement).querySelector('li')).toBeNull();
  });
});
