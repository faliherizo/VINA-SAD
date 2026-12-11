package ca.vinaitsolution.telesoin.persistance;

import static org.assertj.core.api.Assertions.assertThat;

import ca.vinaitsolution.telesoin.domain.organisation.DepotPortsDAttache;
import ca.vinaitsolution.telesoin.domain.organisation.PortDAttache;
import ca.vinaitsolution.telesoin.domain.partage.ContexteAutorisation;
import ca.vinaitsolution.telesoin.domain.partage.IdentifiantEtablissement;
import java.util.Map;
import java.util.Set;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

/**
 * Contrat du port {@link DepotPortsDAttache} (critère 1.3; ADR-0229), joué sur chaque SGBD : un port se relit,
 * se déplace et se retire; l'effectif par unité est compté par la base; rien ne franchit l'établissement.
 */
public interface ContratDuDepotDesPortsDAttache extends BaseDuContratJpa {

    /** Le dépôt de l'application démarrée. */
    DepotPortsDAttache depotDesPortsDAttache();

    private DepotPortsDAttache depot() {
        return sousLaPortee(DepotPortsDAttache.class, depotDesPortsDAttache());
    }

    private static ContexteAutorisation dans(IdentifiantEtablissement etablissement) {
        return new ContexteAutorisation("essai.contrat", etablissement, Set.of(), Set.of());
    }

    @Test
    @DisplayName("un port se relit, se déplace vers une autre unité, se retire; les ports se lisent par intervenant")
    default void cycleDUnPort() {
        IdentifiantEtablissement ici = etablissementNeuf();
        depot().enregistrer(new PortDAttache(ici, " inf.roy ", "clsc-nord"));
        depot().enregistrer(new PortDAttache(ici, "inf.allard", "CLSC-SUD"));
        depot().enregistrer(new PortDAttache(ici, "inf.roy", "CLSC-SUD"));

        assertThat(depot().de(dans(ici), " inf.roy")).contains(new PortDAttache(ici, "inf.roy", "CLSC-SUD"));
        assertThat(depot().tous(dans(ici))).extracting(PortDAttache::intervenant).containsExactly("inf.allard", "inf.roy");

        depot().retirer(dans(ici), "inf.roy ");
        depot().retirer(dans(ici), "inf.inconnu");

        assertThat(depot().de(dans(ici), "inf.roy")).isEmpty();
        assertThat(depot().tous(dans(ici))).extracting(PortDAttache::intervenant).containsExactly("inf.allard");
    }

    @Test
    @DisplayName("l'effectif de chaque unité est compté par la base, sans les intervenants d'un autre établissement")
    default void effectifParUnite() {
        IdentifiantEtablissement ici = etablissementNeuf();
        IdentifiantEtablissement ailleurs = etablissementNeuf();
        for (String intervenant : new String[] {"a", "b", "c"}) {
            depot().enregistrer(new PortDAttache(ici, "inf." + intervenant, "NORD"));
        }
        depot().enregistrer(new PortDAttache(ici, "inf.d", "SUD"));
        depot().enregistrer(new PortDAttache(ailleurs, "inf.e", "NORD"));

        assertThat(depot().intervenantsParUnite(dans(ici))).isEqualTo(Map.of("NORD", 3L, "SUD", 1L));
        assertThat(depot().intervenantsParUnite(dans(etablissementNeuf()))).isEmpty();
    }

    @Test
    @DisplayName("un établissement ne lit ni ne retire le port d'un intervenant d'un autre")
    default void rienNeFranchitLEtablissement() {
        IdentifiantEtablissement ici = etablissementNeuf();
        IdentifiantEtablissement ailleurs = etablissementNeuf();
        depot().enregistrer(new PortDAttache(ici, "inf.roy", "NORD"));

        depot().retirer(dans(ailleurs), "inf.roy");

        assertThat(depot().de(dans(ailleurs), "inf.roy")).isEmpty();
        assertThat(depot().tous(dans(ailleurs))).isEmpty();
        assertThat(depot().de(dans(ici), "inf.roy")).isPresent();
    }
}
