package ca.vinaitsolution.telesoin.application.plateforme;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import ca.vinaitsolution.telesoin.domain.plateforme.ContenuDeLaNote;
import ca.vinaitsolution.telesoin.domain.plateforme.ElementDeNote;
import ca.vinaitsolution.telesoin.domain.plateforme.LivraisonInvalide;
import ca.vinaitsolution.telesoin.domain.plateforme.NoteDeLivraison;
import ca.vinaitsolution.telesoin.domain.plateforme.NoteDeVersion;
import ca.vinaitsolution.telesoin.domain.plateforme.Nouveautes;
import ca.vinaitsolution.telesoin.domain.plateforme.PublicDeLaNote;
import ca.vinaitsolution.telesoin.domain.plateforme.RubriqueDeNote;
import ca.vinaitsolution.telesoin.domain.plateforme.VersionDeLApplication;
import java.time.Clock;
import java.time.Instant;
import java.time.LocalDate;
import java.time.ZoneId;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

@DisplayName("Consulter les nouveautés (FONC-S12, Devis 15.3)")
class ConsulterLesNouveautesTest {

    private static final VersionDeLApplication VERSION =
            new VersionDeLApplication("0.1.0-SNAPSHOT", Optional.of("5354a8b"), Optional.empty());
    /* 2026-12-02 à 3 h UTC : encore le 1er décembre à Québec. */
    private static final Clock CALENDRIER = Clock.fixed(Instant.parse("2026-12-02T03:00:00Z"),
            ZoneId.of("America/Toronto"));
    private static final NoteDeVersion.Signature GESTE =
            new NoteDeVersion.Signature("exploitation", Instant.parse("2026-11-20T15:00:00Z"));

    private static NoteDeLivraison note(int jour, String commit) {
        return new NoteDeLivraison(LocalDate.of(2026, 11, jour), commit, "Livraison " + commit, List.of());
    }

    private static NoteDeVersion annonce(String numero, LocalDate parution, boolean publiee) {
        NoteDeVersion brouillon = NoteDeVersion.rediger(UUID.randomUUID(), new ContenuDeLaNote(numero, "Version " + numero,
                parution, LocalDate.of(2026, 12, 8), List.of(new ElementDeNote(RubriqueDeNote.NOUVEAUTE,
                PublicDeLaNote.UTILISATEURS, "Nouveau"))), GESTE);
        return publiee ? brouillon.publier(GESTE, LocalDate.of(2026, 11, 20)) : brouillon;
    }

    private static ConsulterLesNouveautes consulter(List<NoteDeLivraison> notes, List<NoteDeVersion> annonces) {
        return new ConsulterLesNouveautes(() -> VERSION, () -> notes, new DepotNotesDeVersionEnMemoire(annonces),
                CALENDRIER);
    }

    @Test
    @DisplayName("réunit la version servie et les notes, la plus récente d'abord")
    void reunit() {
        Nouveautes nouveautes = consulter(List.of(note(16, "1f50b5d"), note(17, "cd2ac48")), List.of()).executer();

        assertThat(nouveautes.version()).isEqualTo(VERSION);
        assertThat(nouveautes.notes()).extracting(NoteDeLivraison::commit).containsExactly("cd2ac48", "1f50b5d");
        assertThat(nouveautes.annonces()).isEmpty();
    }

    @Test
    @DisplayName("ne sert pas des notes contradictoires : un commit noté deux fois est refusé")
    void refuseLesDoublons() {
        ConsulterLesNouveautes consulter = consulter(List.of(note(16, "1f50b5d"), note(17, "1f50b5d")), List.of());

        assertThatThrownBy(consulter::executer).isInstanceOf(LivraisonInvalide.class);
    }

    @Test
    @DisplayName("montre les notes de version publiées et parues au calendrier de la plateforme, pas les autres")
    void annonces() {
        NoteDeVersion parue = annonce("2.4.0", LocalDate.of(2026, 12, 1), true);
        NoteDeVersion aParaitre = annonce("2.4.1", LocalDate.of(2026, 12, 2), true);
        NoteDeVersion brouillon = annonce("2.4.2", LocalDate.of(2026, 11, 25), false);

        ConsulterLesNouveautes consulter = consulter(List.of(), List.of(parue, aParaitre, brouillon));

        assertThat(consulter.aujourdHui()).isEqualTo(LocalDate.of(2026, 12, 1));
        assertThat(consulter.executer().annonces()).containsExactly(parue);
    }
}
