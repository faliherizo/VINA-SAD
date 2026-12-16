package ca.vinaitsolution.telesoin.application.signature;

import ca.vinaitsolution.telesoin.domain.partage.IdentifiantEtablissement;
import ca.vinaitsolution.telesoin.domain.signature.DocumentAHorodater;
import ca.vinaitsolution.telesoin.domain.signature.ExigenceDHorodatage;

/** L'horodatage qu'un établissement exige de chaque document signé (US-653, ADR-0273) : une donnée de paramétrage. */
@FunctionalInterface
public interface ExigencesDHorodatage {

    ExigenceDHorodatage exigence(IdentifiantEtablissement etablissement, DocumentAHorodater document);

    /** Rien de fixé : ce que recommande l'analyse document par document. */
    static ExigencesDHorodatage recommandees() {
        return (etablissement, document) -> document.recommandee();
    }
}
