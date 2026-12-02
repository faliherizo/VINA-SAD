package ca.vinaitsolution.telesoin.infrastructure.web;

import static org.assertj.core.api.Assertions.assertThat;

import ca.vinaitsolution.telesoin.application.exploitation.ConsulterLaVueDEnsembleDesEtablissements;
import ca.vinaitsolution.telesoin.application.exploitation.ConsulterLaVueDEnsembleDesEtablissements.VueDEnsemble;
import ca.vinaitsolution.telesoin.domain.exploitation.DernierIncident;
import ca.vinaitsolution.telesoin.domain.exploitation.EtablissementInscrit;
import ca.vinaitsolution.telesoin.domain.exploitation.UsageDesLicences;
import ca.vinaitsolution.telesoin.domain.partage.ContexteAutorisation;
import ca.vinaitsolution.telesoin.domain.partage.IdentifiantEtablissement;
import ca.vinaitsolution.telesoin.domain.partage.Role;
import ca.vinaitsolution.telesoin.domain.tenant.EtatDuTenant;
import ca.vinaitsolution.telesoin.infrastructure.securite.FournisseurContexte;
import jakarta.servlet.http.HttpServletRequest;
import java.time.Instant;
import java.util.EnumSet;
import java.util.List;
import java.util.Optional;
import java.util.Set;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.mock.web.MockHttpServletRequest;
import org.springframework.mock.web.MockHttpServletResponse;

/**
 * US-587 (ADR-0190) — la vue d'ensemble et son export, sur des ports en mémoire. La sécurité (rôle, chaîne) et la vraie
 * base sont éprouvées par {@code VueDEnsembleDesEtablissementsSurPostgresTest} et les scénarios BDD.
 */
@DisplayName("Points d'entrée de la vue d'ensemble des établissements (US-587)")
class VueDEnsembleDesEtablissementsControllerTest {

    private static final IdentifiantEtablissement CN = new IdentifiantEtablissement("SQ-CN");
    private static final IdentifiantEtablissement NEUF = new IdentifiantEtablissement("SQ-NEW");
    private static final Instant OUVERT = Instant.parse("2026-11-30T14:00:00Z");

    private final VueDEnsembleDesEtablissementsController controleur = new VueDEnsembleDesEtablissementsController(
            new ConsulterLaVueDEnsembleDesEtablissements(
                    () -> List.of(new EtablissementInscrit(CN, "=Capitale, Nationale", EtatDuTenant.ACTIF),
                            new EtablissementInscrit(NEUF, "Nouvel établissement", EtatDuTenant.EN_PREPARATION)),
                    new ConsulterLaVueDEnsembleDesEtablissements.Sources(
                            etablissement -> CN.equals(etablissement) ? new UsageDesLicences(18, 20, 90)
                                    : UsageDesLicences.sansPlafond(0),
                            etablissement -> CN.equals(etablissement) ? List.of("rapports", "telesuivi") : List.of(),
                            etablissement -> CN.equals(etablissement) ? 2 : 0,
                            etablissement -> CN.equals(etablissement)
                                    ? Optional.of(new DernierIncident("SOU-2026-000042", "INCIDENT", OUVERT, false))
                                    : Optional.empty())),
            new FournisseurContexte(null) {
                @Override
                public ContexteAutorisation depuis(HttpServletRequest requete) {
                    return new ContexteAutorisation("exploitation.a", CN, Set.of(),
                            EnumSet.of(Role.ROLE_TS_SUPER_ADMIN));
                }
            });

    @Test
    @DisplayName("les filtres de la requête passent au cas d'utilisation")
    void filtres() {
        VueDEnsemble tout = controleur.consulter(new MockHttpServletRequest(), null, null, false, false);
        VueDEnsemble enPreparation = controleur.consulter(new MockHttpServletRequest(), EtatDuTenant.EN_PREPARATION,
                "nouvel", false, true);
        VueDEnsemble enAlerte = controleur.consulter(new MockHttpServletRequest(), null, "", true, false);

        assertThat(tout.retenus()).isEqualTo(2);
        assertThat(enPreparation.lignes()).singleElement().satisfies(ligne ->
                assertThat(ligne.code()).isEqualTo("SQ-NEW"));
        assertThat(enAlerte.lignes()).singleElement().satisfies(ligne ->
                assertThat(ligne.code()).isEqualTo("SQ-CN"));
    }

    @Test
    @DisplayName("l'export est un CSV à clés stables, une ligne par établissement retenu, formules neutralisées")
    void export() throws Exception {
        MockHttpServletResponse reponse = new MockHttpServletResponse();

        controleur.exporter(new MockHttpServletRequest(), reponse, null, null, false, false);

        assertThat(reponse.getContentType()).isEqualTo("text/csv;charset=UTF-8");
        assertThat(reponse.getHeader("Content-Disposition"))
                .isEqualTo("attachment; filename=\"vue-d-ensemble-des-etablissements.csv\"");
        assertThat(reponse.getContentAsString()).isEqualTo(
                "code,nom,etat,licences_utilisees,plafond_de_licences,seuil_d_alerte,licences_en_alerte,modules_actifs,"
                        + "administrateurs_actifs,dernier_incident,categorie_du_dernier_incident,"
                        + "dernier_incident_ouvert_a,dernier_incident_resolu\r\n"
                        + "SQ-CN,\"'=Capitale, Nationale\",ACTIF,18,20,90,true,rapports;telesuivi,2,SOU-2026-000042,"
                        + "INCIDENT,2026-11-30T14:00:00Z,false\r\n"
                        + "SQ-NEW,Nouvel établissement,EN_PREPARATION,0,,,false,,0,,,,\r\n");
    }

    @Test
    @DisplayName("l'export suit les filtres de la vue")
    void exportFiltre() throws Exception {
        MockHttpServletResponse reponse = new MockHttpServletResponse();

        controleur.exporter(new MockHttpServletRequest(), reponse, EtatDuTenant.SUSPENDU, null, false, false);

        assertThat(reponse.getContentAsString()).hasLineCount(1).startsWith("code,nom,etat");
    }
}
