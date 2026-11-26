package ca.vinaitsolution.telesoin.application.plateforme;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import ca.vinaitsolution.telesoin.application.plateforme.RedigerLesNotesDeVersion.ElementSaisi;
import ca.vinaitsolution.telesoin.application.plateforme.RedigerLesNotesDeVersion.Redaction;
import ca.vinaitsolution.telesoin.application.plateforme.RedigerLesNotesDeVersion.VueElement;
import ca.vinaitsolution.telesoin.application.plateforme.RedigerLesNotesDeVersion.VueNoteDeVersion;
import ca.vinaitsolution.telesoin.domain.partage.AccesRefuse;
import ca.vinaitsolution.telesoin.domain.partage.ContexteAutorisation;
import ca.vinaitsolution.telesoin.domain.partage.IdentifiantEtablissement;
import ca.vinaitsolution.telesoin.domain.partage.RessourceIntrouvable;
import ca.vinaitsolution.telesoin.domain.partage.Role;
import ca.vinaitsolution.telesoin.domain.plateforme.EtatDeLaNote;
import ca.vinaitsolution.telesoin.domain.plateforme.NoteDeVersionInvalide;
import ca.vinaitsolution.telesoin.domain.plateforme.PublicDeLaNote;
import ca.vinaitsolution.telesoin.domain.plateforme.RubriqueDeNote;
import java.time.Clock;
import java.time.Instant;
import java.time.LocalDate;
import java.time.ZoneId;
import java.util.List;
import java.util.Set;
import java.util.UUID;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

@DisplayName("Rédiger et publier les notes de version (Devis 15.3, ADR-0038)")
class RedigerLesNotesDeVersionTest {

    private static final Instant MAINTENANT = Instant.parse("2026-11-25T15:00:00Z");
    private static final Clock CALENDRIER = Clock.fixed(MAINTENANT, ZoneId.of("America/Toronto"));
    private static final ContexteAutorisation EXPLOITATION = new ContexteAutorisation("exploitation.a",
            IdentifiantEtablissement.capitaleNationale(), Set.of(), Set.of(Role.ROLE_TS_SUPER_ADMIN));
    private static final ContexteAutorisation ADMINISTRATION = new ContexteAutorisation("admin",
            IdentifiantEtablissement.capitaleNationale(), Set.of(), Set.of(Role.ROLE_TS_ADMINISTRATION));
    private static final ElementSaisi NOUVEAUTE =
            new ElementSaisi(RubriqueDeNote.NOUVEAUTE, PublicDeLaNote.UTILISATEURS, "Export JSON Lines");
    private static final ElementSaisi ACTION =
            new ElementSaisi(RubriqueDeNote.ACTION_ATTENDUE, PublicDeLaNote.ADMINISTRATEURS, "Relire le dictionnaire");

    private final DepotNotesDeVersionEnMemoire depot = new DepotNotesDeVersionEnMemoire();
    private final RedigerLesNotesDeVersion rediger = new RedigerLesNotesDeVersion(depot, CALENDRIER, UUID::randomUUID);

    private static Redaction redaction(String numero, LocalDate effet, List<ElementSaisi> elements) {
        return new Redaction(numero, "Version " + numero, LocalDate.of(2026, 11, 30), effet, elements);
    }

    @Test
    @DisplayName("l'exploitation rédige un brouillon, signé et daté, qu'elle retrouve à la liste")
    void redaction() {
        VueNoteDeVersion vue = rediger.rediger(EXPLOITATION,
                redaction("2.4.0", LocalDate.of(2026, 12, 8), List.of(NOUVEAUTE, ACTION)));

        assertThat(vue.etat()).isEqualTo(EtatDeLaNote.BROUILLON);
        assertThat(vue.redigeePar()).isEqualTo("exploitation.a");
        assertThat(vue.redigeeA()).isEqualTo(MAINTENANT);
        assertThat(vue.publieePar()).isNull();
        assertThat(vue.publieeA()).isNull();
        assertThat(vue.elements()).containsExactly(
                new VueElement(RubriqueDeNote.NOUVEAUTE, PublicDeLaNote.UTILISATEURS, "Export JSON Lines", null),
                new VueElement(RubriqueDeNote.ACTION_ATTENDUE, PublicDeLaNote.ADMINISTRATEURS, "Relire le dictionnaire",
                        null));
        assertThat(vue.titreAnglais()).isNull();
        assertThat(vue.redigeeEnAnglais()).isFalse();
        assertThat(rediger.lister(EXPLOITATION)).containsExactly(vue);
    }

    @Test
    @DisplayName("critère 1.2 (ADR-0122) : la version anglaise saisie est retenue, et dite entière ou non")
    void versionAnglaise() {
        VueNoteDeVersion vue = rediger.rediger(EXPLOITATION, new Redaction("2.5.0", "Version 2.5.0",
                LocalDate.of(2026, 11, 30), LocalDate.of(2026, 12, 8), List.of(new ElementSaisi(RubriqueDeNote.NOUVEAUTE,
                PublicDeLaNote.UTILISATEURS, "Export JSON Lines", "JSON Lines export")), "Release 2.5.0"));
        VueNoteDeVersion enPartie = rediger.modifier(EXPLOITATION, vue.identifiant(), new Redaction("2.5.0",
                "Version 2.5.0", LocalDate.of(2026, 11, 30), LocalDate.of(2026, 12, 8),
                List.of(new ElementSaisi(RubriqueDeNote.NOUVEAUTE, PublicDeLaNote.UTILISATEURS, "Export JSON Lines")),
                "Release 2.5.0"));

        assertThat(vue.titreAnglais()).isEqualTo("Release 2.5.0");
        assertThat(vue.elements().getFirst().texteAnglais()).isEqualTo("JSON Lines export");
        assertThat(vue.redigeeEnAnglais()).isTrue();
        assertThat(enPartie.redigeeEnAnglais()).isFalse();
    }

