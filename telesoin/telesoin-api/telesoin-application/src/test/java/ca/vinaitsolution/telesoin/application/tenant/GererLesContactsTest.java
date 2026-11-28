package ca.vinaitsolution.telesoin.application.tenant;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import ca.vinaitsolution.telesoin.application.doubles.DepotsEnMemoire;
import ca.vinaitsolution.telesoin.application.journal.EtablissementVise;
import ca.vinaitsolution.telesoin.application.journal.Journalise;
import ca.vinaitsolution.telesoin.application.tenant.GererLesContacts.SaisieContact;
import ca.vinaitsolution.telesoin.domain.journal.ActeJournalise;
import ca.vinaitsolution.telesoin.domain.partage.AccesRefuse;
import ca.vinaitsolution.telesoin.domain.partage.ContexteAutorisation;
import ca.vinaitsolution.telesoin.domain.partage.IdentifiantEtablissement;
import ca.vinaitsolution.telesoin.domain.partage.RegleMetierViolee;
import ca.vinaitsolution.telesoin.domain.partage.RessourceIntrouvable;
import ca.vinaitsolution.telesoin.domain.partage.Role;
import ca.vinaitsolution.telesoin.domain.tenant.ContactsDeLEtablissement;
import ca.vinaitsolution.telesoin.domain.tenant.DepotContacts;
import ca.vinaitsolution.telesoin.domain.tenant.Etablissement;
import java.lang.reflect.Method;
import java.time.Instant;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

/** US-548 (DYN-SA-01, ADR-0148) — l'exploitation tient les contacts de l'organisme pour chaque établissement. */
@DisplayName("Contacts de l'organisme, par établissement (US-548)")
class GererLesContactsTest {

    private static final IdentifiantEtablissement GASPESIE = new IdentifiantEtablissement("SQ-GIM");
    private static final Instant MAINTENANT = Instant.parse("2026-11-27T15:00:00Z");
    private static final ContexteAutorisation EXPLOITATION = new ContexteAutorisation("exploitant",
            IdentifiantEtablissement.capitaleNationale(), Set.of(), Set.of(Role.ROLE_TS_SUPER_ADMIN));
    private static final SaisieContact CONTRAT = new SaisieContact("Responsable du contrat", "Line Arsenault",
            "line.arsenault@sante.quebec", "418 555-0100");

    private final DepotsEnMemoire.Etablissements registre = new DepotsEnMemoire.Etablissements();
    private final Map<IdentifiantEtablissement, ContactsDeLEtablissement> enregistres = new HashMap<>();
    private final GererLesContacts gerer = new GererLesContacts(registre, new DepotContacts() {
        @Override
        public ContactsDeLEtablissement de(IdentifiantEtablissement etablissement) {
            return enregistres.getOrDefault(etablissement, ContactsDeLEtablissement.aucun(etablissement));
        }

        @Override
        public void enregistrer(ContactsDeLEtablissement contacts) {
            enregistres.put(contacts.etablissement(), contacts);
        }
    });

    private void inscrire(Etablissement etablissement) {
        registre.enregistrer(etablissement);
    }

    private static String cle(Throwable refus) {
        return ((ca.vinaitsolution.telesoin.domain.partage.RefusMotive) refus).motif().orElseThrow().cle();
    }

    @Test
    @DisplayName("sans saisie, aucun contact; la vue dit combien l'établissement peut en déclarer")
    void aucun() {
        inscrire(Etablissement.preparer(GASPESIE, "Gaspésie", "exploitant", MAINTENANT));

        GererLesContacts.VueContacts vue = gerer.consulter(EXPLOITATION, "SQ-GIM");

        assertThat(vue.code()).isEqualTo("SQ-GIM");
        assertThat(vue.contacts()).isEmpty();
        assertThat(vue.auPlus()).isEqualTo(10);
    }

    @Test
    @DisplayName("la liste saisie remplace la précédente, nettoyée, et se relit dans l'ordre")
    void definir() {
        inscrire(Etablissement.inscrire(GASPESIE, "Gaspésie", "exploitant", MAINTENANT));
        gerer.definir(EXPLOITATION, "SQ-GIM", List.of(new SaisieContact("Ancien", "Ex", "ex@sante.quebec", null)));

        GererLesContacts.VueContacts vue = gerer.definir(EXPLOITATION, "SQ-GIM", List.of(CONTRAT,
                new SaisieContact(" Sécurité de l'information ", "Paul Roy", "p.roy@sante.quebec", " ")));

        assertThat(vue.contacts()).containsExactly(CONTRAT,
                new SaisieContact("Sécurité de l'information", "Paul Roy", "p.roy@sante.quebec", null));
        assertThat(gerer.consulter(EXPLOITATION, "SQ-GIM")).isEqualTo(vue);
        assertThat(enregistres.get(GASPESIE).contacts()).hasSize(2);
    }

