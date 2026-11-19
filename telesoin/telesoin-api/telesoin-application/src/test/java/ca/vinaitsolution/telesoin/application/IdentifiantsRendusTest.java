package ca.vinaitsolution.telesoin.application;

import ca.vinaitsolution.telesoin.application.doubles.ReferentielsDEssai;
import static org.assertj.core.api.Assertions.assertThat;

import ca.vinaitsolution.telesoin.application.doubles.DepotsEnMemoire;
import ca.vinaitsolution.telesoin.application.organisation.GererLOrganisation;
import ca.vinaitsolution.telesoin.application.protocole.RedigerProtocole;
import ca.vinaitsolution.telesoin.application.questionnaire.RedigerQuestionnaire;
import ca.vinaitsolution.telesoin.domain.partage.ContexteAutorisation;
import ca.vinaitsolution.telesoin.domain.partage.IdentifiantEtablissement;
import ca.vinaitsolution.telesoin.domain.partage.Role;
import java.time.Clock;
import java.time.Instant;
import java.time.ZoneOffset;
import java.util.Set;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

/**
 * Une création rend l'identifiant sous lequel la chose se relit.
 *
 * <p>Propriété modeste et jamais vérifiée : ces quatre cas d'utilisation renvoient un code, et rien
 * n'obligeait ce code à être celui qui permet de retrouver l'objet. Une chaîne vide, ou le code
 * saisi rendu sans normalisation, aurait laissé tous les tests passer.
 *
 * <p>Ce n'est pas théorique, et les deux familles de codes ne se comportent pas pareil. Les codes
 * d'<strong>organisation</strong> sont normalisés à la création — un appelant qui recevrait ce qu'il
 * a envoyé plutôt que ce qui a été enregistré chercherait ensuite « cn nord » là où vit « CN-NORD ».
 * Les codes de <strong>protocole</strong> et de <strong>questionnaire</strong>, eux, sont refusés
 * s'ils ne conviennent pas, avec un message qui dit la règle : ils désignent des instruments
 * cliniques versionnés, que corriger en silence rendrait impossibles à retrouver dans deux ans.
 *
 * <p>C'est l'écran qui enchaîne création puis ouverture qui casse si le code rendu n'est pas le bon,
 * jamais celui qui crée.
 */
@DisplayName("Ce que rend une création")
class IdentifiantsRendusTest {

    private static final IdentifiantEtablissement CIUSSS =
            IdentifiantEtablissement.capitaleNationale();
    private static final Clock HORLOGE =
            Clock.fixed(Instant.parse("2027-11-15T12:00:00Z"), ZoneOffset.UTC);

    private static ContexteAutorisation pilote() {
        return new ContexteAutorisation("pilote.clinique", CIUSSS, Set.of(),
                Set.of(Role.ROLE_TS_PILOTAGE));
    }

    @Test
    @DisplayName("un territoire se relit sous le code rendu")
    void territoire() {
        DepotsEnMemoire.Organisation depot = new DepotsEnMemoire.Organisation();
        GererLOrganisation gerer = new GererLOrganisation(depot, new ReferentielsDEssai().consultation());

        String code = gerer.creerUnTerritoire(pilote(),
                new GererLOrganisation.CommandeTerritoire("cn-nord", "Capitale-Nationale Nord"));

        assertThat(code).isNotBlank();
        assertThat(depot.territoire(pilote(), code))
                .as("le code rendu est celui sous lequel le territoire se retrouve")
                .isPresent();
    }

    @Test
    @DisplayName("un point de service se relit sous le code rendu")
    void pointDeService() {
        DepotsEnMemoire.Organisation depot = new DepotsEnMemoire.Organisation();
        GererLOrganisation gerer = new GererLOrganisation(depot, new ReferentielsDEssai().consultation());
        String territoire = gerer.creerUnTerritoire(pilote(),
                new GererLOrganisation.CommandeTerritoire("cn-nord", "Capitale-Nationale Nord"));

        String code = gerer.creerUnPointDeService(pilote(),
                new GererLOrganisation.CommandePointDeService("clsc-limoilou", territoire,
                        "CLSC Limoilou", "1 rue Test"));

        assertThat(code).isNotBlank();
        assertThat(depot.pointDeService(pilote(), code)).isPresent();
    }

    @Test
    @DisplayName("un brouillon de protocole se relit sous le code rendu")
    void protocole() {
        DepotsEnMemoire.RedactionProtocoles depot = new DepotsEnMemoire.RedactionProtocoles();

        String code = new RedigerProtocole(depot, HORLOGE).creer(pilote(),
                new RedigerProtocole.CommandeCreation("MPOC-STD", "Suivi MPOC"));

        assertThat(code).isNotBlank();
        assertThat(depot.brouillon(pilote(), code))
                .as("le code rendu est celui sous lequel le brouillon se retrouve")
                .isPresent();
    }

    @Test
    @DisplayName("un brouillon de questionnaire se relit sous le code rendu")
    void questionnaire() {
        DepotsEnMemoire.RedactionQuestionnaires depot =
                new DepotsEnMemoire.RedactionQuestionnaires();

        String code = new RedigerQuestionnaire(depot, new DepotsEnMemoire.Provenances(), null, HORLOGE)
                .creer(pilote(), new RedigerQuestionnaire.CommandeCreation("MPOC-HEBDO",
                        "Suivi hebdomadaire"));

        assertThat(code).isNotBlank();
        assertThat(depot.brouillon(pilote(), code)).isPresent();
    }
}
