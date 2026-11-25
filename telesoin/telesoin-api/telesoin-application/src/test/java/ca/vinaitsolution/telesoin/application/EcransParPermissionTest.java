package ca.vinaitsolution.telesoin.application;

import ca.vinaitsolution.telesoin.application.doubles.ReferentielsDEssai;
import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import ca.vinaitsolution.telesoin.application.doubles.DepotsEnMemoire;
import ca.vinaitsolution.telesoin.application.evaluation.ExtraireJeuDeDonnees;
import ca.vinaitsolution.telesoin.application.interpretation.ConsulterLesSyntheses;
import ca.vinaitsolution.telesoin.application.journal.ConsulterUtilisation;
import ca.vinaitsolution.telesoin.application.objetconnecte.ConnecterUnAppareil;
import ca.vinaitsolution.telesoin.application.objetconnecte.ConsulterLeCatalogueDesAppareils;
import ca.vinaitsolution.telesoin.application.organisation.GererLOrganisation;
import ca.vinaitsolution.telesoin.application.questionnaire.RedigerQuestionnaire;
import ca.vinaitsolution.telesoin.application.usager.GererLesUsagers;
import ca.vinaitsolution.telesoin.domain.objetconnecte.CatalogueDesModeles;
import ca.vinaitsolution.telesoin.domain.partage.AccesRefuse;
import ca.vinaitsolution.telesoin.domain.partage.ContexteAutorisation;
import ca.vinaitsolution.telesoin.domain.partage.IdentifiantEtablissement;
import ca.vinaitsolution.telesoin.domain.partage.Pagination;
import ca.vinaitsolution.telesoin.domain.partage.RessourceIntrouvable;
import ca.vinaitsolution.telesoin.domain.partage.Role;
import ca.vinaitsolution.telesoin.domain.questionnaire.TypeQuestion;
import ca.vinaitsolution.telesoin.domain.usager.LectureDeFichierDUsagers;
import java.time.Clock;
import java.time.Instant;
import java.time.ZoneOffset;
import java.util.Set;
import java.util.UUID;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

/**
 * DYN-09 — les adresses qui ne décidaient qu'à la porte du transport décident désormais dans leur
 * cas d'utilisation : pour exactement les rôles de départ que la porte admettait, et pour un rôle
 * personnalisé qui porte la permission. Le reste est refusé.
 */
@DisplayName("Écrans restants : adresses décidées par permission (DYN-09)")
class EcransParPermissionTest {

    private static final IdentifiantEtablissement CAPITALE = new IdentifiantEtablissement("SQ-CN");
    private static final Clock HORLOGE = Clock.fixed(Instant.parse("2026-11-17T15:00:00Z"), ZoneOffset.UTC);

    private static ContexteAutorisation en(Role... roles) {
        return new ContexteAutorisation("qui", CAPITALE, Set.of(), Set.of(roles));
    }

    /** Rôle personnalisé, sans rôle codé utile, qui porte cette seule permission. */
    private static ContexteAutorisation personnalise(String permission) {
        return en(Role.ROLE_TS_PROCHE).avecPermissions(Set.of(permission));
    }

    @Test
    @DisplayName("registre : le format d'import se lit sous la consultation du registre")
    void formatDImport() {
        GererLesUsagers registre = new GererLesUsagers(new DepotsEnMemoire.Usagers(), null, HORLOGE,
                new ca.vinaitsolution.telesoin.application.doubles.FicheUsagerEnMemoire.Historique());

        assertThat(registre.colonnesDImport(en(Role.ROLE_TS_INSCRIPTION)))
                .isEqualTo(LectureDeFichierDUsagers.colonnesAttendues());
        assertThat(registre.colonnesDImport(personnalise("usager.usagers.consulter"))).isNotEmpty();
        assertThatThrownBy(() -> registre.colonnesDImport(en(Role.ROLE_TS_PARC))).isInstanceOf(AccesRefuse.class);
    }

    @Test
    @DisplayName("questionnaires : les types de question se lisent sous la consultation des questionnaires")
    void typesDeQuestion() {
        RedigerQuestionnaire rediger = new RedigerQuestionnaire(new DepotsEnMemoire.RedactionQuestionnaires(),
                new DepotsEnMemoire.Provenances(), null, HORLOGE);

        assertThat(rediger.typesDeQuestion(en(Role.ROLE_TS_PILOTAGE))).containsExactly(TypeQuestion.values());
        assertThat(rediger.typesDeQuestion(personnalise("questionnaires.questionnaires.consulter"))).isNotEmpty();
        assertThatThrownBy(() -> rediger.typesDeQuestion(en(Role.ROLE_TS_INSCRIPTION)))
                .isInstanceOf(AccesRefuse.class);
    }

    @Test
    @DisplayName("organisation : ses propres équipes se lisent sous la consultation des points de service, parc compris")
    void mesEquipes() {
        GererLOrganisation organisation = new GererLOrganisation(new DepotsEnMemoire.Organisation(), new ReferentielsDEssai().consultation());

        assertThat(organisation.mesEquipes(en(Role.ROLE_TS_PARC))).isEmpty();
        assertThat(organisation.mesEquipes(personnalise("organisation.points-de-service.consulter"))).isEmpty();
        assertThatThrownBy(() -> organisation.mesEquipes(en(Role.ROLE_TS_EXTRACTION)))
                .isInstanceOf(AccesRefuse.class);
    }

