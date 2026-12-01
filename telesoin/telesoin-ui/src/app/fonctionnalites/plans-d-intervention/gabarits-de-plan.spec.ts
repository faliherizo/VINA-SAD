import { provideHttpClient } from '@angular/common/http';
import { HttpTestingController, TestRequest, provideHttpClientTesting } from '@angular/common/http/testing';
import { ComponentFixture, TestBed } from '@angular/core/testing';

import { urlApi } from '../../noyau/configuration';
import { Notifications } from '../../noyau/notifications';
import { GabaritsDePlan } from './gabarits-de-plan';
import { GabaritDePlan, SectionDuGabarit } from './service-gabarits-de-plan';

/** Administration des gabarits de plan (Devis 4.2, point ambigu 4.2, ADR-0142). */
describe('Gabarits de plan — administration', () => {
  let fixture: ComponentFixture<GabaritsDePlan>;
  let serveur: HttpTestingController;

  /*
   * La lecture d'un fichier par le navigateur est asynchrone, et sa durée dépend de la charge de la machine : un délai
   * fixe rendait l'essai instable. On attend la requête elle-même, au plus deux secondes.
   */
  async function requeteEmise(adresse: string): Promise<TestRequest> {
    for (let essai = 0; essai < 200; essai++) {
      const emises = serveur.match(adresse);
      if (emises.length > 0) {
        return emises[0];
      }
      await new Promise((resolution) => setTimeout(resolution, 10));
    }
    return serveur.expectOne(adresse);
  }
  let notifications: Notifications;
  let ecran: {
    lire(fichiers: FileList | null): Promise<void>;
    importer(): Promise<void>;
    abandonner(): void;
    activer(): Promise<void>;
    suivi(type: string): string;
    natureDeSection(section: SectionDuGabarit): string;
    natureDeChamp(nature: string): string;
    typeChoisi: string;
    versionChoisie: string;
  };
  const gabarits = urlApi('/api/plans-d-intervention/gabarits');
  const pti: GabaritDePlan = {
    code: 'pti-oiiq', version: 1, libelle: 'PTI — structure OIIQ', libelleAnglais: 'TNP', aConfirmer: true,
    source: 'OIIQ — à confirmer par l’organisme', definiPar: 'pil', definiA: '2027-03-01T15:00:00Z',
    sections: [
      { code: 'constats', libelle: 'Constats de l’évaluation', nature: 'REGISTRE', obligatoire: true,
        cloture: 'Résolu / satisfait', champs: [
          { code: 'probleme', libelle: 'Problème ou besoin prioritaire', nature: 'TEXTE', obligatoire: true },
          { code: 'heure', libelle: 'Heure', nature: 'HEURE', obligatoire: false }] },
      { code: 'notes', libelle: 'Notes', nature: 'REGISTRE', obligatoire: false, champs: [
        { code: 'jour', libelle: 'Jour', nature: 'DATE', obligatoire: false }] },
      { code: 'besoins', libelle: 'Besoins', nature: 'ELEMENTS', obligatoire: false, champs: [] }],
  };
  const types = [{ identifiant: 't1', libelle: 'Plan thérapeutique infirmier (PTI)', interdisciplinaire: false,
    intersectoriel: false }, { identifiant: 't2', libelle: 'PSI', interdisciplinaire: true, intersectoriel: true },
  { identifiant: 't3', libelle: 'PII', interdisciplinaire: true, intersectoriel: false }];

  function texte(): string {
    return (fixture.nativeElement as HTMLElement).textContent ?? '';
  }

  async function stabiliser(): Promise<void> {
    await new Promise((resolution) => setTimeout(resolution, 0));
    fixture.detectChanges();
  }

  function fichier(contenu: string): FileList {
    return [new File([contenu], 'pti-oiiq.json', { type: 'application/json' })] as unknown as FileList;
  }

  beforeEach(async () => {
    TestBed.configureTestingModule({ imports: [GabaritsDePlan],
      providers: [provideHttpClient(), provideHttpClientTesting()] });
    serveur = TestBed.inject(HttpTestingController);
    notifications = TestBed.inject(Notifications);
    spyOn(notifications, 'succes');
    fixture = TestBed.createComponent(GabaritsDePlan);
    ecran = fixture.componentInstance as never;
    fixture.detectChanges();
    serveur.expectOne(urlApi('/api/plans-d-intervention/types')).flush(types);
    serveur.expectOne(gabarits).flush({ versions: [pti], activations: [
      { type: 't1', libelleDuType: 'PTI', gabarit: 'pti-oiiq', version: 1, activePar: 'pil', activeA: '2027-03-01' },
      { type: 't3', libelleDuType: 'PII', gabarit: 'ancien', version: 4, activePar: 'pil', activeA: '2027-03-01' },
      { type: 't2', libelleDuType: 'PSI', activePar: 'pil', activeA: '2027-03-01' }] });
    await stabiliser();
  });

  afterEach(() => serveur.verify());

  it('liste les versions, à confirmer, avec leur source, et ce que chaque type suit', () => {
    expect(texte()).toContain('PTI — structure OIIQ — version 1');
    expect(texte()).toContain('À confirmer par l’organisme');
    expect(texte()).toContain('Source : OIIQ');
    expect(ecran.suivi('t1')).toBe('Suit « PTI — structure OIIQ », version 1.');
    expect(ecran.suivi('t2')).toBe('Forme libre : aucun gabarit.');
    expect(ecran.suivi('t3')).toBe('Suit « ancien », version 4.');
    expect(ecran.suivi('t9')).toBe('Forme libre : aucun gabarit.');
    expect(ecran.natureDeChamp('DATE')).toBe('date');
    expect(ecran.natureDeChamp('HEURE')).toBe('heure');
    expect(ecran.natureDeChamp('TEXTE')).toBe('texte');
    expect(ecran.natureDeSection(pti.sections[2])).toContain('Éléments du plan');
    expect(ecran.natureDeSection(pti.sections[1])).toBe('Registre : inscriptions numérotées, datées et paraphées.');
  });

  it('un fichier s’aperçoit sans être enregistré, puis s’importe et la liste se relit', async () => {
    const lecture = ecran.lire(fichier(JSON.stringify({ code: 'pti-oiiq' })));
    const apercu = await requeteEmise(`${gabarits}/apercu`);
    expect(apercu.request.body).toEqual({ code: 'pti-oiiq' });
    apercu.flush({ gabarit: { ...pti, version: 2 }, remplace: 1 });
    await lecture;
    await stabiliser();
    expect(texte()).toContain('Aperçu : PTI — structure OIIQ, version 2');
    expect(texte()).toContain('Cette version suivra la version 1');
    expect(texte()).toContain('Constats de l’évaluation (obligatoire)');
    expect(texte()).toContain('closes par « Résolu / satisfait »');
    expect(texte()).toContain('Problème ou besoin prioritaire — texte, obligatoire');
    expect(texte()).toContain('Heure — heure, facultatif');

    const importation = ecran.importer();
    serveur.expectOne((r) => r.url === gabarits && r.method === 'POST').flush({ ...pti, version: 2 });
    await new Promise((resolution) => setTimeout(resolution, 0));
    serveur.expectOne((r) => r.url === gabarits && r.method === 'GET').flush({ versions: [pti], activations: [] });
    await importation;
    await stabiliser();
    expect(notifications.succes).toHaveBeenCalledWith('« PTI — structure OIIQ », version 2, importé.');
    expect(texte()).not.toContain('Aperçu :');
  });

  it('un fichier illisible, un refus d’aperçu ou d’import se lisent sous le formulaire; rien sans fichier', async () => {
    await ecran.lire(fichier('pas du JSON'));
    await stabiliser();
    expect(texte()).toContain('n’est pas un document JSON lisible');

    await ecran.lire(null);
    await ecran.lire([] as unknown as FileList);

    const refusee = ecran.lire(fichier('{}'));
    (await requeteEmise(`${gabarits}/apercu`)).flush({ detail: 'Le code « X » ne convient pas.' },
      { status: 422, statusText: 'Unprocessable' });
    await refusee;
    await stabiliser();
    expect(texte()).toContain('Le code « X » ne convient pas.');

    const lecture = ecran.lire(fichier('{}'));
    (await requeteEmise(`${gabarits}/apercu`)).flush({ gabarit: { ...pti, aConfirmer: false } });
    await lecture;
    await stabiliser();
    expect(texte()).toContain('Première version de ce gabarit');
    const importation = ecran.importer();
    serveur.expectOne((r) => r.url === gabarits && r.method === 'POST').flush({ detail: 'Une autre version.' },
      { status: 422, statusText: 'Unprocessable' });
    await importation;
    await stabiliser();
    expect(texte()).toContain('Une autre version.');
    ecran.abandonner();
    await stabiliser();
    expect(texte()).not.toContain('Aperçu :');
  });

  it('active une version pour un type, ou le rend à sa forme libre; un refus se lit', async () => {
    await ecran.activer();
    ecran.typeChoisi = 't2';
    ecran.versionChoisie = 'pti-oiiq@1';
    const activation = ecran.activer();
    const envoi = serveur.expectOne(`${gabarits}/activations/t2`);
    expect(envoi.request.body).toEqual({ code: 'pti-oiiq', version: 1 });
    envoi.flush({ type: 't2', libelleDuType: 'PSI', gabarit: 'pti-oiiq', version: 1, activePar: 'pil',
      activeA: '2027-03-02' });
    await activation;
    expect(ecran.suivi('t2')).toBe('Suit « PTI — structure OIIQ », version 1.');
    expect(notifications.succes).toHaveBeenCalledWith('Gabarit de « PSI » enregistré.');

    ecran.versionChoisie = '';
    const retrait = ecran.activer();
    const vide = serveur.expectOne(`${gabarits}/activations/t2`);
    expect(vide.request.body).toEqual({});
    vide.flush({ detail: 'Type désactivé.' }, { status: 422, statusText: 'Unprocessable' });
    await retrait;
    await stabiliser();
    expect(texte()).toContain('Type désactivé.');
  });

  it('une panne à la lecture laisse l’écran vide plutôt qu’en erreur', async () => {
    TestBed.resetTestingModule();
    TestBed.configureTestingModule({ imports: [GabaritsDePlan],
      providers: [provideHttpClient(), provideHttpClientTesting()] });
    serveur = TestBed.inject(HttpTestingController);
    fixture = TestBed.createComponent(GabaritsDePlan);
    fixture.detectChanges();
    serveur.expectOne(urlApi('/api/plans-d-intervention/types')).error(new ProgressEvent('panne'));
    serveur.expectOne(gabarits).error(new ProgressEvent('panne'));
    await stabiliser();
    expect(texte()).toContain('Aucun gabarit importé');
    expect(texte()).toContain('Aucun type de plan actif.');
  });
});
