package ca.vinaitsolution.telesoin.domain.tenant;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import ca.vinaitsolution.telesoin.domain.partage.IdentifiantEtablissement;
import ca.vinaitsolution.telesoin.domain.partage.RegleMetierViolee;
import java.util.ArrayList;
import java.util.List;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.NullAndEmptySource;
import org.junit.jupiter.params.provider.ValueSource;

/** US-548 (DYN-SA-01, ADR-0148) — les contacts de l'organisme pour un établissement. */
class ContactsDeLEtablissementTest {

    private static final IdentifiantEtablissement GASPESIE = new IdentifiantEtablissement("SQ-GIM");

    private static ContactDEtablissement contact(String fonction, String courriel) {
        return new ContactDEtablissement(fonction, "Line Arsenault", courriel, null);
    }

    private static String cle(Throwable refus) {
        return ((RegleMetierViolee) refus).motif().orElseThrow().cle();
    }

    @Nested
    @DisplayName("Un contact")
    class UnContact {

        @Test
        @DisplayName("se nettoie de ses espaces; un téléphone blanc devient absent")
        void nettoye() {
            ContactDEtablissement contact = new ContactDEtablissement("  Responsable du contrat ", " Line Arsenault ",
                    " line.arsenault@sante.quebec ", "   ");
            assertThat(contact.fonction()).isEqualTo("Responsable du contrat");
            assertThat(contact.nom()).isEqualTo("Line Arsenault");
            assertThat(contact.courriel()).isEqualTo("line.arsenault@sante.quebec");
            assertThat(contact.telephone()).isNull();
        }

        @Test
        @DisplayName("garde un téléphone bien formé")
        void telephone() {
            assertThat(new ContactDEtablissement("Sécurité", "Paul Roy", "p.roy@sante.quebec", " +1 (418) 555-0100 ")
                    .telephone()).isEqualTo("+1 (418) 555-0100");
        }

        @ParameterizedTest
        @NullAndEmptySource
        @ValueSource(strings = {"   "})
        @DisplayName("porte une fonction")
        void fonction(String fonction) {
            assertThatThrownBy(() -> new ContactDEtablissement(fonction, "Paul Roy", "p.roy@sante.quebec", null))
                    .satisfies(refus -> assertThat(cle(refus)).isEqualTo("refus.domaine.tenant.contact-fonction"));
        }

        @Test
        @DisplayName("porte une fonction de 80 caractères au plus")
        void fonctionTropLongue() {
            assertThat(new ContactDEtablissement("f".repeat(80), "Paul Roy", "p.roy@sante.quebec", null).fonction())
                    .hasSize(80);
            assertThatThrownBy(() -> new ContactDEtablissement("f".repeat(81), "Paul Roy", "p.roy@sante.quebec", null))
                    .satisfies(refus -> assertThat(cle(refus)).isEqualTo("refus.domaine.tenant.contact-fonction"));
        }

        @ParameterizedTest
        @NullAndEmptySource
        @ValueSource(strings = {"  "})
        @DisplayName("porte un nom")
        void nomAbsent(String nom) {
            assertThatThrownBy(() -> new ContactDEtablissement("Sécurité", nom, "p.roy@sante.quebec", null))
                    .satisfies(refus -> assertThat(cle(refus)).isEqualTo("refus.domaine.tenant.contact-nom"));
        }

        @Test
        @DisplayName("porte un nom de 120 caractères au plus")
        void nomTropLong() {
            assertThatThrownBy(() -> new ContactDEtablissement("Sécurité", "n".repeat(121), "p.roy@sante.quebec", null))
                    .satisfies(refus -> assertThat(cle(refus)).isEqualTo("refus.domaine.tenant.contact-nom"));
        }

        @ParameterizedTest
        @NullAndEmptySource
        @ValueSource(strings = {"p.roy", "p.roy@sante", "p roy@sante.quebec"})
        @DisplayName("porte un courriel valide")
        void courrielInvalide(String courriel) {
            assertThatThrownBy(() -> new ContactDEtablissement("Sécurité", "Paul Roy", courriel, null))
                    .satisfies(refus -> assertThat(cle(refus)).isEqualTo("refus.domaine.tenant.contact-courriel"));
        }