    @Test
    @DisplayName("extraction : refusée avant tout envoi, sous la permission d'extraire")
    void extraction() {
        ExtraireJeuDeDonnees extraire = new ExtraireJeuDeDonnees(null, null);

        extraire.verifierLAcces(en(Role.ROLE_TS_EXTRACTION));
        extraire.verifierLAcces(personnalise("rapports.donnees.extraire"));
        assertThatThrownBy(() -> extraire.verifierLAcces(en(Role.ROLE_TS_INTERVENANT)))
                .isInstanceOf(AccesRefuse.class);
    }

    @Test
    @DisplayName("interprétations : une synthèse entière se lit sous la consultation des interprétations, pas sous le seul titre au dossier")
    void syntheseEntiere() {
        ConsulterLesSyntheses consulter = new ConsulterLesSyntheses(null, null, HORLOGE);
        UUID quelconque = UUID.randomUUID();

        assertThatThrownBy(() -> consulter.parIdentifiant(en(Role.ROLE_TS_USAGER), quelconque))
                .isInstanceOf(AccesRefuse.class);
        assertThatThrownBy(() -> consulter.parIdentifiant(en(Role.ROLE_TS_PROCHE), quelconque))
                .isInstanceOf(AccesRefuse.class);
    }

    @Test
    @DisplayName("objets connectés : catalogue, contrat et banc sous la permission du catalogue, administration comprise")
    void catalogue() {
        ConsulterLeCatalogueDesAppareils catalogue = new ConsulterLeCatalogueDesAppareils();
        String code = CatalogueDesModeles.tous().getFirst().code();

        assertThat(catalogue.modeles(en(Role.ROLE_TS_ADMINISTRATION), false)).isEqualTo(CatalogueDesModeles.tous());
        assertThat(catalogue.modeles(en(Role.ROLE_TS_INSCRIPTION), true))
                .isEqualTo(CatalogueDesModeles.sansTelephoneNiInternet());
        assertThat(catalogue.modele(personnalise("objets-connectes.catalogue.consulter"), code).code()).isEqualTo(code);
        catalogue.exigerLaConsultation(en(Role.ROLE_TS_PARC));

        assertThatThrownBy(() -> catalogue.modele(en(Role.ROLE_TS_PARC), "INCONNU"))
                .isInstanceOf(RessourceIntrouvable.class).hasMessageContaining("INCONNU");
        assertThatThrownBy(() -> catalogue.modeles(en(Role.ROLE_TS_EXTRACTION), false))
                .isInstanceOf(AccesRefuse.class);
        assertThatThrownBy(() -> catalogue.exigerLaConsultation(en(Role.ROLE_TS_USAGER)))
                .isInstanceOf(AccesRefuse.class);
    }

    @Test
    @DisplayName("console d'essai : sa seule permission ouvre le catalogue et le banc; l'inscription garde le catalogue")
    void console() {
        ConsulterLeCatalogueDesAppareils catalogue = new ConsulterLeCatalogueDesAppareils();
        ContexteAutorisation console = personnalise("objets-connectes.console.utiliser");

        assertThat(catalogue.modeles(console, false)).isEqualTo(CatalogueDesModeles.tous());
        catalogue.exigerLaConsultation(console);
        catalogue.exigerLaConsultation(en(Role.ROLE_TS_ADMINISTRATION));
        catalogue.exigerLaConsultation(en(Role.ROLE_TS_INSCRIPTION));

        assertThatThrownBy(() -> catalogue.exigerLaConsultation(personnalise("objets-connectes.parc.consulter")))
                .isInstanceOf(AccesRefuse.class);
    }

    @Test
    @DisplayName("utilisation : l'écran se lit sous la permission de la plateforme qui le sert")
    void utilisation() {
        ConsulterUtilisation consulter = new ConsulterUtilisation(new DepotsEnMemoire.Journal(), HORLOGE);

        assertThat(consulter.executer(personnalise("plateforme.utilisation.consulter"), null).joursDeReference())
                .isEqualTo(7);
        assertThat(consulter.executer(en(Role.ROLE_TS_EXTRACTION), null).actesTotaux()).isZero();
        assertThatThrownBy(() -> consulter.executer(personnalise("rapports.rapports.consulter"), null))
                .isInstanceOf(AccesRefuse.class);
        assertThatThrownBy(() -> consulter.executer(en(Role.ROLE_TS_INTERVENANT), null))
                .isInstanceOf(AccesRefuse.class);
    }

    @Test
    @DisplayName("objets connectés : les trames archivées se lisent sous la consultation des appareils")
    void trames() {
        ConnecterUnAppareil connecter = new ConnecterUnAppareil(new DepotsEnMemoire.ObjetsConnectes(),
                new DepotsEnMemoire.Episodes(), ca.vinaitsolution.telesoin.application.doubles.ConsentementsParFinaliteDEssai.toutAdmis(), HORLOGE);

        assertThat(connecter.trames(en(Role.ROLE_TS_INSCRIPTION), null, Pagination.premiere()).elements()).isEmpty();
        assertThat(connecter.trames(personnalise("objets-connectes.appareils.consulter"), "SN-1",
                Pagination.premiere()).total()).isZero();
        assertThatThrownBy(() -> connecter.trames(en(Role.ROLE_TS_ADMINISTRATION), null, Pagination.premiere()))
                .isInstanceOf(AccesRefuse.class);
    }
}
