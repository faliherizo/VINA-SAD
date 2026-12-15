package ca.vinaitsolution.telesoin;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import ca.vinaitsolution.telesoin.application.interfacage.RecevoirDICLSC;
import ca.vinaitsolution.telesoin.application.interfacage.TransmettreAICLSC;
import ca.vinaitsolution.telesoin.application.plateforme.GardeDesModules;
import ca.vinaitsolution.telesoin.domain.interfacage.DepotDeFichiers;
import ca.vinaitsolution.telesoin.domain.interfacage.GabaritHl7ICLSC;
import ca.vinaitsolution.telesoin.domain.partage.IdentifiantEtablissement;
import ca.vinaitsolution.telesoin.domain.partage.RegleMetierViolee;
import ca.vinaitsolution.telesoin.domain.plateforme.CleDeModule;
import ca.vinaitsolution.telesoin.domain.tenant.DepotEtablissements;
import ca.vinaitsolution.telesoin.domain.tenant.Etablissement;
import ca.vinaitsolution.telesoin.infrastructure.interfacage.DepotDeFichiersIndisponible;
import ca.vinaitsolution.telesoin.infrastructure.interfacage.DepotDeFichiersSftp;
import ca.vinaitsolution.telesoin.infrastructure.interfacage.EmetteurMllp;
import java.time.Duration;
import java.time.Instant;
import java.util.List;
import java.util.Set;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.mock.env.MockEnvironment;

/** Transmission à I-CLSC : engin Mirth, gabarit, dépôt de repli et passage par établissement (ADR-0064, ADR-0170). */
@DisplayName("Transmission à I-CLSC — engin, gabarit, dépôt et ordonnanceur (ADR-0064, ADR-0170)")
class OrdonnanceurDeLaTransmissionICLSCTest {

    @Test
    @DisplayName("sans hôte, aucun engin Mirth : chaque envoi échoue, et la statistique part par le fichier de repli")
    void engin() {
        ConfigurationDesInterfaces configuration = new ConfigurationDesInterfaces();
        assertThatThrownBy(() -> configuration.emetteurVersICLSC(new MockEnvironment()).envoyer("MSH|x"))
                .isInstanceOf(IllegalStateException.class).hasMessageContaining("I-CLSC");
        assertThat(configuration.emetteurVersICLSC(new MockEnvironment()
                .withProperty("telesoin.interfaces.iclsc.mllp.hote", "mirth.iclsc.local")
                .withProperty("telesoin.interfaces.iclsc.mllp.port", "6661")))
                .isInstanceOfSatisfying(EmetteurMllp.class, emetteur -> {
                    assertThat(emetteur.destination().hote()).isEqualTo("mirth.iclsc.local");
                    assertThat(emetteur.destination().port()).isEqualTo(6661);
                    assertThat(emetteur.destination().delai()).isEqualTo(Duration.ofSeconds(30));
                });
    }

    @Test
    @DisplayName("le gabarit HL7 est l'hypothèse par défaut, chaque réglage se surcharge, et un réglage invalide est refusé")
    void gabarit() {
        ConfigurationDesInterfaces configuration = new ConfigurationDesInterfaces();
        assertThat(configuration.gabaritHl7ICLSC(new MockEnvironment())).isEqualTo(GabaritHl7ICLSC.hypotheseParDefaut());
        GabaritHl7ICLSC regle = configuration.gabaritHl7ICLSC(new MockEnvironment()
                .withProperty("telesoin.interfaces.iclsc.hl7.type", "ADT^A08")
                .withProperty("telesoin.interfaces.iclsc.hl7.version", "2.3.1")
                .withProperty("telesoin.interfaces.iclsc.hl7.application", "I-CLSC")
                .withProperty("telesoin.interfaces.iclsc.hl7.installation", "CIUSSS")
                .withProperty("telesoin.interfaces.iclsc.hl7.autorite", "RLS")
                .withProperty("telesoin.interfaces.iclsc.hl7.segment-z", "ZST"));
        assertThat(regle).isEqualTo(new GabaritHl7ICLSC(new GabaritHl7ICLSC.Entete("ADT^A08", "2.3.1", "I-CLSC",
                "CIUSSS"), "RLS", "ZST"));
        assertThatThrownBy(() -> configuration.gabaritHl7ICLSC(new MockEnvironment()
                .withProperty("telesoin.interfaces.iclsc.hl7.segment-z", "PID")))
                .isInstanceOf(RegleMetierViolee.class).hasMessageContaining("segmentZ");
    }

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
        when(transmettre.executer(actif)).thenReturn(new TransmettreAICLSC.Bilan(3, 1, 2));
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
        when(recevoir.executer(actif, Set.of(actif, inactif))).thenReturn(new RecevoirDICLSC.Bilan(2, 5));
        OrdonnanceurDeLaTransmissionICLSC ordonnanceur = new OrdonnanceurDeLaTransmissionICLSC(transmettre,
                etablissements, new ConfigurationDesInterfaces.Garde(modules, null));
        ordonnanceur.recevoirAvec(recevoir);

        ordonnanceur.recevoir();

        verify(recevoir).executer(actif, Set.of(actif, inactif));
        verify(recevoir, never()).executer(org.mockito.ArgumentMatchers.eq(inactif), any());
        verify(transmettre, never()).executer(any());
    }
}
