import { provideHttpClient } from '@angular/common/http';
import { HttpTestingController, provideHttpClientTesting } from '@angular/common/http/testing';
import { ComponentFixture, TestBed } from '@angular/core/testing';
import { ActivatedRoute, convertToParamMap, provideRouter } from '@angular/router';

import { urlApi } from '../../noyau/configuration';
import { ContexteUtilisateur } from '../../noyau/contexte-utilisateur';
import { Notifications } from '../../noyau/notifications';
import { PlansDIntervention } from './plans-d-intervention';
import { ContenuSaisi, ElementSaisi, PlanLu, UsagerTrouve } from './service-plans-d-intervention';
import { GabaritDePlan } from './service-gabarits-de-plan';

/** Écran des plans d'intervention (critères 4.2 et 4.11, ADR-0030). */
describe('Plans d’intervention', () => {
  let fixture: ComponentFixture<PlansDIntervention>;
  let serveur: HttpTestingController;
  let notifications: Notifications;
  let peutRediger: boolean;
  let peutCibler: boolean;
  let ecran: {
    terme: string;
    typeChoisi: string;
    titre: string;
    contenu: ContenuSaisi;
    de: number;
    a: number;
    mode: { (): string | null };
    rechercher(): Promise<void>;
    pages: { allerA(rang: number): void; page(): number };
    choisir(usager: UsagerTrouve): Promise<void>;
    lire(identifiant: string): Promise<void>;
    lireLaVersion(plan: PlanLu, numero: number): Promise<void>;
    comparer(plan: PlanLu): Promise<void>;
    preparerLOuverture(): Promise<void>;
    demandeChoisie: string;
    preparerLaRevision(plan: PlanLu): Promise<void>;
    ajouterUnElement(): void;
    retirerLElement(index: number): void;
    ajout(index: number): { nature: string; reference: string; libelle: string };
    ajouterLeResponsable(element: ElementSaisi, index: number): void;
    chercherUnIntervenant(saisie: string): Promise<readonly { valeur: string; libelle: string; details?: string }[]>;
    retirerLeResponsable(element: ElementSaisi, index: number): void;
    caracteresDuType(): string;
    enregistrerLOuverture(): Promise<void>;
    enregistrerLaRevision(plan: PlanLu): Promise<void>;
  };

  const registre = urlApi('/api/registre-usagers');
  const plans = urlApi('/api/plans-d-intervention/usagers/u1');
  const usager: UsagerTrouve = { identifiant: 'u1', nomAffichage: 'Gagnon, Paul', namFormate: 'GAGP 4001 0112' };
  const resume = {
    numero: 2, enVigueurLe: '2027-03-20', auteur: 'inf.tremblay', enregistreeA: '2027-03-20T15:00:00Z',
    motif: 'Bilan', situation: 'EN_VIGUEUR' as const, situationEnClair: 'En vigueur',
    bilan: { ajouts: 1, modifications: 0, atteints: 1, cessations: 0 },
  };
  const plan: PlanLu = {
    identifiant: 'p1',
    type: { identifiant: 't1', libelle: 'Plan thérapeutique infirmier (PTI)', interdisciplinaire: false,
      intersectoriel: false, professionResponsable: 'Infirmière ou infirmier' },
    titre: 'PTI de M. Gagnon',
    versionEnVigueur: 2,
    chronologie: [resume, { ...resume, numero: 1, situation: 'REMPLACEE', situationEnClair: 'Remplacée', motif: null,
      bilan: { ajouts: 1, modifications: 0, atteints: 0, cessations: 0 } }],
    courante: {
      resume,
      elements: [{
        cle: 'e1',
        intention: { problematique: 'Plaie au talon', problemeDeSante: 'pb1', problemeDeSanteLibelle: 'Plaie de pression',
          objectif: 'Cicatrisation', moyens: 'Pansement' },
        responsables: [{ nature: 'EQUIPE', natureEnClair: 'Équipe', reference: 'q1', libelle: 'Soins infirmiers SAD' }],
        suivi: { echeance: '2027-04-01', resultatAttendu: 'Refermée', resultatAtteint: 'Refermée le 18 mars',
          etat: 'ATTEINT', etatEnClair: 'Atteint', motifDeCessation: null },
      }, {
        cle: 'e2',
        intention: { problematique: 'Chutes', objectif: 'Prévenir les chutes', moyens: 'Évaluation' },
        responsables: [],
        suivi: { etat: 'CESSE', etatEnClair: 'Cessé', motifDeCessation: 'Hébergement' },
      }],
    },
  };

  async function stabiliser(): Promise<void> {
    await new Promise((resolution) => setTimeout(resolution, 0));
    fixture.detectChanges();
  }

  function texte(): string {
    return (fixture.nativeElement as HTMLElement).textContent ?? '';
  }

  function creer(lien?: Record<string, string>, usagerDeLEspace?: string): void {
    TestBed.configureTestingModule({
      imports: [PlansDIntervention],
      providers: [provideHttpClient(), provideHttpClientTesting(), provideRouter([]),
        ...(lien ? [{ provide: ActivatedRoute, useValue: { snapshot: { queryParamMap: convertToParamMap(lien) } } }]
          : [])],
    });
    serveur = TestBed.inject(HttpTestingController);
    notifications = TestBed.inject(Notifications);
    spyOn(notifications, 'succes');
    spyOn(TestBed.inject(ContexteUtilisateur), 'possedeLaPermission').and.callFake(
      (permission: string) => permission === 'dossier-sante.plans.configurer' ? peutCibler : peutRediger);
    fixture = TestBed.createComponent(PlansDIntervention);
    ecran = fixture.componentInstance as never;
    if (usagerDeLEspace) {
      fixture.componentRef.setInput('usagerDeLEspace', usagerDeLEspace);
    }
    fixture.detectChanges();
  }

  async function choisirLUsager(): Promise<void> {
    const choix = ecran.choisir(usager);
    serveur.expectOne(plans).flush([{
      identifiant: 'p1', type: 'Plan thérapeutique infirmier (PTI)', titre: 'PTI de M. Gagnon', ouvertPar: 'inf.tremblay',
      ouvertA: '2027-03-01T15:00:00Z', versionEnVigueur: null, derniereVersion: 2, reviseA: '2027-03-20T15:00:00Z',
      elementsActifs: 0,
    }]);
    await choix;
    await stabiliser();
  }

  async function lireLePlan(): Promise<void> {
    const lecture = ecran.lire('p1');
    serveur.expectOne(`${plans}/p1`).flush(plan);
    await lecture;
    await stabiliser();
  }

  async function listes(aLOuverture = true): Promise<void> {
    if (aLOuverture) {
      serveur.expectOne(urlApi('/api/referentiels/contexte-d-intervention')).flush([
        { id: 'c1', code: 'DOMICILE', libelle: 'À domicile' }]);
      serveur.expectOne((r) => r.url === `${plans}/types-proposes`).flush([
        { type: plan.type, propose: true, motifs: [] },
        { type: { identifiant: 't2', libelle: 'PSI', interdisciplinaire: true, intersectoriel: true }, propose: true,
          motifs: [] },
        { type: { identifiant: 't3', libelle: 'PII', interdisciplinaire: true, intersectoriel: false }, propose: false,
          motifs: ['réservé par l’établissement à d’autres champs d’exercice', 'profession hors de : ERGO'] }]);
      serveur.expectOne(`${plans}/demandes-possibles`).flush([{ identifiant: 'd1',
        libelle: 'Soins infirmiers — Plaie au talon', etat: 'Reçue', recueA: '2027-03-01T15:00:00Z', lisible: true }]);
    }
    serveur.expectOne(urlApi('/api/plans-d-intervention/responsables')).flush({
      equipes: [{ reference: 'q1', libelle: 'Soins infirmiers SAD' }],
      intervenants: [{ reference: 'inf.tremblay', libelle: 'Julie Tremblay' }],
    });
    serveur.expectOne(urlApi('/api/usagers/u1/sante')).flush({ problemes: [
      { identifiant: 'pb1', libelle: 'Plaie de pression', actif: true },
      { identifiant: 'pb2', libelle: 'Résolu', actif: false }] });
    await stabiliser();
  }

  beforeEach(async () => {
    peutRediger = true;
    peutCibler = false;
    creer();
    serveur.expectOne((r) => r.url === registre).flush({ elements: [usager], numeroPage: 0, taillePage: 10, total: 30 });
    await stabiliser();
  });

  afterEach(() => {
    // Le panneau de signature de la version affichée (critère 4.8) lit son état : il a ses propres essais.
    for (const lecture of serveur.match((requete) => requete.url.includes('/api/signatures/'))) {
      lecture.flush({ type: 'version-de-plan', libelleDuType: 'Version de plan', document: 'p1', titre: 'PTI',
        auteur: 'inf', etat: 'NON_SIGNE', empreinte: null, integre: null, regle: null, actes: [], actions: [],
        fuseau: 'America/Toronto' });
    }
    serveur.verify();
  });

  it('liste les usagers par pages de dix, passe à la suivante, et relance la recherche', async () => {
    expect(texte()).toContain('Gagnon, Paul');
    ecran.pages.allerA(1);
    serveur.expectOne((r) => r.url === registre && r.params.get('page') === '1' && r.params.get('taille') === '10')
      .flush({ elements: [], numeroPage: 1, taillePage: 10, total: 30 });
    await stabiliser();
    expect(ecran.pages.page()).toBe(1);

    ecran.terme = 'Roy';
    const recherche = ecran.rechercher();
    serveur.expectOne((r) => r.url === registre && r.params.get('terme') === 'Roy').error(new ProgressEvent('panne'));
    await recherche;
    await stabiliser();
    expect(texte()).toContain('Aucun usager ne correspond.');
  });

  it('montre les plans de l’usager, puis le plan, sa version courante et sa chronologie, en mots', async () => {
    await choisirLUsager();
    expect(texte()).toContain('Plans de Gagnon, Paul');
    expect(texte()).toContain('Aucune version en vigueur');

    await lireLePlan();
    expect(texte()).toContain('Profession responsable');
    expect(texte()).toContain('Version 2 — En vigueur');
    expect(texte()).toContain('Plaie de pression');
    expect(texte()).toContain('Refermée le 18 mars');
    expect(texte()).toContain('Hébergement');
    expect(texte()).toContain('1 ajouté, 1 atteint');
    expect(texte()).toContain('Version 1 — Remplacée');
    expect(ecran.de).toBe(1);
    expect(ecran.a).toBe(2);
  });

  it('lit une version antérieure et compare deux versions, dans n’importe quel ordre de choix', async () => {
    await choisirLUsager();
    await lireLePlan();

    const ancienne = ecran.lireLaVersion(plan, 1);
    serveur.expectOne(`${plans}/p1/versions/1`).flush({ ...plan.courante, resume: plan.chronologie[1] });
    await ancienne;
    await stabiliser();
    expect(texte()).toContain('Version 1 — Remplacée, en vigueur');

    ecran.de = 2;
    ecran.a = 1;
    const comparaison = ecran.comparer(plan);
    const requete = serveur.expectOne((r) => r.url === `${plans}/p1/comparaison`);
    expect(requete.request.params.get('de')).toBe('1');
    expect(requete.request.params.get('a')).toBe('2');
    requete.flush({
      de: plan.chronologie[1], a: { ...resume, enVigueurLe: '2027-03-21' }, dateDEntreeEnVigueurChangee: true,
      changements: [{ element: 'e1', nature: 'ATTEINT', natureEnClair: 'Atteint', objectif: 'Cicatrisation',
        ecarts: [{ champ: 'resultatAtteint', libelle: 'Résultat atteint', avant: null, apres: 'Refermée' }] },
      { element: 'e3', nature: 'AJOUTE', natureEnClair: 'Ajouté', objectif: 'Nutrition', ecarts: [] }],
    });
    await comparaison;
    await stabiliser();
    expect(texte()).toContain('De la version 1 à la version 2');
    expect(texte()).toContain('Atteint : Cicatrisation');
    expect(texte()).toContain('Résultat atteint — avant : (vide); après : Refermée');
    expect(texte()).toContain('Ajouté : Nutrition');
    expect(texte()).toContain('Date d\'entrée en vigueur');

    const vide = ecran.comparer(plan);
    serveur.expectOne((r) => r.url === `${plans}/p1/comparaison`).flush({
      de: plan.chronologie[1], a: resume, dateDEntreeEnVigueurChangee: false, changements: [] });
    await vide;
    await stabiliser();
    expect(texte()).toContain('Aucun élément n\'a changé');
  });

  it('le pilotage est mené à la configuration des types et des gabarits, passée à l’administration (US-579)', async () => {
    peutCibler = true;
    fixture = TestBed.createComponent(PlansDIntervention);
    fixture.detectChanges();
    serveur.expectOne((r) => r.url === registre).flush({ elements: [], numeroPage: 0, taillePage: 25, total: 0 });
    await stabiliser();
    expect(texte()).toContain('Le ciblage des types de plan et leurs gabarits se configurent dans l’administration.');
    const lien = (fixture.nativeElement as HTMLElement).querySelector('.vers-la-configuration a');
    expect(lien?.getAttribute('href')).toBe('/parametrage/types-de-plan');
    expect(lien?.textContent).toBe('Configurer les types et les gabarits de plan');
    expect(texte()).not.toContain('Ciblage des types de plan');
  });

  it('changer de contexte relit les types proposés et l’annonce', async () => {
    await choisirLUsager();
    const ouverture = ecran.preparerLOuverture();
    await listes();
    await ouverture;
    await stabiliser();
    const changement = (ecran as unknown as { changerDeContexte(code: string): Promise<void> })
      .changerDeContexte('DOMICILE');
    const relue = serveur.expectOne((r) => r.url === `${plans}/types-proposes`);
    expect(relue.request.params.get('contexte')).toBe('DOMICILE');
    relue.flush([{ type: plan.type, propose: true, motifs: [] }]);
    await changement;
    await stabiliser();
    expect(texte()).toContain('1 type(s) de plan proposé(s) dans ce contexte.');
    expect(texte()).not.toContain('Types non proposés');
  });

  it('ouvre un plan : type, titre, éléments, responsables nommés ou partenaires, puis l’enregistre', async () => {
    await choisirLUsager();
    const ouverture = ecran.preparerLOuverture();
    await listes();
    await ouverture;
    await stabiliser();
    expect(ecran.mode()).toBe('ouverture');
    expect(texte()).toContain('Types non proposés pour cet usager');
    expect(texte()).toContain('PII : réservé par l’établissement à d’autres champs d’exercice; profession hors de : ERGO');
    expect(Array.from((fixture.nativeElement as HTMLElement).querySelectorAll('#plan-type option'))
      .map((option) => option.textContent?.trim())).toEqual(['—', 'Plan thérapeutique infirmier (PTI)', 'PSI']);
    expect(ecran.caracteresDuType()).toContain('Le type dit');
    ecran.typeChoisi = 't2';
    expect(ecran.caracteresDuType()).toContain('partenaires');
    ecran.typeChoisi = 't1';
    expect(ecran.caracteresDuType()).toContain('profession responsable : Infirmière');
    // US-635 : l'intervenant responsable se propose dès trois caractères, par son nom ou son identifiant.
    expect(await ecran.chercherUnIntervenant('ju')).toEqual([]);
    expect(await ecran.chercherUnIntervenant('TREMB')).toEqual([
      { valeur: 'inf.tremblay', libelle: 'Julie Tremblay', details: 'inf.tremblay' },
    ]);

    const element = ecran.contenu.elements[0];
    Object.assign(element, { problematique: 'Plaie', objectif: 'Cicatrisation', moyens: 'Pansement' });
    ecran.ajouterLeResponsable(element, 0);
    expect(element.responsables).toEqual([]);
    ecran.ajout(0).reference = 'inf.tremblay';
    ecran.ajouterLeResponsable(element, 0);
    ecran.ajout(0).nature = 'EQUIPE';
    ecran.ajout(0).reference = 'q1';
    ecran.ajouterLeResponsable(element, 0);
    ecran.ajout(0).nature = 'PARTENAIRE';
    ecran.ajout(0).libelle = ' Coopérative ';
    ecran.ajouterLeResponsable(element, 0);
    expect(element.responsables.map((responsable) => responsable.libelle))
      .toEqual(['Julie Tremblay', 'Soins infirmiers SAD', 'Coopérative']);
    ecran.retirerLeResponsable(element, 2);
    ecran.ajouterUnElement();
    await stabiliser();
    expect(texte()).toContain('Élément 2 (nouveau)');
    ecran.retirerLElement(1);
    ecran.titre = 'PTI';

    const enregistrement = ecran.enregistrerLOuverture();
    const envoi = serveur.expectOne((r) => r.url === plans && r.method === 'POST');
    expect(envoi.request.body.type).toBe('t1');
    expect(envoi.request.body.contenu.elements[0].responsables).toEqual([
      { nature: 'INTERVENANT', reference: 'inf.tremblay' }, { nature: 'EQUIPE', reference: 'q1' }]);
    envoi.flush({ identifiant: 'p1' });
    await new Promise((resolution) => setTimeout(resolution, 0));
    serveur.expectOne((r) => r.url === plans && r.method === 'GET').flush([]);
    await new Promise((resolution) => setTimeout(resolution, 0));
    serveur.expectOne(`${plans}/p1`).flush(plan);
    await enregistrement;
    await stabiliser();
    expect(notifications.succes).toHaveBeenCalledWith('Plan ouvert, version 1 enregistrée.');
    expect(ecran.mode()).toBeNull();
  });

  it('un refus du serveur garde le formulaire ouvert; un second clic le referme', async () => {
    await choisirLUsager();
    const ouverture = ecran.preparerLOuverture();
    serveur.expectOne((r) => r.url === `${plans}/types-proposes`).error(new ProgressEvent('panne'));
    serveur.expectOne(urlApi('/api/referentiels/contexte-d-intervention')).error(new ProgressEvent('panne'));
    serveur.expectOne(urlApi('/api/plans-d-intervention/responsables')).error(new ProgressEvent('panne'));
    serveur.expectOne(urlApi('/api/usagers/u1/sante')).error(new ProgressEvent('panne'));
    serveur.expectOne(`${plans}/demandes-possibles`).error(new ProgressEvent('panne'));
    await ouverture;
    await stabiliser();
    expect(texte()).not.toContain('Types non proposés');
    const enregistrement = ecran.enregistrerLOuverture();
    serveur.expectOne((r) => r.url === plans && r.method === 'POST')
      .flush({ detail: 'Ce type de plan n’est pas proposé dans cette situation.' },
        { status: 422, statusText: 'Unprocessable' });
    await enregistrement;
    await stabiliser();
    expect(ecran.mode()).toBe('ouverture');
    expect((fixture.nativeElement as HTMLElement).querySelector('[role="alert"]')!.textContent)
      .toContain('n’est pas proposé dans cette situation');
    expect(notifications.succes).not.toHaveBeenCalled();
    await ecran.preparerLOuverture();
    expect(ecran.mode()).toBeNull();
  });

  it('révise : la version la plus récente est reprise, puis la nouvelle s’enregistre', async () => {
    await choisirLUsager();
    await lireLePlan();
    const revision = ecran.preparerLaRevision(plan);
    serveur.expectOne(`${plans}/p1/versions/2`).flush(plan.courante);
    await new Promise((resolution) => setTimeout(resolution, 0));
    await listes(false);
    await revision;
    await stabiliser();
    expect(ecran.mode()).toBe('revision');
    expect(ecran.contenu.elements.map((element) => element.cle)).toEqual(['e1', 'e2']);
    expect(texte()).toContain('Version 3 du plan');
    expect(texte()).toContain('Motif de cessation');
    ecran.contenu.motif = 'Bilan';

    const enregistrement = ecran.enregistrerLaRevision(plan);
    const envoi = serveur.expectOne(`${plans}/p1/versions`);
    expect(envoi.request.body.versionLue).toBe(2);
    envoi.flush({ numero: 3 });
    await new Promise((resolution) => setTimeout(resolution, 0));
    serveur.expectOne((r) => r.url === plans && r.method === 'GET').flush([]);
    await new Promise((resolution) => setTimeout(resolution, 0));
    serveur.expectOne(`${plans}/p1`).flush(plan);
    await enregistrement;
    expect(notifications.succes).toHaveBeenCalledWith('Version 3 enregistrée.');

    const rouverte = ecran.preparerLaRevision(plan);
    serveur.expectOne(`${plans}/p1/versions/2`).error(new ProgressEvent('panne'));
    await rouverte;
    expect(ecran.mode()).toBeNull();
  });

  it('les pannes laissent l’écran lisible; sans usager choisi, rien ne part', async () => {
    const choix = ecran.choisir(usager);
    serveur.expectOne(plans).error(new ProgressEvent('panne'));
    await choix;
    await stabiliser();
    expect(texte()).toContain('Aucun plan pour cet usager.');

    const lecture = ecran.lire('p1');
    serveur.expectOne(`${plans}/p1`).error(new ProgressEvent('panne'));
    await lecture;
    const version = ecran.lireLaVersion(plan, 1);
    serveur.expectOne(`${plans}/p1/versions/1`).error(new ProgressEvent('panne'));
    await version;
    const comparaison = ecran.comparer(plan);
    serveur.expectOne((r) => r.url === `${plans}/p1/comparaison`).error(new ProgressEvent('panne'));
    await comparaison;
    const revision = ecran.enregistrerLaRevision(plan);
    serveur.expectOne(`${plans}/p1/versions`).error(new ProgressEvent('panne'));
    await revision;

    (ecran as unknown as { choisi: { set(valeur: null): void } }).choisi.set(null);
    await ecran.lire('p1');
    await ecran.lireLaVersion(plan, 1);
    await ecran.comparer(plan);
    await ecran.preparerLaRevision(plan);
    await ecran.enregistrerLOuverture();
    await ecran.enregistrerLaRevision(plan);
  });

  it('sans la permission de rédiger, l’écran se lit sans bouton pour ouvrir ni réviser', async () => {
    serveur.verify();
    TestBed.resetTestingModule();
    peutRediger = false;
    creer();
    serveur.expectOne((r) => r.url === registre).flush({ elements: [usager], numeroPage: 0, taillePage: 25, total: 1 });
    await stabiliser();
    await choisirLUsager();
    await lireLePlan();
    expect(texte()).toContain('PTI de M. Gagnon');
    expect(texte()).not.toContain('Ouvrir un plan');
    expect(texte()).not.toContain('Réviser le plan');
  });
  it('ouvre un plan sur une demande de services de l’usager, choisie dans la liste (4.2, ADR-0124)', async () => {
    await choisirLUsager();
    const ouverture = ecran.preparerLOuverture();
    await listes();
    await ouverture;
    await stabiliser();
    expect(Array.from((fixture.nativeElement as HTMLElement).querySelectorAll('#plan-demande option'))
      .map((option) => option.textContent?.trim())).toEqual(['Aucune', jasmine.stringContaining(
        'Soins infirmiers — Plaie au talon — Reçue, reçue le') as unknown as string]);
    ecran.typeChoisi = 't1';
    ecran.titre = 'PTI';
    ecran.demandeChoisie = 'd1';

    const enregistrement = ecran.enregistrerLOuverture();
    const envoi = serveur.expectOne((r) => r.url === plans && r.method === 'POST');
    expect(envoi.request.body.demandeDeService).toBe('d1');
    envoi.flush({ identifiant: 'p1' });
    await new Promise((resolution) => setTimeout(resolution, 0));
    serveur.expectOne((r) => r.url === plans && r.method === 'GET').flush([]);
    await new Promise((resolution) => setTimeout(resolution, 0));
    serveur.expectOne(`${plans}/p1`).flush({ ...plan, demandeDeService: { identifiant: 'd1',
      libelle: 'Soins infirmiers — Plaie au talon', etat: 'Reçue', recueA: '2027-03-01T15:00:00Z', lisible: true } });
    await enregistrement;
    await stabiliser();
    const lien = (fixture.nativeElement as HTMLElement).querySelector<HTMLAnchorElement>('dd a[href="/demandes/d1"]');
    expect(lien?.textContent?.trim()).toBe('Soins infirmiers — Plaie au talon');
    expect(texte()).toContain('— Reçue, reçue le');
  });

  it('sans demande choisie, l’ouverture n’en envoie aucune', async () => {
    await choisirLUsager();
    const ouverture = ecran.preparerLOuverture();
    await listes();
    await ouverture;
    ecran.typeChoisi = 't1';
    const enregistrement = ecran.enregistrerLOuverture();
    const envoi = serveur.expectOne((r) => r.url === plans && r.method === 'POST');
    expect('demandeDeService' in envoi.request.body).toBeFalse();
    envoi.flush({ detail: 'refus' }, { status: 422, statusText: 'Unprocessable' });
    await enregistrement;
  });

  it('une demande d’origine hors d’accès se dit sans lien', async () => {
    await choisirLUsager();
    const lecture = ecran.lire('p1');
    serveur.expectOne(`${plans}/p1`).flush({ ...plan, demandeDeService: { identifiant: 'd9', lisible: false } });
    await lecture;
    await stabiliser();
    expect(texte()).toContain('Demande de services hors de votre accès');
    expect((fixture.nativeElement as HTMLElement).querySelector('a[href^="/demandes/"]')).toBeNull();
  });

  /** US-572 : dans l'espace, l'usager est donné; « ?plan=… » (où renvoie le lien d'une demande) ouvre le plan. */
  describe('onglet « Plans » de l’espace de l’usager', () => {
    function page(): HTMLElement {
      return fixture.nativeElement as HTMLElement;
    }

    function dansLEspace(lien?: Record<string, string>): void {
      serveur.verify();
      TestBed.resetTestingModule();
      peutCibler = true;
      creer(lien, 'u1');
    }

    it('ouvre l’usager et le plan nommé par l’adresse, sans recherche, sans h1 ni configuration', async () => {
      dansLEspace({ plan: 'p1' });
      serveur.expectOne(urlApi('/api/registre-usagers/u1')).flush(usager);
      await new Promise((resolution) => setTimeout(resolution, 0));
      serveur.expectOne(plans).flush([]);
      await new Promise((resolution) => setTimeout(resolution, 0));
      serveur.expectOne(`${plans}/p1`).flush({ ...plan, type: { ...plan.type, intersectoriel: true } });
      await stabiliser();
      expect(texte()).toContain('Plans de Gagnon, Paul');
      expect(texte()).toContain('PTI de M. Gagnon');
      expect(page().querySelector('#plans-terme')).toBeNull();
      expect(page().querySelector('h1')).toBeNull();
      expect(page().querySelector('ts-ciblage-des-types-de-plan')).toBeNull();
      expect(fixture.componentInstance.sectionsAffichees()).toEqual(['plans-de-l-usager', 'plan-affiche',
        'signature-de-la-version', 'remise-du-plan', 'chronologie-des-versions', 'partenaires-au-plan']);
      for (const section of fixture.componentInstance.sectionsAffichees()) {
        expect(page().querySelector(`#${section}`)).withContext(section).not.toBeNull();
      }
      // Le PSI lit ses partenaires (ADR-0178) : leurs propres essais en décrivent la carte.
      for (const lecture of serveur.match((r) => r.url.includes('/partenaires'))) {
        lecture.flush({}, { status: 503, statusText: 'Indisponible' });
      }
    });

    it('sans plan nommé, la liste seule; le plan choisi est marqué courant', async () => {
      dansLEspace();
      expect(fixture.componentInstance.sectionsAffichees()).toEqual([]);
      serveur.expectOne(urlApi('/api/registre-usagers/u1')).flush(usager);
      await new Promise((resolution) => setTimeout(resolution, 0));
      serveur.expectOne(plans).flush([{
        identifiant: 'p1', type: 'PTI', titre: 'PTI de M. Gagnon', ouvertPar: 'inf.tremblay',
        ouvertA: '2027-03-01T15:00:00Z', versionEnVigueur: 2, derniereVersion: 2, reviseA: '2027-03-20T15:00:00Z',
        elementsActifs: 1,
      }]);
      await stabiliser();
      expect(fixture.componentInstance.sectionsAffichees()).toEqual(['plans-de-l-usager']);
      expect(page().querySelector('ts-avancement-de-la-signature')).not.toBeNull();
      expect(page().querySelector('[aria-current]')).toBeNull();

      await lireLePlan();
      expect(page().querySelector('#plans-de-l-usager [aria-current="true"]')?.getAttribute('aria-label'))
        .toContain('PTI de M. Gagnon');
      expect(fixture.componentInstance.sectionsAffichees()).not.toContain('partenaires-au-plan');
    });

    it('un usager hors d’accès ne montre aucun plan', async () => {
      dansLEspace({ plan: 'p1' });
      serveur.expectOne(urlApi('/api/registre-usagers/u1')).flush({}, { status: 404, statusText: 'Introuvable' });
      await stabiliser();
      expect(texte()).not.toContain('Plans de');
      expect(fixture.componentInstance.sectionsAffichees()).toEqual([]);
    });
  });

  describe('selon un gabarit (ADR-0142)', () => {
    const pti: GabaritDePlan = {
      code: 'pti-oiiq', version: 1, libelle: 'PTI — structure OIIQ', libelleAnglais: 'TNP', aConfirmer: true,
      source: 'OIIQ', definiPar: 'pil', definiA: '2027-03-01T15:00:00Z',
      sections: [{ code: 'constats', libelle: 'Constats de l’évaluation', nature: 'REGISTRE', obligatoire: true,
        cloture: 'Résolu / satisfait', champs: [{ code: 'probleme', libelle: 'Problème ou besoin prioritaire',
          nature: 'TEXTE', obligatoire: true }] }],
    };
    const pii: GabaritDePlan = { ...pti, code: 'pii', libelle: 'PII', aConfirmer: false, sections: [{
      code: 'besoins', libelle: 'Besoins', nature: 'ELEMENTS', obligatoire: true, champs: [
        { code: 'problematique', libelle: 'Besoin identifié', nature: 'TEXTE', obligatoire: true },
        { code: 'echeance', libelle: 'Échéance prévue', nature: 'DATE', obligatoire: false }] }] };
    const gabaritDe = (type: string) => urlApi(`/api/plans-d-intervention/types/${type}/gabarit`);
    const ecranGabarit = () => ecran as unknown as {
      changerDeType(type: string): Promise<void>;
      gabaritEnClair(gabarit: GabaritDePlan | null): string;
      champ(code: string, parDefaut: string): string;
      champDe(gabarit: GabaritDePlan | null | undefined, code: string, parDefaut: string): string;
      rubrique(gabarit: GabaritDePlan | null | undefined, code: string): string;
    };

    async function ouvrirLeFormulaire(): Promise<void> {
      await choisirLUsager();
      const ouverture = ecran.preparerLOuverture();
      await listes();
      await ouverture;
    }

    it('choisir un type qui suit un PTI rend ses rubriques et retire les éléments', async () => {
      await ouvrirLeFormulaire();
      const choix = ecranGabarit().changerDeType('t1');
      serveur.expectOne(gabaritDe('t1')).flush({ gabarit: pti });
      await choix;
      await stabiliser();
      expect(ecran.contenu.elements).toEqual([]);
      expect(texte()).toContain('Constats de l’évaluation (obligatoire)');
      expect(texte()).toContain('Suit le gabarit « PTI — structure OIIQ », version 1 (à confirmer par l’organisme).');
      expect(texte()).not.toContain('Ajouter un élément');

      const libre = ecranGabarit().changerDeType('t2');
      serveur.expectOne(gabaritDe('t2')).flush({});
      await libre;
      expect(ecran.contenu.elements.length).toBe(1);
      expect(ecranGabarit().gabaritEnClair(null)).toContain('Forme libre');

      const panne = ecranGabarit().changerDeType('t3');
      serveur.expectOne(gabaritDe('t3')).flush({}, { status: 500, statusText: 'Panne' });
      await panne;
      await ecranGabarit().changerDeType('');
      expect(ecran.contenu.elements.length).toBe(1);
    });

    it('un PII renomme les champs des éléments et marque les facultatifs', async () => {
      await ouvrirLeFormulaire();
      const choix = ecranGabarit().changerDeType('t3');
      serveur.expectOne(gabaritDe('t3')).flush({ gabarit: pii });
      await choix;
      await stabiliser();
      expect(texte()).toContain('Besoin identifié');
      expect(texte()).toContain('Échéance prévue (facultatif)');
      expect(ecranGabarit().champ('moyens', 'Moyens')).toBe('Moyens');
      expect(ecranGabarit().gabaritEnClair(pii)).toBe('Suit le gabarit « PII », version 1.');
      expect(ecranGabarit().champDe(pii, 'echeance', 'x')).toBe('Échéance prévue');
      expect(ecranGabarit().champDe(null, 'echeance', 'x')).toBe('x');
      expect(ecranGabarit().rubrique(pti, 'constats')).toBe('Constats de l’évaluation');
      expect(ecranGabarit().rubrique(undefined, 'constats')).toBe('constats');

      ecran.titre = 'PII';
      const enregistrement = ecran.enregistrerLOuverture();
      const envoi = serveur.expectOne((r) => r.url === plans && r.method === 'POST');
      expect(envoi.request.body.contenu.inscriptions).toEqual([]);
      envoi.flush({ detail: 'refus' }, { status: 422, statusText: 'Unprocessable' });
      await enregistrement;
    });

    it('un plan norme se lit avec ses inscriptions, se révise avec elles, et sa comparaison les nomme', async () => {
      const norme: PlanLu = { ...plan, gabarit: pti, courante: { ...plan.courante, elements: [], inscriptions: [
        { cle: 'i1', section: 'constats', numero: 1, inscriteLe: '2027-03-01', initiales: 'JT',
          valeurs: { probleme: 'Plaie au talon' }, closeLe: '2027-03-20', closePar: 'JT' }] } };
      await choisirLUsager();
      const lecture = ecran.lire('p1');
      serveur.expectOne(`${plans}/p1`).flush(norme);
      await lecture;
      await stabiliser();
      expect(texte()).toContain('Plaie au talon');
      expect(texte()).toContain('Résolu / satisfait');

      const revision = ecran.preparerLaRevision(norme);
      serveur.expectOne(`${plans}/p1/versions/2`).flush(norme.courante);
      await new Promise((resolution) => setTimeout(resolution, 0));
      await listes(false);
      await revision;
      await stabiliser();
      expect(ecran.contenu.inscriptions?.length).toBe(1);
      expect(ecran.contenu.inscriptions?.[0].closeAvant).toBeTrue();

      const comparaison = ecran.comparer(norme);
      serveur.expectOne((r) => r.url === `${plans}/p1/comparaison`).flush({
        de: plan.chronologie[1], a: resume, dateDEntreeEnVigueurChangee: false, changements: [],
        inscriptions: [{ inscription: 'i1', section: 'constats', numero: 1, nature: 'CLOSE', natureEnClair: 'Close' }],
      });
      await comparaison;
      await stabiliser();
      expect(texte()).toContain('Close : Constats de l’évaluation, n° 1');
    });
  });
});
