import { provideHttpClient } from '@angular/common/http';
import { HttpTestingController, TestRequest, provideHttpClientTesting } from '@angular/common/http/testing';
import { ComponentFixture, TestBed } from '@angular/core/testing';

import { urlApi } from '../noyau/configuration';
import { SaisiesProtegees } from '../noyau/saisies-protegees';
import { DELAI_DE_SAUVEGARDE_DE_NOTE_MS, RedactionDeNote } from './redaction-de-note';
import { VueBrouillonDeNote, VueGabaritDeNote } from './service-redaction-de-note';

/**
 * Rédaction progressive d'une note (Devis 4.5, 4.9; ADR-0057) : sauvegarde automatique, à la sortie d'un
 * champ et sur demande, reprise d'un brouillon, gabarit ciblé, inscription explicite, suppression, et
 * dialogue avant de quitter une saisie non enregistrée.
 */
describe('Rédaction progressive d’une note', () => {
  const USAGER = 'u-1';
  const BROUILLONS = urlApi(`/api/interventions/usagers/${USAGER}/brouillons`);
  const GABARITS = urlApi(`/api/interventions/usagers/${USAGER}/gabarits`);
  const CONTEXTES = urlApi('/api/referentiels/contexte-d-intervention');
  const SERVICES = urlApi('/api/referentiels/service-offert');
  const TYPES = [
    { identifiant: 't-1', code: 'APPEL', libelle: 'Appel téléphonique', motifDeCorrectionExige: false },
    { identifiant: 't-2', code: 'VISITE', libelle: 'Visite à domicile', motifDeCorrectionExige: true },
  ];
  const brouillon = (champs: Partial<VueBrouillonDeNote> = {}): VueBrouillonDeNote => ({
    identifiant: 'b-1', gabarit: null, type: 't-1', texte: '', dureeMinutes: null, realiseeA: null,
    statut: 'EN_COURS', ouvertA: '2026-11-21T14:00:00Z', modifieA: '2026-11-21T14:05:00Z', note: null, service: null,
    ...champs,
  });
  const gabarit: VueGabaritDeNote = {
    code: 'VISITE', version: 1, libelle: 'Visite à domicile', type: 't-2', texte: 'Constat :',
    applicabilite: { professions: [], roles: [], services: [], programmes: [], territoires: [], contextes: [] },
    actif: true, definiPar: 'pilote', definiA: '2026-11-21T08:00:00Z',
  };

  let fixture: ComponentFixture<RedactionDeNote>;
  let http: HttpTestingController;
  const racine = (): HTMLElement => fixture.nativeElement as HTMLElement;

  async function stabiliser(): Promise<void> {
    for (let tour = 0; tour < 4; tour++) {
      await fixture.whenStable();
      await new Promise((resolve) => setTimeout(resolve, 0));
      fixture.detectChanges();
    }
  }

  async function demarrer(brouillons: VueBrouillonDeNote[] = [], gabarits: VueGabaritDeNote[] = [gabarit]):
    Promise<void> {
    fixture = TestBed.createComponent(RedactionDeNote);
    fixture.componentRef.setInput('usager', USAGER);
    fixture.componentRef.setInput('typesPermis', TYPES);
    fixture.detectChanges();
    await stabiliser();
    http.expectOne(CONTEXTES).flush([{ id: 'c-1', code: 'DOMICILE', libelle: 'Visite à domicile', active: true },
      { id: 'c-2', code: 'ANCIEN', libelle: 'Ancien', active: false }]);
    http.expectOne(SERVICES).flush([{ id: 's-1', code: 'SOINS', libelle: 'Soins infirmiers', active: true },
      { id: 's-2', code: 'FERME', libelle: 'Service fermé', active: false }]);
    http.expectOne(BROUILLONS).flush(brouillons);
    http.expectOne((requete) => requete.url === GABARITS).flush(gabarits);
    await stabiliser();
  }

  function bouton(texte: string): HTMLButtonElement | undefined {
    return Array.from(document.querySelectorAll<HTMLButtonElement>('button')).find(
      (candidat) => candidat.textContent?.trim() === texte);
  }

  function saisir(selecteur: string, valeur: string, evenement = 'input'): void {
    const champ = racine().querySelector<HTMLInputElement | HTMLTextAreaElement | HTMLSelectElement>(selecteur)!;
    champ.value = valeur;
    champ.dispatchEvent(new Event(evenement));
    fixture.detectChanges();
  }

  function etat(): string {
    return racine().querySelector('.etat')!.textContent!.trim();
  }

  /** Ouverture puis enregistrement : la première sauvegarde ouvre le brouillon au serveur. */
  async function repondreALaPremiereSauvegarde(contenu: Partial<VueBrouillonDeNote> = {}): Promise<TestRequest> {
    await stabiliser();
    const ouverture = http.expectOne((requete) => requete.url === BROUILLONS && requete.method === 'POST');
    ouverture.flush(brouillon());
    await stabiliser();
    const ecriture = http.expectOne(`${BROUILLONS}/b-1`);
    expect(ecriture.request.method).toBe('PUT');
    ecriture.flush(brouillon(contenu));
    await stabiliser();
    http.expectOne((requete) => requete.url === BROUILLONS && requete.method === 'GET').flush([brouillon(contenu)]);
    await stabiliser();
    return ecriture;
  }

  beforeEach(() => {
    TestBed.configureTestingModule({
      imports: [RedactionDeNote],
      providers: [provideHttpClient(), provideHttpClientTesting()],
    });
    http = TestBed.inject(HttpTestingController);
  });

  afterEach(() => http.verify());

  it('choisit le premier type permis, n’offre que les contextes actifs, et dit qu’aucun brouillon n’existe', async () => {
    await demarrer();

    expect(racine().querySelector<HTMLSelectElement>('#type-de-note')!.value).toBe('t-1');
    expect(racine().querySelectorAll('#contexte-de-note option').length).toBe(2);
    expect(racine().textContent).not.toContain('Mes brouillons');
    expect(racine().textContent).toContain('Gabarits proposés selon votre profession');
    expect(bouton('Inscrire la note')!.disabled).toBeTrue();
    expect(bouton('Enregistrer le brouillon')!.disabled).toBeTrue();
  });

  it('enregistre automatiquement après un silence de frappe, en ouvrant d’abord le brouillon', async () => {
    await demarrer();

    saisir('#texte-de-note', 'Usager vu');
    expect(etat()).toBe('Modifications non enregistrées…');
    expect(TestBed.inject(SaisiesProtegees)['resteAEnregistrer']()).toBeTrue();
    await new Promise((resolve) => setTimeout(resolve, DELAI_DE_SAUVEGARDE_DE_NOTE_MS + 50));
    const ecriture = await repondreALaPremiereSauvegarde({ texte: 'Usager vu', dureeMinutes: 10 });

    expect(ecriture.request.body).toEqual({ type: 't-1', texte: 'Usager vu', dureeMinutes: 10, service: null });
    expect(etat()).toContain('Brouillon enregistré à');
    expect(racine().textContent).toContain('Mes brouillons');
    expect(TestBed.inject(SaisiesProtegees)['resteAEnregistrer']()).toBeFalse();
  });

  it('enregistre à la sortie d’un champ; une durée hors bornes part vide; un échec garde le texte', async () => {
    await demarrer();

    saisir('#duree-de-note', '999');
    saisir('#type-de-note', 't-2', 'change');
    saisir('#texte-de-note', 'Visite', 'input');
    racine().querySelector('#texte-de-note')!.dispatchEvent(new Event('blur'));
    await stabiliser();
    http.expectOne((requete) => requete.url === BROUILLONS && requete.method === 'POST')
      .flush(null, { status: 422, statusText: 'Refus' });
    await stabiliser();

    expect(etat()).toContain('n’a pas pu être enregistré');
    expect(racine().querySelector<HTMLTextAreaElement>('#texte-de-note')!.value).toBe('Visite');
    expect(bouton('Inscrire la note')!.disabled).toBeTrue();

    saisir('#duree-de-note', '15');
    racine().querySelector('#duree-de-note')!.dispatchEvent(new Event('blur'));
    const ecriture = await repondreALaPremiereSauvegarde({ texte: 'Visite', type: 't-2', dureeMinutes: 15 });
    expect(ecriture.request.body).toEqual({ type: 't-2', texte: 'Visite', dureeMinutes: 15, service: null });

    // Rien de modifié : la sortie d'un champ n'enregistre rien de plus.
    racine().querySelector('#type-de-note')!.dispatchEvent(new Event('blur'));
    await stabiliser();
  });

  it('un échec d’écriture après l’ouverture le dit aussi', async () => {
    await demarrer();
    saisir('#texte-de-note', 'Texte');
    bouton('Enregistrer le brouillon')!.click();
    await stabiliser();
    http.expectOne((requete) => requete.url === BROUILLONS && requete.method === 'POST').flush(brouillon());
    await stabiliser();
    http.expectOne(`${BROUILLONS}/b-1`).flush(null, { status: 500, statusText: 'Panne' });
    await stabiliser();

    expect(etat()).toContain('n’a pas pu être enregistré');
  });

  it('reprend un brouillon de « Mes brouillons », avec son type et sa durée', async () => {
    const long = 'x'.repeat(70);
    await demarrer([brouillon({ texte: long, type: 't-2', dureeMinutes: 25 }), brouillon({ identifiant: 'b-2' })]);

    expect(racine().textContent).toContain(`${'x'.repeat(60)}…`);
    expect(racine().textContent).toContain('Brouillon sans texte');
    racine().querySelector<HTMLButtonElement>('.brouillons li button')!.click();
    await stabiliser();
    http.expectOne(`${BROUILLONS}/b-1`).flush(brouillon({ texte: 'Repris', type: 't-2', dureeMinutes: 25 }));
    await stabiliser();

    expect(racine().querySelector<HTMLTextAreaElement>('#texte-de-note')!.value).toBe('Repris');
    expect(racine().querySelector<HTMLInputElement>('#duree-de-note')!.value).toBe('25');
    expect(racine().querySelector<HTMLSelectElement>('#type-de-note')!.value).toBe('t-2');
    expect(etat()).toBe('Brouillon repris. Il s’enregistre au fil de la saisie.');
    expect(racine().querySelector('.brouillons__courant')).not.toBeNull();
  });

  it('enregistre d’abord la saisie en cours avant de reprendre un autre brouillon; un refus reste sur place',
    async () => {
      await demarrer([brouillon({ identifiant: 'b-2', texte: 'Autre' })]);
      saisir('#texte-de-note', 'En cours');
      racine().querySelector<HTMLButtonElement>('.brouillons li button')!.click();
      await stabiliser();
      http.expectOne((requete) => requete.url === BROUILLONS && requete.method === 'POST')
        .flush(null, { status: 403, statusText: 'Refus' });
      await stabiliser();

      expect(racine().querySelector<HTMLTextAreaElement>('#texte-de-note')!.value).toBe('En cours');
      http.expectNone(`${BROUILLONS}/b-2`);
    });

  it('amorce un brouillon depuis un gabarit, et relit les gabarits au changement de contexte', async () => {
    await demarrer();

    expect(bouton('Partir du gabarit')!.disabled).toBeTrue();
    saisir('#contexte-de-note', 'DOMICILE', 'change');
    await stabiliser();
    const relecture = http.expectOne((requete) => requete.url === GABARITS);
    expect(relecture.request.params.get('contexte')).toBe('DOMICILE');
    relecture.flush([gabarit]);
    await stabiliser();

    saisir('#gabarit-de-note', 'VISITE', 'change');
    bouton('Partir du gabarit')!.click();
    await stabiliser();
    const ouverture = http.expectOne((requete) => requete.url === BROUILLONS && requete.method === 'POST');
    expect(ouverture.request.body).toEqual({ gabarit: 'VISITE', contexte: 'DOMICILE' });
    ouverture.flush(brouillon({ gabarit: 'VISITE', texte: 'Constat :', type: 't-inconnu' }));
    await stabiliser();
    http.expectOne((requete) => requete.url === BROUILLONS && requete.method === 'GET').flush([]);
    await stabiliser();

    expect(racine().querySelector<HTMLTextAreaElement>('#texte-de-note')!.value).toBe('Constat :');
    expect(racine().querySelector<HTMLSelectElement>('#type-de-note')!.value).toBe('t-1');
    expect(etat()).toContain('depuis le gabarit');
  });

  it('dit quand aucun gabarit n’est proposé', async () => {
    await demarrer([], []);
    expect(racine().textContent).toContain('Aucun gabarit n\'est proposé');
  });

  it('un gabarit refusé ne change rien; une saisie qu’on ne peut enregistrer retient le gabarit', async () => {
    await demarrer();
    saisir('#gabarit-de-note', 'VISITE', 'change');
    bouton('Partir du gabarit')!.click();
    await stabiliser();
    http.expectOne((requete) => requete.url === BROUILLONS && requete.method === 'POST')
      .flush(null, { status: 422, statusText: 'Refus' });
    await stabiliser();
    expect(racine().querySelector<HTMLTextAreaElement>('#texte-de-note')!.value).toBe('');

    saisir('#texte-de-note', 'Non enregistré');
    bouton('Partir du gabarit')!.click();
    await stabiliser();
    const ouverture = http.expectOne((requete) => requete.url === BROUILLONS && requete.method === 'POST');
    expect(ouverture.request.body.gabarit).toBeNull();
    ouverture.flush(null, { status: 422, statusText: 'Refus' });
    await stabiliser();
    expect(racine().querySelector<HTMLTextAreaElement>('#texte-de-note')!.value).toBe('Non enregistré');
  });

  it('inscrit la note par un geste explicite, vide la page et prévient le parent', async () => {
    await demarrer();
    let prevenu = false;
    fixture.componentInstance.inscrite.subscribe(() => (prevenu = true));

    saisir('#texte-de-note', 'Pansement refait');
    bouton('Inscrire la note')!.click();
    await repondreALaPremiereSauvegarde({ texte: 'Pansement refait', dureeMinutes: 10 });
    const inscription = http.expectOne(`${BROUILLONS}/b-1/inscription`);
    expect(inscription.request.method).toBe('POST');
    inscription.flush({ identifiant: 'n-1', message: 'Note inscrite au dossier.' });
    await stabiliser();
    http.expectOne((requete) => requete.url === BROUILLONS && requete.method === 'GET').flush([]);
    await stabiliser();

    expect(prevenu).toBeTrue();
    expect(etat()).toBe('Note inscrite au dossier.');
    expect(racine().querySelector<HTMLTextAreaElement>('#texte-de-note')!.value).toBe('');
    expect(bouton('Supprimer le brouillon')).toBeUndefined();
  });

  it('une inscription refusée garde le brouillon à l’écran; un enregistrement refusé n’inscrit rien', async () => {
    await demarrer([brouillon({ texte: 'Repris' })]);
    racine().querySelector<HTMLButtonElement>('.brouillons li button')!.click();
    await stabiliser();
    http.expectOne(`${BROUILLONS}/b-1`).flush(brouillon({ texte: 'Repris', dureeMinutes: 10 }));
    await stabiliser();

    bouton('Inscrire la note')!.click();
    await stabiliser();
    http.expectOne(`${BROUILLONS}/b-1/inscription`).flush(null, { status: 422, statusText: 'Refus' });
    await stabiliser();
    expect(racine().querySelector<HTMLTextAreaElement>('#texte-de-note')!.value).toBe('Repris');

    saisir('#texte-de-note', 'Repris, complété');
    bouton('Inscrire la note')!.click();
    await stabiliser();
    http.expectOne(`${BROUILLONS}/b-1`).flush(null, { status: 422, statusText: 'Refus' });
    await stabiliser();
    http.expectNone(`${BROUILLONS}/b-1/inscription`);
  });

  it('ce qui est tapé pendant l’enregistrement part aussi : la note inscrite n’est jamais tronquée', async () => {
    await demarrer([brouillon({ texte: 'Début' })]);
    racine().querySelector<HTMLButtonElement>('.brouillons li button')!.click();
    await stabiliser();
    http.expectOne(`${BROUILLONS}/b-1`).flush(brouillon({ texte: 'Début' }));
    await stabiliser();

    saisir('#texte-de-note', 'Début, suite');
    bouton('Inscrire la note')!.click();
    await stabiliser();
    const premiere = http.expectOne(`${BROUILLONS}/b-1`);
    expect(premiere.request.body.texte).toBe('Début, suite');
    saisir('#texte-de-note', 'Début, suite et fin');
    premiere.flush(brouillon({ texte: 'Début, suite' }));
    await stabiliser();

    http.expectNone(`${BROUILLONS}/b-1/inscription`);
    const seconde = http.expectOne(`${BROUILLONS}/b-1`);
    expect(seconde.request.body.texte).toBe('Début, suite et fin');
    seconde.flush(brouillon({ texte: 'Début, suite et fin' }));
    await stabiliser();
    http.expectOne((requete) => requete.url === BROUILLONS && requete.method === 'GET').flush([]);
    await stabiliser();
    http.expectOne(`${BROUILLONS}/b-1/inscription`).flush(null, { status: 422, statusText: 'Refus' });
    await stabiliser();
    expect(racine().querySelector<HTMLTextAreaElement>('#texte-de-note')!.value).toBe('Début, suite et fin');
  });

  it('supprime le brouillon courant; un refus le garde', async () => {
    await demarrer([brouillon({ texte: 'À jeter' })]);
    racine().querySelector<HTMLButtonElement>('.brouillons li button')!.click();
    await stabiliser();
    http.expectOne(`${BROUILLONS}/b-1`).flush(brouillon({ texte: 'À jeter' }));
    await stabiliser();

    bouton('Supprimer le brouillon')!.click();
    await stabiliser();
    http.expectOne(`${BROUILLONS}/b-1`).flush(null, { status: 404, statusText: 'Introuvable' });
    await stabiliser();
    expect(racine().querySelector<HTMLTextAreaElement>('#texte-de-note')!.value).toBe('À jeter');

    bouton('Supprimer le brouillon')!.click();
    await stabiliser();
    const suppression = http.expectOne(`${BROUILLONS}/b-1`);
    expect(suppression.request.method).toBe('DELETE');
    suppression.flush(null, { status: 204, statusText: 'Supprimé' });
    await stabiliser();
    http.expectOne((requete) => requete.url === BROUILLONS && requete.method === 'GET').flush([]);
    await stabiliser();
    expect(etat()).toBe('Brouillon supprimé.');
  });

  it('« Nouvelle note » range le brouillon et repart d’une page blanche, après l’avoir enregistré', async () => {
    await demarrer([brouillon({ texte: 'Premier' })]);
    racine().querySelector<HTMLButtonElement>('.brouillons li button')!.click();
    await stabiliser();
    http.expectOne(`${BROUILLONS}/b-1`).flush(brouillon({ texte: 'Premier' }));
    await stabiliser();

    bouton('Nouvelle note')!.click();
    await stabiliser();
    expect(racine().querySelector<HTMLTextAreaElement>('#texte-de-note')!.value).toBe('');

    racine().querySelector<HTMLButtonElement>('.brouillons li button')!.click();
    await stabiliser();
    http.expectOne(`${BROUILLONS}/b-1`).flush(brouillon({ texte: 'Premier' }));
    await stabiliser();
    saisir('#texte-de-note', 'Premier, modifié');
    bouton('Nouvelle note')!.click();
    await stabiliser();
    http.expectOne(`${BROUILLONS}/b-1`).flush(null, { status: 500, statusText: 'Panne' });
    await stabiliser();
    expect(racine().querySelector<HTMLTextAreaElement>('#texte-de-note')!.value).toBe('Premier, modifié');
  });

  it('avant de quitter : enregistrer et quitter, quitter sans enregistrer, ou rester', async () => {
    await demarrer();
    const protegees = TestBed.inject(SaisiesProtegees);
    saisir('#texte-de-note', 'À ne pas perdre');

    let sortie = protegees.confirmerLaSortie();
    await stabiliser();
    expect(document.querySelector('dialog[open]')?.textContent).toContain('Quitter sans perdre votre note ?');
    bouton('Rester sur la page')!.click();
    expect(await sortie).toBeFalse();

    sortie = protegees.confirmerLaSortie();
    await stabiliser();
    bouton('Quitter sans enregistrer')!.click();
    expect(await sortie).toBeTrue();

    sortie = protegees.confirmerLaSortie();
    await stabiliser();
    bouton('Enregistrer le brouillon et quitter')!.click();
    await repondreALaPremiereSauvegarde({ texte: 'À ne pas perdre' });
    expect(await sortie).toBeTrue();
    expect(await protegees.confirmerLaSortie()).toBeTrue();

    fixture.destroy();
    expect(protegees['resteAEnregistrer']()).toBeFalse();
  });

  it('une minuterie en attente est annulée quand l’écran disparaît', async () => {
    await demarrer();
    saisir('#texte-de-note', 'Interrompu');
    fixture.destroy();
    await new Promise((resolve) => setTimeout(resolve, DELAI_DE_SAUVEGARDE_DE_NOTE_MS + 50));
    http.expectNone(BROUILLONS);
  });

  it('rattache la note à un service offert actif, le reprend avec le brouillon, et l’oublie à la note suivante', async () => {
    await demarrer();
    const liste = (): HTMLSelectElement => racine().querySelector<HTMLSelectElement>('#service-de-note')!;
    expect(Array.from(liste().options).map((option) => option.text.trim()))
      .toEqual(['Non précisé', 'Soins infirmiers']);
    expect(liste().value).toBe('');

    saisir('#texte-de-note', 'Pansement refait');
    saisir('#service-de-note', 's-1', 'change');
    bouton('Enregistrer le brouillon')!.click();
    const ecriture = await repondreALaPremiereSauvegarde({ texte: 'Pansement refait', service: 's-1' });
    expect(ecriture.request.body).toEqual({ type: 't-1', texte: 'Pansement refait', dureeMinutes: 10, service: 's-1' });
    expect(liste().value).toBe('s-1');

    bouton('Nouvelle note')!.click();
    await stabiliser();
    expect(liste().value).toBe('');

    racine().querySelector<HTMLButtonElement>('[aria-label="Reprendre le brouillon « Pansement refait »"]')!.click();
    await stabiliser();
    http.expectOne(`${BROUILLONS}/b-1`).flush(brouillon({ texte: 'Pansement refait', service: 's-1' }));
    await stabiliser();
    expect(liste().value).toBe('s-1');
  });
});
