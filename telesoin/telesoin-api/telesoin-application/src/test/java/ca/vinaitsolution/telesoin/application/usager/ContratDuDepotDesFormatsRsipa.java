package ca.vinaitsolution.telesoin.application.usager;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import ca.vinaitsolution.telesoin.domain.partage.ContexteAutorisation;
import ca.vinaitsolution.telesoin.domain.partage.IdentifiantEtablissement;
import ca.vinaitsolution.telesoin.domain.partage.RegleMetierViolee;
import ca.vinaitsolution.telesoin.domain.usager.ChampRsipa;
import ca.vinaitsolution.telesoin.domain.usager.EcritureDesDatesRsipa;
import ca.vinaitsolution.telesoin.domain.usager.EncodageRsipa;
import ca.vinaitsolution.telesoin.domain.usager.FormatDImportRsipa;
import ca.vinaitsolution.telesoin.domain.usager.DepotFormatsRsipa;
import ca.vinaitsolution.telesoin.domain.usager.SeparateurRsipa;
import java.time.Instant;
import java.util.EnumMap;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

/**
 * Contrat du port {@link DepotFormatsRsipa} (ADR-0177), exécuté contre chaque implémentation : une version se relit à
 * l'identique, dans l'ordre de déclaration; un numéro ne se déclare qu'une fois — deux descriptions concurrentes ne
 * prennent pas le même —, et le refus est le même partout; rien ne franchit l'établissement.
 */
public abstract class ContratDuDepotDesFormatsRsipa {

    private static final Instant LE = Instant.parse("2026-12-01T15:00:00Z");

    /** Le dépôt essayé. */
    protected abstract DepotFormatsRsipa depot();

    /** Un établissement neuf, où le dépôt n'a encore rien. */
    protected abstract IdentifiantEtablissement etablissement();

    private static ContexteAutorisation dans(IdentifiantEtablissement etablissement) {
        return new ContexteAutorisation("essai.contrat", etablissement, Set.of(), Set.of());
    }

    private static FormatDImportRsipa version(int numero, String colonneDuProfil) {
        Map<ChampRsipa, String> colonnes = new EnumMap<>(ChampRsipa.class);
        colonnes.put(ChampRsipa.IDENTIFIANT_SOURCE, "No usager");
        colonnes.put(ChampRsipa.DATE_EVALUATION, "Date OEMC");
        colonnes.put(ChampRsipa.PROFIL_ISO_SMAF, colonneDuProfil);
        colonnes.put(ChampRsipa.SOMMAIRE_OEMC, "Sommaire");
        return new FormatDImportRsipa(numero, new FormatDImportRsipa.Structure(EncodageRsipa.WINDOWS_1252,
                SeparateurRsipa.TABULATION, EcritureDesDatesRsipa.JJ_MM_AAAA, "ICLSC"), colonnes,
                Optional.of(new FormatDImportRsipa.Declaration("Export reçu le " + numero, "pilote", LE)));
    }

    @Test
    @DisplayName("les versions se relisent à l'identique, de la première à la plus récente")
    void relues() {
        IdentifiantEtablissement ici = etablissement();
        assertThat(depot().versions(dans(ici))).isEmpty();

        depot().declarer(dans(ici), version(1, "Profil"));
        depot().declarer(dans(ici), version(2, "Profil ISO"));

        assertThat(depot().versions(dans(ici))).containsExactly(version(1, "Profil"), version(2, "Profil ISO"));
        assertThat(depot().versions(dans(etablissement()))).isEmpty();
    }

    @Test
    @DisplayName("un numéro déjà déclaré est refusé, de la même façon partout")
    void numeroUnique() {
        IdentifiantEtablissement ici = etablissement();
        depot().declarer(dans(ici), version(1, "Profil"));

        assertThatThrownBy(() -> depot().declarer(dans(ici), version(1, "Autre"))).isInstanceOfSatisfying(
                RegleMetierViolee.class, refus -> assertThat(refus.motif().orElseThrow().cle())
                        .isEqualTo("refus.domaine.usager.rsipa-format-version-deja-declaree"));
        depot().declarer(dans(etablissement()), version(1, "Profil"));
    }
}
