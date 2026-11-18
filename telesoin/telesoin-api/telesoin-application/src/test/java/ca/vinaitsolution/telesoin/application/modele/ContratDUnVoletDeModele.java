package ca.vinaitsolution.telesoin.application.modele;

import static org.assertj.core.api.Assertions.assertThat;

import ca.vinaitsolution.telesoin.domain.partage.IdentifiantEtablissement;
import ca.vinaitsolution.telesoin.domain.plateforme.RapportDApplication.Issue;
import ca.vinaitsolution.telesoin.domain.plateforme.RapportDApplication.Ligne;
import ca.vinaitsolution.telesoin.domain.plateforme.VoletDeModele;
import ca.vinaitsolution.telesoin.domain.plateforme.VoletDeModele.Application;
import java.util.List;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

/**
 * Suite de contrat de {@link VoletDeModele} (LSP), exécutée contre chaque implémentation : même
 * idempotence, même respect de l'existant, même façon de refuser.
 */
public abstract class ContratDUnVoletDeModele<E> {

    protected static final IdentifiantEtablissement PILOTE = new IdentifiantEtablissement("SQ-GIM");
    protected static final IdentifiantEtablissement CIBLE = new IdentifiantEtablissement("SQ-BSL");
    private static final Application SANS_ALIGNER = new Application(false, "exploitation");
    private static final Application EN_ALIGNANT = new Application(true, "exploitation");

    protected abstract VoletDeModele<E> volet();

    /** Donne à l'établissement un élément propre, que la capture doit prendre. */
    protected abstract void configurer(IdentifiantEtablissement etablissement);

    /** Donne à l'établissement sa propre version, différente, du même élément. */
    protected abstract void configurerAutrement(IdentifiantEtablissement etablissement);

    /** L'établissement a-t-il désormais l'élément tel que le modèle le porte ? */
    protected abstract boolean porte(IdentifiantEtablissement etablissement, E element);

    /** Un élément que le moteur du module refuse. */
    protected abstract E invalide();

    private E capture() {
        configurer(PILOTE);
        List<E> elements = volet().capturer(PILOTE);
        assertThat(elements).as("la capture du pilote configuré").hasSize(1);
        return elements.getFirst();
    }

    @Test
    @DisplayName("contrat : un établissement qui n'a rien configuré ne donne rien à capturer")
    void rienACapturer() {
        assertThat(volet().capturer(CIBLE)).isEmpty();
    }

    @Test
    @DisplayName("contrat : appliquer ajoute; appliquer de nouveau ne change rien")
    void idempotence() {
        E element = capture();

        assertThat(volet().appliquer(CIBLE, element, SANS_ALIGNER).issue()).isEqualTo(Issue.AJOUTE);
        assertThat(porte(CIBLE, element)).isTrue();
        assertThat(volet().appliquer(CIBLE, element, SANS_ALIGNER).issue()).isEqualTo(Issue.DEJA_PRESENT);
        assertThat(volet().appliquer(CIBLE, element, EN_ALIGNANT).issue())
                .as("aligner sur un contenu identique ne réécrit rien").isEqualTo(Issue.DEJA_PRESENT);
    }

    @Test
    @DisplayName("contrat : l'existant différent reste, sauf alignement")
    void existantRespecte() {
        E element = capture();
        configurerAutrement(CIBLE);

        assertThat(volet().appliquer(CIBLE, element, SANS_ALIGNER).issue()).isEqualTo(Issue.DEJA_PRESENT);
        assertThat(porte(CIBLE, element)).isFalse();
        assertThat(volet().appliquer(CIBLE, element, EN_ALIGNANT).issue()).isEqualTo(Issue.ALIGNE);
        assertThat(porte(CIBLE, element)).isTrue();
    }

    @Test
    @DisplayName("contrat : un élément refusé revient comme une ligne motivée, sans exception")
    void refusMotive() {
        Ligne ligne = volet().appliquer(CIBLE, invalide(), EN_ALIGNANT);

        assertThat(ligne.issue()).isEqualTo(Issue.REFUSE);
        assertThat(ligne.motif()).isNotBlank();
    }
}
