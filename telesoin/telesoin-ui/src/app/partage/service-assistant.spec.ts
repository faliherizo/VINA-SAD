import { provideHttpClient } from '@angular/common/http';
import {
  HttpTestingController,
  provideHttpClientTesting,
} from '@angular/common/http/testing';
import { TestBed } from '@angular/core/testing';

import { ReponseAssistant, ServiceAssistant } from './service-assistant';

/**
 * Aide automatisée — ce que l'écran dit quand le serveur ne répond pas comme prévu.
 *
 * <p>Les réponses réussies sont éprouvées de bout en bout. Ce qui ne l'est pas, et qui compte
 * davantage, c'est ce qui arrive à une personne seule chez elle lorsque quelque chose échoue :
 * un message qui la laisse sans issue est ici pire qu'ailleurs, parce qu'il n'y a personne à côté
 * d'elle pour lui dire quoi faire.
 *
 * <p>La distinction éprouvée en premier — refus contre panne — n'est pas une nuance de vocabulaire.
 * Une panne s'attend ; un consentement manquant se corrige, et par la personne elle-même.
 */
describe('Service de l’aide automatisée', () => {
  const USAGER = '11111111-1111-4111-8111-111111111111';
  const ADRESSE = `/api/assistant/usagers/${USAGER}/questions`;

  const reponseSourcee: ReponseAssistant = {
    texte: 'Votre saturation est attendue demain.',
    sources: ['vos mesures attendues'],
    orienteVersLEquipe: false,
    motifDOrientation: null,
    messageProposeALEquipe: null,
    signature: 'Assistant local VINA TÉLÉSOIN v1',
  };

  let service: ServiceAssistant;
  let serveur: HttpTestingController;

  beforeEach(() => {
    TestBed.configureTestingModule({
      providers: [provideHttpClient(), provideHttpClientTesting()],
    });
    service = TestBed.inject(ServiceAssistant);
    serveur = TestBed.inject(HttpTestingController);
  });

  afterEach(() => serveur.verify());

  it('rend la réponse telle que le serveur l’a produite, sans la retoucher', async () => {
    const promesse = service.poser(USAGER, '  Quand est ma prochaine mesure ?  ');

    const requete = serveur.expectOne(ADRESSE);
    // La question part élaguée : une espace de trop à la fin n'est pas une question différente.
    expect(requete.request.body).toEqual({ question: 'Quand est ma prochaine mesure ?' });
    requete.flush(reponseSourcee);
    await promesse;

    expect(service.reponse()).toEqual(reponseSourcee);
    expect(service.echec()).toBeNull();
    expect(service.enCours()).toBeFalse();
  });

  it('distingue un refus d’une panne, et dit ce que la personne peut faire', async () => {
    /*
     * Le serveur oppose un 403 tant que l'aide automatisée n'a pas été consentie sur ce dossier.
     * L'écran annonçait « ne répond pas en ce moment » — une panne, c'est-à-dire quelque chose à
     * attendre. La personne aurait réessayé sans fin, alors que la décision lui appartient.
     */
    const promesse = service.poser(USAGER, 'Quand est ma prochaine mesure ?');
    serveur.expectOne(ADRESSE).flush({}, { status: 403, statusText: 'Forbidden' });
    await promesse;

    expect(service.echec()).toContain("n'est pas autorisée sur votre dossier");
    expect(service.echec()).toContain('Mon choix sur l’aide automatisée');
    expect(service.echec()).not.toContain('ne répond pas');
  });

  it('annonce une panne comme une panne, et rappelle que l’équipe reste joignable', async () => {
    const promesse = service.poser(USAGER, 'Quand est ma prochaine mesure ?');
    serveur.expectOne(ADRESSE).flush({}, { status: 500, statusText: 'x' });
    await promesse;

    expect(service.echec()).toContain('ne répond pas en ce moment');
    // Sans issue nommée, la personne reste devant un écran qui ne bouge pas.
    expect(service.echec()).toContain('écrivez-lui ci-dessous');
  });

  it('efface la réponse précédente avant d’en demander une autre', async () => {
    // Laisser l'ancienne à l'écran pendant que la nouvelle arrive ferait lire une réponse pour une
    // autre question — le pire moment pour se tromper de sujet.
    const premiere = service.poser(USAGER, 'Première question ?');
    serveur.expectOne(ADRESSE).flush(reponseSourcee);
    await premiere;
    expect(service.reponse()).not.toBeNull();

    const seconde = service.poser(USAGER, 'Deuxième question ?');
    expect(service.reponse()).toBeNull();
    expect(service.enCours()).toBeTrue();
    serveur.expectOne(ADRESSE).flush(reponseSourcee);
    await seconde;
  });

  it('transmet à l’équipe le message que l’assistant a rédigé', async () => {
    const promesse = service.transmettreALEquipe(USAGER, '  Je suis essoufflée depuis hier.  ');

    const requete = serveur.expectOne(`/api/communication/usagers/${USAGER}/messages`);
    expect(requete.request.method).toBe('POST');
    expect(requete.request.body).toEqual({ contenu: 'Je suis essoufflée depuis hier.' });
    requete.flush({});

    expect(await promesse).toBeTrue();
  });

  it('dit clairement qu’un message n’est pas parti, plutôt que de le laisser croire', async () => {
    // Un message de santé que la personne croit envoyé et qui n'est jamais arrivé est le défaut le
    // plus grave de cet écran : elle attend une réponse qui ne viendra pas.
    const promesse = service.transmettreALEquipe(USAGER, 'Je suis essoufflée.');
    serveur.expectOne(`/api/communication/usagers/${USAGER}/messages`)
      .flush({}, { status: 500, statusText: 'x' });

    expect(await promesse).toBeFalse();
    expect(service.echec()).toContain("n'est pas parti");
  });

  it('oublie la réponse à la demande, pour qui lit l’écran ensuite', async () => {
    // En milieu de vie, la tablette passe d'une chambre à l'autre : ce qui reste à l'écran se lit.
    const promesse = service.poser(USAGER, 'Quand est ma prochaine mesure ?');
    serveur.expectOne(ADRESSE).flush(reponseSourcee);
    await promesse;

    service.oublier();

    expect(service.reponse()).toBeNull();
    expect(service.echec()).toBeNull();
  });
});
