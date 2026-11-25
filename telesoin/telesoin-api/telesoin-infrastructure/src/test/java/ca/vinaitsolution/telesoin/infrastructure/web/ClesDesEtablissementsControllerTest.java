package ca.vinaitsolution.telesoin.infrastructure.web;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

import ca.vinaitsolution.telesoin.application.cles.ChiffrerAuRepos;
import ca.vinaitsolution.telesoin.application.cles.GererLesCles;
import ca.vinaitsolution.telesoin.application.cles.SelsAuCoffre;
import ca.vinaitsolution.telesoin.application.doubles.RegistreDesClesEnMemoire;
import ca.vinaitsolution.telesoin.application.doubles.SelsEnveloppesEnMemoire;
import ca.vinaitsolution.telesoin.application.doubles.ServiceDeClesEnMemoire;
import ca.vinaitsolution.telesoin.domain.partage.ContexteAutorisation;
import ca.vinaitsolution.telesoin.domain.partage.IdentifiantEtablissement;
import ca.vinaitsolution.telesoin.domain.partage.Role;
import ca.vinaitsolution.telesoin.infrastructure.securite.FournisseurContexte;
import jakarta.servlet.http.HttpServletRequest;
import java.security.SecureRandom;
import java.time.Clock;
import java.time.Instant;
import java.time.ZoneOffset;
import java.util.Set;
import java.util.UUID;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

/**
 * Point d'entrée des clés d'un établissement (ADR-0060), sur les cas d'utilisation et les doubles du service de
 * clés : le registre se lit, et la rotation d'une clé générée ajoute une version. Le refus sans clé et la lecture par
 * un autre rôle sont éprouvés sur PostgreSQL (RegistreDesClesSurPostgresTest).
 */
@DisplayName("Point d'entrée des clés d'un établissement (ADR-0060)")
class ClesDesEtablissementsControllerTest {

    private static final IdentifiantEtablissement ICI = IdentifiantEtablissement.capitaleNationale();

    @Test
    @DisplayName("la rotation d'une clé générée ajoute une version, que le registre relu montre")
    void rotation() {
        ServiceDeClesEnMemoire service = new ServiceDeClesEnMemoire();
        GererLesCles cles = new GererLesCles(service, new RegistreDesClesEnMemoire(),
                Clock.fixed(Instant.parse("2027-03-01T15:00:00Z"), ZoneOffset.UTC), UUID::randomUUID);
        new ChiffrerAuRepos(service, cles, new SecureRandom()).chiffrer(ICI, new byte[] {1, 2, 3});
        HttpServletRequest requete = mock(HttpServletRequest.class);
        FournisseurContexte fournisseur = mock(FournisseurContexte.class);
        when(fournisseur.depuis(requete)).thenReturn(new ContexteAutorisation("exploitation", ICI, Set.of(),
                Set.of(Role.ROLE_TS_SUPER_ADMIN)));
        SelsAuCoffre sels = new SelsAuCoffre(new SelsAuCoffre.Dependances(service, new SelsEnveloppesEnMemoire(), cles,
                new SecureRandom()), Clock.fixed(Instant.parse("2027-03-01T15:00:00Z"), ZoneOffset.UTC));
        ClesDesEtablissementsController controleur = new ClesDesEtablissementsController(cles, sels, fournisseur);

        GererLesCles.VueEvenement pivotee = controleur.pivoter(requete, "SQ-CN",
                new ClesDesEtablissementsController.DemandeRotation("Rotation annuelle"));

        assertThat(pivotee.nature()).isEqualTo("PIVOTEE");
        assertThat(controleur.registre(requete, "SQ-CN")).extracting(GererLesCles.VueEvenement::nature)
                .containsExactly("GENEREE", "PIVOTEE");

        // ADR-0101 : le sel de pseudonymisation se renouvelle par le même point d'entrée, une fois généré.
        sels.courant(ICI);
        GererLesCles.VueEvenement renouvele = controleur.renouvelerLeSel(requete, "SQ-CN",
                new ClesDesEtablissementsController.DemandeRotation("Nouvelle phase d'évaluation"));
        assertThat(renouvele.nature()).isEqualTo("SEL_RENOUVELE");
        assertThat(renouvele.versionDeCle()).isEqualTo("sel-v2");
    }
}
