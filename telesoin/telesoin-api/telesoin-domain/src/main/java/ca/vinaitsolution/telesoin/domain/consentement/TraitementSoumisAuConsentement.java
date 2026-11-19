package ca.vinaitsolution.telesoin.domain.consentement;

/**
 * Traitements de la plateforme qui consultent les consentements par finalité avant d'agir (critère
 * 16.18 du Devis, ADR-0028).
 *
 * <p>La liste est fermée parce que chaque valeur désigne du code : un endroit où un traitement
 * existant demande {@link ConsentementsParFinalite#verifier} avant de s'exécuter. Les finalités, elles,
 * sont un référentiel administré par l'établissement; c'est leur attribut « traitement concerné » qui
 * les rattache à l'une de ces valeurs. Une finalité créée par l'établissement sans traitement concerné
 * se consigne et se prouve, mais ne bloque rien : aucun code ne saurait l'appliquer.
 */
public enum TraitementSoumisAuConsentement {

    /** Rappels envoyés hors de la plateforme (courriel, SMS). */
    COMMUNICATIONS("l'envoi de communications à l'usager"),
    /** Usage du portail en ligne par l'usager. Aucun traitement ne le consulte encore (ADR-0028). */
    PORTAIL("l'usage du portail par l'usager"),
    /** Utilisation des renseignements à des fins de recherche. Aucun traitement ne le consulte encore. */
    RECHERCHE("l'utilisation des renseignements à des fins de recherche"),
    /** Appairage d'un objet connecté et réception de ses mesures. */
    OBJETS_CONNECTES("la collecte de mesures par un objet connecté"),
    /** Accès d'un partenaire du réseau (personnel d'une RI, d'une RPA…) au dossier de l'usager. */
    PARTENAIRES("l'accès d'un partenaire du réseau au dossier");

    private final String enClair;

    TraitementSoumisAuConsentement(String enClair) {
        this.enClair = enClair;
    }

    /** Le traitement nommé dans une phrase de refus. */
    public String enClair() {
        return enClair;
    }
}
