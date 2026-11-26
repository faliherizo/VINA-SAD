package ca.vinaitsolution.telesoin.domain.donnees;

import ca.vinaitsolution.telesoin.domain.partage.IdentifiantEtablissement;
import ca.vinaitsolution.telesoin.domain.partage.IdentifiantUsager;
import java.util.Optional;

/**
 * Port du dossier clinique de chaque usager, en Bundle FHIR R4, pour le paquet de l'établissement (critère 22.2,
 * ADR-0113) : le même producteur que l'export d'un dossier (ADR-0088), le dossier entier, sous l'autorité de l'export
 * de l'établissement.
 */
@FunctionalInterface
public interface DossiersCliniquesDuPaquet {

    /** Aucun dossier clinique au paquet : réservé aux essais qui ne portent pas sur lui. */
    DossiersCliniquesDuPaquet AUCUN = (etablissement, usager, auteur) -> Optional.empty();

    /** Le Bundle FHIR R4 (JSON) du dossier de cet usager; vide pour {@link #AUCUN} seulement. */
    Optional<byte[]> bundleFhir(IdentifiantEtablissement etablissement, IdentifiantUsager usager, String auteur);
}
