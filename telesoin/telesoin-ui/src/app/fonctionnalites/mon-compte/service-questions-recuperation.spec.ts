import { provideHttpClient } from '@angular/common/http';
import { HttpTestingController, provideHttpClientTesting } from '@angular/common/http/testing';
import { TestBed } from '@angular/core/testing';

import { ServiceQuestionsDeRecuperation } from './service-questions-recuperation';

/**
 * Questions de récupération — ce que l'écran retient, et surtout ce qu'il ne retient pas.
 *
 * <p>Ces questions gagent une demande de rétablissement d'accès. Ce qui compte ici n'est donc pas
 * qu'un appel HTTP parte : c'est que <strong>l'adresse ne porte aucun identifiant de compte</strong>
 * — elle ne peut désigner que celui de la session, et écrire les questions de quelqu'un d'autre
 * reviendrait à choisir le gage qu'on vérifiera ensuite soi-même — et qu'<strong>aucune réponse ne
 * survive à l'envoi</strong> dans l'état du service.
 *
 * <p>Le second point ne se voit pas à la lecture du code : un service qui conserverait la dernière
 * rédaction pour l'afficher à nouveau paraîtrait serviable, et montrerait les réponses à qui
 * emprunte un poste laissé déverrouillé.
 */
describe('Service des questions de récupération', () => {
  const ADRESSE = '/api/questions-de-recuperation';

  /**
   * Laisse partir la requête que la précédente déclenche.
   *
   * <p>Le service relit son état <em>après</em> l'écriture : la seconde requête n'existe donc pas
   * encore à l'instant où l'on vide la première. L'attendre ici, plutôt qu'ajouter un délai,
   * distingue « pas encore partie » de « jamais partie » — et c'est ce dernier cas que ces essais
   * doivent détecter.
   */
  const laisserPartirLaSuivante = () => new Promise((suite) => setTimeout(suite, 0));

  let service: ServiceQuestionsDeRecuperation;
  let serveur: HttpTestingController;

  beforeEach(() => {
    TestBed.configureTestingModule({
      providers: [provideHttpClient(), provideHttpClientTesting()],
    });
    service = TestBed.inject(ServiceQuestionsDeRecuperation);
    serveur = TestBed.inject(HttpTestingController);
  });

  afterEach(() => serveur.verify());

  it('interroge une adresse qui ne peut désigner que le compte de la session', async () => {
    const chargement = service.charger();

    const demande = serveur.expectOne(ADRESSE);
    expect(demande.request.method).toBe('GET');
    // Aucun identifiant, ni dans le chemin, ni en paramètre : c'est ce qui rend impossible de lire
    // l'état de quelqu'un d'autre, indépendamment de ce que le serveur accepterait.
    expect(demande.request.urlWithParams).toBe(ADRESSE);
    demande.flush({ definies: true, nombre: 3 });

    await chargement;
    expect(service.etat()).toEqual({ definies: true, nombre: 3 });
  });

  it('n’écrit rien dans son état à partir des réponses envoyées', async () => {
    const rédaction = service.definir([
      { enonce: 'Le nom de ma première école', reponse: 'Saint-Élie' },
      { enonce: 'Le plat que je cuisine le mieux', reponse: 'la tourtière' },
      { enonce: 'La rue de mon ami d’enfance', reponse: 'rue des Érables' },
    ]);

    const envoi = serveur.expectOne((requete) => requete.method === 'PUT');
    expect(envoi.request.url).toBe(ADRESSE);
    envoi.flush(null);
    await laisserPartirLaSuivante();
    serveur.expectOne(ADRESSE).flush({ definies: true, nombre: 3 });

    expect(await rédaction).toBe(true);
    // Le serveur ne rend qu'un nombre ; rien de ce qui a été tapé ne doit subsister ici.
    const etatSerialise = JSON.stringify(service.etat());
    expect(etatSerialise).not.toContain('Élie');
    expect(etatSerialise).not.toContain('tourtière');
    expect(service.succes()).toContain('enregistrées');
  });

  it('relit l’état après un enregistrement plutôt que de le supposer', async () => {
    /*
     * Le serveur porte les règles — trois questions au moins, une réponse d'au moins trois
     * caractères. Poser l'état d'après ce qu'on vient d'envoyer afficherait « 5 questions » là où
     * le serveur en aurait retenu trois, et personne ne s'en apercevrait.
     */
    const rédaction = service.definir([
      { enonce: 'Une', reponse: 'oui' },
      { enonce: 'Deux', reponse: 'non' },
      { enonce: 'Trois', reponse: 'peut-être' },
    ]);

    serveur.expectOne((requete) => requete.method === 'PUT').flush(null);
    await laisserPartirLaSuivante();
    serveur.expectOne(ADRESSE).flush({ definies: true, nombre: 3 });

    await rédaction;
    expect(service.etat()?.nombre).toBe(3);
  });

  it('dit quoi corriger quand le serveur refuse, sans inventer un succès', async () => {
    const rédaction = service.definir([{ enonce: 'Une seule', reponse: 'oui' }]);

    serveur
      .expectOne((requete) => requete.method === 'PUT')
      .flush({ detail: 'Rédigez entre 3 et 5 questions.' }, { status: 400, statusText: 'Bad Request' });

    expect(await rédaction).toBe(false);
    expect(service.succes()).toBeNull();
    // Le message dit la règle, non « une erreur est survenue » : sur un formulaire qu'on vient de
    // remplir au clavier, savoir quoi corriger est tout ce qui compte.
    expect(service.echec()).toContain('trois questions');
    expect(service.enCours()).toBe(false);
  });

  it('ne laisse pas l’écran en attente quand le retrait échoue', async () => {
    const retrait = service.retirer();

    serveur
      .expectOne((requete) => requete.method === 'DELETE')
      .flush(null, { status: 503, statusText: 'Service Unavailable' });

    await retrait;
    // « enCours » gouverne l'inactivité des boutons : rester à vrai après un échec fige l'écran
    // sur une opération terminée, et la personne conclut à une panne de l'application.
    expect(service.enCours()).toBe(false);
    expect(service.echec()).toContain('Réessayez');
  });

  it('relit l’état après un retrait réussi', async () => {
    const retrait = service.retirer();

    serveur.expectOne((requete) => requete.method === 'DELETE').flush(null);
    await laisserPartirLaSuivante();
    serveur.expectOne(ADRESSE).flush({ definies: false, nombre: 0 });

    await retrait;
    expect(service.etat()).toEqual({ definies: false, nombre: 0 });
    expect(service.echec()).toBeNull();
  });
});
