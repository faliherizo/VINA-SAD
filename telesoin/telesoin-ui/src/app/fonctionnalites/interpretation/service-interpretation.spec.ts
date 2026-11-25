import { provideHttpClient } from '@angular/common/http';
import { HttpTestingController, provideHttpClientTesting } from '@angular/common/http/testing';
import { TestBed } from '@angular/core/testing';

import { urlApi } from '../../noyau/configuration';
import { Synthese } from '../../partage/modeles-sante';
import { ServiceInterpretation } from './service-interpretation';

/** Aide à l'interprétation : le rédacteur indisponible (503) se dit à part; une revue retire la synthèse de la file. */
describe('ServiceInterpretation', () => {
  let http: HttpTestingController;
  let service: ServiceInterpretation;
  const tic = () => new Promise((resolve) => setTimeout(resolve, 0));
  const REFUS = { status: 422, statusText: 'Refusé' };

  beforeEach(() => {
    TestBed.configureTestingModule({ providers: [provideHttpClient(), provideHttpClientTesting()] });
    http = TestBed.inject(HttpTestingController);
    service = TestBed.inject(ServiceInterpretation);
  });

  afterEach(() => http.verify());

  const synthese = (identifiant: string, statut = 'PROPOSEE') => ({ identifiant, statut }) as unknown as Synthese;
  const DECISION = { accorde: true } as never;

  async function chargerSyntheses(...syntheses: Synthese[]): Promise<void> {
    const fin = service.chargerLesSyntheses('u-1');
    http.expectOne(urlApi('/api/usagers/u-1/interpretations')).flush(syntheses);
    await fin;
  }
  async function chargerFile(...syntheses: Synthese[]): Promise<void> {
    const fin = service.chargerLaFile();
    const requete = http.expectOne((r) => r.url === urlApi('/api/interpretations/en-attente'));
    expect(requete.request.params.get('limite')).toBe('20');
    requete.flush(syntheses);
    await fin;
  }

  it('lit une synthèse et la décision de consentement, puis la consigne', async () => {
    const lue = service.chargerUneSynthese('s-1');
    http.expectOne(urlApi('/api/interpretations/s-1')).flush(synthese('s-1'));
    expect((await lue).identifiant).toBe('s-1');

    const adresse = urlApi('/api/usagers/u-1/consentement-aide');
    const decision = service.chargerLaDecision('u-1');
    http.expectOne({ method: 'GET', url: adresse }).flush({ accorde: false });
    await decision;
    expect(service.decision()?.accorde).toBeFalse();

    const consignee = service.consigner('u-1', { accorde: true, autoriseLeRedacteurDistant: false });
    const requete = http.expectOne({ method: 'POST', url: adresse });
    expect(requete.request.body).toEqual({ accorde: true, autoriseLeRedacteurDistant: false });
    requete.flush(DECISION);
    await consignee;
    expect(service.decision()?.accorde).toBeTrue();
  });

  it('une lecture demandée se place en tête', async () => {
    await chargerSyntheses(synthese('s-1'));
    const fin = service.demanderUneLecture('u-1', 14, null);
    expect(service.enRedaction()).toBeTrue();
    const requete = http.expectOne(urlApi('/api/usagers/u-1/interpretation'));
    expect(requete.request.body).toEqual({ joursDeFenetre: 14, motif: null });
    requete.flush(synthese('s-2'));
    await fin;
    expect(service.syntheses().map((s) => s.identifiant)).toEqual(['s-2', 's-1']);
    expect(service.enRedaction()).toBeFalse();
  });

  for (const [corps, attendu] of [[{ detail: 'Le rédacteur redémarre.' }, 'Le rédacteur redémarre.'],
    [null, 'momentanément indisponible']] as const) {
    it(`503 ${corps ? 'avec' : 'sans'} détail : dit l’indisponibilité, remonte l’erreur, et s’efface à la reprise`, async () => {
      const fin = service.demanderUneLecture('u-1', 14, 'm');
      http.expectOne(urlApi('/api/usagers/u-1/interpretation')).flush(corps, { status: 503, statusText: 'x' });
      await expectAsync(fin).toBeRejected();
      expect(service.messageDIndisponibilite()).toContain(attendu);
      expect(service.enRedaction()).toBeFalse();

      const reprise = service.demanderUneLecture('u-1', 14, 'm');
      expect(service.messageDIndisponibilite()).toBeNull();
      http.expectOne(urlApi('/api/usagers/u-1/interpretation')).flush(synthese('s-1'));
      await reprise;
    });
  }

  it('un autre refus n’est pas une indisponibilité', async () => {
    const fin = service.demanderUneLecture('u-1', 14, null);
    http.expectOne(urlApi('/api/usagers/u-1/interpretation')).flush(null, { status: 403, statusText: 'x' });
    await expectAsync(fin).toBeRejected();
    expect(service.messageDIndisponibilite()).toBeNull();
  });

  it('statuer remplace la synthèse et la retire de la file, sans toucher aux autres', async () => {
    await chargerSyntheses(synthese('s-1'), synthese('s-2'));
    await chargerFile(synthese('s-1'), synthese('s-2'));
    const fin = service.statuer('s-1', 'CORRIGEE', 'précisée');
    const requete = http.expectOne(urlApi('/api/interpretations/s-1/revue'));
    expect(requete.request.body).toEqual({ statut: 'CORRIGEE', commentaire: 'précisée' });
    requete.flush(synthese('s-1', 'CORRIGEE'));
    await fin;
    expect(service.syntheses()).toEqual([synthese('s-1', 'CORRIGEE'), synthese('s-2')]);
    expect(service.file()).toEqual([synthese('s-2')]);
  });

  it('retient une suite par son rang', async () => {
    const fin = service.retenirUneSuite('s-1', 2);
    http.expectOne({ method: 'POST', url: urlApi('/api/interpretations/s-1/recommandations/2/retenir') })
      .flush({ tache: 't-1' });
    expect(await fin).toEqual({ tache: 't-1' } as never);
  });

  it('l’usager lit et demande son rapport, puis lit et décide de son consentement', async () => {
    const rapport = urlApi('/api/espace-usager/u-1/rapport-de-sante');
    const consentement = urlApi('/api/espace-usager/u-1/consentement-aide');

    const rapports = service.mesRapports('u-1');
    http.expectOne({ method: 'GET', url: rapport }).flush([]);
    expect(await rapports).toEqual([]);
    const demande = service.demanderMonRapport('u-1');
    http.expectOne({ method: 'POST', url: rapport }).flush({ message: 'Demande reçue' });
    expect((await demande).message).toBe('Demande reçue');

    const lu = service.monConsentement('u-1');
    http.expectOne({ method: 'GET', url: consentement }).flush({ accorde: false });
    expect((await lu).accorde).toBeFalse();
    const decide = service.deciderPourMoi('u-1', { accorde: true, autoriseLeRedacteurDistant: true, note: 'ok' });
    const requete = http.expectOne({ method: 'POST', url: consentement });
    expect(requete.request.body).toEqual({ accorde: true, autoriseLeRedacteurDistant: true, note: 'ok' });
    requete.flush(DECISION);
    expect((await decide).accorde).toBeTrue();
    expect(service.decision()).withContext('la décision de l’usager ne touche pas l’écran clinique').toBeNull();
  });
});
