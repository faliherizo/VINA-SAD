package ca.vinaitsolution.telesoin.domain.usager;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatCode;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import ca.vinaitsolution.telesoin.domain.partage.IdentifiantEtablissement;
import ca.vinaitsolution.telesoin.domain.partage.NumeroAssuranceMaladie;
import ca.vinaitsolution.telesoin.domain.partage.RegleMetierViolee;
import java.time.Instant;
import java.time.LocalDate;
import java.util.Optional;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;

/**
 * Fiche d'usager et rapprochement avec le dossier clinique.
 *
 * <p>Deux invariants portent tout le reste :
 *
 * <ul>
 *   <li><strong>l'identité de rapprochement est le numéro d'assurance maladie</strong>, non le nom.
 *       C'est ce qui permet à un import relancé de retrouver la même personne au lieu de créer une
 *       seconde fiche — défaut qu'on ne découvre qu'au moment d'analyser, quand les mesures d'une
 *       même personne se sont réparties entre deux dossiers ;</li>
 *   <li><strong>l'identifiant technique ne change jamais.</strong> C'est lui que référencent les
 *       mesures, les alertes et les consentements ; le corriger scinderait l'historique clinique en
 *       deux sans que rien ne le signale.</li>
 * </ul>
 */
@DisplayName("Registre des usagers")
class RegistreDesUsagersTest {

    private static final IdentifiantEtablissement SQ_CN = new IdentifiantEtablissement("SQ-CN");
    private static final Instant MAINTENANT = Instant.parse("2026-08-18T12:00:00Z");
    private static final NumeroAssuranceMaladie NAM = new NumeroAssuranceMaladie("TREL48031212");

    private static Usager.Identite identite() {
        return new Usager.Identite(NAM, "Tremblay", "Louise", LocalDate.of(1948, 3, 12),
                "418-555-0148", null);
    }

    private static Usager usager() {
        return Usager.inscrire(SQ_CN, identite(), SourceUsager.SAISIE_MANUELLE, MAINTENANT,
                "agent.inscription");
    }

    @Nested
    @DisplayName("Fiche")
    class Fiche {

        @Test
        @DisplayName("porte son identité, sa source et son auteur")
        void inscription() {
            Usager usager = usager();

            assertThat(usager.nam()).isEqualTo(NAM);
            assertThat(usager.nomAffichage()).isEqualTo("Tremblay, Louise");
            assertThat(usager.source()).isEqualTo(SourceUsager.SAISIE_MANUELLE);
            assertThat(usager.creePar()).isEqualTo("agent.inscription");
            assertThat(usager.telephone()).contains("418-555-0148");
            assertThat(usager.courriel()).isEmpty();
        }

        @Test
        @DisplayName("conserve son identifiant technique quand l'identité est corrigée")
        void identifiantStable() {
            Usager usager = usager();
            var identifiantInitial = usager.identifiant();

            usager.decrire(new Usager.Identite(NAM, "Tremblay-Côté", "Louise",
                            LocalDate.of(1948, 3, 12), "418-555-9999", "l.tremblay@example.test"),
                    SourceUsager.DOSSIER_CLINIQUE, MAINTENANT.plusSeconds(3600));

            // Un mariage, une correction d'orthographe : le nom change, jamais le lien avec les
            // mesures déjà reçues.
            assertThat(usager.identifiant()).isEqualTo(identifiantInitial);
            assertThat(usager.nom()).isEqualTo("Tremblay-Côté");
            assertThat(usager.source()).isEqualTo(SourceUsager.DOSSIER_CLINIQUE);
            assertThat(usager.modifieA()).contains(MAINTENANT.plusSeconds(3600));
        }

        @Test
        @DisplayName("exige un numéro d'assurance maladie")
        void namObligatoire() {
            assertThatThrownBy(() -> Usager.inscrire(SQ_CN,
                    new Usager.Identite(null, "Tremblay", "Louise", LocalDate.of(1948, 3, 12),
                            null, null),
                    SourceUsager.SAISIE_MANUELLE, MAINTENANT, "agent"))
                    .isInstanceOf(RegleMetierViolee.class)
                    .hasMessageContaining("rapprocher");
        }

        @Test
        @DisplayName("exige un nom, un prénom et une date de naissance")
        void champsObligatoires() {
            assertThatThrownBy(() -> Usager.inscrire(SQ_CN,
                    new Usager.Identite(NAM, "  ", "Louise", LocalDate.of(1948, 3, 12), null, null),
                    SourceUsager.SAISIE_MANUELLE, MAINTENANT, "agent"))
                    .isInstanceOf(RegleMetierViolee.class);

            assertThatThrownBy(() -> Usager.inscrire(SQ_CN,
                    new Usager.Identite(NAM, "Tremblay", null, LocalDate.of(1948, 3, 12), null, null),
                    SourceUsager.SAISIE_MANUELLE, MAINTENANT, "agent"))
                    .isInstanceOf(RegleMetierViolee.class);

            assertThatThrownBy(() -> Usager.inscrire(SQ_CN,
                    new Usager.Identite(NAM, "Tremblay", "Louise", null, null, null),
                    SourceUsager.SAISIE_MANUELLE, MAINTENANT, "agent"))
                    .isInstanceOf(RegleMetierViolee.class)
                    .hasMessageContaining("naissance");
        }

