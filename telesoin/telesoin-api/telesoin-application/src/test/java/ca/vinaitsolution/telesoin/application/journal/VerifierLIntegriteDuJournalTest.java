package ca.vinaitsolution.telesoin.application.journal;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import ca.vinaitsolution.telesoin.domain.journal.ActeJournalise;
import ca.vinaitsolution.telesoin.domain.journal.ChaineDuJournal;
import ca.vinaitsolution.telesoin.domain.journal.Empreinte;
import ca.vinaitsolution.telesoin.domain.journal.EntreeJournal;
import ca.vinaitsolution.telesoin.domain.journal.FonctionDEmpreinte;
import ca.vinaitsolution.telesoin.domain.journal.MaillonDuJournal;
import ca.vinaitsolution.telesoin.domain.journal.TeteDeChaine;
import ca.vinaitsolution.telesoin.domain.partage.AccesRefuse;
import ca.vinaitsolution.telesoin.domain.partage.ContexteAutorisation;
import ca.vinaitsolution.telesoin.domain.partage.IdentifiantEtablissement;
import ca.vinaitsolution.telesoin.domain.partage.Role;
import java.time.Instant;
import java.util.ArrayList;
import java.util.EnumSet;
import java.util.List;
import java.util.Set;
import java.util.UUID;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

/** FONC-S02 (ADR-0013) — la vérification parcourt toute la chaîne, par lots, et localise la rupture. */
@DisplayName("Vérification de l'intégrité du journal (FONC-S02)")
class VerifierLIntegriteDuJournalTest {

    private static final IdentifiantEtablissement CAPITALE = IdentifiantEtablissement.capitaleNationale();
    private static final Instant MAINTENANT = Instant.parse("2026-11-17T15:00:00Z");

    /*
     * Empreinte d'essai déterministe, lisible et sensible à chaque caractère : la règle de chaînage
     * est éprouvée ici, l'algorithme réel l'est dans l'infrastructure.
     */
    private static final FonctionDEmpreinte EMPREINTE =
            forme -> new Empreinte("%016x".formatted((long) forme.hashCode()));

    /** Chaîne en mémoire, avec un compteur de lectures pour éprouver le découpage en lots. */
    private static final class ChaineEnMemoire implements ChaineDuJournal {
        final List<MaillonDuJournal> maillons = new ArrayList<>();
        TeteDeChaine tete = TeteDeChaine.origine();
        long anterieures;
        int lectures;

        void sceller(int nombre) {
            for (int i = 0; i < nombre; i++) {
                MaillonDuJournal maillon = tete.sceller(new EntreeJournal(UUID.randomUUID(), CAPITALE,
                        "inf." + i, Set.of(), ActeJournalise.CONSULTER_COHORTE, null, MAINTENANT, 1, true),
                        EMPREINTE);
                maillons.add(maillon);
                tete = maillon.commeTete();
            }
        }

        @Override
        public List<MaillonDuJournal> maillons(IdentifiantEtablissement etablissement, long apres, int limite) {
            lectures++;
            return maillons.stream().filter(m -> m.entree().etablissement().equals(etablissement))
                    .filter(m -> m.rang() > apres).limit(limite).toList();
        }

        @Override
        public TeteDeChaine tete(IdentifiantEtablissement etablissement) {
            return tete;
        }

        @Override
        public long entreesAnterieuresAuScellement(IdentifiantEtablissement etablissement) {
            return anterieures;
        }
    }

    private final ChaineEnMemoire chaine = new ChaineEnMemoire();
    private TeteDeChaine ancre = TeteDeChaine.origine();
    private final VerifierLIntegriteDuJournal verifier =
            new VerifierLIntegriteDuJournal(chaine, EMPREINTE, etablissement -> ancre);

    private static ContexteAutorisation avec(Role role) {
        return new ContexteAutorisation("admin.capitale", CAPITALE, Set.of(), EnumSet.of(role));
    }

