package ca.vinaitsolution.telesoin;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

import ca.vinaitsolution.telesoin.application.plateforme.GardeDesModules;
import ca.vinaitsolution.telesoin.domain.partage.ContexteAutorisation;
import ca.vinaitsolution.telesoin.domain.partage.IdentifiantEtablissement;
import ca.vinaitsolution.telesoin.application.facturation.FaitsAvecLesServicesDeclares;
import ca.vinaitsolution.telesoin.application.plateforme.ParametresDEtablissement;
import ca.vinaitsolution.telesoin.application.servicerendu.RattacherLesServicesDeclares;
import ca.vinaitsolution.telesoin.domain.partage.IdentifiantEquipe;
import ca.vinaitsolution.telesoin.domain.partage.IdentifiantUsager;
import ca.vinaitsolution.telesoin.domain.partenaire.Mandat;
import ca.vinaitsolution.telesoin.domain.partenaire.ServiceDeclareParLePartenaire;
import ca.vinaitsolution.telesoin.domain.partenaire.ServicesRendusDesServicesDeclares;
import ca.vinaitsolution.telesoin.domain.plateforme.CleDeModule;
import ca.vinaitsolution.telesoin.domain.plateforme.ConfigurationDeModule;
import ca.vinaitsolution.telesoin.domain.referentiel.IdentifiantValeur;
import ca.vinaitsolution.telesoin.domain.servicerendu.MandatsDesPartenaires;
import ca.vinaitsolution.telesoin.domain.servicerendu.ServiceDeclareReconnu;
import java.time.Duration;
import java.time.Instant;
import java.time.LocalDate;
import java.util.Map;
import java.util.Optional;
import java.util.TreeMap;
import java.util.UUID;
import org.mockito.ArgumentCaptor;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

/** Le portail partenaire n'invite que là où le module « partenaires » est actif (critère 8.6, ADR-0059). */
@DisplayName("Portail partenaire offert selon le module (critère 8.6)")
class ConfigurationPartenairesTest {

    @Test
    @DisplayName("ADR-0141 : le second facteur qu'une règle de type exige est un facteur actif du compte, rien d'autre")
    void secondFacteurDuCompte() {
        ca.vinaitsolution.telesoin.domain.identite.DepotSecondsFacteurs depot =
                mock(ca.vinaitsolution.telesoin.domain.identite.DepotSecondsFacteurs.class);
        when(depot.parCompte("actif")).thenReturn(Optional.of(
                ca.vinaitsolution.telesoin.domain.identite.SecondFacteur.reconstituer("actif", "secret",
                        new ca.vinaitsolution.telesoin.domain.identite.SecondFacteur.EtatPersiste(
                                ca.vinaitsolution.telesoin.domain.identite.SecondFacteur.Etat.ACTIF, null, null, 0,
                                null))));
        when(depot.parCompte("amorce")).thenReturn(Optional.of(
                ca.vinaitsolution.telesoin.domain.identite.SecondFacteur.amorcer("amorce", "secret")));
        when(depot.parCompte("sans")).thenReturn(Optional.empty());

        ca.vinaitsolution.telesoin.domain.partenaire.SecondsFacteursDesComptes lus =
                ConfigurationPartenaires.secondsFacteurs(depot);

        assertThat(lus.actif("actif")).isTrue();
        assertThat(lus.actif("amorce")).isFalse();
        assertThat(lus.actif("sans")).isFalse();
    }

    @Test
    @DisplayName("offert si et seulement si le module « partenaires » est actif dans l'établissement")
    void portailOffert() {
        GardeDesModules garde = mock(GardeDesModules.class);
        ContexteAutorisation actif = ContexteAutorisation.systeme(IdentifiantEtablissement.capitaleNationale());
        ContexteAutorisation inactif = ContexteAutorisation.systeme(IdentifiantEtablissement.abitibiTemiscamingue());
        when(garde.estActif(actif, ConfigurationPartenaires.MODULE)).thenReturn(true);
        when(garde.estActif(inactif, ConfigurationPartenaires.MODULE)).thenReturn(false);

        assertThat(ConfigurationPartenaires.portailOffert(garde).estOffert(actif)).isTrue();
        assertThat(ConfigurationPartenaires.portailOffert(garde).estOffert(inactif)).isFalse();
    }

