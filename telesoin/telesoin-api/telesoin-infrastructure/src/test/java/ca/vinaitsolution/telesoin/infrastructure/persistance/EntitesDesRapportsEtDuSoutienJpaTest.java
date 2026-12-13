package ca.vinaitsolution.telesoin.infrastructure.persistance;

import static org.assertj.core.api.Assertions.assertThat;

import ca.vinaitsolution.telesoin.domain.dictionnaire.Correspondance;
import ca.vinaitsolution.telesoin.domain.dictionnaire.PeriodeDeValidite;
import ca.vinaitsolution.telesoin.domain.partage.IdentifiantEtablissement;
import ca.vinaitsolution.telesoin.domain.rapport.FiltreDeColonne;
import ca.vinaitsolution.telesoin.domain.rapport.OperateurDeFiltre;
import ca.vinaitsolution.telesoin.domain.referentiel.IdentifiantValeur;
import ca.vinaitsolution.telesoin.domain.soutien.ActeDuSoutien;
import ca.vinaitsolution.telesoin.domain.soutien.PorteeDuSoutien;
import java.time.Instant;
import java.time.LocalDate;
import java.util.UUID;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

/**
 * Identifiants et clés composites des entités JPA du lot h-10 (rapports, indicateurs, détail et soutien; US-609-h10,
 * ADR-0229), que les SGBD n'éprouvent pas : l'identifiant que Spring Data voit est celui de la clé primaire; une clé
 * composite vaut par ses seules composantes. L'écriture et la relecture sont éprouvées par les suites de contrat sur les
 * deux SGBD.
 */
@DisplayName("Entités JPA des rapports et du soutien : identifiants et clés composites")
class EntitesDesRapportsEtDuSoutienJpaTest {

    private static final UUID UN = UUID.randomUUID();
    private static final UUID DEUX = UUID.randomUUID();
    private static final Instant LE = Instant.parse("2026-12-13T15:00:00Z");
    private static final IdentifiantEtablissement ICI = new IdentifiantEtablissement("H10-ICI");

    @Test
    @DisplayName("chaque entité rend, comme identifiant, la valeur de sa clé primaire")
    void identifiantDeLaClePrimaire() {
        assertThat(ActeSousAccesDeSoutienJpa.de(new ActeDuSoutien(UN, DEUX, ICI, PorteeDuSoutien.JOURNAL, "soutien",
                LE)).getId()).isEqualTo(UN);
        assertThat(PorteeDAccesDeSoutienJpa.de(UN, ICI, PorteeDuSoutien.CONFIGURATION).getId())
                .isEqualTo(new PorteeDAccesDeSoutienJpa.Cle(UN, "CONFIGURATION"));
        assertThat(FiltreDeVueDeRapportJpa.de(UN, 2, ICI, new FiltreDeColonne("niveau", OperateurDeFiltre.EGAL,
                "URGENTE")).getId()).isEqualTo(new FiltreDeVueDeRapportJpa.Cle(UN, 2));
        assertThat(CorrespondanceDuDictionnaireJpa.de(UN, ICI, new Correspondance(DEUX,
                new IdentifiantValeur(UUID.randomUUID()), "A-1", null, PeriodeDeValidite.depuis(LocalDate.of(2027, 1, 1)),
                "admin", LE)).getId()).isEqualTo(DEUX);
    }

    @Test
    @DisplayName("une clé composite vaut par ses composantes, et par elles seules")
    void clesComposites() {
        assertThat(new PorteeDAccesDeSoutienJpa.Cle(UN, "JOURNAL")).isEqualTo(new PorteeDAccesDeSoutienJpa.Cle(UN, "JOURNAL"))
                .hasSameHashCodeAs(new PorteeDAccesDeSoutienJpa.Cle(UN, "JOURNAL"))
                .isNotEqualTo(new PorteeDAccesDeSoutienJpa.Cle(DEUX, "JOURNAL"))
                .isNotEqualTo(new PorteeDAccesDeSoutienJpa.Cle(UN, "CONFIGURATION"))
                .isNotEqualTo(new PorteeDAccesDeSoutienJpa.Cle()).isNotEqualTo("JOURNAL");
        assertThat(new FiltreDeVueDeRapportJpa.Cle(UN, 1)).isEqualTo(new FiltreDeVueDeRapportJpa.Cle(UN, 1))
                .hasSameHashCodeAs(new FiltreDeVueDeRapportJpa.Cle(UN, 1))
                .isNotEqualTo(new FiltreDeVueDeRapportJpa.Cle(DEUX, 1))
                .isNotEqualTo(new FiltreDeVueDeRapportJpa.Cle(UN, 2))
                .isNotEqualTo(new FiltreDeVueDeRapportJpa.Cle()).isNotEqualTo(UN);
        assertThat(new DecisionSurAccesDeSoutienJpa.Cle(UN, 0)).isEqualTo(new DecisionSurAccesDeSoutienJpa.Cle(UN, 0))
                .hasSameHashCodeAs(new DecisionSurAccesDeSoutienJpa.Cle(UN, 0))
                .isNotEqualTo(new DecisionSurAccesDeSoutienJpa.Cle(DEUX, 0))
                .isNotEqualTo(new DecisionSurAccesDeSoutienJpa.Cle(UN, 1))
                .isNotEqualTo(new DecisionSurAccesDeSoutienJpa.Cle()).isNotEqualTo(UN);
    }
}
