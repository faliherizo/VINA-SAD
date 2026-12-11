package ca.vinaitsolution.telesoin.bdd.plateforme;

import static org.assertj.core.api.Assertions.assertThat;

import ca.vinaitsolution.telesoin.GardeDuTransportVersLaBase;
import ca.vinaitsolution.telesoin.TransportVersLaBase;
import io.cucumber.java.fr.Alors;
import io.cucumber.java.fr.Etantdonné;
import io.cucumber.java.fr.Quand;
import java.util.List;
import javax.sql.DataSource;

/** Étapes de « L'API refuse de démarrer sur une connexion à la base en clair » (US-473, CE-04 et CE-05). */
public class EtapesDuTransportVersLaBase {

    private final DataSource source;
    private String adresse;
    private Exception refus;

    public EtapesDuTransportVersLaBase(DataSource source) {
        this.source = source;
    }

    @Etantdonné("la base des essais, jointe sans TLS par une adresse {string}")
    public void baseEnClair(String parametres) {
        adresse = "jdbc:postgresql://base:5432/telesoin?" + parametres;
    }

    @Quand("l'application démarre en exigeant TLS vers la base")
    public void demarrer() {
        try {
            new GardeDuTransportVersLaBase(source, List.of(adresse), true, TransportVersLaBase.POSTGRESQL).run(null);
        } catch (Exception leve) {
            refus = leve;
        }
    }

    @Alors("le démarrage est refusé avec le motif {string}")
    public void refuse(String motif) {
        assertThat(refus).isInstanceOf(IllegalStateException.class).hasMessageContaining(motif);
    }
}
