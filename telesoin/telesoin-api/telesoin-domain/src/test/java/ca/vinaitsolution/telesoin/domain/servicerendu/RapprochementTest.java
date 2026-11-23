package ca.vinaitsolution.telesoin.domain.servicerendu;

import static ca.vinaitsolution.telesoin.domain.servicerendu.ServiceRenduTest.AIDE;
import static ca.vinaitsolution.telesoin.domain.servicerendu.ServiceRenduTest.EQUIPE;
import static ca.vinaitsolution.telesoin.domain.servicerendu.ServiceRenduTest.FIN;
import static ca.vinaitsolution.telesoin.domain.servicerendu.ServiceRenduTest.HEURE;
import static ca.vinaitsolution.telesoin.domain.servicerendu.ServiceRenduTest.ICI;
import static ca.vinaitsolution.telesoin.domain.servicerendu.ServiceRenduTest.SOINS;
import static ca.vinaitsolution.telesoin.domain.servicerendu.ServiceRenduTest.USAGER;
import static ca.vinaitsolution.telesoin.domain.servicerendu.ServiceRenduTest.nonRealise;
import static ca.vinaitsolution.telesoin.domain.servicerendu.ServiceRenduTest.realisation;
import static ca.vinaitsolution.telesoin.domain.servicerendu.ServiceRenduTest.realise;
import static ca.vinaitsolution.telesoin.domain.servicerendu.ServiceRenduTest.statut;
import static org.assertj.core.api.Assertions.assertThat;

import ca.vinaitsolution.telesoin.domain.partage.IdentifiantUsager;
import java.time.Duration;
import java.time.LocalDate;
import ca.vinaitsolution.telesoin.domain.referentiel.IdentifiantValeur;
import java.util.List;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

/**
 * Lot G — critère 7.4 du Devis (ADR-0043) : le service autorisé, planifié et rendu, comparés; chaque écart
 * est une décision du domaine, calculée sans lire l'horloge.
 */
@DisplayName("Rapprochement autorisé, planifié, rendu (critère 7.4)")
class RapprochementTest {

    private static final Duration TOLERANCE = Duration.ofMinutes(15);
    private static final Autorisation SOINS_AUTORISES = new Autorisation(true, Optional.of(SOINS));

    private static OccurrencePrevue prevue(Optional<IdentifiantUsager> usager, boolean annulee) {
        return new OccurrencePrevue(UUID.randomUUID(), UUID.randomUUID(), ICI, EQUIPE, usager,
                LocalDate.of(2027, 3, 1), HEURE, annulee, Set.of("inf"), SOINS, "Domicile", Duration.ofMinutes(60),
                Optional.empty(), Optional.empty());
    }

    private static Set<NatureDEcart> ecarts(OccurrencePrevue prevue, List<Autorisation> autorisations,
                                            Optional<ConstatDuService> rendu) {
        return Rapprochement.ecarts(prevue, autorisations, rendu, TOLERANCE, FIN.plusSeconds(3600));
    }

    @Test
    @DisplayName("une occurrence annulée à la planification n'attendait plus rien")
    void annulee() {
        assertThat(ecarts(prevue(Optional.of(USAGER), true), List.of(), Optional.empty())).isEmpty();
    }

    @Test
    @DisplayName("sans demande ni plan qui l'autorise, une intervention auprès d'un usager fait écart")
    void sansAutorisation() {
        assertThat(ecarts(prevue(Optional.of(USAGER), false), List.of(new Autorisation(false, Optional.of(SOINS))),
                Optional.of(realise()))).contains(NatureDEcart.SANS_AUTORISATION);
        assertThat(ecarts(prevue(Optional.empty(), false), List.of(), Optional.of(realise()))).isEmpty();
    }

    @Test
    @DisplayName("un service hors de ce que nomme l'autorisation fait écart; une autorisation sans service, non")
    void horsAutorisation() {
        OccurrencePrevue prevue = prevue(Optional.of(USAGER), false);
        ConstatDuService aideRendue = new ConstatDuService(statut(NatureDeRealisation.REALISE), AIDE,
                Optional.of(realisation(Duration.ofMinutes(60))), Optional.empty());
        assertThat(ecarts(prevue, List.of(SOINS_AUTORISES), Optional.of(aideRendue)))
                .containsExactlyInAnyOrder(NatureDEcart.HORS_AUTORISATION, NatureDEcart.SERVICE_DIFFERENT_DU_PLANIFIE);
        assertThat(ecarts(prevue, List.of(SOINS_AUTORISES, new Autorisation(true, Optional.empty())),
                Optional.of(aideRendue))).containsExactly(NatureDEcart.SERVICE_DIFFERENT_DU_PLANIFIE);
        assertThat(ecarts(prevue, List.of(SOINS_AUTORISES), Optional.of(realise()))).isEmpty();
    }

