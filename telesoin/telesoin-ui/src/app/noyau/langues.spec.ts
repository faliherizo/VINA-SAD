import { ECRANS_TRADUITS, LANGUES_OFFERTES, autreLangue, langueDuContenu, languePreferee, memoriserLaLangue } from './langues';

/** Langues de l'interface (critère 1.2, ADR-0108). */
describe('Langues de l’interface', () => {
  afterEach(() => localStorage.removeItem('telesoin.langue'));

  it('chaque langue offerte se nomme dans sa propre langue; le sélecteur propose l’autre', () => {
    expect(LANGUES_OFFERTES.map((langue) => langue.nom)).toEqual(['Français', 'English']);
    expect(autreLangue('fr')).toEqual({ code: 'en', nom: 'English' });
    expect(autreLangue('en')).toEqual({ code: 'fr', nom: 'Français' });
  });

  it('la préférence est retenue; une valeur inconnue ou absente donne le français', () => {
    expect(languePreferee()).toBe('fr');
    memoriserLaLangue('en');
    expect(languePreferee()).toBe('en');
    localStorage.setItem('telesoin.langue', 'es');
    expect(languePreferee()).toBe('fr');
  });

  it('un stockage refusé ne casse rien : français, et le choix vaut pour la session', () => {
    spyOn(Storage.prototype, 'getItem').and.throwError('refusé');
    spyOn(Storage.prototype, 'setItem').and.throwError('refusé');
    expect(languePreferee()).toBe('fr');
    expect(() => memoriserLaLangue('en')).not.toThrow();
  });

  it('le contenu annonce la langue servie sur un écran traduit, le français ailleurs (WCAG 3.1.1, 3.1.2)', () => {
    expect(ECRANS_TRADUITS.has('/services-rendus')).toBeTrue();
    expect(langueDuContenu('/services-rendus', 'en')).toBe('en');
    expect(langueDuContenu('/demandes?categorie=URGENTES', 'en')).toBe('en');
    expect(langueDuContenu('/accueil#haut', 'en')).toBe('en');
    expect(langueDuContenu('/demandes/42', 'en')).withContext('un segment variable').toBe('en');
    expect(langueDuContenu('/demandes/', 'en')).withContext('segment vide').toBe('fr');
    expect(langueDuContenu('/taches', 'en')).toBe('en');
    expect(langueDuContenu('/aide?ecran=%2Ftaches', 'en')).withContext('le mode d’emploi est traduit (ADR-0122)').toBe('en');
    expect(langueDuContenu('/adresse-inconnue', 'en')).withContext('une adresse non déclarée annonce le français').toBe('fr');
    expect(langueDuContenu('/services-rendus', 'fr')).toBe('fr');
  });
});
