package ca.vinaitsolution.telesoin.domain.identite;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import java.time.Instant;
import java.util.List;
import java.util.Optional;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

@DisplayName("Vérification d'identité avant la réinitialisation du second facteur (US-645)")
class VerificationDIdentiteTest {

    private static final Instant MAINTENANT = Instant.parse("2026-12-13T15:00:00Z");

    /** Empreinte lisible : l'essai voit ce qui est comparé. */
    private static final EmpreinteMotDePasse EMPREINTES = new EmpreinteMotDePasse() {
        @Override
        public String calculer(String enClair) {
            return "e:" + enClair;
        }

        @Override
        public boolean correspond(String enClair, String empreinte) {
            return ("e:" + enClair).equals(empreinte);
        }
    };

    private static QuestionsDeRecuperation questions() {
        return QuestionsDeRecuperation.definir("u7kq-3mpx-9w", List.of(
                new QuestionsDeRecuperation.Redaction("Ma première école ?", "Saint-Roch"),
                new QuestionsDeRecuperation.Redaction("Mon premier chien ?", "Pistache"),
                new QuestionsDeRecuperation.Redaction("Ma rue d'enfance ?", "Des Érables")), EMPREINTES);
    }

    @Test
    @DisplayName("en personne : la pièce attestée suffit; sans attestation, refusée")
    void enPersonne() {
        new VerificationDIdentite(ModeDeVerificationDIdentite.EN_PERSONNE, true, null)
                .exiger(Optional.empty(), EMPREINTES, MAINTENANT);
        assertThatThrownBy(() -> new VerificationDIdentite(ModeDeVerificationDIdentite.EN_PERSONNE, false, List.of())
                .exiger(Optional.of(questions()), EMPREINTES, MAINTENANT)).isInstanceOf(IdentiteNonVerifiee.class);
    }

    @Test
    @DisplayName("par questions : toutes justes, admise; une fausse, refusée et comptée")
    void parQuestions() {
        QuestionsDeRecuperation redigees = questions();
        new VerificationDIdentite(ModeDeVerificationDIdentite.QUESTIONS_VERIFIEES, false,
                List.of("saint-roch", "Pistache", "des érables")).exiger(Optional.of(redigees), EMPREINTES, MAINTENANT);
        assertThat(redigees.echecsConsecutifs()).isZero();

        assertThatThrownBy(() -> new VerificationDIdentite(ModeDeVerificationDIdentite.QUESTIONS_VERIFIEES, true,
                List.of("Saint-Roch", "Caramel", "Des Érables")).exiger(Optional.of(redigees), EMPREINTES, MAINTENANT))
                .isInstanceOf(IdentiteNonVerifiee.class);
        assertThat(redigees.echecsConsecutifs()).isEqualTo(1);
    }

    @Test
    @DisplayName("par questions sans questions rédigées : seule reste la vérification en personne")
    void sansQuestions() {
        assertThatThrownBy(() -> new VerificationDIdentite(ModeDeVerificationDIdentite.QUESTIONS_VERIFIEES, true,
                List.of("x")).exiger(Optional.empty(), EMPREINTES, MAINTENANT))
                .isInstanceOf(QuestionsDeRecuperationAbsentes.class);
    }

    @Test
    @DisplayName("sans mode, aucune vérification; les réponses ne sortent jamais par toString")
    void sansModeEtMasque() {
        assertThatThrownBy(() -> new VerificationDIdentite(null, true, List.of()))
                .isInstanceOf(IdentiteNonVerifiee.class);
        VerificationDIdentite verification = new VerificationDIdentite(ModeDeVerificationDIdentite.QUESTIONS_VERIFIEES,
                false, List.of("Pistache"));
        assertThat(verification.toString()).doesNotContain("Pistache").contains("QUESTIONS_VERIFIEES");
        assertThat(new VerificationDIdentite(ModeDeVerificationDIdentite.EN_PERSONNE, true, null).reponses()).isEmpty();
        assertThat(new SecondFacteurAbsent().getMessage()).contains("aucun second facteur");
    }
}
