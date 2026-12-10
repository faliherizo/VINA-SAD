import { provideHttpClient } from '@angular/common/http';
import { HttpTestingController, provideHttpClientTesting } from '@angular/common/http/testing';
import { TestBed } from '@angular/core/testing';

import { Notifications } from '../../noyau/notifications';
import { Page } from '../../partage/modeles-pagination';
import { ServiceTaches, VueHistorique, VueTache, VueTransition } from './service-taches';

/**
 * La file des tâches, côté interface.
 *
 * <p>Ce qui se vérifie ici échappe aux tests de bout en bout : le filtre et le tri sont demandés au
 * serveur, jamais appliqués sur la page déjà reçue. Trier localement donnerait une file juste page
 * par page et fausse dans l'ensemble — la tâche la plus urgente pourrait se trouver en page trois,
 * et l'écran paraîtrait parfaitement normal.
 *
 * <p>L'autre point sensible est le chargement progressif : changer un filtre recharge la page zéro,
 * qui doit <strong>remplacer</strong> l'accumulation. Empiler laisserait les résultats du filtre
 * précédent sous les nouveaux, et l'intervenante croirait voir le résultat de son filtre.
 */
const DEMARRER: VueTransition = {
  code: 'DEMARRER',
  libelle: 'Démarrer',
  motifExige: false,
  realisationExigee: false,
};
const ANNULER: VueTransition = {
  code: 'ANNULER',
  libelle: 'Annuler',
  motifExige: true,
  realisationExigee: false,
};
const TERMINER: VueTransition = {
  code: 'TERMINER',
  libelle: 'Terminer',
  motifExige: false,
  realisationExigee: true,
};

