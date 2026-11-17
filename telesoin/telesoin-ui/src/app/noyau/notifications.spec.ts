import { TestBed } from '@angular/core/testing';

import { Notifications } from './notifications';

/**
 * La pile de messages présentés à l'utilisateur.
 *
 * Le plafond de trois messages n'est pas cosmétique : la pile occupe un coin de l'écran, et un
 * quatrième message recouvrirait la commande qu'il surplombe. Aucun contrôle de mise en page ne
 * détecte ce défaut, puisqu'ils examinent des écrans au repos — c'est donc ici qu'il se vérifie.
 */
describe('Notifications', () => {
  let notifications: Notifications;

  beforeEach(() => {
    // L'application est sans zone : `fakeAsync` n'est pas disponible. L'horloge de Jasmine
    // remplace `setTimeout`, ce qui suffit — la temporisation des messages n'en dépend d'aucune
    // autre.
    jasmine.clock().install();
    TestBed.configureTestingModule({});
    notifications = TestBed.inject(Notifications);
  });

  afterEach(() => jasmine.clock().uninstall());

  it('part sans aucun message', () => {
    expect(notifications.messages()).toEqual([]);
  });

  it("n'empile jamais plus de trois messages : le quatrième chasse le plus ancien", () => {
    notifications.erreur('Premier');
    notifications.erreur('Deuxième');
    notifications.erreur('Troisième');
    notifications.erreur('Quatrième');

    expect(notifications.messages().length).toBe(3);
    expect(notifications.messages().map((m) => m.titre)).toEqual([
      'Deuxième',
      'Troisième',
      'Quatrième',
    ]);
  });

  it('donne à chaque message un identifiant distinct', () => {
    notifications.succes('A');
    notifications.succes('B');

    const identifiants = notifications.messages().map((m) => m.identifiant);
    expect(new Set(identifiants).size).toBe(identifiants.length);
  });

  it('ferme le message désigné et laisse les autres', () => {
    notifications.erreur('À garder');
    notifications.erreur('À fermer');
    const aFermer = notifications.messages()[1].identifiant;

    notifications.fermer(aFermer);

    expect(notifications.messages().map((m) => m.titre)).toEqual(['À garder']);
  });

  it("fermer un identifiant inconnu ne retire rien", () => {
    notifications.erreur('Seul');

    notifications.fermer(9999);

    expect(notifications.messages().length).toBe(1);
  });

  it('efface un succès au bout de six secondes', () => {
    notifications.succes('Enregistré');

    jasmine.clock().tick(5_999);
    expect(notifications.messages().length)
      .withContext('un message qui part trop tôt n’a pas été lu')
      .toBe(1);

    jasmine.clock().tick(1);
    expect(notifications.messages()).toEqual([]);
  });

  it("laisse une erreur affichée jusqu'à ce qu'on la ferme", () => {
    // Une erreur demande souvent une action : disparaître avant d'avoir été lue serait pire
    // qu'encombrer l'écran.
    notifications.erreur('Enregistrement refusé');

    jasmine.clock().tick(600_000);

    expect(notifications.messages().length).toBe(1);
  });

  it('garde un avertissement deux fois plus longtemps qu’un succès', () => {
    notifications.avertissement('Caméra absente');

    jasmine.clock().tick(6_000);
    expect(notifications.messages().length).toBe(1);

    jasmine.clock().tick(6_000);
    expect(notifications.messages()).toEqual([]);
  });

  it("un avis qui mène quelque part porte son chemin et le libellé de l'action", () => {
    // Un avis qui annonce sans conduire oblige à chercher l'écran soi-même — et, le plus souvent,
    // à ne rien faire.
    notifications.information('Nouveau message', 'De Louise Tremblay', {
      chemin: '/messagerie',
      libelle: 'Ouvrir la conversation',
    });

    const avis = notifications.messages()[0];
    expect(avis.lien).toBe('/messagerie');
    expect(avis.libelleDuLien).toBe('Ouvrir la conversation');
    expect(avis.ton)
      .withContext('un avis actionnable qui s’efface en six secondes disparaît avant la décision')
      .toBe('avertissement');

    jasmine.clock().tick(12_000);
  });
});
