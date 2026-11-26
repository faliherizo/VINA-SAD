import { provideHttpClient } from '@angular/common/http';
import { HttpTestingController, provideHttpClientTesting } from '@angular/common/http/testing';
import { ComponentFixture, TestBed } from '@angular/core/testing';

import { urlApi } from '../../noyau/configuration';
import { Notifications } from '../../noyau/notifications';
import { PiecesJointes, VuePiece } from './pieces-jointes';

/** Pièces jointes au dossier (critère 3.7, ADR-0061) : liste, dépôt, téléchargement, retrait motivé. */
describe('Pièces jointes au dossier', () => {
  let fixture: ComponentFixture<PiecesJointes>;
  let http: HttpTestingController;
  const adresse = urlApi('/api/dossier-sante/usagers/u-1/pieces-jointes');
  const categories = urlApi('/api/referentiels/categorie-de-piece-jointe');
  const piece: VuePiece = {
    identifiant: 'p-1', categorie: 'c-1', libelleCategorie: 'Document clinique', titre: 'Résumé de sortie',
    nomDuFichier: 'resume.pdf', typeDuContenu: 'application/pdf', taille: 2048, deposeePar: 'inf.tremblay',
    deposeeLe: '2027-03-01T15:00:00Z', analyse: 'SAIN', detailDeLAnalyse: 'ClamAV : aucune menace détectée.', retiree: false, retireePar: null, retireeLe: null, motifRetrait: null,
  };
  const valeurs = [
    { id: 'c-1', code: 'DOCUMENT_CLINIQUE', libelle: 'Document clinique', active: true, parent: null, attributs: { formats: 'DOCUMENTS' } },
    { id: 'c-2', code: 'PHOTO_CLINIQUE', libelle: 'Photo clinique', active: true, parent: null, attributs: { formats: 'PHOTOS' } },
    { id: 'c-3', code: 'ANCIENNE', libelle: 'Ancienne', active: false, parent: null },
  ];

  const racine = (): HTMLElement => fixture.nativeElement as HTMLElement;

  async function stabiliser(): Promise<void> {
    await new Promise((resolution) => setTimeout(resolution, 0));
    fixture.detectChanges();
  }

  function demarrer(peutDeposer: boolean): void {
    TestBed.configureTestingModule({ imports: [PiecesJointes], providers: [provideHttpClient(), provideHttpClientTesting()] });
    http = TestBed.inject(HttpTestingController);
    fixture = TestBed.createComponent(PiecesJointes);
    fixture.componentRef.setInput('usager', 'u-1');
    fixture.componentRef.setInput('peutDeposer', peutDeposer);
    fixture.detectChanges();
  }

  function bouton(texte: string): HTMLButtonElement {
    return Array.from(racine().querySelectorAll<HTMLButtonElement>('button')).find((b) =>
      b.textContent?.trim().startsWith(texte))!;
  }

  afterEach(() => http.verify());

  it('en lecture seule, liste les pièces sans formulaire ni retrait', async () => {
    demarrer(false);
    http.expectOne(adresse).flush([piece, { ...piece, identifiant: 'p-2', taille: 3 * 1024 * 1024 }]);
    await stabiliser();
    expect(racine().querySelectorAll('.piece').length).toBe(2);
    expect(racine().textContent).toContain('2 Ko');
    expect(racine().textContent).toContain('3,0 Mo'); // virgule décimale en français (ADR-0121)
    expect(racine().querySelector('form')).toBeNull();
    expect(bouton('Retirer')).toBeUndefined();
  });

  it('ADR-0094 : chaque pièce dit le verdict de l’antivirus; une pièce non analysée le signale en texte', async () => {
    demarrer(false);
    http.expectOne(adresse).flush([piece, { ...piece, identifiant: 'p-2', analyse: 'NON_ANALYSE',
      detailDeLAnalyse: 'Service antivirus indisponible : Connection refused' }]);
    await stabiliser();
    const pieces = racine().querySelectorAll('.piece');
    expect(pieces[0].textContent).toContain('Antivirus : aucune menace détectée — ClamAV : aucune menace détectée.');
    expect(pieces[0].textContent).not.toContain('Non analysée');
    expect(pieces[1].textContent).toContain('Antivirus : non analysé — Service antivirus indisponible');
    expect(pieces[1].querySelector('.ts-badge')?.textContent).toContain('Non analysée');
  });

  it('un dossier sans pièce le dit', async () => {
    demarrer(false);
    http.expectOne(adresse).flush([]);
    await stabiliser();
    expect(racine().textContent).toContain('Aucune pièce jointe à ce dossier.');
  });

  it('une liste illisible laisse l’attente affichée', async () => {
    demarrer(false);
    http.expectOne(adresse).flush({}, { status: 500, statusText: 'Erreur' });
    await stabiliser();
    expect(racine().textContent).toContain('Chargement des pièces jointes');
  });

  it('dépose avec catégorie, titre et fichier, guide le choix du format, puis relit la liste', async () => {
    demarrer(true);
    const succes = spyOn(TestBed.inject(Notifications), 'succes');
    http.expectOne(adresse).flush([]);
    http.expectOne(categories).flush(valeurs);
    await stabiliser();

    const options = Array.from(racine().querySelectorAll<HTMLOptionElement>('#piece-categorie option')).map((o) => o.textContent?.trim());
    expect(options).toEqual(['Choisir…', 'Document clinique', 'Photo clinique']);
    const fichier = racine().querySelector<HTMLInputElement>('#piece-fichier')!;
    expect(fichier.getAttribute('accept')).toContain('.mp4');
    const soumettre = bouton('Joindre au dossier');
    expect(soumettre.disabled).toBeTrue();

    const select = racine().querySelector<HTMLSelectElement>('#piece-categorie')!;
    select.value = 'c-2';
    select.dispatchEvent(new Event('change'));
    const titre = racine().querySelector<HTMLInputElement>('#piece-titre')!;
    titre.value = 'Plaie au talon';
    titre.dispatchEvent(new Event('input'));
    const contenu = new DataTransfer();
    contenu.items.add(new File([new Uint8Array([0xff, 0xd8, 0xff])], 'plaie.jpg', { type: 'image/jpeg' }));
    fichier.files = contenu.files;
    fichier.dispatchEvent(new Event('change'));
    fixture.detectChanges();
    expect(fichier.getAttribute('accept')).toBe('.jpg,.jpeg,.png');
    expect(soumettre.disabled).toBeFalse();

    racine().querySelector<HTMLFormElement>('form.depot')!.dispatchEvent(new Event('submit'));
    const depot = http.expectOne((r) => r.method === 'POST' && r.url === adresse);
    const corps = depot.request.body as FormData;
    expect(corps.get('categorie')).toBe('c-2');
    expect(corps.get('titre')).toBe('Plaie au talon');
    expect((corps.get('fichier') as File).name).toBe('plaie.jpg');
    depot.flush(piece);
    await stabiliser();
    http.expectOne(adresse).flush([piece]);
    await stabiliser();

    expect(succes).toHaveBeenCalled();
    expect(titre.value).toBe('');
    expect(racine().querySelectorAll('.piece').length).toBe(1);
  });

  it('un dépôt refusé garde la saisie; sans fichier, rien ne part; des catégories illisibles laissent la liste vide', async () => {
    demarrer(true);
    http.expectOne(adresse).flush([]);
    http.expectOne(categories).flush({}, { status: 500, statusText: 'Erreur' });
    await stabiliser();
    expect(racine().querySelectorAll('#piece-categorie option').length).toBe(1);

    const ecran = fixture.componentInstance as unknown as Record<string, (...a: unknown[]) => Promise<void>>;
    await ecran['deposer'].call(fixture.componentInstance);

    const titre = racine().querySelector<HTMLInputElement>('#piece-titre')!;
    titre.value = 'Résumé';
    titre.dispatchEvent(new Event('input'));
    ecran['choisir'].call(fixture.componentInstance, { item: () => new File(['%PDF-'], 'a.pdf') });
    void ecran['deposer'].call(fixture.componentInstance);
    http.expectOne((r) => r.method === 'POST').flush({ title: 'Refus' }, { status: 422, statusText: 'Refus' });
    await stabiliser();
    expect(titre.value).toBe('Résumé');
    ecran['choisir'].call(fixture.componentInstance, null);
  });

  it('télécharge le contenu sans l’afficher, et un refus ne lève pas', async () => {
    demarrer(false);
    http.expectOne(adresse).flush([piece]);
    await stabiliser();
    const clic = spyOn(HTMLAnchorElement.prototype, 'click');

    bouton('Télécharger').click();
    http.expectOne(`${adresse}/p-1/contenu`).flush(new Blob(['%PDF-']));
    await stabiliser();
    expect(clic).toHaveBeenCalled();

    bouton('Télécharger').click();
    http.expectOne(`${adresse}/p-1/contenu`).flush(new Blob(), { status: 410, statusText: 'Détruit' });
    await stabiliser();
    expect(clic).toHaveBeenCalledTimes(1);
  });

  it('retire avec un motif; la pièce reste listée, retirée; annuler ferme le formulaire', async () => {
    demarrer(true);
    const succes = spyOn(TestBed.inject(Notifications), 'succes');
    http.expectOne(adresse).flush([piece]);
    http.expectOne(categories).flush(valeurs);
    await stabiliser();

    bouton('Retirer').click();
    fixture.detectChanges();
    expect(bouton('Retirer la pièce').disabled).toBeTrue();
    bouton('Annuler').click();
    fixture.detectChanges();
    expect(racine().querySelector('#motif-p-1')).toBeNull();

    bouton('Retirer').click();
    fixture.detectChanges();
    const motif = racine().querySelector<HTMLInputElement>('#motif-p-1')!;
    motif.value = 'Mauvais usager';
    motif.dispatchEvent(new Event('input'));
    fixture.detectChanges();
    racine().querySelector<HTMLFormElement>('#retrait-p-1')!.dispatchEvent(new Event('submit'));
    const retrait = http.expectOne(`${adresse}/p-1/retrait`);
    expect(retrait.request.body).toEqual({ motif: 'Mauvais usager' });
    retrait.flush({ ...piece, retiree: true });
    await stabiliser();
    http.expectOne(adresse).flush([{ ...piece, retiree: true, retireePar: 'inf.gagnon', retireeLe: '2027-03-02T15:00:00Z',
      motifRetrait: 'Mauvais usager' }]);
    await stabiliser();

    expect(succes).toHaveBeenCalled();
    expect(racine().textContent).toContain('Retirée par inf.gagnon');
    expect(bouton('Télécharger')).toBeUndefined();

    expect(bouton('Retirer')).toBeUndefined();
  });

  it('un retrait refusé garde le formulaire ouvert', async () => {
    demarrer(true);
    http.expectOne(adresse).flush([piece]);
    http.expectOne(categories).flush(valeurs);
    await stabiliser();
    bouton('Retirer').click();
    fixture.detectChanges();
    const motif = racine().querySelector<HTMLInputElement>('#motif-p-1')!;
    motif.value = 'x';
    motif.dispatchEvent(new Event('input'));
    racine().querySelector<HTMLFormElement>('#retrait-p-1')!.dispatchEvent(new Event('submit'));
    http.expectOne(`${adresse}/p-1/retrait`).flush({}, { status: 422, statusText: 'Refus' });
    await stabiliser();
    expect(racine().querySelector('#motif-p-1')).not.toBeNull();
  });
});
