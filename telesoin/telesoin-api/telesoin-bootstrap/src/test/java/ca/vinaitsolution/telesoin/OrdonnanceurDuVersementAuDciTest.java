package ca.vinaitsolution.telesoin;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import ca.vinaitsolution.telesoin.application.interfacage.TransmettreAuDci;
import ca.vinaitsolution.telesoin.application.plateforme.GardeDesModules;
import ca.vinaitsolution.telesoin.domain.partage.ContexteAutorisation;
import ca.vinaitsolution.telesoin.domain.partage.IdentifiantEtablissement;
import ca.vinaitsolution.telesoin.domain.plateforme.CleDeModule;
import ca.vinaitsolution.telesoin.domain.tenant.DepotEtablissements;
import ca.vinaitsolution.telesoin.domain.tenant.Etablissement;
import ca.vinaitsolution.telesoin.infrastructure.interfacage.EmetteurMllp;
import java.nio.charset.StandardCharsets;
import java.time.Duration;
import java.time.Instant;
import java.util.List;
import javax.net.ssl.SSLSocketFactory;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.mock.env.MockEnvironment;

/** Versement au DCI : choix de l'émetteur et passage périodique par établissement (ADR-0066). */
@DisplayName("Versement au DCI — émetteur et ordonnanceur (ADR-0066)")
class OrdonnanceurDuVersementAuDciTest {

    @Test
    @DisplayName("sans hôte, aucun DCI : l'émission échoue, la note attend; avec un hôte, MLLP, chiffré ou non")
    void emetteur() {
        ConfigurationDesInterfaces configuration = new ConfigurationDesInterfaces();
        assertThatThrownBy(() -> configuration.emetteurVersLeDci(new MockEnvironment()).envoyer("MSH|x"))
                .isInstanceOf(IllegalStateException.class).hasMessageContaining("Aucun DCI");
        EmetteurMllp.Destination enClair = ((EmetteurMllp) configuration.emetteurVersLeDci(new MockEnvironment()
                .withProperty("telesoin.interfaces.dci.hote", "dci.local"))).destination();
        assertThat(enClair.port()).isEqualTo(2575);
        assertThat(enClair.delai()).as("délai d'accusé par défaut").isEqualTo(Duration.ofSeconds(30));
        assertThat(enClair.accuseMaximal()).isEqualTo(EmetteurMllp.ACCUSE_MAXIMAL_PAR_DEFAUT);
        assertThat(enClair.sockets()).isNotInstanceOf(SSLSocketFactory.class);
        EmetteurMllp.Destination chiffre = ((EmetteurMllp) configuration.emetteurVersLeDci(new MockEnvironment()
                .withProperty("telesoin.interfaces.dci.hote", "dci.local")
                .withProperty("telesoin.interfaces.dci.port", "2576")
                .withProperty("telesoin.interfaces.dci.tls", "true")
                .withProperty("telesoin.interfaces.dci.encodage", "ISO-8859-1")
                .withProperty("telesoin.interfaces.dci.delai-secondes", "90")
                .withProperty("telesoin.interfaces.dci.accuse-taille-maximale", "4096"))).destination();
        assertThat(chiffre.delai()).as("délai réglé, ADR-0152").isEqualTo(Duration.ofSeconds(90));
        assertThat(chiffre.accuseMaximal()).isEqualTo(4096);
        assertThat(chiffre.encodage()).isEqualTo(StandardCharsets.ISO_8859_1);
        assertThat(chiffre.sockets()).isInstanceOf(SSLSocketFactory.class);
    }

    @Test
    @DisplayName("TLS mutuel vers le DCI demandé sans certificat client ni confiance : le démarrage est refusé")
    void mutuelSansMagasin() {
        ConfigurationDesInterfaces configuration = new ConfigurationDesInterfaces();
        assertThatThrownBy(() -> configuration.emetteurVersLeDci(new MockEnvironment()
                .withProperty("telesoin.interfaces.dci.hote", "dci.local")
                .withProperty("telesoin.interfaces.dci.mutuel", "true")))
                .isInstanceOf(IllegalStateException.class).hasMessageContaining("telesoin.interfaces.dci.certificat");
    }

    @Test
    @DisplayName("seuls les établissements où le module des interfaces est actif versent; un passage vide se tait")
    void verser() {
        IdentifiantEtablissement actif = IdentifiantEtablissement.capitaleNationale();
        IdentifiantEtablissement inactif = IdentifiantEtablissement.abitibiTemiscamingue();
        DepotEtablissements etablissements = mock(DepotEtablissements.class);
        when(etablissements.tous()).thenReturn(List.of(Etablissement.inscrire(actif, "Capitale", "essai", Instant.EPOCH),
                Etablissement.inscrire(inactif, "Abitibi", "essai", Instant.EPOCH)));
        GardeDesModules modules = mock(GardeDesModules.class);
        when(modules.estActif(any(), any(CleDeModule.class))).thenAnswer(appel ->
                ((ContexteAutorisation) appel.getArgument(0)).etablissement().equals(actif));
        TransmettreAuDci verser = mock(TransmettreAuDci.class);
        when(verser.executer(actif)).thenReturn(new TransmettreAuDci.Bilan(2, 1), new TransmettreAuDci.Bilan(0, 0));
        OrdonnanceurDuVersementAuDci ordonnanceur = new OrdonnanceurDuVersementAuDci(verser, etablissements,
                new ConfigurationDesInterfaces.Garde(modules, null));
        ordonnanceur.verser();
        ordonnanceur.verser();
        verify(verser, never()).executer(inactif);
    }
}
