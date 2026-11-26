import { provideHttpClient } from '@angular/common/http';
import { HttpTestingController, provideHttpClientTesting } from '@angular/common/http/testing';
import { ComponentFixture, TestBed } from '@angular/core/testing';

import { urlApi } from '../../noyau/configuration';
import { IndexPatient } from './index-patient';
import { PersonneDeLIndex } from './service-index-patient';

/** Interroger l'index patient à l'inscription (critère 19.9, ADR-0111) : l'index propose, la personne choisit. */
describe('Index patient', () => {
  let fixture: ComponentFixture<IndexPatient>;
  let http: HttpTestingController;
  let retenues: string[];
  const recherche = urlApi('/api/registre-usagers/index-patient/recherche');
  const retenue = urlApi('/api/registre-usagers/index-patient/retenue');
  const nouvelle: PersonneDeLIndex = { identifiant: 'IPM-1', nam: 'TREL48531216', nom: 'Tremblay', prenom: 'Louise',
    dateDeNaissance: '1948-03-12', telephone: null, issue: 'NOUVEAU', ecarts: [] };

  const racine = (): HTMLElement => fixture.nativeElement as HTMLElement;

  async function stabiliser(): Promise<void> {
    await new Promise((resolution) => setTimeout(resolution, 0));
    fixture.changeDetectorRef.markForCheck();
    fixture.detectChanges();
  }

  async function saisir(id: string, valeur: string): Promise<void> {
    const champ = racine().querySelector<HTMLInputElement>(id)!;
    champ.value = valeur;
    champ.dispatchEvent(new Event('input'));
    await stabiliser();
  }

  function bouton(texte: string): HTMLButtonElement {
    return Array.from(racine().querySelectorAll('button')).find((b) => b.textContent?.trim().startsWith(texte))!;
  }

  async function chercherParNom(): Promise<void> {
    await saisir('#index-nom', ' Tremblay ');
    await saisir('#index-prenom', 'Louise');
    racine().querySelector('form')!.dispatchEvent(new Event('submit'));
    await stabiliser();
  }

  beforeEach(async () => {
    TestBed.configureTestingModule({ imports: [IndexPatient], providers: [provideHttpClient(), provideHttpClientTesting()] });
    http = TestBed.inject(HttpTestingController);
    fixture = TestBed.createComponent(IndexPatient);
    retenues = [];
    fixture.componentInstance.retenue.subscribe((usager) => retenues.push(usager));
    fixture.detectChanges();
    await stabiliser();
  });

  afterEach(() => http.verify());

  it('exige un NAM valide, ou un nom et un prénom', async () => {
    expect(bouton('Interroger').disabled).toBeTrue();
    racine().querySelector('form')!.dispatchEvent(new Event('submit'));
    await saisir('#index-nam', 'ABCD');
    expect(bouton('Interroger').disabled).toBeTrue();
    await saisir('#index-nam', 'TREL48531216');
    expect(bouton('Interroger').disabled).toBeFalse();
    await saisir('#index-naissance', '1948-03-12');
    racine().querySelector('form')!.dispatchEvent(new Event('submit'));
    await stabiliser();
    const requete = http.expectOne(recherche);
    expect(requete.request.body).toEqual({ nam: 'TREL48531216', nom: null, prenom: null, dateDeNaissance: '1948-03-12' });
    requete.flush({ personnes: [], illisibles: 0, limiteAtteinte: false });
    await stabiliser();
    expect(racine().textContent).toContain('ne connaît personne');
  });

  it('montre chaque réponse, ses écarts, et n’offre de retenir que ce qui ne se contredit pas', async () => {
    await chercherParNom();
    http.expectOne(recherche).flush({ personnes: [nouvelle, { ...nouvelle, identifiant: 'IPM-2', issue: 'IDENTIQUE' },
      { ...nouvelle, identifiant: 'IPM-3', issue: 'DIVERGENT', ecarts: [
        { champ: 'prenom', libelle: 'Prénom', dossierClinique: 'Lise', local: null },
        { champ: 'telephone', libelle: 'Téléphone', dossierClinique: null, local: '418' }] },
      { ...nouvelle, identifiant: null, nam: null, dateDeNaissance: null, issue: 'INCOMPLET' }],
    illisibles: 2, limiteAtteinte: true });
    await stabiliser();
    expect(racine().querySelectorAll('li button').length).toBe(2);
    expect(bouton('Rattacher')).toBeDefined();
    const texte = racine().textContent!;
    for (const attendu of ['4 personne(s)', 'Prénom — index : Lise; registre : —', 'Téléphone — index : —; registre : 418',
      '2 réponse(s)', 'limite ses réponses', 'Numéro non communiqué', 'Naissance non communiquée', 'à la main']) {
      expect(texte).toContain(attendu);
    }
  });

  it('inscrit, puis rattache, et dit au registre de se relire', async () => {
    for (const creee of [true, false]) {
      await chercherParNom();
      http.expectOne(recherche).flush({ personnes: [nouvelle], illisibles: 0, limiteAtteinte: false });
      await stabiliser();
      bouton('Inscrire').click();
      const requete = http.expectOne(retenue);
      expect(requete.request.body).toEqual({ identifiant: 'IPM-1' });
      requete.flush({ usager: 'u-1', creee });
      await stabiliser();
      expect(racine().querySelectorAll('li').length).toBe(0);
    }
    expect(retenues).toEqual(['u-1', 'u-1']);
  });

  it('dit pourquoi l’index n’a pas répondu, avec ou sans explication du serveur', async () => {
    await chercherParNom();
    http.expectOne(recherche).flush({ detail: 'L\'index patient ne répond pas.' }, { status: 503, statusText: 'x' });
    await stabiliser();
    expect(racine().querySelector('[role=alert]')!.textContent).toContain('ne répond pas');
    await chercherParNom();
    http.expectOne(recherche).flush(null, { status: 500, statusText: 'x' });
    await stabiliser();
    expect(racine().querySelector('[role=alert]')!.textContent).toContain('n’a pas répondu');
  });
});
