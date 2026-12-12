package ca.vinaitsolution.telesoin.persistance;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import ca.vinaitsolution.telesoin.application.usager.ConsulterLaFusionDuDossier;
import ca.vinaitsolution.telesoin.domain.partage.ContexteAutorisation;
import ca.vinaitsolution.telesoin.domain.partage.IdentifiantEtablissement;
import ca.vinaitsolution.telesoin.domain.partage.IdentifiantUsager;
import ca.vinaitsolution.telesoin.domain.partage.Pagination;
import ca.vinaitsolution.telesoin.domain.partage.Role;
import ca.vinaitsolution.telesoin.domain.usager.DepotDoublonsDUsagers;
import ca.vinaitsolution.telesoin.domain.usager.DoublonDUsagers;
import ca.vinaitsolution.telesoin.domain.usager.VueRegroupeeNonRetenue;
import java.sql.Date;
import java.sql.Timestamp;
import java.time.Instant;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.ZoneOffset;
import java.util.List;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

/**
 * Contrat de la fusion d'un dossier (critère 19.7, US-637, ADR-0243), joué sur chaque SGBD avec l'application démarrée :
 * le dépôt rend les doublons qui nomment un dossier, des deux côtés et pour son établissement seul; la présentation se
 * lit au paramètre de l'établissement — la redirection par défaut, la vue regroupée retenue —, sous le cloisonnement.
 */
public interface ContratDeLaFusionDuDossier extends BaseDuContratJpa {

    Instant LE = Instant.parse("2026-12-01T15:00:00Z");

    ConsulterLaFusionDuDossier fusion();

    DepotDoublonsDUsagers doublons();

    private static ContexteAutorisation de(IdentifiantEtablissement etablissement, Role role) {
        return new ContexteAutorisation("essai.fusion", etablissement, Set.of(), Set.of(role));
    }

    private IdentifiantUsager inscrit(IdentifiantEtablissement ici, String nam, String prenom) {
        UUID usager = UUID.randomUUID();
        jdbcDeLApplication().update("insert into usager (identifiant, etablissement, nam, nom, prenom, date_naissance, "
                        + "source, creee_a, creee_par) values (?, ?, ?, ?, ?, ?, 'SAISIE_MANUELLE', ?, 'essai.fusion')",
                dialecte().versBase(usager), ici.code(), nam, "Tremblay", prenom, LocalDate.of(1948, 5, 31),
                LocalDateTime.ofInstant(LE, ZoneOffset.UTC));
        return new IdentifiantUsager(usager);
    }

    private DoublonDUsagers verser(IdentifiantEtablissement ici, IdentifiantUsager conserve, IdentifiantUsager verse) {
        DoublonDUsagers propose = new DoublonDUsagers(UUID.randomUUID(), ici, conserve, verse,
                DoublonDUsagers.Origine.FUSION_A40, Optional.empty(), LE, List.of());
        DoublonDUsagers fusionne = propose.fusionner("Même personne à l'index", "essai.fusion", LE);
        sous(ici, () -> {
            doublons().signaler(propose);
            doublons().decider(fusionne);
            return null;
        });
        return fusionne;
    }

    @Test
    @DisplayName("le dépôt rend les doublons qui nomment le dossier, conservé ou versé, décisions comprises")
    default void quiNomment() {
        IdentifiantEtablissement ici = etablissementNeuf();
        IdentifiantEtablissement ailleurs = etablissementNeuf();
        IdentifiantUsager a = inscrit(ici, "LAVJ50010111", "Rita M.");
        IdentifiantUsager b = inscrit(ici, "TREL48531216", "Rita");
        IdentifiantUsager c = inscrit(ici, "GAGP48531216", "Paul");
        DoublonDUsagers ab = verser(ici, a, b);
        verser(ici, b, c);

        List<DoublonDUsagers> autourDeB = sous(ici, () -> doublons().quiNomment(de(ici, Role.ROLE_TS_INSCRIPTION), b));

        assertThat(autourDeB).hasSize(2).allSatisfy(doublon ->
                assertThat(doublon.etat()).isEqualTo(DoublonDUsagers.Etat.FUSIONNE));
        assertThat(sous(ici, () -> doublons().quiNomment(de(ici, Role.ROLE_TS_INSCRIPTION), a)))
                .extracting(DoublonDUsagers::identifiant).containsExactly(ab.identifiant());
        assertThat(sous(ailleurs, () -> doublons().quiNomment(de(ailleurs, Role.ROLE_TS_INSCRIPTION), b))).isEmpty();
    }

    @Test
    @DisplayName("rien de fixé : le dossier versé mène au dernier dossier conservé, et la vue regroupée est refusée")
    default void redirectionParDefaut() {
        IdentifiantEtablissement ici = etablissementNeuf();
        IdentifiantUsager a = inscrit(ici, "LAVJ50010111", "Rita M.");
        IdentifiantUsager b = inscrit(ici, "TREL48531216", "Rita");
        IdentifiantUsager c = inscrit(ici, "GAGP48531216", "Paul");
        verser(ici, a, b);
        verser(ici, b, c);

        ConsulterLaFusionDuDossier.VueFusion vue = sous(ici, () -> fusion().fusion(de(ici, Role.ROLE_TS_INSCRIPTION), c));

        assertThat(vue.presentation()).isEqualTo("redirection");
        assertThat(vue.demandeEstVerse()).isTrue();
        assertThat(vue.conserve().identifiant()).isEqualTo(a.toString());
        assertThat(vue.verses()).extracting(ConsulterLaFusionDuDossier.VueDossierFusionne::identifiant)
                .containsExactly(b.toString(), c.toString());
        assertThatThrownBy(() -> sous(ici, () -> fusion().vueRegroupee(de(ici, Role.ROLE_TS_PILOTAGE), a,
                Pagination.premiere()))).isInstanceOf(VueRegroupeeNonRetenue.class);
    }

    @Test
    @DisplayName("la vue regroupée retenue par paramètre se lit au dossier conservé et au dossier versé")
    default void vueRegroupeeRetenue() {
        IdentifiantEtablissement ici = etablissementNeuf();
        IdentifiantUsager a = inscrit(ici, "LAVJ50010111", "Rita M.");
        IdentifiantUsager b = inscrit(ici, "TREL48531216", "Rita");
        verser(ici, a, b);
        jdbcDeLApplication().update("insert into parametre_etablissement (etablissement, module_cle, cle, saisie_a, "
                        + "valeur, effectif_du, auteur) values (?, ?, ?, ?, ?, ?, ?)", ici.code(), "usager",
                "presentationDesDossiersFusionnes", Timestamp.from(Instant.parse("2026-01-01T12:00:00Z")),
                "vue-regroupee", Date.valueOf(LocalDate.of(2026, 1, 1)), "admin.essai");

        ConsulterLaFusionDuDossier.VueFusion vue = sous(ici, () -> fusion().fusion(de(ici, Role.ROLE_TS_PILOTAGE), b));

        assertThat(vue.presentation()).isEqualTo("vue-regroupee");
        assertThat(vue.conserve().identifiant()).isEqualTo(a.toString());
        assertThat(sous(ici, () -> fusion().vueRegroupee(de(ici, Role.ROLE_TS_PILOTAGE), b, Pagination.premiere())
                .total())).isZero();
    }
}
