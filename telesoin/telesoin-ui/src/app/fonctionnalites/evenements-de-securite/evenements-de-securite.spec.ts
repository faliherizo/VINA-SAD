import { provideHttpClient } from '@angular/common/http';
import { HttpTestingController, provideHttpClientTesting } from '@angular/common/http/testing';
import { ComponentFixture, TestBed } from '@angular/core/testing';

import { urlApi } from '../../noyau/configuration';
import { Notifications } from '../../noyau/notifications';
import { EvenementsDeSecurite } from './evenements-de-securite';
import { A_SIGNALER, SIGNALE } from './registre-securite.spec';
import { ExploitationSecurite } from './exploitation-securite';
import { DETECTION } from './registre-securite.spec';

async function stabiliser<T>(fixture: ComponentFixture<T>): Promise<void> {
  await new Promise((resolution) => setTimeout(resolution, 0));
  fixture.detectChanges();
  await fixture.whenStable();
}

/** Événements de sécurité côté établissement (FONC-S08) : lecture et observation, rien d'autre. */
describe('Événements de sécurité — établissement', () => {
  let fixture: ComponentFixture<EvenementsDeSecurite>;
  let http: HttpTestingController;
  let ecran: Record<string, (...args: never[]) => unknown>;
  const registre = urlApi('/api/evenements-de-securite');

  beforeEach(async () => {
    TestBed.configureTestingModule({ imports: [EvenementsDeSecurite], providers: [provideHttpClient(), provideHttpClientTesting()] });
    http = TestBed.inject(HttpTestingController);
    fixture = TestBed.createComponent(EvenementsDeSecurite);
    ecran = fixture.componentInstance as never;
    fixture.detectChanges();
    await fixture.whenStable();
  });

  afterEach(() => http.verify());

  it('affiche les événements de l’établissement et y ajoute une observation', async () => {
    const succes = spyOn(TestBed.inject(Notifications), 'succes');
    http.expectOne(registre).flush([SIGNALE]);
    await stabiliser(fixture);
    const page = fixture.nativeElement as HTMLElement;
    expect(page.textContent).toContain('Courriel mal adressé');
    page.querySelector<HTMLButtonElement>('ts-registre-securite button')!.click();
    fixture.detectChanges();
    expect(ecran['aObserver']()).toEqual(SIGNALE);

    const envoi = ecran['observer'](SIGNALE as never, { texte: ' Qui a été avisé ? ' } as never) as Promise<void>;
    const requete = http.expectOne(urlApi('/api/evenements-de-securite/e2/observations'));
    expect(requete.request.body).toEqual({ texte: 'Qui a été avisé ?' });
    requete.flush(SIGNALE);
    await new Promise((resolution) => setTimeout(resolution, 0));
    http.expectOne(registre).flush([SIGNALE]);
    await envoi;
    expect(succes).toHaveBeenCalledWith('Observation ajoutée', 'Courriel mal adressé.');
    expect(ecran['aObserver']()).toBeNull();
  });

  it('garde la saisie ouverte sur un refus, et dit un registre indisponible', async () => {
    http.expectOne(registre).flush('panne', { status: 503, statusText: 'Panne' });
    await stabiliser(fixture);
    expect((fixture.nativeElement as HTMLElement).textContent).toContain('Le registre est indisponible pour le moment.');

    ecran['choisir']({ evenement: A_SIGNALER, action: 'observation' } as never);
    const refus = ecran['observer'](A_SIGNALER as never, {} as never) as Promise<void>;
    http.expectOne(urlApi('/api/evenements-de-securite/e1/observations')).flush({}, { status: 422, statusText: 'Refus' });
    await refus;
    expect(ecran['aObserver']()).toEqual(A_SIGNALER);
  });
});

