package ca.vinaitsolution.telesoin.infrastructure.web;

import ca.vinaitsolution.telesoin.application.plateforme.ConsulterLesNouveautes;
import ca.vinaitsolution.telesoin.domain.plateforme.NoteDeLivraison;
import ca.vinaitsolution.telesoin.domain.plateforme.Nouveautes;
import ca.vinaitsolution.telesoin.domain.plateforme.VersionDeLApplication;
import java.time.Instant;
import java.time.LocalDate;
import java.util.List;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

/**
 * FONC-S12 — version servie et notes de livraison, pour l'écran « Nouveautés » et « Mon compte ».
 *
 * <p>Ouvert à toute session : la version ne porte sur aucun dossier (voir ConfigurationSecurite).
 */
@RestController
@RequestMapping("/api/nouveautes")
public class NouveautesController {

    private final ConsulterLesNouveautes consulter;

    public NouveautesController(ConsulterLesNouveautes consulter) {
        this.consulter = consulter;
    }

    /**
     * Version telle que la construction l'a dite. {@code commit} et {@code construiteLe} valent
     * {@code null} en JSON quand la construction ne les connaît pas : l'écran l'écrit en toutes
     * lettres plutôt que d'afficher une valeur.
     */
    public record VueVersion(String numero, String commit, Instant construiteLe) {
        static VueVersion de(VersionDeLApplication version) {
            return new VueVersion(version.numero(), version.commit().orElse(null),
                    version.construiteLe().orElse(null));
        }
    }

    public record VueNote(LocalDate date, String commit, String titre, List<String> references) {
        static VueNote de(NoteDeLivraison note) {
            return new VueNote(note.date(), note.commit(), note.titre(), note.references());
        }
    }

    public record VueNouveautes(VueVersion version, List<VueNote> notes) {
    }

    @GetMapping
    public VueNouveautes consulter() {
        Nouveautes nouveautes = consulter.executer();
        return new VueNouveautes(VueVersion.de(nouveautes.version()),
                nouveautes.notes().stream().map(VueNote::de).toList());
    }
}