        @Test
        @DisplayName("porte un courriel de 254 caractères au plus")
        void courrielTropLong() {
            String tropLong = "a".repeat(242) + "@sante.quebec";
            assertThat(tropLong).hasSize(255);
            assertThat(new ContactDEtablissement("Sécurité", "Paul Roy", tropLong.substring(1), null).courriel())
                    .hasSize(254);
            assertThatThrownBy(() -> new ContactDEtablissement("Sécurité", "Paul Roy", tropLong, null))
                    .hasMessageContaining("n'est pas une adresse de courriel valide");
        }

        @ParameterizedTest
        @ValueSource(strings = {"555", "418-555-0100 poste 12", "4185550100123456789012345678901"})
        @DisplayName("refuse un téléphone mal formé, en le citant")
        void telephoneInvalide(String telephone) {
            assertThatThrownBy(() -> new ContactDEtablissement("Sécurité", "Paul Roy", "p.roy@sante.quebec", telephone))
                    .satisfies(refus -> assertThat(cle(refus)).isEqualTo("refus.domaine.tenant.contact-telephone"))
                    .hasMessageContaining(telephone);
        }
    }

    @Nested
    @DisplayName("La liste des contacts")
    class LaListe {

        @Test
        @DisplayName("est vide par défaut, et une liste nulle vaut une liste vide")
        void vide() {
            assertThat(ContactsDeLEtablissement.aucun(GASPESIE).estVide()).isTrue();
            assertThat(new ContactsDeLEtablissement(GASPESIE, null).contacts()).isEmpty();
        }

        @Test
        @DisplayName("garde l'ordre de saisie et ne se modifie plus")
        void ordreEtImmuabilite() {
            List<ContactDEtablissement> saisis = new ArrayList<>(List.of(contact("Contrat", "a@sante.quebec"),
                    contact("Sécurité", "b@sante.quebec")));
            ContactsDeLEtablissement contacts = new ContactsDeLEtablissement(GASPESIE, saisis);
            saisis.clear();

            assertThat(contacts.estVide()).isFalse();
            assertThat(contacts.contacts()).extracting(ContactDEtablissement::fonction).containsExactly("Contrat", "Sécurité");
            assertThatThrownBy(() -> contacts.contacts().add(contact("Technique", "c@sante.quebec")))
                    .isInstanceOf(UnsupportedOperationException.class);
        }

        @Test
        @DisplayName("appartient à un établissement")
        void etablissement() {
            assertThatThrownBy(() -> new ContactsDeLEtablissement(null, List.of())).isInstanceOf(NullPointerException.class);
        }

        @Test
        @DisplayName("compte au plus dix contacts")
        void auPlusDix() {
            List<ContactDEtablissement> onze = new ArrayList<>();
            for (int rang = 0; rang <= ContactsDeLEtablissement.AU_PLUS; rang++) {
                onze.add(contact("Fonction " + rang, "c" + rang + "@sante.quebec"));
            }
            assertThat(new ContactsDeLEtablissement(GASPESIE, onze.subList(0, 10)).contacts()).hasSize(10);
            assertThatThrownBy(() -> new ContactsDeLEtablissement(GASPESIE, onze))
                    .satisfies(refus -> assertThat(cle(refus)).isEqualTo("refus.domaine.tenant.contacts-trop-nombreux"))
                    .hasMessageContaining("au plus 10 contacts");
        }

        @Test
        @DisplayName("refuse deux fois la même personne pour la même fonction, casse ignorée")
        void enDouble() {
            List<ContactDEtablissement> doublon = List.of(contact("Sécurité", "p.roy@sante.quebec"),
                    contact("Contrat", "p.roy@sante.quebec"), contact("SÉCURITÉ", "P.Roy@Sante.Quebec"));
            assertThatThrownBy(() -> new ContactsDeLEtablissement(GASPESIE, doublon))
                    .satisfies(refus -> assertThat(cle(refus)).isEqualTo("refus.domaine.tenant.contact-en-double"))
                    .hasMessageContaining("P.Roy@Sante.Quebec").hasMessageContaining("SÉCURITÉ");
        }

        @Test
        @DisplayName("admet la même personne pour deux fonctions, et deux personnes pour une fonction")
        void memePersonneAutreFonction() {
            assertThat(new ContactsDeLEtablissement(GASPESIE, List.of(contact("Sécurité", "p.roy@sante.quebec"),
                    contact("Contrat", "p.roy@sante.quebec"), contact("Sécurité", "l.roy@sante.quebec"))).contacts())
                    .hasSize(3);
        }
    }
}