/** Événements de sécurité côté exploitation (FONC-S08) : détections, ouverture, signalement, qualification. */
describe('Événements de sécurité — exploitation', () => {
  let fixture: ComponentFixture<ExploitationSecurite>;
  let http: HttpTestingController;
  let ecran: Record<string, (...args: never[]) => unknown>;
  const registre = urlApi('/api/exploitation/evenements-de-securite');
  const detections = urlApi('/api/exploitation/detections-de-securite');
  const racineGim = urlApi('/api/exploitation/etablissements/SQ-GIM/evenements-de-securite');

  async function relire(): Promise<void> {
    await new Promise((resolution) => setTimeout(resolution, 0));
    http.expectOne(registre).flush([A_SIGNALER, SIGNALE]);
    http.expectOne(detections).flush([DETECTION]);
    await stabiliser(fixture);
  }

  beforeEach(async () => {
    TestBed.configureTestingModule({ imports: [ExploitationSecurite], providers: [provideHttpClient(), provideHttpClientTesting()] });
    http = TestBed.inject(HttpTestingController);
    fixture = TestBed.createComponent(ExploitationSecurite);
    ecran = fixture.componentInstance as never;
    fixture.detectChanges();
    await fixture.whenStable();
    http.expectOne(urlApi('/api/exploitation/etablissements')).flush([{ code: 'SQ-GIM', nom: 'Gaspésie' }]);
    await relire();
  });

  afterEach(() => http.verify());

  it('compte les événements non signalés et liste les détections à qualifier', () => {
    const texte = (fixture.nativeElement as HTMLElement).textContent ?? '';
    expect(texte).toContain('1 événement(s) non signalé(s) à l’organisme.');
    expect(texte).toContain('Refus d’accès répétés — curieux');
    expect(texte).toContain('Détections à qualifier (1)');
  });

  it('lance la détection et rend les détections à qualifier', async () => {
    const succes = spyOn(TestBed.inject(Notifications), 'succes');
    const passage = ecran['lancer']() as Promise<void>;
    http.expectOne(urlApi('/api/exploitation/detections-de-securite/passage')).flush({ proposees: 2, aQualifier: [] });
    await passage;
    expect(succes).toHaveBeenCalledWith('Détection lancée', '2 nouvelle(s) détection(s) proposée(s).');
    expect(ecran['detections']()).toEqual([]);

    const refus = ecran['lancer']() as Promise<void>;
    http.expectOne(urlApi('/api/exploitation/detections-de-securite/passage')).flush({}, { status: 403, statusText: 'Refus' });
    await refus;
  });

  it('ouvre un événement pour un établissement, prise de connaissance comprise', async () => {
    const succes = spyOn(TestBed.inject(Notifications), 'succes');
    (fixture.nativeElement as HTMLElement).querySelectorAll<HTMLButtonElement>('.entete button')[1].click();
    fixture.detectChanges();
    expect(ecran['ouverture']()).toBeTrue();
    expect((ecran['champsDOuverture']() as { defaut?: string }[])[0].defaut).toBe('SQ-GIM');

    const envoi = ecran['ouvrir']({ etablissement: 'SQ-GIM', titre: 'Fuite', priseDeConnaissance: '' } as never) as Promise<void>;
    const requete = http.expectOne(racineGim);
    expect(requete.request.body).toEqual({ titre: 'Fuite', priseDeConnaissance: null });
    requete.flush(A_SIGNALER);
    await relire();
    await envoi;
    expect(succes).toHaveBeenCalledWith('Événement ouvert', 'Ouvert au registre de SQ-GIM : à signaler sans délai.');
    expect(ecran['ouverture']()).toBeFalse();
  });

  it('signale un événement depuis le registre, et garde la saisie sur un refus', async () => {
    const succes = spyOn(TestBed.inject(Notifications), 'succes');
    (fixture.nativeElement as HTMLElement).querySelector<HTMLButtonElement>('ts-registre-securite button')!.click();
    fixture.detectChanges();
    const ouverte = ecran['saisie']() as { saisie: { chemin: string } };
    expect(ouverte.saisie.chemin).toBe('signalement');

    const refus = ecran['inscrire'](ouverte as never, {} as never) as Promise<void>;
    http.expectOne(`${racineGim}/e1/signalement`).flush({}, { status: 422, statusText: 'Refus' });
    await refus;
    expect(ecran['saisie']()).not.toBeNull();

    const envoi = ecran['inscrire'](ouverte as never, { circonstances: 'Refus', personnes: '1', personnesAuQuebec: '1' } as never) as Promise<void>;
    const requete = http.expectOne(`${racineGim}/e1/signalement`);
    expect(requete.request.body).toEqual(jasmine.objectContaining({ circonstances: 'Refus', personnes: 1 }));
    requete.flush(SIGNALE);
    await relire();
    await envoi;
    expect(succes).toHaveBeenCalledWith('Événement signalé', 'Refus répétés d’un compte (SQ-GIM).');
    expect(ecran['saisie']()).toBeNull();
  });

  it('qualifie une détection : ouverte avec intitulé, ou écartée', async () => {
    const succes = spyOn(TestBed.inject(Notifications), 'succes');
    (fixture.nativeElement as HTMLElement).querySelector<HTMLButtonElement>('.detection button')!.click();
    fixture.detectChanges();
    expect(ecran['aQualifier']()).toEqual(DETECTION);
    const url = urlApi('/api/exploitation/etablissements/SQ-GIM/detections-de-securite/d1/qualification');

    const ouverture = ecran['qualifier'](DETECTION as never, { decision: 'OUVERTE', motif: 'Accès répétés', titre: 'Refus' } as never) as Promise<void>;
    const requete = http.expectOne(url);
    expect(requete.request.body).toEqual({ decision: 'OUVERTE', motif: 'Accès répétés', titre: 'Refus' });
    requete.flush({ ...DETECTION, decision: 'OUVERTE' });
    await relire();
    await ouverture;
    expect(succes).toHaveBeenCalledWith('Détection ouverte en événement', 'Refus d’accès répétés — curieux.');

    const ecart = ecran['qualifier'](DETECTION as never, { decision: 'ECARTEE', motif: 'Formation' } as never) as Promise<void>;
    http.expectOne(url).flush({ ...DETECTION, decision: 'ECARTEE' });
    await relire();
    await ecart;
    expect(succes).toHaveBeenCalledWith('Détection écartée', 'Refus d’accès répétés — curieux.');
  });

  it('dit un registre vide si la lecture échoue, et une liste d’établissements vide si elle échoue', async () => {
    const relecture = ecran['charger']() as Promise<void>;
    http.expectOne(registre).flush('panne', { status: 503, statusText: 'Panne' });
    http.match(detections).forEach((requete) => requete.flush([]));
    await relecture;
    expect(ecran['evenements']()).toEqual([]);

    const etablissements = ecran['chargerLesEtablissements']() as Promise<void>;
    http.expectOne(urlApi('/api/exploitation/etablissements')).flush('panne', { status: 503, statusText: 'Panne' });
    await etablissements;
    expect((ecran['champsDOuverture']() as { defaut?: string }[])[0].defaut).toBe('');
  });
});
