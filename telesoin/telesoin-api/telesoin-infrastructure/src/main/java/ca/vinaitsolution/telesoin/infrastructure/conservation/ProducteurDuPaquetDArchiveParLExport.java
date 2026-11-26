package ca.vinaitsolution.telesoin.infrastructure.conservation;

import ca.vinaitsolution.telesoin.application.chronologie.ExporterLeDossier;
import ca.vinaitsolution.telesoin.domain.chronologie.FormatDuDossierExporte;
import ca.vinaitsolution.telesoin.domain.chronologie.PaquetDuDossier;
import ca.vinaitsolution.telesoin.domain.conservation.ArchivageApprouve;
import ca.vinaitsolution.telesoin.domain.conservation.FormatDuPaquetDArchive;
import ca.vinaitsolution.telesoin.domain.conservation.ProducteurDuPaquetDArchive;
import ca.vinaitsolution.telesoin.domain.partage.IdentifiantUsager;
import java.util.UUID;

/**
 * Le paquet d'archive d'un dossier, produit par l'export du dossier (ADR-0088, ADR-0092), au format que la
 * configuration fixe : l'adaptateur relie la conservation, module du socle, au module de l'usager qui sait exporter.
 */
public class ProducteurDuPaquetDArchiveParLExport implements ProducteurDuPaquetDArchive {

    private final ExporterLeDossier export;
    private final FormatDuPaquetDArchive format;

    public ProducteurDuPaquetDArchiveParLExport(ExporterLeDossier export, FormatDuPaquetDArchive format) {
        this.export = export;
        this.format = format;
    }

    @Override
    public PaquetEnClair produire(ArchivageApprouve approbation, UUID usager) {
        PaquetDuDossier paquet = export.archiver(approbation, new IdentifiantUsager(usager),
                FormatDuDossierExporte.valueOf(format.name()));
        try {
            return new PaquetEnClair(paquet.nomDeFichier(), paquet.octets(), format);
        } finally {
            paquet.liberer();
        }
    }
}