    @Test
    @DisplayName("ADR-0135 : le rattachement n'est fait que si la facturation est active et compte les services déclarés")
    void rattacherSelonLeReglage() {
        IdentifiantEtablissement ici = IdentifiantEtablissement.capitaleNationale();
        GardeDesModules garde = mock(GardeDesModules.class);
        ParametresDEtablissement parametres = mock(ParametresDEtablissement.class);
        CleDeModule facturation = new CleDeModule("facturation");
        when(parametres.enVigueur(ici, "facturation")).thenReturn(new ConfigurationDeModule(facturation,
                new TreeMap<>(Map.of(FaitsAvecLesServicesDeclares.PARAMETRE, "true"))));

        assertThat(ConfigurationPartenaires.rattacher(parametres, garde, ici)).as("facturation inactive").isFalse();
        when(garde.estActif(ContexteAutorisation.systeme(ici), facturation)).thenReturn(true);
        assertThat(ConfigurationPartenaires.rattacher(parametres, garde, ici)).isTrue();
        when(parametres.enVigueur(ici, "facturation")).thenReturn(new ConfigurationDeModule(facturation,
                new TreeMap<>()));
        assertThat(ConfigurationPartenaires.rattacher(parametres, garde, ici)).as("réglage absent : éteint").isFalse();
    }

    @Test
    @DisplayName("ADR-0135 : le port des partenaires est traduit pour le suivi des services rendus, signé par qui a "
            + "reconnu le service, à l'instant de la décision")
    void servicesRendusTraduits() {
        IdentifiantEtablissement ici = IdentifiantEtablissement.capitaleNationale();
        IdentifiantUsager louise = new IdentifiantUsager(new UUID(3, 1));
        Instant decide = Instant.parse("2027-03-02T15:00:00Z");
        Mandat mandat = new Mandat(new UUID(4, 1), ici, new UUID(4, 2), new UUID(4, 3), new UUID(4, 4),
                new UUID(2, 1), louise, new IdentifiantEquipe(new UUID(8, 1)), new IdentifiantValeur(new UUID(5, 1)),
                "pilote", Instant.parse("2027-02-01T00:00:00Z"), Optional.empty());
        ServiceDeclareParLePartenaire reconnu = new ServiceDeclareParLePartenaire(new UUID(9, 1), ici,
                mandat.identifiant(), mandat.partenaire(), louise,
                new ServiceDeclareParLePartenaire.Prestation(LocalDate.of(2027, 3, 1), 45, "Aide"), "julie",
                decide.minusSeconds(60), Optional.empty())
                .decider(new ServiceDeclareParLePartenaire.Decision(true, null, "pilote", decide));
        RattacherLesServicesDeclares rattacher = mock(RattacherLesServicesDeclares.class);
        ArgumentCaptor<ServiceDeclareReconnu> traduit = ArgumentCaptor.forClass(ServiceDeclareReconnu.class);
        ContexteAutorisation contexte = ContexteAutorisation.systeme(ici);
        when(rattacher.rattacher(org.mockito.ArgumentMatchers.eq(contexte), traduit.capture()))
                .thenReturn(Optional.of(new RattacherLesServicesDeclares.ServiceRenduCree(new UUID(1, 1),
                        new UUID(1, 2))));

        assertThat(ConfigurationPartenaires.servicesRendus(rattacher).rattacher(contexte, mandat, reconnu))
                .contains(new ServicesRendusDesServicesDeclares.Rattachement(new UUID(1, 1), new UUID(1, 2)));
        assertThat(traduit.getValue()).isEqualTo(new ServiceDeclareReconnu(new UUID(9, 1), louise,
                new MandatsDesPartenaires.MandatConfie(new UUID(2, 1), mandat.equipe(), mandat.confieLe(),
                        Optional.empty()), LocalDate.of(2027, 3, 1), Duration.ofMinutes(45), "pilote", decide));
    }
}
