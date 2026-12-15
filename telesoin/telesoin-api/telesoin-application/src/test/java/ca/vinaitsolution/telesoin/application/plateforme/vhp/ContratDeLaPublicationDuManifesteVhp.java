package ca.vinaitsolution.telesoin.application.plateforme.vhp;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import ca.vinaitsolution.telesoin.domain.plateforme.vhp.FonctionnaliteVhp;
import ca.vinaitsolution.telesoin.domain.plateforme.vhp.ManifesteVhp;
import ca.vinaitsolution.telesoin.domain.plateforme.vhp.PublicationDuManifesteVhp;
import ca.vinaitsolution.telesoin.domain.plateforme.vhp.PublicationVhpImpossible;
import ca.vinaitsolution.telesoin.domain.plateforme.vhp.SectionVhp;
import java.util.List;
import java.util.Optional;
import java.util.Set;
import java.util.TreeSet;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

/** Contrat du port {@link PublicationDuManifesteVhp}, joué contre l'adaptateur et contre la doublure (US-639). */
public abstract class ContratDeLaPublicationDuManifesteVhp {

    protected abstract PublicationDuManifesteVhp port();

    protected abstract void mettreEnPanne();

    /** La version que le catalogue porte maintenant. */
    protected abstract String versionAuCatalogue();

    protected static ManifesteVhp manifeste(String version) {
        return new ManifesteVhp(new ManifesteVhp.Identite("SAD", "module.sad.nom", version),
                List.of(new FonctionnaliteVhp("SAD.RAPPORTS", "module.rapports.libelle", false, false)),
                new TreeSet<>(Set.of("sad.module.acceder", "sad.plateforme-roles.gerer")),
                List.of(new SectionVhp("administration-roles", "sad.section.administration-roles",
                                "/administration/roles", "sad.plateforme-roles.gerer", Optional.empty()),
                        new SectionVhp("rapports", "sad.section.rapports", "/rapports", "sad.module.acceder",
                                Optional.of("SAD.RAPPORTS"))));
    }

    @Test
    @DisplayName("contrat : un manifeste s'enregistre, et se publie de nouveau sans dommage à la même version")
    void enregistre() {
        assertThat(port().publier(manifeste("0.1.0"))).isEqualTo(PublicationDuManifesteVhp.Resultat.ENREGISTRE);
        assertThat(port().publier(manifeste("0.1.0"))).isEqualTo(PublicationDuManifesteVhp.Resultat.ENREGISTRE);
        assertThat(versionAuCatalogue()).isEqualTo("0.1.0");
    }

    @Test
    @DisplayName("contrat : une version antérieure à celle du catalogue est ignorée")
    void anterieur() {
        port().publier(manifeste("0.10.0"));

        assertThat(port().publier(manifeste("0.9.0")))
                .isEqualTo(PublicationDuManifesteVhp.Resultat.IGNORE_ANTERIEUR);
        assertThat(versionAuCatalogue()).isEqualTo("0.10.0");
    }

    @Test
    @DisplayName("contrat : une panne lève une publication impossible")
    void panne() {
        mettreEnPanne();

        assertThatThrownBy(() -> port().publier(manifeste("0.1.0"))).isInstanceOf(PublicationVhpImpossible.class);
    }
}
