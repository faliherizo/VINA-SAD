import { HttpHeaders, provideHttpClient } from '@angular/common/http';
import { HttpTestingController, provideHttpClientTesting } from '@angular/common/http/testing';
import { ComponentFixture, TestBed } from '@angular/core/testing';

import { urlApi } from '../../noyau/configuration';
import { Notifications } from '../../noyau/notifications';
import { Donnees, VueCleDuDestinataire, VueDemande, VuePaquet } from './donnees';

/** Données de l'établissement (FONC-S03, FONC-S04, FONC-T07) : export, manifeste, demandes. */
describe('Écran des données de l’établissement', () => {
  let fixture: ComponentFixture<Donnees>;
  let http: HttpTestingController;
  let ecran: Record<string, (...args: never[]) => unknown>;

  const paquets = urlApi('/api/administration/donnees/paquets');
  const demandes = urlApi('/api/administration/donnees/demandes');
  const exportation = urlApi('/api/administration/donnees/export');
  const cle = urlApi('/api/administration/donnees/cle-du-destinataire');
  const enVigueur: VueCleDuDestinataire = {
    empreinte: '0123456789ABCDEF0123456789ABCDEF01234567', algorithme: 'RSA', bits: 4096,
    enregistreePar: 'admin.cn', enregistreeA: '2026-11-20T15:00:00Z',
  };

  const paquet: VuePaquet = {
    identifiant: 'p-1', produitA: '2026-11-17T15:00:00Z', produitPar: 'admin.cn', versionDuSchema: '045-dictionnaire-des-donnees',
    empreinte: 'ab'.repeat(32), octets: 2_621_440, lignes: 12_345, demande: 'd-2',
    fichiers: [
      { nom: 'donnees/usager.csv', lignes: 42, octets: 5120, empreinte: 'cd'.repeat(32) },
      { nom: 'manifeste.json', lignes: 0, octets: 900, empreinte: 'ef'.repeat(32) },
    ],
  };
  const enCours: VueDemande = {
    identifiant: 'd-1', objet: 'Dossiers des usagers 2026', recueLe: '2026-11-10', echeance: '2026-11-24',
    consigneePar: 'admin.cn', consigneeA: '2026-11-10T14:00:00Z', situation: 'EN_COURS', joursRestants: 7, remise: null,
  };
  const remise: VueDemande = {
    ...enCours, identifiant: 'd-2', objet: 'Journal 2025', situation: 'REMISE_DANS_LE_DELAI', joursRestants: -3,
    remise: { paquet: 'p-1', remiseA: '2026-11-17T15:00:00Z', empreinte: 'ab'.repeat(32) },
  };

  async function stabiliser(): Promise<void> {
    await new Promise((resolution) => setTimeout(resolution, 0));
    fixture.detectChanges();
  }

  async function charger(listePaquets: VuePaquet[], listeDemandes: VueDemande[],
                         cleEnVigueur: VueCleDuDestinataire | null = null): Promise<void> {
    http.match(paquets).forEach((r) => r.flush(listePaquets));
    http.match(demandes).forEach((r) => r.flush(listeDemandes));
    http.match((r) => r.url === cle && r.method === 'GET').forEach((r) => r.flush(cleEnVigueur));
    await stabiliser();
  }

  function texte(): string {
    return (fixture.nativeElement as HTMLElement).textContent?.replace(/\s+/g, ' ') ?? '';
  }

  beforeEach(() => {
    TestBed.configureTestingModule({ imports: [Donnees], providers: [provideHttpClient(), provideHttpClientTesting()] });
    http = TestBed.inject(HttpTestingController);
    fixture = TestBed.createComponent(Donnees);
    ecran = fixture.componentInstance as never;
    fixture.detectChanges();
  });

  afterEach(() => http.verify());

  it('dit qu’aucun paquet ni aucune demande n’existe encore, et survit à un échec de lecture', async () => {
    http.expectOne(paquets).flush(null, { status: 500, statusText: 'Erreur' });
    http.expectOne(demandes).flush([]);
    http.expectOne(cle).flush(null, { status: 500, statusText: 'Erreur' });
    await stabiliser();

    expect(texte()).toContain('Aucun paquet produit pour l\'instant.');
    expect(texte()).toContain('Aucune demande consignée.');
    expect(texte()).toContain('Aucune clé enregistrée : l\'archive est exportée en clair.');
    expect(texte()).toContain('Exporter toutes les données (ZIP)');
  });

  it('rend le manifeste lisible : empreinte de l’archive, fichiers, lignes et empreintes', async () => {
    await charger([paquet, { ...paquet, identifiant: 'p-0', octets: 300, demande: null }], [enCours, remise]);

    expect(texte()).toContain('par admin.cn');
    // En français canadien (ADR-0121) : espace fine insécable entre les milliers, virgule décimale.
    expect(texte().replace(/\s/g, ' ')).toContain('12 345 ligne(s), 2 fichier(s), 2,5 Mo');
    expect(texte()).toContain('1 Ko');
    expect(texte()).toContain('ab'.repeat(32));
    expect(texte()).toContain('Remis pour une demande');
    const manifeste = (fixture.nativeElement as HTMLElement).querySelector('details')!;
    expect(manifeste.querySelector('summary')!.textContent).toContain('Manifeste (2 fichiers, schéma 045-dictionnaire-des-donnees)');
    expect(manifeste.textContent).toContain('donnees/usager.csv');
    expect(manifeste.textContent).toContain('cd'.repeat(32));
  });

  it('montre le délai restant, le dépassement et la remise de chaque demande', async () => {
    await charger([], [
      enCours,
      { ...enCours, identifiant: 'd-3', joursRestants: 0 },
      { ...enCours, identifiant: 'd-4', situation: 'ECHEANCE_DEPASSEE', joursRestants: -2 },
      remise,
      { ...remise, identifiant: 'd-5', situation: 'REMISE_EN_RETARD' },
    ]);

    const lignes = (fixture.nativeElement as HTMLElement).querySelectorAll('tbody tr');
    expect(lignes[0].textContent).toContain('En cours — 7 jour(s) restant(s)');
    expect(lignes[0].querySelector('.ts-badge')!.classList).toContain('ts-badge--vigilance');
    expect(lignes[1].textContent).toContain('échéance aujourd’hui');
    expect(lignes[2].textContent).toContain('Délai dépassé de 2 jour(s)');
    expect(lignes[2].querySelector('.ts-badge')!.classList).toContain('ts-badge--critique');
    expect(lignes[3].textContent).toContain('Remise dans le délai');
    expect(lignes[3].textContent).toContain('ab'.repeat(32));
    expect(lignes[3].querySelector('.ts-badge')!.classList).toContain('ts-badge--succes');
    expect(lignes[4].textContent).toContain('Remise en retard');
    expect(lignes[4].querySelector('.ts-badge')!.classList).toContain('ts-badge--urgente');
    const choix = Array.from((fixture.nativeElement as HTMLElement).querySelectorAll('#donnees-demande option'));
    expect(choix.map((option) => (option as HTMLOptionElement).value)).toEqual(['', 'd-1', 'd-3', 'd-4']);
  });

  it('exporte en réponse à une demande, enregistre l’archive sous son nom et en annonce l’empreinte', async () => {
    await charger([], [enCours]);
    const succes = spyOn(TestBed.inject(Notifications), 'succes');
    spyOn(URL, 'createObjectURL').and.returnValue('blob:donnees');
    const revoquer = spyOn(URL, 'revokeObjectURL');
    const cliquer = spyOn(HTMLAnchorElement.prototype, 'click');
    (ecran['demandeServie'] as unknown as { set(v: string): void }).set('d-1');

    const enCoursDExport = ecran['exporter'](new Event('submit') as never) as Promise<void>;
    fixture.detectChanges();
    expect(texte()).toContain('Export en cours…');
    const requete = http.expectOne((r) => r.url === exportation);
    expect(requete.request.params.get('demande')).toBe('d-1');
    expect(requete.request.responseType).toBe('blob');
    requete.flush(new Blob(['PK']), {
      headers: new HttpHeaders({ 'Content-Disposition': 'attachment; filename="donnees-SQ-CN-2026-11-17.zip"' }),
    });
    await stabiliser();
    http.expectOne(paquets).flush([paquet]);
    http.expectOne(demandes).flush([remise]);
    await enCoursDExport;
    fixture.detectChanges();

    expect((cliquer.calls.mostRecent().object as HTMLAnchorElement).download).toBe('donnees-SQ-CN-2026-11-17.zip');
    expect(revoquer).toHaveBeenCalledWith('blob:donnees');
    expect(succes).toHaveBeenCalledWith('Données exportées.', 'La remise est inscrite au registre des demandes.');
    expect((fixture.nativeElement as HTMLElement).querySelector('.confirmation')!.textContent)
      .toContain(`Données exportées : donnees-SQ-CN-2026-11-17.zip. Empreinte SHA-256 de l'archive : ${'ab'.repeat(32)}.`);
    expect(texte()).toContain('Exporter toutes les données (ZIP)');
  });

  it('sans demande ni nom fourni, exporte sous un nom par défaut; un refus rend le bouton', async () => {
    await charger([], []);
    spyOn(URL, 'createObjectURL').and.returnValue('blob:donnees');
    spyOn(URL, 'revokeObjectURL');
    const cliquer = spyOn(HTMLAnchorElement.prototype, 'click');
    const succes = spyOn(TestBed.inject(Notifications), 'succes');

    const reussi = ecran['exporter'](new Event('submit') as never) as Promise<void>;
    const requete = http.expectOne((r) => r.url === exportation);
    expect(requete.request.params.keys()).toEqual([]);
    requete.flush(new Blob(['PK']));
    await stabiliser();
    http.expectOne(paquets).flush([]);
    http.expectOne(demandes).flush([]);
    await reussi;
    fixture.detectChanges();
    expect((cliquer.calls.mostRecent().object as HTMLAnchorElement).download).toBe('donnees-de-l-etablissement.zip');
    expect(succes).toHaveBeenCalledWith('Données exportées.', undefined);
    expect(texte()).toContain('Empreinte SHA-256 de l\'archive : inconnue.');

    const echoue = ecran['exporter'](new Event('submit') as never) as Promise<void>;
    http.expectOne((r) => r.url === exportation).flush(new Blob(), { status: 403, statusText: 'Interdit' });
    await echoue;
    fixture.detectChanges();
    expect(texte()).toContain('Exporter toutes les données (ZIP)');
  });

  it('ADR-0083 : montre la clé en vigueur, groupée comme gpg l’affiche, et annonce une archive chiffrée', async () => {
    await charger([{ ...paquet, chiffrement: { cleDuDestinataire: enVigueur.empreinte, empreinte: '9f'.repeat(32), octets: 4096 } },
      { ...paquet, identifiant: 'p-0', demande: null }], [], enVigueur);

    expect(texte()).toContain('0123 4567 89AB CDEF 0123 4567 89AB CDEF 0123 4567');
    expect(texte()).toContain('RSA, 4096 bits');
    expect(texte()).toContain('par admin.cn');
    expect(texte()).toContain('L\'archive sera chiffrée pour la clé du destinataire');
    expect(texte()).toContain('Exporter toutes les données (ZIP chiffré)');
    expect(texte()).toContain('Remplacer la clé');
    expect(texte()).toContain('Nouvelle clé publique (remplace la clé en vigueur)');
    expect(texte()).toContain('9f'.repeat(32));
    expect(texte()).toContain('fichier chiffré de 4 Ko');
    expect(texte()).toContain('Remise en clair : aucune clé du destinataire n\'était enregistrée.');
  });

  it('enregistre la clé collée, l’annonce et vide le champ; la remplace ensuite', async () => {
    await charger([], []);
    const succes = spyOn(TestBed.inject(Notifications), 'succes');
    (ecran['armure'] as unknown as { set(v: string): void }).set('-----BEGIN PGP PUBLIC KEY BLOCK-----');

    const enregistrement = ecran['enregistrerLaCle'](new Event('submit') as never) as Promise<void>;
    const requete = http.expectOne((r) => r.url === cle && r.method === 'PUT');
    expect(requete.request.body).toEqual({ armure: '-----BEGIN PGP PUBLIC KEY BLOCK-----' });
    requete.flush(enVigueur);
    await enregistrement;
    fixture.detectChanges();

    expect(succes).toHaveBeenCalledWith('Clé du destinataire enregistrée.');
    expect(texte()).toContain('Clé enregistrée. Empreinte : 0123 4567');
    expect((ecran['armure'] as unknown as () => string)()).toBe('');

    const remplacement = ecran['enregistrerLaCle'](new Event('submit') as never) as Promise<void>;
    http.expectOne((r) => r.url === cle && r.method === 'PUT').flush({ ...enVigueur, empreinte: 'F'.repeat(40) });
    await remplacement;
    fixture.detectChanges();
    expect(succes).toHaveBeenCalledWith('Clé du destinataire remplacée.');
    expect(texte()).toContain('Clé remplacée.');
  });

  it('un refus dit quoi corriger sous le champ, relié à lui, et garde la saisie', async () => {
    await charger([], []);
    (ecran['armure'] as unknown as { set(v: string): void }).set('ssh-rsa AAAA');

    const refus = ecran['enregistrerLaCle'](new Event('submit') as never) as Promise<void>;
    http.expectOne((r) => r.url === cle && r.method === 'PUT')
      .flush({ detail: 'Clé trop faible : RSA de 2048 bits; il en faut au moins 3072.' }, { status: 422, statusText: 'Refusé' });
    await refus;
    fixture.detectChanges();

    const champ = (fixture.nativeElement as HTMLElement).querySelector('#cle-armure')!;
    expect(champ.getAttribute('aria-invalid')).toBe('true');
    expect(champ.getAttribute('aria-describedby')).toBe('cle-aide cle-erreur');
    expect((fixture.nativeElement as HTMLElement).querySelector('#cle-erreur')!.textContent).toContain('il en faut au moins 3072');
    expect((ecran['armure'] as unknown as () => string)()).toBe('ssh-rsa AAAA');

    const panne = ecran['enregistrerLaCle'](new Event('submit') as never) as Promise<void>;
    http.expectOne((r) => r.url === cle && r.method === 'PUT').flush(null, { status: 503, statusText: 'Indisponible' });
    await panne;
    fixture.detectChanges();
    expect(texte()).toContain('vérifiez qu\'elle est copiée en entier');
    expect((ecran['enregistrementEnCours'] as unknown as () => boolean)()).toBeFalse();
  });

  it('consigne une demande avec son objet, sa réception et le délai de l’organisme, puis vide le formulaire', async () => {
    await charger([], []);
    (ecran['objet'] as unknown as { set(v: string): void }).set('Dossiers 2026');
    (ecran['recueLe'] as unknown as { set(v: string): void }).set('2026-11-10');
    (ecran['echeance'] as unknown as { set(v: string): void }).set('2026-11-24');

    const consignation = ecran['consigner'](new Event('submit') as never) as Promise<void>;
    const requete = http.expectOne((r) => r.url === demandes && r.method === 'POST');
    expect(requete.request.body).toEqual({ objet: 'Dossiers 2026', recueLe: '2026-11-10', echeance: '2026-11-24' });
    requete.flush(enCours);
    await stabiliser();
    http.expectOne((r) => r.url === demandes && r.method === 'GET').flush([enCours]);
    await consignation;
    fixture.detectChanges();

    expect(texte()).toContain('Demande consignée.');
    expect(texte()).toContain('Dossiers des usagers 2026');
    expect((ecran['objet'] as unknown as () => string)()).toBe('');
  });

  it('une consignation refusée garde la saisie pour qu’on la corrige', async () => {
    await charger([], []);
    (ecran['objet'] as unknown as { set(v: string): void }).set('Dossiers 2026');

    const consignation = ecran['consigner'](new Event('submit') as never) as Promise<void>;
    http.expectOne((r) => r.url === demandes && r.method === 'POST')
      .flush({ detail: 'Le délai fixé par l’organisme ne peut pas précéder la réception.' }, { status: 422, statusText: 'Refusé' });
    await consignation;

    expect((ecran['objet'] as unknown as () => string)()).toBe('Dossiers 2026');
    expect((ecran['consignationEnCours'] as unknown as () => boolean)()).toBeFalse();
  });
});
