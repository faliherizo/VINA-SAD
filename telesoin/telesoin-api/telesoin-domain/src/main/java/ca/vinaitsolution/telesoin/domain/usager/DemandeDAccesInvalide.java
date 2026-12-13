package ca.vinaitsolution.telesoin.domain.usager;

import ca.vinaitsolution.telesoin.domain.partage.RegleMetierViolee;

/**
 * Une demande d'accès au portail mal formée (US-650, ADR-0244) : ce que l'usager a saisi, ou le motif d'un rejet. Le
 * refus ne dépend que de la saisie, jamais d'un dossier : il ne renseigne sur personne.
 */
public class DemandeDAccesInvalide extends RegleMetierViolee {

    private DemandeDAccesInvalide(String cle, String message) {
        super(cle, message);
    }

    static DemandeDAccesInvalide identite() {
        return new DemandeDAccesInvalide("refus.domaine.usager.demande-d-acces-identite-incomplete",
                "Une demande d'accès porte le prénom, le nom et la date de naissance de l'usager.");
    }

    static DemandeDAccesInvalide courriel() {
        return new DemandeDAccesInvalide("refus.domaine.usager.demande-d-acces-courriel-invalide",
                "Le courriel d'une demande d'accès doit être une adresse valide.");
    }

    static DemandeDAccesInvalide motifDeRejet() {
        return new DemandeDAccesInvalide("refus.domaine.usager.demande-d-acces-motif-de-rejet",
                "Le rejet d'une demande d'accès porte un motif de 1 à 500 caractères.");
    }

    static DemandeDAccesInvalide delai() {
        return new DemandeDAccesInvalide("refus.domaine.usager.demande-d-acces-delai-hors-bornes",
                "Le délai de conservation d'une demande d'accès va de 1 à 365 jours.");
    }

    static DemandeDAccesInvalide sansDestination() {
        return new DemandeDAccesInvalide("refus.domaine.usager.demande-d-acces-sans-destination",
                "Une demande d'accès porte son identifiant, son établissement et sa langue.");
    }
}
