package ca.vinaitsolution.telesoin.infrastructure.persistance;

import static org.assertj.core.api.Assertions.assertThat;

import ca.vinaitsolution.telesoin.domain.travaux.NatureDeLAvis;
import java.lang.reflect.Field;
import java.util.List;
import java.util.UUID;
import java.util.function.Supplier;
import org.hibernate.annotations.Immutable;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.data.domain.Persistable;

/**
 * Entités du lot h-1 (US-609-h-1, ADR-0229) : l'identifiant que Spring Data voit est celui de la colonne
 * {@code identifiant}; une clé composite vaut par ses composantes; les vues étroites des plans ne s'écrivent jamais.
 * Les factories et la relecture, elles, sont éprouvées par les suites de contrat sur les deux SGBD.
 */
@DisplayName("Entités JPA des demandes, services rendus et médication : identifiant, clés composites, vues")
class EntitesDesDemandesEtDuSuiviJpaTest {

    private static final List<Supplier<? extends Persistable<UUID>>> A_IDENTIFIANT = List.of(
            AdministrationDeMedicamentJpa::new, ObservationDeLaMedicationJpa::new, CommentaireDOrientationJpa::new,
            DecisionSurCorrectionJpa::new, DemandeDeServiceJpa::new, EvenementDeDemandeJpa::new,
            OrientationDeDemandeJpa::new, PreuveDeConfirmationJpa::new, TacheDuServiceRenduJpa::new);

    private static Field colonneIdentifiant(Class<?> type) throws NoSuchFieldException {
        try {
            return type.getDeclaredField("identifiant");
        } catch (NoSuchFieldException absent) {
            return type.getDeclaredField("versionId");
        }
    }

    @Test
    @DisplayName("chaque entité à identifiant attribué rend, comme identifiant, la valeur de sa clé primaire")
    void identifiantDeLaClePrimaire() throws ReflectiveOperationException {
        for (Supplier<? extends Persistable<UUID>> neuve : A_IDENTIFIANT) {
            Persistable<UUID> ligne = neuve.get();
            UUID identifiant = UUID.randomUUID();
            Field cle = colonneIdentifiant(ligne.getClass());
            cle.setAccessible(true);
            cle.set(ligne, identifiant);

            assertThat(ligne.getId()).as(ligne.getClass().getSimpleName()).isEqualTo(identifiant);
        }
    }

    @Test
    @DisplayName("la clé d'un avis de travaux vaut par sa fenêtre, sa nature et son rang")
    void cleDUnAvis() {
        UUID fenetre = UUID.randomUUID();
        NatureDeLAvis[] natures = NatureDeLAvis.values();
        AvisDeTravauxJpa.Cle cle = new AvisDeTravauxJpa.Cle(fenetre, natures[0], 1);

        assertThat(cle).isEqualTo(new AvisDeTravauxJpa.Cle(fenetre, natures[0], 1))
                .hasSameHashCodeAs(new AvisDeTravauxJpa.Cle(fenetre, natures[0], 1))
                .isNotEqualTo(new AvisDeTravauxJpa.Cle(UUID.randomUUID(), natures[0], 1))
                .isNotEqualTo(new AvisDeTravauxJpa.Cle(fenetre, natures[natures.length - 1], 1))
                .isNotEqualTo(new AvisDeTravauxJpa.Cle(fenetre, natures[0], 2))
                .isNotEqualTo(new AvisDeTravauxJpa.Cle())
                .isNotEqualTo(fenetre);
        assertThat(new AvisDeTravauxJpa().getId()).isEqualTo(new AvisDeTravauxJpa.Cle(null, null, 0));
    }

    @Test
    @DisplayName("la clé de la portée d'une fenêtre vaut par sa fenêtre et son établissement")
    void cleDUnePortee() {
        UUID fenetre = UUID.randomUUID();
        PorteeDeFenetreDeTravauxJpa.Cle cle = new PorteeDeFenetreDeTravauxJpa.Cle(fenetre, "A");

        assertThat(cle).isEqualTo(new PorteeDeFenetreDeTravauxJpa.Cle(fenetre, "A"))
                .hasSameHashCodeAs(new PorteeDeFenetreDeTravauxJpa.Cle(fenetre, "A"))
                .isNotEqualTo(new PorteeDeFenetreDeTravauxJpa.Cle(UUID.randomUUID(), "A"))
                .isNotEqualTo(new PorteeDeFenetreDeTravauxJpa.Cle(fenetre, "B"))
                .isNotEqualTo(new PorteeDeFenetreDeTravauxJpa.Cle())
                .isNotEqualTo("A");
        assertThat(new PorteeDeFenetreDeTravauxJpa().getId()).isEqualTo(new PorteeDeFenetreDeTravauxJpa.Cle());
    }

    @Test
    @DisplayName("les plans ne sont vus que par deux vues étroites, immuables, que Hibernate instancie vides")
    void vuesEtroitesDesPlans() {
        assertThat(new PlanDInterventionCiteJpa()).isNotInstanceOf(Persistable.class);
        assertThat(new EntreeEnVigueurDePlanJpa()).isNotInstanceOf(Persistable.class);
        assertThat(PlanDInterventionCiteJpa.class.isAnnotationPresent(Immutable.class)).isTrue();
        assertThat(EntreeEnVigueurDePlanJpa.class.isAnnotationPresent(Immutable.class)).isTrue();
    }
}
