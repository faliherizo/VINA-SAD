package ca.vinaitsolution.telesoin;

import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;

import ca.vinaitsolution.telesoin.application.interfacage.ComptesAuxChangementsDeSituation;
import ca.vinaitsolution.telesoin.application.usager.SuspendreLeCompteDeLUsager;
import ca.vinaitsolution.telesoin.domain.identite.MotifDeSuspension;
import ca.vinaitsolution.telesoin.domain.partage.ContexteAutorisation;
import ca.vinaitsolution.telesoin.domain.partage.IdentifiantEtablissement;
import ca.vinaitsolution.telesoin.domain.partage.IdentifiantUsager;
import java.util.Optional;
import java.util.UUID;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

@DisplayName("Configuration du cycle de vie du compte : le décès signalé par l'interfaçage atteint le compte (US-645)")
class ConfigurationCycleDeVieDuCompteTest {

    @Test
    @DisplayName("le décès suspend sous sa cause; son annulation lève cette suspension-là")
    void decesEtAnnulation() {
        SuspendreLeCompteDeLUsager suspendre = mock(SuspendreLeCompteDeLUsager.class);
        ComptesAuxChangementsDeSituation comptes = new ConfigurationCycleDeVieDuCompte()
                .comptesAuxChangementsDeSituation(suspendre);
        ContexteAutorisation systeme = ContexteAutorisation.systeme(IdentifiantEtablissement.capitaleNationale());
        IdentifiantUsager usager = new IdentifiantUsager(new UUID(0xA, 1));
        UUID changement = new UUID(0xDEC, 1);

        comptes.deces(systeme, usager, changement);
        comptes.decesAnnule(systeme, usager, changement);

        verify(suspendre).suspendre(systeme, usager, MotifDeSuspension.DECES, changement);
        verify(suspendre).lever(systeme, usager, MotifDeSuspension.DECES, Optional.of(changement));
    }
}
