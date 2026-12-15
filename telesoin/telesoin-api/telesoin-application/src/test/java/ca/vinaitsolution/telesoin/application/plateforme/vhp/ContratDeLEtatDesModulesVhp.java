package ca.vinaitsolution.telesoin.application.plateforme.vhp;

import static org.assertj.core.api.Assertions.assertThat;

import ca.vinaitsolution.telesoin.domain.plateforme.vhp.EtatDesModulesVhp;
import ca.vinaitsolution.telesoin.domain.plateforme.vhp.EtatDuModuleVhp;
import ca.vinaitsolution.telesoin.domain.plateforme.vhp.LocataireVhp;
import java.util.UUID;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

/** Contrat du port {@link EtatDesModulesVhp}, joué contre l'adaptateur et contre la doublure (US-639). */
public abstract class ContratDeLEtatDesModulesVhp {

    protected static final LocataireVhp TENANT =
            new LocataireVhp(UUID.fromString("0d5f3c52-8c44-4a43-9d0e-2f6f0f6f1a01"));
    protected static final LocataireVhp INCONNU =
            new LocataireVhp(UUID.fromString("7a1c9f7e-0b7e-4f19-8f43-5d1a0e2b7c02"));

    protected abstract EtatDesModulesVhp port();

    protected abstract void activer(LocataireVhp locataire);

    protected abstract void desactiver(LocataireVhp locataire);

    protected abstract void mettreEnPanne();

    @Test
    @DisplayName("contrat : le module activé pour le tenant est actif, puis inactif dès qu'il est désactivé")
    void activationPuisDesactivation() {
        activer(TENANT);
        assertThat(port().etat(TENANT)).isEqualTo(EtatDuModuleVhp.ACTIF);

        desactiver(TENANT);
        assertThat(port().etat(TENANT)).isEqualTo(EtatDuModuleVhp.INACTIF);
    }

    @Test
    @DisplayName("contrat : un tenant que la plateforme ne connaît pas n'a pas le module")
    void tenantInconnu() {
        activer(TENANT);

        assertThat(port().etat(INCONNU)).isEqualTo(EtatDuModuleVhp.INACTIF);
    }

    @Test
    @DisplayName("contrat : une panne ne lève rien; l'état est dit invérifiable, même pour un tenant activé")
    void panne() {
        activer(TENANT);
        mettreEnPanne();

        assertThat(port().etat(TENANT)).isEqualTo(EtatDuModuleVhp.INVERIFIABLE);
    }
}
