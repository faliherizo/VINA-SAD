package ca.vinaitsolution.telesoin.infrastructure.web.externe;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

import ca.vinaitsolution.telesoin.application.partenaire.PiecesDeposeesParLesPartenaires.VueDepot;
import ca.vinaitsolution.telesoin.application.partenaire.ServicesDeclaresParLesPartenaires.VueServiceDeclare;
import ca.vinaitsolution.telesoin.application.partenaire.VuesDesPartenaires.VuePortail;
import ca.vinaitsolution.telesoin.domain.clientexterne.ScopeDEchange;
import ca.vinaitsolution.telesoin.infrastructure.web.PiecesDeposeesController;
import ca.vinaitsolution.telesoin.infrastructure.web.PortailPartenaireController;
import ca.vinaitsolution.telesoin.infrastructure.web.PortailPartenaireController.DemandeReponse;
import ca.vinaitsolution.telesoin.infrastructure.web.PortailPartenaireController.DemandeTexte;
import ca.vinaitsolution.telesoin.infrastructure.web.ServicesDeclaresController;
import ca.vinaitsolution.telesoin.infrastructure.web.ServicesDeclaresController.DemandeService;
import jakarta.servlet.http.HttpServletRequest;
import java.lang.reflect.Field;
import java.lang.reflect.Method;
import java.time.LocalDate;
import java.util.Arrays;
import java.util.List;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.mock.web.MockMultipartFile;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;

@DisplayName("API d'échange externe v1 : une façade qui exige un scope, puis passe aux points d'entrée du portail")
class ApiExterneDesPartenairesControllerTest {

    private final PortailPartenaireController portail = mock(PortailPartenaireController.class);
    private final ServicesDeclaresController services = mock(ServicesDeclaresController.class);
    private final PiecesDeposeesController pieces = mock(PiecesDeposeesController.class);
    private final HttpServletRequest requete = mock(HttpServletRequest.class);
    private final ApiExterneDesPartenairesController api = new ApiExterneDesPartenairesController(portail, services,
            pieces);

    @Test
    @DisplayName("chaque geste est délégué au point d'entrée du portail, avec la même requête et la même demande")
    void delegation() {
        VuePortail vue = mock(VuePortail.class);
        DemandeReponse reponse = new DemandeReponse("ACCEPTEE", null);
        DemandeTexte texte = new DemandeTexte("Bonjour");
        DemandeService service = new DemandeService(LocalDate.of(2026, 11, 24), 30, "Visite");
        List<VueServiceDeclare> declares = List.of();
        List<VueDepot> depots = List.of();
        MockMultipartFile fichier = new MockMultipartFile("fichier", "r.pdf", "application/pdf", new byte[] {1});
        when(portail.consulter(requete)).thenReturn(vue);
        when(portail.repondre(requete, "o1", reponse)).thenReturn(vue);
        when(portail.commenter(requete, "o1", texte)).thenReturn(vue);
        when(portail.ecrire(requete, "m1", texte)).thenReturn(vue);
        when(services.mesServices(requete)).thenReturn(declares);
        when(services.declarer(requete, "m1", service)).thenReturn(declares);
        when(pieces.mesDepots(requete)).thenReturn(depots);
        when(pieces.deposer(requete, "m1", "Rapport", fichier)).thenReturn(depots);

        assertThat(api.portail(requete)).isSameAs(vue);
        assertThat(api.repondre(requete, "o1", reponse)).isSameAs(vue);
        assertThat(api.commenter(requete, "o1", texte)).isSameAs(vue);
        assertThat(api.ecrire(requete, "m1", texte)).isSameAs(vue);
        assertThat(api.servicesDeclares(requete)).isSameAs(declares);
        assertThat(api.declarer(requete, "m1", service)).isSameAs(declares);
        assertThat(api.piecesDeposees(requete)).isSameAs(depots);
        assertThat(api.deposer(requete, "m1", "Rapport", fichier)).isSameAs(depots);
    }

    @Test
    @DisplayName("chaque point d'entrée exige l'un des scopes du domaine, et chaque scope ouvre au moins une adresse, relevé compris")
    void scopes() throws IllegalAccessException {
        List<String> exiges = exigences(ApiExterneDesPartenairesController.class);
        List<String> duReleve = exigences(ApiExterneDuReleveController.class);
        List<String> attendues = Arrays.stream(ScopeDEchange.values())
                .map(scope -> "hasAuthority('SCOPE_" + scope.code() + "')").toList();

        assertThat(exiges).hasSize(8).allSatisfy(exigence -> assertThat(attendues).contains(exigence));
        assertThat(duReleve).as("relevé des horaires (17.6, ADR-0230)").hasSize(3)
                .containsOnly(ScopesExiges.HORAIRES_RELEVER);
        assertThat(java.util.stream.Stream.concat(exiges.stream(), duReleve.stream())).containsAll(attendues);
        for (Field constante : ScopesExiges.class.getFields()) {
            assertThat(attendues).contains((String) constante.get(null));
        }
    }

    private static List<String> exigences(Class<?> facade) {
        return Arrays.stream(facade.getDeclaredMethods())
                .filter(methode -> methode.isAnnotationPresent(GetMapping.class)
                        || methode.isAnnotationPresent(PostMapping.class))
                .map(ApiExterneDesPartenairesControllerTest::exigence).toList();
    }

    @Test
    @DisplayName("la description OpenAPI documente le jeton porteur de l'API externe, exigé par toute la façade")
    void openApi() {
        assertThat(new ca.vinaitsolution.telesoin.infrastructure.web.ConfigurationOpenApi("/").descriptionDeLApi()
                .getComponents().getSecuritySchemes().get("jetonOAuth2").getDescription())
                .contains("telesoin.pieces.deposer").contains("RFC 8705");
        assertThat(ApiExterneDesPartenairesController.class.getAnnotation(
                io.swagger.v3.oas.annotations.security.SecurityRequirement.class).name()).isEqualTo("jetonOAuth2");
    }

    private static String exigence(Method methode) {
        PreAuthorize annotation = methode.getAnnotation(PreAuthorize.class);
        assertThat(annotation).as("scope exigé par %s", methode.getName()).isNotNull();
        return annotation.value();
    }
}
