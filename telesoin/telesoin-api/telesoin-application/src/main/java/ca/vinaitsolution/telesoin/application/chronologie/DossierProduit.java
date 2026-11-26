package ca.vinaitsolution.telesoin.application.chronologie;

import ca.vinaitsolution.telesoin.application.journal.PrecisionAuJournal;
import ca.vinaitsolution.telesoin.domain.chronologie.FormatDuDossierExporte;
import ca.vinaitsolution.telesoin.domain.chronologie.PaquetDuDossier;

/**
 * Le dossier exporté, sous le format choisi (critères 3.8 et 22.2, ADR-0088).
 *
 * <p>Son entrée au journal ({@code EXPORTER_LE_DOSSIER_D_UN_USAGER}) est précisée du format : deux exports du
 * même dossier, l'un en archive et l'autre en FHIR, ne se confondent pas au journal. La précision ne contient
 * aucun renseignement de santé — ni titre ni nom de fichier : le nombre de pièces jointes livrées seulement (ADR-0130).
 *
 * @param piecesLivrees les pièces jointes dont l'archive porte le contenu
 */
public record DossierProduit(FormatDuDossierExporte format, PaquetDuDossier paquet, int piecesLivrees)
        implements PrecisionAuJournal {

    @Override
    public String precisionAuJournal() {
        return "Format d'export : " + format.libelle() + "; pièces jointes livrées : " + piecesLivrees;
    }
}
