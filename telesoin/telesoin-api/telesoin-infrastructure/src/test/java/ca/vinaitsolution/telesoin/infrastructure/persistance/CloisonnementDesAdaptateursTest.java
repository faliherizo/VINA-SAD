package ca.vinaitsolution.telesoin.infrastructure.persistance;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import ca.vinaitsolution.telesoin.domain.partage.ContexteAutorisation;
import ca.vinaitsolution.telesoin.domain.partage.IdentifiantEtablissement;
import ca.vinaitsolution.telesoin.domain.partage.Role;
import ca.vinaitsolution.telesoin.infrastructure.cloisonnement.AspectDuCloisonnement;
import ca.vinaitsolution.telesoin.infrastructure.cloisonnement.CloisonnementDeLaBase;
import ca.vinaitsolution.telesoin.infrastructure.cloisonnement.HorsCloisonnement;
import ca.vinaitsolution.telesoin.infrastructure.cloisonnement.MotifDeContournement;
import ca.vinaitsolution.telesoin.infrastructure.cloisonnement.PorteeDeLaBase;
import java.io.IOException;
import java.util.EnumSet;
import java.util.Set;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.aop.framework.ProxyFactory;

/**
 * Restriction des adaptateurs à l'établissement qu'on leur désigne, et contournements nommés (critère 13.9,
 * ADR-0090). Les adaptateurs d'essai vivent ici, dans un paquet d'adaptateurs, comme les vrais.
 */
@DisplayName("Portée de la base autour des adaptateurs (critère 13.9, ADR-0090)")
class CloisonnementDesAdaptateursTest {

    private static final IdentifiantEtablissement A = new IdentifiantEtablissement("ESSAI-A");

    private final CloisonnementDeLaBase cloisonnement = new CloisonnementDeLaBase(new ca.vinaitsolution.telesoin.infrastructure.cloisonnement.ContexteSessionPostgres("telesoin_application"));
    private final AspectDuCloisonnement aspect = new AspectDuCloisonnement(cloisonnement);

    /** Adaptateur d'essai : rend la portée sous laquelle il s'exécute. */
    public static class AdaptateurDEssai {
        private final CloisonnementDeLaBase cloisonnement;

        public AdaptateurDEssai(CloisonnementDeLaBase cloisonnement) {
            this.cloisonnement = cloisonnement;
        }

        public PorteeDeLaBase auNomDe(ContexteAutorisation contexte) {
            return cloisonnement.courante();
        }

        public PorteeDeLaBase pour(IdentifiantEtablissement etablissement, String autre) {
            return cloisonnement.courante();
        }

        public PorteeDeLaBase sansEtablissement(String rien) {
            return cloisonnement.courante();
        }

        public PorteeDeLaBase sansParametre() {
            return cloisonnement.courante();
        }

        @HorsCloisonnement(MotifDeContournement.ORDONNANCEUR)
        public PorteeDeLaBase planifie() {
            return cloisonnement.courante();
        }

        @HorsCloisonnement(MotifDeContournement.ORDONNANCEUR)
        public void echoue() throws IOException {
            throw new IOException("disque plein");
        }

        public PorteeDeLaBase echoueAuNomDe(IdentifiantEtablissement etablissement) throws IOException {
            throw new IOException("réseau coupé");
        }

        protected PorteeDeLaBase protegee(IdentifiantEtablissement etablissement) {
            return cloisonnement.courante();
        }

        public static PorteeDeLaBase statique(IdentifiantEtablissement etablissement) {
            return null;
        }
    }

    /** Adaptateur final : aucun mandataire ne peut l'envelopper. */
    public static final class AdaptateurFinal {
        public void pour(IdentifiantEtablissement etablissement) {
            // Rien : seule la désignation est éprouvée.
        }
    }

    private AdaptateurDEssai mandataire() {
        ProxyFactory fabrique = new ProxyFactory(new AdaptateurDEssai(cloisonnement));
        fabrique.setProxyTargetClass(true);
        fabrique.addAdvisor(aspect);
        return (AdaptateurDEssai) fabrique.getProxy();
    }

    private static ContexteAutorisation contexte(Role role) {
        return new ContexteAutorisation("essai", A, Set.of(), EnumSet.of(role));
    }

