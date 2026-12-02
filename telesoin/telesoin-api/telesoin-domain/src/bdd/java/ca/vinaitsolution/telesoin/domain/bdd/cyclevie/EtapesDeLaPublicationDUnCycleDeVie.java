package ca.vinaitsolution.telesoin.domain.bdd.cyclevie;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.catchThrowable;

import ca.vinaitsolution.telesoin.domain.cyclevie.CycleDeVieInvalide;
import ca.vinaitsolution.telesoin.domain.cyclevie.DefinitionDeCycleDeVie;
import ca.vinaitsolution.telesoin.domain.cyclevie.DefinitionDeCycleDeVie.Contenu;
import ca.vinaitsolution.telesoin.domain.cyclevie.DefinitionDeCycleDeVie.Publication;
import ca.vinaitsolution.telesoin.domain.cyclevie.EtatDuCycle;
import ca.vinaitsolution.telesoin.domain.cyclevie.TransitionDuCycle;
import ca.vinaitsolution.telesoin.domain.tache.CycleDeVieDesTaches;
import io.cucumber.java.fr.Alors;
import io.cucumber.java.fr.Etantdonné;
import io.cucumber.java.fr.Quand;
import java.time.Instant;
import java.util.ArrayList;
import java.util.List;

/**
 * Étapes de « Publier une version d'un cycle de vie » (US-208, CE-01 à CE-09), sur le cycle des tâches. Seule la
 * permission des tâches est connue des modules : c'est ce que le registre des permissions répondrait.
 */
public class EtapesDeLaPublicationDUnCycleDeVie {

    private static final String PERMISSION_CONNUE = "prise-en-charge.taches.gerer";
    private static final String AUTEUR = "admin.capitale";
    private static final Instant MAINTENANT = Instant.parse("2026-11-28T15:00:00Z");

    private String etatInitial;
    private final List<EtatDuCycle> etats = new ArrayList<>();
    private final List<TransitionDuCycle> transitions = new ArrayList<>();
    private DefinitionDeCycleDeVie publiee;
    private Throwable refus;

    @Etantdonné("le cycle des tâches par défaut en composition")
    public void parDefaut() {
        Contenu defaut = CycleDeVieDesTaches.DECLARATION.parDefaut();
        etatInitial = defaut.etatInitial();
        etats.addAll(defaut.etats());
        transitions.addAll(defaut.transitions());
    }

    @Etantdonné("l'état {string} libellé {string} de nature {string} ajouté")
    public void ajouterUnEtat(String code, String libelle, String nature) {
        etats.add(new EtatDuCycle(code, libelle, nature));
    }

    @Etantdonné("la transition {string} de {string} vers {string} sous {string}")
    public void ajouterUneTransition(String code, String de, String vers, String permission) {
        transitions.add(new TransitionDuCycle(code, code, de, vers, permission, false));
    }

    @Etantdonné("l'état initial {string}")
    public void etatInitial(String code) {
        etatInitial = code;
    }

    @Quand("on le publie en version {int}")
    public void publier(int version) {
        refus = catchThrowable(() -> publiee = DefinitionDeCycleDeVie.publier(CycleDeVieDesTaches.DECLARATION,
                new Contenu(etatInitial, etats, transitions),
                new Publication(version, AUTEUR, MAINTENANT, PERMISSION_CONNUE::equals)));
    }

    @Quand("on demande {string} depuis {string}")
    public void demander(String transition, String depuis) {
        refus = catchThrowable(() -> publiee.transition(transition, depuis));
    }

    @Alors("la version {int} est publiée par {string}")
    public void publiee(int version, String auteur) {
        assertThat(refus).isNull();
        assertThat(publiee.version()).isEqualTo(version);
        assertThat(publiee.publiePar()).isEqualTo(auteur);
    }

    @Alors("son état initial est {string}")
    public void initial(String libelle) {
        assertThat(publiee.etatInitial().libelle()).isEqualTo(libelle);
    }

    @Alors("depuis {string}, les transitions offertes sont {string}")
    public void offertes(String depuis, String codes) {
        assertThat(publiee.offertes(depuis, PERMISSION_CONNUE::equals)).extracting(TransitionDuCycle::code)
                .containsExactly(codes.split(", "));
    }

    @Alors("la publication du cycle est refusée : {string}")
    public void publicationRefusee(String raison) {
        assertThat(publiee).isNull();
        assertThat(refus).isInstanceOf(CycleDeVieInvalide.class).hasMessage(raison);
    }

    @Alors("le geste du cycle est refusé : {string}")
    public void gesteRefuse(String raison) {
        assertThat(refus).isInstanceOf(CycleDeVieInvalide.class).hasMessage(raison);
    }
}
