package ca.vinaitsolution.telesoin.application.facturation;

import static org.assertj.core.api.Assertions.assertThat;

import ca.vinaitsolution.telesoin.domain.facturation.FaitsDuPrestataire;
import ca.vinaitsolution.telesoin.domain.partage.ContexteAutorisation;
import ca.vinaitsolution.telesoin.domain.partage.IdentifiantEtablissement;
import ca.vinaitsolution.telesoin.domain.partage.IdentifiantUsager;
import ca.vinaitsolution.telesoin.domain.referentiel.IdentifiantValeur;
import java.time.Duration;
import java.time.LocalDate;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import java.util.concurrent.atomic.AtomicBoolean;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

/** Critère 8.5 (ADR-0119) : un service déclaré hors plan et reconnu entre dans la facturation, si l'établissement le règle. */
@DisplayName("Faits de facturation avec les services déclarés (critère 8.5, ADR-0119)")
class FaitsAvecLesServicesDeclaresTest {

    private static final ContexteAutorisation PILOTE = new ContexteAutorisation("pil",
            IdentifiantEtablissement.capitaleNationale(), Set.of(), Set.of());
    private static final IdentifiantUsager LOUISE = new IdentifiantUsager(new UUID(1, 1));
    private static final IdentifiantUsager AUTRE = new IdentifiantUsager(new UUID(1, 2));
    private static final IdentifiantValeur BAIN = new IdentifiantValeur(new UUID(2, 1));
    private static final LocalDate JOUR = LocalDate.of(2027, 1, 13);

    @Test
    @DisplayName("éteint par défaut : rien ne change; allumé : le service reconnu de l'usager facturé s'ajoute")
    void selonLeReglage() {
        FaitsDuPrestataire.Realise planifie = new FaitsDuPrestataire.Realise(LOUISE, BAIN, JOUR, Duration.ofMinutes(30),
                FaitsDuPrestataire.RenduPar.LE_PRESTATAIRE);
        FaitsDuPrestataire.Realise declare = new FaitsDuPrestataire.Realise(LOUISE, BAIN, JOUR.plusDays(1),
                Duration.ofMinutes(45), FaitsDuPrestataire.RenduPar.LE_PRESTATAIRE);
        FaitsDuPrestataire.Realise horsFacture = new FaitsDuPrestataire.Realise(AUTRE, BAIN, JOUR,
                Duration.ofMinutes(10), FaitsDuPrestataire.RenduPar.LE_PRESTATAIRE);
        FaitsDuPrestataire lus = new FaitsDuPrestataire(Map.of("NAM", LOUISE), Map.of("BAIN", BAIN), List.of(),
                List.of(), List.of(), List.of(planifie), Set.of("x"));
        AtomicBoolean regle = new AtomicBoolean(false);
        FaitsAvecLesServicesDeclares faits = new FaitsAvecLesServicesDeclares(
                (contexte, partenaire, du, au, nams) -> lus,
                (contexte, partenaire, du, au) -> List.of(declare, horsFacture), etablissement -> regle.get());

        assertThat(faits.faits(PILOTE, UUID.randomUUID(), JOUR, JOUR, Set.of("NAM"))).isSameAs(lus);
        regle.set(true);
        FaitsDuPrestataire avec = faits.faits(PILOTE, UUID.randomUUID(), JOUR, JOUR, Set.of("NAM"));
        assertThat(avec.realises()).containsExactly(planifie, declare);
        assertThat(avec.dejaFactures()).containsExactly("x");
        assertThat(avec.usagers()).isEqualTo(lus.usagers());
    }
}
