import { provideHttpClient } from '@angular/common/http';
import { HttpTestingController, TestRequest, provideHttpClientTesting } from '@angular/common/http/testing';
import { ComponentFixture, TestBed } from '@angular/core/testing';
import { Router, provideRouter } from '@angular/router';
import { Room, RoomEvent, Track } from 'livekit-client';

import { urlApi } from '../../noyau/configuration';
import { FABRIQUE_DE_SALLE } from '../../partage/fabrique-de-salle';
import { ReleveDesEchanges } from '../messages/releve-des-echanges';
import { AnnonceDuGeste } from './annonce-du-geste';
import { EchangesSecurises } from './echanges-securises';
import { AppelDeFilVu, Discussions, FilVu, MessageVu } from './service-echanges-securises';

/**
 * Addenda 1, Q35 (ADR-0182; maquette E16) : l'écran des échanges — colonne des discussions, fil, rédaction, réponses,
 * réactions, pièces, appel, gestion d'un groupe. Le serveur décide de tout; l'écran montre, écrit, et dit.
 */
describe('Échanges entre intervenants — écran', () => {
  let http: HttpTestingController;
  let naviguer: jasmine.Spy;
  let ecouteurs: Map<RoomEvent, (...arguments_: never[]) => void>;
  const API = urlApi('/api/echanges');
  const FIL_URL = urlApi('/api/echanges/fils/f-1');

  const DISCUSSIONS: Discussions = {
    nonLus: 3, peutCreerUnGroupe: true, peutEcrireADeux: true,
    discussions: [
      { identifiant: 'f-1', nature: 'TRANSVERSE', nom: 'Comité des plaies', nonLus: 2, dernierMessageLe: '2027-03-10T14:00:00Z',
        dernierAuteur: 'Luc Roy', apercu: 'Pansement refait', archive: false, appelEnCours: true },
      { identifiant: 'f-2', nature: 'EQUIPE', nom: 'SAD Est', nonLus: 1, dernierMessageLe: null, dernierAuteur: null,
        apercu: null, archive: false, appelEnCours: false },
      { identifiant: 'f-3', nature: 'A_DEUX', nom: 'Marie Gagnon', nonLus: 0, dernierMessageLe: null, dernierAuteur: null,
        apercu: null, archive: true, appelEnCours: false },
    ],
  };
  const message = (identifiant: string, auteur: string, autres: Partial<MessageVu> = {}): MessageVu => ({
    identifiant, fil: 'f-1', auteur, nomAuteur: auteur === 'pil.cote' ? 'Paul Côté' : 'Luc Roy', texte: `Texte ${identifiant}`,
    envoyeLe: '2027-03-10T14:00:00Z',
    modification: { modifie: false, modifieLe: null, versions: 1, supprime: false, supprimePar: null, nomSupprimePar: null, supprimeLe: null },
    destination: { priveA: null, nomPriveA: null, repondA: null }, pieces: [], reactions: [], acheminement: null, ...autres,
  });
  const APPEL: AppelDeFilVu = {
    identifiant: 'a-1', fil: 'f-1', lancePar: 'inf.roy', nomLancePar: 'Luc Roy', avecVideo: true, etat: 'SONNE',
    lanceLe: '2027-03-10T14:00:00Z', debuteLe: null, termineLe: null, presents: 1, monEtat: 'INVITE', entrant: true, invites: [],
  };
  const FIL: FilVu = {
    identifiant: 'f-1', nature: 'TRANSVERSE', nom: 'Comité des plaies', archive: false, moi: 'pil.cote',
    participants: [{ compte: 'pil.cote', nom: 'Paul Côté', role: 'MODERATEUR', partenaire: null, actif: true },
      { compte: 'inf.roy', nom: 'Luc Roy', role: 'MEMBRE', partenaire: null, actif: true }],
    messages: [
      message('m-1', 'inf.roy', { modification: { modifie: true, modifieLe: '2027-03-10T14:01:00Z', versions: 2, supprime: false,
        supprimePar: null, nomSupprimePar: null, supprimeLe: null },
        pieces: [{ identifiant: 'p-1', nom: 'plaie.pdf', typeDuContenu: 'application/pdf', taille: 2048, analyse: 'NON_ANALYSE' }],
        reactions: [{ reaction: 'merci', nombre: 2, parMoi: true }] }),
      message('m-2', 'pil.cote', { destination: { priveA: 'inf.roy', nomPriveA: 'Luc Roy', repondA: 'm-1' },
        acheminement: { destinataires: 1, recus: 1, lus: 0 } }),
      message('m-3', 'inf.roy', { texte: null, destination: { priveA: null, nomPriveA: null, repondA: 'm-9' },
        modification: { modifie: false, modifieLe: null, versions: 1, supprime: true, supprimePar: 'pil.cote',
          nomSupprimePar: 'Paul Côté', supprimeLe: '2027-03-10T14:02:00Z' } }),
      message('m-4', 'inf.roy', { destination: { priveA: null, nomPriveA: null, repondA: 'm-3' } }),
    ],
    appel: null, droits: { ecrire: true, gerer: true, appeler: true },
  };

  async function attendre(): Promise<void> {
    for (let tour = 0; tour < 10; tour++) await Promise.resolve();
  }

  async function requete(url: string, methode = 'GET'): Promise<TestRequest> {
    for (let tour = 0; tour < 30; tour++) {
      const trouvees = http.match((une) => une.url === url && une.method === methode);
      if (trouvees.length > 0) return trouvees[0];
      await attendre();
    }
    return http.expectOne((une) => une.url === url && une.method === methode);
  }

  async function stable(fixture: ComponentFixture<EchangesSecurises>): Promise<void> {
    await attendre();
    fixture.detectChanges();
    await fixture.whenStable();
    fixture.detectChanges();
  }

  function page(fixture: ComponentFixture<EchangesSecurises>): HTMLElement {
    return fixture.nativeElement as HTMLElement;
  }

  function bouton(fixture: ComponentFixture<EchangesSecurises>, texte: string): HTMLButtonElement {
    return [...page(fixture).querySelectorAll('button')].find((un) => un.textContent?.replace(/\s+/g, ' ').trim() === texte)!;
  }

  async function saisir(fixture: ComponentFixture<EchangesSecurises>, selecteur: string, valeur: string): Promise<void> {
    const champ = page(fixture).querySelector<HTMLInputElement | HTMLTextAreaElement | HTMLSelectElement>(selecteur)!;
    champ.value = valeur;
    champ.dispatchEvent(new Event(champ instanceof HTMLSelectElement ? 'change' : 'input'));
    await stable(fixture);
  }

  async function monter(discussions: Discussions = DISCUSSIONS,
                        entrants: readonly AppelDeFilVu[] = []): Promise<ComponentFixture<EchangesSecurises>> {
    const fixture = TestBed.createComponent(EchangesSecurises);
    fixture.detectChanges();
    (await requete(API)).flush(discussions);
    (await requete(urlApi('/api/echanges/appels/entrants'))).flush(entrants);
    await stable(fixture);
    return fixture;
  }

  async function ouvrir(fixture: ComponentFixture<EchangesSecurises>, fil: FilVu = FIL): Promise<void> {
    fixture.componentRef.setInput('fil', fil.identifiant);
    fixture.detectChanges();
    (await requete(urlApi(`/api/echanges/fils/${fil.identifiant}`))).flush(fil);
    (await requete(urlApi(`/api/echanges/fils/${fil.identifiant}/lecture`), 'POST')).flush({ fil: fil.identifiant, cree: false });
    (await requete(API)).flush(DISCUSSIONS);
    await stable(fixture);
  }

  async function relire(fixture: ComponentFixture<EchangesSecurises>, fil: FilVu = FIL): Promise<void> {
    (await requete(FIL_URL)).flush(fil);
    await stable(fixture);
  }

  beforeEach(() => {
    ecouteurs = new Map();
    const salle = {
      connect: jasmine.createSpy('connect').and.resolveTo(undefined),
      disconnect: jasmine.createSpy('disconnect').and.resolveTo(undefined),
      on: (evenement: RoomEvent, ecouteur: (...arguments_: never[]) => void) => {
        ecouteurs.set(evenement, ecouteur);
        return salle;
      },
      localParticipant: { setMicrophoneEnabled: jasmine.createSpy().and.resolveTo(undefined),
        setCameraEnabled: jasmine.createSpy().and.resolveTo(undefined) },
    } as unknown as Room;
    TestBed.configureTestingModule({
      providers: [provideHttpClient(), provideHttpClientTesting(), provideRouter([]),
        { provide: FABRIQUE_DE_SALLE, useValue: () => salle }],
    });
    http = TestBed.inject(HttpTestingController);
    naviguer = spyOn(TestBed.inject(Router), 'navigate').and.resolveTo(true);
  });

  afterEach(() => {
    http.match(() => true).forEach((reste) => reste.flush({}));
  });

  it('range les discussions par nature, écrit les non-lus, l’appel et l’archive; filtre par nom', async () => {
    const fixture = await monter();
    const texte = page(fixture).textContent!.replace(/\s+/g, ' ');

    expect(texte).toContain('Groupes d’équipe');
    expect(texte).toContain('Groupes transverses');
    expect(texte).toContain('À deux');
    expect(texte).toContain('3 non lu(s)');
    // US-580 : le nombre lu par l'écran est versé au compte « Messages » de la barre.
    expect(TestBed.inject(ReleveDesEchanges).nonLus()).toBe(3);
    expect(texte).toContain('Appel en cours');
    expect(texte).toContain('Archivé');
    expect(texte).toContain('Choisissez une discussion');
    // L'état vide est dans le corps de la carte : il en garde la marge intérieure.
    expect(page(fixture).querySelector('.colonne--fil > .ts-carte__corps > .ts-etat-vide')).not.toBeNull();
    const comite = [...page(fixture).querySelectorAll('.discussion')].find((un) => un.textContent?.includes('Comité'))!;
    expect(comite.getAttribute('aria-label')).toBe('Comité des plaies, 2 message(s) non lu(s)');
    await saisir(fixture, '#echanges-recherche', 'equipe');
    expect(page(fixture).querySelectorAll('.discussion').length).toBe(0);
    await saisir(fixture, '#echanges-recherche', 'SAD');
    expect(page(fixture).querySelectorAll('.discussion').length).toBe(1);
    page(fixture).querySelector<HTMLButtonElement>('[aria-label="SAD Est, 1 message(s) non lu(s)"]')!.click();
    expect(naviguer).toHaveBeenCalledWith(['/echanges', 'f-2']);
    fixture.destroy();
  });

  it('annonce les appels qui sonnent dans un autre fil, et y conduit; pas celui du fil ouvert', async () => {
    const fixture = await monter(DISCUSSIONS, [APPEL, { ...APPEL, identifiant: 'a-2', fil: 'f-2', nomLancePar: 'Marie Gagnon' }]);

    expect(page(fixture).textContent).toContain('Appels entrants');
    bouton(fixture, 'Marie Gagnon vous appelle : ouvrir le fil').click();
    expect(naviguer).toHaveBeenCalledWith(['/echanges', 'f-2']);
    await ouvrir(fixture);
    expect(bouton(fixture, 'Luc Roy vous appelle : ouvrir le fil')).withContext('montré dans le fil').toBeUndefined();
  });

  it('dit qu’il n’y a encore aucune discussion; un relevé refusé reste muet', async () => {
    const fixture = await monter({ discussions: [], nonLus: 0, peutCreerUnGroupe: false, peutEcrireADeux: false });

    expect(page(fixture).textContent).toContain('Aucune discussion pour l’instant.');
    expect(bouton(fixture, 'Nouveau groupe')).toBeUndefined();
    const seconde = TestBed.createComponent(EchangesSecurises);
    seconde.detectChanges();
    (await requete(API)).flush({}, { status: 403, statusText: 'Interdit' });
    await stable(seconde);
    expect(page(seconde).querySelectorAll('.discussion').length).toBe(0);
  });

  it('crée un groupe transverse avec des collègues choisis, puis y conduit', async () => {
    const fixture = await monter();
    bouton(fixture, 'Nouveau groupe').click();
    (await requete(urlApi('/api/echanges/annuaire'))).flush({ collegues: [{ compte: 'inf.roy', nom: 'Luc Roy', partenaire: null },
      { compte: 'inf.tiers', nom: 'Ana Tiers', partenaire: null }], partenaires: [] });
    await stable(fixture);
    await saisir(fixture, '#echanges-nom-du-groupe', ' Comité ');
    const cases = page(fixture).querySelectorAll<HTMLInputElement>('.case input');
    cases[0].click();
    cases[1].click();
    cases[1].click();
    await stable(fixture);
    bouton(fixture, 'Créer le groupe').click();
    const creation = await requete(urlApi('/api/echanges/groupes'), 'POST');
    expect(creation.request.body).toEqual({ nom: 'Comité', membres: ['inf.roy'] });
    creation.flush({ fil: 'f-9', cree: true });
    await stable(fixture);
    expect(naviguer).toHaveBeenCalledWith(['/echanges', 'f-9']);
    expect(TestBed.inject(AnnonceDuGeste).prendre()).withContext('remise à l’écran d’arrivée').toBe('Groupe Comité créé.');

    bouton(fixture, 'Nouveau groupe').click();
    await stable(fixture);
    await saisir(fixture, '#echanges-nom-du-groupe', 'Autre');
    bouton(fixture, 'Créer le groupe').click();
    (await requete(urlApi('/api/echanges/groupes'), 'POST')).flush({}, { status: 403, statusText: 'Interdit' });
    await stable(fixture);
    expect(TestBed.inject(AnnonceDuGeste).prendre()).withContext('un refus n’annonce rien').toBeUndefined();
    expect(page(fixture).querySelector('#echanges-nom-du-groupe')).withContext('le formulaire reste').not.toBeNull();
    bouton(fixture, 'Annuler').click();
    await stable(fixture);
    expect(page(fixture).querySelector('#echanges-nom-du-groupe')).toBeNull();
  });

  it('écrit à un collègue : le fil à deux, existant ou neuf; l’annuaire refusé ne casse rien', async () => {
    const fixture = await monter();
    bouton(fixture, 'Écrire à un collègue').click();
    (await requete(urlApi('/api/echanges/annuaire'))).flush({}, { status: 403, statusText: 'Interdit' });
    await stable(fixture);
    expect(page(fixture).querySelector('#echanges-collegue')).toBeNull();
    bouton(fixture, 'Nouveau groupe').click();
    (await requete(urlApi('/api/echanges/annuaire'))).flush({ collegues: [{ compte: 'inf.roy', nom: 'Luc Roy', partenaire: null }],
      partenaires: [] });
    await stable(fixture);
    bouton(fixture, 'Écrire à un collègue').click();
    await stable(fixture);
    await saisir(fixture, '#echanges-collegue', 'inf.roy');
    bouton(fixture, 'Ouvrir le fil').click();
    const aDeux = await requete(urlApi('/api/echanges/a-deux'), 'POST');
    expect(aDeux.request.body).toEqual({ compte: 'inf.roy' });
    aDeux.flush({ fil: 'f-3', cree: false });
    await stable(fixture);
    expect(naviguer).toHaveBeenCalledWith(['/echanges', 'f-3']);
    bouton(fixture, 'Écrire à un collègue').click();
    await stable(fixture);
    await saisir(fixture, '#echanges-collegue', 'inf.roy');
    bouton(fixture, 'Ouvrir le fil').click();
    (await requete(urlApi('/api/echanges/a-deux'), 'POST')).flush({}, { status: 404, statusText: 'Introuvable' });
    await stable(fixture);
    bouton(fixture, 'Annuler').click();
    await stable(fixture);
    expect(page(fixture).querySelector('#echanges-collegue')).toBeNull();
  });

  it('cherche dans les messages et conduit au fil trouvé; dit quand rien n’est trouvé', async () => {
    const fixture = await monter();
    await saisir(fixture, '#echanges-recherche', 'plaie');
    bouton(fixture, 'Rechercher').click();
    (await requete(urlApi('/api/echanges/recherche'))).flush([{ fil: 'f-1', nomDuFil: 'Comité', message: 'm-1',
      auteur: 'Luc Roy', envoyeLe: '2027-03-10T14:00:00Z', apercu: 'Plaie propre' }]);
    await stable(fixture);
    expect(page(fixture).textContent).toContain('Messages trouvés : 1');
    bouton(fixture, 'Comité — Luc Roy : Plaie propre').click();
    expect(naviguer).toHaveBeenCalledWith(['/echanges', 'f-1']);
    bouton(fixture, 'Rechercher').click();
    (await requete(urlApi('/api/echanges/recherche'))).flush([]);
    await stable(fixture);
    expect(page(fixture).textContent).toContain('Aucun message ne contient ces mots.');
    bouton(fixture, 'Rechercher').click();
    (await requete(urlApi('/api/echanges/recherche'))).flush({}, { status: 422, statusText: 'Refusé' });
    await stable(fixture);
    expect(page(fixture).textContent).not.toContain('Messages trouvés');
  });

  it('ouvre le fil, le marque lu, montre réponses, versions, pièces, réactions, acheminement et suppression', async () => {
    const fixture = await monter();
    await ouvrir(fixture);
    const texte = page(fixture).textContent!.replace(/\s+/g, ' ');

    expect(texte).toContain('Comité des plaies');
    expect(texte).toContain('2 personne(s)');
    expect(texte).toContain('modifié');
    expect(texte).toContain('Réponse privée à Luc Roy');
    expect(texte).toContain('En réponse à Luc Roy : Texte m-1');
    expect(texte).toContain('En réponse à : un message supprimé');
    expect(texte).toContain('En réponse à Luc Roy : un message supprimé');
    expect(texte).toContain('Message supprimé par Paul Côté.');
    expect(texte).toContain('Télécharger plaie.pdf (2 Kio)');
    expect(texte).toContain('non analysé par l’antivirus');
    expect(texte).toContain('Envoyé à 1, reçu par 1, lu par 0');
    expect(bouton(fixture, 'Merci (2)').getAttribute('aria-pressed')).toBe('true');
    expect(bouton(fixture, 'Bien reçu').getAttribute('aria-pressed')).toBe('false');
    // Le journal enveloppe la liste des messages, qui garde son rôle de liste (WCAG 1.3.1).
    const journal = page(fixture).querySelector('[role="log"]')!;
    expect(journal.tagName).toBe('DIV');
    expect(journal.querySelector(':scope > ol.messages')!.hasAttribute('role')).toBeFalse();
    bouton(fixture, 'Retour aux discussions').click();
    expect(naviguer).toHaveBeenCalledWith(['/echanges']);
    fixture.componentRef.setInput('fil', undefined);
    await stable(fixture);
    expect(page(fixture).textContent).toContain('Choisissez une discussion');
  });

  it('un fil introuvable ne s’ouvre pas', async () => {
    const fixture = await monter();
    fixture.componentRef.setInput('fil', 'f-x');
    fixture.detectChanges();
    (await requete(urlApi('/api/echanges/fils/f-x'))).flush({}, { status: 404, statusText: 'Introuvable' });
    await stable(fixture);
    expect(page(fixture).textContent).toContain('Choisissez une discussion');
  });

  it('écrit, répond, répond en privé, joint une pièce; un envoi refusé garde le texte', async () => {
    const fixture = await monter();
    await ouvrir(fixture);
    const repondre = [...page(fixture).querySelectorAll('button')].filter((un) => un.textContent?.trim() === 'Répondre en privé');
    repondre[0].click();
    await stable(fixture);
    expect(page(fixture).textContent).toContain('Vous répondez en privé à Luc Roy');
    await saisir(fixture, '#echanges-message', 'Je passe à 10 h');
    bouton(fixture, 'Envoyer').click();
    const envoi = await requete(`${FIL_URL}/messages`, 'POST');
    expect(envoi.request.body).toEqual({ texte: 'Je passe à 10 h', priveA: 'inf.roy', repondA: 'm-1' });
    envoi.flush(message('m-5', 'pil.cote'));
    await relire(fixture);
    expect(page(fixture).textContent).toContain('Message envoyé.');

    [...page(fixture).querySelectorAll('button')].filter((un) => un.textContent?.trim() === 'Répondre')[0].click();
    await stable(fixture);
    expect(page(fixture).textContent).toContain('Vous répondez à Luc Roy');
    bouton(fixture, 'Annuler la réponse').click();
    await stable(fixture);
    const pieces = page(fixture).querySelector<HTMLInputElement>('#echanges-pieces')!;
    const transfert = new DataTransfer();
    transfert.items.add(new File(['%PDF-1.7'], 'cr.pdf'));
    pieces.files = transfert.files;
    pieces.dispatchEvent(new Event('change'));
    await stable(fixture);
    bouton(fixture, 'Envoyer').click();
    (await requete(`${FIL_URL}/messages/avec-pieces`, 'POST')).flush(message('m-6', 'pil.cote'));
    await relire(fixture);
    pieces.dispatchEvent(new Event('change'));
    await saisir(fixture, '#echanges-message', 'Refusé');
    bouton(fixture, 'Envoyer').click();
    (await requete(`${FIL_URL}/messages`, 'POST')).flush({}, { status: 422, statusText: 'Refusé' });
    await stable(fixture);
    expect(page(fixture).querySelector<HTMLTextAreaElement>('#echanges-message')!.value).toBe('Refusé');
  });

  it('modifie son message, supprime, réagit, télécharge une pièce; chaque refus laisse le fil tel quel', async () => {
    const fixture = await monter();
    await ouvrir(fixture);
    bouton(fixture, 'Modifier').click();
    await stable(fixture);
    await saisir(fixture, '#edition-m-2', 'Corrigé');
    bouton(fixture, 'Enregistrer').click();
    const modification = await requete(`${FIL_URL}/messages/m-2`, 'PUT');
    expect(modification.request.body).toEqual({ texte: 'Corrigé' });
    modification.flush(message('m-2', 'pil.cote'));
    await relire(fixture);
    bouton(fixture, 'Modifier').click();
    await stable(fixture);
    bouton(fixture, 'Enregistrer').click();
    (await requete(`${FIL_URL}/messages/m-2`, 'PUT')).flush({}, { status: 422, statusText: 'Refusé' });
    await stable(fixture);
    bouton(fixture, 'Annuler').click();
    await stable(fixture);

    [...page(fixture).querySelectorAll('button')].filter((un) => un.textContent?.trim() === 'Supprimer')[0].click();
    (await requete(`${FIL_URL}/messages/m-1/suppression`, 'POST')).flush(message('m-1', 'inf.roy'));
    await relire(fixture);
    [...page(fixture).querySelectorAll('button')].filter((un) => un.textContent?.trim() === 'Supprimer')[0].click();
    (await requete(`${FIL_URL}/messages/m-1/suppression`, 'POST')).flush({}, { status: 422, statusText: 'Refusé' });
    await stable(fixture);

    bouton(fixture, 'Merci (2)').click();
    const reaction = await requete(`${FIL_URL}/messages/m-1/reactions`, 'POST');
    expect(reaction.request.body).toEqual({ reaction: 'merci' });
    reaction.flush(message('m-1', 'inf.roy'));
    await relire(fixture);
    bouton(fixture, 'Merci (2)').click();
    (await requete(`${FIL_URL}/messages/m-1/reactions`, 'POST')).flush({}, { status: 422, statusText: 'Refusé' });
    await stable(fixture);

    const creerUrl = spyOn(URL, 'createObjectURL').and.returnValue('blob:piece');
    const revoquer = spyOn(URL, 'revokeObjectURL');
    const clic = spyOn(HTMLAnchorElement.prototype, 'click');
    bouton(fixture, 'Télécharger plaie.pdf (2 Kio)').click();
    (await requete(`${FIL_URL}/pieces/p-1/contenu`)).flush(new Blob(['%PDF']));
    await stable(fixture);
    expect(creerUrl).toHaveBeenCalled();
    expect(clic).toHaveBeenCalled();
    expect(revoquer).toHaveBeenCalledWith('blob:piece');
    bouton(fixture, 'Télécharger plaie.pdf (2 Kio)').click();
    (await requete(`${FIL_URL}/pieces/p-1/contenu`)).flush(new Blob(['x']), { status: 404, statusText: 'Introuvable' });
    await stable(fixture);
    expect(clic).toHaveBeenCalledTimes(1);
  });

  it('gère le groupe dans le flux du fil, puis relit le fil; quitte le groupe', async () => {
    const fixture = await monter();
    await ouvrir(fixture);
    bouton(fixture, 'Gérer le groupe').click();
    (await requete(urlApi('/api/echanges/annuaire'))).flush({ collegues: [{ compte: 'inf.tiers', nom: 'Ana Tiers', partenaire: null }],
      partenaires: [] });
    await stable(fixture);
    expect(page(fixture).querySelector('ts-gestion-du-groupe')).not.toBeNull();
    bouton(fixture, 'Retirer du groupe : Luc Roy').click();
    (await requete(`${FIL_URL}/participants/inf.roy/retrait`, 'POST')).flush({ fil: 'f-1', cree: false });
    await relire(fixture);
    expect(page(fixture).textContent).toContain('Luc Roy est retiré du groupe.');
    bouton(fixture, 'Fermer la gestion du groupe').click();
    await stable(fixture);
    expect(page(fixture).querySelector('ts-gestion-du-groupe')).toBeNull();

    bouton(fixture, 'Quitter le groupe').click();
    (await requete(`${FIL_URL}/participants/pil.cote/retrait`, 'POST')).flush({}, { status: 422, statusText: 'Refusé' });
    await stable(fixture);
    bouton(fixture, 'Quitter le groupe').click();
    (await requete(`${FIL_URL}/participants/pil.cote/retrait`, 'POST')).flush({ fil: 'f-1', cree: false });
    await stable(fixture);
    expect(naviguer).toHaveBeenCalledWith(['/echanges']);
    expect(TestBed.inject(AnnonceDuGeste).prendre()).toBe('Vous avez quitté le groupe.');
  });

  it('l’écran d’arrivée dit le geste qui y a mené, une seule fois, au lieu de « fil ouvert »', async () => {
    const statut = (fixture: ComponentFixture<EchangesSecurises>) =>
      page(fixture).querySelector('[role="status"]')?.textContent?.trim();
    const annonces = TestBed.inject(AnnonceDuGeste);

    annonces.deposer('Vous avez quitté le groupe.');
    const sansFil = await monter();
    expect(statut(sansFil)).toBe('Vous avez quitté le groupe.');
    sansFil.destroy();

    // L'écran d'arrivée naît avec le fil dans son adresse, comme après « Créer le groupe ».
    annonces.deposer('Groupe Comité des plaies créé.');
    const arrivee = TestBed.createComponent(EchangesSecurises);
    arrivee.componentRef.setInput('fil', 'f-1');
    arrivee.detectChanges();
    (await requete(FIL_URL)).flush(FIL);
    (await requete(`${FIL_URL}/lecture`, 'POST')).flush({ fil: 'f-1', cree: false });
    http.match((une) => une.url === API).forEach((lecture) => lecture.flush(DISCUSSIONS));
    (await requete(urlApi('/api/echanges/appels/entrants'))).flush([]);
    await stable(arrivee);
    expect(statut(arrivee)).toBe('Groupe Comité des plaies créé.');

    arrivee.componentRef.setInput('fil', 'f-2');
    arrivee.detectChanges();
    (await requete(urlApi('/api/echanges/fils/f-2'))).flush({ ...FIL, identifiant: 'f-2', nom: 'SAD Est' });
    (await requete(urlApi('/api/echanges/fils/f-2/lecture'), 'POST')).flush({ fil: 'f-2', cree: false });
    (await requete(API)).flush(DISCUSSIONS);
    await stable(arrivee);
    expect(statut(arrivee)).withContext('l’annonce ne se rejoue pas').toBe('Fil SAD Est ouvert.');
  });

  it('archive un fil à deux; un fil archivé se relit sans rédaction', async () => {
    const fixture = await monter();
    const aDeux: FilVu = { ...FIL, identifiant: 'f-1', nature: 'A_DEUX', nom: 'Luc Roy',
      droits: { ecrire: true, gerer: false, appeler: true } };
    await ouvrir(fixture, aDeux);
    bouton(fixture, 'Archiver ce fil').click();
    (await requete(`${FIL_URL}/archivage`, 'POST')).flush({ fil: 'f-1', cree: false });
    await relire(fixture, { ...aDeux, archive: true, droits: { ecrire: false, gerer: false, appeler: false } });
    expect(page(fixture).textContent).toContain('Ce fil est archivé : il se relit, il ne s’écrit plus.');
    expect(page(fixture).querySelector('#echanges-message')).toBeNull();
    fixture.componentInstance['archiverLeFil'](aDeux);
    (await requete(`${FIL_URL}/archivage`, 'POST')).flush({}, { status: 422, statusText: 'Refusé' });
    await stable(fixture);
  });

  it('appelle depuis le fil, entre dans la salle, rattache les pistes, coupe le micro et la caméra', async () => {
    const fixture = await monter();
    await ouvrir(fixture, { ...FIL, messages: [] });
    expect(page(fixture).textContent).toContain('Aucun message encore.');
    bouton(fixture, 'Appeler (vidéo)').click();
    const lancement = await requete(`${FIL_URL}/appels`, 'POST');
    expect(lancement.request.body).toEqual({ avecVideo: true });
    lancement.flush({ appel: { ...APPEL, lancePar: 'pil.cote', monEtat: 'PRESENT', entrant: false },
      jeton: { jeton: 'jwt', nomDeSalle: 'echange-a-1', expireA: '2027', adresseServeur: 'wss://media', peutPublier: true } });
    await stable(fixture);
    expect(page(fixture).textContent).toContain('Appel : il sonne, 1 présent(s)');
    ecouteurs.get(RoomEvent.TrackSubscribed)!({ kind: Track.Kind.Audio, attach: () => document.createElement('audio') } as never,
      {} as never, { identity: 'inf.roy' } as never);
    ecouteurs.get(RoomEvent.TrackSubscribed)!({ kind: Track.Kind.Video, attach: () => document.createElement('video') } as never,
      {} as never, { identity: 'inf.roy' } as never);
    await stable(fixture);
    expect(page(fixture).querySelectorAll('.scene audio, .scene video').length).toBe(2);
    expect(page(fixture).querySelector<HTMLElement>('.scene audio')!.style.display).toBe('none');
    bouton(fixture, 'Couper le micro').click();
    bouton(fixture, 'Couper la caméra').click();
    await stable(fixture);
    expect(bouton(fixture, 'Rétablir le micro')).toBeTruthy();
    expect(bouton(fixture, 'Activer la caméra')).toBeTruthy();
    bouton(fixture, 'Quitter l’appel').click();
    (await requete(`${FIL_URL}/appels/a-1/sortie`, 'POST')).flush({ ...APPEL, etat: 'MANQUE' });
    await relire(fixture, { ...FIL, appel: null });
    expect(page(fixture).querySelector('.appel')).toBeNull();
  });

  it('un appel entrant se rejoint ou se laisse sonner; un lancement refusé ne change rien', async () => {
    const fixture = await monter();
    await ouvrir(fixture, { ...FIL, appel: APPEL });
    expect(page(fixture).textContent).toContain('Luc Roy vous appelle.');
    bouton(fixture, 'Laisser sonner').click();
    (await requete(`${FIL_URL}/appels/a-1/refus`, 'POST')).flush({ ...APPEL, monEtat: 'IGNORE', entrant: false });
    await relire(fixture, { ...FIL, appel: { ...APPEL, monEtat: 'IGNORE', entrant: false } });
    bouton(fixture, 'Rejoindre l’appel').click();
    (await requete(`${FIL_URL}/appels/a-1/entree`, 'POST')).flush({ appel: { ...APPEL, etat: 'EN_COURS', monEtat: 'PRESENT',
      entrant: false, presents: 2 }, jeton: { jeton: 'jwt', nomDeSalle: 'echange-a-1', expireA: '2027', adresseServeur: 'wss://media',
      peutPublier: true } });
    await stable(fixture);
    expect(page(fixture).textContent).toContain('Appel : en cours, 2 présent(s)');
    bouton(fixture, 'Quitter l’appel').click();
    (await requete(`${FIL_URL}/appels/a-1/sortie`, 'POST')).flush({}, { status: 422, statusText: 'Refusé' });
    await relire(fixture, { ...FIL, appel: { ...APPEL, entrant: true } });
    bouton(fixture, 'Rejoindre l’appel').click();
    (await requete(`${FIL_URL}/appels/a-1/entree`, 'POST')).flush({}, { status: 422, statusText: 'Refusé' });
    await stable(fixture);
    bouton(fixture, 'Laisser sonner').click();
    (await requete(`${FIL_URL}/appels/a-1/refus`, 'POST')).flush({}, { status: 422, statusText: 'Refusé' });
    await stable(fixture);
    fixture.componentInstance['appeler'](false);
    (await requete(`${FIL_URL}/appels`, 'POST')).flush({}, { status: 422, statusText: 'Refusé' });
    await stable(fixture);
  });

  describe('le relevé', () => {
    beforeEach(() => jasmine.clock().install());
    afterEach(() => jasmine.clock().uninstall());

    it('relève toutes les quinze secondes; un message d’autrui arrivé s’annonce et se marque lu', async () => {
      const fixture = await monter();
      await ouvrir(fixture);
      jasmine.clock().tick(15_000);
      const fond = await requete(API);
      expect(fond.request.headers.has('X-Telesoin-Arriere-Plan')).toBeTrue();
      fond.flush(DISCUSSIONS);
      (await requete(urlApi('/api/echanges/appels/entrants'))).flush([]);
      (await requete(FIL_URL)).flush({ ...FIL, messages: [...FIL.messages, message('m-7', 'inf.roy')] });
      (await requete(`${FIL_URL}/lecture`, 'POST')).flush({ fil: 'f-1', cree: false });
      await stable(fixture);
      expect(page(fixture).textContent).toContain('1 nouveau(x) message(s) dans Comité des plaies.');
      jasmine.clock().tick(15_000);
      (await requete(API)).flush(DISCUSSIONS);
      (await requete(urlApi('/api/echanges/appels/entrants'))).flush([]);
      (await requete(FIL_URL)).flush({}, { status: 404, statusText: 'Introuvable' });
      await stable(fixture);
      fixture.destroy();
      jasmine.clock().tick(30_000);
      expect(http.match(API).length).toBe(0);
    });
  });
});
