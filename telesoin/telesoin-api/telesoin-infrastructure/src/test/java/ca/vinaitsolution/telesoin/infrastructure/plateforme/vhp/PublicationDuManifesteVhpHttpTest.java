package ca.vinaitsolution.telesoin.infrastructure.plateforme.vhp;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import ca.vinaitsolution.telesoin.application.plateforme.vhp.ContratDeLaPublicationDuManifesteVhp;
import ca.vinaitsolution.telesoin.domain.plateforme.vhp.PublicationDuManifesteVhp;
import ca.vinaitsolution.telesoin.domain.plateforme.vhp.PublicationVhpImpossible;
import ca.vinaitsolution.telesoin.infrastructure.plateforme.vhp.SimulateurPlateformeVhp.Panne;
import tools.jackson.databind.ObjectMapper;
import tools.jackson.databind.json.JsonMapper;
import java.time.Clock;
import java.time.Duration;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.EnumSource;

@DisplayName("Publication du manifeste VHP : l'adaptateur HTTP tient le contrat (US-639)")
class PublicationDuManifesteVhpHttpTest extends ContratDeLaPublicationDuManifesteVhp {

    private final SimulateurPlateformeVhp plateforme = new SimulateurPlateformeVhp();
    private final PublicationDuManifesteVhp publication = new PublicationDuManifesteVhpHttp(
            AppelsDeLaPlateformeVhp.sousPortee(plateforme.acces(), Clock.systemUTC(), Duration.ofMillis(700),
                    PublicationDuManifesteVhpHttp.PORTEE));

    @AfterEach
    void arreter() {
        plateforme.close();
    }

    @Override
    protected PublicationDuManifesteVhp port() {
        return publication;
    }

    @Override
    protected void mettreEnPanne() {
        plateforme.panne(Panne.SERVEUR_EN_PANNE);
    }

    @Override
    protected String versionAuCatalogue() {
        return plateforme.manifeste().path("version").asString();
    }

    @Test
    @DisplayName("le corps a la forme exacte du contrat, champs et ordre compris")
    void formeDuCorps() throws Exception {
        publication.publier(manifeste("0.1.0"));

        assertThat(plateforme.manifeste()).isEqualTo(JsonMapper.builderWithJackson2Defaults().build().readTree("""
                {"code":"SAD","cleNom":"module.sad.nom","version":"0.1.0",
                 "fonctionnalites":[{"code":"SAD.RAPPORTS","cleNom":"module.rapports.libelle",
                   "perimetreCertifie":false,"activeParDefaut":false}],
                 "permissions":["sad.module.acceder","sad.plateforme-roles.gerer"],
                 "sections":[{"code":"administration-roles","cleLibelle":"sad.section.administration-roles",
                   "chemin":"/administration/roles","permission":"sad.plateforme-roles.gerer","fonctionnalite":null},
                  {"code":"rapports","cleLibelle":"sad.section.rapports","chemin":"/rapports",
                   "permission":"sad.module.acceder","fonctionnalite":"SAD.RAPPORTS"}],
                 "parametres":[],"referentiels":[]}"""));
    }

    @ParameterizedTest
    @EnumSource(value = Panne.class, names = {"ILLISIBLE", "CORPS_VIDE", "RESULTAT_INCONNU", "JETON_REFUSE",
        "JETONS_REVOQUES", "REDIRECTION"})
    @DisplayName("une réponse qui ne confirme pas l'enregistrement n'est jamais prise pour un succès")
    void jamaisUnFauxSucces(Panne panne) {
        plateforme.panne(panne);

        assertThatThrownBy(() -> publication.publier(manifeste("0.1.0")))
                .isInstanceOf(PublicationVhpImpossible.class)
                .hasMessageNotContaining(SimulateurPlateformeVhp.SECRET);
        assertThat(plateforme.manifeste()).isNull();
    }
}
