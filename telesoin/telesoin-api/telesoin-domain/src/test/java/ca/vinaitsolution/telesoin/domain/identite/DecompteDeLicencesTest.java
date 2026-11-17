package ca.vinaitsolution.telesoin.domain.identite;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import ca.vinaitsolution.telesoin.domain.partage.IdentifiantEtablissement;
import ca.vinaitsolution.telesoin.domain.partage.RegleMetierViolee;
import ca.vinaitsolution.telesoin.domain.partage.Role;
import java.time.Duration;
import java.time.Instant;
import java.util.List;
import java.util.Set;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

/**
 * Décompte des licences d'intervenants — section 12 de l'avis.
 *
 * <p>Le chiffre paraît anodin ; il ne l'est pas. Il décide de ce qu'un établissement paie, et les
 * trois façons de le fausser se ressemblent toutes : compter un usager comme un intervenant,
 * compter un compte désactivé comme un poste ouvert, compter un poste ouvert comme occupé.
 */
@DisplayName("Décompte des licences d'intervenants")
class DecompteDeLicencesTest {

    private static final IdentifiantEtablissement CIUSSS = new IdentifiantEtablissement("SQ-CN");
    private static final Instant MAINTENANT = Instant.parse("2026-08-24T12:00:00Z");
    private static final Duration TRENTE_JOURS = Duration.ofDays(30);

    private static CompteUtilisateur compte(String identifiant, Set<Role> roles, boolean actif,
                                            Instant derniereConnexion) {
        return CompteUtilisateur.reconstituer(identifiant, identifiant, CIUSSS, "Personne " + identifiant,
                roles, MAINTENANT.minus(Duration.ofDays(400)),
                new CompteUtilisateur.EtatPersiste("empreinte", actif, 0, null, derniereConnexion,
                        false));
    }

    @Test
    @DisplayName("un usager et son proche n'occupent aucune licence")
    void usagersEtProchesExclus() {
        /*
         * C'est l'erreur qui coûterait le plus cher : quatre cents usagers suivis feraient quatre
         * cents licences facturées, alors qu'aucun d'eux n'est un intervenant. La règle vit sur le
         * rôle, non dans une requête, précisément pour qu'elle se lise.
         */
        DecompteDeLicences decompte = DecompteDeLicences.etablir(List.of(
                compte("usager", Set.of(Role.ROLE_TS_USAGER), true, MAINTENANT),
                compte("proche", Set.of(Role.ROLE_TS_PROCHE), true, MAINTENANT),
                compte("exploitant", Set.of(Role.ROLE_TS_SUPER_ADMIN), true, MAINTENANT),
                compte("infirmiere", Set.of(Role.ROLE_TS_INTERVENANT), true, MAINTENANT)),
                MAINTENANT, TRENTE_JOURS);

        assertThat(decompte.postesOuverts()).isEqualTo(1);
        assertThat(decompte.postesOccupes()).isEqualTo(1);
        assertThat(decompte.postesSuspendus()).isZero();
    }

    @Test
    @DisplayName("un compte désactivé est suspendu, jamais ouvert")
    void comptesDesactives() {
        // Un poste suspendu compté parmi les ouverts serait facturé sans pouvoir servir, et la
        // différence n'apparaîtrait nulle part. Le séparer est ce qui rend l'écart visible.
        DecompteDeLicences decompte = DecompteDeLicences.etablir(List.of(
                compte("partie", Set.of(Role.ROLE_TS_INTERVENANT), false, MAINTENANT),
                compte("presente", Set.of(Role.ROLE_TS_PILOTAGE), true, MAINTENANT)),
                MAINTENANT, TRENTE_JOURS);

        assertThat(decompte.postesOuverts()).isEqualTo(1);
        assertThat(decompte.postesSuspendus()).isEqualTo(1);
        assertThat(decompte.postesOccupes()).isEqualTo(1);
    }

