package ca.vinaitsolution.telesoin;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

import ca.vinaitsolution.telesoin.application.plateforme.GardeDesModules;
import ca.vinaitsolution.telesoin.domain.partage.ContexteAutorisation;
import ca.vinaitsolution.telesoin.domain.partage.IdentifiantEtablissement;
import ca.vinaitsolution.telesoin.domain.plateforme.CleDeModule;
import ca.vinaitsolution.telesoin.domain.tenant.DepotEtablissements;
import ca.vinaitsolution.telesoin.domain.tenant.Etablissement;
import java.time.Instant;
import java.util.List;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

@DisplayName("Établissements qu'un ordonnanceur doit traiter")
class EtablissementsServisTest {

    private static final Instant MAINTENANT = Instant.parse("2026-12-15T15:00:00Z");
    private static final IdentifiantEtablissement SANS_MODULE = new IdentifiantEtablissement("CISSS-A");
    private static final IdentifiantEtablissement SERVI = new IdentifiantEtablissement("CISSS-B");
    private static final IdentifiantEtablissement EN_PREPARATION = new IdentifiantEtablissement("CISSS-C");

    private final DepotEtablissements depot = mock(DepotEtablissements.class);
    private final GardeDesModules modules = mock(GardeDesModules.class);

    @Test
    @DisplayName("celui qui n'offre pas le module et celui en préparation sont passés, le suivant est rendu")
    void selection() {
        when(depot.tous()).thenReturn(List.of(Etablissement.inscrire(SANS_MODULE, "A", "essai", MAINTENANT),
                Etablissement.preparer(EN_PREPARATION, "C", "essai", MAINTENANT),
                Etablissement.inscrire(SERVI, "B", "essai", MAINTENANT)));
        when(modules.estActif(ContexteAutorisation.systeme(SERVI), EtablissementsServis.USAGER)).thenReturn(true);
        when(modules.estActif(ContexteAutorisation.systeme(EN_PREPARATION), EtablissementsServis.USAGER))
                .thenReturn(true);

        assertThat(new EtablissementsServis(depot, modules).offrant(EtablissementsServis.USAGER))
                .extracting(Etablissement::identifiant).containsExactly(SERVI);
    }

    @Test
    @DisplayName("c'est le module demandé qui décide, non un autre")
    void moduleDemande() {
        when(depot.tous()).thenReturn(List.of(Etablissement.inscrire(SERVI, "B", "essai", MAINTENANT)));
        CleDeModule autre = new CleDeModule("charges");
        when(modules.estActif(any(), any(CleDeModule.class)))
                .thenAnswer(appel -> appel.getArgument(1).equals(autre));
        EtablissementsServis servis = new EtablissementsServis(depot, modules);

        assertThat(servis.offrant(autre)).hasSize(1);
        assertThat(servis.offrant(EtablissementsServis.USAGER)).isEmpty();
    }
}
