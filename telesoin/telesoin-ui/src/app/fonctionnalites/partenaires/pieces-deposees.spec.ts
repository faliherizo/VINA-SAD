import { provideHttpClient } from '@angular/common/http';
import { HttpTestingController, provideHttpClientTesting } from '@angular/common/http/testing';
import { ComponentFixture, TestBed } from '@angular/core/testing';

import { urlApi } from '../../noyau/configuration';
import { Notifications } from '../../noyau/notifications';
import { PiecesDeposees, VueDepot, VueDepotsDuMandat } from './pieces-deposees';

/** Pièces déposées par le partenaire (critère 8.4, ADR-0089) : déposées au portail, acceptées ou refusées sur le mandat. */
describe('Pièces déposées par le partenaire', () => {
  let fixture: ComponentFixture<PiecesDeposees>;
  let http: HttpTestingController;
  const portail = urlApi('/api/portail-partenaire/pieces-deposees');
  const deposer = urlApi('/api/portail-partenaire/mandats/m-1/pieces-deposees');
  const duMandat = urlApi('/api/mandats-partenaires/m-1/pieces-deposees');
  const rapport: VueDepot = { identifiant: 'd-1', mandat: 'm-1', titre: 'Rapport de visite', nomDuFichier: 'rapport.pdf',
    typeDuContenu: 'application/pdf', taille: 2048, empreinte: 'a'.repeat(64), analyse: 'NON_ANALYSE',
    detailDeLAnalyse: 'Aucun analyseur antivirus n’est branché', deposePar: 'julie', deposeLe: '2026-11-24T10:00',
    etat: 'EN_QUARANTAINE', motif: null, decidePar: null, decideLe: null };
  const ailleurs: VueDepot = { ...rapport, identifiant: 'd-9', mandat: 'm-9' };
  const categories = [{ identifiant: 'c-1', libelle: 'Document clinique' }];
  const file = (depots: VueDepot[]): VueDepotsDuMandat => ({ mandat: 'm-1', depots, categories });

  const racine = (): HTMLElement => fixture.nativeElement as HTMLElement;

  async function stabiliser(): Promise<void> {
    await new Promise((resolution) => setTimeout(resolution, 0));
    fixture.detectChanges();
  }

  function saisir(id: string, valeur: string, evenement = 'input'): void {
    const champ = racine().querySelector<HTMLInputElement | HTMLSelectElement>(`#${id}`)!;
    champ.value = valeur;
    champ.dispatchEvent(new Event(evenement));
    fixture.detectChanges();
  }

  function choisirLeFichier(fichiers: File[]): void {
    const champ = racine().querySelector<HTMLInputElement>('#depot-fichier-m-1')!;
    const transfert = new DataTransfer();
    fichiers.forEach((fichier) => transfert.items.add(fichier));
    champ.files = transfert.files;
    champ.dispatchEvent(new Event('change'));
    fixture.detectChanges();
  }

  function creer(mode: 'portail' | 'mandat', enCours = true): void {
    TestBed.configureTestingModule({ imports: [PiecesDeposees],
      providers: [provideHttpClient(), provideHttpClientTesting()] });
    http = TestBed.inject(HttpTestingController);
    fixture = TestBed.createComponent(PiecesDeposees);
    fixture.componentRef.setInput('mode', mode);
    fixture.componentRef.setInput('mandat', 'm-1');
    fixture.componentRef.setInput('enCours', enCours);
    fixture.detectChanges();
  }

  afterEach(() => http.verify());

  it('au portail : ne montre que ce mandat, puis dépose un fichier; un refus garde la saisie', async () => {
    creer('portail');
    const succes = spyOn(TestBed.inject(Notifications), 'succes');
    http.expectOne(portail).flush([ailleurs]);
    await stabiliser();
    expect(racine().textContent).toContain('Aucune pièce déposée par le partenaire.');
    const envoyer = racine().querySelector<HTMLButtonElement>('button[type="submit"]')!;
    expect(envoyer.disabled).toBeTrue();
    expect(racine().querySelector('form')!.hasAttribute('novalidate')).toBeTrue();
    saisir('depot-titre-m-1', ' Rapport de visite ');
    choisirLeFichier([new File(['%PDF-1.7'], 'rapport.pdf', { type: 'application/pdf' })]);
    expect(envoyer.disabled).toBeFalse();
    envoyer.click();
    const envoi = http.expectOne(deposer);
    const corps = envoi.request.body as FormData;
    expect(corps.get('titre')).toBe('Rapport de visite');
    expect((corps.get('fichier') as File).name).toBe('rapport.pdf');
    envoi.flush([rapport, ailleurs]);
    await stabiliser();
    expect(succes).toHaveBeenCalledWith('Pièce déposée', jasmine.any(String));
    expect(racine().textContent).toContain('Rapport de visite — rapport.pdf · 2 Ko · déposée le 2026-11-24 (en quarantaine)');
    expect(racine().textContent).toContain('Antivirus : non analysé — Aucun analyseur antivirus n’est branché');
    expect(racine().querySelector('[aria-label^="Accepter"]')).toBeNull();
    expect(racine().querySelector('[aria-label^="Télécharger"]')).toBeNull();

    saisir('depot-titre-m-1', 'Autre');
    choisirLeFichier([new File(['MZ'], 'autre.pdf', { type: 'application/pdf' })]);
    envoyer.click();
    http.expectOne(deposer).flush({}, { status: 422, statusText: 'Refus' });
    await stabiliser();
    expect(racine().querySelector<HTMLInputElement>('#depot-titre-m-1')!.value).toBe('Autre');
  });

  it('au portail : sans fichier rien ne part; mandat terminé, pas de formulaire; sans portail, liste vide', async () => {
    creer('portail');
    http.expectOne(portail).flush([{ ...rapport, etat: 'REFUSEE', motif: 'Illisible', analyse: 'SAIN',
      detailDeLAnalyse: null, taille: 3 * 1024 * 1024 }]);
    await stabiliser();
    expect(racine().textContent).toContain('3,0 Mo'); // virgule décimale en français (ADR-0121)
    expect(racine().textContent).toContain('(refusée : Illisible)');
    expect(racine().textContent).toContain('Antivirus : aucune menace détectée');
    choisirLeFichier([]);
    racine().querySelector('form')!.dispatchEvent(new Event('submit'));
    http.expectNone(deposer);

    TestBed.resetTestingModule();
    creer('portail', false);
    http.expectOne(portail).flush([{ ...rapport, etat: 'ACCEPTEE', analyse: 'MENACE' }]);
    await stabiliser();
    expect(racine().querySelector('form')).toBeNull();
    expect(racine().textContent).toContain('(acceptée et versée au dossier)');
    expect(racine().textContent).toContain('menace détectée');

    TestBed.resetTestingModule();
    creer('portail');
    http.expectOne(portail).flush({}, { status: 403, statusText: 'Refus' });
    await stabiliser();
    expect(racine().textContent).toContain('Aucune pièce déposée par le partenaire.');
  });

  it('sur le mandat : télécharge, puis verse au dossier une pièce non analysée, avertissement à l’appui', async () => {
    creer('mandat');
    const succes = spyOn(TestBed.inject(Notifications), 'succes');
    http.expectOne(duMandat).flush(file([rapport]));
    await stabiliser();
    expect(racine().querySelector('#depot-titre-m-1')).toBeNull();

    const creerUrl = spyOn(URL, 'createObjectURL').and.returnValue('blob:x');
    const revoquer = spyOn(URL, 'revokeObjectURL');
    const clic = spyOn(HTMLAnchorElement.prototype, 'click');
    racine().querySelector<HTMLButtonElement>('[aria-label="Télécharger la pièce déposée Rapport de visite"]')!.click();
    http.expectOne(urlApi('/api/mandats-partenaires/m-1/pieces-deposees/d-1/contenu')).flush(new Blob(['%PDF']));
    await stabiliser();
    expect(creerUrl).toHaveBeenCalled();
    expect(clic).toHaveBeenCalled();
    expect(revoquer).toHaveBeenCalledWith('blob:x');
    racine().querySelector<HTMLButtonElement>('[aria-label^="Télécharger"]')!.click();
    http.expectOne(urlApi('/api/mandats-partenaires/m-1/pieces-deposees/d-1/contenu'))
      .flush(new Blob([]), { status: 500, statusText: 'Altérée' });
    await stabiliser();
    expect(clic).toHaveBeenCalledTimes(1);

    const accepter = racine().querySelector<HTMLButtonElement>('[aria-label="Accepter la pièce déposée Rapport de visite"]')!;
    accepter.click();
    fixture.detectChanges();
    expect(accepter.getAttribute('aria-expanded')).toBe('true');
    expect(racine().textContent).toContain('n\'a pas été analysée par un antivirus');
    expect(racine().querySelector('#depot-categorie-d-1')!.getAttribute('aria-describedby'))
      .toBe('depot-avertissement-d-1');
    const verser = racine().querySelector<HTMLButtonElement>('form button[type="submit"]')!;
    expect(verser.disabled).toBeTrue();
    saisir('depot-categorie-d-1', 'c-1', 'change');
    verser.click();
    const refusee = http.expectOne(urlApi('/api/mandats-partenaires/m-1/pieces-deposees/d-1/acceptation'));
    expect(refusee.request.body).toEqual({ categorie: 'c-1' });
    refusee.flush({}, { status: 422, statusText: 'Format' });
    await stabiliser();
    expect(racine().querySelector('form')).not.toBeNull();
    verser.click();
    http.expectOne(urlApi('/api/mandats-partenaires/m-1/pieces-deposees/d-1/acceptation'))
      .flush({ pieceAuDossier: 'p-1', analyse: 'NON_ANALYSE', file: file([{ ...rapport, etat: 'ACCEPTEE' }]) });
    await stabiliser();
    expect(racine().querySelector('form')).toBeNull();
    expect(racine().textContent).toContain('(acceptée et versée au dossier)');
    expect(racine().querySelector('[aria-label^="Accepter"]')).toBeNull();
    expect(succes).toHaveBeenCalledWith('Pièce versée au dossier', jasmine.any(String));
  });

  it('sur le mandat : refuse avec un motif; un refus du serveur garde le formulaire; rouvrir referme', async () => {
    creer('mandat');
    const succes = spyOn(TestBed.inject(Notifications), 'succes');
    http.expectOne(duMandat).flush(file([{ ...rapport, analyse: 'SAIN', detailDeLAnalyse: null }]));
    await stabiliser();
    const accepter = racine().querySelector<HTMLButtonElement>('[aria-label^="Accepter"]')!;
    accepter.click();
    fixture.detectChanges();
    expect(racine().textContent).not.toContain('n\'a pas été analysée');
    expect(racine().querySelector('#depot-categorie-d-1')!.hasAttribute('aria-describedby')).toBeFalse();
    accepter.click();
    fixture.detectChanges();
    expect(racine().querySelector('form')).toBeNull();

    racine().querySelector<HTMLButtonElement>('[aria-label="Refuser la pièce déposée Rapport de visite"]')!.click();
    fixture.detectChanges();
    const confirmer = racine().querySelector<HTMLButtonElement>('form button[type="submit"]')!;
    expect(confirmer.disabled).toBeTrue();
    saisir('depot-motif-d-1', ' Document illisible ');
    confirmer.click();
    const refus = http.expectOne(urlApi('/api/mandats-partenaires/m-1/pieces-deposees/d-1/refus'));
    expect(refus.request.body).toEqual({ motif: 'Document illisible' });
    refus.flush({}, { status: 409, statusText: 'Déjà décidée' });
    await stabiliser();
    expect(racine().querySelector('form')).not.toBeNull();
    confirmer.click();
    http.expectOne(urlApi('/api/mandats-partenaires/m-1/pieces-deposees/d-1/refus'))
      .flush(file([{ ...rapport, etat: 'REFUSEE', motif: 'Document illisible' }]));
    await stabiliser();
    expect(racine().querySelector('form')).toBeNull();
    expect(racine().textContent).toContain('(refusée : Document illisible)');
    expect(succes).toHaveBeenCalledWith('Pièce refusée', jasmine.any(String));
  });
});
