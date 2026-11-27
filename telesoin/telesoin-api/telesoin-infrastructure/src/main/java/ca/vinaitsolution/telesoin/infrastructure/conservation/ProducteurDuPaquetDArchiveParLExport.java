package ca.vinaitsolution.telesoin.infrastructure.conservation;

import ca.vinaitsolution.telesoin.application.chronologie.ExporterLeDossier;
import ca.vinaitsolution.telesoin.domain.chronologie.FormatDuDossierExporte;
import ca.vinaitsolution.telesoin.domain.chronologie.MentionDArchivage;
import ca.vinaitsolution.telesoin.domain.chronologie.PaquetDuDossier;
import ca.vinaitsolution.telesoin.domain.conservation.ArchivageApprouve;
import ca.vinaitsolution.telesoin.domain.conservation.ConditionsDeLArchive;
import ca.vinaitsolution.telesoin.domain.conservation.FormatDuPaquetDArchive;
import ca.vinaitsolution.telesoin.domain.conservation.ProducteurDuPaquetDArchive;
import ca.vinaitsolution.telesoin.domain.partage.IdentifiantUsager;
import ca.vinaitsolution.telesoin.infrastructure.chronologie.MentionAuManifeste;
import java.util.Optional;
import java.util.UUID;

/**
 * Le paquet d'archive d'un dossier, produit par l'export du dossier (ADR-0088, ADR-0092), au format que la
 * configuration fixe : l'adaptateur relie la conservation, module du socle, au module de l'usager qui sait exporter.
 *
 * <p>La durée et le lieu de conservation de l'archive (ADR-0138) passent au manifeste du paquet; l'adaptateur relit
 * le paquet produit et refuse de le rendre s'il ne les inscrit pas exactement.
 */
public class ProducteurDuPaquetDArchiveParLExport implements ProducteurDuPaquetDArchive {

    private final ExporterLeDossier export;
    private final FormatDuPaquetDArchive format;

    public ProducteurDuPaquetDArchiveParLExport(ExporterLeDossier export, FormatDuPaquetDArchive format) {
        this.export = export;
        this.format = format;
    }

    @Override
    public PaquetEnClair produire(ArchivageApprouve approbation, UUID usager, ConditionsDeLArchive conditions) {
        FormatDuDossierExporte exporte = FormatDuDossierExporte.valueOf(format.name());
        MentionDArchivage mention = mention(conditions);
        PaquetDuDossier paquet = export.archiver(approbation, new IdentifiantUsager(usager), exporte, mention);
        try {
            byte[] octets = paquet.octets();
            if (!MentionAuManifeste.porte(octets, exporte, mention)) {
                throw new IllegalStateException("Le paquet d'archive produit n'inscrit pas la durée et le lieu de "
                        + "conservation de l'archive : il n'est pas scellé.");
            }
            return new PaquetEnClair(paquet.nomDeFichier(), octets, format);
        } finally {
            paquet.liberer();
        }
    }

    /** Ce que le manifeste inscrit des conditions de l'archive. */
    static MentionDArchivage mention(ConditionsDeLArchive conditions) {
        return new MentionDArchivage(Optional.ofNullable(conditions.duree().mois()),
                conditions.conserverJusquAu(), conditions.lieu().name(), conditions.lieu().libelle(),
                conditions.destination(), conditions.enClair());
    }
}