        @Test
        @DisplayName("exige un auteur : une fiche apparue seule ne se corrige pas")
        void auteurObligatoire() {
            assertThatThrownBy(() -> Usager.inscrire(SQ_CN, identite(),
                    SourceUsager.SAISIE_MANUELLE, MAINTENANT, "  "))
                    .isInstanceOf(RegleMetierViolee.class)
                    .hasMessageContaining("imputable");
        }

        @Test
        @DisplayName("chaque source porte un libellé lisible")
        void libellesDeSource() {
            for (SourceUsager source : SourceUsager.values()) {
                assertThat(source.libelle()).isNotBlank();
            }
        }
    }

    @Nested
    @DisplayName("Rapprochement avec le dossier clinique")
    class Rapprochement {

        @Test
        @DisplayName("aucune fiche locale : la personne sera créée")
        void nouveau() {
            RapprochementUsager rapprochement =
                    RapprochementUsager.comparer(identite(), Optional.empty());

            assertThat(rapprochement.issue()).isEqualTo(RapprochementUsager.Issue.NOUVEAU);
            assertThat(rapprochement.demandeUnArbitrage()).isFalse();
            assertThat(rapprochement.nam()).isEqualTo(NAM.valeur());
        }

        @Test
        @DisplayName("fiche identique : rien à arbitrer, et le dire évite un doublon « pour être sûr »")
        void identique() {
            RapprochementUsager rapprochement =
                    RapprochementUsager.comparer(identite(), Optional.of(usager()));

            assertThat(rapprochement.issue()).isEqualTo(RapprochementUsager.Issue.IDENTIQUE);
            assertThat(rapprochement.ecarts()).noneMatch(RapprochementUsager.Ecart::differe);
        }

        @Test
        @DisplayName("écart sur un champ : l'arbitrage est demandé, champ par champ")
        void divergent() {
            Usager local = usager();
            local.decrire(new Usager.Identite(NAM, "Tremblay", "Louise", LocalDate.of(1948, 3, 12),
                    "418-555-0000", null), SourceUsager.SAISIE_MANUELLE, MAINTENANT);

            RapprochementUsager rapprochement =
                    RapprochementUsager.comparer(identite(), Optional.of(local));

            // L'équipe a pu corriger un téléphone que le dossier n'a pas encore : l'écrasement le
            // perdrait sans trace, d'où l'arbitrage.
            assertThat(rapprochement.issue()).isEqualTo(RapprochementUsager.Issue.DIVERGENT);
            assertThat(rapprochement.demandeUnArbitrage()).isTrue();
            assertThat(rapprochement.ecarts())
                    .filteredOn(RapprochementUsager.Ecart::differe)
                    .singleElement()
                    .satisfies(ecart -> {
                        assertThat(ecart.champ()).isEqualTo("telephone");
                        assertThat(ecart.dossierClinique()).isEqualTo("418-555-0148");
                        assertThat(ecart.local()).isEqualTo("418-555-0000");
                    });
        }

        @Test
        @DisplayName("une différence de casse ou d'espaces n'est pas un écart")
        void normalisation() {
            Usager local = usager();
            local.decrire(new Usager.Identite(NAM, "  TREMBLAY ", "louise",
                    LocalDate.of(1948, 3, 12), "418-555-0148", null),
                    SourceUsager.SAISIE_MANUELLE, MAINTENANT);

            // Sans normalisation, l'équipe arbitrerait des différences qui n'en sont pas — jusqu'à
            // cesser de lire l'écran.
            assertThat(RapprochementUsager.comparer(identite(), Optional.of(local)).issue())
                    .isEqualTo(RapprochementUsager.Issue.IDENTIQUE);
        }

        @Test
        @DisplayName("chaque issue porte un libellé lisible")
        void libellesDIssue() {
            for (RapprochementUsager.Issue issue : RapprochementUsager.Issue.values()) {
                assertThat(issue.libelle()).isNotBlank();
            }
        }

        @Test
        @DisplayName("chaque écart porte le libellé du champ, non son nom technique")
        void libellesDesChamps() {
            RapprochementUsager rapprochement =
                    RapprochementUsager.comparer(identite(), Optional.empty());

            assertThatCode(() -> rapprochement.ecarts().forEach(ecart ->
                    assertThat(ecart.libelle()).isNotBlank().doesNotContain("_")))
                    .doesNotThrowAnyException();
        }
    }
}
