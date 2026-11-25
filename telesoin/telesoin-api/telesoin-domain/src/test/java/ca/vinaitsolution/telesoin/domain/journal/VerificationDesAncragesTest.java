package ca.vinaitsolution.telesoin.domain.journal;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import ca.vinaitsolution.telesoin.domain.partage.IdentifiantEtablissement;
import ca.vinaitsolution.telesoin.domain.partage.RegleMetierViolee;
import java.time.Instant;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.Set;
import java.util.UUID;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

@DisplayName("Confrontation du journal à ses témoins externes (Devis 16.14, ADR-0115)")
class VerificationDesAncragesTest {

    private static final IdentifiantEtablissement ICI = IdentifiantEtablissement.capitaleNationale();
    private static final FonctionDEmpreinte EMPREINTE =
            forme -> new Empreinte("%016x".formatted((long) forme.hashCode()));

    private final List<MaillonDuJournal> chaine = new ArrayList<>();

    private void sceller(int nombre) {
        TeteDeChaine tete = chaine.isEmpty() ? TeteDeChaine.origine() : chaine.getLast().commeTete();
        for (int i = 0; i < nombre; i++) {
            MaillonDuJournal maillon = tete.sceller(new EntreeJournal(UUID.randomUUID(), ICI, "inf", Set.of(),
                    ActeJournalise.CONSULTER_COHORTE, null, Instant.EPOCH, 1, true), EMPREINTE);
            chaine.add(maillon);
            tete = maillon.commeTete();
        }
    }

    private AncrageDuJournal temoin(int rang) {
        return new AncrageDuJournal(ICI, NatureDAncrage.TETE, chaine.get(rang - 1).commeTete());
    }

    private static AncrageDuJournal temoin(long rang, String empreinte) {
        return new AncrageDuJournal(ICI, NatureDAncrage.TETE, new TeteDeChaine(rang, new Empreinte(empreinte)));
    }

    private List<EcartDAncrage> confronter(TeteDeChaine ancre, AncrageDuJournal... temoins) {
        VerificationDesAncrages verification = new VerificationDesAncrages(Arrays.asList(temoins), ancre);
        chaine.stream().filter(maillon -> maillon.rang() > ancre.rang()).forEach(verification::examiner);
        return verification.conclure();
    }

    @Test
    @DisplayName("une chaîne conforme à ses témoins n'a aucun écart, rangs sans témoin compris")
    void concordante() {
        sceller(5);
        assertThat(confronter(TeteDeChaine.origine(), temoin(2), temoin(5))).isEmpty();
    }

    @Test
    @DisplayName("une chaîne réécrite, empreintes recalculées, est trahie au rang attesté")
    void reecrite() {
        sceller(3);
        AncrageDuJournal avant = temoin(2);
        chaine.clear();
        sceller(3);
        assertThat(confronter(TeteDeChaine.origine(), avant))
                .containsExactly(new EcartDAncrage(2, EcartDAncrage.Motif.EMPREINTE_DIFFERENTE));
    }

    @Test
    @DisplayName("une fin de journal retirée, tête comprise, est trahie par le rang attesté")
    void tronquee() {
        sceller(5);
        AncrageDuJournal avant = temoin(5);
        chaine.subList(3, 5).clear();
        assertThat(confronter(TeteDeChaine.origine(), temoin(3), avant))
                .containsExactly(new EcartDAncrage(5, EcartDAncrage.Motif.ENTREES_DISPARUES));
    }

    @Test
    @DisplayName("deux témoins contradictoires au même rang sont un écart, dans un ordre comme dans l'autre")
    void temoinsContradictoires() {
        sceller(2);
        assertThat(confronter(TeteDeChaine.origine(), temoin(2), temoin(2, "f".repeat(16)))).hasSize(1);
    }

    @Test
    @DisplayName("les témoins antérieurs à l'ancre attestent d'entrées épurées; l'ancre, elle, doit concorder")
    void apresEpuration() {
        sceller(5);
        TeteDeChaine ancre = chaine.get(2).commeTete();
        assertThat(confronter(ancre, temoin(1), temoin(3), temoin(5))).isEmpty();
        assertThat(confronter(new TeteDeChaine(3, new Empreinte("a".repeat(16))), temoin(3)))
                .containsExactly(new EcartDAncrage(3, EcartDAncrage.Motif.EMPREINTE_DIFFERENTE));
    }

    @Test
    @DisplayName("un témoin porte un établissement, une nature et un maillon scellé")
    void temoinValide() {
        TeteDeChaine tete = new TeteDeChaine(1, new Empreinte("a".repeat(16)));
        assertThatThrownBy(() -> new AncrageDuJournal(null, NatureDAncrage.TETE, tete)).isInstanceOf(RegleMetierViolee.class);
        assertThatThrownBy(() -> new AncrageDuJournal(ICI, null, tete)).isInstanceOf(RegleMetierViolee.class);
        assertThatThrownBy(() -> new AncrageDuJournal(ICI, NatureDAncrage.TETE, null)).isInstanceOf(RegleMetierViolee.class);
        assertThatThrownBy(() -> new AncrageDuJournal(ICI, NatureDAncrage.TETE, TeteDeChaine.origine()))
                .hasMessageContaining("origine");
        assertThat(EcartDAncrage.Motif.ENTREES_DISPARUES.libelle()).contains("disparu");
        assertThat(new CoffreDesAncragesInjoignable("panne")).hasMessage("panne").hasNoCause();
    }
}
