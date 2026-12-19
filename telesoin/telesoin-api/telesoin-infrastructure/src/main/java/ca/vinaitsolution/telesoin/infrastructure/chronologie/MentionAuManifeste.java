package ca.vinaitsolution.telesoin.infrastructure.chronologie;

import ca.vinaitsolution.telesoin.domain.chronologie.FormatDuDossierExporte;
import ca.vinaitsolution.telesoin.domain.chronologie.MentionDArchivage;
import tools.jackson.core.JacksonException;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.ObjectMapper;
import tools.jackson.databind.json.JsonMapper;
import java.io.ByteArrayInputStream;
import java.io.IOException;
import java.io.UncheckedIOException;
import java.util.Optional;
import java.util.stream.StreamSupport;
import java.util.zip.ZipEntry;
import java.util.zip.ZipInputStream;

/**
 * Relit, dans un paquet d'archive produit, la durée et le lieu de conservation qu'il inscrit (critère 3.8,
 * ADR-0138) : le {@code manifeste.json} de l'archive ZIP, ou la section « Conservation de l'archive » de la
 * composition FHIR R4. L'archivage le vérifie avant de sceller le paquet : un paquet qui ne dirait pas ses conditions,
 * ou en dirait d'autres, n'est jamais rangé.
 */
public final class MentionAuManifeste {

    private static final ObjectMapper JSON = JsonMapper.builderWithJackson2Defaults().build();

    private MentionAuManifeste() {
    }

    /** Vrai si le paquet inscrit exactement cette mention. */
    public static boolean porte(byte[] paquet, FormatDuDossierExporte format, MentionDArchivage mention) {
        return switch (format) {
            case ARCHIVE -> manifeste(paquet).map(manifeste -> manifeste.path("conservationDeLArchive"))
                    .filter(JSON.valueToTree(DossierEnJson.Conservation.de(mention))::equals).isPresent();
            case FHIR_R4 -> narratifDeLaConservation(lire(paquet))
                    .filter(DossierEnFhir.narratifDeLaConservation(mention)::equals).isPresent();
        };
    }

    private static Optional<JsonNode> manifeste(byte[] paquet) {
        try (ZipInputStream zip = new ZipInputStream(new ByteArrayInputStream(paquet))) {
            for (ZipEntry entree = zip.getNextEntry(); entree != null; entree = zip.getNextEntry()) {
                if (PaquetDuDossierZip.MANIFESTE.equals(entree.getName())) {
                    return Optional.of(JSON.readTree(zip.readAllBytes()));
                }
            }
            return Optional.empty();
        } catch (IOException illisible) {
            throw new UncheckedIOException("Paquet d'archive illisible.", illisible);
        }
    }

    private static JsonNode lire(byte[] paquet) {
        try {
            return JSON.readTree(paquet);
        } catch (JacksonException illisible) {
            throw new UncheckedIOException("Paquet d'archive illisible.", new IOException(illisible));
        }
    }

    private static Optional<String> narratifDeLaConservation(JsonNode bundle) {
        JsonNode sections = bundle.path("entry").path(0).path("resource").path("section");
        return StreamSupport.stream(sections.spliterator(), false)
                .filter(section -> DossierEnFhir.CODE_DE_LA_CONSERVATION.equals(
                        section.path("code").path("coding").path(0).path("code").asString()))
                .map(section -> section.path("text").path("div").asString()).findFirst();
    }
}
