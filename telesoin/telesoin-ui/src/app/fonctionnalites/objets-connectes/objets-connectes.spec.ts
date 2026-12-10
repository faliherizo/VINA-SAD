import { provideHttpClient } from '@angular/common/http';
import { provideHttpClientTesting } from '@angular/common/http/testing';
import { WritableSignal, computed, signal } from '@angular/core';
import { ComponentFixture, TestBed } from '@angular/core/testing';
import { provideRouter } from '@angular/router';

import { ContexteUtilisateur } from '../../noyau/contexte-utilisateur';
import { PaginationServeur } from '../../partage/pagination-serveur';
import { ObjetsConnectes } from './objets-connectes';
import { ServiceObjetsConnectes, TrameArchivee, VueAppairage, VueModele, VueTrameSimulee } from './service-objets-connectes';

const appairage = (partiel: Partial<VueAppairage> = {}): VueAppairage => ({
  numeroDeSerie: 'OXY-001', codeModele: 'NONIN', fabricant: 'Nonin', modele: '3230', famille: 'OXYMETRE',
  protocole: 'BLE', format: null, usager: 'u-1', appairePar: 'mag.roy', appaireA: '2026-11-01T12:00:00Z',
  termineA: null, motifDeFin: null, actif: true,
  ...partiel,
});

const modele = (partiel: Partial<VueModele> = {}): VueModele =>
  ({
    code: 'NONIN', fabricant: 'Nonin', modele: '3230', famille: 'OXYMETRE', libelleFamille: 'Oxymètre',
    statutCommercial: 'Commercialisé', homologationSanteCanada: 'Classe II', parametresRecueillis: ['SpO2', 'Pouls'],
    precision: '±2 %', frequenceHeures: 12, protocole: 'BLE', libelleProtocole: 'Bluetooth basse énergie', format: 'GATT',
    libelleFormat: 'GATT', connectivite: 'Passerelle domestique', exigeUnePasserelle: true, fonctionneHorsConnexion: true,
    mesuresMemorisees: 40, autonomieJours: 90, appariement: 'Code à six chiffres', consommables: 'Piles AAA',
    installation: 'Par le magasin', entretien: 'Mensuel', desinfection: 'Lingette', dureeDeVieJours: 1460,
    miseAJourMicrologiciel: 'Par la passerelle', cybersecurite: 'Chiffrement', optionSansTelephone: 'Passerelle cellulaire',
    convientSansTelephone: true, miseEnService: [{ rang: 1, intitule: 'Brancher la passerelle', detail: 'Près du lit' }],
    contratDeDonnees: 'spo2:int',
    ...partiel,
  }) as VueModele;