    @Test
    @DisplayName("le contexte ou l'établissement en premier paramètre restreint l'adaptateur")
    void restriction() {
        AdaptateurDEssai adaptateur = mandataire();

        assertThat(adaptateur.auNomDe(contexte(Role.ROLE_TS_INTERVENANT)))
                .isEqualTo(new PorteeDeLaBase.UnEtablissement(A));
        assertThat(adaptateur.pour(A, "x")).isEqualTo(new PorteeDeLaBase.UnEtablissement(A));
        assertThat(adaptateur.pour(null, "x")).isEqualTo(new PorteeDeLaBase.Aucune());
        assertThat(adaptateur.auNomDe(null)).isEqualTo(new PorteeDeLaBase.Aucune());
    }

    @Test
    @DisplayName("le contexte de la super-administration ne restreint rien")
    void superAdministration() {
        assertThat(mandataire().auNomDe(contexte(Role.ROLE_TS_SUPER_ADMIN))).isEqualTo(new PorteeDeLaBase.Aucune());
    }

    @Test
    @DisplayName("une méthode annotée travaille hors cloisonnement, pour son motif")
    void contournement() {
        assertThat(mandataire().planifie())
                .isEqualTo(new PorteeDeLaBase.HorsCloisonnement(MotifDeContournement.ORDONNANCEUR));
    }

    @Test
    @DisplayName("une exception vérifiée traverse l'enveloppe telle quelle")
    void exceptions() {
        AdaptateurDEssai adaptateur = mandataire();

        assertThatThrownBy(adaptateur::echoue).isInstanceOf(IOException.class).hasMessage("disque plein");
        assertThatThrownBy(() -> adaptateur.echoueAuNomDe(A)).isInstanceOf(IOException.class)
                .hasMessage("réseau coupé");
    }

    @Test
    @DisplayName("désignation : méthodes publiques d'adaptateurs, jamais contrôleurs, plateforme ni classes finales")
    void designation() throws NoSuchMethodException {
        Class<AdaptateurDEssai> classe = AdaptateurDEssai.class;

        assertThat(aspect.matches(classe.getMethod("auNomDe", ContexteAutorisation.class), classe)).isTrue();
        assertThat(aspect.matches(classe.getMethod("pour", IdentifiantEtablissement.class, String.class), classe))
                .isTrue();
        assertThat(aspect.matches(classe.getMethod("planifie"), classe)).isTrue();
        assertThat(aspect.matches(classe.getMethod("sansEtablissement", String.class), classe)).isFalse();
        assertThat(aspect.matches(classe.getMethod("sansParametre"), classe)).isFalse();
        assertThat(aspect.matches(classe.getDeclaredMethod("protegee", IdentifiantEtablissement.class), classe))
                .isFalse();
        assertThat(aspect.matches(classe.getMethod("statique", IdentifiantEtablissement.class), classe)).isFalse();
        assertThat(aspect.getClassFilter().matches(AdaptateurFinal.class)).isFalse();
        assertThat(aspect.getClassFilter().matches(classe)).isTrue();
        assertThat(aspect.matches(classe.getMethod("pour", IdentifiantEtablissement.class, String.class),
                String.class)).as("hors application et infrastructure").isFalse();
        assertThat(aspect.matches(classe.getMethod("pour", IdentifiantEtablissement.class, String.class),
                ca.vinaitsolution.telesoin.infrastructure.web.SessionController.class)).as("contrôleur").isFalse();
        assertThat(aspect.matches(classe.getMethod("pour", IdentifiantEtablissement.class, String.class),
                ca.vinaitsolution.telesoin.application.plateforme.MoteursDIa.class)).as("plateforme").isFalse();
        assertThat(aspect.matches(classe.getMethod("pour", IdentifiantEtablissement.class, String.class),
                CloisonnementDeLaBase.class)).as("le cloisonnement lui-même").isFalse();
        assertThat(aspect.matches(classe.getMethod("pour", IdentifiantEtablissement.class, String.class),
                ca.vinaitsolution.telesoin.application.journal.PeriodeDuJournal.class)).as("application").isTrue();
    }
}
