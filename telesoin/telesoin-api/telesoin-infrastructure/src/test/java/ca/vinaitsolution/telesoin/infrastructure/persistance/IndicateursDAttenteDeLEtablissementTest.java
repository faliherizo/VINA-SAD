package ca.vinaitsolution.telesoin.infrastructure.persistance;

import static org.assertj.core.api.Assertions.assertThat;

import ca.vinaitsolution.telesoin.domain.partage.ContexteAutorisation;
import ca.vinaitsolution.telesoin.domain.partage.IdentifiantEquipe;
import ca.vinaitsolution.telesoin.domain.partage.IdentifiantEtablissement;
import ca.vinaitsolution.telesoin.domain.partage.IdentifiantUsager;
import ca.vinaitsolution.telesoin.domain.partage.PorteeDeLecture;
import ca.vinaitsolution.telesoin.domain.rapport.CibleDIndicateur;
import ca.vinaitsolution.telesoin.domain.rapport.DemandeEnAttente;
import ca.vinaitsolution.telesoin.domain.rapport.DemandeEnAttente.Regroupement;
import ca.vinaitsolution.telesoin.domain.rapport.DepotCiblesDIndicateurs;
import ca.vinaitsolution.telesoin.domain.rapport.IndicateurCible;
import ca.vinaitsolution.telesoin.domain.rapport.PorteeDeCible;
import ca.vinaitsolution.telesoin.domain.rapport.PortefeuilleRapport;
import ca.vinaitsolution.telesoin.domain.rapport.StatistiqueCiblee;
import ca.vinaitsolution.telesoin.domain.referentiel.IdentifiantValeur;
import java.math.BigDecimal;
import java.time.Clock;
import java.time.Instant;
import java.time.LocalDate;
import java.time.ZoneId;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

/**
 * Les indicateurs d'attente d'un établissement (addenda 1, Q33; ADR-0175) : les cibles se lisent au jour du dernier
 * instant de la période, au calendrier de l'établissement, et le détail passe par le même calcul. Les requêtes sont
 * éprouvées sur PostgreSQL ({@code CiblesDeLAttenteSurPostgresTest}).
 */
@DisplayName("Indicateurs d'attente d'un établissement : cibles au jour de l'établissement, détail")
class IndicateursDAttenteDeLEtablissementTest {

    private static final IdentifiantEtablissement ICI = new IdentifiantEtablissement("SQ-GIM");
    private static final ContexteAutorisation CONTEXTE = ContexteAutorisation.systeme(ICI);
    /* Minuit à Gaspé le 1er décembre : le dernier instant de la période tombe le 30 novembre. */
    private static final Instant FIN = Instant.parse("2026-12-01T05:00:00Z");
    private static final PortefeuilleRapport PERIODE = new PortefeuilleRapport(FIN.minusSeconds(30L * 86_400), FIN,
            null, null);
    private static final Regroupement SOINS = new Regroupement(new IdentifiantValeur(new UUID(1, 1)), "Soins");
    private static final Regroupement USUELLE = new Regroupement(new IdentifiantValeur(new UUID(1, 2)), "Usuelle");

    private final List<CibleDIndicateur> versions = new ArrayList<>();
    private final DepotCiblesDIndicateurs cibles = new DepotCiblesDIndicateurs() {
        @Override
        public void declarer(CibleDIndicateur cible) {
            versions.add(cible);
        }

        @Override
        public List<CibleDIndicateur> versions(ContexteAutorisation contexte) {
            return versions;
        }
    };
    private final List<DemandeEnAttente> faits = List.of(new DemandeEnAttente(new UUID(2, 1),
            new IdentifiantUsager(new UUID(3, 1)), new IdentifiantEquipe(new UUID(4, 1)), null, SOINS, USUELLE,
            Instant.parse("2026-11-01T12:00:00Z"), null, null, true));
    private final IndicateursDAttenteDeLEtablissement indicateurs = new IndicateursDAttenteDeLEtablissement(
            (contexte, portefeuille) -> faits, cibles,
            etablissement -> Clock.fixed(FIN, ZoneId.of("America/Toronto")));

    private void cible(String valeur, String du, String au) {
        cibles.declarer(new CibleDIndicateur(UUID.randomUUID(), ICI, IndicateurCible.USAGERS_EN_ATTENTE,
                StatistiqueCiblee.NOMBRE, PorteeDeCible.ETABLISSEMENT, new BigDecimal(valeur),
                new CibleDIndicateur.Validite(LocalDate.parse(du), au == null ? null : LocalDate.parse(au)), null,
                new CibleDIndicateur.Declaration("pilote", Instant.parse("2026-01-01T00:00:00Z"))));
    }

    @Test
    @DisplayName("la cible en vigueur est celle du dernier jour de la période, au calendrier de l'établissement")
    void cibleDuDernierJour() {
        cible("0", "2026-01-01", "2026-11-30");

        assertThat(indicateurs.usagersEnAttente(CONTEXTE, PERIODE).getFirst())
                .containsExactly("ETABLISSEMENT", "", "1", "1", "1", "NOMBRE", "0", "+1", "NON_ATTEINTE");
    }

    @Test
    @DisplayName("la durée de l'attente et le détail se calculent des mêmes faits")
    void dureeEtDetail() {
        assertThat(indicateurs.dureesDeLAttente(CONTEXTE, PERIODE).getFirst()).startsWith("ETABLISSEMENT", "",
                "EN_COURS", "1");
        assertThat(indicateurs.detail(CONTEXTE, PERIODE, Map.of("niveau", "SERVICE", "regroupement", "Soins"),
                PorteeDeLecture.toutLEtablissement())).hasSize(1);
        assertThat(new DetailDesUsagersEnAttente(indicateurs).detail(CONTEXTE, PERIODE,
                Map.of("niveau", "ETABLISSEMENT", "regroupement", ""), PorteeDeLecture.toutLEtablissement()))
                .extracting(ligne -> ligne.reference()).containsExactly(new UUID(2, 1).toString());
        assertThat(new DetailDeLaDureeDeLAttente(indicateurs).detail(CONTEXTE, PERIODE,
                Map.of("niveau", "ETABLISSEMENT", "regroupement", "", "attente", "EN_COURS"),
                PorteeDeLecture.toutLEtablissement()))
                .extracting(ligne -> ligne.reference()).containsExactly(new UUID(2, 1).toString());
    }
}
