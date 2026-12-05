package ca.vinaitsolution.telesoin.application.plateforme;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import ca.vinaitsolution.telesoin.application.journal.Journalise;
import ca.vinaitsolution.telesoin.domain.journal.ActeJournalise;
import ca.vinaitsolution.telesoin.domain.partage.AccesRefuse;
import ca.vinaitsolution.telesoin.domain.partage.ContexteAutorisation;
import ca.vinaitsolution.telesoin.domain.partage.IdentifiantEtablissement;
import ca.vinaitsolution.telesoin.domain.partage.RefusMotive;
import ca.vinaitsolution.telesoin.domain.partage.RessourceIntrouvable;
import ca.vinaitsolution.telesoin.domain.partage.Role;
import ca.vinaitsolution.telesoin.domain.plateforme.JourFerie;
import ca.vinaitsolution.telesoin.domain.plateforme.JourFerieDejaInscrit;
import ca.vinaitsolution.telesoin.domain.plateforme.JourFeriePasse;
import java.time.Clock;
import java.time.Instant;
import java.time.LocalDate;
import java.time.ZoneId;
import java.util.Set;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.EnumSource;

/** Devis 14.1 et 14.8 (ADR-0192) — l'exploitation tient la liste des jours fériés du contrat. */
@DisplayName("Jours fériés du contrat, tenus par l'exploitation (ADR-0192)")
class GererLesJoursFeriesTest {

    private static final ZoneId QUEBEC = ZoneId.of("America/Toronto");
    /* 23 h 30 au Québec le 31 mai, déjà le 1er juin en UTC : « aujourd'hui » est le jour du Québec. */
    private static final Instant MAINTENANT = Instant.parse("2027-06-01T03:30:00Z");
    private static final LocalDate AUJOURD_HUI = LocalDate.of(2027, 5, 31);
    private static final IdentifiantEtablissement CAPITALE = IdentifiantEtablissement.capitaleNationale();
    private static final ContexteAutorisation EXPLOITATION = new ContexteAutorisation("exploitant", CAPITALE,
            Set.of(), Set.of(Role.ROLE_TS_SUPER_ADMIN));

    private final JoursFeriesEnMemoire depot = new JoursFeriesEnMemoire();
    private final GererLesJoursFeries jours = new GererLesJoursFeries(depot, Clock.fixed(MAINTENANT, QUEBEC));

    private static JourFerie deDepart(LocalDate jour, String libelle) {
        return new JourFerie(jour, libelle, null, new JourFerie.Inscription("liquibase",
                Instant.parse("2026-12-05T00:00:00Z")));
    }

    @Test
    @DisplayName("une liste vide dit qu'elle ne couvre rien")
    void listeVide() {
        GererLesJoursFeries.VueDesJoursFeries vue = jours.lister(EXPLOITATION);
        assertThat(vue.jours()).isEmpty();
        assertThat(vue.aujourdHui()).isEqualTo(AUJOURD_HUI);
        assertThat(vue.couvertJusquAu()).isNull();
    }

    @Test
    @DisplayName("la liste dit jusqu'à quand elle porte, et quels jours se retirent encore")
    void liste() {
        depot.inscrire(deDepart(LocalDate.of(2027, 5, 24), "Patriotes"));
        depot.inscrire(deDepart(AUJOURD_HUI, "Congé du jour"));
        depot.inscrire(deDepart(LocalDate.of(2027, 12, 25), "Noël"));

        GererLesJoursFeries.VueDesJoursFeries vue = jours.lister(EXPLOITATION);

        assertThat(vue.couvertJusquAu()).isEqualTo(LocalDate.of(2027, 12, 25));
        assertThat(vue.jours()).extracting(GererLesJoursFeries.VueJourFerie::retirable)
                .containsExactly(false, false, true);
        assertThat(vue.jours().getFirst().inscritPar()).isEqualTo("liquibase");
    }

