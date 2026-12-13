package ca.vinaitsolution.telesoin.infrastructure.persistance;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

import ca.vinaitsolution.telesoin.domain.partage.IdentifiantEtablissement;
import ca.vinaitsolution.telesoin.domain.partage.IdentifiantUsager;
import ca.vinaitsolution.telesoin.domain.tournee.DecisionDeReconciliation;
import java.lang.reflect.Field;
import java.sql.SQLException;
import java.time.Instant;
import java.util.Optional;
import java.util.UUID;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.dao.DataIntegrityViolationException;

/**
 * Identifiants, clés composites et chemin d'erreur des dépôts JPA du lot h-5 (US-609-h5, ADR-0229) que les SGBD ne
 * provoquent pas à la demande : l'identifiant que Spring Data voit est celui de la clé primaire; une clé composite vaut
 * par ses seules composantes; seul un refus d'unicité devient le refus métier d'une seconde décision de
 * réconciliation, une clé étrangère manquante remonte telle quelle. La relecture, les factories et le refus d'unicité
 * eux-mêmes sont éprouvés par les suites de contrat sur les deux SGBD.
 */
@DisplayName("Entités JPA de la planification, des routes et du terrain : identifiant, clés composites, refus")
class EntitesDeLaPlanificationEtDuTerrainJpaTest {

    private static final UUID UN = UUID.randomUUID();
    private static final UUID DEUX = UUID.randomUUID();
    private static final Instant LE = Instant.parse("2026-11-02T14:00:00Z");

    private static <T> T avec(T ligne, String nom, Object valeur) throws ReflectiveOperationException {
        Field champ = ligne.getClass().getDeclaredField(nom);
        champ.setAccessible(true);
        champ.set(ligne, valeur);
        return ligne;
    }

    @Test
    @DisplayName("chaque entité à identifiant simple rend, comme identifiant, la valeur de sa clé primaire")
    void identifiantDeLaClePrimaire() throws ReflectiveOperationException {
        assertThat(avec(new VersionDePlanDeRoutesJpa(), "identifiant", UN).getId()).isEqualTo(UN);
        assertThat(avec(new VerrouDeRouteJpa(), "identifiant", UN).getId()).isEqualTo(UN);
        assertThat(avec(new RepriseDesTracesJpa(), "identifiant", UN).getId()).isEqualTo(UN);
        assertThat(avec(new OperationDeTerrainJpa(), "identifiant", UN).getId()).isEqualTo(UN);
        assertThat(avec(new ReconciliationDeTerrainJpa(), "operation", UN).getId()).isEqualTo(UN);
        assertThat(avec(new InterventionPlanifieeJpa(), "identifiant", UN).getId()).isEqualTo(UN);
        assertThat(avec(new CompetenceRequiseJpa(), "identifiant", UN).getId()).isEqualTo(UN);
        assertThat(avec(new OccurrenceDInterventionJpa(), "identifiant", UN).getId()).isEqualTo(UN);
        assertThat(avec(new ParticipantDOccurrenceJpa(), "identifiant", UN).getId()).isEqualTo(UN);
        assertThat(avec(new AvertissementAccepteJpa(), "identifiant", UN).getId()).isEqualTo(UN);
        assertThat(avec(new RetraitDeParticipantJpa(), "identifiant", UN).getId()).isEqualTo(UN);
        assertThat(avec(new DeplacementDOccurrenceJpa(), "identifiant", UN).getId()).isEqualTo(UN);
        assertThat(avec(new ConflitAccepteAuDeplacementJpa(), "identifiant", UN).getId()).isEqualTo(UN);
    }

    @Test
    @DisplayName("une entité à clé composite rend, comme identifiant, sa clé faite de ses composantes")
    void identifiantComposite() throws ReflectiveOperationException {
        EtapeDeRouteJpa etape = avec(avec(avec(new EtapeDeRouteJpa(), "version", UN), "intervenant", "inf.roy"),
                "rang", 2);
        RetourDeRouteJpa retour = avec(avec(new RetourDeRouteJpa(), "version", UN), "intervenant", "inf.roy");
        InterventionNonAffecteeJpa laissee = avec(avec(new InterventionNonAffecteeJpa(), "version", UN),
                "occurrence", DEUX);

        assertThat(etape.getId()).isEqualTo(new EtapeDeRouteJpa.Cle(UN, "inf.roy", 2));
        assertThat(retour.getId()).isEqualTo(new RetourDeRouteJpa.Cle(UN, "inf.roy"));
        assertThat(laissee.getId()).isEqualTo(new InterventionNonAffecteeJpa.Cle(UN, DEUX));
    }

