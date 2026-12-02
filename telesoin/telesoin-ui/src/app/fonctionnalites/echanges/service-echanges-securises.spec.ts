import { provideHttpClient } from '@angular/common/http';
import { HttpTestingController, provideHttpClientTesting } from '@angular/common/http/testing';
import { TestBed } from '@angular/core/testing';

import { urlApi } from '../../noyau/configuration';
import { SANS_ANNONCE } from '../../noyau/sans-annonce';
import { ServiceEchangesSecurises } from './service-echanges-securises';

/** Addenda 1, Q35 (ADR-0182) : chaque geste des échanges part à son adresse, rien n'est décidé ici. */
describe('Service des échanges sécurisés', () => {
  let service: ServiceEchangesSecurises;
  let http: HttpTestingController;
  const FIL = urlApi('/api/echanges/fils/f%201');

  beforeEach(() => {
    TestBed.configureTestingModule({ providers: [provideHttpClient(), provideHttpClientTesting()] });
    service = TestBed.inject(ServiceEchangesSecurises);
    http = TestBed.inject(HttpTestingController);
  });

  afterEach(() => http.verify());

  async function attendre<T>(promesse: Promise<T>, url: string, methode: string, corps?: unknown): Promise<T> {
    const requete = http.expectOne((une) => une.urlWithParams === url && une.method === methode);
    if (corps !== undefined) expect(requete.request.body).toEqual(corps);
    requete.flush({ ok: true });
    return promesse;
  }

  it('relève les discussions et lit un fil, en fond sans compter comme activité ni annoncer d\'échec', async () => {
    const premierPlan = service.discussions();
    const lue = http.expectOne(urlApi('/api/echanges'));
    expect(lue.request.context.get(SANS_ANNONCE)).toBeFalse();
    lue.flush({});
    await premierPlan;
    const fond = service.discussions(true);
    const requete = http.expectOne(urlApi('/api/echanges'));
    expect(requete.request.headers.has('X-Telesoin-Arriere-Plan')).toBeTrue();
    expect(requete.request.context.get(SANS_ANNONCE)).toBeTrue();
    requete.flush({});
    await fond;
    await attendre(service.lireLeFil('f 1'), FIL, 'GET');
    const filEnFond = service.lireLeFil('f 1', true);
    const lecture = http.expectOne(FIL);
    expect(lecture.request.headers.has('X-Telesoin-Arriere-Plan')).toBeTrue();
    expect(lecture.request.context.get(SANS_ANNONCE)).toBeTrue();
    lecture.flush({});
    await filEnFond;
    await attendre(service.marquerLu('f 1'), `${FIL}/lecture`, 'POST', {});
  });

  it('envoie en JSON sans fichier, en multipartie avec des fichiers', async () => {
    await attendre(service.envoyer('f 1', { texte: 'Bonjour' }), `${FIL}/messages`, 'POST',
      { texte: 'Bonjour', priveA: null, repondA: null });
    const fichier = new File(['%PDF-1.7'], 'plaie.pdf');
    const envoi = service.envoyer('f 1', { texte: 'Voir', priveA: 'inf.roy', repondA: 'm-1' }, [fichier]);
    const requete = http.expectOne(`${FIL}/messages/avec-pieces`);
    const formulaire = requete.request.body as FormData;
    expect(formulaire.get('texte')).toBe('Voir');
    expect(formulaire.get('priveA')).toBe('inf.roy');
    expect(formulaire.get('repondA')).toBe('m-1');
    expect((formulaire.get('fichiers') as File).name).toBe('plaie.pdf');
    requete.flush({});
    await envoi;
    const sansAdresse = service.envoyer('f 1', { texte: '' }, [fichier]);
    const seule = http.expectOne(`${FIL}/messages/avec-pieces`);
    expect((seule.request.body as FormData).has('priveA')).toBeFalse();
    expect((seule.request.body as FormData).has('repondA')).toBeFalse();
    seule.flush({});
    await sansAdresse;
  });

  it('modifie, supprime, réagit et télécharge une pièce', async () => {
    await attendre(service.modifier('f 1', 'm 1', 'Neuf'), `${FIL}/messages/m%201`, 'PUT', { texte: 'Neuf' });
    await attendre(service.supprimer('f 1', 'm 1'), `${FIL}/messages/m%201/suppression`, 'POST', {});
    await attendre(service.reagir('f 1', 'm 1', 'merci'), `${FIL}/messages/m%201/reactions`, 'POST', { reaction: 'merci' });
    const piece = service.piece('f 1', 'p 1');
    const requete = http.expectOne(`${FIL}/pieces/p%201/contenu`);
    expect(requete.request.responseType).toBe('blob');
    requete.flush(new Blob(['x']));
    expect(await piece).toBeInstanceOf(Blob);
  });

  it('lit l’annuaire, cherche, crée un groupe, ouvre un fil à deux', async () => {
    await attendre(service.annuaire(), urlApi('/api/echanges/annuaire'), 'GET');
    await attendre(service.rechercher(' plaie '), urlApi('/api/echanges/recherche?q=plaie'), 'GET');
    await attendre(service.creerUnGroupe(' Comité ', ['inf.roy']), urlApi('/api/echanges/groupes'), 'POST',
      { nom: 'Comité', membres: ['inf.roy'] });
    await attendre(service.ouvrirADeux('inf.roy'), urlApi('/api/echanges/a-deux'), 'POST', { compte: 'inf.roy' });
  });

  it('compose le groupe : inviter, changer un rôle, retirer, archiver', async () => {
    await attendre(service.inviter('f 1', 'inf.roy', 'MEMBRE'), `${FIL}/participants`, 'POST',
      { compte: 'inf.roy', role: 'MEMBRE' });
    await attendre(service.changerLeRole('f 1', 'inf roy', 'MODERATEUR'), `${FIL}/participants/inf%20roy/role`, 'PUT',
      { role: 'MODERATEUR' });
    await attendre(service.retirer('f 1', 'inf roy'), `${FIL}/participants/inf%20roy/retrait`, 'POST', {});
    await attendre(service.archiver('f 1'), `${FIL}/archivage`, 'POST', {});
  });

  it('lance, rejoint, quitte et laisse sonner un appel de fil', async () => {
    await attendre(service.lancer('f 1', true), `${FIL}/appels`, 'POST', { avecVideo: true });
    await attendre(service.rejoindre('f 1', 'a 1'), `${FIL}/appels/a%201/entree`, 'POST', {});
    await attendre(service.quitter('f 1', 'a 1'), `${FIL}/appels/a%201/sortie`, 'POST', {});
    await attendre(service.ignorer('f 1', 'a 1'), `${FIL}/appels/a%201/refus`, 'POST', {});
    const entrants = service.entrants();
    const requete = http.expectOne(urlApi('/api/echanges/appels/entrants'));
    expect(requete.request.headers.has('X-Telesoin-Arriere-Plan')).toBeTrue();
    requete.flush([]);
    expect(await entrants).toEqual([]);
  });
});
