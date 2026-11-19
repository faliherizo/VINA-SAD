package ca.vinaitsolution.telesoin;

import ca.vinaitsolution.telesoin.application.plateforme.ConsulterLesNouveautes;
import ca.vinaitsolution.telesoin.application.plateforme.RedigerLesNotesDeVersion;
import ca.vinaitsolution.telesoin.domain.plateforme.DepotNotesDeLivraison;
import ca.vinaitsolution.telesoin.domain.plateforme.DepotNotesDeVersion;
import ca.vinaitsolution.telesoin.domain.plateforme.SourceDeLaVersion;
import ca.vinaitsolution.telesoin.infrastructure.plateforme.NotesDeLivraisonRessource;
import ca.vinaitsolution.telesoin.infrastructure.plateforme.VersionDeLaConstruction;
import com.fasterxml.jackson.databind.ObjectMapper;
import java.io.IOException;
import java.time.Clock;
import java.time.ZoneId;
import java.util.UUID;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

/**
 * FONC-S12 — registre des versions et notes de livraison (Contrat 10.17, 10.21, 13.03 d); Devis 15.3
 * (ADR-0038) — notes de version publiées avant la mise à jour.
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

    /*
     * Devis 15.3 (ADR-0038) : une mise à jour se déploie une fois pour tous les établissements; ses
     * dates de publication et d'effet se lisent donc au calendrier de la plateforme
     * (telesoin.fuseau-horaire), non à celui d'un établissement.
     */
    @Bean
    public ConsulterLesNouveautes consulterLesNouveautes(SourceDeLaVersion version, DepotNotesDeLivraison notes,
                                                         DepotNotesDeVersion notesDeVersion, Clock horloge,
                                                         @Value("${telesoin.fuseau-horaire:America/Toronto}")
                                                         ZoneId fuseau) {
        return new ConsulterLesNouveautes(version, notes, notesDeVersion, horloge.withZone(fuseau));
    }

    @Bean
    public RedigerLesNotesDeVersion redigerLesNotesDeVersion(DepotNotesDeVersion notesDeVersion, Clock horloge,
                                                             @Value("${telesoin.fuseau-horaire:America/Toronto}")
                                                             ZoneId fuseau) {
        return new RedigerLesNotesDeVersion(notesDeVersion, horloge.withZone(fuseau), UUID::randomUUID);
    }
}
