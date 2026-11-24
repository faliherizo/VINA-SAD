import { provideHttpClient } from '@angular/common/http';
import { HttpTestingController, provideHttpClientTesting } from '@angular/common/http/testing';
import { ComponentFixture, TestBed } from '@angular/core/testing';

import { urlApi } from '../noyau/configuration';
import { ContexteUtilisateur, Role } from '../noyau/contexte-utilisateur';
import { ModulesOfferts } from '../noyau/modules-offerts';
import { VueNote } from './service-dossier-clinique';
import { SuiviClinique } from './suivi-clinique';

/**
 * Notes d'intervention au dossier (Devis 4.1, 4.6, 4.7; ADR-0039) : seuls les types permis sont proposés,
 * une note tardive le dit en mots, un addenda se lit sous la note et s'ajoute sans la rectifier, et le
 * motif d'une rectification suit la règle du type.
 */
describe('Suivi clinique — notes d’intervention', () => {
  const USAGER = 'u-1';
  const NOTES = urlApi(`/api/interventions/usagers/${USAGER}`);
  const TYPES = urlApi('/api/interventions/types-permis');
  const BROUILLONS = urlApi(`/api/interventions/usagers/${USAGER}/brouillons`);
  const GABARITS = urlApi(`/api/interventions/usagers/${USAGER}/gabarits`);
  const CONTEXTES = urlApi('/api/referentiels/contexte-d-intervention');
  const SERVICES = urlApi('/api/referentiels/service-offert');
  const note: VueNote = {
    identifiant: 'n-1', type: 't-1', libelleType: 'Appel téléphonique', resume: 'Appel de suivi', dureeMinutes: 15,
    alerteLiee: null, noteRectifiee: null, motifRectification: null, auteur: 'inf.tremblay',
    realiseeA: '2026-11-15T14:00:00Z', consigneeA: '2026-11-17T14:00:00Z', tardive: true,
    delaiDeConsignationMinutes: 2880, motifDeCorrectionExige: false,
    addenda: [{ identifiant: 'a-1', texte: 'Résultat reçu : normal.', auteur: 'inf.lavoie',
      consigneA: '2026-11-17T15:00:00Z' }],
  };

  let fixture: ComponentFixture<SuiviClinique>;
  let http: HttpTestingController;
  const racine = (): HTMLElement => fixture.nativeElement as HTMLElement;

  async function stabiliser(): Promise<void> {
    for (let tour = 0; tour < 3; tour++) {
      await fixture.whenStable();
      await new Promise((resolve) => setTimeout(resolve, 0));
      fixture.detectChanges();
    }
  }

  async function demarrer(roles: Role[], notes: VueNote[], types = [
    { identifiant: 't-1', code: 'APPEL', libelle: 'Appel téléphonique', motifDeCorrectionExige: false },
    { identifiant: 't-2', code: 'VISITE', libelle: 'Visite à domicile', motifDeCorrectionExige: true },
  ]): Promise<void> {
    TestBed.inject(ContexteUtilisateur).definir({ identifiant: 'inf.tremblay', nomAffichage: 'Julie',
      etablissement: 'SQ-CN', nomEtablissement: 'CN', roles });
    fixture = TestBed.createComponent(SuiviClinique);
    fixture.componentRef.setInput('identifiantUsager', USAGER);
    fixture.componentRef.setInput('vueProfessionnelle', true);
    fixture.detectChanges();
    await stabiliser();
    http.expectOne((requete) => requete.url === NOTES).flush({ elements: notes, numeroPage: 0, taillePage: 25,
      total: notes.length });
    if (roles.includes('ROLE_TS_INTERVENANT')) {
      http.expectOne(TYPES).flush(types);
      // La rédaction progressive (ADR-0057) : mes brouillons, gabarits proposés, contextes d'intervention, et les
      // services offerts au titre desquels la note se consigne (critère 3.6).
      http.expectOne(BROUILLONS).flush([]);
      http.expectOne((requete) => requete.url === GABARITS).flush([]);
      http.expectOne(CONTEXTES).flush([]);
      http.expectOne(SERVICES).flush([]);
    }
    await stabiliser();
  }

  function bouton(texte: string): HTMLButtonElement {
    return Array.from(document.querySelectorAll<HTMLButtonElement>('button')).find(
      (candidat) => candidat.textContent?.includes(texte))!;
  }

  function saisir(selecteur: string, valeur: string): void {
    const zone = document.querySelector<HTMLTextAreaElement>(selecteur)!;
    zone.value = valeur;
    zone.dispatchEvent(new Event('input'));
    fixture.detectChanges();
  }

  beforeEach(() => {
    TestBed.configureTestingModule({
      imports: [SuiviClinique],
      providers: [
        provideHttpClient(),
        provideHttpClientTesting(),
        { provide: ModulesOfferts, useValue: { charger: () => Promise.resolve(), aMontrer: () => false } },
      ],
    });
    http = TestBed.inject(HttpTestingController);
  });

  afterEach(() => http.verify());

  it('propose les seuls types permis à la rédaction, qui s’inscrit par un geste explicite', async () => {
    await demarrer(['ROLE_TS_INTERVENANT'], []);

    const options = racine().querySelectorAll<HTMLOptionElement>('#type-de-note option');
    expect(Array.from(options).map((option) => option.textContent?.trim())).toEqual(['Appel téléphonique',
      'Visite à domicile']);
    expect(racine().textContent).toContain('Seuls les types de note que votre champ d’exercice permet');

    expect(bouton('Inscrire la note')).toBeTruthy();
    expect(bouton('Consigner')).toBeUndefined();
  });

  it('dit qu’aucun type n’est permis quand la liste est vide', async () => {
    await demarrer(['ROLE_TS_INTERVENANT'], [], []);
    expect(racine().textContent).toContain('Aucun type de note ne vous est permis');
  });

  it('signale la note tardive en mots, avec son délai, et montre l’addenda sous la note', async () => {
    await demarrer(['ROLE_TS_INTERVENANT'], [note, { ...note, identifiant: 'n-2', delaiDeConsignationMinutes: 90,
      addenda: [], service: { identifiant: 's-1', libelle: 'Soins infirmiers' } },
    { ...note, identifiant: 'n-3', delaiDeConsignationMinutes: 30, addenda: [] }]);

    const notes = racine().querySelectorAll('.notes > li');
    // Critère 3.6 : le service de la note, quand il a été précisé, se lit avec elle.
    expect(notes[1].querySelector('.note__meta')!.textContent).toContain('Soins infirmiers');
    expect(notes[0].querySelector('.note__meta')!.textContent).not.toContain('Soins infirmiers');
    expect(notes[0].textContent).toContain('Note tardive');
    expect(notes[0].textContent).toContain('2 jours après');
    expect(notes[1].textContent).toContain('1 h après');
    expect(notes[2].textContent).toContain('30 min après');
    expect(notes[0].querySelector('.addenda')!.textContent).toContain('Résultat reçu : normal.');
    expect(notes[0].querySelector('.addenda')!.textContent).toContain('inf.lavoie');
  });

  it('ouvre le panneau de signature d’une note, puis celui de son addenda (critère 4.8)', async () => {
    await demarrer(['ROLE_TS_INTERVENANT'], [note]);
    const signatures = Array.from(racine().querySelectorAll<HTMLButtonElement>('button'))
      .filter((b) => b.textContent?.trim() === 'Signature');
    expect(signatures.length).withContext('celui de l’addenda, puis celui de la note').toBe(2);

    signatures[1].click();
    fixture.detectChanges();
    expect(signatures[1].getAttribute('aria-expanded')).toBe('true');
    http.expectOne(urlApi(`/api/signatures/usagers/${USAGER}/documents/note-d-intervention/n-1`))
      .flush({}, { status: 404, statusText: 'Introuvable' });
    await stabiliser();

    signatures[0].click();
    fixture.detectChanges();
    expect(signatures[1].getAttribute('aria-expanded')).toBe('false');
    http.expectOne(urlApi(`/api/signatures/usagers/${USAGER}/documents/addenda-de-note/n-1-a-a-1`))
      .flush({}, { status: 404, statusText: 'Introuvable' });
    await stabiliser();

    signatures[0].click();
    fixture.detectChanges();
    expect(racine().querySelector('ts-panneau-de-signature')).toBeNull();
  });

  it('ajoute un addenda par un dialogue; un texte vide ne part pas', async () => {
    await demarrer(['ROLE_TS_INTERVENANT'], [note]);

    bouton('Ajouter un addenda').click();
    fixture.detectChanges();
    expect(document.querySelector('#texte-addenda')).not.toBeNull();
    expect(bouton('Ajouter l’addenda').disabled).toBeTrue();

    saisir('#texte-addenda', 'Fille rappelée');
    bouton('Ajouter l’addenda').click();
    const envoi = http.expectOne(urlApi('/api/interventions/n-1/addenda'));
    expect(envoi.request.body).toEqual({ texte: 'Fille rappelée' });
    envoi.flush({});
    await stabiliser();
    http.expectOne((requete) => requete.url === NOTES).flush({ elements: [note], numeroPage: 0, taillePage: 25,
      total: 1 });
    await stabiliser();
    expect(document.querySelector('#texte-addenda')).toBeNull();
  });

  it('rectifie sans motif quand la règle du type le rend facultatif', async () => {
    await demarrer(['ROLE_TS_INTERVENANT'], [note]);

    bouton('Rectifier').click();
    fixture.detectChanges();
    expect(document.body.textContent).toContain('Motif de la rectification (facultatif)');
    expect(document.querySelector('#motif-rectification')!.hasAttribute('required')).toBeFalse();

    saisir('#texte-rectifie', 'Appel de suivi : dyspnée');
    const valider = Array.from(document.querySelectorAll<HTMLButtonElement>('.rectification button')).find(
      (candidat) => candidat.textContent?.trim() === 'Rectifier')!;
    expect(valider.disabled).toBeFalse();
    valider.click();
    const envoi = http.expectOne(urlApi('/api/interventions/n-1/rectification'));
    expect(envoi.request.body).toEqual({ resume: 'Appel de suivi : dyspnée', motif: null });
    envoi.flush({});
    await stabiliser();
    http.expectOne((requete) => requete.url === NOTES).flush({ elements: [note], numeroPage: 0, taillePage: 25,
      total: 1 });
    await stabiliser();
  });

  it('exige le motif quand la règle du type l’exige; fermer les dialogues ne consigne rien', async () => {
    await demarrer(['ROLE_TS_INTERVENANT'], [{ ...note, motifDeCorrectionExige: true }]);

    bouton('Rectifier').click();
    fixture.detectChanges();
    expect(document.body.textContent).toContain('Motif de la rectification (obligatoire)');
    saisir('#texte-rectifie', 'Appel de suivi : dyspnée');
    const valider = Array.from(document.querySelectorAll<HTMLButtonElement>('.rectification button')).find(
      (candidat) => candidat.textContent?.trim() === 'Rectifier')!;
    expect(valider.disabled).toBeTrue();
    document.querySelector<HTMLButtonElement>('ts-dialogue button[aria-label]')?.click();
    fixture.detectChanges();
  });

  it('ne demande pas les types permis à qui ne peut pas consigner', async () => {
    await demarrer(['ROLE_TS_PILOTAGE'], [note]);
    expect(racine().textContent).toContain('Votre habilitation vous permet de lire ces interventions');
    expect(racine().querySelector('.note__actions')).toBeNull();
  });
});
