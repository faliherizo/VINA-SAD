import { TestBed } from '@angular/core/testing';

import { DUREE_D_AFFICHAGE_MS, Notifications } from './notifications';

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

  for (const ton of ['succes', 'information', 'avertissement', 'erreur'] as const) {
    it(`ferme seul un message « ${ton} » au bout de trois secondes, sans qu'on ait à le fermer`, () => {
      notifications.publier(ton, 'Message');

      jasmine.clock().tick(DUREE_D_AFFICHAGE_MS - 1);
      expect(notifications.messages().length)
        .withContext('un message qui part trop tôt n’a pas été lu')
        .toBe(1);

      jasmine.clock().tick(1);
      expect(notifications.messages()).toEqual([]);
    });
  }

  it('ne dépasse jamais trois secondes', () => {
    expect(DUREE_D_AFFICHAGE_MS).toBe(3_000);
  });

  it('garde affiché le message suspendu, puis le ferme trois secondes après la reprise', () => {
    notifications.erreur('Enregistrement refusé');
    const identifiant = notifications.messages()[0].identifiant;

    jasmine.clock().tick(2_000);
    notifications.suspendre(identifiant);
    jasmine.clock().tick(600_000);
    expect(notifications.messages().length).withContext('survolé ou focalisé, il reste').toBe(1);

    notifications.reprendre(identifiant);
    jasmine.clock().tick(DUREE_D_AFFICHAGE_MS - 1);
    expect(notifications.messages().length).withContext('le compte repart entier').toBe(1);
    jasmine.clock().tick(1);
    expect(notifications.messages()).toEqual([]);
  });

  it('reprendre un message déjà fermé ne le fait pas revenir ni ne ferme un autre', () => {
    notifications.erreur('Fermé');
    const ferme = notifications.messages()[0].identifiant;
    notifications.fermer(ferme);
    notifications.erreur('Ouvert');

    notifications.reprendre(ferme);
    jasmine.clock().tick(DUREE_D_AFFICHAGE_MS - 1);

    expect(notifications.messages().map((m) => m.titre)).toEqual(['Ouvert']);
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
      .toBe('avertissement');
  });
});