    @Test
    @DisplayName("l'exploitation inscrit un jour à venir, signé de son compte et de l'instant")
    void inscrire() {
        GererLesJoursFeries.VueJourFerie vue = jours.inscrire(EXPLOITATION, new GererLesJoursFeries.Saisie(
                LocalDate.of(2028, 1, 1), " Jour de l'An ", "New Year's Day"));

        assertThat(vue).isEqualTo(new GererLesJoursFeries.VueJourFerie(LocalDate.of(2028, 1, 1), "Jour de l'An",
                "New Year's Day", "exploitant", MAINTENANT, true));
        assertThat(depot.contient(LocalDate.of(2028, 1, 1))).isTrue();
    }

    @Test
    @DisplayName("un jour déjà inscrit, ou arrivé, se refuse sans rien changer")
    void inscriptionRefusee() {
        depot.inscrire(deDepart(LocalDate.of(2027, 6, 24), "Fête nationale"));

        assertThatThrownBy(() -> jours.inscrire(EXPLOITATION, new GererLesJoursFeries.Saisie(
                LocalDate.of(2027, 6, 24), "Autre libellé", null))).isInstanceOf(JourFerieDejaInscrit.class);
        assertThatThrownBy(() -> jours.inscrire(EXPLOITATION, new GererLesJoursFeries.Saisie(AUJOURD_HUI, "Congé",
                null))).isInstanceOf(JourFeriePasse.class);
        assertThat(depot.tous()).singleElement().extracting(JourFerie::libelle).isEqualTo("Fête nationale");
    }

    @Test
    @DisplayName("l'exploitation retire un jour à venir; un jour arrivé ou absent se refuse")
    void retirer() {
        depot.inscrire(deDepart(LocalDate.of(2027, 6, 24), "Fête nationale"));
        depot.inscrire(deDepart(AUJOURD_HUI, "Congé du jour"));

        jours.retirer(EXPLOITATION, LocalDate.of(2027, 6, 24));

        assertThat(depot.contient(LocalDate.of(2027, 6, 24))).isFalse();
        assertThatThrownBy(() -> jours.retirer(EXPLOITATION, AUJOURD_HUI)).isInstanceOf(JourFeriePasse.class);
        assertThat(depot.contient(AUJOURD_HUI)).isTrue();
        assertThatThrownBy(() -> jours.retirer(EXPLOITATION, LocalDate.of(2027, 7, 1)))
                .isInstanceOf(RessourceIntrouvable.class)
                .satisfies(refus -> assertThat(((RefusMotive) refus).motif().orElseThrow().cle())
                        .isEqualTo("refus.application.plateforme.jour-ferie-introuvable"));
    }

    @ParameterizedTest
    @EnumSource(value = Role.class, names = "ROLE_TS_SUPER_ADMIN", mode = EnumSource.Mode.EXCLUDE)
    @DisplayName("tout autre rôle que l'exploitation est refusé, en lecture comme en écriture")
    void refusParDefaut(Role role) {
        ContexteAutorisation autre = new ContexteAutorisation("quelqu'un", CAPITALE, Set.of(), Set.of(role));
        GererLesJoursFeries.Saisie saisie = new GererLesJoursFeries.Saisie(LocalDate.of(2028, 1, 1), "Jour", null);

        assertThatThrownBy(() -> jours.lister(autre)).isInstanceOf(AccesRefuse.class);
        assertThatThrownBy(() -> jours.inscrire(autre, saisie)).isInstanceOf(AccesRefuse.class);
        assertThatThrownBy(() -> jours.retirer(autre, LocalDate.of(2028, 1, 1))).isInstanceOf(AccesRefuse.class);
        assertThat(depot.tous()).isEmpty();
    }

    @Test
    @DisplayName("l'inscription et le retrait sont journalisés, chacun sous son acte")
    void journalises() throws NoSuchMethodException {
        assertThat(GererLesJoursFeries.class.getMethod("inscrire", ContexteAutorisation.class,
                GererLesJoursFeries.Saisie.class).getAnnotation(Journalise.class).value())
                .isEqualTo(ActeJournalise.INSCRIRE_UN_JOUR_FERIE);
        assertThat(GererLesJoursFeries.class.getMethod("retirer", ContexteAutorisation.class, LocalDate.class)
                .getAnnotation(Journalise.class).value()).isEqualTo(ActeJournalise.RETIRER_UN_JOUR_FERIE);
    }
}
