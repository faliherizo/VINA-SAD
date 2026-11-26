import { AdresseDeSessionRefusee, AvisVinaSign, integrer, verifierLAdresse } from './integration-vinasign';

/** L'interface intégrée de VinaSign : adresse vérifiée, avis écoutés de la seule origine et de la seule iframe (ADR-0126). */
describe('integration-vinasign', () => {
  const ORIGINE = 'https://signer.vinasign.essai';
  let conteneur: HTMLElement;

  beforeEach(() => {
    conteneur = document.createElement('div');
    document.body.appendChild(conteneur);
  });

  afterEach(() => conteneur.remove());

  it('admet une session intégrée sur l’origine configurée, en https ou sur le poste', () => {
    expect(verifierLAdresse(`${ORIGINE}/integre/abc_D-9`, ORIGINE)).toBe(ORIGINE);
    expect(verifierLAdresse('http://localhost:4301/integre/abc', 'http://localhost:4301')).toBe('http://localhost:4301');
  });

  it('refuse toute autre origine, http distant, autre chemin ou adresse illisible', () => {
    for (const [adresse, origine] of [
      ['https://ailleurs.essai/integre/abc', ORIGINE],
      ['http://signer.vinasign.essai/integre/abc', 'http://signer.vinasign.essai'],
      [`${ORIGINE}/s/abc`, ORIGINE],
      ['pas une adresse', ORIGINE],
    ]) {
      expect(() => verifierLAdresse(adresse, origine)).toThrowError(AdresseDeSessionRefusee);
    }
  });

  it('crée l’iframe titrée, sans permission, et ne relaie que les avis de VinaSign venus d’elle', () => {
    const recus: AvisVinaSign[] = [];
    const integration = integrer({ adresse: `${ORIGINE}/integre/jeton`, origine: ORIGINE, conteneur,
      titre: 'Signature du document', surAvis: (avis) => recus.push(avis) });
    const iframe = conteneur.querySelector('iframe')!;
    expect(iframe.title).toBe('Signature du document');
    expect(iframe.getAttribute('allow')).toBe('');
    expect(iframe.referrerPolicy).toBe('origin');

    const envoyer = (origin: string, source: MessageEventSource | null, data: unknown) =>
      window.dispatchEvent(new MessageEvent('message', { origin, source, data }));
    envoyer(ORIGINE, iframe.contentWindow, { source: 'vinasign', avis: 'signed' });
    envoyer('https://pirate.essai', iframe.contentWindow, { source: 'vinasign', avis: 'signed' });
    envoyer(ORIGINE, window, { source: 'vinasign', avis: 'signed' });
    envoyer(ORIGINE, iframe.contentWindow, { source: 'autre', avis: 'signed' });
    envoyer(ORIGINE, iframe.contentWindow, { source: 'vinasign', avis: 'inconnu' });
    envoyer(ORIGINE, iframe.contentWindow, null);
    expect(recus).toEqual(['signed']);

    integration.retirer();
    expect(conteneur.querySelector('iframe')).toBeNull();
  });
});
