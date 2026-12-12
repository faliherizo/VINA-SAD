import { provideHttpClient } from '@angular/common/http';
import { HttpTestingController, provideHttpClientTesting } from '@angular/common/http/testing';
import { ComponentFixture, TestBed } from '@angular/core/testing';

import { urlApi } from '../../noyau/configuration';
import { ContexteUtilisateur, Role } from '../../noyau/contexte-utilisateur';
import { delaiEnClair, VueDetail, VueMessage, VueTableau } from './service-interfaces';
import { SuiviDesInterfaces } from './suivi-des-interfaces';

/** Tableau de suivi des interfaces (critère 19.12, ADR-0063) : flux, alertes, messages, diagnostic, reprise. */
describe('Suivi des interfaces', () => {
  let fixture: ComponentFixture<SuiviDesInterfaces>;
  let http: HttpTestingController;
  const suivi = urlApi('/api/interfaces/suivi');
  const messages = urlApi('/api/interfaces/messages');
  const tableau: VueTableau = {
    du: '2026-11-17T13:00:00Z', au: '2026-11-24T13:00:00Z',
    flux: [{ code: 'adt-chu', direction: 'ENTRANT', sources: ['DCI_CHU'], recus: 3, traites: 1, enErreur: 1, rejetes: 1,
      doublons: 1, reprises: 0, delaiMoyenMs: 60000, delaiMaximalMs: 850, dernierRecu: '2026-11-24T12:59:00Z' },
    { code: 'adt-rls', direction: 'SORTANT', sources: ['RLS'], recus: 0, traites: 0, enErreur: 0, rejetes: 0,
      doublons: 0, reprises: 0, delaiMoyenMs: null, delaiMaximalMs: null, dernierRecu: null }],
    alertes: [{ flux: 'adt-chu', nature: 'ERREURS', texte: '1 message(s) en erreur : corrigez la cause indiquée.' },
      { flux: 'adt-rls', nature: 'SILENCE', texte: 'Aucun message reçu depuis 24 h ou plus.' }],
  };
  const enErreur: VueMessage = {
    identifiant: 'm-1', flux: 'adt-chu', source: 'DCI_CHU', type: 'ADT^A01', identifiantDeMessage: 'MSG1',
    version: '2.5', recuLe: '2026-11-24T12:59:00Z', statut: 'EN_ERREUR', libelleStatut: 'En erreur — à reprendre',
    accuse: 'AE', codeDErreur: '204', description: 'Aucun usager ne porte l’identifiant reçu.', doublons: 0,
    reprises: 0, delaiMs: 60000, peutEtreRepris: true,
  };
  const illisible: VueMessage = { ...enErreur, identifiant: 'm-2', type: '', statut: 'TRAITE', libelleStatut: 'Traité',
    accuse: 'AA', codeDErreur: null, peutEtreRepris: false, delaiMs: null };
  const detail: VueDetail = {
    message: enErreur,
    traitements: [{ statut: 'EN_ERREUR', libelleStatut: 'En erreur — à reprendre', accuse: 'AE', codeDErreur: '204',
      libelleDErreur: 'Unknown key identifier', segment: 'PID', description: 'Portez l’identifiant à la fiche.',
      par: 'systeme', le: '2026-11-24T12:59:00Z' }],
  };

  const racine = (): HTMLElement => fixture.nativeElement as HTMLElement;

  async function stabiliser(): Promise<void> {
    await new Promise((resolution) => setTimeout(resolution, 0));
    fixture.detectChanges();
  }

  function bouton(texte: string, dans: ParentNode = racine()): HTMLButtonElement {
    return Array.from(dans.querySelectorAll<HTMLButtonElement>('button'))
      .find((b) => b.textContent?.trim().startsWith(texte))!;
  }

  async function charger(liste: VueMessage[] = [enErreur, illisible]): Promise<void> {
    http.expectOne((r) => r.url === suivi).flush(tableau);
    await stabiliser();
    http.expectOne((r) => r.url === messages).flush(liste);
    await stabiliser();
  }

  beforeEach(() => {
    TestBed.configureTestingModule({ imports: [SuiviDesInterfaces], providers: [provideHttpClient(), provideHttpClientTesting()] });
    http = TestBed.inject(HttpTestingController);
    ouvrir(['ROLE_TS_PILOTAGE']);
  });

  function ouvrir(roles: Role[], permissions?: string[]): void {
    TestBed.inject(ContexteUtilisateur).definir({
      identifiant: 'u', nomAffichage: 'N', etablissement: 'E', nomEtablissement: 'C', roles, permissions,
    });
    fixture = TestBed.createComponent(SuiviDesInterfaces);
    fixture.detectChanges();
  }

  afterEach(() => http.verify());

  it('montre chaque flux, ses volumes et ses délais, et les alertes en texte', async () => {
    await charger();
    expect(racine().textContent).toContain('Erreurs — flux adt-chu');
    expect(racine().textContent).toContain('Silence — flux adt-rls');
    const lignes = racine().querySelectorAll('tbody tr');
    expect(lignes.length).toBe(2);
    expect(lignes[0].textContent).toContain('DCI_CHU');
    expect(lignes[0].textContent).toContain('60 s');
    expect(lignes[0].textContent).toContain('850 ms');
    expect(lignes[1].textContent).toContain('Aucun');
    expect(lignes[0].textContent).toContain('Entrant');
    expect(lignes[1].textContent).toContain('Sortant');
    expect(racine().textContent).toContain('Illisible n° MSG1');
  });

  it('filtre les messages par flux, statut et période', async () => {
    await charger();
    const jours = racine().querySelector<HTMLSelectElement>('#interfaces-jours')!;
    jours.value = '31';
    jours.dispatchEvent(new Event('change'));
    const flux = racine().querySelector<HTMLSelectElement>('#interfaces-flux')!;
    flux.value = 'adt-chu';
    flux.dispatchEvent(new Event('change'));
    const statut = racine().querySelector<HTMLSelectElement>('#interfaces-statut')!;
    statut.value = 'EN_ERREUR';
    statut.dispatchEvent(new Event('change'));
    bouton('Afficher les messages').click();
    const requete = http.expectOne((r) => r.url === messages);
    expect(requete.request.params.get('jours')).toBe('31');
    expect(requete.request.params.get('flux')).toBe('adt-chu');
    expect(requete.request.params.get('statut')).toBe('EN_ERREUR');
    requete.flush([]);
    await stabiliser();
    expect(racine().textContent).toContain('Aucun message pour ces critères');
  });

  it('ouvre puis referme le diagnostic, lit le contenu (journalisé) et reprend un message en erreur', async () => {
    await charger();
    const message = racine().querySelector<HTMLElement>('.message')!;
    bouton('Diagnostic', message).click();
    http.expectOne(urlApi('/api/interfaces/messages/m-1')).flush(detail);
    await stabiliser();
    expect(racine().textContent).toContain('erreur 204 (Unknown key identifier), segment PID');
    expect(bouton('Diagnostic', message).getAttribute('aria-expanded')).toBe('true');
    bouton('Diagnostic', message).click();
    await stabiliser();
    expect(racine().querySelector('.traitements')).toBeNull();

    bouton('Lire le contenu', message).click();
    http.expectOne(urlApi('/api/interfaces/messages/m-1/contenu'))
      .flush({ identifiant: 'm-1', segments: ['MSH|^~\\&|DCI_CHU', 'PID|1||R-77'] });
    await stabiliser();
    expect(racine().querySelector('pre')!.textContent).toContain('PID|1||R-77');

    bouton('Reprendre', message).click();
    http.expectOne(urlApi('/api/interfaces/messages/m-1/reprise'))
      .flush({ ...detail, message: { ...enErreur, statut: 'TRAITE', libelleStatut: 'Traité', peutEtreRepris: false } });
    await stabiliser();
    await charger([]);
    expect(racine().textContent).toContain('Aucun message pour ces critères');
  });

  it('à l’administration de l’établissement (US-635) : reprend un message, sans jamais en lire le contenu', async () => {
    await charger();
    fixture.destroy();
    ouvrir(['ROLE_TS_ADMINISTRATION'], ['interfaces.suivi.consulter', 'interfaces.messages.reprendre']);
    await charger();
    const message = racine().querySelector<HTMLElement>('.message')!;
    expect(bouton('Lire le contenu', message)).toBeUndefined();
    expect(bouton('Reprendre', message)).toBeDefined();
  });

  it('sans la permission de reprendre, le bouton n’est pas offert', async () => {
    await charger();
    fixture.destroy();
    ouvrir(['ROLE_TS_PROCHE'], ['interfaces.suivi.consulter']);
    await charger();
    const message = racine().querySelector<HTMLElement>('.message')!;
    expect(bouton('Reprendre', message)).toBeUndefined();
    expect(bouton('Lire le contenu', message)).toBeUndefined();
  });

  it('un refus du serveur laisse l’écran utilisable', async () => {
    http.expectOne((r) => r.url === suivi).flush({}, { status: 403, statusText: 'Interdit' });
    await stabiliser();
    expect(racine().textContent).toContain('Chargement du suivi des interfaces');
  });

  it('un échec de lecture ne laisse ni diagnostic, ni contenu, ni liste invalide', async () => {
    await charger();
    const message = racine().querySelector<HTMLElement>('.message')!;
    bouton('Diagnostic', message).click();
    http.expectOne(urlApi('/api/interfaces/messages/m-1')).flush({}, { status: 404, statusText: 'Introuvable' });
    bouton('Lire le contenu', message).click();
    http.expectOne(urlApi('/api/interfaces/messages/m-1/contenu')).flush({}, { status: 403, statusText: 'Interdit' });
    bouton('Reprendre', message).click();
    http.expectOne(urlApi('/api/interfaces/messages/m-1/reprise')).flush({}, { status: 422, statusText: 'Refusé' });
    await stabiliser();
    expect(racine().querySelector('.traitements')).toBeNull();
    expect(racine().querySelector('pre')).toBeNull();
    bouton('Afficher les messages').click();
    http.expectOne((r) => r.url === messages).flush({}, { status: 500, statusText: 'Erreur' });
    await stabiliser();
    expect(racine().textContent).toContain('Aucun message pour ces critères');
  });

  it('dit les délais en clair', () => {
    http.expectOne((r) => r.url === suivi).flush({}, { status: 503, statusText: 'Indisponible' });
    expect(delaiEnClair(null)).toBe('—');
    expect(delaiEnClair(850)).toBe('850 ms');
    expect(delaiEnClair(12_400)).toBe('12 s');
    expect(delaiEnClair(600_000)).toBe('10 min');
  });
});
