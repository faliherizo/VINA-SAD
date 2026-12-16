import { provideHttpClient } from '@angular/common/http';
import {
  HttpTestingController,
  provideHttpClientTesting,
} from '@angular/common/http/testing';
import { TestBed } from '@angular/core/testing';

import { ContexteUtilisateur } from '../../noyau/contexte-utilisateur';
import { SectionDAide, ServiceAide } from './service-aide';
import { commeLApi } from '../../noyau/reponses-de-l-api.spec';

/**
 * Mode d'emploi et guide d'usage, côté interface.
 *
 * <p>Ce qui se vérifie ici est le <strong>classement</strong> — le guide de son propre métier
 * d'abord, les autres ensuite, les questions courantes à part — et le message d'échec. Un mode
 * d'emploi qui commence par celui d'un autre métier ne se lit pas ; une erreur qui n'oriente vers
 * rien laisse la personne devant un écran immobile.
 */
describe('Service du mode d’emploi', () => {
  const sections: SectionDAide[] = commeLApi<SectionDAide[]>([
    {
      titre: 'Suivre sa cohorte au quotidien',
      pourQui: 'Intervenante',
      roles: ['ROLE_TS_INTERVENANT'],
      contenu: 'Commencer par le tableau de bord.',
      module: 'telesurveillance',
      surface: null,
      ecran: null, langue: 'fr',
    },
    {
      titre: 'Mettre un appareil en service',
      pourQui: 'Magasinier',
      roles: ['ROLE_TS_PARC'],
      contenu: 'Écran Parc.',
      module: 'objets-connectes',
      surface: null,
      ecran: null, langue: 'fr',
    },
    {
      titre: 'Les appels sont-ils enregistrés ?',
      pourQui: 'Tout le monde',
      roles: [],
      contenu: 'Jamais.',
      module: 'communication',
      surface: null,
      ecran: null, langue: 'fr',
    },
    {
      titre: 'Tableau de bord populationnel',
      pourQui: 'Intervenante, pilote clinique',
      roles: [],
      contenu: 'À quoi sert l’écran — Les alertes ouvertes.',
      module: 'telesurveillance',
      surface: 'WEB',
      ecran: '/tableau-bord', langue: 'fr',
    },
    {
      titre: 'Mes mesures',
      pourQui: 'Personne suivie',
      roles: [],
      contenu: 'Saisir une mesure — Envoyer.',
      module: 'telesurveillance',
      surface: 'MOBILE',
      ecran: 'taches', langue: 'fr',
    },
  ]);

  let service: ServiceAide;
  let serveur: HttpTestingController;
  let contexte: ContexteUtilisateur;

  beforeEach(() => {
    TestBed.configureTestingModule({
      providers: [provideHttpClient(), provideHttpClientTesting()],
    });
    service = TestBed.inject(ServiceAide);
    serveur = TestBed.inject(HttpTestingController);
    contexte = TestBed.inject(ContexteUtilisateur);
    contexte.definir({
      identifiant: 'inf.tremblay',
      nomAffichage: 'Louise Tremblay',
      etablissement: 'SQ-CN',
      nomEtablissement: 'Santé Québec Capitale-Nationale',
      roles: ['ROLE_TS_INTERVENANT'],
    });
  });

  afterEach(() => serveur.verify());

  async function charger(): Promise<void> {
    const promesse = service.charger();
    serveur.expectOne('/api/aide').flush(sections);
    await promesse;
  }

  it('met en tête le guide du métier de la personne', async () => {
    await charger();

    expect(service.sectionsDuMetier().map((section) => section.titre))
      .toEqual(['Suivre sa cohorte au quotidien']);
  });

  it('garde les autres métiers lisibles, à part', async () => {
    // Lisible par tous, et c'est voulu : savoir ce que le magasinier a déjà fait explique pourquoi
    // un appareil n'est pas encore apparié.
    await charger();

    expect(service.autresSections().map((section) => section.titre))
      .toEqual(['Mettre un appareil en service']);
  });

  it('range à part ce qui ne nomme aucun métier', async () => {
    await charger();

    expect(service.questionsCourantes().map((section) => section.titre))
      .toEqual(['Les appels sont-ils enregistrés ?']);
  });

  it('FONC-S10 — range les sections d’écran à part, et retrouve celle d’un écran web', async () => {
    await charger();

    expect(service.ecransWeb().map((section) => section.ecran)).toEqual(['/tableau-bord']);
    expect(service.sectionDeLEcran('/tableau-bord')?.titre).toBe('Tableau de bord populationnel');
    // L'onglet mobile n'est pas une section de l'interface web.
    expect(service.sectionDeLEcran('taches')).toBeUndefined();
    expect(service.sectionDeLEcran(undefined)).toBeUndefined();
    // Une section d'écran ne se mêle ni aux parcours ni aux questions courantes.
    expect(service.questionsCourantes().map((section) => section.titre))
      .not.toContain('Tableau de bord populationnel');
  });

  it('pose la question élaguée et rend la réponse du guide', async () => {
    const promesse = service.poser('  Comment escalader une alerte ?  ');

    const requete = serveur.expectOne('/api/aide/questions');
    expect(requete.request.body).toEqual({ question: 'Comment escalader une alerte ?' });
    requete.flush({
      texte: 'Le bouton Escalader demande un motif.',
      sources: ['Suivre sa cohorte au quotidien'],
      issue: 'EXPLIQUEE',
      signature: 'Guide local',
    });
    await promesse;

    expect(service.reponse()?.issue).toBe('EXPLIQUEE');
    expect(service.echec()).toBeNull();
    expect(service.enCours()).toBeFalse();
  });

  it('distingue une question trop longue d’une panne du guide', async () => {
    // Deux causes, deux gestes : l'une se corrige en reformulant, l'autre en attendant. Les
    // confondre ferait raccourcir sa question à quelqu'un dont le service est simplement tombé.
    const promesse = service.poser('a'.repeat(600));
    serveur.expectOne('/api/aide/questions').flush({}, { status: 400, statusText: 'Bad Request' });
    await promesse;

    expect(service.echec()).toContain('trop longue');
  });

  it('renvoie au mode d’emploi lorsque le guide ne répond pas', async () => {
    // C'est la différence avec l'assistant du domicile, dont l'issue était d'écrire à l'équipe :
    // ici le mode d'emploi reste juste en dessous, et c'est ce qu'il faut dire.
    const promesse = service.poser('Comment escalader ?');
    serveur.expectOne('/api/aide/questions').flush({}, { status: 500, statusText: 'x' });
    await promesse;

    expect(service.echec()).toContain('mode d’emploi');
  });

  it('efface la réponse précédente avant d’en demander une autre', async () => {
    const premiere = service.poser('Première question ?');
    serveur.expectOne('/api/aide/questions').flush({
      texte: 'Réponse', sources: ['Suivre sa cohorte au quotidien'], issue: 'EXPLIQUEE',
      signature: 'Guide local',
    });
    await premiere;

    const seconde = service.poser('Deuxième question ?');
    expect(service.reponse()).toBeNull();
    expect(service.enCours()).toBeTrue();
    serveur.expectOne('/api/aide/questions').flush({
      texte: 'Réponse', sources: ['Suivre sa cohorte au quotidien'], issue: 'EXPLIQUEE',
      signature: 'Guide local',
    });
    await seconde;
  });

  it('oublie la réponse à la demande', async () => {
    const promesse = service.poser('Comment escalader ?');
    serveur.expectOne('/api/aide/questions').flush({
      texte: 'Réponse', sources: ['Suivre sa cohorte au quotidien'], issue: 'EXPLIQUEE',
      signature: 'Guide local',
    });
    await promesse;

    service.oublier();

    expect(service.reponse()).toBeNull();
    expect(service.echec()).toBeNull();
  });
});
