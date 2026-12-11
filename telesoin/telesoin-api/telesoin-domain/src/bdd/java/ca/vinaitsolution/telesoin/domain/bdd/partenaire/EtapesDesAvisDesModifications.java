package ca.vinaitsolution.telesoin.domain.bdd.partenaire;

import static org.assertj.core.api.Assertions.assertThat;

import ca.vinaitsolution.telesoin.domain.partenaire.AvisEtrangerAuPartenaire;
import ca.vinaitsolution.telesoin.domain.partenaire.FilDesAvis;
import ca.vinaitsolution.telesoin.domain.partenaire.ModificationAAviser;
import ca.vinaitsolution.telesoin.domain.partenaire.NatureDAvis;
import io.cucumber.java.fr.Alors;
import io.cucumber.java.fr.Etantdonné;
import io.cucumber.java.fr.Quand;
import java.time.Duration;
import java.time.Instant;
import java.util.List;
import java.util.UUID;

/**
 * Étapes de « Avis au partenaire des modifications » (US-617, CE-01 à CE-03), sur le domaine seul. Instants fixes :
 * le domaine reçoit le temps, il ne le lit pas.
 */
public class EtapesDesAvisDesModifications {

    private static final Instant MAINTENANT = Instant.parse("2027-03-01T12:00:00Z");
    private static final UUID EESAD = new UUID(4, 1);
    private static final UUID RPA = new UUID(4, 2);
    private static final UUID MANDAT = new UUID(9, 1);

    private FilDesAvis fil;
    private List<FilDesAvis.Avis> avis;
    private RuntimeException refus;

    @Etantdonné("le fil d'avis de l'EÉSAD")
    public void filDeLEesad() {
        fil = new FilDesAvis(MAINTENANT);
    }

    @Etantdonné("une modification {string} de l'EÉSAD il y a {int} heures")
    public void modificationDeLEesad(String nature, int heures) {
        fil.modification(EESAD, new ModificationAAviser(NatureDAvis.valueOf(nature), EESAD, MANDAT,
                MAINTENANT.minus(Duration.ofHours(heures))));
    }

    @Quand("une modification {string} de la RPA y est ajoutée")
    public void modificationDeLaRpa(String nature) {
        try {
            fil.modification(EESAD, new ModificationAAviser(NatureDAvis.valueOf(nature), RPA, MANDAT, MAINTENANT));
        } catch (AvisEtrangerAuPartenaire leRefus) {
            refus = leRefus;
        }
    }

    @Quand("les modifications sont composées")
    public void composer() {
        avis = fil.avis();
    }

    @Alors("les modifications avisées sont, dans l'ordre, {string} puis {string}")
    public void ordre(String premiere, String seconde) {
        assertThat(avis).extracting(un -> un.nature().name()).containsExactly(premiere, seconde);
    }

    @Alors("le fil refuse la modification d'un autre partenaire")
    public void refusee() {
        assertThat(refus).isInstanceOf(AvisEtrangerAuPartenaire.class).hasMessageContaining("autre partenaire");
    }

    @Alors("aucune modification n'est avisée")
    public void aucune() {
        assertThat(fil.avis()).isEmpty();
    }
}
