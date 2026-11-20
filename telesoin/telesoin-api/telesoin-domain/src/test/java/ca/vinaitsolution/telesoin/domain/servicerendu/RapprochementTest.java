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
}
