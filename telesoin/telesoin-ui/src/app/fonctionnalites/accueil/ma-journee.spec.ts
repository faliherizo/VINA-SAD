import { HttpErrorResponse, provideHttpClient } from '@angular/common/http';
import { provideHttpClientTesting } from '@angular/common/http/testing';
import { ComponentFixture, TestBed } from '@angular/core/testing';
import { provideRouter } from '@angular/router';

import { ContexteUtilisateur } from '../../noyau/contexte-utilisateur';
import { Horloge } from '../../noyau/horloge';
import { MaJournee } from './ma-journee';
import { ServiceDeLAccueil } from './service-de-l-accueil';

const TOUTES = [
  'planification.agenda.consulter', 'prise-en-charge.taches.consulter', 'prise-en-charge.taches.compter',
  'dossier-sante.signatures.consulter', 'dossier-sante.dossier.consigner', 'prise-en-charge.taches.gerer',
  'services-rendus.services.confirmer',
];

const OCCURRENCE = {
  identifiant: 'o-1', debutLocal: '2026-12-02T08:30', dureeMinutes: 45, statut: 'PREVUE', libelleStatut: 'Prévue',
  usager: { identifiant: 'u-1', nom: 'Louise Tremblay' }, service: { libelle: 'Soins de plaie' },
  mode: { libelle: 'À domicile' }, consignes: [{ categorie: 'Visite à deux', texte: 'Chien non attaché.' }],
};
const SANS_USAGER = { ...OCCURRENCE, identifiant: 'o-2', usager: null, consignes: undefined, libelleStatut: 'Déplacée' };
const TACHE = { identifiant: 't-1', libelle: 'Réévaluer le risque de chute', nomUsager: 'Louise Tremblay',
  echeance: '2026-12-01T23:59:00Z', enRetard: true };
const DOCUMENT = { type: 'version-de-plan', document: 'p-1-v2', titre: 'PII — soins de plaie',
  libelleDuType: 'Plan d’intervention', nomDeLUsager: 'Louise Tremblay', etape: 'COSIGNATURE' };
const BROUILLON = { identifiant: 'b-1', nature: 'NOTE', usager: 'u-1', nomDeLUsager: 'Louise Tremblay',
  modifieA: '2026-12-02T15:10:00Z' };

