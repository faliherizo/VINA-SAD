package ca.vinaitsolution.telesoin.domain.bdd.facturation;

import static org.assertj.core.api.Assertions.assertThat;

import ca.vinaitsolution.telesoin.domain.facturation.EcartDeFacture;
import ca.vinaitsolution.telesoin.domain.facturation.FaitsDuPrestataire;
import ca.vinaitsolution.telesoin.domain.facturation.LigneDeFacture;
import ca.vinaitsolution.telesoin.domain.facturation.RapprochementDeFacture;
import ca.vinaitsolution.telesoin.domain.facturation.Tarif;
import ca.vinaitsolution.telesoin.domain.facturation.UniteDeTarif;
import ca.vinaitsolution.telesoin.domain.partage.IdentifiantEtablissement;
import ca.vinaitsolution.telesoin.domain.partage.IdentifiantUsager;
import ca.vinaitsolution.telesoin.domain.referentiel.IdentifiantValeur;
import io.cucumber.java.fr.Alors;
import io.cucumber.java.fr.Etantdonné;
import io.cucumber.java.fr.Quand;
import java.math.BigDecimal;
import java.time.Duration;
import java.time.Instant;
import java.time.LocalDate;
import java.time.ZoneId;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;
import java.util.stream.Collectors;

/**
 * Étapes de « Ne concilier que le réalisé sous le mandat du prestataire qui facture » (US-616, CE-01 à CE-05), sur
 * le domaine seul : le rapprochement d'une ligne d'aide à domicile au tarif horaire de 35 $.
 */
public class EtapesDeLaConciliationParPrestataire {

    private static final ZoneId FUSEAU = ZoneId.of("America/Toronto");
    private static final LocalDate JOUR = LocalDate.of(2027, 3, 2);
    private static final String NAM = "TREL48531216";
    private static final IdentifiantUsager USAGER = new IdentifiantUsager(new UUID(616, 1));
    private static final IdentifiantValeur AIDE = new IdentifiantValeur(new UUID(616, 2));
    private static final long PRIX_HORAIRE = 3_500;

    private final List<FaitsDuPrestataire.Autorisation> mandats = new ArrayList<>();
    private final List<FaitsDuPrestataire.Realise> realises = new ArrayList<>();
    private RapprochementDeFacture.LigneRapprochee rapprochee;

    @Etantdonné("un mandat du prestataire en cours pour l'aide à domicile de l'usager")
    public void mandat() {
        mandats.add(new FaitsDuPrestataire.Autorisation(USAGER, AIDE, JOUR.minusDays(10).atStartOfDay(FUSEAU)
                .toInstant(), Optional.empty()));
    }

    @Etantdonné("{int} minutes d'aide rendues ce jour-là par le prestataire")
    public void renduesParLePrestataire(int minutes) {
        realises.add(new FaitsDuPrestataire.Realise(USAGER, AIDE, JOUR, Duration.ofMinutes(minutes),
                FaitsDuPrestataire.RenduPar.LE_PRESTATAIRE));
    }

    @Etantdonné("{int} minutes d'aide rendues ce jour-là par le CLSC")
    public void renduesParLeClsc(int minutes) {
        realises.add(new FaitsDuPrestataire.Realise(USAGER, AIDE, JOUR, Duration.ofMinutes(minutes),
                FaitsDuPrestataire.RenduPar.UN_AUTRE));
    }

    @Quand("la ligne d'une heure du prestataire est rapprochée")
    public void uneHeure() {
        rapprocher(1);
    }

    @Quand("la ligne de deux heures du prestataire est rapprochée")
    public void deuxHeures() {
        rapprocher(2);
    }

    @Alors("la ligne concorde")
    public void concorde() {
        assertThat(rapprochee.ecarts()).isEmpty();
        assertThat(rapprochee.concorde()).isTrue();
    }

    @Alors("les écarts de la ligne sont {string}")
    public void ecarts(String attendus) {
        Set<EcartDeFacture> ecarts = Arrays.stream(attendus.split(",")).map(String::strip)
                .map(EcartDeFacture::valueOf).collect(Collectors.toSet());
        assertThat(rapprochee.ecarts()).containsExactlyInAnyOrderElementsOf(ecarts);
    }

    private void rapprocher(int heures) {
        Tarif tarif = new Tarif(new UUID(616, 3), IdentifiantEtablissement.capitaleNationale(), new UUID(616, 4), AIDE,
                UniteDeTarif.HEURE, PRIX_HORAIRE, JOUR.minusDays(30), Optional.empty(), "pil",
                Instant.parse("2027-02-01T15:00:00Z"));
        FaitsDuPrestataire faits = new FaitsDuPrestataire(Map.of(NAM, USAGER), Map.of("AIDE", AIDE),
                List.of(new FaitsDuPrestataire.Couverture(AIDE, JOUR.minusDays(30), Optional.empty())), List.of(tarif),
                mandats, realises, Set.of());
        LigneDeFacture ligne = new LigneDeFacture(1, NAM, JOUR, "AIDE", BigDecimal.valueOf(heures),
                heures * PRIX_HORAIRE);
        rapprochee = RapprochementDeFacture.rapprocher(List.of(ligne), faits, FUSEAU).getFirst();
    }
}
