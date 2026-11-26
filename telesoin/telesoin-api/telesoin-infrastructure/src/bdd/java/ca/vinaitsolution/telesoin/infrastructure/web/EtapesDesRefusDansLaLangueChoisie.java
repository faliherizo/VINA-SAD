package ca.vinaitsolution.telesoin.infrastructure.web;

import static org.assertj.core.api.Assertions.assertThat;

import ca.vinaitsolution.telesoin.domain.partage.RegleMetierViolee;
import io.cucumber.java.After;
import io.cucumber.java.fr.Alors;
import io.cucumber.java.fr.Etantdonné;
import io.cucumber.java.fr.Quand;
import org.springframework.http.ProblemDetail;
import org.springframework.mock.web.MockHttpServletRequest;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.web.context.request.RequestContextHolder;
import org.springframework.web.context.request.ServletRequestAttributes;

/**
 * Étapes de « Refus du serveur dans la langue choisie » (US-485, CE-01 à CE-03) et de « Refus du domaine dans la
 * langue choisie, par clé » (US-490, CE-01 à CE-03).
 */
public class EtapesDesRefusDansLaLangueChoisie {

    private final GestionnaireErreurs gestionnaire = new GestionnaireErreurs();
    private ProblemDetail probleme;

    @After
    public void oublierLaRequete() {
        RequestContextHolder.resetRequestAttributes();
    }

    @Etantdonné("une requête en {string}")
    public void requeteEn(String langue) {
        MockHttpServletRequest requete = new MockHttpServletRequest();
        requete.addHeader("Accept-Language", langue);
        RequestContextHolder.setRequestAttributes(new ServletRequestAttributes(requete));
    }

    @Quand("le cadre de sécurité refuse")
    public void leCadreRefuse() {
        probleme = gestionnaire.accesRefuseParLeCadre(new AccessDeniedException("règle interne"));
    }

    @Quand("le domaine refuse par {string}")
    public void leDomaineRefuse(String message) {
        probleme = gestionnaire.regleMetierViolee(new RegleMetierViolee(message));
    }

    /** US-490 (ADR-0123) : un refus du domaine passé aux clés. */
    @Quand("le domaine refuse par la clé {string} et le texte {string}")
    public void leDomaineRefuseParCle(String cle, String texte) {
        probleme = gestionnaire.regleMetierViolee(new RegleMetierViolee(cle, texte));
    }

    @Alors("le refus a pour détail {string}")
    public void detail(String detail) {
        assertThat(probleme.getDetail()).isEqualTo(detail);
    }

    @Alors("le refus a pour titre {string} et pour détail {string}")
    public void titreEtDetail(String titre, String detail) {
        assertThat(probleme.getTitle()).isEqualTo(titre);
        assertThat(probleme.getDetail()).isEqualTo(detail);
    }

    @Alors("le refus se déclare en {string}")
    public void langue(String langue) {
        assertThat(probleme.getProperties()).containsEntry(GestionnaireErreurs.LANGUE, langue);
    }
}
