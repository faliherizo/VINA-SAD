package ca.vinaitsolution.telesoin.application.usager;

import static org.assertj.core.api.Assertions.assertThat;

import ca.vinaitsolution.telesoin.domain.partage.ContexteAutorisation;
import ca.vinaitsolution.telesoin.domain.partage.IdentifiantEtablissement;
import ca.vinaitsolution.telesoin.domain.partage.NumeroAssuranceMaladie;
import ca.vinaitsolution.telesoin.domain.usager.RepertoireRsipaDesUsagers;
import ca.vinaitsolution.telesoin.domain.usager.UsagerApparie;
import java.time.LocalDate;
import java.util.List;
import java.util.Map;
import java.util.Set;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

/**
 * Contrat du port {@link RepertoireRsipaDesUsagers} (ADR-0177), exécuté contre chaque implémentation : un usager se
 * trouve par son NAM, ou par l'identifiant qu'un système source lui donne — et par ce système seulement —, dans
 * l'établissement du contexte seulement.
 */
public abstract class ContratDuRepertoireRsipaDesUsagers {

    /** Le répertoire essayé. */
    protected abstract RepertoireRsipaDesUsagers repertoire();

    /** Un établissement neuf. */
    protected abstract IdentifiantEtablissement etablissement();

    /**
     * Inscrit un usager dans l'établissement, avec son NAM et ses identifiants sources.
     *
     * @param identifiants l'identifiant de l'usager, par code de système source
     */
    protected abstract UsagerApparie inscrire(IdentifiantEtablissement etablissement, String nom, String prenom,
                                              NumeroAssuranceMaladie nam, Map<String, String> identifiants);

    /** Un NAM valide, distinct à chaque appel. */
    protected abstract NumeroAssuranceMaladie nam();

    private static ContexteAutorisation dans(IdentifiantEtablissement etablissement) {
        return new ContexteAutorisation("essai.contrat", etablissement, Set.of(), Set.of());
    }

    @Test
    @DisplayName("par le NAM, dans l'établissement du contexte seulement")
    void parNam() {
        IdentifiantEtablissement ici = etablissement();
        NumeroAssuranceMaladie namLouise = nam();
        UsagerApparie louise = inscrire(ici, "Tremblay", "Louise", namLouise, Map.of());
        NumeroAssuranceMaladie inconnu = nam();

        assertThat(repertoire().parNams(dans(ici), List.of(namLouise, inconnu))).containsExactly(
                Map.entry(namLouise, louise));
        assertThat(louise.naissance()).isNotNull();
        assertThat(repertoire().parNams(dans(etablissement()), List.of(namLouise))).isEmpty();
        assertThat(repertoire().parNams(dans(ici), List.of())).isEmpty();
    }

    @Test
    @DisplayName("par l'identifiant du système source nommé, jamais par celui d'un autre système")
    void parIdentifiantSource() {
        IdentifiantEtablissement ici = etablissement();
        UsagerApparie louise = inscrire(ici, "Tremblay", "Louise", nam(), Map.of("RSIPA", "R-1001", "ICLSC", "C-1"));
        UsagerApparie marc = inscrire(ici, "Gagnon", "Marc", nam(), Map.of("RSIPA", "R-1002"));

        assertThat(repertoire().parIdentifiantsSources(dans(ici), "RSIPA", List.of("R-1001", "R-1002", "C-1")))
                .containsOnly(Map.entry("R-1001", List.of(louise)), Map.entry("R-1002", List.of(marc)));
        assertThat(repertoire().parIdentifiantsSources(dans(ici), "ICLSC", List.of("C-1")))
                .containsOnly(Map.entry("C-1", List.of(louise)));
        assertThat(repertoire().parIdentifiantsSources(dans(etablissement()), "RSIPA", List.of("R-1001"))).isEmpty();
        assertThat(repertoire().parIdentifiantsSources(dans(ici), "RSIPA", List.of())).isEmpty();
    }

    /** La naissance que l'essai donne à chaque usager inscrit. */
    protected static LocalDate naissance() {
        return LocalDate.of(1948, 3, 12);
    }
}
