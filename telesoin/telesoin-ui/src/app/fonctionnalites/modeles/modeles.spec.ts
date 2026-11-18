import { provideHttpClient } from '@angular/common/http';
import { HttpTestingController, provideHttpClientTesting } from '@angular/common/http/testing';
import { ComponentFixture, TestBed } from '@angular/core/testing';

import { urlApi } from '../../noyau/configuration';
import { Notifications } from '../../noyau/notifications';
import { Modeles } from './modeles';

/** Écran des modèles (US-106) : capture, application avec ou sans alignement, rapport. */
describe('Écran des modèles de paramétrage', () => {
  let fixture: ComponentFixture<Modeles>;
  let http: HttpTestingController;
  let ecran: Record<string, (...args: never[]) => unknown>;

  const racine = urlApi('/api/exploitation/modeles-de-parametrage');
  const etablissements = [
    { code: 'SQ-GIM', nom: 'Gaspésie' },
    { code: 'SQ-BSL', nom: 'Bas-Saint-Laurent' },
  ];
  const modele = { code: 'est', libelle: 'Est', valeurs: [{}], roles: [], parametres: [], capturePar: 'e', captureA: '2026-11-17T12:00:00Z' };
  const rapport = {
    modele: 'est',
    aligner: true,
    appliqueA: '2026-11-17T12:00:00Z',
    lignes: [
      { categorie: 'rôle', element: 'A', issue: 'AJOUTE', motif: '' },
      { categorie: 'rôle', element: 'B', issue: 'REFUSE', motif: 'raison' },
    ],
  };

  async function charger(modeles: object[] = [modele]): Promise<void> {
    http.match(racine).forEach((r) => r.flush(modeles));
    http.match(urlApi('/api/exploitation/etablissements')).forEach((r) => r.flush(etablissements));
    await new Promise((resolution) => setTimeout(resolution, 0));
    fixture.detectChanges();
  }

  function texte(): string {
    return (fixture.nativeElement as HTMLElement).textContent ?? '';
  }

  beforeEach(async () => {
    TestBed.configureTestingModule({ imports: [Modeles], providers: [provideHttpClient(), provideHttpClientTesting()] });
    http = TestBed.inject(HttpTestingController);
    fixture = TestBed.createComponent(Modeles);
    ecran = fixture.componentInstance as never;
    fixture.detectChanges();
    await charger();
  });

  afterEach(() => http.verify());

  it('liste les modèles, propose le premier établissement comme source et le second comme cible', () => {
    expect(texte()).toContain('1 valeur(s), 0 rôle(s), 0 paramètre(s), 0 formulaire(s)');
    expect((ecran['source'] as unknown as () => string)()).toBe('SQ-GIM');
    expect((ecran['cible'] as unknown as () => string)()).toBe('SQ-BSL');
  });

  it('capture puis applique avec alignement; le rapport dit chaque issue', async () => {
    const succes = spyOn(TestBed.inject(Notifications), 'succes');
    (ecran['code'] as unknown as { set(v: string): void }).set('est');
    (ecran['libelle'] as unknown as { set(v: string): void }).set('Est');
    const capture = ecran['capturer']() as Promise<void>;
    const envoi = http.expectOne((r) => r.method === 'POST' && r.url === racine);
    expect(envoi.request.body).toEqual({ code: 'est', libelle: 'Est', depuis: 'SQ-GIM' });
    envoi.flush(modele);
    await new Promise((resolution) => setTimeout(resolution, 0));
    await charger();
    await capture;
    expect(succes).toHaveBeenCalledWith('Modèle capturé', '« Est » reprend le paramétrage de SQ-GIM.');

    (ecran['aligner'] as unknown as { set(v: boolean): void }).set(true);
    const application = ecran['appliquer']('est' as never) as Promise<void>;
    const appel = http.expectOne((r) => r.url.endsWith('/SQ-BSL/modeles-de-parametrage/est/application'));
    expect(appel.request.params.get('aligner')).toBe('true');
    appel.flush(rapport);
    await application;
    fixture.detectChanges();
    expect(texte()).toContain('1 ajouté(s), 0 aligné(s), 0 déjà présent(s), 1 refusé(s).');
    expect(texte()).toContain('Refusé');
    expect(texte()).toContain('raison');
  });

  it('un refus ne laisse ni modèle ni rapport fantôme', async () => {
    const capture = ecran['capturer']() as Promise<void>;
    http.expectOne((r) => r.method === 'POST').flush({}, { status: 422, statusText: 'Refus' });
    await capture;
    const application = ecran['appliquer']('est' as never) as Promise<void>;
    http.expectOne((r) => r.url.includes('/application')).flush({}, { status: 404, statusText: 'Inconnu' });
    await application;
    fixture.detectChanges();
    expect(texte()).not.toContain("Rapport d'application");
  });

  it('relit les rapports conservés de l’établissement cible, et en ouvre un', async () => {
    const lecture = ecran['chargerLesRapports']() as Promise<void>;
    http.expectOne(urlApi('/api/exploitation/etablissements/SQ-BSL/modeles-de-parametrage/rapports')).flush([rapport]);
    await lecture;
    fixture.detectChanges();
    expect(texte()).toContain('est —');
    expect(texte()).toContain('(aligné)');
    ((fixture.nativeElement as HTMLElement).querySelector('.lien') as HTMLButtonElement).click();
    fixture.detectChanges();
    expect(texte()).toContain("Rapport d'application — est");

    const vide = ecran['chargerLesRapports']() as Promise<void>;
    http.expectOne((r) => r.url.endsWith('/rapports')).flush('panne', { status: 500, statusText: 'Panne' });
    await vide;
    fixture.detectChanges();
    expect(texte()).toContain('Aucun modèle appliqué à SQ-BSL.');
  });

  it('compte les formulaires et les cycles capturés, et dit que les formulaires arrivent en brouillon', async () => {
    const recharge = ecran['charger']() as Promise<void>;
    await charger([{ ...modele, formulaires: [{}, {}], cycles: [{}] }]);
    await recharge;
    fixture.detectChanges();
    expect(texte()).toContain('2 formulaire(s)');
    expect(texte()).toContain('1 cycle(s) de vie');
    expect(texte()).toContain('brouillon');
  });

  it('une liste indisponible laisse l’écran vide plutôt que cassé', async () => {
    const recharge = ecran['charger']() as Promise<void>;
    http.match(racine).forEach((r) => r.flush('panne', { status: 500, statusText: 'Panne' }));
    http.match(urlApi('/api/exploitation/etablissements')).forEach((r) => r.flush('panne', { status: 500, statusText: 'Panne' }));
    await recharge;
    fixture.detectChanges();
    expect(texte()).toContain('Aucun modèle.');
  });
});
