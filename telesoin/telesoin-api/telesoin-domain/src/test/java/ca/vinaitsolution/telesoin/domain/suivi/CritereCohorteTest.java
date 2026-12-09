package ca.vinaitsolution.telesoin.domain.suivi;

import static org.assertj.core.api.Assertions.assertThat;

import ca.vinaitsolution.telesoin.domain.partage.IdentifiantUsager;
import java.util.HashSet;
import java.util.Set;
import java.util.UUID;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

/**
 * Les critères de recherche d'une cohorte.
 *
 * <p>Le point sensible est {@code usagerExact} : coller un identifiant dans la barre de recherche
 * doit mener à l'usager, pas à une recherche textuelle vide. Et un terme qui n'est pas un
 * identifiant ne doit surtout pas faire échouer la recherche.
 */
@DisplayName("Critères de cohorte")
class CritereCohorteTest {

    @Test
    @DisplayName("un terme vide ou en blancs vaut absence de terme")
    void termeVide() {
        assertThat(new CritereCohorte("   ", Set.of(), null).termeEventuel()).isEmpty();
        assertThat(new CritereCohorte(null, Set.of(), null).termeEventuel()).isEmpty();
        assertThat(new CritereCohorte("  Tremblay  ", Set.of(), null).termeEventuel())
                .as("les espaces de bord d'une saisie au clavier sont écartés")
                .contains("Tremblay");
    }

    @Test
    @DisplayName("le nom répond par les usagers que le registre retient pour le terme, et ceux-là seuls")
    void usagersNommes() {
        CritereCohorte sansNom = new CritereCohorte("Tremblay", Set.of(EtatSuivi.ACTIF), "MPOC");
        assertThat(sansNom.rechercheParNom()).isFalse();
        assertThat(sansNom.usagersNommes()).isEmpty();
        assertThat(new CritereCohorte("Tremblay", Set.of(), null, null).rechercheParNom()).isFalse();

        IdentifiantUsager louise = IdentifiantUsager.de("00000000-0000-0000-0000-000000000001");
        Set<IdentifiantUsager> trouves = new HashSet<>(Set.of(louise));
        CritereCohorte parNom = sansNom.avecUsagersNommes(trouves);
        trouves.clear();

        assertThat(parNom.rechercheParNom()).isTrue();
        assertThat(parNom.usagersNommes()).as("copie défensive : le critère ne bouge plus").containsExactly(louise);
        assertThat(parNom.termeEventuel()).contains("Tremblay");
        assertThat(parNom.etats()).containsExactly(EtatSuivi.ACTIF);
        assertThat(parNom.protocoleEventuel()).contains("MPOC");
    }

    @Test
    @DisplayName("un code de protocole vide vaut absence de filtre")
    void protocoleVide() {
        assertThat(new CritereCohorte(null, Set.of(), " ").protocoleEventuel()).isEmpty();
        assertThat(new CritereCohorte(null, Set.of(), null).protocoleEventuel()).isEmpty();
        assertThat(new CritereCohorte(null, Set.of(), " MPOC ").protocoleEventuel())
                .contains("MPOC");
    }

    @Test
    @DisplayName("un terme qui est un identifiant mène droit à l'usager")
    void usagerExact() {
        UUID identifiant = UUID.fromString("6f1a2b3c-4d5e-6f70-8192-a3b4c5d6e7f8");

        assertThat(new CritereCohorte(identifiant.toString(), Set.of(), null).usagerExact())
                .contains(identifiant);
    }

    @Test
    @DisplayName("un terme qui n'est pas un identifiant reste une recherche textuelle")
    void termeQuiNEstPasUnIdentifiant() {
        /*
         * Le nom d'un usager passe par la même barre de recherche : lever ici transformerait une
         * recherche par nom en erreur serveur.
         */
        assertThat(new CritereCohorte("Tremblay", Set.of(), null).usagerExact()).isEmpty();
        assertThat(new CritereCohorte(null, Set.of(), null).usagerExact()).isEmpty();
    }

    @Test
    @DisplayName("le filtre par état ne s'applique que s'il est demandé")
    void filtreParEtat() {
        assertThat(CritereCohorte.aucun().filtreParEtat()).isFalse();
        assertThat(CritereCohorte.aucun().etats()).isEmpty();
        assertThat(CritereCohorte.enCours().filtreParEtat()).isTrue();
        assertThat(CritereCohorte.enCours().etats())
                .as("« en cours » couvre l'actif et le suspendu, pas le terminé")
                .containsExactlyInAnyOrder(EtatSuivi.ACTIF, EtatSuivi.SUSPENDU);
        assertThat(new CritereCohorte(null, null, null).filtreParEtat()).isFalse();
    }
}