    @Test
    @DisplayName("des éléments absents valent une note vide, que la publication refusera")
    void sansElements() {
        VueNoteDeVersion vue = rediger.rediger(EXPLOITATION, redaction("2.4.0", LocalDate.of(2026, 12, 8), null));

        assertThat(vue.elements()).isEmpty();
        assertThatThrownBy(() -> rediger.publier(EXPLOITATION, vue.identifiant()))
                .isInstanceOf(NoteDeVersionInvalide.class);
    }

    @Test
    @DisplayName("un brouillon se modifie, puis se publie au jour de la plateforme, et se fige")
    void modificationPuisPublication() {
        UUID note = rediger.rediger(EXPLOITATION, redaction("2.4.0", LocalDate.of(2026, 12, 8), List.of(ACTION)))
                .identifiant();

        VueNoteDeVersion modifiee = rediger.modifier(EXPLOITATION, note,
                redaction("2.4.0", LocalDate.of(2026, 12, 9), List.of(NOUVEAUTE)));
        VueNoteDeVersion publiee = rediger.publier(EXPLOITATION, note);

        assertThat(modifiee.dateDEffet()).isEqualTo(LocalDate.of(2026, 12, 9));
        assertThat(publiee.etat()).isEqualTo(EtatDeLaNote.PUBLIEE);
        assertThat(publiee.publieePar()).isEqualTo("exploitation.a");
        assertThat(publiee.publieeA()).isEqualTo(MAINTENANT);
        assertThatThrownBy(() -> rediger.modifier(EXPLOITATION, note,
                redaction("2.4.0", LocalDate.of(2026, 12, 9), List.of(NOUVEAUTE))))
                .isInstanceOf(NoteDeVersionInvalide.class);
    }

    @Test
    @DisplayName("la publication est refusée le jour de la date d'effet, au calendrier de la plateforme")
    void publicationTardive() {
        // 2026-11-25 à 15 h UTC : le 25 à Québec; une date d'effet le 25 est donc échue.
        UUID note = rediger.rediger(EXPLOITATION, new Redaction("2.3.9", "Correctif", LocalDate.of(2026, 11, 24),
                LocalDate.of(2026, 11, 25), List.of(NOUVEAUTE))).identifiant();

        assertThatThrownBy(() -> rediger.publier(EXPLOITATION, note)).isInstanceOf(NoteDeVersionInvalide.class);
    }

    @Test
    @DisplayName("une version n'a qu'une note, quelle que soit la casse; la note garde son propre numéro")
    void numeroUnique() {
        UUID premiere = rediger.rediger(EXPLOITATION, redaction("2.4.0-rc", LocalDate.of(2026, 12, 8),
                List.of(NOUVEAUTE))).identifiant();
        UUID seconde = rediger.rediger(EXPLOITATION, redaction("2.5.0", LocalDate.of(2026, 12, 8),
                List.of(NOUVEAUTE))).identifiant();

        assertThatThrownBy(() -> rediger.rediger(EXPLOITATION, redaction("2.4.0-RC", LocalDate.of(2026, 12, 8),
                List.of()))).isInstanceOf(NoteDeVersionInvalide.class).hasMessageContaining("2.4.0-RC");
        assertThatThrownBy(() -> rediger.modifier(EXPLOITATION, seconde, redaction("2.4.0-rc",
                LocalDate.of(2026, 12, 8), List.of()))).isInstanceOf(NoteDeVersionInvalide.class);
        assertThat(rediger.modifier(EXPLOITATION, premiere, redaction("2.4.0-rc", LocalDate.of(2026, 12, 10),
                List.of())).dateDEffet()).isEqualTo(LocalDate.of(2026, 12, 10));
    }

    @Test
    @DisplayName("une note inconnue est introuvable, à la modification comme à la publication")
    void introuvable() {
        UUID inconnue = UUID.randomUUID();

        assertThatThrownBy(() -> rediger.publier(EXPLOITATION, inconnue)).isInstanceOf(RessourceIntrouvable.class);
        assertThatThrownBy(() -> rediger.modifier(EXPLOITATION, inconnue,
                redaction("2.4.0", LocalDate.of(2026, 12, 8), List.of()))).isInstanceOf(RessourceIntrouvable.class);
    }

    @Test
    @DisplayName("hors de l'exploitation, ni liste, ni rédaction, ni modification, ni publication")
    void reserveeALExploitation() {
        UUID note = rediger.rediger(EXPLOITATION, redaction("2.4.0", LocalDate.of(2026, 12, 8), List.of(NOUVEAUTE)))
                .identifiant();
        Redaction saisie = redaction("2.6.0", LocalDate.of(2026, 12, 8), List.of(NOUVEAUTE));

        assertThatThrownBy(() -> rediger.lister(ADMINISTRATION)).isInstanceOf(AccesRefuse.class);
        assertThatThrownBy(() -> rediger.rediger(ADMINISTRATION, saisie)).isInstanceOf(AccesRefuse.class);
        assertThatThrownBy(() -> rediger.modifier(ADMINISTRATION, note, saisie)).isInstanceOf(AccesRefuse.class);
        assertThatThrownBy(() -> rediger.publier(ADMINISTRATION, note)).isInstanceOf(AccesRefuse.class);
        assertThat(depot.toutes()).hasSize(1);
    }
}
