package ca.vinaitsolution.telesoin.bdd.plateforme;

import static org.assertj.core.api.Assertions.assertThat;

import ca.vinaitsolution.telesoin.persistance.CompteDExecutionDEssai;
import ca.vinaitsolution.telesoin.persistance.SurPostgresReel;
import io.cucumber.java.fr.Alors;
import io.cucumber.java.fr.Etantdonné;
import io.cucumber.java.fr.Quand;
import java.sql.Connection;
import java.sql.SQLException;
import java.sql.Statement;

/** Étapes de « Compte d'exécution de l'API séparé du propriétaire du schéma » (US-470, CE-01 à CE-04). */
public class EtapesDesComptesDeLaBase {

    private Exception refus;

    @Etantdonné("une base migrée dont le compte d'exécution n'a que les droits de l'application")
    public void compteDExecution() throws Exception {
        CompteDExecutionDEssai.creer(SurPostgresReel.conteneur());
        try (Connection connexion = CompteDExecutionDEssai.connexion(SurPostgresReel.conteneur());
             Statement execution = connexion.createStatement()) {
            execution.execute("select set_config('telesoin.contournement', 'ordonnanceur', false)");
            execution.execute("insert into journal_utilisation (id, etablissement, auteur, acte, survenu_a, duree_ms, reussi) "
                    + "values (gen_random_uuid(), 'T-AJOUT', 'essai', 'CONSULTER_COHORTE', now(), 1, true)");
        }
    }

    @Quand("le compte d'exécution demande {string}")
    public void demande(String instruction) throws SQLException {
        try (Connection connexion = CompteDExecutionDEssai.connexion(SurPostgresReel.conteneur());
             Statement execution = connexion.createStatement()) {
            execution.execute("select set_config('telesoin.contournement', 'ordonnanceur', false)");
            execution.execute(instruction);
        } catch (SQLException leve) {
            refus = leve;
        }
    }

    @Alors("la base refuse faute de droits")
    public void refusFauteDeDroits() {
        assertThat(refus).hasMessageMatching("(?s).*(permission denied|must be owner).*");
    }

    @Alors("la base refuse au nom de l'ajout seul")
    public void refusDAjoutSeul() {
        assertThat(refus).hasMessageContaining("en ajout seul");
    }
}