    @Test
    @DisplayName("une chaîne intacte de plusieurs lots est vérifiée entièrement; l'antérieur est compté à part")
    void intacte() {
        chaine.sceller(VerifierLIntegriteDuJournal.TAILLE_DU_LOT + 3);
        chaine.anterieures = 42;

        var vue = verifier.executer(avec(Role.ROLE_TS_ADMINISTRATION));

        assertThat(vue.integre()).isTrue();
        assertThat(vue.entreesVerifiees()).isEqualTo(VerifierLIntegriteDuJournal.TAILLE_DU_LOT + 3);
        assertThat(vue.entreesAnterieures()).isEqualTo(42);
        assertThat(vue.empreinteDeTete()).isEqualTo(chaine.tete.empreinte().valeur());
        assertThat(vue.rupture()).isNull();
        assertThat(chaine.lectures).as("deux lots").isEqualTo(2);
    }

    @Test
    @DisplayName("après épuration du début (ADR-0036), la vérification repart de l'ancre et la chaîne restante est intègre")
    void depuisLAncre() {
        chaine.sceller(10);
        ancre = chaine.maillons.get(3).commeTete();
        chaine.maillons.subList(0, 4).clear();

        var vue = verifier.executer(avec(Role.ROLE_TS_ADMINISTRATION));

        assertThat(vue.integre()).isTrue();
        assertThat(vue.entreesVerifiees()).isEqualTo(6);
        assertThat(vue.entreesEpurees()).isEqualTo(4);
        assertThat(vue.empreinteDeTete()).isEqualTo(chaine.tete.empreinte().valeur());
    }

    @Test
    @DisplayName("une entrée retirée hors du début, après l'ancre, rompt encore la chaîne")
    void ancreNeCouvrePasUnTrou() {
        chaine.sceller(10);
        ancre = chaine.maillons.get(3).commeTete();
        chaine.maillons.subList(0, 5).clear();

        var vue = verifier.executer(avec(Role.ROLE_TS_ADMINISTRATION));

        assertThat(vue.integre()).isFalse();
        assertThat(vue.rupture().rang()).isEqualTo(6);
        assertThat(vue.rupture().motif()).isEqualTo("ENTREE_MANQUANTE");
    }

    @Test
    @DisplayName("un journal vide est intègre, de tête l'origine")
    void vide() {
        var vue = verifier.executer(avec(Role.ROLE_TS_PILOTAGE));

        assertThat(vue.integre()).isTrue();
        assertThat(vue.entreesVerifiees()).isZero();
        assertThat(vue.empreinteDeTete()).isEqualTo(Empreinte.origine().valeur());
    }

    @Test
    @DisplayName("la première rupture est rendue avec son rang, son motif, son libellé et sa date; la lecture s'arrête")
    void rupture() {
        chaine.sceller(VerifierLIntegriteDuJournal.TAILLE_DU_LOT + 3);
        chaine.maillons.remove(2);

        var vue = verifier.executer(avec(Role.ROLE_TS_ADMINISTRATION));

        assertThat(vue.integre()).isFalse();
        assertThat(vue.entreesVerifiees()).isEqualTo(2);
        assertThat(vue.rupture().rang()).isEqualTo(4);
        assertThat(vue.rupture().motif()).isEqualTo("ENTREE_MANQUANTE");
        assertThat(vue.rupture().libelleMotif()).contains("manquent");
        assertThat(vue.rupture().survenuA()).isEqualTo(MAINTENANT);
        assertThat(chaine.lectures).as("arrêt au premier lot").isEqualTo(1);
    }

    @Test
    @DisplayName("une fin tronquée est rendue sans date : l'entrée elle-même manque")
    void finTronquee() {
        chaine.sceller(3);
        chaine.maillons.removeLast();

        var vue = verifier.executer(avec(Role.ROLE_TS_ADMINISTRATION));

        assertThat(vue.rupture().motif()).isEqualTo("FIN_TRONQUEE");
        assertThat(vue.rupture().rang()).isEqualTo(3);
        assertThat(vue.rupture().survenuA()).isNull();
    }

    @Test
    @DisplayName("réservée à qui peut consulter le journal")
    void refus() {
        ContexteAutorisation intervenante = avec(Role.ROLE_TS_INTERVENANT);

        assertThatThrownBy(() -> verifier.executer(intervenante)).isInstanceOf(AccesRefuse.class);
    }
}
