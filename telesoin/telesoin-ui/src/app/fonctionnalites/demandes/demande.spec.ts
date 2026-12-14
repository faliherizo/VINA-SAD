import { provideHttpClient } from '@angular/common/http';
import { HttpTestingController, provideHttpClientTesting } from '@angular/common/http/testing';
import { ComponentFixture, TestBed } from '@angular/core/testing';
import { provideRouter } from '@angular/router';

import { urlApi } from '../../noyau/configuration';
import { SANS_ANNONCE } from '../../noyau/sans-annonce';
import { ContexteUtilisateur } from '../../noyau/contexte-utilisateur';
import { Notifications } from '../../noyau/notifications';
import { DemandeDeServices } from './demande';
import { demandeDEssai } from './file-des-demandes.spec';
import { DetailDeDemande, EvenementDeDemande, Orientation } from './service-demandes';

/**
 * Une demande et son traitement (critères 2.2 à 2.6, US-574, maquette E03) : pastilles en mots, barre de gestes,
 * geste ouvert dans le flux avec le focus sur son titre et rendu au bouton d'origine, « Autres gestes » déplié sous
 * la barre, motif dit obligatoire ou facultatif, historique des trois dernières lignes dépliable.
 */
describe('Demande de services', () => {
  let fixture: ComponentFixture<DemandeDeServices>;
  let http: HttpTestingController;
  let permis: boolean;
  let succes: jasmine.Spy;
  const racine = (): HTMLElement => fixture.nativeElement as HTMLElement;
  const DEMANDE = urlApi('/api/demandes/d1');

  function evenement(nature: string, autres: Partial<EvenementDeDemande> = {}): EvenementDeDemande {
    return {
      nature,
      etat: 'RECUE',
      libelleEtat: 'Reçue',
      transition: null,
      libelleTransition: null,
      avant: null,
      apres: null,
      motif: null,
      auteur: 'commis',
      survenueA: '2027-03-01T15:00:00Z',
      consigneA: '2027-03-01T15:00:00Z',
      ...autres,
    };
  }

  function detail(autres: Partial<DetailDeDemande['demande']> = {}, plus: Partial<DetailDeDemande> = {}): DetailDeDemande {
    return {
      demande: demandeDEssai('d1', {
        urgente: true,
        echeance: '2027-03-02T15:00:00Z',
        echue: true,
        intervenant: 'inf.roy',
        transitions: [
          { code: 'PRENDRE_EN_CHARGE', libelle: 'Prendre en charge', motifExige: false },
          { code: 'SUSPENDRE', libelle: 'Suspendre', motifExige: true },
        ],
        ...autres,
      }),
      jalons: {
        reception: '2027-03-01T15:00:00Z',
        assignation: '2027-03-01T16:00:00Z',
        premiereIntervention: null,
        priseEnCharge: null,
        minutesAvantAssignation: 60,
        minutesAvantPremiereIntervention: null,
        minutesAvantPriseEnCharge: null,
      },
      historique: [
        evenement('RECEPTION'),
        evenement('ASSIGNATION', { apres: 'inf.roy' }),
        evenement('PRIORISATION', { avant: 'Régulière', apres: 'Urgente', motif: 'Plaie' }),
        evenement('TRANSITION', { libelleTransition: 'Suspendre', motif: 'Hospitalisation' }),
      ],
      plans: [{ identifiant: 'p1', usager: 'u1', type: 'PI', titre: 'Plan de soins' }],
      ...plus,
    };
  }

  function orientation(identifiant: string, autres: Partial<Orientation> = {}): Orientation {
    return {
      identifiant,
      demande: 'd1',
      nomUsager: 'Arsenault, Gérard',
      emettrice: { identifiant: 'e2', libelle: 'SAD Sud' },
      typeDeDestinataire: 'EQUIPE',
      destinataire: { identifiant: 'e1', libelle: 'SAD Nord' },
      partenaire: null,
      motif: 'Secteur',
      statut: 'PROPOSEE',
      libelleStatut: 'Proposée',
      proposeePar: 'inf.gagnon',
      proposeeA: '2027-03-01T15:00:00Z',
      reponduePar: null,
      reponduA: null,
      motifDeReponse: null,
      peutRepondre: true,
      peutRetirer: true,
      commentaires: [{ auteur: 'inf.roy', ecritA: '2027-03-01T17:00:00Z', texte: 'Vu' }],
      ...autres,
    };
  }

  async function stabiliser(): Promise<void> {
    await new Promise((resolution) => setTimeout(resolution, 0));
    fixture.detectChanges();
    await new Promise((resolution) => setTimeout(resolution, 0));
    fixture.detectChanges();
  }

  async function servirLaDemande(lue: DetailDeDemande = detail(), orientations: Orientation[] = [orientation('o1')]): Promise<void> {
    http.expectOne(DEMANDE).flush(lue);
    http.expectOne(urlApi('/api/demandes/d1/orientations')).flush(orientations);
    await stabiliser();
  }

  async function servirLesListes(): Promise<void> {
    // Lectures facultatives de l'écran : leur refus ne s'annonce jamais (« Opération refusée » à la prise en charge).
    const facultative = (adresse: string) => {
      const requete = http.expectOne(urlApi(adresse));
      expect(requete.request.context.get(SANS_ANNONCE)).withContext(adresse).toBeTrue();
      return requete;
    };
    facultative('/api/organisation/equipes').flush([
      { identifiant: 'e1', codePointDeService: 'C', libelle: 'SAD Nord', membres: ['inf.roy', 'inf.cote'], active: true },
      { identifiant: 'e2', codePointDeService: 'C', libelle: 'SAD Sud', membres: [], active: true },
    ]);
    facultative('/api/referentiels/priorite-de-demande').flush([{ id: 'r2', code: 'P', libelle: 'Prioritaire', active: true }]);
    facultative('/api/partenaires').flush([
      { identifiant: 'p9', fiche: { nom: 'Coop de services' }, recoitDesOrientations: true, servicesCouverts: [{ identifiant: 's1' }] },
    ]);
    await stabiliser();
  }

  function creer(): void {
    TestBed.configureTestingModule({
      imports: [DemandeDeServices],
      providers: [
        provideHttpClient(),
        provideHttpClientTesting(),
        provideRouter([]),
        { provide: ContexteUtilisateur, useValue: { possedeLaPermission: () => permis } },
      ],
    });
    http = TestBed.inject(HttpTestingController);
    succes = spyOn(TestBed.inject(Notifications), 'succes');
    fixture = TestBed.createComponent(DemandeDeServices);
    fixture.componentRef.setInput('identifiant', 'd1');
    fixture.detectChanges();
  }

  async function ouverte(): Promise<void> {
    creer();
    await servirLaDemande();
    await servirLesListes();
  }

  function bouton(texte: string, dans: ParentNode = racine()): HTMLButtonElement {
    return Array.from(dans.querySelectorAll<HTMLButtonElement>('button')).find((b) => b.textContent?.trim() === texte)!;
  }

  function saisir(selecteur: string, valeur: string, evenementDOM = 'input'): void {
    const champ = racine().querySelector<HTMLInputElement | HTMLSelectElement>(selecteur)!;
    champ.value = valeur;
    champ.dispatchEvent(new Event(evenementDOM));
    fixture.detectChanges();
  }

  /** Confirme le geste ouvert; la demande est relue après le succès. */
  async function confirmer(adresse: string, corps: unknown): Promise<void> {
    bouton('Confirmer').click();
    const requete = http.expectOne(urlApi(adresse));
    expect(requete.request.body).toEqual(corps);
    requete.flush({});
    await stabiliser();
    await servirLaDemande();
  }

  beforeEach(() => (permis = true));
  afterEach(() => http.verify());

  it('dit la demande en mots : titre, pastilles, propriétés, jalons, plans issus', async () => {
    await ouverte();

    // Le fil d'Ariane est celui de la coquille (US-568) : la page n'en ajoute pas un second.
    expect(racine().querySelector('nav.fil')).toBeNull();
    expect(racine().querySelector('h1')!.textContent).toContain('Demande — Arsenault, Gérard');
    const pastilles = Array.from(racine().querySelectorAll('.pastilles li')).map((li) => li.textContent?.trim());
    expect(pastilles).toEqual(['Urgente · priorité Régulière', 'Reçue', 'Assignée à inf.roy', 'échue']);
    expect(racine().querySelector('dl')!.textContent).toContain('GASPE');
    const jalons = racine().querySelectorAll('section[aria-labelledby="titre-delais"] tbody tr');
    expect(jalons.length).toBe(4);
    expect(jalons[1].textContent).toContain('1 h 0 min');
    expect(jalons[2].textContent).toContain('non atteint');
    expect(racine().querySelector('.plans-issus a')!.getAttribute('href')).toBe('/usagers/u1/plans?plan=p1');
    expect(racine().querySelector('.commentaires')!.textContent).toContain('inf.roy, le');
  });

  it('US-599 : orientée vers un partenaire, la demande montre l’historique des échanges avec lui', async () => {
    creer();
    await servirLaDemande(detail(), [orientation('o1', { typeDeDestinataire: 'PARTENAIRE', destinataire: null,
      partenaire: { identifiant: 'p9', nom: 'Coop de services' } })]);
    await servirLesListes();
    http.expectOne(urlApi('/api/mandats-partenaires/demandes/d1/historique')).flush({ demande: 'd1', contenuRetenu: false,
      echanges: [{ le: '2027-03-01T15:00:00Z', nature: 'ORIENTATION_PROPOSEE', cote: 'ETABLISSEMENT', auteur: 'inf.gagnon',
        personne: 'Gagnon, Isabelle', organisation: 'SAD Sud', mandat: null, contenu: 'Secteur' }] });
    await stabiliser();

    const carte = racine().querySelector('ts-historique-des-echanges')!;
    expect(carte.querySelector('h2')!.textContent).toContain('Échanges avec les partenaires');
    expect(carte.textContent).toContain('Gagnon, Isabelle · SAD Sud');
  });

  it('sans orientation vers un partenaire, aucun historique des échanges n’est demandé', async () => {
    await ouverte();
    http.expectNone(urlApi('/api/mandats-partenaires/demandes/d1/historique'));
    expect(racine().querySelector('ts-historique-des-echanges')).toBeNull();
  });

  it('montre les trois dernières lignes de l’historique, et déplie le tout', async () => {
    await ouverte();
    const lignes = () => racine().querySelectorAll('section[aria-labelledby="titre-historique"] tbody tr');
    expect(lignes().length).toBe(3);
    // Le cadre qui défile se joint au clavier, nommé (WCAG 2.1.1, règle axe « scrollable-region-focusable »).
    const cadre = racine().querySelector('section[aria-labelledby="titre-historique"] .ts-tableau-cadre')!;
    expect(cadre.getAttribute('tabindex')).toBe('0');
    expect(cadre.getAttribute('role')).toBe('region');
    expect(cadre.getAttribute('aria-label')).toBe('Historique de la demande');
    expect(cadre.querySelector('caption')!.textContent!.trim()).toBe('Historique de la demande');
    expect(lignes()[0].textContent).toContain('Assignation');
    expect(lignes()[0].textContent).toContain('Aucun');
    const deplier = bouton("Voir tout l'historique (4 lignes)");
    expect(deplier.getAttribute('aria-expanded')).toBe('false');
    deplier.click();
    fixture.detectChanges();
    expect(lignes().length).toBe(4);
    bouton('Voir les trois dernières lignes seulement').click();
    fixture.detectChanges();
    expect(lignes().length).toBe(3);
  });

  it('« Prendre en charge » en principal; « Autres gestes » déplie le reste sous la barre', async () => {
    await ouverte();
    const barre = racine().querySelector('[role="toolbar"]')!;
    expect(barre.getAttribute('aria-label')).toBe('Traiter la demande');
    expect(bouton('Prendre en charge', barre).classList).toContain('ts-bouton--principal');
    expect(bouton('Suspendre')).toBeUndefined();

    const autres = bouton('Autres gestes', barre);
    autres.click();
    fixture.detectChanges();
    expect(autres.getAttribute('aria-expanded')).toBe('true');
    const deplies = Array.from(racine().querySelectorAll('#autres-gestes button')).map((b) => b.textContent?.trim());
    expect(deplies).toEqual(['Suspendre', 'Échéance', 'Éléments manquants', 'Première intervention']);
    autres.click();
    fixture.detectChanges();
    expect(racine().querySelector('#autres-gestes')).toBeNull();
  });

  it('ouvre un geste dans le flux, focus sur son titre; « Annuler » rend le focus au bouton', async () => {
    await ouverte();
    const assigner = bouton('Assigner');
    assigner.click();
    await stabiliser();
    expect(document.activeElement?.id).toBe('titre-du-geste');
    expect(racine().querySelector('#titre-du-geste')!.textContent).toContain('Assigner');
    expect(assigner.getAttribute('aria-expanded')).toBe('true');
    expect(racine().querySelector<HTMLSelectElement>('#geste-intervenant')!.value).toBe('inf.roy');
    expect(racine().querySelector('label[for="geste-motif"]')!.textContent).toContain('Motif');

    bouton('Annuler', racine().querySelector('#panneau-du-geste')!).click();
    await stabiliser();
    expect(racine().querySelector('#titre-du-geste')).toBeNull();
    expect(document.activeElement).toBe(assigner);
  });

  it('une transition dit si le motif est obligatoire, part avec lui, puis rend le focus', async () => {
    await ouverte();
    bouton('Autres gestes').click();
    fixture.detectChanges();
    const suspendre = bouton('Suspendre');
    suspendre.click();
    await stabiliser();
    expect(racine().querySelector('label[for="geste-motif"]')!.textContent).toContain('Motif (obligatoire)');
    expect(racine().querySelector<HTMLInputElement>('#geste-motif')!.required).toBeTrue();
    saisir('#geste-motif', 'Hospitalisation');
    await confirmer('/api/demandes/d1/transitions', { transition: 'SUSPENDRE', motif: 'Hospitalisation' });
    expect(succes).toHaveBeenCalledWith('« Suspendre » enregistré.');
    expect(document.activeElement).toBe(suspendre);

    bouton('Prendre en charge').click();
    await stabiliser();
    expect(racine().querySelector('label[for="geste-motif"]')!.textContent).toContain('Motif (facultatif)');
    await confirmer('/api/demandes/d1/transitions', { transition: 'PRENDRE_EN_CHARGE', motif: null });
  });

  it('assigne, priorise, reporte, complète, déclare et oriente à leurs adresses', async () => {
    await ouverte();
    bouton('Assigner').click();
    await stabiliser();
    saisir('#geste-intervenant', 'inf.cote', 'change');
    saisir('#geste-motif', 'Vacances');
    await confirmer('/api/demandes/d1/assignation', { intervenant: 'inf.cote', motif: 'Vacances' });
    expect(succes).toHaveBeenCalledWith('Assignation enregistrée.');

    bouton('Changer la priorité').click();
    await stabiliser();
    saisir('#geste-priorite', 'r2', 'change');
    await confirmer('/api/demandes/d1/priorite', { priorite: 'r2', motif: null });

    bouton('Autres gestes').click();
    fixture.detectChanges();
    bouton('Échéance').click();
    await stabiliser();
    await confirmer('/api/demandes/d1/echeance', { echeance: null, motif: null });

    bouton('Éléments manquants').click();
    await stabiliser();
    expect(racine().querySelector('#geste-motif')).toBeNull();
    saisir('#geste-manquants', 'Ordonnance');
    await confirmer('/api/demandes/d1/completude', { elementsManquants: 'Ordonnance' });

    bouton('Première intervention').click();
    await stabiliser();
    saisir('#geste-intervention', '2027-03-03T09:30');
    await confirmer('/api/demandes/d1/premiere-intervention', { le: new Date('2027-03-03T09:30').toISOString() });
    expect(succes).toHaveBeenCalledWith('Première intervention déclarée.');
  });

  it('oriente vers une équipe ou un partenaire; au partenaire, dit qu’il est avisé par son portail (8.6)', async () => {
    await ouverte();
    bouton('Orienter').click();
    await stabiliser();
    const options = Array.from(racine().querySelectorAll<HTMLOptionElement>('#geste-equipe option')).map((o) => o.textContent?.trim());
    expect(options).toEqual(['', 'SAD Sud', 'Coop de services']);
    saisir('#geste-equipe', 'e2', 'change');
    await confirmer('/api/demandes/d1/orientations', { equipe: 'e2', partenaire: null, motif: null });
    expect(succes).toHaveBeenCalledWith('Demande orientée.');

    bouton('Orienter').click();
    await stabiliser();
    saisir('#geste-equipe', 'partenaire:p9', 'change');
    await confirmer('/api/demandes/d1/orientations', { equipe: null, partenaire: 'p9', motif: null });
    expect(succes).toHaveBeenCalledWith('Demande orientée; le partenaire en est avisé par son portail.');
  });

  it('quitter un geste saisi se confirme d’abord, dans le flux; refusé, le geste reste avec sa saisie', async () => {
    await ouverte();
    document.body.appendChild(fixture.nativeElement);
    bouton('Changer la priorité').click();
    await stabiliser();
    bouton('Assigner').click();
    await stabiliser();
    expect(racine().querySelector('ts-saisie-dans-le-flux')).withContext('rien de saisi : on change de geste').toBeNull();
    saisir('#geste-motif', 'Brouillon');

    const priorite = bouton('Changer la priorité');
    priorite.focus();
    priorite.click();
    await stabiliser();
    const question = racine().querySelector<HTMLElement>('#quitter-le-geste-titre')!;
    expect(question.textContent).toContain('Quitter ce geste ? La saisie non confirmée sera perdue.');
    expect(document.activeElement).toBe(question);
    expect(racine().querySelector('#titre-du-geste')!.textContent).toContain('Assigner');

    bouton('Poursuivre la saisie').click();
    await stabiliser();
    expect(racine().querySelector('ts-saisie-dans-le-flux')).toBeNull();
    expect(racine().querySelector<HTMLInputElement>('#geste-motif')!.value).toBe('Brouillon');
    expect(document.activeElement).toBe(priorite);

    priorite.click();
    await stabiliser();
    bouton('Quitter le geste').click();
    await stabiliser();
    expect(racine().querySelector('ts-saisie-dans-le-flux')).toBeNull();
    expect(racine().querySelector('#titre-du-geste')!.textContent).toContain('Changer la priorité');
    racine().remove();
  });

  it('une réponse saisie à une orientation se quitte aussi par la confirmation dans le flux', async () => {
    await ouverte();
    const ecran = fixture.componentInstance as unknown as {
      ouvrir(geste: unknown): void;
      orientations(): readonly { identifiant: string }[];
    };
    const orientation = ecran.orientations()[0];
    ecran.ouvrir({ nature: 'reponse', orientation, statut: 'REFUSEE' });
    await stabiliser();
    saisir(`#reponse-motif-${orientation.identifiant}`, 'Hors territoire');
    ecran.ouvrir({ nature: 'assignation' });
    await stabiliser();
    expect(racine().querySelector('#quitter-le-geste-titre')).not.toBeNull();

    bouton('Annuler').click();
    await stabiliser();
    expect(racine().querySelector('ts-saisie-dans-le-flux')).toBeNull();
    expect(racine().querySelector('#titre-du-geste')).toBeNull();
  });

  it('un refus du serveur garde le geste ouvert et la saisie', async () => {
    await ouverte();
    bouton('Changer la priorité').click();
    await stabiliser();
    saisir('#geste-motif', 'Plaie');
    bouton('Confirmer').click();
    http.expectOne(urlApi('/api/demandes/d1/priorite')).flush({}, { status: 422, statusText: 'Refusé' });
    await stabiliser();
    expect(racine().querySelector<HTMLInputElement>('#geste-motif')!.value).toBe('Plaie');
    expect(succes).not.toHaveBeenCalled();
  });

  it('répond à une orientation sous elle, focus sur le motif, et « Annuler » la referme', async () => {
    await ouverte();
    for (const [libelle, statut] of [['Accepter', 'ACCEPTEE'], ['Refuser', 'REFUSEE'], ['Retirer', 'RETIREE']] as const) {
      bouton(libelle).click();
      await stabiliser();
      expect(document.activeElement?.id).toBe('reponse-motif-o1');
      expect(racine().querySelector('.liste .formulaire .aide')!.textContent).toContain(`${libelle} l'orientation vers SAD Nord.`);
      saisir('#reponse-motif-o1', 'Motif');
      bouton('Confirmer la réponse').click();
      const reponse = http.expectOne(urlApi('/api/demandes/orientations/o1/reponse'));
      expect(reponse.request.body).toEqual({ statut, motif: 'Motif' });
      reponse.flush({});
      await stabiliser();
      await servirLaDemande();
    }

    bouton('Accepter').click();
    await stabiliser();
    bouton('Annuler', racine().querySelector('.liste')!).click();
    await stabiliser();
    expect(racine().querySelector('#reponse-motif-o1')).toBeNull();
  });

  it('commente une orientation et inscrit la demande en liste d’attente, puis relit', async () => {
    await ouverte();
    saisir('#commentaire-o1', 'Je regarde');
    bouton('Commenter').click();
    const commentaire = http.expectOne(urlApi('/api/demandes/orientations/o1/commentaires'));
    expect(commentaire.request.body).toEqual({ texte: 'Je regarde' });
    commentaire.flush({});
    await stabiliser();
    await servirLaDemande();
    expect(succes).toHaveBeenCalledWith('Commentaire ajouté.');

    bouton("Inscrire en liste d'attente").click();
    http.expectOne(urlApi('/api/demandes/d1/liste-d-attente')).flush({});
    await stabiliser();
    await servirLaDemande();
    expect(succes).toHaveBeenCalledWith('Demande inscrite en liste d’attente.');
    expect(document.activeElement?.id).toBe('titre-de-la-demande');
  });

  it('une demande non urgente, non assignée, sans plan ni orientation, sans « Prendre en charge »', async () => {
    creer();
    await servirLaDemande(
      detail({ urgente: false, echue: false, intervenant: null, transitions: [], premiereInterventionA: '2027-03-02T10:00:00Z', programme: null, territoire: null }, { plans: [], historique: [evenement('RECEPTION')] }),
      [],
    );
    http.expectOne(urlApi('/api/organisation/equipes')).flush({}, { status: 500, statusText: 'Panne' });
    http.match(() => true).forEach((requete) => requete.flush([]));
    await stabiliser();
    const pastilles = Array.from(racine().querySelectorAll('.pastilles li')).map((li) => li.textContent?.trim());
    expect(pastilles).toEqual(['Priorité Régulière', 'Reçue', 'Non assignée']);
    expect(bouton('Prendre en charge')).toBeUndefined();
    expect(racine().textContent).toContain('Aucun plan d’intervention n’en découle.');
    expect(racine().textContent).toContain("Cette demande n'a pas été orientée.");
    expect(racine().textContent).not.toContain("Voir tout l'historique");
    bouton('Autres gestes').click();
    fixture.detectChanges();
    expect(bouton('Première intervention')).toBeUndefined();
    bouton('Assigner').click();
    await stabiliser();
    expect(racine().querySelectorAll('#geste-intervenant option').length).toBe(1);
  });

  it('sans le droit de traiter, ne montre pas la barre; introuvable, le dit et ramène à la file', async () => {
    permis = false;
    creer();
    await servirLaDemande();
    expect(racine().querySelector('[role="toolbar"]')).toBeNull();
    expect(racine().querySelector('.liste form')).toBeNull();
    TestBed.resetTestingModule();

    creer();
    http.expectOne(DEMANDE).flush({}, { status: 404, statusText: 'Introuvable' });
    http.expectOne(urlApi('/api/demandes/d1/orientations')).flush([]);
    await stabiliser();
    expect(racine().textContent).toContain('Cette demande est introuvable');
    expect(racine().querySelector('main a, p a')!.getAttribute('href')).toBe('/demandes');
  });
});
