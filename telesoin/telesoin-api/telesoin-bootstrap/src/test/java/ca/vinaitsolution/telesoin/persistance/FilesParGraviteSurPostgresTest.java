package ca.vinaitsolution.telesoin.persistance;

import static org.assertj.core.api.Assertions.assertThat;

import ca.vinaitsolution.telesoin.domain.alerte.Alerte;
import ca.vinaitsolution.telesoin.domain.alerte.DepotAlertes;
import ca.vinaitsolution.telesoin.domain.alerte.NiveauAlerte;
import ca.vinaitsolution.telesoin.domain.alerte.SignalementAlerte;
import ca.vinaitsolution.telesoin.domain.interpretation.DepotSyntheses;
import ca.vinaitsolution.telesoin.domain.interpretation.NiveauDePreoccupation;
import ca.vinaitsolution.telesoin.domain.interpretation.Observation;
import ca.vinaitsolution.telesoin.domain.interpretation.Recommandation;
import ca.vinaitsolution.telesoin.domain.interpretation.SyntheseClinique;
import ca.vinaitsolution.telesoin.domain.partage.ContexteAutorisation;
import ca.vinaitsolution.telesoin.domain.partage.IdentifiantEtablissement;
import ca.vinaitsolution.telesoin.domain.partage.IdentifiantUsager;
import ca.vinaitsolution.telesoin.domain.partage.Pagination;
import ca.vinaitsolution.telesoin.domain.partage.PorteeDeLecture;
import ca.vinaitsolution.telesoin.domain.partage.Role;
import ca.vinaitsolution.telesoin.domain.protocole.Parametre;
import ca.vinaitsolution.telesoin.domain.protocole.Seuil;
import java.math.BigDecimal;
import java.time.Duration;
import java.time.Instant;
import java.time.temporal.ChronoUnit;
import java.util.Arrays;
import java.util.Comparator;
import java.util.EnumSet;
import java.util.List;
import java.util.Set;
import java.util.UUID;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;

/**
 * Les files de travail rangent la plus grave en tête, sur la vraie base.
 *
 * <p>Le niveau est stocké en texte : trier sur la colonne rangeait par ordre alphabétique, et les
 * alertes critiques sortaient en dernier de la file — la seule page que l'intervenante lit en
 * premier. L'ordre attendu est tiré de l'énumération elle-même (priorité, gravité), de sorte qu'un
 * niveau ajouté ou reclassé sans mettre la requête à jour fait échouer ce test.
 */
@DisplayName("Files d'alertes et d'interprétation rangées par gravité, sur PostgreSQL")
class FilesParGraviteSurPostgresTest extends SurPostgresReel {

    @Autowired private DepotAlertes alertes;
    @Autowired private DepotSyntheses syntheses;

    private final Instant t0 = Instant.now().truncatedTo(ChronoUnit.MICROS);
    private IdentifiantEtablissement etablissement;
    private ContexteAutorisation contexte;

    @BeforeEach
    void preparer() {
        etablissement = nouvelEtablissement();
        contexte = new ContexteAutorisation("inf.essai", etablissement, Set.of(),
                EnumSet.of(Role.ROLE_TS_INTERVENANT));
    }

    @Test
    @DisplayName("la file des alertes ouvertes met la critique en tête, page par page")
    void alertesParPriorite() {
        // Enregistrées du moins grave au plus grave, au même instant : seul le niveau peut ordonner.
        for (NiveauAlerte niveau : NiveauAlerte.values()) {
            alertes.enregistrer(Alerte.generer(new SignalementAlerte(new IdentifiantUsager(UUID.randomUUID()),
                    etablissement, "SPO2-BAS", "Saturation basse", niveau, Parametre.SATURATION_OXYGENE,
                    new BigDecimal("87"), Seuil.auMoins(92), 1, null, null), t0));
        }
        List<NiveauAlerte> attendu = Arrays.stream(NiveauAlerte.values())
                .sorted(Comparator.comparingInt(NiveauAlerte::priorite).reversed()).toList();

        assertThat(alertes.fileOuverte(contexte, Set.of(), PorteeDeLecture.toutLEtablissement(),
                        new Pagination(0, 10)).elements())
                .extracting(Alerte::niveau).containsExactlyElementsOf(attendu);
        // La pagination suit le tri : la première page de deux rend les deux plus graves.
        assertThat(alertes.fileOuverte(contexte, Set.of(), PorteeDeLecture.toutLEtablissement(),
                        new Pagination(0, 2)).elements())
                .extracting(Alerte::niveau).containsExactlyElementsOf(attendu.subList(0, 2));
    }

    @Test
    @DisplayName("la file de revue des interprétations met « à évaluer sans délai » en tête")
    void synthesesParGravite() {
        for (NiveauDePreoccupation niveau : NiveauDePreoccupation.values()) {
            syntheses.enregistrer(new SyntheseClinique(UUID.randomUUID(), new IdentifiantUsager(UUID.randomUUID()),
                    etablissement, SyntheseClinique.Declencheur.DEMANDE_PROFESSIONNELLE, t0,
                    t0.minus(Duration.ofDays(3)), t0, 4, niveau, "Saturation en baisse.", "Vos mesures.",
                    List.of(new Observation("Saturation", "Baisse de 3 points", "4 mesures")),
                    // Une suite est proposée à chaque niveau : « à évaluer » sans suite est refusé.
                    List.of(), List.of(new Recommandation("Appeler l'usager", Duration.ofHours(24), "Baisse continue")),
                    "local-1", null));
        }
        List<NiveauDePreoccupation> attendu = Arrays.stream(NiveauDePreoccupation.values())
                .sorted(Comparator.comparingInt(NiveauDePreoccupation::gravite).reversed()).toList();

        assertThat(syntheses.enAttenteDeRevue(contexte, PorteeDeLecture.toutLEtablissement(), 10))
                .extracting(SyntheseClinique::niveau).containsExactlyElementsOf(attendu);
        assertThat(syntheses.enAttenteDeRevue(contexte, PorteeDeLecture.toutLEtablissement(), 1))
                .extracting(SyntheseClinique::niveau).containsExactly(attendu.get(0));
    }
}
