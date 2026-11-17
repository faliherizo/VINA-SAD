package ca.vinaitsolution.telesoin.application.identite;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import ca.vinaitsolution.telesoin.domain.identite.DepotQuestionsDeRecuperation;
import ca.vinaitsolution.telesoin.domain.identite.EmpreinteMotDePasse;
import ca.vinaitsolution.telesoin.domain.identite.QuestionsDeRecuperation;
import ca.vinaitsolution.telesoin.domain.identite.QuestionsDeRecuperation.Redaction;
import ca.vinaitsolution.telesoin.domain.partage.AccesRefuse;
import ca.vinaitsolution.telesoin.domain.partage.ContexteAutorisation;
import ca.vinaitsolution.telesoin.domain.partage.IdentifiantEtablissement;
import ca.vinaitsolution.telesoin.domain.partage.Role;
import java.time.Clock;
import java.time.Instant;
import java.time.ZoneOffset;
import java.util.EnumSet;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

/**
 * Questions de récupération : définies par la personne, vérifiées par une administration.
 *
 * <p>Ce qui est protégé : on ne vérifie pas des réponses à des questions qui n'existent pas — le
 * refus est explicite plutôt qu'une vérification qui échouerait « normalement » et laisserait
 * croire à un mauvais mot de réponse; chaque vérification est enregistrée, réussie ou non, pour que
 * le verrou de tentatives en soit un.
 */
@DisplayName("Gestion des questions de récupération")
class GererLesQuestionsDeRecuperationTest {

    private static final IdentifiantEtablissement CAPITALE = IdentifiantEtablissement.capitaleNationale();

    /** Empreinte réversible d'essai : suffisante pour éprouver la logique, sans coût BCrypt. */
    private static final EmpreinteMotDePasse EMPREINTE = new EmpreinteMotDePasse() {
        @Override
        public String calculer(String clair) {
            return "h:" + clair;
        }

        @Override
        public boolean correspond(String clair, String empreinte) {
            return empreinte != null && empreinte.equals(calculer(clair));
        }
    };

    private static final class DepotEnMemoire implements DepotQuestionsDeRecuperation {
        final Map<String, QuestionsDeRecuperation> parCompte = new HashMap<>();
        int enregistrements;

        @Override
        public Optional<QuestionsDeRecuperation> parCompte(String identifiantCompte) {
            return Optional.ofNullable(parCompte.get(identifiantCompte));
        }

        @Override
        public void enregistrer(QuestionsDeRecuperation questions) {
            enregistrements++;
            parCompte.put(questions.identifiantCompte(), questions);
        }

        @Override
        public void retirer(String identifiantCompte) {
            parCompte.remove(identifiantCompte);
        }
    }

    private final DepotEnMemoire depot = new DepotEnMemoire();
    private final GererLesQuestionsDeRecuperation gerer = new GererLesQuestionsDeRecuperation(
            depot, EMPREINTE, Clock.fixed(Instant.parse("2026-11-16T15:00:00Z"), ZoneOffset.UTC));

    private static ContexteAutorisation personne(String identifiant) {
        return new ContexteAutorisation(identifiant, CAPITALE, Set.of(),
                EnumSet.of(Role.ROLE_TS_INTERVENANT));
    }

    private static ContexteAutorisation administration() {
        return new ContexteAutorisation("admin.capitale", CAPITALE, Set.of(),
                EnumSet.of(Role.ROLE_TS_ADMINISTRATION));
    }

    private static List<Redaction> trois() {
        return List.of(new Redaction("Ville natale?", "Rimouski"),
                new Redaction("Premier animal?", "Pompon"),
                new Redaction("École primaire?", "Saint-Jean"));
    }

    @Test
    @DisplayName("une personne sans questions voit un état vide; après définition, leur nombre")
    void etat() {
        assertThat(gerer.etat(personne("inf.tremblay"))).isEqualTo(
                new GererLesQuestionsDeRecuperation.EtatDesQuestions(false, 0));

        gerer.definir(personne("inf.tremblay"), trois());

        assertThat(gerer.etat(personne("inf.tremblay")).definies()).isTrue();
        assertThat(gerer.etat(personne("inf.tremblay")).nombre()).isEqualTo(3);
    }

    @Test
    @DisplayName("l'administration lit les énoncés et vérifie les réponses; chaque essai est enregistré")
    void verification() {
        gerer.definir(personne("inf.tremblay"), trois());
        int avant = depot.enregistrements;

        assertThat(gerer.enoncesPour(administration(), "inf.tremblay").enonces()).hasSize(3);
        assertThat(gerer.verifier(administration(), "inf.tremblay",
                List.of("Rimouski", "Pompon", "Saint-Jean"))).isTrue();
        assertThat(gerer.verifier(administration(), "inf.tremblay",
                List.of("Matane", "Pompon", "Saint-Jean"))).isFalse();
        assertThat(depot.enregistrements - avant).as("réussite et échec sont tous deux enregistrés")
                .isEqualTo(2);
    }

    @Test
    @DisplayName("sans questions rédigées, énoncés et vérification sont refusés explicitement")
    void sansQuestionsRefus() {
        ContexteAutorisation administration = administration();
        List<String> reponses = List.of("a", "b", "c");

        assertThatThrownBy(() -> gerer.enoncesPour(administration, "sans.questions"))
                .isInstanceOf(AccesRefuse.class).hasMessageContaining("n'a pas rédigé");
        assertThatThrownBy(() -> gerer.verifier(administration, "sans.questions", reponses))
                .isInstanceOf(AccesRefuse.class).hasMessageContaining("n'a pas rédigé");
    }

    @Test
    @DisplayName("seule une administration lit ou vérifie les questions d'autrui")
    void reserveALAdministration() {
        gerer.definir(personne("inf.tremblay"), trois());
        ContexteAutorisation collegue = personne("inf.cote");

        assertThatThrownBy(() -> gerer.enoncesPour(collegue, "inf.tremblay"))
                .isInstanceOf(AccesRefuse.class);
    }

    @Test
    @DisplayName("une personne retire ses propres questions")
    void retrait() {
        gerer.definir(personne("inf.tremblay"), trois());

        gerer.retirer(personne("inf.tremblay"));

        assertThat(depot.parCompte("inf.tremblay")).isEmpty();
    }
}
