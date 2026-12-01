package ca.vinaitsolution.telesoin;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

import ca.vinaitsolution.telesoin.application.partenaire.PartenairesPourLesAutresModules;
import ca.vinaitsolution.telesoin.application.plateforme.GardeDesModules;
import ca.vinaitsolution.telesoin.domain.partage.ContexteAutorisation;
import ca.vinaitsolution.telesoin.domain.partage.IdentifiantEtablissement;
import ca.vinaitsolution.telesoin.domain.usager.RessourcesDesMilieuxDeVie.RessourceDuMilieuDeVie;
import java.util.List;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

/** Les ressources d'un milieu de vie viennent du répertoire, si le module « partenaires » est actif (ADR-0172). */
@DisplayName("Ressources des milieux de vie au répertoire des partenaires (ADR-0172)")
class RessourcesDesMilieuxDeVieAuRepertoireTest {

    private final PartenairesPourLesAutresModules repertoire = mock(PartenairesPourLesAutresModules.class);
    private final GardeDesModules garde = mock(GardeDesModules.class);
    private final ContexteAutorisation contexte = new ContexteAutorisation("inf.tremblay",
            IdentifiantEtablissement.capitaleNationale(), Set.of(), Set.of());
    private final RessourcesDesMilieuxDeVieAuRepertoire ressources =
            new RessourcesDesMilieuxDeVieAuRepertoire(repertoire, garde);

    @Test
    @DisplayName("module actif : le répertoire répond")
    void actif() {
        UUID pins = UUID.randomUUID();
        RessourceDuMilieuDeVie residence = new RessourceDuMilieuDeVie(pins, "Résidence des Pins", Optional.empty());
        when(garde.estActif(contexte, ConfigurationPartenaires.MODULE)).thenReturn(true);
        when(repertoire.ressourcesProposees(contexte)).thenReturn(List.of(residence));
        when(repertoire.ressource(contexte, pins)).thenReturn(Optional.of(residence));

        assertThat(ressources.proposees(contexte)).containsExactly(residence);
        assertThat(ressources.ressource(contexte, pins)).contains(residence);
    }

    @Test
    @DisplayName("module inactif : aucune ressource, et le répertoire n'est pas lu")
    void inactif() {
        when(garde.estActif(contexte, ConfigurationPartenaires.MODULE)).thenReturn(false);

        assertThat(ressources.proposees(contexte)).isEmpty();
        assertThat(ressources.ressource(contexte, UUID.randomUUID())).isEmpty();
        verifyNoInteractions(repertoire);
    }
}
