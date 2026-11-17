package ca.vinaitsolution.telesoin.infrastructure.assistance;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import ca.vinaitsolution.telesoin.domain.assistance.SectionDAide;
import ca.vinaitsolution.telesoin.domain.partage.Role;
import com.fasterxml.jackson.databind.ObjectMapper;
import java.util.List;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

/**
 * Mode d'emploi lu depuis la ressource — la source unique.
 *
 * <p>Ce que ces essais protègent n'est pas la lecture d'un fichier : c'est qu'il n'y ait
 * <strong>qu'un</strong> mode d'emploi. Il vivait dans le composant qui l'affiche ; un guide
 * automatisé qui aurait eu sa propre copie aurait fini par affirmer des choses que l'écran ne dit
 * plus, et rien n'aurait signalé la divergence.
 */
class DepotAideRessourceTest {

    private final List<SectionDAide> sections =
            new DepotAideRessource(new ObjectMapper()).sections();

    @Test
    @DisplayName("charge les guides et les questions courantes du corpus livré")
    void charge_le_corpus() {
        assertThat(sections).isNotEmpty();
        assertThat(sections).allSatisfy(section -> {
            assertThat(section.titre()).isNotBlank();
            assertThat(section.contenu()).isNotBlank();
        });
    }

    @Test
    @DisplayName("réunit les étapes d'un guide en une seule section")
    void regroupe_les_etapes_d_un_guide() {
        /*
         * Une section par guide, non une par étape. Découper à l'étape produirait des fragments qui
         * ne se comprennent pas seuls — « Ouvrir son épisode de suivi » ne veut rien dire sans ce
         * qui précède — et un guide automatisé citerait alors une étape sans son contexte, ce qui
         * est la manière la plus discrète de faire dire au mode d'emploi le contraire.
         */
        SectionDAide inscription = sections.stream()
                .filter(section -> section.titre().equals("Inscrire une personne au suivi"))
                .findFirst()
                .orElseThrow();

        assertThat(inscription.contenu().lines()).hasSizeGreaterThan(1);
        assertThat(inscription.roles()).containsExactly(Role.ROLE_TS_INSCRIPTION);
    }

    @Test
    @DisplayName("les questions courantes ne portent aucun rôle : elles valent pour tous")
    void les_questions_courantes_valent_pour_tous() {
        assertThat(sections)
                .filteredOn(section -> section.roles().isEmpty())
                .isNotEmpty()
                .allSatisfy(section -> assertThat(section.concerne(Role.ROLE_TS_PARC)).isTrue());
    }

    @Test
    @DisplayName("chaque métier de la plateforme trouve au moins une section")
    void couvre_les_metiers_de_la_plateforme() {
        // Un métier sans mode d'emploi ouvre un écran vide — et c'est celui qui arrive qui en a le
        // plus besoin.
        for (Role role : List.of(Role.ROLE_TS_INTERVENANT, Role.ROLE_TS_PILOTAGE,
                Role.ROLE_TS_PARC, Role.ROLE_TS_INSCRIPTION, Role.ROLE_TS_ADMINISTRATION,
                Role.ROLE_TS_USAGER)) {
            assertThat(sections)
                    .filteredOn(section -> !section.roles().isEmpty() && section.concerne(role))
                    .withFailMessage("aucune section pour %s", role)
                    .isNotEmpty();
        }
    }

    @Test
    @DisplayName("le corpus ne se laisse pas modifier par un appelant")
    void expose_une_liste_immuable() {
        // Un mode d'emploi modifiable après chargement laisserait un appelant y ajouter une
        // section — donc faire citer au guide une source que personne n'a écrite.
        assertThatThrownBy(() -> sections.add(
                new SectionDAide("Section ajoutée", "Personne", List.of(), "texte")))
                .isInstanceOf(UnsupportedOperationException.class);
    }

    @Test
    @DisplayName("rend la même liste d'une lecture à l'autre")
    void ne_relit_pas_le_fichier_a_chaque_appel() {
        DepotAideRessource depot = new DepotAideRessource(new ObjectMapper());

        assertThat(depot.sections()).isSameAs(depot.sections());
    }
}
