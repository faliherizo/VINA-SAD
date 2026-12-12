package ca.vinaitsolution.telesoin.infrastructure.web;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

import ca.vinaitsolution.telesoin.application.planification.ReleveDesHoraires;
import ca.vinaitsolution.telesoin.application.planification.ReleverLesHoraires;
import ca.vinaitsolution.telesoin.application.planification.ReleverLesHoraires.DemandeDeReleve;
import ca.vinaitsolution.telesoin.domain.partage.AccesRefuse;
import ca.vinaitsolution.telesoin.domain.partage.ContexteAutorisation;
import ca.vinaitsolution.telesoin.domain.partage.IdentifiantEtablissement;
import ca.vinaitsolution.telesoin.domain.partage.Role;
import ca.vinaitsolution.telesoin.domain.planification.AutorisationDeReleve;
import ca.vinaitsolution.telesoin.infrastructure.securite.FournisseurContexte;
import ca.vinaitsolution.telesoin.infrastructure.securite.UtilisateurTelesoin;
import ca.vinaitsolution.telesoin.infrastructure.securite.externe.AuthentificationDuClientExterne;
import java.time.Instant;
import java.util.EnumSet;
import java.util.List;
import java.util.Set;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.http.HttpHeaders;
import org.springframework.http.ResponseEntity;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.security.core.context.SecurityContextHolder;

@DisplayName("Point de relevé des horaires : le scope accordé autorise, JSON, CSV et schéma (17.6, ADR-0231)")
class PointDeReleveDesHorairesTest {

    private static final IdentifiantEtablissement ICI = new IdentifiantEtablissement("ESSAI");
    private static final ContexteAutorisation CONTEXTE = new ContexteAutorisation("svc.releve", ICI, Set.of(),
            EnumSet.of(Role.ROLE_TS_PARTENAIRE));
    private static final DemandeDeReleve DEMANDE = new DemandeDeReleve(null, null, 1, 2);

    private final ReleverLesHoraires relever = mock(ReleverLesHoraires.class);
    private final FournisseurContexte fournisseur = mock(FournisseurContexte.class);
    private PointDeReleveDesHoraires point;

    @BeforeEach
    void preparer() throws Exception {
        when(fournisseur.courant()).thenReturn(CONTEXTE);
        point = new PointDeReleveDesHoraires(relever, fournisseur);
    }

    @AfterEach
    void oublier() {
        SecurityContextHolder.clearContext();
    }

    private static void client(String... scopes) {
        SecurityContextHolder.getContext().setAuthentication(new AuthentificationDuClientExterne(
                new UtilisateurTelesoin("svc.releve", ICI, Set.of(Role.ROLE_TS_PARTENAIRE)), "releve-des-horaires",
                java.util.Arrays.stream(scopes).map(SimpleGrantedAuthority::new).toList()));
    }

    private static ReleveDesHoraires releve() {
        return new ReleveDesHoraires("telesoin.releve-des-horaires", "1.0", "ESSAI", "releve-des-horaires",
                Instant.parse("2026-12-12T07:30:00Z"), "America/Toronto",
                new ReleveDesHoraires.Fenetre("2026-12-11", "2026-12-26"),
                new ReleveDesHoraires.Pagination(1, 2, 0, 3, 2, false), List.of());
    }

    @Test
    @DisplayName("le client au scope accordé relève pour l'établissement de son contexte, sous son nom")
    void json() {
        client("SCOPE_telesoin.demandes.lire", "SCOPE_telesoin.horaires.relever");
        when(relever.relever(eq(CONTEXTE), eq(new AutorisationDeReleve(ICI, "releve-des-horaires")), eq(DEMANDE)))
                .thenReturn(releve());

        assertThat(point.json(DEMANDE).client()).isEqualTo("releve-des-horaires");
    }

    @Test
    @DisplayName("le CSV dit sa page, ses pages et le total, et se télécharge sous un nom parlant")
    void csv() {
        client("SCOPE_telesoin.horaires.relever");
        when(relever.relever(any(), any(), any())).thenReturn(releve());

        ResponseEntity<String> reponse = point.csv(DEMANDE);

        assertThat(reponse.getHeaders().getContentType()).hasToString("text/csv;charset=UTF-8");
        assertThat(reponse.getHeaders().getFirst(HttpHeaders.CONTENT_DISPOSITION))
                .isEqualTo("attachment; filename=\"horaires-ESSAI-2026-12-11-2026-12-26-p1.csv\"");
        assertThat(reponse.getHeaders().getFirst("X-Releve-Page")).isEqualTo("1");
        assertThat(reponse.getHeaders().getFirst("X-Releve-Pages")).isEqualTo("2");
        assertThat(reponse.getHeaders().getFirst("X-Releve-Total")).isEqualTo("3");
        assertThat(reponse.getBody()).startsWith(CsvDuReleve.MARQUE + "identifiant;date;");
    }

    @Test
    @DisplayName("le schéma publié est celui du format, version 1")
    void schema() {
        client("SCOPE_telesoin.horaires.relever");

        ResponseEntity<String> reponse = point.schema();

        assertThat(reponse.getHeaders().getContentType()).hasToString("application/schema+json");
        assertThat(reponse.getBody()).contains("\"$schema\": \"https://json-schema.org/draft/2020-12/schema\"")
                .contains("telesoin.releve-des-horaires");
    }

    @Test
    @DisplayName("refus par défaut : client sans le scope, personne en session, aucune authentification")
    void refus() {
        client("SCOPE_telesoin.demandes.lire");
        assertThatThrownBy(() -> point.json(DEMANDE)).isInstanceOf(AccesRefuse.class)
                .hasMessageContaining("telesoin.horaires.relever");

        SecurityContextHolder.getContext().setAuthentication(UsernamePasswordAuthenticationToken.authenticated(
                new UtilisateurTelesoin("adm", ICI, Set.of(Role.ROLE_TS_ADMINISTRATION)), null,
                List.of(new SimpleGrantedAuthority("SCOPE_telesoin.horaires.relever"))));
        assertThatThrownBy(() -> point.schema()).isInstanceOf(AccesRefuse.class);

        SecurityContextHolder.clearContext();
        assertThatThrownBy(() -> point.csv(DEMANDE)).isInstanceOf(AccesRefuse.class);
        verifyNoInteractions(relever);
    }
}
