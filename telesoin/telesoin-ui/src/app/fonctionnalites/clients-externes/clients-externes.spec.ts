import { provideHttpClient } from '@angular/common/http';
import { HttpTestingController, provideHttpClientTesting } from '@angular/common/http/testing';
import { ComponentFixture, TestBed } from '@angular/core/testing';

import { urlApi } from '../../noyau/configuration';
import { Notifications } from '../../noyau/notifications';
import { ClientsExternes, VueAdministration, VueClient } from './clients-externes';

/** Clients de l'API d'échange externe (critères 8.4 et 19.2, ADR-0096) : enregistrer, consulter, révoquer. */
describe('Écran des clients de l’API externe', () => {
  let fixture: ComponentFixture<ClientsExternes>;
  let http: HttpTestingController;
  const racine = urlApi('/api/administration/clients-externes');
  const scopes = [
    { code: 'telesoin.demandes.lire', libelle: 'Lire les demandes orientées' },
    { code: 'telesoin.pieces.deposer', libelle: 'Déposer une pièce' },
  ];
  const alpha: VueClient = {
    identifiant: '00000000-0000-0000-0000-000000000001',
    identifiantDeClient: 'partenaire-alpha',
    compte: 'svc.alpha',
    scopes: ['telesoin.demandes.lire', 'telesoin.inconnu'],
    liaisonAuCertificat: true,
    enregistrePar: 'admin',
    enregistreLe: '2026-11-24T17:00:00Z',
    actif: true,
    revoquePar: null,
    revoqueLe: null,
    motifDeRevocation: null,
  };
  const beta: VueClient = {
    ...alpha,
    identifiant: '00000000-0000-0000-0000-000000000002',
    identifiantDeClient: 'partenaire-beta',
    liaisonAuCertificat: false,
    actif: false,
    revoquePar: 'admin',
    revoqueLe: '2026-11-24T18:00:00Z',
    motifDeRevocation: 'Fin de l’entente',
  };
  const vue = (clients: VueClient[], configure = true): VueAdministration => ({
    emetteur: { configure, emetteur: configure ? 'https://emetteur/realms/x' : '', audience: 'telesoin-api-externe' },
    clientsExternes: { clients, scopes },
  });

  const page = (): HTMLElement => fixture.nativeElement as HTMLElement;
  const texte = (): string => page().textContent ?? '';
  const bouton = (debut: string): HTMLButtonElement =>
    Array.from(page().querySelectorAll<HTMLButtonElement>('button')).find((un) => un.textContent!.trim().startsWith(debut))!;
  const saisir = (selecteur: string, valeur: string): void => {
    const champ = page().querySelector<HTMLInputElement | HTMLTextAreaElement>(selecteur)!;
    champ.value = valeur;
    champ.dispatchEvent(new Event('input'));
  };
  const cocher = (rang: number, coche: boolean): void => {
    const caseACocher = page().querySelectorAll<HTMLInputElement>('input[type="checkbox"]')[rang]!;
    caseACocher.checked = coche;
    caseACocher.dispatchEvent(new Event('change'));
  };

  async function stabiliser(): Promise<void> {
    await new Promise((resolution) => setTimeout(resolution, 0));
    fixture.detectChanges();
  }

  async function servir(reponse: VueAdministration): Promise<void> {
    http.expectOne(racine).flush(reponse);
    await stabiliser();
  }

  beforeEach(async () => {
    TestBed.configureTestingModule({
      imports: [ClientsExternes],
      providers: [provideHttpClient(), provideHttpClientTesting()],
    });
    http = TestBed.inject(HttpTestingController);
    fixture = TestBed.createComponent(ClientsExternes);
    fixture.detectChanges();
    expect(texte()).toContain('Chargement…');
    await servir(vue([alpha, beta]));
  });

  afterEach(() => http.verify());

  it('montre l’émetteur exigé, chaque client, ses scopes, sa liaison et sa révocation', () => {
    expect(texte()).toContain('Émetteur de jetons exigé : https://emetteur/realms/x');
    expect(texte()).toContain('2 clients enregistrés.');
    expect(texte()).toContain('partenaire-alpha');
    expect(texte()).toContain('telesoin.demandes.lire — Lire les demandes orientées');
    expect(texte()).toContain('telesoin.inconnu — telesoin.inconnu');
    expect(texte()).toContain('Exigée');
    expect(texte()).toContain('Non exigée');
    expect(texte()).toContain('Fin de l’entente');
    expect(page().querySelectorAll('.ts-badge--neutre').length).toBe(1);
    expect(page().querySelectorAll('button').length).toBe(2);
  });

  it('enregistre un client avec ses scopes et sa liaison, puis relit la liste', async () => {
    const succes = spyOn(TestBed.inject(Notifications), 'succes');
    saisir('#client-identifiant', ' partenaire-gamma ');
    saisir('#client-compte', ' svc.gamma ');
    cocher(0, true);
    cocher(1, true);
    cocher(1, false);
    cocher(1, true);
    cocher(2, true);
    fixture.detectChanges();
    page().querySelector<HTMLFormElement>('form')!.dispatchEvent(new Event('submit'));

    const envoi = http.expectOne(racine);
    expect(envoi.request.method).toBe('POST');
    expect(envoi.request.body).toEqual({
      identifiantDeClient: 'partenaire-gamma',
      compte: 'svc.gamma',
      scopes: ['telesoin.demandes.lire', 'telesoin.pieces.deposer'],
      liaisonAuCertificat: true,
    });
    envoi.flush(alpha);
    await stabiliser();
    await servir(vue([alpha]));
    expect(succes).toHaveBeenCalledWith('Client enregistré', 'partenaire-gamma peut appeler l’API externe.');
    expect(texte()).toContain('1 client enregistré.');
    expect(page().querySelector<HTMLInputElement>('#client-identifiant')!.value).toBe('');
  });

  it('un refus d’enregistrement garde la saisie et ne relit rien', async () => {
    saisir('#client-identifiant', 'x');
    const envoi = (fixture.componentInstance as unknown as { enregistrer(): Promise<void> }).enregistrer();
    http.expectOne(racine).flush({ detail: 'compte' }, { status: 422, statusText: 'Refus' });
    await envoi;
    fixture.detectChanges();
    expect(page().querySelector<HTMLInputElement>('#client-identifiant')!.value).toBe('x');
    http.expectNone(racine);
  });

  it('révoque motif à l’appui; annuler referme; un refus laisse le formulaire ouvert', async () => {
    const succes = spyOn(TestBed.inject(Notifications), 'succes');
    bouton('Révoquer').click();
    fixture.detectChanges();
    await stabiliser();
    await stabiliser();
    const motif = page().querySelector<HTMLTextAreaElement>('textarea')!;
    expect(document.activeElement).toBe(motif);
    bouton('Annuler').click();
    fixture.detectChanges();
    expect(page().querySelector('textarea')).toBeNull();

    bouton('Révoquer').click();
    fixture.detectChanges();
    saisir('textarea', 'Contrat terminé');
    page().querySelector<HTMLFormElement>('form.revocation')!.dispatchEvent(new Event('submit'));
    const refus = http.expectOne(`${racine}/${alpha.identifiant}/revocation`);
    refus.flush({}, { status: 422, statusText: 'Refus' });
    await stabiliser();
    expect(page().querySelector('form.revocation')).not.toBeNull();

    page().querySelector<HTMLFormElement>('form.revocation')!.dispatchEvent(new Event('submit'));
    const envoi = http.expectOne(`${racine}/${alpha.identifiant}/revocation`);
    expect(envoi.request.body).toEqual({ motif: 'Contrat terminé' });
    envoi.flush({ ...alpha, actif: false });
    await stabiliser();
    await servir(vue([{ ...alpha, actif: false, revoquePar: 'admin', revoqueLe: '2026-11-24T19:00:00Z', motifDeRevocation: 'Contrat terminé' }]));
    expect(succes).toHaveBeenCalledWith('Client révoqué', 'Les jetons de partenaire-alpha sont désormais refusés.');
    expect(page().querySelector('form.revocation')).toBeNull();
  });

  it('avertit quand aucun émetteur n’est configuré, et quand aucun client n’est enregistré', async () => {
    void (fixture.componentInstance as unknown as { charger(): Promise<void> }).charger();
    await servir(vue([], false));
    expect(texte()).toContain('Aucun émetteur de jetons n’est configuré');
    expect(texte()).toContain('Aucun client enregistré');
  });

  it('dit quand la liste n’a pas pu être lue', async () => {
    void (fixture.componentInstance as unknown as { charger(): Promise<void> }).charger();
    http.expectOne(racine).flush('panne', { status: 503, statusText: 'Indisponible' });
    await stabiliser();
    expect(texte()).toContain('Les clients n’ont pas pu être lus.');
  });
});
