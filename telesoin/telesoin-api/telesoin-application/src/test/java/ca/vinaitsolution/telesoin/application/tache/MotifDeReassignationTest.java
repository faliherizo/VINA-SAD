package ca.vinaitsolution.telesoin.application.tache;

import static org.assertj.core.api.Assertions.assertThat;

import ca.vinaitsolution.telesoin.application.doubles.ParametresDEssai;
import ca.vinaitsolution.telesoin.application.plateforme.ParametresDEtablissement;
import ca.vinaitsolution.telesoin.domain.partage.IdentifiantEtablissement;
import ca.vinaitsolution.telesoin.domain.plateforme.CatalogueDesModules;
import ca.vinaitsolution.telesoin.domain.plateforme.ChampDeConfiguration;
import ca.vinaitsolution.telesoin.domain.plateforme.DescripteurDeModule;
import java.time.Clock;
import java.time.Instant;
import java.time.ZoneOffset;
import java.util.List;
import java.util.Set;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

/**
 * La règle du motif de réassignation se lit dans les paramètres de l'établissement (DYN-05) : le
 * défaut l'exige, et un établissement peut la lever sans toucher aux autres.
 */
@DisplayName("Motif de réassignation : règle de l'établissement")
class MotifDeReassignationTest {

    private static final CatalogueDesModules CATALOGUE = CatalogueDesModules.constituer(List.of(
            DescripteurDeModule.declarer(MotifDeReassignation.MODULE, "1", Set.of(), Set.of("tache"), true)
                    .avecParametres(ChampDeConfiguration.booleen(MotifDeReassignation.PARAMETRE, true))));
    private static final Clock HORLOGE = Clock.fixed(Instant.parse("2027-01-15T12:00:00Z"), ZoneOffset.UTC);

    @Test
    @DisplayName("exigé par défaut; levé pour le seul établissement qui l'a réglé")
    void selonLesParametres() {
        IdentifiantEtablissement capitale = IdentifiantEtablissement.capitaleNationale();
        IdentifiantEtablissement abitibi = IdentifiantEtablissement.abitibiTemiscamingue();
        ParametresDEssai depot = new ParametresDEssai(HORLOGE)
                .avec(abitibi, MotifDeReassignation.MODULE, MotifDeReassignation.PARAMETRE, "false");

        MotifDeReassignation regle = MotifDeReassignation.selon(new ParametresDEtablissement(CATALOGUE, depot, HORLOGE));

        assertThat(regle.estExige(capitale)).isTrue();
        assertThat(regle.estExige(abitibi)).isFalse();
    }
}
