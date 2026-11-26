package ca.vinaitsolution.telesoin;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import ca.vinaitsolution.telesoin.application.interfacage.RecevoirDICLSC;
import ca.vinaitsolution.telesoin.application.interfacage.TransmettreAICLSC;
import ca.vinaitsolution.telesoin.application.plateforme.GardeDesModules;
import ca.vinaitsolution.telesoin.domain.interfacage.DepotDeFichiers;
import ca.vinaitsolution.telesoin.domain.partage.IdentifiantEtablissement;
import ca.vinaitsolution.telesoin.domain.plateforme.CleDeModule;
import ca.vinaitsolution.telesoin.domain.tenant.DepotEtablissements;
import ca.vinaitsolution.telesoin.domain.tenant.Etablissement;
import ca.vinaitsolution.telesoin.infrastructure.interfacage.DepotDeFichiersIndisponible;
import ca.vinaitsolution.telesoin.infrastructure.interfacage.DepotDeFichiersSftp;
import java.time.Instant;
import java.util.List;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

/** Transmission à I-CLSC : choix du dépôt et passage nocturne par établissement (ADR-0064). */
@DisplayName("Transmission à I-CLSC — dépôt et ordonnanceur (ADR-0064)")
class OrdonnanceurDeLaTransmissionICLSCTest {

    @Test
    @DisplayName("sans hôte, aucun dépôt (le lot attend); avec un hôte, le dépôt SFTP, par clé ou par mot de passe")
    void depot() {
        ConfigurationDesInterfaces configuration = new ConfigurationDesInterfaces();
        assertThat(configuration.depotDeFichiersICLSC("", 22, "", "", "", "", ".")).isInstanceOf(
                DepotDeFichiersIndisponible.class);
        DepotDeFichiers parCle = configuration.depotDeFichiersICLSC("sftp.iclsc.local", 22, "telesoin", "/cles/id",
                "", "SHA256:x", "/entrant");
        assertThat(parCle).isInstanceOf(DepotDeFichiersSftp.class);
        assertThat(configuration.depotDeFichiersICLSC("sftp.iclsc.local", 22, "telesoin", " ", "secret", "SHA256:x",
                "/entrant")).isInstanceOf(DepotDeFichiersSftp.class);
    }

    @Test
    @DisplayName("chaque nuit, seuls les établissements où le module des interfaces est actif transmettent")
    void transmettre() {
        IdentifiantEtablissement actif = IdentifiantEtablissement.capitaleNationale();
        IdentifiantEtablissement inactif = IdentifiantEtablissement.abitibiTemiscamingue();
        DepotEtablissements etablissements = mock(DepotEtablissements.class);
        when(etablissements.tous()).thenReturn(List.of(
                Etablissement.inscrire(actif, "Capitale-Nationale", "essai", Instant.EPOCH),
                Etablissement.inscrire(inactif, "Abitibi", "essai", Instant.EPOCH)));
        GardeDesModules modules = mock(GardeDesModules.class);
        when(modules.estActif(any(), any(CleDeModule.class))).thenAnswer(appel ->
                ((ca.vinaitsolution.telesoin.domain.partage.ContexteAutorisation) appel.getArgument(0))
                        .etablissement().equals(actif));
        TransmettreAICLSC transmettre = mock(TransmettreAICLSC.class);
        when(transmettre.executer(actif)).thenReturn(new TransmettreAICLSC.Bilan(3, 1));
        new OrdonnanceurDeLaTransmissionICLSC(transmettre, etablissements,
                new ConfigurationDesInterfaces.Garde(modules, null)).transmettre();
        verify(transmettre).executer(actif);
        verify(transmettre, never()).executer(inactif);
    }

    @Test
    @DisplayName("chaque heure, seuls les établissements où le module des interfaces est actif reçoivent d'I-CLSC")
    void recevoir() {
        IdentifiantEtablissement actif = IdentifiantEtablissement.capitaleNationale();
        IdentifiantEtablissement inactif = IdentifiantEtablissement.abitibiTemiscamingue();
        DepotEtablissements etablissements = mock(DepotEtablissements.class);
        when(etablissements.tous()).thenReturn(List.of(
                Etablissement.inscrire(actif, "Capitale-Nationale", "essai", Instant.EPOCH),
                Etablissement.inscrire(inactif, "Abitibi", "essai", Instant.EPOCH)));
        GardeDesModules modules = mock(GardeDesModules.class);
        when(modules.estActif(any(), any(CleDeModule.class))).thenAnswer(appel ->
                ((ca.vinaitsolution.telesoin.domain.partage.ContexteAutorisation) appel.getArgument(0))
                        .etablissement().equals(actif));
        TransmettreAICLSC transmettre = mock(TransmettreAICLSC.class);
        RecevoirDICLSC recevoir = mock(RecevoirDICLSC.class);
        when(recevoir.executer(actif)).thenReturn(new RecevoirDICLSC.Bilan(2, 5));
        OrdonnanceurDeLaTransmissionICLSC ordonnanceur = new OrdonnanceurDeLaTransmissionICLSC(transmettre,
                etablissements, new ConfigurationDesInterfaces.Garde(modules, null));
        ordonnanceur.recevoirAvec(recevoir);

        ordonnanceur.recevoir();

        verify(recevoir).executer(actif);
        verify(recevoir, never()).executer(inactif);
        verify(transmettre, never()).executer(any());
    }
}