    @Test
    @DisplayName("l'occupation se mesure à la dernière connexion, bornes comprises")
    void occupationSelonLaDerniereConnexion() {
        Instant seuil = MAINTENANT.minus(TRENTE_JOURS);

        DecompteDeLicences decompte = DecompteDeLicences.etablir(List.of(
                compte("jamais-connecte", Set.of(Role.ROLE_TS_PARC), true, null),
                compte("trop-ancien", Set.of(Role.ROLE_TS_PARC), true, seuil.minusSeconds(1)),
                compte("juste-au-seuil", Set.of(Role.ROLE_TS_PARC), true, seuil),
                compte("recent", Set.of(Role.ROLE_TS_PARC), true, MAINTENANT)),
                MAINTENANT, TRENTE_JOURS);

        assertThat(decompte.postesOuverts()).isEqualTo(4);
        assertThat(decompte.postesOccupes())
                .as("l'instant du seuil est dedans : une fenêtre de trente jours en couvre trente")
                .isEqualTo(2);
        assertThat(decompte.postesInutilises()).isEqualTo(2);
    }

    @Test
    @DisplayName("un compte à plusieurs rôles n'occupe qu'une licence")
    void unSeulPosteParPersonne() {
        DecompteDeLicences decompte = DecompteDeLicences.etablir(List.of(
                compte("polyvalente", Set.of(Role.ROLE_TS_INTERVENANT, Role.ROLE_TS_INSCRIPTION,
                        Role.ROLE_TS_PARC), true, MAINTENANT)),
                MAINTENANT, TRENTE_JOURS);

        assertThat(decompte.postesOuverts()).isEqualTo(1);
    }

    @Test
    @DisplayName("un registre vide donne un décompte nul, non une erreur")
    void registreVide() {
        DecompteDeLicences decompte = DecompteDeLicences.etablir(List.of(), MAINTENANT, TRENTE_JOURS);

        assertThat(decompte.postesOuverts()).isZero();
        assertThat(decompte.postesInutilises()).isZero();
        assertThat(decompte.joursDeReference()).isEqualTo(30);
    }

    @Test
    @DisplayName("la règle voyage avec le chiffre")
    void definitionRendue() {
        // Un indicateur sans sa règle ne s'interprète pas : « douze licences » ne dit rien tant
        // qu'on ignore si l'usager en occupe une.
        assertThat(DecompteDeLicences.etablir(List.of(), MAINTENANT, TRENTE_JOURS).definitionRetenue())
                .contains("30 derniers jours")
                .contains("Les usagers et leurs proches n'occupent pas de licence");
    }

    @Test
    @DisplayName("les arguments manquants sont refusés, un par un")
    void argumentsManquants() {
        assertThatThrownBy(() -> DecompteDeLicences.etablir(null, MAINTENANT, TRENTE_JOURS))
                .isInstanceOf(RegleMetierViolee.class);
        assertThatThrownBy(() -> DecompteDeLicences.etablir(List.of(), null, TRENTE_JOURS))
                .isInstanceOf(RegleMetierViolee.class);
        assertThatThrownBy(() -> DecompteDeLicences.etablir(List.of(), MAINTENANT, null))
                .isInstanceOf(RegleMetierViolee.class);
    }

    @Test
    @DisplayName("une période plus courte qu'une journée est refusée, plutôt qu'arrondie à zéro")
    void periodeTropCourte() {
        assertThatThrownBy(
                () -> DecompteDeLicences.etablir(List.of(), MAINTENANT, Duration.ofHours(12)))
                .isInstanceOf(RegleMetierViolee.class)
                .hasMessageContaining("au moins une journée");
    }

    @Test
    @DisplayName("un décompte incohérent est refusé à la construction")
    void decompteIncoherent() {
        /*
         * Ces états ne peuvent pas sortir de « etablir ». Le contrôle est de la défense en
         * profondeur : le type est public, et une valeur reconstituée ailleurs — depuis un cache,
         * une file, une réponse d'un autre service — n'aurait traversé aucune de ces règles.
         */
        assertThatThrownBy(() -> new DecompteDeLicences(-1, 0, 0, 30))
                .isInstanceOf(RegleMetierViolee.class)
                .hasMessageContaining("négatif");
        assertThatThrownBy(() -> new DecompteDeLicences(0, -1, 0, 30))
                .isInstanceOf(RegleMetierViolee.class);
        assertThatThrownBy(() -> new DecompteDeLicences(0, 0, -1, 30))
                .isInstanceOf(RegleMetierViolee.class);
        assertThatThrownBy(() -> new DecompteDeLicences(2, 3, 0, 30))
                .isInstanceOf(RegleMetierViolee.class)
                .hasMessageContaining("nécessairement un poste ouvert");
        assertThatThrownBy(() -> new DecompteDeLicences(1, 1, 0, 0))
                .isInstanceOf(RegleMetierViolee.class)
                .hasMessageContaining("au moins un jour");
    }
}
