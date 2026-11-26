package ca.vinaitsolution.telesoin.infrastructure.chronologie;

import ca.vinaitsolution.telesoin.domain.chronologie.DossierExporte;
import ca.vinaitsolution.telesoin.domain.chronologie.FormatDuDossierExporte;
import ca.vinaitsolution.telesoin.domain.chronologie.PaquetDuDossier;
import ca.vinaitsolution.telesoin.domain.chronologie.ProducteurDuPaquetDuDossier;
import org.springframework.stereotype.Component;

/**
 * Le dossier exporté en un fichier JSON FHIR R4 (critères 3.8 et 22.2, ADR-0088) : un {@code Bundle} de type
 * {@code document} ({@link DossierEnFhir}), avec l'empreinte SHA-256 de ses octets — la même que l'archive ZIP
 * donne de la sienne, pour que la personne la note et vérifie plus tard le fichier reçu.
 */
@Component
public class PaquetDuDossierFhir implements ProducteurDuPaquetDuDossier {

    @Override
    public FormatDuDossierExporte format() {
        return FormatDuDossierExporte.FHIR_R4;
    }

    /** Écrit en flux dans une archive temporaire chiffrée : les pièces jointes y passent une à une (ADR-0130). */
    @Override
    public PaquetDuDossier produire(DossierExporte dossier) {
        return ArchiveTemporaire.produire(DossierEnFhir.nomDeFichier(dossier),
                sortie -> DossierEnFhir.ecrire(dossier, sortie));
    }
}
