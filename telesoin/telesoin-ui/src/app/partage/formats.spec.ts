import {
  AnciennetePipe,
  CodePostalPipe,
  TelephonePipe,
  formaterCodePostal,
  formaterTelephone,
} from './formats';

/**
 * Formats d'affichage — ce que l'intervenante lit, et sur quoi elle décide.
 *
 * <p>L'ancienneté mérite mieux qu'un essai de forme. Elle figure sur chaque ligne de la file
 * d'alertes et sert au triage : c'est elle qui fait dire « celle-ci attend depuis trop longtemps ».
 * Une bascule d'unité mal placée fait lire « il y a 1 h » pour cinquante minutes, ce qui n'est pas
 * grave, ou « il y a 1 j » pour treize heures, ce qui l'est.
 *
 * <p>Le téléphone et le code postal, eux, sont éprouvés surtout sur ce qu'ils font d'une valeur
 * <em>mal formée</em> : rendre une chaîne vide effacerait de l'écran un renseignement que
 * quelqu'un a saisi, et le faire disparaître est pire que le montrer de travers.
 */
describe('Formats d’affichage', () => {
  describe('ancienneté', () => {
    const anciennete = new AnciennetePipe();

    it('dit « à l’instant » en deçà de la minute', () => {
      expect(anciennete.transform(0)).toBe("à l'instant");
      expect(anciennete.transform(0.4)).toBe("à l'instant");
    });

    it('compte en minutes jusqu’à l’heure', () => {
      expect(anciennete.transform(1)).toBe('il y a 1 min');
      expect(anciennete.transform(42)).toBe('il y a 42 min');
      expect(anciennete.transform(59)).toBe('il y a 59 min');
    });

    it('bascule en heures à soixante minutes exactement', () => {
      // La borne est le seul endroit où une erreur d'unité se produit. La vérifier des deux côtés
      // coûte une ligne et attrape le « < » écrit pour « <= ».
      expect(anciennete.transform(59.6)).toBe('il y a 1 h');
      expect(anciennete.transform(60)).toBe('il y a 1 h');
      expect(anciennete.transform(90)).toBe('il y a 2 h');
    });

    it('bascule en jours à vingt-quatre heures exactement', () => {
      // Vingt-trois heures cinquante-neuf ne sont pas « 24 h » : à ce compte-là, ce sont un jour.
      expect(anciennete.transform(60 * 23)).toBe('il y a 23 h');
      expect(anciennete.transform(60 * 24 - 1)).toBe('il y a 1 j');
      expect(anciennete.transform(60 * 24)).toBe('il y a 1 j');
      expect(anciennete.transform(60 * 24 * 3)).toBe('il y a 3 j');
    });

    it('n’affiche rien plutôt que « NaN » lorsque la valeur manque', () => {
      expect(anciennete.transform(null)).toBe('');
      expect(anciennete.transform(undefined)).toBe('');
    });
  });

  describe('téléphone', () => {
    it('met en forme un numéro à dix chiffres', () => {
      expect(formaterTelephone('5145551234')).toBe('514 555-1234');
      expect(formaterTelephone('(514) 555-1234')).toBe('514 555-1234');
    });

    it('rend le poste lisible, et sait le taire quand la place manque', () => {
      expect(formaterTelephone('5145551234#204')).toBe('514 555-1234 poste 204');
      expect(formaterTelephone('5145551234#204', false)).toBe('514 555-1234');
    });

    it('rend tel quel un numéro trop court plutôt que de le tronquer', () => {
      // Un numéro incomplet saisi par erreur doit rester visible pour être corrigé. Le mettre en
      // forme de force en cacherait la moitié.
      expect(formaterTelephone('5551234')).toBe('5551234');
    });

    it('rend une chaîne vide pour une valeur absente', () => {
      expect(formaterTelephone(null)).toBe('');
      expect(formaterTelephone('')).toBe('');
    });

    it('s’emploie aussi comme tuyau de gabarit', () => {
      expect(new TelephonePipe().transform('5145551234')).toBe('514 555-1234');
      expect(new TelephonePipe().transform('5145551234#12', false)).toBe('514 555-1234');
    });
  });

  describe('code postal', () => {
    it('sépare en deux groupes de trois, quelle que soit la casse', () => {
      expect(formaterCodePostal('h2x1y4')).toBe('H2X 1Y4');
      expect(formaterCodePostal('H2X 1Y4')).toBe('H2X 1Y4');
    });

    it('laisse intact ce qui n’a pas six caractères', () => {
      expect(formaterCodePostal('H2X')).toBe('H2X');
      expect(formaterCodePostal('H2X1Y4Z')).toBe('H2X1Y4Z');
    });

    it('rend une chaîne vide pour une valeur absente', () => {
      expect(formaterCodePostal(null)).toBe('');
      expect(new CodePostalPipe().transform(undefined)).toBe('');
    });
  });
});
