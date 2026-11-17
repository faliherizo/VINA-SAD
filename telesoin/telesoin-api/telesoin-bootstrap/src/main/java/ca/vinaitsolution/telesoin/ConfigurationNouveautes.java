package ca.vinaitsolution.telesoin;

import ca.vinaitsolution.telesoin.application.plateforme.ConsulterLesNouveautes;
import ca.vinaitsolution.telesoin.domain.plateforme.DepotNotesDeLivraison;
import ca.vinaitsolution.telesoin.domain.plateforme.SourceDeLaVersion;
import ca.vinaitsolution.telesoin.infrastructure.plateforme.NotesDeLivraisonRessource;
import ca.vinaitsolution.telesoin.infrastructure.plateforme.VersionDeLaConstruction;
import com.fasterxml.jackson.databind.ObjectMapper;
import java.io.IOException;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

/**
 * FONC-S12 — registre des versions et notes de livraison (Contrat 10.17, 10.21, 13.03 d).
 *
 * <p>La version vient des fichiers que la construction Maven écrit (pom de telesoin-bootstrap); les
 * notes, de {@code livraison/notes-de-livraison.json}, confronté à l'historique git par les essais.
 */
@Configuration
public class ConfigurationNouveautes {

    @Bean
    public SourceDeLaVersion sourceDeLaVersion() throws IOException {
        return new VersionDeLaConstruction(VersionDeLaConstruction.BUILD_INFO, VersionDeLaConstruction.GIT);
    }

    @Bean
    public DepotNotesDeLivraison depotNotesDeLivraison(ObjectMapper lecteur) throws IOException {
        return new NotesDeLivraisonRessource(lecteur, NotesDeLivraisonRessource.CHEMIN);
    }

    @Bean
    public ConsulterLesNouveautes consulterLesNouveautes(SourceDeLaVersion version, DepotNotesDeLivraison notes) {
        return new ConsulterLesNouveautes(version, notes);
    }
}