    @Test
    @DisplayName("les clés des routes valent par leur version et leur intervenant, ou leur occurrence, et leur rang")
    void clesDesRoutes() {
        assertThat(new EtapeDeRouteJpa.Cle(UN, "inf.roy", 1)).isEqualTo(new EtapeDeRouteJpa.Cle(UN, "inf.roy", 1))
                .hasSameHashCodeAs(new EtapeDeRouteJpa.Cle(UN, "inf.roy", 1))
                .isNotEqualTo(new EtapeDeRouteJpa.Cle(DEUX, "inf.roy", 1))
                .isNotEqualTo(new EtapeDeRouteJpa.Cle(UN, "aux.cote", 1))
                .isNotEqualTo(new EtapeDeRouteJpa.Cle(UN, "inf.roy", 2))
                .isNotEqualTo(new EtapeDeRouteJpa.Cle()).isNotEqualTo(UN);
        assertThat(new RetourDeRouteJpa.Cle(UN, "inf.roy")).isEqualTo(new RetourDeRouteJpa.Cle(UN, "inf.roy"))
                .hasSameHashCodeAs(new RetourDeRouteJpa.Cle(UN, "inf.roy"))
                .isNotEqualTo(new RetourDeRouteJpa.Cle(DEUX, "inf.roy"))
                .isNotEqualTo(new RetourDeRouteJpa.Cle(UN, "aux.cote"))
                .isNotEqualTo(new RetourDeRouteJpa.Cle()).isNotEqualTo(UN);
        assertThat(new TraceReconstitueeJpa.Cle(UN, "inf.roy")).isEqualTo(new TraceReconstitueeJpa.Cle(UN, "inf.roy"))
                .hasSameHashCodeAs(new TraceReconstitueeJpa.Cle(UN, "inf.roy"))
                .isNotEqualTo(new TraceReconstitueeJpa.Cle(DEUX, "inf.roy"))
                .isNotEqualTo(new TraceReconstitueeJpa.Cle(UN, "aux.cote"))
                .isNotEqualTo(new TraceReconstitueeJpa.Cle()).isNotEqualTo(UN);
        assertThat(new InterventionNonAffecteeJpa.Cle(UN, DEUX)).isEqualTo(new InterventionNonAffecteeJpa.Cle(UN, DEUX))
                .hasSameHashCodeAs(new InterventionNonAffecteeJpa.Cle(UN, DEUX))
                .isNotEqualTo(new InterventionNonAffecteeJpa.Cle(DEUX, DEUX))
                .isNotEqualTo(new InterventionNonAffecteeJpa.Cle(UN, UN))
                .isNotEqualTo(new InterventionNonAffecteeJpa.Cle()).isNotEqualTo(UN);
    }

    @Test
    @DisplayName("les clés du terrain valent par leur établissement et leurs autres composantes")
    void clesDuTerrain() {
        assertThat(new LieuLocaliseJpa.Cle("T-H5", "rue a")).isEqualTo(new LieuLocaliseJpa.Cle("T-H5", "rue a"))
                .hasSameHashCodeAs(new LieuLocaliseJpa.Cle("T-H5", "rue a"))
                .isNotEqualTo(new LieuLocaliseJpa.Cle("T-H6", "rue a"))
                .isNotEqualTo(new LieuLocaliseJpa.Cle("T-H5", "rue b"))
                .isNotEqualTo(new LieuLocaliseJpa.Cle()).isNotEqualTo(UN);
        assertThat(new LienDeConsultationJpa.Cle(UN, DEUX)).isEqualTo(new LienDeConsultationJpa.Cle(UN, DEUX))
                .hasSameHashCodeAs(new LienDeConsultationJpa.Cle(UN, DEUX))
                .isNotEqualTo(new LienDeConsultationJpa.Cle(DEUX, DEUX))
                .isNotEqualTo(new LienDeConsultationJpa.Cle(UN, UN))
                .isNotEqualTo(new LienDeConsultationJpa.Cle()).isNotEqualTo(UN);
        assertThat(new PositionDeRouteExecuteeJpa.Cle("T-H5", "inf.roy", LE))
                .isEqualTo(new PositionDeRouteExecuteeJpa.Cle("T-H5", "inf.roy", LE))
                .hasSameHashCodeAs(new PositionDeRouteExecuteeJpa.Cle("T-H5", "inf.roy", LE))
                .isNotEqualTo(new PositionDeRouteExecuteeJpa.Cle("T-H6", "inf.roy", LE))
                .isNotEqualTo(new PositionDeRouteExecuteeJpa.Cle("T-H5", "aux.cote", LE))
                .isNotEqualTo(new PositionDeRouteExecuteeJpa.Cle("T-H5", "inf.roy", LE.plusSeconds(1)))
                .isNotEqualTo(new PositionDeRouteExecuteeJpa.Cle()).isNotEqualTo(UN);
        assertThat(new AnomalieReleveeJpa.Cle("T-H5", UN, "a")).isEqualTo(new AnomalieReleveeJpa.Cle("T-H5", UN, "a"))
                .hasSameHashCodeAs(new AnomalieReleveeJpa.Cle("T-H5", UN, "a"))
                .isNotEqualTo(new AnomalieReleveeJpa.Cle("T-H6", UN, "a"))
                .isNotEqualTo(new AnomalieReleveeJpa.Cle("T-H5", DEUX, "a"))
                .isNotEqualTo(new AnomalieReleveeJpa.Cle("T-H5", UN, "b"))
                .isNotEqualTo(new AnomalieReleveeJpa.Cle()).isNotEqualTo(UN);
    }

    @Test
    @DisplayName("réconciliation : une décision qui cite une saisie absente remonte le refus d'intégrité tel quel")
    void decisionSansSaisie() {
        DataIntegrityViolationException cleEtrangere =
                new DataIntegrityViolationException("clé étrangère", new SQLException("absente", "23503"));
        ReconciliationsDeTerrainRepository repository = mock(ReconciliationsDeTerrainRepository.class);
        when(repository.saveAndFlush(any())).thenThrow(cleEtrangere);
        DecisionDeReconciliation decision = new DecisionDeReconciliation(UN, new IdentifiantEtablissement("T-H5"),
                new IdentifiantUsager(DEUX), DecisionDeReconciliation.Sens.ECARTEE, Optional.empty(),
                Optional.of("Doublon"), "chef.roy", LE);

        assertThatThrownBy(() -> new DepotConflitsDeTerrainJpa(repository).decider(decision)).isSameAs(cleEtrangere);
    }
}
