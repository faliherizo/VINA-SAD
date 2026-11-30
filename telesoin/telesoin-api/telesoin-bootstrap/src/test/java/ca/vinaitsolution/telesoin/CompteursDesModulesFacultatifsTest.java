package ca.vinaitsolution.telesoin;

import static org.assertj.core.api.Assertions.assertThat;

import ca.vinaitsolution.telesoin.application.plateforme.GardeDesModules;
import ca.vinaitsolution.telesoin.domain.alerte.DepotAlertes;
import ca.vinaitsolution.telesoin.domain.parc.DepotParc;
import ca.vinaitsolution.telesoin.domain.partage.ContexteAutorisation;
import ca.vinaitsolution.telesoin.domain.partage.IdentifiantEtablissement;
import ca.vinaitsolution.telesoin.domain.partage.Role;
import ca.vinaitsolution.telesoin.domain.plateforme.CleDeModule;
import java.util.Set;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.mockito.Mockito;

@DisplayName("Compteurs de la volumétrie lus dans les modules facultatifs (ADR-0166)")
class CompteursDesModulesFacultatifsTest {

    private static final ContexteAutorisation PILOTE = new ContexteAutorisation("pilote",
            new IdentifiantEtablissement("SQ-GA"), Set.of(), Set.of(Role.ROLE_TS_PILOTAGE));

    private final GardeDesModules garde = Mockito.mock(GardeDesModules.class);
    private final DepotAlertes alertes = Mockito.mock(DepotAlertes.class);
    private final DepotParc parc = Mockito.mock(DepotParc.class);
    private final CompteursDesModulesFacultatifs compteurs = new CompteursDesModulesFacultatifs(garde, alertes, parc);

    @Test
    @DisplayName("module actif : les compteurs de son dépôt")
    void moduleActif() {
        Mockito.when(garde.estActif(PILOTE, new CleDeModule("telesurveillance"))).thenReturn(true);
        Mockito.when(garde.estActif(PILOTE, new CleDeModule("objets-connectes"))).thenReturn(true);
        Mockito.when(alertes.compteurs(Mockito.eq(PILOTE), Mockito.any()))
                .thenReturn(new DepotAlertes.CompteursAlertes(7, 2, 1, null));
        Mockito.when(parc.compteurs(PILOTE)).thenReturn(new DepotParc.CompteursParc(10, 6, 3, 4, 1));

        assertThat(compteurs.alertes(PILOTE)).contains(new CompteursDesModulesFacultatifs.Alertes(7, 2));
        assertThat(compteurs.parc(PILOTE)).contains(new CompteursDesModulesFacultatifs.Parc(10, 6, 3, 4, 1));
    }

    @Test
    @DisplayName("module inactif : rien, et son dépôt n'est pas lu")
    void moduleInactif() {
        assertThat(compteurs.alertes(PILOTE)).isEmpty();
        assertThat(compteurs.parc(PILOTE)).isEmpty();
        Mockito.verifyNoInteractions(alertes, parc);
    }
}
