import { provideHttpClient } from '@angular/common/http';
import { HttpTestingController, provideHttpClientTesting } from '@angular/common/http/testing';
import { ComponentFixture, TestBed } from '@angular/core/testing';

import { urlApi } from '../noyau/configuration';
import { Notifications } from '../noyau/notifications';
import { PanneauDeSignature } from './panneau-de-signature';
import { VueDeLaVerification, VueDuDocument } from './service-signatures';

/** Le panneau « Signature » d'un document (critère 4.8, ADR-0041). */
describe('PanneauDeSignature', () => {
  let fixture: ComponentFixture<PanneauDeSignature>;
  let serveur: HttpTestingController;
  let notifications: Notifications;
  let panneau: { motif: string; refusOuvert: () => boolean };

  const adresse = urlApi('/api/signatures/usagers/u1/documents/version-de-plan/p-v2');
  const aSigner: VueDuDocument = {
    type: 'version-de-plan', libelleDuType: 'Version de plan', document: 'p-v2', titre: 'PTI — version 2',
    auteur: 'inf', etat: 'A_SIGNER', empreinte: null, integre: null,
    regle: { version: 1, enVigueurLe: '2026-11-01', signatureRequise: true, cosignataire: { code: 'P', libelle: 'Pilotage' },
      approbateur: null, publication: null },
    actes: [], actions: ['SIGNER'], fuseau: 'America/Toronto',
  };
  const aCosigner: VueDuDocument = {
    ...aSigner, etat: 'EN_ATTENTE_DE_COSIGNATURE', empreinte: 'ab'.repeat(32), integre: true, actions: ['COSIGNER'],
    actes: [{ etape: 'SIGNATURE', issue: 'ACCORDEE', identifiant: 'inf', nom: 'Julie', qualite: { code: 'I', libelle: 'Intervenant' },
      profession: 'Infirmière', le: '2026-11-19T15:00:00Z', leLocal: '2026-11-19 10:00', motif: null }],
  };
  const refuse: VueDuDocument = {
    ...aCosigner, etat: 'REFUSE', actions: [], integre: false,
    actes: [...aCosigner.actes, { etape: 'COSIGNATURE', issue: 'REFUSEE', identifiant: 'p', nom: 'Marc',
      qualite: { code: 'P', libelle: 'Pilotage' }, profession: null, le: '2026-11-19T16:00:00Z', leLocal: '2026-11-19 11:00',
      motif: 'Imprécis' }],
  };

  async function stabiliser(): Promise<void> {
    await new Promise((resolution) => setTimeout(resolution, 0));
    fixture.detectChanges();
  }

  function texte(): string {
    return (fixture.nativeElement as HTMLElement).textContent ?? '';
  }

  function bouton(libelle: string): HTMLButtonElement {
    const trouve = [...(fixture.nativeElement as HTMLElement).querySelectorAll('button')]
      .find((candidat) => candidat.textContent?.trim().startsWith(libelle));
    if (!trouve) {
      throw new Error(`Bouton absent : ${libelle}`);
    }
    return trouve;
  }

  async function creer(lu: VueDuDocument | null): Promise<void> {
    TestBed.configureTestingModule({ imports: [PanneauDeSignature],
      providers: [provideHttpClient(), provideHttpClientTesting()] });
    serveur = TestBed.inject(HttpTestingController);
    notifications = TestBed.inject(Notifications);
    spyOn(notifications, 'succes');
    fixture = TestBed.createComponent(PanneauDeSignature);
    fixture.componentRef.setInput('usager', 'u1');
    fixture.componentRef.setInput('type', 'version-de-plan');
    fixture.componentRef.setInput('document', 'p-v2');
    panneau = fixture.componentInstance as never;
    fixture.detectChanges();
    expect(texte()).toContain('Lecture de l’état de signature');
    const requete = serveur.expectOne(adresse);
    if (lu) {
      requete.flush(lu);
    } else {
      requete.error(new ProgressEvent('panne'));
    }
    await stabiliser();
  }

  afterEach(() => serveur.verify());

  it('montre l’état à signer et signe', async () => {
    await creer(aSigner);
    expect(texte()).toContain('À signer');
    expect(texte()).toContain('cosignature par le rôle « Pilotage »');
    bouton('Signer le document').click();
    serveur.expectOne(`${adresse}/signature`).flush(aCosigner);
    await stabiliser();
    expect(texte()).toContain('Signature faite par Julie (Intervenant, Infirmière), le 2026-11-19 10:00');
    expect(texte()).toContain('Empreinte SHA-256');
    expect(notifications.succes).toHaveBeenCalledWith('Document signé : son contenu est figé.');
  });

  it('un acte abandonné ne change rien', async () => {
    await creer(aSigner);
    bouton('Signer le document').click();
    serveur.expectOne(`${adresse}/signature`).flush({}, { status: 409, statusText: 'Conflit' });
    await stabiliser();
    expect(texte()).toContain('À signer');
    expect(notifications.succes).not.toHaveBeenCalled();
  });

  it('cosigne, ou refuse avec un motif exigé', async () => {
    await creer(aCosigner);
    bouton('Refuser la cosignature').click();
    fixture.detectChanges();
    expect(panneau.refusOuvert()).toBeTrue();
    bouton('Confirmer le refus').click();
    await stabiliser();
    expect(texte()).toContain('Indiquez le motif du refus');
    panneau.motif = ' Imprécis ';
    bouton('Confirmer le refus').click();
    const requete = serveur.expectOne(`${adresse}/refus`);
    expect(requete.request.body).toEqual({ etape: 'COSIGNATURE', motif: 'Imprécis' });
    requete.flush(refuse);
    await stabiliser();
    expect(texte()).toContain('Refusé — à corriger par ajout');
    expect(texte()).toContain('Cosignature refusée par Marc (Pilotage), le 2026-11-19 11:00 (heure de l’établissement) — motif : Imprécis');
    expect(texte()).toContain('n’a plus l’empreinte signée');
    expect(panneau.refusOuvert()).toBeFalse();
  });

  it('annule un refus, approuve', async () => {
    await creer({ ...aCosigner, etat: 'EN_ATTENTE_D_APPROBATION', actions: ['APPROUVER'] });
    bouton('Refuser l’approbation').click();
    fixture.detectChanges();
    bouton('Annuler').click();
    fixture.detectChanges();
    expect(panneau.refusOuvert()).toBeFalse();
    bouton('Approuver').click();
    serveur.expectOne(`${adresse}/approbation`).flush({ ...aCosigner, etat: 'SIGNE', actions: [] });
    await stabiliser();
    expect(texte()).toContain('Signé');
  });

  it('cosigne directement', async () => {
    await creer(aCosigner);
    bouton('Cosigner').click();
    serveur.expectOne(`${adresse}/cosignature`).flush({ ...aCosigner, etat: 'SIGNE', actions: [] });
    await stabiliser();
    expect(notifications.succes).toHaveBeenCalledWith('Document cosigné.');
  });

  it('sans action ouverte, aucun bouton; lecture en panne : le dit', async () => {
    await creer({ ...aSigner, etat: 'NON_SIGNE', regle: null, actions: [] });
    expect(texte()).toContain('Non signé');
    expect(texte()).toContain('Aucune règle');
    expect((fixture.nativeElement as HTMLElement).querySelectorAll('button').length).toBe(0);
    serveur.verify();
    TestBed.resetTestingModule();
    await creer(null);
    expect(texte()).toContain('n’a pas pu être lu');
  });

  it('montre le circuit étape par étape, le rang de chaque acte et la version remplacée (ADR-0173)', async () => {
    const supervision = { nature: 'ROLE' as const, code: 'S', libelle: 'Supervision clinique' };
    const equipe = { nature: 'EQUIPE' as const, code: 'e', libelle: 'Équipe de soins' };
    await creer({
      ...aCosigner,
      actes: [...aCosigner.actes, { ...aCosigner.actes[0], etape: 'COSIGNATURE', identifiant: 'roy', nom: 'Marc Roy',
        qualite: { code: 'S', libelle: 'Supervision clinique' }, profession: null, rang: 1 }],
      circuit: { remplace: true, etapes: [
        { rang: 1, nature: 'COSIGNATURE', groupe: supervision, signaturesRequises: 2, obtenues: 1, etat: 'INTERROMPUE' },
        { rang: 2, nature: 'APPROBATION', groupe: equipe, signaturesRequises: 1, obtenues: 0, etat: 'INTERROMPUE' },
      ] },
    });
    expect(texte()).toContain('1. Cosignature — Supervision clinique ×2 : 1 signature(s) sur 2 — interrompue');
    expect(texte()).toContain('2. Approbation — Équipe de soins ×1 : 0 signature(s) sur 1 — interrompue');
    expect(texte()).toContain('Version remplacée par une plus récente');
    expect(texte()).toContain('Cosignature faite par Marc Roy (Supervision clinique), le 2026-11-19 10:00 '
      + '(heure de l’établissement) (étape 1 du circuit)');
  });

  it('chaque état d’étape se dit en clair; un circuit vide ne montre aucune liste', async () => {
    const groupe = { nature: 'ROLE' as const, code: 'S', libelle: 'S' };
    const etape = { nature: 'COSIGNATURE' as const, groupe, signaturesRequises: 1 };
    await creer({ ...aCosigner, circuit: { remplace: false, etapes: [
      { ...etape, rang: 1, obtenues: 1, etat: 'FAITE' }, { ...etape, rang: 2, obtenues: 0, etat: 'OUVERTE' },
      { ...etape, rang: 3, obtenues: 0, etat: 'A_VENIR' }] } });
    expect(texte()).toContain('— faite');
    expect(texte()).toContain('— ouverte, en attente');
    expect(texte()).toContain('— à venir');
    expect(texte()).not.toContain('Version remplacée');
    serveur.verify();
    TestBed.resetTestingModule();
    await creer({ ...aCosigner, circuit: { remplace: false, etapes: [] } });
    expect((fixture.nativeElement as HTMLElement).querySelector('.circuit')).toBeNull();
  });

  describe('vérification de la signature (ADR-0093)', () => {
    const verifiee: VueDeLaVerification = {
      empreinteSignee: 'ab'.repeat(32), empreinteRecalculee: 'ab'.repeat(32), contenuIntegre: true, fuseau: 'America/Toronto',
      sceaux: [
        { etape: 'SIGNATURE', nom: 'Julie', fournisseur: 'vinasign', scelleLe: '2026-11-19T15:00:00Z',
          scelleLeLocal: '2026-11-19 10:00', horodate: true, valide: true, signataire: 'CN=Cachet VinaSign',
          horodatage: '2026-11-19T15:00:01Z', horodatageLocal: '2026-11-19 10:00', niveau: 'CAdES-B-T' },
        { etape: 'COSIGNATURE', nom: 'Marc', fournisseur: 'interne', scelleLe: '2026-11-19T16:00:00Z',
          scelleLeLocal: '2026-11-19 11:00', horodate: false, valide: true, signataire: null, horodatage: null,
          horodatageLocal: null, niveau: null },
        { etape: 'APPROBATION', nom: 'Ève', fournisseur: null, scelleLe: null, scelleLeLocal: null, horodate: false,
          valide: false, signataire: null, horodatage: null, horodatageLocal: null, niveau: null },
      ],
    };

    it('un document signé se vérifie : contenu intact, verdict de chaque sceau en clair', async () => {
      await creer(aCosigner);
      bouton('Vérifier la signature').click();
      fixture.detectChanges();
      expect(bouton('Vérifier la signature').disabled).toBeTrue();
      serveur.expectOne(`${adresse}/verification`).flush(verifiee);
      await stabiliser();
      expect(texte()).toContain('Contenu intact : l’empreinte recalculée est celle qui a été signée.');
      expect(texte()).toContain(`Empreinte recalculée : ${'ab'.repeat(32)}`);
      expect(texte()).toContain('Signature par Julie — sceau valide (VinaSign), apposé le 2026-11-19 10:00; '
        + 'horodaté par une autorité tierce le 2026-11-19 10:00; certificat : CN=Cachet VinaSign; niveau CAdES-B-T');
      expect(texte()).toContain('Cosignature par Marc — sceau valide (signature authentifiée de Télésoin), apposé le 2026-11-19 11:00');
      expect(texte()).toContain('Approbation par Ève — aucun sceau électronique');
      expect(texte()).toContain('Signature vérifiée : contenu intact.');
      expect(bouton('Vérifier la signature').disabled).toBeFalse();
    });

    it('un contenu modifié rend les sceaux invalides; un fournisseur inconnu est nommé par son code', async () => {
      await creer(aCosigner);
      bouton('Vérifier la signature').click();
      serveur.expectOne(`${adresse}/verification`).flush({ ...verifiee, contenuIntegre: false,
        empreinteRecalculee: 'cd'.repeat(32), sceaux: [{ ...verifiee.sceaux[0], fournisseur: 'autre', valide: false,
          horodatageLocal: null, signataire: null, niveau: null }] });
      await stabiliser();
      expect(texte()).toContain('Contenu modifié');
      expect(texte()).toContain('Signature par Julie — sceau invalide (autre) : il ne couvre pas ce contenu');
      expect(texte()).toContain('le contenu a changé depuis la signature');
    });

    it('fournisseur injoignable : le panneau le dit, sans verdict inventé', async () => {
      await creer(aCosigner);
      bouton('Vérifier la signature').click();
      serveur.expectOne(`${adresse}/verification`).flush({}, { status: 503, statusText: 'Indisponible' });
      await stabiliser();
      expect(texte()).toContain('La vérification n’a pas abouti');
      expect(texte()).not.toContain('Contenu intact');
    });

    it('un nouvel acte efface la vérification précédente', async () => {
      await creer({ ...aCosigner, actions: ['COSIGNER'] });
      bouton('Vérifier la signature').click();
      serveur.expectOne(`${adresse}/verification`).flush(verifiee);
      await stabiliser();
      bouton('Cosigner').click();
      serveur.expectOne(`${adresse}/cosignature`).flush({ ...aCosigner, etat: 'SIGNE', actions: [] });
      await stabiliser();
      expect(texte()).not.toContain('Vérification de la signature');
    });
  });

  describe('signature personnelle dans VinaSign (ADR-0126)', () => {
    const exigee = { exigee: true, fournisseur: 'vinasign', niveau: 'renforce', origine: 'https://signer.vinasign.essai',
      derniere: null };
    const session = { enveloppe: 'env-0001', etape: 'SIGNATURE', adresse: 'https://signer.vinasign.essai/integre/j',
      origine: 'https://signer.vinasign.essai', expireLe: '2026-11-26T15:05:00Z' };

    it('l’établissement l’exige : « Signer » ouvre la session de VinaSign, puis l’acte conclu met le panneau à jour', async () => {
      await creer({ ...aSigner, signaturePersonnelle: exigee });
      expect(texte()).toContain('exige la signature personnelle dans VinaSign (niveau renforce)');
      bouton('Signer le document').click();
      const ouverture = serveur.expectOne(`${adresse}/signature-personnelle`);
      expect(ouverture.request.body).toEqual({ etape: 'SIGNATURE' });
      ouverture.flush(session);
      await stabiliser();
      const iframe = (fixture.nativeElement as HTMLElement).querySelector('iframe')!;
      expect(iframe.src).toBe(session.adresse);
      window.dispatchEvent(new MessageEvent('message', { origin: session.origine, source: iframe.contentWindow,
        data: { source: 'vinasign', avis: 'signed' } }));
      await stabiliser();
      serveur.expectOne(`${adresse}/signature-personnelle/env-0001/conclusion`).flush(aCosigner);
      await stabiliser();
      expect(texte()).toContain('Signature faite par Julie');
      expect(notifications.succes).toHaveBeenCalledWith('Document signé : son contenu est figé.');
      expect((fixture.nativeElement as HTMLElement).querySelector('iframe')).toBeNull();
    });

    it('ouverture refusée (identité non confirmée, VinaSign injoignable) : aucune fenêtre', async () => {
      await creer({ ...aSigner, signaturePersonnelle: exigee });
      bouton('Signer le document').click();
      serveur.expectOne(`${adresse}/signature-personnelle`).flush({}, { status: 503, statusText: 'Indisponible' });
      await stabiliser();
      expect((fixture.nativeElement as HTMLElement).querySelector('iframe')).toBeNull();
    });

    it('fenêtre fermée sans signer : l’enveloppe est abandonnée et l’état relu', async () => {
      await creer({ ...aSigner, signaturePersonnelle: exigee });
      bouton('Signer le document').click();
      serveur.expectOne(`${adresse}/signature-personnelle`).flush(session);
      await stabiliser();
      (fixture.nativeElement as HTMLElement).querySelector('dialog')!.close();
      let annulation = serveur.match(`${adresse}/signature-personnelle/env-0001/annulation`);
      for (let essai = 0; annulation.length === 0 && essai < 50; essai++) {
        await stabiliser();
        annulation = serveur.match(`${adresse}/signature-personnelle/env-0001/annulation`);
      }
      annulation[0].flush(null);
      await stabiliser();
      serveur.expectOne(adresse).flush({ ...aSigner, signaturePersonnelle: exigee });
      await stabiliser();
      expect((fixture.nativeElement as HTMLElement).querySelector('iframe')).toBeNull();
    });

    it('signée dans VinaSign mais pas encore consignée : le panneau le dit et la consigne', async () => {
      await creer({ ...aSigner, actions: [], signaturePersonnelle: { ...exigee, derniere: { enveloppe: 'env-0001',
        etape: 'SIGNATURE', etat: 'SIGNEE', ouverteLe: '2026-11-26T15:00:00Z', ouverteLeLocal: '2026-11-26 10:00' } } });
      expect(texte()).toContain('pas encore consignée dans Télésoin');
      bouton('Consigner ma signature VinaSign').click();
      serveur.expectOne(`${adresse}/signature-personnelle/env-0001/conclusion`).flush(aCosigner);
      await stabiliser();
      expect(notifications.succes).toHaveBeenCalledWith('Document signé : son contenu est figé.');
    });

    it('la vérification dit la preuve personnelle de l’acte', async () => {
      await creer(aCosigner);
      bouton('Vérifier la signature').click();
      serveur.expectOne(`${adresse}/verification`).flush({ empreinteSignee: 'ab'.repeat(32),
        empreinteRecalculee: 'ab'.repeat(32), contenuIntegre: true, fuseau: 'America/Toronto', sceaux: [
          { etape: 'SIGNATURE', nom: 'Julie', fournisseur: 'vinasign', scelleLe: '2026-11-19T15:00:00Z',
            scelleLeLocal: '2026-11-19 10:00', horodate: true, valide: true, signataire: null, horodatage: null,
            horodatageLocal: null, niveau: null, personnelle: { fournisseur: 'vinasign', enveloppe: 'env-0001',
              niveau: 'renforce', methodes: ['otp', 'pwd'], authentifieeA: '2026-11-19T14:59:00Z',
              authentifieeALocal: '2026-11-19 09:59', signeeLe: '2026-11-19T15:00:00Z', signeeLeLocal: '2026-11-19 10:00' } },
          { etape: 'COSIGNATURE', nom: 'Marc', fournisseur: 'vinasign', scelleLe: '2026-11-19T15:00:00Z',
            scelleLeLocal: '2026-11-19 10:00', horodate: true, valide: true, signataire: null, horodatage: null,
            horodatageLocal: null, niveau: null, personnelle: { fournisseur: 'vinasign', enveloppe: 'env-0002',
              niveau: 'simple', methodes: [], authentifieeA: '2026-11-19T14:59:00Z',
              authentifieeALocal: '2026-11-19 09:59', signeeLe: '2026-11-19T15:00:00Z', signeeLeLocal: '2026-11-19 10:00' } },
        ] });
      await stabiliser();
      expect(texte()).toContain('signé en personne dans VinaSign le 2026-11-19 10:00 (enveloppe env-0001, niveau renforce, '
        + 'authentification otp + pwd attestée le 2026-11-19 09:59)');
      expect(texte()).toContain('authentification — attestée');
    });
  });
});