    @Test
    @DisplayName("passée et non confirmée, une occurrence fait écart; à venir, pas encore")
    void nonConfirme() {
        OccurrencePrevue prevue = prevue(Optional.of(USAGER), false);
        assertThat(ecarts(prevue, List.of(SOINS_AUTORISES), Optional.empty()))
                .containsExactly(NatureDEcart.NON_CONFIRME);
        assertThat(Rapprochement.ecarts(prevue, List.of(SOINS_AUTORISES), Optional.empty(), TOLERANCE,
                FIN.minusSeconds(1))).isEmpty();
        assertThat(Rapprochement.ecarts(prevue, List.of(SOINS_AUTORISES), Optional.empty(), TOLERANCE, FIN))
                .containsExactly(NatureDEcart.NON_CONFIRME);
    }

    @Test
    @DisplayName("un service qui n'a pas eu lieu en entier, ou dont la durée sort de la tolérance, fait écart")
    void realisationEcartee() {
        OccurrencePrevue prevue = prevue(Optional.of(USAGER), false);
        assertThat(ecarts(prevue, List.of(SOINS_AUTORISES), Optional.of(nonRealise())))
                .containsExactly(NatureDEcart.NON_ENTIEREMENT_REALISE);

        ConstatDuService court = new ConstatDuService(statut(NatureDeRealisation.REALISE), SOINS,
                Optional.of(realisation(Duration.ofMinutes(44))), Optional.empty());
        assertThat(ecarts(prevue, List.of(SOINS_AUTORISES), Optional.of(court)))
                .containsExactly(NatureDEcart.DUREE_DIFFERENTE_DU_PLANIFIE);
        ConstatDuService dansLaTolerance = new ConstatDuService(statut(NatureDeRealisation.REALISE), SOINS,
                Optional.of(realisation(Duration.ofMinutes(45))), Optional.empty());
        assertThat(ecarts(prevue, List.of(SOINS_AUTORISES), Optional.of(dansLaTolerance))).isEmpty();
    }

    @Test
    @DisplayName("le facturé (ADR-0071) : la ligne d'un même usager, jour et service facture l'occurrence; "
            + "une seule ligne discordante fait écart")
    void facturation() {
        OccurrencePrevue prevue = prevue(Optional.of(USAGER), false);
        ServiceFacture concordante = new ServiceFacture("F-1", "Soins Plus", 1, Optional.of(USAGER), prevue.jour(),
                Optional.of(SOINS), "SOINS", null);
        ServiceFacture discordante = new ServiceFacture("F-2", "Soins Plus", 2, Optional.of(USAGER), prevue.jour(),
                Optional.of(SOINS), "SOINS", List.of("Quantité facturée au-delà de la quantité réalisée"));

        assertThat(concordante.concorde()).isTrue();
        assertThat(concordante.facture(prevue, SOINS)).isTrue();
        assertThat(Rapprochement.facturation(List.of(concordante))).isEmpty();
        assertThat(Rapprochement.facturation(List.of(concordante, discordante)))
                .containsExactly(NatureDEcart.FACTURE_EN_ECART);
        assertThat(Rapprochement.facturation(List.of())).isEmpty();

        IdentifiantValeur autreService = new IdentifiantValeur(new UUID(9, 9));
        assertThat(concordante.facture(prevue, autreService)).as("autre service").isFalse();
        assertThat(new ServiceFacture("F-1", "P", 1, null, prevue.jour(), Optional.of(SOINS), "SOINS", List.of())
                .facture(prevue, SOINS)).as("usager non reconnu").isFalse();
        assertThat(new ServiceFacture("F-1", "P", 1, Optional.of(new IdentifiantUsager(UUID.randomUUID())),
                prevue.jour(), Optional.of(SOINS), "SOINS", List.of()).facture(prevue, SOINS)).as("autre usager")
                .isFalse();
        assertThat(new ServiceFacture("F-1", "P", 1, Optional.of(USAGER), prevue.jour().plusDays(1),
                Optional.of(SOINS), "SOINS", List.of()).facture(prevue, SOINS)).as("autre jour").isFalse();
        assertThat(new ServiceFacture("F-1", "P", 1, Optional.of(USAGER), prevue.jour(), null, "X", List.of())
                .facture(prevue, SOINS)).as("service non reconnu").isFalse();
    }

    @Test
    @DisplayName("un service facturé nomme sa facture, son prestataire, son rang, son jour et son service")
    void serviceFactureInvalide() {
        LocalDate jour = LocalDate.of(2027, 3, 1);
        List<Runnable> invalides = List.of(
                () -> new ServiceFacture(null, "P", 1, null, jour, null, "S", null),
                () -> new ServiceFacture(" ", "P", 1, null, jour, null, "S", null),
                () -> new ServiceFacture("F", null, 1, null, jour, null, "S", null),
                () -> new ServiceFacture("F", " ", 1, null, jour, null, "S", null),
                () -> new ServiceFacture("F", "P", 0, null, jour, null, "S", null),
                () -> new ServiceFacture("F", "P", 1, null, null, null, "S", null),
                () -> new ServiceFacture("F", "P", 1, null, jour, null, null, null),
                () -> new ServiceFacture("F", "P", 1, null, jour, null, " ", null));
        invalides.forEach(invalide -> org.assertj.core.api.Assertions.assertThatThrownBy(invalide::run)
                .isInstanceOf(ca.vinaitsolution.telesoin.domain.partage.RegleMetierViolee.class));
    }
}
