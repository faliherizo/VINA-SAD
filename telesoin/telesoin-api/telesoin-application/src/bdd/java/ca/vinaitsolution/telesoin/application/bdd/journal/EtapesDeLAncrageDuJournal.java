package ca.vinaitsolution.telesoin.application.bdd.journal;

import static org.assertj.core.api.Assertions.assertThat;

import ca.vinaitsolution.telesoin.application.doubles.DepotsEnMemoire;
import ca.vinaitsolution.telesoin.application.doubles.JournalChaineEnMemoire;
import ca.vinaitsolution.telesoin.application.journal.AncrerLeJournal;
import ca.vinaitsolution.telesoin.application.journal.VerifierLesAncragesDuJournal;
import ca.vinaitsolution.telesoin.domain.journal.NatureDAncrage;
import ca.vinaitsolution.telesoin.domain.journal.TeteDeChaine;
import ca.vinaitsolution.telesoin.domain.partage.AccesRefuse;
import ca.vinaitsolution.telesoin.domain.partage.ContexteAutorisation;
import ca.vinaitsolution.telesoin.domain.partage.IdentifiantEtablissement;
import ca.vinaitsolution.telesoin.domain.partage.Role;
import ca.vinaitsolution.telesoin.domain.tenant.Etablissement;
import io.cucumber.java.fr.Alors;
import io.cucumber.java.fr.Etantdonné;
import io.cucumber.java.fr.Quand;
import java.time.Instant;
import java.util.EnumSet;
import java.util.Set;
import java.util.stream.Collectors;

/** Étapes des témoins externes du journal (Devis 16.14, US-471, ADR-0115). */
public class EtapesDeLAncrageDuJournal {

    private static final IdentifiantEtablissement ICI = IdentifiantEtablissement.capitaleNationale();

    private final JournalChaineEnMemoire.Chaine chaine = new JournalChaineEnMemoire.Chaine(ICI);
    private final JournalChaineEnMemoire.Coffre coffre = new JournalChaineEnMemoire.Coffre();
    private final DepotsEnMemoire.Etablissements etablissements = new DepotsEnMemoire.Etablissements();
    private TeteDeChaine ancre = TeteDeChaine.origine();
    private final AncrerLeJournal ancrer = new AncrerLeJournal(coffre, chaine, vise -> ancre, etablissements);
    private final VerifierLesAncragesDuJournal verifier =
            new VerifierLesAncragesDuJournal(coffre, chaine, vise -> ancre);
    private AncrerLeJournal.Bilan bilan;
    private VerifierLesAncragesDuJournal.VueAncrages vue;
    private AccesRefuse refus;

    @Etantdonné("un journal de {int} entrées et un coffre externe des témoins")
    public void journal(int entrees) {
        etablissements.enregistrer(Etablissement.inscrire(ICI, "Établissement", "essai", Instant.EPOCH));
        chaine.sceller(entrees);
    }

    @Etantdonné("un journal déjà ancré")
    @Quand("l'ordonnanceur ancre le journal")
    public void ancrer() {
        bilan = ancrer.ancrerPourLOrdonnanceur();
    }

    @Etantdonné("aucun coffre n'est configuré")
    public void sansCoffre() {
        coffre.configure = false;
    }

    @Etantdonné("le coffre ne répond plus")
    public void coffreInjoignable() {
        coffre.joignable = false;
    }

    @Quand("{int} entrées s'ajoutent au journal")
    public void ajouter(int entrees) {
        chaine.sceller(entrees);
    }

    @Quand("toute la chaîne est réécrite, empreintes recalculées")
    public void reecrire() {
        chaine.reecrire();
    }

    @Quand("la dernière entrée et la tête du journal sont effacées")
    public void tronquer() {
        chaine.tronquer(1);
    }

    @Quand("une épuration retire les {int} premières entrées")
    public void epurer(int entrees) {
        ancre = chaine.maillons.get(entrees - 1).commeTete();
        chaine.maillons.subList(0, entrees).clear();
    }

    @Quand("l'administration confronte le journal à ses témoins")
    public void confronter() {
        vue = verifier.executer(avec(Role.ROLE_TS_ADMINISTRATION));
    }

    @Quand("une intervenante confronte le journal à ses témoins")
    public void confronterSansDroit() {
        try {
            verifier.executer(avec(Role.ROLE_TS_INTERVENANT));
        } catch (AccesRefuse leve) {
            refus = leve;
        }
    }

    @Alors("le coffre tient les témoins de rang {string}")
    public void temoins(String rangs) {
        assertThat(coffre.temoins.stream().map(temoin -> Long.toString(temoin.temoin().rang()))
                .collect(Collectors.joining(","))).isEqualTo(rangs);
    }

    @Alors("la confrontation est {string}")
    public void etat(String etat) {
        assertThat(vue.etat().name()).isEqualTo(etat);
        assertThat(vue.ecarts()).isEmpty();
    }

    @Alors("la confrontation est {string} pour {string} au rang {int}")
    public void ecart(String etat, String motif, int rang) {
        assertThat(vue.etat().name()).isEqualTo(etat);
        assertThat(vue.ecarts()).singleElement().satisfies(ecart -> {
            assertThat(ecart.motif()).isEqualTo(motif);
            assertThat(ecart.rang()).isEqualTo(rang);
            assertThat(ecart.libelle()).isNotBlank();
        });
    }

    @Alors("un témoin d'épuration atteste le rang {int}")
    public void temoinDEpuration(int rang) {
        assertThat(vue.temoinsDEpuration()).isOne();
        assertThat(coffre.temoins).anyMatch(temoin -> temoin.nature() == NatureDAncrage.EPURATION
                && temoin.temoin().rang() == rang);
    }

    @Alors("le passage compte {int} échec")
    public void echecs(int nombre) {
        assertThat(bilan.echecs()).isEqualTo(nombre);
    }

    @Alors("la confrontation est refusée")
    public void refusee() {
        assertThat(refus).isNotNull();
    }

    private static ContexteAutorisation avec(Role role) {
        return new ContexteAutorisation("compte", ICI, Set.of(), EnumSet.of(role));
    }
}