describe('ServiceTaches', () => {
  let service: ServiceTaches;
  let http: HttpTestingController;
  let notifications: Notifications;

  const tache: VueTache = {
    identifiant: 'T-1',
    usager: 'U-1',
    nomUsager: 'Lavoie, Jean',
    libelle: 'Rappeler pour la saturation',
    echeance: '2027-11-16T12:00:00Z',
    assigneA: 'inf.tremblay',
    equipeAssignee: null,
    etat: 'A_FAIRE',
    libelleEtat: 'À faire',
    origine: 'ALERTE',
    libelleOrigine: 'Alerte',
    enRetard: false,
    motifDeCloture: null,
    creePar: 'inf.tremblay',
    creeeA: '2027-11-15T12:00:00Z',
    etatDuCycle: 'A_FAIRE',
    transitions: [],
    motifDeReassignationExige: true,
  };

  function page(elements: readonly VueTache[], numeroPage: number, total: number): Page<VueTache> {
    return { elements, numeroPage, taillePage: 25, total };
  }

  beforeEach(() => {
    TestBed.configureTestingModule({
      providers: [provideHttpClient(), provideHttpClientTesting()],
    });
    service = TestBed.inject(ServiceTaches);
    http = TestBed.inject(HttpTestingController);
    notifications = TestBed.inject(Notifications);
  });

  afterEach(() => http.verify());

  /** Laisse la file d'attente des promesses se vider avant d'observer les requêtes émises. */
  async function laisserPartirLesRequetes(): Promise<void> {
    await new Promise((resoudre) => setTimeout(resoudre, 0));
  }

  /** Répond à la requête de file, puis à celle des compteurs si elle a été émise. */
  async function repondre(elements: readonly VueTache[], numeroPage = 0, total = 1): Promise<void> {
    await laisserPartirLesRequetes();
    http.match((requete) => requete.url.endsWith('/api/taches'))
      .forEach((requete) => requete.flush(page(elements, numeroPage, total)));
    http.match((requete) => requete.url.endsWith('/api/taches/compteurs'))
      .forEach((requete) => requete.flush({ ouvertes: 1, enRetard: 0, faitesTrenteJours: 0 }));
    await laisserPartirLesRequetes();
  }

  it('part vide, sans compteurs et sans chargement en cours', () => {
    expect(service.elements()).toEqual([]);
    expect(service.compteurs()).toBeNull();
    expect(service.enChargement()).toBeFalse();
    expect(service.total()).toBe(0);
    expect(service.resteACharger()).toBeFalse();
    expect(service.etat())
      .withContext('la file s’ouvre sur ce qui reste à faire, non sur tout l’historique')
      .toBe('A_FAIRE');
  });

  it('rafraîchir charge la première page et ses compteurs', async () => {
    const attente = service.rafraichir();
    await repondre([tache]);
    await attente;

    expect(service.elements()).toEqual([tache]);
    expect(service.total()).toBe(1);
    expect(service.compteurs()?.ouvertes).toBe(1);
    expect(service.enChargement()).toBeFalse();
  });

  it('relit les compteurs seuls pour la barre, sans charger la file (US-568)', async () => {
    const attente = service.rafraichirLesCompteurs();
    await laisserPartirLesRequetes();
    http.expectNone((requete) => requete.url.endsWith('/api/taches'));
    http.expectOne((requete) => requete.url.endsWith('/api/taches/compteurs'))
      .flush({ ouvertes: 4, enRetard: 1, faitesTrenteJours: 2 });
    await attente;

    expect(service.compteurs()?.ouvertes).toBe(4);
    expect(service.elements()).toEqual([]);
  });

  it('le filtre d’état est demandé au serveur, jamais appliqué sur la page reçue', async () => {
    const attente = service.rafraichir();
    await repondre([tache]);
    await attente;

    service.filtrerParEtat('FAITE');
    await laisserPartirLesRequetes();
    const requete = http.expectOne((appel) => appel.url.endsWith('/api/taches'));

    expect(requete.request.params.get('etat')).toBe('FAITE');
    expect(requete.request.params.get('page')).toBe('0');
    requete.flush(page([], 0, 0));
    expect(service.etat()).toBe('FAITE');
  });

  it('« toutes » retire le filtre au lieu d’envoyer une valeur vide', async () => {
    // Envoyer « etat= » ferait chercher au serveur un état nommé chaîne vide, et la file
    // reviendrait vide sans que rien ne l’explique.
    service.filtrerParEtat(null);
    await laisserPartirLesRequetes();
    const requete = http.expectOne((appel) => appel.url.endsWith('/api/taches'));

    expect(requete.request.params.has('etat')).toBeFalse();
    requete.flush(page([], 0, 0));
  });

  it('le filtre « en retard » bascule et se transmet au serveur', async () => {
    service.basculerLeRetard();
    await laisserPartirLesRequetes();
    const premiere = http.expectOne((appel) => appel.url.endsWith('/api/taches'));
    expect(premiere.request.params.get('enRetard')).toBe('true');
    premiere.flush(page([], 0, 0));
    expect(service.enRetardSeulement()).toBeTrue();

    service.basculerLeRetard();
    await laisserPartirLesRequetes();
    const seconde = http.expectOne((appel) => appel.url.endsWith('/api/taches'));
    expect(seconde.request.params.has('enRetard')).toBeFalse();
    seconde.flush(page([], 0, 0));
    expect(service.enRetardSeulement()).toBeFalse();
  });

  it('la page suivante s’ajoute ; un rechargement de la première remplace', async () => {
    const premiere = service.rafraichir();
    await repondre([tache], 0, 30);
    await premiere;
    expect(service.resteACharger()).toBeTrue();

    const suite = service.chargerLaSuite();
    await laisserPartirLesRequetes();
    const requete = http.expectOne((appel) => appel.url.endsWith('/api/taches'));
    expect(requete.request.params.get('page')).toBe('1');
    requete.flush(page([{ ...tache, identifiant: 'T-2' }], 1, 30));
    await suite;

    expect(service.elements().map((ligne) => ligne.identifiant)).toEqual(['T-1', 'T-2']);
    expect(service.nombreCharges()).toBe(2);

    service.filtrerParEtat('FAITE');
    await laisserPartirLesRequetes();
    http.expectOne((appel) => appel.url.endsWith('/api/taches'))
      .flush(page([{ ...tache, identifiant: 'T-9' }], 0, 1));
    await laisserPartirLesRequetes();

    expect(service.elements().map((ligne) => ligne.identifiant))
      .withContext('changer de filtre ne laisse pas les résultats précédents dessous')
      .toEqual(['T-9']);
  });

  it('ne demande pas de suite quand il n’y en a plus', async () => {
    const attente = service.rafraichir();
    await repondre([tache], 0, 1);
    await attente;

    await service.chargerLaSuite();

    expect(service.resteACharger()).toBeFalse();
  });

  it('une action réussie confirme, puis recharge la file', async () => {
    const attente = service.transiter('T-1', DEMARRER);
    await laisserPartirLesRequetes();
    const requete = http.expectOne((appel) => appel.url.endsWith('/api/taches/T-1/transitions/DEMARRER'));
    expect(requete.request.body).toEqual({});
    requete.flush({});
    await repondre([{ ...tache, etat: 'EN_COURS' }]);

    expect(await attente).toBeTrue();
    expect(notifications.messages().map((message) => message.titre)).toContain('Démarrer : fait.');
    expect(service.elements()[0].etat).toBe('EN_COURS');
  });

  it('une transition à motif transmet son motif : sans lui, on ignore si le travail a été écarté ou oublié',
    async () => {
      const attente = service.transiter('T-1', ANNULER, 'Usager rappelé autrement');
      await laisserPartirLesRequetes();
      const requete = http.expectOne((appel) => appel.url.endsWith('/api/taches/T-1/transitions/ANNULER'));

      expect(requete.request.body).toEqual({ motif: 'Usager rappelé autrement' });
      requete.flush({});
      await repondre([tache]);
      expect(await attente).toBeTrue();
    });

  it('une réassignation transmet la personne visée et son motif', async () => {
    const attente = service.reassigner('T-1', 'inf.gagnon', 'Absence de l’infirmière');
    await laisserPartirLesRequetes();
    const requete = http.expectOne((appel) => appel.url.endsWith('/api/taches/T-1/reassignation'));

    expect(requete.request.body).toEqual({ assigneA: 'inf.gagnon', motif: 'Absence de l’infirmière' });
    requete.flush({});
    await repondre([tache]);
    expect(await attente).toBeTrue();
  });

  it('cherche les porteurs par la saisie, et propose leur nom en retenant leur identifiant', async () => {
    const attente = service.chercherDesPorteurs('gag');
    const requete = http.expectOne((appel) => appel.url.endsWith('/api/taches/porteurs'));

    expect(requete.request.params.get('saisie')).toBe('gag');
    requete.flush([{ identifiant: 'inf.gagnon', nom: 'Émilie Gagnon' }]);
    expect(await attente).toEqual([{ valeur: 'inf.gagnon', libelle: 'Émilie Gagnon', details: 'inf.gagnon' }]);
  });

  it('une réassignation sans motif, là où il n’est pas exigé, ne transmet que la personne', async () => {
    const attente = service.reassigner('T-1', 'inf.gagnon');
    await laisserPartirLesRequetes();
    const requete = http.expectOne((appel) => appel.url.endsWith('/api/taches/T-1/reassignation'));

    expect(requete.request.body).toEqual({ assigneA: 'inf.gagnon' });
    requete.flush({});
    await repondre([tache]);
    expect(await attente).toBeTrue();
  });

  it('une ouverture transmet l’usager, le libellé et l’échéance', async () => {
    const attente = service.ouvrir('U-1', 'Rappeler', '2027-11-16T12:00:00Z');
    await laisserPartirLesRequetes();
    const requete = http.expectOne((appel) => appel.url.endsWith('/api/taches')
      && appel.method === 'POST');

    expect(requete.request.body)
      .toEqual({ usager: 'U-1', libelle: 'Rappeler', echeance: '2027-11-16T12:00:00Z' });
    requete.flush({});
    await repondre([tache]);
    expect(await attente).toBeTrue();
  });

  it('une action refusée laisse la file inchangée et ne confirme rien', async () => {
    /*
     * L'intercepteur d'erreurs a déjà expliqué le refus. Ajouter ici un message de succès, ou
     * vider la file, ferait croire que le geste a porté — c'est le pire des deux.
     */
    const initial = service.rafraichir();
    await repondre([tache]);
    await initial;

    const attente = service.transiter('T-1', TERMINER);
    await laisserPartirLesRequetes();
    http.expectOne((appel) => appel.url.endsWith('/api/taches/T-1/transitions/TERMINER'))
      .flush('Refusé', { status: 403, statusText: 'Forbidden' });

    expect(await attente).toBeFalse();
    expect(service.elements()).toEqual([tache]);
    expect(notifications.messages()).toEqual([]);
  });

  it('des compteurs refusés retombent à « inconnus » plutôt qu’à zéro', async () => {
    // Afficher zéro alerte en attente parce que la lecture a échoué serait un mensonge lisible
    // comme une bonne nouvelle.
    const attente = service.rafraichir();
    await laisserPartirLesRequetes();
    http.match((appel) => appel.url.endsWith('/api/taches'))
      .forEach((requete) => requete.flush(page([tache], 0, 1)));
    http.expectOne((appel) => appel.url.endsWith('/api/taches/compteurs'))
      .flush('Refusé', { status: 403, statusText: 'Forbidden' });
    await attente;

    expect(service.compteurs()).toBeNull();
  });

  it('une file refusée laisse le service utilisable', async () => {
    const attente = service.rafraichir();
    await laisserPartirLesRequetes();
    http.match((appel) => appel.url.endsWith('/api/taches'))
      .forEach((requete) => requete.flush('Refusé', { status: 403, statusText: 'Forbidden' }));
    http.match((appel) => appel.url.endsWith('/api/taches/compteurs'))
      .forEach((requete) => requete.flush({ ouvertes: 0, enRetard: 0, faitesTrenteJours: 0 }));
    await attente;

    expect(service.elements()).toEqual([]);
    expect(service.enChargement())
      .withContext('un chargement qui ne se termine jamais bloque l’écran sur son voile')
      .toBeFalse();
  });
  it('lit l’historique d’une tâche à la demande, sans toucher à la file', async () => {
    const historique: VueHistorique = {
      complet: true,
      transitions: [
        {
          nature: 'OUVERTURE', intervenantAvant: null, intervenantApres: null,
          de: null, libelleDe: null, vers: 'A_FAIRE', libelleVers: 'À faire', transition: null,
          libelleTransition: null, versionDuCycle: 1, auteur: 'inf.tremblay',
          survenueA: '2027-11-15T12:00:00Z', motif: null, realisation: null,
        },
        {
          nature: 'REASSIGNATION', intervenantAvant: 'inf.tremblay', intervenantApres: 'inf.lavoie',
          de: 'A_FAIRE', libelleDe: 'À faire', vers: 'A_FAIRE', libelleVers: 'À faire', transition: null,
          libelleTransition: null, versionDuCycle: 1, auteur: 'chef.equipe',
          survenueA: '2027-11-15T12:30:00Z', motif: 'Absence', realisation: null,
        },
        {
          nature: 'TRANSITION', intervenantAvant: null, intervenantApres: null,
          de: 'A_FAIRE', libelleDe: 'À faire', vers: 'ANNULEE', libelleVers: 'Annulée',
          transition: 'ANNULER', libelleTransition: 'Annuler', versionDuCycle: 1,
          auteur: 'inf.tremblay', survenueA: '2027-11-15T13:00:00Z', motif: 'Doublon', realisation: null,
        },
      ],
    };
    const attente = service.historique('T 1');
    await laisserPartirLesRequetes();
    const requete = http.expectOne((appel) => appel.url.endsWith('/api/taches/T%201/historique'));
    expect(requete.request.method).toBe('GET');
    requete.flush(historique);

    expect(await attente).toEqual(historique);
    expect(service.elements()).toEqual([]);
  });

  it('un historique refusé rend « null », sans rejet : l’intercepteur a déjà expliqué', async () => {
    const attente = service.historique('T-1');
    await laisserPartirLesRequetes();
    http.expectOne((appel) => appel.url.endsWith('/api/taches/T-1/historique'))
      .flush('Refusé', { status: 403, statusText: 'Forbidden' });

    expect(await attente).toBeNull();
  });

  describe('achever en documentant la réalisation (Devis 5.7)', () => {
    const realisation = {
      constat: 'Usager joint, saturation stable',
      dureeEnMinutes: 20,
      realiseeLe: '2027-11-15T06:30',
    };

    it('envoie la note avec la transition, confirme et rafraîchit la file', async () => {
      const attente = service.achever('T 1', TERMINER, realisation);
      await laisserPartirLesRequetes();
      const requete = http.expectOne((appel) =>
        appel.url.endsWith('/api/taches/T%201/transitions/TERMINER'),
      );
      expect(requete.request.method).toBe('POST');
      expect(requete.request.body).toEqual({ realisation });
      requete.flush(null, { status: 204, statusText: 'No Content' });
      await repondre([tache]);

      expect(await attente).toBeNull();
      expect(notifications.messages().map((message) => message.titre)).toEqual([
        'Terminer : fait, réalisation consignée.',
      ]);
    });

    it('rend en clair la raison du refus rédigée par le serveur, sans rien confirmer', async () => {
      const attente = service.achever('T-1', TERMINER, realisation);
      await laisserPartirLesRequetes();
      http
        .expectOne((appel) => appel.url.endsWith('/api/taches/T-1/transitions/TERMINER'))
        .flush(
          { detail: 'La réalisation ne peut pas être datée dans le futur.' },
          { status: 422, statusText: 'Unprocessable Entity' },
        );

      expect(await attente).toBe('La réalisation ne peut pas être datée dans le futur.');
      expect(notifications.messages()).toEqual([]);
    });

    it('à défaut de raison, dit quoi faire plutôt que de se taire', async () => {
      for (const corps of [null, { detail: '   ' }, { detail: 12 }]) {
        const attente = service.achever('T-1', TERMINER, realisation);
        await laisserPartirLesRequetes();
        http
          .expectOne((appel) => appel.url.endsWith('/api/taches/T-1/transitions/TERMINER'))
          .flush(corps, { status: 500, statusText: 'Server Error' });

        expect(await attente).toContain('Vérifiez la saisie');
      }
    });

    it('un échec sans réponse du serveur dit aussi quoi faire', async () => {
      const attente = service.achever('T-1', TERMINER, realisation);
      await laisserPartirLesRequetes();
      http
        .expectOne((appel) => appel.url.endsWith('/api/taches/T-1/transitions/TERMINER'))
        .error(new ProgressEvent('error'));

      expect(await attente).toContain('Vérifiez la saisie');
    });
  });
});
