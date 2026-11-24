package ca.vinaitsolution.telesoin.domain.bdd.plateforme;

import static org.assertj.core.api.Assertions.assertThat;

import ca.vinaitsolution.telesoin.domain.partage.RegleMetierViolee;
import ca.vinaitsolution.telesoin.domain.plateforme.EmpreinteDEnvironnement;
import ca.vinaitsolution.telesoin.domain.plateforme.NatureDEnvironnement;
import io.cucumber.java.fr.Alors;
import io.cucumber.java.fr.Et;
import io.cucumber.java.fr.Etantdonné;
import io.cucumber.java.fr.Quand;
import java.time.Instant;
import java.util.UUID;

/** Étapes de l'empreinte d'environnement de la base (critère 16.12, US-437, ADR-0086). */
public class EtapesDeLEmpreinteDEnvironnement {

    private static final Instant LE = Instant.parse("2027-03-02T17:00:00Z");

    private EmpreinteDEnvironnement empreinte;
    private RegleMetierViolee refus;

    @Etantdonné("une base estampillée {string}")
    public void estampillee(String nature) {
        empreinte = EmpreinteDEnvironnement.auPremierDemarrage(NatureDEnvironnement.declaree(nature),
                UUID.randomUUID(), LE);
    }

    @Etantdonné("une base estampillée {string} par la procédure d'anonymisation")
    public void reestampillee(String nature) {
        empreinte = new EmpreinteDEnvironnement(NatureDEnvironnement.declaree(nature), UUID.randomUUID(), LE,
                "Anonymisation PV-2027-03, par resp.exploitation");
    }

    @Quand("une instance déclarée {string} démarre sur cette base")
    public void demarre(String nature) {
        try {
            empreinte.admettre(NatureDEnvironnement.declaree(nature));
        } catch (RegleMetierViolee refusee) {
            refus = refusee;
        }
    }

    @Alors("le démarrage est refusé parce que {string}")
    public void refuse(String motif) {
        assertThat(refus).isNotNull();
        assertThat(refus.getMessage()).contains(motif);
    }

    @Et("le refus cite la procédure {string}")
    public void citeLaProcedure(String procedure) {
        assertThat(refus.getMessage()).contains(procedure);
    }

    @Alors("l'instance démarre sur une base {string}")
    public void admise(String nature) {
        assertThat(refus).isNull();
        assertThat(empreinte.nature()).isEqualTo(NatureDEnvironnement.declaree(nature));
    }
}