/** US-573 (maquette E01) : « Ma journée » — tuiles, quatre cartes sous leurs permissions, et « Nouvelle tâche ». */
describe('Ma journée', () => {
  let permissions: Set<string>;
  let utilisateur: { identifiant: string; nomAffichage: string } | null;
  let service: jasmine.SpyObj<ServiceDeLAccueil>;

  beforeEach(() => {
    permissions = new Set(TOUTES);
    utilisateur = { identifiant: 'inf.tremblay', nomAffichage: 'Julie Tremblay, infirmière' };
    service = jasmine.createSpyObj<ServiceDeLAccueil>('ServiceDeLAccueil', [
      'interventionsDuJour', 'mesTaches', 'compteursDesTaches', 'aDecider', 'mesBrouillons', 'ouvrirUneTache',
    ]);
    service.interventionsDuJour.and.resolveTo([OCCURRENCE, SANS_USAGER] as never);
    service.mesTaches.and.resolveTo([TACHE, { ...TACHE, identifiant: 't-2', enRetard: false }] as never);
    service.compteursDesTaches.and.resolveTo({ ouvertes: 4, enRetard: 1, faitesTrenteJours: 3 });
    service.aDecider.and.resolveTo([DOCUMENT, { ...DOCUMENT, document: 'p-2-v1', etape: 'APPROBATION' }] as never);
    service.mesBrouillons.and.resolveTo([
      BROUILLON,
      { ...BROUILLON, identifiant: 'b-2', libelle: 'Visite à domicile' },
      { ...BROUILLON, identifiant: 'b-3', nature: 'FORMULAIRE', libelle: 'Évaluation des chutes', usager: 'u-2', nomDeLUsager: 'Marc Roy' },
    ] as never);
    service.ouvrirUneTache.and.resolveTo();
    TestBed.configureTestingModule({
      providers: [
        provideRouter([]),
        provideHttpClient(),
        provideHttpClientTesting(),
        { provide: ServiceDeLAccueil, useValue: service },
        {
          provide: ContexteUtilisateur,
          useValue: { possedeLaPermission: (permission: string) => permissions.has(permission), utilisateur: () => utilisateur },
        },
        { provide: Horloge, useValue: { maintenant: () => new Date('2026-12-02T12:00:00'), aujourdHui: () => '2026-12-02' } },
      ],
    });
  });

  async function monter(): Promise<ComponentFixture<MaJournee>> {
    const fixture = TestBed.createComponent(MaJournee);
    fixture.detectChanges();
    await stabiliser(fixture);
    return fixture;
  }

  async function stabiliser(fixture: ComponentFixture<MaJournee>): Promise<void> {
    for (let tour = 0; tour < 3; tour++) {
      await fixture.whenStable();
      await new Promise((suite) => setTimeout(suite));
      fixture.detectChanges();
    }
  }

  function page(fixture: ComponentFixture<MaJournee>): HTMLElement {
    return fixture.nativeElement as HTMLElement;
  }

  function carte(fixture: ComponentFixture<MaJournee>, titre: string): HTMLElement {
    return [...page(fixture).querySelectorAll<HTMLElement>('section')].find((une) =>
      une.querySelector('h2')?.textContent?.includes(titre))!;
  }

  function bouton(fixture: ComponentFixture<MaJournee>, libelle: string): HTMLButtonElement {
    return [...page(fixture).querySelectorAll<HTMLButtonElement>('button')].find((un) => un.textContent?.trim() === libelle)!;
  }

  it('titre à la date longue, nom, tuiles dont le nom contient le nombre, quatre cartes', async () => {
    const fixture = await monter();

    expect(page(fixture).querySelector('h1')?.textContent).toContain('Ma journée — mercredi 2 décembre 2026');
    expect(page(fixture).querySelector('.sous-titre')?.textContent).toContain('Julie Tremblay, infirmière');
    const tuiles = [...page(fixture).querySelectorAll('nav[aria-label="Résumé de la journée"] a')];
    expect(tuiles.map((tuile) => tuile.textContent?.replace(/\s+/g, ' ').trim())).toEqual([
      'Interventions aujourd’hui : 2', 'Tâches en retard : 1 En retard', 'À cosigner ou approuver : 2', 'Brouillons à terminer : 3',
    ]);
    expect(tuiles.map((tuile) => tuile.getAttribute('href'))).toEqual(['/agenda', '/taches', '/signatures', '/accueil#a-terminer-carte']);
    expect([...page(fixture).querySelectorAll('h2')].map((titre) => titre.textContent?.trim())).toEqual([
      'Mes interventions du jour', 'Mes tâches', 'À cosigner ou approuver', 'À terminer',
    ]);
    expect(service.interventionsDuJour).toHaveBeenCalledWith('2026-12-02');
    expect(service.mesTaches).toHaveBeenCalledWith('inf.tremblay');
  });

  it('une rangée d’intervention est un seul lien vers l’espace de l’usager; l’état et la consigne sont en mots', async () => {
    const fixture = await monter();
    const interventions = carte(fixture, 'Mes interventions du jour');
    const liens = [...interventions.querySelectorAll<HTMLAnchorElement>('li a')];

    expect(liens.length).toBe(1);
    expect(liens[0].getAttribute('href')).toBe('/usagers/u-1');
    expect(liens[0].textContent?.replace(/\s+/g, ' ')).toContain('08:30 · 45 min Louise Tremblay — Soins de plaie, À domicile Prévue, consigne');
    expect(liens[0].textContent).toContain(', consigne de sécurité en vigueur');
    expect(interventions.textContent).toContain('Chien non attaché.');
    expect(interventions.textContent).toContain('08:30 · 45 min Soins de plaie, À domicile Déplacée');
    expect(interventions.querySelector('a[href="/services-rendus"]')?.textContent).toContain('Confirmer les services rendus');
    expect(interventions.querySelector('a[href="/agenda"]')?.textContent).toContain('Voir mon agenda');
  });

  it('les tâches disent l’usager, l’échéance et le retard en mots; la file des signatures dit l’étape', async () => {
    const fixture = await monter();

    const taches = carte(fixture, 'Mes tâches');
    expect(taches.querySelectorAll('li').length).toBe(2);
    expect(taches.textContent).toContain('Louise Tremblay · échéance');
    expect(taches.querySelectorAll('.ts-badge').length).toBe(1);
    const aDecider = carte(fixture, 'À cosigner ou approuver');
    expect(aDecider.textContent).toContain('Plan d’intervention · Louise Tremblay · cosignature attendue');
    expect(aDecider.textContent).toContain('approbation attendue');
  });

  it('chaque brouillon mène aux notes et formulaires de son usager, nommé par sa nature', async () => {
    const fixture = await monter();
    const liens = [...carte(fixture, 'À terminer').querySelectorAll<HTMLAnchorElement>('li a')];

    expect(liens.map((lien) => lien.getAttribute('href'))).toEqual([
      '/usagers/u-1/notes-et-formulaires', '/usagers/u-1/notes-et-formulaires', '/usagers/u-2/notes-et-formulaires',
    ]);
    expect(liens[0].textContent).toContain('Note d’intervention — Louise Tremblay');
    expect(liens[1].textContent).toContain('Note « Visite à domicile » — Louise Tremblay');
    expect(liens[2].textContent).toContain('Formulaire « Évaluation des chutes » — Marc Roy');
    expect(liens[0].textContent).toContain('enregistré le');
  });

  it('listes vides : chaque carte le dit', async () => {
    service.interventionsDuJour.and.resolveTo([]);
    service.mesTaches.and.resolveTo([]);
    service.aDecider.and.resolveTo([]);
    service.mesBrouillons.and.resolveTo([]);
    const fixture = await monter();

    expect(page(fixture).textContent).toContain('Aucune intervention prévue aujourd’hui.');
    expect(page(fixture).textContent).toContain('Aucune tâche');
    expect(page(fixture).textContent).toContain('Rien à cosigner ni à approuver.');
    expect(page(fixture).textContent).toContain('Aucun brouillon à terminer.');
  });

  it('pendant la lecture, la tuile ne montre pas de nombre et la carte est occupée', async () => {
    service.interventionsDuJour.and.returnValue(new Promise(() => undefined));
    const fixture = await monter();

    const tuile = page(fixture).querySelector('nav a');
    expect([...tuile!.querySelectorAll('.ts-lecteur-ecran')].map((texte) => texte.textContent)).toContain('nombre en cours de lecture');
    expect(tuile?.querySelector('[aria-hidden="true"]')?.textContent).toBe('…');
    expect(carte(fixture, 'Mes interventions du jour').querySelector('[aria-busy="true"]')).not.toBeNull();
  });

  it('une carte en échec le dit seule, avec le motif, et « Réessayer » relit', async () => {
    service.aDecider.and.rejectWith(new HttpErrorResponse({ status: 403, error: { detail: 'Permission requise absente.' } }));
    const fixture = await monter();
    const aDecider = carte(fixture, 'À cosigner ou approuver');

    expect(aDecider.textContent).toContain('Les documents à cosigner ou à approuver ne peuvent pas être lus pour le moment.');
    expect(aDecider.textContent).toContain('Permission requise absente.');
    expect(carte(fixture, 'Mes tâches').textContent).toContain('Réévaluer le risque de chute');

    service.aDecider.and.resolveTo([]);
    aDecider.querySelector<HTMLButtonElement>('button')!.click();
    await fixture.whenStable();
    fixture.detectChanges();
    expect(service.aDecider).toHaveBeenCalledTimes(2);
    expect(carte(fixture, 'À cosigner ou approuver').textContent).toContain('Rien à cosigner ni à approuver.');
  });

  it('les autres cartes relisent aussi par « Réessayer »', async () => {
    service.interventionsDuJour.and.rejectWith(new Error('panne'));
    service.mesTaches.and.rejectWith(new Error('panne'));
    service.mesBrouillons.and.rejectWith(new Error('panne'));
    const fixture = await monter();

    for (const titre of ['Mes interventions du jour', 'Mes tâches', 'À terminer']) {
      carte(fixture, titre).querySelector<HTMLButtonElement>('button')!.click();
    }
    await fixture.whenStable();
    expect(service.interventionsDuJour).toHaveBeenCalledTimes(2);
    expect(service.mesTaches).toHaveBeenCalledTimes(2);
    expect(service.mesBrouillons).toHaveBeenCalledTimes(2);
  });

  it('une carte refusée d’avance n’est pas rendue, ni sa tuile; sans aucune, l’écran le dit', async () => {
    permissions = new Set(['questionnaires.formulaires.remplir']);
    let fixture = await monter();
    expect([...page(fixture).querySelectorAll('h2')].map((titre) => titre.textContent?.trim())).toEqual(['À terminer']);
    expect(page(fixture).querySelectorAll('nav a').length).toBe(1);
    expect(bouton(fixture, 'Nouvelle tâche')).toBeUndefined();

    permissions = new Set();
    utilisateur = null;
    fixture = await monter();
    expect(page(fixture).querySelector('nav')).toBeNull();
    expect(page(fixture).textContent).toContain('Aucune carte de la journée ne vous est ouverte');
    expect(service.mesTaches).not.toHaveBeenCalledWith('');
  });

  describe('Nouvelle tâche', () => {
    async function ouvrir(): Promise<ComponentFixture<MaJournee>> {
      const fixture = await monter();
      bouton(fixture, 'Nouvelle tâche').click();
      fixture.detectChanges();
      await fixture.whenStable();
      return fixture;
    }

    function champ(fixture: ComponentFixture<MaJournee>, rang: number): HTMLInputElement {
      return page(fixture).querySelector<HTMLInputElement>(`#ma-journee-nouvelle-tache input[type="${rang === 0 ? 'text' : 'date'}"]`)!;
    }

    function choisirLUsager(fixture: ComponentFixture<MaJournee>): void {
      (fixture.componentInstance as unknown as { usagerChoisi: { set(valeur: string): void } }).usagerChoisi.set('u-1');
    }

    it('s’ouvre sous l’en-tête, le focus au premier champ; « Annuler » le referme et rend le focus au bouton', async () => {
      const fixture = await ouvrir();
      document.body.appendChild(page(fixture));

      expect(bouton(fixture, 'Nouvelle tâche').getAttribute('aria-expanded')).toBe('true');
      expect(page(fixture).querySelector('#ma-journee-nouvelle-tache h2')?.textContent).toContain('Ouvrir une tâche');

      bouton(fixture, 'Annuler').click();
      fixture.detectChanges();
      await fixture.whenStable();
      expect(page(fixture).querySelector('#ma-journee-nouvelle-tache')).toBeNull();
      expect(bouton(fixture, 'Nouvelle tâche').getAttribute('aria-expanded')).toBe('false');
      page(fixture).remove();
    });

    it('le bouton bascule le formulaire', async () => {
      const fixture = await ouvrir();
      bouton(fixture, 'Nouvelle tâche').click();
      fixture.detectChanges();
      expect(page(fixture).querySelector('#ma-journee-nouvelle-tache')).toBeNull();
    });

    it('dit quoi corriger : l’usager, puis ce qu’il faut faire', async () => {
      const fixture = await ouvrir();

      bouton(fixture, 'Ouvrir la tâche').click();
      fixture.detectChanges();
      expect(page(fixture).querySelector('[role="alert"]')?.textContent).toContain('Choisissez l’usager visé par la tâche');

      choisirLUsager(fixture);
      fixture.detectChanges();
      bouton(fixture, 'Ouvrir la tâche').click();
      fixture.detectChanges();
      expect(page(fixture).querySelector('[role="alert"]')?.textContent).toContain('Dites ce qu');
      expect(service.ouvrirUneTache).not.toHaveBeenCalled();
    });

    it('ouvre la tâche, referme le formulaire et relit les tâches', async () => {
      const fixture = await ouvrir();
      choisirLUsager(fixture);
      fixture.detectChanges();
      champ(fixture, 0).value = '  Rappeler la famille ';
      champ(fixture, 1).value = '2026-12-03';

      bouton(fixture, 'Ouvrir la tâche').click();
      await stabiliser(fixture);

      expect(service.ouvrirUneTache).toHaveBeenCalledWith('u-1', 'Rappeler la famille', new Date('2026-12-03T23:59:00').toISOString());
      expect(page(fixture).querySelector('#ma-journee-nouvelle-tache')).toBeNull();
      expect(service.mesTaches).toHaveBeenCalledTimes(2);
      expect(service.compteursDesTaches).toHaveBeenCalledTimes(2);
    });

    it('un refus du serveur est dit dans le formulaire, qui reste ouvert', async () => {
      service.ouvrirUneTache.and.rejectWith(new HttpErrorResponse({ status: 422, error: { detail: 'Usager hors de vos équipes.' } }));
      const fixture = await ouvrir();
      choisirLUsager(fixture);
      fixture.detectChanges();
      champ(fixture, 0).value = 'Rappeler';
      champ(fixture, 1).value = '2026-12-03';

      bouton(fixture, 'Ouvrir la tâche').click();
      await stabiliser(fixture);

      expect(page(fixture).querySelector('[role="alert"]')?.textContent).toContain('Usager hors de vos équipes.');
      expect(page(fixture).querySelector('#ma-journee-nouvelle-tache')).not.toBeNull();
    });
  });
});
