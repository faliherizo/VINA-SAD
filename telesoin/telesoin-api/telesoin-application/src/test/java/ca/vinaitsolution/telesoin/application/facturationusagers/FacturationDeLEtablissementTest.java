package ca.vinaitsolution.telesoin.application.facturationusagers;

import static ca.vinaitsolution.telesoin.application.facturationusagers.MondeDeLaFacturation.ADMINISTRATION_ICI;
import static ca.vinaitsolution.telesoin.application.facturationusagers.MondeDeLaFacturation.ADMINISTRATION_LA_BAS;
import static ca.vinaitsolution.telesoin.application.facturationusagers.MondeDeLaFacturation.EXPLOITATION;
import static ca.vinaitsolution.telesoin.application.facturationusagers.MondeDeLaFacturation.ICI;
import static ca.vinaitsolution.telesoin.application.facturationusagers.MondeDeLaFacturation.usager;
import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import ca.vinaitsolution.telesoin.application.facturationusagers.VuesDeLaFacturationDesUsagers.VueDeLigne;
import ca.vinaitsolution.telesoin.domain.facturationusagers.ContratAbsent;
import ca.vinaitsolution.telesoin.domain.libelle.LangueDeLibelle;
import ca.vinaitsolution.telesoin.domain.partage.AccesRefuse;
import ca.vinaitsolution.telesoin.domain.partage.ContexteAutorisation;
import ca.vinaitsolution.telesoin.domain.partage.Page;
import ca.vinaitsolution.telesoin.domain.partage.Pagination;
import ca.vinaitsolution.telesoin.domain.partage.Role;
import java.time.Instant;
import java.util.EnumSet;
import java.util.Set;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

@DisplayName("Contrôle de la facturation par l'établissement : détail pseudonymisé, le sien seulement (US-630)")
class FacturationDeLEtablissementTest {

    private final MondeDeLaFacturation monde = new MondeDeLaFacturation().avecLaGrille().avecLesSuivis();
    private final FacturationDeLEtablissement etablissement = monde.etablissement;

    @Test
    @DisplayName("l'administration lit les totaux de son établissement et le détail, sous pseudonymes, page par page")
    void detailPseudonymise() {
        assertThat(etablissement.releve(ADMINISTRATION_ICI, "2027-03").totaux().montantTotal()).isEqualTo("20.00");

        Page<VueDeLigne> premiere = etablissement.lignes(ADMINISTRATION_ICI, "2027-03", new Pagination(0, 2));
        Page<VueDeLigne> seconde = etablissement.lignes(ADMINISTRATION_ICI, "2027-03", new Pagination(1, 2));
        Page<VueDeLigne> audela = etablissement.lignes(ADMINISTRATION_ICI, "2027-03", new Pagination(5, 2));

        assertThat(premiere.total()).isEqualTo(3);
        assertThat(premiere.elements()).hasSize(2);
        assertThat(seconde.elements()).hasSize(1);
        assertThat(audela.elements()).isEmpty();
        assertThat(premiere.elements()).allSatisfy(ligne -> {
            assertThat(ligne.pseudonyme()).hasSize(16);
            assertThat(ligne.pseudonyme()).isNotIn(usager(1).valeur().toString(), usager(2).valeur().toString());
        });
    }

    @Test
    @DisplayName("le détail d'un mois clos est celui qui a été figé, sous la version du sel de la clôture")
    void detailFige() {
        monde.exploitation.clore(EXPLOITATION, "SQ-CN", "2027-03");
        Page<VueDeLigne> fige = etablissement.lignes(ADMINISTRATION_ICI, "2027-03", Pagination.premiere());
        assertThat(fige.elements()).extracting(VueDeLigne::type)
                .containsExactlyInAnyOrder("COURT_TERME", "COURT_TERME", "LONG_TERME");
        assertThat(etablissement.historique(ADMINISTRATION_ICI)).singleElement()
                .satisfies(mois -> assertThat(mois.empreinte()).hasSize(64));
    }

    @Test
    @DisplayName("l'export de l'établissement porte le détail pseudonymisé")
    void exportDetaille() {
        DocumentExporte document = etablissement.exporter(ADMINISTRATION_ICI, "2027-03", FormatDExport.JSON,
                LangueDeLibelle.FRANCAIS);
        assertThat(document.nomDeFichier()).isEqualTo("releve-SQ-CN-2027-03-detail");
        assertThat(monde.rediges).singleElement().satisfies(redige -> {
            assertThat(redige.detaille()).isTrue();
            assertThat(redige.lignes()).hasSize(3);
        });
    }

    @Test
    @DisplayName("un établissement ne lit que lui-même : l'autre n'a ni contrat ni relevé à lui montrer")
    void cloisonnement() {
        assertThatThrownBy(() -> etablissement.releve(ADMINISTRATION_LA_BAS, "2027-03"))
                .isInstanceOf(ContratAbsent.class);
        assertThat(etablissement.historique(ADMINISTRATION_LA_BAS)).isEmpty();
    }

    @Test
    @DisplayName("l'exploitation de la plateforme est refusée, même si elle tenait la permission")
    void exploitationRefusee() {
        ContexteAutorisation exploitationPermise = new ContexteAutorisation("vina", ICI, Set.of(),
                EnumSet.of(Role.ROLE_TS_SUPER_ADMIN, Role.ROLE_TS_ADMINISTRATION),
                Set.of(FacturationDeLEtablissement.PERMISSION));
        assertThatThrownBy(() -> etablissement.releve(exploitationPermise, "2027-03"))
                .isInstanceOf(AccesRefuse.class).hasMessageContaining("ne voit que les totaux");
        assertThatThrownBy(() -> etablissement.lignes(EXPLOITATION, "2027-03", Pagination.premiere()))
                .isInstanceOf(AccesRefuse.class);
        assertThatThrownBy(() -> etablissement.exporter(EXPLOITATION, "2027-03", FormatDExport.CSV,
                LangueDeLibelle.FRANCAIS)).isInstanceOf(AccesRefuse.class);
        assertThatThrownBy(() -> etablissement.historique(EXPLOITATION)).isInstanceOf(AccesRefuse.class);
    }

    @Test
    @DisplayName("refus par défaut : sans la permission, ou d'un rôle clinique")
    void refusParDefaut() {
        ContexteAutorisation sansPermission = new ContexteAutorisation("admin", ICI, Set.of(),
                EnumSet.of(Role.ROLE_TS_ADMINISTRATION), Set.of());
        ContexteAutorisation intervenante = new ContexteAutorisation("inf", ICI, Set.of(),
                EnumSet.of(Role.ROLE_TS_INTERVENANT));
        assertThatThrownBy(() -> etablissement.releve(sansPermission, "2027-03")).isInstanceOf(AccesRefuse.class);
        assertThatThrownBy(() -> etablissement.lignes(intervenante, "2027-03", Pagination.premiere()))
                .isInstanceOf(AccesRefuse.class);
        ContexteAutorisation administrationDeDepart = new ContexteAutorisation("admin", ICI, Set.of(),
                EnumSet.of(Role.ROLE_TS_ADMINISTRATION));
        assertThat(etablissement.releve(administrationDeDepart, "2027-03").totaux().etablissement())
                .isEqualTo("SQ-CN");
        monde.maintenant = Instant.parse("2027-04-02T12:00:00Z");
    }
}