/** Catalogue, appairage, simulation, appareils connectés et trames : ce que chaque geste demande au service. */
describe('Objets connectés', () => {
  let catalogue: WritableSignal<readonly VueModele[]>;
  let elements: WritableSignal<readonly VueAppairage[]>;
  let enChargement: WritableSignal<boolean>;
  let inspecte: WritableSignal<string | null>;
  let trames: WritableSignal<readonly TrameArchivee[]>;
  let simulation: WritableSignal<VueTrameSimulee | null>;
  let cherche: boolean;
  let service: jasmine.SpyObj<ServiceObjetsConnectes>;
  let fixture: ComponentFixture<ObjetsConnectes>;
  const racine = (): HTMLElement => fixture.nativeElement as HTMLElement;
  const textes = (selecteur: string): string[] =>
    [...racine().querySelectorAll(selecteur)].map((noeud) => noeud.textContent!.replace(/\s+/g, ' ').trim());
  const bouton = (debut: string): HTMLButtonElement =>
    [...racine().querySelectorAll<HTMLButtonElement>('button')].find((candidat) => candidat.textContent!.trim().startsWith(debut))!;
  const champ = (selecteur: string): HTMLInputElement => racine().querySelector<HTMLInputElement>(selecteur)!;
  const numero = (): HTMLInputElement => racine().querySelectorAll<HTMLInputElement>('.saisie input.ts-champ__controle')[0];

  async function stabiliser(): Promise<void> {
    fixture.detectChanges();
    await fixture.whenStable();
    await new Promise((suite) => setTimeout(suite));
    fixture.detectChanges();
  }

  function confirmer(): void {
    racine().querySelector('ts-saisie-dans-le-flux form')!.dispatchEvent(new Event('submit', { cancelable: true }));
  }

  async function monter(): Promise<void> {
    service = jasmine.createSpyObj<ServiceObjetsConnectes>(
      'ServiceObjetsConnectes',
      ['rafraichir', 'clore', 'inspecter', 'appairer', 'simuler', 'deposerLaSimulation', 'basculerSansTelephone'],
      {
        catalogue, elements, enChargement, trames, inspecte, simulation,
        sansTelephone: signal(false),
        total: computed(() => elements().length),
        nombreCharges: computed(() => elements().length),
        pages: new PaginationServeur(computed(() => ({ elements: elements(), numeroPage: 0, taillePage: 10, total: elements().length })), () => Promise.resolve()),
        appareilsActifs: computed(() => elements().filter((ligne) => ligne.actif).length),
      },
    );
    service.rafraichir.and.resolveTo();
    service.clore.and.resolveTo(true);
    service.appairer.and.resolveTo(true);
    service.simuler.and.resolveTo();
    TestBed.configureTestingModule({
      imports: [ObjetsConnectes],
      providers: [
        provideHttpClient(),
        provideHttpClientTesting(),
        provideRouter([]),
        { provide: ServiceObjetsConnectes, useValue: service },
        { provide: ContexteUtilisateur, useValue: { possedeUnDes: () => cherche, possedeLaPermission: () => cherche } },
      ],
    });
    fixture = TestBed.createComponent(ObjetsConnectes);
    document.body.appendChild(fixture.nativeElement);
    await stabiliser();
  }

  beforeEach(() => {
    catalogue = signal<readonly VueModele[]>([modele()]);
    elements = signal<readonly VueAppairage[]>([appairage()]);
    enChargement = signal(false);
    inspecte = signal<string | null>(null);
    trames = signal<readonly TrameArchivee[]>([]);
    simulation = signal<VueTrameSimulee | null>(null);
    cherche = true;
  });

  afterEach(() => racine().remove());

  describe('clôture d’un appairage', () => {
    beforeEach(() => monter());

    it('le motif s’ouvre sous la ligne, le motif courant proposé; vidé, il est exigé; confirmé, il part', async () => {
      const declencheur = bouton('Clore');
      declencheur.click();
      await stabiliser();

      expect(declencheur.getAttribute('aria-expanded')).toBe('true');
      const ligne = racine().querySelector('tr.saisie-de-cloture')!;
      expect(ligne.querySelector('td')!.getAttribute('colspan')).toBe('7');
      expect(ligne.querySelector('#cloture-OXY-001-titre')!.textContent).toContain('Clore l’appairage OXY-001');
      const motif = ligne.querySelector<HTMLInputElement>('#cloture-OXY-001-motif')!;
      expect(motif.value).toBe('Récupération de fin de suivi');
      expect(document.activeElement).toBe(motif);

      motif.value = ' ';
      motif.dispatchEvent(new Event('input'));
      confirmer();
      await stabiliser();
      expect(service.clore).not.toHaveBeenCalled();
      expect(ligne.querySelector('#cloture-OXY-001-motif-erreur')).not.toBeNull();

      motif.value = 'Appareil perdu';
      motif.dispatchEvent(new Event('input'));
      confirmer();
      await stabiliser();
      expect(service.clore).toHaveBeenCalledOnceWith('OXY-001', 'Appareil perdu');
      expect(racine().querySelector('tr.saisie-de-cloture')).toBeNull();
      expect(document.activeElement).toBe(declencheur);
    });

    it('un refus garde le motif ouvert; Annuler, comme un second clic, le referme', async () => {
      service.clore.and.resolveTo(false);
      bouton('Clore').click();
      await stabiliser();
      confirmer();
      await stabiliser();
      expect(service.clore).toHaveBeenCalledOnceWith('OXY-001', 'Récupération de fin de suivi');
      expect(racine().querySelector('tr.saisie-de-cloture')).not.toBeNull();

      bouton('Annuler').click();
      await stabiliser();
      expect(racine().querySelector('tr.saisie-de-cloture')).toBeNull();

      bouton('Clore').click();
      await stabiliser();
      bouton('Clore').click();
      await stabiliser();
      expect(racine().querySelector('tr.saisie-de-cloture')).toBeNull();
    });
  });

  describe('catalogue', () => {
    it('lit le catalogue au démarrage; la fiche d’un modèle s’ouvre et se referme, avec sa mise en service', async () => {
      catalogue.set([modele(), modele({ code: 'CELL', exigeUnePasserelle: false, fonctionneHorsConnexion: false, miseEnService: [] })]);
      await monter();
      expect(service.rafraichir).toHaveBeenCalled();
      expect(textes('.modele__resume .ts-badge--succes')).toEqual(['Sans passerelle']);

      const [premier, second] = [...racine().querySelectorAll<HTMLButtonElement>('.modele__resume')];
      premier.click();
      await stabiliser();
      expect(premier.getAttribute('aria-expanded')).toBe('true');
      expect(racine().querySelector('#fiche-NONIN')!.textContent).toContain('40 mesures mémorisées puis retransmises');
      expect(textes('.etape__texte strong')).toEqual(['Brancher la passerelle']);
      expect(textes('.etape__detail')).toEqual(['Près du lit']);

      second.click();
      await stabiliser();
      expect(racine().querySelector('#fiche-NONIN')).toBeNull();
      expect(racine().querySelector('#fiche-CELL')!.textContent).toContain('Non : la trame est perdue si le réseau manque');
      second.click();
      await stabiliser();
      expect(racine().querySelector('#fiche-CELL')).toBeNull();

      bouton('Sans téléphone ni Internet').click();
      expect(service.basculerSansTelephone).toHaveBeenCalledTimes(1);
    });

    it('un filtre sans modèle le dit', async () => {
      catalogue.set([]);
      await monter();
      expect(textes('.modeles .vide')).toEqual(['Aucun modèle ne correspond au filtre appliqué.']);
    });
  });

  describe('connexion d’un appareil', () => {
    it('avec la recherche d’usager : rien ne part sans numéro; connecté, le formulaire se vide', async () => {
      await monter();
      const connecter = bouton('Connecter');
      expect(connecter.disabled).withContext('aucun usager choisi').toBeTrue();
      (fixture.componentInstance as unknown as { usagerChoisi: WritableSignal<string> }).usagerChoisi.set('u-7');
      await stabiliser();
      expect(connecter.disabled).toBeFalse();

      connecter.click();
      await stabiliser();
      expect(service.appairer).not.toHaveBeenCalled();

      service.appairer.and.resolveTo(false);
      numero().value = ' OXY-002 ';
      connecter.click();
      await stabiliser();
      expect(service.appairer).toHaveBeenCalledOnceWith('OXY-002', 'NONIN', 'u-7');
      expect(numero().value).withContext('refusé : la saisie reste').toBe(' OXY-002 ');

      service.appairer.and.resolveTo(true);
      connecter.click();
      await stabiliser();
      expect(numero().value).toBe('');
      expect(connecter.disabled).toBeTrue();
    });

    it('sans droit de parcourir la cohorte, l’identifiant se saisit; connecté, le champ se vide', async () => {
      cherche = false;
      await monter();
      expect(racine().querySelector('ts-selecteur-usager')).toBeNull();
      const usager = champ('input[aria-describedby="aide-usager-parc"]');
      numero().value = 'OXY-003';
      bouton('Connecter').click();
      await stabiliser();
      expect(service.appairer).withContext('identifiant manquant').not.toHaveBeenCalled();

      usager.value = ' u-8 ';
      bouton('Connecter').click();
      await stabiliser();
      expect(service.appairer).toHaveBeenCalledOnceWith('OXY-003', 'NONIN', 'u-8');
      expect(usager.value).toBe('');
    });

    it('simule une trame seulement avec un numéro et une valeur; la trame se lit et se dépose', async () => {
      await monter();
      bouton('Simuler une trame').click();
      await stabiliser();
      expect(service.simuler).withContext('sans numéro').not.toHaveBeenCalled();

      numero().value = 'OXY-001';
      const valeur = champ('input[type="number"]');
      valeur.value = '';
      bouton('Simuler une trame').click();
      await stabiliser();
      expect(service.simuler).withContext('sans valeur').not.toHaveBeenCalled();

      valeur.value = '93.5';
      bouton('Simuler une trame').click();
      await stabiliser();
      expect(service.simuler).toHaveBeenCalledOnceWith('OXY-001', 'NONIN', 93.5);

      simulation.set({ numeroDeSerie: 'OXY-001', codeModele: 'NONIN', chargeHexadecimale: null, champs: { spo2: '93', pouls: '71' }, recueA: '' });
      await stabiliser();
      expect(textes('.trame-simulee code')).toEqual(['spo2 = 93 · pouls = 71']);
      simulation.set({ numeroDeSerie: 'OXY-001', codeModele: 'NONIN', chargeHexadecimale: '0A5D', champs: {}, recueA: '' });
      await stabiliser();
      expect(textes('.trame-simulee code')).toEqual(['0A5D']);

      bouton('Déposer cette trame').click();
      expect(service.deposerLaSimulation).toHaveBeenCalledTimes(1);
    });
  });

  describe('appareils connectés et trames', () => {
    it('en chargement, un squelette; sans appareil, la liste le dit', async () => {
      elements.set([]);
      enChargement.set(true);
      await monter();
      expect(racine().querySelector('.squelette-ligne')).not.toBeNull();
      enChargement.set(false);
      await stabiliser();
      expect(textes('.bloc .vide')).toContain("Aucun appareil n'est connecté au dossier d'un usager.");
      expect(racine().querySelector('table')).toBeNull();
    });

    it('abrège l’identifiant de l’usager; un appareil clos dit son motif et ne se clôt plus', async () => {
      elements.set([
        appairage({ usager: '11111111-2222-3333-4444-555555555555' }),
        appairage({ numeroDeSerie: 'OXY-009', usager: 'u-2', actif: false, motifDeFin: 'Fin de suivi', modele: null, protocole: null }),
      ]);
      await monter();
      expect(textes('td.identifiant')).toEqual(['11111111…', 'u-2']);
      expect(textes('tbody tr:nth-child(2) td')[1]).toBe('NONIN');
      expect(textes('tbody tr:nth-child(2) td')[2]).toBe('—');
      expect(textes('tbody tr:nth-child(2) .meta')).toEqual(['Fin de suivi']);
      expect(textes('tbody tr:nth-child(2) button').map((texte) => texte.split(' ')[0])).toEqual(['Trames']);
    });

    it('les trames d’un appareil : décodées ou refusées avec leur motif, absentes, et « Fermer »', async () => {
      await monter();
      bouton('Trames').click();
      expect(service.inspecter).toHaveBeenCalledWith('OXY-001');

      inspecte.set('OXY-001');
      await stabiliser();
      expect(textes('section .vide')).toContain('Aucune trame reçue de cet appareil.');

      trames.set([
        { numeroDeSerie: 'OXY-001', codeModele: 'NONIN', charge: '0A5D', recueA: '2026-12-01T12:00:00Z', resultat: 'DECODEE' },
        { numeroDeSerie: 'OXY-001', codeModele: 'NONIN', charge: 'FFFF', recueA: '2026-12-01T13:00:00Z', resultat: 'REFUSEE : somme de contrôle' },
      ]);
      await stabiliser();
      expect(textes('.trame .ts-badge')).toEqual(['Décodée', 'Refusée']);
      expect([...racine().querySelectorAll('.trame .ts-badge')].map((badge) => badge.classList.contains('ts-badge--succes')))
        .toEqual([true, false]);
      expect(textes('.trame__motif')).toEqual(['REFUSEE : somme de contrôle']);
      expect(racine().querySelectorAll('.trame--refusee').length).toBe(1);

      bouton('Fermer').click();
      expect(service.inspecter).toHaveBeenCalledWith(null);
    });
  });
});
