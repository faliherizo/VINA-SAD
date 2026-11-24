import { provideHttpClient } from '@angular/common/http';
import { HttpTestingController, provideHttpClientTesting } from '@angular/common/http/testing';
import { ComponentFixture, TestBed } from '@angular/core/testing';
import { provideRouter } from '@angular/router';

import { urlApi } from '../../noyau/configuration';
import { Notifications } from '../../noyau/notifications';
import { ReconciliationDeSaisie, VueReconciliation } from './reconciliation-de-saisie';

/** Réconciliation d'une saisie de terrain en conflit (critère 6.9, ADR-0084) : lire, appliquer, écarter. */
describe('Réconciliation d’une saisie de terrain', () => {
  let fixture: ComponentFixture<ReconciliationDeSaisie>;
  let http: HttpTestingController;
  const adresse = urlApi('/api/terrain/reconciliations/t-1');
  const conflit: VueReconciliation = {
    tache: 't-1', occurrence: 'o-1', usager: 'u-1', intervenant: 'inf.terrain',
    nature: 'CONFIRMATION_DE_SERVICE', libelleNature: 'Confirmation de service',
    saisieA: '2027-03-01T14:55:00Z', recueA: '2027-03-02T14:00:00Z',
    motifDuConflit: 'Version 0 attendue, 1 trouvée.',
    saisie: [{ libelle: 'Statut', valeur: 'Réalisé' }, { libelle: 'Fin', valeur: '2027-03-01 09:35' }],
    serveur: [{ libelle: 'Statut', valeur: 'Non réalisé' }, { libelle: 'Confirmé par', valeur: 'adm' }],
    versionAttendue: 0, versionActuelle: 1, rejouable: true, decision: null, tacheAchevee: null,
  };

  const racine = (): HTMLElement => fixture.nativeElement as HTMLElement;
  const bouton = (texte: string): HTMLButtonElement =>
    Array.from(racine().querySelectorAll<HTMLButtonElement>('button'))
      .find((un) => un.textContent!.includes(texte))!;

  async function stabiliser(): Promise<void> {
    await new Promise((resolution) => setTimeout(resolution, 0));
    fixture.detectChanges();
  }

  async function ouvrir(vue: VueReconciliation | null = conflit): Promise<void> {
    TestBed.configureTestingModule({
      imports: [ReconciliationDeSaisie],
      providers: [provideHttpClient(), provideHttpClientTesting(), provideRouter([])],
    });
    http = TestBed.inject(HttpTestingController);
    fixture = TestBed.createComponent(ReconciliationDeSaisie);
    fixture.componentRef.setInput('tache', 't-1');
    fixture.detectChanges();
    const lecture = http.expectOne(adresse);
    if (vue) {
      lecture.flush(vue);
    } else {
      lecture.flush({ detail: 'introuvable' }, { status: 404, statusText: 'Not Found' });
    }
    await stabiliser();
  }

  afterEach(() => http.verify());

  it('montre les deux côtés, chacun avec sa version', async () => {
    await ouvrir();
    const texte = racine().textContent!;
    expect(texte).toContain('Confirmation de service en conflit');
    expect(texte).toContain('Version 0 attendue, 1 trouvée.');
    const saisi = racine().querySelector('[aria-labelledby="titre-saisie"]')!.textContent!;
    const serveur = racine().querySelector('[aria-labelledby="titre-serveur"]')!.textContent!;
    expect(saisi).toContain('Réalisé');
    expect(saisi).toContain('Version du service au téléchargement');
    expect(serveur).toContain('Non réalisé');
    expect(serveur).toContain('Version du service maintenant');
    expect(racine().querySelector('a.retour')!.getAttribute('href')).toBe('/taches');
  });

  it('applique sous la version affichée, puis montre la décision', async () => {
    await ouvrir();
    const succes = spyOn(TestBed.inject(Notifications), 'succes');
    bouton('Appliquer la saisie').click();
    const envoi = http.expectOne(`${adresse}/application`);
    expect(envoi.request.body).toEqual({ versionLue: 1 });
    envoi.flush({ ...conflit, tacheAchevee: true, decision: { sens: 'APPLIQUEE', versionDuService: 1, motif: null,
      par: 'pil.a', le: '2027-03-02T15:00:00Z' } });
    await stabiliser();
    expect(succes).toHaveBeenCalledWith('Saisie appliquée au dossier.');
    expect(racine().textContent).toContain('Saisie appliquée sous la version 1 du service, par pil.a');
    expect(bouton('Appliquer la saisie')).toBeUndefined();
  });

  it('un refus (état changé) relit l’écran', async () => {
    await ouvrir();
    bouton('Appliquer la saisie').click();
    http.expectOne(`${adresse}/application`).flush({ detail: 'changé' }, { status: 409, statusText: 'Conflict' });
    await stabiliser();
    http.expectOne(adresse).flush({ ...conflit, versionActuelle: 2 });
    await stabiliser();
    expect(racine().textContent).toContain('l’écran est relu');
    expect(racine().querySelector('[aria-labelledby="titre-serveur"]')!.textContent).toContain('2');
  });

  it('écarte avec un motif, dans le flux; la tâche restée ouverte est dite', async () => {
    await ouvrir();
    const ouvrirLEcart = bouton('Écarter la saisie');
    expect(ouvrirLEcart.getAttribute('aria-expanded')).toBe('false');
    ouvrirLEcart.click();
    fixture.detectChanges();
    expect(ouvrirLEcart.getAttribute('aria-expanded')).toBe('true');
    const ecarter = racine().querySelector<HTMLButtonElement>('#ecart-de-saisie button[type="submit"]')!;
    expect(ecarter.disabled).toBeTrue();
    const motif = racine().querySelector<HTMLTextAreaElement>('#motif-de-l-ecart')!;
    motif.value = '  Visite annulée ';
    motif.dispatchEvent(new Event('input'));
    fixture.detectChanges();
    ecarter.click();
    const envoi = http.expectOne(`${adresse}/ecart`);
    expect(envoi.request.body).toEqual({ motif: 'Visite annulée' });
    envoi.flush({ ...conflit, tacheAchevee: false, decision: { sens: 'ECARTEE', versionDuService: null,
      motif: 'Visite annulée', par: 'pil.a', le: '2027-03-02T15:00:00Z' } });
    await stabiliser();
    expect(racine().textContent).toContain('Saisie écartée par pil.a');
    expect(racine().textContent).toContain('Visite annulée');
    expect(racine().textContent).toContain('La tâche reste ouverte');
  });

  it('une saisie non rejouable ne peut qu’être écartée; une tâche sans conflit le dit', async () => {
    await ouvrir({ ...conflit, rejouable: false, motifDuConflit: null });
    expect(bouton('Appliquer la saisie').disabled).toBeTrue();
    expect(racine().textContent).toContain('forme rejouable');
    expect(racine().textContent).toContain('—');
    TestBed.resetTestingModule();
    await ouvrir(null);
    expect(racine().textContent).toContain('Aucune saisie en conflit');
  });
});