    @Test
    @DisplayName("une liste absente efface les contacts")
    void effacer() {
        inscrire(Etablissement.inscrire(GASPESIE, "Gaspésie", "exploitant", MAINTENANT));
        gerer.definir(EXPLOITATION, "SQ-GIM", List.of(CONTRAT));

        assertThat(gerer.definir(EXPLOITATION, "SQ-GIM", null).contacts()).isEmpty();
        assertThat(enregistres.get(GASPESIE).estVide()).isTrue();
    }

    @Test
    @DisplayName("un contact invalide refuse toute la liste, et rien n'est enregistré")
    void contactInvalide() {
        inscrire(Etablissement.inscrire(GASPESIE, "Gaspésie", "exploitant", MAINTENANT));

        assertThatThrownBy(() -> gerer.definir(EXPLOITATION, "SQ-GIM", List.of(CONTRAT,
                new SaisieContact("Technique", "Marc", "pas-un-courriel", null))))
                .isInstanceOf(RegleMetierViolee.class)
                .satisfies(refus -> assertThat(cle(refus)).isEqualTo("refus.domaine.tenant.contact-courriel"));
        assertThat(enregistres).isEmpty();
    }

    @Test
    @DisplayName("un établissement clôturé garde les contacts de ses archives")
    void cloture() {
        inscrire(new Etablissement(GASPESIE, "Gaspésie", ca.vinaitsolution.telesoin.domain.tenant.EtatDuTenant.CLOTURE,
                MAINTENANT, "exploitant"));

        assertThatThrownBy(() -> gerer.definir(EXPLOITATION, "SQ-GIM", List.of(CONTRAT)))
                .satisfies(refus -> assertThat(cle(refus))
                        .isEqualTo("refus.application.tenant.contacts-etablissement-cloture"));
        assertThat(gerer.consulter(EXPLOITATION, "SQ-GIM").contacts()).isEmpty();
    }

    @Test
    @DisplayName("un code inconnu est introuvable, en consultation comme en mise à jour")
    void introuvable() {
        assertThatThrownBy(() -> gerer.consulter(EXPLOITATION, "SQ-XX")).isInstanceOf(RessourceIntrouvable.class)
                .satisfies(refus -> assertThat(cle(refus)).isEqualTo("refus.application.tenant.etablissement-introuvable"))
                .hasMessageContaining("SQ-XX");
        assertThatThrownBy(() -> gerer.definir(EXPLOITATION, "SQ-XX", List.of())).isInstanceOf(RessourceIntrouvable.class);
    }

    @Test
    @DisplayName("refusé à tout autre rôle que l'exploitation, administration d'établissement comprise")
    void refusParDefaut() {
        inscrire(Etablissement.inscrire(GASPESIE, "Gaspésie", "exploitant", MAINTENANT));
        ContexteAutorisation administration = new ContexteAutorisation("admin", GASPESIE, Set.of(),
                Set.of(Role.ROLE_TS_ADMINISTRATION));

        assertThatThrownBy(() -> gerer.consulter(administration, "SQ-GIM")).isInstanceOf(AccesRefuse.class);
        assertThatThrownBy(() -> gerer.definir(administration, "SQ-GIM", List.of(CONTRAT)))
                .isInstanceOf(AccesRefuse.class);
        assertThat(enregistres).isEmpty();
    }

    @Test
    @DisplayName("la mise à jour est journalisée et versée au journal de l'établissement visé (DYN-SA-09)")
    void journalisee() throws NoSuchMethodException {
        Method definir = GererLesContacts.class.getMethod("definir", ContexteAutorisation.class, String.class,
                List.class);

        assertThat(definir.getAnnotation(Journalise.class).value()).isEqualTo(ActeJournalise.ADMINISTRER_UN_ETABLISSEMENT);
        assertThat(definir.getParameters()[1].isAnnotationPresent(EtablissementVise.class)).isTrue();
    }
}
