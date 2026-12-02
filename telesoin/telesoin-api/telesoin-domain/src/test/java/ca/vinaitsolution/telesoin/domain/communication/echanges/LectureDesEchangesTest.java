package ca.vinaitsolution.telesoin.domain.communication.echanges;

import static ca.vinaitsolution.telesoin.domain.communication.echanges.Essais.apres;
import static org.assertj.core.api.Assertions.assertThat;

import java.util.List;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

@DisplayName("Lecture des échanges : réactions, acheminement, non-lus, aperçu, recherche (ADR-0182)")
class LectureDesEchangesTest {

    private final Fil fil = Essais.comite();

    @Test
    @DisplayName("les réactions se comptent dans l'ordre fermé, et disent si l'une est la mienne")
    void reactions() {
        UUID message = new UUID(1, 1);
        List<ReactionPosee> posees = List.of(new ReactionPosee(message, "inf.roy", Reaction.MERCI),
                new ReactionPosee(message, "inf.gagnon", Reaction.MERCI),
                new ReactionPosee(message, "inf.gagnon", Reaction.POUCE),
                new ReactionPosee(new UUID(2, 2), "inf.roy", Reaction.FAIT));

        assertThat(LectureDesEchanges.compterReactions(message, posees, "inf.roy")).containsExactly(
                new CompteDeReaction(Reaction.POUCE, 1, false), new CompteDeReaction(Reaction.MERCI, 2, true));
        assertThat(LectureDesEchanges.compterReactions(new UUID(3, 3), posees, "inf.roy")).isEmpty();
    }

    @Test
    @DisplayName("l'acheminement ne compte que les destinataires; une lecture vaut réception")
    void acheminement() {
        fil.inviter(new Fil.Invitation("inf.tiers", RoleDansLeFil.MEMBRE, Optional.empty(), "inf.gagnon"),
                new UUID(9, 1), apres(15));
        MessageDEchange message = Essais.message(fil, "inf.gagnon", "Bonjour", apres(20));

        assertThat(LectureDesEchanges.acheminement(fil, message, Set.of(), Set.of()))
                .isEqualTo(new Acheminement(2, 0, 0));
        assertThat(LectureDesEchanges.acheminement(fil, message, Set.of("inf.roy", "inconnu", "inf.gagnon"),
                Set.of("inf.tiers"))).isEqualTo(new Acheminement(2, 2, 1));
    }

    @Test
    @DisplayName("les non-lus : visibles, pas les miens, pas lus, pas supprimés")
    void nonLus() {
        MessageDEchange avant = Essais.message(fil, "inf.gagnon", "Avant", apres(5));
        MessageDEchange lu = Essais.message(fil, "inf.gagnon", "Lu", apres(20));
        MessageDEchange nonLu = Essais.message(fil, "inf.gagnon", "Non lu", apres(21));
        MessageDEchange mien = Essais.message(fil, "inf.roy", "Le mien", apres(22));
        MessageDEchange supprime = Essais.message(fil, "inf.gagnon", "Supprimé", apres(23));
        supprime.supprimer("inf.gagnon", false, apres(24));

        assertThat(LectureDesEchanges.nonLus(fil, "inf.roy", List.of(avant, lu, nonLu, mien, supprime),
                Set.of(lu.identifiant()))).isOne();
    }

    @Test
    @DisplayName("l'aperçu coupe sur un mot; un message supprimé n'en a pas")
    void apercu() {
        MessageDEchange court = Essais.message(fil, "inf.gagnon", "Court\n  et  net", apres(20));
        MessageDEchange mots = Essais.message(fil, "inf.gagnon", "mot ".repeat(40), apres(20));
        MessageDEchange bloc = Essais.message(fil, "inf.gagnon", "a".repeat(100), apres(20));
        MessageDEchange espaceTot = Essais.message(fil, "inf.gagnon", "ab " + "c".repeat(100), apres(20));
        MessageDEchange supprime = Essais.message(fil, "inf.gagnon", "x", apres(20));
        supprime.supprimer("inf.gagnon", false, apres(21));

        assertThat(LectureDesEchanges.apercu(court)).isEqualTo("Court et net");
        assertThat(LectureDesEchanges.apercu(mots)).endsWith("mot…").hasSizeLessThanOrEqualTo(91);
        assertThat(LectureDesEchanges.apercu(bloc)).isEqualTo("a".repeat(90) + "…");
        assertThat(LectureDesEchanges.apercu(espaceTot)).hasSize(91);
        assertThat(LectureDesEchanges.apercu(supprime)).isEmpty();
    }

    @Test
    @DisplayName("la recherche ignore accents et casse, et jamais un message supprimé")
    void recherche() {
        MessageDEchange message = Essais.message(fil, "inf.gagnon", "Réunion d'Équipe à 9 h", apres(20));
        MessageDEchange supprime = Essais.message(fil, "inf.gagnon", "équipe", apres(21));
        supprime.supprimer("inf.gagnon", false, apres(22));

        assertThat(LectureDesEchanges.correspond(message, "EQUIPE")).isTrue();
        assertThat(LectureDesEchanges.correspond(message, "garde")).isFalse();
        assertThat(LectureDesEchanges.correspond(supprime, "equipe")).isFalse();
        assertThat(LectureDesEchanges.normaliser(null)).isEmpty();
    }
}
