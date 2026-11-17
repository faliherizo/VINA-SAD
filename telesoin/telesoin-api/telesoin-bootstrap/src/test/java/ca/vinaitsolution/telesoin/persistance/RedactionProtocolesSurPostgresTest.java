package ca.vinaitsolution.telesoin.persistance;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import ca.vinaitsolution.telesoin.domain.alerte.NiveauAlerte;
import ca.vinaitsolution.telesoin.domain.partage.ContexteAutorisation;
import ca.vinaitsolution.telesoin.domain.partage.IdentifiantEtablissement;
import ca.vinaitsolution.telesoin.domain.partage.Role;
import ca.vinaitsolution.telesoin.domain.protocole.BrouillonProtocole;
import ca.vinaitsolution.telesoin.domain.protocole.DepotRedactionProtocoles;
import ca.vinaitsolution.telesoin.domain.protocole.Parametre;
import ca.vinaitsolution.telesoin.domain.protocole.ParametreSuivi;
import ca.vinaitsolution.telesoin.domain.protocole.RegleAlerte;
import ca.vinaitsolution.telesoin.domain.protocole.Seuil;
import ca.vinaitsolution.telesoin.domain.protocole.VersionPubliee;
import java.time.Duration;
import java.time.Instant;
import java.time.temporal.ChronoUnit;
import java.util.EnumSet;
import java.util.List;
import java.util.Set;
import java.util.UUID;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;

/**
 * Rédaction et publication des protocoles, sur PostgreSQL.
 *
 * <p>Chaque type de règle d'alerte a sa propre colonne de paramètres : un type mal traduit
 * à l'aller ou au retour donnerait une règle publiée qui ne surveille plus ce que le pilote croit.
 */
@DisplayName("Rédaction des protocoles sur PostgreSQL")
class RedactionProtocolesSurPostgresTest extends SurPostgresReel {

    @Autowired
    private DepotRedactionProtocoles depot;

    private IdentifiantEtablissement etablissement;
    private ContexteAutorisation contexte;
    private final String code = "P" + UUID.randomUUID().toString().substring(0, 8).toUpperCase();
    private final Instant t0 = Instant.now().truncatedTo(ChronoUnit.MICROS);

    private final RegleAlerte surReponse = new RegleAlerte.ReponseAuQuestionnaire("ESSOUFFLE-OUI",
            Parametre.SATURATION_OXYGENE, NiveauAlerte.URGENTE, "DYSPNEE", "ESSOUFFLE",
            Set.of("OUI"), Duration.ofHours(6), true);
    private final RegleAlerte absence = new RegleAlerte.AbsenceDeMesure("SANS-POIDS",
            Parametre.POIDS, NiveauAlerte.VIGILANCE, 2);

    @BeforeEach
    void preparer() {
        etablissement = nouvelEtablissement();
        contexte = new ContexteAutorisation("pilote", etablissement, Set.of(),
                EnumSet.of(Role.ROLE_TS_PILOTAGE));
    }

    private List<ParametreSuivi> parametres() {
        return List.of(
                new ParametreSuivi(Parametre.SATURATION_OXYGENE, Duration.ofDays(1),
                        Duration.ofHours(2), Seuil.auMoins(90)),
                // Sans seuil de référence : la relecture doit rendre « aucun seuil », pas un seuil vide.
                new ParametreSuivi(Parametre.POIDS, Duration.ofDays(1), Duration.ofHours(2), null));
    }

    @Test
    @DisplayName("un brouillon garde une règle sur réponse avec tous ses paramètres")
    void brouillonRegleSurReponse() {
        BrouillonProtocole brouillon =
                BrouillonProtocole.creer(code, etablissement, "MPOC", "pilote", t0);
        brouillon.definirLesParametres(parametres(), "pilote", t0);
        brouillon.rattacherUnQuestionnaire("DYSPNEE", "pilote", t0);
        brouillon.definirLesRegles(List.of(surReponse, absence), "pilote", t0);
        depot.enregistrerBrouillon(brouillon);

        BrouillonProtocole relu = depot.brouillon(contexte, code).orElseThrow();

        assertThat(relu.regles()).containsExactlyInAnyOrder(surReponse, absence);
        assertThat(relu.parametres()).filteredOn(p -> p.parametre() == Parametre.POIDS)
                .singleElement().satisfies(p -> assertThat(p.seuilDeReference()).isNull());
    }

    @Test
    @DisplayName("une version publiée garde ses règles d'absence et sur réponse, et se relit par numéro")
    void publicationEtRelecture() {
        depot.publier(new VersionPubliee(code, 1, etablissement, "MPOC", parametres(),
                List.of(surReponse, absence), List.of("DYSPNEE"), t0, "pilote"));

        VersionPubliee relue = depot.version(contexte, code, 1).orElseThrow();

        assertThat(relue.regles()).containsExactlyInAnyOrder(surReponse, absence);
        assertThat(relue.questionnaires()).containsExactly("DYSPNEE");
        assertThat(depot.version(contexte, code, 2)).isEmpty();
        assertThat(depot.prochainNumeroDeVersion(contexte, code)).isEqualTo(2);
    }

    @Test
    @DisplayName("une version n'est pas lisible depuis un autre établissement")
    void cloisonnement() {
        depot.publier(new VersionPubliee(code, 1, etablissement, "MPOC", parametres(),
                List.of(absence), List.of(), t0, "pilote"));
        ContexteAutorisation autre = new ContexteAutorisation("x", nouvelEtablissement(), Set.of(),
                EnumSet.of(Role.ROLE_TS_PILOTAGE));

        assertThat(depot.version(autre, code, 1)).isEmpty();
        assertThat(depot.versions(autre, code)).isEmpty();
    }

    @Test
    @DisplayName("une conjonction n'est ni enregistrée en brouillon ni publiée")
    void conjonctionRefusee() {
        RegleAlerte conjonction = new RegleAlerte.Conjonction("ET", Parametre.SATURATION_OXYGENE,
                NiveauAlerte.URGENTE, List.<RegleAlerte>of(surReponse, new RegleAlerte.HorsSeuil("HS",
                        Parametre.SATURATION_OXYGENE, NiveauAlerte.URGENTE)));
        BrouillonProtocole brouillon =
                BrouillonProtocole.creer(code, etablissement, "MPOC", "pilote", t0);
        brouillon.definirLesParametres(parametres(), "pilote", t0);
        brouillon.rattacherUnQuestionnaire("DYSPNEE", "pilote", t0);
        brouillon.definirLesRegles(List.of(conjonction), "pilote", t0);

        assertThatThrownBy(() -> depot.enregistrerBrouillon(brouillon))
                .isInstanceOf(UnsupportedOperationException.class);
        assertThatThrownBy(() -> depot.publier(new VersionPubliee(code, 1, etablissement, "MPOC",
                parametres(), List.of(conjonction), List.of("DYSPNEE"), t0, "pilote")))
                .isInstanceOf(UnsupportedOperationException.class);
    }
}
