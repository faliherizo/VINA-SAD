package ca.vinaitsolution.telesoin.application.plateforme;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import ca.vinaitsolution.telesoin.application.signature.ValeursOffertesDesVoiesDeSignature;
import ca.vinaitsolution.telesoin.domain.plateforme.ChampDeConfiguration;
import ca.vinaitsolution.telesoin.domain.plateforme.CleDeModule;
import ca.vinaitsolution.telesoin.domain.plateforme.ValeurDeParametreNonOfferte;
import ca.vinaitsolution.telesoin.domain.signature.OffreDesVoiesDeSignature;
import java.util.Map;
import java.util.stream.Stream;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.MethodSource;

/**
 * Contrat du port {@link ValeursOffertes} (US-636, ADR-0242), exécuté contre chaque implémentation : ce qui est
 * offert est toujours pris parmi ce que le champ déclare, et rien n'est refusé de ce qui est offert.
 */
@DisplayName("Contrat — les valeurs offertes d'un paramètre (US-636)")
class ValeursOffertesContratTest {

    private static final CleDeModule PLATEFORME = new CleDeModule("plateforme");
    private static final ChampDeConfiguration VOIE = ChampDeConfiguration.choix("signatureFournisseur", "plateforme",
            "plateforme", "interne", "vinasign");
    private static final ChampDeConfiguration ENTIER = ChampDeConfiguration.entier("journalPeriodeParDefautJours", 1,
            90, 7);

    static Stream<ValeursOffertes> implementations() {
        return Stream.of(ValeursOffertes.toutes(),
                new ValeursOffertesDesVoiesDeSignature(OffreDesVoiesDeSignature.de(Map.of())));
    }

    @ParameterizedTest
    @MethodSource("implementations")
    @DisplayName("les valeurs offertes sont prises parmi celles déclarées, et chacune s'accepte")
    void sousEnsemble(ValeursOffertes offertes) {
        assertThat(VOIE.choix()).containsAll(offertes.parmi(PLATEFORME, VOIE));
        assertThat(offertes.parmi(PLATEFORME, VOIE)).contains("plateforme", "interne");
        offertes.parmi(PLATEFORME, VOIE).forEach(valeur -> offertes.exigerOfferte(PLATEFORME, VOIE, valeur));
    }

    @ParameterizedTest
    @MethodSource("implementations")
    @DisplayName("un champ qui n'est pas à choix n'offre aucune liste et accepte toute valeur canonique")
    void champSansChoix(ValeursOffertes offertes) {
        assertThat(offertes.parmi(PLATEFORME, ENTIER)).isEmpty();
        offertes.exigerOfferte(PLATEFORME, ENTIER, "30");
    }

    @ParameterizedTest
    @MethodSource("implementations")
    @DisplayName("une valeur déclarée mais non offerte est refusée par un refus typé")
    void refus(ValeursOffertes offertes) {
        if (offertes.parmi(PLATEFORME, VOIE).contains("vinasign")) {
            return;
        }
        assertThatThrownBy(() -> offertes.exigerOfferte(PLATEFORME, VOIE, "vinasign"))
                .isInstanceOf(ValeurDeParametreNonOfferte.class);
    }
}
